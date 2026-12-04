package com.example.tiercity;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;

/**
 * 판 윗면 위의 도시(1단계): 도로망과 구획, 구역 종류, 1층 콘크리트 건물 골격, 가로등, 윗면만 파인 자국과 돌무더기, 눈.
 * CityLayout과 같은 원칙: (설정, 시드, 좌표)만으로 결과가 정해지는 순수 함수라서 청크 경계와 무관하게 같은 결과가 나온다.
 *
 * 층별 성격(원작의 흐름):
 *  - 1층: 무너진 옛 도시. 지붕(위층) 아래는 빽빽한 시가지, 하늘로 열린 바깥은 눈 덮인 전쟁터. 가로등은 꺼져 있다.
 *  - 중간층: 도로와 켜진 가로등(나머지 테마는 다음 단계).
 *  - 최상층: 눈 덮인 빈 평원(검은 돌은 다음 단계).
 */
final class DistrictLayout {
    private DistrictLayout() {}

    // ---------------- 수치 ----------------
    static final int ROAD_SPACING = 300;     // 큰길 간격(평균). 큰길 사이 구획은 골목으로 잘게 쪼개진다
    static final int ROAD_JITTER = 36;       // 도로 위치 흔들림
    static final int ROAD_HALF = 8;          // 도로 반폭(가운데 포함 17칸, 양끝 1칸은 연석). v0.76: 5 → 8(플레이어가 다니는 길을 넓게)
    /** k층 큰길 반폭: 0층은 원작 3화의 넓은 대로처럼 23칸(반폭 11), 그 밖은 17칸. */
    static int roadHalf(int k) { return k == 0 ? 11 : ROAD_HALF; }
    static final double WARP_MAX = 55;       // 바깥쪽에서 도로가 격자를 벗어나 휘는 정도
    static final double WARP_CELL = 300;
    static final double ROAD_DROP = 0.18;    // 도로 한 구간이 없는 확률(구획이 합쳐져 보임)
    static final int LIGHT_STEP = 30;        // 큰길 가로등 간격(양쪽 모두)
    static final int POLE_H = 8;
    static final int CRATER_CELL = 40;
    static final int PILE_CELL = 28;
    static final int CEILING_MARGIN = 14;    // 건물 꼭대기와 위층 아랫면 사이 최소 여유
    static final int PLAZA_CLEAR = CityLayout.PLAZA_R + CityLayout.PLAZA_BLEND + 6;

    static final int DENSE = 0, SPARSE = 1, OPEN = 2;

    // ---------------- 블록 ----------------
    private static final BlockState ASPHALT = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState ASPHALT_DARK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState PATCH = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState PAINT = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CURB = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState RUBBLE_A = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState RUBBLE_B = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState RUBBLE_C = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
    private static final BlockState RUBBLE_D = Blocks.STONE.defaultBlockState();
    private static final BlockState POLE = Blocks.ANDESITE_WALL.defaultBlockState();
    private static final BlockState LAMP_CAP = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW.defaultBlockState();
    private static final BlockState SNOW_BLOCK = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState B_SLAB = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState B_COLUMN = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState B_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState B_WALL_WORN = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState B_FOUND = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState B_REBAR = Blocks.RAW_IRON_BLOCK.defaultBlockState();
    private static final BlockState WINDOW = Blocks.GLASS.defaultBlockState();
    private static final BlockState A_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState A_FRAME = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState STEP_SLAB = Blocks.STONE_BRICK_SLAB.defaultBlockState();

    // ---------------- 결과 ----------------
    /** 표면 재질: 0 판 그대로, 1 아스팔트, 2 연석, 3 차선 도색, 4 눈 더미, 5 파인 자국 바닥(돌무더기). */
    static final int S_DECK = 0, S_ROAD = 1, S_CURB = 2, S_PAINT = 3, S_SNOWBANK = 4, S_CRATER = 5, S_BALLAST = 6;
    /** 가로등: 0 없음, 1 부러진 기둥, 2 꺼진 가로등, 3 켜진 가로등. */
    static final int L_NONE = 0, L_STUB = 1, L_OFF = 2, L_ON = 3;

    /** 한 층의 한 컬럼 위 장식. top은 파인 자국을 반영한 판 윗면. */
    static final class Decor {
        int top;
        int surface = S_DECK;
        int pile;            // 윗면 위 돌무더기 높이
        int light = L_NONE;
        int lightH;          // 부러진 기둥 높이
        Landmarks.Struct st; // 이 컬럼을 덮는 구조물(건물, 석상, 사원, 공군 기지)
        int snowY = -1;      // 얇은 눈이 쌓이는 y
        int maxY;
        int pole;            // 전봇대: 0 없음, 1 서 있음, 2 부러짐
        int poleH;           // 부러진 전봇대 높이
        int poleAxis;        // 완목 방향(0 x, 1 z)
        int poleSide, poleArms, poleX, poleZ, poleTop;
        int[] armRel;        // 완목 높이(판 위 몇 칸)
        int[][] armTo;       // 완목마다 전선이 이어지는 상대 완목 좌표(없으면 null)

        boolean blocksStanding() { return st != null || light != L_NONE || pole != 0; }

        /** 서 있을 수 있는 y. */
        int standY() { return snowY >= 0 ? snowY : top + pile + 1; }
    }

    // ---------------- 도로망 ----------------
    static int lineX(long seed, int k, int i) {
        return i * ROAD_SPACING + (int) Math.round((CityLayout.hash01(seed, i, k, 801) - 0.5) * 2 * ROAD_JITTER);
    }

    static int lineZ(long seed, int k, int j) {
        return j * ROAD_SPACING + (int) Math.round((CityLayout.hash01(seed, k, j, 802) - 0.5) * 2 * ROAD_JITTER);
    }

    static int cellX(long seed, int k, int x) {
        int i = Math.floorDiv(x, ROAD_SPACING);
        while (lineX(seed, k, i) > x) i--;
        while (lineX(seed, k, i + 1) <= x) i++;
        return i;
    }

    static int cellZ(long seed, int k, int z) {
        int j = Math.floorDiv(z, ROAD_SPACING);
        while (lineZ(seed, k, j) > z) j--;
        while (lineZ(seed, k, j + 1) <= z) j++;
        return j;
    }

