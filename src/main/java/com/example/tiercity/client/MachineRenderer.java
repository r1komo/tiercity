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
import org.joml.Vector3f;

/**
 * 건설 기계 모양(원작 9화의 긴 다리 건설 로봇): 진짜 블록 모델(텍스처)을 칸마다 쌓아 만든 모형(도시와 같은 질감).
 * 좌표는 블록 단위, 몸통은 앞이 +z(로컬), 도는 부분(탑·팔·도르래·집게)은 팔 방향이 +z.
 * - 다리 넷: 몸통 옆 엉덩이에서 넓적다리가 위·바깥으로 올라가 몸통보다 높은 무릎에서 꺾이고, 긴 정강이가 앞뒤로 멀리 내려와
 *   발목에서 짧은 발끝이 바깥으로 땅을 짚는다(거미다리처럼). 걸음은 MachineClient.
 * - 몸통: 높이 떠 있는 회색 원통형 몸통(갈빗대 같은 띠, 옆 배관, 앞 작은 등, 아래 기계 상자), 등 뒤쪽 자재 칸(콘크리트 블록 4개).
 * - 탑: 등 위 회전대와 원통 기둥, 꼭대기 작업등(늘 켜짐)과 깜빡이는 빨간 경고등.
 * - 팔: 바깥 팔(고정) + 늘어나는 안쪽 팔, 뒤 균형추. 도르래에서 사슬이 집게까지 내려오고, 집게가 콘크리트 블록을 문다.
 */
public class MachineRenderer extends EntityRenderer<ConstructionMachine> {
    private static final BlockState HULL = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState RIB = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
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
    private final BlockBoxes bb;

