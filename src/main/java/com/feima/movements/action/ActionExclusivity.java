package com.feima.movements.action;

import net.minecraft.world.entity.player.Player;

/**
 * 动作互斥关系的<b>唯一</b>真相来源。
 *
 * <p><b>为什么需要本类</b>：滑铲 / 飞扑 / 趴下 / 探头四者两两互斥。
 * 在引入本类之前，这段互斥逻辑分散在至少六处
 * （{@code SlideAction.canStart}、{@code DiveAction.canDive}、
 * {@code ProneAction.canStart}、{@code ProneAction.forcePose}、
 * {@code PeekAction.canPeek}，以及四个 {@code applyRemoteState} 中的
 * {@code stop} 调用），任何新增动作都必须同步修改所有位置，漏一处
 * 就会产生「两个动作同时激活」的脏状态。
 *
 * <p><b>职责</b>：本类只回答两个问题——
 * <ul>
 *   <li>「除我以外，是否有其它动作正在激活？」（用于启动前的门槛检查）</li>
 *   <li>「停止除我以外的所有动作。」（用于权威状态切换时清场）</li>
 * </ul>
 *
 * <p>互斥的<b>具体判定</b>仍由各 action 类的 {@code isXxx} 提供，
 * 本类只是把它们汇总，不做额外判断，也不持有状态。
 *
 * <p><b>扩展示例</b>：新增动作 {@code WallRun} 时，只需在
 * {@link Action} 枚举里加一项、在 {@code isActive} / {@code stopOne}
 * 两个 switch 里各加一行，即可让所有已有动作自动与新动作互斥。
 * 「除自己外」的语义由遍历保证，不会漏掉某个动作分支。
 */
public final class ActionExclusivity {

    private ActionExclusivity() {}

    public enum Action {
        SLIDE,
        DIVE,
        PRONE,
        PEEK
    }

    /**
     * {@link Action#values()} 每次调用都返回新数组，缓存一份避免逐次分配。
     * 枚举本身不可变，缓存安全。
     */
    private static final Action[] ALL = Action.values();

    /**
     * 除 {@code self} 外是否有任何动作正在激活。
     *
     * <p>「除自己外」的语义由遍历保证，不会漏掉某个动作分支。
     * 具体判定委托给各 action 类的 {@code isXxx}，本方法不做额外判断。
     */
    public static boolean isAnyOtherActive(Player p, Action self) {
        for (Action a : ALL) {
            if (a == self) continue;
            if (isActive(p, a)) return true;
        }
        return false;
    }

    /**
     * 停止除 {@code self} 外的所有动作。
     *
     * <p>{@code stop} 对双端 Map 都执行 remove，由调用方自行保证只在
     * 合适的端（服务端权威切换 / 客户端远端同步 / 客户端本地预测被拒）
     * 调用。
     */
    public static void stopOthers(Player p, Action self) {
        for (Action a : ALL) {
            if (a == self) continue;
            stopOne(p, a);
        }
    }

    private static boolean isActive(Player p, Action a) {
        return switch (a) {
            case SLIDE -> SlideAction.INSTANCE.isSliding(p);
            case DIVE  -> DiveAction.INSTANCE.isDiving(p);
            case PRONE -> ProneAction.INSTANCE.isProne(p);
            case PEEK  -> PeekAction.INSTANCE.isPeeking(p);
        };
    }

    private static void stopOne(Player p, Action a) {
        switch (a) {
            case SLIDE -> SlideAction.INSTANCE.stop(p);
            case DIVE  -> DiveAction.INSTANCE.stop(p);
            case PRONE -> ProneAction.INSTANCE.stop(p);
            case PEEK  -> PeekAction.INSTANCE.stop(p);
        }
    }
}