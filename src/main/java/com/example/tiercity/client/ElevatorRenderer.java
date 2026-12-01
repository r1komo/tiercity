package com.example.tiercity.client;

import com.example.tiercity.ElevatorCar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 낡은 임시 승강기 객실(원작 3화): 진짜 블록 모델을 쌓은 모형. 로컬 +z = 열린 쪽(탑 바깥), x = 옆, 바닥판 y 0~0.5, 5x5.
 * 철판 바닥과 테두리, 모서리 기둥, 탑 쪽(뒤)과 양옆은 허리까지 철판 + 위로 창(창살·유리), 천장과 도르래 가로보, 머리 틀까지 이어진 쇠사슬,
 * 앞은 접이식 철문(움직이는 동안 닫힘), 옆 가이드 레일을 잡는 쇠 발굽, 안쪽 조작반과 천장 등. 덜컥할 때 앞으로 기운다.
 */
public class ElevatorRenderer extends EntityRenderer<ElevatorCar> {
    private static final BlockState FRAME = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState FLOOR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState PANEL = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState RUST = Blocks.BROWN_TERRACOTTA.defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
    private static final BlockState STEEL = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState DARK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final int FULL = 0xF000F0;
    static final float H = 0.5F, ROOF = 3.4F, WAIST = 1.55F, WIN = 2.85F, E = 2.5F, P = 0.12F;

    private final BlockBoxes bb;

