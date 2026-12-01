package com.example.tiercity;

/** 탑 바깥 승강기(v0.70): 탑·승강기 개수, 객실 길(아래 승강장 ~ 위 승강장 + 3)의 막힘, 아래 승강장 바닥, 위 승강장 나가는 땅, 칠한 번호 칸 수, 단면 그림. */
public class ElevCheck {
    static long seed = FacCheck.seed;
    static CityLayout.Params P = CityLayout.Params.DEFAULT;

    public static void main(String[] args) {
        int R = (int) (P.layerRadius(0) / CityLayout.PILLAR_SPACING) + 1;
        int towers = 0, elevs = 0, blocked = 0, noFloor = 0, noExit = 0, paint = 0, shown = 0;
        int[] perK = new int[P.layers()];
        for (int i = -R; i <= R; i++) for (int j = -R; j <= R; j++) {
            int tx = i * CityLayout.PILLAR_SPACING, tz = j * CityLayout.PILLAR_SPACING;
            if (CityLayout.towerTopLayer(P, tx, tz) < 1) continue;
            towers++;
            for (CityLayout.Elev e : CityLayout.elevatorsNear(P, seed, tx, tz)) {
                elevs++;
                perK[e.k]++;
                int bl = 0, nf = 0, ne = 0, pt = 0;
                for (int a = e.r0; a <= e.r0 + 4; a++) for (int b = -2; b <= 2; b++) {
                    int x = e.wx(a, b), z = e.wz(a, b);
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    for (int y = e.carBottom(); y <= e.carTop() + 3; y++) {
                        String nm = CityLayout.block(seed, c, x, y, z).toString();
                        if (!nm.equals("AIR")) {
                            if (bl < 3) System.out.println("    막힘 " + nm + " a " + (a - e.r0) + " b " + b + " y-yB " + (y - e.yB));
                            bl++;
                            break;
                        }
                    }
                    if (CityLayout.block(seed, c, x, e.yB - 1, z).isAir()) nf++;
                }
                for (int b = -2; b <= 2; b++) {                     // 위 승강장에서 바깥으로 나가는 땅
                    int x = e.wx(e.r0 + 6, b), z = e.wz(e.r0 + 6, b);
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    if (CityLayout.block(seed, c, x, e.yT, z).isAir() || !CityLayout.block(seed, c, x, e.yT + 1, z).isAir()) ne++;
                    x = e.wx(e.r0 + 6, b); z = e.wz(e.r0 + 6, b);
                }
                for (int b = -30; b <= -5; b++) for (int a = e.r0 - 16; a <= e.r0; a++) {
                    int x = e.wx(a, b), z = e.wz(a, b);
                    CityLayout.Column c = CityLayout.column(P, seed, x, z);
                    for (int y = e.yB + 12; y < e.yB + 27; y++) if (CityLayout.block(seed, c, x, y, z).toString().equals("BLACK_CONCRETE")) pt++;
                }
                blocked += bl; noFloor += nf; noExit += ne; paint += pt;
                if (shown < 1 || bl + nf + ne > 0) {
                    System.out.printf("  탑 (%d,%d) %d층→%d층 방향 (%d,%d) r0 %d: 막힘 %d, 바닥 없음 %d, 위 출구 막힘 %d, 번호 칸 %d%n",
                            tx, tz, e.k, e.k + 1, e.ox, e.oz, e.r0, bl, nf, ne, pt);
                    if (shown++ < 1) section(e);
                }
            }
        }
        StringBuilder ks = new StringBuilder();
        for (int k = 0; k < perK.length; k++) ks.append(" ").append(k).append("→").append(k + 1).append(":").append(perK[k]);
        System.out.printf("탑 %d, 승강기 %d(%s), 객실 길 막힘 %d, 아래 바닥 없음 %d, 위 출구 막힘 %d, 번호 칸 %d%n",
                towers, elevs, ks, blocked, noFloor, noExit, paint);
    }

    /** b = 3(옆 틀) 단면: 가로 a(탑 쪽 → 바깥), 세로 y(위 승강장 둘레와 아래 승강장 둘레). */
    static void section(CityLayout.Elev e) {
        for (int[] range : new int[][]{{e.yT + CityLayout.ELEV_HEAD + 1, e.yT - 32}, {e.yB + 14, e.yB - 2}}) {
            for (int y = range[0]; y >= range[1]; y--) {
                StringBuilder sb = new StringBuilder(String.format("%4d ", y - e.yB));
                for (int a = e.r0 - 8; a <= e.r0 + 9; a++) {
                    for (int b : new int[]{3, 0}) {
                        int x = e.wx(a, b), z = e.wz(a, b);
                        String nm = CityLayout.block(seed, CityLayout.column(P, seed, x, z), x, y, z).toString();
                        sb.append(nm.equals("AIR") ? '.' : nm.contains("BLACKSTONE") ? '#' : nm.contains("BARS") ? '|' : nm.contains("ANDESITE") ? 'W'
                                : nm.contains("CONCRETE") ? '=' : '?');
                    }
                    sb.append(' ');
                }
                System.out.println(sb);
            }
            System.out.println();
        }
    }
}
