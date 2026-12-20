package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.client.PeekRenderState;
import com.feima.movements.config.MoveConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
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

import java.util.HashSet;
import java.util.Set;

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
        PeekRenderState.CURRENT.remove();

        if (!fmm$shouldApply(entity, partialTicks)) {
            fmm$peekPushed.set(Boolean.FALSE);
            return;
        }

        Player player = (Player) entity;
        double offset = PeekAction.INSTANCE.smoothOffset(player, partialTicks);
        double max = MoveConfig.INSTANCE.peekDistance.get();
        double ratio = offset / max;

        float angle = (float) (ratio * MoveConfig.INSTANCE.peekAngleThirdPerson.get());
        float rad = -angle * Mth.DEG_TO_RAD;
        float lateral = (float) -offset;

        poseStack.pushPose();
        fmm$peekPushed.set(Boolean.TRUE);

        poseStack.translate(lateral, 0.0F, 0.0F);

        if (MoveConfig.INSTANCE.peekSplitBody.get()) {
            LivingEntityRenderer<?, ?> renderer =
                    (LivingEntityRenderer<?, ?>) (Object) this;

            if (renderer.getModel() instanceof HumanoidModel<?> humanoid) {
                Set<ModelPart> upperRoots = new HashSet<>();
                upperRoots.add(humanoid.head);
                upperRoots.add(humanoid.hat);
                upperRoots.add(humanoid.body);
                upperRoots.add(humanoid.leftArm);
                upperRoots.add(humanoid.rightArm);

                ModelPart leftPants = null;
                ModelPart rightPants = null;

                if (humanoid instanceof PlayerModel<?> playerModel) {
                    upperRoots.add(playerModel.jacket);
                    upperRoots.add(playerModel.leftSleeve);
                    upperRoots.add(playerModel.rightSleeve);
                    leftPants = playerModel.leftPants;
                    rightPants = playerModel.rightPants;
                }

                float waistPivotY = (float) PeekAction.INSTANCE.waistHeight(player);

                PeekRenderState.CURRENT.set(new PeekRenderState.State(
                        upperRoots,
                        humanoid.leftLeg,
                        humanoid.rightLeg,
                        leftPants,
                        rightPants,
                        rad,
                        rad < 0.0F,
                        waistPivotY
                ));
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
        PeekRenderState.CURRENT.remove();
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