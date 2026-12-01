package com.example.tiercity.client;

import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 비가 만든 웅덩이를 밟으면 물이 튄다: 발걸음마다(약 1.65칸) 작은 물보라·물결·찰박 소리, 뛰어내려 착지하면 더 크게(떨어진 높이만큼, 최대 3칸 기준).
 * 웅덩이 판정은 PuddleRenderer.waterAt(그려지는 웅덩이와 같은 값)과 RainMap의 비 닿는 높이(발이 그 윗면에 있을 때만). 둘레 24칸 안의 사람 모두.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class PuddleSplash {
    private static final class St {
        double x, z, peak;
        float dist;
        boolean ground;
    }

    private static final Map<Integer, St> ST = new HashMap<>();
    static final float STEP = 1.65F;

    private PuddleSplash() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        if (RainState.wet <= 0.02F) {
            ST.clear();
            return;
        }
        if ((level.getGameTime() & 255) == 0) ST.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player));
        for (Player p : level.players()) {
            if (p.isSpectator() || p.distanceToSqr(mc.player) > 24 * 24) continue;
            St s = ST.get(p.getId());
            if (s == null) {
                s = new St();
                s.x = p.getX(); s.z = p.getZ(); s.peak = p.getY(); s.ground = p.onGround();
                ST.put(p.getId(), s);
                continue;
            }
            boolean g = p.onGround() && !p.isPassenger();
            double dx = p.getX() - s.x, dz = p.getZ() - s.z;
            s.x = p.getX(); s.z = p.getZ();
            if (g && !s.ground) {                                       // 착지
                double fall = s.peak - p.getY();
                if (fall > 0.4) splash(level, p, (float) Mth.clamp(0.9 + fall * 0.5, 1.2, 2.4), true);
                s.dist = 0;
            } else if (g) {
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < 1.0F) s.dist += d;
                if (s.dist >= STEP) {
                    s.dist -= STEP;
                    splash(level, p, p.isCrouching() ? 0.45F : p.isSprinting() ? 1.15F : 0.85F, false);
                }
            }
            s.peak = g ? p.getY() : Math.max(s.peak, p.getY());
            s.ground = g;
        }
    }

    /** power: 발걸음 약 0.45~1.15, 착지 1.2~2.4. */
    private static void splash(ClientLevel level, Player p, float power, boolean land) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        float surf = RainMap.surface(Mth.floor(x), Mth.floor(z));
        if (Float.isNaN(surf) || Float.isInfinite(surf) || Math.abs(surf - y) > 0.15) return;
        float w = PuddleRenderer.waterAt(x, z);
        if (w < 0.2F) return;
        RandomSource r = level.random;
        float k = power * (0.4F + 0.6F * w);
        int n = (int) (k * (land ? 26 : 9));
        double spread = land ? 0.55 : 0.3;
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Mth.TWO_PI, d = spread * (0.3 + 0.7 * r.nextDouble());
            double sp = (land ? 0.16 : 0.09) * k * (0.5 + r.nextDouble());
            level.addParticle(ParticleTypes.SPLASH, x + Math.cos(a) * d, surf + 0.05, z + Math.sin(a) * d,
                    Math.cos(a) * sp, (land ? 0.25 : 0.15) * (0.6 + 0.6 * r.nextDouble()), Math.sin(a) * sp);
        }
        if (land) {                                                         // 튀어 오른 굵은 물방울
            for (int i = 0; i < (int) (6 * k); i++) {
                double a = r.nextDouble() * Mth.TWO_PI;
                level.addParticle(ParticleTypes.FALLING_WATER, x + Math.cos(a) * 0.4, surf + 0.2 + r.nextDouble() * 0.5, z + Math.sin(a) * 0.4, 0, 0, 0);
            }
            PuddleRenderer.ripple(x, surf, z, 0, 1.6F + 0.4F * k);
            PuddleRenderer.ripple(x + r.nextGaussian() * 0.3, surf, z + r.nextGaussian() * 0.3, 3, 1.1F);
        } else {
            PuddleRenderer.ripple(x, surf, z, 0, 0.8F + 0.4F * k);
        }
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                land ? TierCityMod.SND_PUDDLE_LAND.get() : TierCityMod.SND_PUDDLE_STEP.get(), SoundSource.PLAYERS,
                Math.min(1.0F, (land ? 0.55F : 0.3F) * k), (land ? 0.9F : 1.0F) + r.nextFloat() * 0.15F, r, x, surf, z));
    }
}
