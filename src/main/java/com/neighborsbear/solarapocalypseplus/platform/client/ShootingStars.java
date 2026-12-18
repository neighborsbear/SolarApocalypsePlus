package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 밤하늘 별똥별 (메테오 예고): 오버월드·복원 전, 단계별 분당 개수만큼 하늘 높이에서 미끄러지는 빛줄기.
 * 모두가 같은 별똥별을 본다: 게임 틱 번호로 정해지는 무작위로 만들고 (서버와 모든 클라이언트의 게임 틱이 같다),
 * 개수·길이는 서버 설정 값을 SkyPacket 으로 받는다. 위치는 생긴 틱부터의 경과로 계산하고,
 * 접속하거나 다시 보이기 시작하면 최근 틱을 거꾸로 계산해 이미 날고 있던 것도 보여 준다.
 * 바닐라 별 밝기를 따라 낮에는 안 보이고 비가 오면 흐려진다. 클라이언트 전용.
 */
public final class ShootingStars {
    /** 하늘 구 반지름 (바닐라 별과 같은 거리) */
    private static final float RADIUS = 100.0f;
    /** 한 번에 있을 수 있는 별똥별 수 */
    private static final int MAX_STREAKS = 128;
    /** 머리·꼬리 굵기 (하늘 구 위 블록) */
    private static final float HEAD_WIDTH = 0.35f;
    private static final float TAIL_WIDTH = 0.03f;

    /** 틱 번호를 무작위 씨앗으로 섞는 값 */
    private static final long SALT = 0x5DEECE66DL;
    /** 보통 별똥별의 가장 긴 수명 (틱) */
    private static final int BASE_MAX_LIFE = 30;

    private static final List<Streak> STREAKS = new ArrayList<>();
    /** 별똥별을 만든 마지막 게임 틱. -1 = 아직 없음 (다음에 최근 틱을 거꾸로 계산) */
    private static long lastTick = -1L;

    private ShootingStars() {
    }

    /** 하나의 별똥별: 시작 방향 start 에서 접선 dir 쪽으로 하늘 구를 따라 미끄러진다. */
    private static final class Streak {
        final Vector3f start;
        final Vector3f dir;
        /** 틱당 이동 각도 (라디안) */
        final float speed;
        /** 꼬리 길이 (라디안) */
        final float tail;
        final int life;
        /** 생긴 게임 틱 */
        final long born;

        Streak(Vector3f start, Vector3f dir, float speed, float tail, int life, long born) {
            this.start = start;
            this.dir = dir;
            this.speed = speed;
            this.tail = tail;
            this.life = life;
            this.born = born;
        }

        /** 각도 angle 만큼 간 자리 (하늘 구 위) */
        Vector3f at(float angle) {
            float a = Math.max(0.0f, angle);
            return new Vector3f(start).mul(Mth.cos(a)).add(new Vector3f(dir).mul(Mth.sin(a))).mul(RADIUS);
        }
    }

    /** 지금 별똥별을 보여 주는가 */
    private static boolean active() {
        Stage stage = SkyEffects.stage();
        return stage != null && !SkyEffects.restored() && SkyEffects.shootingStarRate() > 0.0f
                && SapConfig.CLIENT.shootingStars.get();
    }

    /** 클라이언트 틱 끝에 한 번. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !active()) {
            reset();
            return;
        }
        long now = level.getGameTime();
        // 가장 긴 별똥별이 사는 동안만큼 거꾸로 계산한다
        int backfill = (int) Math.ceil(BASE_MAX_LIFE * SkyEffects.starMaxLength()) + 1;
        long from = lastTick < 0L || now - lastTick > backfill ? now - backfill : lastTick;
        for (long tick = from + 1; tick <= now; tick++) {
            spawnAt(tick);
        }
        if (now > lastTick) {
            lastTick = now;
        }
        STREAKS.removeIf(streak -> now - streak.born >= streak.life);
    }

    /** 게임 틱 tick 에 생기는 별똥별들. 틱 번호만으로 정해져 모든 클라이언트에서 같다. */
    private static void spawnAt(long tick) {
        // 그 틱에 이미 사라진 것은 먼저 지운다 (거꾸로 계산할 때 개수 제한이 클라이언트마다 다르게 걸리지 않게)
        STREAKS.removeIf(streak -> tick - streak.born >= streak.life);
        RandomSource random = RandomSource.create(tick * 0x9E3779B97F4A7C15L ^ SALT);
        // 틱당 평균 개수: 정수 부분은 그대로, 남은 부분은 확률로 (설정이 커도 한 틱에 여러 개)
        // 행성에서는 그곳의 메테오 배율만큼 (오버월드 단계 기준, 39-5)
        double perTick = SkyEffects.starsPerMinute() * SkyEffects.shootingStarRate() / 1200.0;
        int count = (int) perTick + (random.nextDouble() < perTick - Math.floor(perTick) ? 1 : 0);
        for (int i = 0; i < count && STREAKS.size() < MAX_STREAKS; i++) {
            STREAKS.add(spawn(random, tick));
        }
    }

