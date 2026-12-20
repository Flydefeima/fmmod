package com.feima.movements.action;

import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.mixin.PlayerSprintParticleInvoker;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SlideAction {

    public static final SlideAction INSTANCE = new SlideAction();

    private static final double MIN_SPEED = 1.0E-4;
    private static final int STAMINA_SYNC_INTERVAL = 20;
    private static final double SPEED_RESYNC_FACTOR = 0.5D;
    private static final double SPACE_CHECK_DIST = 0.35D;

    /**
     * 滑铲结束后仍拒绝非 STANDING pose 的宽限期（tick）。
     * 用于堵住 stop() 当帧 map 已清空、其它模组立刻 setPose(SWIMMING) 的窗口。
     */
    private static final int POSE_LOCK_GRACE_TICKS = 2;

    public static final double HITBOX_WIDTH  = 0.6D;
    public static final double HITBOX_HEIGHT = 0.6D;
    public static final double SLIDE_EYE_HEIGHT = 0.4D;

    private final Map<UUID, State> serverStates = new ConcurrentHashMap<>();
    private final Map<UUID, State> clientStates = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> serverTriggerCds = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> clientTriggerCds = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clientLastSeq = new ConcurrentHashMap<>();

    /** 滑铲结束后的 pose 锁定宽限期（剩余 tick）。 */
    private final Map<UUID, Integer> serverPoseGrace = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> clientPoseGrace = new ConcurrentHashMap<>();

    private SlideAction() {}

    private Map<UUID, State> states(Player p) {
        return p.level().isClientSide ? clientStates : serverStates;
    }

    private Map<UUID, Integer> triggerCds(Player p) {
        return p.level().isClientSide ? clientTriggerCds : serverTriggerCds;
    }

    private Map<UUID, Integer> poseGrace(Player p) {
        return p.level().isClientSide ? clientPoseGrace : serverPoseGrace;
    }

    public boolean isSliding(Player player) {
        return states(player).containsKey(player.getUUID());
    }

    /**
     * 滑铲中，或刚结束的宽限期内，都应拒绝非 STANDING 的 pose。
     * 供 {@code EntitySetPoseMixin} / {@code forcePose} 使用。
     */
    public boolean isPoseLocked(Player player) {
        if (isSliding(player)) return true;
        Integer grace = poseGrace(player).get(player.getUUID());
        return grace != null && grace > 0;
    }

    public double currentSpeed(Player player) {
        State s = states(player).get(player.getUUID());
        return s == null ? 0.0D : s.speed;
    }

    // ============================================================
    // 启动
    // ============================================================
    public boolean tryStart(Player player) {
        if (player.level().isClientSide) return false;
        return tryStartInternal(player, false);
    }

    public boolean tryStartClient(Player player) {
        if (!player.level().isClientSide) return false;
        return tryStartInternal(player, false);
    }

    /** 长按模式：必须处于疾跑状态，释放按键时会结束本次滑铲。 */
    public boolean tryStartHeld(Player player) {
        if (player.level().isClientSide) return false;
        if (!MoveConfig.INSTANCE.slideHoldEnabled.get()) return false;
        // requireSprint 统一由 canStart() 判断；关闭该配置时允许非疾跑长按滑铲。
        return tryStartInternal(player, true);
    }

    /** 客户端预测长按滑铲。 */
    public boolean tryStartHeldClient(Player player) {
        if (!player.level().isClientSide) return false;
        if (!MoveConfig.INSTANCE.slideHoldEnabled.get()) return false;
        // requireSprint 统一由 canStart() 判断；关闭该配置时允许非疾跑长按滑铲。
        return tryStartInternal(player, true);
    }

    private boolean tryStartInternal(Player player, boolean stopOnRelease) {
        if (states(player).containsKey(player.getUUID())) return false;
        if (!canStart(player)) return false;
        commitStart(player, stopOnRelease);
        return true;
    }

    /**
     * 仅结束由长按输入启动的滑铲，不影响原有点按滑铲。
     * 服务端与本地客户端都通过此入口处理松开事件。
     */
    public void stopHeld(Player player) {
        State state = states(player).get(player.getUUID());
        if (state != null && state.stopOnRelease) {
            stop(player);
        }
    }

    private boolean canStart(Player player) {
        if (!passiveAllowed(player)) return false;
        if (ActionExclusivity.isAnyOtherActive(player, ActionExclusivity.Action.SLIDE)) {
            return false;
        }
        if (!player.onGround()) return false;
        if (isTriggerOnCd(player)) return false;

        if (MoveConfig.INSTANCE.requireSprint.get() && !player.isSprinting()) return false;
        if (!hasForwardInput(player)) return false;
        if (!hasSpaceToSlide(player)) return false;

        if (!MoveConfig.INSTANCE.staminaSlideAllowWhenEmpty.get()
                && MoveConfig.INSTANCE.staminaEnabled.get()
                && !StaminaTracker.INSTANCE.canStart(player)) {
            return false;
        }

        return true;
    }

    private boolean passiveAllowed(Player player) {
        if (!MoveConfig.INSTANCE.slideEnabled.get()) return false;
        if (player.isSpectator() || player.isDeadOrDying()) return false;
        if (player.isPassenger() || player.isSleeping() || player.isFallFlying()) return false;
        if (player.isInWater() || player.isInLava()) return false;
        return true;
    }

    private boolean hasForwardInput(Player player) {
        if (!player.level().isClientSide) return true;
        return SlideClientHelper.hasForwardInput();
    }

    private boolean hasSpaceToSlide(Player player) {
        double w = HITBOX_WIDTH / 2.0D;
        double h = HITBOX_HEIGHT;

        Vec3 fwd = yawToHorizontal(player.getYRot());
        double cx = player.getX() + fwd.x * SPACE_CHECK_DIST;
        double cz = player.getZ() + fwd.z * SPACE_CHECK_DIST;

        AABB box = new AABB(
                cx - w, player.getY(), cz - w,
                cx + w, player.getY() + h, cz + w
        );
        return player.level().noCollision(player, box);
    }

    private void commitStart(Player player, boolean stopOnRelease) {
        float yaw = player.getYRot();
        boolean wasSprinting = player.isSprinting();
        player.setSprinting(false);

        boolean lowStamina = !StaminaTracker.INSTANCE.canStart(player);
        double speed;
        if (lowStamina && MoveConfig.INSTANCE.staminaEnabled.get()) {
            speed = MoveConfig.INSTANCE.staminaSlideLevel3Speed.get();
        } else {
            speed = StaminaTracker.INSTANCE.speedFor(player);
        }
        // 长按输入在客户端完成按住时长判定后才会调用 tryStartHeld；
        // 因此进入这里就代表滑铲已正式启动，启动费用与普通滑铲一致。
        // 短促点按不会创建 State，也不会到达这里。
        StaminaTracker.INSTANCE.consumeUpTo(
                player, MoveConfig.INSTANCE.staminaSlideCostOnStart.get());

        State state = new State(yaw, speed, wasSprinting, stopOnRelease);
        states(player).put(player.getUUID(), state);
        // 启动时清掉结束宽限期，避免旧 grace 干扰
        poseGrace(player).remove(player.getUUID());
        setTriggerCd(player);

        // 堵住「本 tick updatePlayerPose 已跑完、state 才刚写入」的时间窗：
        // 立刻把 pose 纠正为 STANDING，不等下一 tick 的 forcePose。
        ensureStandingPose(player);
        player.refreshDimensions();

        // 广播与 {@link DiveAction#commitStart} 统一：由 commitStart 内部
        // 负责，调用方（packet handler / 命令 / 其它模组）无需知道是否需要广播。
        if (!player.level().isClientSide) {
            NetworkHandler.broadcastSlideState(player, true);
        }
    }

    // ============================================================
    // 滑铲跳
    // ============================================================
    public boolean trySlideJump(Player player) {
        if (player.level().isClientSide && !SlideClientHelper.isLocalPlayer(player)) {
            return false;
        }

        State state = states(player).get(player.getUUID());
        if (state == null) return false;

        Vec3 dir = resolveJumpDirection(player, state);
        double scale = StaminaTracker.INSTANCE.jumpScaleFor(player);
        double forward = MoveConfig.INSTANCE.slideJumpForward.get() * scale;
        double up      = MoveConfig.INSTANCE.slideJumpUp.get();

        double currentY = player.getDeltaMovement().y;
        double newY = Math.max(currentY, up);

        player.setDeltaMovement(dir.x * forward, newY, dir.z * forward);
        player.hasImpulse = true;
        stop(player);
        return true;
    }

    private Vec3 resolveJumpDirection(Player player, State state) {
        if (MoveConfig.INSTANCE.slideJumpFollowLook.get()) {
            return yawToHorizontal(player.getYRot());
        }
        return state.initialDirection;
    }

    // ============================================================
    // 远端同步
    // ============================================================
    public void applyRemoteState(Player player, boolean sliding, double stamina,
                                 double speed, boolean rejected, long seq) {
        if (!player.level().isClientSide) return;

        UUID id = player.getUUID();

        Long last = clientLastSeq.get(id);
        if (last != null && seq <= last) return;
        clientLastSeq.put(id, seq);

        if (SlideClientHelper.isLocalPlayer(player)) {
            if (MoveConfig.INSTANCE.staminaEnabled.get()) {
                StaminaTracker.INSTANCE.set(player, stamina);
            }

            if (sliding) {
                ActionExclusivity.stopOthers(player, ActionExclusivity.Action.SLIDE);

                State state = clientStates.get(id);
                if (state == null) {
                    state = new State(player.getYRot(), speed, false);
                    clientStates.put(id, state);
                    clientPoseGrace.remove(id);
                    ensureStandingPose(player);
                    player.refreshDimensions();
                } else {
                    state.speed = Mth.lerp(SPEED_RESYNC_FACTOR, state.speed, speed);
                }
            } else {
                State removed = clientStates.remove(id);
                if (removed != null) {
                    beginPoseGrace(player);
                    ensureStandingPose(player);
                    player.refreshDimensions();
                    if (rejected && removed.wasSprinting && !player.isSprinting()) {
                        player.setSprinting(true);
                    }
                }
                if (rejected) {
                    clientTriggerCds.remove(id);
                }
            }
            return;
        }

        if (sliding) {
            if (clientStates.containsKey(id)) return;

            ActionExclusivity.stopOthers(player, ActionExclusivity.Action.SLIDE);

            State s = new State(player.getYRot(), 0.0D, false);
            clientStates.put(id, s);
            clientPoseGrace.remove(id);
            ensureStandingPose(player);
            player.refreshDimensions();
        } else {
            if (clientStates.remove(id) != null) {
                beginPoseGrace(player);
                ensureStandingPose(player);
                player.refreshDimensions();
            }
        }
    }

    // ============================================================
    // Tick
    // ============================================================
    public void tick(Player player) {
        boolean isClient = player.level().isClientSide;
        boolean isLocalClient = isClient && SlideClientHelper.isLocalPlayer(player);

        if (isClient && !isLocalClient) {
            tickRemotePresentation(player);
            tickPoseGrace(player);
            return;
        }

        tickTriggerCd(player);
        tickPoseGrace(player);

        State state = states(player).get(player.getUUID());
        if (state == null) return;

        if (!passiveAllowed(player)) {
            stop(player);
            return;
        }

        state.ticks++;

        if (player.horizontalCollision) {
            stop(player);
            return;
        }

        if (MoveConfig.INSTANCE.staminaEnabled.get()) {
            double perTick = MoveConfig.INSTANCE.staminaSlideCostPerTick.get();
            if (perTick > 0.0D) {
                StaminaTracker.INSTANCE.consumeUpTo(player, perTick);
                if (!MoveConfig.INSTANCE.staminaSlideAllowWhenEmpty.get()
                        && StaminaTracker.INSTANCE.get(player) <= 0.0D) {
                    stop(player);
                    return;
                }
            }
        }

        if (MoveConfig.INSTANCE.followLook.get()) {
            float deltaYaw   = Mth.wrapDegrees(player.getYRot() - state.initialYaw);
            double maxOffset = MoveConfig.INSTANCE.maxTurnOffset.get();
            double zeroYaw   = MoveConfig.INSTANCE.turnOffsetZeroYaw.get();
            double factor    = MoveConfig.INSTANCE.turnFactor.get();

            double targetOffset = (Math.abs(deltaYaw) > zeroYaw)
                    ? 0.0D
                    : Mth.clamp(deltaYaw * factor, -maxOffset, maxOffset);

            float targetYaw = Mth.wrapDegrees((float) (state.initialYaw + targetOffset));

            float maxStep = MoveConfig.INSTANCE.turnSpeed.get().floatValue();
            float diff = Mth.wrapDegrees(targetYaw - state.currentYaw);

            if (maxStep <= 0.0F) {
                state.currentYaw = targetYaw;
            } else {
                state.currentYaw = Mth.wrapDegrees(
                        state.currentYaw + Mth.clamp(diff, -maxStep, maxStep)
                );
            }
            state.direction = yawToHorizontal(state.currentYaw);
        }

        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(
                state.direction.x * state.speed,
                motion.y,
                state.direction.z * state.speed
        );

        if (MoveConfig.INSTANCE.slideParticle.get()
                && player.onGround()
                && player instanceof PlayerSprintParticleInvoker invoker) {
            invoker.fmm$spawnSprintParticle();
        }

        if (!isClient && state.ticks % STAMINA_SYNC_INTERVAL == 0) {
            NetworkHandler.broadcastSlideState(player, true);
        }

        int decayDelay  = MoveConfig.INSTANCE.decayDelay.get();
        double friction = MoveConfig.INSTANCE.friction.get();
        double endSpeed = MoveConfig.INSTANCE.endSpeed.get();

        if (state.ticks >= decayDelay) state.speed *= friction;

        if (state.speed <= endSpeed || state.speed < MIN_SPEED) {
            stop(player);
        }
    }

    private void tickRemotePresentation(Player player) {
        if (!MoveConfig.INSTANCE.slideParticle.get()) return;
        if (!player.onGround()) return;
        if (!clientStates.containsKey(player.getUUID())) return;
        if (player instanceof PlayerSprintParticleInvoker invoker) {
            invoker.fmm$spawnSprintParticle();
        }
    }

    // ============================================================
    // 停止
    // ============================================================
    public void stop(Player player) {
        if (states(player).remove(player.getUUID()) == null) return;

        // 结束当帧立刻纠正 pose，并开启短宽限期，防止其它模组在同 tick
        // 或随后 1～2 tick 内写入 SWIMMING。
        beginPoseGrace(player);
        ensureStandingPose(player);
        player.refreshDimensions();

        if (!player.level().isClientSide) {
            NetworkHandler.broadcastSlideState(player, false);
        }
    }

    // ============================================================
    // Pose 锁定
    // ============================================================
    /**
     * 滑铲期间强制 {@link Pose#STANDING}，并阻止外部模组把 pose 改成
     * 其它值。
     *
     * <p><b>与 Dive / Prone 的 forcePose 不同</b>：飞扑 / 趴下主动把
     * pose 设为 {@code SWIMMING}（趴下姿态），滑铲则保持 {@code STANDING}。
     * 滑铲的视觉姿态完全由 {@code SlideFullBodyMixin}（PoseStack）和
     * {@code SlidePartPoseMixin}（ModelPart）驱动，不依赖 pose。
     *
     * <p><b>为什么需要这个防御</b>：TaCZ 1.2.0 的爬行会强制
     * {@code Pose.SWIMMING}，导致 vanilla {@code PlayerModel.setupAnim}
     * 走游泳分支（设置额外的旋转和位置），与滑铲姿态冲突。虽然
     * {@code TaCZCrawlSlideKeyConflictMixin} 已经拦截了按键路径，
     * 但本方法从<b>pose 状态层面</b>提供第二道防线——即使 TaCZ 或其它
     * 模组通过非按键路径（网络同步、条件判断、事件回调）尝试设置
     * {@code SWIMMING}，也会被 {@code EntitySetPoseMixin} 拦截。
     *
     * <p><b>调用位置</b>：{@code PlayerPoseMixin} 在
     * {@code Player.updatePlayerPose} 的 HEAD 处调用，返回 true 时
     * cancel vanilla 的 pose 重算，保持 {@code STANDING}。
     *
     * <p>宽限期内同样返回 true：stop 后短暂继续 cancel 原版重算，
     * 避免结束当帧被立刻改回 SWIMMING。
     *
     * @return true 表示应 cancel {@code updatePlayerPose}
     */
    public boolean forcePose(Player player) {
        if (!isPoseLocked(player)) return false;
        ensureStandingPose(player);
        return true;
    }

    /** 若当前不是 STANDING 则纠正（不重复 refreshDimensions，由调用方决定）。 */
    private void ensureStandingPose(Player player) {
        if (player.getPose() != Pose.STANDING) {
            player.setPose(Pose.STANDING);
        }
    }

    private void beginPoseGrace(Player player) {
        if (POSE_LOCK_GRACE_TICKS <= 0) {
            poseGrace(player).remove(player.getUUID());
            return;
        }
        poseGrace(player).put(player.getUUID(), POSE_LOCK_GRACE_TICKS);
    }

    private void tickPoseGrace(Player player) {
        Map<UUID, Integer> map = poseGrace(player);
        UUID id = player.getUUID();
        Integer left = map.get(id);
        if (left == null) return;
        if (left <= 1) {
            map.remove(id);
        } else {
            map.put(id, left - 1);
        }
    }

    // ============================================================
    // 触发 CD
    // ============================================================
    private boolean isTriggerOnCd(Player player) {
        Integer cd = triggerCds(player).get(player.getUUID());
        return cd != null && cd > 0;
    }

    private void setTriggerCd(Player player) {
        int cd = MoveConfig.INSTANCE.slideTriggerCd.get();
        if (cd <= 0) {
            triggerCds(player).remove(player.getUUID());
        } else {
            triggerCds(player).put(player.getUUID(), cd);
        }
    }

    private void tickTriggerCd(Player player) {
        Map<UUID, Integer> map = triggerCds(player);
        UUID id = player.getUUID();
        Integer cd = map.get(id);
        if (cd == null || cd <= 0) return;
        map.put(id, cd - 1);
    }

    public void forget(UUID id) {
        serverStates.remove(id);
        clientStates.remove(id);
        serverTriggerCds.remove(id);
        clientTriggerCds.remove(id);
        clientLastSeq.remove(id);
        serverPoseGrace.remove(id);
        clientPoseGrace.remove(id);
    }

    private static Vec3 yawToHorizontal(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0D, Math.cos(rad));
    }

    private static final class State {
        final float initialYaw;
        final Vec3 initialDirection;
        final boolean wasSprinting;
        final boolean stopOnRelease;
        Vec3 direction;
        float currentYaw;
        double speed;
        int ticks;

        State(float yaw, double speed, boolean wasSprinting) {
            this(yaw, speed, wasSprinting, false);
        }

        State(float yaw, double speed, boolean wasSprinting, boolean stopOnRelease) {
            this.initialYaw = yaw;
            this.initialDirection = yawToHorizontal(yaw);
            this.direction = this.initialDirection;
            this.currentYaw = yaw;
            this.speed = speed;
            this.wasSprinting = wasSprinting;
            this.stopOnRelease = stopOnRelease;
        }
    }
}