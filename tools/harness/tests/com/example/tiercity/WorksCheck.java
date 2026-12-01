package com.example.tiercity;

/**
 * 공사 현장(DistrictLayout.Works): 1·2층에서 개수(1000x1000당), 구획 만들기 시간,
 * 기계가 다니는 길과 팔이 도는 곳(길 ~ 작업 벽 사이, 높이 H+7까지)이 비어 있는지, 길 바닥이 단단한지, 한 곳의 위에서 본 지도.
 */
public class WorksCheck {
    public static void main(String[] args) {
        CityLayout.Params P = FacCheck.T;
        long seed = FacCheck.seed;
        int R = 20;
        for (int k = 0; k < 2; k++) {
            java.util.ArrayList<DistrictLayout.Works> all = new java.util.ArrayList<>();
            long t0 = System.nanoTime();
            int lots = 0;
            for (int i = -R; i <= R; i++) for (int j = -R; j <= R; j++) {
                lots++;
                for (DistrictLayout.Works w : DistrictLayout.worksInLot(P, seed, k, i, j)) all.add(w);
            }
            double ms = (System.nanoTime() - t0) / 1e6 / lots;
            double area = Math.pow((2 * R + 1) * DistrictLayout.ROAD_SPACING / 1000.0, 2);
            System.out.printf("layer %d: sites %d (per 1000x1000 %.2f), lot %.2fms%n", k, all.size(), all.size() / area, ms);
            int bad = 0, soft = 0, checked = 0;
            for (DistrictLayout.Works w : all) {
                if (checked >= 40) break;
                checked++;
                int blocked = 0, hole = 0;
                int bLo = Math.min(w.wb + w.sgn, w.laneB), bHi = Math.max(w.wb + w.sgn, w.laneB);
                for (int a = w.a0 - 12; a <= w.a1 + 12; a++) {
                    for (int b = Math.min(bLo, w.laneB - 3); b <= Math.max(bHi, w.laneB + 3); b++) {
                        int x = w.wx(a, b), z = w.wz(a, b);
                        CityLayout.Column c = CityLayout.column(P, seed, x, z);
                        boolean laneCell = Math.abs(b - w.laneB) <= 2;
                        if (!laneCell && (a < w.a0 - 1 || a > w.a1 + 1 || b < bLo || b > bHi)) continue;
                        int top = laneCell ? w.H + 24 : w.H + 24;
                        for (int rel = 1; rel <= top; rel++) {
                            String nm = CityLayout.block(seed, c, x, w.base + rel, z).toString(); if (!nm.equals("AIR") && !nm.equals("SNOW")) { blocked++; if (blocked < 4) System.out.println("    hit " + nm + " rel " + rel + " a " + a + " b " + b); break; }
                        }
                        if (laneCell && CityLayout.block(seed, c, x, w.base, z).isAir()) hole++;
                    }
                }
                if (blocked > 0) bad++;
                if (hole > 0) soft++;
                if (blocked > 0 || hole > 0) System.out.printf("  site (%d,%d): blocked %d, lane holes %d%n", w.spawnX(), w.spawnZ(), blocked, hole);
            }
            System.out.printf("  checked %d: blocked %d, holes %d%n", checked, bad, soft);
            if (k == 1 && !all.isEmpty()) map(P, seed, all.get(0));
        }
    }

    static void map(CityLayout.Params P, long seed, DistrictLayout.Works w) {
        System.out.printf("map base %d wall %d..%d lane %d start %d,%d%n", w.base, w.a0, w.a1, w.laneB, w.spawnX(), w.spawnZ());
        for (int rel : new int[]{1, 5}) {
            System.out.println(" rel " + rel);
            for (int z = w.z0 - 1; z <= w.z1 + 1; z++) {
                StringBuilder sb = new StringBuilder("  ");
                for (int x = w.x0 - 1; x <= w.x1 + 1; x++) {
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    String s = CityLayout.block(seed, c, x, w.base + rel, z).toString();
                    char ch = s.equals("AIR") ? '.' : s.contains("LIGHT_GRAY_CONCRETE") ? 'w' : s.contains("GRAY_CONCRETE") ? 'C'
                            : s.contains("BARS") ? '#' : s.contains("SMOOTH_STONE") ? '=' : s.contains("BARREL") ? 'B' : s.contains("WALL") ? '|' : s.equals("SNOW") ? '.' : s.contains("LAMP")||s.contains("FROG") ? '*' : '?';
                    if (x == w.spawnX() && z == w.spawnZ()) ch = 'M';
                    sb.append(ch);
                }
                System.out.println(sb);
            }
        }
    }
}
