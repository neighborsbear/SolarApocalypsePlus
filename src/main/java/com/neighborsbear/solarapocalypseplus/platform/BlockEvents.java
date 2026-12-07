package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.gen.ApocalypseTerrainFeature;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class BlockEvents {

    private BlockEvents() {
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            FlammableBlocks.applyIfDirty();
            BlockSampler.tick(level);
        }
    }

    /**
     * 새로 생성된 청크가 처음 로드될 때 최소 위치를 한 번 더 적용한다.
     * 생성 단계 뒤에 옆 청크의 나무가 이 청크로 뻗어 놓은 잎 같은 것을 잡기 위함.
     */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Stage stage = Apocalypse.generationStage();
        if (stage != null) {
            ApocalypseTerrainFeature.advance(level, event.getChunk(), stage, false);
        }
    }

    /** 물이 증발하는 곳에서는 무한 물 수원이 생기지 않게 한다 (증발한 자리가 다시 채워지는 것과 렉 방지). */
    @SubscribeEvent
    public static void onCreateFluidSource(BlockEvent.CreateFluidSourceEvent event) {
        if (WaterEvaporation.blocksSource(event.getLevel(), event.getPos(), event.getState())) {
            event.setResult(Event.Result.DENY);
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
            FlammableBlocks.apply();
        }
    }
}