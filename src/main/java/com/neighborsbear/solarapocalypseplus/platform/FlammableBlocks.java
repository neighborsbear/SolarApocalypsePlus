package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/**
 * 탈 것 같은데 바닐라 불 번짐 표에 없는 블록을 표에 넣는다 (불이 번지고 태워 없앤다).
 * 대상: 용암에 불붙는 블록(ignitedByLava, 제작대·상자·문·표지판·현수막 등)인데 표에 없는 것 + #heat/flammable.
 * 레시피에 탈 수 있는 재료가 든 블록(RecipeScan, 14-4)도 넣는다. #heat/not_flammable 은 제외. 바닐라의 표 추가 함수(FireBlock#setFlammable)가 비공개라 Forge 리플렉션으로 부른다.
 * 서버 스레드에서만 적용한다 (불 번짐 표는 서버 틱에서 읽힌다).
 */
public final class FlammableBlocks {
    public static final TagKey<Block> FLAMMABLE = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("heat/flammable"));
    public static final TagKey<Block> NOT_FLAMMABLE = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("heat/not_flammable"));
    public static final int DEFAULT_IGNITE_ODDS = 5;
    public static final int DEFAULT_BURN_ODDS = 20;

    /** 이 모드가 표에 넣은 블록 (다시 적용할 때 값 갱신·제외 처리용). 서버 스레드 전용. */
    private static final Set<Block> ADDED = new HashSet<>();
    /** 레시피로 찾은 블록 (RecipeScan). 서버 스레드 전용. */
    private static Set<Block> recipeBlocks = Set.of();
    private static volatile int igniteOdds = DEFAULT_IGNITE_ODDS;
    private static volatile int burnOdds = DEFAULT_BURN_ODDS;
    private static volatile boolean dirty;
    private static Method setFlammable;
    private static boolean failed;

    private FlammableBlocks() {
    }

    /** 설정 값. 어느 스레드에서도 호출 가능하며, 다음 서버 틱에 적용된다. */
    public static void configure(int ignite, int burn) {
        igniteOdds = ignite;
        burnOdds = burn;
        dirty = true;
    }

    /** 레시피로 찾은 블록을 바꾼다. 서버 스레드에서 호출하고, 이어서 apply() 를 부른다. */
    public static void setRecipeBlocks(Set<Block> blocks) {
        recipeBlocks = Set.copyOf(blocks);
    }

    /**
     * 레시피 재료 판정용: 레시피와 상관없이 탈 수 있는 블록인가.
     * 바닐라 불 번짐 표에 원래 있거나, 용암에 불붙거나, #heat/flammable. #heat/not_flammable 은 아니다.
     * 이 모드가 표에 넣은 블록은 그 이유(태그·용암)로만 본다 (지난번 레시피 결과가 남지 않게). 서버 스레드 전용.
     */
    public static boolean isBaseFlammable(Block block) {
        BlockState state = block.defaultBlockState();
        if (state.is(NOT_FLAMMABLE)) {
            return false;
        }
        if (state.is(FLAMMABLE) || state.ignitedByLava()) {
            return true;
        }
        return !ADDED.contains(block) && ((FireBlock) Blocks.FIRE).getBurnOdds(state) > 0;
    }

    /** 서버 틱에서 호출: 설정이 바뀌었으면 다시 적용. */
    public static void applyIfDirty() {
        if (dirty) {
            apply();
        }
    }

    /** 서버 스레드에서 태그가 로드될 때와 설정이 바뀐 뒤 호출. */
    public static void apply() {
        dirty = false;
        Method method = method();
        if (method == null) {
            return;
        }
        FireBlock fire = (FireBlock) Blocks.FIRE;
        int ignite = igniteOdds;
        int burn = burnOdds;
        int count = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            boolean want = !state.is(NOT_FLAMMABLE)
                    && (state.is(FLAMMABLE) || state.ignitedByLava() || recipeBlocks.contains(block));
            if (want && (ADDED.contains(block) || fire.getBurnOdds(state) == 0)) {
                if (call(method, fire, block, ignite, burn)) {
                    ADDED.add(block);
                    count++;
                }
            } else if (!want && ADDED.remove(block)) {
                // 태그에서 빠졌으면 표에서도 뺀다 (0 = 타지 않음)
                call(method, fire, block, 0, 0);
            }
        }
        SolarApocalypsePlus.LOGGER.info("Made {} blocks flammable (ignite {}, burn {})", count, ignite, burn);
    }

    private static boolean call(Method method, FireBlock fire, Block block, int ignite, int burn) {
        try {
            method.invoke(fire, block, ignite, burn);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            SolarApocalypsePlus.LOGGER.warn("Could not make {} flammable: {}", BuiltInRegistries.BLOCK.getKey(block),
                    e.toString());
            return false;
        }
    }

    private static Method method() {
        if (setFlammable == null && !failed) {
            try {
                // FireBlock#setFlammable(Block, int igniteOdds, int burnOdds) 의 SRG 이름
                setFlammable = ObfuscationReflectionHelper.findMethod(FireBlock.class, "m_53444_",
                        Block.class, int.class, int.class);
            } catch (RuntimeException e) {
                failed = true;
                SolarApocalypsePlus.LOGGER.warn("FireBlock#setFlammable not found, extra flammable blocks disabled: {}",
                        e.toString());
            }
        }
        return setFlammable;
    }
}
