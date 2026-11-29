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
 * 케텐크라트 모델. 상자 목록과 텍스처는 tools/textures/make_halftrack.py가 함께 만든다(HalftrackShape, 자동 생성).
 * 모델은 HalftrackShape.K배 크기라서 렌더러가 1/K로 줄여 그린다. 부품 1~4(연료 드럼)는 남은 연료통 수만큼 보인다.
 */
public class HalftrackModel extends EntityModel<HalftrackEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(TierCityMod.MODID, "halftrack"), "main");
    static final int PARTS = 5;

    private final ModelPart root;
    private final ModelPart[] fuel = new ModelPart[PARTS - 1];

    public HalftrackModel(ModelPart root) {
        this.root = root;
        for (int i = 1; i < PARTS; i++) fuel[i - 1] = root.getChild("fuel" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        PartDefinition[] parts = new PartDefinition[PARTS];
        CubeListBuilder[] flat = new CubeListBuilder[PARTS];
        for (int i = 0; i < PARTS; i++) flat[i] = CubeListBuilder.create();
        int n = 0;
        // 회전 없는 상자는 부품마다 한 묶음, 회전 상자는 부품의 자식으로 따로
        float[][] rotated = java.util.Arrays.stream(HalftrackShape.BOXES).filter(HalftrackModel::isRotated).toArray(float[][]::new);
        for (float[] b : HalftrackShape.BOXES) {
            if (isRotated(b)) continue;
            flat[(int) b[0]].texOffs((int) b[1], (int) b[2]).addBox(b[3], b[4], b[5], b[6], b[7], b[8]);
        }
        for (int i = 0; i < PARTS; i++) parts[i] = p.addOrReplaceChild(i == 0 ? "body" : "fuel" + i, flat[i], PartPose.ZERO);
        for (float[] b : rotated) {
            parts[(int) b[0]].addOrReplaceChild("r" + (n++),
                    CubeListBuilder.create().texOffs((int) b[1], (int) b[2]).addBox(b[3], b[4], b[5], b[6], b[7], b[8]),
                    PartPose.offsetAndRotation(b[9], b[10], b[11], b[12], b[13], b[14]));
        }
        return LayerDefinition.create(mesh, HalftrackShape.TEX_W, HalftrackShape.TEX_H);
    }

    private static boolean isRotated(float[] b) {
        return b[9] != 0 || b[10] != 0 || b[11] != 0 || b[12] != 0 || b[13] != 0 || b[14] != 0;
    }

    /** 연료 드럼: 남은 연료(연료통 단위, 올림)만큼 보인다. 뒤 드럼 2개 → 양옆 수납함 드럼 순. */
    @Override
    public void setupAnim(HalftrackEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        int n = (entity.getFuel() + HalftrackEntity.FUEL_PER_CAN - 1) / HalftrackEntity.FUEL_PER_CAN;
        for (int i = 0; i < fuel.length; i++) fuel[i].visible = i < n;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        root.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
