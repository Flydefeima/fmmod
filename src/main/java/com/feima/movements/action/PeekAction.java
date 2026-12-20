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

public final class PeekAction {

    public static final PeekAction INSTANCE = new PeekAction();

    public enum Dir { NONE, LEFT, RIGHT }

    private static final double EPS = 1.0E-4;
    private static final double COLLISION_SKIN = 0.015D;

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

    public static float headYaw(Player p, float partial) {
        return p.yHeadRotO + (p.yHeadRot - p.yHeadRotO) * partial;
    }

    private AABB baseBoxAt(Player p, double signedOffset, float yaw) {
        AABB bb = p.getBoundingBox();
        double width  = HITBOX_WIDTH;
        double height = p.isCrouching() ? HITBOX_CROUCH_HEIGHT : HITBOX_HEIGHT;

        double cx = (bb.minX + bb.maxX) * 0.5;
        double cz = (bb.minZ + bb.maxZ) * 0.5;

        if (Math.abs(signedOffset) > EPS) {
            double rad = Math.toRadians(yaw);
            cx += -Math.cos(rad) * signedOffset;
            cz += -Math.sin(rad) * signedOffset;
        }

        double halfW = width * 0.5;
        return new AABB(cx - halfW, bb.minY, cz - halfW, cx + halfW, bb.minY + height, cz + halfW);
    }

    public AABB baseBoxAt(Player p, double signedOffset) {
        return baseBoxAt(p, signedOffset, p.yHeadRot);
    }

    public AABB baseBox(Player p) {
        return baseBoxAt(p, targetOffset(p), p.yHeadRot);
    }

    public AABB baseBoxRender(Player p, float partial) {
        return baseBoxAt(p, smoothOffset(p, partial), headYaw(p, partial));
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

    public boolean splitPose() {
        return MoveConfig.INSTANCE.peekSplitBody.get();
    }

    public double waistHeight(Player p) {
        return p.isCrouching() ? 0.6D : 0.75D;
    }

    private static AABB union(AABB a, AABB b) {
        return new AABB(
                Math.min(a.minX, b.minX), Math.min(a.minY, b.minY), Math.min(a.minZ, b.minZ),
                Math.max(a.maxX, b.maxX), Math.max(a.maxY, b.maxY), Math.max(a.maxZ, b.maxZ)
        );
    }

    private static AABB rotatedBox(
            Vec3 pivot, double halfW, double height,
            float bodyYaw, double theta
    ) {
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
                double yu = sy * height;
                for (int sz = -1; sz <= 1; sz += 2) {
                    double zf = sz * halfW;
                    double xr2 = xr * cosT - yu * sinT;
                    double yu2 = xr * sinT + yu * cosT;
                    double wx = pivot.x + xr2 * rX + zf * fX;
                    double wy = pivot.y + yu2;
                    double wz = pivot.z + xr2 * rZ + zf * fZ;

                    minX = Math.min(minX, wx);
                    maxX = Math.max(maxX, wx);
                    minY = Math.min(minY, wy);
                    maxY = Math.max(maxY, wy);
                    minZ = Math.min(minZ, wz);
                    maxZ = Math.max(maxZ, wz);
                }
            }
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * 下半身碰撞箱恢复为完整腰高，不再裁剪。
     * 上半身旋转后的外接盒可能在腰部附近与下半身盒重叠，命中判定只结算一次。
     */
    private AABB lowerFromBase(Player p, AABB base) {
        double waistY = Math.min(base.maxY, base.minY + waistHeight(p));
        return new AABB(
                base.minX, base.minY, base.minZ,
                base.maxX, waistY, base.maxZ
        );
    }

    public AABB lowerBoxAt(Player p, double signedOffset) {
        return lowerFromBase(p, baseBoxAt(p, signedOffset, p.yHeadRot));
    }

    public AABB upperBoxAt(Player p, float yaw, double signedOffset) {
        AABB base = baseBoxAt(p, signedOffset, yaw);
        double waistY = Math.min(base.maxY, base.minY + waistHeight(p));
        double h = base.maxY - waistY;
        double halfW = (base.maxX - base.minX) * 0.5;

        double cx = (base.minX + base.maxX) * 0.5;
        double cz = (base.minZ + base.maxZ) * 0.5;

        if (h <= EPS) {
            return new AABB(cx - halfW, waistY, cz - halfW, cx + halfW, waistY, cz + halfW);
        }

        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0.0 || Math.abs(signedOffset) < EPS) {
            return new AABB(cx - halfW, waistY, cz - halfW, cx + halfW, waistY + h, cz + halfW);
        }

        double theta = -Math.toRadians(
                (signedOffset / max) * MoveConfig.INSTANCE.peekAngleThirdPerson.get()
        );
        return rotatedBox(
                new Vec3(cx, waistY, cz),
                halfW, h, yaw, theta
        );
    }

