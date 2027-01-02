package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class FeimaProneClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory prone = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.prone"));

        // 长按趴下放在趴下分类最上面
        prone.addEntry(entryBuilder.startBooleanToggle(
                        label("prone.holdEnabled"),
                        MoveConfig.INSTANCE.proneHoldEnabled.get())
                .setDefaultValue(false)
                .setTooltip(desc("prone.holdEnabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.proneHoldEnabled::set)
                .build());

        // 飞扑作为趴下的子分类分支
        List<AbstractConfigListEntry> diveEntries = new ArrayList<>();

        diveEntries.add(entryBuilder.startBooleanToggle(
                        label("prone.dive.enabled"),
                        MoveConfig.INSTANCE.diveEnabled.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.enabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveEnabled::set)
                .build());

        diveEntries.add(entryBuilder.startBooleanToggle(
                        label("prone.dive.requireSprint"),
                        MoveConfig.INSTANCE.diveRequireSprint.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.requireSprint"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveRequireSprint::set)
                .build());

        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.horizontalSpeed"),
                        MoveConfig.INSTANCE.diveHorizontalSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.6)
                .setTooltip(desc("prone.dive.horizontalSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveHorizontalSpeed::set)
                .build());

        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.friction"),
                        MoveConfig.INSTANCE.diveFriction.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.9)
                .setTooltip(desc("prone.dive.friction"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveFriction::set)
                .build());

        // ---- 新增：空中飞扑衰减率 ----
        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.airDecay"),
                        MoveConfig.INSTANCE.diveAirDecay.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.33)
                .setTooltip(desc("prone.dive.airDecay"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveAirDecay::set)
                .build());

        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.endSpeed"),
                        MoveConfig.INSTANCE.diveEndSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.2)
                .setTooltip(desc("prone.dive.endSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveEndSpeed::set)
                .build());

        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.upBoost"),
                        MoveConfig.INSTANCE.diveUpBoost.get())
                .setMin(0.0).setMax(2.0)
                .setDefaultValue(0.32)
                .setTooltip(desc("prone.dive.upBoost"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveUpBoost::set)
                .build());

        // ---- 新增：空中飞扑最大下落速度 ----
        diveEntries.add(entryBuilder.startDoubleField(
                        label("prone.dive.maxFallSpeed"),
                        MoveConfig.INSTANCE.diveMaxFallSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(1.0)
                .setTooltip(desc("prone.dive.maxFallSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveMaxFallSpeed::set)
                .build());

        diveEntries.add(entryBuilder.startBooleanToggle(
                        label("prone.dive.convertToProneOnLand"),
                        MoveConfig.INSTANCE.diveConvertToProneOnLand.get())
                .setDefaultValue(true)
                .setTooltip(desc("prone.dive.convertToProneOnLand"))
                .setSaveConsumer(MoveConfig.INSTANCE.diveConvertToProneOnLand::set)
                .build());

        prone.addEntry(entryBuilder.startSubCategory(
                        Component.translatable("feimasmovements.configuration.prone.dive"),
                        diveEntries)
                .setExpanded(true)
                .build());
    }

    private static Component label(String key) {
        return Component.translatable("feimasmovements.configuration." + key);
    }

    private static Component desc(String key) {
        return Component.translatable("feimasmovements.configuration." + key + ".desc");
    }
}