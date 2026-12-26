package com.feima.movements.client.compat.cloth;

import com.feima.movements.config.MoveConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class FeimaPeekClothConfig {

    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory peek = root.getOrCreateCategory(
                Component.translatable("config.feimasmovements.category.peek"));

        // 1. 上下半身分离探头置顶
        peek.addEntry(entryBuilder.startBooleanToggle(
                        label("peek.splitBody"),
                        MoveConfig.INSTANCE.peekSplitBody.get())
                .setDefaultValue(false)
                .setTooltip(desc("peek.splitBody"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekSplitBody::set)
                .build());

        peek.addEntry(entryBuilder.startBooleanToggle(
                        label("peek.lastPressWins"),
                        MoveConfig.INSTANCE.peekLastPressWins.get())
                .setDefaultValue(true)
                .setTooltip(desc("peek.lastPressWins"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekLastPressWins::set)
                .build());

        peek.addEntry(entryBuilder.startDoubleField(
                        label("peek.distance"),
                        MoveConfig.INSTANCE.peekDistance.get())
                .setMin(0.0).setMax(2.0)
                .setDefaultValue(0.3)
                .setTooltip(desc("peek.distance"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekDistance::set)
                .build());

        peek.addEntry(entryBuilder.startDoubleField(
                        label("peek.firstPersonCameraMultiplier"),
                        MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get())
                .setMin(0.0).setMax(5.0)
                .setDefaultValue(2.2)
                .setTooltip(desc("peek.firstPersonCameraMultiplier"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier::set)
                .build());

        // 2. 第一人称旋转角度放到第三人称旋转角度上面
        peek.addEntry(entryBuilder.startDoubleField(
                        label("peek.angleFirstPerson"),
                        MoveConfig.INSTANCE.peekAngleFirstPerson.get())
                .setMin(0.0).setMax(90.0)
                .setDefaultValue(15.0)
                .setTooltip(desc("peek.angleFirstPerson"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekAngleFirstPerson::set)
                .build());

        peek.addEntry(entryBuilder.startDoubleField(
                        label("peek.angleThirdPerson"),
                        MoveConfig.INSTANCE.peekAngleThirdPerson.get())
                .setMin(0.0).setMax(90.0)
                .setDefaultValue(15.0)
                .setTooltip(desc("peek.angleThirdPerson"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekAngleThirdPerson::set)
                .build());

        peek.addEntry(entryBuilder.startBooleanToggle(
                        label("peek.thirdPersonCameraRoll"),
                        MoveConfig.INSTANCE.peekThirdPersonCameraRoll.get())
                .setDefaultValue(false)
                .setTooltip(desc("peek.thirdPersonCameraRoll"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekThirdPersonCameraRoll::set)
                .build());

        peek.addEntry(entryBuilder.startDoubleField(
                        label("peek.transitionSeconds"),
                        MoveConfig.INSTANCE.peekTransitionSeconds.get())
                .setMin(0.0).setMax(2.0)
                .setDefaultValue(0.32)
                .setTooltip(desc("peek.transitionSeconds"))
                .setSaveConsumer(MoveConfig.INSTANCE.peekTransitionSeconds::set)
                .build());
    }

    private static Component label(String key) {
        return Component.translatable("feimasmovements.configuration." + key);
    }

    private static Component desc(String key) {
        return Component.translatable("feimasmovements.configuration." + key + ".desc");
    }
}