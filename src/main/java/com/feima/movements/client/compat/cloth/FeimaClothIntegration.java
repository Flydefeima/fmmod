package com.feima.movements.client.compat.cloth;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.jetbrains.annotations.Nullable;

/**
 * Cloth Config 集成入口。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code ModLoadingContext.get().registerExtensionPoint(
 *       ConfigScreenHandler.ConfigScreenFactory.class, ...)}
 *       是 Forge 1.20 的写法。NeoForge 1.21.1 完全移除
 *       {@code ConfigScreenHandler}，改用
 *       {@link IConfigScreenFactory}（位于
 *       {@code net.neoforged.neoforge.client.gui}）。</li>
 *   <li>{@code registerModsPage()} 不再使用 {@code ModLoadingContext.get()}，
 *       而是接收 {@link ModContainer} 参数（由 {@code FeimaMoveMod}
 *       构造函数传入）。</li>
 *   <li>{@link IConfigScreenFactory} 是函数式接口：
 *       {@code Screen createScreen(Minecraft mc, Screen parent)}。
 *       lambda {@code (mc, parent) -> getConfigScreen(parent)} 实现此接口。</li>
 *   <li>用显式 {@code (IConfigScreenFactory)} cast 避免与
 *       {@code registerExtensionPoint(Class<? extends T>, Supplier<T>)}
 *       的重载产生 lambda 目标类型歧义。</li>
 *   <li>{@code javax.annotation.Nullable} → {@code org.jetbrains.annotations.Nullable}
 *       （NeoForge 生态标准，避免 JDK 21 无 javax.annotation 时的潜在问题）。</li>
 * </ul>
 *
 * <p><b>client-only 类加载安全性</b>：本类引用 {@link IConfigScreenFactory}
 * 与 Cloth Config 的 {@code ConfigBuilder}。JVM 的 lazy resolution 保证
 * 只有当 {@link #registerModsPage} 或 {@link #getConfigBuilder} 被调用时
 * 才会解析这些符号引用。{@code FeimaMoveMod} 构造函数里
 * {@code if (FMLEnvironment.getDist() == Dist.CLIENT)} 在专用服务端
 * 恒为 false，这两个方法永远不会被调用，本类也不会加载客户端类型。
 */
public class FeimaClothIntegration {

    public static ConfigBuilder getConfigBuilder() {
        ConfigBuilder root = ConfigBuilder.create()
                .setTitle(Component.translatable("config.feimasmovements.title"))
                .setSavingRunnable(MoveConfig.SPEC::save);
        root.setGlobalized(true);
        root.setGlobalizedExpanded(false);
        ConfigEntryBuilder entryBuilder = root.entryBuilder();

        // 顺序：常规 -> 滑铲 -> 探头 -> 趴下(含飞扑) -> 耐力
        FeimaGeneralClothConfig.init(root, entryBuilder);
        FeimaSlideClothConfig.init(root, entryBuilder);
        FeimaPeekClothConfig.init(root, entryBuilder);
        FeimaProneClothConfig.init(root, entryBuilder);
        FeimaStaminaClothConfig.init(root, entryBuilder);

        return root;
    }

    /**
     * 在 Mods 菜单为 Feima's Movements 注册 Config 按钮。
     *
     * <p>由 {@code FeimaMoveMod} 构造函数在 CLIENT 端调用。
     * 传入的 {@link ModContainer} 是 1.21.1 取代旧
     * {@code ModLoadingContext.get()} 的入口。
     */
    public static void registerModsPage(ModContainer modContainer) {
        modContainer.registerExtensionPoint(
                IConfigScreenFactory.class,
                (IConfigScreenFactory) (mc, parent) -> getConfigScreen(parent)
        );
    }

    /**
     * 构造配置界面。未安装 Cloth Config 时返回
     * {@link FeimaMissingClothConfigScreen} 提示界面。
     *
     * <p>用 {@code try/catch(Throwable)} 兜底：如果用户装了一个
     * 过于老旧的 Cloth Config（缺 {@code setGlobalized} /
     * {@code setGlobalizedExpanded} / {@code startSubCategory} 等方法），
     * 会抛出 {@code NoSuchMethodError}；捕获并降级到提示界面，
     * 比在 Mods 菜单崩溃体验更好。
     */
    @Nullable
    public static Screen getConfigScreen(@Nullable Screen parent) {
        if (!ModList.get().isLoaded("cloth_config")) {
            return new FeimaMissingClothConfigScreen(parent);
        }
        try {
            return FeimaClothIntegration.getConfigBuilder().setParentScreen(parent).build();
        } catch (Throwable t) {
            FeimaMoveMod.LOGGER.warn(
                    "Failed to build Cloth Config screen; falling back to missing screen. "
                            + "Cloth Config version may be too old for this mod.", t);
            return new FeimaMissingClothConfigScreen(parent);
        }
    }
}