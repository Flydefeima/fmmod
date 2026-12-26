package com.feima.movements.mixin;

import com.feima.movements.action.DiveAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.client.ProneArmPoseState;
import com.feima.movements.config.MoveConfig;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * 趴下 / 飞扑时覆盖双臂姿态。
 *
 * <p>本 Mixin 保持在 {@code setupAnim} TAIL，让 TaCZ / PlayerAnimator
 * 在它之后写入的动画有更高优先级——趴下时优先使用 TaCZ 的 lie 动画，
 * 无 TaCZ 时回落到本 Mixin 的前伸姿态。滑铲不同，见
 * {@link SlidePartPoseMixin}（它注入在 LivingEntityRenderer.render 里，
 * 直接覆盖 ModelPart，保证滑铲姿态生效）。
 *
 * <p><b>priority = 1500</b>：与 {@link SlidePartPoseMixin} 一致，
 * 高于 PlayerAnimator 默认的 1000。虽然本类只改旋转（旋转是绝对赋值，
 * 不读 {@code part.x/y/z} 当前值，因此没有滑铲那种位置基准污染问题），
 * 提高 priority 是纯防御：若某版 PlayerAnimator 把写回逻辑挪到
 * {@code setupAnim} 之后的其他钩子里，我们仍然保持后执行。
 *
 * <p>注意本类只改 {@code xRot/yRot/zRot}，<b>不改位置</b>，所以
 * 「四肢位移错位」问题与本类无关；那些问题是
 * {@link SlidePartPoseMixin} 独有的（它改位置）。
 */
@Mixin(value = HumanoidModel.class, priority = 1500)
public abstract class ProneArmPoseMixin {

    private static final float PRONE_ANGLE_DEG      = 190.0F;
    private static final float PRONE_SWAY_DEG       = 30.0F;
    private static final float PRONE_SIDE_SWAY_DEG  = 20.0F;
    private static final float DIVE_ANGLE_DEG       = 180.0F;
    private static final float DIVE_SWAY_DEG        = 30.0F;
    private static final float ARM_SPREAD_DEG       = 12.0F;
    private static final float ARM_TRANSITION_TICKS = 8.0F;
    private static final float DIVE_SWAY_FREQ       = 0.35F;
    private static final float WALK_PHASE_SCALE     = 0.6662F;

    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL")
    )
    private void fmm$poseArms(
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) return;

        final boolean diveEnabled = MoveConfig.INSTANCE.diveEnabled.get();
        final boolean diving = diveEnabled && DiveAction.INSTANCE.isDiving(player);
        final boolean prone  = ProneAction.INSTANCE.isProne(player);

        final UUID id = player.getUUID();

        final float alpha = Mth.clamp(1.0F / ARM_TRANSITION_TICKS, 0.02F, 1.0F);

        final float diveW  = ProneArmPoseState.approachDive (id, diving ? 1F : 0F, alpha);
        final float proneW = ProneArmPoseState.approachProne(id, prone  ? 1F : 0F, alpha);

        final float totalW = diveW + proneW;
        final float weight = Mth.clamp(totalW, 0.0F, 1.0F);

        if (weight <= 0.001F && !diving && !prone) {
            ProneArmPoseState.forget(id);
            return;
        }

        final float angleDeg;
        if (totalW > 0.0001F) {
            angleDeg = (DIVE_ANGLE_DEG * diveW + PRONE_ANGLE_DEG * proneW) / totalW;
        } else {
            angleDeg = PRONE_ANGLE_DEG;
        }

        final float angleRad  = (float) Math.toRadians(angleDeg);
        final float spreadRad = (float) Math.toRadians(ARM_SPREAD_DEG);

        final float proneSwayRad     = (float) Math.toRadians(PRONE_SWAY_DEG);
        final float proneSideSwayRad = (float) Math.toRadians(PRONE_SIDE_SWAY_DEG);

        final float walkAmount = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        final float walkPhase  = limbSwing * WALK_PHASE_SCALE;

        final float crawlSwingX = Mth.cos(walkPhase) * walkAmount * proneSwayRad;
        final float crawlSwingZ = Mth.sin(walkPhase) * walkAmount * proneSideSwayRad;

        final float diveSwayRad = (float) Math.toRadians(DIVE_SWAY_DEG);
        final float diveSwingX  = Mth.sin(ageInTicks * DIVE_SWAY_FREQ) * diveSwayRad;

        final float rightXRotSwing =  crawlSwingX * proneW + diveSwingX * diveW;
        final float leftXRotSwing  = -crawlSwingX * proneW + diveSwingX * diveW;

        final float rightXTarget = angleRad + rightXRotSwing;
        final float leftXTarget  = angleRad + leftXRotSwing;

        final float proneZWingR =  crawlSwingZ * proneW;
        final float proneZWingL = -crawlSwingZ * proneW;

        final float rightZTarget = -spreadRad + proneZWingR;
        final float leftZTarget  =  spreadRad + proneZWingL;

        this.rightArm.xRot = Mth.lerp(weight, this.rightArm.xRot, rightXTarget);
        this.leftArm.xRot  = Mth.lerp(weight, this.leftArm.xRot,  leftXTarget);
        this.rightArm.zRot = Mth.lerp(weight, this.rightArm.zRot, rightZTarget);
        this.leftArm.zRot  = Mth.lerp(weight, this.leftArm.zRot,  leftZTarget);
        this.rightArm.yRot = Mth.lerp(weight, this.rightArm.yRot, 0.0F);
        this.leftArm.yRot  = Mth.lerp(weight, this.leftArm.yRot,  0.0F);
    }
}