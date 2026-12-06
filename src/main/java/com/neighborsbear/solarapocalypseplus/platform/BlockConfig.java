package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DefaultRules;
import com.neighborsbear.solarapocalypseplus.core.RuleCondition;
import com.neighborsbear.solarapocalypseplus.core.RuleDef;
import com.neighborsbear.solarapocalypseplus.core.RuleTiming;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockRule;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockRules;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** server config 의 [blocks] 묶음. 블록 규칙이 늘어나도 이 파일만 바뀐다. */
public final class BlockConfig {
    private static final String NEVER = "never";

    public final ForgeConfigSpec.BooleanValue enabled;
    public final ForgeConfigSpec.IntValue radius;
    public final ForgeConfigSpec.IntValue samplesPerSection;
    public final ForgeConfigSpec.IntValue instantSamplesPerSection;
    public final ForgeConfigSpec.DoubleValue speedMultiplier;
    public final ForgeConfigSpec.IntValue[] minY = new ForgeConfigSpec.IntValue[Stage.values().length];
    private final List<RuleValues> rules = new ArrayList<>();

    BlockConfig(ForgeConfigSpec.Builder builder) {
        builder.comment("Block transformation (overworld only).",
                "Every tick, random positions are checked in loaded chunks around each player.");
        builder.push("blocks");
        enabled = builder.define("enabled", true);
        radius = builder.comment("Chunks around each player that are processed. 0 = the server view distance.")
                .defineInRange("radius", 0, 0, 64);
        samplesPerSection = builder.comment("Random positions checked per 16x16x16 section per tick.")
                .defineInRange("samplesPerSection", 1, 1, 64);
        instantSamplesPerSection = builder
                .comment("Extra positions checked per section per tick for rules in their instant phase.")
                .defineInRange("instantSamplesPerSection", 5, 0, 64);
        speedMultiplier = builder.comment("Multiplies every chance below (except instant). Use a high value for testing.")
                .defineInRange("speedMultiplier", 1.0, 0.0, 1000.0);

        builder.comment("Blocks only change at or above this Y in each stage. " + BlockSampler.OFF + " = no change.");
        builder.push("minY");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            minY[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_MIN_Y[i], -2048, BlockSampler.OFF);
        }
        builder.pop();

        builder.comment("Rules. Target blocks of each rule are the block tag #solarapocalypseplus:rules/<rule id>.",
                "Each rule goes through three phases:",
                "  startStage:   (1) only blocks matching 'condition' change, with 'chance'.",
                "  freeStage:    (2) any block changes; chance rises from freeChance to freeMaxChance",
                "                    until instantStage begins.",
                "  instantStage: (3) blocks change as soon as they are found, and new chunks are",
                "                    generated without them.",
                "Stages: grace, stage_1, stage_2, stage_3, stage_4, last, doom. 'never' disables a phase.",
                "condition: SKY = sky visible above, EXPOSED = touching air or lava.",
                "result: block id, e.g. minecraft:dirt. Use minecraft:air to remove.");
        builder.push("rules");
        for (RuleDef def : DefaultRules.ALL) {
            builder.push(def.id());
            rules.add(new RuleValues(builder, def));
            builder.pop();
        }
        builder.pop();
        builder.pop();
    }

    void apply() {
        int[] stageMinY = new int[minY.length];
        for (int i = 0; i < minY.length; i++) {
            stageMinY[i] = minY[i].get();
        }
        BlockSampler.configure(enabled.get(), radius.get(), samplesPerSection.get(),
                instantSamplesPerSection.get(), speedMultiplier.get(), stageMinY);

        List<BlockRule> built = new ArrayList<>();
        for (RuleValues values : rules) {
            BlockRule rule = values.build(built.size());
            if (rule != null) {
                built.add(rule);
            }
        }
        BlockRules.configure(built);
    }

    private static boolean isStage(Object value, boolean allowNever) {
        return value instanceof String s && (Stage.byId(s).isPresent() || (allowNever && s.equals(NEVER)));
    }

    private static Stage stageOrNull(String value) {
        return value.equals(NEVER) ? null : Stage.byId(value).orElseThrow(
                () -> new IllegalArgumentException("unknown stage '" + value + "'"));
    }

    private static final class RuleValues {
        private final String id;
        private final ForgeConfigSpec.ConfigValue<String> result;
        private final ForgeConfigSpec.EnumValue<RuleCondition> condition;
        private final ForgeConfigSpec.ConfigValue<String> startStage;
        private final ForgeConfigSpec.ConfigValue<String> freeStage;
        private final ForgeConfigSpec.ConfigValue<String> instantStage;
        private final ForgeConfigSpec.DoubleValue chance;
        private final ForgeConfigSpec.DoubleValue freeChance;
        private final ForgeConfigSpec.DoubleValue freeMaxChance;

        RuleValues(ForgeConfigSpec.Builder builder, RuleDef def) {
            id = def.id();
            result = builder.define("result", def.result(),
                    value -> value instanceof String s && ResourceLocation.tryParse(s) != null);
            condition = builder.defineEnum("condition", def.condition());
            startStage = builder.define("startStage", def.start().id(), value -> isStage(value, false));
            freeStage = builder.define("freeStage", def.free() == null ? NEVER : def.free().id(),
                    value -> isStage(value, true));
            instantStage = builder.define("instantStage", def.instant() == null ? NEVER : def.instant().id(),
                    value -> isStage(value, true));
            chance = builder.defineInRange("chance", def.chance(), 0.0, 1.0);
            freeChance = builder.defineInRange("freeChance", def.freeChance(), 0.0, 1.0);
            freeMaxChance = builder.defineInRange("freeMaxChance", def.freeMaxChance(), 0.0, 1.0);
        }

        BlockRule build(int index) {
            try {
                ResourceLocation location = ResourceLocation.tryParse(result.get());
                Block block = location == null ? null : BuiltInRegistries.BLOCK.getOptional(location).orElse(null);
                if (block == null) {
                    throw new IllegalArgumentException("unknown result block '" + result.get() + "'");
                }
                Stage start = Stage.byId(startStage.get()).orElseThrow(
                        () -> new IllegalArgumentException("unknown startStage '" + startStage.get() + "'"));
                RuleTiming timing = new RuleTiming(start, stageOrNull(freeStage.get()), stageOrNull(instantStage.get()),
                        chance.get(), freeChance.get(), freeMaxChance.get());
                TagKey<Block> tag = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("rules/" + id));
                return new BlockRule(index, id, tag, block.defaultBlockState(), condition.get(), timing);
            } catch (IllegalArgumentException e) {
                SolarApocalypsePlus.LOGGER.warn("Block rule '{}' disabled: {}", id, e.getMessage());
                return null;
            }
        }
    }
}