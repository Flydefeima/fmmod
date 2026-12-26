package com.feima.movements;

import com.feima.movements.client.compat.cloth.FeimaClothIntegration;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * 模组入口。
 *
 * <p><b>1.21.1 迁移要点</b>：
 * <ul>
 *   <li>{@code @Mod} 类构造函数现可注入 {@link IEventBus}（mod bus）和
 *       {@link ModContainer}。配置注册和 mod-bus 事件监听通过这两个参数完成，
 *       不再使用 {@code ModLoadingContext.get()}。</li>
 *   <li>网络层从 Forge {@code SimpleChannel} 迁移到 NeoForge 的
 *       {@code CustomPacketPayload} + {@code RegisterPayloadHandlersEvent}。
 *       {@code NetworkHandler::register} 现在是 {@code mod bus} 上的监听方法，
 *       因此通过 {@code modEventBus.addListener(...)} 挂载。</li>
 *   <li>{@code DistExecutor.unsafeRunWhenOn} 已删除。替换为
 *       {@code FMLEnvironment.getDist() == Dist.CLIENT} 判定。</li>
 *   <li>客户端类加载安全：当 {@code FMLEnvironment.getDist()} 为
 *       {@code DEDICATED_SERVER} 时，{@code FeimaClothIntegration} 这一行
 *       不会被 JIT 解析执行，JVM 懒解析机制保证该 client-only 类不会在
 *       专用服务端被加载——等价于旧 {@code DistExecutor} 的效果。</li>
 * </ul>
 */
@Mod(FeimaMoveMod.MODID)
public class FeimaMoveMod {

    public static final String MODID = "feimasmovements";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FeimaMoveMod(IEventBus modEventBus, ModContainer modContainer) {
        // 1. 通用配置注册（1.21.1 中通过 ModContainer.registerConfig）
        modContainer.registerConfig(ModConfig.Type.COMMON, MoveConfig.SPEC);

        // 2. 网络层注册：NetworkHandler::register 现在监听
        //    RegisterPayloadHandlersEvent（在 mod bus 上派发）
        modEventBus.addListener(NetworkHandler::register);

        // 3. 客户端配置屏幕注册（Cloth Config，可选）
        //    与旧 DistExecutor 等价：server 上不解析 client 类
        if (FMLEnvironment.dist == Dist.CLIENT) {
            FeimaClothIntegration.registerModsPage(modContainer);
        }

        LOGGER.info("Feima's Movements mod loaded");
    }
}