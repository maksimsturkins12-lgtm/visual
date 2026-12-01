package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Properties;
import java.util.function.Supplier;

// второе меню: FPS-буст, зум, CPS, профили, Toggle Sprint
@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class Tools {
    static final Extra.Opt QUALITY = new Extra.Opt("quality", "Качество визуалов", 0, "Быстро", "Средне", "Красиво");

    // значение под выбранное качество
    static int pick(int fast, int medium, int pretty) {
        return QUALITY.v == 0 ? fast : QUALITY.v == 1 ? medium : pretty;
    }

    static final Extra.Opt LOW_HP = new Extra.Opt("lowHp", "Красный экран при HP < 30%", 1, "Выкл", "Вкл", "Сильный");
    private static final net.minecraft.resources.ResourceLocation VIGNETTE = Tex.of("gui/vignette");

    @SubscribeEvent
    public static void lowHealth(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientEvents.enabled || LOW_HP.v == 0 || mc.player == null || mc.options.hideGui || !mc.player.isAlive()) return;
        float part = mc.player.getHealth() / mc.player.getMaxHealth();
        if (part >= 0.3f) return;
        // чем меньше здоровья, тем краснее и быстрее пульс
        float danger = 1 - part / 0.3f;
        float beat = (float) Math.abs(Math.sin(System.currentTimeMillis() % 100000L / (280.0 - danger * 140)));
        float alpha = Math.min(1, (0.45f + 0.35f * danger + 0.2f * beat) * (LOW_HP.v == 2 ? 1.25f : 0.8f));
        GuiGraphics g = e.getGuiGraphics();
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(0.85f, 0, 0.02f, alpha);
        g.blit(VIGNETTE, 0, 0, g.guiWidth(), g.guiHeight(), 0, 0, 256, 256, 256, 256);
        if (LOW_HP.v == 2) g.blit(VIGNETTE, 0, 0, g.guiWidth(), g.guiHeight(), 0, 0, 256, 256, 256, 256);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    static final Extra.Opt SPRINT = new Extra.Opt("toggleSprint", "Toggle Sprint", 0, "Выкл", "Вкл");
    static final Extra.Opt CPS = new Extra.Opt("cps", "Счётчик CPS", 1, "Выкл", "Вкл");
    static final Extra.Opt ZOOM = new Extra.Opt("zoom", "Зум (держи C)", 1, "Выкл", "Вкл");
    static final Extra.Opt ZOOM_POWER = new Extra.Opt("zoomPower", "Приближение", 1, "x2", "x4", "x6", "x10");
    static final Extra.Opt ZOOM_SMOOTH = new Extra.Opt("zoomSmooth", "Плавный зум", 1, "Выкл", "Вкл");

    static final KeyMapping MENU2 = new KeyMapping("CrazyVisuals menu 2",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_BACKSLASH, "CrazyVisuals");
    static final KeyMapping ZOOM_KEY = new KeyMapping("CrazyVisuals zoom",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "CrazyVisuals");

    @Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MENU2);
            e.register(ZOOM_KEY);
        }
    }

    private static Path config(String name) {
        return FMLPaths.CONFIGDIR.get().resolve(name);
    }

    private static Properties read(Path file) {
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            } catch (IOException ignored) {
            }
        }
        return p;
    }

    // ---------- FPS-буст ----------
    // прежние настройки лежат в файле, пока буст включён
    private static final String BOOST_FILE = "crazyvisuals-boost.properties";

    static boolean boosted() {
        return Files.exists(config(BOOST_FILE));
    }

    static void toggleBoost() {
        Options o = Minecraft.getInstance().options;
        if (!boosted()) {
            Properties p = new Properties();
            p.setProperty("particles", o.particles().get().name());
            p.setProperty("clouds", o.cloudStatus().get().name());
            p.setProperty("graphics", o.graphicsMode().get().name());
            p.setProperty("shadows", "" + o.entityShadows().get());
            p.setProperty("distance", "" + o.entityDistanceScaling().get());
            p.setProperty("hitCount", "" + Extra.HIT_COUNT.v);
            p.setProperty("trailLength", "" + Extra.TRAIL_LENGTH.v);
            p.setProperty("menuParticles", "" + Extra.SNOW.v);
            try (OutputStream out = Files.newOutputStream(config(BOOST_FILE))) {
                p.store(out, "before FPS boost");
            } catch (IOException e) {
                return;
            }
            o.particles().set(ParticleStatus.MINIMAL);
            o.cloudStatus().set(CloudStatus.OFF);
            o.graphicsMode().set(GraphicsStatus.FAST);
            o.entityShadows().set(false);
            o.entityDistanceScaling().set(0.75);
            Extra.HIT_COUNT.v = 0;
            Extra.TRAIL_LENGTH.v = 0;
            Extra.SNOW.v = 0;
        } else {
            Properties p = read(config(BOOST_FILE));
            try {
                o.particles().set(ParticleStatus.valueOf(p.getProperty("particles", "ALL")));
                o.cloudStatus().set(CloudStatus.valueOf(p.getProperty("clouds", "FANCY")));
                o.graphicsMode().set(GraphicsStatus.valueOf(p.getProperty("graphics", "FANCY")));
                o.entityShadows().set(Boolean.parseBoolean(p.getProperty("shadows", "true")));
                o.entityDistanceScaling().set(Double.parseDouble(p.getProperty("distance", "1.0")));
                Extra.HIT_COUNT.v = Integer.parseInt(p.getProperty("hitCount", "1"));
                Extra.TRAIL_LENGTH.v = Integer.parseInt(p.getProperty("trailLength", "1"));
                Extra.SNOW.v = Integer.parseInt(p.getProperty("menuParticles", "1"));
            } catch (IllegalArgumentException ignored) {
            }
            try {
                Files.deleteIfExists(config(BOOST_FILE));
            } catch (IOException ignored) {
            }
        }
        o.save();
        Extra.save();
    }

    // ---------- профили ----------
    private static String message = "";

    static void saveProfile(int n) {
        ClientEvents.save();
        Extra.save();
        try {
            Files.copy(config("visuals.properties"), config("cv-profile" + n + "-a.properties"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(config("crazyvisuals.properties"), config("cv-profile" + n + "-b.properties"), StandardCopyOption.REPLACE_EXISTING);
            message = "Профиль " + n + " сохранён";
        } catch (IOException e) {
            message = "Не получилось сохранить профиль " + n;
        }
    }

    static void loadProfile(int n) {
        Path a = config("cv-profile" + n + "-a.properties"), b = config("cv-profile" + n + "-b.properties");
        if (!Files.exists(a) || !Files.exists(b)) {
            message = "Профиль " + n + " пустой: сначала сохрани";
            return;
        }
        try {
            Files.copy(a, config("visuals.properties"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            message = "Не получилось загрузить профиль " + n;
            return;
        }
        ClientEvents.load();
        Properties p = read(b);
        for (Extra.Opt o : Extra.ALL) {
            try {
                int v = Integer.parseInt(p.getProperty(o.key, "" + o.v));
                if (v >= 0 && v < o.values.length) o.v = v;
            } catch (NumberFormatException ignored) {
            }
        }
        Extra.save();
        message = "Профиль " + n + " загружен";
    }

    // ---------- Toggle Sprint ----------
    private static boolean holdingSprint;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (MENU2.consumeClick()) {
            if (mc.screen == null) {
                if (Lock.unlocked) mc.setScreen(new SecondMenu());
                else Lock.ask();
            }
        }
        // если в игре уже включён свой режим «переключение бега», не мешаем ему
        boolean run = ClientEvents.enabled && SPRINT.v == 1 && mc.player != null && mc.screen == null
                && !mc.options.toggleSprint().get() && mc.options.keyUp.isDown();
        if (run) {
            mc.options.keySprint.setDown(true);
            holdingSprint = true;
        } else if (holdingSprint) {
            mc.options.keySprint.setDown(false);
            holdingSprint = false;
        }
    }

    // ---------- зум ----------
    private static double zoom = 1;
    private static long lastFrame;

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        boolean active = ClientEvents.enabled && ZOOM.v == 1 && ZOOM_KEY.isDown() && Minecraft.getInstance().screen == null;
        double goal = active ? 1.0 / new int[]{2, 4, 6, 10}[ZOOM_POWER.v] : 1;
        long now = System.currentTimeMillis();
        double step = Math.min(1, (now - lastFrame) / 70.0);
        lastFrame = now;
        zoom = ZOOM_SMOOTH.v == 1 ? zoom + (goal - zoom) * step : goal;
        e.setFOV(e.getFOV() * zoom);
    }

    // ---------- CPS ----------
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();

    @SubscribeEvent
    public static void click(InputEvent.MouseButton.Post e) {
        if (e.getAction() != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) return;
        if (e.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) LEFT.add(System.currentTimeMillis());
        if (e.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) RIGHT.add(System.currentTimeMillis());
    }

    private static int count(ArrayDeque<Long> clicks) {
        long old = System.currentTimeMillis() - 1000;
        while (!clicks.isEmpty() && clicks.peekFirst() < old) clicks.pollFirst();
        return clicks.size();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        int left = count(LEFT), right = count(RIGHT);
        if (!ClientEvents.enabled || CPS.v == 0 || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        String text = "CPS: " + left + " | " + right;
        g.fill(4, 44, 134, 58, 0x90000000);
        g.fill(4, 44, 6, 58, ClientEvents.accent());
        g.drawString(mc.font, text, 10, 47, 0xFFFFFFFF);
    }

    // ---------- само меню ----------
    static class SecondMenu extends Screen {
        private int row;

        SecondMenu() {
            super(Component.literal("CrazyVisuals 2"));
            message = "";
        }

        @Override
        protected void init() {
            row = 0;
            button(() -> "FPS-буст: " + (boosted() ? "Вкл" : "Выкл"), Tools::toggleBoost);
            option(QUALITY);
            option(SPRINT);
            option(LOW_HP);
            option(CPS);
            option(ZOOM);
            option(ZOOM_POWER);
            option(ZOOM_SMOOTH);
            for (int i = 1; i <= 3; i++) {
                final int n = i;
                int y = height / 2 - 82 + row++ * 20;
                addRenderableWidget(new ClientEvents.FancyButton(width / 2 - 108, y, 105, () -> "Сохранить " + n, () -> saveProfile(n)));
                addRenderableWidget(new ClientEvents.FancyButton(width / 2 + 3, y, 105, () -> "Загрузить " + n, () -> loadProfile(n)));
            }
            button(() -> "Главное меню мода", () -> Minecraft.getInstance().setScreen(new ClientEvents.MenuScreen()));
        }

        private void button(Supplier<String> label, Runnable action) {
            addRenderableWidget(new ClientEvents.FancyButton(width / 2 - 108, height / 2 - 82 + row++ * 20, 216, label, action));
        }

        private void option(Extra.Opt o) {
            button(o::label, o::next);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            g.fill(0, 0, width, height, 0x80000000);
            Extra.menuEffects(g, width, height);
            int x1 = width / 2 - 125, x2 = width / 2 + 125, y1 = height / 2 - 112, y2 = height / 2 + 178;
            g.fill(x1, y1, x2, y2, 0xC80C0E18);
            g.fill(x1, y1 + 24, x2, y1 + 25, ClientEvents.accent());
            g.renderOutline(x1 - 1, y1 - 1, x2 - x1 + 2, y2 - y1 + 2, 0x90000000 | (ClientEvents.accent() & 0xFFFFFF));
            g.drawCenteredString(font, "ИНСТРУМЕНТЫ", width / 2, y1 + 8, ClientEvents.accent());
            super.render(g, mouseX, mouseY, partial);
            g.drawCenteredString(font, message, width / 2, y2 - 11, 0xFFD0D4E8);
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (MENU2.matches(key, scan)) {
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
