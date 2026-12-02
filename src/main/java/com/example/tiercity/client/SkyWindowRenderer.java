package com.example.tiercity.client;

import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 하늘 창: 하늘이 그려진 직후 화면을 복사해 두고, 하늘 패널의 아랫면 자리에 그 복사본을 그대로 다시 그린다.
 * 그래서 패널을 올려다보면 판과 그 위의 구조물 대신, 그 방향의 진짜 하늘(해, 달, 별, 노을)이 보인다.
 * 패널 위치는 클라이언트가 받은 청크에서 찾아 청크별 메시로 만들어 둔다(클라이언트 전용).
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class SkyWindowRenderer {
    private record Mesh(VertexBuffer vbo, int minY, int maxY, long sig) {}

    private static final Map<Long, Mesh> MESHES = new HashMap<>();
    private static final Set<Long> LOADED = new LinkedHashSet<>();
    private static final ArrayDeque<Long> QUEUE = new ArrayDeque<>();
    private static final Set<Long> QUEUED = new HashSet<>();
    private static final BufferBuilder BUILDER = new BufferBuilder(8192);
    private static final int BUILD_PER_FRAME = 6;     // 새로 받은 청크 처리량
    private static final int RESCAN_RADIUS = 6;       // 블록 변화 반영을 위한 순환 재검사: 카메라에서 이 청크 거리 안을 틱마다 한 청크씩(프레임마다 하면 fps가 높을수록 늘어남)
    private static long lastRescanTick = Long.MIN_VALUE;
    private static List<Long> rescanList = new ArrayList<>();
    private static int rescanCursor = 0;
    private static TextureTarget skyCopy;
    private static int[] PLANE_Y = new int[8];               // rebuild용 작업 배열(렌더 스레드만 씀)
    private static boolean[][] PLANE_M = new boolean[8][];

    private SkyWindowRenderer() {}

    public static int meshCount() { return MESHES.size(); }

    // ---------------- 청크 추적 ----------------
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide()) return;
        long key = event.getChunk().getPos().toLong();
        LOADED.add(key);
        if (QUEUED.add(key)) QUEUE.add(key);
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        long key = event.getChunk().getPos().toLong();
        LOADED.remove(key);
        Mesh m = MESHES.remove(key);
        if (m != null) m.vbo().close();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        for (Mesh m : MESHES.values()) m.vbo().close();
        MESHES.clear();
        LOADED.clear();
        QUEUE.clear();
        QUEUED.clear();
        rescanList = new ArrayList<>();
        rescanCursor = 0;
    }

    // ---------------- 그리기 ----------------
    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (!MESHES.isEmpty()) copySky(mc);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;

        updateMeshes(level);
        if (MESHES.isEmpty() || skyCopy == null || SkyWindowShaders.skyWindow == null) return;

        Vec3 cam = event.getCamera().getPosition();
        Frustum frustum = event.getFrustum();
        PoseStack pose = event.getPoseStack();
        Matrix4f proj = event.getProjectionMatrix();

        RenderSystem.setShaderTexture(0, skyCopy.getColorTextureId());
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1.0F, -10.0F);   // 같은 자리의 패널 블록 아랫면보다 항상 앞에 그려지도록

        // 셰이더는 한 번만 적용하고 청크마다 모델뷰 행렬만 바꿔 그린다(청크마다 drawWithShader로 셰이더를 다시 적용하면 수백 번이라 무거움)
        ShaderInstance sh = SkyWindowShaders.skyWindow;
        sh.setSampler("Sampler0", skyCopy.getColorTextureId());
        if (sh.PROJECTION_MATRIX != null) sh.PROJECTION_MATRIX.set(proj);
        Matrix4f base = pose.last().pose();
        if (sh.MODEL_VIEW_MATRIX != null) sh.MODEL_VIEW_MATRIX.set(base);
        sh.apply();
        Matrix4f mv = new Matrix4f();
        for (Map.Entry<Long, Mesh> e : MESHES.entrySet()) {
            long key = e.getKey();
            Mesh m = e.getValue();
            int bx = ChunkPos.getX(key) * 16, bz = ChunkPos.getZ(key) * 16;
            if (frustum != null && !frustum.isVisible(new AABB(bx, m.minY(), bz, bx + 16, m.maxY() + 1, bz + 16))) continue;
            if (sh.MODEL_VIEW_MATRIX != null) {
                sh.MODEL_VIEW_MATRIX.set(mv.set(base).translate((float) (bx - cam.x), (float) -cam.y, (float) (bz - cam.z)));
                sh.MODEL_VIEW_MATRIX.upload();
            }
            m.vbo().bind();
            m.vbo().draw();
        }
        sh.clear();
        VertexBuffer.unbind();

        RenderSystem.polygonOffset(0.0F, 0.0F);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
    }

    /** 하늘만 그려진 상태의 화면을 복사해 둔다. */
    private static void copySky(Minecraft mc) {
        RenderTarget main = mc.getMainRenderTarget();
        if (skyCopy == null || skyCopy.width != main.width || skyCopy.height != main.height) {
            if (skyCopy != null) skyCopy.destroyBuffers();
            skyCopy = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            skyCopy.setFilterMode(GL11.GL_NEAREST);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, skyCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, skyCopy.width, skyCopy.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(true);
    }

    // ---------------- 메시 ----------------
    private static void updateMeshes(ClientLevel level) {
        for (int n = 0; n < BUILD_PER_FRAME && !QUEUE.isEmpty(); n++) {
            long key = QUEUE.poll();
            QUEUED.remove(key);
            if (LOADED.contains(key)) rebuild(level, key);
        }
        if (LOADED.isEmpty()) return;
        long gt = level.getGameTime();
        if (gt == lastRescanTick) return;
        lastRescanTick = gt;
        if (rescanCursor >= rescanList.size()) {
            // 블록이 바뀌는 곳은 거의 플레이어 둘레뿐이라 가까운 청크만 다시 살핀다
            BlockPos cp = Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition();
            int pcx = cp.getX() >> 4, pcz = cp.getZ() >> 4;
            rescanList = new ArrayList<>();
            // 언로드 이벤트 없이 다른 청크로 바뀐 자리(클라이언트 청크 저장소가 칸을 덮어씀)의 메시도 여기서 치운다
            for (java.util.Iterator<Long> it = LOADED.iterator(); it.hasNext(); ) {
                long k = it.next();
                if (level.getChunkSource().getChunk(ChunkPos.getX(k), ChunkPos.getZ(k), false) == null) {
                    it.remove();
                    drop(k);
                    continue;
                }
                if (Math.abs(ChunkPos.getX(k) - pcx) <= RESCAN_RADIUS && Math.abs(ChunkPos.getZ(k) - pcz) <= RESCAN_RADIUS) rescanList.add(k);
            }
            MESHES.keySet().removeIf(k -> {
                if (LOADED.contains(k)) return false;
                Mesh m = MESHES.get(k);
                if (m != null) m.vbo().close();
                return true;
            });
            rescanCursor = 0;
            if (rescanList.isEmpty()) return;
        }
        long key = rescanList.get(rescanCursor++);
        if (LOADED.contains(key) && !QUEUED.contains(key)) rebuild(level, key);
    }

    private static void rebuild(ClientLevel level, long key) {
        LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), false);
        if (chunk == null) { drop(key); return; }
        Block panel = TierCityMod.SKY_PANEL.get();

        // 판 평면(높이 + 16x16 칸 표시)을 아래에서 위로 모음(높이를 객체로 감싸지 않음: 판 블록마다 할당이 생겨 비행 중 렌더 스레드를 잡아먹었음)
        int np = 0;
        int[] ys = PLANE_Y;
        boolean[][] ms = PLANE_M;
        LevelChunkSection[] sections = chunk.getSections();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection sec = sections[i];
            if (sec == null || sec.hasOnlyAir()) continue;
            if (!sec.maybeHas(s -> s.is(panel))) continue;
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int ly = 0; ly < 16; ly++) {
                boolean[] m = null;
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        if (!sec.getBlockState(lx, ly, lz).is(panel)) continue;
                        BlockState below = ly > 0 ? sec.getBlockState(lx, ly - 1, lz)
                                : chunk.getBlockState(pos.set(minX + lx, baseY + ly - 1, minZ + lz));
                        if (below.canOcclude()) continue;   // 아랫면이 가려져 있으면 창이 필요 없음
                        if (m == null) {
                            if (np == ys.length) {
                                ys = PLANE_Y = java.util.Arrays.copyOf(ys, np * 2);
                                ms = PLANE_M = java.util.Arrays.copyOf(ms, np * 2);
                            }
                            m = ms[np];
                            if (m == null) m = ms[np] = new boolean[256];
                            else java.util.Arrays.fill(m, false);
                            ys[np++] = baseY + ly;
                        }
                        m[lx + lz * 16] = true;
                    }
                }
            }
        }
        if (np == 0) { drop(key); return; }
        // 내용이 그대로면 다시 만들지 않음(순환 재검사 때 GPU 버퍼를 계속 새로 만들던 것 방지)
        long sig = 1469598103934665603L;
        for (int q = 0; q < np; q++) {
            sig = (sig ^ ys[q]) * 1099511628211L;
            boolean[] b = ms[q];
            for (int i = 0; i < b.length; i++) if (b[i]) sig = (sig ^ (i + 1)) * 1099511628211L;
        }
        Mesh cur = MESHES.get(key);
        if (cur != null && cur.sig() == sig) return;
        drop(key);

        int minY = ys[0], maxY = ys[np - 1];
        BUILDER.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int q = 0; q < np; q++) {
            int y = ys[q];
            boolean[] m = ms[q];
            for (int z = 0; z < 16; z++) {
                int x = 0;
                while (x < 16) {
                    if (!m[x + z * 16]) { x++; continue; }
                    int x0 = x;
                    while (x < 16 && m[x + z * 16]) x++;
                    // 아랫면(블록의 y 평면), 한 줄로 합침
                    BUILDER.vertex(x0, y, z + 1).endVertex();
                    BUILDER.vertex(x0, y, z).endVertex();
                    BUILDER.vertex(x, y, z).endVertex();
                    BUILDER.vertex(x, y, z + 1).endVertex();
                }
            }
        }
        BufferBuilder.RenderedBuffer rendered = BUILDER.end();
        VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vbo.bind();
        vbo.upload(rendered);
        VertexBuffer.unbind();
        MESHES.put(key, new Mesh(vbo, minY, maxY, sig));
    }

    private static void drop(long key) {
        Mesh old = MESHES.remove(key);
        if (old != null) old.vbo().close();
    }
}
