package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 템플릿 구조물 배치: data/tiercity/structures/{ruins|city|facility|summit}/*.nbt 를 그 층의 빈 땅(TemplateSites)에 놓는다.
 * 큰길 위 차량 잔해는 {층}_road 폴더(길 방향으로 돌려 차선에 놓음).
 * 청크마다 그 청크 안에 들어오는 부분만 놓는다(청크 경계를 넘는 템플릿도 이어진다). 공기는 무시(주변 땅을 깎지 않음).
 * 모드팩이나 데이터팩으로 .nbt 를 더 넣으면 자동으로 섞여 나온다(구조물 블록으로 저장한 것 그대로).
 */
final class TemplatePlacer {
    private TemplatePlacer() {}

    private static final Map<String, List<ResourceLocation>> LISTS = new ConcurrentHashMap<>();

    private static List<ResourceLocation> templates(StructureTemplateManager mgr, String folder) {
        return LISTS.computeIfAbsent(folder, f -> mgr.listTemplates()
                .filter(id -> id.getNamespace().equals(TierCityMod.MODID) && id.getPath().startsWith(f + "/"))
                .sorted()
                .collect(Collectors.toList()));
    }

    /** 서버가 바뀌면(다른 월드를 열면) 목록을 다시 읽는다. */
    static void reset() {
        LISTS.clear();
    }

    static void place(WorldGenLevel level, ChunkAccess chunk) {
        ServerLevel sl = level.getLevel();
        if (sl.getServer() == null) return;
        long seed = LayeredCityChunkGenerator.layoutSeed(sl.getChunkSource().randomState());
        CityLayout.Params p = TierCityConfig.params();
        ChunkPos cp = chunk.getPos();
        List<TemplateSites.Spot> spots = TemplateSites.spotsNear(p, seed, cp.getMinBlockX(), cp.getMinBlockZ());
        if (spots.isEmpty()) return;
        StructureTemplateManager mgr = sl.getServer().getStructureManager();
        BoundingBox box = new BoundingBox(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(),
                cp.getMaxBlockX(), level.getMaxBuildHeight() - 1, cp.getMaxBlockZ());
        for (TemplateSites.Spot s : spots) {
            List<ResourceLocation> list = templates(mgr, LayeredCityChunkGenerator.lootTable(p, s.k()) + (s.road() ? "_road" : ""));
            if (list.isEmpty()) continue;
            StructureTemplate t = mgr.getOrCreate(list.get(s.pick() % list.size()));
            Vec3i size = t.getSize();
            if (size.getX() > 2 * TemplateSites.R + 1 || size.getZ() > 2 * TemplateSites.R + 1) continue;   // 검사한 발자국보다 큼
            BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
            BlockPos pos = new BlockPos(s.x() - size.getX() / 2, s.y(), s.z() - size.getZ() / 2);
            StructurePlaceSettings st = new StructurePlaceSettings()
                    .setRotation(Rotation.values()[s.rot()])
                    .setRotationPivot(pivot)
                    .setBoundingBox(box)
                    .setIgnoreEntities(true)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
            t.placeInWorld(level, pos, pos, st, RandomSource.create(CityLayout.hash(seed, s.x(), s.z(), 9805)), 2);
        }
    }
}
