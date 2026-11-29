package com.example.tiercity.client;

import com.example.tiercity.CameraItem;
import com.example.tiercity.TierCityMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * 3인칭 카메라: 손에 든 모습 대신 평소에는 배 앞에 두 손으로 받쳐 든 모습, 뷰파인더 중에는 눈앞에 댄 모습으로 그린다(팔 자세는 CameraHand).
 * 다른 플레이어의 뷰파인더 상태는 서버를 거쳐 받는다(TierCityNetwork.CameraPose).
 */
public class CameraLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final Set<Integer> RAISED = new HashSet<>();
    private static boolean hideHeld;

    public CameraLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    public static void setRaised(int entity, boolean on) {
        if (on) RAISED.add(entity);
        else RAISED.remove(entity);
    }

    static boolean raised(LivingEntity e) {
        if (e == Minecraft.getInstance().player) return CameraClient.viewfinderWanted();
        return RAISED.contains(e.getId());
    }

    static boolean holds(LivingEntity e) {
        return e.getMainHandItem().getItem() instanceof CameraItem;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
        if (!holds(p) || p.isInvisible()) return;
        ItemStack s = p.getMainHandItem();
        ps.pushPose();
        if (raised(p)) {
            getParentModel().head.translateAndRotate(ps);
            ps.translate(0.0F, -0.27F, -0.39F);                 // 눈앞(손 끝이 양옆에 닿는 자리)
            ps.scale(0.44F, 0.44F, 0.44F);
        } else {
            getParentModel().body.translateAndRotate(ps);
            ps.translate(0.0F, 0.45F, -0.47F);                  // 배 앞, 두 손 사이(HOLD 자세의 손 끝)
            ps.mulPose(Axis.XP.rotationDegrees(-12.0F));        // 뒷면이 살짝 위를 보게
            ps.scale(0.44F, 0.44F, 0.44F);
        }
        ps.mulPose(Axis.XP.rotationDegrees(180.0F));            // 모델 공간(y 아래) → 카메라 위가 위, 렌즈가 앞
        Minecraft.getInstance().getItemRenderer().renderStatic(p, s, ItemDisplayContext.NONE, false, ps, buffers, p.level(),
                light, OverlayTexture.NO_OVERLAY, p.getId());
        ps.popPose();
    }

    /** 3인칭 손 위치에서는 숨김(대신 위에서 그림). */
    static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final RifleBackLayer.Hidden hidden;

        Wrapped(BakedModel m) { super(m); hidden = new RifleBackLayer.Hidden(m); }

        @Override
        public BakedModel applyTransform(ItemDisplayContext ctx, PoseStack ps, boolean leftHand) {
            BakedModel r = super.applyTransform(ctx, ps, leftHand);
            boolean third = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            return third && hideHeld ? hidden : r;
        }
    }

    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void onBake(ModelEvent.ModifyBakingResult e) {
            ModelResourceLocation key = new ModelResourceLocation(TierCityMod.MODID, "camera", "inventory");
            BakedModel m = e.getModels().get(key);
            if (m != null) e.getModels().put(key, new Wrapped(m));
        }

        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void onLayers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                LivingEntityRenderer r = e.getSkin(skin);
                if (r != null) r.addLayer(new CameraLayer(r));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void onPre(RenderLivingEvent.Pre<?, ?> e) {
            hideHeld = e.getEntity() instanceof Player p && holds(p);
        }

        @SubscribeEvent
        public static void onPost(RenderLivingEvent.Post<?, ?> e) { hideHeld = false; }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) { RAISED.clear(); }
    }
}