    public AABB lowerBox(Player p) {
        return lowerBoxAt(p, targetOffset(p));
    }

    public AABB upperBox(Player p) {
        return upperBoxAt(p, p.yHeadRot, targetOffset(p));
    }

    public AABB lowerBoxRender(Player p, float partial) {
        return lowerFromBase(p, baseBoxRender(p, partial));
    }

    public AABB upperBoxRender(Player p, float partial) {
        return upperBoxAt(p, headYaw(p, partial), smoothOffset(p, partial));
    }

    public AABB splitUnionBox(Player p) {
        return union(lowerBox(p), upperBox(p));
    }

    public Vec3 waistPivot(Player p) {
        AABB base = baseBox(p);
        double waistY = Math.min(base.maxY, base.minY + waistHeight(p));
        return new Vec3(
                (base.minX + base.maxX) * 0.5,
                waistY,
                (base.minZ + base.maxZ) * 0.5
        );
    }

    public Vec3 waistPivotRender(Player p, float partial) {
        AABB base = baseBoxRender(p, partial);
        double waistY = Math.min(base.maxY, base.minY + waistHeight(p));
        return new Vec3(
                (base.minX + base.maxX) * 0.5,
                waistY,
                (base.minZ + base.maxZ) * 0.5
        );
    }

    public AABB upperLocalBox(Player p) {
        double total = p.isCrouching() ? HITBOX_CROUCH_HEIGHT : HITBOX_HEIGHT;
        double h = total - waistHeight(p);
        double halfW = HITBOX_WIDTH * 0.5;
        return new AABB(-halfW, 0.0, -halfW, halfW, h, halfW);
    }

    public Vec3 worldToLocalAround(Vec3 pivot, Vec3 w, float bodyYaw, double theta) {
        Vec3 d = w.subtract(pivot);
        double rad = Math.toRadians(bodyYaw);
        double rX = -Math.cos(rad), rZ = -Math.sin(rad);
        double fX = -Math.sin(rad), fZ = Math.cos(rad);
        double xr = d.x * rX + d.z * rZ;
        double zf = d.x * fX + d.z * fZ;
        double cosT = Math.cos(theta), sinT = Math.sin(theta);
        return new Vec3(
                xr * cosT - d.y * sinT,
                xr * sinT + d.y * cosT,
                zf
        );
    }

    public Vec3 localToWorldAround(Vec3 pivot, Vec3 l, float bodyYaw, double theta) {
        double cosT = Math.cos(theta), sinT = Math.sin(theta);
        double xr = l.x * cosT + l.y * sinT;
        double yu = -l.x * sinT + l.y * cosT;

        double rad = Math.toRadians(bodyYaw);
        double rX = -Math.cos(rad), rZ = -Math.sin(rad);
        double fX = -Math.sin(rad), fZ = Math.cos(rad);

        return new Vec3(
                pivot.x + xr * rX + l.z * fX,
                pivot.y + yu,
                pivot.z + xr * rZ + l.z * fZ
        );
    }

    public AABB boxAt(Player p, float yaw, double offset) {
        if (splitPose()) {
            AABB base = baseBoxAt(p, offset, yaw);
            return union(
                    lowerFromBase(p, base),
                    upperBoxAt(p, yaw, offset)
            );
        }

        AABB base = baseBoxAt(p, offset, yaw);
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0.0 || Math.abs(offset) < EPS) return base;

        double halfW = (base.maxX - base.minX) * 0.5;
        double h     = base.maxY - base.minY;
        double pvX = (base.minX + base.maxX) * 0.5;
        double pvZ = (base.minZ + base.maxZ) * 0.5;

