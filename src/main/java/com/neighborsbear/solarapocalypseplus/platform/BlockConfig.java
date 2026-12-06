package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.ChainDef;
import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.DefaultChains;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** server config 의 [blocks] 묶음. 사슬이 늘어나도 이 파일만 바뀐다. */
public final class BlockConfig {
    private static final int STAGES = Stage.values().length;

    public final ForgeConfigSpec.BooleanValue enabled;
    public final ForgeConfigSpec.IntValue radius;
    public final ForgeConfigSpec.IntValue floorSamplesPerSection;
    public final ForgeConfigSpec.DoubleValue speedMultiplier;
    public final ForgeConfigSpec.IntValue[] minY = new ForgeConfigSpec.IntValue[STAGES];
    public final ForgeConfigSpec.DoubleValue witheredLeavesIgnitionChance;
    public final ForgeConfigSpec.IntValue witheredLeavesBurnTime;
    private final List<ChainValues> chains = new ArrayList<>();

    BlockConfig(ForgeConfigSpec.Builder builder) {
        builder.comment("Block transformation (overworld only), in loaded chunks around each player.");
        builder.push("blocks");
        enabled = builder.define("enabled", true);
        radius = builder.comment("Chunks around each player that are processed. 0 = the server view distance.")
                .defineInRange("radius", 0, 0, 64);
        floorSamplesPerSection = builder
                .comment("Positions checked per 16x16x16 section per tick to raise blocks to the stage's floor.")
                .defineInRange("floorSamplesPerSection", 5, 0, 64);
        speedMultiplier = builder
                .comment("Multiplies step and jump chances (not floors). Use a high value for testing.")
                .defineInRange("speedMultiplier", 1.0, 0.0, 1000.0);

        builder.comment("Blocks only change at or above this Y in each stage. " + BlockSampler.OFF + " = no change.");
        builder.push("minY");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            minY[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_MIN_Y[i], -2048, BlockSampler.OFF);
        }
        builder.pop();

        builder.push("witheredLeaves");
        witheredLeavesIgnitionChance = builder
                .comment("Chance per random tick that withered leaves set fire to an empty block next to them, in every stage.",
                        "Not in rain or when waterlogged, and not when the doFireTick game rule is off.")
                .defineInRange("ignitionChance", WitheredLeavesBlock.DEFAULT_IGNITION_CHANCE, 0.0, 1.0);
        witheredLeavesBurnTime = builder
                .comment("Furnace fuel time in ticks (200 = smelts one item). 0 = not a fuel.")
                .defineInRange("burnTime", WitheredLeavesBlock.DEFAULT_BURN_TIME, 0, 32000);
        builder.pop();

