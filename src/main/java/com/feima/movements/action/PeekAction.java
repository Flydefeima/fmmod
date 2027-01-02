package com.feima.movements.action;

import com.feima.movements.client.PeekAnimation;
import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 方向、准入和消耗。几何查询只使用本次姿态，渲染过渡单独由 PeekAnimation 推进。 */
public final class PeekAction {
    public static final PeekAction INSTANCE = new PeekAction();
    public enum Dir { NONE, LEFT, RIGHT }
    private static final double COLLISION_SKIN = 0.015D;
    private static final double MIN_OFFSET = 1.0E-3D;
    private static final int SOLVE_ITERATIONS = 8;
    /** 死区：safeNow 变化小于此值不更新 smoothedLimit，过滤二分浮点抖动。 */
    private static final double DEAD_ZONE = 0.02D;
    /** 回缩立即跟随（防穿墙）；扩张慢速平滑（视觉舒适）。 */
    private static final double SHRINK_FACTOR = 1.0D;
    private static final double EXPAND_FACTOR = 0.3D;

    private final Map<UUID, Dir> serverDir = new ConcurrentHashMap<>();
    private final Map<UUID, Dir> clientDir = new ConcurrentHashMap<>();
    private final Map<UUID, Double> serverOffset = new ConcurrentHashMap<>();
    private final Map<UUID, Double> clientOffset = new ConcurrentHashMap<>();
    private final Map<UUID, Double> serverSmoothedLimit = new ConcurrentHashMap<>();
    private final Map<UUID, Double> clientSmoothedLimit = new ConcurrentHashMap<>();

    private PeekAction() {}

    private Map<UUID, Dir> dirs(Player p) { return p.level().isClientSide ? clientDir : serverDir; }
    private Map<UUID, Double> offsets(Player p) { return p.level().isClientSide ? clientOffset : serverOffset; }
    private Map<UUID, Double> smoothedLimits(Player p) {
        return p.level().isClientSide ? clientSmoothedLimit : serverSmoothedLimit;
    }
    public Dir dir(Player p) { return dirs(p).getOrDefault(p.getUUID(), Dir.NONE); }
    public boolean isPeeking(Player p) { return dir(p) != Dir.NONE; }

    public boolean isPeekActive(Player p) {
        if (isPeeking(p) && Math.abs(targetOffset(p)) > MIN_OFFSET) return true;
        return p.level().isClientSide && PeekAnimation.active(p.getUUID());
    }

    private double desiredOffset(Dir d) {
        if (d == Dir.NONE) return 0;
        double distance = MoveConfig.INSTANCE.peekDistance.get();
        return d == Dir.LEFT ? -distance : distance;
    }

    /** 当前生效偏移：每 tick 求解的安全值（服务端碰撞 / 命中用）。 */
    public double targetOffset(Player p) {
        if (dir(p) == Dir.NONE) return 0;
        return offsets(p).getOrDefault(p.getUUID(), 0.0);
    }

    /**
     * 渲染用偏移：直接返回 PeekAnimation 的平滑插值，不做实时检查。
     * 安全检查全部在 tick 中通过 smoothedLimit 完成，渲染层无帧间抖动。
     */
    public double smoothOffset(Player p, float partial) {
        if (!p.level().isClientSide) return targetOffset(p);
        return PeekAnimation.offset(p.getUUID(), partial);
    }

    public boolean canPeek(Player p) {
        var cfg = MoveConfig.INSTANCE;
        return passiveAllowed(p) && cfg.peekDistance.get() > 0
                && (!cfg.staminaEnabled.get() || cfg.staminaPeekCostPerTick.get() <= 0 || StaminaTracker.INSTANCE.get(p) > 0)
                && !ActionExclusivity.isAnyOtherActive(p, ActionExclusivity.Action.PEEK);
    }

    private boolean passiveAllowed(Player p) {
        return MoveConfig.INSTANCE.peekEnabled.get() && !p.isSpectator() && !p.isDeadOrDying()
                && !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isInWater() && !p.isInLava();
    }

    public boolean trySet(Player p, Dir d) {
        if (d == Dir.NONE) {
            stop(p);
            return true;
        }
        if (!canPeek(p)) return false;
        double safe = solveSafeOffset(p, desiredOffset(d));
        if (Math.abs(safe) < MIN_OFFSET) return false;
        dirs(p).put(p.getUUID(), d);
        offsets(p).put(p.getUUID(), safe);
        smoothedLimits(p).put(p.getUUID(), Math.abs(safe));
        return true;
    }

    public void applyRemoteState(Player p, Dir d) {
        if (!p.level().isClientSide || dir(p) == d) return;
        if (d == Dir.NONE) {
            stop(p);
        } else {
            clientDir.put(p.getUUID(), d);
            clientOffset.put(p.getUUID(), 0.0);
            clientSmoothedLimit.put(p.getUUID(), 0.0);
            ActionExclusivity.stopOthers(p, ActionExclusivity.Action.PEEK);
        }
    }

