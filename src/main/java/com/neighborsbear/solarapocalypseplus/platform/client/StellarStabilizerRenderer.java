package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.solarapocalypseplus.world.block.entity.StellarStabilizerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * 항성 안정화 장치의 레이저 빔 (22-6). 충전 중일 때만 신호기 빔을 월드 꼭대기까지 그린다.
 * 색은 충전에 따라 주황(적색거성)에서 파랑(푸른 태양)으로 바뀐다. 기반암 천장도 뚫고 그린다.
 */
public class StellarStabilizerRenderer implements BlockEntityRenderer<StellarStabilizerBlockEntity> {
    private static final float[] START = {1.0f, 0.55f, 0.1f};
    private static final float[] END = {0.25f, 0.55f, 1.0f};
    /** 복원 완료 연출(22-7): 빔이 굵고 밝은 파랑으로 번쩍였다가 가늘어지며 사라진다. */
    private static final int BURST_TICKS = 40;
    private static final int BURST = FastColor.ARGB32.colorFromFloat(1.0f, 0.55f, 0.8f, 1.0f);

    public StellarStabilizerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(StellarStabilizerBlockEntity device, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (device.getLevel() == null) {
            return;
        }
        long gameTime = device.getLevel().getGameTime();
        long burstStart = device.burstStart();
        if (burstStart >= 0 && gameTime - burstStart < BURST_TICKS) {
            float t = 1.0f - (gameTime - burstStart + partialTick) / BURST_TICKS;
            t = Mth.clamp(t, 0.0f, 1.0f);
            BeaconRenderer.renderBeaconBeam(poseStack, buffer, BeaconRenderer.BEAM_LOCATION, partialTick, 1.0f,
                    gameTime, 1, BeaconRenderer.MAX_RENDER_Y, BURST, 0.2f + 0.45f * t, 0.25f + 0.65f * t);
            return;
        }
        if (!device.beamActive()) {
            return;
        }
        float t = device.beamProgress();
        int color = FastColor.ARGB32.colorFromFloat(1.0f, Mth.lerp(t, START[0], END[0]),
                Mth.lerp(t, START[1], END[1]), Mth.lerp(t, START[2], END[2]));
        BeaconRenderer.renderBeaconBeam(poseStack, buffer, BeaconRenderer.BEAM_LOCATION, partialTick, 1.0f,
                device.getLevel().getGameTime(), 1, BeaconRenderer.MAX_RENDER_Y, color, 0.2f, 0.25f);
    }

    @Override
    public boolean shouldRenderOffScreen(StellarStabilizerBlockEntity device) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    /** 빔이 화면 밖에서도 그려지도록 위로 길게 잡는다. */
    @Override
    public AABB getRenderBoundingBox(StellarStabilizerBlockEntity device) {
        BlockPos pos = device.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1024, pos.getZ() + 1);
    }
}
