package com.feima.movements.client;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.StaminaTracker;
import com.feima.movements.config.MoveConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * 耐力数字显示 —— 硬编码样式。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code TickEvent.ClientTickEvent} + phase 过滤 → 直接监听
 *       {@link ClientTickEvent.Post}。</li>
 *   <li>{@code RenderGuiEvent.Post} 保留（NeoForge 1.21.1 仍有该类）；
 *       {@code getGuiGraphics()} 签名不变。</li>
 *   <li>{@code GuiGraphics} / {@code PoseStack} / {@code Mth} 不变。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID, value = Dist.CLIENT)
public final class StaminaDisplay {

    private StaminaDisplay() {}

    // ============================================================
    // 硬编码显示参数
    // ============================================================
    private static final int HOLD_TICKS = 20;
    private static final int FADE_TICKS = 20;
    private static final float SCALE = 1.5F;
    private static final int COLOR = 0xFFFFFF;
    private static final boolean SHADOW = true;

    private static int lastValue = -1;
    private static int holdRemaining = 0;

    // ============================================================
    // Tick
    // ============================================================
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !isEnabled()) {
            lastValue = -1;
            holdRemaining = 0;
            return;
        }

        int value = (int) Math.round(StaminaTracker.INSTANCE.get(player));

        if (lastValue < 0) {
            lastValue = value;
            holdRemaining = 0;
            return;
        }

        if (value != lastValue) {
            lastValue = value;
            holdRemaining = HOLD_TICKS;
        } else if (holdRemaining > 0) {
            holdRemaining--;
        }
    }

    // ============================================================
    // Render
    // ============================================================
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!isEnabled()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (holdRemaining <= 0) return;

        int alpha = 255;
        if (FADE_TICKS > 0 && holdRemaining < FADE_TICKS) {
            alpha = (int) (255L * holdRemaining / FADE_TICKS);
        }
        if (alpha <= 0) return;

        String text = String.valueOf(Math.round(StaminaTracker.INSTANCE.get(player)));
        int argb = (alpha << 24) | COLOR;

        GuiGraphics g = event.getGuiGraphics();

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        float cx = screenW / 2.0F;
        float cy = screenH - 60.0F;

        int textW = mc.font.width(text);
        int lineH = mc.font.lineHeight;

        PoseStack pose = g.pose();
        pose.pushPose();
        try {
            pose.translate(cx, cy, 0.0F);
            pose.scale(SCALE, SCALE, 1.0F);
            g.drawString(mc.font, text, -textW / 2, -lineH / 2, argb, SHADOW);
        } finally {
            pose.popPose();
        }
    }

    // ============================================================
    // 工具
    // ============================================================
    /**
     * 耐力被滑铲 / 飞扑 / 探头共用；趴下本身不消耗，但 proneEnabled
     * 是 diveEnabled 的总开关。
     *
     * <p>显示条件 = 存在至少一个「会消耗耐力」的动作处于开启状态：
     * <ul>
     *   <li>slide → 消耗；</li>
     *   <li>peek  → 消耗；</li>
     *   <li>prone + dive → 消耗（趴下不消耗，只有飞扑消耗）。</li>
     * </ul>
     * 只开 prone 关 dive 时不显示数字，避免「永远是满值」的误导。
     */
    private static boolean isEnabled() {
        if (!MoveConfig.INSTANCE.staminaEnabled.get()) return false;
        return MoveConfig.INSTANCE.slideEnabled.get()
            || MoveConfig.INSTANCE.peekEnabled.get()
            || (MoveConfig.INSTANCE.proneEnabled.get()
                && MoveConfig.INSTANCE.diveEnabled.get());
    }
}