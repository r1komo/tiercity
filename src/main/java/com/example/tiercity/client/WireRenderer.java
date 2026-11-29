package com.example.tiercity.client;

import com.example.tiercity.FixtureBlocks;
import com.example.tiercity.TierCityMod;
import com.example.tiercity.WireBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** 전선: 두 연결점 사이를 늘어진 곡선(가는 끈 16마디)으로 그린다. 완목은 두 가닥, 벽 연결점은 한 가닥. */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class WireRenderer implements BlockEntityRenderer<WireBlockEntity> {
    private static final ResourceLocation TEX = new ResourceLocation(TierCityMod.MODID, "textures/block/power_line.png");
    private static final int SEGS = 16;
    private static final float W = 0.035F;                 // 전선 반 굵기

    public WireRenderer(BlockEntityRendererProvider.Context ctx) {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TierCityMod.WIRE_BE.get(), WireRenderer::new);
    }

    @Override
    public boolean shouldRenderOffScreen(WireBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 160; }

    /** 이 블록의 전선이 걸리는 점들(월드 좌표). */
    static List<Vec3> points(BlockState st, BlockPos p) {
        List<Vec3> out = new ArrayList<>(2);
        if (st.getBlock() instanceof FixtureBlocks.Crossarm) {
            double y = p.getY() + 15 / 16.0;
            if (st.getValue(FixtureBlocks.Crossarm.AXIS) == Direction.Axis.X) {
                out.add(new Vec3(p.getX() + 2 / 16.0, y, p.getZ() + 0.5));
                out.add(new Vec3(p.getX() + 14 / 16.0, y, p.getZ() + 0.5));
            } else {
                out.add(new Vec3(p.getX() + 0.5, y, p.getZ() + 2 / 16.0));
                out.add(new Vec3(p.getX() + 0.5, y, p.getZ() + 14 / 16.0));
            }
        } else if (st.getBlock() instanceof FixtureBlocks.Anchor) {
            Direction f = st.getValue(HorizontalDirectionalBlock.FACING);
            out.add(new Vec3(p.getX() + 0.5 + f.getStepX() * 0.19, p.getY() + 10 / 16.0, p.getZ() + 0.5 + f.getStepZ() * 0.19));
        } else {
            out.add(Vec3.atCenterOf(p));
        }
        return out;
    }

    /** 전선 모양은 한 번 계산해 둔다(매 프레임 새로 만들지 않음). 상대 쪽 청크가 아직 없으면 다음에 다시 계산. */
    private static final class Geo {
        float[] verts;          // 사각형마다 꼭짓점 4개 x (x, y, z), 블록 기준 상대 좌표
        long[] lightAt;         // 사각형마다 밝기를 읽을 칸
        float[] farVerts;       // 멀리서 쓰는 거친 모양(마디 5개)
        long[] farLightAt;
        int[] light, farLight;  // 밝기 캐시(LIGHT_EVERY틱마다 다시 읽음)
        long lightTick = Long.MIN_VALUE, builtTick;
        boolean complete;
        long[] targets;
        List<Dangle> dangles = new ArrayList<>();   // 끊어져 늘어진 전선(매 프레임 바람에 흔들리게 다시 그림)
    }

    /**
     * 끊어진 전선 한 가닥: 연결점 a에서 끊긴 쪽(dir)으로 조금 뻗다가 무게로 거의 수직으로 늘어진다.
     * 끝이 땅에 닿으면 남은 길이는 땅 위에 눕는다. 공중에 뜬 부분은 바람에 천천히 흔들린다.
     */
    private static final class Dangle {
        Vec3 a, dir;            // 연결점, 끊긴 쪽 수평 방향(단위)
        double len, reach;      // 전선 길이, 수평으로 뻗는 거리
        double groundY;         // 끝 아래 땅 높이(없으면 아주 낮음)
        double phase, amp;
        int light;              // 밝기 캐시
        List<Vec3> still;       // 멀리서는 흔들림 없이 이 모양 그대로
    }

    private static final int LIGHT_EVERY = 20;      // 밝기는 1초마다만 다시 읽는다(매 프레임 읽으면 무거움)
    private static final double FAR = 64.0 * 64.0;  // 이보다 멀면 거친 모양, 끊어진 선은 흔들지 않음

    private static final java.util.WeakHashMap<WireBlockEntity, Geo> CACHE = new java.util.WeakHashMap<>();
    private static final BlockPos.MutableBlockPos MPOS = new BlockPos.MutableBlockPos();

    @Override
    public void render(WireBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || be.targets().length == 0) return;
        long now = level.getGameTime();
        Geo g = CACHE.get(be);
        // 상대 청크가 아직 없어 덜 만든 모양은 1초마다만 다시 시도(매 프레임 다시 만들면 무거움)
        if (g == null || g.targets != be.targets() || (!g.complete && Math.abs(now - g.builtTick) >= LIGHT_EVERY)) {
            g = build(level, be);
            g.builtTick = now;
            CACHE.put(be, g);
        }
        if (Math.abs(now - g.lightTick) >= LIGHT_EVERY) {
            g.lightTick = now;
            g.light = lights(level, g.lightAt);
            g.farLight = lights(level, g.farLightAt);
            for (Dangle d : g.dangles) d.light = LevelRenderer.getLightColor(level, MPOS.set(BlockPos.containing(d.a.x, d.a.y - Math.min(d.len, 3.0), d.a.z)));
        }
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean far = cam.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) > FAR;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float[] v = far ? g.farVerts : g.verts;
        int[] lc = far ? g.farLight : g.light;
        for (int q = 0; q < lc.length; q++) {
            int li = lc[q];
            int o = q * 12;
            vtx(vc, m, n, v[o], v[o + 1], v[o + 2], 0, 0, li);
            vtx(vc, m, n, v[o + 3], v[o + 4], v[o + 5], 1, 0, li);
            vtx(vc, m, n, v[o + 6], v[o + 7], v[o + 8], 1, 1, li);
            vtx(vc, m, n, v[o + 9], v[o + 10], v[o + 11], 0, 1, li);
        }
        if (!g.dangles.isEmpty()) {
            double time = (level.getGameTime() % 24000L) + partialTick;
            List<Vec3> pts = new ArrayList<>(DSEGS + 2);
            for (Dangle d : g.dangles) {
                List<Vec3> use = pts;
                if (far) {
                    if (d.still == null) { d.still = new ArrayList<>(); dangle(d, 0.0, d.still); }
                    use = d.still;
                } else dangle(d, time, pts);
                tube(vc, m, n, be.getBlockPos(), use, d.light);
            }
        }
    }

    private static final int DSEGS = 14;

    /** 늘어진 전선의 점들: 이차 베지어(연결점 → 끊긴 쪽으로 뻗은 점 → 아래로 늘어진 끝) + 바람 흔들림 + 땅에 누운 부분. */
    private static void dangle(Dangle d, double time, List<Vec3> pts) {
        pts.clear();
        Vec3 side = new Vec3(-d.dir.z, 0, d.dir.x);
        double drop = Math.max(0.6, d.len - d.reach);
        double endY = Math.max(d.groundY + 0.06, d.a.y - drop);
        double rest = Math.max(0, (d.groundY + 0.06) - (d.a.y - drop));   // 땅에 닿고 남은 길이
        boolean grounded = rest > 0.05;
        // 연결점에서 살짝 꺾인 뒤 곧장 아래로(무게로 축 늘어짐)
        Vec3 p1 = d.a.add(d.dir.scale(d.reach)).add(0, -Math.min(1.0, 0.08 * d.len), 0);
        Vec3 p2 = new Vec3(d.a.x + d.dir.x * d.reach * 0.8, endY, d.a.z + d.dir.z * d.reach * 0.8);
        // 바람: 느린 흔들림 두 개를 겹침(전선마다 위상이 다름). 땅에 닿은 끝은 덜 흔들림
        double w = Math.sin(time * 0.045 + d.phase) * 0.7 + Math.sin(time * 0.11 + d.phase * 1.7) * 0.3;
        double w2 = Math.sin(time * 0.06 + d.phase * 0.5);
        for (int i = 0; i <= DSEGS; i++) {
            double t = i / (double) DSEGS, u = 1 - t;
            Vec3 p = d.a.scale(u * u).add(p1.scale(2 * u * t)).add(p2.scale(t * t));
            double k = grounded ? Math.sin(Math.PI * t) * 0.5 : t * t;
            p = p.add(side.scale(w * d.amp * k)).add(d.dir.scale(w2 * d.amp * 0.4 * k));
            pts.add(p);
        }
        if (grounded) {
            double lie = Math.min(rest, 3.0) * 0.8;                            // 땅에 누운 끝(길어도 몇 칸만)
            pts.add(new Vec3(p2.x + d.dir.x * lie, d.groundY + 0.04, p2.z + d.dir.z * lie));
        }
    }

    /** 점들을 잇는 가는 끈(십자 두 면). */
    private static int[] lights(Level level, long[] at) {
        int[] out = new int[at.length];
        for (int i = 0; i < at.length; i++) out[i] = (i > 0 && at[i] == at[i - 1]) ? out[i - 1] : LevelRenderer.getLightColor(level, MPOS.set(at[i]));
        return out;
    }

    private static void tube(VertexConsumer vc, Matrix4f m, Matrix3f n, BlockPos o, List<Vec3> pts, int li) {
        for (int i = 1; i < pts.size(); i++) {
            Vec3 a = pts.get(i - 1), b = pts.get(i);
            Vec3 d = b.subtract(a);
            if (d.lengthSqr() < 1e-8) continue;
            d = d.normalize();
            Vec3 s = d.cross(new Vec3(0, 1, 0));
            if (s.lengthSqr() < 1e-6) s = new Vec3(1, 0, 0);
            s = s.normalize().scale(W);
            Vec3 u = s.cross(d).normalize().scale(W);
            float[] q1 = q(o, a.add(s), a.subtract(s), b.subtract(s), b.add(s));
            float[] q2 = q(o, a.add(u), a.subtract(u), b.subtract(u), b.add(u));
            for (float[] f : new float[][]{q1, q2}) {
                vtx(vc, m, n, f[0], f[1], f[2], 0, 0, li);
                vtx(vc, m, n, f[3], f[4], f[5], 1, 0, li);
                vtx(vc, m, n, f[6], f[7], f[8], 1, 1, li);
                vtx(vc, m, n, f[9], f[10], f[11], 0, 1, li);
            }
        }
    }

    private static Geo build(Level level, WireBlockEntity be) {
        Geo g = new Geo();
        g.targets = be.targets();
        g.complete = true;
        BlockPos pos = be.getBlockPos();
        List<Vec3> mine = points(be.getBlockState(), pos);
        java.util.ArrayList<float[]> quads = new java.util.ArrayList<>();
        java.util.ArrayList<Long> lights = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> fq = new java.util.ArrayList<>();
        java.util.ArrayList<Long> fl = new java.util.ArrayList<>();
        for (long t : be.targets()) {
            BlockPos tp = BlockPos.of(t);
            List<Vec3> theirs;
            if (level.isLoaded(tp)) {
                BlockState ts = level.getBlockState(tp);
                if (!(ts.getBlock() instanceof FixtureBlocks.Crossarm) && !(ts.getBlock() instanceof FixtureBlocks.Anchor)) {
                    // 상대가 연결점이 아님 = 끊어진 전선: 가닥마다 아래로 늘어뜨린다
                    for (Vec3 a : mine) {
                        Dangle d = dangleFor(level, a, Vec3.atCenterOf(tp));
                        if (d == null) g.complete = false;
                        else g.dangles.add(d);
                    }
                    continue;
                }
                theirs = points(ts, tp);
            } else { theirs = List.of(Vec3.atCenterOf(tp)); g.complete = false; }
            Vec3 span = Vec3.atCenterOf(tp).subtract(Vec3.atCenterOf(pos));
            Vec3 side = new Vec3(-span.z, 0, span.x);
            mine.sort((a, b) -> Double.compare(a.dot(side), b.dot(side)));
            List<Vec3> th = new ArrayList<>(theirs);
            th.sort((a, b) -> Double.compare(a.dot(side), b.dot(side)));
            for (int i = 0; i < mine.size(); i++) {
                cable(quads, lights, pos, mine.get(i), th.get(Math.min(i, th.size() - 1)), SEGS);
                cable(fq, fl, pos, mine.get(i), th.get(Math.min(i, th.size() - 1)), FAR_SEGS);
            }
        }
        g.verts = new float[quads.size() * 12];
        g.lightAt = new long[quads.size()];
        for (int i = 0; i < quads.size(); i++) {
            System.arraycopy(quads.get(i), 0, g.verts, i * 12, 12);
            g.lightAt[i] = lights.get(i);
        }
        g.farVerts = new float[fq.size() * 12];
        g.farLightAt = new long[fq.size()];
        for (int i = 0; i < fq.size(); i++) {
            System.arraycopy(fq.get(i), 0, g.farVerts, i * 12, 12);
            g.farLightAt[i] = fl.get(i);
        }
        return g;
    }

    /** 끊어진 전선 모양. 끝 아래 땅을 아직 못 읽으면(청크 없음) null. */
    private static Dangle dangleFor(Level level, Vec3 a, Vec3 end) {
        Dangle d = new Dangle();
        d.a = a;
        Vec3 h = new Vec3(end.x - a.x, 0, end.z - a.z);
        double hl = h.length();
        d.dir = hl < 1e-3 ? new Vec3(1, 0, 0) : h.scale(1 / hl);
        // 끊긴 선은 연결점에서 곧장 땅 쪽으로 축 늘어진다(옆으로는 거의 뻗지 않음)
        d.reach = Math.min(hl, 0.45);
        long hsh = Double.doubleToLongBits(a.x * 12.9 + a.y * 0.71 + a.z * 7.7 + end.x * 3.3);
        hsh ^= hsh >>> 33; hsh *= 0xff51afd7ed558ccdL; hsh ^= hsh >>> 33;
        double rnd = (hsh >>> 11) * 0x1.0p-53;
        d.phase = rnd * Math.PI * 2;
        // 끝 아래 땅(충돌 모양이 있는 첫 블록의 윗면)
        int ex = (int) Math.floor(a.x + d.dir.x * d.reach * 0.8), ez = (int) Math.floor(a.z + d.dir.z * d.reach * 0.8);
        d.groundY = -1e9;
        for (int y = (int) Math.floor(a.y) - 1; y >= (int) Math.floor(a.y) - 64; y--) {
            BlockPos p = new BlockPos(ex, y, ez);
            if (!level.isLoaded(p)) return null;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof FixtureBlocks.Wire) continue;
            net.minecraft.world.phys.shapes.VoxelShape sh = s.getCollisionShape(level, p);
            if (!sh.isEmpty()) { d.groundY = y + sh.max(Direction.Axis.Y); break; }
        }
        // 길이: 땅까지 높이의 55~125%(짧으면 공중에 매달리고, 길면 끝이 땅에 닿아 눕는다). 땅이 없으면 원래 끊긴 길이
        double hgt = d.groundY > -1e8 ? a.y - d.groundY : a.distanceTo(end) * 1.15;
        d.len = Math.max(1.5, hgt * (0.55 + 0.7 * rnd));
        d.amp = Math.min(0.35, 0.05 + 0.015 * d.len);
        return d;
    }

    private static final int FAR_SEGS = 5;

    private static void cable(List<float[]> quads, List<Long> lights, BlockPos origin, Vec3 a, Vec3 b, int segs) {
        double hl = Math.sqrt((b.x - a.x) * (b.x - a.x) + (b.z - a.z) * (b.z - a.z));
        // 처짐: 길이에 비례 + 전선마다 0.7~1.4배 난수(양 끝 위치로 정해서 늘 같음)
        long h = Double.doubleToLongBits(a.x * 31.7 + a.z * 7.3 + b.x * 3.1 + b.z * 13.9 + a.y * 0.37);
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33;
        double rnd = 0.7 + 0.7 * ((h >>> 11) * 0x1.0p-53);
        double sag = (0.04 * hl + 0.2) * rnd;
        Vec3 prev = null;
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs;
            Vec3 p = new Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t - sag * 4 * t * (1 - t), a.z + (b.z - a.z) * t);
            if (prev != null) {
                long lp = BlockPos.containing(prev.add(p).scale(0.5)).asLong();
                Vec3 d = p.subtract(prev).normalize();
                Vec3 s = d.cross(new Vec3(0, 1, 0));
                if (s.lengthSqr() < 1e-6) s = new Vec3(1, 0, 0);
                s = s.normalize().scale(W);
                Vec3 u = s.cross(d).normalize().scale(W);
                quads.add(q(origin, prev.add(s), prev.subtract(s), p.subtract(s), p.add(s)));
                lights.add(lp);
                quads.add(q(origin, prev.add(u), prev.subtract(u), p.subtract(u), p.add(u)));
                lights.add(lp);
            }
            prev = p;
        }
    }

    private static float[] q(BlockPos o, Vec3... ps) {
        float[] f = new float[12];
        for (int i = 0; i < 4; i++) {
            f[i * 3] = (float) (ps[i].x - o.getX());
            f[i * 3 + 1] = (float) (ps[i].y - o.getY());
            f[i * 3 + 2] = (float) (ps[i].z - o.getZ());
        }
        return f;
    }

    private static void vtx(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv, int light) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0, 1, 0).endVertex();
    }
}
