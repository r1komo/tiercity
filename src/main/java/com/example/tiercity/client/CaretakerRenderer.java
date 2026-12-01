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
 * 자율 관리 기계 모양(원작 9화, 사용자가 준 두 장면 기준): 진짜 블록 모델을 쌓은 모형. 블록 단위, 키 2.95칸.
 * 모형 좌표: 좁은 면(+x 머리 쪽)이 앞, 넓은 면(±z)이 양옆(렌더 때 -90도 돌려 엔티티 앞에 맞춤).
 * - 몸통: 얇은 판자(넓은 앞뒤 면 0.72, 좁은 옆면 0.3, 높이 1.85). 넓은 면마다 길이·높이가 엇갈린 세로 홈 둘(홈 테 + 검은 틈 + 아래 핀),
 *   모서리 나사, 머리 둘레 이음매(넓은 면은 세로로 내려오다 비스듬히, 옆면은 가로).
 * - 머리: 몸통 +x 위 모서리 조각(넓은 면 쪽 0.22 x 옆면 쪽 0.3 x 높이 0.62, 안쪽 아래가 비스듬히 깎임). 꽂혀 있을 때 렌즈가 넓은 앞면 쪽을 본다.
 *   서 있으면 접이식 집게 팔(X자 칸 넷)을 펴고 몸통 옆 아래로 내려와 어두운 판·흰 등이 있는 면으로 보는 방향을 본다(렌즈는 옆). 걸으면 다시 꽂힘.
 * - 다리: 넓은 면 홈에 끼운 가는 막대 넷(앞 둘·뒤 둘). 위 끝 핀이 홈 아래 끝에 있고 막대는 면을 따라 내려와 몸통 아래 고정쇠를 지나 땅에 닿음.
 *   걸을 때 엇갈린 둘씩 번갈아 핀이 홈을 따라 올라가며(발을 듦) 바깥으로 살짝 벌어짐.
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
    static final float HIP = 1.1F, TOP = 2.95F, W = 0.36F, D = 0.15F, H = TOP - HIP;
    /** 머리: 넓은 면 쪽 폭, 높이, 깎인 높이, 계단 수. */
    static final float HW = 0.22F, HH = 0.62F, CH = 0.15F, SPLIT = W - HW;
    static final int N = 4;
    /** 홈(= 다리): {면 +1/-1, x, 아래 비율, 위 비율, 다리 무리}. */
    static final float[][] SLOTS = {{1, -0.21F, 0.26F, 0.72F, 0}, {1, 0.03F, 0.10F, 0.62F, 1}, {-1, -0.25F, 0.16F, 0.80F, 1}, {-1, -0.06F, 0.15F, 0.76F, 0}};

    static final float SCALE = 0.85F;

    private final BlockBoxes bb;

    public CaretakerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.bb = new BlockBoxes(ctx.getBlockRenderDispatcher());
        this.shadowRadius = 0.34F;
    }

    @Override
    public void render(CaretakerRobot e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float body = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        float rel = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - body), -75.0F, 75.0F);
        float pitch = Mth.clamp(Mth.lerp(pt, e.xRotO, e.getXRot()), -40.0F, 40.0F);
        float wpos = e.walkAnimation.position(pt), wspd = Math.min(1.0F, e.walkAnimation.speed(pt));
        float ph = Mth.sin(wpos * 0.6662F) * wspd, pc = Mth.cos(wpos * 0.6662F) * wspd;
        float bob = Math.abs(Mth.cos(wpos * 0.6662F)) * 0.02F * wspd;
        float t = e.tickCount + pt;
        float dep = Mth.lerp(pt, e.unfoldO, e.unfoldC);
        float ext = 0.5F + 0.5F * Mth.sin(t * 0.021F + e.getId() * 1.7F);                   // 펼친 채 천천히 내렸다 올림(둘러보기)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-body));
        ps.mulPose(Axis.YP.rotationDegrees(-90.0F));                                        // 모형 +x(머리 쪽 좁은 면) = 앞, 넓은 면 = 양옆
        ps.scale(SCALE, SCALE, SCALE);                                                      // v0.71: 조금 작게(키 2.95 → 2.5)
        ps.translate(0.0F, bob, 0.0F);
        for (float[] s : SLOTS) {
            float sg = s[4] == 0 ? 1.0F : -1.0F;
            leg(ps, buf, light, s, sg * 0.25F * ph, 0.12F * Math.max(0.0F, sg * pc), bob);
        }
        body(ps, buf, light, dep);
        head(ps, buf, light, rel, pitch, dep, ext, t);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3 - 2 * x);
    }

    private static float fillTop(int k) {
        return TOP - HH + CH * (N - 1 - k) / N;
    }

    /** 다리 = 옆면(넓은 면) 홈에 끼운 막대: 위 끝 핀이 홈을 따라 미끄러지고 막대는 면을 따라 내려와 몸통 아래로 빠진다. 걸을 때 면 안에서 앞뒤로 흔들고 앞으로 갈 때 핀이 올라가 발을 듦. */
    private void leg(PoseStack ps, MultiBufferSource buf, int light, float[] s, float ang, float lift, float bob) {
        float side = s[0], len = HIP + s[2] * H + 0.06F + bob;
        ps.pushPose();
        ps.translate(s[1], len - bob + lift, side * (D + 0.026F));
        ps.mulPose(Axis.ZP.rotation(ang));
        bb.cube(ps, buf, DARK, new Vector3f(0.0F, 0.0F, 0.0F), 0.05F, light);                 // 핀
        bb.box(ps, buf, PALE, -0.022F, -len + 0.04F, -0.022F, 0.022F, 0.0F, 0.022F, light);    // 가는 막대
        bb.box(ps, buf, DARK, -0.032F, -len, -0.035F, 0.032F, -len + 0.04F, 0.035F, light);    // 끝
        ps.popPose();
    }

    private void body(PoseStack ps, MultiBufferSource buf, int light, float dep) {
        bb.box(ps, buf, WHITE, -W, HIP, -D, SPLIT, TOP, D, light);
        bb.box(ps, buf, WHITE, SPLIT, HIP, -D, W, TOP - HH, D, light);
        float e = 0.004F;
        for (int k = 0; k < N; k++) {                                                         // 머리 자리 바닥(비스듬히, 계단)
            float xa = SPLIT + HW * k / N, xb = SPLIT + HW * (k + 1) / N;
            if (k < N - 1) bb.box(ps, buf, WHITE, xa, TOP - HH, -D, xb, fillTop(k), D, light);
            if (dep > 0.001F) bb.box(ps, buf, BLACK, xa + (k == 0 ? e : 0), fillTop(k) + (k < N - 1 ? e : 0), -D + e,
                    xb - (k == N - 1 ? e : 0), TOP - e, D - e, light);                         // 머리가 빠진 구멍
        }
        for (int side = 1; side >= -1; side -= 2) {                                           // 넓은 앞뒤 면
            float z0 = side > 0 ? D : -D - 0.004F, z1 = z0 + 0.004F, zo = side * (D + 0.004F);
            bb.seg(ps, buf, GREY, new Vector3f(SPLIT, TOP + 0.002F, zo), new Vector3f(SPLIT, TOP - HH + CH, zo), 0.012F, light);
            bb.seg(ps, buf, GREY, new Vector3f(SPLIT, TOP - HH + CH, zo), new Vector3f(W + 0.002F, TOP - HH, zo), 0.012F, light);
            for (float[] s : SLOTS) {
                if (s[0] != side) continue;
                float x = s[1], y0 = HIP + s[2] * H, y1 = HIP + s[3] * H;
                bb.box(ps, buf, GREY, x - 0.034F, y0, z0, x + 0.034F, y1, z1, light);           // 홈 테
                bb.box(ps, buf, BLACK, x - 0.011F, y0 + 0.025F, z0 - 0.003F * side, x + 0.011F, y1 - 0.025F, z1 + 0.003F * side, light);
                bb.box(ps, buf, DARK, x - 0.045F, HIP, side > 0 ? z0 : z0 - 0.05F, x + 0.045F, HIP + 0.05F, side > 0 ? z1 + 0.05F : z1, light);   // 아래 고정쇠
            }
            for (float[] r : new float[][]{{-W + .045F, TOP - .045F}, {-W + .045F, HIP + .045F}, {W - .045F, HIP + .045F},
                    {SPLIT - .045F, TOP - .045F}, {W - .045F, TOP - HH - .055F}}) {           // 나사
                bb.box(ps, buf, DARK, r[0] - .016F, r[1] - .016F, z0 - .002F, r[0] + .016F, r[1] + .016F, z1 + .002F, light);
            }
        }
        for (int sx = 1; sx >= -1; sx -= 2) {                                                 // 좁은 옆면 나사
            float x0 = sx > 0 ? W : -W - 0.004F;
            float[] ys = sx > 0 ? new float[]{HIP + .045F, TOP - HH - .055F} : new float[]{HIP + .045F, TOP - .045F};
            for (float rz : new float[]{-D + .04F, D - .04F}) {
                for (float ry : ys) bb.box(ps, buf, DARK, x0 - .002F, ry - .016F, rz - .016F, x0 + .006F, ry + .016F, rz + .016F, light);
            }
        }
        bb.box(ps, buf, GREY, W, TOP - HH - 0.006F, -D, W + 0.004F, TOP - HH + 0.006F, D, light);   // 옆면 머리 이음매
        bb.box(ps, buf, GREY, SPLIT - 0.006F, TOP, -D, SPLIT + 0.006F, TOP + 0.004F, D, light);    // 윗면 이음매
    }

    /** 머리: 꽂힌 자리(렌즈가 앞을 봄) → 바깥으로 빠졌다가 몸통 옆 아래로 내려와 보는 방향을 향함. 그 사이를 접이식 집게 팔이 잇는다. */
    private void head(PoseStack ps, MultiBufferSource buf, int light, float rel, float pitch, float dep, float ext, float t) {
        Vector3f dock = new Vector3f(SPLIT + HW / 2, TOP - HH / 2, 0.0F);
        float r = (float) Math.toRadians(-rel) * 0.5F;
        float ox = 0.5F, oy = -(0.9F + 0.18F * ext), oz = 0.18F + 0.10F * ext;
        Vector3f out = new Vector3f(dock.x + ox * Mth.cos(r) + oz * Mth.sin(r), dock.y + oy, dock.z - ox * Mth.sin(r) + oz * Mth.cos(r));
        float a = smooth(dep * 2.2F), b = smooth((dep - 0.3F) / 0.7F), yp = smooth((dep - 0.25F) / 0.6F);
        Vector3f pos = new Vector3f(Mth.lerp(a, dock.x, out.x), Mth.lerp(b, dock.y, out.y), Mth.lerp(a, dock.z, out.z));
        float hy = Mth.lerp(yp, -90.0F, 90.0F - rel), hp = pitch * yp;                     // 앞 = 모형 +x
        if (dep > 0.02F) {
            float ry = (float) Math.toRadians(hy), rp = (float) Math.toRadians(hp);
            float ty = HH / 2 * Mth.cos(rp), tz = HH / 2 * Mth.sin(rp);
            Vector3f p = new Vector3f(pos.x + tz * Mth.sin(ry), pos.y + ty, pos.z + tz * Mth.cos(ry));   // 머리 윗면 가운데
            tongs(ps, buf, light, new Vector3f(dock.x, TOP - 0.17F, 0.0F), p);
        }
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        ps.mulPose(Axis.YP.rotationDegrees(hy));
        ps.mulPose(Axis.XP.rotationDegrees(hp));
        float hw = D, hd = HW / 2, hh = HH / 2;
        for (int k = 0; k < N; k++) {                                                         // 머리 조각(안쪽 = +z 아래가 깎임)
            bb.box(ps, buf, WHITE, -hw, -hh + CH * (N - 1 - k) / N, hd - HW * (k + 1) / N, hw, hh, hd - HW * k / N, light);
        }
        float ly = hh - 0.37F * HH;                                                           // 렌즈(+x 면, 세로로 긴 타원)
        bb.box(ps, buf, GREY, hw, ly - 0.12F, -0.065F, hw + 0.008F, ly + 0.12F, 0.065F, light);
        bb.box(ps, buf, GREY, hw, ly - 0.085F, -0.082F, hw + 0.008F, ly + 0.085F, 0.082F, light);
        bb.box(ps, buf, LENS, hw + 0.004F, ly - 0.1F, -0.048F, hw + 0.016F, ly + 0.1F, 0.048F, light);
        bb.box(ps, buf, LENS, hw + 0.004F, ly - 0.068F, -0.064F, hw + 0.016F, ly + 0.068F, 0.064F, light);
        float bot = -hh + CH * (N - 1) / N;                                                   // 보는 면(+z): 어두운 판, 흰 등, 작은 구멍
        bb.box(ps, buf, DARK, -hw + 0.03F, bot + 0.03F, hd, hw - 0.03F, hh - 0.03F, hd + 0.006F, light);
        if (((int) (t / 4) % 23) != 0) bb.box(ps, buf, LED, 0.07F, 0.19F, hd, 0.115F, 0.235F, hd + 0.014F, FULL);
        bb.box(ps, buf, BLACK, 0.08F, -0.13F, hd, 0.11F, -0.10F, hd + 0.01F, light);
        for (float x : new float[]{-hw + 0.04F, hw - 0.04F}) {                               // 나사(바깥 -z 면 = 꽂혔을 때 옆면)
            for (float y : new float[]{-hh + 0.045F, hh - 0.045F}) {
                bb.box(ps, buf, DARK, x - 0.016F, y - 0.016F, -hd - 0.006F, x + 0.016F, y + 0.016F, -hd + 0.002F, light);
            }
        }
        for (float z : new float[]{-hd + 0.035F, hd - 0.035F}) {                             // 렌즈 면 위 나사
            bb.box(ps, buf, DARK, hw - 0.002F, hh - 0.05F, z - 0.015F, hw + 0.006F, hh - 0.02F, z + 0.015F, light);
        }
        if (dep > 0.02F) bb.box(ps, buf, DARK, -0.06F, hh, -0.04F, 0.06F, hh + 0.025F, 0.04F, light);   // 팔 받침
        ps.popPose();
    }

    /** 접이식 집게 팔: a → p 사이 X자 칸 넷. 막대 길이가 일정해 펼칠수록 좁아지고 접으면 넓어진다. */
    private void tongs(PoseStack ps, MultiBufferSource buf, int light, Vector3f a, Vector3f p) {
        Vector3f v = new Vector3f(p).sub(a);
        float len = v.length();
        if (len < 1.0e-3F) return;
        Vector3f d = new Vector3f(v).div(len);
        Vector3f pr = new Vector3f(d.y, -d.x, 0.0F);
        if (pr.length() < 0.2F) pr.set(0.0F, d.z, -d.y);
        pr.normalize();
        int n = 4;
        float bar = 0.3F, st = len / n, w = (float) Math.sqrt(Math.max(0.0F, bar * bar - st * st)) / 2;
        Vector3f[] up = new Vector3f[n + 1], lo = new Vector3f[n + 1];
        up[0] = lo[0] = a;
        up[n] = lo[n] = p;
        for (int k = 1; k < n; k++) {
            Vector3f c = new Vector3f(v).mul(k / (float) n).add(a);
            float sg = (k & 1) == 1 ? w : -w;
            up[k] = new Vector3f(pr).mul(sg).add(c);
            lo[k] = new Vector3f(pr).mul(-sg).add(c);
        }
        for (int k = 0; k < n; k++) {
            bb.seg(ps, buf, BLACK, up[k], up[k + 1], 0.04F, light);
            bb.seg(ps, buf, BLACK, lo[k], lo[k + 1], 0.04F, light);
        }
        for (int k = 1; k < n; k++) {
            bb.cube(ps, buf, DARK, up[k], 0.05F, light);
            bb.cube(ps, buf, DARK, lo[k], 0.05F, light);
        }
        bb.cube(ps, buf, DARK, a, 0.07F, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CaretakerRobot e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
