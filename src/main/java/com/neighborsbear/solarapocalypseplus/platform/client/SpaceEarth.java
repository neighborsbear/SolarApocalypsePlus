package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.RestoreTimeline;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.Optional;

/**
 * 우주에서 본 지구 (37-3): Ad Astra 하늘의 지구 그림을 단계별 모습으로 바꾼다 (구상 문서 "달에서 본 지구").
 * 유예는 Ad Astra 그림 그대로. 나머지(1~4단계, 라스트, 종말, 복원)는 실행 중에 Ad Astra 지구 그림
 * (리소스팩이 바꾼 것 포함)을 읽어 바다·대륙을 알아본 뒤 색을 바꿔 만든다. 리소스팩에
 * solarapocalypseplus:textures/environment/earth_&lt;이름&gt;.png 가 있으면 그것을 쓴다.
 * 단계 사이는 진행률만큼 다음 단계 그림을 겹치고, 복원 연출 중에는 파란 태양과 같은 시간표로 복원 그림으로 바뀐다.
 * 클라이언트 렌더 스레드 전용.
 */
public final class SpaceEarth {
    public static final ResourceLocation AD_ASTRA_EARTH =
            ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/earth.png");
    /** 모습 번호: 0 유예(Ad Astra 그대로) … 6 종말 = Stage 순서, 7 복원 */
    public static final int RESTORED = Stage.values().length;
    private static final String[] NAMES = {"grace", "stage_1", "stage_2", "stage_3", "stage_4", "last", "doom",
            "restored"};

    /** 만든(또는 리소스팩) 그림. null = 아직 안 만듦 */
    private static final ResourceLocation[] textures = new ResourceLocation[NAMES.length];
    private static boolean failed;

    /** 지금 그릴 모습: 바탕, 겹칠 모습(-1 = 없음), 겹치는 비율 */
    public record Look(int base, int next, float mix) {
    }

    private SpaceEarth() {
    }

    /** 리소스를 다시 불러오면(리소스팩 변경) 다시 만든다. */
    public static void reload() {
        Minecraft minecraft = Minecraft.getInstance();
        for (int i = 0; i < textures.length; i++) {
            if (textures[i] != null && textures[i].getNamespace().equals(SolarApocalypsePlus.MODID)
                    && textures[i].getPath().startsWith("dynamic/")) {
                minecraft.getTextureManager().release(textures[i]);
            }
            textures[i] = null;
        }
        failed = false;
    }

    /** 지금 단계·진행률·복원 상태의 모습. 하늘 연출이 꺼져 있으면 null. */
    @Nullable
    public static Look look() {
        Stage stage = SkyEffects.stage();
        if (stage == null || !SapConfig.CLIENT.adAstraEarth.get()) {
            return null;
        }
        int now = stage.ordinal();
        if (SkyEffects.restored()) {
            float t = SkyEffects.restoreProgress();
            return t < 0.0f ? new Look(RESTORED, -1, 0.0f) : new Look(now, RESTORED, RestoreTimeline.blueAmount(t));
        }
        int next = now + 1 < RESTORED ? now + 1 : -1;
        return new Look(now, next, next < 0 ? 0.0f : SkyEffects.stageProgress());
    }

    /** 이 모습의 그림. 유예는 Ad Astra 그림 그대로. */
    public static ResourceLocation texture(int look) {
        if (look <= 0 || look >= NAMES.length) {
            return AD_ASTRA_EARTH;
        }
        if (textures[look] == null) {
            textures[look] = create(look);
        }
        return textures[look];
    }

    /** 후광 색: 모습 사이도 같은 비율로 섞는다. 유예는 Ad Astra 색 그대로. */
    public static int glow(int original, Look look) {
        int base = glowOf(original, look.base());
        if (look.next() < 0 || look.mix() <= 0.0f) {
            return base;
        }
        return lerpColor(base, glowOf(original, look.next()), look.mix());
    }

    private static int glowOf(int original, int look) {
        if (look <= 0) {
            return original;
        }
        int rgb = SapConfig.parseColor(SapConfig.CLIENT.adAstraEarthGlow[look - 1].get(), original & 0xFFFFFF);
        return (original & 0xFF000000) | rgb;
    }

