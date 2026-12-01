package com.example.tiercity;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.SplittableRandom;

/**
 * 3층 시설층(4층 구성에서 아래에서 세 번째 판): 버려진 공장 지대.
 * 큰길 사이 구획마다 공장 홀(톱날 지붕, 천장 크레인, 기계 줄), 저장 탱크와 배관, 굴뚝, 화물 야적장(철로와 화차),
 * 컨테이너 야적장이 들어선다. 구획 가장자리를 따라 고가 배관 랙이 달리고, 군데군데 큰길을 건너 이웃 구획으로 이어진다.
 * 일부 큰길에는 복선 철로가 깔려 있고 멈춰 선 화물열차가 있다. 불은 대부분 꺼져 있다.
 * CityLayout과 같은 원칙: (설정, 시드, 좌표)만으로 결과가 정해지는 순수 함수.
 */
final class FacilityLayout {
    private FacilityLayout() {}

    /** 시설층인지: 4층 구성에서 맨 위층 바로 아래(3층). */
    static boolean facilityLayer(CityLayout.Params p, int k) {
        return p.layers() >= 4 && k >= 2 && k < p.layers() - 1;
    }

    /** 도로 위를 건너는 구조물(배관 다리): 도로 표면과 가로등은 그대로 둔다. */
    interface Overhead {}

    // ---------------- 블록 ----------------
    private static final BlockState FOUND = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState FLOOR_B = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState STEEL = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState PLINTH = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CLAD = Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState();
    private static final BlockState CLAD_B = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState ROOF = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();   // 회색 콘크리트는 눈이 안 쌓이는 블록(비행기 동체)과 같아서 피함
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
    private static final BlockState MACH = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState MACH_TOP = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState GRILL = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState DARK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState LAMP_CAP = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
    private static final BlockState TANK = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState TANK_BAND = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState TANK_ROOF = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState STACK = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState STACK_TOP = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState BIG_PIPE = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState FLANGE = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState POST = Blocks.ANDESITE_WALL.defaultBlockState();
    static final BlockState BALLAST = Blocks.TUFF.defaultBlockState();
    private static final BlockState WHEEL = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState LOCO_BODY = Blocks.CYAN_TERRACOTTA.defaultBlockState();
    private static final BlockState BOX = Blocks.BROWN_TERRACOTTA.defaultBlockState();
    private static final BlockState BOX_B = Blocks.GRAY_TERRACOTTA.defaultBlockState();
    private static final BlockState CAR_ROOF = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState TANKC = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState TANKC_B = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState LOAD = Blocks.COAL_BLOCK.defaultBlockState();
    private static final BlockState LOAD_B = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState[] BOX_COLORS = {
            Blocks.ORANGE_TERRACOTTA.defaultBlockState(), Blocks.CYAN_TERRACOTTA.defaultBlockState(),
            Blocks.GRAY_TERRACOTTA.defaultBlockState(), Blocks.BROWN_TERRACOTTA.defaultBlockState(),
            Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState()};

    /** 눈을 얹지 않는 블록(철로, 사슬, 등, 가는 배관). */
    static boolean noSnow(BlockState b) {
        return b == CHAIN || Fixtures.isLamp(b) || b == GRILL || b == POST || b == LAMP_CAP || b == Blocks.WATER.defaultBlockState()
                || b == Fixtures.rail(0) || b == Fixtures.rail(1)
                || b == Fixtures.pipeL(0) || b == Fixtures.pipeL(2) || b == Fixtures.pipeM(0) || b == Fixtures.pipeM(2)
                || b == Fixtures.pipeS(0) || b == Fixtures.pipeS(2);
    }

    // ---------------- 구획 채우기 ----------------
    private static final class Ctx {
        CityLayout.Params p;
        long seed;
        int k, ceil, idBase, n;
        SplittableRandom r;
        final ArrayList<Landmarks.Piece> pieces = new ArrayList<>();

        int nextId() { return idBase + (n++); }
    }

    /** 큰길 사이 구획 (ix, jz) 하나를 시설로 채운다(DistrictLayout.buildLot에서 부름). */
    static void fill(CityLayout.Params p, long seed, int k, int ix, int jz, DistrictLayout.Lot lot) {
        int m = DistrictLayout.ROAD_HALF + 2;
        int lineW = DistrictLayout.lineX(seed, k, ix), lineN = DistrictLayout.lineZ(seed, k, jz);
        int lx0 = lineW + m, lx1 = DistrictLayout.lineX(seed, k, ix + 1) - m;
        int lz0 = lineN + m, lz1 = DistrictLayout.lineZ(seed, k, jz + 1) - m;
        if (lx1 - lx0 < 60 || lz1 - lz0 < 60) return;
        Ctx c = new Ctx();
        c.p = p; c.seed = seed; c.k = k;
        c.r = new SplittableRandom(CityLayout.hash(seed, ix, jz, 9700 + 31 * k));
        c.ceil = ceiling(p, seed, k, lx0, lz0, lx1, lz1);
        c.idBase = (int) (CityLayout.hash01(seed, ix, jz, 9701 + k) * 1_000_000) * 64;

        // 고가 배관 랙: 서쪽(남북 길을 따라), 북쪽(동서 길을 따라) 가장자리
        if (c.r.nextDouble() < 0.8) rack(c, 1, lx0, lz0, lz1, lineW);
        if (c.r.nextDouble() < 0.8) rack(c, 0, lz0, lx0 + 6, lx1, lineN);

        int ix0 = lx0 + 8, iz0 = lz0 + 8, ix1 = lx1 - 3, iz1 = lz1 - 3;
        double q = c.r.nextDouble();
        if (q < 0.45) factory(c, ix0, iz0, ix1, iz1);
        else if (q < 0.68) tankFarm(c, ix0, iz0, ix1, iz1);
        else if (q < 0.84) yard(c, ix0, iz0, ix1, iz1);
        else boxes(c, ix0, iz0, ix1, iz1);
        scatter(c, ix0, iz0, ix1, iz1, 3 + c.r.nextInt(6));
        lot.index(c.pieces, lx0 - 16, lz0 - 16, lx1 + 4, lz1 + 4);
    }

    private static int ceiling(CityLayout.Params p, long seed, int k, int x0, int z0, int x1, int z1) {
        if (k + 1 >= p.layers()) return CityLayout.MIN_Y + CityLayout.HEIGHT - 8;
        for (int a : new int[]{x0, (x0 + x1) / 2, x1}) for (int b : new int[]{z0, (z0 + z1) / 2, z1}) {
            if (CityLayout.insideRim(p, seed, k + 1, a, b)) return CityLayout.layerBottom(k + 1) - DistrictLayout.CEILING_MARGIN;
        }
        return CityLayout.MIN_Y + CityLayout.HEIGHT - 8;
    }

