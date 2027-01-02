package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.ProneAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import com.feima.movements.client.ProneArmPoseState;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * 客户端侧的玩家状态清理。
 *
 * <p><b>为什么需要本类</b>：{@code PlayerCleanupHandler} 挂的三个事件
 * （Logout / Clone / Respawn）只在服务端触发。客户端上「远端玩家退出」
 * 不会触发它们，导致各 action 类与 {@link ProneArmPoseState}
 * 里的 client* Map 按 UUID 永久累积——长期挂机 /
 * 频繁换服时内存会缓慢增长。
 *
 * <p><b>清理时机</b>：{@link EntityLeaveLevelEvent} 在任意玩家实体离开
 * 当前客户端世界时触发（断开连接、被服务端移除、维度切换的旧实例等），
 * 覆盖了客户端侧的所有「玩家消失」路径。
 *
 * <p>集成服与客户端共享单例。离开主机视距时只能清理客户端副本。
 */
@Mod.EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.CLIENT)
public final class ClientPlayerCleanupHandler {

    private ClientPlayerCleanupHandler() {}

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!player.level().isClientSide) return;
        forgetClient(player.getUUID());
    }

    private static void forgetClient(UUID id) {
        SlideAction.INSTANCE.forgetClient(id);
        StaminaTracker.INSTANCE.forgetClient(id);
        ProneAction.INSTANCE.forgetClient(id);
        PeekAction.INSTANCE.forgetClient(id);
        DiveAction.INSTANCE.forgetClient(id);
        // ProneArmPoseMixin 的手臂权重状态（不依赖客户端 API，双端安全）
        ProneArmPoseState.forget(id);
    }
}