    private static Streak spawn(RandomSource random, long born) {
        float azimuth = random.nextFloat() * Mth.TWO_PI;
        float elevation = (20.0f + random.nextFloat() * 55.0f) * Mth.DEG_TO_RAD;
        Vector3f start = new Vector3f(Mth.cos(elevation) * Mth.cos(azimuth), Mth.sin(elevation),
                Mth.cos(elevation) * Mth.sin(azimuth));
        // 시작 방향에 수직인 무작위 접선, 아래쪽으로
        Vector3f any = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f);
        Vector3f dir = any.sub(new Vector3f(start).mul(any.dot(start)));
        if (dir.lengthSquared() < 1.0e-4f) {
            dir = new Vector3f(0.0f, -1.0f, 0.0f).sub(new Vector3f(start).mul(-start.y));
        }
        dir.normalize();
        if (dir.y > 0.0f) {
            dir.negate();
        }
        // 길이 배율 1 ~ 최대: 1 쪽으로 치우쳐 대부분 짧고 가끔 길다. 속도는 같고 거리·시간이 늘며, 꼬리는 절반만큼 늘어난다.
        float max = SkyEffects.starMaxLength();
        float r = random.nextFloat();
        float length = 1.0f + (max - 1.0f) * r * r;
        int life = Math.round((14 + random.nextInt(17)) * length);
        float arc = (12.0f + random.nextFloat() * 18.0f) * length * Mth.DEG_TO_RAD;
        float tail = (5.0f + random.nextFloat() * 5.0f) * (1.0f + (length - 1.0f) * 0.5f) * Mth.DEG_TO_RAD;
        return new Streak(start, dir, arc / life, tail, life, born);
    }

    /** 서버에서 나갈 때. */
    public static void reset() {
        STREAKS.clear();
        lastTick = -1L;
    }

    /** RenderLevelStageEvent AFTER_SKY: 하늘 구 위에 빛줄기를 그린다 (빛 더하기, 안개 없음). */
    public static void render(PoseStack poseStack, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || STREAKS.isEmpty() || !active()) {
            return;
        }
        // 대기가 없는 곳(달·궤도)은 낮에도 비에도 그대로 보인다
        float sky = (SkyEffects.airless() ? 1.0f
                : Mth.clamp(level.getStarBrightness(partialTick) * 2.0f, 0.0f, 1.0f)
                * (1.0f - level.getRainLevel(partialTick)))
                * SapConfig.CLIENT.shootingStarBrightness.get().floatValue();
        if (sky <= 0.0f) {
            return;
        }
        Matrix4f matrix = poseStack.last().pose();
        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        long now = level.getGameTime();
        for (Streak streak : STREAKS) {
            float age = (now - streak.born) + partialTick;
            if (age < 0.0f) {
                continue;
            }
            float fade = Math.min(1.0f, Math.min(age / 4.0f, (streak.life - age) / 6.0f));
            float alpha = Mth.clamp(fade, 0.0f, 1.0f) * sky;
            if (alpha <= 0.0f) {
                continue;
            }
            float angle = age * streak.speed;
            Vector3f head = streak.at(angle);
            Vector3f tail = streak.at(angle - streak.tail);
            Vector3f along = new Vector3f(head).sub(tail);
            if (along.lengthSquared() < 1.0e-4f) {
                continue;
            }
            Vector3f side = along.cross(head, new Vector3f()).normalize();
            Vector3f headSide = new Vector3f(side).mul(HEAD_WIDTH);
            Vector3f tailSide = new Vector3f(side).mul(TAIL_WIDTH);
            int headAlpha = (int) (alpha * 255.0f);
            builder.vertex(matrix, tail.x - tailSide.x, tail.y - tailSide.y, tail.z - tailSide.z)
                    .color(255, 150, 80, 0).endVertex();
            builder.vertex(matrix, tail.x + tailSide.x, tail.y + tailSide.y, tail.z + tailSide.z)
                    .color(255, 150, 80, 0).endVertex();
            builder.vertex(matrix, head.x + headSide.x, head.y + headSide.y, head.z + headSide.z)
                    .color(255, 240, 210, headAlpha).endVertex();
            builder.vertex(matrix, head.x - headSide.x, head.y - headSide.y, head.z - headSide.z)
                    .color(255, 240, 210, headAlpha).endVertex();
        }
        BufferUploader.drawWithShader(builder.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }
}
