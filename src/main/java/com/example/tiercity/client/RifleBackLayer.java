package com.example.tiercity.client;

import com.example.tiercity.RifleItem;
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
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 3인칭: 소총을 들고 있어도 조준하지 않을 때는 손이 아니라 등에 멘 모습으로 그린다(팔은 내림, RifleHand.getArmPose).
 * 손에 든 모습을 숨기려고 소총 모델을 감싸서, 지금 그리는 플레이어가 조준 중이 아니면 3인칭 손 위치에서 빈 모델을 돌려준다.
 */
public class RifleBackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** 지금 그리고 있는 생물이 소총을 손에 든 모습을 숨겨야 하는지(RenderLivingEvent Pre~Post 사이). */
    private static boolean hideHeld;

    public RifleBackLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    static boolean aiming(LivingEntity e) {
        return e.isUsingItem() && e.getUseItem().getItem() instanceof RifleItem;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
        ItemStack s = p.getMainHandItem();
        if (!(s.getItem() instanceof RifleItem) || aiming(p) || p.isInvisible()) return;
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        ps.translate(0.0F, 0.36F, 0.19F);                       // 등 가운데, 몸 뒤쪽
        ps.mulPose(Axis.ZP.rotationDegrees(45.0F));             // 오른쪽 어깨 위로 총구가 오게 비스듬히
        ps.mulPose(Axis.YP.rotationDegrees(90.0F));             // 총 길이 방향을 등판과 나란히
        ps.mulPose(Axis.ZP.rotationDegrees(180.0F));
        ps.scale(0.45F, 0.45F, 0.45F);
        Minecraft.getInstance().getItemRenderer().renderStatic(p, s, ItemDisplayContext.NONE, false, ps, buffers, p.level(),
                light, OverlayTexture.NO_OVERLAY, p.getId());
        ps.popPose();
    }

    /** 3인칭 손 위치에서 숨길 때 쓰는 빈 모델. */
    static final class Hidden extends BakedModelWrapper<BakedModel> {
        Hidden(BakedModel m) { super(m); }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState st, @Nullable Direction side, RandomSource rand) { return List.of(); }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState st, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) { return List.of(); }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    }

    static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final Hidden hidden;

        Wrapped(BakedModel m) { super(m); hidden = new Hidden(m); }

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
            ModelResourceLocation key = new ModelResourceLocation(TierCityMod.MODID, "rifle", "inventory");
            BakedModel m = e.getModels().get(key);
            if (m != null) e.getModels().put(key, new Wrapped(m));
        }

        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void onLayers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                LivingEntityRenderer r = e.getSkin(skin);
                if (r != null) r.addLayer(new RifleBackLayer(r));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void onPre(RenderLivingEvent.Pre<?, ?> e) {
            hideHeld = e.getEntity() instanceof Player p && !aiming(p);
        }

        @SubscribeEvent
        public static void onPost(RenderLivingEvent.Post<?, ?> e) { hideHeld = false; }
    }
}
