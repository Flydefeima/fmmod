package com.feima.movements.mixin;

import com.feima.movements.action.SlideAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 滑铲期间禁止玩家进入疾跑状态。
 *
 * <p><b>NeoForge 1.21.1 迁移状态</b>：<b>代码零变更</b>。
 * {@code LivingEntity.setSprinting(boolean)} 在 1.21.1 中存在且签名保持。
 */
@Mixin(LivingEntity.class)
public abstract class SlideSprintBlockMixin {

    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void fmm$blockSprintWhileSliding(boolean sprinting, CallbackInfo ci) {
        if (!sprinting) return;
        if (!MoveConfig.INSTANCE.slideEnabled.get()) return;
        if (!((Object) this instanceof Player player)) return;

        if (SlideAction.INSTANCE.isSliding(player)) {
            ci.cancel();
        }
    }
}