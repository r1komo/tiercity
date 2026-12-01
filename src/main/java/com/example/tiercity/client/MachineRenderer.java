package com.example.tiercity.client;

import com.example.tiercity.ConstructionMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 건설 기계 모양: 진짜 블록 모델(텍스처)을 칸마다 쌓아 만든 모형(도시와 같은 질감). 상자는 1칸 안팎의 칸으로 나눠 그려 텍스처가 늘어나지 않는다.
 * 좌표는 블록 단위, 몸통은 앞이 +z(로컬), 도는 부분(탑·팔·도르래·집게)은 팔 방향이 +z.
 * - 다리 넷(원작 9화의 긴 다리): 엉덩이 관절, 넓적다리(유압 실린더), 무릎(바깥·위로 굽음), 정강이, 발목, 넓은 발판. 걸음은 MachineClient.
 * - 몸통: 황토색 몸통과 아래 기계 상자, 네 귀퉁이 엉덩이 덮개, 뒤 노랑·검정 줄무늬, 앞에 굵은 목과 머리(커다란 둥근 눈 등, 차양, 턱, 안테나),
 *   어깨 배기관, 등 뒤쪽 자재 칸(콘크리트 블록 4개).
 * - 탑: 등 위 회전대와 짧은 격자 기둥, 꼭대기 작업등(늘 켜짐)과 깜빡이는 빨간 경고등.
 * - 팔: 바깥 팔(고정) + 늘어나는 안쪽 팔, 뒤 균형추. 도르래에서 사슬이 집게까지 내려오고, 집게가 콘크리트 블록을 문다.
 */
