package com.feima.movements.action;

import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 飞扑：按趴下键触发（地面 / 空中均可）。
 *
 * <p><b>地面飞扑 vs 空中飞扑</b>：启动前用两个探测综合判断玩家所处环境：
 * <ol>
 *   <li><b>3×3 水平探测</b>（深度 1）：脚下大面积贴地 → 地面飞扑。</li>
 *   <li><b>低空探测</b>（仅 {@code !onGround()} 时生效，深度 3）：玩家在
 *       空中但离地 ≤ 3 → 地面飞扑。</li>
 * </ol>
 * 都不满足 → 空中飞扑。
 *
 * <p><b>两种飞扑的行为差异</b>（按 {@code State.groundDive} 切换，可动态变更）：
 * <ul>
 *   <li><b>地面飞扑</b>：上抛 {@code diveUpBoost}；水平衰减用
 *       {@code diveFriction}（每 tick 保留比例）；下落物理完全原版；
 *       疾跑检查按 {@code diveRequireSprint}；落地按
 *       {@code diveConvertToProneOnLand} 配置决定是否转 prone。</li>
 *   <li><b>空中飞扑</b>：上抛区分（保留上升 / 夹紧到 maxFall）；水平衰减用
 *       {@code diveAirDecay}（每秒衰减比例）；下落速度限制在
 *       {@code diveMaxFallSpeed}；<b>不检查疾跑</b>；落地<b>立即速度归零
 *       并恢复站立</b>（不受 {@code diveConvertToProneOnLand} 影响）；
 *       手臂不摆动。</li>
 * </ul>
 *
 * <p><b>低空触发的特殊性</b>：{@code State.lowAltitudeTriggered=true} 时
 * 动态重探测跳过（避免上弹把玩家推出低空区导致误切空中飞扑）。
 *
 * <p><b>动态重探测（地面 → 空中单向切换）</b>：普通地面飞扑（3×3 探测
 * 命中，{@code lowAltitudeTriggered=false}）才会动态切换。
 *
 * <p><b>耐力</b>：启动时若耐力不足 {@code stamina.dive.costOnStart}
 * 直接拒绝；启动时一次性扣除。期间每 tick 扣除
 * {@code stamina.dive.costPerTick}，但<b>不因中途耗尽而中断</b>。
 *
 * <p><b>客户端预测回滚</b>：{@code commitStart} 会保存速度与疾跑状态
 * 快照。若服务端拒绝本地预测（通常是耐力同步偏差），客户端用快照
 * 回滚副作用，避免「飞出去一小段但无动画」。
 */
public final class DiveAction {

    public static final DiveAction INSTANCE = new DiveAction();

    // ============================================================
    // 探测参数（硬编码）
    // ============================================================
    private static final int GROUND_PROBE_RADIUS = 1;
    private static final double GROUND_PROBE_DEPTH = 1.0D;
    private static final int GROUND_MIN_HITS = 4;
    private static final double LOW_ALTITUDE_THRESHOLD = 3.0D;

    private final Map<UUID, State> serverStates = new ConcurrentHashMap<>();
    private final Map<UUID, State> clientStates = new ConcurrentHashMap<>();

    private DiveAction() {}

    private Map<UUID, State> states(Player p) {
        return p.level().isClientSide ? clientStates : serverStates;
    }

    public boolean isDiving(Player player) {
        return states(player).containsKey(player.getUUID());
    }

    /**
     * 是否处于<b>地面飞扑</b>状态（3×3 探测命中或低空探测命中）。
     */
    public boolean isGroundDiving(Player player) {
        State s = states(player).get(player.getUUID());
        return s != null && s.groundDive;
    }

    /**
     * 是否处于<b>空中飞扑</b>状态（判定为空中，或地面飞扑飞出平台后动态切换）。
     */
    public boolean isAirDiving(Player player) {
        State s = states(player).get(player.getUUID());
        return s != null && !s.groundDive;
    }

    // ============================================================
    // 启动
    // ============================================================
    public boolean tryStart(Player player) {
        if (player.level().isClientSide) return false;
        if (serverStates.containsKey(player.getUUID())) return false;
        if (!canDive(player)) return false;
        commitStart(player);
        return true;
    }

    public boolean tryStartClient(Player player) {
        if (!player.level().isClientSide) return false;
        if (clientStates.containsKey(player.getUUID())) return false;
        if (!canDive(player)) return false;
        commitStart(player);
        return true;
    }

