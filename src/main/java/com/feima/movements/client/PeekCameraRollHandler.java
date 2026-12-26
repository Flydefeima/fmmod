package com.feima.movements.client;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 探头相机屏幕绕视线轴 roll。
 *
 * <p>用 {@link ViewportEvent.ComputeCameraAngles}，
 * 参数里带 roll，setRoll() 会被后续渲染直接消费。
 *
 * <p>第一人称：始终应用 roll。
 * <p>第三人称：默认不应用（相机保持水平，倾斜只体现在玩家模型上）。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code ViewportEvent.ComputeCameraAngles} 路径迁移到
 *       {@code net.neoforged.neoforge.client.event}；
 *       API（{@code getCamera()} / {@code getPartialTick()} /
 *       {@code getRoll()} / {@code setRoll(float)}）全部保留。</li>
 *   <li>{@code @Mod.EventBusSubscriber} → {@code @EventBusSubscriber}。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.CLIENT)
public final class PeekCameraRollHandler {

    private PeekCameraRollHandler() {}

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Entity entity = event.getCamera().getEntity();
        if (!(entity instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        // 第三人称默认不翻转相机；只有配置开关打开时才应用 roll。
        // 第一人称不受该开关影响，始终应用。
        boolean firstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        if (!firstPerson && !MoveConfig.INSTANCE.peekThirdPersonCameraRoll.get()) {
            return;
        }

        float partial = (float) event.getPartialTick();
        double offset = PeekAction.INSTANCE.smoothOffset(player, partial);
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0.0 || Math.abs(offset) < 1.0E-4) return;

        float ratio = (float) (offset / max);
        float roll = ratio * MoveConfig.INSTANCE.peekAngleFirstPerson.get().floatValue();

        // 累加到原 roll 上，不覆盖
        event.setRoll(event.getRoll() + roll);
    }
}