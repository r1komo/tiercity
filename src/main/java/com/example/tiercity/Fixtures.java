package com.example.tiercity;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 거리 설비 전용 블록(전봇대, 완목, 전선, 가는 배관) 상태. 생성기가 모드 블록을 넣어 주고, 비어 있으면 시험용 대체 블록을 쓴다.
 * 축 번호: 0 x, 1 y, 2 z(배관). 전선/완목은 0 x, 1 z.
 */
final class Fixtures {
    private Fixtures() {}

    static volatile BlockState pole = null;
    static volatile BlockState[] crossarm = null;        // [0] 팔이 x 방향, [1] 팔이 z 방향
    static volatile BlockState[][] wire = null;          // [축 0 x, 1 z][처짐 0..4]
    static volatile BlockState[] pipeS = null, pipeM = null, pipeL = null;   // [0 x, 1 y, 2 z]
    /** 방향 번호(벽 쪽): 0 남(+z), 1 북(-z), 2 동(+x), 3 서(-x). */
    static volatile BlockState[] clampV = null, clampH = null, anchor = null, elbowV = null;
    static volatile BlockState[][] elbowH = null;          // [벽 방향][0 오른쪽에서 옴, 1 왼쪽에서 옴]

    static final int POLE_H = 24;                         // 꼭대기 완목 높이(완목은 여기서 2칸 간격으로 4~6개)
    static final int SAG_LEVELS = 5;

    static BlockState pole() { BlockState s = pole; return s != null ? s : Blocks.ANDESITE_WALL.defaultBlockState(); }

    static BlockState crossarm(int axis) { BlockState[] a = crossarm; return a != null ? a[axis] : Blocks.ANDESITE_WALL.defaultBlockState(); }

    static BlockState wire(int axis, int sag) { BlockState[][] a = wire; return a != null ? a[axis][sag] : Blocks.CHAIN.defaultBlockState(); }

    static BlockState pipeS(int axis) { BlockState[] a = pipeS; return a != null ? a[axis] : Blocks.IRON_BARS.defaultBlockState(); }

    static BlockState pipeL(int axis) { BlockState[] a = pipeL; return a != null ? a[axis] : Blocks.POLISHED_ANDESITE.defaultBlockState(); }

    static BlockState clampV(int dir) { BlockState[] a = clampV; return a != null ? a[dir] : Blocks.SMOOTH_STONE.defaultBlockState(); }

    static BlockState clampH(int dir) { BlockState[] a = clampH; return a != null ? a[dir] : Blocks.SMOOTH_STONE.defaultBlockState(); }

    static BlockState elbowV(int dir) { BlockState[] a = elbowV; return a != null ? a[dir] : Blocks.POLISHED_ANDESITE.defaultBlockState(); }

    /** 벽을 따라가던 배관이 벽으로 꺾여 들어가는 끝. (dx, dz)는 이 칸에서 배관이 이어지는 쪽. */
    static BlockState elbowH(int wallDir, int dx, int dz) {
        BlockState[][] a = elbowH;
        if (a == null) return Blocks.POLISHED_ANDESITE.defaultBlockState();
        // 모델(벽이 북쪽)에서 배관은 동쪽(+x)에서 옴. 벽 방향별로 돌린 '기본 방향'
        int nx, nz;
        switch (wallDir) {
            case 1: nx = 1; nz = 0; break;    // 북
            case 2: nx = 0; nz = 1; break;    // 동
            case 0: nx = -1; nz = 0; break;   // 남
            default: nx = 0; nz = -1;         // 서
        }
        return a[wallDir][(dx == nx && dz == nz) ? 0 : 1];
    }

    static BlockState anchor(int dir) { BlockState[] a = anchor; return a != null ? a[dir] : Blocks.LIGHTNING_ROD.defaultBlockState(); }

    /** 벽이 (dx, dz) 쪽에 있을 때의 방향 번호. */
    static int dirTo(int dx, int dz) { return dz > 0 ? 0 : dz < 0 ? 1 : dx > 0 ? 2 : 3; }

    static BlockState pipeM(int axis) { BlockState[] a = pipeM; return a != null ? a[axis] : Blocks.POLISHED_ANDESITE.defaultBlockState(); }

    /** 전리품 통(위를 봄). 생성기가 이 블록을 놓으면 층별 루트 테이블을 블록 엔티티에 기록한다. */
    static volatile BlockState barrel = null;

    static BlockState barrel() { BlockState b = barrel; return b != null ? b : Blocks.BARREL.defaultBlockState(); }

    /** 연료통(옆으로 누운 통 = 연료 전리품 `chests/fuel`, 급유탑 둘레). */
    static volatile BlockState fuelBarrel = null;

