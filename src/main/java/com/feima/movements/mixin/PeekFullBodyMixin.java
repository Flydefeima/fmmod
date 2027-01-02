package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.client.PeekRenderState;
import com.feima.movements.config.MoveConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, priority = 1800)
public abstract class PeekFullBodyMixin {

    @Unique private static final float FOOT_PIVOT_Y = 1.5F;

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
    private void fmm$applyPeekTransform(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) return;
        double offset = PeekAction.INSTANCE.smoothOffset(player, partialTicks);
        if (Math.abs(offset) <= 1.0E-4) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == player && mc.options.getCameraType().isFirstPerson()) return;
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0) return;

        double ratio = offset / max;

        // 上半身仍使用角度配置
        float angle = (float) (ratio * MoveConfig.INSTANCE.peekAngleThirdPerson.get());
        float rad = -angle * Mth.DEG_TO_RAD;
        float lateral = (float) -offset;

        // 下半身只使用展开进度和方向，不读取角度配置
        float progress = (float) Math.min(1.0D, Math.abs(ratio));
        boolean mirror = ratio > 0; // 向右探头

        // 此处已在原版模型矩阵内；由原版在名牌和 Post 事件之前恢复。
        poseStack.translate(lateral, 0.0F, 0.0F);

        if (MoveConfig.INSTANCE.peekSplitBody.get()) {
            LivingEntityRenderer<?, ?> renderer =
                    (LivingEntityRenderer<?, ?>) (Object) this;

            if (renderer.getModel() instanceof HumanoidModel<?> humanoid) {
                float waistPivotY = (float) PeekAction.INSTANCE.waistHeight(player);
                PeekRenderState.CURRENT.set(
                        new PeekRenderState.State(humanoid, rad, waistPivotY, progress, mirror)
                );
            }
        } else {
            poseStack.translate(0.0F, FOOT_PIVOT_Y, 0.0F);
            poseStack.mulPose(Axis.ZP.rotation(rad));
            poseStack.translate(0.0F, -FOOT_PIVOT_Y, 0.0F);
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FF" +
                     "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                     "Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V")
    )
    private void fmm$popPeekTransform(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (entity instanceof Player && PeekRenderState.CURRENT.get() != null) {
            PeekRenderState.CURRENT.set(null);
        }
    }
}