public class MachineRenderer extends EntityRenderer<ConstructionMachine> {
    private static final BlockState OCHRE = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
    private static final BlockState STEEL = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState DARK = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState GREY = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState IRON = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState YELLOW = Blocks.YELLOW_CONCRETE.defaultBlockState();
    private static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState LOAD = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState EYE = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
    private static final BlockState BEACON = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true);
    private static final int FULL = 0xF000F0;

    private final BlockRenderDispatcher blocks;

    public MachineRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ConstructionMachine e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int h = e.wallHeight();
        float belly = ConstructionMachine.bellyY(h), deck = ConstructionMachine.deckY(h), jib = ConstructionMachine.jibY(h);
        float walk = e.walk(pt), lift = e.lift(pt), bob = MachineClient.bob(walk, lift);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.bodyYaw()));
        for (int i = 0; i < 4; i++) leg(ps, buf, light, i, belly + bob, MachineClient.foot(i, walk, lift));
        ps.translate(0.0F, bob, 0.0F);
        body(ps, buf, light, belly, deck);
        ps.popPose();
        // 도는 부분
        ps.pushPose();
        ps.translate(0.0F, bob, 0.0F);
        ps.mulPose(Axis.YP.rotationDegrees(e.slew(pt)));
        tower(e, ps, buf, light, deck, jib);
        float reach = e.reach(pt), hook = e.hook(pt) - bob;
        boom(ps, buf, light, jib, reach);
        hoist(e, ps, buf, light, jib, reach, hook);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** 다리 하나: 엉덩이, 무릎(두 마디 IK, 무릎은 바깥·위·앞뒤 끝 쪽으로 굽음), 발. */
    private void leg(PoseStack ps, MultiBufferSource buf, int light, int i, float belly, Vector3f foot) {
        float sx = MachineClient.LEGS[i][0], sz = MachineClient.LEGS[i][1];
        Vector3f hip = new Vector3f(sx * MachineClient.HIP_X, belly + 0.4F, sz * MachineClient.HIP_Z);
        Vector3f ankle = new Vector3f(foot).add(0, 0.7F, 0);
        Vector3f neutral = new Vector3f(sx * MachineClient.FOOT_X, 0.7F, sz * MachineClient.FOOT_Z);
        float len = 0.56F * neutral.distance(hip);                      // 마디 길이(다리가 곧게 펴지지 않을 만큼)
        Vector3f v = new Vector3f(ankle).sub(hip);
        float d = Math.min(v.length(), 2 * len * 0.995F);
        Vector3f dir = new Vector3f(v).normalize();
        Vector3f bend = new Vector3f(sx * 0.6F, 0.5F, sz * 0.8F);
        bend.sub(new Vector3f(dir).mul(bend.dot(dir))).normalize();
        float off = (float) Math.sqrt(Math.max(0, len * len - d * d / 4));
        Vector3f knee = new Vector3f(hip).add(new Vector3f(dir).mul(d / 2)).add(bend.mul(off));
        ankle = new Vector3f(hip).add(new Vector3f(dir).mul(d));
        cube(ps, buf, GREY, hip, 0.95F, light);                                    // 엉덩이 관절
        seg(ps, buf, OCHRE, hip, knee, 0.75F, light);                              // 넓적다리
        Vector3f side = new Vector3f(sx * 0.48F, 0, 0);                           // 유압 실린더(바깥쪽)
        Vector3f p0 = new Vector3f(hip).lerp(knee, 0.12F).add(side), p1 = new Vector3f(hip).lerp(knee, 0.62F).add(side);
        Vector3f p2 = new Vector3f(hip).lerp(knee, 0.9F).add(side);
        seg(ps, buf, GREY, p0, p1, 0.3F, light);
        seg(ps, buf, IRON, p1, p2, 0.16F, light);
        cube(ps, buf, DARK, knee, 0.95F, light);                                   // 무릎
        seg(ps, buf, STEEL, knee, ankle, 0.55F, light);                            // 정강이
        seg(ps, buf, DARK, new Vector3f(knee).lerp(ankle, 0.7F), ankle, 0.68F, light);
        cube(ps, buf, GREY, ankle, 0.6F, light);                                   // 발목
        Vector3f f = new Vector3f(ankle).sub(0, 0.7F, 0);
        box(ps, buf, DARK, f.x - 0.65F, f.y, f.z - 0.8F, f.x + 0.65F, f.y + 0.3F, f.z + 0.8F, light);   // 발판
        box(ps, buf, GREY, f.x - 0.4F, f.y + 0.3F, f.z - 0.5F, f.x + 0.4F, f.y + 0.45F, f.z + 0.5F, light);
        for (int t = -1; t <= 1; t++) {                                            // 발가락(앞뒤 끝 쪽)
            float z0 = sz > 0 ? f.z + 0.8F : f.z - 1.15F;
            box(ps, buf, DARK, f.x + t * 0.42F - 0.12F, f.y, z0, f.x + t * 0.42F + 0.12F, f.y + 0.2F, z0 + 0.35F, light);
        }
    }

    /** 몸통·목·머리·자재 칸. */
    private void body(PoseStack ps, MultiBufferSource buf, int light, float b, float d) {
        box(ps, buf, DARK, -1.0F, b - 0.6F, -2.0F, 1.0F, b, 2.0F, light);                     // 아래 기계 상자
        box(ps, buf, GREY, -0.6F, b - 0.9F, -1.0F, 0.6F, b - 0.6F, 1.0F, light);
        box(ps, buf, OCHRE, -1.5F, b, -3.5F, 1.5F, d - 0.2F, 3.5F, light);                    // 몸통
        box(ps, buf, STEEL, -1.6F, d - 0.2F, -3.6F, 1.6F, d, 3.6F, light);                    // 등판
        for (float sx : new float[]{-1, 1}) {
            float x0 = sx < 0 ? -1.58F : 1.5F;
            box(ps, buf, GREY, x0, b + 0.9F, -3.3F, x0 + 0.08F, b + 1.1F, 3.3F, light);       // 옆 판 이음매
            for (float sz : new float[]{-1, 1}) {                                              // 엉덩이 덮개
                float cx = sx * MachineClient.HIP_X, cz = sz * MachineClient.HIP_Z;
                box(ps, buf, GREY, cx - 0.6F, b - 0.2F, cz - 0.65F, cx + 0.6F, b + 1.2F, cz + 0.65F, light);
            }
            box(ps, buf, DARK, sx * 1.1F - 0.18F, d, 2.3F, sx * 1.1F + 0.18F, d + 1.5F, 2.66F, light);   // 어깨 배기관
            box(ps, buf, BLACK, sx * 1.1F - 0.22F, d + 1.5F, 2.26F, sx * 1.1F + 0.22F, d + 1.6F, 2.7F, light);
        }
        for (int i = 0; i < 7; i++) {                                                          // 뒤 줄무늬
            float x = -1.4F + i * 0.4F;
            box(ps, buf, (i & 1) == 0 ? YELLOW : BLACK, x, b + 0.2F, -3.6F, x + 0.4F, b + 0.6F, -3.5F, light);
        }
        // 목과 머리
        seg(ps, buf, OCHRE, new Vector3f(0, d - 0.7F, 2.9F), new Vector3f(0, d + 1.5F, 5.0F), 1.05F, light);
        seg(ps, buf, GREY, new Vector3f(0, d - 0.3F, 3.6F), new Vector3f(0, d + 1.2F, 5.0F), 0.4F, light);
        box(ps, buf, OCHRE, -0.75F, d + 1.1F, 4.6F, 0.75F, d + 2.3F, 6.4F, light);
        box(ps, buf, STEEL, -0.85F, d + 2.3F, 4.5F, 0.85F, d + 2.45F, 6.6F, light);           // 차양
        box(ps, buf, DARK, -0.62F, d + 1.4F, 6.4F, 0.62F, d + 2.2F, 6.48F, light);
        box(ps, buf, EYE, -0.32F, d + 1.5F, 6.45F, 0.32F, d + 2.1F, 6.6F, FULL);              // 큰 눈
        box(ps, buf, LAMP, -0.6F, d + 1.45F, 6.45F, -0.45F, d + 1.6F, 6.55F, FULL);
        box(ps, buf, LAMP, 0.45F, d + 1.45F, 6.45F, 0.6F, d + 1.6F, 6.55F, FULL);
        box(ps, buf, GREY, -0.55F, d + 0.85F, 5.0F, 0.55F, d + 1.1F, 6.2F, light);            // 턱
        box(ps, buf, IRON, 0.45F, d + 2.45F, 4.9F, 0.53F, d + 3.2F, 4.98F, light);            // 안테나
        // 자재 칸(등 뒤쪽): 콘크리트 블록 2x2
        box(ps, buf, STEEL, -1.1F, d, -3.4F, 1.1F, d + 0.15F, -1.4F, light);
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -1.0F : 0.05F, z = (i & 2) == 0 ? -3.3F : -2.35F;
            box(ps, buf, LOAD, x, d + 0.15F, z, x + 0.9F, d + 0.85F, z + 0.9F, light);
        }
    }

    private void tower(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float deck, float jib) {
        box(ps, buf, GREY, -1.0F, deck, -1.0F, 1.0F, deck + 0.5F, 1.0F, light);               // 회전대
        box(ps, buf, OCHRE, -0.7F, deck + 0.5F, -0.7F, 0.7F, deck + 1.2F, 0.7F, light);
        float top = jib - 0.35F;
        for (float[] c : new float[][]{{-0.5F, -0.5F}, {0.35F, -0.5F}, {-0.5F, 0.35F}, {0.35F, 0.35F}}) {   // 네 기둥
            box(ps, buf, OCHRE, c[0], deck + 1.2F, c[1], c[0] + 0.15F, top, c[1] + 0.15F, light);
        }
        for (float y = deck + 1.6F; y < top - 0.3F; y += 1.0F) {                                  // 가로대(격자)
            box(ps, buf, OCHRE, -0.5F, y, -0.5F, 0.5F, y + 0.1F, -0.4F, light);
            box(ps, buf, OCHRE, -0.5F, y, 0.4F, 0.5F, y + 0.1F, 0.5F, light);
            box(ps, buf, OCHRE, -0.5F, y + 0.5F, -0.5F, -0.4F, y + 0.6F, 0.5F, light);
            box(ps, buf, OCHRE, 0.4F, y + 0.5F, -0.5F, 0.5F, y + 0.6F, 0.5F, light);
        }
        box(ps, buf, GREY, -0.65F, top, -0.65F, 0.65F, jib + 0.5F, 0.65F, light);              // 팔 머리
        box(ps, buf, LAMP, -0.2F, jib + 0.5F, 0.3F, 0.2F, jib + 0.8F, 0.6F, FULL);              // 작업등
        if ((e.tickCount / 15) % 2 == 0) box(ps, buf, BEACON, -0.12F, jib + 0.5F, -0.4F, 0.12F, jib + 0.75F, -0.16F, FULL);
    }

    private void boom(PoseStack ps, MultiBufferSource buf, int light, float jib, float reach) {
        float y0 = jib - 0.3F, y1 = jib + 0.35F;
        box(ps, buf, OCHRE, -0.4F, y0, 0.65F, 0.4F, y1, 3.2F, light);                          // 바깥 팔
        box(ps, buf, YELLOW, -0.3F, y0 + 0.08F, 3.2F, 0.3F, y1 - 0.08F, Math.max(3.3F, reach + 0.6F), light);   // 늘어나는 팔
        box(ps, buf, GREY, -0.35F, y0 - 0.05F, -3.0F, 0.35F, y1, -0.65F, light);               // 뒤 팔
        box(ps, buf, GREY, -0.6F, y0 - 0.9F, -3.2F, 0.6F, y1 + 0.2F, -2.0F, light);            // 균형추
        box(ps, buf, LOAD, -0.55F, y0 - 0.85F, -3.15F, 0.55F, y0 - 0.15F, -2.05F, light);
    }

    private void hoist(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float jib, float reach, float hook) {
        float trolleyY = jib - 0.3F;
        box(ps, buf, STEEL, -0.35F, trolleyY - 0.35F, reach - 0.35F, 0.35F, trolleyY, reach + 0.35F, light);   // 도르래
        float head = hook + 1.0F;                                                                 // 집게 머리 아랫면
        float cableTop = trolleyY - 0.35F, cableBot = head + 0.35F;
        for (float y = cableBot; y < cableTop - 0.01F; y += 1.0F) {                               // 사슬
            float y1 = Math.min(cableTop, y + 1.0F);
            ps.pushPose();
            ps.translate(-0.5F, y, reach - 0.5F);
            ps.scale(1.0F, y1 - y, 1.0F);
            blocks.renderSingleBlock(CHAIN, ps, buf, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        box(ps, buf, DARK, -0.55F, head, reach - 0.55F, 0.55F, head + 0.35F, reach + 0.55F, light);   // 집게 머리
        box(ps, buf, GREY, -0.62F, hook + 0.25F, reach - 0.3F, -0.5F, head, reach + 0.3F, light);     // 집게 팔
        box(ps, buf, GREY, 0.5F, hook + 0.25F, reach - 0.3F, 0.62F, head, reach + 0.3F, light);
        if (e.carrying()) box(ps, buf, LOAD, -0.5F, hook, reach - 0.5F, 0.5F, hook + 1.0F, reach + 0.5F, light);
    }

    /** a에서 b까지 굵기 w의 막대(1칸 안팎으로 나눠 그림). */
    private void seg(PoseStack ps, MultiBufferSource buf, BlockState st, Vector3f a, Vector3f b, float w, int light) {
        Vector3f v = new Vector3f(b).sub(a);
        float len = v.length();
        if (len < 1.0e-3F) return;
        ps.pushPose();
        ps.translate(a.x, a.y, a.z);
        ps.mulPose(new Quaternionf().rotationTo(0, 1, 0, v.x / len, v.y / len, v.z / len));
        box(ps, buf, st, -w / 2, 0, -w / 2, w / 2, len, w / 2, light);
        ps.popPose();
    }

    private void cube(PoseStack ps, MultiBufferSource buf, BlockState st, Vector3f c, float w, int light) {
        box(ps, buf, st, c.x - w / 2, c.y - w / 2, c.z - w / 2, c.x + w / 2, c.y + w / 2, c.z + w / 2, light);
    }

    /** 상자를 1칸 안팎의 칸으로 나눠 블록 모델을 그린다(텍스처가 거의 늘어나지 않게). */
    private void box(PoseStack ps, MultiBufferSource buf, BlockState st, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        int nx = Math.max(1, Math.round(x1 - x0)), ny = Math.max(1, Math.round(y1 - y0)), nz = Math.max(1, Math.round(z1 - z0));
        float sx = (x1 - x0) / nx, sy = (y1 - y0) / ny, sz = (z1 - z0) / nz;
        for (int i = 0; i < nx; i++) {
            for (int j = 0; j < ny; j++) {
                for (int k = 0; k < nz; k++) {
                    ps.pushPose();
                    ps.translate(x0 + i * sx, y0 + j * sy, z0 + k * sz);
                    ps.scale(sx, sy, sz);
                    blocks.renderSingleBlock(st, ps, buf, light, OverlayTexture.NO_OVERLAY);
                    ps.popPose();
                }
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ConstructionMachine e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
