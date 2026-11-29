package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class ClientEvents {
    static final KeyMapping MENU = new KeyMapping("Visuals menu",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Visuals");
    static final KeyMapping TOGGLE = new KeyMapping("Visuals on/off",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "Visuals");

    static final String[] COLOR_NAMES = {"Голубой", "Розовый", "Зелёный", "Жёлтый", "Фиолетовый"};
    static final int[] COLORS = {0xFF55FFFF, 0xFFFF66CC, 0xFF55FF77, 0xFFFFDD44, 0xFFAA66FF};
    static final String[] TRAIL_NAMES = {"Выкл", "Свет", "Сердечки", "Пламя", "Ноты"};
    static final SimpleParticleType[] TRAILS = {null, ParticleTypes.END_ROD, ParticleTypes.HEART,
            ParticleTypes.FLAME, ParticleTypes.NOTE};
    static final String[] HIT_NAMES = {"Выкл", "Магия", "Криты", "Сердечки", "Пламя"};
    static final SimpleParticleType[] HITS = {null, ParticleTypes.ENCHANTED_HIT, ParticleTypes.CRIT,
            ParticleTypes.HEART, ParticleTypes.FLAME};
    static final String[] SKY_NAMES = {"Обычное", "Закат", "Космос", "Розовое", "Аврора", "Кровавое"};
    // верх неба, горизонт
    static final int[][] SKIES = {null, {0x2B2F77, 0xFF8844}, {0x02020A, 0x1A1040},
            {0xB06AD9, 0xFFC1E3}, {0x04122B, 0x2EE6A6}, {0x1A0000, 0xB01818}};
    static final String[] TIME_NAMES = {"Обычное", "День", "Закат", "Ночь"};
    static final long[] TIMES = {-1, 6000, 12500, 18000};
    static final String[] ON_OFF = {"Выкл", "Вкл"};

    // настройки
    static boolean enabled = true;
    static int color = 0, trail = 1, hit = 1, sky = 0, time = 0;
    static int hud = 1, crosshair = 1, target = 1, blur = 1;
    static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("visuals.properties");

    static {
        load();
    }

    static int accent() {
        return COLORS[color];
    }

    static void load() {
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
        } catch (IOException ex) {
            return;
        }
        color = read(p, "color", color, COLORS.length);
        trail = read(p, "trail", trail, TRAILS.length);
        hit = read(p, "hit", hit, HITS.length);
        sky = read(p, "sky", sky, SKIES.length);
        time = read(p, "time", time, TIMES.length);
        hud = read(p, "hud", hud, 2);
        crosshair = read(p, "crosshair", crosshair, 2);
        target = read(p, "target", target, 2);
        blur = read(p, "blur", blur, 2);
    }

    static int read(Properties p, String key, int def, int size) {
        try {
            int v = Integer.parseInt(p.getProperty(key, String.valueOf(def)));
            return v >= 0 && v < size ? v : def;
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("color", "" + color);
        p.setProperty("trail", "" + trail);
        p.setProperty("hit", "" + hit);
        p.setProperty("sky", "" + sky);
        p.setProperty("time", "" + time);
        p.setProperty("hud", "" + hud);
        p.setProperty("crosshair", "" + crosshair);
        p.setProperty("target", "" + target);
        p.setProperty("blur", "" + blur);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            p.store(out, "Visuals");
        } catch (IOException ignored) {
        }
    }

    @Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MENU);
            e.register(TOGGLE);
        }
    }

    // ---------- меню ----------
    static class FancyButton extends AbstractButton {
        private final Supplier<String> label;
        private final Runnable action;
        private float glow;

        FancyButton(int x, int y, int w, Supplier<String> label, Runnable action) {
            super(x, y, w, 20, Component.literal(label.get()));
            this.label = label;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
            setMessage(Component.literal(label.get()));
            save();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            // плавная подсветка при наведении
            glow += ((isHoveredOrFocused() ? 1f : 0f) - glow) * 0.2f;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int grow = Math.round(glow * 3);
            int rgb = accent() & 0xFFFFFF;
            g.fill(x - grow, y, x + w + grow, y + h, 0xA0101018);
            g.fill(x - grow, y, x + w + grow, y + h, ((int) (glow * 70) << 24) | rgb);
            g.fill(x - grow, y, x - grow + 2, y + h, accent());
            int line = (int) ((w + grow * 2) * glow);
            g.fill(x + w / 2 - line / 2, y + h - 1, x + w / 2 + line / 2, y + h, accent());
            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x + w / 2, y + 6,
                    glow > 0.5f ? accent() : 0xFFFFFFFF);
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    static class MenuScreen extends Screen {
        MenuScreen() {
            super(Component.literal("Visuals"));
        }

        @Override
        protected void init() {
            int left = width / 2 - 155, right = width / 2 + 5, y = height / 2 - 60;
            add(left, y, () -> "Цвет: " + COLOR_NAMES[color], () -> color = (color + 1) % COLORS.length);
            add(right, y, () -> "Небо: " + SKY_NAMES[sky], () -> sky = (sky + 1) % SKIES.length);
            add(left, y + 24, () -> "След: " + TRAIL_NAMES[trail], () -> trail = (trail + 1) % TRAILS.length);
            add(right, y + 24, () -> "Время: " + TIME_NAMES[time], () -> time = (time + 1) % TIMES.length);
            add(left, y + 48, () -> "Удар: " + HIT_NAMES[hit], () -> hit = (hit + 1) % HITS.length);
            add(right, y + 48, () -> "Подсветка цели: " + ON_OFF[target], () -> target = 1 - target);
            add(left, y + 72, () -> "HUD: " + ON_OFF[hud], () -> hud = 1 - hud);
            add(right, y + 72, () -> "Прицел: " + ON_OFF[crosshair], () -> crosshair = 1 - crosshair);
            add(left, y + 96, () -> "Блюр: " + ON_OFF[blur], () -> {
                blur = 1 - blur;
                applyBlur();
            });
            add(right, y + 96, () -> "Закрыть", this::onClose);
            applyBlur();
        }

        private void add(int x, int y, Supplier<String> label, Runnable action) {
            addRenderableWidget(new FancyButton(x, y, 150, label, action));
        }

        private void applyBlur() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            if (blur == 1) mc.gameRenderer.loadEffect(new ResourceLocation("shaders/post/blur.json"));
            else mc.gameRenderer.shutdownEffect();
        }

        @Override
        public void removed() {
            Minecraft.getInstance().gameRenderer.shutdownEffect();
            save();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            g.fill(0, 0, width, height, 0x50000000);
            g.drawCenteredString(font, "VISUALS 2.0", width / 2, height / 2 - 80, accent());
            super.render(g, mouseX, mouseY, partial);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    // ---------- эффекты ----------
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (TOGGLE.consumeClick()) enabled = !enabled;
        while (MENU.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new MenuScreen());
        }

        LocalPlayer p = mc.player;
        if (!enabled || p == null || mc.level == null || mc.isPaused()) return;

        // время меняется только визуально, у тебя на экране
        if (time != 0) mc.level.setDayTime(TIMES[time]);

        if (trail != 0 && p.isSprinting() && p.tickCount % (trail == 1 || trail == 3 ? 1 : 4) == 0) {
            mc.level.addParticle(TRAILS[trail], p.getX(), p.getY() + 0.2, p.getZ(), 0, 0.01, 0);
        }
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || hit == 0 || !e.getEntity().level().isClientSide || e.getEntity() != mc.player) return;
        Entity t = e.getTarget();
        for (int i = 0; i < 12; i++) {
            mc.level.addParticle(HITS[hit], t.getRandomX(0.8), t.getRandomY(), t.getRandomZ(0.8), 0, 0.1, 0);
        }
    }

    static boolean customSky() {
        Minecraft mc = Minecraft.getInstance();
        return enabled && sky != 0 && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor e) {
        if (!customSky() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        int c = SKIES[sky][1];
        e.setRed((c >> 16 & 255) / 255f);
        e.setGreen((c >> 8 & 255) / 255f);
        e.setBlue((c & 255) / 255f);
    }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (customSky() && e.getCamera().getFluidInCamera() == FogType.NONE) {
                drawSky(e.getPoseStack().last().pose());
            }
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            // рамка вокруг того, на кого навёлся
            Entity t = mc.crosshairPickEntity;
            if (!enabled || target == 0 || t == null) return;
            Vec3 cam = e.getCamera().getPosition();
            PoseStack pose = e.getPoseStack();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            int c = accent();
            pose.pushPose();
            pose.translate(-cam.x, -cam.y, -cam.z);
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()),
                    t.getBoundingBox().inflate(0.05),
                    (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
            pose.popPose();
            buffers.endBatch(RenderType.lines());
        }
    }

    // куб с градиентом вокруг камеры
    static void drawSky(Matrix4f m) {
        int top = SKIES[sky][0], side = SKIES[sky][1];
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float s = 50;
        float[][] corners = {{-s, -s}, {s, -s}, {s, s}, {-s, s}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i], c = corners[(i + 1) % 4];
            // стены: горизонт -> верх
            vertex(b, m, a[0], 0, a[1], side);
            vertex(b, m, c[0], 0, c[1], side);
            vertex(b, m, c[0], s, c[1], top);
            vertex(b, m, a[0], s, a[1], top);
            // низ
            vertex(b, m, a[0], -s, a[1], side);
            vertex(b, m, c[0], -s, c[1], side);
            vertex(b, m, c[0], 0, c[1], side);
            vertex(b, m, a[0], 0, a[1], side);
        }
        for (float[] a : corners) vertex(b, m, a[0], s, a[1], top);
        for (float[] a : corners) vertex(b, m, a[0], -s, a[1], side);
        tess.end();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int rgb) {
        b.vertex(m, x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).endVertex();
    }

    @SubscribeEvent
    public static void crosshair(RenderGuiOverlayEvent.Pre e) {
        if (!enabled || crosshair == 0 || !e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson()) return;
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        boolean aim = mc.crosshairPickEntity != null;
        int d = aim ? 4 : 2, c = aim ? 0xFFFF4444 : accent();
        g.fill(x - d - 4, y, x - d, y + 1, c);
        g.fill(x + d + 1, y, x + d + 5, y + 1, c);
        g.fill(x, y - d - 4, x + 1, y - d, c);
        g.fill(x, y + d + 1, x + 1, y + d + 5, c);
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || hud == 0 || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        String[] lines = {
                "FPS: " + mc.getFps(),
                "XYZ: " + mc.player.blockPosition().toShortString(),
                "Facing: " + mc.player.getDirection().getName()
        };
        g.fill(4, 4, 134, 40, 0x90000000);
        g.fill(4, 4, 6, 40, accent());
        for (int i = 0; i < lines.length; i++) {
            g.drawString(mc.font, lines[i], 10, 8 + i * 11, 0xFFFFFFFF);
        }
    }

    @SubscribeEvent
    public static void title(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof TitleScreen)) return;
        e.getGuiGraphics().drawString(Minecraft.getInstance().font, "Visuals 2.0", 4, 4, accent());
    }
}
