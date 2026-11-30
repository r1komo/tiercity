package com.example.tiercity.client;

import com.example.tiercity.RifleItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1인칭 소총 자세.
 * 평소: 오른쪽 아래에서 화면 가운데 쪽으로 비스듬히 들고 있음(총구가 왼쪽 위).
 * 조준(우클릭 유지): 가늠자 홈(REAR)과 가늠쇠(FRONT)를 잇는 선이 눈에서 화면 가운데로 곧게 뻗음.
 * 모델의 firstperson 표시값(Blockbench Display)은 실행 중에 읽어 되돌리므로 1인칭 모습은 여기 값만 따른다.
 * 모델에서 가늠자·가늠쇠 위치를 옮기면 REAR/FRONT(모델 픽셀 좌표)만 고치면 된다.
 */
public final class RifleHand implements IClientItemExtensions {
    static final Vector3f REAR = new Vector3f(8.0F, 9.025F, 10.375F);   // 가늠자 홈 가운데
    static final Vector3f FRONT = new Vector3f(8.0F, 9.0F, -10.0F);     // 가늠쇠(양 귀 사이) 가운데
    static final float EYE_DIST = 0.32F;   // 눈에서 가늠자까지(블록)
    static final float SCALE = 0.55F;      // 조준 중 총 크기(모델 16픽셀 = 0.55블록)

    // 평소 자세: 손잡이(GRIP, 모델 픽셀)를 화면 오른쪽 아래(HIP_POS)에 두고 총구를 HIP_DIR 쪽으로
    static final Vector3f GRIP = new Vector3f(8.0F, 7.0F, 18.5F);
    static final Vector3f HIP_POS = new Vector3f(0.5F, -0.46F, -0.62F);
    static final Vector3f HIP_DIR = new Vector3f(-0.45F, 0.45F, -0.77F);
    static final Vector3f HIP_UP = new Vector3f(0.35F, 0.9F, 0.25F);    // 총 윗면(가늠자 쪽)이 향하는 대략의 방향
    static final float HIP_SCALE = 0.40F;

    /** 평소에는 팔을 내림(총은 등에 멘 것으로 그림, RifleBackLayer). 조준 중에는 기본(망원경 자세). */
    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
        if (RifleBackLayer.aiming(e)) return null;
        return HumanoidModel.ArmPose.EMPTY;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        if (arm != player.getMainArm() || !(stack.getItem() instanceof RifleItem)) return false;
        float t = RifleClient.aim(partialTick);
        t = t * t * (3.0F - 2.0F * t);

        boolean left = arm == HumanoidArm.LEFT;
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
        PoseStack tmp = new PoseStack();
        model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, tmp, left);
        Matrix4f dispInv = new Matrix4f(tmp.last().pose()).invert();

        Matrix4f m;
        if (t >= 1.0F) m = ads();
        else if (t <= 0.0F) m = hip(left, equipProcess);
        else m = blend(hip(left, equipProcess), ads(), t);
        float kick = RifleClient.kick(partialTick);
        if (kick > 0.0F) {
            ps.translate(0.0F, 0.0F, kick * 0.06F);
            ps.mulPose(new Quaternionf().rotationX(kick * 0.05F));
        }
        ps.mulPoseMatrix(m.mul(dispInv));
        return true;
    }

    /** 모델 좌표(픽셀/16 - 0.5)를 카메라 공간으로: 평소 자세. */
    private static Matrix4f hip(boolean left, float equip) {
        float k = left ? -1.0F : 1.0F;                                    // 왼손잡이는 좌우만 뒤집음
        Vector3f dir = new Vector3f(HIP_DIR.x * k, HIP_DIR.y, HIP_DIR.z), up = new Vector3f(HIP_UP.x * k, HIP_UP.y, HIP_UP.z);
        Vector3f z = dir.normalize().negate();
        Vector3f y = new Vector3f(up).sub(new Vector3f(z).mul(up.dot(z))).normalize();
        Vector3f x = new Vector3f(y).cross(z);
        Vector3f pos = new Vector3f(HIP_POS.x * k, HIP_POS.y, HIP_POS.z);
        Vector3f g = new Vector3f(GRIP).div(16.0F).sub(0.5F, 0.5F, 0.5F);
        return new Matrix4f().translate(pos.x, pos.y - equip * 0.6F, pos.z).mul(new Matrix4f().set(new Matrix3f(x, y, z)))
                .scale(HIP_SCALE).translate(-g.x, -g.y, -g.z);
    }

    /** 조준 자세: 가늠자를 눈앞 EYE_DIST에, 가늠쇠 방향을 정면(-z)으로. */
    private static Matrix4f ads() {
        Vector3f rear = new Vector3f(REAR).div(16.0F).sub(0.5F, 0.5F, 0.5F);
        Vector3f dir = new Vector3f(FRONT).sub(REAR).normalize();
        Quaternionf align = new Quaternionf().rotationTo(dir, new Vector3f(0.0F, 0.0F, -1.0F));
        return new Matrix4f().translate(0.0F, 0.0F, -EYE_DIST).rotate(align).scale(SCALE).translate(-rear.x, -rear.y, -rear.z);
    }

    /** 위치·회전·크기를 따로 보간(행렬을 그대로 섞으면 중간에 찌그러짐). */
    private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
        Vector3f ta = a.getTranslation(new Vector3f()), tb = b.getTranslation(new Vector3f());
        Vector3f sa = a.getScale(new Vector3f()), sb = b.getScale(new Vector3f());
        Quaternionf ra = a.getUnnormalizedRotation(new Quaternionf()).normalize(), rb = b.getUnnormalizedRotation(new Quaternionf()).normalize();
        return new Matrix4f().translationRotateScale(ta.lerp(tb, t), ra.slerp(rb, t).normalize(), sa.lerp(sb, t));
    }
}
