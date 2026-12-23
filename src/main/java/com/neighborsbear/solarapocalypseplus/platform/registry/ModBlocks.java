package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DefaultChains;
import com.neighborsbear.solarapocalypseplus.world.block.AshBlock;
import com.neighborsbear.solarapocalypseplus.world.block.CrushedDirtBlock;
import com.neighborsbear.solarapocalypseplus.world.block.GravityMeterBlock;
import com.neighborsbear.solarapocalypseplus.world.block.HeatGlassBlock;
import com.neighborsbear.solarapocalypseplus.world.block.HeatGlassPaneBlock;
import com.neighborsbear.solarapocalypseplus.world.block.ObsidianMagmaBlock;
import com.neighborsbear.solarapocalypseplus.world.block.QuicklimeBlock;
import com.neighborsbear.solarapocalypseplus.world.block.RelayFlameBlock;
import com.neighborsbear.solarapocalypseplus.world.block.SolarCollectorBlock;
import com.neighborsbear.solarapocalypseplus.world.block.StellarStabilizerBlock;
import com.neighborsbear.solarapocalypseplus.world.block.TerracottaPowderBlock;
import com.neighborsbear.solarapocalypseplus.world.block.SteamBlock;
import com.neighborsbear.solarapocalypseplus.world.block.SunObserverBlock;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<Block, Block> CRUSHED_DIRT = BLOCKS.register("crushed_dirt", CrushedDirtBlock::new);
    public static final DeferredHolder<Block, Block> ASH = BLOCKS.register("ash", AshBlock::new);
    public static final DeferredHolder<Block, Block> WITHERED_LEAVES = BLOCKS.register("withered_leaves", WitheredLeavesBlock::new);
    /** 증기: 물이 증발한 자리의 보이지 않는 블록. 아이템 없음 */
    public static final DeferredHolder<Block, Block> STEAM = BLOCKS.register("steam", SteamBlock::new);

    /** 돌 종류별 조약돌: 암석 사슬의 돌 → 조약돌 칸. 성질은 조약돌과 같다. */
    public static final DeferredHolder<Block, Block> COBBLED_GRANITE = cobbled("cobbled_granite");
    public static final DeferredHolder<Block, Block> COBBLED_DIORITE = cobbled("cobbled_diorite");
    public static final DeferredHolder<Block, Block> COBBLED_ANDESITE = cobbled("cobbled_andesite");
    public static final DeferredHolder<Block, Block> COBBLED_TUFF = cobbled("cobbled_tuff");
    public static final DeferredHolder<Block, Block> COBBLED_BASALT = cobbled("cobbled_basalt");

    /** 생석회: 탄산염 사슬(방해석·점적석)의 결과. 떨어지는 하얀 가루 */
    public static final DeferredHolder<Block, Block> QUICKLIME = BLOCKS.register("quicklime", QuicklimeBlock::new);
    /** 흑요석 마그마 블록: 흑요석 사슬의 균열 칸 */
    public static final DeferredHolder<Block, Block> OBSIDIAN_MAGMA = BLOCKS.register("obsidian_magma", ObsidianMagmaBlock::new);

    /** 부서진 테라코타: 점토 사슬의 테라코타 다음 칸. 성질은 테라코타와 같다. */
    public static final DeferredHolder<Block, Block> BROKEN_TERRACOTTA = BLOCKS.register("broken_terracotta",
            () -> new Block(BlockBehaviour.Properties.ofLegacyCopy(Blocks.TERRACOTTA)));
    /** 테라코타 가루: 점토 사슬의 마지막 칸 전. 떨어지는 가루 */
    public static final DeferredHolder<Block, Block> TERRACOTTA_POWDER = BLOCKS.register("terracotta_powder",
            () -> new TerracottaPowderBlock());
    /** 부서진 색 테라코타: 색 테라코타 사슬의 1칸. 키는 색 이름 (DefaultChains.TERRACOTTA_COLORS 순서). */
    public static final Map<String, DeferredHolder<Block, Block>> BROKEN_COLORED_TERRACOTTA = new LinkedHashMap<>();
    /** 색 테라코타 가루: 색 테라코타 사슬의 2칸. */
    public static final Map<String, DeferredHolder<Block, Block>> COLORED_TERRACOTTA_POWDER = new LinkedHashMap<>();

    static {
        for (String color : DefaultChains.TERRACOTTA_COLORS) {
            ResourceLocation vanilla = ResourceLocation.fromNamespaceAndPath("minecraft", color + "_terracotta");
            BROKEN_COLORED_TERRACOTTA.put(color, BLOCKS.register("broken_" + color + "_terracotta",
                    () -> new Block(BlockBehaviour.Properties.ofLegacyCopy(BuiltInRegistries.BLOCK.get(vanilla)))));
            COLORED_TERRACOTTA_POWDER.put(color, BLOCKS.register(color + "_terracotta_powder",
                    () -> new TerracottaPowderBlock(BuiltInRegistries.BLOCK.get(vanilla).defaultMapColor())));
        }
    }

    /** 성화대: 높이 2칸의 공용 리스폰 블록. 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> RELAY_FLAME = BLOCKS.register("relay_flame", RelayFlameBlock::new);

    /** 차열 유리: 하늘빛을 1 줄여 그 아래를 하늘 노출로 치지 않는다. 지붕이면 온실 효과 (태그 sun_shields). */
    public static final DeferredHolder<Block, Block> HEAT_GLASS = BLOCKS.register("heat_glass",
            () -> new HeatGlassBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.GLASS)));
    public static final DeferredHolder<Block, Block> HEAT_GLASS_PANE = BLOCKS.register("heat_glass_pane",
            () -> new HeatGlassPaneBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.GLASS_PANE)));

    /** 메테오 블록: 장식 블록. 가까이 있으면 웅크려도 피해 (태그 heat/scorching, MeteorHeat). 녹지 않는다. */
    public static final DeferredHolder<Block, Block> METEOR_BLOCK = BLOCKS.register("meteor_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops()
                    .strength(30.0f, 1200.0f).sound(SoundType.ANCIENT_DEBRIS).lightLevel(state -> 3)
                    // 바닐라 마그마 블록처럼 어두운 곳에서도 그림이 밝게 보인다
                    .hasPostProcess((state, level, pos) -> true).emissiveRendering((state, level, pos) -> true)
                    .isValidSpawn((state, level, pos, type) -> type.fireImmune())));
    /** 이리듐 광석: 네더라이트 곡괭이 이상. 다이아몬드처럼 이리듐이 바로 나온다. 녹지 않는다. */
    public static final DeferredHolder<Block, Block> IRIDIUM_ORE = BLOCKS.register("iridium_ore",
            () -> new DropExperienceBlock(UniformInt.of(4, 8), BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops().strength(50.0f, 1200.0f).sound(SoundType.ANCIENT_DEBRIS)));

    /** 고밀도 금속: 엔딩 재료(내열 합금) 사슬의 첫 칸. 철 곡괭이 이상 (needs_iron_tool). 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> HIGH_DENSITY_METAL = BLOCKS.register("high_density_metal",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                    .strength(6.0f, 10.0f).requiresCorrectToolForDrops()));
    /** 레드스톤 코팅 금속: 내열 합금 사슬의 둘째 칸. 철 곡괭이 이상. */
    public static final DeferredHolder<Block, Block> REDSTONE_COATED_METAL = BLOCKS.register("redstone_coated_metal",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                    .strength(7.0f, 15.0f).requiresCorrectToolForDrops()));
    /** 고강도 내열 금속: 내열 합금 사슬의 마지막 칸. 다이아몬드 곡괭이 이상, 피스톤으로 밀리지 않는다. */
    public static final DeferredHolder<Block, Block> HEAT_RESISTANT_HIGH_STRENGTH_METAL = BLOCKS.register(
            "heat_resistant_high_strength_metal",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                    .strength(10.0f, 1200.0f).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));

    /** 태양 관측기 (22-2): 해 뜰 때부터 질 때까지 태양을 추적해 태양 좌표를 만든다. 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> SUN_OBSERVER = BLOCKS.register("sun_observer", SunObserverBlock::new);
    /** 중력 측정기 (22-3): 오버월드 최심층에서 지구 좌표를 만든다. 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> GRAVITY_METER = BLOCKS.register("gravity_meter", GravityMeterBlock::new);
    /** 태양 집열기 (22-4): 낮 동안 태양 전지를 충전한다. 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> SOLAR_COLLECTOR = BLOCKS.register("solar_collector",
            SolarCollectorBlock::new);
    /** 항성 안정화 장치 (22-5): 오버월드 밖에서 충전을 마치면 복원 상태가 된다. 타거나 녹지 않는다. */
    public static final DeferredHolder<Block, Block> STELLAR_STABILIZER = BLOCKS.register("stellar_stabilizer",
            StellarStabilizerBlock::new);

    private static DeferredHolder<Block, Block> cobbled(String name) {
        return BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.ofLegacyCopy(Blocks.COBBLESTONE)));
    }

    private ModBlocks() {
    }
}