        double theta = -Math.toRadians(
                (offset / max) * MoveConfig.INSTANCE.peekAngleThirdPerson.get()
        );
        return rotatedBox(
                new Vec3(pvX, base.minY, pvZ),
                halfW, h, yaw, theta
        );
    }

    public AABB box(Player p, float partial) {
        if (splitPose()) {
            return union(
                    lowerBoxRender(p, partial),
                    upperBoxRender(p, partial)
            );
        }
        return boxAt(p, bodyYaw(p, partial), smoothOffset(p, partial));
    }

    // ---- 上下半身判定（重叠部分只算一次）----
    public boolean containsLower(Player p, Vec3 w) {
        return lowerBox(p).contains(w);
    }

    public boolean containsUpper(Player p, Vec3 w) {
        Vec3 wp = waistPivot(p);
        Vec3 l = worldToLocalAround(wp, w, p.yHeadRot, thetaImmediate(p));
        return upperLocalBox(p).contains(l);
    }

    public boolean containsSplit(Player p, Vec3 w) {
        return containsLower(p, w) || containsUpper(p, w);
    }

    public boolean containsImmediate(Player p, Vec3 w) {
        if (splitPose()) {
            return containsSplit(p, w);
        }

        Vec3 pv = pivot(p);
        AABB localBox = baseBox(p).move(-pv.x, -pv.y, -pv.z);
        return localBox.contains(worldToLocal(p, w, p.yHeadRot, thetaImmediate(p)));
    }

    public Optional<Vec3> clipImmediate(Player p, Vec3 start, Vec3 end, float inflate) {
        if (splitPose()) {
            // 分别求上下盒命中点，但最终只返回最近的一个，避免重叠区重复命中。
            Optional<Vec3> lowerHit = lowerBox(p).inflate(inflate).clip(start, end);

            Vec3 wp = waistPivot(p);
            double theta = thetaImmediate(p);
            AABB local = upperLocalBox(p).inflate(inflate);

            Optional<Vec3> upperLocalHit = local.clip(
                    worldToLocalAround(wp, start, p.yHeadRot, theta),
                    worldToLocalAround(wp, end, p.yHeadRot, theta)
            );
            Optional<Vec3> upperHit = upperLocalHit.map(v ->
                    localToWorldAround(wp, v, p.yHeadRot, theta)
            );

            Vec3 best = null;
            if (lowerHit.isPresent()) best = lowerHit.get();
            if (upperHit.isPresent()) {
                if (best == null
                        || start.distanceToSqr(upperHit.get()) < start.distanceToSqr(best)) {
                    best = upperHit.get();
                }
            }
            return Optional.ofNullable(best);
        }

        Vec3 pv = pivot(p);
        AABB localBox = baseBox(p).move(-pv.x, -pv.y, -pv.z);
        if (inflate > 0.0F) localBox = localBox.inflate(inflate);

        Optional<Vec3> hl = localBox.clip(
                worldToLocal(p, start, p.yHeadRot, thetaImmediate(p)),
                worldToLocal(p, end, p.yHeadRot, thetaImmediate(p))
        );
        return hl.map(vec3 -> localToWorld(p, vec3, p.yHeadRot, thetaImmediate(p)));
    }

    private boolean isPoseClear(Player p, Dir d) {
        double offset = requestedOffset(p, d);
        if (Math.abs(offset) <= EPS) return true;

        if (splitPose()) {
            AABB lower = lowerBoxAt(p, offset);
            AABB upper = upperBoxAt(p, p.yHeadRot, offset);
            AABB base = baseBoxAt(p, offset, p.yHeadRot);

            if (upper.maxY > Math.max(upper.minY, base.minY)) {
                double minY = Math.max(upper.minY, base.minY);
                AABB upperCollision = new AABB(
                        upper.minX, minY, upper.minZ,
                        upper.maxX, upper.maxY, upper.maxZ
                );
                if (!p.level().noCollision(p, upperCollision)) return false;
            }

            if (lower.maxY > lower.minY && !p.level().noCollision(p, lower)) {
                return false;
            }
            return true;
        }

        AABB rotated = boxAt(p, p.yHeadRot, offset);
        AABB base = baseBoxAt(p, offset, p.yHeadRot);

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