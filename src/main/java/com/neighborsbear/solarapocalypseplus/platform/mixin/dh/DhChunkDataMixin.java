package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.StagedChunkData;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * Distant Horizons 가 실제 청크를 미리보기 자료로 읽는 순간의 단계를 그 자료에 적는다: 저장은 몇 분 뒤일 수 있다.
 * DH 는 구역의 청크들을 모아 저장하므로 자료가 합쳐질 때 함께 옮긴다.
 */
@Mixin(value = FullDataSourceV2.class, remap = false)
public abstract class DhChunkDataMixin implements StagedChunkData {
    /** 지금 이 스레드가 읽는 청크의 단계. 읽는 동안 바뀔 수 있어 읽기 전의 단계로 적는다. */
    @Unique
    private static final ThreadLocal<Integer> solarapocalypseplus$READING = new ThreadLocal<>();

    @Unique
    private Map<Long, Integer> solarapocalypseplus$chunkStages;

    @Override
    public Map<Long, Integer> solarapocalypseplus$getChunkStages() {
        return solarapocalypseplus$chunkStages;
    }

    @Inject(method = "createFromChunk", at = @At("HEAD"), require = 0)
    private static void solarapocalypseplus$startReading(ILevelWrapper level, IChunkWrapper wrapper,
                                                         CallbackInfoReturnable<FullDataSourceV2> cir) {
        LevelChunk chunk = solarapocalypseplus$realChunk(wrapper);
        if (chunk != null) {
            solarapocalypseplus$READING.set(ChunkStages.get(chunk));
        }
    }

    @Inject(method = "createFromChunk", at = @At("RETURN"), require = 0)
    private static void solarapocalypseplus$recordStage(ILevelWrapper level, IChunkWrapper wrapper,
                                                        CallbackInfoReturnable<FullDataSourceV2> cir) {
        LevelChunk chunk = solarapocalypseplus$realChunk(wrapper);
        Integer stage = solarapocalypseplus$READING.get();
        solarapocalypseplus$READING.remove();
        if (chunk != null && stage != null && (Object) cir.getReturnValue() instanceof DhChunkDataMixin data) {
            data.solarapocalypseplus$chunkStages = new HashMap<>(Map.of(chunk.getPos().toLong(), stage));
            PreviewStages.built(chunk.getPos().toLong(), stage);
        }
    }

    @Inject(method = "updateFromDataSource", at = @At("RETURN"), require = 0)
    private void solarapocalypseplus$mergeStages(FullDataSourceV2 source, CallbackInfoReturnable<Boolean> cir) {
        Map<Long, Integer> added = ((StagedChunkData) source).solarapocalypseplus$getChunkStages();
        if (added != null && DhSectionPos.getDetailLevel(source.getPos())
                == DhSectionPos.getDetailLevel(((FullDataSourceV2) (Object) this).getPos())) {
            if (solarapocalypseplus$chunkStages == null) {
                solarapocalypseplus$chunkStages = new HashMap<>();
            }
            solarapocalypseplus$chunkStages.putAll(added);
        }
    }

    /** 서버의 오버월드에 실제로 생성된 청크, 아니면 null. */
    @Unique
    private static LevelChunk solarapocalypseplus$realChunk(IChunkWrapper wrapper) {
        return wrapper instanceof ChunkWrapper_neoforge forge && forge.getChunk() instanceof LevelChunk chunk
                && !chunk.getLevel().isClientSide() && chunk.getLevel().dimension() == Level.OVERWORLD ? chunk : null;
    }
}
