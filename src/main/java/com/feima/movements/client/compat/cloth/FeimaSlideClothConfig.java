package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class FeimaSlideClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory slide = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.slide"));

        // ---- 基础 ----
        slide.addEntry(entryBuilder.startBooleanToggle(
                        label("slide.holdEnabled"),
                        MoveConfig.INSTANCE.slideHoldEnabled.get())
                .setDefaultValue(false)
                .setTooltip(desc("slide.holdEnabled"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideHoldEnabled::set)
                .build());

        slide.addEntry(entryBuilder.startBooleanToggle(
                        label("slide.requireSprint"),
                        MoveConfig.INSTANCE.requireSprint.get())
                .setDefaultValue(false)
                .setTooltip(desc("slide.requireSprint"))
                .setSaveConsumer(MoveConfig.INSTANCE.requireSprint::set)
                .build());

        slide.addEntry(entryBuilder.startBooleanToggle(
                        label("slide.slideParticle"),
                        MoveConfig.INSTANCE.slideParticle.get())
                .setDefaultValue(true)
                .setTooltip(desc("slide.slideParticle"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideParticle::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.startSpeed"),
                        MoveConfig.INSTANCE.startSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.6)
                .setTooltip(desc("slide.startSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.startSpeed::set)
                .build());

        slide.addEntry(entryBuilder.startIntField(
                        label("slide.decayDelay"),
                        MoveConfig.INSTANCE.decayDelay.get())
                .setMin(0).setMax(200)
                .setDefaultValue(3)
                .setTooltip(desc("slide.decayDelay"))
                .setSaveConsumer(MoveConfig.INSTANCE.decayDelay::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.friction"),
                        MoveConfig.INSTANCE.friction.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.9)
                .setTooltip(desc("slide.friction"))
                .setSaveConsumer(MoveConfig.INSTANCE.friction::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.endSpeed"),
                        MoveConfig.INSTANCE.endSpeed.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.2)
                .setTooltip(desc("slide.endSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.endSpeed::set)
                .build());

        slide.addEntry(entryBuilder.startIntField(
                        label("slide.slideTriggerCd"),
                        MoveConfig.INSTANCE.slideTriggerCd.get())
                .setMin(0).setMax(200)
                .setDefaultValue(22)
                .setTooltip(desc("slide.slideTriggerCd"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideTriggerCd::set)
                .build());

        // ---- 转向 ----
        slide.addEntry(entryBuilder.startBooleanToggle(
                        label("slide.steering.followLook"),
                        MoveConfig.INSTANCE.followLook.get())
                .setDefaultValue(true)
                .setTooltip(desc("slide.steering.followLook"))
                .setSaveConsumer(MoveConfig.INSTANCE.followLook::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.steering.turnFactor"),
                        MoveConfig.INSTANCE.turnFactor.get())
                .setMin(0.0).setMax(1.0)
                .setDefaultValue(0.5)
                .setTooltip(desc("slide.steering.turnFactor"))
                .setSaveConsumer(MoveConfig.INSTANCE.turnFactor::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.steering.maxTurnOffset"),
                        MoveConfig.INSTANCE.maxTurnOffset.get())
                .setMin(0.0).setMax(180.0)
                .setDefaultValue(45.0)
                .setTooltip(desc("slide.steering.maxTurnOffset"))
                .setSaveConsumer(MoveConfig.INSTANCE.maxTurnOffset::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.steering.turnOffsetZeroYaw"),
                        MoveConfig.INSTANCE.turnOffsetZeroYaw.get())
                .setMin(0.0).setMax(180.0)
                .setDefaultValue(120.0)
                .setTooltip(desc("slide.steering.turnOffsetZeroYaw"))
                .setSaveConsumer(MoveConfig.INSTANCE.turnOffsetZeroYaw::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.steering.turnSpeed"),
                        MoveConfig.INSTANCE.turnSpeed.get())
                .setMin(0.0).setMax(30.0)
                .setDefaultValue(3.0)
                .setTooltip(desc("slide.steering.turnSpeed"))
                .setSaveConsumer(MoveConfig.INSTANCE.turnSpeed::set)
                .build());

        // ---- 滑铲跳 ----
        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.jump.slideJumpForward"),
                        MoveConfig.INSTANCE.slideJumpForward.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.5)
                .setTooltip(desc("slide.jump.slideJumpForward"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideJumpForward::set)
                .build());

        slide.addEntry(entryBuilder.startDoubleField(
                        label("slide.jump.slideJumpUp"),
                        MoveConfig.INSTANCE.slideJumpUp.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(0.42)
                .setTooltip(desc("slide.jump.slideJumpUp"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideJumpUp::set)
                .build());

        slide.addEntry(entryBuilder.startBooleanToggle(
                        label("slide.jump.slideJumpFollowLook"),
                        MoveConfig.INSTANCE.slideJumpFollowLook.get())
                .setDefaultValue(true)
                .setTooltip(desc("slide.jump.slideJumpFollowLook"))
                .setSaveConsumer(MoveConfig.INSTANCE.slideJumpFollowLook::set)
                .build());
    }

    private static Component label(String key) {
        return Component.translatable("feimasmovements.configuration." + key);
    }

    private static Component desc(String key) {
        return Component.translatable("feimasmovements.configuration." + key + ".desc");
    }
}