package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 监听跳跃事件，用于触发滑铲跳。仅服务端注册。
 *
 * <p>客户端路径由 {@link com.feima.movements.client.ClientInputHandler} 的按键边沿检测处理，
 * 这里再注册客户端会造成重复调用（虽然幂等，但属于冗余路径）。
 *
 * <p><b>若将来要在客户端监听「跳跃按下」</b>：请把监听逻辑放在
 * {@code ClientInputHandler.onClientTick} 里
 * {@code while (mc.options.keyJump.consumeClick())} <b>循环之前</b>。
 * 该循环会消费整个点击队列——任何放在它之后的客户端跳跃监听都不会触发。
 * 这是本类不该在客户端注册的另一个原因：即使注册了也不会生效。
 */
@Mod.EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.DEDICATED_SERVER)
public final class SlideJumpHandler {

    private SlideJumpHandler() {}

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        SlideAction.INSTANCE.trySlideJump(player);
    }
}