    static BlockState fuelBarrel() { BlockState b = fuelBarrel; return b != null ? b : Blocks.BARREL.defaultBlockState(); }

    /** 잠수함 가구(방향 0 남, 1 북, 2 동, 3 서 = 정면이 보는 쪽). bunk[위 칸 * 2 + 발 칸][방향]. 비어 있으면 시험용 대체 블록. */
    static volatile BlockState[][] bunk = null;
    static volatile BlockState[] cabinet = null, ammoCrate = null, chair = null, console = null, ladder = null;
    static volatile BlockState messTable = null;

    /** foot = 발 칸(머리 칸에서 정면의 시계 방향 옆). */
    static BlockState bunk(boolean upper, boolean foot, int dir) {
        BlockState[][] a = bunk;
        return a != null ? a[(upper ? 2 : 0) + (foot ? 1 : 0)][dir] : Blocks.WHITE_WOOL.defaultBlockState();
    }

    /** 방향(0 남, 1 북, 2 동, 3 서)의 시계 방향(위에서 볼 때). */
    static int clockwise(int dir) { return new int[]{3, 2, 0, 1}[dir]; }

    static BlockState cabinet(int dir) { BlockState[] a = cabinet; return a != null ? a[dir] : Blocks.IRON_BLOCK.defaultBlockState(); }

    static BlockState ammoCrate(int dir) { BlockState[] a = ammoCrate; return a != null ? a[dir] : Blocks.SPRUCE_PLANKS.defaultBlockState(); }

    static BlockState chair(int dir) { BlockState[] a = chair; return a != null ? a[dir] : Blocks.OAK_FENCE.defaultBlockState(); }

    static BlockState console(int dir) { BlockState[] a = console; return a != null ? a[dir] : Blocks.POLISHED_BLACKSTONE.defaultBlockState(); }

    static BlockState ladder(int dir) { BlockState[] a = ladder; return a != null ? a[dir] : Blocks.LADDER.defaultBlockState(); }

    static BlockState messTable() { BlockState b = messTable; return b != null ? b : Blocks.SMOOTH_STONE_SLAB.defaultBlockState(); }

    /**
     * 박물관 화석. 척추·다리뼈는 이어짐 mask(FacilityLayout.boneMask: 방향 0 남, 1 북, 2 동, 3 서마다 2비트 + 위 256 + 아래 512),
     * 갈비뼈는 [방향 * 4 + 위 * 2 + 아래], 머리뼈·화석 판은 방향. 비어 있으면 뼈 블록.
     */
    static volatile BlockState[] fossilSpine = null, fossilLimb = null, fossilRib = null, fossilSkull = null, fossilPlate = null;

    private static BlockState bone(BlockState[] a, int i) { return a != null ? a[i] : Blocks.BONE_BLOCK.defaultBlockState(); }

    static BlockState fossilSpine(int mask) { return bone(fossilSpine, mask); }

    static BlockState fossilLimb(int mask) { return bone(fossilLimb, mask); }

    static BlockState fossilRib(int dir, boolean up, boolean down) { return bone(fossilRib, dir * 4 + (up ? 2 : 0) + (down ? 1 : 0)); }

    static BlockState fossilSkull(int dir) { return bone(fossilSkull, dir); }

    static BlockState fossilPlate(int dir) { return bone(fossilPlate, dir); }

    /** 생성기가 잠수함 루트 테이블을 넣는 보관함(캐비닛, 탄약 상자)인지. */
    static boolean isLocker(BlockState s) {
        BlockState[] c = cabinet, a = ammoCrate;
        if (c == null || a == null) return false;
        for (BlockState x : c) if (x == s) return true;
        for (BlockState x : a) if (x == s) return true;
        return false;
    }

    /** 철로: [0] x 방향(동서), [1] z 방향(남북). 비어 있으면 기본 철로(남북). */
    static volatile BlockState[] rail = null;

    static BlockState rail(int axis) { BlockState[] a = rail; return a != null ? a[axis] : Blocks.RAIL.defaultBlockState(); }

    /** 울타리 쇠창살: [0] x 방향으로 이어짐(동서), [1] z 방향(남북). 비어 있으면 기본 쇠창살(기둥만). */
    static volatile BlockState[] bars = null;

    /** 벽 레버(꺼짐): 방향 인덱스 0 S, 1 N, 2 E, 3 W = 레버가 보는 쪽(붙은 블록의 반대). */
    static volatile BlockState[] lever = null;

    static BlockState lever(int dir) { BlockState[] a = lever; return a != null ? a[dir] : Blocks.LEVER.defaultBlockState(); }

    static BlockState bars(int axis) { BlockState[] a = bars; return a != null ? a[axis] : Blocks.IRON_BARS.defaultBlockState(); }