    private static int lerpColor(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
        int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
        return (a & 0xFF000000) | (r << 16) | (g << 8) | bl;
    }

    // ---- 그림 만들기 ----

    private static ResourceLocation create(int look) {
        ResourceLocation override = SolarApocalypsePlus.id("textures/environment/earth_" + NAMES[look] + ".png");
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getResourceManager().getResource(override).isPresent()) {
            return override;
        }
        if (failed) {
            return AD_ASTRA_EARTH;
        }
        Optional<Resource> source = minecraft.getResourceManager().getResource(AD_ASTRA_EARTH);
        if (source.isEmpty()) {
            failed = true;
            return AD_ASTRA_EARTH;
        }
        try (InputStream in = source.get().open(); NativeImage base = NativeImage.read(in)) {
            NativeImage out = recolor(base, look);
            ResourceLocation id = SolarApocalypsePlus.id("dynamic/earth_" + NAMES[look]);
            minecraft.getTextureManager().register(id, new DynamicTexture(out));
            return id;
        } catch (Exception e) {
            SolarApocalypsePlus.LOGGER.warn("Could not make the {} Earth texture from {}", NAMES[look], AD_ASTRA_EARTH, e);
            failed = true;
            return AD_ASTRA_EARTH;
        }
    }

    /** NativeImage 픽셀은 ABGR */
    private static int red(int c) {
        return c & 0xFF;
    }

    private static int green(int c) {
        return (c >> 8) & 0xFF;
    }

    private static int blue(int c) {
        return (c >> 16) & 0xFF;
    }

    private static int abgr(int r, int g, int b) {
        return 0xFF000000 | (Mth.clamp(b, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(r, 0, 255);
    }

    private static NativeImage recolor(NativeImage src, int look) {
        int w = src.getWidth();
        int h = src.getHeight();
        boolean[] land = new boolean[w * h];
        double[] meanLum = new double[2];
        int[] count = new int[2];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = src.getPixelRGBA(x, y);
                boolean l = green(c) > blue(c);
                land[y * w + x] = l;
                meanLum[l ? 1 : 0] += lum(c);
                count[l ? 1 : 0]++;
            }
        }
        for (int i = 0; i < 2; i++) {
            meanLum[i] = count[i] > 0 ? meanLum[i] / count[i] : 1.0;
        }
        // 그림 크기가 달라도 같은 모양이 되게 노이즈 칸 크기를 16픽셀 기준으로 맞춘다
        double unit = w / 16.0;
        NativeImage out = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = src.getPixelRGBA(x, y);
                boolean l = land[y * w + x];
                boolean edge = isEdge(land, w, h, x, y);
                double shade = lum(c) / Math.max(1.0E-3, meanLum[l ? 1 : 0]);
                double cloud = cloud(x / unit, y / unit, 11);
                double n2 = cloud(x / unit, y / unit, 23);
                double r2 = hash((int) (x / unit), (int) (y / unit), 2);
                int[] rgb = {red(c), green(c), blue(c)};
                int[] o = switch (look) {
                    case 1 -> stage1(rgb, l, shade, cloud);
                    case 2 -> stage2(rgb, l, edge, shade, cloud, n2);
                    case 3 -> stage3(rgb, l, shade, cloud, n2, r2);
                    case 4 -> scale(new int[]{248, 245, 234}, 0.90 + 0.10 * cloud);
                    case 5 -> last(edge, cloud, n2, r2);
                    case 6 -> doom(shade, cloud, n2);
                    default -> restored(rgb, l, shade, n2);
                };
                out.setPixelRGBA(x, y, abgr(o[0], o[1], o[2]));
            }
        }
        return out;
    }

    private static int[] stage1(int[] c, boolean land, double shade, double cloud) {
        int[] o = land ? lerp(c, scale(new int[]{150, 150, 62}, shade), 0.45) : c;
        return cloud > 0.78 ? lerp(o, new int[]{236, 236, 236}, 0.6) : o;
    }

    private static int[] stage2(int[] c, boolean land, boolean edge, double shade, double cloud, double n2) {
        int[] o = land || (edge && n2 > 0.6) ? lerp(c, scale(new int[]{128, 96, 58}, shade), 0.8)
                : lerp(c, new int[]{30, 58, 110}, 0.3);
        return cloud > 0.62 ? lerp(o, new int[]{238, 238, 238}, Math.min(1.0, (cloud - 0.62) * 6)) : o;
    }

    private static int[] stage3(int[] c, boolean land, double shade, double cloud, double n2, double r2) {
        int[] o = land ? lerp(c, scale(new int[]{118, 90, 56}, shade), 0.85) : scale(new int[]{150, 162, 176}, shade);
        if (land && n2 > 0.72) {
            o = r2 < 0.5 ? new int[]{245, 125, 35} : new int[]{230, 90, 25};
        } else if (land && n2 > 0.6) {
            o = new int[]{108, 104, 100};
        }
        return cloud > 0.45 ? lerp(o, new int[]{244, 244, 244}, Math.min(1.0, (cloud - 0.45) * 4)) : o;
    }

    private static int[] last(boolean edge, double cloud, double n2, double r2) {
        if (edge && r2 < 0.75) {
            return new int[]{222, 56, 20};
        }
        if (cloud > 0.74) {
            return new int[]{255, 126, 40};
        }
        return scale(new int[]{50, 38, 34}, 0.75 + 0.45 * n2);
    }

    private static int[] doom(double shade, double cloud, double n2) {
        if (n2 < 0.32) {
            return new int[]{176, 60, 16};
        }
        if (cloud > 0.76) {
            return new int[]{255, 198, 92};
        }
        return scale(new int[]{255, 124, 30}, 0.92 + 0.08 * shade);
    }

    private static int[] restored(int[] c, boolean land, double shade, double n2) {
        return land && n2 > 0.68 ? scale(new int[]{124, 106, 90}, shade) : c;
    }

    private static boolean isEdge(boolean[] land, int w, int h, int x, int y) {
        boolean l = land[y * w + x];
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            int nx = Math.floorMod(x + d[0], w);
            int ny = Math.floorMod(y + d[1], h);
            if (land[ny * w + nx] != l) {
                return true;
            }
        }
        return false;
    }

    private static double lum(int c) {
        return (red(c) + green(c) + blue(c)) / 3.0 / 255.0;
    }

    private static int[] lerp(int[] a, int[] b, double t) {
        return new int[]{(int) Math.round(a[0] + (b[0] - a[0]) * t), (int) Math.round(a[1] + (b[1] - a[1]) * t),
                (int) Math.round(a[2] + (b[2] - a[2]) * t)};
    }

    private static int[] scale(int[] c, double s) {
        return new int[]{(int) (c[0] * s), (int) (c[1] * s), (int) (c[2] * s)};
    }

    /** 0~1 해시 (같은 칸은 늘 같은 값) */
    private static double hash(int x, int y, int salt) {
        long n = (x * 374761393L + y * 668265263L + salt * 2147483647L) & 0xFFFFFFFFL;
        n = ((n ^ (n >>> 13)) * 1274126177L) & 0xFFFFFFFFL;
        n ^= n >>> 16;
        return (n & 0xFFFF) / 65536.0;
    }

    /** 부드러운 값 노이즈 (칸 크기 cell) */
    private static double valueNoise(double x, double y, int salt, double cell) {
        double fx = x / cell;
        double fy = y / cell;
        int ix = (int) Math.floor(fx);
        int iy = (int) Math.floor(fy);
        double tx = fx - ix;
        double ty = fy - iy;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        double a = hash(ix, iy, salt);
        double b = hash(ix + 1, iy, salt);
        double c = hash(ix, iy + 1, salt);
        double d = hash(ix + 1, iy + 1, salt);
        return (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty;
    }

    /** 구름처럼 뭉친 노이즈 0~1 */
    private static double cloud(double x, double y, int salt) {
        return 0.65 * valueNoise(x, y, salt, 4.0) + 0.35 * valueNoise(x, y, salt + 7, 2.0);
    }
}
