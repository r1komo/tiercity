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
    public static final int TEX_W = 128, TEX_H = 160;

    /** {x, y, z, 폭, 높이, 깊이, 부품(0 차체, 1~4 연료통: 남은 연료만큼 보임)}. */
    static final int[][] CUBES = {
            {-7, 10, -10, 14, 8, 24, 0},    // 0 차체
            {7, 15, -6, 4, 9, 22, 0},       // 1 왼쪽 궤도
            {-11, 15, -6, 4, 9, 22, 0},     // 2 오른쪽 궤도
            {-1, 16, -22, 2, 8, 8, 0},      // 3 앞바퀴
            {-2, 9, -17, 4, 8, 2, 0},       // 4 앞 포크
            {-4, 6, -17, 8, 3, 8, 0},       // 5 앞 흙받이·덮개
            {-6, 3, -12, 12, 1, 1, 0},      // 6 핸들
            {-1, 4, -12, 2, 6, 2, 0},       // 7 핸들 기둥
            {-4, 8, -8, 8, 2, 6, 0},        // 8 운전석
            {-4, 4, -2, 8, 4, 1, 0},        // 9 운전석 등받이
            {-6, 7, -1, 12, 3, 7, 0},       // 10 엔진 덮개
            {-7, 9, 6, 14, 1, 9, 0},        // 11 짐칸 바닥
            {6, 6, 6, 1, 3, 9, 0},          // 12 왼쪽 난간
            {-7, 6, 6, 1, 3, 9, 0},         // 13 오른쪽 난간
            {-6, 6, 14, 12, 3, 1, 0},       // 14 뒤 난간
            {-6, 3, 13, 12, 3, 3, 0},       // 15 말아 둔 담요(뒤 난간 위)
            {-1, 5, -19, 2, 2, 2, 0},       // 16 전조등
            {8, 13, -8, 2, 2, 26, 0},       // 17 왼쪽 흙받이
            {-10, 13, -8, 2, 2, 26, 0},     // 18 오른쪽 흙받이
            {-1, 15, 14, 2, 2, 4, 0},       // 19 견인 고리
            {8, 7, 8, 2, 6, 4, 1},          // 20 연료통(왼쪽 앞)
            {-10, 7, 8, 2, 6, 4, 2},        // 21 연료통(오른쪽 앞)
            {8, 7, 13, 2, 6, 4, 3},         // 22 연료통(왼쪽 뒤)
            {-10, 7, 13, 2, 6, 4, 4},       // 23 연료통(오른쪽 뒤)
    };
    static final int PARTS = 5;

    private final ModelPart root;
    private final ModelPart[] cans = new ModelPart[PARTS - 1];

    public HalftrackModel(ModelPart root) {
        this.root = root;
        for (int i = 1; i < PARTS; i++) cans[i - 1] = root.getChild("can" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        CubeListBuilder[] b = new CubeListBuilder[PARTS];
        for (int i = 0; i < PARTS; i++) b[i] = CubeListBuilder.create();
        int u = 0, v = 0, rowH = 0;
        for (int[] c : CUBES) {
            int rw = 2 * (c[3] + c[5]), rh = c[5] + c[4];
            if (u + rw > TEX_W) { u = 0; v += rowH; rowH = 0; }
            b[c[6]].texOffs(u, v).addBox(c[0], c[1], c[2], c[3], c[4], c[5]);
            u += rw;
            rowH = Math.max(rowH, rh);
        }
        p.addOrReplaceChild("body", b[0], PartPose.ZERO);
        for (int i = 1; i < PARTS; i++) p.addOrReplaceChild("can" + i, b[i], PartPose.ZERO);
        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }

    /** 흙받이 위 연료통: 남은 연료(연료통 단위, 올림)만큼 보인다. */
    @Override
    public void setupAnim(HalftrackEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        int n = (entity.getFuel() + HalftrackEntity.FUEL_PER_CAN - 1) / HalftrackEntity.FUEL_PER_CAN;
        for (int i = 0; i < cans.length; i++) cans[i].visible = i < n;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        root.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
