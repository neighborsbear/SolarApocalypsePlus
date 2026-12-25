package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import com.neighborsbear.solarapocalypseplus.world.blocks.WorkBudget;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import com.neighborsbear.solarapocalypseplus.world.gen.ApocalypseTerrainFeature;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.neoforged.neoforge.event.level.block.CreateFluidSourceEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class BlockEvents {

    private BlockEvents() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            RecipeScan.applyIfDirty(level.getServer());
            FlammableBlocks.applyIfDirty();
            WorkBudget.startTick(level.getServer());
            long start = System.nanoTime();
            BlockSampler.tick(level);
            WorkBudget.add(System.nanoTime() - start);
            SapNetwork.sendSteam(level);
        }
    }

    /**
     * 새로 생성된 청크가 처음 로드될 때:
     * 오버월드는 최소 위치를 한 번 더 적용한다 (생성 단계 뒤에 옆 청크의 나무가 이 청크로 뻗어 놓은 잎 같은 것을 잡기 위함).
     * 행성 기후 목록의 곳(39-4)은 생성 단계 처리가 없으므로, 여기서 오버월드 생성 처리와 같은 것(앞당김 포함)을
     * 그곳의 단계(최대 단계까지)로 한 번 적용한다. 발화 배율이 0 이면 불탄 채 생성은 하지 않는다.
     * 덜 만들어진 채 저장됐다가 단계가 오른 뒤 완성된 청크와, 이미 완성된 청크 중 뒤처진 것은 따라잡힌다 (44-2).
     */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        if (level.dimension() == Level.OVERWORLD) {
            PreviewStages.markReal(chunk.getPos().toLong());
        }
        if (!event.isNewChunk()) {
            Stage blockStage = PlanetClimate.blockStage(level, Apocalypse.generationStage());
            if (blockStage != null) {
                ChunkStages.onLoad(level, chunk, blockStage);
            } else {
                ChunkStages.trackPreview(level, chunk, ChunkStages.get(chunk));
            }
            return;
        }
        if (level.dimension() == Level.OVERWORLD) {
            Stage stage = Apocalypse.generationStage();
            if (stage != null) {
                int done = ChunkStages.get(chunk);
                // 기록이 없으면 방금 생성된 것으로 보고 최소 위치만
                boolean behind = done != ChunkStages.UNKNOWN && done < stage.ordinal();
                ApocalypseTerrainFeature.advance(level, chunk, stage, behind, true, done);
                ChunkStages.set(chunk, stage.ordinal());
            }
            ChunkStages.trackPreview(level, chunk, ChunkStages.get(chunk));
            return;
        }
        PlanetClimate.Planet planet = PlanetClimate.planet(level);
        Stage stage = PlanetClimate.blockStage(level, Apocalypse.generationStage());
        if (planet != null && stage != null) {
            ApocalypseTerrainFeature.advance(level, chunk, stage, true, planet.burning() > 0);
            ChunkStages.set(chunk, stage.ordinal());
        }
    }

    /** 플레이어가 머문 청크의 먼 거리 미리보기에는 단계를 입히지 않는다. */
    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            ChunkStages.onUnload(level, chunk);
        }
    }

    /** 청크가 저장·로드될 때 새 청크 처리를 받은 단계를 같이 저장·로드한다 (44-2). */
    @SubscribeEvent
    public static void onChunkDataSave(ChunkDataEvent.Save event) {
        ChunkStages.save(event.getChunk(), event.getData());
    }

    @SubscribeEvent
    public static void onChunkDataLoad(ChunkDataEvent.Load event) {
        ChunkStages.load(event.getChunk(), event.getData());
    }

    /** 물이 증발하는 곳에서는 무한 물 수원이 생기지 않게 한다 (증발한 자리가 다시 채워지는 것과 렉 방지). */
    @SubscribeEvent
    public static void onCreateFluidSource(CreateFluidSourceEvent event) {
        if (WaterEvaporation.blocksSource(event.getLevel(), event.getPos(), event.getState())) {
            event.setCanConvert(false);
        }
    }

    /** 블록이 놓여 이웃에 알릴 때: 새로 흘러 놓인 물이면 틱 끝에 햇빛 증발을 검사하도록 모아 둔다. */
    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        WaterEvaporation.queueFlowing(event.getLevel(), event.getPos(), event.getState());
    }

    /** 시든 잎을 화로 연료로 쓴다 (시간은 설정). */
    @SubscribeEvent
    public static void onFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(ModItems.WITHERED_LEAVES.get())) {
            event.setBurnTime(WitheredLeavesBlock.burnTime());
        }
    }

    /** /reload 등으로 태그가 바뀌면 블록별 사슬 표를 다시 계산한다. */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        BlockChains.rebuild();
        // 불 번짐 표는 서버 틱에서 읽히므로 서버 쪽 로드에서만 적용한다
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            // /reload: 새 레시피가 먼저 들어온 뒤 이 이벤트가 온다 (1.21.1 MinecraftServer 확인).
            // 서버 시작 때는 아직 서버가 없어 표만 적용하고, 레시피는 onServerAboutToStart 에서 읽는다.
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                RecipeScan.scan(server);
            } else {
                FlammableBlocks.apply();
            }
        }
    }

    /** 레시피를 읽어 가연성과 부서지는 블록 표를 만든다 (서버 설정을 읽은 뒤, 월드를 불러오기 전). */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        WorkBudget.reset();
        RecipeScan.scan(event.getServer());
    }
}