    public ElevatorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.bb = new BlockBoxes(ctx.getBlockRenderDispatcher());
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ElevatorCar e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float tilt = e.tilt();
        float gate = Mth.lerp(pt, e.gateO, e.gateC);
        double y = Mth.lerp(pt, e.yo, e.getY());
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.openYaw()));
        float top = (float) (e.headY() - y - 0.5);                                       // 머리 틀 도르래까지
        if (top > ROOF + 1) bb.box(ps, buf, CHAIN, -0.1F, ROOF + 0.45F, -0.1F, 0.1F, top, 0.1F, light);
        for (float sx : new float[]{-1, 1}) {                                             // 가이드 레일 발굽(기울어도 레일에)
            bb.box(ps, buf, STEEL, sx * 2.5F, 0.6F, -0.25F, sx * 2.85F, 0.95F, 0.25F, light);
            bb.box(ps, buf, STEEL, sx * 2.5F, ROOF - 0.35F, -0.25F, sx * 2.85F, ROOF, 0.25F, light);
        }
        ps.translate(0.0F, 0.0F, -E);
        ps.mulPose(Axis.XP.rotationDegrees(tilt));
        ps.translate(0.0F, 0.0F, E);
        car(ps, buf, light, gate, e.tickCount + pt, e.moving());
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private void car(PoseStack ps, MultiBufferSource buf, int light, float gate, float t, boolean moving) {
        bb.box(ps, buf, FLOOR, -E, 0.0F, -E, E, H, E, light);                              // 바닥판
        for (float s : new float[]{-1, 1}) {                                              // 바닥 테두리
            bb.box(ps, buf, FRAME, -E, H - 0.12F, s * E - (s > 0 ? P : 0), E, H + 0.04F, s * E + (s < 0 ? P : 0), light);
            bb.box(ps, buf, FRAME, s * E - (s > 0 ? P : 0), H - 0.12F, -E, s * E + (s < 0 ? P : 0), H + 0.04F, E, light);
        }
        for (float sx : new float[]{-1, 1}) for (float sz : new float[]{-1, 1}) {        // 모서리 기둥
            float x0 = sx > 0 ? E - P : -E, z0 = sz > 0 ? E - P : -E;
            bb.box(ps, buf, FRAME, x0, H, z0, x0 + P, ROOF, z0 + P, light);
        }
        // 뒤(탑 쪽)와 양옆: 허리까지 철판, 위로 창, 창 위 띠
        wall(ps, buf, light, -E, E, true);
        wall(ps, buf, light, -E, E, false);
        // 천장: 테두리 + 판(가운데 점검구), 도르래 가로보와 도르래
        bb.box(ps, buf, FRAME, -E, ROOF, -E, E, ROOF + 0.1F, -E + P, light);
        bb.box(ps, buf, FRAME, -E, ROOF, E - P, E, ROOF + 0.1F, E, light);
        bb.box(ps, buf, PANEL, -E, ROOF + 0.02F, -E + P, -0.4F, ROOF + 0.08F, E - P, light);
        bb.box(ps, buf, PANEL, 0.4F, ROOF + 0.02F, -E + P, E, ROOF + 0.08F, E - P, light);
        bb.box(ps, buf, RUST, -0.4F, ROOF + 0.02F, -E + P, 0.4F, ROOF + 0.08F, -0.4F, light);
        bb.box(ps, buf, RUST, -0.4F, ROOF + 0.02F, 0.4F, 0.4F, ROOF + 0.08F, E - P, light);
        bb.box(ps, buf, FRAME, -2.85F, ROOF + 0.1F, -0.12F, 2.85F, ROOF + 0.32F, 0.12F, light);
        bb.box(ps, buf, DARK, -0.18F, ROOF + 0.15F, -0.2F, 0.18F, ROOF + 0.55F, 0.2F, light);
        // 천장 등(가끔 깜빡), 뒤 왼쪽 조작반
        boolean on = ((int) (t / 3) % 37) != 0 || !moving;
        bb.box(ps, buf, on ? LAMP : DARK, -0.25F, ROOF - 0.08F, -0.25F, 0.25F, ROOF, 0.25F, on ? FULL : light);
        bb.box(ps, buf, PANEL, -2.2F, 1.0F, -E + P, -1.6F, 1.75F, -E + P + 0.12F, light);
        bb.box(ps, buf, FRAME, -2.05F, 1.45F, -E + P + 0.12F, -1.75F, 1.6F, -E + P + 0.17F, light);
        bb.box(ps, buf, moving ? LAMP : DARK, -2.0F, 1.2F, -E + P + 0.12F, -1.9F, 1.3F, -E + P + 0.16F, moving ? FULL : light);
        // 앞 접이식 철문: 닫히면 세로살이 앞을 가로지르고, 열리면 오른쪽으로 접힘
        float w = Mth.lerp(gate, 0.45F, 2 * E - 2 * P);
        int n = 13;
        float x0 = E - P - w;
        for (int i = 0; i < n; i++) {
            float x = x0 + w * i / (n - 1);
            bb.box(ps, buf, FRAME, x - 0.025F, H + 0.05F, E - 0.1F, x + 0.025F, WIN, E - 0.05F, light);
        }
        for (float yy : new float[]{H + 0.1F, (H + WIN) / 2, WIN - 0.1F}) bb.box(ps, buf, FRAME, x0, yy, E - 0.12F, E - P, yy + 0.04F, E - 0.03F, light);
        if (gate > 0.02F) {                                                                // 닫힐 때 X자 살
            for (int i = 0; i + 1 < n; i += 2) {
                float xa = x0 + w * i / (n - 1), xb = x0 + w * (i + 1) / (n - 1);
                bb.seg(ps, buf, FRAME, new org.joml.Vector3f(xa, H + 0.15F, E - 0.08F), new org.joml.Vector3f(xb, WIN - 0.15F, E - 0.08F), 0.03F, light);
            }
        }
    }

    /** back: 뒤 벽(z = -E), 아니면 양옆(x = ±E). 허리 철판(군데군데 녹), 창살과 유리, 창 위 띠. */
    private void wall(PoseStack ps, MultiBufferSource buf, int light, float a0, float a1, boolean back) {
        for (float s : back ? new float[]{-1} : new float[]{-1, 1}) {
            float o = s * E, i0 = o - (s > 0 ? 0.08F : 0), i1 = o + (s < 0 ? 0.08F : 0);
            for (int k = 0; k < 4; k++) {                                                   // 허리 철판(네 장, 한 장은 녹)
                float u0 = a0 + P + (a1 - a0 - 2 * P) * k / 4, u1 = a0 + P + (a1 - a0 - 2 * P) * (k + 1) / 4;
                BlockState m = (k == (back ? 2 : (s > 0 ? 0 : 3))) ? RUST : PANEL;
                box(ps, buf, back, m, u0 + 0.01F, H, i0, u1 - 0.01F, WAIST, i1, light);
            }
            box(ps, buf, back, FRAME, a0, WAIST, i0 - 0.02F, a1, WAIST + 0.1F, i1 + 0.02F, light);
            box(ps, buf, back, FRAME, a0, WIN, i0 - 0.02F, a1, WIN + 0.12F, i1 + 0.02F, light);
            box(ps, buf, back, PANEL, a0 + P, WIN + 0.12F, i0, a1 - P, ROOF, i1, light);
            for (int k = 1; k < 4; k++) {                                                   // 창살
                float u = a0 + (a1 - a0) * k / 4;
                box(ps, buf, back, FRAME, u - 0.05F, WAIST + 0.1F, i0 - 0.02F, u + 0.05F, WIN, i1 + 0.02F, light);
            }
            if (back) box(ps, buf, back, GLASS, a0 + P, WAIST + 0.1F, o - 0.02F, a1 - P, WIN, o + 0.02F, light);   // 뒤 창(탑 벽이 보임)
            else box(ps, buf, back, GLASS, a0 + P, WAIST + 0.1F, o - 0.02F, a1 - P, WIN, o + 0.02F, light);
        }
    }

    /** back이면 (u, 깊이) = (x, z), 옆이면 (u, 깊이) = (z, x). */
    private void box(PoseStack ps, MultiBufferSource buf, boolean back, BlockState st, float u0, float y0, float d0, float u1, float y1, float d1, int light) {
        if (back) bb.box(ps, buf, st, u0, y0, d0, u1, y1, d1, light);
        else bb.box(ps, buf, st, d0, y0, u0, d1, y1, u1, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ElevatorCar e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
