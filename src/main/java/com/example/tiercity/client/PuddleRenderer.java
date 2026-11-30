package com.example.tiercity.client;

import com.example.tiercity.LayeredCityChunkGenerator;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Arrays;

/**
 * 웅덩이(클라이언트에서 그리기만, 블록을 바꾸지 않음 → 서버 부담 없음).
 * - 비가 닿는 평평한 윗면(RainMap.PUDDLE)에 부드러운 잡음으로 정한 자리마다 웅덩이가 생긴다. 젖음(RainState.wet)이 클수록 넓어지고,
 *   그친 뒤에는 가장자리부터 줄어 깊은 곳만 잠시 남는다. 가장자리는 젖은 얼룩(옅게)과 물(짙게, 빛을 받으면 밝게) 두 겹.
 *   칸을 반 칸 격자 4조각으로 나눠 꼭짓점마다 투명도를 주므로 둥글게 이어지고, 높이가 다른 칸·턱 쪽으로는 0이 되어 넘치지 않는다.
 * - 물방울이 떨어지는 곳(Drips)의 작은 물 고임, 빗방울·물방울이 웅덩이에 떨어질 때의 물결(퍼지며 사라지는 고리, 최대 96개).
 * 판 아래 층, 카메라 둘레(화려하게 22칸, 빠르게 14칸)만.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class PuddleRenderer {
    private static final ResourceLocation PUDDLE = new ResourceLocation(TierCityMod.MODID, "textures/environment/puddle.png");
    private static final ResourceLocation SPOT = new ResourceLocation(TierCityMod.MODID, "textures/environment/puddle_spot.png");
    private static final ResourceLocation RIPPLE = new ResourceLocation(TierCityMod.MODID, "textures/environment/ripple.png");
    private static final int MAXR = 96, LIFE = 16;
    private static final double[] rx = new double[MAXR], ry = new double[MAXR], rz = new double[MAXR];
    private static final long[] rt = new long[MAXR];
    private static final float[] rs = new float[MAXR];
    private static int rn;
    private static final float[] A = new float[9];
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    static {
        Arrays.fill(rt, Long.MIN_VALUE / 2);
    }

    private PuddleRenderer() {}

    static void clear() {
        Arrays.fill(rt, Long.MIN_VALUE / 2);
    }

    static float threshold() {
        return 0.92F - 0.3F * RainState.wet;
    }

    /** 물결 하나(delay 틱 뒤에 시작, size 1 = 보통). */
    static void ripple(double x, double y, double z, int delay, float size) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        rx[rn] = x;
        ry[rn] = y;
        rz[rn] = z;
        rt[rn] = level.getGameTime() + delay;
        rs[rn] = size;
        rn = (rn + 1) % MAXR;
    }

    /** 점(x, z)의 웅덩이 물 정도 0~1(젖은 얼룩 제외). */
    static float waterAt(double x, double z) {
        if (RainState.wet <= 0.02F) return 0F;
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!RainMap.known(bx, bz) || (RainMap.flags[RainMap.slot(bx, bz)] & RainMap.PUDDLE) == 0) return 0F;
        float thr = threshold();
        double u = (x - bx) * 2, v = (z - bz) * 2;
        int i = Math.min(1, (int) u), j = Math.min(1, (int) v);
        float fu = (float) (u - i), fv = (float) (v - j);
        float a = water(bx, bz, i, j, thr), b = water(bx, bz, i + 1, j, thr);
        float c = water(bx, bz, i, j + 1, thr), d = water(bx, bz, i + 1, j + 1, thr);
        return Mth.lerp(fv, Mth.lerp(fu, a, b), Mth.lerp(fu, c, d));
    }

    private static float water(int x, int z, int i, int j, float thr) {
        float d = depthAt(x, z, i, j);
        return d < 0 ? 0F : RainState.smooth(thr, thr + 0.05, d);
    }

    /** 칸 (x, z)의 반 칸 격자점 (i, j)(0~2)의 깊이 잡음. 그 점에 닿는 칸이 모두 같은 높이의 웅덩이 칸이 아니면 -1. */
    private static float depthAt(int x, int z, int i, int j) {
        int y = RainMap.hitY[RainMap.slot(x, z)];
        int x0 = i == 0 ? x - 1 : x, x1 = i == 2 ? x + 1 : x;
        int z0 = j == 0 ? z - 1 : z, z1 = j == 2 ? z + 1 : z;
        for (int zz = z0; zz <= z1; zz++) {
            for (int xx = x0; xx <= x1; xx++) {
                if (!RainMap.known(xx, zz)) return -1;
                int s = RainMap.slot(xx, zz);
                if ((RainMap.flags[s] & RainMap.PUDDLE) == 0 || RainMap.hitY[s] != y) return -1;
            }
        }
        int ox = i == 2 ? x + 1 : x, oz = j == 2 ? z + 1 : z;
        return RainMap.depth[RainMap.slot(ox, oz) * 4 + (i & 1) + ((j & 1) << 1)];
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!RainState.ours(level)) return;
        Vec3 cam = e.getCamera().getPosition();
        int k = LayeredCityChunkGenerator.layerAt(cam.y);
        if (k < 0 || k != RainMap.layer) return;
        float pt = e.getPartialTick();
        long time = level.getGameTime();
        boolean puddles = RainState.wet > 0.02F, spots = Drips.count > 0, ripples = false;
        for (int i = 0; i < MAXR && !ripples; i++) ripples = time + pt - rt[i] >= 0 && time - rt[i] < LIFE;
        if (!puddles && !spots && !ripples) return;

        LightTexture lt = mc.gameRenderer.lightTexture();
        lt.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1.0F, -10.0F);
        RenderSystem.setShader(GameRenderer::getParticleShader);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = e.getPoseStack().last().pose();

        if (puddles) drawPuddles(level, cam, m);
        if (spots) drawSpots(level, cam, m);
        if (ripples) drawRipples(level, cam, m, time, pt);

        mv.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.polygonOffset(0.0F, 0.0F);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        lt.turnOffLightLayer();
    }

    private static void drawPuddles(ClientLevel level, Vec3 cam, Matrix4f m) {
        int R = Minecraft.useFancyGraphics() ? 22 : 14;
        float thr = threshold();
        int bx = Mth.floor(cam.x), bz = Mth.floor(cam.z);
        RenderSystem.setShaderTexture(0, PUDDLE);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        int quads = 0;
        for (int dz = -R; dz <= R; dz++) {
            for (int dx = -R; dx <= R; dx++) {
                if (dx * dx + dz * dz > R * R) continue;
                int x = bx + dx, z = bz + dz;
                if (!RainMap.known(x, z)) continue;
                int s = RainMap.slot(x, z);
                if ((RainMap.flags[s] & RainMap.PUDDLE) == 0) continue;
                float dmax = Math.max(Math.max(RainMap.depth[s * 4], RainMap.depth[s * 4 + 1]), Math.max(RainMap.depth[s * 4 + 2], RainMap.depth[s * 4 + 3]));
                if (dmax < thr - 0.13F) continue;
                boolean any = false;
                for (int j = 0; j < 3; j++) {
                    for (int i = 0; i < 3; i++) {
                        float d = depthAt(x, z, i, j);
                        float a = d < 0 ? 0F : 0.28F * RainState.smooth(thr - 0.07, thr - 0.015, d) + 0.6F * RainState.smooth(thr, thr + 0.05, d);
                        A[j * 3 + i] = a;
                        any |= a > 0.004F;
                    }
                }
                if (!any) continue;
                int y = RainMap.hitY[s] + 1;
                int light = LevelRenderer.getLightColor(level, POS.set(x, y, z));
                float bl = LightTexture.block(light) / 15F;
                float c = 0.4F + 0.32F * bl * bl;                                  // 등불 가까이는 밝게(비친 빛)
                float yy = (float) (y + 0.002 - cam.y);
                for (int j = 0; j < 2; j++) {
                    for (int i = 0; i < 2; i++) {
                        if (A[j * 3 + i] + A[j * 3 + i + 1] + A[j * 3 + i + 3] + A[j * 3 + i + 4] <= 0.01F) continue;
                        vtx(bb, m, x, z, i, j, yy, cam, c, A[j * 3 + i], light);
                        vtx(bb, m, x, z, i, j + 1, yy, cam, c, A[(j + 1) * 3 + i], light);
                        vtx(bb, m, x, z, i + 1, j + 1, yy, cam, c, A[(j + 1) * 3 + i + 1], light);
                        vtx(bb, m, x, z, i + 1, j, yy, cam, c, A[j * 3 + i + 1], light);
                        quads++;
                    }
                }
            }
        }
        finish(bb, quads);
    }

    private static void vtx(BufferBuilder bb, Matrix4f m, int x, int z, int i, int j, float y, Vec3 cam, float c, float a, int light) {
        double wx = x + i * 0.5, wz = z + j * 0.5;
        bb.vertex(m, (float) (wx - cam.x), y, (float) (wz - cam.z))
                .uv((float) (((x & 255) + i * 0.5) / 4.0), (float) (((z & 255) + j * 0.5) / 4.0))
                .color(c, c * 1.05F, c * 1.13F, a).uv2(light).endVertex();
    }

    /** 물방울이 떨어지는 곳의 작은 물 고임. */
    private static void drawSpots(ClientLevel level, Vec3 cam, Matrix4f m) {
        RenderSystem.setShaderTexture(0, SPOT);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        int quads = 0;
        for (int n = 0; n < Drips.count; n++) {
            float p = Drips.pool[n];
            if (p < 0.03F || !Drips.poolOk[n]) continue;
            int s = Drips.spots[n];
            int h = RainMap.hash(RainMap.x(s), RainMap.z(s));
            float r = (0.2F + 0.4F * p) * (0.7F + 0.5F * (h >>> 11 & 255) / 255F);
            float a = 0.85F * Math.min(1F, p * 1.6F);
            double x = Drips.poolX[n], y = Drips.poolY[n], z = Drips.poolZ[n];
            int light = LevelRenderer.getLightColor(level, POS.set(Mth.floor(x), Mth.floor(y + 0.01), Mth.floor(z)));
            float bl = LightTexture.block(light) / 15F, c = 0.4F + 0.32F * bl * bl;
            float x0 = (float) (x - r - cam.x), x1 = (float) (x + r - cam.x), z0 = (float) (z - r - cam.z), z1 = (float) (z + r - cam.z);
            float yy = (float) (y + 0.004 - cam.y);
            int rot = h & 3;                                                     // 자리마다 모양을 돌려 쓰기
            float[] us = {0, 0, 1, 1}, vs = {0, 1, 1, 0};
            float[][] xz = {{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}};
            for (int q = 0; q < 4; q++) {
                int t = (q + rot) & 3;
                bb.vertex(m, xz[q][0], yy, xz[q][1]).uv(us[t], vs[t]).color(c, c * 1.05F, c * 1.13F, a).uv2(light).endVertex();
            }
            quads++;
        }
        finish(bb, quads);
    }

    private static void drawRipples(ClientLevel level, Vec3 cam, Matrix4f m, long time, float pt) {
        RenderSystem.setShaderTexture(0, RIPPLE);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        int quads = 0;
        for (int i = 0; i < MAXR; i++) {
            float age = (float) (time - rt[i]) + pt;
            if (age < 0 || age >= LIFE) continue;
            float t = age / LIFE;
            float r = (0.05F + 0.33F * (float) Math.sqrt(t)) * rs[i];
            float a = 0.6F * (1 - t) * (1 - t) * Math.min(1F, age * 0.5F);
            int light = LevelRenderer.getLightColor(level, POS.set(Mth.floor(rx[i]), Mth.floor(ry[i] + 0.01), Mth.floor(rz[i])));
            float c = 0.75F + 0.25F * LightTexture.block(light) / 15F;
            float x0 = (float) (rx[i] - r - cam.x), x1 = (float) (rx[i] + r - cam.x), z0 = (float) (rz[i] - r - cam.z), z1 = (float) (rz[i] + r - cam.z);
            float yy = (float) (ry[i] + 0.006 - cam.y);
            bb.vertex(m, x0, yy, z0).uv(0, 0).color(c, c, c * 1.05F, a).uv2(light).endVertex();
            bb.vertex(m, x0, yy, z1).uv(0, 1).color(c, c, c * 1.05F, a).uv2(light).endVertex();
            bb.vertex(m, x1, yy, z1).uv(1, 1).color(c, c, c * 1.05F, a).uv2(light).endVertex();
            bb.vertex(m, x1, yy, z0).uv(1, 0).color(c, c, c * 1.05F, a).uv2(light).endVertex();
            quads++;
        }
        finish(bb, quads);
    }

    private static void finish(BufferBuilder bb, int quads) {
        if (quads > 0) Tesselator.getInstance().end();
        else bb.end().release();
    }
}