        builder.comment("Block chains. Blocks at position i are the block tag #solarapocalypseplus:chains/<chain id>/<i>.",
                "results: block for each position. The last one is usually minecraft:air (removed).",
                "mode: SURFACE = the top block of random columns (leaves ignored, not under water).",
                "      TOP = the top block of random columns, including leaves, grass and flowers.",
                "Per stage:",
                "  floor:        blocks before this position are raised to it immediately. -1 = none.",
                "  step:         list; step[i] = chance to move from position i to i+1 each time a block is checked.",
                "  jump:         chance to move 2 positions at once.",
                "  chunkAdvance: positions advanced when a new chunk is generated.",
                "  columns:      columns checked per chunk per tick (SURFACE and TOP chains).");
        builder.push("chains");
        for (ChainDef def : DefaultChains.ALL) {
            builder.push(def.id());
            chains.add(new ChainValues(builder, def));
            builder.pop();
        }
        builder.pop();
        builder.pop();
    }

    void apply() {
        int[] stageMinY = new int[STAGES];
        for (int i = 0; i < STAGES; i++) {
            stageMinY[i] = minY[i].get();
        }
        BlockSampler.configure(enabled.get(), radius.get(), floorSamplesPerSection.get(), speedMultiplier.get(), stageMinY);
        WitheredLeavesBlock.configure(witheredLeavesIgnitionChance.get(), witheredLeavesBurnTime.get());

        List<BlockChain> built = new ArrayList<>();
        for (ChainValues values : chains) {
            BlockChain chain = values.build(built.size());
            if (chain != null) {
                built.add(chain);
            }
        }
        BlockChains.configure(built);
    }

    private static boolean isChance(Object value) {
        return value instanceof Number n && n.doubleValue() >= 0.0 && n.doubleValue() <= 1.0;
    }

    private static List<Double> toList(double[] values) {
        List<Double> list = new ArrayList<>();
        for (double v : values) {
            list.add(v);
        }
        return list;
    }

    private static final class ChainValues {
        private final String id;
        private final ForgeConfigSpec.ConfigValue<List<? extends String>> results;
        private final ForgeConfigSpec.EnumValue<ChainMode> mode;
        private final ForgeConfigSpec.IntValue[] floor = new ForgeConfigSpec.IntValue[STAGES];
        @SuppressWarnings("unchecked")
        private final ForgeConfigSpec.ConfigValue<List<? extends Number>>[] step = new ForgeConfigSpec.ConfigValue[STAGES];
        private final ForgeConfigSpec.DoubleValue[] jump = new ForgeConfigSpec.DoubleValue[STAGES];
        private final ForgeConfigSpec.IntValue[] chunkAdvance = new ForgeConfigSpec.IntValue[STAGES];
        private final ForgeConfigSpec.IntValue[] columns = new ForgeConfigSpec.IntValue[STAGES];

        ChainValues(ForgeConfigSpec.Builder builder, ChainDef def) {
            id = def.id();
            results = builder.defineList("results", def.results(),
                    value -> value instanceof String s && ResourceLocation.tryParse(s) != null);
            mode = builder.defineEnum("mode", def.mode());
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                builder.push(stage.id());
                floor[i] = builder.defineInRange("floor", def.floor()[i], -1, 32);
                step[i] = builder.defineList("step", toList(def.step()[i]), BlockConfig::isChance);
                jump[i] = builder.defineInRange("jump", def.jump()[i], 0.0, 1.0);
                chunkAdvance[i] = builder.defineInRange("chunkAdvance", def.chunkAdvance()[i], 0, 32);
                columns[i] = builder.defineInRange("columns", def.columns()[i], 0, 256);
                builder.pop();
            }
        }

        @SuppressWarnings("unchecked")
        BlockChain build(int index) {
            try {
                List<? extends String> ids = results.get();
                if (ids.size() < 2) {
                    throw new IllegalArgumentException("results needs at least 2 blocks");
                }
                BlockState[] states = new BlockState[ids.size()];
                for (int i = 0; i < ids.size(); i++) {
                    ResourceLocation location = ResourceLocation.tryParse(ids.get(i));
                    Block block = location == null ? null : BuiltInRegistries.BLOCK.getOptional(location).orElse(null);
                    if (block == null) {
                        throw new IllegalArgumentException("unknown block '" + ids.get(i) + "'");
                    }
                    states[i] = block.defaultBlockState();
                }
                int last = states.length - 1;
                TagKey<Block>[] tags = new TagKey[last];
                for (int i = 0; i < last; i++) {
                    tags[i] = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("chains/" + id + "/" + i));
                }

                int[] floors = new int[STAGES];
                double[][] steps = new double[STAGES][last];
                double[] jumps = new double[STAGES];
                int[] advances = new int[STAGES];
                int[] cols = new int[STAGES];
                for (int s = 0; s < STAGES; s++) {
                    floors[s] = Math.min(floor[s].get(), last);
                    List<? extends Number> list = step[s].get();
                    for (int p = 0; p < last; p++) {
                        steps[s][p] = p < list.size() ? list.get(p).doubleValue() : 0.0;
                    }
                    jumps[s] = jump[s].get();
                    advances[s] = chunkAdvance[s].get();
                    cols[s] = columns[s].get();
                }
                return new BlockChain(index, id, mode.get(), tags, states, floors, steps, jumps, advances, cols);
            } catch (IllegalArgumentException e) {
                SolarApocalypsePlus.LOGGER.warn("Block chain '{}' disabled: {}", id, e.getMessage());
                return null;
            }
        }
    }
}