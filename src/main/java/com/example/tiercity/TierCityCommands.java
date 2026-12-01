package com.example.tiercity;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /tiercity locate temple|airbase|powerplant|lockers|station|museum|aquarium|submarine|core : 가장 가까운 랜드마크 좌표(관리자 권한).
 * 사원/공군 기지는 2층, 나머지는 3층(시설층).
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID)
public final class TierCityCommands {
    private TierCityCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("tiercity")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("locate")
                        .then(Commands.literal("temple").executes(ctx -> locate(ctx.getSource(), false, Landmarks.TEMPLE, "temple")))
                        .then(Commands.literal("airbase").executes(ctx -> locate(ctx.getSource(), false, Landmarks.AIRBASE, "airbase")))
                        .then(Commands.literal("powerplant").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.POWER, "powerplant")))
                        .then(Commands.literal("lockers").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.LOCKERS, "lockers")))
                        .then(Commands.literal("station").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.STATION, "station")))
                        .then(Commands.literal("museum").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.MUSEUM, "museum")))
                        .then(Commands.literal("aquarium").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.AQUARIUM, "aquarium")))
                        .then(Commands.literal("submarine").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.DOCK, "submarine")))
                        .then(Commands.literal("core").executes(ctx -> locate(ctx.getSource(), true, FacilityLayout.CORE, "core")))
                        .then(Commands.literal("construction").executes(ctx -> locateWorks(ctx.getSource())))
                        .then(Commands.literal("demolition").executes(ctx -> locateWorks(ctx.getSource())))
                        .then(Commands.literal("elevator").executes(ctx -> locateElevator(ctx.getSource())))));
    }

    /** 가장 가까운 탑 바깥 승강기(지금 층에 승강장이 있는 것 우선). 그 층 승강장 앞으로 이동. */
    private static int locateElevator(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) {
            source.sendFailure(Component.translatable("message.tiercity.not_city"));
            return 0;
        }
        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        CityLayout.Params params = TierCityConfig.params();
        Component name = Component.translatable("tiercity.site.elevator");
        Vec3 pos = source.getPosition();
        int here = LayeredCityChunkGenerator.layerAt(pos.y);
        int ci = Math.floorDiv((int) Math.floor(pos.x) + CityLayout.PILLAR_SPACING / 2, CityLayout.PILLAR_SPACING);
        int cj = Math.floorDiv((int) Math.floor(pos.z) + CityLayout.PILLAR_SPACING / 2, CityLayout.PILLAR_SPACING);
        int bx = 0, by = 0, bz = 0;
        double bestD = Double.MAX_VALUE;
        for (int r = 0; r <= 40; r++) {
            for (int i = ci - r; i <= ci + r; i++) {
                for (int j = cj - r; j <= cj + r; j++) {
                    if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
                    int tx = i * CityLayout.PILLAR_SPACING, tz = j * CityLayout.PILLAR_SPACING;
                    for (CityLayout.Elev e : CityLayout.elevatorsNear(params, seed, tx, tz)) {
                        boolean top = here == e.k + 1;
                        int sx = e.wx(e.r0 + 8, 0), sz = e.wz(e.r0 + 8, 0);
                        double d = Math.hypot(sx - pos.x, sz - pos.z) + (here == e.k || top ? 0 : 100000);
                        if (d < bestD) { bestD = d; bx = sx; by = (top ? e.yT : e.yB) + 1; bz = sz; }
                    }
                }
            }
            if (bestD < 100000 && (r - 1) * CityLayout.PILLAR_SPACING > bestD) break;
        }
        if (bestD == Double.MAX_VALUE) {
            source.sendFailure(Component.translatable("message.tiercity.site_not_found", name));
            return 0;
        }
        final int fx = bx, fy = by, fz = bz, dist = (int) Math.round(Math.hypot(bx - pos.x, bz - pos.z));
        String tp = "/tp @s " + fx + " " + fy + " " + fz;
        source.sendSuccess(() -> Component.translatable("message.tiercity.site_found", name, fx, fy, fz, dist)
                .withStyle(st -> st.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tp)))), false);
        return 1;
    }

    /** 가장 가까운 철거 현장(1·2층; 1·2층에 있으면 그 층만). 기계가 다니는 길 끝으로 이동. */
    private static int locateWorks(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) {
            source.sendFailure(Component.translatable("message.tiercity.not_city"));
            return 0;
        }
        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        CityLayout.Params params = TierCityConfig.params();
        Component name = Component.translatable("tiercity.site.construction");
        Vec3 pos = source.getPosition();
        int here = LayeredCityChunkGenerator.layerAt(pos.y);
        int[] layers = here == 0 || (here == 1 && Landmarks.cityLayer(params, 1)) ? new int[]{here} : new int[]{0, 1};
        int bx = 0, by = 0, bz = 0;
        double bestD = Double.MAX_VALUE;
        for (int k : layers) {
            if (k != 0 && !Landmarks.cityLayer(params, k)) continue;
            int ci = DistrictLayout.cellX(seed, k, (int) Math.floor(pos.x)), cj = DistrictLayout.cellZ(seed, k, (int) Math.floor(pos.z));
            for (int r = 0; r <= 10; r++) {
                for (int i = ci - r; i <= ci + r; i++) {
                    for (int j = cj - r; j <= cj + r; j++) {
                        if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
                        for (DistrictLayout.Works w : DistrictLayout.worksInLot(params, seed, k, i, j)) {
                            int a = Math.max(w.A0 + 1, w.a0 - 5);
                            int sx = w.wx(a, w.laneB), sz = w.wz(a, w.laneB);
                            double d = Math.hypot(sx - pos.x, sz - pos.z);
                            if (d < bestD) { bestD = d; bx = sx; by = w.base + 1; bz = sz; }
                        }
                    }
                }
                if (bestD < Double.MAX_VALUE && (r - 1) * DistrictLayout.ROAD_SPACING > bestD) break;
            }
        }
        if (bestD == Double.MAX_VALUE) {
            source.sendFailure(Component.translatable("message.tiercity.site_not_found", name));
            return 0;
        }
        final int fx = bx, fy = by, fz = bz, dist = (int) Math.round(bestD);
        String tp = "/tp @s " + fx + " " + fy + " " + fz;
        source.sendSuccess(() -> Component.translatable("message.tiercity.site_found", name, fx, fy, fz, dist)
                .withStyle(st -> st.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tp)))), false);
        return 1;
    }

    /** (x, z)의 k층에서 서 있을 수 있는 높이(장식·돌무더기·눈 포함). 판이 없으면 fallback. */
    private static int standY(CityLayout.Params p, long seed, int k, int x, int z, int fallback) {
        CityLayout.Column c = CityLayout.column(p, seed, x, z);
        if (k >= c.layers().length || c.layers()[k] == null) return fallback;
        DistrictLayout.Decor d = c.decor()[k];
        if (d != null && d.st == null) return d.standY();
        return d != null ? Math.max(d.standY(), fallback) : c.layers()[k].standY();
    }

    private static int locate(CommandSourceStack source, boolean facility, int type, String key) {
        ServerLevel level = source.getLevel();
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) {
            source.sendFailure(Component.translatable("message.tiercity.not_city"));
            return 0;
        }
        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        CityLayout.Params params = TierCityConfig.params();
        Component name = Component.translatable("tiercity.site." + key);
        Vec3 pos = source.getPosition();
        int ci = Math.floorDiv((int) Math.floor(pos.x), Landmarks.CELL);
        int cj = Math.floorDiv((int) Math.floor(pos.z), Landmarks.CELL);
        int bx = 0, by = 0, bz = 0;
        double bestD = Double.MAX_VALUE;
        int scanned = 0, anySite = 0;
        int[] byType = new int[8];
        for (int r = 0; r <= 40; r++) {
            for (int i = ci - r; i <= ci + r; i++) {
                for (int j = cj - r; j <= cj + r; j++) {
                    if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) != r) continue;
                    int sx, sy, sz;
                    scanned++;
                    if (facility) {
                        FacilityLayout.FacSite s = FacilityLayout.site(params, seed, 2, i, j);
                        if (s != null) { anySite++; if (s.type >= 0 && s.type < byType.length) byType[s.type]++; }
                        if (s == null || s.type != type) continue;
                        // 구조물 바깥 서쪽 가장자리 앞(블록 속에 갇히지 않게)
                        sx = s.x0 - 3; sz = s.cz; sy = standY(params, seed, 2, sx, sz, s.base + 1);
                    } else {
                        Landmarks.Site s = Landmarks.site(params, seed, 1, i, j);
                        if (s == null || s.type != type) continue;
                        // 정면 계단 앞 바깥 땅(기초 속으로 들어가지 않게)
                        int[] w = s.world(0, s.hv + 4);
                        sx = w[0]; sz = w[1]; sy = standY(params, seed, 1, sx, sz, s.base + 1);
                    }
                    double d = Math.hypot(sx - pos.x, sz - pos.z);
                    if (d < bestD) { bestD = d; bx = sx; by = sy; bz = sz; }
                }
            }
            if (bestD < Double.MAX_VALUE && r * Landmarks.CELL > bestD + Landmarks.CELL) break;
        }
        if (bestD == Double.MAX_VALUE) {
            source.sendFailure(Component.translatable("message.tiercity.site_not_found", name));
            if (facility) {
                // 원인 확인용: 둘러본 칸 수와 종류별 개수(1 발전소 2 사물함 3 역 4 박물관 5 수조 6 잠수함 7 코어)
                String diag = "scanned=" + scanned + " sites=" + anySite + " byType=" + java.util.Arrays.toString(byType)
                        + " layers=" + params.layers() + " radius=" + params.radius() + " r3=" + Math.round(params.layerRadius(2)) + " seed=" + seed;
                source.sendFailure(Component.literal(diag));
                com.mojang.logging.LogUtils.getLogger().warn("tiercity locate {} failed: {}", key, diag);
            }
            return 0;
        }
        final int fx = bx, fy = by, fz = bz, dist = (int) Math.round(bestD);
        String tp = "/tp @s " + fx + " " + fy + " " + fz;
        source.sendSuccess(() -> Component.translatable("message.tiercity.site_found", name, fx, fy, fz, dist)
                .withStyle(st -> st.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tp)))), false);
        return 1;
    }
}
