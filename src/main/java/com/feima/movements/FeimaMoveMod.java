package com.feima.movements;

import com.feima.movements.client.compat.cloth.FeimaClothIntegration;
import com.feima.movements.config.MoveConfig;
import com.feima.movements.network.NetworkHandler;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(FeimaMoveMod.MODID)
public class FeimaMoveMod {

    public static final String MODID = "feimasmovements";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FeimaMoveMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, MoveConfig.SPEC);
        NetworkHandler.register();

        // Cloth Config 可选依赖：服务端 no-op，客户端注册 Mods 菜单 Config 页面。
        // 未装 Cloth Config 时点 Config 按钮显示 FeimaMissingClothConfigScreen，
        // FeimaClothIntegration 的 Cloth Config 类型引用在 JVM lazy resolution
        // 下不会被解析，安全。
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> FeimaClothIntegration::registerModsPage);

        LOGGER.info("Feima's Movements mod loaded");
    }
}