package com.example.tiercity;

/** 수조 시설 뒷벽을 허무는 건설 기계(v0.67): 시설마다 위 공간, 기계 길(벽 바깥 6칸, 길 양끝 +12)의 막힘과 바닥 구멍, 허물 벽 블록 수. */
public class AquaMach {
    static long seed = FacCheck.seed;
    static CityLayout.Params P = CityLayout.Params.DEFAULT;
    static final int K = 2;

    public static void main(String[] args) {
        int R = (int) (P.layerRadius(K) / FacilityLayout.CELL) + 1, sites = 0, ok = 0, bad = 0, holes = 0, lowCeil = 0;
        for (int i = -R; i <= R; i++) for (int j = -R; j <= R; j++) {
            FacilityLayout.FacSite s = FacilityLayout.site(P, seed, K, i, j);
            if (s == null || s.type != FacilityLayout.AQUARIUM) continue;
            sites++;
            DistrictLayout.Works w = FacilityLayout.aquaJob(seed, s);
            if (s.ceil - s.base < w.H + 32) { lowCeil++; continue; }
            int blocked = 0, hole = 0, wall = 0;
            for (int a = w.a0 - 12; a <= w.a1 + 12; a++) {
                for (int b = w.laneB - 3; b <= w.wb - 1; b++) {
                    int x = w.alongX ? a : b, z = w.alongX ? b : a;
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    for (int rel = 1; rel <= w.H + 26; rel++) {
                        String nm = CityLayout.block(seed, c, x, w.base + rel, z).toString();
                        if (!nm.equals("AIR") && !nm.equals("SNOW")) {
                            blocked++;
                            if (blocked < 4) System.out.println("    hit " + nm + " rel " + rel + " a-a0 " + (a - w.a0) + " b-wb " + (b - w.wb));
                            break;
                        }
                    }
                    if (Math.abs(b - w.laneB) <= 3 && CityLayout.block(seed, c, x, w.base, z).isAir()) hole++;
                }
                if (a >= w.a0 && a <= w.a1) {
                    int x = w.alongX ? a : w.wb, z = w.alongX ? w.wb : a;
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    for (int rel = 1; rel <= w.H; rel++) if (!CityLayout.block(seed, c, x, w.base + rel, z).isAir()) wall++;
                }
            }
            if (blocked == 0 && hole == 0) ok++; else bad++;
            holes += hole;
            System.out.printf("  (%d,%d) 바닥 %d 천장 %d 벽 블록 %d, 길 막힘 %d, 바닥 구멍 %d%n", s.cx, s.cz, s.base, s.ceil, wall, blocked, hole);
        }
        System.out.printf("수조 시설 %d: 기계 놓임 %d, 문제 %d, 위 공간 부족 %d, 바닥 구멍 합 %d%n", sites, ok + bad, bad, lowCeil, holes);
    }
}
