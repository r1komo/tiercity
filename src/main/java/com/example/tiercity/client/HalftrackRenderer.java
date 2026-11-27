package com.example.tiercity.client;

import com.example.tiercity.HalftrackEntity;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class HalftrackRenderer extends EntityRenderer<HalftrackEntity> {
    private static final ResourceLocation TEX = new ResourceLocation(TierCityMod.MODID, "textures/entity/halftrack.png");
    private final HalftrackModel model;

    public HalftrackRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new HalftrackModel(ctx.bakeLayer(HalftrackModel.LAYER));
        this.shadowRadius = 0.9F;
    }

    @Override
    public void render(HalftrackEntity e, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0D, 1.5D, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        pose.scale(-1.0F, -1.0F, 1.0F);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEX)), light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
        super.render(e, yaw, partialTicks, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(HalftrackEntity e) {
        return TEX;
    }
}
