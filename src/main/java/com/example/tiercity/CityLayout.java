package com.example.tiercity;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/**
 * 층상 도시 레이아웃 (v2 = 빌드 2a).
 * (params, seed, x, z) -> 컬럼 사양을 돌려주는 순수 함수 집합. 청크 경계와 무관하게 항상 같은 결과.
 *
 *  - 층: 월드 원점 중심의 원판이 최대 4겹. 반지름은 위로 갈수록 로그 함수꼴로 줄어든다(Params.layerRadius).
 *  - 조각: 휘어진 격자(줄마다 어긋나고 폭이 다른 사각형, 경계선이 완만히 휘어 있음). 모든 층이 같은 조각 배치를 공유한다.
 *  - 구멍: 최하층에만 있다(이웃과 뭉치지 않아 대개 조각 하나 크기). 위층은 아랫면이 하늘 창이라 탈락하지 않는다.
 *  - 아랫면: 모든 층이 완전히 평평하다. 가장자리는 90도로 꺾이는 지그재그가 원을 따라간다.
 *  - 높이/균열/잔해 비탈: 층마다 독립. 아랫면은 조각과 무관하게 이어지고 윗면만 조각별로 오르내린다.
 *  - 탑: 768 간격 격자. 위층까지 닿는 자리의 기둥은 모두 속이 빈 연락탑이다(지름 220 원기둥: 벽 + 가운데 심 + 안쪽 나선 경사로 + 바깥 나선 계단).
 *    층마다 출입구가 있고, 탑 주변 판은 평평한 광장으로 남는다. 일부 탑은 벽이 뜯겨 있고 그중 일부는 경사로가 끊겨 있다.
 *  - 기둥: 최하층만 덮는 자리의 기둥은 속이 찬 기둥이다. 일부는 기울어져 있고, 판이 없는 자리에서는 부러져 철근이 솟아 있다.
 * 지면은 없다. 인공 계단은 없다.
 */
public final class CityLayout {
    public static final int MIN_Y = 0;
    public static final int HEIGHT = 1536;         // v0.72: 원작처럼 층 사이가 아득히 높게(층 간격 384)

    public static final int LEVEL_BASE = 224;      // 최하층 판 윗면 기준 y(아래로 배관 공간이 넉넉하도록 높임)
    public static final int LAYER_SPACING = 384;   // 층 간격(v0.72, 예전 160)
    public static final int MAX_LAYERS = 4;
    public static final int UNDER = 30;            // 판 아랫면: 층 기준 높이에서 이만큼 아래의 완전한 평면(윗면만 오르내림)
    public static final int RIM_STEP = 16;         // 가장자리 지그재그의 한 칸(90도로 꺾이며 원을 따라감)
    public static final int CRACK_DEPTH = 4;       // 위층 균열은 윗면만 이만큼 파인다(아랫면은 막혀 있음)
    public static final int MIN_THICK = 5;         // 가장 낮게 가라앉은 곳의 최소 두께

    public static final int PILLAR_SPACING = 768;  // 탑/기둥 격자 간격
    public static final int PILLAR_R = 40;         // 탑/기둥 맨 위 바깥 반지름
    public static final double PILLAR_TAPER = 0.025;   // 아래로 내려갈수록 늘어나는 반지름(블록당)
    public static final int PILLAR_MAX_R = 58;

    public static final int TOWER_R = 110;         // 연락탑 바깥 반지름(v0.72: 원작 3화 그림처럼 거대한 매끈한 원기둥, 지름 220)
    public static final int TOWER_RI = 105;        // 벽 안쪽 반지름(벽 두께 5)
    public static final int TOWER_RC = 26;         // 가운데 심 반지름
    public static final int RAMP_IN = 88;          // 안쪽 나선 경사로의 안쪽 끝(벽까지 폭 17, 원작 8화: 탑 안 나선 경사로를 차로 오름)
    public static final int RAMP_PITCH = 128;      // 안쪽 경사로 한 바퀴에 오르는 높이(층 사이 3바퀴)
    public static final int STAIR_W = 3;           // 바깥 나선 계단 폭(벽 바깥 R+1 ~ R+3, R+4는 난간 기둥 줄)
    public static final int STAIR_PITCH = 96;      // 바깥 나선 계단 한 바퀴 높이(층 사이 4바퀴, 그림의 비스듬한 점선)
    public static final int TOWER_OUT = TOWER_R + STAIR_W + 1;   // 계단 난간까지 포함한 탑 바깥 끝
    public static final int RAMP_THICK = 4;
    public static final int DOOR_HALF_W = 7;       // 출입구 폭의 절반
    public static final int DOOR_H = 8;
    public static final int PLAZA_R = 150;         // 탑 주변 평평한 광장 반지름(탑 중심 기준)
    public static final int PLAZA_BLEND = 28;      // 광장에서 주변 판 높이로 이어지는 구간
    public static final int TILT_SPAN = 128;       // 기울어짐이 적용되는 위쪽 구간 길이
    public static final int TILT_MARGIN = 13;      // 기울어진 기둥이 옆으로 밀려나는 최대 거리 + 여유
    public static final double PIT_THRESHOLD = 0.84;   // 값이 클수록 기둥 표면 파임이 드묾
    public static final int REBAR_DIST = 24;       // 철근 묶음이 기둥 중심에서 떨어진 거리(4방향)

    public static final int PROTECT_R = 800;       // 최하층 중심 보호 반경: 조각이 제거되지 않음
    public static final int SKY_R = 600;           // 스폰 주변 보호 반경(잔해를 두지 않음)
    public static final double TALUS_MAX_NEIGHBORS = 1;   // (설명용) 조각마다 비탈이 생기는 방향은 하나

    /** 설정 파일에서 읽어 온 값. radius는 최하층 반지름. */
    public record Params(int radius, int spawnX, int spawnZ, int fragmentSize, int heightRange,
                         int bigStep, double bigProb, double removalBase, double removalRim,
                         double crackHalfMax, double crackChance, double terrainAmp, double tiltMax,
                         double talusChance, int talusMaxHeight, int layers, int topRadius, double debrisChance, int holeMax,
                         double buildingDensity, int buildingMaxHeight) {
        public static final Params DEFAULT =
                new Params(80000, 300, 0, 96, 2, 8, 0.03, 0.08, 0.25, 2.0, 0.2, 10.0, 0.06, 0.4, 5, 4, 4000, 0.75, 0, 1.0, 160);

        /** k층(0 = 최하층)의 반지름: R(k) = R0 - b*ln(1+k), 최상층에서 topRadius. */
        public double layerRadius(int k) {
            if (layers <= 1) return radius;
            double top = Math.min(topRadius, radius);
            double b = (radius - top) / Math.log(layers);
            return radius - b * Math.log(1 + k);
        }
    }

    /** 기둥 하나의 고유 속성(좌표와 시드로 결정). */
    static final class Pillar {
        final int cx, cz;
        final double slopeX, slopeZ;   // 위쪽 TILT_SPAN 구간에서 아래로 갈수록 밀려나는 비율
        final int brk;                 // 부러진 깊이
        final double planeA, planeB;   // 파단면 기울기
        final double rebarAng;         // 철근 묶음 4개의 배치 회전각
        Pillar(int cx, int cz, double slopeX, double slopeZ, int brk, double planeA, double planeB, double rebarAng) {
            this.cx = cx; this.cz = cz; this.slopeX = slopeX; this.slopeZ = slopeZ;
            this.brk = brk; this.planeA = planeA; this.planeB = planeB; this.rebarAng = rebarAng;
        }
    }

    /** 층을 잇는 탑 하나의 고유 속성. */
    static final class Tower {
        final int cx, cz, topLayer, wallTop;
        final boolean broken, rampGap;
        final double tearAng, tearHalf, gapAng;
        final int tearY0, tearY1;
        /** 탑 바깥 벽의 임시 승강기들(없으면 빈 배열). */
        Elev[] elevs = new Elev[0];
        Tower(int cx, int cz, int topLayer, boolean broken, double tearAng, double tearHalf, int tearY0, int tearY1,
              boolean rampGap, double gapAng) {
            this.cx = cx; this.cz = cz; this.topLayer = topLayer; this.wallTop = layerBase(topLayer);
            this.broken = broken; this.tearAng = tearAng; this.tearHalf = tearHalf;
            this.tearY0 = tearY0; this.tearY1 = tearY1; this.rampGap = rampGap; this.gapAng = gapAng;
        }
    }

    /**
     * 층을 잇는 탑 바깥 벽을 따라 k층에서 k+1층으로 오르는 임시 승강기(원작 3화: 탑 안의 진짜 승강기는 아무도 움직일 줄 몰라 바깥에 따로 만든 것).
     * 방향 (ox, oz)는 축에 맞춤. 지역 좌표 a = 탑 중심에서 바깥으로, b = 옆. 객실 5x5 = a ∈ [r0, r0+4], |b| ≤ 2.
     * 틀 = a ∈ [r0-1, r0+5], |b| ≤ 3(모서리 기둥·가이드 레일·가로대), 위층 판에는 객실 자리만큼 구멍, 위 승강장 위로 머리 틀(ELEV_HEAD).
     */
    public static final class Elev {
        public final int cx, cz, k, ox, oz, r0, yB, yT, wallTop;
        Elev(int cx, int cz, int k, int ox, int oz, int r0, int wallTop) {
            this.cx = cx; this.cz = cz; this.k = k; this.ox = ox; this.oz = oz; this.r0 = r0;
            this.yB = layerBase(k); this.yT = layerBase(k + 1); this.wallTop = wallTop;
        }
        public int a(int x, int z) { return (x - cx) * ox + (z - cz) * oz; }
        public int b(int x, int z) { return -(x - cx) * oz + (z - cz) * ox; }
        public int wx(int a, int b) { return cx + ox * a - oz * b; }
        public int wz(int a, int b) { return cz + oz * a + ox * b; }
        /** 객실 가운데(블록 중심 포함). */
        public double carX() { return wx(r0 + 2, 0) + 0.5; }
        public double carZ() { return wz(r0 + 2, 0) + 0.5; }
        /** 객실(엔티티, 바닥판 두께 1) 높이: 아래·위 승강장. 바닥판 윗면이 판 윗면 + 1(서는 높이)과 같다. 아래 승강장은 판 윗면 한 칸을 파낸 자리에 앉음. */
        public int carBottom() { return yB; }
        public int carTop() { return yT; }
        /** 레버(승강장마다, 열린 쪽 모서리 기둥 안쪽 면, 가슴 높이). */
        public int leverA() { return r0 + 5; }
        public int leverDir() {
            int dx = oz, dz = -ox;                                          // -b 방향(객실 쪽을 봄)
            return dx > 0 ? 2 : dx < 0 ? 3 : dz > 0 ? 0 : 1;
        }
        public int headY() { return yT + ELEV_HEAD; }
        /** 승강장 쪽(열린 쪽) 방향 인덱스: 0 S(+z), 1 N, 2 E(+x), 3 W. */
        public int openDir() { return ox > 0 ? 2 : ox < 0 ? 3 : oz > 0 ? 0 : 1; }
        boolean inCar(int x, int z) {
            int a = a(x, z), b = b(x, z);
            return a >= r0 && a <= r0 + 4 && Math.abs(b) <= 2;
        }
        boolean covers(int x, int z) {
            int a = a(x, z), b = b(x, z);
            return a >= r0 - 14 && a <= r0 + 7 && Math.abs(b) <= 27;
        }
    }

    public static final int ELEV_HEAD = 9;
    static final double ELEV_CHANCE = 0.55;
    private static final BlockState EL_FRAME = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState EL_GUIDE = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState EL_PAINT = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState TW_RIB = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState TW_STAIN = Blocks.ANDESITE.defaultBlockState();
    private static final int[] DIGITS = {   // 3x5 글꼴, 줄마다 3비트(위 줄부터)
            0x7B6F, 0x2C97, 0x73E7, 0x73CF, 0x5BC9, 0x79CF, 0x79EF, 0x7249, 0x7BEF, 0x7BCF};