    /**
     * 飞扑启动门槛检查。
     *
     * <p><b>疾跑检查按地面/空中区分</b>：地面飞扑按 {@code diveRequireSprint}
     * 配置检查疾跑；<b>空中飞扑不检查疾跑</b>。
     */
    public boolean canDive(Player player) {
        if (!passiveAllowed(player)) return false;
        if (ActionExclusivity.isAnyOtherActive(player, ActionExclusivity.Action.DIVE)) {
            return false;
        }

        boolean isGround = isGroundDive(player);

        // 地面飞扑按配置检查疾跑；空中飞扑不检查
        if (isGround && MoveConfig.INSTANCE.diveRequireSprint.get() && !player.isSprinting()) {
            return false;
        }

        if (!StaminaTracker.INSTANCE.hasEnough(player,
                MoveConfig.INSTANCE.staminaDiveCostOnStart.get())) {
            return false;
        }

        return true;
    }

    private boolean passiveAllowed(Player player) {
        if (!MoveConfig.INSTANCE.proneEnabled.get()) return false;
        if (!MoveConfig.INSTANCE.diveEnabled.get()) return false;
        if (player.isSpectator() || player.isDeadOrDying()) return false;
        if (player.isPassenger() || player.isSleeping() || player.isFallFlying()) return false;
        if (player.isInWater() || player.isInLava()) return false;
        return true;
    }

    /**
     * 综合探测，判断是否为地面飞扑。
     */
    private boolean isGroundDive(Player player) {
        Level level = player.level();
        double baseY = player.getY() + 0.01D;

        // ---- 条件 1：3×3 水平探测（深度 1 格）----
        int hits = 0;
        int r = GROUND_PROBE_RADIUS;

        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double x = player.getX() + dx;
                double z = player.getZ() + dz;
                Vec3 start = new Vec3(x, baseY, z);
                Vec3 end = new Vec3(x, baseY - GROUND_PROBE_DEPTH, z);

                ClipContext ctx = new ClipContext(start, end,
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
                BlockHitResult hit = level.clip(ctx);

                if (hit.getType() != HitResult.Type.MISS) {
                    hits++;
                }
            }
        }
        if (hits >= GROUND_MIN_HITS) return true;

        // ---- 条件 2：低空探测（仅 !onGround）----
        if (player.onGround()) return false;

        Vec3 start = new Vec3(player.getX(), baseY, player.getZ());
        Vec3 end = new Vec3(player.getX(), baseY - LOW_ALTITUDE_THRESHOLD, player.getZ());
        ClipContext ctx = new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
        BlockHitResult hit = level.clip(ctx);

        if (hit.getType() != HitResult.Type.MISS) {
            double distance = baseY - hit.getLocation().y;
            return distance <= LOW_ALTITUDE_THRESHOLD;
        }

