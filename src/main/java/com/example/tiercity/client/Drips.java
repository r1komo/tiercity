package com.example.tiercity.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * 맺힌 물방울(클라이언트만): 비에 젖은 배관·차양 아랫면, 지붕이 새는 곳, 처마 끝에서 물방울이 맺혔다가 떨어진다(바닐라 물방울 입자).
 * 자리와 박자는 기둥마다 정해져 있어 같은 곳에서 같은 간격으로 '똑, 똑' 떨어진다. 비 오는 동안은 빠르게, 그친 뒤에는 젖음(RainState.wet)이
 * 줄어드는 대로 느려지다가 자리마다 다른 때에 멈춘다. 떨어진 곳이 웅덩이면 물결과 '퐁' 소리, 아니면 재질 소리(초당 최대 3번).
 * 떨어진 곳이 평평하면 작은 물 고임(PuddleRenderer)도 생긴다.
 */
final class Drips {
    static final int MAX = 40;
    /** 둘레의 물방울 자리(RainMap 칸 번호)와 지금 고인 물 크기(0~1). */
    static final int[] spots = new int[MAX];
    static final float[] pool = new float[MAX];
    static final float[] poolX = new float[MAX], poolY = new float[MAX], poolZ = new float[MAX];
    static final boolean[] poolOk = new boolean[MAX];
    static int count;
    private static int rebuildCd;
    private static float budget;

    private Drips() {}

    static void clear() {
        count = 0;
        rebuildCd = 0;
    }

    static void tick(Minecraft mc, ClientLevel level, LocalPlayer p, float rainI) {
        if (--rebuildCd <= 0) {
            rebuildCd = 20;
            rebuild(p);
        }
        budget = Math.min(2F, budget + 0.15F);
        float wet = RainState.wet;
        boolean raining = rainI > 0.02F;
        for (int n = 0; n < count; n++) {
            int s = spots[n];
            int x = RainMap.x(s), z = RainMap.z(s);
            int h = RainMap.hash(x, z);
            float thr = 0.05F + 0.55F * (h >>> 8 & 255) / 255F;                 // 이 자리가 마르는 젖음
            float act = Math.max(0F, (wet - thr) / (1F - thr));
            pool[n] += ((raining ? 1F : act) - pool[n]) * 0.002F;
            if (!raining && act <= 0) continue;
            float base = 0.2F + 0.9F * (h >>> 16 & 255) / 255F;                // 방울/초
            float rate = raining ? base * (1.2F + 1.8F * rainI) : base * (0.15F + 0.85F * act);
            RainMap.acc[s] += rate / 20F;
            if (RainMap.acc[s] < 1F) continue;
            RainMap.acc[s] = Math.min(RainMap.acc[s] - 1F, 0.5F);
            emit(mc, level, p, n, s, x, z, h, raining);
        }
    }

    /** 플레이어 둘레 16칸 안의 물방울 자리(가까운 것부터 최대 40개). */
    private static void rebuild(LocalPlayer p) {
        int px = p.getBlockX(), pz = p.getBlockZ();
        int[] old = spots.clone();
        float[] oldPool = pool.clone();
        int oldCount = count;
        count = 0;
        for (int d = 0; d <= 16 && count < MAX; d++) {
            for (int dz = -d; dz <= d && count < MAX; dz++) {
                for (int dx = -d; dx <= d && count < MAX; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
                    int x = px + dx, z = pz + dz;
                    if (!RainMap.known(x, z)) continue;
                    int s = RainMap.slot(x, z);
                    if (RainMap.drip[s] == 0 || !locate(s, x, z)) continue;
                    float keep = 0F;
                    for (int i = 0; i < oldCount; i++) if (old[i] == s) keep = oldPool[i];
                    spots[count] = s;
                    pool[count] = keep;
                    poolX[count] = (float) lx;
                    poolY[count] = (float) ly;
                    poolZ[count] = (float) lz;
                    poolOk[count] = landPuddle;
                    count++;
                }
            }
        }
    }

