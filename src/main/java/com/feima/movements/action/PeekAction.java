package com.feima.movements.action;

import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 探头：整个玩家体积绕<b>脚底</b>竖直轴侧倾 θ。
 *
 * <p><b>方向切换的过渡</b>：所有方向变化统一使用 ease-out cubic 缓动
 * （起步快、收尾慢）。基准时长由 {@code peek.transitionSeconds} 定义。
 *
 * <p><b>统一横移</b>：碰撞箱、第三人称模型、第一/第三人称相机全部基于
 * {@code peek.distance} 同步横移。
 *
 * <p><b>撞墙检查</b>：{@link #isPoseClear} 检测目标方向的倾斜碰撞箱
 * （旋转后的 AABB 外接盒，即 F3+B 显示的白色线框）是否与世界方块重叠。
 * <ul>
 *   <li>{@link #trySet} 启动检查——空间不够拒绝探头；</li>
 *   <li>{@link #tick} 每 tick 检查——探头过程中撞墙停止探头 + 停止耐力消耗。</li>
 * </ul>
 *
 * <p><b>旋转方向说明</b>：{@link #boxAt} 的旋转矩阵方向必须与
 * {@code PeekHitboxRenderMixin}（白线渲染，用 JOML {@code Quaternionf}
 * 绕前轴旋转）以及 {@link #worldToLocal} / {@link #localToWorld}
 * （{@code PeekExplosionMixin} / {@code PeekProjectileMixin} 用）一致。
 * MC 左手系下 JOML 的右手系旋转与 CCW 数学矩阵是镜像的——因此
 * {@code boxAt} 内部需要对 {@code theta} 取反。若不取反，外接 AABB 会
 * 往探头<b>反方向</b>倾斜，`isPoseClear` 检测的是「反方向的假盒子」，
 * 白线内明明有方块也检测不到。
 */
public final class PeekAction {

    public static final PeekAction INSTANCE = new PeekAction();

    public enum Dir { NONE, LEFT, RIGHT }

    private static final double EPS = 1.0E-4;
    private static final double COLLISION_SKIN = 0.015D;

    // ---- 探头碰撞箱常量（与玩家原版碰撞箱一致）----
    private static final double HITBOX_WIDTH          = 0.6D;
    private static final double HITBOX_HEIGHT         = 1.8D;
    private static final double HITBOX_CROUCH_HEIGHT  = 1.5D;

    private final Map<UUID, Dir> serverDir = new ConcurrentHashMap<>();
    private final Map<UUID, Dir> clientDir = new ConcurrentHashMap<>();
    private final Map<UUID, AnimState> clientAnim = new ConcurrentHashMap<>();

    private PeekAction() {}

    private static final class AnimState {
        double prev;
        double cur;
        double start;
        double target;
        float  time;
        float  duration;
        boolean initialized;

        void begin(double newTarget, float newDuration) {
            this.start    = this.cur;
            this.time     = 0f;
            this.target   = newTarget;
            this.duration = newDuration;
        }
    }

    private Map<UUID, Dir> dirs(Player p) {
        return p.level().isClientSide ? clientDir : serverDir;
    }

    public Dir dir(Player p) {
        return dirs(p).getOrDefault(p.getUUID(), Dir.NONE);
    }

    public boolean isPeeking(Player p) {
        Dir d = dir(p);
        return d != null && d != Dir.NONE;
    }

    public boolean isPeekActive(Player p) {
        if (isPeeking(p)) return true;
        if (!p.level().isClientSide) return false;
        AnimState s = clientAnim.get(p.getUUID());
        if (s == null) return false;
        return Math.abs(s.cur) > EPS || Math.abs(s.prev) > EPS;
    }

    private double requestedOffset(Player p, Dir d) {
        if (d == null || d == Dir.NONE) return 0.0;
        double mag = MoveConfig.INSTANCE.peekDistance.get();
        return d == Dir.LEFT ? -mag : mag;
    }

    private double requestedOffset(Player p) {
        return requestedOffset(p, dir(p));
    }

    public double targetOffset(Player p) {
        return requestedOffset(p);
    }

    public static Vec3 rightVector(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.cos(r), 0.0, -Math.sin(r));
    }

    public static float bodyYaw(Player p, float partial) {
        return p.yBodyRotO + (p.yBodyRot - p.yBodyRotO) * partial;
    }

    public AABB baseBoxAt(Player p, double signedOffset) {
        AABB bb = p.getBoundingBox();
        double width  = HITBOX_WIDTH;
        double height = p.isCrouching() ? HITBOX_CROUCH_HEIGHT : HITBOX_HEIGHT;

        double cx = (bb.minX + bb.maxX) * 0.5;
        double cz = (bb.minZ + bb.maxZ) * 0.5;

        if (Math.abs(signedOffset) > EPS) {
            double rad = Math.toRadians(p.yBodyRot);
            cx += -Math.cos(rad) * signedOffset;
            cz += -Math.sin(rad) * signedOffset;
        }

        double halfW = width * 0.5;
        return new AABB(cx - halfW, bb.minY, cz - halfW, cx + halfW, bb.minY + height, cz + halfW);
    }

    public AABB baseBox(Player p) {
        return baseBoxAt(p, targetOffset(p));
    }

    public AABB baseBoxRender(Player p, float partial) {
        return baseBoxAt(p, smoothOffset(p, partial));
    }

    public static Vec3 pivotOf(AABB base) {
        return new Vec3((base.minX + base.maxX) * 0.5, base.minY, (base.minZ + base.maxZ) * 0.5);
    }

    public Vec3 pivot(Player p) { return pivotOf(baseBox(p)); }
    public Vec3 pivotRender(Player p, float partial) { return pivotOf(baseBoxRender(p, partial)); }

    public double thetaFor(Player p, double offset) {
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0.0 || Math.abs(offset) < EPS) return 0.0;
        return Math.toRadians((offset / max) * MoveConfig.INSTANCE.peekAngleThirdPerson.get());
    }

    public double thetaImmediate(Player p) { return thetaFor(p, targetOffset(p)); }
    public double thetaRender(Player p, float partial) { return thetaFor(p, smoothOffset(p, partial)); }

    public Vec3 worldToLocal(Player p, Vec3 w, float bodyYaw, double theta) {
        Vec3 pv = pivot(p);
        Vec3 d = w.subtract(pv);
        double rad = Math.toRadians(bodyYaw);
        double rX = -Math.cos(rad), rZ = -Math.sin(rad);
        double fX = -Math.sin(rad), fZ = Math.cos(rad);
        double xr = d.x * rX + d.z * rZ;
        double zf = d.x * fX + d.z * fZ;
        double cosT = Math.cos(theta), sinT = Math.sin(theta);
        return new Vec3(xr * cosT - d.y * sinT, xr * sinT + d.y * cosT, zf);
    }

    public Vec3 localToWorld(Player p, Vec3 l, float bodyYaw, double theta) {
        double cosT = Math.cos(theta), sinT = Math.sin(theta);
        double xr = l.x * cosT + l.y * sinT;
        double yu = -l.x * sinT + l.y * cosT;
        double rad = Math.toRadians(bodyYaw);
        double rX = -Math.cos(rad), rZ = -Math.sin(rad);
        double fX = -Math.sin(rad), fZ = Math.cos(rad);
        Vec3 pv = pivot(p);
        return new Vec3(pv.x + xr * rX + l.z * fX, pv.y + yu, pv.z + xr * rZ + l.z * fZ);
    }

    public boolean containsImmediate(Player p, Vec3 w) {
        Vec3 pv = pivot(p);
        AABB localBox = baseBox(p).move(-pv.x, -pv.y, -pv.z);
        return localBox.contains(worldToLocal(p, w, p.yBodyRot, thetaImmediate(p)));
    }

    public Optional<Vec3> clipImmediate(Player p, Vec3 start, Vec3 end, float inflate) {
        Vec3 pv = pivot(p);
        AABB localBox = baseBox(p).move(-pv.x, -pv.y, -pv.z);
        if (inflate > 0.0F) localBox = localBox.inflate(inflate);

        Optional<Vec3> hl = localBox.clip(
                worldToLocal(p, start, p.yBodyRot, thetaImmediate(p)),
                worldToLocal(p, end, p.yBodyRot, thetaImmediate(p))
        );
        return hl.map(vec3 -> localToWorld(p, vec3, p.yBodyRot, thetaImmediate(p)));
    }

    public AABB boxAt(Player p, float bodyYaw, double offset) {
        AABB base = baseBoxAt(p, offset);
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0.0 || Math.abs(offset) < EPS) return base;

        double halfW = (base.maxX - base.minX) * 0.5;
        double h     = base.maxY - base.minY;
        double pvX = (base.minX + base.maxX) * 0.5;
        double pvZ = (base.minZ + base.maxZ) * 0.5;

        // 取反 theta：与 PeekHitboxRenderMixin（JOML 右手系绕前向量旋转）
        // 以及 worldToLocal / localToWorld 的旋转方向保持一致。
        // 若不取反，外接 AABB 会往探头反方向倾斜——isPoseClear 检测的是
        // 「反方向的假盒子」，白线内明明有方块也检测不到（用户观察到的 bug）。
        double theta = -Math.toRadians((offset / max) * MoveConfig.INSTANCE.peekAngleThirdPerson.get());
        double rad = Math.toRadians(bodyYaw);
        double rX = -Math.cos(rad), rZ = -Math.sin(rad);
        double fX = -Math.sin(rad), fZ = Math.cos(rad);
        double cosT = Math.cos(theta), sinT = Math.sin(theta);

        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;

        for (int sx = -1; sx <= 1; sx += 2) {
            double xr = sx * halfW;
            for (int sy = 0; sy <= 1; sy++) {
                double yu = sy * h;
                for (int sz = -1; sz <= 1; sz += 2) {
                    double zf = sz * halfW;
                    double xr2 = xr * cosT - yu * sinT;
                    double yu2 = xr * sinT + yu * cosT;
                    double wx = pvX + xr2 * rX + zf * fX;
                    double wy = base.minY + yu2;
                    double wz = pvZ + xr2 * rZ + zf * fZ;
                    minX = Math.min(minX, wx); maxX = Math.max(maxX, wx);
                    minY = Math.min(minY, wy); maxY = Math.max(maxY, wy);
                    minZ = Math.min(minZ, wz); maxZ = Math.max(maxZ, wz);
                }
            }
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public AABB box(Player p, float partial) {
        return boxAt(p, bodyYaw(p, partial), smoothOffset(p, partial));
    }

    /**
     * 目标方向的倾斜碰撞箱是否无方块阻挡。
     *
     * <p>检测的是 F3+B 显示的白色斜线框（旋转后的 AABB 外接盒）是否与
     * 世界碰撞体重叠。用于：
     * <ul>
     *   <li>{@link #trySet} 启动检查——空间不够拒绝探头；</li>
     *   <li>{@link #tick} 每 tick 检查——探头过程中撞墙停止探头。</li>
     * </ul>
     *
     * <p>脚底平面以下的旋转延伸会被截断到 {@code base.minY}，避免地面
     * 方块误触发；头顶不截断（撞天花板时停止合理）。
     */
    private boolean isPoseClear(Player p, Dir d) {
        double offset = requestedOffset(p, d);
        if (Math.abs(offset) <= EPS) return true;

        AABB rotated = boxAt(p, p.yBodyRot, offset);
        AABB base = baseBoxAt(p, offset);

        double minY = Math.max(rotated.minY, base.minY);
        if (rotated.maxY <= minY) return true;

        AABB collisionBox = new AABB(
                rotated.minX, minY, rotated.minZ,
                rotated.maxX, rotated.maxY, rotated.maxZ
        );
        return p.level().noCollision(p, collisionBox);
    }

    public Vec3 clippedCameraShift(Player p, Vec3 origin, double cameraOffset, float partial) {
        if (Math.abs(cameraOffset) <= EPS) return Vec3.ZERO;

        Vec3 shift = rightVector(bodyYaw(p, partial)).scale(cameraOffset);
        Vec3 end = origin.add(shift);
        var hit = p.level().clip(new ClipContext(
                origin,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                p
        ));

        if (hit.getType() != HitResult.Type.BLOCK) return shift;

        double allowedDistance = origin.distanceTo(hit.getLocation()) - COLLISION_SKIN;
        if (allowedDistance <= 0.0D) return Vec3.ZERO;
        return shift.normalize().scale(Math.min(allowedDistance, shift.length()));
    }

    public double smoothOffset(Player p, float partial) {
        if (!p.level().isClientSide) {
            return targetOffset(p);
        }
        AnimState s = clientAnim.get(p.getUUID());
        if (s == null) return 0.0;
        return Mth.lerp(partial, s.prev, s.cur);
    }

    public void tick(Player player) {
        if (player.level().isClientSide) tickClientAnim(player);
        if (!isPeeking(player)) return;

        boolean isStaminaOwner = !player.level().isClientSide || SlideClientHelper.isLocalPlayer(player);
        if (!isStaminaOwner) return;

        // 探头过程中每 tick 检查倾斜碰撞箱是否进墙。
        // 有方块阻挡 → 停止探头（停止耐力消耗 + 广播 NONE）。
        if (!isPoseClear(player, dir(player))) {
            stop(player);
            if (player.level().isClientSide) NetworkHandler.sendPeekSet(Dir.NONE);
            else NetworkHandler.broadcastPeekState(player, Dir.NONE);
            return;
        }

        boolean staminaExhausted = false;
        if (MoveConfig.INSTANCE.staminaEnabled.get()) {
            double perTick = MoveConfig.INSTANCE.staminaPeekCostPerTick.get();
            if (perTick > 0.0D) {
                StaminaTracker.INSTANCE.consumeUpTo(player, perTick);
                if (StaminaTracker.INSTANCE.get(player) <= 0.0D) staminaExhausted = true;
            }
        }

        if (!staminaExhausted && passiveAllowed(player)) return;

        stop(player);
        if (player.level().isClientSide) NetworkHandler.sendPeekSet(Dir.NONE);
        else NetworkHandler.broadcastPeekState(player, Dir.NONE);
    }

    private void tickClientAnim(Player player) {
        UUID id = player.getUUID();
        AnimState s = clientAnim.computeIfAbsent(id, k -> new AnimState());

        double target = targetOffset(player);

        s.prev = s.cur;

        if (!s.initialized) {
            s.prev = 0.0;
            s.cur = 0.0;
            s.start = 0.0;
            s.target = target;
            s.time = 0f;
            s.duration = MoveConfig.INSTANCE.peekTransitionSeconds.get().floatValue() * 20f;
            s.initialized = true;
        }

        if (Math.abs(target - s.target) > EPS) {
            double maxDist = MoveConfig.INSTANCE.peekDistance.get();
            if (maxDist <= 0.0) {
                s.begin(target, 0f);
            } else {
                double actualDistance = Math.abs(target - s.cur);
                float baseTicks = MoveConfig.INSTANCE.peekTransitionSeconds.get().floatValue() * 20f;
                float dur = (float) (baseTicks * (actualDistance / maxDist));

                boolean isReversing = (s.target * target < 0);
                if (isReversing) {
                    dur *= 0.85f;
                }

                s.begin(target, dur);
            }
        }

        float durationTicks = s.duration;

        if (durationTicks <= 0f) {
            s.cur = target;
            s.time = 0f;
            s.target = target;
            return;
        }

        if (s.time >= durationTicks) {
            s.cur = target;
            return;
        }

        s.time += 1f;
        float t = Math.min(s.time / durationTicks, 1f);
        float eased = 1f - (float) Math.pow(1.0 - t, 3.0);
        s.cur = s.start + (target - s.start) * eased;
    }

    public boolean canPeek(Player p) {
        if (!passiveAllowed(p)) return false;
        if (MoveConfig.INSTANCE.peekDistance.get() <= 0.0D) return false;
        if (!hasStaminaToPeek(p)) return false;
        return !ActionExclusivity.isAnyOtherActive(p, ActionExclusivity.Action.PEEK);
    }

    private boolean hasStaminaToPeek(Player p) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return true;
        double perTick = MoveConfig.INSTANCE.staminaPeekCostPerTick.get();
        if (perTick <= 0.0D) return true;
        return StaminaTracker.INSTANCE.get(p) > 0.0D;
    }

    private boolean passiveAllowed(Player p) {
        if (!MoveConfig.INSTANCE.peekEnabled.get()) return false;
        if (p.isSpectator() || p.isDeadOrDying()) return false;
        if (p.isPassenger() || p.isSleeping() || p.isFallFlying()) return false;
        if (p.isInWater() || p.isInLava()) return false;
        return true;
    }

    public boolean trySet(Player p, Dir d) {
        if (d != Dir.NONE) {
            if (!canPeek(p)) return false;
            if (!isPoseClear(p, d)) return false;
        }
        if (dir(p) == d) return true;
        dirs(p).put(p.getUUID(), d);
        return true;
    }

    public void applyRemoteState(Player player, Dir dir) {
        if (!player.level().isClientSide) return;
        UUID id = player.getUUID();
        if (dirs(player).getOrDefault(id, Dir.NONE) == dir) return;
        dirs(player).put(id, dir);
        if (dir != Dir.NONE) ActionExclusivity.stopOthers(player, ActionExclusivity.Action.PEEK);
    }

    public void stop(Player p) { dirs(p).put(p.getUUID(), Dir.NONE); }

    public void forget(UUID id) {
        serverDir.remove(id);
        clientDir.remove(id);
        clientAnim.remove(id);
    }
}