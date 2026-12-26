package com.feima.movements.client.compat.cloth;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * 未安装 Cloth Config 时展示的提示界面。
 *
 * <p>仅在玩家点击 Mods 菜单中 Feima's Movements 的 Config 按钮、且
 * {@code cloth_config} 未加载（或加载版本过老、屏幕构造失败）时出现。
 * 只引用 Minecraft / NeoForge 类，不引用任何 Cloth Config API，
 * 因此可以在未装 Cloth Config 时安全实例化。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>{@code renderBackground(GuiGraphics)} 单参数重载在 1.21.1 中
 *       <b>已移除</b>（1.20.1 中它是 deprecated 简化版本）。改为不显式调用——
 *       {@code super.render(gfx, mouseX, mouseY, delta)} 内部会自动调用
 *       {@code renderBackground(gfx, mouseX, mouseY, delta)} 绘制模糊/暗色背景。
 *       与旧版行为（单/四参数两次重复绘制）视觉一致，避免 double 背景绘制。</li>
 *   <li>其余 API 全部保留：{@code Button.builder(...).bounds(...).build()}、
 *       {@code addRenderableWidget}、{@code GuiGraphics.drawCenteredString}、
 *       {@code CommonComponents.GUI_BACK}、{@code onClose} /
 *       {@code shouldCloseOnEsc}、{@code minecraft.setScreen(parent)}。</li>
 * </ul>
 */
public final class FeimaMissingClothConfigScreen extends Screen {

    private final Screen parent;

    public FeimaMissingClothConfigScreen(Screen parent) {
        super(Component.translatable("config.feimasmovements.missing_cloth_config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(
                CommonComponents.GUI_BACK,
                b -> onClose()
        ).bounds(width / 2 - 100, height - 40, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float delta) {
        // super.render 内部会自动调用 renderBackground(gfx, mouseX, mouseY, delta)，
        // 无需再显式调用（旧版中显式调用是 deprecated 单参数版，与 super 内部
        // 的四参数版会 double 绘制背景，视觉一致但多一次开销）。
        super.render(gfx, mouseX, mouseY, delta);

        int centerX = width / 2;
        int y = height / 2 - 30;

        gfx.drawCenteredString(font, title, centerX, y, 0xFFAA00);
        gfx.drawCenteredString(
                font,
                Component.translatable("config.feimasmovements.missing_cloth_config.message"),
                centerX, y + 20, 0xAAAAAA);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}