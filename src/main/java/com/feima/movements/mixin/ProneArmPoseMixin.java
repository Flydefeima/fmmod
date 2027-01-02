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

/**
 * 趴下 / 飞扑时覆盖双臂姿态。
 *
 * <p><b>飞扑手臂摆动的区分</b>：
 * <ul>
 *   <li><b>地面飞扑</b>（{@code DiveAction.isGroundDiving}）：手臂角度
 *       180° + 正弦摆动。</li>
 *   <li><b>空中飞扑</b>（{@code DiveAction.isAirDiving}）：手臂角度
 *       180° 固定姿势，<b>摆动量为 0</b>——空中飞扑通常持续数秒，
 *       持续摆动会显得诡异。</li>
 * </ul>
 *
 * <p>本 Mixin 保持在 {@code setupAnim} TAIL，让 TaCZ / PlayerAnimator
 * 在它之后写入的动画有更高优先级。
 *
 * <p><b>priority = 1500</b>：与 {@link SlidePartPoseMixin} 一致，
 * 高于 PlayerAnimator 默认的 1000。
 */
@Mixin(value = HumanoidModel.class, priority = 1500)
public abstract class ProneArmPoseMixin {

    private static final float PRONE_ANGLE_DEG      = 190.0F;
    private static final float PRONE_SWAY_DEG       = 30.0F;
    private static final float PRONE_SIDE_SWAY_DEG  = 20.0F;
    private static final float DIVE_ANGLE_DEG       = 180.0F;
    private static final float DIVE_SWAY_DEG        = 30.0F;
    private static final float ARM_SPREAD_DEG       = 12.0F;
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

        final boolean diving = DiveAction.INSTANCE.isDiving(player) && MoveConfig.INSTANCE.diveEnabled.get();
        final boolean prone  = ProneAction.INSTANCE.isProne(player);
        // 新增：区分地面飞扑 vs 空中飞扑（手臂摆动只在空中飞扑时归零）
        final boolean airDive = diving && DiveAction.INSTANCE.isAirDiving(player);

        var state = ProneArmPoseState.update(player.getUUID(), diving, prone);
        if (state == null) return;
        final float diveW = state.dive();
        final float proneW = state.prone();

        final float totalW = diveW + proneW;
        final float weight = Mth.clamp(totalW, 0.0F, 1.0F);

        final float angleDeg = (DIVE_ANGLE_DEG * diveW + PRONE_ANGLE_DEG * proneW) / totalW;

        final float angleRad  = (float) Math.toRadians(angleDeg);
        final float spreadRad = (float) Math.toRadians(ARM_SPREAD_DEG);

        final float proneSwayRad     = (float) Math.toRadians(PRONE_SWAY_DEG);
        final float proneSideSwayRad = (float) Math.toRadians(PRONE_SIDE_SWAY_DEG);

        final float walkAmount = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        final float walkPhase  = limbSwing * WALK_PHASE_SCALE;

        final float crawlSwingX = Mth.cos(walkPhase) * walkAmount * proneSwayRad;
        final float crawlSwingZ = Mth.sin(walkPhase) * walkAmount * proneSideSwayRad;

        // 空中飞扑时 diveSwingX = 0（手臂保持固定姿势，不摆动）
        final float diveSwayRad = (float) Math.toRadians(DIVE_SWAY_DEG);
        final float diveSwingX  = airDive
                ? 0.0F
                : Mth.sin(ageInTicks * DIVE_SWAY_FREQ) * diveSwayRad;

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