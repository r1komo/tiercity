package com.example.tiercity.client;

import com.example.tiercity.CityLayout;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * 판 아래 층의 비 줄기(바닐라 비 그림과 같은 방식·텍스처). 바닐라 비는 맨 위 판 높이에서 멈추므로, 여기서는 기둥마다
 * '위층 판 아랫면 ~ 그 아래 처음 막히는 블록'을 따로 구해 카메라 둘레(빠른 그래픽 6칸, 화려하게 10칸)에만 그린다.
 * 기둥 높이는 0.5초마다 또는 카메라가 한 칸 움직일 때만 다시 구한다(블록 조회 최대 약 1만 번).
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class RainRenderer {
    private static final ResourceLocation RAIN = new ResourceLocation("textures/environment/rain.png");
    private static final float[] SX = new float[1024], SZ = new float[1024];
    private static int[] tops = new int[0];
    private static int cx = Integer.MIN_VALUE, cy, cz, cr;
    private static long built = -100;

    static {
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                float f = j - 16, g = i - 16, d = (float) Math.sqrt(f * f + g * g);
                SX[i << 5 | j] = d == 0 ? 0 : -g / d;
                SZ[i << 5 | j] = d == 0 ? 0 : f / d;
            }
        }
    }

    private RainRenderer() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !TierCityEffects.ID.equals(level.dimensionType().effectsLocation())) return;
        float pt = e.getPartialTick();
        float rain = level.getRainLevel(pt);
        if (rain <= 0.01F) return;
        Vec3 cam = e.getCamera().getPosition();
        int k = LayeredCityChunkGenerator.layerAt(cam.y);
        if (k < 0 || !LayeredCityChunkGenerator.deckAbove(k)) return;
        int ceil = CityLayout.layerBottom(k + 1);
        int R = Minecraft.useFancyGraphics() ? 10 : 6;
        int bx = BlockPos.containing(cam).getX(), by = BlockPos.containing(cam).getY(), bz = BlockPos.containing(cam).getZ();
        long now = level.getGameTime();
        if (bx != cx || by != cy || bz != cz || R != cr || now - built >= 10) rebuild(level, bx, by, bz, R, ceil, now);

        LightTexture lt = mc.gameRenderer.lightTexture();
        lt.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, RAIN);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = e.getPoseStack().last().pose();
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int w = 2 * R + 1;
        for (int dz = -R; dz <= R; dz++) {
            for (int dx = -R; dx <= R; dx++) {
                int x = bx + dx, z = bz + dz;
                int top = tops[(dz + R) * w + dx + R];
                int lo = Math.max(by - R, top), hi = Math.min(by + R, ceil);
                if (lo >= hi) continue;
                int idx = (dz + 16) * 32 + dx + 16;
                double sx = SX[idx] * 0.5, sz = SZ[idx] * 0.5;
                long seed = (long) x * x * 3121L + x * 45238971L ^ (long) z * z * 418711L + z * 13761L;
                float jitter = 3.0F + (float) ((seed >>> 7) & 1023) / 1023.0F;
                int phase = (int) ((now + seed) & 31L);
                float v0 = -((float) phase + pt) / 32.0F * jitter;
                double ddx = x + 0.5 - cam.x, ddz = z + 0.5 - cam.z;
                float dist = (float) Math.sqrt(ddx * ddx + ddz * ddz) / R;
                float a = ((1.0F - dist * dist) * 0.5F + 0.5F) * rain;
                if (a <= 0) continue;
                int light = LevelRenderer.getLightColor(level, pos.set(x, Math.max(by, top), z));
                float x0 = (float) (x - cam.x - sx + 0.5), x1 = (float) (x - cam.x + sx + 0.5);
                float z0 = (float) (z - cam.z - sz + 0.5), z1 = (float) (z - cam.z + sz + 0.5);
                float yl = (float) (lo - cam.y), yh = (float) (hi - cam.y);
                bb.vertex(m, x0, yh, z0).uv(0.0F, lo * 0.25F + v0).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                bb.vertex(m, x1, yh, z1).uv(1.0F, lo * 0.25F + v0).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                bb.vertex(m, x1, yl, z1).uv(1.0F, hi * 0.25F + v0).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                bb.vertex(m, x0, yl, z0).uv(0.0F, hi * 0.25F + v0).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
            }
        }
        Tesselator.getInstance().end();
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        lt.turnOffLightLayer();
    }

    /** 기둥마다 비가 멈추는 높이(처음 막히는 블록 윗면). 카메라 위아래 R+2칸 안에 없으면 그 아래 끝. */
    private static void rebuild(ClientLevel level, int bx, int by, int bz, int R, int ceil, long now) {
        int w = 2 * R + 1;
        if (tops.length != w * w) tops = new int[w * w];
        int y0 = Math.min(ceil - 1, by + R + 2), y1 = by - R - 2;
        for (int dz = -R; dz <= R; dz++) {
            for (int dx = -R; dx <= R; dx++) {
                BlockPos hit = AmbientSounds.landing(level, bx + dx, y0, bz + dz, y1);
                tops[(dz + R) * w + dx + R] = hit == null ? y1 : hit.getY() + 1;
            }
        }
        cx = bx; cy = by; cz = bz; cr = R; built = now;
    }
}
