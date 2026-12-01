package com.example.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

// защита: пока код не введён, визуалы не работают
@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class Lock {
    // здесь хранится не сам код, а его SHA-256
    private static final String HASH = "c8b59b0888a86bb18600fe64b6cbdef47ca4016227ec0f602369b2563d86ead8";
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("crazyvisuals-key.txt");
    static boolean unlocked = readSaved();
    private static boolean asked;

    private static boolean readSaved() {
        try {
            return Files.exists(FILE) && Files.readString(FILE).trim().equals(HASH);
        } catch (IOException e) {
            return false;
        }
    }

    private static String sha256(String text) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : bytes) out.append(String.format("%02x", b & 255));
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    static boolean tryCode(String code) {
        if (!sha256(code.trim()).equals(HASH)) return false;
        unlocked = true;
        ClientEvents.enabled = true;
        try {
            Files.writeString(FILE, HASH);
        } catch (IOException ignored) {
        }
        return true;
    }

    static void ask() {
        Minecraft.getInstance().setScreen(new CodeScreen());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (unlocked) return;
        ClientEvents.enabled = false;
        Minecraft mc = Minecraft.getInstance();
        // при первом входе в мир сразу спрашиваем код
        if (e.phase == TickEvent.Phase.END && !asked && mc.player != null && mc.screen == null) {
            asked = true;
            ask();
        }
    }

    static class CodeScreen extends Screen {
        private EditBox box;
        private String message = "";

        CodeScreen() {
            super(Component.literal("CrazyVisuals"));
        }

        @Override
        protected void init() {
            box = new EditBox(font, width / 2 - 90, height / 2 - 8, 180, 20, Component.literal("Код"));
            box.setMaxLength(32);
            addRenderableWidget(box);
            setInitialFocus(box);
            addRenderableWidget(new ClientEvents.FancyButton(width / 2 - 90, height / 2 + 20, 180, () -> "Войти", this::submit));
        }

        private void submit() {
            if (tryCode(box.getValue())) {
                onClose();
            } else {
                message = "Неверный код";
                box.setValue("");
            }
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (key == 257 || key == 335) { // Enter
                submit();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public void tick() {
            box.tick();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            g.fill(0, 0, width, height, 0xC0000000);
            int x = width / 2 - 120, y = height / 2 - 56;
            g.fill(x, y, x + 240, y + 118, 0xE00C0E18);
            g.renderOutline(x, y, 240, 118, 0xFF000000 | (ClientEvents.accent() & 0xFFFFFF));
            g.drawCenteredString(font, "CRAZYVISUALS", width / 2, y + 12, ClientEvents.accent());
            g.drawCenteredString(font, "Введи код доступа", width / 2, y + 30, 0xFFFFFFFF);
            g.drawCenteredString(font, message, width / 2, y + 102, 0xFFFF5555);
            super.render(g, mouseX, mouseY, partial);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