    public MachineRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderDispatcher();
        this.bb = new BlockBoxes(blocks);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ConstructionMachine e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int h = e.wallHeight();
        float belly = ConstructionMachine.bellyY(h), deck = ConstructionMachine.deckY(h), jib = ConstructionMachine.jibY(h);
        float walk = e.walk(pt), lift = e.lift(pt), bob = MachineClient.bob(walk, lift);
        float s = ConstructionMachine.S;                                                   // 몸통·탑·팔은 모형 단위 x s로 그림(다리·자재·집게는 실제 칸 단위)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.bodyYaw()));
        for (int i = 0; i < 4; i++) leg(ps, buf, light, i, belly, bob, MachineClient.foot(i, walk, lift));
        ps.translate(0.0F, bob, 0.0F);
        bin(ps, buf, light, deck);
        ps.translate(0.0F, belly, 0.0F);
        ps.scale(s, s, s);
        body(ps, buf, light, 0.0F, 1.6F);
        ps.popPose();
        // 도는 부분
        ps.pushPose();
        ps.translate(0.0F, bob, 0.0F);
        ps.mulPose(Axis.YP.rotationDegrees(e.slew(pt)));
        float reach = e.reach(pt), hook = e.hook(pt) - bob;
        hoist(e, ps, buf, light, jib, reach, hook);
        ps.pushPose();
        ps.translate(0.0F, deck, 0.0F);
        ps.scale(s, s, s);
        tower(e, ps, buf, light, 0.0F, 3.6F);
        ps.translate(0.0F, 3.6F, 0.0F);
        boom(ps, buf, light, 0.0F, reach / s);
        ps.popPose();
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /**
     * 다리 하나: 엉덩이 → 무릎(몸통보다 높이, 위·바깥으로 꺾임) → 발목 → 발끝(땅).
     * 넓적다리·정강이 길이는 서 있는 자세(엉덩이, 무릎, 발목 기본 자리)에서 정하고, 걸을 때는 두 마디 IK(무릎은 위·바깥 쪽).
     */
    private void leg(PoseStack ps, MultiBufferSource buf, int light, int i, float belly, float bob, Vector3f foot) {
        float sx = MachineClient.LEGS[i][0], sz = MachineClient.LEGS[i][1];
        Vector3f hip = new Vector3f(sx * MachineClient.HIP_X, belly + 1.2F, sz * MachineClient.HIP_Z);
        Vector3f kneeN = new Vector3f(hip).add(sx * MachineClient.KNEE_X, MachineClient.KNEE_Y, sz * MachineClient.KNEE_Z);
        Vector3f ankleN = new Vector3f(sx * MachineClient.FOOT_X, MachineClient.ANKLE_UP, sz * (MachineClient.FOOT_Z - MachineClient.ANKLE_IN));
        float l1 = kneeN.distance(hip), l2 = ankleN.distance(kneeN);
        hip.y += bob;
        Vector3f ankle = new Vector3f(foot).add(0, MachineClient.ANKLE_UP, -sz * MachineClient.ANKLE_IN);
        Vector3f v = new Vector3f(ankle).sub(hip);
        float d = Math.max(Math.abs(l1 - l2) + 0.01F, Math.min(v.length(), (l1 + l2) * 0.999F));
        Vector3f dir = new Vector3f(v).normalize();
        float a = (l1 * l1 - l2 * l2 + d * d) / (2 * d);
        float off = (float) Math.sqrt(Math.max(0, l1 * l1 - a * a));
        Vector3f bend = new Vector3f(sx * 0.5F, 1.0F, sz * 0.6F);
        bend.sub(new Vector3f(dir).mul(bend.dot(dir))).normalize();
        Vector3f knee = new Vector3f(hip).add(new Vector3f(dir).mul(a)).add(bend.mul(off));
        ankle = new Vector3f(hip).add(new Vector3f(dir).mul(d));
        bb.cube(ps, buf, GREY, new Vector3f(sx * (MachineClient.HIP_X + 0.2F), hip.y, hip.z), 1.1F, light);   // 엉덩이 받침
        bb.cube(ps, buf, DARK, hip, 0.75F, light);
        bb.seg(ps, buf, STEEL, hip, knee, 0.6F, light);                               // 넓적다리
        bb.seg(ps, buf, DARK, hip, new Vector3f(hip).lerp(knee, 0.18F), 0.75F, light);
        Vector3f up = new Vector3f(0, 0.48F, 0);                                         // 유압 실린더(위쪽)
        bb.seg(ps, buf, GREY, new Vector3f(hip).lerp(knee, 0.1F).add(up), new Vector3f(hip).lerp(knee, 0.6F).add(up), 0.27F, light);
        bb.seg(ps, buf, IRON, new Vector3f(hip).lerp(knee, 0.6F).add(up), new Vector3f(hip).lerp(knee, 0.88F).add(up), 0.15F, light);
        bb.cube(ps, buf, DARK, knee, 0.85F, light);                                     // 무릎
        Vector3f mid = new Vector3f(knee).lerp(ankle, 0.3F);
        bb.seg(ps, buf, STEEL, knee, mid, 0.55F, light);                                // 정강이(위 굵은 칼집 + 아래 가는 대)
        bb.cube(ps, buf, RIB, mid, 0.62F, light);
        bb.seg(ps, buf, STEEL, mid, ankle, 0.4F, light);
        bb.cube(ps, buf, RIB, new Vector3f(mid).lerp(ankle, 0.5F), 0.46F, light);
        bb.cube(ps, buf, DARK, ankle, 0.52F, light);                                    // 발목
        bb.seg(ps, buf, STEEL, ankle, foot, 0.32F, light);                              // 발끝
        bb.box(ps, buf, DARK, foot.x - 0.45F, foot.y, foot.z - 0.5F, foot.x + 0.45F, foot.y + 0.2F, foot.z + 0.5F, light);
    }

    /** 몸통(원통형, 띠)·배관·앞 등·자재 칸. */
    private void body(PoseStack ps, MultiBufferSource buf, int light, float b, float d) {
        bb.box(ps, buf, DARK, -0.7F, b - 0.5F, -2.0F, 0.7F, b, 2.0F, light);                 // 아래 기계 상자
        bb.box(ps, buf, GREY, -0.4F, b - 0.8F, -0.8F, 0.4F, b - 0.5F, 0.8F, light);
        bb.box(ps, buf, HULL, -0.9F, b, -3.4F, 0.9F, d, 3.4F, light);                      // 몸통(팔각 단면)
        bb.box(ps, buf, HULL, -1.3F, b + 0.4F, -3.4F, 1.3F, d - 0.4F, 3.4F, light);
        for (float z : new float[]{-2.6F, -1.0F, 1.0F, 2.6F}) {                             // 띠
            bb.box(ps, buf, RIB, -1.42F, b + 0.32F, z, 1.42F, d - 0.32F, z + 0.25F, light);
            bb.box(ps, buf, RIB, -1.0F, b - 0.1F, z, 1.0F, b + 0.45F, z + 0.25F, light);
            bb.box(ps, buf, RIB, -0.95F, d - 0.45F, z, 0.95F, d + 0.06F, z + 0.25F, light);
        }
        bb.box(ps, buf, DARK, -0.8F, b + 0.2F, 3.4F, 0.8F, d - 0.2F, 3.6F, light);          // 앞 마개와 작은 등
        bb.box(ps, buf, RIB, -0.4F, b + 0.45F, 3.6F, 0.4F, b + 1.15F, 3.72F, light);
        bb.box(ps, buf, EYE, -0.22F, b + 0.6F, 3.66F, 0.22F, b + 1.0F, 3.78F, FULL);
        bb.box(ps, buf, DARK, -0.8F, b + 0.2F, -3.6F, 0.8F, d - 0.2F, -3.4F, light);        // 뒤 마개와 줄무늬
        for (int i = 0; i < 4; i++) {
            float x = -0.8F + i * 0.4F;
            bb.box(ps, buf, (i & 1) == 0 ? YELLOW : BLACK, x, b + 0.4F, -3.66F, x + 0.4F, b + 0.7F, -3.6F, light);
        }
        for (float sx : new float[]{-1, 1}) {                                              // 옆 배관
            float x0 = sx < 0 ? -1.55F : 1.42F;
            bb.box(ps, buf, IRON, x0, b + 1.0F, -3.1F, x0 + 0.13F, b + 1.13F, 3.1F, light);
        }
    }