    private static double rectDist(int x0, int z0, int x1, int z1, double px, double pz) {
        double dx = Math.max(0, Math.max(x0 - px, px - x1));
        double dz = Math.max(0, Math.max(z0 - pz, pz - z1));
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static boolean deckAt(Ctx c, int x, int z) {
        return CityLayout.baseLayer(c.p, c.seed, c.k, x, z) != null;
    }

    /** 사각형이 비어 있는지: 다른 시설과 겹치지 않고(margin 칸 여유), 탑 광장 밖이고, 판 위에 있음. */
    private static boolean clearRect(Ctx c, int x0, int z0, int x1, int z1, int margin) {
        if (overlapsSite(c.p, c.seed, c.k, x0, z0, x1, z1, 6)) return false;
        if (CityLayout.supportOverlaps(c.p, c.seed, c.k + 1, x0, z0, x1, z1, 4)) return false;   // 위층 판 받침 원기둥
        for (Landmarks.Piece pc : c.pieces) {
            if (x1 >= pc.x0 - margin && x0 <= pc.x1 + margin && z1 >= pc.z0 - margin && z0 <= pc.z1 + margin) return false;
        }
        for (int a : new int[]{CityLayout.towerCoord(x0), CityLayout.towerCoord(x1)}) {
            for (int b : new int[]{CityLayout.towerCoord(z0), CityLayout.towerCoord(z1)}) {
                if (rectDist(x0, z0, x1, z1, a, b) < DistrictLayout.PLAZA_CLEAR) return false;
            }
        }
        int nx = Math.max(2, (x1 - x0) / 24), nz = Math.max(2, (z1 - z0) / 24);
        for (int i = 0; i <= nx; i++) for (int j = 0; j <= nz; j++) {
            if (!deckAt(c, x0 + (x1 - x0) * i / nx, z0 + (z1 - z0) * j / nz)) return false;
        }
        return true;
    }

    /** 사각형 안 판 윗면의 최고 높이 + 1(시설 바닥 높이). 판이 없으면 Integer.MIN_VALUE. */
    /** 사각형 땅 높이의 중앙값 + 1(높은 쪽은 깎고 낮은 쪽은 기초로 메움). */
    private static int baseOf(Ctx c, int x0, int z0, int x1, int z1) {
        int m = DistrictLayout.medianTop(c.p, c.seed, c.k, x0, z0, x1, z1);
        return m == Integer.MIN_VALUE ? m : m + 1;
    }

    /** 사각형이 비어 있지 않으면 긴 쪽과 짧은 쪽을 조금씩 줄여 가며 다시 시도한다. 못 찾으면 null. */
    private static int[] fit(Ctx c, int x0, int z0, int x1, int z1, int margin, int minSize) {
        for (int t = 0; t < 4; t++) {
            if (x1 - x0 + 1 < minSize || z1 - z0 + 1 < minSize) return null;
            if (clearRect(c, x0, z0, x1, z1, margin)) return new int[]{x0, z0, x1, z1};
            int sx = Math.max(2, (x1 - x0) / 8), sz = Math.max(2, (z1 - z0) / 8);
            switch (c.r.nextInt(3)) {
                case 0: x0 += sx; z0 += sz; break;
                case 1: x1 -= sx; z1 -= sz; break;
                default: x0 += sx / 2; x1 -= sx / 2; z0 += sz / 2; z1 -= sz / 2;
            }
        }
        return null;
    }

    // ---------------- 고가 배관 랙 ----------------
    private static boolean rackOk(Ctx c, int axis, int lat0, int a) {
        for (int b : new int[]{lat0, lat0 + 4}) {
            int x = axis == 0 ? a : b, z = axis == 0 ? b : a;
            if (!deckAt(c, x, z) || DistrictLayout.nearGrid(x, z, DistrictLayout.PLAZA_CLEAR)) return false;
            if (overlapsSite(c.p, c.seed, c.k, x, z, x, z, 4)) return false;
            if (CityLayout.supportOverlaps(c.p, c.seed, c.k + 1, x - 2, z - 2, x + 2, z + 2, 2)) return false;
        }
        return true;
    }

    /**
     * 구획 가장자리를 따라가는 배관 랙. axis 1: z로 뻗음(서쪽 가장자리, lat0 = x 시작), axis 0: x로 뻗음(북쪽, lat0 = z 시작).
     * line은 랙 바깥쪽 큰길의 중심선: 군데군데 배관 다리가 그 길을 건너 이웃 구획까지 간다.
     */
    private static void rack(Ctx c, int axis, int lat0, int a0, int a1, int line) {
        int lo = 7 + c.r.nextInt(2), hi = lo + 5 + c.r.nextInt(2);
        int s = Integer.MIN_VALUE, e = 0;
        for (int a = a0; a <= a1 + 4; a += 4) {
            boolean good = a <= a1 && rackOk(c, axis, lat0, a);
            if (good) {
                if (s == Integer.MIN_VALUE) s = a;
                e = a;
                continue;
            }
            if (s != Integer.MIN_VALUE && e - s >= 16) addRack(c, axis, lat0, s, e, lo, hi, a0, a1, line);
            s = Integer.MIN_VALUE;
        }
    }

    private static void addRack(Ctx c, int axis, int lat0, int s, int e, int lo, int hi, int a0, int a1, int line) {
        Rack rk = new Rack();
        rk.axis = axis;
        if (axis == 1) { rk.x0 = lat0; rk.x1 = lat0 + 4; rk.z0 = s; rk.z1 = e; }
        else { rk.z0 = lat0; rk.z1 = lat0 + 4; rk.x0 = s; rk.x1 = e; }
        rk.base = baseOf(c, rk.x0, rk.z0, rk.x1, rk.z1);
        if (rk.base == Integer.MIN_VALUE || rk.base + hi + 4 >= c.ceil) return;
        rk.lo = lo; rk.hi = hi; rk.id = c.nextId();
        c.pieces.add(rk);
        // 길을 건너는 배관 다리
        int far = line - DistrictLayout.ROAD_HALF - 3;
        for (int a = s + 20; a <= e - 4; a += 40) {
            if (a - 2 < a0 + 8 || a + 2 > a1 - 8) continue;
            if (c.r.nextDouble() >= 0.55) continue;
            int fx = axis == 1 ? far : a, fz = axis == 1 ? a : far;
            if (!deckAt(c, fx, fz) || DistrictLayout.nearGrid(fx, fz, DistrictLayout.PLAZA_CLEAR)) continue;
            Rack sp = new Span();
            sp.span = true;
            sp.axis = 1 - axis;
            if (axis == 1) { sp.x0 = far; sp.x1 = lat0 - 1; sp.z0 = a - 2; sp.z1 = a + 2; }
            else { sp.z0 = far; sp.z1 = lat0 - 1; sp.x0 = a - 2; sp.x1 = a + 2; }
            sp.base = rk.base; sp.lo = lo; sp.hi = hi; sp.id = c.nextId();
            if (overlapsSite(c.p, c.seed, c.k, sp.x0, sp.z0, sp.x1, sp.z1, 2)) continue;
            c.pieces.add(sp);
        }
    }

    /** 배관 랙(또는 길을 건너는 배관 다리): 8칸마다 문형 틀, 아래 단에 배관 3줄, 위 단에 굵은 관과 가는 관. */
    static class Rack extends Landmarks.Piece {
        int axis, base, lo, hi, id;
        boolean span;

        int pipeAxis() { return axis == 0 ? 0 : 2; }

        @Override
        public int maxY() { return base + hi + 3; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            int a = axis == 0 ? x : z;                       // 뻗는 방향 좌표
            int b = axis == 0 ? z - z0 : x - x0;             // 가로 0..4
            int s0 = axis == 0 ? x0 : z0, s1 = axis == 0 ? x1 : z1;
            int rel = y - base;
            boolean end = a - s0 <= 1 || s1 - a <= 1;
            boolean frame = span ? (end || Math.floorMod(a - s0, 8) == 4) : Math.floorMod(a, 8) == 0;
            boolean post = span ? end : frame;
            if (post && (b == 0 || b == 4) && rel <= hi) return STEEL;                     // 기둥
            if (frame && (rel == hi || (!span && rel == lo))) return STEEL;                // 가로보
            if (span && (b == 0 || b == 4) && rel == hi) return STEEL;                     // 다리 옆 보
            int seg = Math.floorDiv(a, 8);
            if (!span && rel == lo + 1 && b >= 1 && b <= 3) {                              // 아래 단 배관 3줄
                if (CityLayout.hash01(seed, id, seg, 9511) < 0.05) return null;
                return b == 2 ? Fixtures.pipeM(pipeAxis()) : Fixtures.pipeL(pipeAxis());
            }
            if (rel >= hi + 1 && rel <= hi + 3) {                                          // 위 단
                if (!span && CityLayout.hash01(seed, id, seg, 9512) < 0.06) return null;   // 끊어진 구간
                int dy = rel - (hi + 2), db = b - 2, d2 = db * db + dy * dy;
                if (d2 <= 1) return BIG_PIPE;
                if (Math.floorMod(a, 7) == 3 && d2 <= 2) return FLANGE;
                if (rel == hi + 1 && (b == 0 || b == 4)) return Fixtures.pipeS(pipeAxis());
            }
            return null;
        }
    }

    /** 길을 건너는 배관 다리(도로 위를 지나감). */
    static final class Span extends Rack implements Overhead {}

    // ---------------- 공장 ----------------
    private static void factory(Ctx c, int x0, int z0, int x1, int z1) {
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        int axis = w >= d ? 0 : 1;
        int L = axis == 0 ? w : d, S = axis == 0 ? d : w;
        int n = S >= 160 ? 3 : S >= 90 ? 2 : 1;
        int gap = 12 + c.r.nextInt(8);
        int hw = (S - gap * (n - 1)) / n;
        int off = 0;
        for (int i = 0; i < n; i++) {
            int width = Math.max(20, hw - c.r.nextInt(8));
            int len = Math.min(L, Math.max(30, (int) (L * (0.55 + 0.45 * c.r.nextDouble()))));
            int a0 = c.r.nextInt(L - len + 1);
            int s0 = off + c.r.nextInt(Math.max(1, hw - width + 1));
            off += hw + gap;
            int[] rc = axis == 0 ? new int[]{x0 + a0, z0 + s0, x0 + a0 + len - 1, z0 + s0 + width - 1}
                    : new int[]{x0 + s0, z0 + a0, x0 + s0 + width - 1, z0 + a0 + len - 1};
            hall(c, rc, axis, 14 + c.r.nextInt(16));
        }
        if (c.r.nextDouble() < 0.65) {
            for (int t = 0; t < 10; t++) {
                if (stack(c, x0 + 5 + c.r.nextInt(Math.max(1, w - 10)), z0 + 5 + c.r.nextInt(Math.max(1, d - 10)))) break;
            }
        }
    }

    private static void hall(Ctx c, int[] rc, int axis, int H) {
        int[] f = fit(c, rc[0], rc[1], rc[2], rc[3], 2, 16);
        if (f == null) return;
        int base = baseOf(c, f[0], f[1], f[2], f[3]);
        if (base == Integer.MIN_VALUE) return;
        H = Math.min(H, c.ceil - base - Hall.TOOTH_H - 4);
        if (H < 10) return;
        Hall h = new Hall();
        h.x0 = f[0]; h.z0 = f[1]; h.x1 = f[2]; h.z1 = f[3];
        h.axis = axis; h.base = base; h.H = H; h.id = c.nextId();
        h.dmg = 0.1 + 0.35 * c.r.nextDouble();
        h.crane = 4 + 16 * c.r.nextInt(Math.max(1, (h.len() - 8) / 16));
        h.hookB = h.wid() / 2 + 3;
        c.pieces.add(h);
    }

    /**
     * 공장 홀: 콘크리트 하부벽 위에 금속 외벽, 높은 띠창, 톱날 지붕(채광 유리면), 8칸마다 철골 기둥과 지붕 트러스.
     * 안에는 천장 크레인(주행 보, 거더, 갈고리), 매달린 등(대부분 꺼짐), 기계 줄. 긴 벽과 짧은 벽 가운데에 출입구.
     */
    static final class Hall extends Landmarks.Piece {
        @Override
        int floorAt(int x, int z) { return base; }

        static final int TOOTH = 12, TOOTH_H = 4;
        int base, H, axis, id, crane, hookB;
        double dmg;

        int len() { return axis == 0 ? x1 - x0 + 1 : z1 - z0 + 1; }

        int wid() { return axis == 0 ? z1 - z0 + 1 : x1 - x0 + 1; }

        @Override
        public int maxY() { return base + H + TOOTH_H; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            if (y < base) return FOUND;
            int a = axis == 0 ? x - x0 : z - z0, b = axis == 0 ? z - z0 : x - x0;
            int L = len(), W = wid();
            if (y == base) return CityLayout.hash01(seed, x, z, 9501) < 0.12 ? FLOOR_B : FLOOR;
            int rel = y - base;
            boolean endW = a == 0 || a == L - 1, sideW = b == 0 || b == W - 1;
            int t = Math.floorMod(a, TOOTH);
            boolean glassCol = t == 0 && !endW;
            int top = glassCol ? H + TOOTH_H : H + (t * TOOTH_H) / (TOOTH - 1);
            if (rel > top) return null;
            if (endW || sideW) return wall(seed, x, y, z, a, b, L, W, rel, endW, sideW);
            if (rel == top) {
                if (CityLayout.noise(seed, x, z, 7.0, 9502 + (id & 255)) > 1.0 - 0.5 * dmg) return null;   // 무너진 지붕
                return ROOF;
            }
            if (glassCol && rel > H) return CityLayout.hash01(seed, x, y * 31 + z, 9503) < dmg * 0.6 ? null : GLASS;   // 채광창
            if (rel == H && Math.floorMod(a, 8) == 0) return STEEL;                                  // 지붕 트러스
            if (W >= 28 && b == W / 2 && Math.floorMod(a, 16) == 0 && rel < H) return STEEL;        // 가운데 줄 기둥
            int cy = H - 4;
            if (W >= 12) {                                                                           // 천장 크레인
                if (rel == cy && (b == 2 || b == W - 3)) return STEEL;
                if (rel == cy && (b == 1 || b == W - 2) && Math.floorMod(a, 8) == 0) return STEEL;
                if (rel == cy + 1 && Math.abs(a - crane) <= 1 && b >= 2 && b <= W - 3) return STEEL;
                if (a == crane && b == hookB && rel <= cy && rel >= cy - 5) return rel == cy - 5 ? MACH : CHAIN;
            }
            if (Math.floorMod(a, 16) == 8 && Math.floorMod(b, 12) == 6 && b < W - 3) {             // 매달린 등
                if (rel == H - 1) return CHAIN;
                if (rel == H - 2) return pendant(CityLayout.hash01(seed, x, z, 9504 + (id & 1023)) < 0.25 * (1 - dmg));
            }
            if (b >= 4 && b <= W - 5 && a >= 4 && a <= L - 5 && rel <= 6) {                         // 기계 줄
                int ca = Math.floorDiv(a, 8), cb = (b - 4) / 7, pa = Math.floorMod(a, 8), pb = (b - 4) % 7;
                if (pa >= 2 && pa <= 6 && pb >= 1 && pb <= 4 && 4 + cb * 7 + 4 <= W - 5
                        && CityLayout.hash01(seed, id + ca * 31, cb, 9505) < 0.55) {
                    int mh = 2 + CityLayout.rand(seed, id + ca * 31, cb, 9506, 4);
                    if (rel < mh) {
                        if (pa == 4 && rel == 1) return GRILL;
                        if ((pb == 1 || pb == 4) && rel == mh - 1) return DARK;
                        return MACH;
                    }
                    if (rel == mh) return MACH_TOP;
                }
            }
            if (rel == 1 && (b == 1 || b == W - 2) && Math.abs(a - L / 2) > 4 && a > 1 && a < L - 2
                    && DistrictLayout.lootSpot(seed, x, z, 0.012)) return Fixtures.barrel();      // 벽가의 전리품 통
            return null;
        }

        private BlockState wall(long seed, int x, int y, int z, int a, int b, int L, int W, int rel, boolean endW, boolean sideW) {
            boolean col = (endW && sideW) || (sideW && Math.floorMod(a, 8) == 0) || (endW && Math.floorMod(b, 8) == 0);
            if (col) return STEEL;
            if (sideW && Math.abs(a - L / 2) <= 3 && rel <= 8) return null;                         // 옆문
            if (endW && Math.abs(b - W / 2) <= 4 && rel <= 10) {                                    // 셔터 문(반쯤 열림)
                int open = 4 + CityLayout.rand(seed, id, a == 0 ? 0 : 1, 9507, 7);
                return rel <= open ? null : CLAD_B;
            }
            if (rel <= 4) return PLINTH;
            int panel = sideW ? Math.floorDiv(a, 8) : Math.floorDiv(b, 8);
            int face = sideW ? (b == 0 ? 0 : 1) : (a == 0 ? 2 : 3);
            if (sideW && rel >= H - 5 && rel <= H - 3) {                                            // 높은 띠창
                return CityLayout.hash01(seed, x * 7 + y, z, 9508) < 0.25 + 0.5 * dmg ? null : GLASS;
            }
            if (CityLayout.hash01(seed, id + panel * 131 + face * 7, rel / 4, 9509) < dmg * 0.55) return null;   // 떨어져 나간 벽판
            return CityLayout.hash01(seed, id + panel, face, 9510) < 0.3 ? CLAD_B : CLAD;
        }
    }

    // ---------------- 굴뚝 ----------------
    private static boolean stack(Ctx c, int cx, int cz) {
        if (!clearRect(c, cx - 4, cz - 4, cx + 4, cz + 4, 2)) return false;
        int base = baseOf(c, cx - 4, cz - 4, cx + 4, cz + 4);
        if (base == Integer.MIN_VALUE) return false;
        int h = Math.min(40 + c.r.nextInt(50), c.ceil - base - 2);
        if (h < 20) return false;
        Stack s = new Stack();
        s.x0 = cx - 4; s.z0 = cz - 4; s.x1 = cx + 4; s.z1 = cz + 4;
        s.cx = cx; s.cz = cz; s.base = base; s.h = h;
        c.pieces.add(s);
        return true;
    }

    /** 굴뚝: 네모난 받침 위로 위로 갈수록 가늘어지는 속 빈 원통, 꼭대기는 그을음으로 검다. */
    static final class Stack extends Landmarks.Piece {
        @Override
        int floorAt(int x, int z) { return base; }

        int cx, cz, h, base;

        @Override
        public int maxY() { return base + h; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            if (y < base) return FOUND;
            int rel = y - base;
            if (rel <= 2) return PLINTH;
            if (rel > h) return null;
            int dx = x - cx, dz = z - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            double R = 3.6 - 1.2 * rel / (double) h;
            if (d > R + 0.3 || d < R - 1.3) return null;
            if (rel >= h - 3) return STACK_TOP;
            return Math.floorMod(rel, 12) == 0 ? TANK_BAND : STACK;
        }
    }

    // ---------------- 탱크 ----------------
    private static Tank tank(Ctx c, int cx, int cz, int r, int h) {
        if (!clearRect(c, cx - r, cz - r, cx + r, cz + r, 1)) return null;
        int base = baseOf(c, cx - r, cz - r, cx + r, cz + r);
        if (base == Integer.MIN_VALUE) return null;
        h = Math.min(h, c.ceil - base - r / 3 - 4);
        if (h < 5) return null;
        Tank t = new Tank();
        t.x0 = cx - r; t.z0 = cz - r; t.x1 = cx + r; t.z1 = cz + r;
        t.cx = cx; t.cz = cz; t.r = r; t.h = h; t.base = base; t.door = c.r.nextInt(4); t.id = c.nextId() & 1023;
        c.pieces.add(t);
        return t;
    }

    /** 원통형 저장 탱크: 띠 무늬 벽, 낮은 돔 지붕, 한쪽에 드나드는 문, 군데군데 녹슬어 뚫린 자리. */
    static final class Tank extends Landmarks.Piece {
        @Override
        int floorAt(int x, int z) { return base; }

        int cx, cz, r, h, base, door, id;

        @Override
        public int maxY() { return base + h + 2 + r / 3; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            int dx = x - cx, dz = z - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > r + 0.5) return null;
            if (y < base) return FOUND;
            int rel = y - base;
            if (rel == 0) return FLOOR_B;
            double f = d / (r + 0.5);
            int roofY = h + 1 + (int) Math.round((r / 3.0) * (1 - f * f));
            if (rel > roofY) return null;
            if (d > r - 0.9 && rel <= h) {
                if (rel <= 3 && isDoor(dx, dz)) return null;
                if (CityLayout.noise(seed, Math.atan2(dz, dx) * r, rel, 4.0, 9513 + id) > 0.93) return null;   // 녹슬어 뚫림
                return Math.floorMod(rel, 6) == 0 ? TANK_BAND : TANK;
            }
            return rel == roofY ? TANK_ROOF : null;
        }

        private boolean isDoor(int dx, int dz) {
            switch (door) {
                case 0: return dz > 0 && Math.abs(dx) <= 1;
                case 1: return dz < 0 && Math.abs(dx) <= 1;
                case 2: return dx > 0 && Math.abs(dz) <= 1;
                default: return dx < 0 && Math.abs(dz) <= 1;
            }
        }
    }

