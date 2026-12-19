package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 服务端：玩家开始追踪目标时，补发目标当前的持续性动作状态。
 *
 * <p><b>为什么需要本类</b>：SlideStatePacket 周期广播（每 20 tick）、
 * PeekStatePacket / ProneStatePacket / DiveStatePacket 只在状态切换时
 * 广播，且都用 {@code TRACKING_ENTITY_AND_SELF} 分发。新进入追踪范围
 * 的客户端不会收到「当前已激活」的状态，会看到：
 * <ul>
 *   <li>滑铲：最多 1 秒延迟自愈（周期广播兜底）；</li>
 *   <li>探头 / 趴下 / 飞扑：要等目标切换方向或状态才补齐。</li>
 * </ul>
 * 特别是探头——如果目标从掩体后探出并保持不动，新进入视距的玩家
 * 可能一直看不到倾斜效果。FPS 场景下这是可感知的问题。
 *
 * <p>本类在 {@link PlayerEvent.StartTracking}（服务端）触发时，把目标的
 * 当前动作状态单播给追踪者，消除这个窗口。
 *
 * <p><b>为什么 value 同时包含 CLIENT 和 DEDICATED_SERVER</b>：
 * Forge 的 {@code @Mod.EventBusSubscriber.value} 描述的是「物理端」。
 * {@link PlayerEvent.StartTracking} 只在存在 {@link ServerPlayer} 时
 * 触发，但<b>单人游戏 / LAN 主机</b>运行在物理客户端进程（{@code Dist.CLIENT}）
 * 里——它们的物理端不是 {@code DEDICATED_SERVER}。若只标
 * {@code DEDICATED_SERVER}，单人 / LAN 环境下本类<b>不会被注册</b>，
 * 补发逻辑失效，正是这条注释开头描述的「新追踪者看不到状态」问题
 * 恰好在最常见的游玩方式下重现。
 *
 * <p>纯客户端连服务器时也会注册到 {@code CLIENT} 进程，但
 * {@code StartTracking} 的 {@code event.getEntity() instanceof ServerPlayer}
 * 在纯客户端恒为 false，无副作用。
 */
@Mod.EventBusSubscriber(
        modid = FeimaMoveMod.MODID,
        value = {Dist.CLIENT, Dist.DEDICATED_SERVER}
)
public final class ServerTrackingHandler {

    private ServerTrackingHandler() {}

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer tracker)) return;
        if (!(event.getTarget() instanceof ServerPlayer target)) return;
        if (tracker == target) return;

        if (SlideAction.INSTANCE.isSliding(target)) {
            NetworkHandler.sendSlideStateTo(tracker, target);
        }
        if (ProneAction.INSTANCE.isProne(target)) {
            NetworkHandler.sendProneStateTo(tracker, target);
        }
        if (PeekAction.INSTANCE.isPeeking(target)) {
            NetworkHandler.sendPeekStateTo(tracker, target);
        }
        if (DiveAction.INSTANCE.isDiving(target)) {
            NetworkHandler.sendDiveStateTo(tracker, target);
        }
    }
}