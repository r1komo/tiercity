package com.example.tiercity.client;

import com.example.tiercity.CanBlock;
import com.example.tiercity.CityLayout;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

/**
 * 판 아래 비가 닿는 곳(클라이언트 캐시). 기둥(x, z)마다 위층 판 아랫면에서 내려가며 처음 막히는 블록(가운데 점이 모양에 걸리는 블록이나 물)을 기록한다.
 * 비 줄기(RainRenderer), 웅덩이(PuddleRenderer), 처마·천장 물방울(Drips), 떨어진 물건 소리(AmbientSounds)가 함께 쓴다.
 * 64x64 고리 배열(플레이어 둘레 반지름 26칸)이고, 매 틱 가까운 곳부터 새 기둥을 최대 160개 구하고 아는 기둥 24개를 다시 구한다(블록이 바뀌어도 몇 초 안에 따라감).
 * 블록 조회는 공기뿐인 16칸 구역을 건너뛰어 기둥 하나에 수십 번 이내. 비가 오거나 땅이 젖어 있을 때만 돈다.
 */
final class RainMap {
    static final int N = 64, M = N - 1, R = 26, W = 2 * R + 1;
    static final int NONE = Integer.MIN_VALUE;
    static final byte KNOWN = 1, PUDDLE = 2, FLUID = 4, LAND_PUDDLE = 8;

    private static final int[] cx = new int[N * N], cz = new int[N * N];
    static final byte[] flags = new byte[N * N];
    /** 막는 블록의 y(없으면 NONE)와 그 윗면 높이(블록 안 0~1.5). */
    static final int[] hitY = new int[N * N];
    static final float[] top = new float[N * N];
    /** 윗면 재질(AmbientSounds.material). */
    static final byte[] mat = new byte[N * N];
    /** 물방울: 0 없음, 1 아랫면에서(배관·천장 새는 곳·차양), 2~5 처마 끝(방향 Direction 2D 번호)에서. */
    static final byte[] drip = new byte[N * N];
    /** 물방울이 맺히는 높이와(아랫면) 떨어져 닿는 높이·재질. */
    static final float[] dripFrom = new float[N * N], dripLand = new float[N * N];
    static final byte[] dripMat = new byte[N * N];
    /** 웅덩이 깊이 잡음(칸마다 반 칸 격자 4점: (0,0) (½,0) (0,½) (½,½)). */
    static final float[] depth = new float[N * N * 4];
    /** 물방울 박자(Drips). */
    static final float[] acc = new float[N * N];

    static int layer = NONE;
    private static int ceil, floor, cursor;
    private static float foundTop;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private RainMap() {}

    static int slot(int x, int z) { return (z & M) << 6 | (x & M); }

    static boolean known(int x, int z) {
        int s = slot(x, z);
        return (flags[s] & KNOWN) != 0 && cx[s] == x && cz[s] == z;
    }

    static int x(int s) { return cx[s]; }
    static int z(int s) { return cz[s]; }

    /** 비가 닿는 높이(블록 윗면). 모르면 NaN, 막는 것이 없으면 -무한. */
    static float surface(int x, int z) {
        if (!known(x, z)) return Float.NaN;
        int s = slot(x, z);
        return hitY[s] == NONE ? Float.NEGATIVE_INFINITY : hitY[s] + top[s];
    }

    static int hash(int x, int z) {
        int h = x * 0x27d4eb2d ^ z * 0x165667b1 ^ 0x5bd1e995;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        h *= 0x297a2d39;
        return h ^ h >>> 15;
    }

    static void clear() {
        Arrays.fill(flags, (byte) 0);
        layer = NONE;
    }