    private static void tankFarm(Ctx c, int x0, int z0, int x1, int z1) {
        int r = 6 + c.r.nextInt(5);
        int step = 2 * r + 7 + c.r.nextInt(4);
        int pipeH = 3 + c.r.nextInt(3);
        for (int cz = z0 + r + 1; cz + r <= z1; cz += step) {
            Tank prev = null;
            for (int cx = x0 + r + 1; cx + r <= x1; cx += step) {
                Tank t = c.r.nextDouble() < 0.85 ? tank(c, cx, cz, r, 10 + c.r.nextInt(14)) : null;
                if (t != null && prev != null && c.r.nextDouble() < 0.75) {
                    int y = Math.max(prev.base, t.base) + pipeH;
                    if (y < Math.min(prev.base + prev.h, t.base + t.h)) pipeRun(c, prev.cx + r + 1, cz, t.cx - r - 1, cz, y);
                }
                prev = t;
            }
        }
    }

    private static void pipeRun(Ctx c, int x0, int z0, int x1, int z1, int y) {
        if (x1 < x0 || z1 < z0 || !clearRect(c, x0, z0, x1, z1, 0)) return;
        PipeRun pr = new PipeRun();
        pr.x0 = x0; pr.z0 = z0; pr.x1 = x1; pr.z1 = z1;
        pr.axis = z0 == z1 ? 0 : 1; pr.y = y;
        c.pieces.add(pr);
    }

    /** 탱크와 탱크를 잇는 배관(6칸마다 받침 기둥). */
    static final class PipeRun extends Landmarks.Piece {
        int axis, y;

        @Override
        public int maxY() { return y; }

        @Override
        public BlockState block(long seed, int x, int yy, int z, int deckTop) {
            if (!contains(x, z) || yy <= deckTop || yy > y) return null;
            if (yy == y) return Fixtures.pipeL(axis == 0 ? 0 : 2);
            return Math.floorMod(axis == 0 ? x : z, 6) == 0 ? POST : null;
        }
    }

    private static void scatter(Ctx c, int x0, int z0, int x1, int z1, int n) {
        for (int i = 0; i < n * 3 && n > 0; i++) {
            int cx = x0 + 6 + c.r.nextInt(Math.max(1, x1 - x0 - 12)), cz = z0 + 6 + c.r.nextInt(Math.max(1, z1 - z0 - 12));
            boolean ok = c.r.nextDouble() < 0.85 ? tank(c, cx, cz, 3 + c.r.nextInt(3), 6 + c.r.nextInt(8)) != null : stack(c, cx, cz);
            if (ok) n--;
        }
    }

    // ---------------- 화물 야적장, 화물열차 ----------------
    static final int CAR = 10;   // 차량 9칸 + 연결기 1칸
    static final int LOCO = 0, BOXCAR = 1, TANKCAR = 2, GONDOLA = 3, FLATCAR = 4, TENDER = 5;
    private static final BlockState BOILER = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState SMOKEBOX = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState BRASS = Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private static final BlockState BUFFER = Blocks.RED_TERRACOTTA.defaultBlockState();

    private static void yard(Ctx c, int x0, int z0, int x1, int z1) {
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        int axis = w >= d ? 0 : 1;
        int S = axis == 0 ? d : w;
        int nt = Math.max(2, Math.min(Math.min(9, 3 + c.r.nextInt(6)), (S - 4) / 5));
        int band = 5 * nt + 2;
        int[] rc = axis == 0 ? new int[]{x0, z0, x1, z0 + band - 1} : new int[]{x0, z0, x0 + band - 1, z1};
        int[] f = fit(c, rc[0], rc[1], rc[2], rc[3], 2, Math.min(band, 30));
        if (f == null) return;
        Yard y = new Yard();
        y.x0 = f[0]; y.z0 = f[1]; y.x1 = f[2]; y.z1 = f[3];
        int wid = axis == 0 ? y.z1 - y.z0 + 1 : y.x1 - y.x0 + 1;
        y.nt = Math.max(1, (wid - 2) / 5);
        y.axis = axis; y.id = c.nextId();
        y.base = baseOf(c, y.x0, y.z0, y.x1, y.z1);
        if (y.base == Integer.MIN_VALUE) return;
        c.pieces.add(y);
        // 남은 띠: 낮은 화물 창고
        int rest = S - band - 10;
        if (rest >= 24) {
            int[] hr = axis == 0 ? new int[]{x0 + 10, z0 + band + 8, x1 - 10, Math.min(z1, z0 + band + 8 + 40)}
                    : new int[]{x0 + band + 8, z0 + 10, Math.min(x1, x0 + band + 8 + 40), z1 - 10};
            hall(c, hr, axis, 10 + c.r.nextInt(4));
        }
    }

    /** 화물 야적장: 자갈 바닥에 나란한 철로 여러 줄과 멈춰 선 화차들, 가장자리에 조명탑. */
    static final class Yard extends Landmarks.Piece {
        @Override
        int floorAt(int x, int z) { return base; }

        int base, id, axis, nt;

        @Override
        public int maxY() { return base + 13; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            if (y < base) return FOUND;
            if (y == base) return BALLAST;
            int a = axis == 0 ? x - x0 : z - z0, b = axis == 0 ? z - z0 : x - x0;
            int L = axis == 0 ? x1 - x0 + 1 : z1 - z0 + 1;
            int rel = y - base;
            if (b == 0 && Math.floorMod(a, 32) == 16) {                                // 조명탑(대부분 꺼짐)
                if (rel <= 11) return POST;
                if (rel == 12) return Fixtures.floodLight(CityLayout.hash01(seed, id, a, 9514) < 0.3);
                if (rel == 13) return LAMP_CAP;
                return null;
            }
            for (int t = 0; t < nt; t++) {
                int cl = b - (3 + 5 * t);
                if (cl < -1 || cl > 1) continue;
                int key = id * 16 + t;
                int[] s = trainSlot(seed, key, a, 2, L - 2, false);
                if (s != null) {
                    BlockState cb = carBlock(seed, key, s, cl, rel, 0.2);   // 야적장: 기관차가 붙은 열차는 드묾
                    if (cb != null) return cb;
                }
                return rel == 1 && cl == 0 ? Fixtures.rail(axis == 0 ? 0 : 1) : null;
            }
            return null;
        }
    }

    /**
     * along(lo 이상 hi 미만)이 열차 안이면 {열차 번호, 차량 번호, 차량 안 위치 0..9, 차량 수}, 아니면 null.
     * single이면 이 구간에 열차가 많아야 하나.
     */
    static int[] trainSlot(long seed, int key, int along, int lo, int hi, boolean single) {
        if (along < lo || along >= hi) return null;
        if (single) {
            if (CityLayout.hash01(seed, key, 0, 9520) >= 0.12) return null;              // 큰길: 드물게, 대신 긴 열차
            int n = 9 + CityLayout.rand(seed, key, 1, 9521, 14);
            if (n * CAR > hi - lo) n = (hi - lo) / CAR;
            if (n < 2) return null;
            int s = lo + CityLayout.rand(seed, key, 2, 9522, hi - lo - n * CAR + 1);
            return slotIn(along, s, n, 0);
        }
        if (CityLayout.hash01(seed, key, 0, 9527) < 0.35) return null;                // 야적장: 빈 선로도 많다
        int s = lo + CityLayout.rand(seed, key, 3, 9523, 20);
        for (int tn = 0; tn < 24 && s < hi && s <= along; tn++) {
            int n = Math.min(2 + CityLayout.rand(seed, key, 10 + tn, 9524, 10), (hi - s) / CAR);
            if (n < 1) return null;
            if (along < s + n * CAR) {
                return CityLayout.hash01(seed, key, 40 + tn, 9525) < 0.45 ? slotIn(along, s, n, tn) : null;
            }
            s += n * CAR + 4 + CityLayout.rand(seed, key, 70 + tn, 9526, 30);
        }
        return null;
    }

    private static int[] slotIn(int along, int s, int n, int tn) {
        int d = along - s;
        if (d < 0 || d >= n * CAR) return null;
        return new int[]{tn, d / CAR, d % CAR, n};
    }

    /**
     * 화차 한 칸의 블록. s = trainSlot 결과, cl = 선로 중심에서의 가로 거리(-1..1), rel = 선로 높이(1)부터.
     * 증기 기관차(+ 석탄차), 유개 화차(문이 열린 것도 있음), 탱크 화차, 무개 화차(석탄/돌 실음), 평판 화차(컨테이너).
     */
    static BlockState carBlock(long seed, int key, int[] s, int cl, int rel, double locoChance) {
        int p = s[2];
        if (p == CAR - 1) return rel == 2 && cl == 0 && s[1] < s[3] - 1 ? STEEL : null;   // 연결기
        boolean loco0 = CityLayout.hash01(seed, key, s[0], 9531) < locoChance;
        if (s[1] == 0 && loco0) return locomotive(p, cl, rel);
        if (rel == 1) return cl != 0 && (p == 1 || p == 2 || p == 6 || p == 7) ? WHEEL : null;
        if (rel == 2) return STEEL;
        int type = s[1] == 1 && loco0 && s[3] > 1 ? TENDER
                : 1 + CityLayout.rand(seed, key * 31 + s[0], s[1], 9530, 4);
        int var = CityLayout.rand(seed, key * 17 + s[0], s[1], 9532, 4);
        boolean edge = cl != 0 || p == 0 || p == CAR - 2;
        switch (type) {
            case TENDER:                                                                   // 석탄차: 낮은 벽 안에 석탄 더미
                if (rel > 5) return null;
                if (edge) return rel == 5 ? (cl != 0 && p % 2 == 0 ? STEEL : null) : LOCO_BODY;
                if (rel == 3) return LOAD;
                return rel == 4 && cl == 0 && p >= 2 && p <= 6 ? LOAD : null;
            case BOXCAR:
                if (rel == 6) return CAR_ROOF;
                if (rel > 6) return null;
                if (!edge) return rel == 3 && p == 4 && CityLayout.hash01(seed, key * 31 + s[0], s[1], 9534) < 0.3 ? Fixtures.barrel() : null;   // 짐칸 안 통
                if (cl != 0 && p >= 3 && p <= 5 && var < 2) return null;                  // 열린 문
                return var % 2 == 0 ? BOX : BOX_B;
            case TANKCAR:
                if (rel == 6) return p == 4 && cl == 0 ? STEEL : null;
                if (rel > 6) return null;
                BlockState tc = var < 3 ? TANKC : TANKC_B;
                if (p == 0 || p == CAR - 2) return cl == 0 && rel == 4 ? tc : null;
                return cl == 0 || rel == 4 ? tc : null;
            case GONDOLA:
                if (rel > 4) return null;
                if (edge) return CLAD_B;
                return rel == 3 && var < 3 ? (var == 0 ? LOAD_B : LOAD) : null;
            default:
                if (rel <= 5 && var < 2 && p >= 1 && p <= 7) return BOX_COLORS[CityLayout.rand(seed, key + s[1], s[0], 9533, BOX_COLORS.length)];
                return null;
        }
    }

    /**
     * 증기 기관차(앞 p 0 → 뒤 p 8, 폭 3): 앞 배장기(철창)와 붉은 완충 보, 전조등, 검은 연실과 둥근 보일러(청동 띠),
     * 굴뚝·증기 돔, 큰 동륜 세 쌍(2칸 높이)과 앞뒤 작은 바퀴, 지붕이 보일러 위까지 나온 운전실(앞·옆·뒤 창, 옆 출입구).
     */
    private static BlockState locomotive(int p, int cl, int rel) {
        boolean side = cl != 0;
        if (rel == 1) {
            if (p == 0) return GRILL;                                                      // 배장기
            if (side && (p == 1 || p == 3 || p == 4 || p == 5 || p == 7)) return WHEEL;
            return null;
        }
        if (rel == 2) {
            if (p == 0) return BUFFER;
            if (side && p >= 3 && p <= 5) return WHEEL;                                   // 큰 동륜
            return STEEL;
        }
        if (p == 0) return cl == 0 && rel == 3 ? STEEL : cl == 0 && rel == 4 ? Fixtures.headlight() : null;
        if (p <= 5) {                                                                      // 보일러
            if (rel == 3 || rel == 4) {
                if (p == 1) return cl == 0 && rel == 4 ? BRASS : SMOKEBOX;
                return p == 3 && side ? BRASS : BOILER;
            }
            if (rel == 5) {
                if (side) return null;
                return p == 1 ? SMOKEBOX : p == 3 ? BRASS : BOILER;
            }
            if (cl == 0 && p == 2 && (rel == 6 || rel == 7)) return rel == 7 ? SMOKEBOX : BOILER;   // 굴뚝
            if (cl == 0 && p == 4 && rel == 6) return BRASS;                                         // 증기 돔
            if (p == 5 && rel == 7) return CAR_ROOF;                                                 // 운전실 지붕 차양
            return null;
        }
        // 운전실(p 6..8)
        if (rel == 7) return CAR_ROOF;
        if (rel > 7) return null;
        if (p == 6) {                                                                      // 앞벽: 가운데는 보일러 뒤판
            if (cl == 0) return rel <= 4 ? BOILER : rel == 5 ? GLASS : LOCO_BODY;
            return rel == 5 ? GLASS : LOCO_BODY;
        }
        if (p == 8) return rel == 5 && cl == 0 ? GLASS : LOCO_BODY;                       // 뒷벽
        if (!side) return null;                                                            // 안(서 있을 수 있음)
        if (p == 7 && (rel == 3 || rel == 4)) return null;                                // 옆 출입구
        return rel == 5 ? GLASS : LOCO_BODY;
    }

