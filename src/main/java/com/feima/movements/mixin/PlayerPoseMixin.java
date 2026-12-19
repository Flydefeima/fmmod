package com.feima.movements.mixin;

import com.feima.movements.action.DiveAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 动作期间强制 pose：
 * <ul>
 *   <li>{@link DiveAction} → {@code Pose.SWIMMING}（飞扑）</li>
 *   <li>{@link ProneAction} → {@code Pose.SWIMMING}（趴下）</li>
 *   <li>{@link SlideAction} → {@code Pose.STANDING}（滑铲，保持站立姿势，
 *       视觉姿态由渲染 mixin 驱动；结束后宽限期内同样锁定）</li>
 * </ul>
 *
 * <p>优先级：飞扑 &gt; 趴下 &gt; 滑铲。三者互斥，同一时刻最多一个激活。
 *
 * <p><b>滑铲的 pose 锁定是防御性的</b>：TaCZ 1.2.0 的爬行会强制
 * {@code SWIMMING}，导致 vanilla {@code PlayerModel.setupAnim} 走游泳
 * 分支，与滑铲姿态冲突。本 mixin 在 {@code updatePlayerPose} HEAD 处
 * cancel 并保持 {@code STANDING}，从 pose 状态层面阻止冲突。
 *
 * <p>与 {@code EntitySetPoseMixin} 配合：本 mixin 覆盖 vanilla 每 tick
 * 的 pose 重算；{@code EntitySetPoseMixin} 覆盖任何绕过
 * {@code updatePlayerPose} 的直接 {@code setPose} 调用。
 */
@Mixin(Player.class)
public abstract class PlayerPoseMixin {

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void fmm$forcePose(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (DiveAction.INSTANCE.forcePose(self)) {
            ci.cancel();
            return;
        }
        if (ProneAction.INSTANCE.forcePose(self)) {
            ci.cancel();
            return;
        }
        // forcePose 现在在 isSliding 或结束后宽限期内都会返回 true
        if (SlideAction.INSTANCE.forcePose(self)) {
            ci.cancel();
        }
    }
}