    static void tick(ClientLevel level, LocalPlayer p, int k) {
        if (k != layer) {
            clear();
            layer = k;
            ceil = CityLayout.layerBottom(k + 1) - 1;
            floor = CityLayout.layerBottom(k);
        }
        int px = p.getBlockX(), pz = p.getBlockZ();
        int budget = 160;
        for (int d = 0; d <= R && budget > 0; d++) {                       // 가까운 고리부터
            int n = d == 0 ? 1 : 8 * d;
            for (int j = 0; j < n && budget > 0; j++) {
                int dx, dz;
                if (d == 0) { dx = 0; dz = 0; }
                else if (j < 2 * d + 1) { dx = j - d; dz = -d; }
                else if (j < 4 * d + 2) { dx = j - 3 * d - 1; dz = d; }
                else if (j < 6 * d + 1) { dx = -d; dz = j - 5 * d - 1; }
                else { dx = d; dz = j - 7 * d; }
                int x = px + dx, z = pz + dz;
                if (!known(x, z) && compute(level, x, z)) budget--;
            }
        }
        for (int i = 0; i < 24; i++) {                                     // 아는 기둥 다시 구하기(블록 변화, 늦게 온 청크)
            cursor = (cursor + 1) % (W * W);
            compute(level, px + cursor % W - R, pz + cursor / W - R);
        }
    }

    /** 기둥 하나를 구한다. 청크가 없으면 false. */
    private static boolean compute(ClientLevel level, int x, int z) {
        LevelChunk ch = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (ch == null) return false;
        int s = slot(x, z);
        if (cx[s] != x || cz[s] != z || (flags[s] & KNOWN) == 0) {
            acc[s] = (hash(x, z) >>> 8 & 1023) / 1024F;
            for (int q = 0; q < 4; q++) depth[s * 4 + q] = noise(x + (q & 1) * 0.5, z + (q >> 1) * 0.5);
        }
        cx[s] = x;
        cz[s] = z;
        byte f = KNOWN;
        drip[s] = 0;
        int y = find(level, ch, x, z, ceil, floor, 0.5, 0.5);
        hitY[s] = y;
        if (y == NONE) {
            flags[s] = f;
            return true;
        }
        float t = foundTop;
        top[s] = t;
        BlockPos pos = POS.set(x, y, z);
        BlockState st = ch.getBlockState(pos);
        mat[s] = AmbientSounds.material(st);
        if (!st.getFluidState().isEmpty()) f |= FLUID;
        else if (puddleOk(level, ch, st, pos, t)) f |= PUDDLE;
        // 물방울 자리: 아랫면이 비어 있으면(배관·차양·지붕 = 새는 곳) 아래로, 처마 끝이면 옆 바깥으로
        int h = hash(x, z);
        if (st.getFluidState().isEmpty() && ch.getBlockState(POS.set(x, y - 1, z)).isAir()) {
            boolean metal = mat[s] == AmbientSounds.M_METAL;
            if ((h & 1023) < (metal ? 410 : 36)) {
                int land = find(level, ch, x, z, y - 1, floor, 0.5, 0.5);
                if (land != NONE && y - land >= 2) {
                    VoxelShape sh = st.getCollisionShape(level, POS.set(x, y, z));
                    drip[s] = 1;
                    dripFrom[s] = y + (float) (sh.isEmpty() ? 0 : sh.min(Direction.Axis.Y));
                    dripLand[s] = land + foundTop;
                    BlockState ls = ch.getBlockState(POS.set(x, land, z));
                    dripMat[s] = AmbientSounds.material(ls);
                    if (ls.getFluidState().isEmpty() && puddleOk(level, ch, ls, POS.set(x, land, z), foundTop)) f |= LAND_PUDDLE;
                }
            }
        } else if (t >= 1F && (h & 1023) < 230) {
            for (int i = 0; i < 4; i++) {
                Direction d = Direction.from2DDataValue((h >>> 12) + i & 3);
                int nx = x + d.getStepX(), nz = z + d.getStepZ();
                if (level.getBlockState(POS.set(nx, y, nz)).isAir() && level.getBlockState(POS.set(nx, y - 1, nz)).isAir()) {
                    drip[s] = (byte) (2 + d.get2DDataValue());
                    dripFrom[s] = y;
                    break;
                }
            }
        }
        flags[s] = f;
        return true;
    }

    /** 웅덩이가 생길 수 있는 윗면: 꽉 찬 평평한 윗면, 위가 비었고, 물이 스며들거나 튀어 나갈 재질이 아님. */
    private static boolean puddleOk(ClientLevel level, LevelChunk ch, BlockState st, BlockPos pos, float t) {
        if (t != 1F || !st.isFaceSturdy(level, pos, Direction.UP)) return false;
        if (!ch.getBlockState(pos.above()).isAir()) return false;
        if (st.is(BlockTags.LEAVES) || st.is(BlockTags.ICE) || st.is(Blocks.BARREL) || st.getBlock() instanceof CanBlock) return false;
        SoundType snd = st.getSoundType();
        return snd != SoundType.SAND && snd != SoundType.GRAVEL && snd != SoundType.SNOW && snd != SoundType.POWDER_SNOW
                && snd != SoundType.GLASS && snd != SoundType.WOOL && snd != SoundType.MOSS && snd != SoundType.MOSS_CARPET;
    }