    /** 오르막 철로: [0] 동(+x)으로 오름, [1] 서(-x), [2] 남(+z), [3] 북(-z). */
    static volatile BlockState[] railUp = null;

    static BlockState railUp(int dir) { BlockState[] a = railUp; return a != null ? a[dir] : Blocks.RAIL.defaultBlockState(); }

    // ---------------- 조명 전용 블록(LampBlocks). [0] 꺼짐, [1] 켜짐 ----------------
    static volatile BlockState[] streetLamp = null, floodLight = null, pendantLamp = null, wallLight = null, ceilingLight = null;
    static volatile BlockState headlight = null, underwaterLight = null, coreLight = null, runwayLight = null,
            floorLight = null, wallSconce = null, postLantern = null;
    private static volatile java.util.Set<BlockState> LAMPS = lampSet(null, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
            Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.REDSTONE_LAMP.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState());

    private static java.util.Set<BlockState> lampSet(java.util.Set<BlockState> old, BlockState... add) {
        java.util.Set<BlockState> s = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        if (old != null) s.addAll(old);
        for (BlockState b : add) if (b != null) s.add(b);
        return s;
    }

    private static BlockState pick(BlockState[] a, boolean lit, Block on, Block off) {
        return a != null ? a[lit ? 1 : 0] : (lit ? on : off).defaultBlockState();
    }

    /** 가로등 머리(기둥 위). */
    static BlockState streetLamp(boolean lit) { return pick(streetLamp, lit, Blocks.PEARLESCENT_FROGLIGHT, Blocks.REDSTONE_LAMP); }
    /** 시설층 투광등(조명탑, 부두 기둥 위). */
    static BlockState floodLight(boolean lit) { return pick(floodLight, lit, Blocks.PEARLESCENT_FROGLIGHT, Blocks.REDSTONE_LAMP); }
    /** 사슬 아래 매달린 공장등. */
    static BlockState pendantLamp(boolean lit) { return pick(pendantLamp, lit, Blocks.OCHRE_FROGLIGHT, Blocks.REDSTONE_LAMP); }
    /** 건물 외벽에 박힌 벽등. */
    static BlockState wallLight(boolean lit) { return pick(wallLight, lit, Blocks.PEARLESCENT_FROGLIGHT, Blocks.REDSTONE_LAMP); }
    /** 방 천장 형광등(불 켜진 창 안쪽). */
    static BlockState ceilingLight(boolean lit) { return pick(ceilingLight, lit, Blocks.OCHRE_FROGLIGHT, Blocks.REDSTONE_LAMP); }
    static BlockState headlight() { BlockState s = headlight; return s != null ? s : Blocks.REDSTONE_LAMP.defaultBlockState(); }
    static BlockState underwaterLight() { BlockState s = underwaterLight; return s != null ? s : Blocks.SEA_LANTERN.defaultBlockState(); }
    static BlockState coreLight() { BlockState s = coreLight; return s != null ? s : Blocks.SEA_LANTERN.defaultBlockState(); }
    static BlockState runwayLight() { BlockState s = runwayLight; return s != null ? s : Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(); }
    static BlockState floorLight() { BlockState s = floorLight; return s != null ? s : Blocks.SEA_LANTERN.defaultBlockState(); }
    static BlockState wallSconce() { BlockState s = wallSconce; return s != null ? s : Blocks.OCHRE_FROGLIGHT.defaultBlockState(); }
    static BlockState postLantern() { BlockState s = postLantern; return s != null ? s : Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(); }

    /** 조명 블록 상태를 등록(눈을 얹지 않는 판정용). */
    static synchronized void registerLamps(BlockState... states) { LAMPS = lampSet(LAMPS, states); }

    /** 조명 블록인지(눈이 쌓이지 않음). */
    static boolean isLamp(BlockState b) { return b != null && LAMPS.contains(b); }

    /** 전선 높이(블록 단위 실수) → {블록 y, 처짐 단계}. 처짐 단계 s의 전선은 블록 안 14-3s 픽셀 높이. */
    static int[] wireAt(double yAbs) {
        double px = yAbs * 16;
        int by = (int) Math.floor(px / 16);
        double within = px - by * 16;
        int sag = (int) Math.round((14 - within) / 3.0);
        if (sag < 0) sag = 0;
        if (sag >= SAG_LEVELS) sag = SAG_LEVELS - 1;
        return new int[]{by, sag};
    }

    /** 늘어진 전선: 양 끝 높이 a, b, 가운데가 d만큼 처짐. t는 0..1. */
    static double catenary(double a, double b, double d, double t) {
        return a + (b - a) * t - d * 4 * t * (1 - t);
    }
}
