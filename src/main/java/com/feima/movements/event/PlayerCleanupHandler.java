package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.*;
import com.feima.movements.network.NetworkHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 用 ServerPlayer 区分逻辑侧，覆盖专服与单人/LAN 集成服。 */
@Mod.EventBusSubscriber(modid = FeimaMoveMod.MODID)
public final class PlayerCleanupHandler {
    private PlayerCleanupHandler() {}

    @SubscribeEvent public static void onServerLogout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event); }
    @SubscribeEvent public static void onClone(PlayerEvent.Clone event) { clear(event); }
    @SubscribeEvent public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { clear(event); }

    private static void clear(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var id = player.getUUID();
        SlideAction.INSTANCE.forgetServer(id);
        StaminaTracker.INSTANCE.forgetServer(id);
        ProneAction.INSTANCE.forgetServer(id);
        PeekAction.INSTANCE.forgetServer(id);
        DiveAction.INSTANCE.forgetServer(id);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // 普通传送可能复用原实体。结束瞬时动作，保留耐力、回充计时和触发冷却。
        SlideAction.INSTANCE.stop(player);
        DiveAction.INSTANCE.stop(player);
        ProneAction.INSTANCE.setHoldIntent(player, false);
        if (ProneAction.INSTANCE.isProne(player)) {
            ProneAction.INSTANCE.stop(player);
            NetworkHandler.broadcastProneState(player, false);
        }
        PeekAction.INSTANCE.stop(player);
        // 新世界的本地玩家刚重建，借现有方向包同步一次当前耐力。
        NetworkHandler.broadcastPeekState(player, PeekAction.Dir.NONE);
    }
}
