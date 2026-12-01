package com.example.tiercity.client;

import com.example.tiercity.CaretakerRobot;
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
import org.joml.Vector3f;

/**
 * 자율 관리 기계 모양(원작 9화, 사용자가 준 장면 기준): 진짜 블록 모델을 쌓은 모형. 로컬 앞 +z, 블록 단위, 키 약 2.95칸.
 * - 몸통: 두꺼운 판자 같은 흰 상자(넓은 앞뒤 면 0.8, 좁은 옆면 0.6, 높이 1.7). 넓은 면마다 엇갈린 세로 홈 둘(다리가 들어가는 홈), 모서리 나사, 이음매.
 * - 머리: 좁은 오른쪽 옆면 위쪽 조각(0.28 x 0.6 x 0.6)이 곧 머리로, 렌즈(둥근 유리)·작은 흰 등이 옆을 보고 꽂혀 있다.
 *   서 있으면 지그재그로 접힌 검은 이음 팔을 펴고 앞으로 나와 보는 방향(좌우 ±75도, 위아래)을 향하고, 걸으면 다시 꽂힌다. 빈 자리는 어두운 구멍.
 * - 다리: 홈 아래로 나온 가는 대 둘(위 짧은 칼집, 작은 발판). 걸을 때 번갈아 앞뒤로.
 */
public class CaretakerRenderer extends EntityRenderer<CaretakerRobot> {
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState PALE = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState GREY = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState DARK = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState LENS = Blocks.TINTED_GLASS.defaultBlockState();
    private static final BlockState LED = Blocks.SEA_LANTERN.defaultBlockState();
    private static final int FULL = 0xF000F0;
    static final float HIP = 1.25F, TOP = 2.95F, W = 0.4F, D = 0.3F, SPLIT = 0.12F, HEAD_H = 0.6F;
    /** 다리(=홈) x 자리. */
    static final float[] LEG_X = {-0.2F, 0.0F};

    private final BlockBoxes bb;

