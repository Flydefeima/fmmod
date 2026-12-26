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
 *   <li>{@link SlideAction} → {@code Pose.STANDING}（滑铲，结束后宽限期内
 *       同样锁定）</li>
 * </ul>
 *
 * <p>优先级：飞扑 &gt; 趴下 &gt; 滑铲。三者互斥。
 *
 * <p><b>NeoForge 1.21.1 迁移状态</b>：<b>代码零变更</b>。
 * {@code Player.updatePlayerPose()} 在 1.21.1 中存在且签名保持
 * （{@code private void updatePlayerPose()}），Mixin {@code @Inject}
 * 目标一致。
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