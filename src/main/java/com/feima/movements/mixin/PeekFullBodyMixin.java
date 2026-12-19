package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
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

/**
 * 探头：整体模型绕脚底竖直轴倾斜 θ，同时同步横移。
 *
 * <p>push / pop 配对通过 {@link #fmm$peekPushed} 保证：pop 时读取它而非
 * 重算 {@link #fmm$shouldApply}，消除「push / pop 条件在 apply 与 pop
 * 之间变化导致栈不平衡」的风险。
 *
 * <p><b>与 {@link SlideFullBodyMixin} 的 priority 关系</b>：
 * <pre>
 *   Slide    priority = 1700  ← 先 push / 后 pop
 *   Peek     priority = 1800  ← 后 push / 先 pop
 * </pre>
 * Mixin 规则：priority 低 = 先执行。同一 setupAnim AFTER 注入点下
 * 执行顺序为 1700 → 1800；RETURN 注入点的 pop 顺序为 1800 → 1700。
 * <b>LIFO 栈平衡</b>：当前由 ActionExclusivity 保证两者不同时激活，
 * 但若未来放宽互斥，栈仍然正确配对。
 */
@Mixin(value = LivingEntityRenderer.class, priority = 1800)
public abstract class PeekFullBodyMixin {

    @Unique private static final float FOOT_PIVOT_Y = 1.5F;

    @Unique private static final ThreadLocal<Boolean> fmm$peekPushed =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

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
        if (!fmm$shouldApply(entity, partialTicks)) {
            fmm$peekPushed.set(Boolean.FALSE);
            return;
        }

        Player player = (Player) entity;
        double offset = PeekAction.INSTANCE.smoothOffset(player, partialTicks);
        double max = com.feima.movements.config.MoveConfig.INSTANCE.peekDistance.get();
        double ratio = offset / max;

        float angle = (float) (ratio
                * com.feima.movements.config.MoveConfig.INSTANCE.peekAngleThirdPerson.get());
        float rad = -angle * Mth.DEG_TO_RAD;
        float lateral = (float) -offset;

        poseStack.pushPose();
        fmm$peekPushed.set(Boolean.TRUE);

        poseStack.translate(lateral, 0.0F, 0.0F);
        poseStack.translate(0.0F, FOOT_PIVOT_Y, 0.0F);
        poseStack.mulPose(Axis.ZP.rotation(rad));
        poseStack.translate(0.0F, -FOOT_PIVOT_Y, 0.0F);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FF" +
                     "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                     "Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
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
        if (!Boolean.TRUE.equals(fmm$peekPushed.get())) return;
        fmm$peekPushed.set(Boolean.FALSE);
        poseStack.popPose();
    }

    @Unique
    private static boolean fmm$shouldApply(LivingEntity entity, float partialTicks) {
        if (!(entity instanceof Player player)) return false;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == player && mc.options.getCameraType().isFirstPerson()) return false;
        return Math.abs(PeekAction.INSTANCE.smoothOffset(player, partialTicks)) > 1.0E-4;
    }
}