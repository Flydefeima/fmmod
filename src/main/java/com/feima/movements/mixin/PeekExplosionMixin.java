package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.feima.movements.action.PeekGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Explosion.class)
public abstract class PeekExplosionMixin {
    @Inject(method = "getSeenPercent", at = @At("HEAD"), cancellable = true)
    private static void fmm$getSeenPercent(Vec3 origin, Entity entity, CallbackInfoReturnable<Float> cir) {
        if (!(entity instanceof Player p) || !PeekAction.INSTANCE.isPeeking(p)) return;
        // 一次爆炸对同一玩家只准备一次基础盒、枢轴和三角函数。保持原采样顺序与密度。
        PeekGeometry pose = PeekGeometry.current(p);
        boolean split = pose.split();
        AABB box = split ? pose.bounds() : pose.localBox();
        double dx = 1 / (box.getXsize() * 2 + 1);
        double dy = 1 / (box.getYsize() * 2 + 1);
        double dz = 1 / (box.getZsize() * 2 + 1);
        int seen = 0, total = 0;
        for (double fx = 0; fx <= 1; fx += dx) {
            double x = Mth.lerp(fx, box.minX, box.maxX);
            for (double fy = 0; fy <= 1; fy += dy) {
                double y = Mth.lerp(fy, box.minY, box.maxY);
                for (double fz = 0; fz <= 1; fz += dz) {
                    Vec3 sample = new Vec3(x, y, Mth.lerp(fz, box.minZ, box.maxZ));
                    // 分体在联合外接盒内去掉空白区，腰部重叠只计一次；整体在局部盒取点。
                    if (split) {
                        if (!pose.contains(sample)) continue;
                    } else sample = pose.toWorld(sample);
                    var ray = new ClipContext(sample, origin, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p);
                    if (p.level().clip(ray).getType() == HitResult.Type.MISS) ++seen;
                    ++total;
                }
            }
        }
        cir.setReturnValue(total == 0 ? 0F : (float) seen / total);
    }
}
