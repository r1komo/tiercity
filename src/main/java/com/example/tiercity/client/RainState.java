package com.example.tiercity.client;

import com.example.tiercity.LayeredCityChunkGenerator;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 판 아래 비의 상태(클라이언트만, 서버 부담 없음).
 * - 굵기: 세계 날씨는 비/맑음뿐이라, 시간에 따라 몇 분 단위로 천천히 바뀌는 굵기를 따로 둔다. 대부분 가랑비, 가끔(약 1/4) 소나기, 천둥이면 소나기.
 *   이보다 굵은 비는 없다(RainRenderer, AmbientSounds가 씀).
 * - 어두워짐: 바닐라는 세계 비 세기 그대로 하늘빛·기본 밝기·안개색을 낮춰 장대비처럼 어두워진다 → darkRain만큼만 남긴다
 *   (밝기는 TierCityEffects.adjustLightmapColors, 안개색은 여기).
 * - 젖음(wet): 비 오는 동안 차오르고(가랑비 약 0.7, 소나기 1) 그친 뒤 약 7분에 걸쳐 마른다. 웅덩이 크기와 처마 물방울(Drips)이 따른다.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class RainState {
    /** 땅이 젖은 정도 0~1. */
    static float wet;
    private static ClientLevel seen;

    private RainState() {}

    static boolean ours(ClientLevel level) {
        return level != null && TierCityEffects.ID.equals(level.dimensionType().effectsLocation());
    }

    static float smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return (float) (t * t * (3 - 2 * t));
    }

    /** 소나기 정도 0(가랑비) ~ 1(소나기). */
    static float shower(ClientLevel level, float pt) {
        double t = (level.getGameTime() + pt) / 20.0;
        double n = 0.5 + 0.3 * Math.sin(t / 61.0) + 0.14 * Math.sin(t / 27.0 + 1.7) + 0.06 * Math.sin(t / 11.0 + 4.1);
        return Math.max(smooth(0.64, 0.92, n), level.getThunderLevel(pt));
    }

    /** 비 굵기 0~1: 가랑비 약 0.3, 소나기 1. */
    static float intensity(ClientLevel level, float pt) {
        float rain = level.getRainLevel(pt);
        return rain <= 0.001F ? 0 : rain * (0.3F + 0.7F * shower(level, pt));
    }

    /** 화면을 어둡게 하는 비 세기(바닐라 rainLevel·thunderLevel 대신): 가랑비는 거의 그대로, 소나기도 반쯤만. */
    static float darkRain(ClientLevel level, float pt) {
        return level.getRainLevel(pt) * (0.1F + 0.4F * shower(level, pt));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null || mc.isPaused()) return;
        if (level != seen) {
            seen = level;
            wet = level.getRainLevel(1.0F) > 0.2F ? 0.5F : 0F;
            RainMap.clear();
            Drips.clear();
            PuddleRenderer.clear();
        }
        if (!ours(level)) return;
        float i = intensity(level, 1.0F);
        if (i > 0.02F) {
            float target = 0.55F + 0.45F * i;
            wet += wet < target ? Math.min(target - wet, (0.25F + i) / 2400F) : -Math.min(wet - target, 1F / 8000F);
        } else {
            wet = Math.max(0F, wet - 1F / 8000F);
        }
        int k = LayeredCityChunkGenerator.layerAt(p.getEyeY());
        if (k < 0 || !LayeredCityChunkGenerator.deckAbove(k) || (i <= 0.02F && wet <= 0.01F)) {
            Drips.clear();
            return;
        }
        RainMap.tick(level, p, k);
        Drips.tick(mc, level, p, i);
    }

    /** 바닐라가 비·천둥으로 어둡게 한 안개색을 darkRain만큼만 남긴다(물·용암 속은 바닐라도 안 어둡게 하므로 그대로). */
    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!ours(level) || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        float pt = (float) e.getPartialTick();
        float r = level.getRainLevel(pt), th = level.getThunderLevel(pt);
        if (r <= 0 && th <= 0) return;
        float d = darkRain(level, pt);
        float rg = (1 - d * 0.5F) / ((1 - r * 0.5F) * (1 - th * 0.5F));
        float b = (1 - d * 0.4F) / ((1 - r * 0.4F) * (1 - th * 0.5F));
        e.setRed(e.getRed() * rg);
        e.setGreen(e.getGreen() * rg);
        e.setBlue(e.getBlue() * b);
    }
}
