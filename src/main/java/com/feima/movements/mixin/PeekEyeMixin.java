package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class PeekEyeMixin {

    @Inject(
            method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void fmm$peekEye(float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (!((Object) this instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        double offset = PeekAction.INSTANCE.smoothOffset(player, partialTicks);
        if (Math.abs(offset) < 1.0E-4) return;

        // 保留原有视线/相机额外倍率，再对最终视线位移做碰撞裁剪。
        offset *= MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();

        Vec3 eyePosition = cir.getReturnValue();
        Vec3 shift = PeekAction.INSTANCE.clippedCameraShift(
                player, eyePosition, offset, partialTicks);
        cir.setReturnValue(eyePosition.add(shift));
    }
}