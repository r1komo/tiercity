package com.example.tiercity;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/tiercity-common.toml. 월드를 만들기 전에 수정할 것 (이미 생성된 청크는 바뀌지 않음). */
public final class TierCityConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.IntValue RADIUS;
    private static final ForgeConfigSpec.IntValue TOP_RADIUS;
    private static final ForgeConfigSpec.IntValue LAYERS;
    private static final ForgeConfigSpec.IntValue SPAWN_X;
    private static final ForgeConfigSpec.IntValue SPAWN_Z;
    private static final ForgeConfigSpec.IntValue FRAGMENT_SIZE;
    private static final ForgeConfigSpec.IntValue HEIGHT_RANGE;
    private static final ForgeConfigSpec.IntValue BIG_STEP;
    private static final ForgeConfigSpec.DoubleValue BIG_PROB;
    private static final ForgeConfigSpec.DoubleValue REMOVAL_BASE;
    private static final ForgeConfigSpec.DoubleValue REMOVAL_RIM;
    private static final ForgeConfigSpec.DoubleValue CRACK_HALF_MAX;
    private static final ForgeConfigSpec.DoubleValue CRACK_CHANCE;
    private static final ForgeConfigSpec.DoubleValue TERRAIN_AMP;
    private static final ForgeConfigSpec.DoubleValue TILT_MAX;
    private static final ForgeConfigSpec.DoubleValue TALUS_CHANCE;
    private static final ForgeConfigSpec.IntValue TALUS_MAX_HEIGHT;
    private static final ForgeConfigSpec.IntValue HOLE_MAX;
    private static final ForgeConfigSpec.DoubleValue BUILDING_DENSITY;
    private static final ForgeConfigSpec.IntValue BUILDING_MAX_HEIGHT;
    private static final ForgeConfigSpec.BooleanValue START_IN_PIPE_HALL;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        RADIUS = b.comment("Radius of the lowest (largest) layer in blocks, centered on the world origin. 80000 is about 15 in-game days on foot. Use ~3000 for testing.")
                .defineInRange("radius", 80000, 1000, 29000000);
        TOP_RADIUS = b.comment("Radius of the topmost layer. Radii of the layers in between decrease logarithmically from 'radius' to this value.")
                .defineInRange("topRadius", 4000, 300, 29000000);
        LAYERS = b.comment("Number of stacked layers (1-4). Layers are 384 blocks apart and the dimension is 1536 blocks tall.")
                .defineInRange("layers", 4, 1, 4);
        SPAWN_X = b.comment("World spawn X (always on the lowest layer). Snapped to the nearest remaining deck. ")
                .defineInRange("spawnX", 300, -29000000, 29000000);
        SPAWN_Z = b.comment("World spawn Z.")
                .defineInRange("spawnZ", 0, -29000000, 29000000);
        FRAGMENT_SIZE = b.comment("Average fragment size in blocks (96 = 6 chunks).")
                .defineInRange("fragmentSize", 96, 32, 512);
        HEIGHT_RANGE = b.comment("Random height jitter between neighbouring fragments (+/- blocks).")
                .defineInRange("heightRange", 2, 0, 8);
        BIG_STEP = b.comment("Height of rare large faults (blocks).")
                .defineInRange("bigStep", 8, 0, 32);
        BIG_PROB = b.comment("Chance that a fragment sits on a rare large fault.")
                .defineInRange("bigStepChance", 0.03D, 0.0D, 1.0D);
        REMOVAL_BASE = b.comment("Lowest layer only. Base chance that a fragment is missing (varies with clustering noise). Keep below ~0.3 to stay walkable.")
                .defineInRange("removalBase", 0.08D, 0.0D, 0.4D);
        REMOVAL_RIM = b.comment("Lowest layer only. Extra removal chance near its rim.")
                .defineInRange("removalRim", 0.25D, 0.0D, 0.8D);
        CRACK_HALF_MAX = b.comment("Maximum half-width of cracks between fragments (blocks).")
                .defineInRange("crackHalfMax", 2.0D, 0.5D, 6.0D);
        CRACK_CHANCE = b.comment("Average chance that a border between two fragments is cracked (clustered).")
                .defineInRange("crackChance", 0.2D, 0.0D, 1.0D);
        TERRAIN_AMP = b.comment("Amplitude (blocks) of the broad, gentle height undulation of the plates.")
                .defineInRange("terrainAmp", 10.0D, 0.0D, 30.0D);
        TILT_MAX = b.comment("Maximum tilt of a single fragment (blocks of height per block of width).")
                .defineInRange("tiltMax", 0.06D, 0.0D, 0.2D);
        TALUS_CHANCE = b.comment("Chance that a stretch of a tall cliff base has a rubble slope.")
                .defineInRange("talusChance", 0.4D, 0.0D, 1.0D);
        TALUS_MAX_HEIGHT = b.comment("Maximum height (blocks) of rubble slopes. Taller cliffs keep a sheer upper part.")
                .defineInRange("talusMaxHeight", 5, 1, 12);
        HOLE_MAX = b.comment("Limits the size of holes: a missing fragment keeps being missing only if at most this many of its neighbours are also missing. 0 = single-fragment holes, 1 = up to two fragments, higher = bigger holes.")
                .defineInRange("holeMaxNeighbors", 0, 0, 6);
        BUILDING_DENSITY = b.comment("How many city lots on the lowest layer get a ruined building (1.0 = as in the original, 0 = none).")
                .defineInRange("buildingDensity", 1.0D, 0.0D, 2.0D);
        BUILDING_MAX_HEIGHT = b.comment("Maximum height of ruined buildings in blocks (they also always stay below the layer above).")
                .defineInRange("buildingMaxHeight", 160, 10, 400);
        START_IN_PIPE_HALL = b.comment("Start new players (and players without a bed) in the pipe hall hanging under the lowest layer near spawnX/spawnZ. A spiral stair leads up to the city.")
                .define("startInPipeHall", true);
        SPEC = b.build();
    }

    private TierCityConfig() {}

    public static boolean startInPipeHall() {
        try {
            return START_IN_PIPE_HALL.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static volatile CityLayout.Params last;

    /** 지금 설정값. 값이 그대로면 같은 객체를 돌려줌(생성 코드의 캐시 키가 객체로 설정 해시를 재사용). */
    public static CityLayout.Params params() {
        try {
            CityLayout.Params p = new CityLayout.Params(RADIUS.get(), SPAWN_X.get(), SPAWN_Z.get(), FRAGMENT_SIZE.get(),
                    HEIGHT_RANGE.get(), BIG_STEP.get(), BIG_PROB.get(), REMOVAL_BASE.get(),
                    REMOVAL_RIM.get(), CRACK_HALF_MAX.get(), CRACK_CHANCE.get(), TERRAIN_AMP.get(), TILT_MAX.get(),
                    TALUS_CHANCE.get(), TALUS_MAX_HEIGHT.get(), LAYERS.get(), TOP_RADIUS.get(), CityLayout.Params.DEFAULT.debrisChance(), HOLE_MAX.get(),
                    BUILDING_DENSITY.get(), BUILDING_MAX_HEIGHT.get());
            CityLayout.Params l = last;
            if (p.equals(l)) return l;
            last = p;
            return p;
        } catch (IllegalStateException e) {
            return CityLayout.Params.DEFAULT;
        }
    }
}
