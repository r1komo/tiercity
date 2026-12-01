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
 * 자율 관리 기계 모양(원작 9화): 진짜 블록 모델을 쌓은 모형. 로컬 앞 +z, 블록 단위, 키 약 2.9칸.
 * - 다리: 몸통 아래에서 나온 가는 흰 대 둘(위 굵은 칼집 + 아래 가는 대, 작은 발판). 몸통 앞면의 세로 홈 두 줄 안으로 대가 이어진다. 걸을 때 번갈아 앞뒤로.
 * - 몸통: 세로로 긴 흰 상자, 위 회색 덮개, 앞 위쪽 검은 창(팔이 붙는 곳), 이음매와 볼트.
 * - 팔과 머리: 앞 위에서 내려오는 검은 사다리꼴 이음 팔(두 마디), 끝에 흰 상자 머리(검은 앞면, 둥근 렌즈, 작은 흰 등).
 *   머리는 보는 방향(좌우 ±75도, 위아래)을 따라 팔째 돌고, 서 있을 때는 천천히 앞뒤로 내밀었다 거둠(둘러보기).
 */
public class CaretakerRenderer extends EntityRenderer<CaretakerRobot> {
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState PALE = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState GREY = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState DARK = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState IRON = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState LENS = Blocks.TINTED_GLASS.defaultBlockState();
    private static final BlockState LED = Blocks.SEA_LANTERN.defaultBlockState();
    private static final int FULL = 0xF000F0;
    static final float HIP = 1.3F, TOP = 2.75F;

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
        float ext = (1.0F - wspd) * (0.5F + 0.5F * Mth.sin(t * 0.021F + e.getId() * 1.7F));   // 둘러보기(서 있을 때만)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-body));
        leg(ps, buf, light, -1, swing);
        leg(ps, buf, light, 1, -swing);
        ps.translate(0.0F, bob, 0.0F);
        body(ps, buf, light);
        armAndHead(e, ps, buf, light, rel, pitch, ext, t);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private void leg(PoseStack ps, MultiBufferSource buf, int light, int side, float ang) {
        float x = side * 0.17F;
        ps.pushPose();
        ps.translate(x, HIP, 0.0F);
        ps.mulPose(Axis.XP.rotation(ang));
        bb.box(ps, buf, WHITE, -0.075F, -0.55F, -0.075F, 0.075F, 0.08F, 0.075F, light);     // 칼집
        bb.box(ps, buf, DARK, -0.085F, -0.6F, -0.085F, 0.085F, -0.53F, 0.085F, light);
        bb.box(ps, buf, PALE, -0.04F, -1.24F, -0.04F, 0.04F, -0.6F, 0.04F, light);          // 가는 대
        bb.box(ps, buf, DARK, -0.09F, -HIP, -0.12F, 0.09F, -1.24F, 0.15F, light);           // 발판
        ps.popPose();
    }

    private void body(PoseStack ps, MultiBufferSource buf, int light) {
        bb.box(ps, buf, WHITE, -0.38F, HIP, -0.24F, 0.38F, TOP, 0.24F, light);
        bb.box(ps, buf, GREY, -0.385F, 2.0F, -0.245F, 0.385F, 2.025F, 0.245F, light);        // 이음매
        bb.box(ps, buf, DARK, -0.36F, TOP, -0.22F, 0.36F, TOP + 0.12F, 0.22F, light);       // 위 덮개
        bb.box(ps, buf, BLACK, -0.32F, 2.4F, 0.24F, 0.0F, 2.68F, 0.255F, light);            // 앞 위 검은 창
        for (float sx : new float[]{-1, 1}) {                                               // 앞면 세로 홈과 그 안의 다리 대
            float x = sx * 0.17F;
            bb.box(ps, buf, DARK, x - 0.05F, HIP + 0.02F, 0.24F, x + 0.05F, 2.3F, 0.252F, light);
            bb.box(ps, buf, IRON, x - 0.022F, HIP + 0.02F, 0.245F, x + 0.022F, 2.1F, 0.258F, light);
            for (float y : new float[]{1.42F, 2.6F}) {                                     // 볼트
                bb.box(ps, buf, GREY, sx * 0.31F - 0.025F, y, 0.24F, sx * 0.31F + 0.025F, y + 0.05F, 0.255F, light);
            }
        }
        bb.box(ps, buf, DARK, -0.1F, HIP - 0.08F, -0.12F, 0.1F, HIP, 0.12F, light);          // 아래 다리 받침
    }

    /** 검은 이음 팔(두 마디, 가로대가 있는 사다리꼴)과 머리. 팔째 머리 방향으로 돈다. */
    private void armAndHead(CaretakerRobot e, PoseStack ps, MultiBufferSource buf, int light, float rel, float pitch, float ext, float t) {
        Vector3f s = new Vector3f(-0.16F, 2.55F, 0.26F);                                     // 어깨(검은 창 안)
        ps.pushPose();
        ps.translate(s.x, s.y, s.z);
        ps.mulPose(Axis.YP.rotationDegrees(-rel));
        Vector3f o = new Vector3f(0, 0, 0);
        Vector3f elbow = new Vector3f(-0.02F, -0.42F, 0.14F + 0.12F * ext);
        Vector3f mount = new Vector3f(0.0F, -0.62F, 0.34F + 0.3F * ext);                     // 머리 뒤 붙는 곳
        rung(ps, buf, light, o, elbow);
        rung(ps, buf, light, elbow, mount);
        bb.cube(ps, buf, BLACK, elbow, 0.1F, light);
        Vector3f head = new Vector3f(mount).add(0.0F, -0.02F, 0.2F);
        ps.translate(head.x, head.y, head.z);
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        bb.box(ps, buf, PALE, -0.22F, -0.17F, -0.2F, 0.22F, 0.17F, 0.18F, light);           // 머리 껍데기
        bb.box(ps, buf, DARK, -0.225F, -0.175F, -0.21F, 0.225F, 0.175F, -0.18F, light);      // 뒤 판
        bb.box(ps, buf, BLACK, -0.2F, -0.15F, 0.18F, 0.2F, 0.15F, 0.21F, light);            // 검은 앞면
        bb.box(ps, buf, GREY, -0.02F, -0.1F, 0.205F, 0.17F, 0.09F, 0.225F, light);          // 렌즈 테
        bb.box(ps, buf, LENS, 0.01F, -0.07F, 0.215F, 0.14F, 0.06F, 0.232F, light);
        boolean on = ((int) (t / 4) % 23) != 0;                                              // 가끔 깜빡임
        if (on) bb.box(ps, buf, LED, -0.15F, 0.05F, 0.205F, -0.1F, 0.1F, 0.225F, FULL);
        ps.popPose();
    }

    /** 두 가닥 검은 막대와 가로대. */
    private void rung(PoseStack ps, MultiBufferSource buf, int light, Vector3f a, Vector3f b) {
        for (float dx : new float[]{-0.055F, 0.055F}) {
            bb.seg(ps, buf, BLACK, new Vector3f(a).add(dx, 0, 0), new Vector3f(b).add(dx, 0, 0), 0.045F, light);
        }
        for (float f : new float[]{0.3F, 0.65F}) {
            Vector3f c = new Vector3f(a).lerp(b, f);
            bb.box(ps, buf, BLACK, c.x - 0.075F, c.y - 0.02F, c.z - 0.02F, c.x + 0.075F, c.y + 0.02F, c.z + 0.02F, light);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CaretakerRobot e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