    // ---------------- 큰길 위 철로 ----------------
    /** 이 큰길(축 0 남북 길, 1 동서 길)에 복선 철로가 깔려 있는지. */
    static boolean railLine(long seed, int k, int lineIdx, int axis) {
        return CityLayout.hash01(seed, lineIdx, axis, 9600 + k) < 0.4;
    }

    /**
     * 큰길 위 철로 컬럼(도로 연석 안쪽). onNs: 남북 길(철로가 z로 뻗음). lat: 길 중심선에서의 가로 거리(부호 있음),
     * 선로 두 줄은 lat -2와 +2. seg: 이 길이 지나는 구획 번호(열차는 교차로 사이 구간마다 하나 있을 수 있음).
     */
    static Landmarks.Struct railCol(CityLayout.Params p, long seed, int k, boolean onNs, int lineIdx, int lat, int x, int z, int seg,
                                    int deckTop, Landmarks.Struct over) {
        int along = onNs ? z : x;
        RailCol rc = new RailCol();
        rc.p = p;
        rc.k = k;
        rc.base = deckTop;
        rc.up = -1;
        if (lat != 0 && Math.abs(lat) <= 3) {
            // 선로 중심 줄의 앞뒤 6칸 판 높이로 이 칸의 선로 높이(좁게 파인 균열은 메워 다리처럼)와 오르막 방향을 정한다
            int tc = lat < 0 ? -2 : 2;
            int cx = onNs ? x - lat + tc : 0, cz = onNs ? 0 : z - lat + tc;
            int[] raw = new int[13];
            for (int d = -6; d <= 6; d++) {
                CityLayout.Layer l = onNs ? CityLayout.baseLayer(p, seed, k, cx, along + d) : CityLayout.baseLayer(p, seed, k, along + d, cz);
                raw[d + 6] = l != null ? l.top() : Integer.MIN_VALUE;
            }
            int e0 = railEff(raw, 0), en = railEff(raw, 1), ep = railEff(raw, -1);
            if (e0 != Integer.MIN_VALUE) {
                rc.base = Math.max(deckTop, e0);
                int dir = onNs ? 2 : 0;
                if (en == rc.base + 1) rc.up = dir;
                else if (ep == rc.base + 1) rc.up = dir + 1;
            }
        }
        rc.axis = onNs ? 1 : 0;
        rc.lat = lat;
        rc.along = along;
        rc.top = deckTop;
        rc.over = over;
        int half = DistrictLayout.ROAD_HALF + 4;
        if (onNs) {
            rc.lo = DistrictLayout.lineZ(seed, k, seg) + half;
            rc.hi = DistrictLayout.lineZ(seed, k, seg + 1) - half;
        } else {
            rc.lo = DistrictLayout.lineX(seed, k, seg) + half;
            rc.hi = DistrictLayout.lineX(seed, k, seg + 1) - half;
        }
        rc.key = (int) (CityLayout.hash(seed, lineIdx, seg, 9601 + 17 * k + (onNs ? 0 : 7)) >>> 34);
        return rc;
    }

    /**
     * 선로 높이(둑): 앞뒤 5칸 안의 판 높이에서 거리만큼 뺀 값 중 가장 큰 것. 좁은 균열은 메워지고, 5칸 이하 턱은
     * 1:1 비탈 둑이 되어 이웃 선로와 높이 차가 1 이하로 이어진다(오르막 철로로 넘어감). 그보다 큰 단층은 끊긴 채 남는다.
     * 판 높이만 본다(column()을 부르면 이웃 꾸미기 → 눈 → 철로 → 이웃 … 으로 끝없이 돈다).
     */
    private static int railEff(int[] raw, int i) {
        int r = raw[i + 6];
        if (r == Integer.MIN_VALUE) return r;
        int e = r;
        for (int d = -5; d <= 5; d++) {
            int v = raw[i + d + 6];
            if (v != Integer.MIN_VALUE) e = Math.max(e, v - Math.abs(d));
        }
        return e;
    }

    static final class RailCol implements Landmarks.Struct {
        int axis, lat, along, lo, hi, key, top, k, base, up;
        CityLayout.Params p;
        Landmarks.Struct over;

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (over != null) {
                BlockState s = over.block(seed, x, y, z, deckTop);
                if (s != null) return s;
            }
            if (y > deckTop && y <= base) return BALLAST;                       // 균열을 메운 둑
            int rel = y - base;
            if (rel < 1 || rel > 7 || lat == 0) return null;
            int t = lat < 0 ? 0 : 1, cl = lat - (t == 0 ? -2 : 2);
            if (cl < -1 || cl > 1) return null;
            int[] s = trainSlot(seed, key * 2 + t, along, lo, hi, true);
            if (s != null) {
                BlockState cb = carBlock(seed, key * 2 + t, s, cl, rel, 0.75);
                if (cb != null) return cb;
            }
            if (rel != 1 || cl != 0) return null;
            return up >= 0 ? Fixtures.railUp(up) : Fixtures.rail(axis);       // 한 칸 높은 쪽으로 오르는 철로
        }

