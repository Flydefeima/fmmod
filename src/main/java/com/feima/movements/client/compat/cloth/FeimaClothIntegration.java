package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

import javax.annotation.Nullable;

/**
 * Cloth Config 可选依赖的入口。
 *
 * <p><b>类加载安全</b>：本类虽然 import 了 Cloth Config 的类型，但
 * JVM 对方法签名 / 方法体是 lazy resolution——只要 {@link #getConfigBuilder()}
 * 不被调用，即使 {@code FeimaClothIntegration} 类被加载，也不会触发
 * Cloth Config 类加载。{@link #registerModsPage()} 的方法体在
 * {@code ModList} 检查的保护下才会走进 {@link #getConfigScreen(Screen)}，
 * 而 {@code getConfigScreen} 的调用才会触发 {@link #getConfigBuilder()}
 * 进而触发 Cloth Config 类解析。这是 BTP 模组已验证的 lazy 模式。
 *
 * <p><b>注册时机</b>：由 {@code FeimaMoveMod} 构造函数里的
 * {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)} 调用。服务端
 * 不执行 {@code toRun}（它是 Supplier<Runnable>，服务端时直接返回），
 * 因此 {@code FeimaClothIntegration} 在服务端根本不会被加载。
 */
public class FeimaClothIntegration {

    public static ConfigBuilder getConfigBuilder() {
        ConfigBuilder root = ConfigBuilder.create()
                .setTitle(Component.translatable("config.feimasmovements.title"))
                .setSavingRunnable(MoveConfig.SPEC::save);
        root.setGlobalized(true);
        root.setGlobalizedExpanded(false);
        ConfigEntryBuilder entryBuilder = root.entryBuilder();

        FeimaGeneralClothConfig.init(root, entryBuilder);
        FeimaStaminaClothConfig.init(root, entryBuilder);
        FeimaSlideClothConfig.init(root, entryBuilder);
        FeimaDiveClothConfig.init(root, entryBuilder);
        FeimaPeekClothConfig.init(root, entryBuilder);

        return root;
    }

    /**
     * 向 Mods 菜单的 Config 按钮注册配置界面。
     *
     * <p>即使用户未装 Cloth Config，本方法也会注册，此时点 Config 按钮
     * 会显示 {@link FeimaMissingClothConfigScreen} 提示用户安装。
     *
     * <p>{@code registerExtensionPoint} 在 Mod 加载阶段（构造函数）调用
     * 是安全的。Forge 内部把这个 factory 延迟到用户点击 Mods 菜单
     * → Config 按钮时才执行，此时所有 mod 已经加载完成，
     * {@code ModList.get().isLoaded("cloth_config")} 的结果准确。
     */
    public static void registerModsPage() {
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> {
                    if (ModList.get().isLoaded("cloth_config")) {
                        return getConfigScreen(parent);
                    }
                    return new FeimaMissingClothConfigScreen(parent);
                })
        );
    }

    /**
     * 获取配置界面。
     *
     * <p><b>内部也检查 Cloth 加载</b>：本方法目前唯一调用方是上面的
     * lambda（已带 {@code ModList} 检查），但它是 {@code public}，
     * 未来若有其它调用点（命令、其它模组的联动入口）直接调本方法，
     * 未装 Cloth Config 时会抛 {@code NoClassDefFoundError} 导致崩溃。
     * 在此内置检查，代价为零，防止未来踩坑。
     */
    public static Screen getConfigScreen(@Nullable Screen parent) {
        if (!ModList.get().isLoaded("cloth_config")) {
            return new FeimaMissingClothConfigScreen(parent);
        }
        return FeimaClothIntegration.getConfigBuilder().setParentScreen(parent).build();
    }
}