package com.feima.movements.mixin;

import com.feima.movements.action.SlideAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerHitboxMixin {

    @Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
    private void fmm$getDefaultDimensions(
            Pose pose,
            CallbackInfoReturnable<EntityDimensions> cir
    ) {
        Player self = (Player) (Object) this;
        if (!MoveConfig.INSTANCE.slideEnabled.get()) return;
        if (SlideAction.INSTANCE.isSliding(self)) {
            // 同时设置滑铲时的碰撞箱尺寸和视高
            cir.setReturnValue(EntityDimensions.fixed(
                    (float) SlideAction.HITBOX_WIDTH,
                    (float) SlideAction.HITBOX_HEIGHT
            ).withEyeHeight((float) SlideAction.SLIDE_EYE_HEIGHT));
        }
    }
}