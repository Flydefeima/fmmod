package com.feima.movements.client;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.CLIENT)
public final class ClientInputHandler {

    private ClientInputHandler() {}

    /** 长按滑铲需连续按住的输入 tick 数，避免短促点按启动滑铲或扣耐力。 */
    private static final int SLIDE_HOLD_START_TICKS = 3;
    private static int slideHoldTicks = 0;
    private static boolean slideHoldStarted = false;

    /** 长按模式按键的上一 tick 状态，用于检测按下 / 松开边沿。 */
    private static boolean slideHoldPrev = false;
    private static boolean proneHoldPrev = false;

    /** 上一 tick 的左右探头按键状态，用于检测按下边沿。 */
    private static boolean peekLeftPrev  = false;
    private static boolean peekRightPrev = false;

    /** 「后按下的探头键生效」模式下，最近一次按下的方向。 */
    private static PeekAction.Dir peekLastPressed = PeekAction.Dir.NONE;
    private static PeekAction.Dir rejectedPeek = PeekAction.Dir.NONE;
    private static int retryTicks;

    /** 被挡后持续按同一方向，最多每 5 tick 重试一次；松开或换键立即响应。 */
    public static void onPeekRejected(PeekAction.Dir predicted) {
        rejectedPeek = predicted;
        retryTicks = 5;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // ---- 滑铲键（C）----
        // 长按模式只处理按下 / 松开边沿；配置关闭时保留原有点按逻辑。
        boolean slideHoldMode = MoveConfig.INSTANCE.slideHoldEnabled.get()
                || slideHoldPrev || slideHoldTicks > 0 || slideHoldStarted;
        if (slideHoldMode) {
            while (KeyBindings.SLIDE.consumeClick()) {
                // 长按模式不使用点击队列；短按不能启动滑铲。
            }

            boolean down = player != null && KeyBindings.SLIDE.isDown();
            if (player != null && down) {
                if (!slideHoldPrev) {
                    slideHoldTicks = 0;
                    slideHoldStarted = false;
                }

                // 在达到长按门槛前，不创建 SlideAction 状态、不发送网络请求，
                // 因此极短点按不会移动、触发启动费用或持续耐力费用。
                if (!slideHoldStarted) {
                    slideHoldTicks++;
                    if (slideHoldTicks >= SLIDE_HOLD_START_TICKS
                            && SlideAction.INSTANCE.tryStartHeldClient(player)) {
                        NetworkHandler.sendSlideHold(true);
                        slideHoldStarted = true;
                    }
                }
            } else {
                if (player != null && slideHoldStarted) {
                    SlideAction.INSTANCE.stopHeld(player);
                    NetworkHandler.sendSlideHold(false);
                }
                slideHoldTicks = 0;
                slideHoldStarted = false;
            }

            slideHoldPrev = down;
        } else {
            while (KeyBindings.SLIDE.consumeClick()) {
                if (player != null && SlideAction.INSTANCE.tryStartClient(player)) {
                    NetworkHandler.sendSlide();
                }
            }
        }

        // ---- 趴下 / 飞扑键（Z，上下文切换）----
        // 长按时：按下进入趴下 / 发起飞扑，松开恢复站立。
        // 飞扑仍使用原有 DiveAction；额外同步 hold intent，控制落地转趴下。
        boolean proneHoldMode = MoveConfig.INSTANCE.proneHoldEnabled.get() || proneHoldPrev;
        if (proneHoldMode) {
            while (KeyBindings.PRONE.consumeClick()) {
                // 长按模式不使用点击队列。
            }

            boolean down = player != null && KeyBindings.PRONE.isDown();
            if (player != null && down && !proneHoldPrev) {
                ProneAction.INSTANCE.setHoldIntent(player, true);
                NetworkHandler.sendProneHold(true);

                // 已经趴下 / 正在飞扑时只维持按住意图，不重复启动动作。
                if (!ProneAction.INSTANCE.isProne(player)
                        && !DiveAction.INSTANCE.isDiving(player)) {
                    if (DiveAction.INSTANCE.tryStartClient(player)) {
                        NetworkHandler.sendDive();
                    } else if (ProneAction.INSTANCE.tryStartClient(player)) {
                        NetworkHandler.sendProneSet(true);
                    }
                }
            } else if (player != null && !down && proneHoldPrev) {
                ProneAction.INSTANCE.setHoldIntent(player, false);
                if (ProneAction.INSTANCE.isProne(player)) {
                    ProneAction.INSTANCE.stopClient(player);
                }
                NetworkHandler.sendProneHold(false);
            }
            proneHoldPrev = down;
        } else {
            // ---- 原有点按趴下 / 飞扑逻辑（保持不变）----
            while (KeyBindings.PRONE.consumeClick()) {
                if (player == null) break;

                if (ProneAction.INSTANCE.isProne(player)) {
                    ProneAction.INSTANCE.stopClient(player);
                    NetworkHandler.sendProneSet(false);
                    continue;
                }

                if (DiveAction.INSTANCE.isDiving(player)) {
                    continue;
                }

                if (DiveAction.INSTANCE.tryStartClient(player)) {
                    NetworkHandler.sendDive();
                    continue;
                }

                if (ProneAction.INSTANCE.tryStartClient(player)) {
                    NetworkHandler.sendProneSet(true);
                }
            }
        }

        // ---- 探头（按住 Q / E）----
        if (player != null) {
            boolean left  = KeyBindings.PEEK_LEFT.isDown();
            boolean right = KeyBindings.PEEK_RIGHT.isDown();

            PeekAction.Dir target = resolvePeekTarget(left, right);

            if (target != rejectedPeek || target == PeekAction.Dir.NONE) retryTicks = 0;
            if (retryTicks > 0) --retryTicks;
            if (retryTicks == 0 && target != PeekAction.INSTANCE.dir(player)
                    && PeekAction.INSTANCE.trySet(player, target)) {
                NetworkHandler.sendPeekSet(target);
            }
        } else {
            retryTicks = 0;
            peekLeftPrev = peekRightPrev = false;
            peekLastPressed = PeekAction.Dir.NONE;
        }

        // ---- 跳跃键（滑铲跳）----
        // 注意：consumeClick() 会消费掉整个队列里的点击，无论分支是否命中。
        // 原版跳跃用的是 isDown() 状态而非点击队列，所以正常跳跃不受影响。
        // 如果将来需要监听「跳跃按下」事件，请放在本循环之前。
        while (mc.options.keyJump.consumeClick()) {
            if (player != null && SlideAction.INSTANCE.isSliding(player)) {
                SlideAction.INSTANCE.trySlideJump(player);
                NetworkHandler.sendSlideJump();
            }
        }
    }

