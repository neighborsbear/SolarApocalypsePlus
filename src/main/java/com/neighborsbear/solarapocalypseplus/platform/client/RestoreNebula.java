package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 복원 연출의 태양 그리기 공용 부분: 성운 가스와 태양 자리 사각형. 오버월드 하늘(LevelRendererMixin)과
 * Ad Astra 하늘(AdAstraSkyMixin)이 같은 값으로 그린다. PoseStack 은 태양을 그릴 때와 같은 회전이어야 하고,
 * 태양은 그 공간의 (0, HEIGHT, 0) 에 있다. 클라이언트 전용.
 */
public final class RestoreNebula {
    /** 태양 사각형의 높이 (하늘 구 위). 바닐라와 Ad Astra 모두 100. */
    public static final float HEIGHT = 100.0F;
    /** 성운 가스 겹: 회전 속도(도/틱), 크기 배율, 흔들림 위상 */
    private static final float[][] LAYERS = {
            {0.05F, 1.0F, 0.0F},
            {-0.08F, 0.8F, 2.1F},
            {0.12F, 1.2F, 4.3F}};
    /** 겹마다 고른 성운 그림 번호 (SkyEffects.NEBULAS). 연출이 끝나면 null 로 비워 다음 연출 때 다시 고른다. */
    private static int[] picked;

    private RestoreNebula() {
    }

    /**
     * 성운 가스를 여러 겹 그린다. 일반 반투명 혼합으로 태양을 가리고, 겹마다 다르게 돌며
     * 투명도와 위치가 제멋대로 흔들려 태양이 가려졌다 보였다 한다. 그린 뒤 바닐라 하늘 혼합(빛 더하기)으로 되돌린다.
     * @param base     가스 크기 (태양 사각형 반지름 × 설정 배율)
     * @param alpha    가스 투명도 (SkyEffects.nebulaAlpha 등). 0 이하면 그리지 않는다.
     * @param sunAlpha 태양 투명도 (비 올 때 흐려짐)
     */
    public static void draw(PoseStack poseStack, float base, float alpha, float sunAlpha, float partialTick) {
        if (alpha <= 0.0f) {
            picked = null;
            return;
        }
        if (picked == null) {
            picked = pick();
        }
        ClientLevel level = Minecraft.getInstance().level;
        float time = level != null ? (level.getGameTime() % 72000L) + partialTick : 0.0F;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < LAYERS.length; i++) {
            float[] layer = LAYERS[i];
            RenderSystem.setShaderTexture(0, SkyEffects.NEBULAS[picked[i]]);
            float phase = layer[2];
            // 서로 맞지 않는 주기의 사인 둘을 더해 불규칙하게
            float wobble = (float) (Math.sin(time * 0.031F + phase) * 0.6F + Math.sin(time * 0.0173F + phase * 1.7F) * 0.4F);
            float layerAlpha = alpha * (0.65F + 0.35F * wobble);
            if (layerAlpha <= 0.0F) {
                continue;
            }
            // 둥근 테두리가 하늘 안에 보이게 크기 상한 (지평선 너머까지 커지면 벽처럼 보인다)
            float size = Math.min(base * layer[1], SapConfig.CLIENT.nebulaMaxSize.get().floatValue());
            float driftX = (float) Math.sin(time * 0.013F + phase * 2.3F) * size * 0.15F;
            float driftZ = (float) Math.cos(time * 0.011F + phase * 0.9F) * size * 0.15F;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(time * layer[0] + phase * 57.0F));
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, sunAlpha * Math.min(1.0F, layerAlpha));
            quad(poseStack.last().pose(), size, driftX, driftZ);
            poseStack.popPose();
        }
        // 바닐라 renderSky 가 태양·달·별에 쓰는 혼합으로 되돌린다
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }

    /** 설정 restore.nebulaVariants 에 있는 그림 중에서 겹마다 하나씩 무작위로 고른다. 목록이 비면 처음 그림(0). */
    private static int[] pick() {
        List<Integer> allowed = new ArrayList<>();
        for (Integer n : SapConfig.CLIENT.nebulaVariants.get()) {
            if (n != null && n >= 0 && n < SkyEffects.NEBULAS.length && !allowed.contains(n)) {
                allowed.add(n);
            }
        }
        if (allowed.isEmpty()) {
            allowed.add(0);
        }
        int[] result = new int[LAYERS.length];
        for (int i = 0; i < result.length; i++) {
            result[i] = allowed.get(ThreadLocalRandom.current().nextInt(allowed.size()));
        }
        return result;
    }

    /** 태양 자리(하늘 구 위 HEIGHT)에 반지름 size 사각형 하나. 셰이더·텍스처·색은 미리 정해 둔다. */
    public static void quad(Matrix4f matrix, float size, float offsetX, float offsetZ) {
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.vertex(matrix, offsetX - size, HEIGHT, offsetZ - size).uv(0.0F, 0.0F).endVertex();
        builder.vertex(matrix, offsetX + size, HEIGHT, offsetZ - size).uv(1.0F, 0.0F).endVertex();
        builder.vertex(matrix, offsetX + size, HEIGHT, offsetZ + size).uv(1.0F, 1.0F).endVertex();
        builder.vertex(matrix, offsetX - size, HEIGHT, offsetZ + size).uv(0.0F, 1.0F).endVertex();
        BufferUploader.drawWithShader(builder.end());
    }
}
