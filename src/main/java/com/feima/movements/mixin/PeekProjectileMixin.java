package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.action.PeekGeometry;
import com.feima.movements.action.PeekTargetBox;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 仅替换正在探头的候选盒。遍历、同载具过滤、距离比较和返回值由各自的原版重载处理。 */
@Mixin(ProjectileUtil.class)
public abstract class PeekProjectileMixin {
    // 不带膨胀量的 Level 重载会转调下方第一个方法，不需再次注入。
    @Redirect(method = {
            "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
            "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;"
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"), require = 2)
    private static AABB fmm$targetBox(Entity candidate) {
        if (candidate instanceof Player p && PeekAction.INSTANCE.isPeeking(p)) {
            return new PeekTargetBox(PeekGeometry.current(p));
        }
        return candidate.getBoundingBox();
    }
}
