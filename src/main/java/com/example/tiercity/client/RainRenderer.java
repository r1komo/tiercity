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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * 판 아래 층의 비 줄기(바닐라 비 그림 방식). 기둥마다 RainMap의 '비가 닿는 높이'(지붕 아래에는 안 내림) ~ 위층 판 아랫면 사이를
 * 카메라 둘레(빠른 그래픽 6칸, 화려하게 10칸)에만 그린다.
 * 텍스처 rain_streaks.png(tools/textures/make_rain.py): 왼쪽 절반 = 가랑비(가늘고 짧고 성긴 방울, 천천히), 오른쪽 = 소나기(조금 길고 촘촘, 빠르게).
 * 비 굵기(RainState)에 따라 두 겹을 섞고 그리는 기둥 수를 줄이며, 바람에 날려 살짝 비스듬하다(가랑비가 더). 줄기는 세계 높이에 붙어 있어 위아래로 움직여도 미끄러지지 않는다.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class RainRenderer {
    private static final ResourceLocation STREAKS = new ResourceLocation(TierCityMod.MODID, "textures/environment/rain_streaks.png");
    private static final float[] SX = new float[1024], SZ = new float[1024];
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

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
        if (!RainState.ours(level)) return;
        float pt = e.getPartialTick();
        float rain = level.getRainLevel(pt);
        if (rain <= 0.01F) return;
        Vec3 cam = e.getCamera().getPosition();
        int k = LayeredCityChunkGenerator.layerAt(cam.y);
        if (k < 0 || !LayeredCityChunkGenerator.deckAbove(k) || k != RainMap.layer) return;
        float inten = RainState.intensity(level, pt), shower = RainState.shower(level, pt);
        int ceil = CityLayout.layerBottom(k + 1);
        int R = Minecraft.useFancyGraphics() ? 10 : 6;
        int bx = Mth.floor(cam.x), by = Mth.floor(cam.y), bz = Mth.floor(cam.z);
        double t = level.getGameTime() + pt;
        double wind = t / 20.0 / 240.0 + 0.6 * Math.sin(t / 20.0 / 47.0);             // 바람 방향(천천히 돎)
        float slant = 0.07F * (1 - shower) + 0.035F * shower;
        float wx = (float) Math.cos(wind) * slant, wz = (float) Math.sin(wind) * slant;
        float density = 0.45F + 0.55F * inten;                                      // 그리는 기둥 비율

        LightTexture lt = mc.gameRenderer.lightTexture();
        lt.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, STREAKS);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = e.getPoseStack().last().pose();
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        int quads = 0;
        for (int dz = -R; dz <= R; dz++) {
            for (int dx = -R; dx <= R; dx++) {
                int x = bx + dx, z = bz + dz;
                float surf = RainMap.surface(x, z);
                if (Float.isNaN(surf)) continue;
                int h = RainMap.hash(x, z);
                if ((h >>> 4 & 1023) / 1023F > density) continue;
                float lo = (float) Math.max(cam.y - R, surf), hi = (float) Math.min(cam.y + R, ceil);
                if (lo >= hi) continue;
                int idx = (dz + 16) * 32 + dx + 16;
                float sx = SX[idx] * 0.5F, sz = SZ[idx] * 0.5F;
                double ddx = x + 0.5 - cam.x, ddz = z + 0.5 - cam.z;
                float dist = (float) Math.sqrt(ddx * ddx + ddz * ddz) / R;
                float a0 = ((1.0F - dist * dist) * 0.5F + 0.5F) * rain;
                if (a0 <= 0) continue;
                int light = LevelRenderer.getLightColor(level, POS.set(x, Math.max(by, Mth.ceil(lo)), z));
                float hr = (h >>> 16 & 1023) / 1023F;
                float cx0 = (float) (x + 0.5 - cam.x), cz0 = (float) (z + 0.5 - cam.z);
                float yl = (float) (lo - cam.y), yh = (float) (hi - cam.y);
                float ox = wx * (hi - lo), oz = wz * (hi - lo);
                for (int layer = 0; layer < 2; layer++) {
                    float w = layer == 0 ? 1 - shower : shower;
                    if (w < 0.02F) continue;
                    float a = a0 * w * (layer == 0 ? 0.6F : 0.85F);
                    float speed = (layer == 0 ? 0.05F : 0.105F) * (0.85F + 0.3F * hr);  // 텍스처 높이(4칸)/틱
                    float v0 = (float) -((t * speed + hr * 7.31) % 1.0);
                    float u0 = layer * 0.5F, u1 = u0 + 0.5F;
                    float vt = -hi * 0.25F + v0, vb = -lo * 0.25F + v0;
                    bb.vertex(m, cx0 - sx + ox, yh, cz0 - sz + oz).uv(u0, vt).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                    bb.vertex(m, cx0 + sx + ox, yh, cz0 + sz + oz).uv(u1, vt).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                    bb.vertex(m, cx0 + sx, yl, cz0 + sz).uv(u1, vb).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                    bb.vertex(m, cx0 - sx, yl, cz0 - sz).uv(u0, vb).color(1.0F, 1.0F, 1.0F, a).uv2(light).endVertex();
                    quads++;
                }
            }
        }
        if (quads > 0) Tesselator.getInstance().end();
        else bb.end().release();
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        lt.turnOffLightLayer();
    }
}
