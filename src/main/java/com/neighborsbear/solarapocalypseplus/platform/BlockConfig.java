package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.BlockWorkMode;
import com.neighborsbear.solarapocalypseplus.core.ChainDef;
import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.DefaultChains;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BurnAway;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.SteamPuffs;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import com.neighborsbear.solarapocalypseplus.world.blocks.WorkBudget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** server config 의 [blocks] 묶음. 사슬이 늘어나도 이 파일만 바뀐다. */
public final class BlockConfig {
    private static final int STAGES = Stage.values().length;

    public final ForgeConfigSpec.BooleanValue enabled;
    public final ForgeConfigSpec.IntValue radius;
    public final ForgeConfigSpec.DoubleValue[] floorSamples = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue speedMultiplier;
    public final ForgeConfigSpec.IntValue[] minY = new ForgeConfigSpec.IntValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] exposedSamples = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.IntValue exposedMinSkyLight;
    public final ForgeConfigSpec.BooleanValue rockMelting;
    public final ForgeConfigSpec.IntValue extraIgniteOdds;
    public final ForgeConfigSpec.IntValue extraBurnOdds;
    public final ForgeConfigSpec.BooleanValue recipeFlammable;
    public final ForgeConfigSpec.BooleanValue recipeMelting;
    public final ForgeConfigSpec.DoubleValue smallShapeVolume;
    public final ForgeConfigSpec.BooleanValue[] meltSkyOnly = new ForgeConfigSpec.BooleanValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] meltNeighborBonus = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] neighborBonus = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] gravelChance = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.ConfigValue<List<? extends String>> gravelChains;
    public final ForgeConfigSpec.ConfigValue<String> gravelResult;
    public final ForgeConfigSpec.DoubleValue[] skyIgnition = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] burnInSunChance = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] infestedChance = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.DoubleValue[] witheredLeavesIgnition = new ForgeConfigSpec.DoubleValue[STAGES];
    public final ForgeConfigSpec.IntValue witheredLeavesBurnTime;
    /** [크기 1, 3, 5][단계] 증발 확률 */
    public final ForgeConfigSpec.DoubleValue[][] waterEvaporation =
            new ForgeConfigSpec.DoubleValue[WaterEvaporation.CLUMPS.length][STAGES];
    public final ForgeConfigSpec.DoubleValue waterHeightBonus;
    public final ForgeConfigSpec.BooleanValue waterLimitPerTick;
    public final ForgeConfigSpec.IntValue waterMaxPending;
    public final ForgeConfigSpec.IntValue waterTransitionMaxPerTick;
    public final ForgeConfigSpec.IntValue transitionSeconds;
    public final ForgeConfigSpec.DoubleValue chunkAdvanceThreshold;
    public final ForgeConfigSpec.EnumValue<Stage> chunkBurnStage;
    public final ForgeConfigSpec.BooleanValue chunkCatchUp;
    public final ForgeConfigSpec.IntValue chunkCatchUpMaxStay;
    public final ForgeConfigSpec.EnumValue<Stage> burnAwayStage;
    public final ForgeConfigSpec.IntValue burnAwayMaxBlocks;
    public final ForgeConfigSpec.EnumValue<BlockWorkMode> blockWorkMode;
    public final ForgeConfigSpec.DoubleValue spareTimeShare;
    public final ForgeConfigSpec.IntValue minMillisPerTick;
    public final ForgeConfigSpec.IntValue maxMillisPerTick;
    public final ForgeConfigSpec.DoubleValue transitionStartRatio;
    public final ForgeConfigSpec.IntValue[] waterColumns = new ForgeConfigSpec.IntValue[STAGES];
    public final ForgeConfigSpec.IntValue[] waterMinY = new ForgeConfigSpec.IntValue[STAGES];
    public final ForgeConfigSpec.BooleanValue[] waterLate = new ForgeConfigSpec.BooleanValue[STAGES];
    public final ForgeConfigSpec.IntValue waterMaxPerTick;
    public final ForgeConfigSpec.IntValue sunlightMinSkyLight;
    public final ForgeConfigSpec.IntValue[] waterInstantMinY = new ForgeConfigSpec.IntValue[STAGES];
    public final ForgeConfigSpec.BooleanValue[] waterFlowingInstant = new ForgeConfigSpec.BooleanValue[STAGES];
    public final ForgeConfigSpec.BooleanValue[] waterSunlitSweep = new ForgeConfigSpec.BooleanValue[STAGES];
    public final ForgeConfigSpec.IntValue waterSweepInterval;
    public final ForgeConfigSpec.IntValue steamPuffsPerChunk;
    public final ForgeConfigSpec.BooleanValue[] waterFloatingInstant = new ForgeConfigSpec.BooleanValue[STAGES];
    public final ForgeConfigSpec.BooleanValue stopInfiniteWater;
    private final List<ChainValues> chains = new ArrayList<>();

    BlockConfig(ForgeConfigSpec.Builder builder) {
        builder.comment("Block transformation (overworld only), in loaded chunks around each player.");
        builder.push("blocks");
        enabled = builder.define("enabled", true);
        radius = builder.comment("Chunks around each player that are processed. 0 = every chunk players can see (view distance + 1).")
                .defineInRange("radius", 0, 0, 64);
        builder.comment("Positions checked per 16x16x16 section per tick to raise blocks to the stage's floor",
                "(also infested blocks), per stage. Fractions are rounded by chance per chunk (5.2 = 5, sometimes 6).");
        builder.push("floorSamples");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            floorSamples[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_FLOOR_SAMPLES[i], 0.0, 64.0);
        }
        builder.pop();
        speedMultiplier = builder
                .comment("Multiplies step, jump and sky ignition chances (not floors). Use a high value for testing.")
                .defineInRange("speedMultiplier", 1.0, 0.0, 1000.0);

        blockWorkMode = builder
                .comment("How much time block work (chains, water evaporation, catching up old chunks) may take each tick.",
                        "The rest is done in later ticks. A tick is 50 ms.",
                        "AUTO: fits this computer. Measures the time the rest of the game takes and uses part of what is left.",
                        "CUSTOM: always maxMillisPerTick.")
                .defineEnum("blockWorkMode", BlockWorkMode.AUTO);
        spareTimeShare = builder
                .comment("AUTO: share of the time left in a tick that block work may use.",
                        "Lower = smoother, blocks change more slowly.")
                .defineInRange("spareTimeShare", 0.5, 0.05, 1.0);
        minMillisPerTick = builder
                .comment("AUTO: block work always gets at least this many milliseconds, so blocks keep changing on slow computers.")
                .defineInRange("minMillisPerTick", 3, 1, 50);
        maxMillisPerTick = builder
                .comment("CUSTOM: milliseconds per tick for block work, shared by all dimensions. 0 = no limit.")
                .defineInRange("maxMillisPerTick", 15, 0, 1000);
        chunkAdvanceThreshold = builder
                .comment("New chunks: each chain block also advances through every position whose step chance",
                        "in the current stage is at least this value (on top of chunkAdvance), so new chunks look",
                        "like the stage. EXPOSED chains still only change blocks touching air. 0 = off.")
                .defineInRange("chunkAdvanceThreshold", BlockChains.DEFAULT_CHUNK_ADVANCE_THRESHOLD, 0.0, 1.0);
        chunkBurnStage = builder
                .comment("From this stage, new chunks are generated with every burnable block above the stage's",
                        "start height already gone (logs, planks, wool and so on, sky or not).")
                .defineEnum("chunkBurnStage", Stage.LAST);
        chunkCatchUp = builder
                .comment("Chunks generated (or last caught up) in an earlier stage get the new chunk treatment of the",
                        "current stage once, when they load or while no player can see them. Chunks in view still",
                        "change gradually.")
                .define("chunkCatchUp", true);
        chunkCatchUpMaxStay = builder
                .comment("chunkCatchUp skips chunks players have spent more than this many seconds near (about 8 chunks),",
                        "so that player builds do not vanish at once. 0 = only chunks nobody has ever been near.")
                .defineInRange("chunkCatchUpMaxStay", 0, 0, 1_000_000);
        burnAwayStage = builder
                .comment("From this stage, a burnable block caught by the sky ignition check does not catch fire:",
                        "it and every burnable block touching it (diagonals too) vanish at once, no items.",
                        "A whole tree, the trees touching it and wooden houses go together. Not below the stage's start height.")
                .defineEnum("burnAwayStage", Stage.LAST);
        burnAwayMaxBlocks = builder
                .comment("Most blocks removed at once by one burn-away. The rest go at the next check. 0 = off.")
                .defineInRange("burnAwayMaxBlocks", BurnAway.DEFAULT_MAX_BLOCKS, 0, 65536);
        transitionSeconds = builder
                .comment("After a stage change (and right after the world loads), block work ramps up over this many seconds",
                        "so that many blocks do not change at once (lag spikes). 0 = off.")
                .defineInRange("transitionSeconds", 30, 0, 3600);
        transitionStartRatio = builder
                .comment("Share of the usual checks (0-1) at the start of the ramp. It rises linearly to 1.")
                .defineInRange("transitionStartRatio", 0.1, 0.0, 1.0);

        builder.comment("Positions checked per 16x16x16 section per tick for TOP chain blocks (leaves, plants, moss)",
                "and burnable blocks that touch sky-lit air (sides and undersides of trees, walls), per stage.",
                "Fractions are rounded by chance per chunk. 0 = off.");
        builder.push("exposedSamples");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            exposedSamples[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_EXPOSED_SAMPLES[i], 0.0, 64.0);
        }
        builder.pop();
        exposedMinSkyLight = builder
                .comment("Minimum sky light (0-15) of the touching air block. Keeps underground farms, caves and indoors safe.")
                .defineInRange("exposedMinSkyLight", 10, 0, 15);

        builder.comment("Blocks that look burnable but are missing from vanilla's fire table get added to it:",
                "blocks that catch fire from lava (crafting tables, chests, doors, signs, banners, ...) plus",
                "#solarapocalypseplus:heat/flammable, minus #solarapocalypseplus:heat/not_flammable. Same values as planks by default.");
        builder.push("extraFlammable");
        extraIgniteOdds = builder
                .comment("How easily fire next to the block catches on it (vanilla planks: 5). 0 = never.")
                .defineInRange("igniteOdds", FlammableBlocks.DEFAULT_IGNITE_ODDS, 0, 300);
        extraBurnOdds = builder
                .comment("How fast fire burns the block away (vanilla planks: 20). 0 = never.")
                .defineInRange("burnOdds", FlammableBlocks.DEFAULT_BURN_ODDS, 0, 300);
        recipeFlammable = builder
                .comment("Also add blocks whose crafting or stonecutting recipe has a burnable ingredient (burnable block,",
                        "furnace fuel, #heat/flammable), following recipes that use those blocks in turn. Recipes of other mods too.",
                        "Not: #heat/not_flammable, #minecraft:non_flammable_wood, fire-resistant items.",
                        "Ingredients in #solarapocalypseplus:heat/not_flammable_materials (blaze rods, lava buckets) do not count.")
                .define("recipeFlammable", true);
        builder.pop();

        builder.comment("Blocks crafted or stonecut from a melting chain block (stone kinds, obsidian, calcite, clay, bricks...)",
                "count as that block's chain step and turn, with the same chance, into what that block would become",
                "(cobblestone stairs, furnace -> magma; stone stairs -> cobblestone). When several, the ingredient used most.",
                "Small blocks vanish instead. Mossy stairs, slabs, walls... lose their moss like the mossy block",
                "(into the block named without mossy_, shape kept).",
                "Not: blocks already in a chain, #solarapocalypseplus:heat/not_derived.");
        builder.push("recipeMelting");
        recipeMelting = builder
                .comment("Crafted blocks break and melt with their material.")
                .define("recipeMeltingEnabled", true);
        smallShapeVolume = builder
                .comment("Blocks whose shape is smaller than this (full block = 1) vanish instead of turning into",
                        "another block: buttons about 0.01, pressure plates 0.05, rails, repeaters and comparators 0.125,",
                        "wall posts 0.25, slabs 0.5, stairs 0.75.")
                .defineInRange("smallShapeVolume", RecipeScan.DEFAULT_SMALL_SHAPE_VOLUME, 0.0, 1.0);
        builder.pop();

        rockMelting = builder
                .comment("When off, rock does not melt into lava: chains stop just before a lava result (cracks stay as magma).",
                        "New chunks get no lava either. Heat and fire damage are unchanged.")
                .define("rockMelting", true);
        builder.comment("EXPOSED chains (rock): when on, only blocks touching sky-lit air or lava advance in that stage",
                "(see exposedMinSkyLight). When off, cave walls at or above minY melt too.");
        builder.push("meltSkyOnly");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            meltSkyOnly[i] = builder.define(stage.id(), i <= Stage.STAGE_4.ordinal());
        }
        builder.pop();
        builder.comment("EXPOSED chains (rock): chance multiplier when a neighbor is already hotter.",
                "Rock before magma: next to magma or lava. Magma: next to lava. 1 = no effect.");
        builder.push("meltNeighborBonus");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            meltNeighborBonus[i] = builder.defineInRange(stage.id(), BlockChains.DEFAULT_MELT_NEIGHBOR_BONUS[i], 0.0, 100.0);
        }
        builder.pop();
        builder.comment("SURFACE and TOP chains (weathering, sandstone, leaves, plants, snow...): chance multiplier",
                "when one of the 4 horizontal neighbors is a block of the same chain at a later position.",
                "Makes changes spread in bands instead of spots. 1 = no effect.");
        builder.push("neighborBonus");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            neighborBonus[i] = builder.defineInRange(stage.id(), BlockChains.DEFAULT_NEIGHBOR_BONUS[i], 0.0, 100.0);
        }
        builder.pop();
        builder.comment("Gravel branch. In the listed EXPOSED chains, a checked block one position before",
                "minecraft:magma_block (cobblestone) that does not turn into magma gets a second roll to turn into",
                "gravelResult instead. The magma chance is unchanged. Gravel then follows its own chain",
                "(the sand position of weathering by default). New chunks use the same share.");
        builder.push("gravel");
        gravelChains = builder.defineList("gravelChains", BlockChains.DEFAULT_GRAVEL_CHAINS, o -> o instanceof String);
        gravelResult = builder.define("gravelResult", "minecraft:gravel");
        builder.push("gravelChance");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            gravelChance[i] = builder.defineInRange(stage.id(), BlockChains.DEFAULT_GRAVEL_CHANCE[i], 0.0, 1.0);
        }
        builder.pop();
        builder.pop();

        builder.comment("Blocks only change at or above this Y in each stage. " + BlockSampler.OFF + " = no change.");
        builder.push("minY");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            minY[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_MIN_Y[i], -2048, BlockSampler.OFF);
        }
        builder.pop();

        builder.comment("Chance per stage that an infested block (silverfish stone, bricks, deepslate...) turns back into its",
                "normal block when a minimum-position check finds it at or above minY of the stage, without a silverfish.",
                "Then the usual chains take over. New chunks apply the same chance to each block. 0 = off in that stage.");
        builder.push("infestedChance");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            infestedChance[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_INFESTED_CHANCE[i], 0.0, 1.0);
        }
        builder.pop();

        builder.comment("Chance per checked column that the topmost block, if it can burn (vanilla fire table, Forge isFlammable",
                "or #solarapocalypseplus:heat/ignites; not #solarapocalypseplus:heat/no_ignition), sets fire to an empty block",
                "next to it (above, side or below). Daytime only, not in rain, at or above minY.",
                "Uses the same random columns as the chains (max of SURFACE/TOP columns). The same chance applies to burnable",
                "blocks touching sky-lit air found by the exposed checks (walls, eaves). 0 = off in that stage.",
                "No fire when the doFireTick game rule is off (this mod never changes game rules).");
        builder.push("skyIgnition");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            skyIgnition[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_SKY_IGNITION[i], 0.0, 1.0);
        }
        builder.pop();

        builder.comment("Chance that a block in #solarapocalypseplus:heat/burns_in_sun (rails, TNT, torches, levers...)",
                "burns when a check finds it under open sky (sky light 15), per stage. 1 = burns as soon as it is checked.",
                "TNT is lit and explodes; other blocks turn into fire (or vanish if fire cannot stay there).",
                "Daytime only, not in rain, at or above minY, not when doFireTick is off.");
        builder.push("burnInSunChance");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            burnInSunChance[i] = builder.defineInRange(stage.id(), BlockSampler.DEFAULT_BURN_IN_SUN[i], 0.0, 1.0);
        }
        builder.pop();

        builder.push("witheredLeaves");
        builder.comment("Chance per random tick that withered leaves set fire to an empty block next to them, per stage.",
                "Applies everywhere, also under roofs. Not in rain or when waterlogged, and not when doFireTick is off.");
        builder.push("ignitionChance");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            witheredLeavesIgnition[i] = builder.defineInRange(stage.id(),
                    WitheredLeavesBlock.DEFAULT_IGNITION_CHANCE[i], 0.0, 1.0);
        }
        builder.pop();
        witheredLeavesBurnTime = builder
                .comment("Furnace fuel time in ticks (200 = smelts one item). 0 = not a fuel.")
                .defineInRange("burnTime", WitheredLeavesBlock.DEFAULT_BURN_TIME, 0, 32000);
        builder.pop();

        builder.comment("Water evaporation. Water is removed without block updates so nearby water does not flow back in.",
                "Waterlogged blocks (stairs, walls, coral fans, ...) only lose their water.",
                "Water, and #solarapocalypseplus:water/evaporates (kelp, seagrass, bubble columns), become air,",
                "or invisible steam if water is still next to or above them (water cannot flow into steam).",
                "Other blocks holding water (from other mods) are left alone unless added to that tag.",
                "#water/floats (lily pads) above evaporated water are removed; #water/dries_out (live coral) next to it dies.");
        builder.push("water");
        stopInfiniteWater = builder
                .comment("Stops infinite water sources from forming while water evaporates: where sunlight reaches",
                        "(see sunlightMinSkyLight) in stages with an evaporation chance above 0, and everywhere at or above instantMinY.",
                        "Underground infinite water without sky light still works above instantMinY.")
                .define("stopInfiniteWater", true);
        sunlightMinSkyLight = builder
                .comment("Sky light (0-15) that counts as sunlight: for stopping infinite water (block above the water)",
                        "and for flowing water evaporating at once (the flowing water itself). Also underground. 1 = any sunlight.")
                .defineInRange("sunlightMinSkyLight", WaterEvaporation.DEFAULT_SUNLIGHT_MIN_SKY_LIGHT, 0, 15);
        waterLimitPerTick = builder
                .comment("When on, at most maxPerTick water blocks evaporate per tick in total. Off = no limit.")
                .define("limitPerTick", false);
        waterMaxPerTick = builder
                .comment("Water blocks evaporated per tick at most, when limitPerTick is on (also instant evaporation).")
                .defineInRange("maxPerTick", WaterEvaporation.DEFAULT_MAX_PER_TICK, 0, 1_000_000);
        waterMaxPending = builder
                .comment("Newly flowed water positions kept per tick for flowing water evaporating at once. Caps memory.")
                .defineInRange("maxPending", WaterEvaporation.DEFAULT_MAX_PENDING, 0, 1_000_000);
        waterTransitionMaxPerTick = builder
                .comment("During the stage change ramp (see blocks.transitionSeconds), water blocks evaporated per tick at most,",
                        "multiplied by the ramp share, even when limitPerTick is off.")
                .defineInRange("transitionMaxPerTick", WaterEvaporation.DEFAULT_TRANSITION_MAX_PER_TICK, 0, 1_000_000);
        waterHeightBonus = builder
                .comment("Higher water evaporates faster: chances are multiplied by 1 + (Y - minY of the stage) * this.")
                .defineInRange("heightBonus", WaterEvaporation.DEFAULT_HEIGHT_BONUS, 0.0, 10.0);
        builder.comment("Chance per checked column that the topmost water evaporates, per stage, at any depth, per clump size.",
                "size1 = one block, size3 = 3x3x3, size5 = 5x5x5 (the checked block is the top centre, the clump goes down).",
                "Sizes are rolled from the largest; the first hit is used. Skipped while a neighbouring column's water",
                "is higher, so the surface goes down evenly. Not in rain, at or above minY. Multiplied by speedMultiplier.");
        builder.push("evaporation");
        for (int c = 0; c < WaterEvaporation.CLUMPS.length; c++) {
            builder.push("size" + WaterEvaporation.CLUMPS[c].size());
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                waterEvaporation[c][i] = builder.defineInRange(stage.id(), WaterEvaporation.DEFAULT_CHANCE[c][i],
                        0.0, 1.0);
            }
            builder.pop();
        }
        builder.pop();
        builder.comment("Water only evaporates at or above this Y in each stage (separate from the chains' minY,",
                "so lakes and rivers at sea level can dry early). Below instantMinY only water open to the sky evaporates.",
                BlockSampler.OFF + " = no evaporation.");
        builder.push("minY");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterMinY[i] = builder.defineInRange(stage.id(), WaterEvaporation.DEFAULT_MIN_Y[i], -2048, BlockSampler.OFF);
        }
        builder.pop();
        builder.comment("When off, water in biomes of #solarapocalypseplus:water/late_evaporation (oceans, beaches)",
                "does not evaporate in that stage, and infinite water still works there. Lakes and rivers dry first.");
        builder.push("lateEvaporation");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterLate[i] = builder.define(stage.id(), WaterEvaporation.DEFAULT_LATE[i]);
        }
        builder.pop();
        builder.comment("Random columns checked for evaporation per chunk per tick, per stage.");
        builder.push("columns");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterColumns[i] = builder.defineInRange(stage.id(), WaterEvaporation.DEFAULT_COLUMNS[i], 0, 256);
        }
        builder.pop();
        builder.comment("All water at or above this Y disappears at once in each stage, also underground,",
                "and new chunks are generated without it. Starts at sea level and goes down. " + BlockSampler.OFF + " = none.");
        builder.push("instantMinY");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterInstantMinY[i] = builder.defineInRange(stage.id(), WaterEvaporation.DEFAULT_INSTANT_MIN_Y[i],
                    -2048, BlockSampler.OFF);
        }
        builder.pop();
        builder.comment("When on, flowing water (not source blocks) that gets sunlight evaporates at once in that stage,",
                "as soon as it flows (and when found by the random checks). At or above minY.");
        builder.push("flowingInstant");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterFlowingInstant[i] = builder.define(stage.id(), WaterEvaporation.DEFAULT_FLOWING_INSTANT[i]);
        }
        builder.pop();
        builder.comment("When on, all sunlit water evaporates in that stage: chunks within the view distance are swept a",
                "whole chunk at a time, nearest to players first. In each column, water, ice and snow",
                "(#solarapocalypseplus:water/sweep_removes) are removed from the top down to solid ground, ignoring",
                "chances, rain, heights and biomes. Sunlit water underground (cave mouths) found by the floor checks",
                "evaporates too. The time budget is checked only between chunks.");
        builder.push("sunlitSweep");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterSunlitSweep[i] = builder.define(stage.id(), WaterEvaporation.DEFAULT_SUNLIT_SWEEP[i]);
        }
        builder.pop();
        waterSweepInterval = builder
                .comment("Ticks before a chunk checked by sunlitSweep is checked again (20 ticks = 1 second).")
                .defineInRange("sweepInterval", WaterEvaporation.DEFAULT_SWEEP_INTERVAL, 1, 72000);
        steamPuffsPerChunk = builder
                .comment("Steam effect: places in a chunk where water evaporated in one tick that are sent to nearby players",
                        "as white steam puffs (picked at random when there are more). 0 = send none.")
                .defineInRange("steamPuffsPerChunk", 8, 0, 256);
        builder.comment("When on, water that can evaporate (the top of a checked column, or sunlit water found by the",
                "random checks) evaporates at once if the block right below it is empty (air or steam): no floating water.",
                "Only the block below matters. Water on the ground still evaporates by chance.");
        builder.push("floatingInstant");
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            waterFloatingInstant[i] = builder.define(stage.id(), WaterEvaporation.DEFAULT_FLOATING_INSTANT[i]);
        }
        builder.pop();
        builder.pop();

        builder.comment("Block chains. Blocks at position i are the block tag #solarapocalypseplus:chains/<chain id>/<i>.",
                "results: block for each position. The last one is usually minecraft:air (removed).",
                "mode: SURFACE = the top block of random columns (leaves ignored, not under water).",
                "      TOP = the top block of random columns, including leaves, grass and flowers,",
                "            and blocks touching sky-lit air (see exposedSamples).",
                "      EXPOSED = random blocks touching air or lava (rock melting, see meltSkyOnly).",
                "Per stage:",
                "  floor:        blocks before this position are raised to it immediately. -1 = none.",
                "  step:         list; step[i] = chance to move from position i to i+1 each time a block is checked.",
                "  jump:         chance to move 2 positions at once.",
                "  chunkAdvance: positions advanced when a new chunk is generated.",
                "  columns:      columns checked per chunk per tick (SURFACE and TOP chains),",
                "                or positions checked per 16x16x16 section per tick (EXPOSED chains).",
                "dropItems: when a block reaches the last position, it breaks and drops its items (not in new chunks).",
                "waterMultiplier: TOP chains only. Above 0, blocks under or touching sky-lit water also advance,",
                "                 with their chance multiplied by this value. 0 = off.");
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
        double[] sky = new double[STAGES];
        double[] leaves = new double[STAGES];
        double[] burnInSun = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            sky[i] = skyIgnition[i].get();
            burnInSun[i] = burnInSunChance[i].get();
            leaves[i] = witheredLeavesIgnition[i].get();
        }
        double[] floor = new double[STAGES];
        double[] exposed = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            floor[i] = floorSamples[i].get();
            exposed[i] = exposedSamples[i].get();
        }
        BlockSampler.configure(enabled.get(), radius.get(), floor, speedMultiplier.get(),
                stageMinY, sky, burnInSun, exposed, exposedMinSkyLight.get());
        WitheredLeavesBlock.configure(leaves, witheredLeavesBurnTime.get());
        BlockSampler.configureTransition(transitionSeconds.get(), transitionStartRatio.get());
        WorkBudget.configure(blockWorkMode.get(), maxMillisPerTick.get(), spareTimeShare.get(), minMillisPerTick.get());
        BlockChains.configureChunkAdvanceThreshold(chunkAdvanceThreshold.get());
        BlockSampler.configureChunkBurn(chunkBurnStage.get());
        ChunkStages.configure(enabled.get() && chunkCatchUp.get(), chunkCatchUpMaxStay.get());
        BurnAway.configure(burnAwayStage.get(), burnAwayMaxBlocks.get());
        double[] infested = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            infested[i] = infestedChance[i].get();
        }
        BlockSampler.configureInfested(infested);
        boolean[] skyOnly = new boolean[STAGES];
        for (int i = 0; i < STAGES; i++) {
            skyOnly[i] = meltSkyOnly[i].get();
        }
        BlockChains.configureMelting(rockMelting.get(), skyOnly);
        double[] bonus = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            bonus[i] = meltNeighborBonus[i].get();
        }
        BlockChains.configureNeighborBonus(bonus);
        double[] surfaceBonus = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            surfaceBonus[i] = neighborBonus[i].get();
        }
        BlockChains.configureSurfaceNeighborBonus(surfaceBonus);
        double[] gravel = new double[STAGES];
        for (int i = 0; i < STAGES; i++) {
            gravel[i] = gravelChance[i].get();
        }
        ResourceLocation gravelId = ResourceLocation.tryParse(gravelResult.get());
        Block gravelBlock = gravelId == null ? null : BuiltInRegistries.BLOCK.getOptional(gravelId).orElse(null);
        BlockChains.configureGravel(gravel, new ArrayList<>(gravelChains.get()),
                (gravelBlock == null ? Blocks.GRAVEL : gravelBlock).defaultBlockState());
        FlammableBlocks.configure(extraIgniteOdds.get(), extraBurnOdds.get());
        RecipeScan.configure(recipeFlammable.get(), recipeMelting.get(), smallShapeVolume.get());

        double[][] evaporation = new double[WaterEvaporation.CLUMPS.length][STAGES];
        int[] waterCols = new int[STAGES];
        int[] waterY = new int[STAGES];
        boolean[] late = new boolean[STAGES];
        int[] instantY = new int[STAGES];
        boolean[] flowing = new boolean[STAGES];
        boolean[] floating = new boolean[STAGES];
        for (int i = 0; i < STAGES; i++) {
            for (int c = 0; c < evaporation.length; c++) {
                evaporation[c][i] = waterEvaporation[c][i].get();
            }
            waterCols[i] = waterColumns[i].get();
            waterY[i] = waterMinY[i].get();
            late[i] = waterLate[i].get();
            instantY[i] = waterInstantMinY[i].get();
            flowing[i] = waterFlowingInstant[i].get();
            floating[i] = waterFloatingInstant[i].get();
        }
        WaterEvaporation.configure(evaporation, waterHeightBonus.get(), waterCols, instantY, flowing, floating, late,
                waterY,
                waterLimitPerTick.get(), waterMaxPerTick.get(), waterMaxPending.get(), waterTransitionMaxPerTick.get(),
                stopInfiniteWater.get(), sunlightMinSkyLight.get(), ModBlocks.STEAM.get().defaultBlockState());
        boolean[] sweep = new boolean[STAGES];
        for (int i = 0; i < STAGES; i++) {
            sweep[i] = waterSunlitSweep[i].get();
        }
        WaterEvaporation.configureSweep(sweep, waterSweepInterval.get());
        SteamPuffs.configure(steamPuffsPerChunk.get());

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
        private final ForgeConfigSpec.BooleanValue dropItems;
        private final ForgeConfigSpec.DoubleValue waterMultiplier;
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
            dropItems = builder.define("dropItems", def.dropItems());
            waterMultiplier = builder.defineInRange("waterMultiplier", def.waterMultiplier(), 0.0, 100.0);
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
                        // 다른 모드 사슬(달 돌 등)은 그 모드가 없으면 조용히 건너뛴다
                        if (location != null && !"minecraft".equals(location.getNamespace())
                                && !net.minecraftforge.fml.ModList.get().isLoaded(location.getNamespace())) {
                            return null;
                        }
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
                int meltAt = -1;
                for (int i = 0; i < states.length && meltAt < 0; i++) {
                    if (states[i].getFluidState().is(FluidTags.LAVA)) {
                        meltAt = i;
                    }
                }
                return new BlockChain(index, id, mode.get(), tags, states, floors, steps, jumps, advances, cols,
                        dropItems.get(), waterMultiplier.get(), meltAt);
            } catch (IllegalArgumentException e) {
                SolarApocalypsePlus.LOGGER.warn("Block chain '{}' disabled: {}", id, e.getMessage());
                return null;
            }
        }
    }
}