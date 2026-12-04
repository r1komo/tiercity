package com.example.tiercity;

import java.util.ArrayList;
import java.util.List;

/**
 * 템플릿 구조물(.nbt)을 놓을 자리. 층마다 CELL(112) 칸 격자에서 45% 칸에 한 자리를 뽑고,
 * 발자국(±R) 안이 판 위의 빈 땅(건물·탑·가로등·전봇대가 없음)이고 높이 차가 1 이하일 때만 쓴다.
 * 어떤 템플릿을 놓을지는 pick(템플릿 목록 크기로 나눈 나머지), 회전은 rot(0~3).
 * 순수 함수라서 하네스로 검사할 수 있다(실제 배치는 TemplatePlacer).
 */
final class TemplateSites {
    private TemplateSites() {}

    static final int CELL = 112;
    static final int R = 7;            // 발자국 반폭(템플릿은 15x15 이하)
    static final double CHANCE = 0.45;

    /** road = 도로 위 차량 잔해(폴더 {층}_road, 길 방향으로 돌림). */
    record Spot(int x, int z, int y, int k, int pick, int rot, boolean road) {}

    static final int TRIES = 6;        // 칸마다 자리 후보 수(앞에서부터 처음 맞는 곳)
    private static final Spot NONE = new Spot(0, 0, 0, -1, 0, 0, false);
    private static final ThreadLocal<java.util.HashMap<Long, Spot>> CACHE = ThreadLocal.withInitial(java.util.HashMap::new);

    private static int candX(long seed, int k, int ci, int cj, int n) { return ci * CELL + 16 + CityLayout.rand(seed, ci, cj, 9801 + k + 40 * n, CELL - 32); }

    private static int candZ(long seed, int k, int ci, int cj, int n) { return cj * CELL + 16 + CityLayout.rand(seed, cj, ci, 9802 + k + 40 * n, CELL - 32); }

    static Spot spot(CityLayout.Params p, long seed, int k, int ci, int cj) {
        if (CityLayout.hash01(seed, ci, cj, 9800 + k) >= CHANCE) return null;
        java.util.HashMap<Long, Spot> cache = CACHE.get();
        long key = CityLayout.hash(seed ^ CityLayout.pmix(p), ci, cj, 9806 + 31 * k);
        Spot c = cache.get(key);
        if (c == null) {
            c = NONE;
            for (int n = 0; n < TRIES && c == NONE; n++) {
                Spot s = tryAt(p, seed, k, ci, cj, candX(seed, k, ci, cj, n), candZ(seed, k, ci, cj, n));
                if (s != null) c = s;
            }
            if (cache.size() > 2048) cache.clear();
            cache.put(key, c);
        }
        return c == NONE ? null : c;
    }