    private static Elev[] elevators(long seed, int cx, int cz, int topLayer, boolean broken, double tearAng, double tearHalf,
                                    int tearY0, int tearY1) {
        java.util.ArrayList<Elev> out = new java.util.ArrayList<>();
        int wallTop = layerBase(topLayer), prevDir = -1;
        for (int k = 0; k < topLayer; k++) {
            if (hash01(seed, cx, cz, 420 + k) >= ELEV_CHANCE) { prevDir = -1; continue; }
            int yB = layerBase(k), yT = layerBase(k + 1);
            double rB = TOWER_R;
            int start = rand(seed, cx, cz, 430 + k, 4), dir = -1;
            for (int i = 0; i < 4 && dir < 0; i++) {
                int d = (start + i) % 4;
                if (d == prevDir) continue;
                double phi = d * Math.PI / 2;
                boolean ok = true;
                for (int j = k; j <= k + 1 && j < topLayer; j++) {
                    if (angDiff(phi, doorAngle(j)) * rB < 18) ok = false;
                }
                if (broken && tearY1 >= yB && tearY0 <= yT + ELEV_HEAD && angDiff(phi, tearAng) < tearHalf + 0.35) ok = false;
                if (ok) dir = d;
            }
            prevDir = dir;
            if (dir < 0) continue;
            int ox = dir == 0 ? 1 : dir == 2 ? -1 : 0, oz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
            out.add(new Elev(cx, cz, k, ox, oz, TOWER_OUT + 2, wallTop));
        }
        return out.toArray(new Elev[0]);
    }

    private static boolean elevClear(Elev[] es, int k, int x, int z) {
        for (Elev e : es) {
            if (k != e.k && k != e.k + 1) continue;
            int a = e.a(x, z), b = e.b(x, z);
            if (a >= e.r0 - 2 && a <= e.r0 + 7 && Math.abs(b) <= 5) return true;
        }
        return false;
    }

    /** (x, z) 둘레 탑의 승강기들(탑이 없거나 승강기가 없으면 빈 배열). */
    public static Elev[] elevatorsNear(Params p, long seed, int x, int z) {
        int tcx = towerCoord(x), tcz = towerCoord(z);
        int tl = towerTopLayer(p, tcx, tcz);
        if (tl < 1) return new Elev[0];
        return tower(seed, tcx, tcz, tl).elevs;
    }

    /** 승강기 틀 블록(틀과 무관하면 null). 객실 자리는 비워 둠(위층 판 구멍은 column에서). */
    static BlockState elevatorBlock(long seed, Elev e, int x, int y, int z) {
        int top = e.headY();
        if (y < e.yB || y > top) return null;
        int a = e.a(x, z), b = e.b(x, z), ab = Math.abs(b);
        if (y == e.yB) return a >= e.r0 && a <= e.r0 + 4 && ab <= 2 ? AIR : null;   // 아래 승강장: 객실이 앉는 얕은 자리
        int a0 = e.r0 - 1, a1 = e.r0 + 5, rel = y - e.yB;
        boolean landB = y <= e.yB + 4, landT = y > e.yT && y <= e.yT + 4;
        boolean girt = y == top || (Math.floorMod(rel, 6) == 0 && y < e.yT - 1);
        if (a >= a0 && a <= a1 && ab <= 3) {
            if (ab == 3 && (a == a0 || a == a1)) return EL_FRAME;                  // 모서리 기둥
            if (ab == 3 && a == e.r0 + 2) return EL_GUIDE;                         // 가이드 레일
            if (ab == 3) {
                if (girt) return EL_FRAME;
                if ((y == e.yB + 1 || y == e.yB + 2 || y == e.yT + 1 || y == e.yT + 2)) return Fixtures.bars(e.ox != 0 ? 0 : 1);   // 승강장 난간
                return null;
            }
            if (a == a0) return girt ? EL_FRAME : null;                             // 벽 쪽 가로대
            if (a == e.leverA() && b == 2 && (y == e.yB + 2 || y == e.yT + 2)) return Fixtures.lever(e.leverDir());   // 승강장 레버
            if (a == a1) return (y == top || (girt && !landB && !landT && Math.floorMod(rel, 12) == 0)) ? EL_FRAME : null;   // 열린 쪽(승강장 높이는 비움)
            if (y == top && b == 0) return EL_FRAME;                                // 머리 가로보(도르래 축)
            if (y == top - 1 && b == 0 && a == e.r0 + 2) return EL_FRAME;           // 도르래 뭉치
            return null;
        }
        if (ab == 3 && a < a0 && a > e.r0 - 14 && Math.floorMod(rel, 12) == 0 && y < e.yT - 1) {   // 벽에 박은 받침(바깥 계단이 지나는 높이는 건너뜀)
            double r = Math.sqrt((double) a * a + 9.0);
            if (r > towerR(y) - 1.5 && !stairNear(e.cx, e.cz, e.wallTop, x, y, z)) return EL_FRAME;
            return null;
        }
        return null;
    }

    /** 승강기 옆 탑 벽에 칠한 큰 층 번호(아래 승강장 = k+1, 위 승강장 = k+2, 두 자리, 3배 크기, 군데군데 벗겨짐). */
    private static boolean painted(long seed, Elev e, int x, int y, int z) {
        int a = e.a(x, z);
        if (a < e.r0 - 16 || a > e.r0) return false;
        int b = e.b(x, z), col = -7 - b;                      // 밖에서 보면 승강기 오른쪽, 왼쪽에서 오른쪽으로 읽힘
        if (col < 0 || col >= 21) return false;
        for (int s = 0; s < 2; s++) {
            int v0 = (s == 0 ? e.yB : e.yT) + 12, v = y - v0;
            if (v < 0 || v >= 15) continue;
            int num = e.k + 1 + s, digit = col < 9 ? num / 10 % 10 : col >= 12 ? num % 10 : -1;
            if (digit < 0) return false;
            int cx = (col < 9 ? col : col - 12) / 3, row = 4 - v / 3;
            if ((DIGITS[digit] >> (14 - (row * 3 + cx)) & 1) == 0) return false;
            return hash01(seed, x * 31 + y, z, 441) >= 0.14;
        }
        return false;
    }

    /**
     * 한 층의 판 한 컬럼. talus: 잔해 비탈(baseTop 위쪽이 돌무더기). slab: 맨 위에 반 블록 슬랩.
     * debris: 위층에서 떨어진 판 조각이 그 위에 쌓인 높이(0이면 없음).
     */
    public record Layer(int top, int bottom, int baseTop, boolean talus, boolean slab, int debris) {
        public int maxY() { return debris > 0 ? top + debris : top + (slab ? 1 : 0); }
        /** 서 있을 수 있는 y(슬랩이면 슬랩 블록 위치, 잔해가 있으면 잔해 위). */
        public int standY() { return maxY() + 1; }
    }