    /** y0에서 y1까지 내려가며 점(x+fx, z+fz)에서 비를 막는 첫 블록의 y(없으면 NONE). 윗면 높이는 foundTop. */
    static int find(ClientLevel level, LevelChunk ch, int x, int z, int y0, int y1, double fx, double fz) {
        LevelChunkSection[] secs = ch.getSections();
        int y = Math.min(y0, ch.getMaxBuildHeight() - 1);
        while (y >= y1) {
            int si = ch.getSectionIndex(y);
            if (si < 0) return NONE;
            LevelChunkSection sec = secs[si];
            if (sec.hasOnlyAir()) {
                y = ((y >> 4) << 4) - 1;
                continue;
            }
            BlockState st = sec.getBlockState(x & 15, y & 15, z & 15);
            if (!st.isAir() && stops(level, st, POS.set(x, y, z), fx, fz)) return y;
            y--;
        }
        return NONE;
    }

    /** 이 블록이 점(fx, fz)에서 비를 막는지. 막으면 foundTop = 윗면 높이. */
    private static boolean stops(ClientLevel level, BlockState st, BlockPos pos, double fx, double fz) {
        FluidState fs = st.getFluidState();
        if (!fs.isEmpty()) {
            foundTop = Math.max(0.1F, fs.getHeight(level, pos));
            return true;
        }
        VoxelShape sh = st.getCollisionShape(level, pos);
        if (sh.isEmpty()) return false;
        if (sh == Shapes.block()) {
            foundTop = 1F;
            return true;
        }
        double best = -1;
        for (AABB a : sh.toAabbs()) {
            if (fx >= a.minX - 0.03 && fx <= a.maxX + 0.03 && fz >= a.minZ - 0.03 && fz <= a.maxZ + 0.03) best = Math.max(best, a.maxY);
        }
        if (best < 0) return false;
        foundTop = (float) Math.min(1.5, best);
        return true;
    }

    /** 빗방울 하나가 기둥 안의 점(fx, fz)에 닿는 블록(작은 블록은 점이 모양 밖이면 지나쳐 아래로). 결과 y(없으면 NONE), 높이는 lastTop. */
    static float lastTop;

    static int hitAt(ClientLevel level, int x, int z, double fx, double fz) {
        int s = slot(x, z);
        int y = hitY[s];
        if (y == NONE) return NONE;
        lastTop = top[s];
        BlockState st = level.getBlockState(POS.set(x, y, z));
        if (!st.getFluidState().isEmpty()) return y;
        VoxelShape sh = st.getCollisionShape(level, POS);
        if (sh == Shapes.block() || stops(level, st, POS, fx, fz)) {
            if (sh != Shapes.block()) lastTop = foundTop;
            return y;
        }
        LevelChunk ch = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (ch == null) return NONE;
        int y2 = find(level, ch, x, z, y - 1, Math.max(floor, y - 40), fx, fz);
        lastTop = foundTop;
        return y2;
    }

    // ---------------- 웅덩이 깊이 잡음 ----------------

    /** 부드러운 값 잡음 두 겹(7칸, 2.6칸) → 대략 0~1. */
    static float noise(double x, double z) {
        return (float) (0.68 * vnoise(x / 7.0, z / 7.0, 11) + 0.32 * vnoise(x / 2.6 + 17.3, z / 2.6 - 5.1, 29));
    }

    private static double vnoise(double x, double z, int salt) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz;
        double ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
        double a = lat(ix, iz, salt), b = lat(ix + 1, iz, salt), c = lat(ix, iz + 1, salt), d = lat(ix + 1, iz + 1, salt);
        return a + (b - a) * ux + (c - a) * uz + (a - b - c + d) * ux * uz;
    }

    private static double lat(int x, int z, int salt) {
        return (hash(x * 31 + salt, z * 17 - salt) >>> 8 & 0xFFFF) / 65535.0;
    }
}
