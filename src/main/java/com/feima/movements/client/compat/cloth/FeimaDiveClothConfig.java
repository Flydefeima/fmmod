package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class FeimaDiveClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory dive = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.dive"));

        dive.addEntry(entryBuilder.startBooleanToggle(
                        label("prone.dive.enabled"),
                        MoveConfig.INSTANCE.diveEnabled.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.enabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveEnabled::set)
                .build());

        dive.addEntry(entryBuilder.startBooleanToggle(
                        label("prone.dive.requireSprint"),
                        MoveConfig.INSTANCE.diveRequireSprint.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.requireSprint"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveRequireSprint::set)
                .build());

        dive.addEntry(entryBuilder.startDoubleField(
                        label("prone.dive.horizontalSpeed"),
                        MoveConfig.INSTANCE.diveHorizontalSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.6)
                .setTooltip(desc("prone.dive.horizontalSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveHorizontalSpeed::set)
                .build());

        dive.addEntry(entryBuilder.startDoubleField(
                        label("prone.dive.friction"),
                        MoveConfig.INSTANCE.diveFriction.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.9)
                .setTooltip(desc("prone.dive.friction"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveFriction::set)
                .build());

        dive.addEntry(entryBuilder.startDoubleField(
                        label("prone.dive.endSpeed"),
                        MoveConfig.INSTANCE.diveEndSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.2)
                .setTooltip(desc("prone.dive.endSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveEndSpeed::set)
                .build());

        dive.addEntry(entryBuilder.startDoubleField(
                        label("prone.dive.upBoost"),
                        MoveConfig.INSTANCE.diveUpBoost.get())
                .setMin(0.0).setMax(2.0)
                .setDefaultValue(0.32)
                .setTooltip(desc("prone.dive.upBoost"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveUpBoost::set)
                .build());

        dive.addEntry(entryBuilder.startBooleanToggle(
                        label("prone.dive.convertToProneOnLand"),
                        MoveConfig.INSTANCE.diveConvertToProneOnLand.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.convertToProneOnLand"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveConvertToProneOnLand::set)
                .build());
    }

    private static Component label(String key) {
        return Component.translatable("feimasmovements.configuration." + key);
    }

    private static Component desc(String key) {
        return Component.translatable("feimasmovements.configuration." + key + ".desc");
    }
}