    /**
     * layers[k] == null 이면 그 층에는 판이 없음. pillar != null 이면 기둥 후보 컬럼.
     * rodY[k] >= 0 이면 k층의 떨어져 나간 자리로 뻗은 철근(그 높이와 위 한 칸, 2칸 굵기).
     */
    public record Column(Layer[] layers, int pillarTop, int rebarTop, Pillar pillar, int pillarYtop, int[] rodY, Tower tower,
                         DistrictLayout.Decor[] decor, StartComplex.Hall hall, Elev[] elev,
                         SupHit[] sup, int[] tr, double twR, double twPhi) {
        public boolean hasElev() { return elev != null; }
        /** 0층 협곡 자리(벽·바닥·다리를 한 칸씩 합쳐 채움). */
        public boolean hasTrench() { return tr != null; }
        public boolean hasSupport() { return sup != null; }
        public boolean hasDeck() {
            for (Layer l : layers) if (l != null) return true;
            return false;
        }
        public boolean hasRod() {
            for (int y : rodY) if (y >= 0) return true;
            return false;
        }
        public boolean hasPillar() { return pillar != null; }
        public boolean hasTower() { return tower != null; }
        public boolean isEmpty() { return pillar == null && tower == null && hall == null && elev == null && sup == null && tr == null && !hasDeck() && !hasRod(); }
        public int topSolid() {
            int t = -1;
            for (Layer l : layers) if (l != null) t = Math.max(t, l.maxY());
            for (int y : rodY) if (y >= 0) t = Math.max(t, y + 1);
            if (pillar != null) t = Math.max(t, Math.max(pillarTop, rebarTop));
            if (tower != null) t = Math.max(t, tower.wallTop);
            for (DistrictLayout.Decor d : decor) if (d != null) t = Math.max(t, d.maxY);
            if (hall != null) t = Math.max(t, StartComplex.CEIL);
            if (elev != null) for (Elev e : elev) t = Math.max(t, e.headY());
            if (sup != null) for (SupHit h : sup) t = Math.max(t, h.top);
            if (tr != null) t = Math.max(t, Math.max(tr[0] == TR_BRIDGE_TOP ? -1 : TR_FLOOR + 8, tr[0] >= TR_BRIDGE ? tr[5] + 1 : -1));
            return t;
        }
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState CRACKED = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
    private static final BlockState RUBBLE_SLAB = Blocks.COBBLESTONE_SLAB.defaultBlockState();
    private static final BlockState DECK_TOP = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState DECK_BODY = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState PILLAR = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState RAMP_SLAB = Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState();
    private static final BlockState REBAR = Blocks.RAW_IRON_BLOCK.defaultBlockState();
    private static final BlockState PANEL_LIT = Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();   // 모드 블록이 없을 때(시험용)

    private CityLayout() {}

    public static int layerBase(int k) { return LEVEL_BASE + k * LAYER_SPACING; }

    /** k층 판 아랫면의 y(평평). */
    public static int layerBottom(int k) { return layerBase(k) - UNDER; }

    /** k층 가장자리 안쪽인지: RIM_STEP 칸 단위로 판정해서 90도로 꺾이는 지그재그가 원을 따라간다. */
    static boolean insideRim(Params p, long seed, int k, int wx, int wz) {
        double rk = p.layerRadius(k);
        double r2 = (double) wx * wx + (double) wz * wz;
        double inner = rk - 3.0 * RIM_STEP, outer = rk + 3.0 * RIM_STEP;
        if (r2 <= inner * inner) return true;
        if (r2 > outer * outer) return false;
        int cx = Math.floorDiv(wx, RIM_STEP), cz = Math.floorDiv(wz, RIM_STEP);
        double mx = (cx + 0.5) * RIM_STEP, mz = (cz + 0.5) * RIM_STEP;
        double lim = rk + (noise(seed, mx, mz, 160.0, 602 + k) - 0.5) * 2.0 * RIM_STEP
                + (hash01(seed, cx, cz, 601 + k) - 0.5) * 0.8 * RIM_STEP;
        return mx * mx + mz * mz <= lim * lim;
    }

    // ---------------- 해시/노이즈 ----------------
    static long hash(long seed, int a, int b, int salt) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L);
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return h;
    }

    static int rand(long seed, int a, int b, int salt, int bound) {
        return (int) ((hash(seed, a, b, salt) >>> 33) % bound);
    }

    static double hash01(long seed, int a, int b, int salt) {
        return (hash(seed, a, b, salt) >>> 11) * (1.0 / (1L << 53));
    }

    static double noise(long seed, double x, double z, double cell, int salt) {
        double fx = x / cell, fz = z / cell;
        int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = hash01(seed, ix, iz, salt), b = hash01(seed, ix + 1, iz, salt);
        double c = hash01(seed, ix, iz + 1, salt), d = hash01(seed, ix + 1, iz + 1, salt);
        return (a * (1 - tx) + b * tx) * (1 - tz) + (c * (1 - tx) + d * tx) * tz;
    }

    private static double noise3(long seed, double x, double y, double z, double cell, int salt) {
        double fx = x / cell, fy = y / cell, fz = z / cell;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        double tx = fx - ix, ty = fy - iy, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        tz = tz * tz * (3 - 2 * tz);
        double c000 = hash01(seed, ix, iz, iy * 131 + salt), c100 = hash01(seed, ix + 1, iz, iy * 131 + salt);
        double c010 = hash01(seed, ix, iz + 1, iy * 131 + salt), c110 = hash01(seed, ix + 1, iz + 1, iy * 131 + salt);
        double c001 = hash01(seed, ix, iz, (iy + 1) * 131 + salt), c101 = hash01(seed, ix + 1, iz, (iy + 1) * 131 + salt);
        double c011 = hash01(seed, ix, iz + 1, (iy + 1) * 131 + salt), c111 = hash01(seed, ix + 1, iz + 1, (iy + 1) * 131 + salt);
        double x00 = c000 * (1 - tx) + c100 * tx, x10 = c010 * (1 - tx) + c110 * tx;
        double x01 = c001 * (1 - tx) + c101 * tx, x11 = c011 * (1 - tx) + c111 * tx;
        double y0 = x00 * (1 - tz) + x10 * tz, y1 = x01 * (1 - tz) + x11 * tz;
        return y0 * (1 - ty) + y1 * ty;
    }

    // ---------------- 휘어진 격자 조각 ----------------
    private static double rowOff(long seed, int j, int S) { return hash01(seed, j, 0, 205) * S; }

    private static double rowW(long seed, int j, int S) { return S * (0.8 + 0.6 * hash01(seed, j, 0, 206)); }

    private static int cellIndex(long seed, int S, double u, int row) {
        return (int) Math.floor((u + rowOff(seed, row, S)) / rowW(seed, row, S));
    }

    private static double centerU(long seed, int S, int i, int row) {
        return (i + 0.5) * rowW(seed, row, S) - rowOff(seed, row, S);
    }

    /** 한 컬럼이 속한 조각(A), 가장 가까운 경계까지의 거리(e)와 그 너머의 조각(B). 층과 무관. */
    private static final class Hit {
        int i, j, bi, bj, dir;     // dir: 0=+x 1=-x 2=+z 3=-z (B 방향)
        double sx, sz, bsx, bsz, e, t;
    }

    private static Hit locate(long seed, int S, int wx, int wz) {
        double px = wx + 0.5, pz = wz + 0.5;
        double u = px + 0.30 * S * (2 * noise(seed, px, pz, 230.0, 201) - 1) + 0.10 * S * (2 * noise(seed, px, pz, 70.0, 203) - 1);
        double v = pz + 0.30 * S * (2 * noise(seed, px, pz, 230.0, 202) - 1) + 0.10 * S * (2 * noise(seed, px, pz, 70.0, 204) - 1);
        int j = (int) Math.floor(v / S);
        double w = rowW(seed, j, S);
        double uu = u + rowOff(seed, j, S);
        int i = (int) Math.floor(uu / w);
        double dl = uu - i * w, dr = (i + 1) * w - uu, dd = v - j * S, du = (j + 1) * S - v;
        double e = dl;
        int dir = 1;
        if (dr < e) { e = dr; dir = 0; }
        if (dd < e) { e = dd; dir = 3; }
        if (du < e) { e = du; dir = 2; }
        Hit h = new Hit();
        h.i = i; h.j = j; h.e = e; h.dir = dir;
        switch (dir) {
            case 0: h.bi = i + 1; h.bj = j; break;
            case 1: h.bi = i - 1; h.bj = j; break;
            case 2: h.bj = j + 1; h.bi = cellIndex(seed, S, u, h.bj); break;
            default: h.bj = j - 1; h.bi = cellIndex(seed, S, u, h.bj); break;
        }
        h.t = dir <= 1 ? v : u;
        h.sx = centerU(seed, S, i, j);
        h.sz = (j + 0.5) * S;
        h.bsx = centerU(seed, S, h.bi, h.bj);
        h.bsz = (h.bj + 0.5) * S;
        return h;
    }

    // ---------------- 조각 속성(층별) ----------------
    /** 구멍 종류: 0 = 남음, 1 = 자연 탈락, 2 = 위층의 스폰 위 개구부. 구멍은 층마다 독립. */
    private static int rawKind(Params p, long seed, int k, int i, int j, double sx, double sz, double rk) {
        if (k >= 1) return 0;                       // 위층은 탈락하지 않음(아랫면이 하늘 창)
        double dist = Math.sqrt(sx * sx + sz * sz);
        if (k == 0) {
            if (dist < PROTECT_R) return 0;
        }
        double n = 0.65 * noise(seed, sx, sz, 3072.0, 21) + 0.35 * noise(seed, sx, sz, 768.0, 22);
        double t = Math.max(0.0, Math.min(1.0, (dist / rk - 0.75) / 0.25));
        double rim = t * t * (3 - 2 * t);
        double prob = p.removalBase() * (0.5 + n) + p.removalRim() * rim;
        return hash01(seed, i, j, 16 + 1000 * (k + 1)) < prob ? 1 : 0;   // 구멍은 층마다 독립
    }

    /** 구멍 종류 캐시(스레드마다 직접 사상 표: 키 64비트, 값 = 종류 + 1, 0 = 빈 칸). 설정 해시는 같은 Params 객체면 다시 안 셈. */
    private static final class KindCache {
        final long[] keys = new long[1 << 14];
        final byte[] vals = new byte[1 << 14];
    }

    private record PMix(Params p, long mix) {}
    private static volatile PMix PMIX = new PMix(null, 0);

    /** 캐시 키에 섞는 설정 해시(같은 Params 객체면 다시 안 셈: 기록 hashCode는 필드 21개를 매번 훑음). */
    static long pmix(Params p) {
        PMix m = PMIX;
        if (m.p() != p) {
            m = new PMix(p, (long) p.hashCode() * 0xD6E8FEB86659FD93L);
            PMIX = m;
        }
        return m.mix();
    }

    private static final ThreadLocal<KindCache> KIND_CACHE = ThreadLocal.withInitial(KindCache::new);

    private static boolean rawRemoved(Params p, long seed, int k, int S, int ci, int cj, double rk) {
        double sx = centerU(seed, S, ci, cj), sz = (cj + 0.5) * S;
        return rawKind(p, seed, k, ci, cj, sx, sz, rk) != 0;
    }

    /** 이웃(좌우 + 위아래 줄의 겹치는 칸) 중 (상한 적용 전) 탈락 후보인 칸의 수. */
    private static int removedNeighbors(Params p, long seed, int k, int i, int j, double rk) {
        int S = p.fragmentSize();
        double w = rowW(seed, j, S);
        double sx = centerU(seed, S, i, j);
        int cnt = 0;
        if (rawRemoved(p, seed, k, S, i - 1, j, rk)) cnt++;
        if (rawRemoved(p, seed, k, S, i + 1, j, rk)) cnt++;
        for (int dj = -1; dj <= 1; dj += 2) {
            int row = j + dj;
            int last = Integer.MIN_VALUE;
            for (int d = -1; d <= 1; d += 2) {
                int ci = cellIndex(seed, S, sx + d * w / 4.0, row);
                if (ci == last) continue;
                last = ci;
                if (rawRemoved(p, seed, k, S, ci, row, rk)) cnt++;
            }
        }
        return cnt;
    }

    /**
     * 구멍 종류: 0 = 남음, 1 = 자연 탈락, 2 = 위층의 스폰 위 개구부.
     * 탈락 후보가 서로 뭉쳐서 큰 구멍이 되지 않도록, 이웃 후보가 holeMax개를 넘으면 대부분 복구한다(구멍은 1~2조각 크기).
     */
    private static int removalKind(Params p, long seed, int k, int i, int j, double sx, double sz, double rk) {
        KindCache cache = KIND_CACHE.get();
        long key = hash(seed ^ pmix(p), i, j, 7001 + 31 * k);   // 섞인 키(XOR 키는 충돌함)
        int slot = (int) (key ^ (key >>> 29)) & (cache.keys.length - 1);
        if (cache.vals[slot] != 0 && cache.keys[slot] == key) return cache.vals[slot] - 1;
        int r = rawKind(p, seed, k, i, j, sx, sz, rk);
        if (r == 1 && removedNeighbors(p, seed, k, i, j, rk) > p.holeMax()
                && hash01(seed, i, j, 18 + 1000 * (k + 1)) < 0.85) {
            r = 0;
        }
        cache.keys[slot] = key;
        cache.vals[slot] = (byte) (r + 1);
        return r;
    }

    private static boolean computeRemoved(Params p, long seed, int k, int i, int j, double sx, double sz, double rk) {
        return removalKind(p, seed, k, i, j, sx, sz, rk) != 0;
    }

    private static final class Frag {
        final boolean removed;
        final int kind;
        final int off, base;
        final double tx, tz, sx, sz;

        Frag(Params p, long seed, int k, int i, int j, double sx, double sz, double rk) {
            this.sx = sx;
            this.sz = sz;
            this.base = layerBase(k);
            this.kind = removalKind(p, seed, k, i, j, sx, sz, rk);
            this.removed = this.kind != 0;
            int sk = 1000 * k;
            double basef = p.terrainAmp() * ((2 * noise(seed, sx, sz, 1200.0, 41 + 100 * k) - 1)
                    + 0.35 * (2 * noise(seed, sx, sz, 400.0, 42 + 100 * k) - 1));
            double tri = hash01(seed, i, j, 13 + sk) + hash01(seed, i, j, 14 + sk) - 1.0;
            int o = (int) Math.round(basef + tri * p.heightRange());
            if (hash01(seed, i, j, 15 + sk) < p.bigProb()) {
                int sign = hash01(seed, i, j, 17 + sk) < 0.5 ? -1 : 1;
                o += sign * (int) Math.round(p.bigStep() * (0.75 + 0.75 * hash01(seed, i, j, 18 + sk)));
            }
            this.off = o;
            double ttx = 0, ttz = 0;
            if (hash01(seed, i, j, 19 + sk) < 0.6) {
                double ang = hash01(seed, i, j, 20 + sk) * 2 * Math.PI;
                double mag = p.tiltMax() * (0.3 + 0.7 * hash01(seed, i, j, 21 + sk));
                ttx = Math.cos(ang) * mag;
                ttz = Math.sin(ang) * mag;
            }
            this.tx = ttx;
            this.tz = ttz;
        }

        int heightAt(int x, int z) {
            return base + off + (int) Math.round(tx * (x + 0.5 - sx) + tz * (z + 0.5 - sz));
        }
    }

    private static boolean cellPresent(Params p, long seed, int k, int S, int ci, int cj, double rk) {
        double sx = centerU(seed, S, ci, cj), sz = (cj + 0.5) * S;
        return !computeRemoved(p, seed, k, ci, cj, sx, sz, rk);
    }

    /** 이웃(좌우 + 위아래 줄의 겹치는 칸) 중 남은 조각이 2개 미만이면 외딴 조각(떠 있는 섬). */
    private static boolean isolatedCell(Params p, long seed, int k, int ci, int cj, double rk) {
        int S = p.fragmentSize();
        int present = 0;
        if (cellPresent(p, seed, k, S, ci - 1, cj, rk)) present++;
        if (cellPresent(p, seed, k, S, ci + 1, cj, rk)) present++;
        if (present >= 2) return false;
        double w = rowW(seed, cj, S);
        double sx = centerU(seed, S, ci, cj);
        for (int dj = -1; dj <= 1; dj += 2) {
            int row = cj + dj;
            int last = Integer.MIN_VALUE;
            for (int d = -1; d <= 1; d += 2) {
                int c2 = cellIndex(seed, S, sx + d * w / 4.0, row);
                if (c2 == last) continue;
                last = c2;
                if (cellPresent(p, seed, k, S, c2, row, rk)) {
                    present++;
                    if (present >= 2) return false;
                }
            }
        }
        return true;
    }

    private static boolean isolated(Params p, long seed, int k, Hit h, double rk) {
        return isolatedCell(p, seed, k, h.i, h.j, rk);
    }

    private static long pairKey(long seed, int k, int ai, int aj, int bi, int bj) {
        long ia = ((long) ai << 32) ^ (aj & 0xFFFFFFFFL);
        long ib = ((long) bi << 32) ^ (bj & 0xFFFFFFFFL);
        long lo = Math.min(ia, ib), hi = Math.max(ia, ib);
        return hash(seed, (int) (lo ^ (lo >>> 32)), (int) (hi ^ (hi >>> 32)), 31 + 1000 * k);
    }

    private static boolean isCrack(Params p, long seed, int k, long key, Frag a, Frag b, double e) {
        double u = (key >>> 11) * (1.0 / (1L << 53));
        double chance = p.crackChance() * (0.3 + 1.4 * noise(seed, (a.sx + b.sx) / 2, (a.sz + b.sz) / 2, 1536.0, 71 + 100 * k));
        if (u >= chance) return false;
        double w = ((key >>> 40) & 0xFFFF) / 65535.0;
        double half = 0.5 + w * w * (p.crackHalfMax() - 0.5);
        return e < half;
    }

    /** 조각마다 비탈이 생기는 방향은 하나(4방향 중). 움푹 들어간 조각에 비탈이 사방에서 몰리는 것을 막는다. */
    private static boolean talusFacing(long seed, int k, int i, int j, int dir) {
        return dir == (int) (hash01(seed, i, j, 111 + 1000 * k) * 4) % 4;
    }

    /** 컬럼 하나에서 한 층을 계산하며 함께 얻는 정보. */
    private static final class LayerInfo {
        boolean fallen;   // 이 조각이 탈락했고 아래층에 잔해가 떨어질 대상
        int rodY = -1;    // 이 컬럼에 철근이 있으면 그 높이
    }

    private static final double ROD_CHANCE = 0.4;
    private static final int MAX_DEBRIS = 28;
    private static final double DEBRIS_CLEAR_R = SKY_R + 150;   // 스폰 주변에는 잔해를 두지 않음

    /** 떨어져 나간 자리로 뻗은 2칸 굵기 철근의 높이(없으면 -1). limited가 false면 길이 제한 없이(깎여 나간 가장자리용). */
    private static int rodAt(long seed, int k, long key, Hit h, int wx, int wz, int bottom, int top, boolean limited) {
        double shift = ((key >>> 11) & 0xFFFF) / 65535.0 * 9.0;
        double lateral = (h.dir <= 1 ? wz : wx) + 0.5;   // 경계를 가로지르는 축 방향의 직선(월드 좌표)
        double tt = (lateral + shift) / 9.0;
        int seg = (int) Math.floor(tt);
        double f = tt - seg;
        if (f >= 2.0 / 9.0) return -1;
        int keyLo = (int) (key ^ (key >>> 32));
        if (hash01(seed, keyLo, seg, 332 + 1000 * k) >= ROD_CHANCE) return -1;
        double len = 3.0 + 5.0 * hash01(seed, keyLo, seg, 334 + 1000 * k);
        if (limited && h.e >= len) return -1;
        int thick = top - bottom + 1;
        return bottom + 2 + (int) (hash01(seed, keyLo, seg, 333 + 1000 * k) * Math.max(1, thick - 6));
    }

    private static Layer computeLayer(Params p, long seed, int k, Hit h, int wx, int wz, LayerInfo info) {
        return computeLayer(p, seed, k, h, wx, wz, info, true);
    }

    /** 철근 한 줄이 경계 너머 실제 판에 붙어 있는지: 경계 쪽으로 직선을 따라 가며 판이 철근 높이에 걸쳐 있는지 확인. */
    private static boolean rodAnchored(Params p, long seed, int k, Hit h, int wx, int wz, int ry) {
        int dx = h.dir == 0 ? 1 : (h.dir == 1 ? -1 : 0);
        int dz = h.dir == 2 ? 1 : (h.dir == 3 ? -1 : 0);
        int s0 = (int) Math.ceil(h.e);
        for (int s = s0; s <= s0 + 2; s++) {
            int x = wx + dx * s, z = wz + dz * s;
            Hit hh = locate(seed, p.fragmentSize(), x, z);
            Layer l = computeLayer(p, seed, k, hh, x, z, new LayerInfo(), false);
            if (l != null && ry >= l.bottom() && ry + 1 <= l.top()) return true;
        }
        return false;
    }

    /** 탑 주변: 탑이 차지하는 자리는 비우고(탑이 직접 채움), 그 바깥은 평평한 광장, 그 바깥은 주변 판 높이로 이어진다. */
    private static Layer computeLayer(Params p, long seed, int k, Hit h, int wx, int wz, LayerInfo info, boolean checkAnchor) {
        if (!insideRim(p, seed, k, wx, wz)) return null;
        int tcx = towerCoord(wx), tcz = towerCoord(wz);
        int tl = towerTopLayer(p, tcx, tcz);
        if (tl >= 1 && k <= tl) {
            double d = Math.hypot(wx - tcx, wz - tcz);
            if (d <= PLAZA_R + PLAZA_BLEND + 6) {
                int flatTop = layerBase(k), flatBottom = layerBottom(k);
                if (d <= towerR(flatTop)) return null;
                double edge = PLAZA_R + 10.0 * (noise(seed, wx, wz, 11.0, 361 + 100 * k) - 0.5);
                if (d <= edge) return new Layer(flatTop, flatBottom, flatTop, false, false, 0);
                Layer raw = computeLayerRaw(p, seed, k, h, wx, wz, info, checkAnchor);
                if (raw == null) return null;
                double t = Math.min(1.0, (d - edge) / PLAZA_BLEND);
                if (t >= 1.0) return raw;
                t = t * t * (3 - 2 * t);
                int top = (int) Math.round(flatTop + (raw.baseTop() - flatTop) * t);
                int bot = flatBottom;
                top = Math.max(top, bot + MIN_THICK - 1);
                return new Layer(top, bot, top, false, false, 0);
            }
        }
        return computeLayerRaw(p, seed, k, h, wx, wz, info, checkAnchor);
    }

    private static Layer computeLayerRaw(Params p, long seed, int k, Hit h, int wx, int wz, LayerInfo info, boolean checkAnchor) {
        double rk = p.layerRadius(k);
        if (!insideRim(p, seed, k, wx, wz)) return null;
        Frag fa = new Frag(p, seed, k, h.i, h.j, h.sx, h.sz, rk);
        boolean culled = !fa.removed && isolated(p, seed, k, h, rk);
        Frag fb = new Frag(p, seed, k, h.bi, h.bj, h.bsx, h.bsz, rk);
        boolean bPresent = !fb.removed && !isolatedCell(p, seed, k, h.bi, h.bj, rk);
        long key = pairKey(seed, k, h.i, h.j, h.bi, h.bj);

        // 아랫면은 완전히 평평하다. 윗면만 조각별로 오르내리고, 그만큼 두께가 달라진다.
        int bottom = layerBottom(k);
        int minTop = bottom + MIN_THICK - 1;

        if (fa.removed || culled) {
            // 탈락한 조각: 아래층에 잔해가 떨어지고, 남은 이웃 판의 가장자리에서 철근이 뻗어 나온다. 스폰 위 개구부는 제외.
            int kindA = fa.removed ? fa.kind : 1;
            if (kindA != 2) {
                info.fallen = k > 0 && Math.hypot(h.sx - p.spawnX(), h.sz - p.spawnZ()) >= DEBRIS_CLEAR_R
                        && hash01(seed, h.i, h.j, 311 + 1000 * k) < p.debrisChance();
                if (bPresent) {
                    int topB = Math.max(fb.heightAt(wx, wz), minTop);
                    int ry = rodAt(seed, k, key, h, wx, wz, bottom, topB, true);
                    if (ry >= 0 && checkAnchor && !rodAnchored(p, seed, k, h, wx, wz, ry)) ry = -1;
                    info.rodY = ry;
                }
            }
            return null;
        }

        int topA = Math.max(fa.heightAt(wx, wz), minTop);

        // 위층 판 가장자리 아랫면은 계단처럼 층층이 올라감(작가의 전일담 표지): 바깥 가장자리·구멍 가장자리에서 16칸마다 6칸씩
        if (k >= 1) {
            double rr = Math.sqrt((double) wx * wx + (double) wz * wz);
            int rise = Math.max(bPresent ? 0 : stepRise(h.e), stepRise(rk - rr));
            if (rk - rr < SUP_BAND + 24) rise = Math.max(rise, 1);   // 받침 원기둥 띠 위: 하늘 패널 대신 콘크리트 지붕(1칸 높여 표시)
            if (rise > 0) bottom = Math.min(bottom + rise, topA - MIN_THICK + 1);
        }

        // 구멍과 맞닿은 가장자리는 군데군데 깎여 들쭉날쭉하다(깎인 자리에도 철근 패턴이 이어짐)
        if (!bPresent) {
            double er = 3.0 * noise(seed, wx, wz, 7.0, 341 + 100 * k) + (noise(seed, wx, wz, 3.0, 342 + 100 * k) - 0.5);
            if (h.e < er) {
                // 철근이 뻗어 나가는 줄 위에서는 가장자리를 깎지 않는다(철근이 허공에 뜨지 않고 판에 바로 붙도록)
                boolean bFallen = fb.kind == 1 || (!fb.removed && isolatedCell(p, seed, k, h.bi, h.bj, rk));   // 탈락했거나 외딴 조각이라 함께 떨어져 나간 이웃
                boolean rodLine = bFallen && rodAt(seed, k, key, h, wx, wz, bottom, topA, false) >= 0;
                if (!rodLine) return null;
            }
        }
        if (bPresent && isCrack(p, seed, k, key, fa, fb, h.e)) {
            if (k == 0) return null;                // 최하층 균열은 관통
            int ct = Math.max(minTop, topA - CRACK_DEPTH);
            int cb = bottom > layerBottom(k) ? Math.max(layerBottom(k) + 1, Math.min(bottom, ct - MIN_THICK + 1)) : bottom;
            return new Layer(ct, cb, ct, false, false, 0);   // 위층 균열은 윗면만 파임
        }

        int top = topA;
        boolean talus = false, slab = false;
        if (bPresent) {
            int topB = Math.max(fb.heightAt(wx, wz), minTop);
            int d = topB - topA;
            if (d >= 3 && talusFacing(seed, k, h.i, h.j, h.dir)) {
                int keyLo = (int) (key ^ (key >>> 32));
                double shift = ((key >>> 11) & 0xFFFF) / 65535.0 * 24.0;
                double tt = (h.t + shift) / 24.0;
                int seg = (int) Math.floor(tt);
                double f = tt - seg;
                if (hash01(seed, keyLo, seg, 7 + 1000 * k) < p.talusChance()) {
                    double taper = Math.pow(Math.max(Math.sin(Math.PI * f), 0.0), 0.7);
                    double jit = 0.75 + 0.5 * noise(seed, wx, wz, 9.0, 61);
                    int hp = Math.min(d, p.talusMaxHeight());   // 쌓이는 높이 상한(큰 절벽은 윗부분이 그대로 남음)
                    double leff = 2.0 * hp * taper * jit;
                    if (h.e < leff) {
                        double v = topA + hp * (1.0 - h.e / leff);
                        v += (noise(seed, wx, wz, 5.0, 62) - 0.5) * 0.8;
                        v = Math.max(topA, Math.min(topA + hp, v));
                        double hq = Math.floor(v * 2) / 2;
                        int yb = (int) Math.floor(hq);
                        slab = (hq - yb) >= 0.5;
                        top = yb;
                        talus = top > topA || slab;
                    }
                }
            }
        }
        return new Layer(top, bottom, topA, talus, slab, 0);
    }

    // ---------------- 0층 협곡(v0.73) ----------------
    /**
     * 도시를 가르는 끝없는 콘크리트 협곡(원작 3화: 다리를 찾아 협곡을 따라갔지만 끝없이 이어짐, 카나자와가 건물을 무너뜨려 다리를 만듦).
     * 1536칸마다(75%) 남북·동서로 거의 곧게(±60 완만히 휨) 지나고, 탑 사이 한가운데(768 격자의 절반 자리)라 광장과 겹치지 않음. 스폰 둘레 700칸은 피함.
     * 폭 32~52, 판 아래로 콘크리트 벽이 바닥(y 80)까지, 바닥엔 잔해 더미. 1400칸 구간마다 70%로 쓰러진 판상 건물이 가로질러 걸쳐 다리가 됨(윗면 = 판 높이 + 1).
     * 깊이·폭·다리 간격과 모양은 지어냄.
     */
    public static final int TR_SPACING = 1536, TR_FLOOR = 80, TR_SEG = 1400, TR_BW = 7;
    static final int TR_NONE = 0, TR_IN = 1, TR_WALL = 2, TR_BRIDGE = 3, TR_BRIDGE_TOP = 4;

    /** 협곡 선 (축, 번호)이 있는지. */
    private static boolean trenchLine(Params p, long seed, int axis, int ii) {
        if (hash01(seed, ii, axis, 810) >= 0.75) return false;
        double base = ii * (double) TR_SPACING + 384, sp = axis == 0 ? p.spawnX() : p.spawnZ();
        return Math.abs(base - sp) >= 700;
    }

    private static double trenchC(long seed, int axis, int ii, double v) {
        return ii * (double) TR_SPACING + 384 + 120 * (noise(seed, v, (ii * 5 + axis * 97) * 1100.0, 1100.0, 811) - 0.5);
    }

    private static double trenchHW(long seed, int axis, int ii, double v) {
        return 16 + 10 * noise(seed, v, (ii * 7 + axis * 89) * 400.0, 400.0, 812);
    }

    /** 0층 협곡 판정. out(7칸) = {종류, 다리 가운데로부터 길 방향 거리, 축(0 남북 1 동서), 협곡 가운데로부터 가로 거리, 반폭, 다리 윗면 y, 협곡 가장자리 밖으로 떨어진 거리}. */
    static int trenchAt(Params p, long seed, int x, int z, int[] out) {
        int best = TR_NONE;
        for (int axis = 0; axis < 2; axis++) {
            int u = axis == 0 ? x : z, v = axis == 0 ? z : x;
            int ii = Math.floorDiv(u - 384 + TR_SPACING / 2, TR_SPACING);
            if (!trenchLine(p, seed, axis, ii)) continue;
            double c = trenchC(seed, axis, ii, v), hw = trenchHW(seed, axis, ii, v);
            double d = Math.abs(u - c) + 2.5 * (noise(seed, x, z, 6.0, 813) - 0.5) * 2;
            if (d > hw + 12) continue;
            int s = Math.floorDiv(v, TR_SEG);
            int vb = s * TR_SEG + 200 + rand(seed, ii * 31 + s, axis, 815, TR_SEG - 400);
            boolean bridge = hash01(seed, ii * 31 + s, axis, 814) < 0.7 && Math.abs(v - vb) <= TR_BW;
            if (bridge) d = Math.abs(u - c);                      // 다리 자리는 들쭉날쭉한 가장자리 대신 곧은 거리(경사로가 한 칸씩 이어지게)
            int kind;
            if (d <= hw - 3) kind = bridge ? TR_BRIDGE : TR_IN;
            else if (d <= hw) kind = bridge ? TR_BRIDGE : TR_WALL;
            else if (bridge && d <= hw + 10) kind = TR_BRIDGE_TOP;
            else continue;
            if (kind > best || best == TR_NONE) {
                best = kind;
                out[0] = kind; out[1] = v - vb; out[2] = axis; out[3] = (int) Math.round(u - c); out[4] = (int) Math.round(hw);
                out[6] = (int) Math.ceil(d - hw);
                if (bridge) {                                     // 다리 윗면 = 양 끝 판 윗면 중 높은 쪽 + 1(판 끝은 잔해 경사로)
                    double cb = trenchC(seed, axis, ii, vb), hb = trenchHW(seed, axis, ii, vb);
                    int top = layerBase(0);
                    for (int sgn = -1; sgn <= 1; sgn += 2) {
                        int ue = (int) Math.round(cb + sgn * (hb + 9));
                        Layer le = baseLayer(p, seed, 0, axis == 0 ? ue : vb, axis == 0 ? vb : ue);
                        if (le != null) top = Math.max(top, le.top());
                    }
                    out[5] = top + 1;
                }
            }
        }
        return best;
    }

    /** 사각형이 협곡(margin 칸 여유)에 걸리는지: 0층 건물이 협곡을 피하는 데 씀. */
    static boolean trenchOverlaps(Params p, long seed, int x0, int z0, int x1, int z1, int margin) {
        for (int axis = 0; axis < 2; axis++) {
            int u0 = axis == 0 ? x0 : z0, u1 = axis == 0 ? x1 : z1, v0 = axis == 0 ? z0 : x0, v1 = axis == 0 ? z1 : x1;
            for (int ii = Math.floorDiv(u0 - 384 - 200, TR_SPACING); ii <= Math.floorDiv(u1 - 384 + 200, TR_SPACING) + 1; ii++) {
                if (!trenchLine(p, seed, axis, ii)) continue;
                for (int v = v0; ; v = Math.min(v1, v + 16)) {
                    double c = trenchC(seed, axis, ii, v), hw = trenchHW(seed, axis, ii, v) + 3 + margin;
                    if (u1 >= c - hw && u0 <= c + hw) return true;
                    if (v >= v1) break;
                }
            }
        }
        return false;
    }

    private static final BlockState TR_WALL_B = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState TR_SEAM = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState BR_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BR_PLATE = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BR_GLASS = Blocks.GLASS.defaultBlockState();

    /** 협곡 블록(협곡과 무관한 높이면 null): 바닥과 잔해 더미, 판 아래 벽(12칸마다 이음 띠), 쓰러진 건물 다리. */
    static BlockState trenchBlock(long seed, Column c, int x, int y, int z) {
        int[] t = c.tr();
        int kind = t[0], base = layerBase(0);
        if (y <= TR_FLOOR) return kind == TR_BRIDGE_TOP ? null : y >= TR_FLOOR - 5 ? (y == TR_FLOOR ? (rand(seed, x, z, 816, 5) == 0 ? COBBLE : DECK_BODY) : DECK_BODY) : null;
        if (kind != TR_BRIDGE_TOP) {
            double pn = noise(seed, x, z, 11.0, 817);
            int pile = pn > 0.55 ? (int) Math.round((pn - 0.55) * 22) : 0;
            if (Math.abs(t[3]) > t[4] - 5) pile = Math.max(pile, (int) Math.round(6 * noise(seed, x, z, 5.0, 818)));   // 벽 밑 무너져 내린 더미
            if (y <= TR_FLOOR + pile) return rubble(seed, x, y, z);
        }
        if (kind == TR_WALL && y < layerBottom(0)) return Math.floorMod(y - TR_FLOOR, 12) == 0 ? TR_SEAM : TR_WALL_B;
        if (kind == TR_BRIDGE) {
            int along = t[1], across = t[3];
            int y0 = t[5] - 14, y1 = t[5];
            if (y < y0 || y > y1) return null;
            int rel = y - y0;
            boolean shell = Math.abs(along) == TR_BW || y == y0 || y == y1;
            if (shell) {
                if (y == y1) return Math.floorMod(across, 3) == 1 && Math.floorMod(along, 5) >= 2 && Math.floorMod(along, 5) <= 3 ? BR_GLASS : BR_WALL;
                if (y == y0) return BR_WALL;
                if (Math.floorMod(across, 3) == 1 && (rel % 5 == 2 || rel % 5 == 3)) return hash01(seed, x * 3 + y, z, 819) < 0.45 ? AIR : BR_GLASS;
                return BR_WALL;
            }
            return Math.floorMod(across, 5) == 0 ? BR_PLATE : AIR;     // 쓰러진 건물의 층 바닥판(이제는 세로로 섬)
        }
        if (kind == TR_BRIDGE_TOP) {                                    // 판 위로 이어지는 잔해 경사로(한 칸씩)
            Layer l = c.layers()[0];
            int top = l != null ? l.top() : base;
            int rt = t[5] - Math.max(0, t[6]);
            if (y > top && y <= rt) return Math.abs(t[1]) == TR_BW ? BR_WALL : rubble(seed, x, y, z);
        }
        return null;
    }

    /** 가장자리에서 e칸 떨어진 곳의 아랫면 올림: 64칸 안에서 16칸마다 한 단(6칸). */
    private static int stepRise(double e) {
        if (e >= 64) return 0;
        return (4 - Math.max(0, (int) Math.floor(e / 16.0))) * 6;
    }

    // ---------------- 판 받침 원기둥(v0.72) ----------------
    /**
     * 위층 판 가장자리 둘레를 받치는 원기둥(작가의 전일담 『階層都市断片集』 표지: 두꺼운 판을 받친 굵은 원기둥들, 애니 3화: 원기둥들 위에 얹힌 위층 가장자리).
     * k층(1 이상) 판 바깥 가장자리 안쪽 SUP_BAND 칸 띠에 SUP_SPACING 격자(흔들림)로 서고, k-1층 판 윗면에서 k층 판 아랫면까지 닿는다.
     * 탑 광장·랜드마크가 놓이는 칸 가운데·큰길은 피하고, 건물과 시설이 원기둥을 피한다. 배치·크기·머리 모양은 지어냄.
     */
    public static final int SUP_SPACING = 112, SUP_BAND = 320, SUP_JIT = 16;

    public static final class Support {
        final int cx, cz, k, r, stumpTop, hangBottom;
        Support(int cx, int cz, int k, int r, int stumpTop, int hangBottom) {
            this.cx = cx; this.cz = cz; this.k = k; this.r = r; this.stumpTop = stumpTop; this.hangBottom = hangBottom;
        }
    }

    /** 격자 칸 (i, j)의 k층 받침 원기둥(없으면 null). */
    static Support supportAt(Params p, long seed, int k, int i, int j) {
        if (k < 1 || k >= p.layers()) return null;
        int salt = 700 + 10 * k;
        if (hash01(seed, i, j, salt) >= 0.8) return null;
        int cx = i * SUP_SPACING + SUP_SPACING / 2 + (int) Math.round((hash01(seed, i, j, salt + 1) - 0.5) * 2 * SUP_JIT);
        int cz = j * SUP_SPACING + SUP_SPACING / 2 + (int) Math.round((hash01(seed, i, j, salt + 2) - 0.5) * 2 * SUP_JIT);
        double rr = Math.sqrt((double) cx * cx + (double) cz * cz), rk = p.layerRadius(k);
        if (rr < rk - SUP_BAND || rr > rk - 12) return null;
        if (DistrictLayout.nearGrid(cx, cz, DistrictLayout.PLAZA_CLEAR + 30)) return null;
        int half = PILLAR_SPACING / 2;
        double mx = cx - (Math.floorDiv(cx, PILLAR_SPACING) * PILLAR_SPACING + half), mz = cz - (Math.floorDiv(cz, PILLAR_SPACING) * PILLAR_SPACING + half);
        if (mx * mx + mz * mz < 270.0 * 270.0) return null;            // 랜드마크가 놓이는 칸 가운데
        int r = 12 + rand(seed, i, j, salt + 3, 7);
        for (int o = -r - 6; o <= r + 6; o += 3) {                     // 큰길(철로 포함)에 걸치지 않게
            if (DistrictLayout.roadAt(p, seed, k - 1, cx + o, cz) || DistrictLayout.roadAt(p, seed, k - 1, cx, cz + o)) return null;
        }
        int stumpTop = layerBase(k - 1) + 24 + rand(seed, i, j, salt + 4, 170);
        int hangBottom = layerBottom(k) - 30 - rand(seed, i, j, salt + 5, 150);
        return new Support(cx, cz, k, r, stumpTop, hangBottom);
    }

    /** 한 컬럼에 걸친 받침 원기둥 하나(층마다 따로: 층 반지름이 같은 설정이면 여러 층 원기둥이 한 컬럼에 겹침). */
    public static final class SupHit {
        Support s;
        int top, bot;
        boolean held, stands;
    }

    /** (x, z)를 덮을 수 있는 받침 원기둥들(머리 넓어짐까지 포함, 층마다 최대 하나). */
    static java.util.List<Support> supportsNear(Params p, long seed, int x, int z) {
        java.util.List<Support> out = java.util.Collections.emptyList();
        double rr = Math.sqrt((double) x * x + (double) z * z);
        for (int k = 1; k < p.layers(); k++) {
            double rk = p.layerRadius(k);
            if (rr < rk - SUP_BAND - 40 || rr > rk + 40) continue;
            int gi = Math.floorDiv(x, SUP_SPACING), gj = Math.floorDiv(z, SUP_SPACING);
            search:
            for (int i = gi - 1; i <= gi + 1; i++) for (int j = gj - 1; j <= gj + 1; j++) {
                Support s = supportAt(p, seed, k, i, j);
                if (s == null) continue;
                double dx = x - s.cx, dz = z - s.cz, lim = s.r + 7;
                if (dx * dx + dz * dz <= lim * lim) {
                    if (out.isEmpty()) out = new java.util.ArrayList<>(2);
                    out.add(s);
                    break search;                                          // 이 층은 하나면 충분(격자 간격이 원기둥보다 훨씬 큼)
                }
            }
        }
        return out;
    }

    /** kUp층 받침 원기둥이 사각형(margin 칸 여유)에 걸리는지: kUp-1층 건물·시설이 원기둥을 피하는 데 씀. */
    static boolean supportOverlaps(Params p, long seed, int kUp, int x0, int z0, int x1, int z1, int margin) {
        if (kUp < 1 || kUp >= p.layers()) return false;
        double rk = p.layerRadius(kUp);
        double near = Math.sqrt(Math.pow(Math.max(0, Math.max(-x1, x0)), 2) + Math.pow(Math.max(0, Math.max(-z1, z0)), 2));
        double far = Math.sqrt(Math.pow(Math.max(Math.abs(x0), Math.abs(x1)), 2) + Math.pow(Math.max(Math.abs(z0), Math.abs(z1)), 2));
        if (far < rk - SUP_BAND - 30 || near > rk + 10) return false;
        int pad = SUP_JIT + 20 + margin;
        for (int i = Math.floorDiv(x0 - pad, SUP_SPACING); i <= Math.floorDiv(x1 + pad, SUP_SPACING); i++) {
            for (int j = Math.floorDiv(z0 - pad, SUP_SPACING); j <= Math.floorDiv(z1 + pad, SUP_SPACING); j++) {
                Support s = supportAt(p, seed, kUp, i, j);
                if (s == null) continue;
                double dx = Math.max(0, Math.max(x0 - s.cx, s.cx - x1)), dz = Math.max(0, Math.max(z0 - s.cz, s.cz - z1));
                double lim = s.r + 7 + margin;
                if (dx * dx + dz * dz <= lim * lim) return true;
            }
        }
        return false;
    }

    /** 받침 원기둥 블록(원기둥과 무관하면 null): 매끈한 콘크리트, 위 판 아래 14칸은 넓어지는 머리, 아래 판 위 3칸은 받침돌, 세로 얼룩. */
    static BlockState supportBlock(long seed, Column c, int x, int y, int z) {
        if (c.sup() == null) return null;
        for (SupHit h : c.sup()) {
            Support s = h.s;
            if (y < h.bot || y > h.top) continue;
            double dx = x - s.cx, dz = z - s.cz;
            double rad = s.r;
            if (h.held && y > h.top - 14) rad += (y - (h.top - 14)) * 0.45;
            if (h.stands && y < h.bot + 3) rad += 2;
            double d2 = dx * dx + dz * dz;
            if (d2 > rad * rad) continue;
            if (!h.held && y > h.top - 3 && hash01(seed, x * 7 + y, z, 733) < 0.3) return REBAR;   // 부러진 끝
            if (!h.stands && y < h.bot + 3 && hash01(seed, x * 7 + y, z, 734) < 0.3) return REBAR;
            if (Math.sqrt(d2) > rad - 1.3) {
                double phi = Math.atan2(dz, dx);
                if (noise(seed, phi * s.r / 2.0, y / 30.0, 1.0, 735) > 0.72) return PILLAR;
                return TW_WALL;
            }
            return PILLAR;
        }
        return null;
    }

    /**
     * k층에서 탈락한 조각이 아래층에 떨어져 놓인 모습의 높이(이 컬럼 기준). 탈락한 조각과 거의 같은 발자국이고,
     * 한쪽이 기울어 걸쳐져 있으며, 물결 모양 균열로 몇 조각으로 갈라져 있다.
     */
    private static int debrisHeight(long seed, int k, Hit h, int wx, int wz) {
        double e = h.e + (noise(seed, wx, wz, 6.0, 351) - 0.5) * 3.0;
        double m = 2.0 + 2.0 * hash01(seed, h.i, h.j, 352 + 1000 * k);
        if (e < m) return 0;
        double ang = hash01(seed, h.i, h.j, 353 + 1000 * k) * 2 * Math.PI;
        double slope = 0.08 + 0.14 * hash01(seed, h.i, h.j, 354 + 1000 * k);
        double h0 = 4.0 + 10.0 * hash01(seed, h.i, h.j, 355 + 1000 * k);
        double hd = h0 + slope * ((wx + 0.5 - h.sx) * Math.cos(ang) + (wz + 0.5 - h.sz) * Math.sin(ang))
                + (noise(seed, wx, wz, 40.0, 356) - 0.5) * 6.0;
        hd *= Math.min(1.0, (e - m) / 6.0 + 0.2);   // 가장자리는 얇게
        double r = noise(seed, wx, wz, 38.0, 357 + 10 * k);
        if (Math.abs(r - 0.5) < 0.022) return 0;     // 균열
        return (int) Math.max(2, Math.min(22, Math.round(hd)));
    }

    // ---------------- 기둥 ----------------
    private static Pillar pillar(long seed, int cx, int cz) {
        double sx = 0, sz = 0;
        if (hash01(seed, cx, cz, 91) < 0.2) {
            double deg = 2.0 + 3.0 * hash01(seed, cx, cz, 92);
            double m = Math.tan(Math.toRadians(deg));
            double ang = hash01(seed, cx, cz, 93) * 2 * Math.PI;
            sx = Math.cos(ang) * m;
            sz = Math.sin(ang) * m;
        }
        double r = hash01(seed, cx, cz, 94);
        double u = hash01(seed, cx, cz, 95);
        int brk = r < 0.4 ? (int) (u * 9) : (r < 0.8 ? 8 + (int) (u * 23) : 30 + (int) (u * 41));
        double pa = hash01(seed, cx, cz, 96) * 2 * Math.PI;
        double pm = 0.15 + 0.45 * hash01(seed, cx, cz, 97);
        double ra = hash01(seed, cx, cz, 98) * 2 * Math.PI;
        return new Pillar(cx, cz, sx, sz, brk, Math.cos(pa) * pm, Math.sin(pa) * pm, ra);
    }

    /** 높이 y에서 기둥 반지름: 아래로 갈수록 굵어진다. */
    private static double radiusAt(int ytop, int y) {
        return Math.min(PILLAR_MAX_R, PILLAR_R + PILLAR_TAPER * Math.max(0, ytop - y));
    }

    private static double footprintD2(Pillar pl, int x, int z, int y, int ytop) {
        double sh = Math.min(TILT_SPAN, Math.max(0, ytop - y));
        double dx = x - (pl.cx + pl.slopeX * sh), dz = z - (pl.cz + pl.slopeZ * sh);
        return dx * dx + dz * dz;
    }

    private static boolean inFootprint(Pillar pl, int x, int z, int y, int ytop) {
        double r = radiusAt(ytop, y);
        return footprintD2(pl, x, z, y, ytop) <= r * r;
    }

    private static boolean anyFootprint(Pillar pl, int x, int z, int ytop) {
        for (int y = ytop; y > 0; y -= 32) {
            if (inFootprint(pl, x, z, y, ytop)) return true;
        }
        return inFootprint(pl, x, z, 0, ytop);
    }

    /** 판이 없는 자리의 기둥이 부러진 높이: 기둥마다 깊이가 다르고 파단면이 기울어져 있고 울퉁불퉁하다. */
    private static int breakY(long seed, Pillar pl, int x, int z, int ytop) {
        double plane = pl.planeA * (x - pl.cx) + pl.planeB * (z - pl.cz);
        double jag = noise(seed, x, z, 5.0, 51);
        int by = ytop - 1 - pl.brk - (int) Math.round(Math.max(0.0, plane) + jag * 6.0);
        return Math.max(6, by);
    }

    /**
     * 부러진 기둥의 철근: 기둥마다 정해진 4곳(기둥 중심에서 REBAR_DIST, 90도 간격)에 3x3 묶음.
     * 묶음별로 존재 여부(75%)와 높이(윗면 위로 5~14)가 정해져 있다. 없으면 -1.
     */
    private static int rebarTopAt(long seed, Pillar pl, int x, int z, int pillarTop, int ytop) {
        for (int k = 0; k < 4; k++) {
            double ang = pl.rebarAng + k * Math.PI / 2;
            int bx = pl.cx + (int) Math.round(REBAR_DIST * Math.cos(ang)) - 1;
            int bz = pl.cz + (int) Math.round(REBAR_DIST * Math.sin(ang)) - 1;
            if (x < bx || x > bx + 2 || z < bz || z > bz + 2) continue;
            if (hash01(seed, pl.cx + k * 7, pl.cz, 83) >= 0.75) return -1;
            int by = breakY(seed, pl, bx + 1, bz + 1, ytop);
            double rr = radiusAt(ytop, by) - 3.0;
            double lim = rr * rr;
            if (footprintD2(pl, bx, bz, by, ytop) > lim || footprintD2(pl, bx + 2, bz + 2, by, ytop) > lim
                    || footprintD2(pl, bx, bz + 2, by, ytop) > lim || footprintD2(pl, bx + 2, bz, by, ytop) > lim) return -1;
            int h = 5 + rand(seed, pl.cx + k * 7, pl.cz, 84, 10);
            return Math.max(by + h, pillarTop + 1);
        }
        return -1;
    }

    // ---------------- 탑 ----------------
    static int towerCoord(int v) {
        return Math.floorDiv(v + PILLAR_SPACING / 2, PILLAR_SPACING) * PILLAR_SPACING;
    }

    /** 이 격자점을 덮는 가장 높은 층(없으면 -1). 1 이상이면 그 자리는 층을 잇는 탑이다. */
    static int towerTopLayer(Params p, int cx, int cz) {
        double c2 = (double) cx * cx + (double) cz * cz;
        for (int k = p.layers() - 1; k >= 0; k--) {
            double rr = p.layerRadius(k) - (k >= 1 ? PLAZA_R : PILLAR_MAX_R) - 3.0 * RIM_STEP;   // 가장자리에 걸치지 않게
            if (rr > 0 && c2 <= rr * rr) return k;
        }
        return -1;
    }

    private static Tower tower(long seed, int cx, int cz, int topLayer) {
        boolean broken = hash01(seed, cx, cz, 401) < 0.2;
        int gk = Math.min(topLayer - 1, (int) (hash01(seed, cx, cz, 402) * topLayer));
        int lo = layerBase(gk) + 14, hi = layerBottom(gk + 1) - 4;
        int y0 = lo + (int) (hash01(seed, cx, cz, 403) * (hi - lo) * 0.4);
        int y1 = Math.min(hi, y0 + 40 + (int) (hash01(seed, cx, cz, 404) * 70));
        double tearAng = hash01(seed, cx, cz, 405) * 2 * Math.PI;
        double tearHalf = 0.35 + 0.4 * hash01(seed, cx, cz, 406);
        boolean rampGap = broken && hash01(seed, cx, cz, 407) < 0.5;
        double gapAng = tearAng + (hash01(seed, cx, cz, 408) - 0.5) * tearHalf;
        Tower t = new Tower(cx, cz, topLayer, broken, tearAng, tearHalf, y0, y1, rampGap, gapAng);
        t.elevs = elevators(seed, cx, cz, topLayer, broken, tearAng, tearHalf, y0, y1);
        return t;
    }

    private static double angDiff(double a, double b) {
        double d = Math.abs(a - b) % (2 * Math.PI);
        return d > Math.PI ? 2 * Math.PI - d : d;
    }

    /** k층 출입구의 방향: 경사로가 그 층 높이를 지나는 각도. */
    static double doorAngle(int k) {
        double turns = (double) (layerBase(k) - layerBase(0)) / RAMP_PITCH;
        return (turns - Math.floor(turns)) * 2 * Math.PI;
    }

    /** 연락탑 몸통(벽 바깥면) 반지름: 최하층 바닥 위는 곧은 원기둥, 그 아래 기초는 아래로 조금 넓어진다. */
    static double towerR(int y) {
        int b0 = layerBase(0);
        return y >= b0 ? TOWER_R : Math.min(TOWER_R + 6, TOWER_R + 0.03 * (b0 - y));
    }

    /** 바깥 나선 계단이 층 판(광장)과 만나는 각도. 안쪽 경사로 출입구의 반대쪽. */
    static double stairPhase() { return doorAngle(0) + Math.PI; }

    /**
     * 바깥 나선 계단의 서는 높이(반 칸 단위, 각도 phi에서 y 근처 바퀴). 없으면 NaN.
     * 최하층 광장(b0 + 1)에서 시작해 STAIR_PITCH마다 한 바퀴씩 오르며, 층 간격이 피치의 배수라 층마다 같은 각도에서 광장에 닿는다.
     */
    private static double stairS(int wallTop, double phi, int y) {
        double u = (phi - stairPhase()) / (2 * Math.PI);
        u -= Math.floor(u);
        double s0 = layerBase(0) + 1 + STAIR_PITCH * u;
        int m1 = (int) Math.floor((y - s0) / STAIR_PITCH);
        for (int m = m1; m <= m1 + 1; m++) {
            if (m < 0) continue;
            double S = s0 + STAIR_PITCH * m;
            if (S > wallTop + 1 + 1e-6) continue;
            double s2 = Math.floor(S * 2) / 2;
            int sb = (int) Math.floor(s2), top = s2 - sb >= 0.5 ? sb + 1 : sb;
            if (y >= sb - 6 && y <= top + 4) return s2;
        }
        return Double.NaN;
    }

    /** 승강기 받침 등이 바깥 계단을 막지 않게: (x, y, z)가 계단 둘레(위 4칸·아래 6칸)인지. */
    static boolean stairNear(int cx, int cz, int wallTop, int x, int y, int z) {
        double phi = Math.atan2(z - cz, x - cx);
        if (phi < 0) phi += 2 * Math.PI;
        return !Double.isNaN(stairS(wallTop, phi, y));
    }

    private static final BlockState TW_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState TW_HATCH_BACK = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState ST_DECK = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState ST_SLAB = Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState();
    private static final BlockState ST_POST = Blocks.ANDESITE_WALL.defaultBlockState();
    private static final BlockState PLANK = Blocks.SPRUCE_SLAB.defaultBlockState();

    /**
     * 바깥 나선 계단(원작 3화 그림의 탑을 비스듬히 감는 점선): 폭 3칸 돌 계단(반 칸씩 오름), 바깥 끝에 2칸마다 낮은 기둥(멀리서 점선),
     * 12칸마다 벽에 붙은 받침, 판을 지나는 곳은 위 4칸을 비워 광장 위로 나옴. 군데군데 끊겼고 그중 반은 누군가 나무 발판을 덧댐(원작 8화).
     * r은 탑 중심에서의 거리(R < r ≤ R + 4). 계단과 무관한 높이면 null.
     */
    private static BlockState stairBlock(long seed, Tower t, double r, double phi, int y) {
        double s2 = stairS(t.wallTop, phi, y);
        if (Double.isNaN(s2)) return null;
        int sb = (int) Math.floor(s2);
        boolean half = s2 - sb >= 0.5;
        int stand = half ? sb + 1 : sb;               // 발 바로 위 칸
        double arc = phi * TOWER_R;
        int seg = (int) Math.floor(arc / 14.0), turn = (int) Math.floor((s2 - layerBase(0)) / STAIR_PITCH);
        boolean gap = hash01(seed, t.cx + seg, t.cz + turn * 977, 471) < 0.006 && s2 > layerBase(0) + 12
                && Math.abs(s2 - (layerBase((int) Math.round((s2 - layerBase(0)) / LAYER_SPACING)) + 1)) > 14;
        boolean patched = gap && hash01(seed, t.cx + seg, t.cz + turn * 977, 472) < 0.8;
        boolean edge = r > TOWER_R + STAIR_W;
        if (y >= stand && y <= stand + 3) {
            if (y == stand && edge && !gap && Math.floorMod((int) Math.floor(arc), 3) == 0) return ST_POST;
            if (y == stand && edge && patched && Math.floorMod((int) Math.floor(arc), 4) == 0) return Blocks.SPRUCE_FENCE.defaultBlockState();
            return AIR;                                // 머리 공간(판·광장을 지나는 곳을 파냄)
        }
        if (gap) {
            if (patched && r > TOWER_R + 0.6 && r <= TOWER_R + 2.6) {   // 덧댄 나무 발판(폭 2, 반 칸씩 오름)
                if (half && y == sb) return PLANK;
                if (!half && y == sb - 1) return Blocks.SPRUCE_PLANKS.defaultBlockState();
            }
            return y >= sb - 2 && y < stand ? AIR : null;
        }
        if (half && y == sb) return ST_SLAB;
        if (y < sb && y >= sb - 2) return ST_DECK;
        if (Math.floorMod((int) Math.floor(arc), 12) == 0 && y < sb - 2 && y >= sb - 5) {   // 벽 받침(아래로 갈수록 벽 쪽으로)
            int dn = sb - 2 - y;
            if (r <= TOWER_R + 3 - dn) return ST_DECK;
        }
        return null;
    }

    /**
     * 탑이 이 블록을 정하면 그 블록, 탑과 무관한 자리면 null.
     * 연락탑(원작: 층을 잇는 거대한 원기둥, 안의 장치는 사람이 못 움직여 바깥 벽에 승강기를 덧붙여 씀. 3화 그림):
     * 매끈한 밝은 콘크리트 원기둥(지름 220)에 세로로 흘러내린 얼룩, 드문 네모 점검구, 가는 창 줄, 드문 파임,
     * 바깥을 비스듬히 감는 나선 계단(그림의 점선). 안(원작 8화: 탑 안 나선 경사로를 차로 올라 다음 층으로)은 벽을 따라 도는 넓은 경사로,
     * 가운데 심과 그 사이의 아득한 빈 공간, 64칸마다 심에서 경사로 쪽으로 뻗은 방사형 보(8화 탑 안 장면). 표면 무늬·계단 모양·보 배치는 지어냄.
     */
    static BlockState towerBlock(long seed, Tower t, int x, int y, int z, double r, double phi) {
        if (y < MIN_Y || y > t.wallTop + 5) return null;
        double rout = towerR(y);
        int base0 = layerBase(0);
        if (r > rout) {                                 // 바깥 나선 계단
            if (y < base0 - 6 || r > TOWER_OUT) return null;
            return stairBlock(seed, t, r, phi, y);
        }
        if (y > t.wallTop) return null;
        int rel = y - base0;

        if (r > TOWER_RI) {                             // 벽
            for (int k = 0; k < t.topLayer; k++) {
                int fy = layerBase(k);
                if (y > fy && y <= fy + DOOR_H && angDiff(phi, doorAngle(k)) * r <= DOOR_HALF_W) return AIR;
            }
            if (y > base0 + 4) {                        // 가는 창(안을 비추는 빛, 멀리서는 작은 점)
                int rr = Math.floorMod(rel, 64);
                if (rr >= 30 && rr <= 32) {
                    double seg = 2 * Math.PI / 16, a = phi % seg;
                    if (Math.min(a, seg - a) * r <= 0.7) return AIR;
                }
            }
            if (t.broken && y >= t.tearY0 && y <= t.tearY1) {   // 뜯겨 나간 벽
                double mid = (t.tearY0 + t.tearY1) / 2.0, hh = (t.tearY1 - t.tearY0) / 2.0 + 0.5;
                double f = (y - mid) / hh;
                double half = t.tearHalf * Math.sqrt(Math.max(0.0, 1 - f * f))
                        * (0.75 + 0.5 * noise(seed, phi * 60.0, y, 6.0, 411));
                if (angDiff(phi, t.tearAng) <= half) return AIR;
            }
            double nn = noise3(seed, x, y, z, 7.0, 101);   // 바깥 표면 파임(드묾)
            if (nn > PIT_THRESHOLD + 0.04) {
                double depth = 2.0 + 3.0 * Math.min(1.0, (nn - PIT_THRESHOLD - 0.04) / 0.1);
                if (r > rout - depth) return AIR;
            }
            if (r > rout - 2.4 && y > base0 + 16) {    // 점검구: 둘레 24칸 x 높이 48칸 칸마다 드물게 4x6 오목한 어두운 문과 테두리
                double arc = phi * TOWER_R;
                int ci = (int) Math.floor(arc / 24.0), cj = Math.floorDiv(rel, 48);
                if (hash01(seed, t.cx + ci, t.cz + cj * 131, 461) < 0.05) {
                    double u = arc - ci * 24.0 - 10.0;
                    int v = rel - cj * 48 - 20;
                    if (u >= -1 && u < 5 && v >= -1 && v <= 6) {
                        boolean frame = u < 0 || u >= 4 || v < 0 || v > 5;
                        if (r > rout - 1.3) return frame ? PILLAR : AIR;
                        if (!frame) return TW_HATCH_BACK;
                    }
                }
            }
            if (r > rout - 1.3) {
                for (Elev e : t.elevs) if (painted(seed, e, x, y, z)) return EL_PAINT;
                if (noise(seed, phi * TOWER_R / 7.0, y / 90.0, 1.0, 451) > 0.78) return PILLAR;   // 세로로 흘러내린 넓은 얼룩
                if (rel >= 0 && Math.floorMod(rel, LAYER_SPACING) < 10
                        && noise(seed, phi * TOWER_R / 2.0, y / 3.0, 1.0, 452) > 0.5) return ANDESITE;   // 판 가까이 튄 때
                return y < base0 ? PILLAR : TW_WALL;
            }
            return PILLAR;
        }
        if (r <= TOWER_RC) return r > TOWER_RC - 3 || y <= base0 || y >= t.wallTop - 2 ? PILLAR : AIR;   // 가운데 심(속이 빈 원통)

        // 벽 안쪽: 최하층 바닥 아래는 기초
        if (y <= base0) return PILLAR;
        double s0 = base0 + 1 + RAMP_PITCH * phi / (2 * Math.PI);
        int m1 = (int) Math.floor((y - s0) / RAMP_PITCH);
        double sMax = t.wallTop + 1 + 1e-6;
        boolean head = false;
        if (r >= RAMP_IN) {                             // 나선 경사로(벽 ~ RAMP_IN)
            for (int m = m1; m <= m1 + 1; m++) {
                if (m < 0) continue;
                double S = s0 + RAMP_PITCH * m;          // 이 바퀴에서 서 있는 높이
                if (S > sMax) continue;
                if (t.rampGap && S >= t.tearY0 && S <= t.tearY1 && angDiff(phi, t.gapAng) < 0.3) continue;
                double s2 = Math.floor(S * 2) / 2;
                int sb = (int) Math.floor(s2), stand = s2 - sb >= 0.5 ? sb + 1 : sb;
                if (y < sb && y >= sb - RAMP_THICK) return PILLAR;
                if (y == sb && s2 - sb >= 0.5) return RAMP_SLAB;
                if (y == stand && r < RAMP_IN + 1 && Math.floorMod((int) Math.floor(phi * r), 3) == 0) return ST_POST;   // 안쪽 끝 난간
                if (y >= stand && y <= stand + 3) head = true;
            }
        }
        if (y >= t.wallTop - 2 && !head) return PILLAR;   // 맨 위 덮개(경사로가 올라오는 자리만 뚫림)
        if (r < RAMP_IN && Math.floorMod(rel, 64) >= 61) {   // 방사형 보
            double seg = Math.PI / 4, a = (phi + hash01(seed, t.cx, t.cz, 462) * seg) % seg;
            if (Math.min(a, seg - a) * r <= 1.5) return PILLAR;
        }
        return AIR;
    }

    // ---------------- 컬럼 ----------------
    public static Column column(Params p, long seed, int wx, int wz) {
        int n = p.layers();
        Layer[] layers = new Layer[n];
        int[] rodY = new int[n];
        Arrays.fill(rodY, -1);
        long r2 = (long) wx * wx + (long) wz * wz;
        long R0 = p.radius();
        long lim0 = R0 + PILLAR_MAX_R + TILT_MARGIN + PILLAR_SPACING + 4L * RIM_STEP;
        if (r2 > lim0 * lim0) return new Column(layers, -1, -1, null, 0, rodY, null, new DistrictLayout.Decor[n], null, null, null, null, 0, 0);

        Hit h = locate(seed, p.fragmentSize(), wx, wz);
        LayerInfo[] infos = new LayerInfo[n];
        for (int k = 0; k < n; k++) {
            infos[k] = new LayerInfo();
            layers[k] = computeLayer(p, seed, k, h, wx, wz, infos[k]);
            rodY[k] = infos[k].rodY;
        }

        // 탈락한 위층 조각이 가장 가까운 아래층 판 위에 떨어져 쌓임(아래가 모두 구멍이면 허공으로 떨어진 것)
        for (int k = n - 1; k >= 1; k--) {
            if (!infos[k].fallen) continue;
            int j = -1;
            for (int q = k - 1; q >= 0; q--) {
                if (layers[q] != null) { j = q; break; }
            }
            if (j < 0) continue;
            int hd = debrisHeight(seed, k, h, wx, wz);
            if (hd <= 0) continue;
            Layer l = layers[j];
            layers[j] = new Layer(l.top(), l.bottom(), l.baseTop(), l.talus(), false, Math.min(MAX_DEBRIS, l.debris() + hd));
        }

        Pillar pil = null;
        Tower tw = null;
        int pillarTop = -1, rebarTop = -1, pYtop = 0;
        int pcx = towerCoord(wx);
        int pcz = towerCoord(wz);
        long ex = wx - pcx, ez = wz - pcz;
        long lim = Math.max(PILLAR_MAX_R + TILT_MARGIN, TOWER_OUT + 8);
        if (ex * ex + ez * ez <= lim * lim) {
            int topLayer = towerTopLayer(p, pcx, pcz);
            if (topLayer >= 1) {
                double rmax = Math.max(towerR(MIN_Y), TOWER_OUT) + 1;
                if (ex * ex + ez * ez <= rmax * rmax) tw = tower(seed, pcx, pcz, topLayer);
            } else if (topLayer == 0) {
                int ytop = layerBottom(topLayer);
                Pillar cand = pillar(seed, pcx, pcz);
                if (anyFootprint(cand, wx, wz, ytop)) {
                    pil = cand;
                    pYtop = ytop;
                    Layer lt = layers[topLayer];
                    if (lt != null) {
                        pillarTop = lt.bottom() - 1;
                    } else {
                        pillarTop = breakY(seed, pil, wx, wz, ytop);
                        rebarTop = rebarTopAt(seed, pil, wx, wz, pillarTop, ytop);
                    }
                }
            }
        }
        // 탑 바깥 승강기: 틀이 닿는 컬럼이면 기록, 객실 자리는 위층 판에 구멍
        Elev[] elev = null;
        long el = TOWER_OUT + 30;
        if (ex * ex + ez * ez <= el * el) {
            int tl = towerTopLayer(p, pcx, pcz);
            if (tl >= 1) {
                Tower tt = tw != null ? tw : tower(seed, pcx, pcz, tl);
                int cnt = 0;
                for (Elev e : tt.elevs) if (e.covers(wx, wz)) cnt++;
                if (cnt > 0) {
                    elev = new Elev[cnt];
                    int i = 0;
                    for (Elev e : tt.elevs) {
                        if (!e.covers(wx, wz)) continue;
                        elev[i++] = e;
                        if (e.inCar(wx, wz) && e.k + 1 < n) layers[e.k + 1] = null;
                    }
                }
            }
        }
        // 0층 협곡: 안쪽은 판이 없고(바닥까지 깊은 골), 가장자리 아래로 벽, 다리 자리는 무너진 건물
        int[] tr = null;
        if (tw == null && n > 0 && layers[0] != null || (tw == null && n > 0 && insideRim(p, seed, 0, wx, wz))) {
            int[] o = new int[7];
            int kind = trenchAt(p, seed, wx, wz, o);
            if (kind != TR_NONE) {
                tr = o;
                if (kind == TR_IN || kind == TR_BRIDGE) { layers[0] = null; rodY[0] = -1; }
            }
        }
        // 판 위 도시(도로, 가로등, 건물, 파인 자국, 돌무더기, 눈)
        DistrictLayout.Decor[] decor = new DistrictLayout.Decor[n];
        if (tw == null) {
            for (int k = 0; k < n; k++) {
                Layer l = layers[k];
                if (l == null && insideRim(p, seed, k, wx, wz) && !(k == 0 && tr != null)) {
                    // 건물 밑을 지나는 균열이나 구멍 가장자리는 건물 기초가 메운다(건물에 틈이 생기지 않게)
                    DistrictLayout.Building b = DistrictLayout.buildingAt(p, seed, k, wx, wz);
                    if (b != null) {
                        l = new Layer(b.base - 1, layerBottom(k), b.base - 1, false, false, 0);
                        layers[k] = l;
                        rodY[k] = -1;
                    }
                }
                if (l == null) continue;
                if (elev != null && elevClear(elev, k, wx, wz)) continue;   // 승강기 틀·승강장 자리는 꾸밈 없음
                DistrictLayout.Decor d = DistrictLayout.decorate(p, seed, k, wx, wz, l);
                if (d == null) continue;
                decor[k] = d;
                if (d.top != l.top()) {
                    layers[k] = new Layer(d.top, l.bottom(), Math.min(l.baseTop(), d.top), false, false, l.debris());
                }
            }
        }
        StartComplex.Hall hall = (tw == null && pil == null && StartComplex.touches(p, wx, wz)) ? StartComplex.hall(p, seed) : null;
        // 위층 판 가장자리를 받치는 원기둥: 위 판 아랫면에서 아래 판 윗면까지(위가 없으면 그루터기, 아래가 없으면 매달린 끝)
        SupHit[] sup = null;
        if (tw == null && pil == null) {
            java.util.ArrayList<SupHit> hits = null;
            for (Support s : supportsNear(p, seed, wx, wz)) {
                Layer up = layers[s.k], dn = layers[s.k - 1];
                SupHit hh = new SupHit();
                hh.s = s;
                hh.held = up != null;
                hh.stands = dn != null;
                double jag = (noise(seed, wx, wz, 4.0, 731) - 0.5) * 10.0 + (hash01(seed, wx, wz, 732) - 0.5) * 3.0;
                hh.top = hh.held ? up.bottom() - 1 : s.stumpTop + (int) Math.round(jag);
                hh.bot = hh.stands ? dn.maxY() + 1 : s.hangBottom + (int) Math.round(jag);
                if (hh.bot > hh.top) continue;
                if (hits == null) hits = new java.util.ArrayList<>(2);
                hits.add(hh);
            }
            if (hits != null) sup = hits.toArray(new SupHit[0]);
        }
        double twR = 0, twPhi = 0;                                     // 탑 중심에서의 거리·각도(컬럼마다 한 번만 계산)
        if (tw != null) {
            double dx = wx - tw.cx, dz = wz - tw.cz;
            twR = Math.sqrt(dx * dx + dz * dz);
            twPhi = Math.atan2(dz, dx);
            if (twPhi < 0) twPhi += 2 * Math.PI;
        }
        return new Column(layers, pillarTop, rebarTop, pil, pYtop, rodY, tw, decor, hall, elev, sup, tr, twR, twPhi);
    }

    /** 판 위 장식을 뺀 k층 판(건물 터 고르기용). */
    static Layer baseLayer(Params p, long seed, int k, int wx, int wz) {
        if (k < 0 || k >= p.layers() || !insideRim(p, seed, k, wx, wz)) return null;
        return computeLayer(p, seed, k, locate(seed, p.fragmentSize(), wx, wz), wx, wz, new LayerInfo(), false);
    }

    /** k층 하나만 조회(스폰/탐색용, 잔해 포함). 판이 없으면 null. */
    public static Layer layerAt(Params p, long seed, int k, int wx, int wz) {
        if (k < 0 || k >= p.layers()) return null;
        if (!insideRim(p, seed, k, wx, wz)) return null;
        return column(p, seed, wx, wz).layers()[k];
    }

    /** 시험용: (x, z)의 조각 격자 좌표 {i, j, bi, bj}. */
    static int[] debugCell(Params p, long seed, int wx, int wz) {
        Hit h = locate(seed, p.fragmentSize(), wx, wz);
        return new int[]{h.i, h.j, h.bi, h.bj, h.dir};
    }

    // ---------------- 블록 ----------------
    private static BlockState rubble(long seed, int x, int y, int z) {
        int r = rand(seed, x * 31 + y, z, 3, 10);
        if (r < 4) return COBBLE;
        if (r < 7) return ANDESITE;
        if (r < 9) return STONE;
        return CRACKED;
    }

    /** 하늘 패널 블록(모드가 등록한 블록). 생성기가 생성 전에 넣어 준다. 비어 있으면 대체 블록. */
    public static volatile BlockState skyPanel = null;

    /** 하늘 손상: 0 = 정상, 2 = 떨어져 나간 작은 구멍(움푹). 아주 드물다. */
    static int skyDamage(long seed, int k, int x, int z) {
        double zone = noise(seed, x, z, 400.0, 513 + k);
        if (zone < 0.80) return 0;
        double hole = noise(seed, x, z, 9.0, 511 + k) * 0.7 + noise(seed, x, z, 4.0, 512 + k) * 0.3;
        return hole > 0.86 ? 2 : 0;
    }

    /** 위층 판의 아랫면(아래층에서 올려다보면 하늘): 이음새 없는 하늘 패널. 최하층 아랫면과 위층 가장자리 띠(계단형·받침 원기둥 위)는 그냥 콘크리트. */
    private static BlockState underside(long seed, Layer l, int x, int y, int z) {
        int k = (int) Math.round((double) (l.bottom() + UNDER - LEVEL_BASE) / LAYER_SPACING);
        if (k < 1 || y > l.bottom() + 1) return null;
        if (l.bottom() != layerBottom(k)) return null;   // 계단형 가장자리·받침 원기둥 띠는 콘크리트 아랫면
        int dmg = skyDamage(seed, k, x, z);
        if (dmg == 2) return AIR;                  // 떨어져 나간 자리: 2칸 움푹 들어가 안쪽 콘크리트가 보임
        if (y != l.bottom()) return null;
        BlockState sp = skyPanel;
        return sp != null ? sp : PANEL_LIT;
    }

    public static BlockState deckBlock(long seed, Layer l, int x, int y, int z) {
        if (y < l.bottom() || y > l.maxY()) return AIR;
        if (y <= l.bottom() + 1 && l.top() - l.bottom() >= 3) {
            BlockState u = underside(seed, l, x, y, z);
            if (u != null) return u;
        }
        if (l.debris() > 0 && y > l.top()) {
            // 위층에서 떨어진 판 조각: 판과 같은 콘크리트
            if (y == l.top() + l.debris()) {
                int r = rand(seed, x, z, 4, 16);
                if (r < 3) return ANDESITE;
                if (r == 3) return COBBLE;
                return DECK_TOP;
            }
            return DECK_BODY;
        }
        if (l.slab() && y == l.top() + 1) return RUBBLE_SLAB;
        if (l.talus() && y > l.baseTop()) return rubble(seed, x, y, z);
        if (y == l.top()) {
            int r = rand(seed, x, z, 2, 16);
            if (r < 2) return ANDESITE;
            if (r == 2) return COBBLE;
            return DECK_TOP;
        }
        return DECK_BODY;
    }

    public static BlockState rodBlock() { return REBAR; }

    public static BlockState pillarBlock(long seed, Column c, int x, int y, int z) {
        Pillar pl = c.pillar();
        if (pl == null || y < MIN_Y || y >= MIN_Y + HEIGHT) return AIR;
        int ytop = c.pillarYtop();
        if (y <= c.pillarTop()) {
            double d2 = footprintD2(pl, x, z, y, ytop);
            double r = radiusAt(ytop, y);
            if (d2 <= r * r) {
                // 표면이 덩어리째 깊게 파여 있음(드물지만 3~7블록 깊이)
                double nn = noise3(seed, x, y, z, 7.0, 101);
                if (nn > PIT_THRESHOLD) {
                    double depth = 2.0 + 5.0 * Math.min(1.0, (nn - PIT_THRESHOLD) / 0.12);
                    if (Math.sqrt(d2) > r - depth) return AIR;
                }
                return PILLAR;
            }
            return AIR;
        }
        if (y <= c.rebarTop()) return REBAR;
        return AIR;
    }

    /** 모든 것을 합친 블록(기둥 우선). 생성기는 층별/기둥별로 따로 채우고, 이 함수는 조회용. */
    public static BlockState block(long seed, Column c, int x, int y, int z) {
        if (y < MIN_Y || y >= MIN_Y + HEIGHT) return AIR;
        if (c.hall() != null) {
            BlockState hs = StartComplex.block(seed, c.hall(), x, y, z);
            if (hs != null) return hs;
        }
        if (c.elev() != null) {
            for (Elev e : c.elev()) {
                BlockState es = elevatorBlock(seed, e, x, y, z);
                if (es != null) return es;
            }
        }
        if (c.tower() != null) {
            BlockState ts = towerBlock(seed, c.tower(), x, y, z, c.twR(), c.twPhi());
            if (ts != null) return ts;
        }
        if (c.sup() != null) {
            BlockState ss = supportBlock(seed, c, x, y, z);
            if (ss != null) return ss;
        }
        if (c.tr() != null) {
            BlockState ts = trenchBlock(seed, c, x, y, z);
            if (ts != null) return ts;
        }
        BlockState s = pillarBlock(seed, c, x, y, z);
        if (!s.isAir()) return s;
        int[] rods = c.rodY();
        for (int r : rods) {
            if (r >= 0 && (y == r || y == r + 1)) return REBAR;
        }
        for (DistrictLayout.Decor d : c.decor()) {
            if (d == null || y < d.top || y > d.maxY) continue;
            BlockState ds = DistrictLayout.decorBlock(seed, d, x, y, z);
            if (ds != null) return ds;
        }
        for (Layer l : c.layers()) {
            if (l != null && y >= l.bottom() && y <= l.maxY()) return deckBlock(seed, l, x, y, z);
        }
        return AIR;
    }

    // ---------------- 탐색 ----------------
    /** k층 (x, z)에서 설 수 있는 y, 설 수 없으면 -1(판 없음, 건물/가로등/기둥 자리). */
    private static int standY(Column c, int k) {
        if (k < 0 || k >= c.layers().length) return -1;
        Layer l = c.layers()[k];
        if (l == null || c.hasTower() || c.hasPillar()) return -1;
        DistrictLayout.Decor d = c.decor()[k];
        if (d == null) return l.standY();
        if (d.blocksStanding()) return -1;
        return Math.max(l.standY(), d.standY());
    }

    public static int standAt(Params p, long seed, int layer, int x, int z) {
        return standY(column(p, seed, x, z), layer);
    }

    private static int[] deckAt(Params p, long seed, int layer, int x, int z) {
        Column c = column(p, seed, x, z);
        if (layer >= 0) {
            int y = standY(c, layer);
            return y < 0 ? null : new int[]{x, z, y, layer};
        }
        for (int k = c.layers().length - 1; k >= 0; k--) {
            int y = standY(c, k);
            if (y >= 0) return new int[]{x, z, y, k};
        }
        return null;
    }

    /**
     * (x, z)에서 가장 가까운 남아 있는 판 컬럼을 찾는다. layer가 -1이면 모든 층(가까운 곳에서 같은 거리면 위층 우선).
     * 결과 {x, z, 서 있을 y, 층}, 없으면 null. 가까운 곳은 촘촘히, 먼 곳은 성기게 훑는다.
     */
    public static int[] nearestDeck(Params p, long seed, int x, int z, int maxR, int layer) {
        int[] d0 = deckAt(p, seed, layer, x, z);
        if (d0 != null) return d0;
        int r = 4;
        while (r <= maxR) {
            int step = r <= 64 ? 4 : (r <= 512 ? 16 : 64);
            int cnt = Math.max(8, Math.min(256, (int) Math.ceil(2 * Math.PI * r / step)));
            for (int i = 0; i < cnt; i++) {
                double a = 2 * Math.PI * i / cnt;
                int tx = x + (int) Math.round(r * Math.cos(a));
                int tz = z + (int) Math.round(r * Math.sin(a));
                int[] d = deckAt(p, seed, layer, tx, tz);
                if (d != null) return d;
            }
            r += step;
        }
        return null;
    }
}
