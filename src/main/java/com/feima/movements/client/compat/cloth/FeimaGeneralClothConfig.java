package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class FeimaGeneralClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory general = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.general"));

        general.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("feimasmovements.configuration.slideEnabled"),
                        MoveConfig.INSTANCE.slideEnabled.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("feimasmovements.configuration.slideEnabled.desc"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideEnabled::set)
                .build());

        general.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("feimasmovements.configuration.proneEnabled"),
                        MoveConfig.INSTANCE.proneEnabled.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("feimasmovements.configuration.proneEnabled.desc"))
                .setSaveConsumer(MoveConfig.INSTANCE.proneEnabled::set)
                .build());

        general.addEntry(entryBuilder.startBooleanToggle(
                        Component.translatable("feimasmovements.configuration.peekEnabled"),
                        MoveConfig.INSTANCE.peekEnabled.get())
                .setDefaultValue(true)
                .setTooltip(Component.translatable("feimasmovements.configuration.peekEnabled.desc"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekEnabled::set)
                .build());
    }
}