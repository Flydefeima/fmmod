package com.feima.movements.mixin;

import com.feima.movements.action.SlideAction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 滑铲：整体刚体变换（绕脚底旋转 + 模型空间位移）。
 *
 * <p>变换参数由调参确定，硬编码在类里。
 * 各部位的局部姿态由 {@link SlidePartPoseMixin} 处理。
 *
 * <p><b>变换顺序（与 Blockbench 一致）</b>：
 * <ol>
 *   <li>先在模型空间平移（方向固定，不随旋转改变）</li>
 *   <li>再绕脚底 pivot 旋转</li>
 * </ol>
 *
 * <p>对所有处于滑铲状态的玩家生效（含本地与远端），第一人称本地玩家
 * 跳过（看不到自己）。
 *
 * <p>沿用原版模型的矩阵作用域。所有图层画完后，由原版在绘制名牌前出栈。
 */
@Mixin(value = LivingEntityRenderer.class, priority = 1700)
public abstract class SlideFullBodyMixin {

    /** 站立时脚底在模型空间的 y（模型单位 24 → 1.5 格）。 */
    @Unique private static final float FOOT_PIVOT_Y = 1.5F;

    // ---- 硬编码姿态（单位：度 / 模型像素） ----
    @Unique private static final float ROT_X = -50.0F;
    @Unique private static final float ROT_Y = 0.0F;
    @Unique private static final float ROT_Z = 0.0F;
    @Unique private static final float POS_X = 0.0F;
    @Unique private static final float POS_Y = 0.45F;
    @Unique private static final float POS_Z = -0.8F;

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FF" +
                     "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                     "Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;" +
                             "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER
            )
    )
    private void fmm$applySlideRoot(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!fmm$shouldApplySlide(entity)) return;

        // 1) 模型空间平移（方向固定）
        if (POS_X != 0F || POS_Y != 0F || POS_Z != 0F) {
            poseStack.translate(POS_X, POS_Y, POS_Z);
        }

        // 2) 绕脚底 pivot 旋转
        poseStack.translate(0.0F, FOOT_PIVOT_Y, 0.0F);
        if (ROT_X != 0F) poseStack.mulPose(Axis.XP.rotationDegrees(ROT_X));
        if (ROT_Y != 0F) poseStack.mulPose(Axis.YP.rotationDegrees(ROT_Y));
        if (ROT_Z != 0F) poseStack.mulPose(Axis.ZP.rotationDegrees(ROT_Z));
        poseStack.translate(0.0F, -FOOT_PIVOT_Y, 0.0F);
    }

    @Unique
    private static boolean fmm$shouldApplySlide(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        if (!SlideAction.INSTANCE.isSliding(player)) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == player && mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        return true;
    }
}