    /** 바깥쪽일수록 1: 위층 가장자리 조금 안쪽부터 그 밖(하늘로 열린 전쟁터)까지 부드럽게 커진다. */
    static double outskirt(CityLayout.Params p, int k, double x, double z) {
        if (FacilityLayout.facilityLayer(p, k)) return 0.0;   // 시설층: 어디나 반듯한 격자(철로가 곧게 뻗음)
        if (k + 1 >= p.layers()) return 1.0;
        double r1 = p.layerRadius(k + 1);
        double t = (Math.sqrt(x * x + z * z) - 0.8 * r1) / (0.35 * r1);
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** 도로망 좌표: 도심은 반듯한 격자, 바깥으로 갈수록 크게 휘어진다. */
    static int[] warp(CityLayout.Params p, long seed, int k, int x, int z) {
        double a = WARP_MAX * outskirt(p, k, x, z);
        if (a < 0.5) return new int[]{x, z};
        return new int[]{
                x + (int) Math.round(a * (2 * CityLayout.noise(seed, x, z, WARP_CELL, 830 + k) - 1)),
                z + (int) Math.round(a * (2 * CityLayout.noise(seed, x, z, WARP_CELL, 831 + k) - 1))};
    }

    private static double dropChance(CityLayout.Params p, int k, double x, double z) {
        return ROAD_DROP + 0.32 * outskirt(p, k, x, z);   // 바깥쪽은 도로가 끊겨 있는 곳이 많음
    }

    static int lotDistrict(CityLayout.Params p, long seed, int k, int ix, int jz) {
        int cx = (lineX(seed, k, ix) + lineX(seed, k, ix + 1)) / 2, cz = (lineZ(seed, k, jz) + lineZ(seed, k, jz + 1)) / 2;
        return district(p, seed, k, cx, cz);
    }

    /** 구획 ix와 ix+1이 하나의 거대 구획으로 합쳐졌는지(짝수 ix만 합침, 둘 다 빽빽한 구역일 때). */
    static boolean merged(CityLayout.Params p, long seed, int k, int ix, int jz) {
        if (k != 0 || Math.floorMod(ix, 2) != 0) return false;
        if (CityLayout.hash01(seed, ix, jz, 833) >= 0.3) return false;
        return lotDistrict(p, seed, k, ix, jz) == DENSE && lotDistrict(p, seed, k, ix + 1, jz) == DENSE;
    }

    /** 세로(남북) 도로 i의, 가로 구간 j 부분이 있는지. */
    static boolean nsRoad(CityLayout.Params p, long seed, int k, int i, int j) {
        if (merged(p, seed, k, i - 1, j)) return false;
        double mz = (lineZ(seed, k, j) + lineZ(seed, k, j + 1)) / 2.0;
        return CityLayout.hash01(seed, i, j, 803 + 17 * k) >= dropChance(p, k, lineX(seed, k, i), mz);
    }

    static boolean ewRoad(CityLayout.Params p, long seed, int k, int i, int j) {
        double mx = (lineX(seed, k, i) + lineX(seed, k, i + 1)) / 2.0;
        return CityLayout.hash01(seed, i, j, 804 + 17 * k) >= dropChance(p, k, mx, lineZ(seed, k, j));
    }

    /** (x, z)가 도로(연석 포함) 위인지. */
    static boolean roadAt(CityLayout.Params p, long seed, int k, int x, int z) {
        int[] u = warp(p, seed, k, x, z);
        int ix = cellX(seed, k, u[0]), jz = cellZ(seed, k, u[1]);
        int dxa = u[0] - lineX(seed, k, ix), dxb = lineX(seed, k, ix + 1) - u[0];
        int dza = u[1] - lineZ(seed, k, jz), dzb = lineZ(seed, k, jz + 1) - u[1];
        int li = dxa <= dxb ? ix : ix + 1, lj = dza <= dzb ? jz : jz + 1;
        return (Math.min(dxa, dxb) <= roadHalf(k) && nsRoad(p, seed, k, li, jz))
                || (Math.min(dza, dzb) <= roadHalf(k) && ewRoad(p, seed, k, ix, lj));
    }

    // ---------------- 구역 ----------------
    /** 하늘로 열린 곳인지(위층이 덮지 않음). */
    static boolean openSky(CityLayout.Params p, long seed, int k, int x, int z) {
        if (k + 1 >= p.layers()) return true;
        return !CityLayout.insideRim(p, seed, k + 1, x, z);
    }

    /**
     * 눈: 2 = 하늘로 열린 곳과 그 가장자리(두껍게, 눈 더미 포함), 1 = 지붕 밑으로 날려 들어온 흩어진 눈, 0 = 없음.
     * 위층 가장자리에서 안쪽으로 약 30블록까지는 이어지고, 그 안쪽 100블록쯤까지 점점 드문드문해진다.
     */
    static int snowAt(CityLayout.Params p, long seed, int k, int x, int z) {
        if (k + 1 >= p.layers()) return 2;
        if (!CityLayout.insideRim(p, seed, k + 1, x, z)) return 2;
        double r = Math.sqrt((double) x * x + (double) z * z);
        if (r < 1) return 0;
        double ux = x / r, uz = z / r;
        double n1 = CityLayout.noise(seed, x, z, 14.0, 822 + k);
        double d1 = 30.0 * n1;
        if (!CityLayout.insideRim(p, seed, k + 1, (int) Math.round(x + ux * d1), (int) Math.round(z + uz * d1))) return 2;
        double patch = CityLayout.noise(seed, x, z, 6.0, 824 + k) * 0.7 + CityLayout.noise(seed, x, z, 2.0, 825 + k) * 0.3;
        double d2 = 30 + 35 * CityLayout.noise(seed, x, z, 40.0, 823 + k);
        if (!CityLayout.insideRim(p, seed, k + 1, (int) Math.round(x + ux * d2), (int) Math.round(z + uz * d2))) {
            return patch > 0.45 ? 1 : 0;
        }
        double d3 = d2 + 45;
        if (!CityLayout.insideRim(p, seed, k + 1, (int) Math.round(x + ux * d3), (int) Math.round(z + uz * d3))) {
            return patch > 0.66 ? 1 : 0;
        }
        return 0;
    }

    static boolean isFinalLayer(CityLayout.Params p, int k) {
        return p.layers() >= 2 && k == p.layers() - 1;
    }

    static int district(CityLayout.Params p, long seed, int k, int x, int z) {
        double n = 0.75 * CityLayout.noise(seed, x, z, 900.0, 820 + k) + 0.25 * CityLayout.noise(seed, x, z, 260.0, 821 + k);
        if (openSky(p, seed, k, x, z)) n -= 0.12;   // 하늘 아래 바깥 고리: 전쟁터(더 비고 더 부서짐)
        else n += 0.08;                              // 지붕(위층) 아래: 빽빽한 콘크리트 정글
        if (Landmarks.cityLayer(p, k)) n += 0.06;    // 2층: 아직 사람이 살던 모습이 남은 도시
        if (n > 0.52) return DENSE;
        if (n > 0.36) return SPARSE;
        return OPEN;
    }

    /** 탑/기둥 격자점 둘레(광장) 안인지. */
    static boolean nearGrid(int x, int z, double r) {
        int tx = CityLayout.towerCoord(x), tz = CityLayout.towerCoord(z);
        double dx = x - tx, dz = z - tz;
        return dx * dx + dz * dz <= r * r;
    }

    private static double rectDist(int x0, int z0, int x1, int z1, double px, double pz) {
        double dx = Math.max(0, Math.max(x0 - px, px - x1));
        double dz = Math.max(0, Math.max(z0 - pz, pz - z1));
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---------------- 도시 조직: 큰길 사이 구획을 잘게 쪼갠 부지와 골목 ----------------
    static final int RUIN = 0, APARTMENT = 1;

    /** 건물의 한 덩어리: 사각형(구멍 하나 가능)이 f0층부터 f1-1층까지 차지. */
    static final class Vol {
        int x0, z0, x1, z1, f0, f1;
        int hx0 = 1, hz0 = 1, hx1 = 0, hz1 = 0;

        Vol(int x0, int z0, int x1, int z1, int f0, int f1) {
            this.x0 = x0; this.z0 = z0; this.x1 = x1; this.z1 = z1; this.f0 = f0; this.f1 = f1;
        }

        boolean inPlan(int x, int z) {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1 && !(x >= hx0 && x <= hx1 && z >= hz0 && z <= hz1);
        }

        boolean has(int x, int z, int f) { return f >= f0 && f < f1 && inPlan(x, z); }
    }

    static final class Building extends Landmarks.Piece {
        int base, fh, floors, cs, cw, id, style, k;
        double wallKeep, dmg;
        boolean openSky;
        Vol[] vols;
        int balconySides;                     // 비트: 0 서(-x), 1 동(+x), 2 북(-z), 3 남(+z)
        boolean dark;                         // 전기가 끊긴 건물(0층 판상 고층): 불 켜진 창·벽등 없음
        int win;                              // 창 무늬: 0 창틀 기둥 사이 3칸 창, 1 작은 창 줄(원작 3화의 0층 고층 건물)
        int stairX = Integer.MIN_VALUE, stairZ, stairF;
        int[][] doors = new int[0][];         // 다리 출입구 {x0, z0, x1, z1, y}

        /** 덮인 칸은 기초 바닥 높이까지 땅을 깎는다(DistrictLayout.floorOf). */
        @Override
        int floorAt(int x, int z) { return cov(x, z, 0) ? base : Integer.MIN_VALUE; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            return style == APARTMENT ? apartmentBlock(seed, this, x, y, z, deckTop) : buildingBlock(seed, this, x, y, z, deckTop);
        }

        @Override
        public int maxY() { return nominalTop() + 5; }

        @Override
        public int topHint(int x, int z) { return Math.min(maxY(), base + topF(x, z) * fh + 5); }

        int nominalTop() { return base + floors * fh; }

        boolean cov(int x, int z, int f) {
            for (Vol v : vols) if (v.has(x, z, f)) return true;
            return false;
        }

        /** 이 컬럼의 층 수(가장 높은 덩어리 기준). */
        int topF(int x, int z) {
            int t = 0;
            for (Vol v : vols) if (v.inPlan(x, z)) t = Math.max(t, v.f1);
            return t;
        }

        /** f층에서 벽이 빠진 방향 비트(0 서, 1 동, 2 북, 3 남). 0이면 내부. */
        int missing(int x, int z, int f) {
            int m = 0;
            if (!cov(x - 1, z, f)) m |= 1;
            if (!cov(x + 1, z, f)) m |= 2;
            if (!cov(x, z - 1, f)) m |= 4;
            if (!cov(x, z + 1, f)) m |= 8;
            return m;
        }

        boolean door(int x, int y, int z) {
            for (int[] d : doors) {
                if (x >= d[0] && x <= d[2] && z >= d[1] && z <= d[3] && y > d[4] && y <= d[4] + 3) return true;
            }
            return false;
        }

        int stairC(int x, int z) {
            if (stairX == Integer.MIN_VALUE) return 99;
            return Math.max(Math.abs(x - stairX), Math.abs(z - stairZ));
        }
    }

    /**
     * 골목 위 설치물: 0 배관(축 방향 원통), 1 다리, 2 가로등, 3 벽을 타고 내려오는 배수관, 4 골목을 건너는 전선,
     * 5 골목 전봇대(y = 맨 위 완목 높이, r = 완목 수, axis = 완목 방향, to = 완목마다 이어진 곳 {x, y, z}).
     */
    static final class Fx {
        int type, axis, x0, z0, x1, z1, y, r, mat, light;
        int[][] to;
        int wall = -1;                      // 벽에 붙은 배관: 벽 방향(0 남, 1 북, 2 동, 3 서)

        boolean covers(int x, int z) {
            if (type == 4) return (x == x0 && z == z0) || (x == x1 && z == z1);
            int m = type == 0 ? r + (r >= 1 ? 1 : 0) : 0;
            if (type == 0) {
                if (axis == 0) return x >= x0 && x <= x1 && Math.abs(z - z0) <= m;
                return z >= z0 && z <= z1 && Math.abs(x - x0) <= m;
            }
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }

        int top() { return type == 0 ? y + r + 1 : type == 1 || type == 3 || type == 4 || type == 5 ? y + 1 : Integer.MIN_VALUE; }
    }

    /** 부지 사이의 골목(쪼갠 틈). axis 0: 틈이 x 방향으로 벌어짐(골목은 z 방향으로 뻗음). */
    static final class Alley extends Landmarks.Piece {
        int axis, gap, base = Integer.MIN_VALUE;
        Fx[] fx = new Fx[0];

        @Override public BlockState block(long seed, int x, int y, int z, int deckTop) { return null; }
        @Override public int maxY() { return 0; }
    }

    /** 한 컬럼에 걸친 골목 설치물만 모은 것(장식용). */
    static final class AlleyCol implements Landmarks.Struct {
        final Fx[] fx;
        final int k;
        final int max;

        AlleyCol(Fx[] fx, int k, int max) { this.fx = fx; this.k = k; this.max = max; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            for (Fx f : fx) {
                BlockState s = fxBlock(seed, f, k, x, y, z, deckTop);
                if (s != null) return s;
            }
            return null;
        }

        @Override public int maxY() { return max; }
    }

    static final class Lot {
        int district, bx0, bz0, nbx, nbz;
        Building[] buildings = new Building[0];
        Works[] works = new Works[0];
        Alley[] alleys;
        java.util.ArrayList<Landmarks.Piece>[] buckets;

        Landmarks.Piece find(int x, int z) {
            if (buckets == null) return null;
            int i = Math.floorDiv(x, 16) - bx0, j = Math.floorDiv(z, 16) - bz0;
            if (i < 0 || j < 0 || i >= nbx || j >= nbz) return null;
            java.util.ArrayList<Landmarks.Piece> l = buckets[i + j * nbx];
            if (l == null) return null;
            for (Landmarks.Piece pc : l) if (pc.contains(x, z)) return pc;
            return null;
        }

        @SuppressWarnings("unchecked")
        void index(java.util.List<Landmarks.Piece> pieces, int x0, int z0, int x1, int z1) {
            bx0 = Math.floorDiv(x0, 16); bz0 = Math.floorDiv(z0, 16);
            nbx = Math.floorDiv(x1, 16) - bx0 + 1; nbz = Math.floorDiv(z1, 16) - bz0 + 1;
            buckets = new java.util.ArrayList[nbx * nbz];
            for (Landmarks.Piece pc : pieces) {
                for (int i = Math.max(0, Math.floorDiv(pc.x0, 16) - bx0); i <= Math.min(nbx - 1, Math.floorDiv(pc.x1, 16) - bx0); i++) {
                    for (int j = Math.max(0, Math.floorDiv(pc.z0, 16) - bz0); j <= Math.min(nbz - 1, Math.floorDiv(pc.z1, 16) - bz0); j++) {
                        if (buckets[i + j * nbx] == null) buckets[i + j * nbx] = new java.util.ArrayList<>(4);
                        buckets[i + j * nbx].add(pc);
                    }
                }
            }
        }

        /** (x, z)에서 r 이내에 있는 건물 중 가장 가까운 거리(없으면 큰 값). */
        double nearBuilding(int x, int z, double r, double minDmg) {
            if (buckets == null) return 1e9;
            double best = 1e9;
            for (int i = Math.floorDiv((int) (x - r), 16) - bx0; i <= Math.floorDiv((int) (x + r), 16) - bx0; i++) {
                for (int j = Math.floorDiv((int) (z - r), 16) - bz0; j <= Math.floorDiv((int) (z + r), 16) - bz0; j++) {
                    if (i < 0 || j < 0 || i >= nbx || j >= nbz || buckets[i + j * nbx] == null) continue;
                    for (Landmarks.Piece pc : buckets[i + j * nbx]) {
                        if (!(pc instanceof Building) || ((Building) pc).dmg < minDmg) continue;
                        best = Math.min(best, rectDist(pc.x0, pc.z0, pc.x1, pc.z1, x + 0.5, z + 0.5));
                    }
                }
            }
            return best;
        }
    }

    private static final ThreadLocal<HashMap<Long, Lot>> LOT_CACHE = ThreadLocal.withInitial(HashMap::new);

    static Lot lot(CityLayout.Params p, long seed, int k, int ix, int jz) {
        HashMap<Long, Lot> cache = LOT_CACHE.get();
        long key = CityLayout.hash(seed ^ CityLayout.pmix(p), ix, jz, 7002 + 31 * k);   // 섞인 키(XOR 키는 충돌함)
        Lot cached = cache.get(key);
        if (cached != null) return cached;
        Lot lot = buildLot(p, seed, k, ix, jz);
        if (cache.size() > 384) cache.clear();          // 스레드마다 캐시가 따로 있어 작게(구획 하나 약 30~50KB)
        cache.put(key, lot);
        return lot;
    }

    /** 쪼개기 규칙(층별). */
    private static final class Ctx {
        CityLayout.Params p;
        long seed;
        int k, ix, jz, minPlot, maxPlot, base, fh, ceil, lx0, lz0, lx1, lz1;
        double stop;
        boolean city, mega;
        java.util.SplittableRandom rng;
        java.util.ArrayList<int[]> plots = new java.util.ArrayList<>();
        java.util.ArrayList<Alley> alleys = new java.util.ArrayList<>();
        java.util.ArrayList<Works> works = new java.util.ArrayList<>();
    }

    private static Lot buildLot(CityLayout.Params p, long seed, int k, int ix, int jz) {
        Lot lot = new Lot();
        lot.district = lotDistrict(p, seed, k, ix, jz);
        if (FacilityLayout.facilityLayer(p, k)) {
            FacilityLayout.fill(p, seed, k, ix, jz, lot);
            return lot;
        }
        boolean city = Landmarks.cityLayer(p, k);
        if ((k != 0 && !city) || isFinalLayer(p, k)) return lot;
        if (merged(p, seed, k, ix - 1, jz)) return lot;           // 서쪽 구획과 합쳐짐: 건물은 서쪽 구획이 지음
        boolean mega = merged(p, seed, k, ix, jz);
        int margin = city ? roadHalf(k) + 3 : roadHalf(k) + 1;
        int lx0 = lineX(seed, k, ix) + margin, lx1 = lineX(seed, k, ix + (mega ? 2 : 1)) - margin;
        int lz0 = lineZ(seed, k, jz) + margin, lz1 = lineZ(seed, k, jz + 1) - margin;
        if (lx1 - lx0 < 24 || lz1 - lz0 < 24) return lot;

        Ctx c = new Ctx();
        c.p = p; c.seed = seed; c.k = k; c.ix = ix; c.jz = jz; c.city = city; c.mega = mega;
        c.lx0 = lx0; c.lz0 = lz0; c.lx1 = lx1; c.lz1 = lz1;
        c.rng = new java.util.SplittableRandom(CityLayout.hash(seed, ix, jz, 7100 + 31 * k));
        if (city) { c.minPlot = 14; c.maxPlot = 56; c.stop = 0.3; c.fh = 5; }
        else { c.minPlot = 16; c.maxPlot = mega ? 180 : 72; c.stop = 0.3; c.fh = 6; }

        // 구획 전체가 같은 기초 높이(다리와 층이 이웃 건물끼리 맞도록)
        int maxTop = Integer.MIN_VALUE;
        for (int a = 0; a <= 8; a++) for (int b = 0; b <= 8; b++) {
            CityLayout.Layer l = CityLayout.baseLayer(p, seed, k, lx0 + (lx1 - lx0) * a / 8, lz0 + (lz1 - lz0) * b / 8);
            if (l != null) maxTop = Math.max(maxTop, l.top());
        }
        if (maxTop == Integer.MIN_VALUE) return lot;
        c.base = maxTop + 1;
        c.ceil = ceilingFor(p, seed, k, lx0, lz0, lx1, lz1);

        // 1층 쇠기둥 숲: 구획 전체가 하나의 숲(골목·건물 없음). 랜드마크·위층 받침 원기둥과 겹치면 보통 구획으로
        if (city && cityZone(seed, (lx0 + lx1) / 2, (lz0 + lz1) / 2) == Z_FOREST
                && !Landmarks.overlapsSite(p, seed, k, lx0, lz0, lx1, lz1, 10) && !CityLayout.supportOverlaps(p, seed, k + 1, lx0, lz0, lx1, lz1, 4)) {
            int med = medianTop(p, seed, k, lx0, lz0, lx1, lz1);
            PoleForest pf = PoleForest.make(lx0, lz0, lx1, lz1, med != Integer.MIN_VALUE ? med + 1 : c.base);
            java.util.ArrayList<Landmarks.Piece> one = new java.util.ArrayList<>();
            one.add(pf);
            lot.buildings = new Building[0];
            lot.works = new Works[0];
            lot.index(one, lx0 - 2, lz0 - 2, lx1 + 2, lz1 + 2);
            lot.alleys = new Alley[0];
            return lot;
        }
        split(c, lx0, lz0, lx1, lz1, 0);

        java.util.ArrayList<Landmarks.Piece> pieces = new java.util.ArrayList<>();
        java.util.ArrayList<Building> list = new java.util.ArrayList<>();
        boolean warped = outskirt(p, k, (lx0 + lx1) / 2.0, (lz0 + lz1) / 2.0) > 0.01;
        int pi = 0;
        for (int[] pl : c.plots) {
            pi++;
            makePlot(c, lot, pl, pi, warped, pieces, list);
        }
        lot.buildings = list.toArray(new Building[0]);
        lot.works = c.works.toArray(new Works[0]);
        pieces.addAll(c.alleys);
        lot.index(pieces, lx0 - 2, lz0 - 2, lx1 + 2, lz1 + 2);
        for (Alley al : c.alleys) furnishAlley(c, lot, al);
        linkAlleys(c, lot);
        lot.alleys = c.alleys.toArray(new Alley[0]);
        return lot;
    }

    /** 건물 사이 틈(골목) 폭. 붙은 건물 없이 대부분 3칸 이상(넓은 골목엔 전봇대와 가로등이 선다). */
    private static int gapWidth(Ctx c, int depth) {
        if (depth == 0) return c.city ? 9 + c.rng.nextInt(5) : 11 + c.rng.nextInt(4);
        double r = c.rng.nextDouble();
        if (c.city) {
            if (r < 0.10) return 3;
            if (r < 0.45) return 4 + c.rng.nextInt(2);
            if (r < 0.80) return 6 + c.rng.nextInt(3);
            return 9 + c.rng.nextInt(4);
        }
        if (r < 0.08) return 3;
        if (r < 0.40) return 4 + c.rng.nextInt(3);
        if (r < 0.76) return 7 + c.rng.nextInt(3);
        return 10 + c.rng.nextInt(4);
    }

    private static void split(Ctx c, int x0, int z0, int x1, int z1, int depth) {
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        int gap = gapWidth(c, depth);
        boolean canX = w >= 2 * c.minPlot + gap, canZ = d >= 2 * c.minPlot + gap;
        boolean small = w <= c.maxPlot && d <= c.maxPlot;
        if ((!canX && !canZ) || (small && depth > 0 && c.rng.nextDouble() < c.stop) || depth > 9) {
            c.plots.add(new int[]{x0, z0, x1, z1});
            return;
        }
        boolean alongX;
        if (canX && canZ) alongX = w > d * 1.25 || (d <= w * 1.25 && c.rng.nextBoolean());
        else alongX = canX;
        int len = alongX ? w : d;
        int lo = alongX ? x0 : z0;
        double f = 0.3 + 0.4 * c.rng.nextDouble();
        int pos = lo + Math.max(c.minPlot, Math.min(len - c.minPlot - gap, (int) Math.round((len - gap) * f)));
        if (alongX) {
            split(c, x0, z0, pos - 1, z1, depth + 1);
            if (gap > 0) addAlley(c, pos, z0, pos + gap - 1, z1, 0, gap);
            split(c, pos + gap, z0, x1, z1, depth + 1);
        } else {
            split(c, x0, z0, x1, pos - 1, depth + 1);
            if (gap > 0) addAlley(c, x0, pos, x1, pos + gap - 1, 1, gap);
            split(c, x0, pos + gap, x1, z1, depth + 1);
        }
    }

    private static void addAlley(Ctx c, int x0, int z0, int x1, int z1, int axis, int gap) {
        Alley a = new Alley();
        a.x0 = x0; a.z0 = z0; a.x1 = x1; a.z1 = z1; a.axis = axis; a.gap = gap; a.base = c.base;
        c.alleys.add(a);
    }

    private static boolean blockedRect(Ctx c, int x0, int z0, int x1, int z1, boolean warped) {
        CityLayout.Params p = c.p;
        if (c.k == 0 && StartComplex.exitOverlaps(p, c.seed, x0, z0, x1, z1, 8)) return true;
        if (c.city && Landmarks.overlapsSite(p, c.seed, c.k, x0, z0, x1, z1, 10)) return true;
        if (CityLayout.supportOverlaps(p, c.seed, c.k + 1, x0, z0, x1, z1, 4)) return true;   // 위층 판 받침 원기둥
        if (c.k == 0 && CityLayout.trenchOverlaps(p, c.seed, x0, z0, x1, z1, 4)) return true;   // 0층 협곡
        if (warped) {
            for (int t = 0; t <= 2 * ((x1 - x0) + (z1 - z0)); t += 4) {
                int px, pz, ww = x1 - x0, dd = z1 - z0;
                if (t <= ww) { px = x0 + t; pz = z0; }
                else if (t <= ww + dd) { px = x1; pz = z0 + (t - ww); }
                else if (t <= 2 * ww + dd) { px = x1 - (t - ww - dd); pz = z1; }
                else { px = x0; pz = z1 - (t - 2 * ww - dd); }
                if (roadAt(p, c.seed, c.k, px, pz)) return true;
            }
        }
        int missing = 0;
        for (int a = 0; a <= 2; a++) for (int b = 0; b <= 2; b++) {
            if (CityLayout.baseLayer(p, c.seed, c.k, x0 + (x1 - x0) * a / 2, z0 + (z1 - z0) * b / 2) == null) missing++;
        }
        return missing > 2;
    }

    private static void makePlot(Ctx c, Lot lot, int[] pl, int pi, boolean warped,
                                 java.util.List<Landmarks.Piece> pieces, java.util.List<Building> list) {
        CityLayout.Params p = c.p;
        long seed = c.seed;
        java.util.SplittableRandom r = new java.util.SplittableRandom(CityLayout.hash(seed, c.ix * 977 + pi, c.jz, 7200 + 31 * c.k));
        int sb = c.city ? 2 : 2;
        int x0 = pl[0] + r.nextInt(sb), z0 = pl[1] + r.nextInt(sb), x1 = pl[2] - r.nextInt(sb), z1 = pl[3] - r.nextInt(sb);
        int[] t = trimForPlazas(x0, z0, x1, z1, c.minPlot - 6);
        if (t == null) return;
        x0 = t[0]; z0 = t[1]; x1 = t[2]; z1 = t[3];
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        if (w < 8 || d < 8) return;
        if (blockedRect(c, x0, z0, x1, z1, warped)) return;
        if (works(c, r, x0, z0, x1, z1, pi, pieces)) return;              // 드물게 공사 현장
        if (c.city) {                                                     // 1층 구역: 외기둥 위 아파트(원작 5화), 쇠기둥 숲(5~6화)
            int zone = cityZone(seed, (x0 + x1) / 2, (z0 + z1) / 2);
            if (zone != Z_NORMAL) {
                int med = medianTop(p, seed, c.k, x0, z0, x1, z1);
                int base = med != Integer.MIN_VALUE ? med + 1 : c.base;
                Landmarks.Piece pc = zone == Z_FOREST ? PoleForest.make(x0, z0, x1, z1, base)
                        : StiltHouses.make(r, x0, z0, x1, z1, base, Math.min(c.ceil, ceilingFor(p, seed, c.k, x0, z0, x1, z1)));
                if (pc != null) pieces.add(pc);
                return;
            }
        }
        if (!c.city && w >= 30 && d >= 30 && r.nextDouble() < FUEL_CHANCE
                && slabCity(p, seed, c.k, (x0 + x1) / 2, (z0 + z1) / 2)) {   // 드물게 급유탑(원작 3화)
            FuelTower ft = new FuelTower();
            ft.x0 = x0; ft.z0 = z0; ft.x1 = x1; ft.z1 = z1;
            ft.cx = (x0 + x1) / 2; ft.cz = (z0 + z1) / 2;
            int med = medianTop(p, seed, c.k, x0, z0, x1, z1);
            ft.base = med != Integer.MIN_VALUE ? med + 1 : c.base;
            ft.a0 = r.nextDouble() * 2 * Math.PI;
            ft.id = r.nextInt(1 << 20);
            pieces.add(ft);
            return;
        }

        int dist = district(p, seed, c.k, (x0 + x1) / 2, (z0 + z1) / 2);
        double chance;
        // 공터는 드물게(성긴 구역에서만 가끔): 빈 부지는 2층에서 석상 무리가 된다
        if (c.city) chance = dist == DENSE ? 1.0 : dist == SPARSE ? 0.96 : 0.82;
        else chance = c.mega ? 1.0 : dist == DENSE ? 1.0 : dist == SPARSE ? 0.92 : 0.75;
        if (r.nextDouble() >= chance * p.buildingDensity()) {
            if (c.city) statueGroup(c, r, x0, z0, x1, z1, pieces);
            return;
        }

        Building b = new Building();
        b.k = c.k;
        boolean slab = !c.city && slabCity(p, seed, c.k, (x0 + x1) / 2, (z0 + z1) / 2);
        b.style = c.city || slab ? APARTMENT : RUIN;
        b.dark = slab;
        if (slab) b.fh = 5;
        b.x0 = x0; b.z0 = z0; b.x1 = x1; b.z1 = z1;
        b.id = (int) (CityLayout.hash01(seed, c.ix * 977 + pi, c.jz, 844 + c.k) * Integer.MAX_VALUE);
        b.base = c.base;
        if (!slab) b.fh = c.fh;
        int med = medianTop(p, seed, c.k, x0, z0, x1, z1);
        if (med != Integer.MIN_VALUE) {
            int drop = Math.round((c.base - (med + 1)) / (float) c.fh);
            if (drop > 0) b.base = c.base - drop * c.fh;
        }
        b.openSky = openSky(p, seed, c.k, (x0 + x1) / 2, (z0 + z1) / 2);
        b.cs = 8 + r.nextInt(5);
        b.cw = b.cs >= 11 ? 3 : 2;

        int minH, maxH;
        // 대로를 마주한 부지(구획 가장자리 4칸 안): 0층 판상 고층 도시에서는 양옆이 절벽 같은 대로(원작 3화)
        boolean front = x0 - c.lx0 < 4 || c.lx1 - x1 < 4 || z0 - c.lz0 < 4 || c.lz1 - z1 < 4;
        if (slab) {
            if (dist == DENSE) { minH = front ? 75 : 40; maxH = front ? 150 : 100; }
            else if (dist == SPARSE) { minH = 25; maxH = 75; }
            else { minH = 12; maxH = 40; }
        } else if (c.city) {
            if (dist == DENSE) { minH = 20; maxH = 65; }
            else if (dist == SPARSE) { minH = 12; maxH = 36; }
            else { minH = 8; maxH = 18; }
        } else if (c.mega || (dist == DENSE && Math.min(w, d) >= 60 && r.nextDouble() < 0.3)) {
            minH = 110; maxH = 320;                                    // 거대한 폐허
            b.cs = 11 + r.nextInt(3); b.cw = 3;
        } else if (dist == DENSE) { minH = 30; maxH = 140; }
        else if (dist == SPARSE) { minH = 12; maxH = 55; }
        else { minH = 6; maxH = 20; }
        maxH = Math.min(maxH, p.buildingMaxHeight());
        minH = Math.min(minH, maxH);
        int h = minH + (int) ((maxH - minH) * Math.pow(r.nextDouble(), 0.7));
        int ceil = ceilingFor(p, seed, c.k, x0, z0, x1, z1);
        h = Math.min(h, ceil - b.base - 4 - b.fh * 2);
        int F = h / b.fh;
        if (F < 2) return;

        b.vols = forms(c, r, x0, z0, x1, z1, F, Math.max(1, (ceil - b.base - 4) / b.fh), slab);
        int fl = 0;
        for (Vol v : b.vols) fl = Math.max(fl, v.f1);
        b.floors = fl;

        if (c.city) {
            b.wallKeep = 0.97;
            b.dmg = 0.02 + 0.1 * r.nextDouble() + (b.openSky ? 0.12 : 0);
            for (int s = 0; s < 4; s++) if (r.nextDouble() < 0.35) b.balconySides |= 1 << s;
            placeStair(b, r);
        } else if (slab) {                                               // 버려진 판상 고층: 겉은 온전, 창이 많이 깨짐, 군데군데 위층이 무너짐
            b.wallKeep = 0.97;
            b.dmg = 0.06 + 0.18 * r.nextDouble() + (b.openSky ? 0.15 : 0);
            b.win = r.nextDouble() < 0.7 ? 1 : 0;
            for (int s = 0; s < 4; s++) if (r.nextDouble() < 0.15) b.balconySides |= 1 << s;
            placeStair(b, r);
        } else {
            double kw = r.nextDouble(), kd = r.nextDouble();
            if (dist == DENSE) { b.wallKeep = 0.55 + 0.35 * kw; b.dmg = 0.12 + 0.33 * kd; }
            else { b.wallKeep = 0.25 + 0.35 * kw; b.dmg = 0.40 + 0.35 * kd; }
            if (b.openSky) { b.wallKeep *= 0.7; b.dmg = Math.min(0.9, b.dmg + 0.15); }
            if (r.nextDouble() < 0.12) b.dmg = 0.85;                  // 거의 다 무너진 건물
        }
        pieces.add(b);
        list.add(b);
    }

    /** 건물 모양: 상자, 계단식, 저층부 위 탑, ㄱ자, 중정형, 높이가 다른 조각들. 옥상 증축이 붙기도 한다. */
    private static Vol[] forms(Ctx c, java.util.SplittableRandom r, int x0, int z0, int x1, int z1, int F, int maxF, boolean slab) {
        java.util.ArrayList<Vol> vs = new java.util.ArrayList<>();
        int w = x1 - x0 + 1, d = z1 - z0 + 1, mn = Math.min(w, d);
        double q = r.nextDouble();
        int form;
        if (slab) form = q < 0.45 ? 0 : q < 0.75 ? 5 : q < 0.9 ? 3 : 4;   // 판상 고층: 단순한 상자·높이 다른 조각
        else if (c.city) form = q < 0.22 ? 0 : q < 0.42 ? 5 : q < 0.6 ? 3 : q < 0.7 ? 4 : q < 0.82 ? 1 : 2;
        else form = q < 0.3 ? 0 : q < 0.5 ? 5 : q < 0.65 ? 3 : q < 0.72 ? 4 : q < 0.86 ? 1 : 2;
        if (form == 4 && mn < 26) form = 0;
        if ((form == 1 || form == 2) && mn < 20) form = 5;
        if (form == 5 && Math.max(w, d) < 22) form = 0;
        if (form == 3 && mn < 16) form = 0;
        switch (form) {
            case 1: {   // 계단식
                int s = Math.max(3, mn / 6);
                int n1 = Math.max(1, (int) (F * (0.35 + 0.2 * r.nextDouble()))), n2 = Math.max(n1 + 1, (int) (F * (0.65 + 0.15 * r.nextDouble())));
                vs.add(new Vol(x0, z0, x1, z1, 0, n1));
                vs.add(new Vol(x0 + s, z0 + s, x1 - s, z1 - s, n1, Math.min(F, n2)));
                if (mn - 4 * s >= 8 && n2 < F) vs.add(new Vol(x0 + 2 * s, z0 + 2 * s, x1 - 2 * s, z1 - 2 * s, n2, F));
                break;
            }
            case 2: {   // 저층부 위 탑
                int pf = Math.min(F - 1, 1 + r.nextInt(3));
                vs.add(new Vol(x0, z0, x1, z1, 0, pf));
                int tw = Math.max(8, (int) (w * (0.4 + 0.25 * r.nextDouble()))), td = Math.max(8, (int) (d * (0.4 + 0.25 * r.nextDouble())));
                int tx = x0 + 2 + r.nextInt(Math.max(1, w - tw - 3)), tz = z0 + 2 + r.nextInt(Math.max(1, d - td - 3));
                vs.add(new Vol(tx, tz, Math.min(x1 - 2, tx + tw - 1), Math.min(z1 - 2, tz + td - 1), pf, Math.min(maxF, F + F / 3)));
                break;
            }
            case 3: {   // ㄱ자: 긴 날개 + 짧은 날개(높이 다름)
                boolean ax = w >= d;
                int cut = (int) ((ax ? d : w) * (0.45 + 0.15 * r.nextDouble()));
                int f2 = Math.max(1, (int) (F * (0.4 + 0.5 * r.nextDouble())));
                boolean flip = r.nextBoolean(), flip2 = r.nextBoolean();
                if (ax) {
                    int zs = flip ? z0 : z1 - cut + 1;
                    vs.add(new Vol(x0, zs, x1, zs + cut - 1, 0, F));
                    int len = (int) (w * (0.35 + 0.25 * r.nextDouble()));
                    int xs = flip2 ? x0 : x1 - len + 1;
                    vs.add(flip ? new Vol(xs, z0 + cut, xs + len - 1, z1, 0, f2) : new Vol(xs, z0, xs + len - 1, z1 - cut, 0, f2));
                } else {
                    int xs = flip ? x0 : x1 - cut + 1;
                    vs.add(new Vol(xs, z0, xs + cut - 1, z1, 0, F));
                    int len = (int) (d * (0.35 + 0.25 * r.nextDouble()));
                    int zs = flip2 ? z0 : z1 - len + 1;
                    vs.add(flip ? new Vol(x0 + cut, zs, x1, zs + len - 1, 0, f2) : new Vol(x0, zs, x1 - cut, zs + len - 1, 0, f2));
                }
                break;
            }
            case 4: {   // 중정형
                Vol v = new Vol(x0, z0, x1, z1, 0, F);
                int ring = 7 + r.nextInt(Math.max(1, mn / 5));
                v.hx0 = x0 + ring; v.hz0 = z0 + ring; v.hx1 = x1 - ring; v.hz1 = z1 - ring;
                vs.add(v);
                break;
            }
            case 5: {   // 높이가 다른 조각 2~3개가 붙어 있음
                boolean ax = w >= d;
                int len = ax ? w : d;
                int n = len >= 40 ? 2 + r.nextInt(2) : 2;
                int a = ax ? x0 : z0;
                for (int i = 0; i < n; i++) {
                    int e = i == n - 1 ? (ax ? x1 : z1) : a + Math.max(8, (int) (len / (double) n * (0.7 + 0.6 * r.nextDouble()))) - 1;
                    e = Math.min(e, (ax ? x1 : z1) - (n - 1 - i) * 8);
                    int fi = Math.max(1, (int) (F * (0.35 + 0.65 * r.nextDouble())));
                    if (i == 0) fi = F;
                    vs.add(ax ? new Vol(a, z0, e, z1, 0, fi) : new Vol(x0, a, x1, e, 0, fi));
                    a = e + 1;
                    if (a > (ax ? x1 : z1)) break;
                }
                break;
            }
            default:
                vs.add(new Vol(x0, z0, x1, z1, 0, F));
        }
        // 옥상 증축(작은 덩어리 한두 층)
        if (r.nextDouble() < (c.city ? 0.45 : 0.3)) {
            Vol top = vs.get(0);
            for (Vol v : vs) if (v.f1 > top.f1) top = v;
            int vw = top.x1 - top.x0 + 1, vd = top.z1 - top.z0 + 1;
            if (vw >= 12 && vd >= 12 && top.f1 + 1 <= maxF) {
                int aw = 5 + r.nextInt(Math.min(8, vw - 9)), ad = 5 + r.nextInt(Math.min(8, vd - 9));
                int ax0 = top.x0 + 2 + r.nextInt(vw - aw - 3), az0 = top.z0 + 2 + r.nextInt(vd - ad - 3);
                vs.add(new Vol(ax0, az0, ax0 + aw - 1, az0 + ad - 1, top.f1, Math.min(maxF, top.f1 + 1 + r.nextInt(2))));
            }
        }
        return vs.toArray(new Vol[0]);
    }

    /** 계단실(2층 주거 건물): 가운데 3x3 기둥을 감아 오르는 2칸 폭 계단, 층마다 한 바퀴, 옥상까지. */
    private static void placeStair(Building b, java.util.SplittableRandom r) {
        if (b.floors < 2) return;
        for (int tries = 0; tries < 4; tries++) {
            Vol v = b.vols[r.nextInt(b.vols.length)];
            if (v.f0 != 0) continue;
            int vw = v.x1 - v.x0 + 1, vd = v.z1 - v.z0 + 1;
            if (vw < 12 || vd < 12) continue;
            int cx = r.nextBoolean() ? v.x0 + 5 : v.x1 - 5, cz = r.nextBoolean() ? v.z0 + 5 : v.z1 - 5;
            // 계단실이 지나는 모든 층에서 둘레(c<=4)가 건물 안이어야 함
            int f1 = v.f1;
            boolean ok = true;
            for (int f = 0; f < f1 && ok; f++) {
                for (int a = -4; a <= 4 && ok; a += 4) for (int c = -4; c <= 4 && ok; c += 4) {
                    if (!b.cov(cx + a, cz + c, f) || b.missing(cx + a, cz + c, f) != 0) ok = false;
                }
            }
            // 옥상 출구 위를 증축이 막지 않음
            for (Vol o : b.vols) if (o.f0 >= f1 && o.x0 <= cx + 5 && o.x1 >= cx - 5 && o.z0 <= cz + 5 && o.z1 >= cz - 5) ok = false;
            if (!ok) continue;
            b.stairX = cx; b.stairZ = cz; b.stairF = f1;
            return;
        }
    }

    /** 빈 부지(2층): 작은 석상 몇 개가 한 줄로 서 있다. */
    private static void statueGroup(Ctx c, java.util.SplittableRandom r, int x0, int z0, int x1, int z1,
                                    java.util.List<Landmarks.Piece> pieces) {
        if (r.nextDouble() > 0.55) return;
        boolean ax = (x1 - x0) >= (z1 - z0);
        int len = ax ? x1 - x0 : z1 - z0;
        int n = Math.min(1 + r.nextInt(5), Math.max(1, (len - 4) / 5));
        int sp = 4 + r.nextInt(3);
        int start = (ax ? x0 : z0) + (len - (n - 1) * sp) / 2;
        int mid = ax ? (z0 + z1) / 2 : (x0 + x1) / 2;
        int face = ax ? (r.nextBoolean() ? 0 : 1) : (r.nextBoolean() ? 2 : 3);
        int ceil = ceilingFor(c.p, c.seed, c.k, x0, z0, x1, z1);
        for (int i = 0; i < n; i++) {
            int a = start + i * sp;
            int sx = ax ? a : mid, sz = ax ? mid : a;
            if (nearGrid(sx, sz, PLAZA_CLEAR)) continue;
            CityLayout.Layer l = CityLayout.baseLayer(c.p, c.seed, c.k, sx, sz);
            if (l == null) continue;
            boolean big = r.nextDouble() < 0.18;
            int h = big ? 7 + r.nextInt(4) : 4 + r.nextInt(3);
            if (l.top() + 2 + h >= ceil) continue;
            boolean broken = r.nextDouble() < 0.08;
            int f = r.nextDouble() < 0.8 ? face : r.nextInt(4);
            pieces.add(new Landmarks.Statue(sx, sz, l.top() + 1, h, big ? 2 : 1, f, broken));
        }
    }

    // ---------------- 공사 현장 ----------------
    /** 부지 하나가 공사 현장이 될 확률(긴 변 30, 짧은 변 19 이상인 부지 중에서). */
    static final double WORKS_CHANCE = 0.011;
    /** 작업 벽 높이(단). */
    static final int WORKS_H = 9;
    private static final BlockState WK_FILL = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState WK_DIRT = Blocks.COARSE_DIRT.defaultBlockState();
    private static final BlockState WK_GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState WK_RUT = Blocks.PACKED_MUD.defaultBlockState();
    private static final BlockState WK_FOUND = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState WK_COL = Blocks.GRAY_CONCRETE.defaultBlockState();
    static final BlockState WK_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState WK_SLAB = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState WK_REBAR = Blocks.IRON_BARS.defaultBlockState();

    /**
     * 공사 현장(1·2층, 드묾): 아직 움직이는 거대 건설 기계(ConstructionMachine 엔티티, 생성 때 하나 놓임)가 아주 느리게 벽을 쌓고 있는 터.
     * 고른 땅 위에 기초판, 기둥 격자(위로 철근), 1층 바닥판, 군데군데 부어 둔 2층 바닥판, 쌓다 만 바깥벽,
     * 기계가 쌓는 작업 벽(처음엔 몇 단만), 기계가 다니는 길(바퀴 자국), 자재 더미, 쇠창살 울타리(길 양끝은 열림)와 투광등.
     * a = 기계가 다니는 방향(긴 변), b = 가로 방향. 건물은 b의 한쪽, 작업 벽(b = wb)에서 sgn 쪽으로 6칸이 기계의 길(laneB).
     */
    static final class Works extends Landmarks.Piece {
        boolean alongX;
        int A0, A1, B0, B1;            // 부지(a, b 좌표)
        int a0, a1, wb, farB, laneB, sgn;
        int base, H, courses, partial, id;

        int a(int x, int z) { return alongX ? x : z; }
        int b(int x, int z) { return alongX ? z : x; }
        int wx(int a, int b) { return alongX ? a : b; }
        int wz(int a, int b) { return alongX ? b : a; }

        /** 기계가 처음 서는 자리(월드 x, z): 작업 벽 시작 쪽 끝, 길 가운데. */
        int spawnX() { return wx(a0, laneB); }
        int spawnZ() { return wz(a0, laneB); }

        @Override int floorAt(int x, int z) { return base; }
        @Override public int maxY() { return base + H + 3; }
        @Override public BlockState block(long seed, int x, int y, int z, int deckTop) { return worksBlock(seed, this, x, y, z, deckTop); }
    }

    private static boolean works(Ctx c, java.util.SplittableRandom r, int x0, int z0, int x1, int z1, int pi,
                                 java.util.List<Landmarks.Piece> pieces) {
        if (c.k != 0 && !c.city) return false;
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        boolean ax = w >= d;
        int len = ax ? w : d, wid = ax ? d : w;
        if (len < 38 || wid < 19) return false;
        if (CityLayout.hash01(c.seed, c.ix * 977 + pi, c.jz, 846 + c.k) >= WORKS_CHANCE) return false;
        int med = medianTop(c.p, c.seed, c.k, x0, z0, x1, z1);
        if (med == Integer.MIN_VALUE) return false;
        for (int x = x0; x <= x1; x++) {                                    // 판 구멍 위에는 짓지 않음
            for (int z = z0; z <= z1; z++) if (CityLayout.baseLayer(c.p, c.seed, c.k, x, z) == null) return false;
        }
        Works s = new Works();
        s.x0 = x0; s.z0 = z0; s.x1 = x1; s.z1 = z1;
        s.alongX = ax;
        s.A0 = ax ? x0 : z0; s.A1 = ax ? x1 : z1; s.B0 = ax ? z0 : x0; s.B1 = ax ? z1 : x1;
        int L = Math.min(26, len - 26);                   // 길 양끝에 기계 다리(앞뒤 약 11칸)가 디딜 자리
        s.a0 = s.A0 + (len - L) / 2;
        s.a1 = s.a0 + L - 1;
        int bd = Math.min(12, wid - 11);
        s.sgn = r.nextBoolean() ? 1 : -1;                                // 건물이 b 작은 쪽(+1)이나 큰 쪽(-1)
        s.farB = s.sgn > 0 ? s.B0 + 2 : s.B1 - 2;
        s.wb = s.farB + s.sgn * (bd - 1);
        s.laneB = s.wb + 6 * s.sgn;
        s.H = WORKS_H;
        s.base = med + 1;
        if (s.base + s.H + 26 >= ceilingFor(c.p, c.seed, c.k, x0, z0, x1, z1)) return false;   // 기계 꼭대기 약 벽 + 22
        s.courses = 1 + r.nextInt(3);
        s.partial = r.nextInt(L);
        s.id = (int) (CityLayout.hash01(c.seed, c.ix * 977 + pi, c.jz, 847 + c.k) * Integer.MAX_VALUE);
        pieces.add(s);
        c.works.add(s);
        return true;
    }

    private static BlockState worksBlock(long seed, Works s, int x, int y, int z, int deckTop) {
        if (!s.contains(x, z) || y <= deckTop) return null;
        if (y < s.base) return WK_FILL;
        int a = s.a(x, z), b = s.b(x, z), rel = y - s.base;
        boolean inB = s.sgn > 0 ? (b >= s.farB && b <= s.wb) : (b <= s.farB && b >= s.wb);
        boolean bld = inB && a >= s.a0 && a <= s.a1;
        int lb = Math.abs(b - s.laneB);
        boolean lane = lb <= 3 && a >= s.a0 - 12 && a <= s.a1 + 12;
        boolean pole = (a == s.A0 + 1 || a == s.A1 - 1) && b == s.farB - s.sgn;
        boolean yard = !bld && !lane && !pole && a >= s.A0 + 2 && a <= s.A1 - 2 && b >= s.B0 + 2 && b <= s.B1 - 2
                && (a <= s.a0 - 13 || a >= s.a1 + 13 || (s.sgn > 0 ? b >= s.laneB + 6 : b <= s.laneB - 6));
        if (rel == 0) {
            if (bld) return WK_FOUND;
            if (lane) return lb == 2 && CityLayout.hash01(seed, x, z, 851) < 0.55 ? WK_RUT : WK_DIRT;   // 다리가 밟아 다진 자국 두 줄
            return CityLayout.hash01(seed, x, z, 850) < 0.3 ? WK_GRAVEL : WK_DIRT;
        }
        // 울타리(길 양끝 출입구는 열림)
        boolean edgeA = a == s.A0 || a == s.A1, edgeB = b == s.B0 || b == s.B1;
        if (edgeA || edgeB) {
            if (rel > 2 || (edgeA && lb <= 3)) return null;
            if (edgeA && edgeB) return WK_REBAR;
            return Fixtures.bars(edgeB == s.alongX ? 0 : 1);
        }
        if (pole) {                                                           // 투광등(건물을 비춤)
            if (rel <= 7) return Fixtures.pole();
            return rel == 8 ? Fixtures.floodLight(true) : null;
        }
        if (bld) {
            int da = a - s.a0, db = Math.abs(b - s.wb), depth = Math.abs(s.farB - s.wb);
            boolean colA = da % 4 == 0 || a == s.a1, colB = db % 4 == 0 || db == depth;
            if (colA && colB) {                                               // 기둥 + 철근
                if (rel <= s.H) return WK_COL;
                return rel <= s.H + 2 && CityLayout.hash01(seed, x, z, 851) < 0.8 ? WK_REBAR : null;
            }
            if (db == 0) {                                                    // 작업 벽: 맨 위 0~2단은 이미 헐렸고 그 아래 단은 일부만(기계가 위에서부터 허묾)
                int top = s.H - (s.courses - 1);
                return rel < top || (rel == top && da >= s.partial) ? WK_WALL : null;
            }
            boolean perim = db == depth || a == s.a0 || a == s.a1;
            if (rel == 4) return WK_SLAB;                                     // 1층 바닥판(2층 바닥)
            if (perim) {                                                      // 쌓다 만 바깥벽: 기둥 사이 칸마다 높이, 위는 들쭉날쭉
                int seg = (a == s.a0 || a == s.a1) ? db / 4 + (a == s.a0 ? 100 : 200) : da / 4;
                int hs = 1 + CityLayout.rand(seed, s.id, seg, 852, 6);
                int hh = hs + CityLayout.rand(seed, x, z, 853, 3) - 1;
                return rel <= hh ? WK_WALL : null;
            }
            if (rel == 8 && CityLayout.hash01(seed, s.id + da / 4, db / 4, 854) < 0.5) return WK_SLAB;   // 2층 바닥판은 칸마다 반쯤만
            return null;
        }
        if (yard) {                                                           // 자재 더미: 2x2 묶음, 높이 1~3, 가끔 통
            int ga = Math.floorDiv(a, 2), gb = Math.floorDiv(b, 2);
            double h = CityLayout.hash01(seed, ga, gb, 855 + s.id % 97);
            if (h < 0.05 && rel == 1 && Math.floorMod(a, 2) == 0 && Math.floorMod(b, 2) == 0) return Fixtures.barrel();
            if (h < 0.38 && rel <= 1 + CityLayout.rand(seed, ga, gb, 856, 3)) return WK_WALL;
        }
        return null;
    }

    /** (x, z) 둘레 구획(3x3)의 공사 현장들. */
    static java.util.List<Works> worksNear(CityLayout.Params p, long seed, int k, int x, int z) {
        java.util.ArrayList<Works> out = new java.util.ArrayList<>();
        if ((k != 0 && !Landmarks.cityLayer(p, k)) || isFinalLayer(p, k)) return out;
        int[] u = warp(p, seed, k, x, z);
        int ix = cellX(seed, k, u[0]), jz = cellZ(seed, k, u[1]);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                for (Works w : lot(p, seed, k, ix + a, jz + b).works) if (!out.contains(w)) out.add(w);
            }
        }
        return out;
    }

