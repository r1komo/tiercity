package com.example.tiercity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class LayeredCityChunkGenerator extends ChunkGenerator {
    public static final Codec<LayeredCityChunkGenerator> CODEC = RecordCodecBuilder.create(inst ->
            inst.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource))
                    .apply(inst, inst.stable(LayeredCityChunkGenerator::new)));

    private static final ResourceLocation SEED_KEY = new ResourceLocation(TierCityMod.MODID, "layout");

    public LayeredCityChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    /** 월드 시드에서 파생한 레이아웃 시드. 같은 월드 시드이면 항상 같은 값. */
    public static long layoutSeed(RandomState randomState) {
        return randomState.getOrCreateRandomFactory(SEED_KEY).at(0, 0, 0).nextLong();
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState randomState,
                                                        StructureManager structureManager, ChunkAccess chunk) {
        final long seed = layoutSeed(randomState);
        final CityLayout.Params params = TierCityConfig.params();
        if (CityLayout.skyPanel == null) {
            CityLayout.skyPanel = TierCityMod.SKY_PANEL.get().defaultBlockState();
        }
        if (Landmarks.statueFace == null) TierCityMod.injectStatueBlocks();
        StartComplex.enabled = TierCityConfig.startInPipeHall();
        return CompletableFuture.supplyAsync(() -> {
            // 블록은 구역(16칸 단면)에 바로 쓰고 높이 지도는 끝에 한 번에 계산한다(바닐라 지형 생성과 같은 방식).
            // ProtoChunk.setBlockState는 블록마다 잠금·높이 지도 갱신을 해서 생성 시간의 절반 가까이를 차지했음(v0.75 측정).
            LevelChunkSection[] secs = chunk.getSections();
            for (LevelChunkSection sec : secs) sec.acquire();
            try {
                fill(chunk, secs, params, seed);
            } finally {
                for (LevelChunkSection sec : secs) sec.release();
            }
            Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
            return chunk;
        }, Util.backgroundExecutor());
    }

    private static void put(ChunkAccess chunk, LevelChunkSection[] secs, int x, int y, int z, BlockState s) {
        int i = chunk.getSectionIndex(y);
        if (i < 0 || i >= secs.length) return;
        secs[i].setBlockState(x & 15, y & 15, z & 15, s, false);
    }

    private static void fill(ChunkAccess chunk, LevelChunkSection[] secs, CityLayout.Params params, long seed) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = minX + lx, wz = minZ + lz;
                CityLayout.Column col = CityLayout.column(params, seed, wx, wz);
                if (col.isEmpty()) continue;
                if (col.hasTower() || col.hasElev() || col.hasSupport() || col.hasTrench()) {
                    // 탑·승강기 자리: 탑·틀이 판/철근보다 우선하므로 한 칸씩 합쳐서 채운다
                    int topY = Math.min(CityLayout.MIN_Y + CityLayout.HEIGHT - 1, col.topSolid());
                    for (int y = CityLayout.MIN_Y; y <= topY; y++) {
                        BlockState s = CityLayout.block(seed, col, wx, y, wz);
                        if (!s.isAir()) {
                            put(chunk, secs, wx, y, wz, s);
                            if (s.is(Blocks.BARREL) || Fixtures.isLocker(s)) {
                                DistrictLayout.Decor[] ds = col.decor();
                                for (int k = 0; k < ds.length; k++) {
                                    if (ds[k] == null || y < ds[k].top || y > ds[k].maxY) continue;
                                    if (s.is(Blocks.BARREL)) lootBarrel(chunk, params, seed, k, wx, y, wz, s);
                                    else lootLocker(chunk, seed, wx, y, wz);
                                    break;
                                }
                            }
                        }
                    }
                    writeWires(chunk, col, wx, wz);
                    continue;
                }
                // 판은 층별로, 기둥은 그 위에 덮어쓴다(기둥이 아래층 판을 관통)
                for (CityLayout.Layer layer : col.layers()) {
                    if (layer == null) continue;
                    for (int y = layer.bottom(); y <= layer.maxY(); y++) {
                        BlockState s = CityLayout.deckBlock(seed, layer, wx, y, wz);
                        if (!s.isAir()) put(chunk, secs, wx, y, wz, s);
                    }
                }
                // 판 위 도시(도로, 건물, 가로등, 돌무더기, 눈): 판 윗면을 덮어쓰고 그 위를 채운다
                DistrictLayout.Decor[] decs = col.decor();
                for (int k = 0; k < decs.length; k++) {
                    DistrictLayout.Decor d = decs[k];
                    if (d == null) continue;
                    int topY = Math.min(CityLayout.MIN_Y + CityLayout.HEIGHT - 1, d.maxY);
                    for (int y = d.top; y <= topY; y++) {
                        BlockState s = DistrictLayout.decorBlock(seed, d, wx, y, wz);
                        if (s != null && !s.isAir()) {
                            put(chunk, secs, wx, y, wz, s);
                            if (s.is(Blocks.BARREL)) lootBarrel(chunk, params, seed, k, wx, y, wz, s);
                            else if (Fixtures.isLocker(s)) lootLocker(chunk, seed, wx, y, wz);
                        }
                    }
                }
                writeWires(chunk, col, wx, wz);
                for (int ry : col.rodY()) {
                    if (ry < 0) continue;
                    put(chunk, secs, wx, ry, wz, CityLayout.rodBlock());
                    put(chunk, secs, wx, ry + 1, wz, CityLayout.rodBlock());
                }
                if (col.hasPillar()) {
                    int topY = Math.min(CityLayout.MIN_Y + CityLayout.HEIGHT - 1, Math.max(col.pillarTop(), col.rebarTop()));
                    for (int y = CityLayout.MIN_Y; y <= topY; y++) {
                        BlockState s = CityLayout.pillarBlock(seed, col, wx, y, wz);
                        if (!s.isAir()) put(chunk, secs, wx, y, wz, s);
                    }
                }
                if (col.hall() != null) {
                    // 시작 배관 공간과 계단실: 맨 마지막에 덮어쓴다(계단실 자리는 판과 장식을 비움)
                    StartComplex.Hall hall = col.hall();
                    int topY = Math.min(CityLayout.MIN_Y + CityLayout.HEIGHT - 1, StartComplex.maxY(hall));
                    for (int y = StartComplex.minY(); y <= topY; y++) {
                        BlockState s = StartComplex.block(seed, hall, wx, y, wz);
                        if (s != null) put(chunk, secs, wx, y, wz, s);
                    }
                }
            }
        }
    }

    /** 전선 연결점: 이어진 상대 좌표를 블록 엔티티 자료로 기록. */
    private static void writeWires(ChunkAccess chunk, CityLayout.Column col, int wx, int wz) {
        for (DistrictLayout.Decor d : col.decor()) {
            if (d == null) continue;
            java.util.TreeMap<Integer, java.util.List<Long>> byY = new java.util.TreeMap<>();
            for (int[] link : DistrictLayout.wireLinks(d, wx, wz)) {
                byY.computeIfAbsent(link[0], k -> new java.util.ArrayList<>()).add(BlockPos.asLong(link[1], link[2], link[3]));
            }
            for (java.util.Map.Entry<Integer, java.util.List<Long>> e : byY.entrySet()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("id", TierCityMod.MODID + ":wire");
                tag.putInt("x", wx);
                tag.putInt("y", e.getKey());
                tag.putInt("z", wz);
                long[] arr = new long[e.getValue().size()];
                for (int i = 0; i < arr.length; i++) arr[i] = e.getValue().get(i);
                tag.putLongArray("Targets", arr);
                chunk.setBlockEntityNbt(tag);
            }
        }
    }

    /** 높이 y가 속한 층(그 층 판 아랫면부터 다음 층 판 아랫면 전까지). 맨 아래 판 아래(배관 공간)면 -1. 클라이언트 환경음용. */
    public static int layerAt(double y) {
        if (y < CityLayout.layerBottom(0)) return -1;
        int k = (int) Math.floor((y - CityLayout.layerBottom(0)) / CityLayout.LAYER_SPACING);
        return Math.min(k, TierCityConfig.params().layers() - 1);
    }

    /** 층 역할: "pipe"(판 아래), "ruins", "city", "facility", "summit". */
    public static String roleAt(int k) { return k < 0 ? "pipe" : lootTable(TierCityConfig.params(), k); }

    /** 이 층 위에 다른 판이 덮여 있는지(맨 위층이 아니면 true). */
    public static boolean deckAbove(int k) { return k < TierCityConfig.params().layers() - 1; }

    /** 층별 루트 테이블: 1층 폐허, 2층 도시, 3층 시설, 맨 위층. */
    static String lootTable(CityLayout.Params p, int k) {
        if (DistrictLayout.isFinalLayer(p, k)) return "summit";
        if (FacilityLayout.facilityLayer(p, k)) return "facility";
        if (Landmarks.cityLayer(p, k)) return "city";
        return "ruins";
    }

    private static void lootBarrel(ChunkAccess chunk, CityLayout.Params p, long seed, int k, int x, int y, int z, BlockState s) {
        boolean fuel = s.hasProperty(BlockStateProperties.FACING) && s.getValue(BlockStateProperties.FACING) != Direction.UP;   // 누운 통 = 연료
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:barrel");
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        tag.putString("LootTable", TierCityMod.MODID + ":chests/" + (fuel ? "fuel" : lootTable(p, k)));
        tag.putLong("LootTableSeed", CityLayout.hash(seed, x * 31 + y, z, 7403));
        chunk.setBlockEntityNbt(tag);
    }

    /** 잠수함 보관함(캐비닛, 탄약 상자): 탄약과 전투식량이 많은 잠수함 루트. */
    private static void lootLocker(ChunkAccess chunk, long seed, int x, int y, int z) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", TierCityMod.MODID + ":locker");
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        tag.putString("LootTable", TierCityMod.MODID + ":chests/submarine");
        tag.putLong("LootTableSeed", CityLayout.hash(seed, x * 31 + y, z, 7404));
        chunk.setBlockEntityNbt(tag);
    }

    /** 장식 단계: 템플릿 구조물(.nbt)을 빈 땅에 놓는다. */
    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        TemplatePlacer.place(level, chunk);
    }

    @Override public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
                                       StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) { }

    @Override public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) { }

    /** 수조 시설의 수조와 잠수함 독 물에 개량어를 놓는다(청크마다 몇 마리, 사라지지 않음). */
    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        net.minecraft.world.level.ChunkPos cp = region.getCenter();
        CityLayout.Params p = TierCityConfig.params();
        long seed = layoutSeed(region.getLevel().getChunkSource().randomState());
        int cx = cp.getMiddleBlockX(), cz = cp.getMiddleBlockZ();
        // 공사 현장의 건설 기계: 시작 자리가 이 청크에 있으면 하나 놓는다
        for (int k = 0; k < p.layers(); k++) {
            for (DistrictLayout.Works w : DistrictLayout.worksNear(p, seed, k, cx, cz)) {
                if ((w.spawnX() >> 4) != cp.x || (w.spawnZ() >> 4) != cp.z) continue;
                ConstructionMachine m = TierCityMod.MACHINE.get().create(region.getLevel());
                if (m == null) continue;
                m.setJob(w);
                region.addFreshEntity(m);
            }
        }
        for (CityLayout.Elev e : CityLayout.elevatorsNear(p, seed, cx, cz)) {   // 탑 바깥 승강기 객실(아래 승강장)
            if ((net.minecraft.util.Mth.floor(e.carX()) >> 4) != cp.x || (net.minecraft.util.Mth.floor(e.carZ()) >> 4) != cp.z) continue;
            ElevatorCar car = TierCityMod.ELEVATOR.get().create(region.getLevel());
            if (car == null) continue;
            car.setSite(e);
            region.addFreshEntity(car);
        }
        for (int k = 0; k < p.layers(); k++) {
            if (!FacilityLayout.facilityLayer(p, k)) continue;
            FacilityLayout.FacSite s = FacilityLayout.siteAt(p, seed, k, cx, cz);
            if (s == null || (s.type != FacilityLayout.AQUARIUM && s.type != FacilityLayout.DOCK)) continue;
            if (s.type == FacilityLayout.AQUARIUM) {                    // 뒷벽을 허무는 건설 기계(위 공간이 넉넉할 때)
                DistrictLayout.Works job = FacilityLayout.aquaJob(seed, s);
                if ((job.spawnX() >> 4) == cp.x && (job.spawnZ() >> 4) == cp.z && s.ceil - s.base >= job.H + 32) {
                    ConstructionMachine m = TierCityMod.MACHINE.get().create(region.getLevel());
                    if (m != null) {
                        m.setJob(job);
                        region.addFreshEntity(m);
                    }
                }
            }
            if (s.type == FacilityLayout.AQUARIUM) {                    // 자율 관리 기계: 가운데 통로에 하나, 가끔 옆 통로에 하나 더
                for (int u : new int[]{0, CityLayout.hash01(seed, s.cx, s.cz, 7406) < 0.5 ? -24 : 24}) {
                    if (u != 0 && CityLayout.hash01(seed, s.cz, s.cx, 7407) >= 0.4) continue;
                    int wx = s.ux ? s.cx + u : s.cx, wz = s.ux ? s.cz : s.cz + u;
                    if ((wx >> 4) != cp.x || (wz >> 4) != cp.z) continue;
                    CaretakerRobot c = TierCityMod.CARETAKER.get().create(region.getLevel());
                    if (c == null) continue;
                    BlockPos at = new BlockPos(wx, s.base + 1, wz);
                    c.moveTo(wx + 0.5, s.base + 1, wz + 0.5, (float) (CityLayout.hash01(seed, wx, wz, 7408) * 360.0), 0.0F);
                    c.setHome(at);
                    c.finalizeSpawn(region, region.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION, null, null);
                    region.addFreshEntity(c);
                }
            }
            net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(CityLayout.hash(seed, cp.x, cp.z, 7405));
            int tries = s.type == FacilityLayout.AQUARIUM ? 10 : 3, put = 0, max = s.type == FacilityLayout.AQUARIUM ? 5 : 2;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int t = 0; t < tries && put < max; t++) {
                pos.set(cp.getMinBlockX() + r.nextInt(16), s.base + 2 + r.nextInt(8), cp.getMinBlockZ() + r.nextInt(16));
                if (!region.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) || !region.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER)) continue;
                ImprovedFish f = TierCityMod.FISH.get().create(region.getLevel());
                if (f == null) continue;
                f.moveTo(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, r.nextFloat() * 360.0F, 0.0F);
                f.setPersistenceRequired();
                f.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION, null, null);
                region.addFreshEntityWithPassengers(f);
                put++;
            }
        }
    }

    @Override public int getGenDepth() { return CityLayout.HEIGHT; }

    @Override public int getSeaLevel() { return CityLayout.MIN_Y; }

    @Override public int getMinY() { return CityLayout.MIN_Y; }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return CityLayout.column(TierCityConfig.params(), layoutSeed(random), x, z).topSolid() + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        long seed = layoutSeed(random);
        CityLayout.Column col = CityLayout.column(TierCityConfig.params(), seed, x, z);
        BlockState[] states = new BlockState[CityLayout.HEIGHT];
        for (int i = 0; i < states.length; i++) {
            states[i] = CityLayout.block(seed, col, x, CityLayout.MIN_Y + i, z);
        }
        return new NoiseColumn(CityLayout.MIN_Y, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        CityLayout.Params p = TierCityConfig.params();
        info.add("TierCity radius=" + p.radius() + " layers=" + p.layers());
    }
}
