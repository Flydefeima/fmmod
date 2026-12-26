package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import com.feima.movements.client.ProneArmPoseState;
import com.feima.movements.client.SlidePoseState;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.UUID;

/**
 * 服务端侧的玩家状态清理。
 *
 * <p>三个事件（Logout / Clone / Respawn）只在服务端触发；
 * 客户端侧的清理（远端玩家退出 / 本地玩家重生 / 维度切换）由
 * {@link ClientPlayerCleanupHandler} 的 {@code EntityLeaveLevelEvent} 覆盖。
 *
 * <p>1.21.1 中 {@code PlayerEvent.Clone} 在死亡重生与跨维度传送时均会触发，
 * 新实例由 {@code restoreFrom} 出来，UUID 不变。因此本事件已覆盖
 * 「跨维度切换」路径，无需再注册 {@code PlayerChangedDimensionEvent}。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code @Mod.EventBusSubscriber} → {@code @EventBusSubscriber}；
 *       {@code value = Dist.DEDICATED_SERVER} 语义不变。</li>
 *   <li>{@code PlayerEvent.PlayerLoggedOutEvent} /
 *       {@code PlayerEvent.Clone} / {@code PlayerEvent.PlayerRespawnEvent}
 *       均存在于 1.21.1，签名一致（{@code getEntity()} 返回 {@link Player}）。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.DEDICATED_SERVER)
public final class PlayerCleanupHandler {

    private PlayerCleanupHandler() {}

    @SubscribeEvent
    public static void onServerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player == null) return;
        forgetAll(player.getUUID());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        forgetAll(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Player player = event.getEntity();
        if (player == null) return;
        forgetAll(player.getUUID());
    }

    private static void forgetAll(UUID id) {
        SlideAction.INSTANCE.forget(id);
        StaminaTracker.INSTANCE.forget(id);
        ProneAction.INSTANCE.forget(id);
        PeekAction.INSTANCE.forget(id);
        DiveAction.INSTANCE.forget(id);
        // ProneArmPoseMixin 的手臂权重状态（不依赖客户端 API，双端安全）
        ProneArmPoseState.forget(id);
        // SlidePartPoseMixin 的滑铲姿态状态（不依赖客户端 API，双端安全）
        SlidePoseState.forget(id);
    }
}