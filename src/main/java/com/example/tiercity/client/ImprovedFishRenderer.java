package com.example.tiercity.client;

import com.example.tiercity.ImprovedFish;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 개량어: 통통한 몸통, 큰 눈, 갈라진 꼬리지느러미(헤엄칠 때 흔듦), 등·배·가슴지느러미. 텍스처는 tools/textures/make_fish.py. */
public class ImprovedFishRenderer extends MobRenderer<ImprovedFish, ImprovedFishRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(TierCityMod.MODID, "improved_fish"), "main");
    private static final ResourceLocation TEX = new ResourceLocation(TierCityMod.MODID, "textures/entity/improved_fish.png");

    public ImprovedFishRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.25F);
    }

    @Override
    public ResourceLocation getTextureLocation(ImprovedFish e) { return TEX; }

    @Override
    protected void setupRotations(ImprovedFish e, PoseStack ps, float bob, float yaw, float pt) {
        super.setupRotations(e, ps, bob, yaw, pt);
        ps.mulPose(Axis.YP.rotationDegrees(4.3F * Mth.sin(0.6F * bob)));
        if (!e.isInWater()) {
            ps.translate(0.1F, 0.1F, -0.1F);
            ps.mulPose(Axis.ZP.rotationDegrees(90.0F));
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -2.5F, -3.5F, 3, 5, 7),
                PartPose.offset(0.0F, 21.5F, 0.0F));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 12).addBox(-1.5F, -2.0F, -3.0F, 3, 4, 3),
                PartPose.offset(0.0F, 0.0F, -3.5F));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(20, 0).addBox(0.0F, -2.5F, 0.0F, 0, 5, 5),
                PartPose.offset(0.0F, 0.0F, 3.5F));
        body.addOrReplaceChild("dorsal", CubeListBuilder.create().texOffs(20, 10).addBox(0.0F, -2.0F, 0.0F, 0, 2, 4),
                PartPose.offset(0.0F, -2.5F, -1.5F));
        body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(12, 16).addBox(0.0F, 0.0F, 0.0F, 0, 1, 2),
                PartPose.offset(0.0F, 2.5F, 0.5F));
        body.addOrReplaceChild("right_fin", CubeListBuilder.create().texOffs(12, 12).addBox(-2.0F, 0.0F, 0.0F, 2, 0, 2),
                PartPose.offsetAndRotation(-1.5F, 1.0F, -2.5F, 0.0F, 0.0F, -0.6F));
        body.addOrReplaceChild("left_fin", CubeListBuilder.create().texOffs(12, 14).addBox(0.0F, 0.0F, 0.0F, 2, 0, 2),
                PartPose.offsetAndRotation(1.5F, 1.0F, -2.5F, 0.0F, 0.0F, 0.6F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    public static class Model extends EntityModel<ImprovedFish> {
        private final ModelPart body, tail, rightFin, leftFin;

        public Model(ModelPart root) {
            body = root.getChild("body");
            tail = body.getChild("tail");
            rightFin = body.getChild("right_fin");
            leftFin = body.getChild("left_fin");
        }

        @Override
        public void setupAnim(ImprovedFish e, float limb, float limbAmt, float age, float yaw, float pitch) {
            float f = e.isInWater() ? 1.0F : 1.6F;
            tail.yRot = -f * 0.5F * Mth.sin(0.6F * age);
            rightFin.zRot = -0.6F - 0.25F * Mth.sin(0.4F * age);
            leftFin.zRot = 0.6F + 0.25F * Mth.sin(0.4F * age);
        }

        @Override
        public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
            body.render(ps, vc, light, overlay, r, g, b, a);
        }
    }
}