    /** 구획 (ix, jz)의 공사 현장(가장 가까운 것 찾기용). */
    static Works[] worksInLot(CityLayout.Params p, long seed, int k, int ix, int jz) {
        if ((k != 0 && !Landmarks.cityLayer(p, k)) || isFinalLayer(p, k)) return new Works[0];
        return lot(p, seed, k, ix, jz).works;
    }

    // ---------------- 골목 설치물: 가로지르는 배관, 벽을 따라가는 배관, 건물 사이 다리, 가로등 ----------------
    private static void furnishAlley(Ctx c, Lot lot, Alley al) {
        java.util.SplittableRandom r = new java.util.SplittableRandom(CityLayout.hash(c.seed, al.x0 * 31 + al.z0, al.x1 * 17 + al.z1, 7300 + c.k));
        java.util.ArrayList<Fx> out = new java.util.ArrayList<>();
        boolean ax = al.axis == 0;                       // 틈이 x로 벌어짐, 골목은 z로 뻗음
        int a0 = ax ? al.z0 : al.x0, a1 = ax ? al.z1 : al.x1;   // 골목 길이 방향 범위
        int g0 = ax ? al.x0 : al.z0, g1 = ax ? al.x1 : al.z1;   // 틈 방향 범위
        int len = a1 - a0 + 1;
        // 양쪽 벽 건물(틈 바로 바깥 칸)
        // 가로지르는 배관: 양 끝이 실제로 서 있는 벽에 닿을 때만
        int nCross = (int) (len / (c.city ? 9.0 : 14.0) * (0.5 + r.nextDouble()));
        for (int i = 0; i < nCross; i++) {
            int a = a0 + 2 + r.nextInt(Math.max(1, len - 4));
            int rad = c.city ? (r.nextDouble() < 0.8 ? 0 : 1) : (r.nextDouble() < 0.55 ? 0 : r.nextDouble() < 0.75 ? 1 : 2);
            Building A = sideBuilding(lot, ax, g0 - 1, a), B = sideBuilding(lot, ax, g1 + 1, a);
            if (A == null || B == null) continue;
            int lim = Math.min(colTopAt(c.seed, A, ax, g0 - 1, a), colTopAt(c.seed, B, ax, g1 + 1, a)) - rad - 2;
            int lo = c.base + 4 + rad;
            if (lim < lo) continue;
            int y = lo + r.nextInt(Math.min(lim - lo + 1, c.city ? 40 : 70));
            if (!wallSolid(c.seed, A, ax, g0 - 1, a, y, c.base) || !wallSolid(c.seed, B, ax, g1 + 1, a, y, c.base)) continue;
            Fx f = new Fx();
            f.type = 0; f.axis = ax ? 0 : 1; f.r = rad; f.y = y;
            if (ax) { f.x0 = g0; f.x1 = g1; f.z0 = f.z1 = a; } else { f.z0 = g0; f.z1 = g1; f.x0 = f.x1 = a; }
            f.mat = r.nextInt(3);
            out.add(f);
            if (c.city && r.nextDouble() < 0.4 && rad == 0) {    // 배관 묶음
                Fx f2 = new Fx();
                f2.type = 0; f2.axis = f.axis; f2.r = 0; f2.y = f.y + (r.nextBoolean() ? 1 : -1); f2.mat = f.mat;
                if (ax) { f2.x0 = g0; f2.x1 = g1; f2.z0 = f2.z1 = a + 1; } else { f2.z0 = g0; f2.z1 = g1; f2.x0 = f2.x1 = a + 1; }
                if (f2.y > c.base + 3 && wallSolid(c.seed, A, ax, g0 - 1, a + 1, f2.y, c.base)
                        && wallSolid(c.seed, B, ax, g1 + 1, a + 1, f2.y, c.base)) out.add(f2);
            }
        }
        // 벽을 따라가는 배관: 벽 바로 옆 칸, 5칸마다 고정 클램프. 지나는 구간의 벽이 서 있어야 함
        if (al.gap >= 3) {
            int nPar = (c.city ? 1 : 0) + r.nextInt(3);
            for (int i = 0; i < nPar; i++) {
                boolean sideA = r.nextBoolean();
                int g = sideA ? g0 : g1, wallG = sideA ? g0 - 1 : g1 + 1;
                int s0 = a0 + r.nextInt(Math.max(1, len / 2)), s1 = Math.min(a1, s0 + 12 + r.nextInt(Math.max(1, len)));
                int lim = Integer.MAX_VALUE;
                boolean ok = true;
                for (int a = s0; a <= s1 && ok; a += 3) {
                    Building W = sideBuilding(lot, ax, wallG, a);
                    if (W == null) { ok = false; break; }
                    lim = Math.min(lim, colTopAt(c.seed, W, ax, wallG, a) - 2);
                }
                int lo = c.base + 3;
                if (!ok || lim < lo) continue;
                int y = lo + r.nextInt(Math.min(lim - lo + 1, 30));
                for (int a = s0; a <= s1 && ok; a += 3) {
                    if (!wallSolid(c.seed, sideBuilding(lot, ax, wallG, a), ax, wallG, a, y, c.base)) ok = false;
                }
                if (ok && !wallSolid(c.seed, sideBuilding(lot, ax, wallG, s1), ax, wallG, s1, y, c.base)) ok = false;   // 꺾여 들어가는 끝
                if (!ok) continue;
                Fx f = new Fx();
                f.type = 0; f.axis = ax ? 1 : 0; f.r = 0; f.mat = r.nextInt(3); f.y = y;
                f.wall = ax ? (sideA ? 3 : 2) : (sideA ? 1 : 0);
                if (ax) { f.x0 = f.x1 = g; f.z0 = s0; f.z1 = s1; } else { f.z0 = f.z1 = g; f.x0 = s0; f.x1 = s1; }
                out.add(f);
            }
        }
        // 다리: 같은 층 높이로 양쪽 건물을 이음(출입구를 뚫음)
        if (al.gap >= 2 && al.gap <= 12 && len >= 12) {
            int nBr = c.city ? (r.nextDouble() < 0.75 ? 1 + r.nextInt(2) : 0) : (r.nextDouble() < 0.2 ? 1 : 0);
            for (int i = 0; i < nBr; i++) {
                int a = a0 + 3 + r.nextInt(Math.max(1, len - 8));
                Building A = sideBuilding(lot, ax, g0 - 1, a), B = sideBuilding(lot, ax, g1 + 1, a);
                Building A2 = sideBuilding(lot, ax, g0 - 1, a + 2), B2 = sideBuilding(lot, ax, g1 + 1, a + 2);
                if (A == null || B == null || A != A2 || B != B2 || A.fh != B.fh || Math.floorMod(A.base - B.base, A.fh) != 0) continue;
                int fmax = A.floors - 1;
                if (fmax < 1) continue;
                int f = 1 + r.nextInt(fmax);
                int y = A.base + f * A.fh;
                int fB = (y - B.base) / B.fh;
                if (fB < 1 || fB >= B.floors) continue;
                boolean ok = true;
                for (int t = 0; t <= 2; t++) {
                    int pa = a + t;
                    for (int[] e : new int[][]{{g0 - 1, g0 - 2}, {g1 + 1, g1 + 2}}) {
                        Building W = e[0] == g0 - 1 ? A : B;
                        int fw = W == A ? f : fB;
                        int wx = ax ? e[0] : pa, wz = ax ? pa : e[0], ix2 = ax ? e[1] : pa, iz2 = ax ? pa : e[1];
                        if (!W.cov(wx, wz, fw) || !W.cov(ix2, iz2, fw) || W.stairC(ix2, iz2) <= 4) ok = false;
                        if (colTopAt(c.seed, W, ax, e[0], pa) < y + 5) ok = false;
                    }
                }
                if (!ok) continue;
                Fx br = new Fx();
                br.type = 1; br.y = y;
                if (ax) { br.x0 = g0; br.x1 = g1; br.z0 = a; br.z1 = a + 2; } else { br.z0 = g0; br.z1 = g1; br.x0 = a; br.x1 = a + 2; }
                br.axis = ax ? 0 : 1;
                out.add(br);
                int[] dA = ax ? new int[]{g0 - 1, a, g0 - 1, a + 2, y} : new int[]{a, g0 - 1, a + 2, g0 - 1, y};
                int[] dB = ax ? new int[]{g1 + 1, a, g1 + 1, a + 2, y} : new int[]{a, g1 + 1, a + 2, g1 + 1, y};
                A.doors = append(A.doors, dA);
                B.doors = append(B.doors, dB);
            }
        }
        // 벽을 타고 내려오는 배수관(건물 벽 바로 옆 칸, 4칸마다 클램프). 벽이 서 있는 높이까지만
        for (int side = 0; side < 2; side++) {
            int g = side == 0 ? g0 : g1, wallG = side == 0 ? g0 - 1 : g1 + 1;
            for (int a = a0 + 2 + r.nextInt(8); a <= a1 - 2; a += 8 + r.nextInt(12)) {
                if (r.nextDouble() > (c.city ? 0.55 : 0.3)) continue;
                Building W = sideBuilding(lot, ax, wallG, a);
                if (W == null) continue;
                int top = colTopAt(c.seed, W, ax, wallG, a) - 1;
                if (!c.city) top = c.base + 2 + r.nextInt(Math.max(1, top - c.base - 2));   // 1층: 중간에서 끊김
                int ok = c.base;
                for (int y = c.base + 1; y <= top; y++) {
                    if (!wallSolid(c.seed, W, ax, wallG, a, y, c.base)) break;
                    ok = y;
                }
                if (ok <= c.base + 2) continue;
                Fx f = new Fx();
                f.type = 3; f.y = ok;
                f.wall = ax ? (side == 0 ? 3 : 2) : (side == 0 ? 1 : 0);
                if (ax) { f.x0 = f.x1 = g; f.z0 = f.z1 = a; } else { f.z0 = f.z1 = g; f.x0 = f.x1 = a; }
                out.add(f);
            }
        }
        // 골목을 건너 건물과 건물을 잇는 전선(2층)
        if (c.city && al.gap >= 3) {
            int nW = r.nextInt(4);
            for (int i = 0; i < nW; i++) {
                int a = a0 + 2 + r.nextInt(Math.max(1, len - 4));
                Building A = sideBuilding(lot, ax, g0 - 1, a), B = sideBuilding(lot, ax, g1 + 1, a);
                if (A == null || B == null) continue;
                int lim = Math.min(colTopAt(c.seed, A, ax, g0 - 1, a), colTopAt(c.seed, B, ax, g1 + 1, a)) - 2;
                int lo = c.base + 6;
                if (lim < lo) continue;
                int wy = lo + r.nextInt(lim - lo + 1);
                if (!wallSolid(c.seed, A, ax, g0 - 1, a, wy, c.base) || !wallSolid(c.seed, B, ax, g1 + 1, a, wy, c.base)) continue;
                // 양 끝 연결점 자리에 이미 배관/다리가 지나가면 두지 않는다(연결점이 배관에 묻혀 전선 끝이 블록 속이 됨)
                int ex0 = ax ? g0 : a, ez0 = ax ? a : g0, ex1 = ax ? g1 : a, ez1 = ax ? a : g1;
                boolean clash = false;
                for (Fx o : out) {
                    if (o.type == 2 || o.type == 4) continue;
                    if (fxBlock(c.seed, o, c.k, ex0, wy, ez0, c.base - 1) != null || fxBlock(c.seed, o, c.k, ex1, wy, ez1, c.base - 1) != null) clash = true;
                }
                if (clash) continue;
                Fx f = new Fx();
                f.type = 4; f.y = wy; f.axis = ax ? 0 : 1;
                f.r = (int) Math.round(al.gap * (0.6 + 0.6 * r.nextDouble()));   // 처짐(1/10칸)
                if (ax) { f.x0 = g0; f.x1 = g1; f.z0 = f.z1 = a; } else { f.z0 = g0; f.z1 = g1; f.x0 = f.x1 = a; }
                out.add(f);
            }
        }
        // 가로등(넓은 골목 가운데 줄)
        if (al.gap >= 5) {
            int mid = (g0 + g1) / 2;
            int step = c.city ? 26 : 30;
            int off = r.nextInt(step);
            for (int a = a0 + 3 + off; a <= a1 - 3; a += step) {
                Fx f = new Fx();
                f.type = 2;
                if (ax) { f.x0 = f.x1 = mid; f.z0 = f.z1 = a; } else { f.z0 = f.z1 = mid; f.x0 = f.x1 = a; }
                double q = r.nextDouble();
                f.light = c.city ? (q < 0.9 ? L_ON : L_OFF) : (q < 0.25 ? L_STUB : q < 0.85 ? L_OFF : L_NONE);
                f.r = 1 + r.nextInt(3);
                if (f.light != L_NONE) out.add(f);
            }
        }
        alleyPoles(c, lot, al, r, out, ax, a0, a1, g0, g1, len);
        al.fx = out.toArray(new Fx[0]);
    }

