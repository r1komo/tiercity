package com.example.tiercity.client;

import com.example.tiercity.CameraItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 카메라 들기.
 * 1인칭: 평소에는 오른쪽 아래에서 렌즈를 앞으로 향해 들고(뒷면 화면이 보임), 뷰파인더를 켜면 0.25초에 걸쳐 눈앞으로 올린 뒤 화면이 뷰파인더로 바뀐다.
 * 3인칭: 평소에는 팔을 내리고 카메라는 가슴에 멘 모습, 뷰파인더 중에는 두 손으로 얼굴에 댄 자세(그림은 CameraLayer).
 */
public final class CameraHand implements IClientItemExtensions {
    /** 두 팔을 얼굴 앞으로 모은 자세(머리 방향을 따라감). */
    static final HumanoidModel.ArmPose RAISED = HumanoidModel.ArmPose.create("TIERCITY_CAMERA", true, (model, entity, arm) -> {
        model.rightArm.xRot = model.head.xRot - 1.75F;
        model.rightArm.yRot = model.head.yRot - 0.55F;
        model.rightArm.zRot = 0.0F;
        model.leftArm.xRot = model.head.xRot - 1.75F;
        model.leftArm.yRot = model.head.yRot + 0.55F;
        model.leftArm.zRot = 0.0F;
    });

    /** 몸통 가운데(모델 픽셀 8, 7.5, 8 → 모델 좌표). */
    private static final Vector3f CENTER = new Vector3f(0.0F, 7.5F / 16.0F - 0.5F, 0.0F);

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !(e instanceof Player)) return null;
        return CameraLayer.raised(e) ? RAISED : HumanoidModel.ArmPose.EMPTY;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        if (arm != player.getMainArm() || !(stack.getItem() instanceof CameraItem)) return false;
        float t = CameraClient.raise(partialTick);
        t = t * t * (3.0F - 2.0F * t);
        boolean left = arm == HumanoidArm.LEFT;
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
        PoseStack tmp = new PoseStack();
        model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, tmp, left);
        Matrix4f dispInv = new Matrix4f(tmp.last().pose()).invert();
        Matrix4f m = t <= 0.0F ? hold(left, equipProcess) : t >= 1.0F ? up() : blend(hold(left, equipProcess), up(), t);
        ps.mulPoseMatrix(m.mul(dispInv));
        return true;
    }

    /** 평소: 오른쪽 아래, 렌즈는 앞(-z), 살짝 안쪽으로 돌림. */
    private static Matrix4f hold(boolean left, float equip) {
        float k = left ? -1.0F : 1.0F;
        return new Matrix4f().translate(0.36F * k, -0.36F - equip * 0.6F, -0.62F)
                .rotateY((float) Math.PI - 0.3F * k).rotateX(0.12F).scale(0.42F)
                .translate(-CENTER.x, -CENTER.y, -CENTER.z);
    }

    /** 뷰파인더: 눈앞 가까이(뒷면이 시야를 거의 채움). */
    private static Matrix4f up() {
        return new Matrix4f().translate(0.0F, -0.03F, -0.2F).rotateY((float) Math.PI).scale(0.5F)
                .translate(-CENTER.x, -CENTER.y, -CENTER.z);
    }

    private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
        Vector3f ta = a.getTranslation(new Vector3f()), tb = b.getTranslation(new Vector3f());
        Vector3f sa = a.getScale(new Vector3f()), sb = b.getScale(new Vector3f());
        Quaternionf ra = a.getNormalizedRotation(new Quaternionf()), rb = b.getNormalizedRotation(new Quaternionf());
        return new Matrix4f().translationRotateScale(ta.lerp(tb, t), ra.slerp(rb, t), sa.lerp(sb, t));
    }
}
