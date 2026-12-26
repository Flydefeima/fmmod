package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class FeimaStaminaClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory stamina = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.stamina"));

        // ---- 基础 ----
        stamina.addEntry(entryBuilder.startBooleanToggle(
                        label("stamina.enabled"),
                        MoveConfig.INSTANCE.staminaEnabled.get())
                .setDefaultValue(true)
                .setTooltip(desc("stamina.enabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaEnabled::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.max"),
                        MoveConfig.INSTANCE.staminaMax.get())
                .setMin(1.0).setMax(10000.0)
                .setDefaultValue(100.0)
                .setTooltip(desc("stamina.max"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaMax::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.regenPerTick"),
                        MoveConfig.INSTANCE.staminaRegenPerTick.get())
                .setMin(0.0).setMax(100.0)
                .setDefaultValue(0.6)
                .setTooltip(desc("stamina.regenPerTick"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaRegenPerTick::set)
                .build());

        stamina.addEntry(entryBuilder.startIntField(
                        label("stamina.regenDelayTicks"),
                        MoveConfig.INSTANCE.staminaRegenDelayTicks.get())
                .setMin(0).setMax(400)
                .setDefaultValue(20)
                .setTooltip(desc("stamina.regenDelayTicks"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaRegenDelayTicks::set)
                .build());

        // ---- 饥饿 ----
        stamina.addEntry(entryBuilder.startBooleanToggle(
                        label("stamina.hunger.enabled"),
                        MoveConfig.INSTANCE.staminaHungerEnabled.get())
                .setDefaultValue(true)
                .setTooltip(desc("stamina.hunger.enabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaHungerEnabled::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.hunger.exhaustionPerStamina"),
                        MoveConfig.INSTANCE.staminaHungerExhaustionPerStamina.get())
                .setMin(0.0).setMax(10.0)
                .setDefaultValue(0.05)
                .setTooltip(desc("stamina.hunger.exhaustionPerStamina"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaHungerExhaustionPerStamina::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.hunger.lowStaminaBonus"),
                        MoveConfig.INSTANCE.staminaHungerLowStaminaBonus.get())
                .setMin(0.0).setMax(10.0)
                .setDefaultValue(1.0)
                .setTooltip(desc("stamina.hunger.lowStaminaBonus"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaHungerLowStaminaBonus::set)
                .build());

        // ---- 滑铲耐力 ----
        stamina.addEntry(entryBuilder.startBooleanToggle(
                        label("stamina.slide.allowWhenEmpty"),
                        MoveConfig.INSTANCE.staminaSlideAllowWhenEmpty.get())
                .setDefaultValue(true)
                .setTooltip(desc("stamina.slide.allowWhenEmpty"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideAllowWhenEmpty::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.costOnStart"),
                        MoveConfig.INSTANCE.staminaSlideCostOnStart.get())
                .setMin(0.0).setMax(10000.0)
                .setDefaultValue(20.0)
                .setTooltip(desc("stamina.slide.costOnStart"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideCostOnStart::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.costPerTick"),
                        MoveConfig.INSTANCE.staminaSlideCostPerTick.get())
                .setMin(0.0).setMax(100.0)
                .setDefaultValue(0.4)
                .setTooltip(desc("stamina.slide.costPerTick"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideCostPerTick::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.thresholds.level1"),
                        MoveConfig.INSTANCE.staminaSlideLevel1Threshold.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.6)
                .setTooltip(desc("stamina.slide.thresholds.level1"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideLevel1Threshold::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.thresholds.level2"),
                        MoveConfig.INSTANCE.staminaSlideLevel2Threshold.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.3)
                .setTooltip(desc("stamina.slide.thresholds.level2"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideLevel2Threshold::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.speeds.level2Speed"),
                        MoveConfig.INSTANCE.staminaSlideLevel2Speed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.45)
                .setTooltip(desc("stamina.slide.speeds.level2Speed"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideLevel2Speed::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.slide.speeds.level3Speed"),
                        MoveConfig.INSTANCE.staminaSlideLevel3Speed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.3)
                .setTooltip(desc("stamina.slide.speeds.level3Speed"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaSlideLevel3Speed::set)
                .build());

        // ---- 飞扑耐力 ----
        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.dive.costOnStart"),
                        MoveConfig.INSTANCE.staminaDiveCostOnStart.get())
                .setMin(0.0).setMax(10000.0)
                .setDefaultValue(10.0)
                .setTooltip(desc("stamina.dive.costOnStart"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaDiveCostOnStart::set)
                .build());

        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.dive.costPerTick"),
                        MoveConfig.INSTANCE.staminaDiveCostPerTick.get())
                .setMin(0.0).setMax(100.0)
                .setDefaultValue(0.5)
                .setTooltip(desc("stamina.dive.costPerTick"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaDiveCostPerTick::set)
                .build());

        // ---- 探头耐力 ----
        stamina.addEntry(entryBuilder.startDoubleField(
                        label("stamina.peek.costPerTick"),
                        MoveConfig.INSTANCE.staminaPeekCostPerTick.get())
                .setMin(0.0).setMax(100.0)
                .setDefaultValue(0.3)
                .setTooltip(desc("stamina.peek.costPerTick"))
                .setSaveConsumer(MoveConfig.INSTANCE.staminaPeekCostPerTick::set)
                .build());
    }

    private static Component label(String key) {
        return Component.translatable("feimasmovements.configuration." + key);
    }

    private static Component desc(String key) {
        return Component.translatable("feimasmovements.configuration." + key + ".desc");
    }
}