    /**
     * 넓은 골목 가운데 줄에 전봇대(시험): 16~21칸 간격, 높이는 양옆 건물보다 낮게, 완목 1~2개.
     * 이웃 전봇대의 같은 완목끼리 골목을 따라 전선으로 잇는다(가끔 끊어져 늘어짐). 배관·다리·전선과 겹치는 자리는 피한다.
     */
    private static void alleyPoles(Ctx c, Lot lot, Alley al, java.util.SplittableRandom r, java.util.List<Fx> out,
                                   boolean ax, int a0, int a1, int g0, int g1, int len) {
        if (al.gap < 4 || len < 16) return;
        int mid = (g0 + g1) / 2;
        java.util.ArrayList<Fx> poles = new java.util.ArrayList<>();
        int step = 10 + r.nextInt(5);
        for (int a = a0 + 3 + r.nextInt(5); a <= a1 - 3; a += step) {
            if (r.nextDouble() < (c.city ? 0.06 : 0.18)) continue;                // 빠진 자리
            boolean near = false;
            for (Fx o : out) if (o.type == 2 && Math.abs((ax ? o.z0 : o.x0) - a) <= 2) near = true;
            if (near) continue;
            int px = ax ? mid : a, pz = ax ? a : mid;
            if (nearGrid(px, pz, PLAZA_CLEAR) || CityLayout.baseLayer(c.p, c.seed, c.k, px, pz) == null
                    || (c.k == 0 && StartComplex.exitZone(c.p, c.seed, px, pz, 3))
                    || Landmarks.siteAt(c.p, c.seed, c.k, px, pz) != null || FacilityLayout.siteAt(c.p, c.seed, c.k, px, pz) != null) continue;   // 광장·판 구멍·출구에는 그리지 않음
            int lim = c.base + 26;
            for (int[] e : new int[][]{{g0 - 1}, {g1 + 1}}) {
                Building W = sideBuilding(lot, ax, e[0], a);
                if (W != null) lim = Math.min(lim, colTopAt(c.seed, W, ax, e[0], a) - 1);
            }
            int top = c.base + 12 + r.nextInt(12);
            boolean stub = c.k == 0 && r.nextDouble() < 0.25;                    // 1층: 부러진 기둥
            if (stub) top = c.base + 2 + r.nextInt(6);
            top = Math.min(top, lim);
            if (top < c.base + (stub ? 2 : 10)) continue;
            boolean clash = false;
            for (Fx o : out) {
                if (o.type == 2) continue;
                for (int y = c.base; y <= top + 1 && !clash; y++) if (fxBlock(c.seed, o, c.k, px, y, pz, c.base - 1) != null) clash = true;
            }
            if (clash) continue;
            Fx f = new Fx();
            f.type = 5; f.x0 = f.x1 = px; f.z0 = f.z1 = pz; f.y = top;
            f.axis = ax ? 0 : 1;                                                  // 골목이 z로 뻗으면 완목은 x 방향
            f.r = stub ? 0 : 1 + (r.nextDouble() < 0.5 ? 1 : 0);
            poles.add(f);
        }
        double broken = c.k == 0 ? 0.3 : 0.08;
        for (int i = 0; i < poles.size(); i++) {
            Fx f = poles.get(i);
            f.to = new int[Math.max(0, f.r)][];
            Fx n = i + 1 < poles.size() ? poles.get(i + 1) : null;
            for (int j = 0; j < f.r; j++) {
                int ya = f.y - 2 * j;
                int fa = ax ? f.z0 : f.x0;
                if (n != null && n.r > 0) {
                    int yb = n.y - 2 * Math.min(j, n.r - 1), na = ax ? n.z0 : n.x0;   // 완목 수가 다르면 다음 전봇대의 가장 낮은 완목으로
                    if (r.nextDouble() >= broken) {
                        if (wireClear(c, out, ax, mid, fa, na, ya, yb)) f.to[j] = new int[]{n.x0, yb, n.z0};
                        continue;
                    }
                } else if (r.nextDouble() >= 0.15) {
                    continue;                                                     // 줄 끝: 가끔만 끊긴 선이 늘어짐
                }
                // 끊어진 전선: 다음 전봇대 쪽(없으면 아무 쪽)으로 조금 뻗다 늘어짐. 끝이 다른 설치물에 묻히면 줄이거나 생략
                int dirA = n != null ? 1 : (r.nextBoolean() ? 1 : -1);
                int len0 = 3 + r.nextInt(5), drop0 = 4 + r.nextInt(8);
                for (int l = len0; l >= 2; l--) {
                    int ea = fa + dirA * l, ey = ya - Math.max(2, drop0 * l / len0);
                    if (ea < a0 || ea > a1 || ey <= c.base + 1) continue;
                    int ex = ax ? mid : ea, ez = ax ? ea : mid;
                    boolean hit = false;
                    for (Fx o : out) if (o.type != 5 && fxHit(c, o, ex, ey, ez)) hit = true;
                    if (hit || !wireClear(c, out, ax, mid, fa, ea, ya, ey)) continue;
                    f.to[j] = new int[]{ex, ey, ez};
                    break;
                }
            }
        }
        out.addAll(poles);
    }

    /**
     * 골목 전봇대끼리 망으로: 골목 양끝 전봇대의 맨 아래 완목을 가까운(6~24칸) 다른 방향 골목의 전봇대와 잇는다.
     * 가는 길에 건물·배관·다리가 걸리면 잇지 않는다.
     */
    private static void linkAlleys(Ctx c, Lot lot) {
        java.util.HashSet<Long> done = new java.util.HashSet<>();
        for (Alley A : c.alleys) {
            Fx first = null, last = null;
            for (Fx f : A.fx) {
                if (f.type != 5 || f.r <= 0) continue;
                int a = A.axis == 0 ? f.z0 : f.x0;
                if (first == null || a < (A.axis == 0 ? first.z0 : first.x0)) first = f;
                if (last == null || a > (A.axis == 0 ? last.z0 : last.x0)) last = f;
            }
            for (Fx f : new Fx[]{first, last}) {
                if (f == null || f.to == null || nearGrid(f.x0, f.z0, PLAZA_CLEAR)) continue;
                Fx best = null;
                int bestD = 25;
                for (Alley B : c.alleys) {
                    if (B == A || B.axis == A.axis) continue;
                    for (Fx g : B.fx) {
                        if (g.type != 5 || g.r <= 0 || nearGrid(g.x0, g.z0, PLAZA_CLEAR) || lot.find(g.x0, g.z0) != B) continue;
                        int d = Math.max(Math.abs(g.x0 - f.x0), Math.abs(g.z0 - f.z0));
                        if (d < 6 || d >= bestD) continue;
                        long key = Math.min(f.hashCode(), g.hashCode()) * 1_000_003L + Math.max(f.hashCode(), g.hashCode());
                        if (done.contains(key)) continue;
                        if (!linkClear(c, lot, A, B, f, g)) continue;
                        best = g;
                        bestD = d;
                    }
                }
                if (best == null) continue;
                done.add(Math.min(f.hashCode(), best.hashCode()) * 1_000_003L + Math.max(f.hashCode(), best.hashCode()));
                int j = f.r - 1;
                int[] t = {best.x0, best.y - 2 * (best.r - 1), best.z0};
                int[] old = f.to[j];
                if (old == null) f.to[j] = t;
                else {
                    int[] n = java.util.Arrays.copyOf(old, old.length + 3);
                    System.arraycopy(t, 0, n, old.length, 3);
                    f.to[j] = n;
                }
            }
        }
    }

    private static boolean linkClear(Ctx c, Lot lot, Alley A, Alley B, Fx f, Fx g) {
        int ya = f.y - 2 * (f.r - 1), yb = g.y - 2 * (g.r - 1);
        int steps = Math.max(Math.abs(g.x0 - f.x0), Math.abs(g.z0 - f.z0));
        for (int s = 1; s < steps; s++) {
            double t = s / (double) steps;
            int px = (int) Math.round(f.x0 + (g.x0 - f.x0) * t), pz = (int) Math.round(f.z0 + (g.z0 - f.z0) * t);
            int py = (int) Math.round(ya + (yb - ya) * t - 0.06 * steps * 4 * t * (1 - t));
            Landmarks.Piece pc = lot.find(px, pz);
            for (int y = py - 2; y <= py + 1; y++) {
                if (pc instanceof Building b && b.block(c.seed, px, y, pz, b.base - 1) != null) return false;
                for (Alley al : new Alley[]{A, B})
                    for (Fx o : al.fx) if (o.type != 5 && o.type != 2 && fxBlock(c.seed, o, c.k, px, y, pz, c.base - 1) != null) return false;
            }
        }
        return true;
    }

    /** 설치물이 이 칸을 차지하는지. 가로등은 골목 바닥 높이를 모르므로 기둥 칸 전체(머리 높이 + 여유까지)로 본다. */
    private static boolean fxHit(Ctx c, Fx o, int x, int y, int z) {
        if (o.type == 2) return x == o.x0 && z == o.z0 && y <= c.base + POLE_H + 3;
        return fxBlock(c.seed, o, c.k, x, y, z, c.base - 1) != null;
    }