    private static Spot tryAt(CityLayout.Params p, long seed, int k, int ci, int cj, int x, int z) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -R; dx <= R; dx += R) {
            for (int dz = -R; dz <= R; dz += R) {
                CityLayout.Column c = CityLayout.column(p, seed, x + dx, z + dz);
                if (k >= c.layers().length) return null;
                CityLayout.Layer l = c.layers()[k];
                if (l == null || c.hasTower() || c.hasPillar() || c.hall() != null) return null;
                DistrictLayout.Decor d = c.decor()[k];
                if (d != null && (d.st != null || d.light != DistrictLayout.L_NONE || d.pole != 0)) return null;
                int t = d != null ? d.top + d.pile : l.maxY();
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
            }
        }
        if (hi - lo > 1) return null;
        // 가장 낮은 땅 위에 앉힌다(템플릿의 공기는 무시하고 놓으므로 한 칸 높은 땅은 그대로 남아 뜨는 곳이 없다)
        return new Spot(x, z, lo + 1, k, CityLayout.rand(seed, ci, cj, 9803 + k, 1 << 16), CityLayout.rand(seed, cj, ci, 9804 + k, 4), false);
    }


    // ---------------- 도로 위 차량 잔해 ----------------
    static final double ROAD_CHANCE = 0.55;   // 큰길 한 구간(교차로 사이)마다 한 대 있을 확률
    static final int HALF_LEN = 6, HALF_W = 2;

    /** axis 0 = 남북 큰길 i(구간 j), 1 = 동서 큰길 j(구간 i). 차선 한쪽(가운데에서 반폭의 절반)에 길 방향으로 놓는다. */
    static Spot roadSpot(CityLayout.Params p, long seed, int k, int axis, int i, int j) {
        if (DistrictLayout.isFinalLayer(p, k)) return null;
        if (CityLayout.hash01(seed, i * 2 + axis, j, 9810 + k) >= ROAD_CHANCE) return null;
        int line = axis == 0 ? DistrictLayout.lineX(seed, k, i) : DistrictLayout.lineZ(seed, k, j);
        int a0 = (axis == 0 ? DistrictLayout.lineZ(seed, k, j) : DistrictLayout.lineX(seed, k, i)) + DistrictLayout.roadHalf(k) + HALF_LEN + 6;
        int a1 = (axis == 0 ? DistrictLayout.lineZ(seed, k, j + 1) : DistrictLayout.lineX(seed, k, i + 1)) - DistrictLayout.roadHalf(k) - HALF_LEN - 6;
        if (a1 <= a0) return null;
        int along = a0 + CityLayout.rand(seed, i * 2 + axis, j, 9811 + k, a1 - a0);
        boolean left = CityLayout.hash01(seed, i * 2 + axis, j, 9812 + k) < 0.5;
        int ln = Math.max(2, DistrictLayout.roadHalf(k) / 2);   // 차선 가운데쯤
        int lat = left ? -ln : ln;
        int x = axis == 0 ? line + lat : along, z = axis == 0 ? along : line + lat;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int t = -HALF_LEN; t <= HALF_LEN; t += 2) {
            for (int w = -HALF_W; w <= HALF_W; w += 2) {
                int cx = axis == 0 ? x + w : x + t, cz = axis == 0 ? z + t : z + w;
                CityLayout.Column c = CityLayout.column(p, seed, cx, cz);
                if (k >= c.layers().length || c.layers()[k] == null || c.hasTower() || c.hasPillar()) return null;
                DistrictLayout.Decor d = c.decor()[k];
                if (d == null || d.st != null || d.light != DistrictLayout.L_NONE || d.pole != 0) return null;
                if (d.surface != DistrictLayout.S_ROAD && d.surface != DistrictLayout.S_PAINT) return null;
                lo = Math.min(lo, d.top + d.pile);
                hi = Math.max(hi, d.top + d.pile);
            }
        }
        if (hi - lo > 1) return null;
        // 템플릿은 x 방향으로 길다: 남북 길이면 90/270도, 동서 길이면 0/180도(차선에 따라 마주 보게)
        int rot = axis == 0 ? (left ? 1 : 3) : (left ? 2 : 0);
        return new Spot(x, z, lo + 1, k, CityLayout.rand(seed, i * 2 + axis, j, 9813 + k, 1 << 16), rot, true);
    }

    private static void roadNear(CityLayout.Params p, long seed, int x0, int z0, List<Spot> out) {
        int m = HALF_LEN + 2, RS = DistrictLayout.ROAD_SPACING, J = DistrictLayout.ROAD_JITTER;
        for (int k = 0; k < p.layers(); k++) {
            if (DistrictLayout.isFinalLayer(p, k)) continue;
            for (int i = Math.floorDiv(x0 - J - m, RS); i <= Math.floorDiv(x0 + 15 + J + m, RS); i++) {
                int lx = DistrictLayout.lineX(seed, k, i);
                if (lx + m >= x0 && lx - m <= x0 + 15) {
                    for (int j = Math.floorDiv(z0 - J - RS, RS); j <= Math.floorDiv(z0 + 15 + J, RS) + 1; j++) {
                        Spot s = roadSpot(p, seed, k, 0, i, j);
                        if (s != null && s.z() + m >= z0 && s.z() - m <= z0 + 15) out.add(s);
                    }
                }
            }
            for (int j = Math.floorDiv(z0 - J - m, RS); j <= Math.floorDiv(z0 + 15 + J + m, RS); j++) {
                int lz = DistrictLayout.lineZ(seed, k, j);
                if (lz + m >= z0 && lz - m <= z0 + 15) {
                    for (int i = Math.floorDiv(x0 - J - RS, RS); i <= Math.floorDiv(x0 + 15 + J, RS) + 1; i++) {
                        Spot s = roadSpot(p, seed, k, 1, i, j);
                        if (s != null && s.x() + m >= x0 && s.x() - m <= x0 + 15) out.add(s);
                    }
                }
            }
        }
    }

    /** 이 청크(최소 좌표 x0, z0)에 걸치는 모든 층의 자리. */
    static List<Spot> spotsNear(CityLayout.Params p, long seed, int x0, int z0) {
        List<Spot> out = new ArrayList<>(2);
        int m = R + 1;
        for (int k = 0; k < p.layers(); k++) {
            for (int ci = Math.floorDiv(x0 - m, CELL); ci <= Math.floorDiv(x0 + 15 + m, CELL); ci++) {
                for (int cj = Math.floorDiv(z0 - m, CELL); cj <= Math.floorDiv(z0 + 15 + m, CELL); cj++) {
                    // 자리가 이 청크에서 너무 멀면 검사(비쌈)도 하지 않는다
                    int sx0 = ci * CELL + 16, sz0 = cj * CELL + 16;
                    if (sx0 - m > x0 + 15 || sx0 + CELL - 32 + m < x0 || sz0 - m > z0 + 15 || sz0 + CELL - 32 + m < z0) continue;
                    if (CityLayout.hash01(seed, ci, cj, 9800 + k) >= CHANCE) continue;
                    boolean near = false;
                    for (int n = 0; n < TRIES && !near; n++) {
                        int x = candX(seed, k, ci, cj, n), z = candZ(seed, k, ci, cj, n);
                        near = !(x + m < x0 || x - m > x0 + 15 || z + m < z0 || z - m > z0 + 15);
                    }
                    if (!near) continue;
                    Spot s = spot(p, seed, k, ci, cj);
                    if (s != null && !(s.x() + m < x0 || s.x() - m > x0 + 15 || s.z() + m < z0 || s.z() - m > z0 + 15)) out.add(s);
                }
            }
        }
        roadNear(p, seed, x0, z0, out);
        return out;
    }
}
