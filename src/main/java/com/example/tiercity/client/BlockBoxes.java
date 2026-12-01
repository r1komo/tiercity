package com.example.tiercity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 진짜 블록 모델(텍스처)을 늘리고 줄여 쌓는 모형 그리기 도구(건설 기계, 자율 관리 기계). 좌표는 블록 단위. */
final class BlockBoxes {
    final BlockRenderDispatcher blocks;

    BlockBoxes(BlockRenderDispatcher blocks) {
        this.blocks = blocks;
    }

    /** a에서 b까지 굵기 w의 막대. */
    void seg(PoseStack ps, MultiBufferSource buf, BlockState st, Vector3f a, Vector3f b, float w, int light) {
        Vector3f v = new Vector3f(b).sub(a);
        float len = v.length();
        if (len < 1.0e-3F) return;
        ps.pushPose();
        ps.translate(a.x, a.y, a.z);
        ps.mulPose(new Quaternionf().rotationTo(0, 1, 0, v.x / len, v.y / len, v.z / len));
        box(ps, buf, st, -w / 2, 0, -w / 2, w / 2, len, w / 2, light);
        ps.popPose();
    }

    void cube(PoseStack ps, MultiBufferSource buf, BlockState st, Vector3f c, float w, int light) {
        box(ps, buf, st, c.x - w / 2, c.y - w / 2, c.z - w / 2, c.x + w / 2, c.y + w / 2, c.z + w / 2, light);
    }

    /** 상자를 1칸 안팎의 칸으로 나눠 블록 모델을 그린다(텍스처가 거의 늘어나지 않게). */
    void box(PoseStack ps, MultiBufferSource buf, BlockState st, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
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
}
