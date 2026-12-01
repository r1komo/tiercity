package com.example.tiercity.client;

import com.example.tiercity.ConstructionMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Optional;

/**
 * 건설 기계 모양(원작 9화의 긴 다리 건설 로봇, 크레인·팔 없음): 진짜 블록 모델(텍스처)을 칸마다 쌓아 만든 모형(도시와 같은 질감).
 * 좌표는 블록 단위, 앞이 +z(로컬). 몸통은 모형 단위로 그리고 ConstructionMachine.S배, 다리는 실제 칸 단위.
 * - 다리 넷: 몸통 옆 엉덩이에서 넓적다리가 위·바깥으로 올라가 몸통보다 높은 무릎에서 꺾이고, 긴 정강이(굵은 칼집 + 가는 대)가 앞뒤로 멀리 내려와
 *   발목에서 짧은 발끝이 땅을 짚는다(거미다리처럼). 걸음은 MachineClient.
 *   벽을 찍는 다리: 발끝이 목표 블록 위로 올라가고(정강이 대가 칼집 안으로 미끄러져 짧아짐), 들었다 내리찍기를 되풀이.
 * - 몸통: 높이 떠 있는 회색 원통형 몸통(띠, 옆 배관, 앞 작은 등, 뒤 줄무늬, 아래 기계 상자와 아래로 비추는 등),
 *   등 위 감지기 통(가까운 사람 쪽으로 돎, 빛나는 눈).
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
    private static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState EYE = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
    private static final int FULL = 0xF000F0;

    private final BlockBoxes bb;

    public MachineRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.bb = new BlockBoxes(ctx.getBlockRenderDispatcher());
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ConstructionMachine e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int h = e.wallHeight();
        float belly = ConstructionMachine.bellyY(h), deck = ConstructionMachine.deckY(h);
        float walk = e.walk(pt), lift = e.lift(pt), bob = MachineClient.bob(walk, lift);
        float s = ConstructionMachine.S;
        // 찍는 다리와 목표(몸통 기준 좌표, 블록 윗면 가운데)
        float poke = e.poke(pt);
        int sl = -1;
        Vector3f tgt = null;
        Optional<BlockPos> sp = e.strikePos();
        if (sp.isPresent() && poke > 0.001F) {
            Vec3 pos = e.getPosition(pt);
            BlockPos b = sp.get();
            double dx = b.getX() + 0.5 - pos.x, dz = b.getZ() + 0.5 - pos.z;
            double th = Math.toRadians(e.bodyYaw());
            float c = (float) Math.cos(th), sn = (float) Math.sin(th);
            float lx = (float) (dx * c - dz * sn), lz = (float) (dx * sn + dz * c);
            sl = (lx > 0 ? 2 : 0) + (lz > 0 ? 1 : 0);
            tgt = new Vector3f(lx, (float) (b.getY() + 1 - pos.y), lz);
        }
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.bodyYaw()));
        for (int i = 0; i < 4; i++) {
            Vector3f f = MachineClient.foot(i, walk, lift);
            float tele = 0.0F;
            if (i == sl) {
                f = MachineClient.strikeFoot(f, tgt, poke);
                tele = Math.min(1.0F, poke);
            }
            leg(ps, buf, light, i, belly, bob, f, tele);
        }
        ps.translate(0.0F, bob, 0.0F);
        ps.pushPose();
        ps.translate(0.0F, belly, 0.0F);
        ps.scale(s, s, s);
        body(ps, buf, light, 0.0F, 1.6F);
        ps.popPose();
        ps.translate(0.0F, deck, 0.0F);
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(e.look(pt)));
        sensor(ps, buf, light);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /**
     * 다리 하나: 엉덩이 → 무릎(몸통보다 높이, 위·바깥으로 꺾임) → 발목 → 발끝.
     * 넓적다리·정강이 길이는 서 있는 자세에서 정하고 두 마디 IK(무릎은 위·바깥 쪽).
     * tele(0~1): 찍는 다리는 정강이를 줄여(가는 대가 칼집 안으로) 엉덩이 쪽 각이 약 65도가 되게 한다(긴 다리로 가까운 높은 곳에 닿음).
     */
    private void leg(PoseStack ps, MultiBufferSource buf, int light, int i, float belly, float bob, Vector3f foot, float tele) {
        float sx = MachineClient.LEGS[i][0], sz = MachineClient.LEGS[i][1];
        Vector3f hip = new Vector3f(sx * MachineClient.HIP_X, belly + 1.2F, sz * MachineClient.HIP_Z);
        Vector3f kneeN = new Vector3f(hip).add(sx * MachineClient.KNEE_X, MachineClient.KNEE_Y, sz * MachineClient.KNEE_Z);
        Vector3f ankleN = new Vector3f(sx * MachineClient.FOOT_X, MachineClient.ANKLE_UP, sz * (MachineClient.FOOT_Z - MachineClient.ANKLE_IN));
        float l1 = kneeN.distance(hip), l2 = ankleN.distance(kneeN);
        hip.y += bob;
        Vector3f ankle = new Vector3f(foot).add(0, MachineClient.ANKLE_UP, -sz * MachineClient.ANKLE_IN);
        Vector3f v = new Vector3f(ankle).sub(hip);
        float dist = v.length(), l2e = l2;
        if (tele > 0.0F) {
            float want = (float) Math.sqrt(Math.max(0.01, l1 * l1 + dist * dist - 2 * l1 * dist * Math.cos(Math.toRadians(65))));
            l2e = Mth.lerp(tele, l2, Math.min(l2, want));
        }
        float d = Math.max(Math.abs(l1 - l2e) + 0.01F, Math.min(dist, (l1 + l2e) * 0.999F));
        Vector3f dir = new Vector3f(v).normalize();
        float a = (l1 * l1 - l2e * l2e + d * d) / (2 * d);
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
        Vector3f shin = new Vector3f(ankle).sub(knee);
        float shinLen = shin.length();
        Vector3f mid = new Vector3f(knee).add(new Vector3f(shin).mul(Math.min(0.3F * l2, 0.85F * shinLen) / Math.max(shinLen, 1.0e-3F)));
        bb.seg(ps, buf, STEEL, knee, mid, 0.55F, light);                                // 정강이 칼집(길이 고정)
        bb.cube(ps, buf, RIB, mid, 0.62F, light);
        bb.seg(ps, buf, STEEL, mid, ankle, 0.4F, light);                                // 가는 대(칼집 안으로 미끄러짐)
        bb.cube(ps, buf, RIB, new Vector3f(mid).lerp(ankle, 0.5F), 0.46F, light);
        bb.cube(ps, buf, DARK, ankle, 0.52F, light);                                    // 발목
        bb.seg(ps, buf, STEEL, ankle, foot, 0.32F, light);                              // 발끝(굽은 쇠)
        bb.cube(ps, buf, DARK, new Vector3f(foot).lerp(ankle, 0.12F), 0.42F, light);
        if (tele <= 0.0F) {
            bb.box(ps, buf, DARK, foot.x - 0.45F, foot.y, foot.z - 0.5F, foot.x + 0.45F, foot.y + 0.2F, foot.z + 0.5F, light);
        }
    }

    /** 몸통(원통형, 띠)·배관·앞 등·아래 등(모형 단위). */
    private void body(PoseStack ps, MultiBufferSource buf, int light, float b, float d) {
        bb.box(ps, buf, DARK, -0.7F, b - 0.5F, -2.0F, 0.7F, b, 2.0F, light);                 // 아래 기계 상자
        bb.box(ps, buf, GREY, -0.4F, b - 0.8F, -0.8F, 0.4F, b - 0.5F, 0.8F, light);
        bb.box(ps, buf, LAMP, -0.22F, b - 0.86F, -0.22F, 0.22F, b - 0.8F, 0.22F, FULL);       // 아래로 비추는 등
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
        bb.box(ps, buf, STEEL, -1.0F, d, -3.0F, 1.0F, d + 0.12F, -1.2F, light);              // 등 뒤 점검 판
    }

    /** 등 위 감지기 통(모형 단위, 가까운 사람 쪽으로 돎): 받침, 원통과 띠, 덮개, 앞의 빛나는 눈. */
    private void sensor(PoseStack ps, MultiBufferSource buf, int light) {
        bb.box(ps, buf, GREY, -0.75F, 0.0F, -0.75F, 0.75F, 0.25F, 0.75F, light);
        bb.box(ps, buf, HULL, -0.55F, 0.25F, -0.55F, 0.55F, 1.15F, 0.55F, light);
        bb.box(ps, buf, RIB, -0.6F, 0.55F, -0.6F, 0.6F, 0.68F, 0.6F, light);
        bb.box(ps, buf, DARK, -0.6F, 1.15F, -0.6F, 0.6F, 1.3F, 0.6F, light);
        bb.box(ps, buf, DARK, -0.32F, 0.72F, 0.55F, 0.32F, 1.08F, 0.62F, light);
        bb.box(ps, buf, EYE, -0.2F, 0.8F, 0.6F, 0.2F, 1.0F, 0.66F, FULL);
        bb.box(ps, buf, IRON, 0.35F, 1.3F, -0.1F, 0.41F, 1.9F, -0.04F, light);             // 안테나
    }

    @Override
    public ResourceLocation getTextureLocation(ConstructionMachine e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
