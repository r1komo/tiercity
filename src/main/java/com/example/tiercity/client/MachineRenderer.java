package com.example.tiercity.client;

import com.example.tiercity.ConstructionMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 건설 기계 모양: 진짜 블록 모델(텍스처)을 칸마다 쌓아 만든 모형(도시와 같은 질감). 상자는 1칸 안팎의 칸으로 나눠 그려 텍스처가 늘어나지 않는다.
 * 좌표는 블록 단위, 차체는 앞이 +z(로컬), 도는 부분(탑·팔·도르래·집게)은 팔 방향이 +z.
 * - 차체: 궤도 두 줄(현무암 마디, 끝 바퀴), 흙받이, 황토색 몸통과 노랑·검정 범퍼 줄무늬, 앞 왼쪽 유리 운전실, 뒤 배기관, 뒤 자재 칸(콘크리트 블록 4개).
 * - 탑: 회전대, 네 기둥과 가로대의 격자 기둥, 꼭대기 작업등(늘 켜짐)과 깜빡이는 빨간 경고등.
 * - 팔: 바깥 팔(고정) + 늘어나는 안쪽 팔, 뒤 균형추. 도르래에서 사슬이 집게까지 내려오고, 집게가 콘크리트 블록을 문다.
 */
public class MachineRenderer extends EntityRenderer<ConstructionMachine> {
    private static final BlockState OCHRE = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
    private static final BlockState TRACK = Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    private static final BlockState STEEL = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState DARK = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState GREY = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState IRON = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState YELLOW = Blocks.YELLOW_CONCRETE.defaultBlockState();
    private static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState GLASS = Blocks.GRAY_STAINED_GLASS.defaultBlockState();
    private static final BlockState LOAD = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState BEACON = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true);
    private static final int FULL = 0xF000F0;

    private final BlockRenderDispatcher blocks;

    public MachineRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderDispatcher();
        this.shadowRadius = 3.0F;
    }

    @Override
    public void render(ConstructionMachine e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int h = e.wallHeight();
        float jib = ConstructionMachine.jibY(h);
        // 차체
        ps.pushPose();
        ps.translate(0.0, 0.01, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(e.bodyYaw()));
        chassis(e, ps, buf, light, pt);
        ps.popPose();
        // 도는 부분
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.slew(pt)));
        tower(e, ps, buf, light, jib);
        float reach = e.reach(pt), hook = e.hook(pt);
        boom(ps, buf, light, jib, reach);
        hoist(e, ps, buf, light, jib, reach, hook);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private void chassis(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float pt) {
        for (float s : new float[]{-1, 1}) {
            float x0 = s < 0 ? -2.5F : 1.5F, x1 = x0 + 1.0F;
            box(ps, buf, TRACK, x0, 0.0F, -3.2F, x1, 1.3F, 3.2F, light);                       // 궤도
            box(ps, buf, DARK, x0 + 0.05F, 0.15F, -3.6F, x1 - 0.05F, 1.15F, -3.2F, light);   // 앞뒤 둥근 끝(바퀴)
            box(ps, buf, DARK, x0 + 0.05F, 0.15F, 3.2F, x1 - 0.05F, 1.15F, 3.6F, light);
            for (float z = -2.4F; z <= 2.5F; z += 1.6F) {                                        // 바깥 바퀴 축
                float xo = s < 0 ? x0 - 0.08F : x1;
                box(ps, buf, IRON, xo, 0.45F, z - 0.2F, xo + 0.08F, 0.85F, z + 0.2F, light);
            }
            box(ps, buf, OCHRE, x0 - 0.05F, 1.3F, -3.4F, x1 + 0.05F, 1.5F, 3.4F, light);       // 흙받이
        }
        box(ps, buf, OCHRE, -1.5F, 0.5F, -3.2F, 1.5F, 2.6F, 3.2F, light);                       // 몸통
        for (int i = 0; i < 8; i++) {                                                              // 범퍼 줄무늬
            float x = -1.6F + i * 0.4F;
            box(ps, buf, (i & 1) == 0 ? YELLOW : BLACK, x, 0.6F, 3.2F, x + 0.4F, 1.2F, 3.5F, light);
            box(ps, buf, (i & 1) == 0 ? BLACK : YELLOW, x, 0.6F, -3.5F, x + 0.4F, 1.2F, -3.2F, light);
        }
        box(ps, buf, STEEL, -2.5F, 2.6F, -3.5F, 2.5F, 2.8F, 3.5F, light);                      // 갑판
        // 운전실(앞 왼쪽): 기둥 + 지붕 + 유리
        float cx0 = 0.4F, cx1 = 2.4F, cz0 = 1.2F, cz1 = 3.4F, cy0 = 2.8F, cy1 = 4.8F;
        for (float[] c : new float[][]{{cx0, cz0}, {cx1 - 0.2F, cz0}, {cx0, cz1 - 0.2F}, {cx1 - 0.2F, cz1 - 0.2F}}) {
            box(ps, buf, OCHRE, c[0], cy0, c[1], c[0] + 0.2F, cy1, c[1] + 0.2F, light);
        }
        box(ps, buf, OCHRE, cx0 - 0.1F, cy1, cz0 - 0.1F, cx1 + 0.1F, cy1 + 0.25F, cz1 + 0.1F, light);
        box(ps, buf, OCHRE, cx0, cy0, cz0, cx1, cy0 + 0.6F, cz1, light);                         // 운전실 아래 벽
        box(ps, buf, GLASS, cx0 + 0.1F, cy0 + 0.6F, cz0 + 0.1F, cx1 - 0.1F, cy1, cz1 - 0.1F, light);
        box(ps, buf, LAMP, 1.0F, cy1 + 0.25F, cz1 - 0.3F, 1.4F, cy1 + 0.5F, cz1, FULL);          // 운전실 위 등
        // 배기관과 엔진 덮개(뒤 오른쪽)
        box(ps, buf, GREY, -2.4F, 2.8F, -3.4F, -1.3F, 3.8F, -1.6F, light);
        box(ps, buf, DARK, -2.1F, 3.8F, -3.0F, -1.7F, 5.6F, -2.6F, light);
        // 자재 칸(뒤 가운데): 콘크리트 블록 2x2, 테두리
        box(ps, buf, STEEL, -1.1F, 2.8F, -3.4F, 1.1F, 3.0F, -1.4F, light);
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -1.0F : 0.05F, z = (i & 2) == 0 ? -3.3F : -2.35F;
            box(ps, buf, LOAD, x, 3.0F, z, x + 0.9F, 3.7F, z + 0.9F, light);
        }
    }

    private void tower(ConstructionMachine e, PoseStack ps, MultiBufferSource buf, int light, float jib) {
        box(ps, buf, GREY, -1.1F, 2.8F, -1.1F, 1.1F, 3.4F, 1.1F, light);                       // 회전대
        box(ps, buf, OCHRE, -0.7F, 3.4F, -0.7F, 0.7F, 4.2F, 0.7F, light);
        float top = jib - 0.35F;
        for (float[] c : new float[][]{{-0.5F, -0.5F}, {0.35F, -0.5F}, {-0.5F, 0.35F}, {0.35F, 0.35F}}) {   // 네 기둥
            box(ps, buf, OCHRE, c[0], 4.2F, c[1], c[0] + 0.15F, top, c[1] + 0.15F, light);
        }
        for (float y = 5.0F; y < top - 0.3F; y += 1.0F) {                                         // 가로대(격자)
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
