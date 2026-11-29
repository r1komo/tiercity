package com.example.tiercity.client;

import com.example.tiercity.RifleItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1인칭 소총 자세. 조준(우클릭 유지) 중에는 가늠자 홈(REAR)과 가늠쇠(FRONT)를 잇는 선이 눈에서 화면 가운데로 곧게 뻗도록 총을 놓는다.
 * 모델의 firstperson 표시값(Blockbench Display)을 실행 중에 읽어 되돌리므로, 표시값을 바꿔도 조준선은 유지된다.
 * 모델에서 가늠자·가늠쇠 위치를 옮기면 REAR/FRONT(모델 픽셀 좌표)만 고치면 된다.
 */
public final class RifleHand implements IClientItemExtensions {
    static final Vector3f REAR = new Vector3f(8.0F, 9.025F, 10.375F);   // 가늠자 홈 가운데
    static final Vector3f FRONT = new Vector3f(8.0F, 9.0F, -10.0F);     // 가늠쇠(양 귀 사이) 가운데
    static final float EYE_DIST = 0.32F;   // 눈에서 가늠자까지(블록)
    static final float SCALE = 0.55F;      // 조준 중 총 크기(모델 16픽셀 = 0.55블록)

    @Override
    public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        if (arm != player.getMainArm() || !(stack.getItem() instanceof RifleItem)) return false;
        float t = RifleClient.aim(partialTick);
        boolean using = player.isUsingItem() && player.getUseItem().getItem() instanceof RifleItem;
        if (t <= 0.0F && !using) return false;                   // 평소 자세는 바닐라 그대로
        t = t * t * (3.0F - 2.0F * t);

        boolean left = arm == HumanoidArm.LEFT;
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
        PoseStack tmp = new PoseStack();
        model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, tmp, left);
        Matrix4f disp = new Matrix4f(tmp.last().pose());
        Matrix4f dispInv = new Matrix4f(disp).invert();

        // 평소 자세(바닐라 applyItemArmTransform) 뒤 표시값
        float k = left ? -1.0F : 1.0F;
        Matrix4f hip = new Matrix4f().translate(k * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F).mul(disp);
        // 조준 자세: 모델 좌표(픽셀/16 - 0.5)의 가늠자를 눈앞 EYE_DIST에, 가늠쇠 방향을 정면(-z)으로
        Vector3f rear = new Vector3f(REAR).div(16.0F).sub(0.5F, 0.5F, 0.5F);
        Vector3f dir = new Vector3f(FRONT).sub(REAR).normalize();
        Quaternionf align = new Quaternionf().rotationTo(dir, new Vector3f(0.0F, 0.0F, -1.0F));
        Matrix4f ads = new Matrix4f().translate(0.0F, 0.0F, -EYE_DIST).rotate(align).scale(SCALE).translate(-rear.x, -rear.y, -rear.z);

        Matrix4f m = t >= 1.0F ? ads : blend(hip, ads, t);
        float kick = RifleClient.kick(partialTick);
        if (kick > 0.0F) {
            ps.translate(0.0F, 0.0F, kick * 0.06F);
            ps.mulPose(new Quaternionf().rotationX(kick * 0.05F));
        }
        ps.mulPoseMatrix(m.mul(dispInv));
        return true;
    }

    /** 위치·회전·크기를 따로 보간(행렬을 그대로 섞으면 중간에 찌그러짐). */
    private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
        Vector3f ta = a.getTranslation(new Vector3f()), tb = b.getTranslation(new Vector3f());
        Vector3f sa = a.getScale(new Vector3f()), sb = b.getScale(new Vector3f());
        Quaternionf ra = a.getNormalizedRotation(new Quaternionf()), rb = b.getNormalizedRotation(new Quaternionf());
        return new Matrix4f().translationRotateScale(ta.lerp(tb, t), ra.slerp(rb, t), sa.lerp(sb, t));
    }
}
