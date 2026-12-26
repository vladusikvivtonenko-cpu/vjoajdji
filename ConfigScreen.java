package com.example.quickgrab;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class ConfigScreen extends Screen {
    private final Screen parent;
    private ButtonWidget keyButton;
    private boolean listening;

    public ConfigScreen(Screen parent) {
        super(Text.translatable("screen.quickgrab.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        keyButton = addDrawableChild(ButtonWidget.builder(label(), b -> {
            listening = true;
            b.setMessage(Text.translatable("screen.quickgrab.press"));
        }).dimensions(width / 2 - 100, height / 2 - 10, 200, 20).build());

        int max = QuickGrabClient.MAX_DELAY_TICKS;
        double start = (QuickGrabClient.delayTicks - 1) / (double) (max - 1);
        addDrawableChild(new SliderWidget(width / 2 - 100, height / 2 + 14, 200, 20, delayLabel(), start) {
            @Override
            protected void updateMessage() {
                setMessage(delayLabel());
            }

            @Override
            protected void applyValue() {
                QuickGrabClient.delayTicks = 1 + (int) Math.round(value * (max - 1));
            }
        });

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(width / 2 - 100, height / 2 + 42, 200, 20).build());
    }

    private Text label() {
        return Text.translatable("screen.quickgrab.key", QuickGrabClient.key.getBoundKeyLocalizedText());
    }

    private Text delayLabel() {
        return Text.translatable("screen.quickgrab.delay", QuickGrabClient.delayTicks * 50);
    }

    private void bind(InputUtil.Key newKey) {
        QuickGrabClient.key.setBoundKey(newKey);
        KeyBinding.updateKeysByCode();
        client.options.write();
        listening = false;
        keyButton.setMessage(label());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!listening) return super.keyPressed(keyCode, scanCode, modifiers);
        // Esc снимает назначение
        bind(keyCode == GLFW.GLFW_KEY_ESCAPE ? InputUtil.UNKNOWN_KEY : InputUtil.fromKeyCode(keyCode, scanCode));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!listening) return super.mouseClicked(mouseX, mouseY, button);
        bind(InputUtil.Type.MOUSE.createFromCode(button));
        return true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 40, 0xFFFFFF);
    }

    @Override
    public void close() {
        QuickGrabClient.save();
        client.setScreen(parent);
    }
}
