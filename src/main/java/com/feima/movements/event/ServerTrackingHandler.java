package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 服务端：玩家开始追踪目标时，补发目标当前的持续性动作状态。
 *
 * <p><b>为什么需要本类</b>：SlideStatePacket 周期广播（每 20 tick）、
 * PeekStatePacket / ProneStatePacket / DiveStatePacket 只在状态切换时
 * 广播，且都用 {@code TRACKING_ENTITY_AND_SELF} 分发。新进入追踪范围
 * 的客户端不会收到「当前已激活」的状态。
 *
 * <p><b>为什么 value 同时包含 CLIENT 和 DEDICATED_SERVER</b>：
 * {@link PlayerEvent.StartTracking} 只在存在 {@link ServerPlayer} 时触发，
 * 但<b>单人游戏 / LAN 主机</b>运行在物理客户端进程（{@code Dist.CLIENT}）
 * 里——它们的物理端不是 {@code DEDICATED_SERVER}。若只标
 * {@code DEDICATED_SERVER}，单人 / LAN 环境下本类<b>不会被注册</b>。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code PlayerEvent.StartTracking} 在 1.21.1 中仍存在于
 *       {@code net.neoforged.neoforge.event.entity.player.PlayerEvent}；
 *       {@code getEntity()} / {@code getTarget()} 返回 {@code Entity}。</li>
 *   <li>{@code @EventBusSubscriber(value = {CLIENT, DEDICATED_SERVER})}
 *       的语义在 1.21.1 中保持不变。</li>
 * </ul>
 */
@EventBusSubscriber(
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