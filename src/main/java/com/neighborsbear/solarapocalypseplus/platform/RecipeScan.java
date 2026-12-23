package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.DerivedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 레시피를 읽어 블록의 재료를 보고 두 가지를 정한다 (14-4). 다른 모드의 레시피도 그대로 읽힌다.
 * 1) 가연성: 제작대·석재 절단기 레시피의 재료 중 탈 수 있는 것(불에 타는 블록, 화로 연료, #heat/flammable)이
 *    하나라도 있으면 결과 블록을 불 번짐 표에 넣는다. 결과가 다시 재료가 되는 레시피까지 따라간다.
 *    제외: #heat/not_flammable, #minecraft:non_flammable_wood(네더 나무), 내화 아이템(네더라이트 블록 등).
 *    재료 제외: #heat/not_flammable_materials (기본: 블레이즈 막대·가루, 용암 양동이).
 * 2) 부서짐: 재료에 녹는 사슬(EXPOSED: 돌 종류, 흑요석, 탄산염, 점토, 내화)의 블록이 있으면, 가장 많이 들어간 것을
 *    재료 블록으로 정한다. 재료 블록과 같은 칸으로 보고, 같은 확률로 재료 블록이 다음에 될 블록으로 바뀐다
 *    (조약돌 계단·화로 → 마그마, 돌 계단 → 조약돌). 모양 부피가 smallShapeVolume 보다 작은 블록(버튼·발판)은 사라진다.
 *    이름에 mossy_ 가 든 블록(이끼 낀 조약돌 계단 등)은 이끼 사슬(TOP)의 재료도 받아, mossy_ 를 뺀 짝 블록으로 바뀐다.
 *    이미 사슬에 있는 블록, #heat/not_derived 는 제외.
 * 서버 스레드에서 서버 시작 직전과 /reload 뒤(태그 갱신 이벤트), 설정이 바뀐 다음 틱에 실행한다.
 */
