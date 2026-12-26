package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 探头相机横移。
 *
 * <p>第一/第三人称统一乘 {@code peek.firstPersonCameraMultiplier}：
 * <ul>
 *   <li><b>第一人称</b>：相机位置横移 {@code offset * multiplier}，
 *       与 {@code PeekEyeMixin}、弹射物出生点对齐，保证准星与视线一致；</li>
 *   <li><b>第三人称</b>：相机位置同样横移 {@code offset * multiplier}，
 *       模型本身的横移由 {@code PeekFullBodyMixin} 负责（用 raw offset）。
 *       相机额外乘系数后，会从模型中心向外偏移更多，第三人称下产生
 *       「肩部偏移视角」的效果。</li>
 * </ul>
 *
 * <p><b>行为变更记录</b>：早期版本第三人称相机不横移（相机始终看向
 * 模型中心）。本版本改为两者统一乘系数，第三人称视角随探头方向偏移，
 * 视觉强度与第一人称一致。
 */
@Mixin(Camera.class)
public abstract class PeekCameraMixin {

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void fmm$peekCameraOffset(
            BlockGetter area,
            Entity entity,
            boolean detached,
            boolean thirdPersonReverse,
            float partialTick,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        double offset = PeekAction.INSTANCE.smoothOffset(player, partialTick);
        if (Math.abs(offset) < 1.0E-4) return;

        // 保留原有第一/第三人称相机额外倍率，再对最终相机位移做碰撞裁剪。
        offset *= MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();

        Vec3 shift = PeekAction.INSTANCE.clippedCameraShift(
                player, this.getPosition(), offset, partialTick);
        if (shift.lengthSqr() > 1.0E-8D) {
            this.setPosition(this.getPosition().add(shift));
        }
    }
}