    /** 골목 가운데 줄을 따라 along a→b, 높이 ya→yb로 늘어진 전선이 배관·다리·전선에 걸리지 않는지. */
    private static boolean wireClear(Ctx c, java.util.List<Fx> out, boolean ax, int mid, int a, int b, int ya, int yb) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        double sag = 0.04 * (hi - lo) * 1.4 + 0.3;
        for (int t = lo + 1; t < hi; t++) {
            double s = (t - a) / (double) (b - a);
            double wy = ya + (yb - ya) * s - sag * 4 * s * (1 - s);
            int x = ax ? mid : t, z = ax ? t : mid;
            for (Fx o : out) {
                if (o.type == 5) continue;
                for (int y = (int) Math.floor(wy) - 1; y <= (int) Math.ceil(wy) + 1; y++) {
                    if (fxHit(c, o, x, y, z)) return false;
                }
            }
        }
        return true;
    }

    private static int[][] append(int[][] a, int[] e) {
        int[][] n = java.util.Arrays.copyOf(a, a.length + 1);
        n[a.length] = e;
        return n;
    }

    /** 건물의 이 칸(벽 자리)에 실제로 블록이 서 있는지. */
    private static boolean wallSolid(long seed, Building W, boolean ax, int g, int a, int y, int base) {
        if (W == null) return false;
        int x = ax ? g : a, z = ax ? a : g;
        return W.block(seed, x, y, z, base - 1) != null;
    }

    private static Building sideBuilding(Lot lot, boolean ax, int g, int a) {
        Landmarks.Piece pc = ax ? lot.find(g, a) : lot.find(a, g);
        return pc instanceof Building ? (Building) pc : null;
    }

    private static int colTopAt(long seed, Building b, boolean ax, int g, int a) {
        int x = ax ? g : a, z = ax ? a : g;
        if (!b.cov(x, z, 0)) return b.base;
        return colTop(seed, b, x, z);
    }

    private static final BlockState PIPE_A = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState PIPE_B = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState PIPE_C = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState PIPE_RUST = Blocks.RAW_IRON_BLOCK.defaultBlockState();
    private static final BlockState FLANGE = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState BRIDGE = Blocks.SMOOTH_STONE.defaultBlockState();

    static BlockState fxBlock(long seed, Fx f, int k, int x, int y, int z, int deckTop) {
        switch (f.type) {
            case 0: {
                int along = f.axis == 0 ? x : z;
                int lo = f.axis == 0 ? f.x0 : f.z0, hi = f.axis == 0 ? f.x1 : f.z1;
                if (along < lo || along > hi) return null;
                int dl = f.axis == 0 ? z - f.z0 : x - f.x0, dy = y - f.y;
                int d2 = dl * dl + dy * dy;
                boolean flange = f.r >= 1 && Math.floorMod(along, 7) == 3;
                double rr = f.r * f.r + 0.8 * f.r, rf = (f.r + 1) * (f.r + 1) + 0.8 * (f.r + 1);
                if (d2 <= rr) {
                    if (f.r == 0) {                                                       // 가는 배관은 전용 배관 블록
                        if (f.wall >= 0 && (along == lo || along == hi)) {                // 끝: 벽으로 꺾여 들어감
                            int s1 = along == lo ? 1 : -1;
                            return Fixtures.elbowH(f.wall, f.axis == 0 ? s1 : 0, f.axis == 0 ? 0 : s1);
                        }
                        if (f.wall >= 0 && Math.floorMod(along, 5) == 2) return Fixtures.clampH(f.wall);
                        return Fixtures.pipeL(f.axis == 0 ? 0 : 2);
                    }
                    if (k == 0 && CityLayout.hash01(seed, x * 7 + y, z, 7310) < 0.15) return PIPE_RUST;
                    return f.mat == 0 ? PIPE_A : f.mat == 1 ? PIPE_B : PIPE_C;
                }
                if (flange && d2 <= rf) return FLANGE;
                return null;
            }
            case 1: {
                if (!f.covers(x, z)) return null;
                if (y == f.y) {
                    if (k == 0 && CityLayout.noise(seed, x, z, 3.0, 7311) > 0.75) return null;   // 1층: 깨진 다리
                    return BRIDGE;
                }
                if (y == f.y + 1) {
                    boolean edge = f.axis == 0 ? (z == f.z0 || z == f.z1) : (x == f.x0 || x == f.x1);
                    return edge ? LAMP_CAP : null;
                }
                return null;
            }
            case 3: {
                if (x != f.x0 || z != f.z0 || y <= deckTop || y > f.y) return null;
                if (f.wall >= 0 && y == f.y) return Fixtures.elbowV(f.wall);                   // 맨 위: 벽으로 꺾여 들어감
                if (f.wall >= 0 && Math.floorMod(y, 4) == 1 && y > deckTop + 1) return Fixtures.clampV(f.wall);
                return Fixtures.pipeM(1);
            }
            case 4: {
                // 전선은 양 끝 벽의 연결점끼리 이어서 그린다(연결점 블록만 놓음)
                if (!f.covers(x, z) || y != f.y) return null;
                int g = f.axis == 0 ? x - f.x0 : z - f.z0, n = f.axis == 0 ? f.x1 - f.x0 : f.z1 - f.z0;
                if (g == 0) return Fixtures.anchor(f.axis == 0 ? 3 : 1);
                if (g == n) return Fixtures.anchor(f.axis == 0 ? 2 : 0);
                return null;
            }
            case 5: {
                if (x != f.x0 || z != f.z0 || y <= deckTop || y > f.y) return null;
                int d = f.y - y;
                if (d < 2 * f.r && (d & 1) == 0) return Fixtures.crossarm(f.axis);
                return Fixtures.pole();
            }
            default: {
                if (x != f.x0 || z != f.z0 || y <= deckTop) return null;
                int rel = y - deckTop;
                if (f.light == L_STUB) return rel <= f.r ? POLE : null;
                if (rel <= POLE_H) return POLE;
                if (rel == POLE_H + 1) return Fixtures.streetLamp(f.light == L_ON);
                return null;
            }
        }
    }

    /** (x, z)를 덮는 건물/석상/골목 조각. */
    static Landmarks.Piece pieceAt(CityLayout.Params p, long seed, int k, int x, int z) {
        if ((k != 0 && !Landmarks.cityLayer(p, k) && !FacilityLayout.facilityLayer(p, k)) || isFinalLayer(p, k)) return null;
        int[] u = warp(p, seed, k, x, z);
        int ix = cellX(seed, k, u[0]), jz = cellZ(seed, k, u[1]);
        Landmarks.Piece pc = lot(p, seed, k, ix, jz).find(x, z);
        if (pc != null) return pc;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                pc = lot(p, seed, k, ix + a, jz + b).find(x, z);
                if (pc != null) return pc;
            }
        }
        return null;
    }

    /** (x, z)를 덮는 건물(없으면 null). */
    static Building buildingAt(CityLayout.Params p, long seed, int k, int x, int z) {
        Landmarks.Piece pc = pieceAt(p, seed, k, x, z);
        return pc instanceof Building ? (Building) pc : null;
    }

    // ---------------- 공통 ----------------
    /** 탑 광장에서 비켜 나도록 사각형을 잘라 냄. 못 쓰면 null. */
    private static int[] trimForPlazas(int sx0, int sz0, int sx1, int sz1, int minSize) {
        int[] gx = {CityLayout.towerCoord(sx0), CityLayout.towerCoord(sx1)};
        int[] gz = {CityLayout.towerCoord(sz0), CityLayout.towerCoord(sz1)};
        for (int a : gx) for (int b : gz) {
            if (rectDist(sx0, sz0, sx1, sz1, a, b) >= PLAZA_CLEAR) continue;
            int c = PLAZA_CLEAR + 1;
            int[][] opt = {{a + c, sz0, sx1, sz1}, {sx0, sz0, a - c, sz1}, {sx0, b + c, sx1, sz1}, {sx0, sz0, sx1, b - c}};
            long bestArea = -1;
            int[] best = null;
            for (int[] o : opt) {
                int ox0 = Math.max(sx0, o[0]), oz0 = Math.max(sz0, o[1]), ox1 = Math.min(sx1, o[2]), oz1 = Math.min(sz1, o[3]);
                if (ox1 - ox0 < minSize || oz1 - oz0 < minSize) continue;
                long ar = (long) (ox1 - ox0) * (oz1 - oz0);
                if (ar > bestArea) { bestArea = ar; best = new int[]{ox0, oz0, ox1, oz1}; }
            }
            if (best == null) return null;
            sx0 = best[0]; sz0 = best[1]; sx1 = best[2]; sz1 = best[3];
        }
        return new int[]{sx0, sz0, sx1, sz1};
    }

    private static int ceilingFor(CityLayout.Params p, long seed, int k, int x0, int z0, int x1, int z1) {
        if (k + 1 >= p.layers()) return CityLayout.MIN_Y + CityLayout.HEIGHT - 8;
        for (int a : new int[]{x0, (x0 + x1) / 2, x1}) for (int b : new int[]{z0, (z0 + z1) / 2, z1}) {
            if (CityLayout.insideRim(p, seed, k + 1, a, b)) return CityLayout.layerBottom(k + 1) - CEILING_MARGIN;
        }
        return CityLayout.MIN_Y + CityLayout.HEIGHT - 8;
    }

    // ---------------- 2층 주거 건물 ----------------
    private static final BlockState RAIL = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();

    /** 계단 디딤판: 계단실 안 (x, z)의 y에 놓일 블록(없으면 null). */
    private static BlockState stairTread(Building b, int x, int y, int z, int c) {
        double s = Math.atan2(z - b.stairZ, -(x - b.stairX)) / (2 * Math.PI);
        if (s < 0) s += 1;
        for (int n = 0; n < b.stairF; n++) {
            double S = b.base + 1 + (n + s) * b.fh;
            double q = Math.floor(S * 2) / 2;
            int full = (int) Math.floor(q);
            if (q - full < 0.25) { if (y == full - 1) return A_FRAME; }
            else if (y == full) return STEP_SLAB;
        }
        return null;
    }

    /** 2층 주거 건물: 외벽이 거의 온전하고, 창이 규칙적이고, 불 켜진 창과 들어간 발코니가 있다. 계단실로 옥상까지 오를 수 있다. */
    static BlockState apartmentBlock(long seed, Building b, int x, int y, int z, int deckTop) {
        if (y <= deckTop) return null;
        if (y < b.base) return b.cov(x, z, 0) ? B_FOUND : null;
        int rel = y - b.base, f = rel / b.fh, ry = rel % b.fh;
        int sc = b.stairC(x, z);
        if (sc <= 3 && f < b.stairF + (ry == 0 ? 1 : 0) && b.cov(x, z, Math.min(f, b.stairF - 1))) {
            if (sc <= 1) return f < b.stairF ? A_FRAME : null;          // 가운데 기둥
            if (f == 0 && ry == 0) return B_SLAB;
            return stairTread(b, x, y, z, sc);
        }
        int tf = b.topF(x, z);
        if (tf == 0) return null;
        // 지붕은 대체로 온전하고, 군데군데만 몇 층이 무너져 내림(계단실 둘레는 온전)
        int top = colTop(seed, b, x, z);
        boolean cf = b.cov(x, z, f), cb = f > 0 && b.cov(x, z, f - 1);
        if (!cf && cb && ry == 1 && b.missing(x, z, f - 1) != 0 && y <= top + 1) return A_FRAME;   // 옥상 난간
        if (y > top) return y <= top + 5 && top == b.base + tf * b.fh ? roofGear(seed, b, x, y, z, tf, top) : null;
        if (ry == 0) {
            if (!cf && !cb) return null;
            if (f > 0 && sc > 5 && CityLayout.noise(seed, x + f * 131, z, 9.0, 970) > 0.92 - 0.3 * b.dmg) return null;
            return B_SLAB;
        }
        if (!cf) return null;
        if (b.door(x, y, z)) return null;
        int miss = b.missing(x, z, f);
        int dir = -1;
        boolean loggiaInner = false;
        if (miss != 0) {
            dir = (miss & 1) != 0 ? 0 : (miss & 2) != 0 ? 1 : (miss & 4) != 0 ? 2 : 3;
        } else if (f >= 1 && b.balconySides != 0) {
            // 들어간 발코니의 안쪽 벽: 바로 바깥 칸이 발코니 쪽 외벽이면 여기가 실제 벽
            int[][] dd = SIDE_D;
            for (int s = 0; s < 4 && dir < 0; s++) {
                if ((b.balconySides & (1 << s)) == 0) continue;
                int nx = x + dd[s][0], nz = z + dd[s][1];
                if (b.cov(nx, nz, f) && !b.cov(nx + dd[s][0], nz + dd[s][1], f) && b.missing(nx, nz, f) == (1 << s)) {
                    int along = s <= 1 ? z : x;
                    if (Math.floorMod(along, 8) != 0) { dir = s; loggiaInner = true; }
                }
            }
            if (dir < 0) return ry == b.fh - 1 && sc > 5 && litBehind(seed, b, x, z, f) ? Fixtures.ceilingLight(true) : null;
        } else {
            // 내부는 비어 있음(1층 바닥에 가끔 전리품 통, 계단실 둘레 제외). 불 켜진 창 바로 안쪽 천장에 형광등
            if (ry == b.fh - 1 && sc > 5 && litBehind(seed, b, x, z, f)) return Fixtures.ceilingLight(true);
            return f == 0 && ry == 1 && sc > 5 && lootSpot(seed, x, z, 0.0015) ? Fixtures.barrel() : null;
        }
        boolean corner = Integer.bitCount(miss) >= 2 && (miss & 3) != 0 && (miss & 12) != 0;
        if (corner) return A_FRAME;
        int along = dir <= 1 ? z : x;
        // 들어간 발코니(바깥 벽 칸): 난간만 있고 위는 트임
        if (!loggiaInner && f >= 1 && (b.balconySides & (1 << dir)) != 0 && Integer.bitCount(miss) == 1) {
            if (Math.floorMod(along, 8) == 0) return A_FRAME;
            return ry == 1 ? RAIL : null;
        }
        if (b.win == 1) {                                                   // 작은 창 줄(원작 3화의 0층 고층 건물)
            if (Math.floorMod(along, 6) == 0) return A_FRAME;
            boolean ent = f == 0 && Math.floorMod(along, 24) >= 9 && Math.floorMod(along, 24) <= 13
                    && CityLayout.hash01(seed, b.id + dir, Math.floorDiv(along, 24), 973) < 0.7;
            if (ent && ry <= 3) return null;
            if (ry >= 2 && ry <= 3 && Math.floorMod(along, 3) != 0) {
                if (Math.floorMod(along, 3) == 2 && ry == 3) return A_WALL;
                double r = CityLayout.hash01(seed, x * 3 + f, z, 971);
                return r < 0.15 + 0.45 * b.dmg ? null : WINDOW;
            }
            return A_WALL;
        }
        if (Math.floorMod(along, 4) == 0) return A_FRAME;                 // 창틀 기둥
        boolean entrance = f == 0 && Math.floorMod(along, 24) >= 9 && Math.floorMod(along, 24) <= 13
                && CityLayout.hash01(seed, b.id + dir, Math.floorDiv(along, 24), 973) < 0.7;
        if (entrance && ry <= 3) return null;                             // 1층 출입구
        if (f == 0 && ry == 4 && Math.floorMod(along, 12) == 2) return b.dark ? A_FRAME : Fixtures.wallLight(true);   // 벽등
        if (ry >= 2 && ry <= 3) {
            if (litBay(seed, b, dir, f, along)) return WINDOW;                   // 불 켜진 방의 창은 온전함
            double r = CityLayout.hash01(seed, x * 3 + f, z, 971);
            if (r < 0.12 + 0.4 * b.dmg) return null;                      // 깨진 창
            return WINDOW;
        }
        return A_WALL;
    }

    /** 불 켜진 방: 벽 방향 dir, 층 f, 창 칸(창틀 기둥 사이 3칸) 하나 단위로 약 10%. */
    static boolean litBay(long seed, Building b, int dir, int f, int along) {
        if (b.dark) return false;
        return CityLayout.hash01(seed, b.id + dir * 7919 + f * 131, Math.floorDiv(along, 4), 974) < 0.10;
    }

    private static final int[][] SIDE_D = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final int[][] GEAR_Q = {{0, 0}, {-2, -2}, {2, 2}, {-2, 2}, {2, -2}};

    /** 이 내부 칸 바로 옆이 불 켜진 창 칸의 가운데 벽이면 true(천장 형광등 자리). */
    private static boolean litBehind(long seed, Building b, int x, int z, int f) {
        int[][] dd = SIDE_D;
        for (int s = 0; s < 4; s++) {
            int nx = x + dd[s][0], nz = z + dd[s][1];
            if (!b.cov(nx, nz, f) || b.missing(nx, nz, f) != (1 << s)) continue;
            if (f >= 1 && (b.balconySides & (1 << s)) != 0) continue;          // 발코니 쪽은 창이 아님
            int along = s <= 1 ? nz : nx;
            if (Math.floorMod(along, 4) == 2 && litBay(seed, b, s, f, along)) return true;
        }
        return false;
    }

    private static final BlockState GEAR_TANK = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState GEAR_METAL = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState GEAR_DARK = Blocks.GRAY_CONCRETE.defaultBlockState();

    /**
     * 옥상 설비(원작 3화 조감 장면의 지붕 위 물탱크·실외기·안테나·계단 출구): 7칸 격자 칸마다 하나 또는 없음.
     * 칸의 설비 자리가 모두 같은 높이의 온전한 지붕 위일 때만.
     */
    private static BlockState roofGear(long seed, Building b, int x, int y, int z, int tf, int top) {
        int gx = Math.floorDiv(x, 7), gz = Math.floorDiv(z, 7);
        double h = CityLayout.hash01(seed, gx + b.id, gz, 976);
        if (h >= 0.5) return null;
        int cx = gx * 7 + 3, cz = gz * 7 + 3, dy = y - top;
        if (b.stairC(cx, cz) <= 8) return null;                          // 계단실 출구 둘레는 비움
        for (int[] q : GEAR_Q) {
            int qx = cx + q[0], qz = cz + q[1];
            if (b.topF(qx, qz) != tf || b.missing(qx, qz, tf - 1) != 0 || colTop(seed, b, qx, qz) != top) return null;
        }
        int ax = Math.abs(x - cx), az = Math.abs(z - cz);
        if (h < 0.16) {                                                   // 물탱크: 받침 다리 위 둥근 통
            if (dy == 1) return ax == 1 && az == 1 ? GEAR_METAL : null;
            double rr = Math.hypot(x - cx, z - cz);
            return dy <= 4 && rr <= 1.6 ? (dy == 4 ? GEAR_DARK : GEAR_TANK) : null;
        }
        if (h < 0.32) {                                                   // 실외기 줄
            boolean ax2 = (gx + gz & 1) == 0;
            int u = ax2 ? x - cx : z - cz, v = ax2 ? z - cz : x - cx;
            return dy == 1 && Math.abs(u) <= 2 && v == 0 ? (Math.floorMod(u, 2) == 0 ? GEAR_METAL : GEAR_DARK) : null;
        }
        if (h < 0.42) return x == cx && z == cz && dy <= 5 ? Blocks.IRON_BARS.defaultBlockState() : null;   // 안테나
        if (ax <= 1 && az <= 1 && dy <= 3) return dy == 3 ? GEAR_DARK : (x == cx + 1 && z == cz && dy <= 2 ? null : A_WALL);   // 계단 출구
        return null;
    }

    // ---------------- 급유탑(v0.73) ----------------
    static final double FUEL_CHANCE = 0.02;
    private static final BlockState FT_WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState FT_BAND = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState FT_TANK = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState FT_PIPE = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState FT_DECK = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState FT_STEP = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
    private static final BlockState FT_RAIL = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState FT_DRUM = Blocks.IRON_BLOCK.defaultBlockState();
    static final double FT_TURNS = 1.5;
    static final int FT_DRUM_H = 22;

    /**
     * 급유탑(원작 3화: 카나자와가 알려 준 급유소, 사용자가 준 그림 앞쪽의 작은 탑): 광장 가운데 서 있는 공업용 원통 탑.
     * 띠를 두른 아래 원통(반지름 7.5, 높이 22, 둥근 작은 창, 출입문) → 둘레 발판과 난간 → 가운데 심 둘레의 탱크 셋 → 둥근 창이 있는 위 원통과 둥근 지붕,
     * 통풍관·안테나. 바깥은 아래 원통을 1바퀴 반 감아 발판까지 오르는 계단, 세로 배관 둘, 옆으로 나왔다 꺾여 땅에 박힌 굵은 배관, 둘레 연료통 더미(연료 전리품).
     * 모양은 그림을 보고 지어냄(정확한 구조는 자료 없음).
     */
    static final class FuelTower extends Landmarks.Piece {
        int cx, cz, base, id;
        double a0;

        @Override
        int floorAt(int x, int z) { return contains(x, z) ? base : Integer.MIN_VALUE; }

        @Override
        public int maxY() { return base + 52; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (y <= deckTop) return null;
            if (y < base) return FT_WALL;                                     // 광장 기초
            int h = y - base;
            double dx = x - cx, dz = z - cz, r = Math.sqrt(dx * dx + dz * dz);
            double phi = Math.atan2(dz, dx) - a0;
            phi -= Math.floor(phi / (2 * Math.PI)) * 2 * Math.PI;
            // 둘레 연료통 더미(광장 가장자리 쪽 세 무더기)
            for (int g = 0; g < 3; g++) {
                double ga = a0 + 0.9 + g * 2.0, gr = 12.5;
                int gx = cx + (int) Math.round(gr * Math.cos(ga)), gz = cz + (int) Math.round(gr * Math.sin(ga));
                int ax = x - gx, az = z - gz;
                if (Math.abs(ax) <= 1 && Math.abs(az) <= 1) {
                    long hh = CityLayout.hash(seed, x, z, 7801 + id);
                    int stack = (int) ((hh >>> 40) % 3);
                    if (h <= stack - 1 || (h == 0 && stack == 0 && ((hh >>> 20) & 3) != 0)) return ((hh >>> 10) & 3) == 0 ? FT_DRUM : Fixtures.fuelBarrel();
                    return h == 0 && stack == 0 ? null : (h < 3 ? null : null);
                }
            }
            // 굵은 꺾인 배관: 아래 원통에서 옆으로 나와(높이 7~9) 바깥 11~13에서 땅으로
            double ca = Math.cos(a0 + 0.35), sa = Math.sin(a0 + 0.35);
            double along = dx * ca + dz * sa, lat = -dx * sa + dz * ca;
            if (Math.abs(lat) <= 1.3) {
                if (along >= 7 && along <= 13 && h >= 7 && h <= 9) return (int) Math.floor(along) == 10 ? FT_BAND : FT_PIPE;
                if (along >= 11 && along <= 13 && h <= 9) return h == 0 ? FT_BAND : FT_PIPE;
            }
            // 세로 배관 둘(아래 원통 바깥, 위 끝에서 꺾여 원통으로)
            for (double pa : new double[]{3.5, 4.1}) {
                int px = cx + (int) Math.round(8.6 * Math.cos(a0 + pa)), pz = cz + (int) Math.round(8.6 * Math.sin(a0 + pa));
                if (x == px && z == pz && h <= FT_DRUM_H - 1) return h % 7 == 0 ? FT_BAND : FT_PIPE;
            }
            // 나선 계단(아래 원통 바깥 7.5 ~ 9.5, 1바퀴 반에 발판까지)
            if (r > 7.5 && r <= 10.3 && h >= 0 && h <= FT_DRUM_H + 2) {
                BlockState s = stairBlock(r, phi, h);
                if (s != null) return s;
            }
            // 둘레 발판과 난간(높이 22)
            if (h == FT_DRUM_H && r > 7.5 && r <= 9.8 && !stairHole(phi)) return FT_DECK;
            if (h == FT_DRUM_H + 1 && r > 9.0 && r <= 9.8 && !stairHole(phi)) return FT_RAIL;
            // 아래 원통
            if (h < FT_DRUM_H && r <= 7.5) {
                if (r <= 6.5) return h == 0 ? FT_DECK : null;                   // 속은 비어 있음
                if (h <= 2 && Math.abs(angDiff(phi, 0.0)) * 7.5 <= 1.0) return null;   // 출입문
                if (h == 10 && Math.floorMod((int) Math.round(phi / (Math.PI / 3)), 6) == (int) Math.round(phi / (Math.PI / 3)) % 6
                        && Math.abs(phi - Math.round(phi / (Math.PI / 3)) * (Math.PI / 3)) * 7.5 <= 0.6) return Blocks.GLASS.defaultBlockState();   // 둥근 작은 창
                return h % 6 == 5 ? FT_BAND : FT_WALL;
            }
            if (h == FT_DRUM_H && r <= 7.5) return FT_BAND;                    // 아래 원통 지붕
            // 가운데 심과 탱크 셋
            if (h > FT_DRUM_H && h <= 38 && r <= 2.5) return FT_WALL;
            for (int t = 0; t < 3; t++) {
                double ta = a0 + 0.5 + t * 2 * Math.PI / 3;
                double tx = cx + 3.6 * Math.cos(ta), tz = cz + 3.6 * Math.sin(ta);
                double tr = Math.hypot(x - tx, z - tz);
                if (h > FT_DRUM_H && h <= 32 && tr <= 2.9) return h == 27 ? FT_BAND : FT_TANK;
                if (h == 33 && tr <= 1.8) return FT_TANK;
            }
            // 위 원통과 지붕, 둥근 창, 통풍관, 안테나
            if (h >= 34 && h <= 42 && r <= 4.5) {
                if (h == 38 && r > 3.5 && Math.abs(angDiff(phi, Math.PI)) * 4.5 <= 0.8) return Blocks.GLASS.defaultBlockState();
                return h == 42 || h == 34 ? FT_BAND : FT_WALL;
            }
            if (h == 43 && r <= 3.2) return FT_WALL;
            if (h == 44 && r <= 1.6) return FT_BAND;
            int vx = cx + (int) Math.round(2 * Math.cos(a0)), vz = cz + (int) Math.round(2 * Math.sin(a0));
            if (x == vx && z == vz && h >= 43 && h <= 46) return FT_PIPE;     // 통풍관
            if (x == cx && z == cz && h >= 45 && h <= 50) return FT_RAIL;     // 안테나
            return null;
        }

        /** 계단 디딤판: 서는 높이 S = 1 + 22 * (u / 1.5), u = 바퀴(0 ~ 1.5), 끝이 발판 윗면. */
        private BlockState stairBlock(double r, double phi, int h) {
            for (int m = 0; m <= 1; m++) {
                double u = phi / (2 * Math.PI) + m;
                if (u > FT_TURNS) continue;
                double S = 1 + FT_DRUM_H * u / FT_TURNS;
                double s2 = Math.floor(S * 2) / 2;
                int sb = (int) Math.floor(s2), stand = s2 - sb >= 0.5 ? sb + 1 : sb;
                if (r > 9.5) { if (h == stand && Math.floorMod((int) Math.floor(phi * 9.8), 2) == 0) return FT_RAIL; continue; }
                if (h == sb && s2 - sb >= 0.5) return FT_STEP;
                if (h == sb - 1) return FT_DECK;
                if (h >= stand && h <= stand + 2) return Blocks.AIR.defaultBlockState();
            }
            return null;
        }

        /** 계단이 발판으로 올라오는 자리(발판에 구멍). */
        private boolean stairHole(double phi) {
            double u = phi / (2 * Math.PI) + 1;
            if (u > FT_TURNS) return false;
            double S = 1 + FT_DRUM_H * u / FT_TURNS;
            return S >= FT_DRUM_H - 4;
        }

        private static double angDiff(double a, double b) {
            double d = Math.abs(a - b) % (2 * Math.PI);
            return d > Math.PI ? 2 * Math.PI - d : d;
        }
    }

    // ---------------- 1층 구역: 외기둥 위 아파트, 쇠기둥 숲(v0.74) ----------------
    static final int Z_NORMAL = 0, Z_STILT = 1, Z_FOREST = 2;

    /** 1층 특별 구역(아주 낮은 주파수 잡음): 약 9%는 외기둥 위 아파트 구역, 약 9%는 쇠기둥 숲. */
    static int cityZone(long seed, int x, int z) {
        double n = CityLayout.noise(seed, x, z, 700.0, 830) * 0.8 + CityLayout.noise(seed, x, z, 180.0, 831) * 0.2;
        if (n > 0.74) return Z_STILT;
        if (n < 0.24) return Z_FOREST;
        return Z_NORMAL;
    }

    private static final BlockState ST_POLE = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState PF_POLE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState PF_BAND = Blocks.POLISHED_BLACKSTONE.defaultBlockState();

    /**
     * 외기둥 위 아파트(원작 5화 '住居': 가는 쇠기둥 하나 위에 높이가 제각각인 아파트 덩어리가 올라앉은 구역, 설정자료의 高床式住居).
     * 부지를 14칸 칸으로 나눠 칸마다 75%로 집 하나: 가는 기둥(작은 집 1칸, 큰 집 +자 5칸)이 판에서 집 바닥(18~60칸 위)까지, 기둥 머리에 받침,
     * 집은 7~11칸 상자 3~6층(층 4칸), 작은 창 줄과 깨진 창, 옥상 난간, 몇 채는 한 귀퉁이가 무너짐. 모양은 장면을 보고 지어냄.
     */
    static final class StiltHouses extends Landmarks.Piece {
        int base, top;
        int[][] h;   // {px, pz, hx0, hz0, hx1, hz1, hb, floors, big, broken, id}

        static StiltHouses make(java.util.SplittableRandom r, int x0, int z0, int x1, int z1, int base, int ceil) {
            java.util.ArrayList<int[]> list = new java.util.ArrayList<>();
            int top = base;
            for (int gx = x0 + 1; gx + 12 <= x1; gx += 14) for (int gz = z0 + 1; gz + 12 <= z1; gz += 14) {
                if (r.nextDouble() >= 0.75) continue;
                int sw = 7 + r.nextInt(5), sd = 7 + r.nextInt(5);
                int hx0 = gx + r.nextInt(Math.max(1, 13 - sw)), hz0 = gz + r.nextInt(Math.max(1, 13 - sd));
                int floors = 3 + r.nextInt(4), hb = base + 18 + r.nextInt(43);
                if (hb + floors * 4 + 2 > ceil) hb = ceil - floors * 4 - 2;
                if (hb < base + 10) continue;
                int big = sw >= 9 && sd >= 9 ? 1 : 0;
                list.add(new int[]{hx0 + sw / 2, hz0 + sd / 2, hx0, hz0, hx0 + sw - 1, hz0 + sd - 1, hb, floors, big, r.nextDouble() < 0.25 ? 1 + r.nextInt(4) : 0, r.nextInt(1 << 20)});
                top = Math.max(top, hb + floors * 4 + 2);
            }
            if (list.isEmpty()) return null;
            StiltHouses s = new StiltHouses();
            s.x0 = x0; s.z0 = z0; s.x1 = x1; s.z1 = z1; s.base = base; s.top = top;
            s.h = list.toArray(new int[0][]);
            return s;
        }

        @Override
        public int maxY() { return top; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (y <= deckTop) return null;
            for (int[] q : h) {
                int dx = x - q[0], dz = z - q[1], hb = q[6], ht = hb + q[7] * 4;
                boolean pole = q[8] == 1 ? Math.abs(dx) + Math.abs(dz) <= 1 : dx == 0 && dz == 0;
                if (pole && y < hb - 2) return ST_POLE;
                if (y >= hb - 2 && y < hb && Math.abs(dx) + Math.abs(dz) <= (y - (hb - 3)) + (q[8] == 1 ? 1 : 0)) return A_FRAME;   // 기둥 머리 받침
                if (x < q[2] || x > q[4] || z < q[3] || z > q[5] || y < hb || y > ht + 1) continue;
                if (q[9] != 0) {                                              // 무너진 귀퉁이
                    int cx = (q[9] & 1) != 0 ? q[2] : q[4], cz = (q[9] & 2) != 0 ? q[3] : q[5];
                    if (Math.abs(x - cx) + Math.abs(z - cz) + (ht - y) / 2 < 6) return null;
                }
                boolean ex = x == q[2] || x == q[4], ez = z == q[3] || z == q[5];
                int rel = y - hb;
                if (y == ht + 1) return ex || ez ? A_FRAME : null;          // 옥상 난간
                if (rel % 4 == 0) return B_SLAB;
                if (!ex && !ez) return null;
                if (ex && ez) return A_FRAME;
                int along = ex ? z : x;
                if ((rel % 4 == 2 || rel % 4 == 1) && Math.floorMod(along, 3) == 1) {
                    return CityLayout.hash01(seed, x * 3 + rel, z, 978 + q[10]) < 0.3 ? null : WINDOW;
                }
                return A_WALL;
            }
            return null;
        }
    }

    /**
     * 쇠기둥 숲(원작 5~6화: 가늘고 검은 쇠기둥이 숲처럼 빽빽이 선 벌판, 몇은 부러지거나 기울어 있음, 비가 오면 쇠에 빗방울).
     * 큰길 사이 구획 전체가 하나의 숲(골목·건물 없음). 7칸 격자(±2 흔들림)의 75%에 기둥: 높이 25~110(1칸, 15%는 2x2), 15% 부러진 그루터기(철근),
     * 12% 기울어짐(꼭대기가 최대 9칸 비껴남), 격자 칸 2%에 쓰러져 누운 기둥. 탑 광장 안은 비움. 굵기·간격·높이는 장면을 보고 지어냄.
     */
    static final class PoleForest extends Landmarks.Piece {
        int base;
        static final int CELL = 11;   // 기둥 격자 간격(v0.76: 7 → 11)

        static PoleForest make(int x0, int z0, int x1, int z1, int base) {
            PoleForest f = new PoleForest();
            f.x0 = x0; f.z0 = z0; f.x1 = x1; f.z1 = z1; f.base = base;
            return f;
        }

        @Override
        public int maxY() { return base + 112; }

        /** 격자 칸 (gx, gz)의 기둥 {x, z, 높이, 굵음, 꼭대기 비껴남 x, z}(없으면 null). */
        int[] pole(long seed, int gx, int gz) {
            if (CityLayout.hash01(seed, gx, gz, 832) >= 0.75) return null;
            int px = gx * CELL + CELL / 2 + CityLayout.rand(seed, gx, gz, 833, 7) - 3, pz = gz * CELL + CELL / 2 + CityLayout.rand(seed, gx, gz, 834, 7) - 3;
            if (px < x0 + 1 || px > x1 - 2 || pz < z0 + 1 || pz > z1 - 2 || nearGrid(px, pz, PLAZA_CLEAR)) return null;
            double t = CityLayout.hash01(seed, gx, gz, 835);
            int hgt = t < 0.15 ? 4 + CityLayout.rand(seed, gx, gz, 836, 15) : 25 + CityLayout.rand(seed, gx, gz, 837, 86);
            int ox = 0, oz = 0;
            if (t >= 0.15 && t < 0.27) {
                double ang = CityLayout.hash01(seed, gx, gz, 839) * 2 * Math.PI, off = 4 + 5 * CityLayout.hash01(seed, gx, gz, 840);
                ox = (int) Math.round(Math.cos(ang) * off); oz = (int) Math.round(Math.sin(ang) * off);
                if (px + ox < x0 + 1 || px + ox > x1 - 2 || pz + oz < z0 + 1 || pz + oz > z1 - 2) { ox = 0; oz = 0; }
            }
            return new int[]{px, pz, hgt, CityLayout.hash01(seed, gx, gz, 838) < 0.15 ? 1 : 0, ox, oz};
        }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (y <= deckTop) return null;
            int rel = y - base, gx0 = Math.floorDiv(x, CELL), gz0 = Math.floorDiv(z, CELL);
            for (int gx = gx0 - 2; gx <= gx0 + 2; gx++) for (int gz = gz0 - 2; gz <= gz0 + 2; gz++) {
                if ((Math.abs(gx - gx0) > 0 || Math.abs(gz - gz0) > 0) && CityLayout.hash01(seed, gx, gz, 835) >= 0.27) {
                    if (Math.abs(gx - gx0) > 1 || Math.abs(gz - gz0) > 1) continue;   // 기울지 않은 기둥은 제 칸(±1)만
                }
                int[] q = pole(seed, gx, gz);
                if (q == null || rel > q[2]) continue;
                double f = q[2] > 0 ? Math.max(0, rel) / (double) q[2] : 0;
                int px = q[0] + (int) Math.round(q[4] * f), pz = q[1] + (int) Math.round(q[5] * f);
                int dx = x - px, dz = z - pz;
                boolean in = q[3] == 1 ? dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1 : dx == 0 && dz == 0;
                if (!in) continue;
                if (q[2] < 20 && rel >= q[2] - 2 && CityLayout.hash01(seed, x, z, 841) < 0.5) return CityLayout.rodBlock();   // 부러진 끝
                return Math.floorMod(rel, 23) == 11 ? PF_BAND : PF_POLE;
            }
            if (y == deckTop + 1) {                                            // 쓰러져 누운 기둥(격자 칸 3%, 길이 14~33)
                for (int gx = gx0 - 3; gx <= gx0; gx++) {
                    if (CityLayout.hash01(seed, gx, gz0, 842) >= 0.03) continue;
                    int len = 14 + CityLayout.rand(seed, gx, gz0, 843, 20), fz = gz0 * CELL + CELL / 2, fx = gx * CELL + CELL / 2;
                    if (z == fz && x >= fx && x < fx + len && x <= x1 - 2 && fx >= x0 + 1 && !nearGrid(x, z, PLAZA_CLEAR)) return PF_POLE;
                }
            }
            return null;
        }
    }

    /** 0층 판상 고층 도시: 연락탑 둘레(설정자료: 연락탑 둘레는 붕괴 뒤 사람이 모여 산 주거지). 탑이 있는 격자점에서 약 420칸(흔들림) 안. */
    static boolean slabCity(CityLayout.Params p, long seed, int k, int x, int z) {
        if (k != 0) return false;
        int tx = CityLayout.towerCoord(x), tz = CityLayout.towerCoord(z);
        if (CityLayout.towerTopLayer(p, tx, tz) < 1) return false;
        double d = Math.hypot(x - tx, z - tz);
        return d < 420 + 120 * (CityLayout.noise(seed, x, z, 140.0, 977) - 0.5);
    }

    /** 전리품 통 자리: 4칸 격자의 한 칸에서만(통끼리 붙지 않게) 확률 chance*16. */
    static boolean lootSpot(long seed, int x, int z, double chance) {
        int cx = Math.floorDiv(x, 4), cz = Math.floorDiv(z, 4);
        if (Math.floorMod(x, 4) != CityLayout.rand(seed, cx, cz, 7401, 4) || Math.floorMod(z, 4) != CityLayout.rand(seed, cz, cx, 7402, 4)) return false;
        return CityLayout.hash01(seed, cx, cz, 7400) < chance * 16;
    }

    /** 무너진 정도를 반영한 이 컬럼의 건물 꼭대기. */
    static int colTop(long seed, Building b, int x, int z) {
        int nominal = b.base + b.topF(x, z) * b.fh;
        if (b.style == APARTMENT) {
            if (b.stairC(x, z) <= 4) return nominal;
            int hgt = nominal - b.base;
            double n = CityLayout.noise(seed, x, z, 18.0, 972 + (b.id & 255));
            return nominal - (int) Math.round(hgt * Math.min(1.0, b.dmg * 6) * Math.max(0, n - 0.6) * 2.5);
        }
        int hgt = nominal - b.base;
        double cell = Math.max(12.0, Math.min(b.x1 - b.x0, b.z1 - b.z0) * 0.6);
        double n = CityLayout.noise(seed, x, z, cell, 860 + (b.id & 1023));
        double jag = CityLayout.noise(seed, x, z, 4.0, 861) - 0.5;
        double c = hgt * b.dmg * (0.25 + 1.3 * n) + jag * 3.0;
        int top = nominal - (int) Math.max(0, Math.round(c));
        return Math.max(b.base + 1, Math.min(nominal, top));
    }

    private static boolean gridCol(Building b, int x, int z) {
        return Math.floorMod(x - b.x0, b.cs) < b.cw && Math.floorMod(z - b.z0, b.cs) < b.cw;
    }

    /** 1층 폐허 건물: 콘크리트 골조(기둥, 바닥판), 벗겨진 외벽, 무너진 꼭대기. */
    static BlockState buildingBlock(long seed, Building b, int x, int y, int z, int deckTop) {
        if (y <= deckTop) return null;
        if (y < b.base) return b.cov(x, z, 0) ? B_FOUND : null;
        int tf = b.topF(x, z);
        if (tf == 0) return null;
        int rel = y - b.base, f = rel / b.fh, ry = rel % b.fh;
        int top = colTop(seed, b, x, z);
        int nominal = b.base + tf * b.fh;
        boolean grid = gridCol(b, x, z);
        if (y > top) {
            if (grid && top < nominal - b.fh && b.cov(x, z, Math.max(0, (top - b.base) / b.fh))
                    && y <= top + 1 + CityLayout.rand(seed, x >> 1, z >> 1, 862, 4)
                    && CityLayout.hash01(seed, x >> 1, z >> 1, 863) < 0.07) return B_REBAR;   // 부러진 기둥에서 솟은 철근
            return null;
        }
        boolean cf = b.cov(x, z, f), cb = f > 0 && b.cov(x, z, f - 1);
        if (ry == 0) {
            if (!cf && !cb) return null;
            if (f > 0 && CityLayout.noise(seed, x + f * 131, z, 9.0, 864) > 0.66 + 0.25 * (1 - b.dmg)) return null;   // 무너진 바닥
            return B_SLAB;
        }
        if (!cf) return null;
        if (grid) return B_COLUMN;
        int miss = b.missing(x, z, f);
        if (miss == 0) return f == 0 && ry == 1 && lootSpot(seed, x, z, 0.0012) ? Fixtures.barrel() : null;   // 내부(가끔 전리품 통)
        boolean corner = (miss & 3) != 0 && (miss & 12) != 0;
        if (corner) return B_COLUMN;
        int dir = (miss & 1) != 0 ? 0 : (miss & 2) != 0 ? 1 : (miss & 4) != 0 ? 2 : 3;
        int along = dir <= 1 ? z - b.z0 : x - b.x0;
        int bay = Math.floorMod(along, b.cs);
        if (bay < b.cw) return B_COLUMN;
        if (b.door(x, y, z)) return null;
        if (CityLayout.hash01(seed, b.id + dir * 7919 + (along / b.cs) * 31, f, 865) >= b.wallKeep) return null;   // 벗겨진 외벽
        if (f == 0 && ry >= 1 && CityLayout.hash01(seed, b.id + dir, along / b.cs, 866) < 0.35) return null;   // 입구
        if (f == 0 && ry == 4 && bay == b.cw + 1 && CityLayout.hash01(seed, b.id + dir * 3, along / b.cs, 868) < 0.6) {
            return CityLayout.hash01(seed, x, z, 869) < 0.3 ? null : Fixtures.wallLight(false);   // 꺼진 벽등
        }
        if (ry >= 2 && ry <= b.fh - 2 && bay >= b.cw + 1 && bay <= b.cs - 2) return null;   // 창
        return CityLayout.hash01(seed, x * 31 + y, z, 867) < 0.12 ? B_WALL_WORN : B_WALL;
    }

    // ---------------- 파인 자국, 돌무더기 ----------------
    private static double craterChance(int district, int k, boolean finalLayer) {
        if (finalLayer) return 0;
        double c = district == OPEN ? 0.62 : district == SPARSE ? 0.38 : 0.13;
        return k == 0 ? c : c * 0.25;
    }

    /** 파인 깊이(>0)이거나, 가장자리 둔덕이면 -1, 아니면 0. */
    static int crater(CityLayout.Params p, long seed, int k, int x, int z) {
        int cx0 = Math.floorDiv(x, CRATER_CELL), cz0 = Math.floorDiv(z, CRATER_CELL);
        int best = 0;
        boolean rim = false;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int ci = cx0 + a, cj = cz0 + b;
                double hr = CityLayout.hash01(seed, ci, cj, 870 + k);
                if (hr >= 0.62) continue;
                double mx = ci * CRATER_CELL + 8 + CityLayout.hash01(seed, ci, cj, 871 + k) * (CRATER_CELL - 16);
                double mz = cj * CRATER_CELL + 8 + CityLayout.hash01(seed, ci, cj, 872 + k) * (CRATER_CELL - 16);
                double r = 3 + 5 * CityLayout.hash01(seed, ci, cj, 873 + k);
                double dd = Math.hypot(x + 0.5 - mx, z + 0.5 - mz);
                if (dd > r + 1.5) continue;
                if (hr >= craterChance(district(p, seed, k, (int) mx, (int) mz), k, isFinalLayer(p, k))) continue;
                if (dd < r) {
                    int dep = (int) Math.round((1 + 0.45 * r) * (1 - (dd / r) * (dd / r)));
                    best = Math.max(best, dep);
                } else if (CityLayout.noise(seed, x, z, 2.5, 874) > 0.4) {
                    rim = true;
                }
            }
        }
        return best > 0 ? best : (rim ? -1 : 0);
    }

    private static double pileChance(int district, int k, boolean finalLayer) {
        if (finalLayer) return 0;
        double c = district == DENSE ? 0.2 : 0.44;
        return k == 0 ? c : c * 0.25;
    }

    static int pile(CityLayout.Params p, long seed, int k, int x, int z) {
        int cx0 = Math.floorDiv(x, PILE_CELL), cz0 = Math.floorDiv(z, PILE_CELL);
        double best = 0;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int ci = cx0 + a, cj = cz0 + b;
                double hr = CityLayout.hash01(seed, ci, cj, 880 + k);
                if (hr >= 0.45) continue;
                double mx = ci * PILE_CELL + 5 + CityLayout.hash01(seed, ci, cj, 881 + k) * (PILE_CELL - 10);
                double mz = cj * PILE_CELL + 5 + CityLayout.hash01(seed, ci, cj, 882 + k) * (PILE_CELL - 10);
                double r = 2 + 4 * CityLayout.hash01(seed, ci, cj, 883 + k);
                double dd = Math.hypot(x + 0.5 - mx, z + 0.5 - mz);
                if (dd >= r) continue;
                if (hr >= pileChance(district(p, seed, k, (int) mx, (int) mz), k, isFinalLayer(p, k))) continue;
                double hmax = 1 + 3 * CityLayout.hash01(seed, ci, cj, 884 + k);
                double h = hmax * (1 - dd / r) * (0.7 + 0.6 * CityLayout.noise(seed, x, z, 3.0, 885));
                best = Math.max(best, h);
            }
        }
        return (int) Math.round(best);
    }

    // ---------------- 한 컬럼 꾸미기 ----------------
    /**
     * k층 판 한 컬럼 위의 장식. layer는 판(파인 자국 반영 전), 반환값의 top이 실제 윗면.
     * 장식이 전혀 없으면 null.
     */
    static Decor decorate(CityLayout.Params p, long seed, int k, int x, int z, CityLayout.Layer layer) {
        boolean finalLayer = isFinalLayer(p, k);
        int snow = snowAt(p, seed, k, x, z);
        Decor dc = new Decor();
        dc.top = layer.top();
        boolean any = false;
        boolean plaza = nearGrid(x, z, PLAZA_CLEAR);
        boolean onTalus = layer.talus() || layer.slab() || layer.debris() > 0;

        if (!finalLayer) {
            int[] u = warp(p, seed, k, x, z);
            int ix = cellX(seed, k, u[0]), jz = cellZ(seed, k, u[1]);
            int dxa = u[0] - lineX(seed, k, ix), dxb = lineX(seed, k, ix + 1) - u[0];
            int dza = u[1] - lineZ(seed, k, jz), dzb = lineZ(seed, k, jz + 1) - u[1];
            boolean nearW = dxa <= dxb;
            int dx = Math.min(dxa, dxb), dz = Math.min(dza, dzb);
            int li = nearW ? ix : ix + 1;                       // 가까운 세로 도로
            int lj = (dza <= dzb) ? jz : jz + 1;                // 가까운 가로 도로
            boolean ns = dx <= roadHalf(k) && nsRoad(p, seed, k, li, jz);
            boolean ew = dz <= roadHalf(k) && ewRoad(p, seed, k, ix, lj);
            boolean exit = k == 0 && StartComplex.exitZone(p, seed, x, z, 3);
            Landmarks.Struct site = Landmarks.siteAt(p, seed, k, x, z);
            if (site == null) site = FacilityLayout.siteAt(p, seed, k, x, z);   // 시설층 랜드마크(기차역은 도로 위를 덮음)
            Lot here = lot(p, seed, k, ix, jz);
            if (site != null) dc.st = site;
            else if (!exit) {
                Landmarks.Piece pc = pieceAt(p, seed, k, x, z);
                if (pc instanceof Alley && plaza) {
                    // 탑 광장 안에는 골목 설치물을 두지 않음
                } else if (pc instanceof Alley) {
                    Alley al = (Alley) pc;
                    int cnt = 0, mx = 0;
                    for (Fx f : al.fx) if (f.covers(x, z)) cnt++;
                    if (cnt > 0) {
                        Fx[] fs = new Fx[cnt];
                        int i = 0;
                        for (Fx f : al.fx) if (f.covers(x, z)) {
                            fs[i++] = f;
                            mx = Math.max(mx, f.type == 2 ? layer.top() + POLE_H + 2 : f.top());
                        }
                        dc.st = new AlleyCol(fs, k, mx);
                    }
                } else {
                    dc.st = pc;
                }
            }
            if (exit) ns = ew = false;
            boolean fac = FacilityLayout.facilityLayer(p, k);
            boolean over = dc.st instanceof FacilityLayout.Overhead;   // 길을 건너는 배관 다리: 그 아래 도로는 그대로
            if (over) any = true;

            if (dc.st != null && !over) {
                any = true;                                     // 구조물이 도로보다 우선(휘어진 도로 가장자리, 기지/사원 안)
            } else if ((ns || ew) && onTalus) {
                // 도로가 잔해 비탈에 묻힘: 아무것도 하지 않음
            } else if (ns || ew) {
                // 도로
                boolean curb = (ns && dx == roadHalf(k) && !(ew && dz < roadHalf(k))) || (ew && dz == roadHalf(k) && !(ns && dx < roadHalf(k)));
                if (curb) {
                    dc.surface = S_CURB;
                } else if ((ns && dx == 0 && !ew && Math.floorMod(z, 8) < 4) || (ew && dz == 0 && !ns && Math.floorMod(x, 8) < 4)) {
                    dc.surface = CityLayout.hash01(seed, x >> 2, z >> 2, 890) < 0.35 ? S_PAINT : S_ROAD;
                } else {
                    dc.surface = S_ROAD;
                }
                any = true;

                // 시설층: 일부 큰길에 복선 철로(연석 안쪽은 자갈, 선로 두 줄, 멈춰 선 화물열차)
                if (fac && !curb) {
                    boolean railNs = ns && FacilityLayout.railLine(seed, k, li, 0);
                    boolean railEw = !railNs && ew && FacilityLayout.railLine(seed, k, lj, 1);
                    if (railNs || railEw) {
                        int lat = railNs ? u[0] - lineX(seed, k, li) : u[1] - lineZ(seed, k, lj);
                        dc.surface = S_BALLAST;
                        dc.st = FacilityLayout.railCol(p, seed, k, railNs, railNs ? li : lj, lat, x, z,
                                railNs ? jz : ix, dc.top, dc.st);
                    }
                }

                // 가로등: 연석 위, 일정 간격, 교차로 피함, 양쪽 번갈아
                if (curb) {
                    int light = lightAt(seed, k, fac, ns && dx == roadHalf(k), x, z, li, lj, nearW, dza <= dzb, dx, dz);
                    if (light != L_NONE) {
                        dc.light = light;
                        if (light == L_STUB) dc.lightH = 1 + CityLayout.rand(seed, x, z, 891, 3);
                    } else if (!fac) {
                        poleWire(p, seed, k, ns && dx == roadHalf(k), x, z, li, lj, ix, jz, nearW, dza <= dzb, dc);
                    }
                }
            } else {
                // 구획 안: 건물 둘레에 무너져 내린 돌무더기
                if (!plaza && k == 0 && !exit) {
                    double e = here.nearBuilding(x, z, 6, 0.3);
                    if (e < 6) {
                        int h = (int) Math.round(3 * (1 - e / 6) * (CityLayout.noise(seed, x, z, 3.0, 892) - 0.25) * 1.6);
                        if (h > dc.pile) { dc.pile = h; any = true; }
                    }
                }
            }

            // 윗면만 파인 자국과 돌무더기(광장, 건물 안, 잔해 비탈 제외)
            if (!plaza && !onTalus && !exit && dc.st == null && dc.light == L_NONE) {
                int cr = crater(p, seed, k, x, z);
                if (cr > 0) {
                    int lim = layer.top() - (layer.bottom() + CityLayout.MIN_THICK - 1);
                    int dep = Math.min(cr, Math.max(0, lim));
                    if (dep > 0) {
                        dc.top = layer.top() - dep;
                        dc.surface = S_CRATER;
                        dc.pile = 0;
                        any = true;
                    }
                } else {
                    int pl = Math.max(pile(p, seed, k, x, z), cr < 0 ? 1 : 0);
                    if (pl > dc.pile) { dc.pile = pl; any = true; }
                }
            }
        }

        // 구조물 자리: 기초 바닥보다 높은 땅은 깎는다(구조물은 둘레 땅 높이에 앉고, 높은 쪽 땅을 파고 들어감)
        if (!finalLayer && dc.st != null) {
            int fy = floorOf(dc.st, x, z);
            if (fy != Integer.MIN_VALUE && dc.top > fy - 1) {
                int cut = Math.max(fy - 1, layer.bottom() + CityLayout.MIN_THICK - 1);
                if (cut < dc.top) { dc.top = cut; dc.pile = 0; dc.surface = S_DECK; any = true; }
            }
        }

        // 랜드마크 둘레: 기초보다 높은 땅은 1칸에 1칸씩 비탈로 깎아 낸다(메우지는 않음)
        if (!finalLayer && (dc.st == null || dc.st instanceof AlleyCol) && !(k == 0 && StartComplex.exitZone(p, seed, x, z, 3))) {
            int bank = siteBank(p, seed, k, x, z);
            if (bank < dc.top) {
                int cut = Math.max(bank, layer.bottom() + CityLayout.MIN_THICK - 1);
                if (cut < dc.top) { dc.top = cut; dc.pile = 0; dc.surface = S_DECK; dc.light = L_NONE; any = true; }
            }
        }

        // 맨 위층: 눈 덮인 설원에 검은 돌덩이만
        if (finalLayer && !nearGrid(x, z, PLAZA_CLEAR)) {
            Monolith m = monolithAt(p, seed, k, x, z);
            if (m != null) { dc.st = m; any = true; }
        }

        // 눈: 하늘로 열린 곳의 맨 위 표면
        if (snow > 0 && dc.light == L_NONE && dc.pole == 0 && !(layer.slab() && dc.st == null && dc.pile == 0)) {   // 반 블록 위에는 눈이 버티지 못함
            int topSolid = dc.top + dc.pile;
            if (dc.st != null) {
                topSolid = Math.max(topSolid, structTopSolid(seed, dc.st, x, z, layer.top()));
                if (structSnowBlocked(seed, dc.st, x, topSolid, z, layer.top())) topSolid = Integer.MIN_VALUE;
            }
            dc.snowY = topSolid == Integer.MIN_VALUE ? -1 : topSolid + 1;
            if (snow == 2 && dc.st == null && dc.pile == 0 && dc.surface != S_CRATER
                    && CityLayout.noise(seed, x, z, 24.0, 893) > 0.62) {
                dc.surface = S_SNOWBANK;
            }
            any = any || dc.snowY >= 0;
        }

        if (!any) return null;
        int mx = dc.top + dc.pile;
        if (dc.st != null) mx = Math.max(mx, dc.st.maxY());
        if (dc.light == L_STUB) mx = Math.max(mx, dc.top + dc.lightH);
        else if (dc.light != L_NONE) mx = Math.max(mx, dc.top + POLE_H + 2);
        if (dc.snowY >= 0) mx = Math.max(mx, dc.snowY);
        if (dc.pole == 1) mx = Math.max(mx, dc.top + dc.poleTop);
        else if (dc.pole == 2) mx = Math.max(mx, dc.top + dc.poleH);
        dc.maxY = mx;
        return dc;
    }

    /** 구조물이 이 칸에서 앉는 바닥 높이(그 아래로 땅을 깎음). 없으면 MIN_VALUE. */
    static int floorOf(Landmarks.Struct st, int x, int z) {
        if (st instanceof Landmarks.Piece pc) return pc.floorAt(x, z);
        if (st instanceof Landmarks.Site s) return s.base;
        if (st instanceof FacilityLayout.FacSite fs) return FacilityLayout.siteFloor(fs, x, z);
        return Integer.MIN_VALUE;
    }

    static final int BANK = 10;

    /** 사원·기지·시설층 랜드마크(역·독 제외) 둘레 d칸(1..BANK)에서 땅이 넘지 않을 높이(기초 바닥 - 1 + d). 없으면 MAX_VALUE. */
    static int siteBank(CityLayout.Params p, long seed, int k, int x, int z) {
        int best = Integer.MAX_VALUE;
        Landmarks.Site s = Landmarks.site(p, seed, k, Math.floorDiv(x, Landmarks.CELL), Math.floorDiv(z, Landmarks.CELL));
        if (s != null) {
            int[] uv = s.local(x, z);
            int d = Math.max(Math.abs(uv[0]) - s.hu, Math.abs(uv[1]) - s.hv);
            if (d >= 1 && d <= BANK) best = s.base - 1 + d;
        }
        FacilityLayout.FacSite f = FacilityLayout.site(p, seed, k, Math.floorDiv(x, FacilityLayout.CELL), Math.floorDiv(z, FacilityLayout.CELL));
        if (f != null && f.type != FacilityLayout.STATION && f.type != FacilityLayout.DOCK) {
            int d = Math.max(Math.max(f.x0 - x, x - f.x1), Math.max(f.z0 - z, z - f.z1));
            if (d >= 1 && d <= BANK) best = Math.min(best, f.base - 1 + d);
        }
        return best;
    }

    /** 사각형 안 5x5 표본의 판 높이 중앙값(판이 없으면 MIN_VALUE). */
    static int medianTop(CityLayout.Params p, long seed, int k, int x0, int z0, int x1, int z1) {
        int[] v = new int[25];
        int n = 0;
        for (int a = 0; a <= 4; a++) for (int b = 0; b <= 4; b++) {
            CityLayout.Layer l = CityLayout.baseLayer(p, seed, k, x0 + (x1 - x0) * a / 4, z0 + (z1 - z0) * b / 4);
            if (l != null) v[n++] = l.top();
        }
        if (n == 0) return Integer.MIN_VALUE;
        java.util.Arrays.sort(v, 0, n);
        return v[n / 2];
    }

    private static int lightAt(long seed, int k, boolean fac, boolean onNs, int x, int z, int li, int lj,
                               boolean westOfLine, boolean northOfLine, int dx, int dz) {
        int along = onNs ? z : x;
        int lineIdx = onNs ? li : lj;
        int off = CityLayout.rand(seed, lineIdx, onNs ? 0 : 1, 895 + k, LIGHT_STEP);
        boolean first = onNs ? westOfLine : northOfLine;
        if (first && Math.floorMod(along - off, LIGHT_STEP) != 0) return L_NONE;
        if ((onNs ? dz : dx) <= roadHalf(k) + 3) return L_NONE;                  // 교차로 근처 제외
        if (!(onNs ? westOfLine : northOfLine)) {
            if (Math.floorMod(along - off - LIGHT_STEP / 2, LIGHT_STEP) != 0) return L_NONE;   // 반대편은 반 칸 어긋나게
        }
        double r = CityLayout.hash01(seed, x, z, 896 + k);
        if (k == 0) {
            if (r < 0.15) return L_NONE;
            return r < 0.35 ? L_STUB : L_OFF;
        }
        if (fac) {                                                             // 시설층: 대부분 꺼진 채 드문드문 켜짐
            if (r < 0.25) return L_NONE;
            return r < 0.8 ? L_OFF : L_ON;
        }
        if (r < 0.04) return L_NONE;
        return r < 0.92 ? L_ON : L_OFF;
    }

    // ---------------- 맨 위층의 검은 돌덩이 ----------------
    private static final BlockState MONO = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState MONO_B = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    static final int MONO_CELL = 56;

    /** 매끈한 검은 돌덩이: 반쯤 묻히거나 기울어 있음. */
    static final class Monolith implements Landmarks.Struct {
        int cx, cz, hw, hd, h, bury, id, topY;
        double lx, lz;

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            int base = deckTop - bury;
            int rel = y - base;
            if (rel < 0 || rel >= h) return null;
            double ox = cx + lx * rel, oz = cz + lz * rel;
            if (Math.abs(x + 0.5 - ox) > hw + 0.5 || Math.abs(z + 0.5 - oz) > hd + 0.5) return null;
            int top = h - CityLayout.rand(seed, x, z, 931 + id, 2);
            if (rel >= top) return null;
            if (y <= deckTop) return MONO;
            return CityLayout.hash01(seed, x * 7 + y, z, 932) < 0.12 ? MONO_B : MONO;
        }

        @Override
        public int maxY() { return topY; }
    }

    private static final ThreadLocal<HashMap<Long, Monolith>> MONO_CACHE = ThreadLocal.withInitial(HashMap::new);
    private static final Monolith NO_MONO = new Monolith();

    private static Monolith monolith(CityLayout.Params p, long seed, int k, int i, int j) {
        HashMap<Long, Monolith> cache = MONO_CACHE.get();
        long key = CityLayout.hash(seed ^ CityLayout.pmix(p), i, j, 930 + 31 * k);
        Monolith m = cache.get(key);
        if (m != null) return m == NO_MONO ? null : m;
        m = NO_MONO;
        if (CityLayout.hash01(seed, i, j, 933 + k) < 0.5) {
            Monolith n = new Monolith();
            n.cx = i * MONO_CELL + 8 + CityLayout.rand(seed, i, j, 934, MONO_CELL - 16);
            n.cz = j * MONO_CELL + 8 + CityLayout.rand(seed, i, j, 935, MONO_CELL - 16);
            double big = Math.pow(CityLayout.hash01(seed, i, j, 944), 2.0);          // 대부분 작고, 가끔 아주 큼
            n.hw = 1 + (int) Math.round(big * 6) + CityLayout.rand(seed, i, j, 936, 2);
            n.hd = 1 + (int) Math.round(big * 6) + CityLayout.rand(seed, i, j, 937, 2);
            n.h = 5 + (int) (10 * CityLayout.hash01(seed, i, j, 938) + 32 * big);
            n.bury = 1 + CityLayout.rand(seed, i, j, 939, Math.max(1, n.h / 3));
            if (CityLayout.hash01(seed, i, j, 940) < 0.45) {
                n.lx = (CityLayout.hash01(seed, i, j, 941) - 0.5) * 0.5;
                n.lz = (CityLayout.hash01(seed, i, j, 942) - 0.5) * 0.5;
            }
            n.id = (int) (CityLayout.hash01(seed, i, j, 943) * 1000);
            CityLayout.Layer l = CityLayout.baseLayer(p, seed, k, n.cx, n.cz);
            if (l != null && !nearGrid(n.cx, n.cz, PLAZA_CLEAR + 10)) {
                n.topY = l.top() + 4 - n.bury + n.h;          // 판 높이 차(최대 몇 칸) 여유
                m = n;
            }
        }
        if (cache.size() > 1024) cache.clear();
        cache.put(key, m);
        return m == NO_MONO ? null : m;
    }

    static Monolith monolithAt(CityLayout.Params p, long seed, int k, int x, int z) {
        int i0 = Math.floorDiv(x, MONO_CELL), j0 = Math.floorDiv(z, MONO_CELL);
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            Monolith m = monolith(p, seed, k, i0 + a, j0 + b);
            if (m == null) continue;
            double reachX = Math.abs(m.lx) * m.h + m.hw + 1, reachZ = Math.abs(m.lz) * m.h + m.hd + 1;
            double mx = m.cx + m.lx * m.h / 2.0, mz = m.cz + m.lz * m.h / 2.0;
            if (Math.abs(x + 0.5 - mx) <= reachX && Math.abs(z + 0.5 - mz) <= reachZ) return m;
        }
        return null;
    }

    static final int POLE_STEP = 36;           // 전봇대 간격

    private static final ThreadLocal<boolean[]> NO_LINK = ThreadLocal.withInitial(() -> new boolean[1]);

    static final int POLE_GAP = 26;            // 전봇대 평균 간격(한쪽 줄 기준, ±6 흔들림)
    static final int ARM_MIN_REL = 13;         // 가장 낮은 완목(가로등 10칸 위)

    /** side쪽 줄 n번째 전봇대 자리(흔들린 간격, 가로등 자리는 피함). */
    private static int poleSlot(long seed, int k, boolean onNs, int lineIdx, int side, int off, int n) {
        int s = off + 3 + side * (POLE_GAP / 2) + n * POLE_GAP + CityLayout.rand(seed, lineIdx * 7 + side, n, 911 + k, 13) - 6;
        int lamp = side == 0 ? off : off + 6;
        if (Math.floorMod(s - lamp, LIGHT_STEP) == 0) s++;
        return s;
    }

    /**
     * 길 양쪽 연석에 전봇대가 약 20칸마다 불규칙하게 선다(높이 16~30, 완목 3~7개, 간격 1~3칸).
     * 짝수 번째 완목은 같은 줄 다음 전봇대로, 홀수 번째 완목은 길 건너 바로 앞쪽 전봇대로 이어져 엇갈린다.
     */
    private static void poleWire(CityLayout.Params p, long seed, int k, boolean onNs, int x, int z, int li, int lj, int ix, int jz,
                                 boolean westOfLine, boolean northOfLine, Decor dc) {
        boolean first = onNs ? westOfLine : northOfLine;
        int side = first ? 0 : 1;
        int along = onNs ? z : x;
        int lineIdx = onNs ? li : lj;
        int off = CityLayout.rand(seed, lineIdx, onNs ? 0 : 1, 895 + k, LIGHT_STEP);
        int n0 = Math.floorDiv(along - off, POLE_GAP);
        int n = Integer.MIN_VALUE;
        for (int d = -1; d <= 1; d++) if (poleSlot(seed, k, onNs, lineIdx, side, off, n0 + d) == along) n = n0 + d;
        if (n == Integer.MIN_VALUE) return;
        int p0 = poleKind(seed, k, onNs, lineIdx, along, side, ix, jz);
        if (p0 == 0) return;
        dc.pole = p0;
        dc.poleSide = side;
        dc.poleAxis = onNs ? 0 : 1;                        // 길이 z로 뻗으면 완목은 x 방향
        if (p0 == 2) { dc.poleH = 2 + CityLayout.rand(seed, x, z, 906, 12); return; }
        // 높이: 길 한쪽 줄마다 정해진 높이(26~39) + 전봇대마다 0~3칸. 완목 수도 줄마다 2~3개(가끔 하나 적음). 줄이 가지런해 보이게
        int lineKey = lineIdx * 2 + (onNs ? 1 : 0);
        int top = 26 + CityLayout.rand(seed, lineKey, side, 918 + k, 14) + CityLayout.rand(seed, x, z, 912, 4);
        int cnt = 2 + CityLayout.rand(seed, lineKey, side, 919 + k, 2);
        if (CityLayout.hash01(seed, x, z, 909) < 0.15) cnt--;
        int[] rel = new int[cnt];
        for (int i = 0; i < cnt; i++) rel[i] = top - 2 * i;
        dc.armRel = rel;
        dc.poleArms = dc.armRel.length;
        dc.poleTop = top;
        boolean[] guard = NO_LINK.get();
        if (guard[0]) return;
        guard[0] = true;
        try {
            int nextSame = poleSlot(seed, k, onNs, lineIdx, side, off, n + 1);
            int nextDiag = Integer.MAX_VALUE;
            int m0 = Math.floorDiv(along - off, POLE_GAP);
            for (int m = m0 - 1; m <= m0 + 2; m++) {
                int t = poleSlot(seed, k, onNs, lineIdx, 1 - side, off, m);
                if (t > along && t < nextDiag) nextDiag = t;
            }
            int prevDiag = Integer.MIN_VALUE, farDiag = Integer.MAX_VALUE;
            for (int m = m0 - 2; m <= m0 + 3; m++) {
                int t = poleSlot(seed, k, onNs, lineIdx, 1 - side, off, m);
                if (t < along && t > prevDiag) prevDiag = t;
                if (t > nextDiag && t < farDiag) farDiag = t;
            }
            Decor same = findPole(p, seed, k, onNs, x, z, nextSame, side, false);
            Decor diag = findPole(p, seed, k, onNs, x, z, nextDiag, 1 - side, true);
            Decor far = findPole(p, seed, k, onNs, x, z, farDiag, 1 - side, true);
            Decor back = CityLayout.hash01(seed, x, z, 914) < 0.1 ? findPole(p, seed, k, onNs, x, z, prevDiag, 1 - side, true) : null;
            boolean cross = CityLayout.hash01(seed, x, z, 913) < 0.3;
            int[] alley = alleyPoleNear(p, seed, k, onNs, x, z, side, dc.top + rel[cnt - 1]);
            dc.armTo = new int[dc.poleArms][];
            double broken = k == 0 ? 0.3 : 0.08;
            for (int i = 0; i < dc.poleArms; i++) {
                // 완목마다 이을 곳: 0·1번은 같은 줄 다음 전봇대(나란한 두 가닥, 가끔 0번이 길 건너 뒤쪽도),
                // 2번은 가끔 길 건너 앞. 맨 아래 완목은 가까운 골목 전봇대로도 이어짐
                Decor[] ts = i == 0 ? new Decor[]{same, back} : i == 1 ? new Decor[]{same} : new Decor[]{cross ? diag : null};
                if (i == 2 && !cross && far != null && CityLayout.hash01(seed, x, z, 915) < 0.15) ts = new Decor[]{far};
                java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
                if (alley != null && i == dc.poleArms - 1) { out.add(alley[0]); out.add(alley[1]); out.add(alley[2]); }
                for (Decor t : ts) {
                    if (t == null || t.armRel == null) continue;
                    if (CityLayout.hash01(seed, x * 31 + i, z + (t == back ? 7 : 0), 907 + k) < broken) {
                        // 끊어진 전선: 완목에서 늘어져 허공에 매달림. 끝이 건물 벽이나 돌무더기 속이면 짧게(덜 늘어지게) 줄이고,
                        // 그래도 박히면 이 전선은 두지 않는다
                        int dirA = (t.poleX - x) + (t.poleZ - z) > 0 ? 1 : -1;
                        int len0 = 3 + CityLayout.rand(seed, x + i, z, 915, 6);
                        int drop0 = 5 + CityLayout.rand(seed, x, z + i, 916, 9);
                        int sway = CityLayout.rand(seed, x, z, 917, 3) - 1;
                        for (int len = len0; len >= 2; len--) {
                            int drop = Math.max(2, drop0 * len / len0);
                            int fx = onNs ? x + sway : x + dirA * len;
                            int fz = onNs ? z + dirA * len : z + sway;
                            int fy = dc.top + rel[i] - drop;
                            if (!CityLayout.block(seed, CityLayout.column(p, seed, fx, fz), fx, fy, fz).isAir()) continue;
                            out.add(fx); out.add(fy); out.add(fz);
                            break;
                        }
                        continue;
                    }
                    int ti = Math.min(i, t.armRel.length - 1);
                    out.add(t.poleX); out.add(t.top + t.armRel[ti]); out.add(t.poleZ);
                }
                if (out.isEmpty()) continue;
                int[] arr = new int[out.size()];
                for (int j = 0; j < arr.length; j++) arr[j] = out.get(j);
                dc.armTo[i] = arr;
            }
        } finally {
            guard[0] = false;
        }
    }

    /**
     * 연석 전봇대 (x, z) 바로 안쪽 구획에서, 입구가 이 전봇대 근처(±16칸)인 골목(길과 수직)의 길 쪽 끝 전봇대를 찾는다.
     * 찾으면 {x, 맨 위 완목 y, z}, 없거나 멀거나(24칸 초과) 가는 길에 배관·다리·건물이 걸리면 null.
     */
    private static int[] alleyPoleNear(CityLayout.Params p, long seed, int k, boolean onNs, int x, int z, int side, int sy) {
        int inward = side == 0 ? -1 : 1;
        int qx = onNs ? x + inward * 8 : x, qz = onNs ? z : z + inward * 8;
        int[] u = warp(p, seed, k, qx, qz);
        int ix = cellX(seed, k, u[0]), jz = cellZ(seed, k, u[1]);
        int[] best = null;
        int bestD = 37;
        for (int d = 0; d >= -1; d--) {                                       // 합쳐진 구획은 서쪽 구획이 짓는다
            Lot lot = lot(p, seed, k, ix + d, jz);
            if (lot.alleys == null) continue;
            for (Alley al : lot.alleys) {
                if (al.axis != (onNs ? 1 : 0)) continue;                     // 길과 수직인 골목만
                int g0 = onNs ? al.z0 : al.x0, g1 = onNs ? al.z1 : al.x1, along = onNs ? z : x;
                if (along < g0 - 28 || along > g1 + 28) continue;            // 골목 입구 근처(건물에 걸리는지는 아래에서 봄)
                Fx near = null;
                int nd = Integer.MAX_VALUE;
                for (Fx f : al.fx) {
                    if (f.type != 5 || f.r <= 0) continue;
                    int dd = onNs ? Math.abs(f.x0 - x) : Math.abs(f.z0 - z);
                    if (dd < nd) { nd = dd; near = f; }
                }
                if (near == null || nd >= bestD) continue;
                // 가는 길(직선)에 골목 설치물이 걸리는지
                boolean clash = false;
                int ty = near.y;
                int steps = Math.max(Math.abs(near.x0 - x), Math.abs(near.z0 - z));
                for (int s = 1; s < steps && !clash; s++) {
                    double t = s / (double) steps;
                    int px = (int) Math.round(x + (near.x0 - x) * t), pz = (int) Math.round(z + (near.z0 - z) * t);
                    int py = (int) Math.round(sy + (ty - sy) * t);
                    for (Fx o : al.fx) {
                        if (o.type == 5) continue;
                        for (int y = py - 2; y <= py + 1 && !clash; y++) if (fxBlock(seed, o, k, px, y, pz, near.y - 40) != null) clash = true;
                    }
                    Landmarks.Piece pc = pieceAt(p, seed, k, px, pz);                     // 건물 벽·지붕을 스치는지
                    if (pc instanceof Building b) {
                        for (int y = py - 2; y <= py + 1 && !clash; y++) if (b.block(seed, px, y, pz, b.base - 1) != null) clash = true;
                    }
                }
                if (clash) continue;
                bestD = nd;
                best = new int[]{near.x0, near.y, near.z0};
            }
        }
        return best;
    }

    /** along 위치의 side쪽 연석에서 서 있는 전봇대를 찾는다(휘어진 길이면 옆으로 조금 어긋날 수 있음). */
    private static Decor findPole(CityLayout.Params p, long seed, int k, boolean onNs, int x, int z, int along, int side, boolean across) {
        int[] centers = across ? new int[]{2 * roadHalf(k), -2 * roadHalf(k)} : new int[]{0};
        for (int c : centers) {
            for (int d = 0; d <= 3; d++) {
                for (int sgn : new int[]{1, -1}) {
                    if (d == 0 && sgn < 0) continue;
                    int lat = c + sgn * d;
                    int tx = onNs ? x + lat : along, tz = onNs ? along : z + lat;
                    CityLayout.Layer l = CityLayout.baseLayer(p, seed, k, tx, tz);
                    if (l == null) continue;
                    Decor d2 = decorate(p, seed, k, tx, tz, l);
                    if (d2 != null && d2.pole == 1 && d2.poleSide == side) {
                        d2.poleX = tx;
                        d2.poleZ = tz;
                        return d2;
                    }
                }
            }
        }
        return null;
    }

    /** 이 컬럼에서 시작하는 전선 연결 {y, 상대 x, 상대 y, 상대 z} 목록(생성기가 블록 엔티티로 기록). */
    static java.util.List<int[]> wireLinks(Decor dc, int x, int z) {
        java.util.ArrayList<int[]> out = new java.util.ArrayList<>(1);
        if (dc.pole == 1 && dc.armTo != null) {
            for (int i = 0; i < dc.armTo.length; i++) {
                int[] t = dc.armTo[i];
                if (t == null) continue;
                for (int j = 0; j + 2 < t.length; j += 3) out.add(new int[]{dc.top + dc.armRel[i], t[j], t[j + 1], t[j + 2]});
            }
        }
        if (dc.st instanceof AlleyCol ac) {
            for (Fx f : ac.fx) {
                if (f.type == 4 && x == f.x0 && z == f.z0) out.add(new int[]{f.y, f.x1, f.y, f.z1});
                if (f.type == 5 && x == f.x0 && z == f.z0 && f.to != null) {
                    for (int j = 0; j < f.to.length; j++) {
                        int[] t = f.to[j];
                        if (t != null) for (int q = 0; q + 2 < t.length; q += 3) out.add(new int[]{f.y - 2 * j, t[q], t[q + 1], t[q + 2]});
                    }
                }
            }
        }
        return out;
    }

    /** 이 자리 전봇대: 0 없음, 1 서 있음, 2 부러짐. 교차로 근처에는 없음. */
    private static int poleKind(long seed, int k, boolean onNs, int lineIdx, int along, int side, int ix, int jz) {
        for (int j = -1; j <= 2; j++) {
            int cross = onNs ? lineZ(seed, k, jz + j) : lineX(seed, k, ix + j);
            if (Math.abs(along - cross) <= roadHalf(k) + 4) return 0;
        }
        double r = CityLayout.hash01(seed, lineIdx * 131 + (onNs ? 1 : 0) + side * 7, along, 908 + k);
        if (k == 0) return r < 0.35 ? 0 : r < 0.6 ? 2 : 1;
        return r < 0.03 ? 0 : 1;
    }

    private static int structTopSolid(long seed, Landmarks.Struct st, int x, int z, int deckTop) {
        for (int y = st.topHint(x, z); y > deckTop; y--) {
            if (st.block(seed, x, y, z, deckTop) != null) return y;
        }
        return deckTop;
    }

    /** 맨 위 블록이 반 블록, 유리, 빛 블록이면 눈을 얹지 않는다(버티지 못하거나 어색함). */
    private static boolean structSnowBlocked(long seed, Landmarks.Struct st, int x, int y, int z, int deckTop) {
        if (y <= deckTop) return false;
        BlockState b = st.block(seed, x, y, z, deckTop);
        return b == null || b == STEP_SLAB || b == WINDOW || Fixtures.isLamp(b) || b == LAMP_CAP || b == Fixtures.pole() || b == Fixtures.crossarm(0) || b == Fixtures.crossarm(1) || b == RAIL
                || b == Landmarks.PLANE_BODY || b == Landmarks.PLANE_WING || b == Landmarks.GLASS || Landmarks.noSnow(b)
                || FacilityLayout.noSnow(b);
    }

    // ---------------- 블록 ----------------
    private static BlockState rubble(long seed, int x, int y, int z) {
        int r = CityLayout.rand(seed, x * 31 + y, z, 897, 10);
        if (r < 4) return RUBBLE_A;
        if (r < 7) return RUBBLE_B;
        if (r < 9) return RUBBLE_D;
        return RUBBLE_C;
    }

    /** 장식이 정한 블록, 없으면 null(판이나 공기가 그대로). layerTop은 판의 원래 윗면(파이기 전). */
    static BlockState decorBlock(long seed, Decor dc, int x, int y, int z) {
        if (y == dc.snowY) return SNOW;
        if (dc.st != null) {
            BlockState s = dc.st.block(seed, x, y, z, dc.top);
            if (s != null) return s;
        }
        if (y == dc.top) {
            switch (dc.surface) {
                case S_ROAD: {
                    double n = CityLayout.noise(seed, x, z, 6.0, 898);
                    if (CityLayout.hash01(seed, x, z, 899) < 0.04) return PATCH;
                    return n > 0.62 ? ASPHALT_DARK : ASPHALT;
                }
                case S_CURB: return CURB;
                case S_PAINT: return PAINT;
                case S_SNOWBANK: return SNOW_BLOCK;
                case S_CRATER: return rubble(seed, x, y, z);
                case S_BALLAST: return FacilityLayout.BALLAST;
                default: return null;
            }
        }
        if (y > dc.top && y <= dc.top + dc.pile) return rubble(seed, x, y, z);
        if (dc.pole != 0 && y > dc.top) {
            int rel = y - dc.top;
            if (dc.pole == 2) return rel <= dc.poleH ? Fixtures.pole() : null;
            if (rel > dc.poleTop) return null;
            if (dc.armRel != null) for (int r : dc.armRel) if (r == rel) return Fixtures.crossarm(dc.poleAxis);
            return Fixtures.pole();
        }
        if (dc.light != L_NONE && y > dc.top) {
            int rel = y - dc.top;
            if (dc.light == L_STUB) return rel <= dc.lightH ? POLE : null;
            if (rel <= POLE_H) return POLE;
            if (rel == POLE_H + 1) return Fixtures.streetLamp(dc.light == L_ON);
        }
        return null;
    }
}
