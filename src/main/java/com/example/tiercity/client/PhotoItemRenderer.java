package com.example.tiercity.client;

import com.example.tiercity.PhotoItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** 사진 아이템: 흰 인화지 위에 사진을 그린다(인벤토리 썸네일, 손, 액자 모두). 뒷면은 흰 종이. */
public class PhotoItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static PhotoItemRenderer instance;

    public static PhotoItemRenderer get() {
        if (instance == null) instance = new PhotoItemRenderer();
        return instance;
    }

    private PhotoItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        ResourceLocation tex = PhotoTextures.get(PhotoItem.id(stack));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        VertexConsumer paper = buffers.getBuffer(RenderType.entityCutoutNoCull(PhotoTextures.BLANK));
        quad(paper, m, n, 0.0F, 0.125F, 1.0F, 0.875F, 0.5F, 1, light, overlay);         // 앞 인화지
        quad(paper, m, n, 0.0F, 0.125F, 1.0F, 0.875F, 0.497F, -1, light, overlay);      // 뒷면
        if (tex != null)
            quad(buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), m, n, 0.06F, 0.17F, 0.94F, 0.83F, 0.503F, 1, light, overlay);
    }

    private static void quad(VertexConsumer v, Matrix4f m, Matrix3f n, float x0, float y0, float x1, float y1, float z, int face,
                             int light, int overlay) {
        float u0 = face > 0 ? 0.0F : 1.0F, u1 = 1.0F - u0;
        v.vertex(m, x0, y0, z).color(255, 255, 255, 255).uv(u0, 1.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x1, y0, z).color(255, 255, 255, 255).uv(u1, 1.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x1, y1, z).color(255, 255, 255, 255).uv(u1, 0.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x0, y1, z).color(255, 255, 255, 255).uv(u0, 0.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
    }
}
