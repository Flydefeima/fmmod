package com.feima.movements.mixin;

import com.feima.movements.action.SlideAction;
import com.feima.movements.client.SlidePoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the local slide pose after the entity model has finished setupAnim.
 *
 * <p>This is intentionally injected in LivingEntityRenderer.render rather than
 * PlayerModel.setupAnim. It runs immediately after EntityModel.setupAnim returns,
 * so vanilla and mod setupAnim callbacks have completed before this pose is written.
 *
 * <p>Player-model part positions use fixed vanilla defaults. They are never read
 * from the current ModelPart values, so animation-modified positions cannot
 * contaminate the slide-position baseline.
 *
 * <p>On the first rendered frame after sliding ends, positions and rotations are
 * restored unconditionally. In particular, all four limbs (both arms and both
 * legs) have X/Y/Z rotations reset regardless of whether PlayerAnimator is installed.
 * Head pitch/yaw are restored from the player's interpolated view direction.
 */
@Mixin(value = LivingEntityRenderer.class, priority = 1500)
public abstract class SlidePartPoseMixin<
        T extends LivingEntity,
        M extends EntityModel<T>> {

    @Shadow
    protected M model;

    // Vanilla player-model part positions (model-space pixels).
    @Unique private static final float[] FMM$VANILLA_HEAD      = {  0.0F,  0.0F, 0.0F };
    @Unique private static final float[] FMM$VANILLA_BODY      = {  0.0F,  0.0F, 0.0F };
    @Unique private static final float[] FMM$VANILLA_RIGHT_ARM = { -5.0F,  2.0F, 0.0F };
    @Unique private static final float[] FMM$VANILLA_LEFT_ARM  = {  5.0F,  2.0F, 0.0F };
    @Unique private static final float[] FMM$VANILLA_RIGHT_LEG = { -1.9F, 12.0F, 0.1F };
    @Unique private static final float[] FMM$VANILLA_LEFT_LEG  = {  1.9F, 12.0F, 0.1F };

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
    private void fmm$applySlidePoseAfterSetupAnim(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (!(this.model instanceof PlayerModel<?> playerModel)) return;

        final java.util.UUID id = player.getUUID();
        final boolean sliding = SlideAction.INSTANCE.isSliding(player);

        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = mc.player == player
                && mc.options.getCameraType().isFirstPerson();

        if (sliding) {
            // Do not apply a third-person body pose to the local first-person model.
            if (firstPerson) {
                if (SlidePoseState.unmark(id)) {
                    fmm$restorePositions(playerModel);
                    fmm$restoreRotations(playerModel, player, partialTicks);
                    fmm$sync2DLayers(playerModel);
                }
                return;
            }

            SlidePoseState.mark(id);

            fmm$apply(playerModel.head,     FMM$VANILLA_HEAD,      38.3466F, -16.7208F, -4.6321F,   0.0F,  0.0F,  3.0F);
            fmm$apply(playerModel.body,     FMM$VANILLA_BODY,       0.0F,    -31.6631F,  1.3388F,   0.0F,  0.0F,  2.0F);
            fmm$apply(playerModel.rightArm, FMM$VANILLA_RIGHT_ARM, -65.6576F, -59.6194F, 37.7303F,   1.5F,  0.0F,  0.0F);
            fmm$apply(playerModel.leftArm,  FMM$VANILLA_LEFT_ARM,   36.4338F,  16.9161F, -68.6414F,  0.0F, -1.0F,  5.0F);
            fmm$apply(playerModel.rightLeg, FMM$VANILLA_RIGHT_LEG, -41.9596F, -19.224F,  29.2305F,   0.0F,  0.0F,  0.0F);
            fmm$apply(playerModel.leftLeg,  FMM$VANILLA_LEFT_LEG,  -40.8224F, -16.019F,  -3.34F,     0.0F,  0.0F,  1.0F);

            fmm$sync2DLayers(playerModel);
            return;
        }

        // One-shot cleanup on the first rendered frame after sliding ends.
        if (SlidePoseState.unmark(id)) {
            fmm$restorePositions(playerModel);
            // Unconditional: restore head/body and all four limbs even without PlayerAnimator.
            fmm$restoreRotations(playerModel, player, partialTicks);
            fmm$sync2DLayers(playerModel);
        }
    }

    @Unique
    private static void fmm$sync2DLayers(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    @Unique
    private static void fmm$apply(ModelPart part, float[] vanilla,
                                  float rx, float ry, float rz,
                                  float px, float py, float pz) {
        part.xRot = (float) Math.toRadians(rx);
        part.yRot = (float) Math.toRadians(ry);
        part.zRot = (float) Math.toRadians(rz);
        part.x = vanilla[0] + px;
        part.y = vanilla[1] + py;
        part.z = vanilla[2] + pz;
    }

    @Unique
    private static void fmm$restorePositions(PlayerModel<?> model) {
        fmm$restorePos(model.head, FMM$VANILLA_HEAD);
        fmm$restorePos(model.body, FMM$VANILLA_BODY);
        fmm$restorePos(model.rightArm, FMM$VANILLA_RIGHT_ARM);
        fmm$restorePos(model.leftArm, FMM$VANILLA_LEFT_ARM);
        fmm$restorePos(model.rightLeg, FMM$VANILLA_RIGHT_LEG);
        fmm$restorePos(model.leftLeg, FMM$VANILLA_LEFT_LEG);
    }

    @Unique
    private static void fmm$restorePos(ModelPart part, float[] vanilla) {
        part.x = vanilla[0];
        part.y = vanilla[1];
        part.z = vanilla[2];
    }

    /**
     * Unconditionally restores rotations after slide. The four limbs always have
     * all three axes reset, whether PlayerAnimator is installed or not.
     */
    @Unique
    private static void fmm$restoreRotations(PlayerModel<?> model,
                                             AbstractClientPlayer player,
                                             float partialTicks) {
        final float headYaw = Mth.rotLerp(partialTicks, player.yHeadRotO, player.yHeadRot);
        final float bodyYaw = Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot);
        final float headPitch = Mth.rotLerp(partialTicks, player.xRotO, player.getXRot());
        final float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);

        final float deg = Mth.DEG_TO_RAD;
        model.head.xRot = headPitch * deg;
        model.head.yRot = netHeadYaw * deg;
        model.head.zRot = 0.0F;

        model.body.xRot = 0.0F;
        model.body.yRot = 0.0F;
        model.body.zRot = 0.0F;

        model.rightArm.xRot = 0.0F;
        model.rightArm.yRot = 0.0F;
        model.rightArm.zRot = 0.0F;
        model.leftArm.xRot = 0.0F;
        model.leftArm.yRot = 0.0F;
        model.leftArm.zRot = 0.0F;

        model.rightLeg.xRot = 0.0F;
        model.rightLeg.yRot = 0.0F;
        model.rightLeg.zRot = 0.0F;
        model.leftLeg.xRot = 0.0F;
        model.leftLeg.yRot = 0.0F;
        model.leftLeg.zRot = 0.0F;
    }
}
