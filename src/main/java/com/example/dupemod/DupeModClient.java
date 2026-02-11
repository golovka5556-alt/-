
package com.example.dupemod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.*;

public class DupeModClient implements ClientModInitializer {

    private static KeyBinding openGuiKey;
    private static long lastDupe = 0;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("dupemod.json").toFile();

    public static boolean dupeEnabled = true;
    public static long cooldownMs = 3000;

    @Override
    public void onInitializeClient() {

        loadConfig();

        openGuiKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.dupemod.open_gui",
                        GLFW.GLFW_KEY_RIGHT_SHIFT,
                        "category.dupemod"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                client.setScreen(new DupeScreen());
            }
        });

        ClientSendMessageEvents.ALLOW_CHAT_MESSAGE.register(message -> {

            if (!message.equalsIgnoreCase(".dupe")) return true;
            if (!dupeEnabled) return false;

            var player = MinecraftClient.getInstance().player;
            if (player == null) return false;

            long now = System.currentTimeMillis();
            if (now - lastDupe < cooldownMs) {
                player.sendMessage(Text.literal("§cКулдаун активен"), false);
                return false;
            }

            ItemStack offhand = player.getOffHandStack();
            if (offhand.isEmpty()) {
                player.sendMessage(Text.literal("§cЛевая рука пуста"), false);
                return false;
            }

            ItemStack copy = offhand.copy();
            if (!player.getInventory().insertStack(copy)) {
                player.dropItem(copy, false);
            }

            lastDupe = now;
            player.sendMessage(Text.literal("§aДюп выполнен"), false);
            return false;
        });
    }

    private static void loadConfig() {
        try {
            if (!CONFIG_FILE.exists()) {
                saveConfig();
                return;
            }
            Reader reader = new FileReader(CONFIG_FILE);
            ConfigData data = GSON.fromJson(reader, ConfigData.class);
            dupeEnabled = data.dupeEnabled;
            cooldownMs = data.cooldownMs;
            reader.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveConfig() {
        try {
            Writer writer = new FileWriter(CONFIG_FILE);
            GSON.toJson(new ConfigData(dupeEnabled, cooldownMs), writer);
            writer.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static class ConfigData {
        boolean dupeEnabled;
        long cooldownMs;

        ConfigData(boolean dupeEnabled, long cooldownMs) {
            this.dupeEnabled = dupeEnabled;
            this.cooldownMs = cooldownMs;
        }
    }

    private static class DupeScreen extends Screen {

        protected DupeScreen() {
            super(Text.literal("Dupe Mod"));
        }

        @Override
        protected void init() {

            int x = width / 2;
            int y = height / 2;

            addDrawableChild(ButtonWidget.builder(
                    Text.literal("Dupe: " + (dupeEnabled ? "ON" : "OFF")),
                    button -> {
                        dupeEnabled = !dupeEnabled;
                        button.setMessage(Text.literal("Dupe: " + (dupeEnabled ? "ON" : "OFF")));
                        saveConfig();
                    }
            ).dimensions(x - 60, y - 10, 120, 20).build());

            addDrawableChild(ButtonWidget.builder(
                    Text.literal("Close"),
                    button -> close()
            ).dimensions(x - 40, y + 20, 80, 20).build());
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            renderBackground(context);
            context.drawCenteredTextWithShadow(textRenderer,
                    "Dupe Mod Settings",
                    width / 2,
                    height / 2 - 40,
                    0xFFFFFF);
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