    // 맺히는 점(sx, sy, sz)과 떨어져 닿는 점(lx, ly, lz)·재질·웅덩이 여부(locate가 채움)
    private static double sx, sy, sz, lx, ly, lz;
    private static byte landMat;
    private static boolean landPuddle;

    private static boolean locate(int s, int x, int z) {
        int h = RainMap.hash(x, z);
        int kind = RainMap.drip[s];
        if (kind == 1) {
            sx = x + 0.3 + 0.4 * (h >>> 3 & 15) / 15.0;
            sz = z + 0.3 + 0.4 * (h >>> 24 & 15) / 15.0;
            sy = RainMap.dripFrom[s] - 0.06;
            ly = RainMap.dripLand[s];
            landMat = RainMap.dripMat[s];
            landPuddle = (RainMap.flags[s] & RainMap.LAND_PUDDLE) != 0;
        } else {
            Direction d = Direction.from2DDataValue(kind - 2);
            int nx = x + d.getStepX(), nz = z + d.getStepZ();
            float surf = RainMap.surface(nx, nz);
            if (Float.isNaN(surf) || Float.isInfinite(surf)) return false;
            double side = 0.2 + 0.6 * (h >>> 3 & 15) / 15.0;
            sx = d.getStepX() != 0 ? x + 0.5 + d.getStepX() * 0.54 : x + side;
            sz = d.getStepZ() != 0 ? z + 0.5 + d.getStepZ() * 0.54 : z + side;
            sy = RainMap.dripFrom[s] - 0.06;
            ly = surf;
            int ns = RainMap.slot(nx, nz);
            landMat = RainMap.mat[ns];
            landPuddle = (RainMap.flags[ns] & RainMap.PUDDLE) != 0;
        }
        lx = sx;
        lz = sz;
        return sy - ly >= 0.8 && sy - ly <= 60;
    }

    private static void emit(Minecraft mc, ClientLevel level, LocalPlayer p, int n, int s, int x, int z, int h, boolean raining) {
        if (!locate(s, x, z)) return;
        int hang = raining ? 2 + (h & 3) : 6 + (h >>> 5 & 15);
        Particle q = mc.particleEngine.createParticle(ParticleTypes.DRIPPING_WATER, sx, sy, sz, 0, 0, 0);
        if (q != null) q.setLifetime(hang);
        int delay = hang + fallTicks(sy - ly) + 1;
        boolean water = landMat == AmbientSounds.M_WATER || landPuddle && (PuddleRenderer.waterAt(lx, lz) > 0.35F || pool[n] > 0.3F);
        if (water) PuddleRenderer.ripple(lx, ly, lz, delay, 0.7F);
        double d2 = p.distanceToSqr(lx, ly, lz);
        if (d2 > 14 * 14 || budget < 1F || raining && level.random.nextFloat() > 0.25F) return;   // 비 오는 중엔 빗소리에 묻히므로 가끔만
        budget -= 1F;
        SoundEvent ev = AmbientSounds.dropSound(water ? AmbientSounds.M_PUDDLE : landMat);
        if (ev == null) return;
        float pitch = 0.85F + 0.3F * (h >>> 20 & 255) / 255F;                    // 자리마다 같은 높이
        float vol = (raining ? 0.25F : 0.32F) * AmbientSounds.dropVolume(water ? AmbientSounds.M_PUDDLE : landMat);
        mc.getSoundManager().playDelayed(new SimpleSoundInstance(ev, SoundSource.WEATHER, vol, pitch, level.random, lx, ly, lz), delay);
    }

    /** 바닐라 떨어지는 물방울 입자(중력 0.06, 매 틱 0.98배)가 h칸 떨어지는 틱 수. */
    static int fallTicks(double h) {
        double y = 0, v = 0;
        int t = 0;
        while (y < h && t < 200) {
            v += 0.06;
            y += v;
            v *= 0.98;
            t++;
        }
        return t;
    }
}
