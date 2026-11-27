package com.example.tiercity;

import java.util.ArrayList;
import java.util.List;

/**
 * 템플릿 구조물(.nbt)을 놓을 자리. 층마다 CELL 칸 격자에서 30% 칸에 한 자리를 뽑고,
 * 발자국(±R) 안이 판 위의 빈 땅(건물·탑·가로등·전봇대가 없음)이고 높이 차가 1 이하일 때만 쓴다.
 * 어떤 템플릿을 놓을지는 pick(템플릿 목록 크기로 나눈 나머지), 회전은 rot(0~3).
 * 순수 함수라서 하네스로 검사할 수 있다(실제 배치는 TemplatePlacer).
 */
final class TemplateSites {
    private TemplateSites() {}

    static final int CELL = 176;
    static final int R = 7;            // 발자국 반폭(템플릿은 15x15 이하)
    static final double CHANCE = 0.3;

    record Spot(int x, int z, int y, int k, int pick, int rot) {}

    static Spot spot(CityLayout.Params p, long seed, int k, int ci, int cj) {
        if (CityLayout.hash01(seed, ci, cj, 9800 + k) >= CHANCE) return null;
        int x = ci * CELL + 16 + CityLayout.rand(seed, ci, cj, 9801 + k, CELL - 32);
        int z = cj * CELL + 16 + CityLayout.rand(seed, cj, ci, 9802 + k, CELL - 32);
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
        return new Spot(x, z, lo + 1, k, CityLayout.rand(seed, ci, cj, 9803 + k, 1 << 16), CityLayout.rand(seed, cj, ci, 9804 + k, 4));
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
                    int x = ci * CELL + 16 + CityLayout.rand(seed, ci, cj, 9801 + k, CELL - 32);
                    int z = cj * CELL + 16 + CityLayout.rand(seed, cj, ci, 9802 + k, CELL - 32);
                    if (x + m < x0 || x - m > x0 + 15 || z + m < z0 || z - m > z0 + 15) continue;
                    Spot s = spot(p, seed, k, ci, cj);
                    if (s != null) out.add(s);
                }
            }
        }
        return out;
    }
}
