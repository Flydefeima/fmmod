package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * 监听跳跃事件，用于触发滑铲跳。仅服务端注册。
 *
 * <p>客户端路径由 {@link com.feima.movements.client.ClientInputHandler} 的按键边沿检测处理，
 * 这里再注册客户端会造成重复调用（虽然幂等，但属于冗余路径）。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code LivingEvent.LivingJumpEvent} 在 1.21.1 中仍存在于
 *       {@code net.neoforged.neoforge.event.entity.living.LivingEvent}，
 *       事件本身 {@code getEntity()} 返回 {@code LivingEntity}。</li>
 *   <li>{@code @Mod.EventBusSubscriber} → {@code @EventBusSubscriber}，
 *       {@code value = Dist.DEDICATED_SERVER} 语义不变。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.DEDICATED_SERVER)
public final class SlideJumpHandler {

    private SlideJumpHandler() {}

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        SlideAction.INSTANCE.trySlideJump(player);
    }
}