package com.example.tiercity.client;

import com.example.tiercity.HalftrackEntity;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * 반궤도 차량 모델(픽셀 단위, y는 아래로, 바닥이 y=24, 앞이 -z).
 * 상자 목록과 텍스처 배치 규칙은 tools/textures/make_halftrack.py와 같아야 한다(가로 128 선반 채우기).
 */
public class HalftrackModel extends EntityModel<HalftrackEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(TierCityMod.MODID, "halftrack"), "main");
    public static final int TEX_W = 128, TEX_H = 128;

    /** {x, y, z, 폭, 높이, 깊이}. */
    static final int[][] CUBES = {
            {-7, 10, -10, 14, 8, 24},    // 0 차체
            {7, 15, -6, 4, 9, 22},       // 1 왼쪽 궤도
            {-11, 15, -6, 4, 9, 22},     // 2 오른쪽 궤도
            {-1, 16, -22, 2, 8, 8},      // 3 앞바퀴
            {-2, 9, -17, 4, 8, 2},       // 4 앞 포크
            {-4, 6, -17, 8, 3, 8},       // 5 앞 흙받이·덮개
            {-6, 3, -12, 12, 1, 1},      // 6 핸들
            {-1, 4, -12, 2, 6, 2},       // 7 핸들 기둥
            {-4, 8, -8, 8, 2, 6},        // 8 운전석
            {-4, 4, -2, 8, 4, 1},        // 9 운전석 등받이
            {-6, 7, -1, 12, 3, 7},       // 10 엔진 덮개
            {-7, 8, 7, 14, 2, 6},        // 11 뒷좌석
            {-7, 3, 13, 14, 5, 1},       // 12 뒷좌석 등받이(뒤를 보고 앉음)
            {-1, 5, -19, 2, 2, 2},       // 13 전조등
            {8, 13, -8, 2, 2, 26},       // 14 왼쪽 흙받이
            {-10, 13, -8, 2, 2, 26},     // 15 오른쪽 흙받이
    };

    private final ModelPart root;

    public HalftrackModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        CubeListBuilder b = CubeListBuilder.create();
        int u = 0, v = 0, rowH = 0;
        for (int[] c : CUBES) {
            int rw = 2 * (c[3] + c[5]), rh = c[5] + c[4];
            if (u + rw > TEX_W) { u = 0; v += rowH; rowH = 0; }
            b.texOffs(u, v).addBox(c[0], c[1], c[2], c[3], c[4], c[5]);
            u += rw;
            rowH = Math.max(rowH, rh);
        }
        p.addOrReplaceChild("body", b, PartPose.ZERO);
        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }

    @Override
    public void setupAnim(HalftrackEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {}

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        root.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
