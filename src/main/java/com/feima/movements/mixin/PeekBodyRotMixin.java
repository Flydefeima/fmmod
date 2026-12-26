package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 探头时锁定身体旋转，抑制原版横向移动产生的视觉倾斜。
 *
 * <p><b>NeoForge 1.21.1 迁移状态</b>：<b>代码零变更</b>。
 * {@code LivingEntity.tick()} 在 1.21.1 中存在且签名保持；
 * {@code yBodyRotO / yBodyRot / yHeadRotO / yHeadRot} 字段均保留。
 * 本 mixin 在 {@code feimasmovements.mixins.json} 的 {@code client}
 * 数组中，只作用于客户端。
 */
@Mixin(LivingEntity.class)
public abstract class PeekBodyRotMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void fmm$lockBodyRotWhilePeeking(CallbackInfo ci) {
        if (!((Object) this instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        player.yBodyRotO = player.yHeadRotO;
        player.yBodyRot  = player.yHeadRot;
    }
}