        @Override
        public int maxY() { return Math.max(base + 7, over != null ? over.maxY() : base); }
    }

    // ---------------- 랜드마크: 발전소, 사물함 묘지, 기차역 ----------------
    static final int POWER = 1, LOCKERS = 2, STATION = 3, MUSEUM = 4, AQUARIUM = 5, DOCK = 6, CORE = 7;
    static final int CELL = CityLayout.PILLAR_SPACING;   // 탑 격자 칸(사원/공군 기지와 같은 방식으로 칸 한가운데에 놓임)

    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState MONO = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState BENCH = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();

    /** 시설층 랜드마크 하나. 발전소는 부품(냉각탑, 터빈 홀, 굴뚝, 배관 랙)을 모은 것. */
    static class FacSite implements Landmarks.Struct {
        int type, cx, cz, x0, z0, x1, z1, base, ceil, id, coreH;
        boolean ux = true;                                   // 지역 좌표 u(긴 쪽)가 x 방향인지
        Landmarks.Piece[] parts = new Landmarks.Piece[0];

        boolean contains(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }

        int lu(int x, int z) { return ux ? x - cx : z - cz; }

        int lv(int x, int z) { return ux ? z - cz : x - cx; }

        @Override
        public int maxY() {
            int h;
            switch (type) {
                case POWER: h = 140; break;
                case STATION: case MUSEUM: h = 40; break;
                case AQUARIUM: h = 24; break;
                case DOCK: h = 30; break;
                case CORE: h = coreH; break;
                default: h = 16;
            }
            return Math.min(ceil, base + h);
        }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (y <= deckTop || !contains(x, z)) return null;
            for (Landmarks.Piece pc : parts) {
                if (pc.contains(x, z)) {
                    BlockState s = pc.block(seed, x, y, z, deckTop);
                    if (s != null) return s;
                }
            }
            if (y < base) return FOUND;
            switch (type) {
                case LOCKERS: return lockers(seed, x, y, z);
                case MUSEUM: return museum(seed, this, x, y, z);
                case AQUARIUM: return aquarium(seed, this, x, y, z);
                case DOCK: return dock(seed, this, x, y, z);
                case CORE: return core(seed, this, x, y, z);
                default:
                    if (y == base) return Math.floorMod(x, 12) == 0 || Math.floorMod(z, 12) == 0 ? FLOOR_B : FLOOR;   // 발전소 마당
                    return null;
            }
        }

        /** 사물함 묘지: 십자 통로로 나뉜 네 구역에 사물함이 묘비처럼 줄지어 서 있다. 가운데에 검은 기념비. */
        private BlockState lockers(long seed, int x, int y, int z) {
            int u = x - cx, v = z - cz, rel = y - base;
            if (rel == 0) return Math.floorMod(u, 10) == 0 || Math.floorMod(v, 10) == 0 ? FLOOR_B : TANK;
            int au = Math.abs(u), av = Math.abs(v);
            if (au <= 1 && av <= 4) return rel <= 14 ? MONO : null;                     // 기념비
            if (au <= 5 || av <= 5) {                                                   // 통로와 가로등
                if ((au == 5 || av == 5) && Math.floorMod(au == 5 ? v : u, 12) == 6 && au + av > 12) {
                    if (rel <= 5) return POST;
                    if (rel == 6) return Fixtures.streetLamp(CityLayout.hash01(seed, x, z, 9551) < 0.3);
                    if (rel == 7) return LAMP_CAP;
                }
                return null;
            }
            if (au > (x1 - x0) / 2 - 3 || av > (z1 - z0) / 2 - 3) return null;
            if (Math.floorMod(u, 4) != 0) return null;
            int slot = Math.floorDiv(v, 2), pv = Math.floorMod(v, 2);
            double q = CityLayout.hash01(seed, id + u * 31, slot, 9552);
            if (q < 0.12) return null;                                                  // 빈 자리
            if (q < 0.2) return rel == 1 ? TANK_BAND : null;                            // 쓰러진 사물함(두 칸 길이로 누움)
            if (pv != 0) return null;
            if (rel == 1 && q > 0.94) return Fixtures.barrel();                         // 유품이 든 사물함
            if (rel <= 2) return TANK;
            return rel == 3 ? LAMP_CAP : null;
        }
    }

    /** 기차역: 철로가 깔린 큰길에 걸쳐 선다(도로와 선로, 열차는 그대로 지나감). */
    static final class Station extends FacSite implements Overhead {
        int axis, line, side, len;   // axis 1: 철로가 z로 뻗음(남북 길, line = 그 x), 0: x로 뻗음. side: 역사가 있는 쪽(±1)

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (y <= deckTop || !contains(x, z)) return null;
            int lat = side * (axis == 1 ? x - line : z - line);
            int a = axis == 1 ? z - cz : x - cx;
            int al = Math.abs(lat), aa = Math.abs(a);
            int rel = y - base;
            if (al <= 14 && aa <= len) {
                if (al >= 6 && y <= base) return y == base ? (al == 6 ? WHITE : FLOOR) : FOUND;   // 승강장(끝줄은 흰 선)
                if (al == 14 && lat > 0 && rel >= 1 && rel <= 2) return POST;                   // 건너편 울타리
                if (rel == 12) return al <= 3 && Math.floorMod(a, 12) >= 5 && Math.floorMod(a, 12) <= 7 ? GLASS : ROOF;   // 지붕
                if (al == 10 && Math.floorMod(a, 12) == 0 && rel >= 1 && rel < 12) return STEEL;
                if (al == 9 && Math.floorMod(a, 12) == 6) {
                    if (rel == 11) return CHAIN;
                    if (rel == 10) return pendant(CityLayout.hash01(seed, x, z, 9561) < 0.35);
                }
                if (al >= 7 && al <= 12 && aa <= len - 6 && Math.floorMod(a, 12) >= 2 && Math.floorMod(a, 12) <= 4
                        && (al == 8 || al == 12) && rel == 1) return BENCH;                   // 승강장 벤치
                return null;
            }
            if (lat > -15 || lat < -44 || aa > 40) return null;
            // 역사
            if (y < base) return FOUND;
            if (y == base) return Math.floorMod(lat + a, 4) == 0 ? FLOOR_B : FLOOR;
            int H = 18;
            boolean tower = lat <= -38 && aa <= 3;
            if (tower) {                                                                     // 시계탑
                if (rel > 36) return null;
                boolean tw = lat == -44 || lat == -38 || aa == 3;
                if (!tw) return rel == 36 ? ROOF : null;
                if ((lat == -44 && rel <= 7 || lat == -38 && rel <= 4) && aa <= 1) return null;   // 정문, 대합실로 가는 문
                if (lat == -44 && rel >= 27 && rel <= 33) {                                   // 시계(바깥을 봄)
                    int cyy = rel - 30;
                    if (a == 0 && cyy == 0) return MONO;
                    if ((a == 0 && cyy >= 1 && cyy <= 2) || (cyy == 0 && a >= 1 && a <= 2)) return MONO;   // 바늘
                    return WHITE;
                }
                if (rel >= H + 2 && rel <= H + 6 && aa == 0) return null;                    // 종루 창
                return rel == 36 || Math.floorMod(rel, 9) == 0 ? STEEL : PLINTH;
            }
            boolean wall = lat == -15 || lat == -44 || aa == 40;
            if (rel == H) return ROOF;
            if (rel == H + 1) return wall ? FLOOR_B : null;
            if (rel > H) return null;
            if (wall) {
                if (lat == -44 && aa <= 5 && rel <= 7) return null;                         // 정문
                if (lat == -15 && aa <= 34 && Math.floorMod(a, 10) <= 3 && rel <= 4) return null;   // 승강장 쪽 문
                int along = (lat == -15 || lat == -44) ? a : lat;
                if (Math.floorMod(along, 6) == 0) return STEEL;
                if (rel >= 9 && rel <= 14) return CityLayout.hash01(seed, x * 3 + y, z, 9562) < 0.3 ? null : GLASS;
                return rel <= 4 ? PLINTH : WHITE;
            }
            if ((lat == -25 || lat == -29 || lat == -33) && aa <= 28 && Math.floorMod(a, 8) >= 1 && Math.floorMod(a, 8) <= 5 && rel == 1) return BENCH;
            if (lat == -41 && aa >= 6 && aa <= 20 && rel <= 2) return rel == 2 ? MACH_TOP : MACH;   // 매표 창구
            if (Math.floorMod(lat, 8) == 4 && Math.floorMod(a, 10) == 5) {                     // 매달린 등
                if (rel == H - 1) return CHAIN;
                if (rel == H - 2) return pendant(CityLayout.hash01(seed, x, z, 9563) < 0.3);
            }
            return null;
        }
    }

    /**
     * 쌍곡면 냉각탑: 아래쪽은 다리 사이가 뚫려 있어 들어갈 수 있고, 바닥은 냉각수 웅덩이.
     * 반지름은 바닥 rb에서 허리 rw(높이의 72%)까지 줄었다가 꼭대기 rt로 다시 벌어진다.
     */
    static final class Cooling extends Landmarks.Piece {
        static final double TW = 0.72;
        int cx, cz, base, h, id;
        double rb, rw, rt;

        @Override
        public int maxY() { return base + h; }

        double radius(int rel) {
            double t = rel / (double) h;
            if (t < TW) { double q = (TW - t) / TW; return rw + (rb - rw) * q * q; }
            double q = (t - TW) / (1 - TW);
            return rw + (rt - rw) * q * q;
        }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            int dx = x - cx, dz = z - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (y < base) return d <= rb + 0.5 ? FOUND : null;
            int rel = y - base;
            if (rel > h) return null;
            if (rel == 0) {
                if (d < rb - 2) return WATER;                                             // 냉각수 웅덩이
                return d <= rb + 0.5 ? FLOOR_B : null;
            }
            double R = radius(rel);
            if (d > R + 0.5 || d < R - 1.1) return null;
            double phi = Math.atan2(dz, dx);
            if (rel <= 9) {                                                               // 다리(기둥) 사이로 드나듦
                double f = (phi + Math.PI) / (2 * Math.PI) * 36;
                if (f - Math.floor(f) > 0.4) return null;
                return STEEL;
            }
            if (CityLayout.noise(seed, phi * R, rel, 6.0, 9571 + id) > 0.92) return null;  // 떨어져 나간 자리
            if (rel >= h - 1) return TANK_BAND;
            return rel > h - 14 && rel < h - 8 ? WHITE : TANK;
        }
    }

    private static final ThreadLocal<java.util.HashMap<Long, FacSite>> SITE_CACHE = ThreadLocal.withInitial(java.util.HashMap::new);
    private static final FacSite NO_SITE = new FacSite();

    /** 매달린 등(사슬 아래). */
    private static BlockState pendant(boolean lit) { return Fixtures.pendantLamp(lit); }

    static FacSite site(CityLayout.Params p, long seed, int k, int i, int j) {
        if (!facilityLayer(p, k)) return null;
        java.util.HashMap<Long, FacSite> cache = SITE_CACHE.get();
        long key = CityLayout.hash(seed ^ ((long) p.hashCode() * 0xD6E8FEB86659FD93L), i, j, 7004 + 31 * k);
        FacSite s = cache.get(key);
        if (s == null) {
            Integer f = forced(p, seed, k).get(cellKey(i, j));
            s = buildSite(p, seed, k, i, j, f == null ? -1 : f);
            if (cache.size() > 512) cache.clear();
            cache.put(key, s == null ? NO_SITE : s);
        }
        return s == NO_SITE ? null : s;
    }

    /** (x, z)를 덮는 시설층 랜드마크(없으면 null). */
    static FacSite siteAt(CityLayout.Params p, long seed, int k, int x, int z) {
        if (!facilityLayer(p, k)) return null;
        FacSite s = site(p, seed, k, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        return s != null && s.contains(x, z) ? s : null;
    }

    /** 랜드마크가 이 칸에서 앉는 바닥 높이(그 아래로 땅을 깎음). 기차역은 길 위에 걸치므로 없음, 잠수함 독은 부두 안쪽만. */
    static int siteFloor(FacSite s, int x, int z) {
        if (s.type == STATION) return Integer.MIN_VALUE;
        if (s.type == DOCK && (Math.abs(s.lu(x, z)) > 74 || Math.abs(s.lv(x, z)) > 30)) return Integer.MIN_VALUE;
        return s.base;
    }

    static boolean overlapsSite(CityLayout.Params p, long seed, int k, int x0, int z0, int x1, int z1, int margin) {
        if (!facilityLayer(p, k)) return false;
        for (int i = Math.floorDiv(x0 - margin, CELL); i <= Math.floorDiv(x1 + margin, CELL); i++) {
            for (int j = Math.floorDiv(z0 - margin, CELL); j <= Math.floorDiv(z1 + margin, CELL); j++) {
                FacSite s = site(p, seed, k, i, j);
                if (s != null && x1 >= s.x0 - margin && x0 <= s.x1 + margin && z1 >= s.z0 - margin && z0 <= s.z1 + margin) return true;
            }
        }
        return false;
    }

    private static long cellKey(int i, int j) { return ((long) i << 32) ^ (j & 0xffffffffL); }

    /**
     * 판이 작아도 7종이 모두 하나 이상 있도록, 판 가운데에서 가까운 칸부터 종류별로 하나씩 '반드시 이 종류'로 정해 둔다
     * (큰 것부터: 발전소, 사물함, 잠수함 독, 박물관, 수조, 코어 탑, 기차역). 세계(시드·설정)마다 한 번 계산.
     */
    private static final java.util.HashMap<Long, java.util.Map<Long, Integer>> FORCED = new java.util.HashMap<>();
    private static final ThreadLocal<boolean[]> FORCING = ThreadLocal.withInitial(() -> new boolean[1]);

    static java.util.Map<Long, Integer> forced(CityLayout.Params p, long seed, int k) {
        long key = CityLayout.hash(seed ^ ((long) p.hashCode() * 0xD6E8FEB86659FD93L), k, 0, 7005);
        synchronized (FORCED) {
            java.util.Map<Long, Integer> m = FORCED.get(key);
            if (m != null) return m;
        }
        boolean[] g = FORCING.get();
        if (g[0]) return java.util.Collections.emptyMap();
        g[0] = true;
        java.util.Map<Long, Integer> m = new java.util.HashMap<>();
        try {
            int R = (int) (p.layerRadius(k) / CELL) + 2;
            java.util.ArrayList<int[]> cells = new java.util.ArrayList<>();
            for (int i = -R; i <= R; i++) for (int j = -R; j <= R; j++) cells.add(new int[]{i, j});
            cells.sort(java.util.Comparator.comparingDouble(c -> Math.hypot(c[0] * CELL + CELL / 2.0, c[1] * CELL + CELL / 2.0)));
            for (int t : new int[]{POWER, LOCKERS, DOCK, MUSEUM, AQUARIUM, CORE, STATION}) {
                for (int[] c : cells) {
                    long ck = cellKey(c[0], c[1]);
                    if (m.containsKey(ck)) continue;
                    if (buildSite(p, seed, k, c[0], c[1], t) != null) { m.put(ck, t); break; }
                }
            }
        } finally {
            g[0] = false;
        }
        synchronized (FORCED) {
            if (FORCED.size() > 8) FORCED.clear();
            FORCED.putIfAbsent(key, m);
            return FORCED.get(key);
        }
    }

    /** force가 0 이상이면 그 종류로 짓는다(안 맞으면 null). */
    private static FacSite buildSite(CityLayout.Params p, long seed, int k, int i, int j, int force) {
        double r = CityLayout.hash01(seed, i, j, 9580 + k);
        if (force >= 0) {
            double[] rs = {0, 0.06, 0.17, 0.29, 0.40, 0.48, 0.57, 0.67};
            r = rs[force];
        }
        int mx = i * CELL + CELL / 2, mz = j * CELL + CELL / 2;
        FacSite s = null;
        // 칸마다: 발전소 12%, 사물함 묘지 10%, 기차역 14%(근처에 철로 큰길이 없으면 잠수함 독/코어 탑), 박물관 8%, 수조 8%, 잠수함 독 10%, 코어 탑 10%
        if (r >= 0.22 && r < 0.36) {
            s = station(p, seed, k, i, j, mx, mz);
            if (s == null && force >= 0) return null;
            if (s == null) r = 0.52 + 0.2 * CityLayout.hash01(seed, i, j, 9586);
        }
        if (s != null) {
            // 기차역
        } else if (r < 0.12) {
            s = new FacSite();
            s.type = POWER;
            boolean wide = CityLayout.hash01(seed, i, j, 9581) < 0.5;
            int hx = wide ? 150 : 110, hz = wide ? 110 : 150;
            s.cx = mx; s.cz = mz; s.x0 = mx - hx; s.x1 = mx + hx; s.z0 = mz - hz; s.z1 = mz + hz;
        } else if (r < 0.22) {
            s = new FacSite();
            s.type = LOCKERS;
            int h = 70 + CityLayout.rand(seed, i, j, 9582, 40);
            s.cx = mx; s.cz = mz; s.x0 = mx - h; s.x1 = mx + h; s.z0 = mz - h; s.z1 = mz + h;
        } else if (r >= 0.36 && r < 0.72) {
            s = new FacSite();
            s.type = r < 0.44 ? MUSEUM : r < 0.52 ? AQUARIUM : r < 0.62 ? DOCK : CORE;
            s.ux = CityLayout.hash01(seed, i, j, 9585) < 0.5;
            int hu, hv;
            switch (s.type) {
                case MUSEUM: hu = 60; hv = 52; break;
                case AQUARIUM: hu = 58; hv = 54; break;          // 뒷벽 바깥 14칸 마당: 시설을 허무는 건설 기계가 다님(aquaJob)
                case DOCK: hu = 76; hv = 32; break;
                default: hu = 46; hv = 46;
            }
            int hx = s.ux ? hu : hv, hz = s.ux ? hv : hu;
            s.cx = mx; s.cz = mz; s.x0 = mx - hx; s.x1 = mx + hx; s.z0 = mz - hz; s.z1 = mz + hz;
        } else {
            return null;
        }
        s.id = (int) (CityLayout.hash01(seed, i, j, 9583) * 1_000_000);
        // 판 안쪽에 완전히 들어오는지, 기초 높이(땅 높이 중앙값)와 천장
        int[] tops = new int[81];
        int nt = 0;
        boolean covered = false;
        for (int a = 0; a <= 8; a++) for (int b = 0; b <= 8; b++) {
            int px = s.x0 + (s.x1 - s.x0) * a / 8, pz = s.z0 + (s.z1 - s.z0) * b / 8;
            if (!CityLayout.insideRim(p, seed, k, px, pz)) return null;
            CityLayout.Layer l = CityLayout.baseLayer(p, seed, k, px, pz);
            if (l != null) tops[nt++] = l.top();
            if (k + 1 < p.layers() && CityLayout.insideRim(p, seed, k + 1, px, pz)) covered = true;
        }
        if (nt == 0) return null;
        java.util.Arrays.sort(tops, 0, nt);
        // 아래 30% 땅 높이에 앉힘(높은 쪽 땅은 깎음). 잠수함 독은 부두 윗면(rel 10)이 둘레 땅(중앙값)과 같은 높이로 땅을 파고 들어감
        s.base = s.type == DOCK ? tops[nt / 2] - 10 : tops[nt * 3 / 10] + 1;
        s.ceil = covered ? CityLayout.layerBottom(k + 1) - 12 : CityLayout.MIN_Y + CityLayout.HEIGHT - 1;
        if (s.type == CORE) {
            // 코어 탑은 위층 아랫면에 닿을 듯이 솟는다(덮이지 않은 곳에서는 170칸)
            s.ceil = covered ? CityLayout.layerBottom(k + 1) - 1 : CityLayout.MIN_Y + CityLayout.HEIGHT - 1;
            s.coreH = Math.min(s.ceil - s.base, 170) - 1;
            if (s.coreH < 60) return null;
        }
        if (s.type == POWER && !powerParts(s, seed, i, j)) return null;
        return s;
    }

    /** 칸 한가운데 근처의 철로 큰길(남북 우선)에 역을 세운다. 역 앞뒤 구간에 길이 끊겨 있으면 세우지 않는다. */
    private static Station station(CityLayout.Params p, long seed, int k, int i, int j, int mx, int mz) {
        for (int axis = 1; axis >= 0; axis--) {
            int c = axis == 1 ? mx : mz;
            int li = axis == 1 ? DistrictLayout.cellX(seed, k, c) : DistrictLayout.cellZ(seed, k, c);
            for (int d : new int[]{0, 1, -1, 2}) {
                int idx = li + d;
                int line = axis == 1 ? DistrictLayout.lineX(seed, k, idx) : DistrictLayout.lineZ(seed, k, idx);
                if (Math.abs(line - c) > 260 || !railLine(seed, k, idx, axis == 1 ? 0 : 1)) continue;
                int o = axis == 1 ? mz : mx;
                int seg = axis == 1 ? DistrictLayout.cellZ(seed, k, o) : DistrictLayout.cellX(seed, k, o);
                boolean road = axis == 1 ? DistrictLayout.nsRoad(p, seed, k, idx, seg) : DistrictLayout.ewRoad(p, seed, k, seg, idx);
                if (!road) continue;
                int s0 = axis == 1 ? DistrictLayout.lineZ(seed, k, seg) : DistrictLayout.lineX(seed, k, seg);
                int s1 = axis == 1 ? DistrictLayout.lineZ(seed, k, seg + 1) : DistrictLayout.lineX(seed, k, seg + 1);
                int mid = (s0 + s1) / 2, len = Math.min(80, (s1 - s0) / 2 - DistrictLayout.ROAD_HALF - 8);
                if (len < 44) continue;
                Station st = new Station();
                st.type = STATION; st.axis = axis; st.line = line; st.len = len;
                st.side = CityLayout.hash01(seed, i, j, 9584) < 0.5 ? 1 : -1;
                int latLo = st.side > 0 ? -44 : -14, latHi = st.side > 0 ? 14 : 44;
                if (axis == 1) { st.cx = line; st.cz = mid; st.x0 = line + latLo; st.x1 = line + latHi; st.z0 = mid - len; st.z1 = mid + len; }
                else { st.cz = line; st.cx = mid; st.z0 = line + latLo; st.z1 = line + latHi; st.x0 = mid - len; st.x1 = mid + len; }
                return st;
            }
        }
        return null;
    }

    /** 발전소 부품: 냉각탑 한 줄, 그 앞 터빈 홀, 탑과 홀을 잇는 배관 랙, 굴뚝. 지역 좌표(u 긴 쪽, v 짧은 쪽)로 놓고 돌린다. */
    private static boolean powerParts(FacSite s, long seed, int i, int j) {
        SplittableRandom r = new SplittableRandom(CityLayout.hash(seed, i, j, 9590));
        boolean ux = s.x1 - s.x0 >= s.z1 - s.z0;          // 긴 쪽이 x인지
        int HU = (ux ? s.x1 - s.x0 : s.z1 - s.z0) / 2, HV = (ux ? s.z1 - s.z0 : s.x1 - s.x0) / 2;
        int flip = r.nextBoolean() ? 1 : -1;                  // 냉각탑 줄이 v- 쪽인지 v+ 쪽인지
        ArrayList<Landmarks.Piece> parts = new ArrayList<>();
        int n = 2 + r.nextInt(3);
        int rb = Math.min(30, (2 * HU - 20) / n / 2 - 3);
        int tv = flip * (HV - rb - 6);
        int room = s.ceil - s.base - 3;
        if (room < 60) return false;
        for (int t = 0; t < n; t++) {
            int tu = -HU + 10 + rb + t * (2 * rb + 6) + 3;
            Cooling ct = new Cooling();
            int[] w = local(s, ux, tu, tv);
            ct.cx = w[0]; ct.cz = w[1];
            ct.rb = rb; ct.rw = rb * 0.68; ct.rt = rb * 0.78;
            ct.h = Math.min(room, (int) (rb * 3.6) + r.nextInt(14));
            ct.base = s.base; ct.id = r.nextInt(1000);
            ct.x0 = ct.cx - rb - 1; ct.x1 = ct.cx + rb + 1; ct.z0 = ct.cz - rb - 1; ct.z1 = ct.cz + rb + 1;
            parts.add(ct);
            // 탑에서 홀 쪽으로 뻗는 배관 랙
            Rack rk = new Rack();
            rk.axis = ux ? 1 : 0;
            int v0 = tv - flip * (rb + 2), v1 = -flip * 9;   // 터빈 홀 벽(v ∓10) 바로 앞까지
            int[] a = local(s, ux, tu - 2, Math.min(v0, v1)), b = local(s, ux, tu + 2, Math.max(v0, v1));
            rk.x0 = Math.min(a[0], b[0]); rk.x1 = Math.max(a[0], b[0]); rk.z0 = Math.min(a[1], b[1]); rk.z1 = Math.max(a[1], b[1]);
            rk.base = s.base; rk.lo = 8; rk.hi = 14; rk.id = r.nextInt(1 << 20);
            parts.add(rk);
        }
        // 터빈 홀: 냉각탑 반대쪽 절반
        Hall h = new Hall();
        int hv0 = -flip * 10, hv1 = -flip * (HV - 8);
        int[] a = local(s, ux, -HU + 12, Math.min(hv0, hv1)), b = local(s, ux, HU - 50, Math.max(hv0, hv1));
        h.x0 = Math.min(a[0], b[0]); h.x1 = Math.max(a[0], b[0]); h.z0 = Math.min(a[1], b[1]); h.z1 = Math.max(a[1], b[1]);
        h.axis = ux ? 0 : 1; h.base = s.base; h.H = Math.min(28, room - Hall.TOOTH_H - 2); h.id = r.nextInt(1 << 20);
        h.dmg = 0.15 + 0.2 * r.nextDouble();
        h.crane = 4 + 16 * r.nextInt(Math.max(1, (h.len() - 8) / 16));
        h.hookB = h.wid() / 2 + 3;
        parts.add(h);
        // 굴뚝 두 개(홀 옆 빈터)
        for (int t = 0; t < 2; t++) {
            Stack st = new Stack();
            int[] w = local(s, ux, HU - 30 + t * 16, -flip * (20 + t * 30));
            st.cx = w[0]; st.cz = w[1]; st.base = s.base; st.h = Math.min(room, 70 + r.nextInt(40));
            st.x0 = st.cx - 4; st.x1 = st.cx + 4; st.z0 = st.cz - 4; st.z1 = st.cz + 4;
            parts.add(st);
        }
        s.parts = parts.toArray(new Landmarks.Piece[0]);
        return true;
    }

    private static final BlockState STONE_B = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState CALC = Blocks.CALCITE.defaultBlockState();
    private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
    private static final BlockState SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState RAMP_SLAB = Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState();
    private static final BlockState[] EXHIBITS = {
            Blocks.BONE_BLOCK.defaultBlockState(), Blocks.CALCITE.defaultBlockState(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
            Blocks.ORANGE_TERRACOTTA.defaultBlockState(), Blocks.CYAN_TERRACOTTA.defaultBlockState(), Blocks.OCHRE_FROGLIGHT.defaultBlockState(),
            Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState(), Blocks.COAL_BLOCK.defaultBlockState()};

    private static final BlockState COPPER = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
    private static final BlockState POT = Blocks.DECORATED_POT.defaultBlockState();
    private static final BlockState CRYSTAL = Blocks.AMETHYST_CLUSTER.defaultBlockState();
    private static final BlockState SKULL = Blocks.SKELETON_SKULL.defaultBlockState();
    private static final BlockState PLAQUE = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState GILT = Blocks.GOLD_BLOCK.defaultBlockState();

    /**
     * 박물관: 3단 기단 위 흰 석조 건물, 정면(v+)에 기둥 열과 박공지붕 현관과 넓은 계단, 정문 위 검은 이름판.
     * 지붕 둘레에 난간, 가운데 홀 위에 청동 갈빗대 유리 돔(꼭대기 첨탑, 아래로 매단 등).
     * 가운데 홀: 뼈 블록 공룡 골격(둘레 차단 기둥, 앞뒤 긴 의자), 기둥 회랑, 앞뒤 2층 회랑과 계단, 천장에 매단 고래 골격.
     * 양쪽 전시실: 유리 덮개 진열대·흉상·항아리·광물 진열대가 줄지어 있고, 벽에는 설명판과 벽등.
     */
    private static BlockState museum(long seed, FacSite s, int x, int y, int z) {
        int u = s.lu(x, z), v = s.lv(x, z), rel = y - s.base;
        int au = Math.abs(u), av = Math.abs(v);
        if (rel == 0) return Math.floorMod(u, 10) == 0 || Math.floorMod(v, 10) == 0 ? FLOOR_B : FLOOR;
        // 기단과 계단(정면 쪽으로 넓게 나옴)
        int m = Math.max(au - 56, v >= 0 ? v - 47 : -v - 40);
        int ptop = m <= 0 ? 3 : 3 - m;
        if (rel <= ptop) {
            if (rel < ptop) return STONE_B;
            boolean inside = au <= 52 && av <= 36;
            return inside ? (((u + v) & 1) == 0 ? CALC : FLOOR_B) : FLOOR_B;
        }
        int r = rel - 3;
        if (r <= 0) return null;
        if (!(au <= 52 && av <= 36)) {
            if (v > 36 && v <= 46 && au <= 26) {                                        // 현관
                if (r <= 18 && v == 44 && Math.floorMod(u, 6) == 0) return CALC;          // 기둥
                if (r == 19 || r == 20) return MACH_TOP;                                  // 들보
                int ph = (26 - au) / 3;
                if (r > 20 && r <= 20 + ph) return r == 20 + ph ? FLOOR_B : CALC;         // 박공
            }
            return null;
        }
        int H = 22;
        boolean wall = au == 52 || av == 36;
        if (r > H) {
            int dr = r - H;
            if (wall) {                                                                   // 처마 돌림띠와 지붕 난간
                if (dr == 1 || dr == 3) return MACH_TOP;
                if (dr == 2) return Math.floorMod(av == 36 ? u : v, 2) == 0 ? POST : null;
                return null;
            }
            // 가운데 돔: 반지름 12, 십자·대각선 청동 갈빗대, 나머지 유리. 꼭대기에 첨탑
            double dd = Math.sqrt(u * u + v * v + dr * dr);
            if (dd >= 11.0 && dd < 12.0) return (u == 0 || v == 0 || au == av) ? COPPER : GLASS;
            if (u == 0 && v == 0) {
                if (dr == 12) return COPPER;
                if (dr == 13) return POST;
                if (dr == 14) return Blocks.LIGHTNING_ROD.defaultBlockState();
                if (dr >= 3 && dr <= 10) return CHAIN;                                    // 돔에서 내려오는 등줄
            }
            return null;
        }
        if (r == H) {
            if (u * u + v * v < 121) {                                                    // 돔 아래는 뚫림(등줄만)
                return u == 0 && v == 0 ? CHAIN : null;
            }
            return CityLayout.noise(seed, x, z, 9.0, 9602 + (s.id & 255)) > 0.85 && u * u + v * v > 196 ? null : FLOOR_B;
        }
        if (wall) {
            if (v == 36 && au <= 4 && r <= 9) return null;                                // 정문
            if (v == 36 && au <= 7 && r >= 11 && r <= 12) return r == 12 && (au == 2 || au == 5) ? GILT : PLAQUE;   // 이름판
            if (v == 36 && au <= 8 && (r == 10 || r == 13)) return MACH_TOP;
            int along = av == 36 ? u : v;
            if (Math.floorMod(along, 8) == 0) return CALC;
            if (r >= 8 && r <= 17 && Math.floorMod(along, 8) >= 3 && Math.floorMod(along, 8) <= 5) {
                return CityLayout.hash01(seed, x * 5 + y, z, 9603) < 0.25 ? null : GLASS;   // 높은 창
            }
            return WHITE;
        }
        if (Math.floorMod(u, 10) == 5 && Math.floorMod(v, 10) == 5 && au > 16                // 매달린 등(지붕이 뚫린 자리는 없음)
                && CityLayout.noise(seed, x, z, 9.0, 9602 + (s.id & 255)) <= 0.85) {
            if (r == H - 1) return CHAIN;
            if (r == H - 2) return pendant(CityLayout.hash01(seed, x, z, 9604) < 0.3);
        }
        if (au == 22) return av <= 3 && r <= 8 ? null : (r < H ? WHITE : null);          // 전시실 칸막이
        if (au < 22) {
            if (u == 0 && v == 0 && r == H - 1) return CHAIN;
            if (u == 0 && v == 0 && r == H - 2) return pendant(true);                     // 돔 아래 큰 등
            BlockState hb = museumHall(s, u, v, r, H);
            return hb != null ? hb : skeleton(s, u, v, r);
        }
        // 전시실: 진열대 종류(유리 덮개 2, 흉상, 항아리, 광물)
        if (au >= 27 && au <= 49 && av <= 30 && Math.floorMod(u, 6) == 1 && Math.floorMod(v, 8) == 4) {
            int kind = CityLayout.rand(seed, s.id + u * 7, v, 9606, 5);
            if (r == 1) return FLOOR_B;
            switch (kind) {
                case 2: return r == 2 ? MACH_TOP : r == 3 ? CALC : r == 4 ? Fixtures.fossilSkull(fdir(s, v > 0 ? 1 : 0)) : null;   // 머리뼈 화석
                case 3: return r == 2 ? POT : null;                                          // 옛 항아리
                case 4: return r == 2 ? CRYSTAL : r == 3 ? GLASS : null;                     // 광물
                default:
                    if (r == 2) return EXHIBITS[CityLayout.rand(seed, s.id + u, v, 9605, EXHIBITS.length)];
                    return r == 3 ? GLASS : null;
            }
        }
        // 벽 설명판(검은 판)과 그 위 벽등
        boolean sideWall = au == 51 && av <= 33 && Math.floorMod(v, 8) == 0;
        boolean endWall = av == 35 && au >= 26 && au <= 50 && Math.floorMod(u, 8) == 0;
        if (sideWall || endWall) {
            if (r == 4 || r == 5) {                                                          // 화석 판과 설명판을 번갈아
                boolean plate = Math.floorMod(sideWall ? v / 8 : u / 8, 2) == 0;
                if (!plate) return PLAQUE;
                int face = sideWall ? fdir(s, u > 0 ? 3 : 2) : fdir(s, v > 0 ? 1 : 0);
                return Fixtures.fossilPlate(face);
            }
            if (r == 7) return Fixtures.wallSconce();
        }
        return null;
    }

    /**
     * 가운데 홀 구조물(골격 말고): 기둥 회랑(v ±9), 앞뒤 2층 회랑(|v| 27~35, 높이 10)과 난간, u 16~20의 계단(반 블록씩),
     * 골격 둘레 차단 기둥, 긴 의자, 뒤쪽 천장에 사슬로 매단 고래 골격.
     */
    private static BlockState museumHall(FacSite s, int u, int v, int r, int H) {
        int au = Math.abs(u), av = Math.abs(v);
        // 매단 고래 골격(뒤쪽 v -20 줄, 높이 15 중심)
        int wv = v + 20, aw = Math.abs(wv);
        if (aw <= 4 && u >= -19 && u <= 18) {
            if (wv == 0 && (u == -10 || u == 0 || u == 9) && r >= 16 && r < H) return CHAIN;
            int wk = whaleKind(u, wv, r);
            if (wk == B_SPINE) return Fixtures.fossilSpine(boneMask(s, B_SPINE, u, wv, r, FacilityLayout::whaleKind));   // 등뼈
            if (whaleRib(u, wv, r)) {                                                       // 갈비뼈(아래로 굽음)
                return Fixtures.fossilRib(fdir(s, wv > 0 ? 0 : 1), whaleRib(u, wv, r + 1), whaleRib(u, wv, r - 1));
            }
            if (u >= 13 && u <= 17 && aw <= 1 && (r == 14 || r == 15)) return BONE;        // 머리
            if (u >= 13 && u <= 18 && wv == 0 && r == 12) return BONE;                    // 아래턱
            if (u == -18 && aw <= 3 && r == 15) return BONE;                              // 꼬리지느러미
            if (u == -17 && wv == 0 && r == 15) return BONE;
        }
        // 계단(앞뒤 모두): |v| 7에서 26까지 두 칸에 한 칸씩 올라 2층 회랑(10)에 닿는다
        if (u >= 16 && u <= 20 && av >= 7 && av <= 26) {
            int full = (av - 6) / 2;
            boolean half = (av - 6) % 2 == 1;
            if (r <= full) return STONE_B;
            if (half && r == full + 1) return RAMP_SLAB;
            return null;
        }
        // 2층 회랑과 난간
        if (av >= 27 && av <= 35 && r == 10) return FLOOR_B;
        if (av == 27 && r == 11) return POST;
        if (av >= 27 && av <= 35 && r == 9 && (au == 8 || au == 0)) return MACH_TOP;      // 회랑 받침 보
        if (av == 27 && (au == 8 || au == 0) && r < 9) return CALC;                       // 회랑 기둥
        // 기둥 회랑
        if (av == 9 && (au == 6 || au == 13)) {
            if (r == 1 || r == H - 1) return MACH_TOP;
            if (r < H) return CALC;
        }
        // 골격 둘레 차단 기둥, 앞뒤 긴 의자
        if (r == 1 && av == 7 && au <= 15 && Math.floorMod(u, 3) == 0) return POST;
        if (r == 1 && av == 13 && au <= 11 && Math.floorMod(u, 4) != 0) return RAMP_SLAB;
        return null;
    }

    // 이어지는 뼈의 종류(boneMask): 없음, 척추, 다리뼈, 머리뼈, 관절(뼈 블록)
    static final int B_NONE = 0, B_SPINE = 1, B_LIMB = 2, B_SKULL = 3, B_JOINT = 4;

    interface BoneKind { int at(int u, int v, int y); }

    private static boolean boneJoins(int kind, int o) {
        return o == kind || o == B_JOINT || kind == B_SPINE && o == B_SKULL;
    }

    /**
     * 이어지는 뼈의 상태 mask(게임 안 뼈 블록의 connect와 같은 규칙): 세계 방향(0 남, 1 북, 2 동, 3 서)마다 2비트
     * (1 같은 높이 옆, 2 옆 칸의 한 칸 위 = 대각선 위, 3 대각선 아래) + 위 256 + 아래 512. u, v는 지역 좌표, y는 높이.
     */
    static int boneMask(FacSite s, int kind, int u, int v, int y, BoneKind f) {
        boolean up = boneJoins(kind, f.at(u, v, y + 1)), dn = boneJoins(kind, f.at(u, v, y - 1));
        int m = (up ? 256 : 0) | (dn ? 512 : 0);
        int[][] d = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};                  // 지역 방향 0 +v, 1 -v, 2 +u, 3 -u
        for (int l = 0; l < 4; l++) {
            int nu = u + d[l][0], nv = v + d[l][1];
            int k = boneJoins(kind, f.at(nu, nv, y)) ? 1 : !up && boneJoins(kind, f.at(nu, nv, y + 1)) ? 2
                    : !dn && boneJoins(kind, f.at(nu, nv, y - 1)) ? 3 : 0;
            m |= k << (2 * fdir(s, l));
        }
        return m;
    }

    /** 고래 골격(지역 u, 등뼈 줄에서의 v 거리 wv, 박물관 바닥 위 높이 r): 등뼈 줄과 머리·꼬리의 뼈 블록. */
    private static int whaleKind(int u, int wv, int r) {
        if (wv == 0 && r == 15 && u >= -16 && u <= 12) return B_SPINE;
        if (u >= 13 && u <= 17 && Math.abs(wv) <= 1 && (r == 14 || r == 15)) return B_JOINT;
        if (u == -17 && wv == 0 && r == 15) return B_JOINT;
        return B_NONE;
    }

    private static boolean whaleRib(int u, int wv, int r) {
        int aw = Math.abs(wv);
        return u >= -9 && u <= 7 && aw >= 1 && aw <= 3 && (r == 15 - aw || aw == 3 && r == 11);
    }

    /** 공룡 골격의 이어지는 뼈(u, v 지역 좌표, sr = 받침 위 높이). */
    private static int skelKind(int u, int v, int sr) {
        int av = Math.abs(v);
        if (v == 0 && (u <= 9 ? sr == spineY(u) : isNeck(u, sr))) return B_SPINE;          // 등뼈(목·꼬리는 대각선·세로로 이어짐)
        if (u == SKULL_U && v == 0 && sr == SKULL_Y) return B_SKULL;
        if ((u == 7 || u == -6) && av == 2) {                                                // 다리
            if (sr >= 1 && sr <= LEG_TOP) return B_LIMB;
            if (sr == LEG_TOP + 1) return B_JOINT;                                           // 어깨·엉덩이 관절
        }
        if (sr == LEG_TOP + 1 && av <= 1 && (u >= -7 && u <= -5 || u >= 6 && u <= 8)) return B_JOINT;   // 골반·어깨뼈
        return B_NONE;
    }

    /** 갈비뼈 우리: 등뼈 바로 옆 아래 한 칸, 그 바깥으로 세 칸 내려가는 굽은 뼈. */
    private static boolean skelRib(int u, int v, int sr) {
        if (u < -4 || u > 5) return false;
        int av = Math.abs(v), sp = spineY(u);
        return av == 1 && sr == sp - 1 || av == 2 && sr >= sp - 4 && sr <= sp - 2;
    }

    /**
     * 공룡 골격(가운데 홀, 목이 긴 용각류): 받침 위 네 다리(다리뼈), 엉덩이·어깨, 살짝 휜 등뼈와 갈비뼈 우리,
     * S자로 굽은 긴 목(앞으로 비스듬히 → 곧게 위로 → 앞으로 숙임)과 큰 머리뼈, 아래로 늘어진 긴 꼬리, 받쳐 주는 쇠막대. r은 박물관 바닥 위 높이.
     */
    private static BlockState skeleton(FacSite s, int u, int v, int r) {
        int av = Math.abs(v);
        if (Math.abs(u) <= 18 && av <= 5 && r == 1) return FLOOR_B;                          // 받침
        int sr = r - 1;
        if (sr < 1) return null;
        switch (skelKind(u, v, sr)) {
            case B_SPINE: return Fixtures.fossilSpine(boneMask(s, B_SPINE, u, v, sr, FacilityLayout::skelKind));
            case B_LIMB: return Fixtures.fossilLimb(boneMask(s, B_LIMB, u, v, sr, FacilityLayout::skelKind));
            case B_SKULL: return Fixtures.fossilSkull(fdir(s, 2));                         // 머리뼈(앞을 봄)
            case B_JOINT: return BONE;
            default: break;
        }
        if (skelRib(u, v, sr)) return Fixtures.fossilRib(fdir(s, v > 0 ? 0 : 1), skelRib(u, v, sr + 1), skelRib(u, v, sr - 1));
        if (v == 0 && (u == 0 && sr < spineY(0) || u == 15 && sr < 15) && sr >= 1) return GRILL;   // 받침 쇠막대(몸통, 목 윗부분)
        return null;
    }

    /** 다리뼈 높이(받침 위 1..LEG_TOP), 그 위 관절, 등뼈는 LEG_TOP + 2. */
    private static final int LEG_TOP = 6, BACK = LEG_TOP + 2;
    /** S자 목(어깨 u 9 다음부터): {u, 높이}. 앞으로 비스듬히 올라 곧게 서고, 위에서 앞으로 굽어 머리를 숙인다. */
    private static final int[][] NECK = {{10, 8}, {11, 9}, {12, 10}, {12, 11}, {12, 12}, {12, 13}, {13, 14}, {14, 15}, {15, 15}, {16, 15}, {17, 14}};
    private static final int SKULL_U = 18, SKULL_Y = 14;

    private static boolean isNeck(int u, int sr) {
        for (int[] n : NECK) if (n[0] == u && n[1] == sr) return true;
        return false;
    }

    /** 등뼈 높이(받침 위, 꼬리 -21 → 엉덩이 -9 → 등(가운데 살짝 솟음) → 어깨 9). 목은 NECK. 없으면 MIN. */
    private static int spineY(int u) {
        if (u < -21 || u > 9) return Integer.MIN_VALUE;
        if (u <= -10) return BACK - (int) Math.round((-9 - u) * 0.5);
        return Math.abs(u - 0.5) <= 4.5 ? BACK + 1 : BACK;
    }

    /**
     * 수조 시설: 어두운 건물 안에 큰 유리 수조 8개(모래 바닥, 수중등, 가짜 잉어, 금속 수초), 수조 둘레 통로,
     * 천장 배관. 물빛 말고는 거의 깜깜하다.
     */
    /**
     * 수조 시설 뒷벽(v -40, 입구 반대쪽)을 허무는 건설 기계의 일(원작 9화: 양식장을 해체하는 건설 기계).
     * 벽 바깥 6칸(v -46)이 기계 길, 허무는 구간은 u 14~39나 -40~-15(26칸), 높이는 지붕 끝 줄까지 20단.
     */
    static DistrictLayout.Works aquaJob(long seed, FacSite s) {
        DistrictLayout.Works w = new DistrictLayout.Works();
        w.alongX = s.ux;
        int ca = s.ux ? s.cx : s.cz, cb = s.ux ? s.cz : s.cx;
        int u0 = CityLayout.hash01(seed, s.cx, s.cz, 9640) < 0.5 ? 14 : -40;
        w.a0 = ca + u0;
        w.a1 = w.a0 + 25;
        w.wb = cb - 40;
        w.sgn = -1;
        w.laneB = w.wb - 6;
        w.base = s.base;
        w.H = 20;
        return w;
    }

    private static BlockState aquarium(long seed, FacSite s, int x, int y, int z) {
        int u = s.lu(x, z), v = s.lv(x, z), rel = y - s.base;
        int au = Math.abs(u), av = Math.abs(v);
        if (au > 55 || av > 40) return rel == 0 ? FLOOR : null;
        if (rel == 0) return FLOOR_B;
        int H = 20;
        if (rel > H) return null;
        if (rel == H) return CityLayout.noise(seed, x, z, 8.0, 9611 + (s.id & 255)) > 0.82 ? null : ROOF;
        if (au == 55 || av == 40) {
            if (v == 40 && au <= 4 && rel <= 6) return null;                                  // 입구
            int along = av == 40 ? u : v;
            if (Math.floorMod(along, 10) == 0) return STEEL;
            if (rel >= 12 && rel <= 15 && Math.floorMod(along, 10) == 5) return GLASS;
            return rel <= 4 ? PLINTH : CLAD_B;
        }
        int ci = Math.floorDiv(u + 48, 24);
        int du = u - (-36 + 24 * ci), cv = v < 0 ? -20 : 18, dv = v - cv;
        if (ci >= 0 && ci <= 3 && Math.abs(du) <= 9 && Math.abs(dv) <= 8) {
            boolean edge = Math.abs(du) == 9 || Math.abs(dv) == 8;
            if (rel <= 12) {
                if (edge) return rel == 1 ? STEEL : GLASS;
                if (rel == 1) return SAND;
                if (rel == 2 && Math.abs(du) == 8 && Math.abs(dv) == 7) return Fixtures.underwaterLight();   // 수중등
                double h = CityLayout.hash01(seed, x * 7 + rel, z, 9612);
                if (rel == 2 && h > 0.96) {
                    BlockState mp = Landmarks.metalPlant;
                    return mp != null ? mp : GRILL;
                }
                if (rel >= 3 && h < 0.012) {
                    BlockState[][] k = Landmarks.koiStates;
                    if (k == null) return Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                    return k[CityLayout.rand(seed, x, z, 9613, 3)][CityLayout.rand(seed, z, x, 9614, 4)];
                }
                return WATER;
            }
            if (rel == 13 && edge) return FLOOR;                                              // 수조 둘레 통로
            return null;
        }
        if (rel == 16 && (v == -2 || v == 2) && au <= 52) return Fixtures.pipeL(s.ux ? 0 : 2);   // 천장 배관
        if (rel == 15 && v == 0 && Math.floorMod(u, 8) == 0) return STEEL;
        if (Math.floorMod(u, 12) == 0 && v == 0                                              // 매달린 등(대부분 꺼짐, 지붕이 뚫린 자리는 없음)
                && CityLayout.noise(seed, x, z, 8.0, 9611 + (s.id & 255)) <= 0.82) {
            if (rel == H - 1) return CHAIN;
            if (rel == H - 2) return pendant(CityLayout.hash01(seed, x, z, 9615) < 0.2);
        }
        return null;
    }

    /**
     * 잠수함 독: 높은 콘크리트 부두로 둘러싼 물웅덩이에 검은 잠수함이 반쯤 잠겨 있다(위 해치로 들어갈 수 있음).
     * 부두에는 잠수함 위를 가로지르는 문형 크레인, 계선주, 가로등.
     */
    private static BlockState dock(long seed, FacSite s, int x, int y, int z) {
        int u = s.lu(x, z), v = s.lv(x, z), rel = y - s.base;
        int au = Math.abs(u), av = Math.abs(v);
        if (rel == 0) return FLOOR;
        int g = -45 + Math.floorMod(s.id, 40);                                                  // 크레인 위치(함교를 피함)
        if (Math.abs(u - g) <= 1 && av <= 24 && rel == 27) return STEEL;                    // 크레인 다리 위 거더
        if (u == g && av == 24 && rel >= 11 && rel <= 26) return STEEL;
        if (u == g && v == 0 && rel >= 16 && rel < 27) return rel == 16 ? MACH : CHAIN;
        if (au <= 68 && av <= 20) {                                                          // 독(물)
            int sub = submarine(u, v, rel);
            if (sub == 1) return MONO;
            if (sub == 2) return WHEEL;
            if (sub == 3) return subInterior(seed, s, x, z, u, v, rel);                     // 잠수함 안(가구, 공기)
            if (sub == 4) return STEEL;                                                      // 선실 바닥
            return rel <= 8 ? WATER : null;
        }
        if (au > 74 || av > 30) return null;
        if (rel <= 10) return rel == 10 ? ((av == 21 || au == 69) ? WHITE : FLOOR) : PLINTH;   // 부두(끝줄 흰 선)
        if (rel == 11 && av == 24) return STEEL;                                             // 크레인 레일
        if (rel == 11 && av == 22 && Math.floorMod(u, 8) == 0) return POST;                  // 계선주
        if (av == 28 && Math.floorMod(u, 16) == 8) {
            if (rel <= 16) return POST;
            if (rel == 17) return Fixtures.floodLight(CityLayout.hash01(seed, x, z, 9621) < 0.3);
            if (rel == 18) return LAMP_CAP;
        }
        return null;
    }

    /** 지역 방향(0 +v, 1 -v, 2 +u, 3 -u)을 월드 방향 번호(0 남, 1 북, 2 동, 3 서)로. */
    private static int fdir(FacSite s, int local) {
        switch (local) {
            case 0: return s.ux ? 0 : 2;
            case 1: return s.ux ? 1 : 3;
            case 2: return s.ux ? 2 : 0;
            default: return s.ux ? 3 : 1;
        }
    }

    /** 잠수함 구획 칸막이(가운데 v 0에 2칸 높이 문). */
    private static final int[] BULKHEADS = {-30, -12, -6, 5, 19, 28, 37};

    /**
     * 잠수함 안: 칸막이(가운데 문)로 나눈 구획. 뒤에서부터 기관실(엔진 두 대), 선실 8칸(통로 양쪽, 칸마다 문·2층 침대·캐비닛이나 의자),
     * 해치 아래 사다리 칸, 식당(식탁과 의자), 함교 아래 조종실(조종 패널·의자·잠망경), 창고 두 칸(캐비닛·탄약 상자), 앞 어뢰실.
     * 천장에는 배관 두 줄과 형광등(대부분 꺼짐). 캐비닛과 탄약 상자는 잠수함 루트(탄약·전투식량).
     */
    private static BlockState subInterior(long seed, FacSite s, int x, int z, int u, int v, int rel) {
        int av = Math.abs(v);
        int toAisle = fdir(s, v > 0 ? 1 : 0), fromAisle = fdir(s, v > 0 ? 0 : 1);
        boolean pipe = rel == 9 && av == 2 && u >= -40 && u <= 44;
        // 칸막이(문: 가운데 줄, 높이 4·5)
        for (int b : BULKHEADS) {
            if (u == b) {
                if (pipe) return Fixtures.pipeS(s.ux ? 0 : 2);
                if (rel < 4) return null;
                if (v == 0 && rel <= 5) return null;
                return v == 0 && rel == 6 ? MACH_TOP : STEEL;
            }
        }
        // 해치 사다리(위로 나감)와 그 뒤 기둥
        if (v == 0 && u == -9 && rel >= 4 && rel <= 11) return Fixtures.ladder(fdir(s, 3));
        if (v == 0 && u == -8 && rel >= 4 && rel <= 10) return STEEL;
        if (pipe) return Fixtures.pipeS(s.ux ? 0 : 2);
        if (rel == 10 && v == 0 && Math.floorMod(u, 7) == 3 && u >= -42 && u <= 44 && u != -9 && u != 10) {
            return Fixtures.ceilingLight(CityLayout.hash01(seed, x, z, 9631) < 0.3);
        }
        if (rel < 4) return null;
        // 기관실(뒤): 엔진 두 대
        if (u >= -44 && u < -30) {
            if (av == 2 && rel <= 5 && u >= -42 && u <= -33) return rel == 5 ? MACH_TOP : MACH;
            if (av == 2 && rel == 6 && Math.floorMod(u, 3) == 0 && u >= -42 && u <= -33) return Fixtures.pipeS(1);
            return null;
        }
        // 선실: 통로(v 0) 양쪽에 4칸씩. 칸막이 u -29, -25, -21, -17, 칸 안은 그 사이 3칸
        if (u > -30 && u < -12) {
            int c = Math.floorMod(u + 29, 4);                                                   // 0 = 칸막이
            if (av >= 1 && c == 0) return rel <= 9 ? CLAD_B : null;
            if (av == 1) return c == 2 && rel <= 5 ? null : (rel <= 9 ? CLAD_B : null);         // 선실 앞벽과 문
            if (av == 3 && rel <= 5 && c <= 2 && c >= 1) {                                     // 2층 침대(머리·발 두 칸이 한 침대)
                boolean footPlusU = Fixtures.clockwise(toAisle) == fdir(s, 2);
                return Fixtures.bunk(rel == 5, footPlusU == (c == 2), toAisle);
            }
            if (av == 3 && rel == 4 && c == 3) {
                boolean locker = CityLayout.hash01(seed, u * 3 + (v > 0 ? 1 : 0), s.id, 9632) < 0.45;
                return locker ? Fixtures.cabinet(toAisle) : Fixtures.chair(toAisle);
            }
            return null;
        }
        // 해치 칸: 탄약 상자 하나
        if (u > -12 && u < -6) return av == 2 && rel == 4 && u == -11 && v < 0 ? Fixtures.ammoCrate(toAisle) : null;
        // 식당: 가운데 긴 식탁, 양옆 의자, 찬장 하나
        if (u > -6 && u < 5) {
            if (rel != 4) return null;
            if (v == 0 && u >= -4 && u <= 1) return Fixtures.messTable();
            if (av == 1 && u >= -4 && u <= 1 && Math.floorMod(u, 2) == 0) return Fixtures.chair(toAisle);
            if (av == 3 && u == 3 && v > 0) return Fixtures.cabinet(toAisle);
            return null;
        }
        // 조종실(함교 아래): 벽 쪽 조종 패널, 그 앞 의자, 가운데 잠망경
        if (u > 5 && u < 19) {
            if (v == 0 && u == 12 && rel >= 4 && rel <= 10) return rel == 4 ? MACH : POST;
            if (av == 3 && rel == 4 && u >= 7 && u <= 17 && u != 12) return Fixtures.console(toAisle);
            if (av == 2 && rel == 4 && (u == 8 || u == 15)) return Fixtures.chair(fromAisle);
            return null;
        }
        // 창고 두 칸: 벽에 캐비닛 몇 개, 바닥에 탄약 상자
        if (u > 19 && u < 37 && u != 28) {
            if (av == 3 && rel == 4 && (u == 22 || u == 31 || (u == 25 || u == 34) && v > 0)) return Fixtures.cabinet(toAisle);
            if (av == 2 && rel == 4 && (u == 23 && v > 0 || u == 33 && v < 0)) return Fixtures.ammoCrate(toAisle);
            return null;
        }
        // 어뢰실(앞): 어뢰관 두 줄과 탄약 상자
        if (u > 37 && u <= 47) {
            if (av == 1 && rel == 6) return Fixtures.pipeL(s.ux ? 0 : 2);
            if (av == 2 && rel == 4 && u == 42 && v > 0) return Fixtures.ammoCrate(toAisle);
            return null;
        }
        return null;
    }

    /** 잠수함 모양: 0 없음, 1 선체 껍질, 2 함교/꼬리날개, 3 안쪽 공기, 4 선실 바닥. 선체 중심은 독 바닥 위 6칸. */
    private static int submarine(int u, int v, int rel) {
        if (u >= 8 && u <= 16 && Math.abs(v) <= 1 && rel >= 11 && rel <= 17) return 2;         // 함교
        if (u >= 11 && u <= 13 && Math.abs(v) >= 2 && Math.abs(v) <= 4 && rel == 15) return 2;  // 함교 날개
        if (u >= -54 && u <= -48 && v == 0 && rel >= 2 && rel <= 11) return 2;                // 꼬리 날개
        if (u >= -52 && u <= -49 && Math.abs(v) <= 4 && rel == 6) return 2;
        double ru = u >= 0 ? Math.min(1.0, (52 - u) / 14.0) : Math.min(1.0, (52 + u) / 24.0);
        if (ru <= 0) return 0;
        double r = 5.5 * Math.sqrt(ru);
        double dy = rel - 6;
        double d = Math.sqrt(v * v + dy * dy);
        if (d > r) return 0;
        if (d > r - 1.3) return (u == -10 || u == -9) && v == 0 && dy > 0 ? 3 : 1;          // 해치(위가 열림)
        if (dy <= -3) return 4;
        return 3;
    }

    /**
     * 코어 탑: 위층 아랫면 가까이까지 솟은 원통. 가운데에는 빛나는 기둥(코어), 벽에는 세로 틈이 있어 빛이 새어 나온다.
     * 바깥을 감아 오르는 나선 경사로로 꼭대기까지 갈 수 있고, 밑동에서 굵은 배관 8개가 사방으로 뻗는다.
     */
    private static BlockState core(long seed, FacSite s, int x, int y, int z) {
        int rel = y - s.base;
        int dx = x - s.cx, dz = z - s.cz;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (rel == 0) return d <= 24 ? (Math.floorMod((int) d, 4) == 0 ? FLOOR_B : FLOOR) : FLOOR;
        if (rel > s.coreH) return null;
        double phi = Math.atan2(dz, dx);
        if (phi < 0) phi += 2 * Math.PI;
        if (d <= 4.5) return Math.floorMod(rel, 6) == 0 ? STEEL : Fixtures.coreLight();                       // 빛나는 코어
        if (d >= 15.5 && d <= 18.5) {                                                         // 벽
            if (rel <= 8 && Math.abs(dz) <= 2 && dx > 0) return null;                          // 출입구
            if (Math.floorMod(rel, 12) == 0) return STEEL;
            int slot = (int) Math.round(phi * 18 / Math.PI);
            if (Math.floorMod(rel, 12) >= 4 && Math.floorMod(rel, 12) <= 9 && Math.floorMod(slot, 3) == 0) return GLASS;
            return TANK;
        }
        if (rel % 24 == 0 && d >= 12.5 && d < 15.5) return STEEL;                             // 안쪽 둘레 발판
        if (d >= 18.5 && d <= 23.5) {                                                          // 바깥 나선 경사로
            final int pitch = 32;
            double s0 = 1 + pitch * phi / (2 * Math.PI);
            int m1 = (int) Math.floor((rel - s0) / pitch);
            for (int m = m1; m <= m1 + 1; m++) {
                if (m < 0) continue;
                double S = s0 + pitch * m;
                if (S > s.coreH) continue;
                double s2 = Math.floor(S * 2) / 2;
                int sb = (int) Math.floor(s2);
                if (rel < sb && rel >= sb - 1) return FLOOR_B;
                if (rel == sb && s2 - sb >= 0.5) return RAMP_SLAB;
                if (d > 23 && rel == sb + (s2 - sb >= 0.5 ? 1 : 0)) return POST;               // 난간
            }
            return null;
        }
        if (d > 24 && d <= 44 && rel >= 1 && rel <= 4) {                                        // 사방으로 뻗는 굵은 배관
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                double perp = Math.abs(-Math.sin(a) * dx + Math.cos(a) * dz), along = Math.cos(a) * dx + Math.sin(a) * dz;
                if (along <= 0) continue;
                double dy = rel - 2.5;
                if (perp * perp + dy * dy <= 2.3) return BIG_PIPE;
                if (rel == 1 && perp <= 1.5 && Math.floorMod((int) along, 6) == 0) return POST;
            }
        }
        return null;
    }

    private static int[] local(FacSite s, boolean ux, int u, int v) {
        return ux ? new int[]{s.cx + u, s.cz + v} : new int[]{s.cx + v, s.cz + u};
    }

    // ---------------- 컨테이너 야적장 ----------------
    private static void boxes(Ctx c, int x0, int z0, int x1, int z1) {
        int[] f = fit(c, x0, z0, x1, z1, 2, 30);
        if (f == null) return;
        Boxes b = new Boxes();
        b.x0 = f[0]; b.z0 = f[1]; b.x1 = f[2]; b.z1 = f[3];
        b.base = baseOf(c, b.x0, b.z0, b.x1, b.z1);
        if (b.base == Integer.MIN_VALUE) return;
        b.id = c.nextId();
        c.pieces.add(b);
    }

    /** 컨테이너 야적장: 8x3x3 컨테이너가 줄지어 1~3단으로 쌓여 있고, 세 줄마다 통로. */
    static final class Boxes extends Landmarks.Piece {
        @Override
        int floorAt(int x, int z) { return base; }

        int base, id;

        @Override
        public int maxY() { return base + 9; }

        @Override
        public BlockState block(long seed, int x, int y, int z, int deckTop) {
            if (!contains(x, z) || y <= deckTop) return null;
            if (y < base) return FOUND;
            if (y == base) return FLOOR_B;
            int a = x - x0, b = z - z0, rel = y - base;
            if (Math.floorMod(a, 9) == 8 || Math.floorMod(b, 4) == 3) return null;
            int cell = a / 9, row = b / 4;
            if (Math.floorMod(row, 4) == 3) return null;                                   // 통로
            if (cell * 9 + 7 > x1 - x0 || row * 4 + 2 > z1 - z0) return null;
            int n = CityLayout.rand(seed, id + cell * 31, row, 9540, 5) - 1;
            if (rel > n * 3) return null;
            int lv = (rel - 1) / 3;
            return BOX_COLORS[CityLayout.rand(seed, id * 7 + cell, row * 5 + lv, 9541, BOX_COLORS.length)];
        }
    }
}
