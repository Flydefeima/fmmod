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

    public static Screen getConfigScreen(@Nullable Screen parent) {
        if (!ModList.get().isLoaded("cloth_config")) {
            return new FeimaMissingClothConfigScreen(parent);
        }
        return FeimaClothIntegration.getConfigBuilder().setParentScreen(parent).build();
    }
}