        return false;
    }

    private void commitStart(Player player) {
        float yaw = player.getYRot();
        Vec3 dir = yawToHorizontal(yaw);
        double hSpeed = MoveConfig.INSTANCE.diveHorizontalSpeed.get();

        // 探测：地面飞扑 or 空中飞扑
        boolean isGround = isGroundDive(player);
        // 低空触发标志：isGround=true 但玩家不在实地上（低空探测命中路径）
        boolean lowAltitude = isGround && !player.onGround();

        // 保存快照，供客户端 reject 回滚使用
        Vec3 preMotion = player.getDeltaMovement();
        boolean preSprinting = player.isSprinting();

        // 地面飞扑：上弹；空中飞扑：只在超过 maxFallSpeed 时夹紧，不放大
        double newY;
        if (isGround) {
            newY = MoveConfig.INSTANCE.diveUpBoost.get();
        } else {
            double maxFall = MoveConfig.INSTANCE.diveMaxFallSpeed.get();
            newY = Math.max(preMotion.y, -maxFall);
        }

        player.setDeltaMovement(dir.x * hSpeed, newY, dir.z * hSpeed);
        player.setSprinting(false);
        player.hasImpulse = true;

        StaminaTracker.INSTANCE.consumeUpTo(player,
                MoveConfig.INSTANCE.staminaDiveCostOnStart.get());

        states(player).put(player.getUUID(),
                new State(dir, hSpeed, isGround, preMotion, preSprinting,
                          !player.onGround(), lowAltitude));

        if (!player.level().isClientSide) {
            NetworkHandler.broadcastDiveState(player, true);
        }
        player.refreshDimensions();
    }

    // ============================================================
    // Tick
    // ============================================================
    public void tick(Player player) {
        if (player.level().isClientSide && !SlideClientHelper.isLocalPlayer(player)) {
            return;
        }

        State s = states(player).get(player.getUUID());
        if (s == null) return;

        s.ticks++;

        if (!passiveAllowed(player)) {
            finishDive(player);
            return;
        }

        // ---- 追踪玩家是否离过地 ----
        if (!player.onGround()) {
            s.hasLeftGround = true;
        }

        // ---- 动态重探测：地面 → 空中单向切换 ----
        // 低空触发时跳过（避免上弹把玩家推出低空区导致误切换）
        if (s.groundDive && !s.lowAltitudeTriggered && !isGroundDive(player)) {
            s.groundDive = false;
        }

        // ---- 低空触发落地：立即结束 ----
        if (s.lowAltitudeTriggered && s.hasLeftGround && player.onGround()) {
            finishDive(player);
            return;
        }

        // ---- 空中飞扑落地：必须曾经离地 ----
        if (!s.groundDive && s.hasLeftGround && player.onGround()) {
            finishDive(player);
            return;
        }

        // 每 tick 扣耐力，但不再因此中断飞扑
        if (MoveConfig.INSTANCE.staminaEnabled.get()) {
            double perTick = MoveConfig.INSTANCE.staminaDiveCostPerTick.get();
            if (perTick > 0.0D) {
                StaminaTracker.INSTANCE.consumeUpTo(player, perTick);
            }
        }

        // 水平碰撞打断只在落地时生效。空中撞墙不打断飞扑。
        if (player.onGround() && player.horizontalCollision && s.ticks > 2) {
            finishDive(player);
            return;
        }

        Vec3 motion = player.getDeltaMovement();

        // ---- 空中飞扑：延缓下降（maxFallSpeed 只在空中飞扑生效）----
        double newY = motion.y;
        if (!s.groundDive) {
            double maxFall = MoveConfig.INSTANCE.diveMaxFallSpeed.get();
            if (newY < -maxFall) {
                newY = -maxFall;
            }
        }

        player.setDeltaMovement(
                s.direction.x * s.horizontalSpeed,
                newY,
                s.direction.z * s.horizontalSpeed
        );

        // ---- 水平速度衰减：按 groundDive 判定 ----
        // 地面飞扑：diveFriction（每 tick 保留比例）
        // 空中飞扑：diveAirDecay（每秒衰减比例）→ 换算成每 tick 乘数
        if (s.groundDive) {
            s.horizontalSpeed *= MoveConfig.INSTANCE.diveFriction.get();
        } else {
            double decayPerSecond = MoveConfig.INSTANCE.diveAirDecay.get();
            if (decayPerSecond > 0.0D) {
                double perTick = Math.pow(1.0D - decayPerSecond, 1.0D / 20.0D);
                s.horizontalSpeed *= perTick;
            }
        }

        // ---- 速度衰减完检查 ----
        // 地面飞扑（含低空触发）在空中的话，等落地再结束，
        // 避免落地时因 onGround=false 无法转 prone。
        if (s.horizontalSpeed <= MoveConfig.INSTANCE.diveEndSpeed.get()) {
            if (!(s.groundDive && !player.onGround())) {
                finishDive(player);
            }
        }
    }

    /**
     * 飞扑结束。转 prone 只由服务端权威执行。
     *
     * <p><b>地面飞扑 vs 空中飞扑的落地行为差异</b>：
     * <ul>
     *   <li><b>地面飞扑</b>：按 {@code diveConvertToProneOnLand} 配置决定是否转 prone。</li>
     *   <li><b>空中飞扑</b>：<b>不转 prone</b>，落地时速度归零 → 恢复站立。</li>
     * </ul>
     *
     * <p><b>为什么必须在 stop() 之前读 State</b>：{@link #stop} 会移除 State，
     * 之后 {@code groundDive} 标志就丢失了。
     */
    private void finishDive(Player player) {
        State s = states(player).get(player.getUUID());
        boolean wasGroundDive = s != null && s.groundDive;

        stop(player);

        // ---- 空中飞扑：不转 prone，落地归零速度 → 站立 ----
        if (!wasGroundDive) {
            if (player.onGround()) {
                player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            }
            return;
        }

        // ---- 地面飞扑：按配置决定是否转 prone ----
        if (!MoveConfig.INSTANCE.diveConvertToProneOnLand.get()) return;
        if (!player.onGround()) return;
        if (MoveConfig.INSTANCE.proneHoldEnabled.get()
                && !ProneAction.INSTANCE.isHoldIntent(player)) {
            return;
        }

        // 客户端仅 stop 自己，转 prone 由服务端权威执行并广播。
        if (player.level().isClientSide) {
            return;
        }
        if (ProneAction.INSTANCE.tryStart(player)) {
            NetworkHandler.broadcastProneState(player, true);
        }
    }

    // ============================================================
    // 停止 / 同步
    // ============================================================
    public void stop(Player player) {
        if (states(player).remove(player.getUUID()) == null) return;
        player.refreshDimensions();
        if (!player.level().isClientSide) {
            NetworkHandler.broadcastDiveState(player, false);
        }
    }

    public void applyRemoteState(Player player, boolean diving, boolean rejected) {
        if (!player.level().isClientSide) return;

        if (SlideClientHelper.isLocalPlayer(player)) {
            if (diving) {
                if (clientStates.get(player.getUUID()) == null) {
                    ActionExclusivity.stopOthers(player, ActionExclusivity.Action.DIVE);
                    boolean isGround = isGroundDive(player);
                    boolean lowAltitude = isGround && !player.onGround();
                    clientStates.put(player.getUUID(),
                            new State(yawToHorizontal(player.getYRot()),
                                      MoveConfig.INSTANCE.diveHorizontalSpeed.get(),
                                      isGround,
                                      player.getDeltaMovement(),
                                      player.isSprinting(),
                                      !player.onGround(),
                                      lowAltitude));
                    player.refreshDimensions();
                }
            } else {
                State s = clientStates.remove(player.getUUID());
                if (s != null) {
                    if (rejected) {
                        player.setDeltaMovement(s.preDiveMotion);
                        if (s.preDiveSprinting && !player.isSprinting()) {
                            player.setSprinting(true);
                        }
                    }
                    player.refreshDimensions();
                }
            }
            return;
        }

        // 远端玩家：tick() 会提前 return，groundDive 标志无实际作用
        boolean changed;
        if (diving) {
            changed = clientStates.put(player.getUUID(),
                    new State(yawToHorizontal(player.getYRot()), 0.0D)) == null;
            if (changed) {
                ActionExclusivity.stopOthers(player, ActionExclusivity.Action.DIVE);
            }
        } else {
            changed = clientStates.remove(player.getUUID()) != null;
        }
        if (changed) player.refreshDimensions();
    }

    public boolean forcePose(Player player) {
        if (!isDiving(player)) return false;
        if (!MoveConfig.INSTANCE.proneEnabled.get()) return false;
        if (!MoveConfig.INSTANCE.diveEnabled.get()) return false;

        if (player.getPose() != Pose.SWIMMING) {
            player.setPose(Pose.SWIMMING);
            player.refreshDimensions();
        }
        return true;
    }

    public void forgetServer(UUID id) { serverStates.remove(id); }
    public void forgetClient(UUID id) { clientStates.remove(id); }

    private static Vec3 yawToHorizontal(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0D, Math.cos(rad));
    }

    private static final class State {
        final Vec3 direction;
        double horizontalSpeed;
        int ticks;
        /** true = 地面飞扑；false = 空中飞扑。可动态切换（地面 → 空中单向）。 */
        boolean groundDive;
        /** 玩家是否已经离开过地面（用于防止「站在方块边缘触发空中飞扑」被误判为落地）。 */
        boolean hasLeftGround;
        /** 是否由低空探测触发（为 true 时动态重探测跳过）。 */
        final boolean lowAltitudeTriggered;
        final Vec3 preDiveMotion;
        final boolean preDiveSprinting;

        State(Vec3 dir, double speed, boolean groundDive, Vec3 preMotion,
              boolean preSprinting, boolean hasLeftGround, boolean lowAltitudeTriggered) {
            this.direction = dir;
            this.horizontalSpeed = speed;
            this.groundDive = groundDive;
            this.hasLeftGround = hasLeftGround;
            this.lowAltitudeTriggered = lowAltitudeTriggered;
            this.preDiveMotion = preMotion;
            this.preDiveSprinting = preSprinting;
        }

        /** 远端玩家 / 无回滚需求场景的简化构造。 */
        State(Vec3 dir, double speed) {
            this(dir, speed, false, new Vec3(0.0, 0.0, 0.0), false, false, false);
        }
    }
}