public final class RecipeScan {
    public static final TagKey<Block> NOT_DERIVED = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("heat/not_derived"));
    public static final TagKey<Item> NOT_FLAMMABLE_MATERIALS = TagKey.create(Registries.ITEM,
            SolarApocalypsePlus.id("heat/not_flammable_materials"));
    public static final double DEFAULT_SMALL_SHAPE_VOLUME = 0.2;

    private static volatile boolean flammableEnabled = true;
    private static volatile boolean meltingEnabled = true;
    private static volatile double smallVolume = DEFAULT_SMALL_SHAPE_VOLUME;
    private static volatile boolean dirty;

    /** 레시피 결과 블록과 비어 있지 않은 재료 칸들 */
    private record Entry(Block block, ItemStack result, List<Ingredient> ingredients) {
    }

    private RecipeScan() {
    }

    /** 설정 값. 어느 스레드에서도 호출 가능하며, 다음 서버 틱에 다시 읽는다. */
    public static void configure(boolean flammable, boolean melting, double smallShapeVolume) {
        flammableEnabled = flammable;
        meltingEnabled = melting;
        smallVolume = smallShapeVolume;
        dirty = true;
    }

    /** 서버 틱에서 호출: 설정이 바뀌었으면 다시 읽는다. */
    public static void applyIfDirty(MinecraftServer server) {
        if (dirty) {
            scan(server);
        }
    }

    /** 레시피를 읽어 가연성과 부서지는 블록 표를 만들고 적용한다. 서버 스레드에서만 호출. */
    public static void scan(MinecraftServer server) {
        dirty = false;
        List<Entry> entries = entries(server);

        Set<Block> flammable = flammableEnabled ? findFlammable(entries) : Set.of();
        FlammableBlocks.setRecipeBlocks(flammable);
        FlammableBlocks.apply();

        Map<Block, DerivedBlock> derived = meltingEnabled ? findDerived(entries) : Map.of();
        BlockChains.configureDerived(derived);
        SolarApocalypsePlus.LOGGER.info("Recipes: {} blocks made flammable, {} blocks break into their material",
                flammable.size(), derived.size());
    }

    private static List<Entry> entries(MinecraftServer server) {
        RegistryAccess access = server.registryAccess();
        List<Entry> entries = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe.getType() != RecipeType.CRAFTING && recipe.getType() != RecipeType.STONECUTTING) {
                continue;
            }
            ItemStack result;
            List<Ingredient> ingredients = new ArrayList<>();
            try {
                result = recipe.getResultItem(access);
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (!ingredient.isEmpty()) {
                        ingredients.add(ingredient);
                    }
                }
            } catch (RuntimeException e) {
                continue; // 특수 레시피 등 결과를 미리 알 수 없는 것
            }
            if (result.isEmpty() || !(result.getItem() instanceof BlockItem blockItem) || ingredients.isEmpty()) {
                continue;
            }
            Block block = blockItem.getBlock();
            if (block.defaultBlockState().isAir()) {
                continue;
            }
            entries.add(new Entry(block, result, ingredients));
        }
        return entries;
    }

    private static Set<Block> findFlammable(List<Entry> entries) {
        Set<Block> found = new HashSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Entry entry : entries) {
                Block block = entry.block();
                if (found.contains(block) || FlammableBlocks.isBaseFlammable(block) || notFlammable(entry)) {
                    continue;
                }
                for (Ingredient ingredient : entry.ingredients()) {
                    if (burnable(ingredient, found)) {
                        found.add(block);
                        changed = true;
                        break;
                    }
                }
            }
        }
        return found;
    }

    private static boolean notFlammable(Entry entry) {
        return entry.block().defaultBlockState().is(FlammableBlocks.NOT_FLAMMABLE)
                || entry.result().is(ItemTags.NON_FLAMMABLE_WOOD)
                || entry.result().has(DataComponents.FIRE_RESISTANT);
    }

    /** 재료 칸의 후보 중 하나라도 탈 수 있는가 (불에 타는 블록, 레시피로 찾은 블록, 화로 연료). */
    private static boolean burnable(Ingredient ingredient, Set<Block> found) {
        for (ItemStack stack : ingredient.getItems()) {
            if (stack.is(NOT_FLAMMABLE_MATERIALS)) {
                continue;
            }
            if (stack.getItem() instanceof BlockItem blockItem) {
                Block block = blockItem.getBlock();
                if (FlammableBlocks.isBaseFlammable(block) || found.contains(block)) {
                    return true;
                }
            }
            if (stack.getBurnTime(null) > 0) {
                return true;
            }
        }
        return false;
    }

    private static Map<Block, DerivedBlock> findDerived(List<Entry> entries) {
        Map<Block, DerivedBlock> derived = new HashMap<>();
        double small = smallVolume;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Entry entry : entries) {
                Block block = entry.block();
                BlockState state = block.defaultBlockState();
                if (derived.containsKey(block) || BlockChains.lookup(state) != BlockChains.NONE
                        || state.is(NOT_DERIVED)) {
                    continue;
                }
                // 이끼 낀 블록이면 짝 블록(mossy_ 를 뺀 이름)이 있을 때만 이끼 사슬 재료도 받는다
                Block counterpart = mossyCounterpart(block);
                // 재료 블록별 개수. 같으면 레시피에 먼저 나온 것
                Map<Block, Integer> counts = new LinkedHashMap<>();
                for (Ingredient ingredient : entry.ingredients()) {
                    Block material = material(ingredient, derived, counterpart != null);
                    if (material != null) {
                        counts.merge(material, 1, Integer::sum);
                    }
                }
                Block best = null;
                int bestCount = 0;
                for (Map.Entry<Block, Integer> count : counts.entrySet()) {
                    if (count.getValue() > bestCount) {
                        best = count.getKey();
                        bestCount = count.getValue();
                    }
                }
                if (best == null) {
                    continue;
                }
                int code = BlockChains.lookup(best.defaultBlockState());
                boolean moss = BlockChains.chains().get(code >> 8).mode() == ChainMode.TOP;
                derived.put(block, moss ? new DerivedBlock(best, false, counterpart)
                        : new DerivedBlock(best, volume(state) < small, null));
                changed = true;
            }
        }
        return derived;
    }

    /**
     * 재료 칸의 후보 중 녹는 사슬(EXPOSED)의 블록, allowTop 이면 맨 위·노출 사슬(TOP, 이끼)의 블록도.
     * 레시피로 만든 블록이면 그 재료 블록. 없으면 null.
     */
    private static Block material(Ingredient ingredient, Map<Block, DerivedBlock> derived, boolean allowTop) {
        List<BlockChain> chains = BlockChains.chains();
        for (ItemStack stack : ingredient.getItems()) {
            if (!(stack.getItem() instanceof BlockItem blockItem)) {
                continue;
            }
            Block block = blockItem.getBlock();
            int code = BlockChains.lookup(block.defaultBlockState());
            if (code != BlockChains.NONE) {
                BlockChain chain = chains.get(code >> 8);
                boolean usable = chain.mode() == ChainMode.EXPOSED || (allowTop && chain.mode() == ChainMode.TOP);
                if (usable && (code & 0xFF) < chain.last()) {
                    return block;
                }
                continue;
            }
            DerivedBlock from = derived.get(block);
            if (from != null && (allowTop || from.counterpart() == null)) {
                return from.material();
            }
        }
        return null;
    }

    /** 이름에 mossy_ 가 든 블록의 짝 블록 (같은 이름공간에서 mossy_ 를 뺀 이름). 없으면 null. */
    private static Block mossyCounterpart(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (!id.getPath().contains("mossy_")) {
            return null;
        }
        ResourceLocation plain = ResourceLocation.tryBuild(id.getNamespace(), id.getPath().replace("mossy_", ""));
        if (plain == null) {
            return null;
        }
        Block other = BuiltInRegistries.BLOCK.getOptional(plain).orElse(null);
        return other == null || other == block || other.defaultBlockState().isAir() ? null : other;
    }

    /** 기본 상태의 모양 부피 (꽉 찬 블록 = 1). 계산할 수 없으면 1. */
    private static double volume(BlockState state) {
        try {
            double volume = 0;
            for (AABB box : state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()) {
                volume += box.getXsize() * box.getYsize() * box.getZsize();
            }
            return volume;
        } catch (RuntimeException e) {
            return 1;
        }
    }
}
