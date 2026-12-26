package com.feima.movements.client;

import com.feima.movements.FeimaMoveMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * 客户端启动期注册（按键映射）。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code @Mod.EventBusSubscriber(bus = MOD)} 的 {@code bus} 参数
 *       已弃用。NeoForge 自动按事件接口路由：
 *       {@link RegisterKeyMappingsEvent} 实现 {@code IModBusEvent}，
 *       会被派发到 mod bus。{@code @EventBusSubscriber} 无需 {@code bus} 参数。</li>
 *   <li>事件类路径迁移到 {@code net.neoforged.neoforge.client.event}。</li>
 *   <li>按键注册 API（{@code event.register(KeyMapping)}）完全一致。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.CLIENT)
public final class ClientSetup {

    private ClientSetup() {}

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KeyBindings.SLIDE);
        event.register(KeyBindings.PRONE);
        event.register(KeyBindings.PEEK_LEFT);
        event.register(KeyBindings.PEEK_RIGHT);
    }
}