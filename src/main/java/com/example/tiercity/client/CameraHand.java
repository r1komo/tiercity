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
 * 3인칭: 평소에는 두 손으로 배 앞에 받쳐 든 모습, 뷰파인더 중에는 두 손으로 눈앞에 댄 자세(그림은 CameraLayer).
 */
public final class CameraHand implements IClientItemExtensions {
    /** 두 손으로 눈앞에 댄 자세(손이 얼굴 앞 카메라 양옆에 닿게, 머리 방향을 따라감). */
    static final HumanoidModel.ArmPose RAISED = HumanoidModel.ArmPose.create("TIERCITY_CAMERA", true, (model, entity, arm) -> {
        float pitch = Math.max(-0.9F, Math.min(0.9F, model.head.xRot));
        model.rightArm.xRot = pitch - 2.3F;
        model.rightArm.yRot = model.head.yRot - 0.36F;
        model.rightArm.zRot = 0.0F;
        model.leftArm.xRot = pitch - 2.3F;
        model.leftArm.yRot = model.head.yRot + 0.36F;
        model.leftArm.zRot = 0.0F;
    });

    /** 평소: 두 손으로 배 앞에 받쳐 든 자세(팔꿈치를 살짝 굽혀 앞으로). */
    static final HumanoidModel.ArmPose HOLD = HumanoidModel.ArmPose.create("TIERCITY_CAMERA_HOLD", true, (model, entity, arm) -> {
        model.rightArm.xRot = -0.95F;
        model.rightArm.yRot = -0.3F;
        model.rightArm.zRot = 0.0F;
        model.leftArm.xRot = -0.95F;
        model.leftArm.yRot = 0.3F;
        model.leftArm.zRot = 0.0F;
    });

    /** 몸통 가운데(모델 픽셀 8, 7.5, 8 → 모델 좌표). */
    private static final Vector3f CENTER = new Vector3f(0.0F, 7.5F / 16.0F - 0.5F, 0.0F);

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !(e instanceof Player)) return null;
        return CameraLayer.raised(e) ? RAISED : HOLD;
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

    /**
     * 뷰파인더: 화면 가운데 눈높이(뒷면이 화면 절반쯤). 너무 가까이 가져오면 원근 때문에 늘어나 보이므로 이 거리에서 멈추고,
     * 나머지는 CameraClient가 화면을 어둡게 했다가 뷰파인더로 바꿔 '눈에 댄' 느낌을 낸다.
     */
    private static Matrix4f up() {
        return new Matrix4f().translate(0.0F, -0.07F, -0.48F).rotateY((float) Math.PI).scale(0.42F)
                .translate(-CENTER.x, -CENTER.y, -CENTER.z);
    }

    private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
        Vector3f ta = a.getTranslation(new Vector3f()), tb = b.getTranslation(new Vector3f());
        Vector3f sa = a.getScale(new Vector3f()), sb = b.getScale(new Vector3f());
        // 크기(0.42배)가 들어간 행렬이므로 Unnormalized로 꺼내야 회전이 찌그러지지 않는다
        Quaternionf ra = a.getUnnormalizedRotation(new Quaternionf()).normalize(), rb = b.getUnnormalizedRotation(new Quaternionf()).normalize();
        return new Matrix4f().translationRotateScale(ta.lerp(tb, t), ra.slerp(rb, t).normalize(), sa.lerp(sb, t));
    }
}
