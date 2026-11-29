package com.example.tiercity.client;

import com.example.tiercity.HalftrackEntity;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
        pose.translate(0.0D, 1.52D, 0.0D);                  // 땅과 같은 높이의 면이 깜빡이지 않게 살짝 띄움
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        float k = 1.0F / HalftrackShape.K;
        pose.scale(-k, -k, k);
        model.setupAnim(e, 0.0F, 0.0F, e.tickCount + partialTicks, 0.0F, 0.0F);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEX)), light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
        renderCargo(e, yaw, pose, buffers, light);
        super.render(e, yaw, partialTicks, pose, buffers, light);
    }

    /** 짐칸 자리(+x 오른쪽, +z 뒤, 블록). 2줄 x 3칸, 물건마다 조금씩 비틀어 놓는다. */
    private static final float[][] SLOTS = {{-0.22F, 0.42F}, {0.0F, 0.44F}, {0.22F, 0.42F}, {-0.22F, 0.6F}, {0.0F, 0.62F}, {0.22F, 0.6F}};

    private void renderCargo(HalftrackEntity e, float yaw, PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack[] items = e.shownCargo();
        if (items.length == 0) return;
        ItemRenderer ir = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < items.length && i < SLOTS.length; i++) {
            ItemStack st = items[i];
            if (st.isEmpty()) continue;
            boolean block = ir.getModel(st, e.level(), null, 0).isGui3d();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            pose.translate(SLOTS[i][0], HalftrackEntity.DECK_Y, SLOTS[i][1]);
            pose.mulPose(Axis.YP.rotationDegrees((i * 47) % 40 - 20));
            if (block) {
                pose.translate(0.0F, 0.125F, 0.0F);               // 작은 상자처럼 바닥에 얹음
                pose.scale(0.5F, 0.5F, 0.5F);
            } else {
                pose.translate(0.0F, 0.02F + i * 0.004F, 0.0F);   // 납작하게 눕힘
                pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                pose.scale(0.45F, 0.45F, 0.45F);
            }
            ir.renderStatic(st, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId() + i);
            pose.popPose();
        }
    }

    /** 짐칸에서 자는 플레이어는 차 방향을 따라 눕힌다(머리가 앞쪽). 침대가 아니면 바닐라는 몸 방향으로 눕힘. */
    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
    public static final class SleepPose {
        @SubscribeEvent
        public static void onRender(RenderLivingEvent.Pre<?, ?> ev) {
            if (!(ev.getEntity() instanceof Player p) || !p.isSleeping() || p.getBedOrientation() != null) return;
            p.getSleepingPos().ifPresent(pos -> {
                HalftrackEntity h = HalftrackEntity.near(p.level(), pos);
                if (h == null) return;
                float pt = ev.getPartialTick();
                float now = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
                float want = 90.0F - h.getViewYRot(pt);
                ev.getPoseStack().mulPose(Axis.YP.rotationDegrees(want - now));
            });
        }
    }

    @Override
    public ResourceLocation getTextureLocation(HalftrackEntity e) {
        return TEX;
    }
}
