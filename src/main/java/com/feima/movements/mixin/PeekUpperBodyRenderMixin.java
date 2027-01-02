package com.feima.movements.mixin;

import com.feima.movements.client.PeekRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 上下半身分离探头姿势：
 * - 上半身仍按探头角度配置倾斜；
 * - 下半身不再依赖 peekAngleThirdPerson；
 * - 向左探头为基准：左腿使用 PoseTuner 图片数据，右腿保持固定外侧斜撑；
 * - 向右探头时左右镜像：右腿使用图片数据的镜像，左腿使用外侧斜撑的镜像；
 * - 收回/展开由 progress 平滑控制。
 */
@Mixin(ModelPart.class)
public abstract class PeekUpperBodyRenderMixin {

    // 向左探头（基准）时左腿数据，来自 PoseTuner 图片（单位：像素 / 度）
    // 调整提示：
    //   BASE_POS_X_PX 增大 → 更往外
    //   BASE_POS_Z_PX 更负 → 更往前
    //   BASE_ROT_X_DEG 绝对值减小 → 前后俯仰变小
    @Unique private static final float BASE_POS_X_PX = 0.5F;
    @Unique private static final float BASE_POS_Y_PX = 0.0F;
    @Unique private static final float BASE_POS_Z_PX = -1.3F;
    @Unique private static final float BASE_ROT_X_DEG = -2.5F;
    @Unique private static final float BASE_ROT_Z_DEG = -5.0F;

    // 另一条腿：固定外侧斜撑，不随角度配置变化
    @Unique private static final float OUTER_Z_DEG = 5.0F;
    @Unique private static final float OUTER_LIFT_PX = 0.20F;

    @Inject(
            method = "translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD")
    )
    private void fmm$beforeTranslateAndRotate(PoseStack poseStack, CallbackInfo ci) {
        PeekRenderState.State state = PeekRenderState.CURRENT.get();
        if (state == null) return;

        ModelPart self = (ModelPart) (Object) this;

        // ---- 上半身 root：绕腰部旋转，仍受角度配置影响 ----
        if (state.isUpper(self)) {
            poseStack.translate(0.0F, state.waistPivotY, 0.0F);
            poseStack.mulPose(Axis.ZP.rotation(state.angleRad));
            poseStack.translate(0.0F, -state.waistPivotY, 0.0F);
            return;
        }

        boolean isLeftLeg = self == state.leftLeg
                || (state.leftPants != null && self == state.leftPants);
        boolean isRightLeg = self == state.rightLeg
                || (state.rightPants != null && self == state.rightPants);

        if (!isLeftLeg && !isRightLeg) return;

        float px = self.x / 16.0F;
        float py = self.y / 16.0F;
        float pz = self.z / 16.0F;

        float progress = state.progress;
        if (progress <= 1.0E-4F) return;

        // 左探基准：左腿为主腿；右探镜像：右腿为主腿
        boolean mainLeg = state.mirror ? isRightLeg : isLeftLeg;

        // 左探 = +1，右探 = -1，用于左右镜像
        float dirSign = state.mirror ? -1.0F : 1.0F;

        if (mainLeg) {
            // ---- 基准腿：图片数据；右探时镜像 ----
            float ox = BASE_POS_X_PX * dirSign * progress / 16.0F;
            float oy = BASE_POS_Y_PX * progress / 16.0F;
            float oz = BASE_POS_Z_PX * progress / 16.0F;

            poseStack.translate(ox, oy, oz);
            poseStack.translate(px, py, pz);

            // 与原版 ModelPart 一致：Z -> Y -> X
            poseStack.mulPose(Axis.ZP.rotation(
                    BASE_ROT_Z_DEG * dirSign * progress * Mth.DEG_TO_RAD));
            poseStack.mulPose(Axis.XP.rotation(
                    BASE_ROT_X_DEG * progress * Mth.DEG_TO_RAD));

            poseStack.translate(-px, -py, -pz);
        } else {
            // ---- 另一条腿：固定外侧斜撑腿，不读取角度配置 ----
            poseStack.translate(px, py, pz);

            poseStack.mulPose(Axis.ZP.rotation(
                    OUTER_Z_DEG * dirSign * progress * Mth.DEG_TO_RAD));

            // 向上回缩一点，避免脚底视觉偏低
            poseStack.translate(0.0F, -OUTER_LIFT_PX * progress / 16.0F, 0.0F);

            poseStack.translate(-px, -py, -pz);
        }
    }
}