    /**
     * 解析本 tick 探头目标方向。
     *
     * <p>{@code peek.lastPressWins = true}：两键同时按住时以「最近按下的
     * 方向」为准；某键松开后自动回落到另一个还按着的键。
     * <p>{@code peek.lastPressWins = false}：两键同时按住时互相抵消，
     * 方向为 {@link PeekAction.Dir#NONE}（站立）。
     *
     * <p>按下边沿通过对比上一 tick 与当前 tick 的 {@code isDown()} 得到，
     * 不使用 {@code consumeClick()}——后者是队列语义，会与其它读取同一
     * KeyMapping 状态的逻辑抢消费。
     *
     * <p><b>同 tick 双键同时按下</b>时，{@code RIGHT} 覆盖 {@code LEFT}，
     * 右侧天然优先。这是任意选择；如需改为左侧优先，调换下面两行
     * {@code if (xEdge)} 的顺序即可。
     */
    private static PeekAction.Dir resolvePeekTarget(boolean left, boolean right) {
        boolean leftEdge  = left  && !peekLeftPrev;
        boolean rightEdge = right && !peekRightPrev;

        // 记录本 tick 状态，供下一 tick 检测边沿
        peekLeftPrev  = left;
        peekRightPrev = right;

        if (!MoveConfig.INSTANCE.peekLastPressWins.get()) {
            // 原逻辑：两键同按时抵消为 NONE
            return (left == right)
                    ? PeekAction.Dir.NONE
                    : (left ? PeekAction.Dir.LEFT : PeekAction.Dir.RIGHT);
        }

        // 有新的按下边沿 → 更新「最近按下」。同 tick 双键按下时 RIGHT 覆盖 LEFT。
        if (leftEdge)  peekLastPressed = PeekAction.Dir.LEFT;
        if (rightEdge) peekLastPressed = PeekAction.Dir.RIGHT;

        // 最近按下的方向对应的键仍按住 → 用它
        if (peekLastPressed == PeekAction.Dir.LEFT && left) {
            return PeekAction.Dir.LEFT;
        }
        if (peekLastPressed == PeekAction.Dir.RIGHT && right) {
            return PeekAction.Dir.RIGHT;
        }

        // 最近按下的键已松开：如果另一键仍按住，回落到它
        if (left) {
            peekLastPressed = PeekAction.Dir.LEFT;
            return PeekAction.Dir.LEFT;
        }
        if (right) {
            peekLastPressed = PeekAction.Dir.RIGHT;
            return PeekAction.Dir.RIGHT;
        }
        return PeekAction.Dir.NONE;
    }
}
