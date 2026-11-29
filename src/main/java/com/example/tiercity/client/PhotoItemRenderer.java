package com.example.tiercity.client;

import com.example.tiercity.PhotoItem;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderItemInFrameEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 사진 아이템: 흰 인화지 위에 사진(인벤토리 썸네일, 손). 뒷면은 흰 종이.
 * 액자에서는 바닐라 대신 직접 그린다: 틀 앞으로 살짝 띄워 액자 테두리와 겹쳐 깜빡이지 않게, 액자를 거의 채우는 크기.
 */
public class PhotoItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static PhotoItemRenderer instance;

    public static PhotoItemRenderer get() {
        if (instance == null) instance = new PhotoItemRenderer();
        return instance;
    }

    private PhotoItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    /** 사진 가로:세로에 맞춘 높이 비율. */
    private static float aspect(String id) {
        int[] s = PhotoTextures.size(id);
        return (float) s[1] / s[0];
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        String id = PhotoItem.id(stack);
        ResourceLocation tex = PhotoTextures.get(id);
        float a = aspect(id), ph = 0.88F * a, py = 0.5F - ph / 2, pad = 0.06F;
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        VertexConsumer paper = buffers.getBuffer(RenderType.entityCutoutNoCull(PhotoTextures.BLANK));
        quad(paper, m, n, 0.0F, py - pad, 1.0F, py + ph + pad, 0.5F, 1, light, overlay);        // 앞 인화지
        quad(paper, m, n, 0.0F, py - pad, 1.0F, py + ph + pad, 0.497F, -1, light, overlay);     // 뒷면
        if (tex != null)
            quad(buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), m, n, 0.06F, py, 0.94F, py + ph, 0.503F, 1, light, overlay);
    }

    private static void quad(VertexConsumer v, Matrix4f m, Matrix3f n, float x0, float y0, float x1, float y1, float z, int face,
                             int light, int overlay) {
        float u0 = face > 0 ? 0.0F : 1.0F, u1 = 1.0F - u0;
        v.vertex(m, x0, y0, z).color(255, 255, 255, 255).uv(u0, 1.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x1, y0, z).color(255, 255, 255, 255).uv(u1, 1.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x1, y1, z).color(255, 255, 255, 255).uv(u1, 0.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
        v.vertex(m, x0, y1, z).color(255, 255, 255, 255).uv(u0, 0.0F).overlayCoords(overlay).uv2(light).normal(n, 0, 0, face).endVertex();
    }

    /**
     * 액자: 이 시점의 좌표는 액자 가운데, 바라보는 사람 쪽이 -z, 위가 +y, 보는 사람의 오른쪽이 -x(지도와 같은 규칙).
     * 테두리 앞면(z=0)보다 0.02 앞에 그린다.
     */
    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
    public static final class InFrame {
        @SubscribeEvent
        public static void onFrame(RenderItemInFrameEvent e) {
            ItemStack s = e.getItemStack();
            if (!(s.getItem() instanceof PhotoItem)) return;
            e.setCanceled(true);
            String id = PhotoItem.id(s);
            ResourceLocation tex = PhotoTextures.get(id);
            PoseStack ps = e.getPoseStack();
            Matrix4f m = ps.last().pose();
            Matrix3f n = ps.last().normal();
            int light = e.getPackedLight();
            float w = 0.84F, h = w * aspect(id), pad = 0.035F;
            framed(e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(PhotoTextures.BLANK)), m, n,
                    w / 2 + pad, h / 2 + pad, -0.02F, light);
            if (tex != null) framed(e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(tex)), m, n, w / 2, h / 2, -0.025F, light);
        }

        private static void framed(VertexConsumer v, Matrix4f m, Matrix3f n, float hw, float hh, float z, int light) {
            int o = OverlayTexture.NO_OVERLAY;
            v.vertex(m, hw, hh, z).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(o).uv2(light).normal(n, 0, 0, -1).endVertex();
            v.vertex(m, -hw, hh, z).color(255, 255, 255, 255).uv(1.0F, 0.0F).overlayCoords(o).uv2(light).normal(n, 0, 0, -1).endVertex();
            v.vertex(m, -hw, -hh, z).color(255, 255, 255, 255).uv(1.0F, 1.0F).overlayCoords(o).uv2(light).normal(n, 0, 0, -1).endVertex();
            v.vertex(m, hw, -hh, z).color(255, 255, 255, 255).uv(0.0F, 1.0F).overlayCoords(o).uv2(light).normal(n, 0, 0, -1).endVertex();
        }
    }
}
