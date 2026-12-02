package com.example.tiercity.client;

import com.example.tiercity.CityLayout;
import com.example.tiercity.LayeredCityChunkGenerator;
import com.example.tiercity.TierCityConfig;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 성능 측정(개발용, `gradlew.bat runClient -Pbench=이름`일 때만 동작): 시작 화면에서 고정 시드로 새 층상 도시 세계(관전 모드)를 만들고,
 * 연락탑 광장 두 층에서 서서 / 위층·아래층을 일정 속도로 날아가며 프레임 시간을 재서 run/bench/result.txt에 쓰고 게임을 끈다.
 * 같은 이름의 JFR 기록(run/bench/이름.jfr)이 함께 남는다(build.gradle).
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class Bench {
    private static final String LABEL = System.getProperty("tiercity.bench");
    private static final long SEED = 20261202L;
    private static final double SPEED = 0.6;            // 날아가는 속도(칸/틱 = 12칸/초)

    private record Phase(String name, double x, double y, double z, float yaw, float pitch, double vx, double vz, int warm, int measure, boolean rain, long time) {
        Phase(String name, double x, double y, double z, float yaw, float pitch, double vx, double vz, int warm, int measure) {
            this(name, x, y, z, yaw, pitch, vx, vz, warm, measure, false, -1);
        }
    }

    private static int stage;                            // 0 시작 화면 대기, 1 세계 만드는 중, 2 측정 중, 3 끝
    private static List<Phase> phases;
    private static int pi, tick, shotPhase = -1;
    private static long lastFrame, measureStart;
    private static float[] frames = new float[1 << 16];
    private static int nFrames;
    private static final StringBuilder OUT = new StringBuilder();

    private Bench() {}

    public static boolean active() { return LABEL != null; }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Init.Post e) {
        if (LABEL == null || stage != 0 || !(e.getScreen() instanceof TitleScreen)) return;
        stage = 1;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(260);
        mc.options.renderDistance().set(12);
        mc.options.simulationDistance().set(12);
        mc.tell(() -> {
            String name = "bench-" + LABEL + "-" + System.currentTimeMillis();
            LevelSettings ls = new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            ResourceKey<net.minecraft.world.level.levelgen.presets.WorldPreset> key =
                    ResourceKey.create(Registries.WORLD_PRESET, new ResourceLocation(TierCityMod.MODID, "layered_city"));
            mc.createWorldOpenFlows().createFreshLevel(name, ls, new WorldOptions(SEED, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(key).value().createWorldDimensions());
        });
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (LABEL == null || e.phase != TickEvent.Phase.START || stage < 1 || stage > 2) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer pl = mc.player;
        IntegratedServer srv = mc.getSingleplayerServer();
        if (pl == null || mc.level == null || srv == null || mc.screen != null) return;
        if (stage == 1) {
            OUT.append("== ").append(LABEL).append(" (seed ").append(SEED).append(", radius ").append(TierCityConfig.params().radius())
                    .append(", layers ").append(TierCityConfig.params().layers()).append(")\n");
            phases = plan(srv);
            stage = 2;
            pi = 0;
            tick = 0;
        }
        Phase p = phases.get(pi);
        int t = Math.max(0, tick - p.warm);
        double x = p.x + p.vx * t, z = p.z + p.vz * t;
        pl.setPos(x, p.y, z);
        pl.setDeltaMovement(0, 0, 0);
        pl.setYRot(p.yaw);
        pl.setXRot(p.pitch);
        pl.yRotO = p.yaw;
        pl.xRotO = p.pitch;
        pl.yHeadRot = p.yaw;
        if (tick == 0 && p.rain) srv.execute(() -> srv.overworld().setWeatherParameters(0, 12000, true, false));
        if (tick == 0 && p.time >= 0) srv.execute(() -> srv.overworld().setDayTime(p.time));
        if (tick == p.warm) { nFrames = 0; measureStart = System.currentTimeMillis(); }
        tick++;
        if (tick >= p.warm + p.measure) {
            report(mc, srv, p);
            pi++;
            tick = 0;
            if (pi >= phases.size()) {
                stage = 3;
                write();
                TierCityMod.LOGGER.info("[bench] done");
                // JFR 기록은 바깥에서 jcmd로 받아 간 뒤(bench/release 파일이 생기면) 또는 2분 뒤에 끈다
                Thread th = new Thread(() -> {
                    long until = System.currentTimeMillis() + 120_000;
                    while (System.currentTimeMillis() < until && !Files.exists(Path.of("bench", "release"))) {
                        try { Thread.sleep(500); } catch (InterruptedException ignored) { break; }
                    }
                    try { Files.deleteIfExists(Path.of("bench", "release")); } catch (IOException ignored) {}
                    mc.execute(mc::stop);
                }, "tiercity-bench-exit");
                th.setDaemon(true);
                th.start();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent e) {
        if (LABEL == null || e.phase != TickEvent.Phase.END || stage != 2) return;
        // 측정 전 준비 시간 끝 무렵 화면 한 장(run/screenshots/bench-이름-단계.png, 렌더러끼리 모습 비교용)
        if (phases != null && pi != shotPhase && tick >= phases.get(pi).warm - 5 && tick < phases.get(pi).warm) {
            shotPhase = pi;
            Minecraft mc = Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory, "bench-" + LABEL + "-" + pi + ".png", mc.getMainRenderTarget(), msg -> {});
        }
        long now = System.nanoTime();
        if (lastFrame != 0 && phases != null && tick > phases.get(pi).warm && nFrames < frames.length) {
            frames[nFrames++] = (now - lastFrame) / 1.0e6F;
        }
        lastFrame = now;
    }

    /** 측정 자리: 스폰에서 가장 가까운, 0층→1층 승강기가 있는 탑의 광장(승강장 앞 8칸)과 그 바깥 방향. */
    private static List<Phase> plan(IntegratedServer srv) {
        CityLayout.Params p = TierCityConfig.params();
        long seed = LayeredCityChunkGenerator.layoutSeed(srv.overworld().getChunkSource().randomState());
        CityLayout.Elev best = null;
        double bd = Double.MAX_VALUE;
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) {
            for (CityLayout.Elev el : CityLayout.elevatorsNear(p, seed, i * CityLayout.PILLAR_SPACING, j * CityLayout.PILLAR_SPACING)) {
                if (el.k != 0) continue;
                double d = Math.hypot(el.cx - p.spawnX(), el.cz - p.spawnZ());
                if (d < bd) { bd = d; best = el; }
            }
        }
        List<Phase> out = new ArrayList<>();
        if (best == null) {
            OUT.append("승강기 있는 탑을 찾지 못함\n");
            return out;
        }
        double sx = best.wx(best.r0 + 8, 0) + 0.5, sz = best.wz(best.r0 + 8, 0) + 0.5;
        float outYaw = (float) Math.toDegrees(Math.atan2(-best.ox, best.oz)), inYaw = outYaw + 180F;
        double y0 = best.yB + 1, y1 = best.yT + 1;
        double sideX = -best.oz, sideZ = best.ox;
        float sideYaw = (float) Math.toDegrees(Math.atan2(-sideX, sideZ));
        OUT.append(String.format("탑 (%d, %d), 승강장 앞 (%.0f, %.0f), 0층 %.0f, 1층 %.0f%n", best.cx, best.cz, sx, sz, y0, y1));
        if (LABEL.startsWith("shot")) {
            // 촬영만(렌더러끼리 모습 비교): 판 아랫면 하늘 창(낮·밤), 비 오는 광장
            double ux = sx + best.ox * 40, uz = sz + best.oz * 40, uy = CityLayout.layerBottom(1) - 14;
            out.add(new Phase("0층 광장, 바깥을 봄", sx, y0 + 1.6, sz, outYaw, 0F, 0, 0, 900, 40));
            out.add(new Phase("1층 판 아래 14칸에서 올려다봄(낮)", ux, uy, uz, outYaw, -70F, 0, 0, 200, 40, false, 6000));
            out.add(new Phase("1층 판 아래 14칸에서 올려다봄(밤)", ux, uy, uz, outYaw, -70F, 0, 0, 200, 40, false, 18000));
            out.add(new Phase("비 오는 0층 광장, 비스듬히 올려다봄", sx, y0 + 1.6, sz, outYaw, -20F, 0, 0, 600, 40, true, 6000));
            return out;
        }
        out.add(new Phase("0층 광장, 바깥을 봄", sx, y0 + 1.6, sz, outYaw, 0F, 0, 0, 900, 300));
        out.add(new Phase("0층 광장, 탑을 올려다봄", sx, y0 + 1.6, sz, inYaw, -35F, 0, 0, 40, 200));
        out.add(new Phase("1층 광장, 바깥을 봄", sx, y1 + 1.6, sz, outYaw, 0F, 0, 0, 600, 300));
        out.add(new Phase("1층 위 40칸을 바깥으로 날아감(12칸/초)", sx, y1 + 40, sz, outYaw, 0F, best.ox * SPEED, best.oz * SPEED, 60, 1200));
        double ex = sx + best.ox * SPEED * 1200, ez = sz + best.oz * SPEED * 1200;
        out.add(new Phase("1층 날아간 끝에서 멈춤", ex, y1 + 40, ez, outYaw, 0F, 0, 0, 200, 300));
        out.add(new Phase("0층 위 160칸을 옆으로 날아감(12칸/초)", sx, y0 + 160, sz, sideYaw, 0F, sideX * SPEED, sideZ * SPEED, 400, 900));
        // 맨 끝(앞 단계 비교에 영향 없음): 비 오는 0층 광장에서 위층 판을 비스듬히 올려다봄(판 아래 비 줄기·하늘 창 모습 확인용)
        out.add(new Phase("비 오는 0층 광장, 비스듬히 올려다봄", sx, y0 + 1.6, sz, outYaw, -20F, 0, 0, 400, 300, true, -1));
        return out;
    }

    private static void report(Minecraft mc, IntegratedServer srv, Phase p) {
        float[] f = Arrays.copyOf(frames, nFrames);
        Arrays.sort(f);
        double sum = 0;
        int over50 = 0, over100 = 0;
        for (float v : f) {
            sum += v;
            if (v > 50) over50++;
            if (v > 100) over100++;
        }
        int n = f.length;
        double avg = n == 0 ? 0 : sum / n;
        long[] tt = srv.tickTimes;
        long tmax = 0;
        for (long v : tt) tmax = Math.max(tmax, v);
        OUT.append(String.format("%s [%d %d]%n  프레임 %d, 평균 %.1fms(%.0f fps), 중앙 %.1f, 95%% %.1f, 99%% %.1f, 최대 %.1f, 50ms 넘음 %d, 100ms 넘음 %d%n",
                p.name, measureStart, System.currentTimeMillis(), n, avg, avg > 0 ? 1000 / avg : 0, pct(f, 0.5), pct(f, 0.95), pct(f, 0.99), n == 0 ? 0 : f[n - 1], over50, over100));
        OUT.append(String.format("  서버 틱 평균 %.1fms, 최근 100틱 최대 %.1fms, 청크 %d, 그린 구역 %d, 엔티티 %d, 하늘 창 메시 %d%n",
                srv.getAverageTickTime(), tmax / 1.0e6, mc.level.getChunkSource().getLoadedChunksCount(),
                mc.levelRenderer.countRenderedChunks(), mc.level.getEntityCount(), SkyWindowRenderer.meshCount()));
        TierCityMod.LOGGER.info("[bench] {}", OUT.substring(OUT.lastIndexOf(p.name)));
    }

    private static double pct(float[] sorted, double q) {
        if (sorted.length == 0) return 0;
        return sorted[Math.min(sorted.length - 1, (int) Math.floor(q * sorted.length))];
    }

    private static void write() {
        try {
            Path dir = Path.of("bench");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("result.txt"), OUT.toString() + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            TierCityMod.LOGGER.error("bench result", ex);
        }
    }
}