    public void tick(Player p) {
        Dir d = dir(p);
        boolean client = p.level().isClientSide;
        var cfg = MoveConfig.INSTANCE;

        if (d != Dir.NONE) {
            double next = solveSafeOffset(p, desiredOffset(d));
            offsets(p).put(p.getUUID(), next);

            // smoothedLimit：死区过滤二分浮点抖动；回缩立即跟随，扩张慢速平滑。
            double safeNow = Math.abs(next);
            Double prev = smoothedLimits(p).get(p.getUUID());
            double smoothed;
            if (prev == null) {
                smoothed = safeNow;
            } else {
                double diff = safeNow - prev;
                if (Math.abs(diff) < DEAD_ZONE) {
                    // 死区内不更新，过滤相邻 tick 的浮点抖动
                    smoothed = prev;
                } else if (diff < 0) {
                    // 回缩：立即跟随（防穿墙）
                    smoothed = prev + diff * SHRINK_FACTOR;
                } else {
                    // 扩张：慢速平滑（视觉舒适）
                    smoothed = prev + diff * EXPAND_FACTOR;
                }
            }
            smoothedLimits(p).put(p.getUUID(), smoothed);
        }

        // 客户端插值动画：target 用 smoothedLimit（已死区过滤），而非原始 targetOffset。
        if (client && (d != Dir.NONE || PeekAnimation.active(p.getUUID()))) {
            double animTarget = 0;
            if (d != Dir.NONE) {
                double raw = targetOffset(p);
                if (Math.abs(raw) > MIN_OFFSET) {
                    Double sl = smoothedLimits(p).get(p.getUUID());
                    animTarget = sl != null ? Math.signum(raw) * sl : raw;
                }
            }
            PeekAnimation.tick(p.getUUID(), animTarget, cfg.peekDistance.get(),
                    cfg.peekTransitionSeconds.get().floatValue() * 20F);
        }

        if (d == Dir.NONE || client && !SlideClientHelper.isLocalPlayer(p)) return;

        if (cfg.staminaEnabled.get() && cfg.staminaPeekCostPerTick.get() > 0) {
            if (Math.abs(targetOffset(p)) > MIN_OFFSET) {
                StaminaTracker.INSTANCE.consumeUpTo(p, cfg.staminaPeekCostPerTick.get());
                if (StaminaTracker.INSTANCE.get(p) <= 0) {
                    stopAndNotify(p, client);
                    return;
                }
            }
        }
        if (!passiveAllowed(p)) stopAndNotify(p, client);
    }

    private void stopAndNotify(Player p, boolean client) {
        stop(p);
        if (client) NetworkHandler.sendPeekSet(Dir.NONE);
        else NetworkHandler.broadcastPeekState(p, Dir.NONE);
    }

    /** 二分求解：返回 |offset| ≤ |desired| 的最大安全偏移，10 次二分精度 ≈ 0.003。 */
    private double solveSafeOffset(Player p, double desired) {
        if (Math.abs(desired) < 1.0E-4) return 0;
        if (safeAt(p, desired)) return desired;
        double sign = Math.signum(desired);
        double lo = 0, hi = Math.abs(desired);
        for (int i = 0; i < SOLVE_ITERATIONS; i++) {
            double mid = (lo + hi) * 0.5;
            if (safeAt(p, sign * mid)) lo = mid;
            else hi = mid;
        }
        return sign * lo;
    }

    private boolean safeAt(Player p, double offset) {
        if (Math.abs(offset) < 1.0E-4) return true;
        return new PeekGeometry(p, offset, p.yHeadRot).clear(p);
    }

    public void stop(Player p) {
        dirs(p).remove(p.getUUID());
        offsets(p).remove(p.getUUID());
        smoothedLimits(p).remove(p.getUUID());
    }

    public void forgetServer(UUID id) {
        serverDir.remove(id); serverOffset.remove(id); serverSmoothedLimit.remove(id);
    }
    public void forgetClient(UUID id) {
        clientDir.remove(id); clientOffset.remove(id); clientSmoothedLimit.remove(id);
        PeekAnimation.forget(id);
    }

    public static Vec3 rightVector(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.cos(r), 0, -Math.sin(r));
    }
    public static float bodyYaw(Player p, float partial) { return p.yBodyRotO + (p.yBodyRot - p.yBodyRotO) * partial; }
    public static float headYaw(Player p, float partial) { return p.yHeadRotO + (p.yHeadRot - p.yHeadRotO) * partial; }

    public Vec3 clippedCameraShift(Player p, Vec3 origin, double cameraOffset, float partial) {
        if (Math.abs(cameraOffset) <= 1.0E-4) return Vec3.ZERO;
        Vec3 shift = rightVector(p.level().isClientSide ? bodyYaw(p, partial) : p.yHeadRot).scale(cameraOffset);
        var hit = p.level().clip(new ClipContext(origin, origin.add(shift), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return shift;
        double allowed = origin.distanceTo(hit.getLocation()) - COLLISION_SKIN;
        return allowed <= 0 ? Vec3.ZERO : shift.normalize().scale(Math.min(allowed, shift.length()));
    }

    public boolean splitPose() { return MoveConfig.INSTANCE.peekSplitBody.get(); }
    public double waistHeight(Player p) { return PeekGeometry.waistHeight(p); }
    public static Vec3 pivotOf(AABB base) { return PeekGeometry.pivotOf(base); }
    public AABB baseBox(Player p) { return PeekGeometry.baseBox(p, targetOffset(p), p.yHeadRot); }
    public AABB baseBoxRender(Player p, float partial) { return PeekGeometry.baseBox(p, smoothOffset(p, partial), headYaw(p, partial)); }
    public double thetaRender(Player p, float partial) { return PeekGeometry.angle(smoothOffset(p, partial)); }
    public boolean containsImmediate(Player p, Vec3 point) { return PeekGeometry.current(p).contains(point); }
    public Optional<Vec3> clipImmediate(Player p, Vec3 start, Vec3 end, float inflate) {
        return PeekGeometry.current(p).clip(start, end, inflate);
    }
}