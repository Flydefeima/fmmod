package com.feima.movements.action;

import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 飞扑：疾跑中按趴下键触发。
 *
 * <p>给一次向上初速，然后水平冲出一段距离，pose 强制为
 * {@link Pose#SWIMMING}（趴在地上），手臂姿态由
 * {@code ProneArmPoseMixin} 的 dive 分支驱动。
 *
 * <p><b>耐力</b>：启动时若耐力不足 {@code stamina.dive.costOnStart}
 * 直接拒绝；启动时一次性扣除。期间每 tick 扣除
 * {@code stamina.dive.costPerTick}，但<b>不因中途耗尽而中断</b>——
 * 飞扑是启动即付款的一次性动作，付完就该按物理曲线跑完，中途耗尽
 * 只是停止继续扣。
 *
 * <p><b>客户端预测回滚</b>：{@code commitStart} 会保存速度与疾跑状态
 * 快照。若服务端拒绝本地预测（通常是耐力同步偏差），客户端用快照
 * 回滚副作用，避免「飞出去一小段但无动画」。
 */
public final class DiveAction {

    public static final DiveAction INSTANCE = new DiveAction();

    private final Map<UUID, State> serverStates = new ConcurrentHashMap<>();
    private final Map<UUID, State> clientStates = new ConcurrentHashMap<>();

    private DiveAction() {}

    private Map<UUID, State> states(Player p) {
        return p.level().isClientSide ? clientStates : serverStates;
    }

    public boolean isDiving(Player player) {
        return states(player).containsKey(player.getUUID());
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
     * <p><b>不检查 {@code isDiving}</b>：{@code tryStart} / {@code tryStartClient}
     * 已有 {@code states.containsKey} 前置幂等检查，本方法只回答「排除重复
     * 激活后，其它门槛是否全部满足」。与 {@link SlideAction#canStart}
     * 的语义保持一致。
     */
    public boolean canDive(Player player) {
        if (!passiveAllowed(player)) return false;
        if (ActionExclusivity.isAnyOtherActive(player, ActionExclusivity.Action.DIVE)) {
            return false;
        }

        if (!player.onGround()) return false;
        if (MoveConfig.INSTANCE.diveRequireSprint.get() && !player.isSprinting()) {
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

    private void commitStart(Player player) {
        float yaw = player.getYRot();
        Vec3 dir = yawToHorizontal(yaw);
        double hSpeed = MoveConfig.INSTANCE.diveHorizontalSpeed.get();

        // 保存快照，供客户端 reject 回滚使用
        Vec3 preMotion = player.getDeltaMovement();
        boolean preSprinting = player.isSprinting();

        double up = MoveConfig.INSTANCE.diveUpBoost.get();
        player.setDeltaMovement(dir.x * hSpeed, up, dir.z * hSpeed);
        player.setSprinting(false);
        player.hasImpulse = true;

        StaminaTracker.INSTANCE.consumeUpTo(player,
                MoveConfig.INSTANCE.staminaDiveCostOnStart.get());

        states(player).put(player.getUUID(),
                new State(dir, hSpeed, preMotion, preSprinting));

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

        // 每 tick 扣耐力，但不再因此中断飞扑
        if (MoveConfig.INSTANCE.staminaEnabled.get()) {
            double perTick = MoveConfig.INSTANCE.staminaDiveCostPerTick.get();
            if (perTick > 0.0D) {
                StaminaTracker.INSTANCE.consumeUpTo(player, perTick);
            }
        }

        if (player.horizontalCollision && s.ticks > 2) {
            finishDive(player);
            return;
        }

        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(
                s.direction.x * s.horizontalSpeed,
                motion.y,
                s.direction.z * s.horizontalSpeed
        );

        s.horizontalSpeed *= MoveConfig.INSTANCE.diveFriction.get();

        if (s.horizontalSpeed <= MoveConfig.INSTANCE.diveEndSpeed.get()) {
            finishDive(player);
        }
    }

    /**
     * 飞扑结束。转 prone 只由服务端权威执行。
     *
     * <p><b>为什么客户端不预测转 prone</b>：{@code onGround} 是本地
     * 物理 tick 的瞬时值，两端 tick 顺序/位置存在固有偏差。若客户端
     * 与服端各自本地 {@code tryStart(prone)}，可能出现
     * 「客户端 onGround=true → 本地 prone；服务端 onGround=false → 不转
     * 也不广播」的漂移，且无后续修正广播（客户端已 prone，服务端站立）。
     *
     * <p>改为：客户端本地 {@code finishDive} 仅 {@code stop} 自己，
     * 转 prone 等待服务端广播。服务端 {@code finishDive} 里
     * {@code stop} 后立即 {@code tryStart(prone)} + {@code broadcastProneState}，
     * 两个包（diving=false → prone=true）按 TCP 顺序到达，客户端在
     * 近邻 tick 内连续处理，无可见中间态。
     */
    private void finishDive(Player player) {
        stop(player);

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
                // 权威进入飞扑：本地通常已有预测态（commitStart 里存了含
                // preDiveMotion 的快照），此时保持不动。若本地 State 为空
                // （例如命令 / 其它模组触发），补建一个 State。
                //
                // 关键：必须使用配置初速而非 0。若用 0，下一 tick tick() 里
                // 会因 `horizontalSpeed <= diveEndSpeed` 立即 finishDive，
                // 表现为「服务端正常飞出去、客户端瞬间趴下」。
                if (clientStates.get(player.getUUID()) == null) {
                    ActionExclusivity.stopOthers(player, ActionExclusivity.Action.DIVE);
                    // 抓当前速度与疾跑状态作为回滚快照。当前协议下这条路径
                    // 不可达 rejected=true（服务端只在 tryStart 失败时发 reject，
                    // 此时不会广播 diving=true），但万一将来加入「服务端强制
                    // 取消飞扑」的路径，用当前快照回滚是正确的，用零向量回滚
                    // 会让玩家「急停」——比什么都不做更糟。
                    clientStates.put(player.getUUID(),
                            new State(yawToHorizontal(player.getYRot()),
                                      MoveConfig.INSTANCE.diveHorizontalSpeed.get(),
                                      player.getDeltaMovement(),
                                      player.isSprinting()));
                    player.refreshDimensions();
                }
            } else {
                State s = clientStates.remove(player.getUUID());
                if (s != null) {
                    if (rejected) {
                        // 服务端否决了本地预测 → 回滚 commitStart 的副作用，
                        // 避免「飞出去一小段但无动画」。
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

        // 远端玩家：tick() 会提前 return（isLocalPlayer=false），
        // speed=0 不会触发 finishDive；方向仅用于视觉同步。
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

    public void forget(UUID id) {
        serverStates.remove(id);
        clientStates.remove(id);
    }

    private static Vec3 yawToHorizontal(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0D, Math.cos(rad));
    }

    private static final class State {
        final Vec3 direction;
        double horizontalSpeed;
        int ticks;
        /** 客户端预测回滚快照：启动前的速度。 */
        final Vec3 preDiveMotion;
        /** 客户端预测回滚快照：启动前是否疾跑。 */
        final boolean preDiveSprinting;

        State(Vec3 dir, double speed, Vec3 preMotion, boolean preSprinting) {
            this.direction = dir;
            this.horizontalSpeed = speed;
            this.preDiveMotion = preMotion;
            this.preDiveSprinting = preSprinting;
        }

        /** 远端玩家 / 无回滚需求场景的简化构造。 */
        State(Vec3 dir, double speed) {
            this(dir, speed, new Vec3(0.0, 0.0, 0.0), false);
        }
    }
}