    public CaretakerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.bb = new BlockBoxes(ctx.getBlockRenderDispatcher());
        this.shadowRadius = 0.4F;
    }

    @Override
    public void render(CaretakerRobot e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float body = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        float rel = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - body), -75.0F, 75.0F);
        float pitch = Mth.clamp(Mth.lerp(pt, e.xRotO, e.getXRot()), -40.0F, 40.0F);
        float wpos = e.walkAnimation.position(pt), wspd = Math.min(1.0F, e.walkAnimation.speed(pt));
        float swing = Mth.sin(wpos * 0.6662F) * 0.42F * wspd;
        float bob = Math.abs(Mth.cos(wpos * 0.6662F)) * 0.04F * wspd;
        float t = e.tickCount + pt;
        float u = Mth.lerp(pt, e.unfoldO, e.unfoldC), dep = u * u * (3 - 2 * u);
        float ext = 0.5F + 0.5F * Mth.sin(t * 0.021F + e.getId() * 1.7F);                   // 펼친 채 천천히 내밀었다 거둠(둘러보기)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-body));
        leg(ps, buf, light, LEG_X[0], swing);
        leg(ps, buf, light, LEG_X[1], -swing);
        ps.translate(0.0F, bob, 0.0F);
        body(ps, buf, light);
        head(e, ps, buf, light, rel, pitch, dep, ext, t);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private void leg(PoseStack ps, MultiBufferSource buf, int light, float x, float ang) {
        ps.pushPose();
        ps.translate(x, HIP, 0.0F);
        ps.mulPose(Axis.XP.rotation(ang));
        bb.box(ps, buf, DARK, -0.05F, -0.14F, -0.05F, 0.05F, 0.02F, 0.05F, light);          // 짧은 칼집
        bb.box(ps, buf, PALE, -0.03F, -(HIP - 0.05F), -0.03F, 0.03F, -0.14F, 0.03F, light); // 가는 대
        bb.box(ps, buf, DARK, -0.07F, -HIP, -0.1F, 0.07F, -(HIP - 0.05F), 0.12F, light);   // 발판
        ps.popPose();
    }

    private void body(PoseStack ps, MultiBufferSource buf, int light) {
        float hy = TOP - HEAD_H;
        bb.box(ps, buf, WHITE, -W, HIP, -D, SPLIT, TOP, D, light);                          // 판자 몸통(머리 자리 빼고)
        bb.box(ps, buf, WHITE, SPLIT, HIP, -D, W, hy, D, light);
        bb.box(ps, buf, BLACK, SPLIT + 0.005F, hy + 0.005F, -D + 0.005F, W - 0.005F, TOP - 0.005F, D - 0.005F, light);   // 머리 자리 구멍
        for (float s : new float[]{-1, 1}) {                                                // 앞뒤 넓은 면
            float z0 = s > 0 ? D : -D - 0.006F, z1 = z0 + 0.006F;
            bb.box(ps, buf, DARK, LEG_X[0] - 0.03F, HIP + 0.05F, z0, LEG_X[0] + 0.03F, HIP + 1.0F, z1, light);   // 엇갈린 세로 홈
            bb.box(ps, buf, DARK, LEG_X[1] - 0.03F, HIP + 0.05F, z0, LEG_X[1] + 0.03F, HIP + 0.78F, z1, light);
            bb.box(ps, buf, GREY, SPLIT - 0.006F, hy, z0, SPLIT + 0.006F, TOP, z1, light);  // 머리 둘레 이음매
            bb.box(ps, buf, GREY, SPLIT, hy - 0.012F, z0, W, hy, z1, light);
            for (float[] r : new float[][]{{-W + 0.05F, HIP + 0.07F}, {-W + 0.05F, TOP - 0.07F}, {SPLIT - 0.05F, TOP - 0.07F},
                    {W - 0.05F, HIP + 0.07F}, {W - 0.05F, hy - 0.07F}}) {                    // 나사
                bb.box(ps, buf, BLACK, r[0] - 0.018F, r[1] - 0.018F, z0 - 0.002F, r[0] + 0.018F, r[1] + 0.018F, z1 + 0.002F, light);
            }
        }
        bb.box(ps, buf, GREY, W, hy - 0.012F, -D, W + 0.006F, hy, D, light);                // 옆면 이음매
        bb.box(ps, buf, DARK, -0.12F, HIP - 0.06F, -0.1F, 0.08F, HIP, 0.1F, light);          // 아래 다리 받침
    }

    /** 머리: 꽂힌 자리(옆을 봄) ↔ 펼친 자리(앞으로 나와 보는 방향), 그 사이를 잇는 지그재그 검은 팔. */
    private void head(CaretakerRobot e, PoseStack ps, MultiBufferSource buf, int light, float rel, float pitch, float dep, float ext, float t) {
        Vector3f dock = new Vector3f((SPLIT + W) / 2, TOP - HEAD_H / 2, 0.0F);
        float r = (float) Math.toRadians(-rel);
        Vector3f out = new Vector3f(0.05F, TOP - 0.8F, 0.62F + 0.2F * ext);
        Vector3f open = new Vector3f(out.x * Mth.cos(r) + out.z * Mth.sin(r), out.y, -out.x * Mth.sin(r) + out.z * Mth.cos(r));
        Vector3f pos = new Vector3f(dock).lerp(open, dep).add(0.0F, 0.2F * Mth.sin(dep * Mth.PI), 0.0F);
        float hy = Mth.lerp(dep, 90.0F, -rel), hp = pitch * dep;
        if (dep > 0.02F) {                                                                   // 지그재그 이음 팔(구멍 가운데 → 머리 뒤)
            float hr = (float) Math.toRadians(hy);
            Vector3f back = new Vector3f(pos).sub(Mth.sin(hr) * 0.14F, 0.0F, Mth.cos(hr) * 0.14F);
            Vector3f v = new Vector3f(back).sub(dock);
            Vector3f perp = new Vector3f(v.z, 0.0F, -v.x);
            if (perp.length() < 1.0e-3F) perp.set(1, 0, 0);
            perp.normalize().mul(0.07F * Math.min(1.0F, dep * 3));
            int n = 6;
            Vector3f prev = new Vector3f(dock);
            for (int k = 1; k <= n; k++) {
                Vector3f q = new Vector3f(dock).lerp(back, k / (float) n);
                if (k < n) q.add(new Vector3f(perp).mul((k & 1) == 1 ? 1 : -1));
                bb.seg(ps, buf, BLACK, prev, q, 0.05F, light);
                bb.cube(ps, buf, DARK, q, 0.06F, light);
                prev = q;
            }
        }
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        ps.mulPose(Axis.YP.rotationDegrees(hy));
        ps.mulPose(Axis.XP.rotationDegrees(hp));
        float hw = HEAD_H / 2, hd = 0.14F;
        bb.box(ps, buf, PALE, -hw, -hw, -hd, hw, hw, hd, light);                             // 머리 조각(렌즈 면이 +z)
        bb.box(ps, buf, GREY, -0.07F, 0.0F, hd, 0.07F, 0.24F, hd + 0.012F, light);           // 렌즈 테와 유리
        bb.box(ps, buf, LENS, -0.05F, 0.02F, hd + 0.008F, 0.05F, 0.22F, hd + 0.018F, light);
        if (((int) (t / 4) % 23) != 0) bb.box(ps, buf, LED, 0.17F, 0.17F, hd, 0.22F, 0.22F, hd + 0.012F, FULL);   // 작은 흰 등(가끔 깜빡)
        for (float x : new float[]{-hw + 0.05F, hw - 0.05F}) {                              // 나사
            for (float y : new float[]{-hw + 0.05F, hw - 0.05F}) {
                bb.box(ps, buf, BLACK, x - 0.018F, y - 0.018F, hd - 0.002F, x + 0.018F, y + 0.018F, hd + 0.008F, light);
            }
        }
        if (dep > 0.02F) bb.box(ps, buf, BLACK, -0.08F, -0.08F, -hd - 0.01F, 0.08F, 0.08F, -hd, light);   // 팔이 붙는 곳
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(CaretakerRobot e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
