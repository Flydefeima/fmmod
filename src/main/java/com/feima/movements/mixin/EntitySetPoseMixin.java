package com.feima.movements.mixin;

import com.feima.movements.action.DiveAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 底层 {@code setPose} 拦截：动作期间拒绝与动作冲突的 pose 设置。
 *
 * <p><b>为什么需要这一层</b>：{@code PlayerPoseMixin} 在
 * {@code Player.updatePlayerPose} HEAD 处 cancel，覆盖了 vanilla 每 tick
 * 的 pose 重算路径。但如果其它模组在 {@code updatePlayerPose} 之外直接
 * 调用 {@code player.setPose(Pose.SWIMMING)}（例如 TaCZ 的爬行逻辑、
 * 网络包同步、AI 状态机），{@code PlayerPoseMixin} 拦截不到。
 *
 * <p><b>规则</b>：
 * <ul>
 *   <li>滑铲中，或滑铲刚结束的宽限期内：拒绝任何非 {@link Pose#STANDING}
 *       的 pose</li>
 *   <li>飞扑 / 趴下：它们本身就要求 {@code SWIMMING}，由各自的
 *       {@code forcePose} 主动设置，本 mixin 不干预</li>
 *   <li>非动作期间：不干预</li>
 * </ul>
 *
 * <p><b>NeoForge 1.21.1 迁移状态</b>：<b>代码零变更</b>。无 Forge/NeoForge
 * import。{@code Entity.setPose(Pose)} 在 1.21.1 中签名保持。
 * Mixin 注解与目标方法均兼容。
 */
@Mixin(Entity.class)
public abstract class EntitySetPoseMixin {

    @Inject(method = "setPose", at = @At("HEAD"), cancellable = true)
    private void fmm$blockConflictPose(Pose pose, CallbackInfo ci) {
        if (!((Object) this instanceof Player player)) return;

        // 飞扑 / 趴下要求 SWIMMING，放行
        if (DiveAction.INSTANCE.isDiving(player)) return;
        if (ProneAction.INSTANCE.isProne(player)) return;

        // 滑铲期间 + 结束后宽限期：只允许 STANDING
        // isPoseLocked 覆盖 isSliding 与 grace，堵住 stop 当帧的窗口
        if (SlideAction.INSTANCE.isPoseLocked(player) && pose != Pose.STANDING) {
            ci.cancel();
        }
    }
}