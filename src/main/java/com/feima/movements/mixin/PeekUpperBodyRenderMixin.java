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
 * - 注入 ModelPart.translateAndRotate，使模型本体、手持物品层、盔甲层、
 *   披风层等所有锚定在 ModelPart 上的渲染都跟随变换；
 * - 上半身 root 绕腰部旋转；
 * - 双腿绕自身枢轴做撑地旋转（主腿微前倾，外侧腿斜撑约 1/3 角度）；
 * - 外侧斜撑腿额外向上回缩一点点，避免脚底视觉偏低/入地。
 */
@Mixin(ModelPart.class)
public abstract class PeekUpperBodyRenderMixin {

    @Unique
    private static final float BASE_ANGLE_DEG = 15.0F;

    /**
     * 外侧斜撑腿向上回缩量（模型像素，15° 基准）。
     * 可微调：0.15 ~ 0.25 之间。
     */
    @Unique
    private static final float OUTER_LEG_LIFT_PX = 0.20F;

    @Inject(
            method = "translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD")
    )
    private void fmm$beforeTranslateAndRotate(PoseStack poseStack, CallbackInfo ci) {
        PeekRenderState.State state = PeekRenderState.CURRENT.get();
        if (state == null) return;

        ModelPart self = (ModelPart) (Object) this;

        // ---- 上半身 root：绕腰部旋转 ----
        if (state.upperRoots.contains(self)) {
            poseStack.translate(0.0F, state.waistPivotY, 0.0F);
            poseStack.mulPose(Axis.ZP.rotation(state.angleRad));
            poseStack.translate(0.0F, -state.waistPivotY, 0.0F);
            return;
        }

        // ---- 腿部（内层 + 外层）：绕腿自身枢轴旋转 ----
        boolean isLeftLeg = self == state.leftLeg
                || (state.leftPants != null && self == state.leftPants);
        boolean isRightLeg = self == state.rightLeg
                || (state.rightPants != null && self == state.rightPants);

        if (isLeftLeg || isRightLeg) {
            float px = self.x / 16.0F;
            float py = self.y / 16.0F;
            float pz = self.z / 16.0F;

            float absDeg = (float) Math.toDegrees(Math.abs(state.angleRad));
            float scale = absDeg <= 1.0E-4F ? 0.0F : absDeg / BASE_ANGLE_DEG;

            boolean mainLeg = state.mirror ? isRightLeg : isLeftLeg;

            poseStack.translate(px, py, pz);

            if (mainLeg) {
                // 主支撑腿轻微前倾
                poseStack.mulPose(Axis.XP.rotation(-5.0F * scale * Mth.DEG_TO_RAD));
            } else {
                // 外侧腿向探头方向斜撑约 1/3 角度
                poseStack.mulPose(Axis.ZP.rotation(state.angleRad / 3.0F));

                // 沿腿自身 Y 轴向上回缩一点点（Y 向下为正，负值 = 向上）
                poseStack.translate(0.0F, -OUTER_LEG_LIFT_PX * scale / 16.0F, 0.0F);
            }

            poseStack.translate(-px, -py, -pz);
        }
    }
}