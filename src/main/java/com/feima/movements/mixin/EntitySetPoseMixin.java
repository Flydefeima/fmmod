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
 * 调用 {@code player.setPose(Pose.SWIMMING)}（例如 TaCZ 1.2.0 的爬行
 * 逻辑、网络包同步、AI 状态机），{@code PlayerPoseMixin} 拦截不到——
 * 当帧 pose 就已经是 SWIMMING 了，直到下一 tick 才被修正。
 *
 * <p>本 mixin 在所有 {@code setPose} 调用的 HEAD 处拦截，从源头阻止
 * 冲突的 pose 设置。
 *
 * <p><b>规则</b>：
 * <ul>
 *   <li>滑铲中，或滑铲刚结束的宽限期内：拒绝任何非 {@link Pose#STANDING}
 *       的 pose（滑铲姿态由渲染 mixin 驱动，pose 必须保持 STANDING）</li>
 *   <li>飞扑 / 趴下：它们本身就要求 {@code SWIMMING}，由各自的
 *       {@code forcePose} 主动设置，本 mixin 不干预</li>
 *   <li>非动作期间：不干预，任何 pose 都可设置</li>
 * </ul>
 *
 * <p><b>为什么不拦截飞扑 / 趴下的 SWIMMING</b>：它们的视觉姿态就是
 * 趴下（{@code SWIMMING} 是 vanilla 趴下姿势的名字），需要 pose 正确
 * 才能触发 vanilla 的趴下模型分支。拦截会让飞扑 / 趴下失效。
 *
 * <p><b>放在 {@code mixins} 数组（双端）</b>：{@code setPose} 在服务端
 * 也会被调用，服务端的 pose 会同步到客户端。双端拦截保证服务端和
 * 客户端看到的 pose 一致。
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
