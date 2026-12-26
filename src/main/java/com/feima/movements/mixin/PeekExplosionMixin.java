package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 爆炸遮挡采样。
 *
 * <p>peek.splitBody=false：原逻辑，对整个倾斜碰撞箱采样。
 * <p>peek.splitBody=true：对上下半身联合体积采样，每个采样点只要落在
 * 下半身或上半身任意一个体积内就计入一次，重叠区域不会重复计算。
 *
 * <p><b>NeoForge 1.21.1 迁移状态</b>：<b>代码零变更</b>。
 * {@code Explosion.getSeenPercent(Vec3, Entity)} 在 1.21.1 中签名保持
 * （{@code Explosion} 类本身引入了 {@code BlockInteraction} 等枚举，
 * 但 {@code getSeenPercent} 的签名和方法体路径不变）。
 * 需要注意 1.21.1 中 {@code getSeenPercent} 仍为 {@code static}。
 */
@Mixin(Explosion.class)
public abstract class PeekExplosionMixin {

    @Inject(method = "getSeenPercent", at = @At("HEAD"), cancellable = true)
    private static void fmm$getSeenPercent(
            Vec3 explosionPos, Entity entity,
            CallbackInfoReturnable<Float> cir
    ) {
        if (!(entity instanceof Player p)) return;
        if (!PeekAction.INSTANCE.isPeeking(p)) return;

        if (PeekAction.INSTANCE.splitPose()) {
            cir.setReturnValue(fmm$getSeenPercentSplit(p, explosionPos));
            return;
        }

        // ---- 原逻辑：整体倾斜盒采样 ----
        Level level = p.level();
        float bodyYaw = p.yHeadRot;
        double theta = PeekAction.INSTANCE.thetaImmediate(p);

        AABB base = PeekAction.INSTANCE.baseBox(p);
        Vec3 pivot = PeekAction.INSTANCE.pivot(p);
        AABB localBox = base.move(-pivot.x, -pivot.y, -pivot.z);

        double dx = localBox.maxX - localBox.minX;
        double dy = localBox.maxY - localBox.minY;
        double dz = localBox.maxZ - localBox.minZ;

        double d0 = 1.0 / (dx * 2.0 + 1.0);
        double d1 = 1.0 / (dy * 2.0 + 1.0);
        double d2 = 1.0 / (dz * 2.0 + 1.0);

        if (d0 < 0.0 || d1 < 0.0 || d2 < 0.0) {
            cir.setReturnValue(0.0F);
            return;
        }

        int seen = 0;
        int total = 0;

        for (double fx = 0.0; fx <= 1.0; fx += d0) {
            double lx = Mth.lerp(fx, localBox.minX, localBox.maxX);

            for (double fy = 0.0; fy <= 1.0; fy += d1) {
                double ly = Mth.lerp(fy, localBox.minY, localBox.maxY);

                for (double fz = 0.0; fz <= 1.0; fz += d2) {
                    double lz = Mth.lerp(fz, localBox.minZ, localBox.maxZ);

                    Vec3 sample = PeekAction.INSTANCE.localToWorld(
                            p, new Vec3(lx, ly, lz), bodyYaw, theta);

                    ClipContext ctx = new ClipContext(
                            sample, explosionPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            p
                    );
                    if (level.clip(ctx).getType() == HitResult.Type.MISS) {
                        seen++;
                    }
                    total++;
                }
            }
        }

        cir.setReturnValue(total == 0 ? 0.0F : (float) seen / (float) total);
    }

    private static float fmm$getSeenPercentSplit(Player p, Vec3 explosionPos) {
        Level level = p.level();
        AABB union = PeekAction.INSTANCE.splitUnionBox(p);

        double dx = union.maxX - union.minX;
        double dy = union.maxY - union.minY;
        double dz = union.maxZ - union.minZ;

        double d0 = 1.0 / (dx * 2.0 + 1.0);
        double d1 = 1.0 / (dy * 2.0 + 1.0);
        double d2 = 1.0 / (dz * 2.0 + 1.0);

        if (d0 < 0.0 || d1 < 0.0 || d2 < 0.0) {
            return 0.0F;
        }

        int seen = 0;
        int total = 0;

        for (double fx = 0.0; fx <= 1.0; fx += d0) {
            double x = Mth.lerp(fx, union.minX, union.maxX);

            for (double fy = 0.0; fy <= 1.0; fy += d1) {
                double y = Mth.lerp(fy, union.minY, union.maxY);

                for (double fz = 0.0; fz <= 1.0; fz += d2) {
                    double z = Mth.lerp(fz, union.minZ, union.maxZ);
                    Vec3 sample = new Vec3(x, y, z);

                    // 只有落在下半身或上半身体积内的点才计入一次。
                    if (!PeekAction.INSTANCE.containsSplit(p, sample)) {
                        continue;
                    }

                    ClipContext ctx = new ClipContext(
                            sample, explosionPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            p
                    );
                    if (level.clip(ctx).getType() == HitResult.Type.MISS) {
                        seen++;
                    }
                    total++;
                }
            }
        }

        return total == 0 ? 0.0F : (float) seen / (float) total;
    }
}