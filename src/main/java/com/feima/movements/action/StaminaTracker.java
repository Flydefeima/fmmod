package com.feima.movements.action;

import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 耐力系统：双端各自维护一份，服务端权威。
 *
 * <p>三种动作消耗耐力（趴下不消耗）：
 * <ul>
 *   <li><b>滑铲</b>：启动时一次性消耗 {@code stamina.slide.costOnStart}，
 *       期间每 tick 消耗 {@code stamina.slide.costPerTick}；</li>
 *   <li><b>飞扑</b>：启动时一次性消耗 {@code stamina.dive.costOnStart}，
 *       期间每 tick 消耗 {@code stamina.dive.costPerTick}；
 *       启动时若耐力不足则直接拒绝；</li>
 *   <li><b>探头</b>：持续消耗 {@code stamina.peek.costPerTick}，
 *       耗尽自动退出。</li>
 * </ul>
 *
 * <p><b>饥饿消耗由耐力消耗驱动</b>：{@link #consumeUpTo} 按实际扣除的耐力
 * 值产生食物疲劳（{@code stamina.hunger.exhaustionPerStamina}），并按当前
 * 耐力比例施加低耐力加成（{@code stamina.hunger.lowStaminaBonus}）。
 * 这样滑铲 / 飞扑 / 探头统一生效，趴下不耗耐力也就不额外饿。
 *
 * <p><b>饥饿只在服务端结算</b>：{@link #applyHunger} 客户端直接 return。
 * 客户端预测消费耐力是必要的（用于本地档位选择），但饥饿属于副作用：
 * 客户端写 {@code FoodData.exhaustionLevel} 会被服务端随后的
 * {@code ClientboundSetHealthPacket} 覆盖回来，多模组环境下同步时机不保证，
 * 导致饥饿条瞬时抖动。让服务端独占结算，消除这个不可预测的抖动源。
 *
 * <p>滑铲的耐力 → 档位映射：
 *   比例 ≥ level1Threshold  → level 0（一档，motion.startSpeed）
 *   比例 ≥ level2Threshold  → level 1（二档，level2Speed）
 *   否则                    → level 2（三档，level3Speed）
 *
 * <p>同步模型：
 *   1. 客户端预测启动滑铲时本地 consume 一次，用本地耐力决定档位
 *   2. 服务端接受时也 consume 一次，并把权威耐力 + 实际使用的初速广播
 *   3. 客户端收到包后无条件覆盖本地耐力和（滑铲早期的）初速
 *      → 任何预测偏差立刻被修正
 *   4. 服务端拒绝时广播 {sliding=false, stamina=权威值}，客户端覆盖即回滚
 *
 * <p><b>远端玩家（客户端侧）的耐力副本</b>：不参与本地 tick 恢复，
 * 仅由服务端广播的权威值覆盖。{@link SlideAction#tick(Player)} 在客户端
 * 远端分支直接 return，不会调用 {@link #tick(Player)}——这是刻意设计，
 * 避免与广播打架。任何在远端客户端路径调用本类 tick 的改动都会导致
 * 远端耐力本地位移，出现「数字闪动」。
 */
public final class StaminaTracker {

    public static final StaminaTracker INSTANCE = new StaminaTracker();

    /** 档位常量 */
    public static final int LEVEL_1 = 0;
    public static final int LEVEL_2 = 1;
    public static final int LEVEL_3 = 2;

    private final Map<UUID, Entry> serverData = new ConcurrentHashMap<>();
    private final Map<UUID, Entry> clientData  = new ConcurrentHashMap<>();

    private StaminaTracker() {}

    private Map<UUID, Entry> data(Player player) {
        return player.level().isClientSide ? clientData : serverData;
    }

    public double getMax() {
        return MoveConfig.INSTANCE.staminaMax.get();
    }

    public double get(Player player) {
        Entry e = data(player).get(player.getUUID());
        return e == null ? getMax() : e.value;
    }

    public void set(Player player, double value) {
        Entry e = data(player).computeIfAbsent(player.getUUID(), k -> new Entry(getMax()));
        e.value = Math.max(0.0D, Math.min(getMax(), value));
    }

    /**
     * 通用检查：玩家当前耐力是否 ≥ {@code amount}。
     *
     * <p>耐力系统关闭、{@code amount ≤ 0} 时永远返回 true。
     * 用于动作启动前的门槛检查——例如飞扑启动前检查是否有
     * {@code stamina.dive.costOnStart} 的耐力。
     */
    public boolean hasEnough(Player player, double amount) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return true;
        if (amount <= 0.0D) return true;
        return get(player) >= amount;
    }

    /**
     * 软消耗：能扣多少扣多少，返回实际扣除量。
     *
     * <p>消耗后重置回充延迟计时器。用于「持续消耗」和
     * 「启动一次性消耗」两种场景，不区分是否够扣。
     *
     * <p><b>饥饿只由服务端结算</b>（见 {@link #applyHunger}）。客户端
     * 预测路径调用本方法只扣本地耐力副本，不产生食物疲劳副作用。
     */
    public double consumeUpTo(Player player, double amount) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return 0.0D;
        if (amount <= 0.0D) return 0.0D;

        Entry e = data(player).computeIfAbsent(player.getUUID(), k -> new Entry(getMax()));
        double taken = Math.min(e.value, amount);
        e.value -= taken;
        e.regenDelay = MoveConfig.INSTANCE.staminaRegenDelayTicks.get();

        applyHunger(player, taken, e.value);
        return taken;
    }

    /**
     * 把「实际扣除的耐力」折算成食物疲劳。
     *
     * <p>倍率 = 1 + (1 - 剩余耐力比例) × lowStaminaBonus。
     * 满耐力时倍率 1，空耐力时倍率 1 + lowStaminaBonus。
     * 默认 lowStaminaBonus = 1.0 → 空耐力时同样消耗产生 2 倍疲劳。
     *
     * <p><b>客户端直接 return</b>：饥饿是服务端权威状态。客户端
     * 预测路径也会调 {@link #consumeUpTo}（用于本地档位选择），但
     * {@code causeFoodExhaustion} 写入的 {@code FoodData.exhaustionLevel}
     * 会被随后的 {@code ClientboundSetHealthPacket} 覆盖回来，多模组
     * 环境下同步时机不保证，会出现饥饿条瞬时抖动。让服务端独占结算，
     * 客户端只维护耐力副本，行为确定。
     */
    private void applyHunger(Player player, double taken, double remaining) {
        if (taken <= 0.0D) return;
        if (player.level().isClientSide) return;  // 饥饿只在服务端结算
        if (!MoveConfig.INSTANCE.staminaHungerEnabled.get()) return;

        double perStamina = MoveConfig.INSTANCE.staminaHungerExhaustionPerStamina.get();
        if (perStamina <= 0.0D) return;

        double max = getMax();
        double ratio = max <= 0.0D ? 0.0D
                : Math.max(0.0D, Math.min(1.0D, remaining / max));
        double bonus = MoveConfig.INSTANCE.staminaHungerLowStaminaBonus.get();
        double multiplier = 1.0D + (1.0D - ratio) * bonus;

        double exhaustion = taken * perStamina * multiplier;
        if (exhaustion > 0.0D) {
            player.causeFoodExhaustion((float) exhaustion);
        }
    }

    public void tick(Player player) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return;

        Entry e = data(player).get(player.getUUID());
        if (e == null) return;

        if (e.regenDelay > 0) {
            e.regenDelay--;
            return;
        }
        double max = getMax();
        if (e.value < max) {
            e.value = Math.min(max, e.value + MoveConfig.INSTANCE.staminaRegenPerTick.get());
        }
    }

    // ============================================================
    // 滑铲专属：档位与速度
    // ============================================================
    public int levelOf(Player player) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return LEVEL_1;

        double max = getMax();
        if (max <= 0.0D) return LEVEL_1;

        double ratio = get(player) / max;
        // 归一化阈值：用户配反（level1 < level2）时仍按
        // 「高门槛对应高档位」的语义执行，而不是让高档位永远走不到。
        double raw1 = MoveConfig.INSTANCE.staminaSlideLevel1Threshold.get();
        double raw2 = MoveConfig.INSTANCE.staminaSlideLevel2Threshold.get();
        double l1 = Math.max(raw1, raw2);
        double l2 = Math.min(raw1, raw2);

        if (ratio >= l1) return LEVEL_1;
        if (ratio >= l2) return LEVEL_2;
        return LEVEL_3;
    }

    /** 当前档位对应的滑铲初速（方块/tick）。 */
    public double speedFor(Player player) {
        return switch (levelOf(player)) {
            case LEVEL_1 -> MoveConfig.INSTANCE.startSpeed.get();
            case LEVEL_2 -> MoveConfig.INSTANCE.staminaSlideLevel2Speed.get();
            default      -> MoveConfig.INSTANCE.staminaSlideLevel3Speed.get();
        };
    }

    /**
     * 滑铲跳惩罚倍率 = 当前档位速度 / 一档速度。
     */
    public double jumpScaleFor(Player player) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return 1.0D;

        double base = MoveConfig.INSTANCE.startSpeed.get();
        if (base <= 0.0D) return 1.0D;

        return speedFor(player) / base;
    }

    /** 滑铲专用：当前耐力是否足够启动一次滑铲。 */
    public boolean canStart(Player player) {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return true;
        return get(player) >= MoveConfig.INSTANCE.staminaSlideCostOnStart.get();
    }

    public void forgetServer(UUID id) { serverData.remove(id); }
    public void forgetClient(UUID id) { clientData.remove(id); }

    private static final class Entry {
        double value;
        int regenDelay;
        Entry(double value) { this.value = value; }
    }
}