    /** 자재 칸(등 뒤쪽, 실제 칸 단위): 받침판과 콘크리트 블록 2x2(가운데가 팔 길이 BIN_REACH). */
    private void bin(PoseStack ps, MultiBufferSource buf, int light, float d) {
        float c = -ConstructionMachine.BIN_REACH;
        bb.box(ps, buf, STEEL, -1.4F, d, c - 1.4F, 1.4F, d + 0.15F, c + 1.4F, light);
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -0.95F : 0.05F, z = c + ((i & 2) == 0 ? -0.95F : 0.05F);
            bb.box(ps, buf, LOAD, x, d + 0.15F, z, x + 0.9F, d + 0.85F, z + 0.9F, light);
        }
    }

    private void tower(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float deck, float jib) {
        bb.box(ps, buf, GREY, -0.9F, deck, -0.9F, 0.9F, deck + 0.4F, 0.9F, light);           // 회전대
        float top = jib - 0.35F;
        bb.box(ps, buf, STEEL, -0.55F, deck + 0.4F, -0.55F, 0.55F, top, 0.55F, light);      // 원통 기둥과 띠
        for (float y = deck + 0.9F; y < top - 0.3F; y += 0.9F) bb.box(ps, buf, RIB, -0.62F, y, -0.62F, 0.62F, y + 0.15F, 0.62F, light);
        bb.box(ps, buf, GREY, -0.65F, top, -0.65F, 0.65F, jib + 0.5F, 0.65F, light);        // 팔 머리
        bb.box(ps, buf, LAMP, -0.2F, jib + 0.5F, 0.3F, 0.2F, jib + 0.8F, 0.6F, FULL);        // 작업등
        if ((e.tickCount / 15) % 2 == 0) bb.box(ps, buf, BEACON, -0.12F, jib + 0.5F, -0.4F, 0.12F, jib + 0.75F, -0.16F, FULL);
    }

    private void boom(PoseStack ps, MultiBufferSource buf, int light, float jib, float reach) {
        float y0 = jib - 0.3F, y1 = jib + 0.35F;
        box(ps, buf, HULL, -0.4F, y0, 0.65F, 0.4F, y1, 3.2F, light);                          // 바깥 팔
        box(ps, buf, STEEL, -0.3F, y0 + 0.08F, 3.2F, 0.3F, y1 - 0.08F, Math.max(3.3F, reach + 0.6F), light);   // 늘어나는 팔
        box(ps, buf, GREY, -0.35F, y0 - 0.05F, -3.0F, 0.35F, y1, -0.65F, light);               // 뒤 팔
        box(ps, buf, GREY, -0.6F, y0 - 0.9F, -3.2F, 0.6F, y1 + 0.2F, -2.0F, light);            // 균형추
        box(ps, buf, LOAD, -0.55F, y0 - 0.85F, -3.15F, 0.55F, y0 - 0.15F, -2.05F, light);
    }

    private void hoist(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float jib, float reach, float hook) {
        float trolleyY = jib - 0.3F * ConstructionMachine.S;                                      // 팔 아랫면(팔은 s배로 그림)
        box(ps, buf, STEEL, -0.45F, trolleyY - 0.45F, reach - 0.45F, 0.45F, trolleyY, reach + 0.45F, light);   // 도르래
        float head = hook + 1.0F;                                                                 // 집게 머리 아랫면
        float cableTop = trolleyY - 0.45F, cableBot = head + 0.35F;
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

    private void box(PoseStack ps, MultiBufferSource buf, BlockState st, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        bb.box(ps, buf, st, x0, y0, z0, x1, y1, z1, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ConstructionMachine e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
