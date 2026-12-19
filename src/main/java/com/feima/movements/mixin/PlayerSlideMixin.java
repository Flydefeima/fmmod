package com.feima.movements.mixin;

import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import com.feima.movements.client.SlideClientHelper;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 每 tick 驱动所有动作。
 *
 * <p><b>耐力恢复的唯一入口在这里</b>：{@link StaminaTracker#tick(Player)}
 * 从 {@code SlideAction.tick} 移出，避免「耐力恢复依赖 SlideAction 每 tick
 * 都被调用」这一脆弱前提——否则任何给 SlideAction.tick 加 early return
 * 的改动（例如 slideEnabled=false 时提前返回）都会让耐力恢复静默失效，
 * 只表现为耐力数字不动，很难定位。
 *
 * <p><b>远端客户端玩家不恢复耐力</b>：它们的耐力由服务端广播的权威值覆盖
 * （见 {@link StaminaTracker} 的 javadoc）。{@code !isClientSide ||
 * isLocalPlayer} 用短路求值，服务端只会评估前一项，不会解析
 * {@link SlideClientHelper} 里的客户端类引用。
 */
@Mixin(Player.class)
public abstract class PlayerSlideMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void fmm$tickActions(CallbackInfo ci) {
        Player self = (Player) (Object) this;

        // 耐力恢复（跳过远端客户端玩家）
        if (!self.level().isClientSide || SlideClientHelper.isLocalPlayer(self)) {
            StaminaTracker.INSTANCE.tick(self);
        }

        SlideAction.INSTANCE.tick(self);
        PeekAction.INSTANCE.tick(self);
        // Dive 在 Prone 之前：Dive 的 finishDive 会直接调用 ProneAction.tryStart，
        // 紧随其后的 Prone tick 立即处理新激活的趴下状态。
        DiveAction.INSTANCE.tick(self);
        ProneAction.INSTANCE.tick(self);
    }
}