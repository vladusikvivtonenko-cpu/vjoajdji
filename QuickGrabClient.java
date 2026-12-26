package com.example.quickgrab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class QuickGrabClient implements ClientModInitializer {
    /** Левый верхний слот основного инвентаря. Первый слот хотбара — 36. */
    private static final int TARGET_SLOT = 9;
    public static final int MAX_DELAY_TICKS = 20;
    /** Пауза между действиями в тиках: 1 тик = 50 мс. */
    public static int delayTicks = 1;
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("quickgrab.txt");

    public static KeyBinding key;

    private enum State { IDLE, OPENED, PICKED }

    private State state = State.IDLE;
    private InventoryScreen screen;
    private ClientPlayerEntity owner;
    private int wait;

    @Override
    public void onInitializeClient() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.quickgrab.grab", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.quickgrab"));
        load();
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private static void load() {
        try {
            if (Files.exists(CONFIG)) {
                int value = Integer.parseInt(Files.readString(CONFIG).trim());
                delayTicks = Math.max(1, Math.min(MAX_DELAY_TICKS, value));
            }
        } catch (IOException | NumberFormatException e) {
            delayTicks = 1;
        }
    }

    public static void save() {
        try {
            Files.writeString(CONFIG, Integer.toString(delayTicks));
        } catch (IOException e) {
            System.err.println("QuickGrab: config not saved: " + e.getMessage());
        }
    }

    private void tick(MinecraftClient client) {
        boolean pressed = false;
        while (key.wasPressed()) pressed = true; // лишние нажатия не копим

        if (state == State.IDLE) {
            if (pressed) start(client);
            return;
        }

        // Выход из мира, смерть, смена экрана или контейнера: прекращаем
        if (client.player != owner || client.interactionManager == null || !owner.isAlive()
                || client.currentScreen != screen
                || owner.currentScreenHandler != owner.playerScreenHandler) {
            reset();
            return;
        }

        if (--wait > 0) return;

        if (state == State.OPENED) pickUp(client);
        else finish();
    }

    private void start(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.interactionManager == null || client.currentScreen != null) return;

        if (player.isCreative() || player.isSpectator() || client.interactionManager.hasRidingInventory()) {
            message(player, "unavailable");
            return;
        }

        // То же, что делает игра при нажатии E
        client.getTutorialManager().onInventoryOpened();
        InventoryScreen inventory = new InventoryScreen(player);
        client.setScreen(inventory);

        if (client.currentScreen != inventory) {
            message(player, "not_opened");
            return;
        }
        owner = player;
        screen = inventory;
        state = State.OPENED;
        wait = delayTicks;
    }

    private void pickUp(MinecraftClient client) {
        var handler = owner.playerScreenHandler;
        if (!handler.getCursorStack().isEmpty() || !handler.getSlot(TARGET_SLOT).hasStack()) {
            message(owner, "nothing");
            close();
            return;
        }
        client.interactionManager.clickSlot(handler.syncId, TARGET_SLOT, 0, SlotActionType.PICKUP, owner);
        state = State.PICKED;
        wait = delayTicks;
    }

    private void finish() {
        // Если сервер отклонил клик и успел ответить за время паузы, он вернёт предмет в слот
        if (owner.playerScreenHandler.getCursorStack().isEmpty()) message(owner, "rejected");
        close();
    }

    private void close() {
        owner.closeHandledScreen();
        reset();
    }

    private void reset() {
        state = State.IDLE;
        screen = null;
        owner = null;
        wait = 0;
    }

    private static void message(ClientPlayerEntity player, String id) {
        player.sendMessage(Text.translatable("message.quickgrab." + id), true);
    }
}
