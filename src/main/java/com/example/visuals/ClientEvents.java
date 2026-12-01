package com.example.visuals;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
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
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class ClientEvents {
    static final KeyMapping MENU = new KeyMapping("CrazyVisuals menu",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "CrazyVisuals");
    static final KeyMapping TOGGLE = new KeyMapping("CrazyVisuals on/off",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "CrazyVisuals");

    static final String[] COLOR_NAMES = {"Голубой", "Розовый", "Зелёный", "Жёлтый", "Фиолетовый",
            "Красный", "Оранжевый", "Синий", "Белый", "Мятный", "Радужный"};
    static final int[] COLORS = {0xFF55FFFF, 0xFFFF66CC, 0xFF55FF77, 0xFFFFDD44, 0xFFAA66FF,
            0xFFFF4455, 0xFFFF9933, 0xFF4477FF, 0xFFFFFFFF, 0xFF99FFD0, 0};
    static final String[] TRAIL_NAMES = {"Выкл", "Неон-лента", "Спираль", "Кольца", "Звёзды", "Радуга", "Пламя", "Электро", "Бабочки",
            "Сакура", "Галактика", "Сердца", "Снежинки", "Перья", "Кометы"};
    static final String[] OWNER_NAMES = {"Все", "Только я", "Только другие"};
    static final String[] HIT_NAMES = {"Выкл", "Взрыв искр", "Ударная волна", "Молния", "Разрез", "Звездопад", "Супернова", "Вихрь", "Кристаллы",
            "Сакура", "Сердца", "Ледяной взрыв", "Чёрная дыра", "Огненный взрыв", "Фейерверк"};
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
    static int hud = 1, crosshair = 1, target = 1, blur = 1, owner = 0;
    static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("visuals.properties");

    static {
        load();
    }

    static int accent() {
        if (color == COLORS.length - 1) {
            return 0xFF000000 | Mth.hsvToRgb((System.currentTimeMillis() % 4000L) / 4000f, 0.7f, 1f);
        }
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
        trail = read(p, "trail", trail, TRAIL_NAMES.length);
        hit = read(p, "hit", hit, HIT_NAMES.length);
        sky = read(p, "sky", sky, SKIES.length);
        time = read(p, "time", time, TIMES.length);
        hud = read(p, "hud", hud, 2);
        crosshair = read(p, "crosshair", crosshair, 2);
        target = read(p, "target", target, 2);
        blur = read(p, "blur", blur, 2);
        owner = read(p, "owner", owner, OWNER_NAMES.length);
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
        p.setProperty("owner", "" + owner);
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
            Extra.save();
        }

        String text() {
            return getMessage().getString();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            // плавная подсветка при наведении
            glow += ((isHoveredOrFocused() ? 1f : 0f) - glow) * 0.2f;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int grow = Math.round(glow * 3);
            int rgb = accent() & 0xFFFFFF;
            net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
            String text = text();
            boolean selected = text.startsWith("> ");
            if (selected) text = text.substring(2);
            g.fill(x - grow, y, x + w + grow, y + h, selected ? 0xE0202436 : 0xC0161824);
            g.fill(x - grow, y, x + w + grow, y + h, ((int) (glow * 55 + (selected ? 45 : 0)) << 24) | rgb);
            g.fill(x - grow, y, x - grow + (selected ? 4 : 2), y + h, accent());
            int line = (int) ((w + grow * 2) * glow);
            g.fill(x + w / 2 - line / 2, y + h - 1, x + w / 2 + line / 2, y + h, accent());

            int split = text.indexOf(": ");
            if (split < 0) {
                g.drawCenteredString(font, text, x + w / 2, y + 6, selected || glow > 0.5f ? accent() : 0xFFFFFFFF);
                return;
            }
            // название слева, значение справа
            String name = text.substring(0, split), value = text.substring(split + 2);
            g.drawString(font, name, x + 8, y + 6, 0xFFFFFFFF);
            if (value.equals("Вкл") || value.equals("Выкл")) {
                boolean on = value.equals("Вкл");
                int sx = x + w - 30;
                g.fill(sx, y + 5, sx + 24, y + 15, on ? accent() : 0xFF3A3C4A);
                g.fill(on ? sx + 15 : sx + 1, y + 6, on ? sx + 23 : sx + 9, y + 14, 0xFFFFFFFF);
            } else {
                int vw = font.width(value);
                g.fill(x + w - vw - 14, y + 3, x + w - 4, y + h - 3, 0x80000000);
                g.drawString(font, value, x + w - vw - 9, y + 6, accent());
            }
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

        static final String[] TABS = {"Удар", "След", "Мир", "HUD", "Меню", "Одежда", "Карта"};
        static int tab = 0;
        private int row;

        @Override
        protected void init() {
            row = 0;
            int top = height / 2 - 90;
            for (int i = 0; i < TABS.length; i++) {
                final int id = i;
                addRenderableWidget(new FancyButton(width / 2 - 155, top + i * 22, 80,
                        () -> (tab == id ? "> " : "") + TABS[id], () -> {
                    tab = id;
                    rebuildWidgets();
                }));
            }
            if (tab == 0) {
                option(() -> "Вид: " + HIT_NAMES[hit], () -> hit = (hit + 1) % HIT_NAMES.length);
                option(Extra.HIT_SIZE);
                option(Extra.HIT_COUNT);
                option(Extra.HIT_TIME);
                color();
            } else if (tab == 1) {
                option(() -> "Вид: " + TRAIL_NAMES[trail], () -> trail = (trail + 1) % TRAIL_NAMES.length);
                option(() -> "След у: " + OWNER_NAMES[owner], () -> owner = (owner + 1) % OWNER_NAMES.length);
                option(Extra.TRAIL_WIDTH);
                option(Extra.TRAIL_LENGTH);
                color();
            } else if (tab == 2) {
                option(() -> "Небо: " + SKY_NAMES[sky], () -> sky = (sky + 1) % SKIES.length);
                option(() -> "Время: " + TIME_NAMES[time], () -> time = (time + 1) % TIMES.length);
                option(Extra.BRIGHT);
                option(() -> "Подсветка цели: " + ON_OFF[target], () -> target = 1 - target);
            } else if (tab == 3) {
                option(() -> "Инфо-панель: " + ON_OFF[hud], () -> hud = 1 - hud);
                option(() -> "Прицел: " + ON_OFF[crosshair], () -> crosshair = 1 - crosshair);
                option(Extra.ARMOR);
                option(Extra.KEYS);
                option(Extra.KEY_STYLE);
                option(Extra.KEY_SIZE);
                option(Extra.KEY_POS);
            } else if (tab == 5) {
                option(Cosmetics.WINGS);
                option(Cosmetics.HAT);
                option(Cosmetics.AURA);
                option(Cosmetics.BACK);
                option(Cosmetics.GLASSES);
                option(Cosmetics.SIZE);
                option(Cosmetics.SPEED);
                option(Cosmetics.TINT);
                option(Cosmetics.WHO);
            } else if (tab == 6) {
                option(Maps.MINI);
                option(Maps.STYLE);
                option(Maps.SHAPE);
                option(Maps.RES);
                option(Maps.SIZE);
                option(Maps.ZOOM);
                option(Maps.MOBS);
            } else {
                color();
                option(() -> "Блюр: " + ON_OFF[blur], () -> blur = 1 - blur);
                option(Extra.SNOW);
                option(Extra.SNOW_AMOUNT);
                option(Extra.GLOW);
            }
            addRenderableWidget(new FancyButton(width / 2 - 155, top + 154, 80, () -> "Закрыть", this::onClose));
        }

        private void option(Supplier<String> label, Runnable action) {
            add(width / 2 - 60, height / 2 - 90 + row++ * 22, label, action);
        }

        private void option(Extra.Opt o) {
            option(o::label, o::next);
        }

        private void color() {
            option(() -> "Цвет: " + COLOR_NAMES[color], () -> color = (color + 1) % COLORS.length);
        }

        private void add(int x, int y, Supplier<String> label, Runnable action) {
            addRenderableWidget(new FancyButton(x, y, 215, label, action));
        }

        @Override
        public void removed() {
            save();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            if (blur == 1 && Minecraft.getInstance().level != null) {
                g.flush();
                blurScreen();
            }
            g.fill(0, 0, width, height, 0x60000000);
            Extra.menuEffects(g, width, height);
            int x1 = width / 2 - 170, x2 = width / 2 + 170, y1 = height / 2 - 122, y2 = height / 2 + 140;
            g.fill(x1, y1, x2, y2, 0xC80C0E18);
            g.fill(x1, y1, x2, y1 + 26, 0xE0141828);
            g.fill(x1, y1 + 26, x2, y1 + 27, accent());
            g.renderOutline(x1 - 1, y1 - 1, x2 - x1 + 2, y2 - y1 + 2, 0x90000000 | (accent() & 0xFFFFFF));
            g.drawCenteredString(font, "CRAZYVISUALS 13.0", width / 2, y1 + 5, accent());
            g.drawCenteredString(font, TITLES[tab], width / 2, y1 + 15, 0xFFB0B4C8);
            g.fill(width / 2 - 68, y1 + 30, width / 2 - 67, y2 - 18, 0x40FFFFFF);
            super.render(g, mouseX, mouseY, partial);

            // подсказка про то, на что наведена мышка
            String hint = "Клавиша \\ открывает второе меню";
            for (var child : children()) {
                if (child instanceof FancyButton button && button.isMouseOver(mouseX, mouseY)) {
                    String name = button.text().replace("> ", "");
                    int split = name.indexOf(": ");
                    if (split >= 0) name = name.substring(0, split);
                    hint = hint(name);
                }
            }
            g.fill(x1, y2 - 16, x2, y2, 0xE0141828);
            g.drawCenteredString(font, hint, width / 2, y2 - 12, 0xFFD0D4E8);
        }

        static final String[] TITLES = {"Эффект при ударе", "След за игроками и мобами", "Небо, время и свет",
                "То, что видно на экране", "Вид самого меню", "Крылья, шляпы, плащи (смотри через F5)",
                "Миникарта (большая карта - клавиша M)"};

        private static String hint(String name) {
            return switch (name) {
                case "Удар" -> "Эффект, когда бьёшь моба или игрока";
                case "След" -> "След при движении";
                case "Мир" -> "Небо, время суток и яркость";
                case "HUD" -> "Панели и клавиши на экране";
                case "Меню" -> "Цвет, блюр и частицы этого меню";
                case "Одежда" -> "Крылья, шляпы, плащи и ауры";
                case "Карта" -> "Настройки миникарты";
                case "Вид" -> "Как выглядит эффект";
                case "След у" -> "Кто оставляет след";
                case "Цвет" -> "Общий цвет эффектов и меню";
                case "Fullbright" -> "Видно в темноте как днём";
                case "Время" -> "Меняется только у тебя на экране";
                case "Небо" -> "Своё небо в обычном мире";
                case "Крылья" -> "Нажми F5, чтобы увидеть себя";
                case "Плащ" -> "Рисунок плаща";
                case "Носят" -> "На ком показывать аксессуары";
                case "Блюр" -> "Размытие игры за меню";
                case "Точки мобов" -> "Мобы и игроки на миникарте";
                case "Закрыть" -> "Вернуться в игру, всё уже сохранено";
                default -> "Нажми, чтобы переключить: " + name;
            };
        }

        // из главного меню клавиша \ открывает второе
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (Tools.MENU2.matches(key, scan)) {
                Minecraft.getInstance().setScreen(new Tools.SecondMenu());
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    // ---------- блюр: уменьшаем кадр и растягиваем обратно ----------
    static final RenderTarget[] SMALL = new RenderTarget[3];

    static void blurScreen() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        for (int i = 0; i < SMALL.length; i++) {
            int w = Math.max(1, main.width >> (i + 1)), h = Math.max(1, main.height >> (i + 1));
            if (SMALL[i] == null) SMALL[i] = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            else if (SMALL[i].width != w || SMALL[i].height != h) SMALL[i].resize(w, h, Minecraft.ON_OSX);
        }
        copy(main, SMALL[0]);
        copy(SMALL[0], SMALL[1]);
        for (int i = 0; i < 3; i++) {
            copy(SMALL[1], SMALL[2]);
            copy(SMALL[2], SMALL[1]);
        }
        copy(SMALL[1], SMALL[0]);
        copy(SMALL[0], main);
        main.bindWrite(true);
    }

    static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height,
                GL30.GL_COLOR_BUFFER_BIT, GL30.GL_LINEAR);
    }

    // ---------- след и удар ----------
    static class Point {
        final Vec3 pos;
        final int born;

        Point(Vec3 pos, int born) {
            this.pos = pos;
            this.born = born;
        }
    }

    static class Hit {
        final Vec3 pos;
        final int born, type;
        final long seed;

        Hit(Vec3 pos, int born, int type) {
            this.pos = pos;
            this.born = born;
            this.type = type;
            this.seed = new Random().nextLong();
        }
    }

    static final Map<Integer, ArrayDeque<Point>> PATHS = new HashMap<>();
    static final List<Hit> EFFECTS = new ArrayList<>();
    static final int[] TRAIL_LIVES = {10, 20, 35, 60}, HIT_LIVES = {10, 16, 28};
    static final float[] WIDTHS = {0.5f, 1f, 1.7f, 2.6f}, DETAILS = {0.5f, 1f, 2f, 3.5f};
    static int TRAIL_LIFE = 20, HIT_LIFE = 16;
    static float widthScale = 1;
    static int ticks;
    static Level lastLevel;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (TOGGLE.consumeClick()) enabled = Lock.unlocked && !enabled;
        while (MENU.consumeClick()) {
            if (mc.screen == null) {
                if (Lock.unlocked) mc.setScreen(new MenuScreen());
                else Lock.ask();
            }
        }

        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            PATHS.clear();
            EFFECTS.clear();
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) return;
        ticks++;
        TRAIL_LIFE = TRAIL_LIVES[Extra.TRAIL_LENGTH.v];
        HIT_LIFE = HIT_LIVES[Extra.HIT_TIME.v];
        EFFECTS.removeIf(h -> ticks - h.born > HIT_LIFE);
        for (ArrayDeque<Point> path : PATHS.values()) {
            while (!path.isEmpty() && ticks - path.peekFirst().born > TRAIL_LIFE) path.pollFirst();
        }
        PATHS.values().removeIf(ArrayDeque::isEmpty);
        if (!enabled) return;

        // время меняется только визуально, у тебя на экране
        if (time != 0) mc.level.setDayTime(TIMES[time]);

        if (trail == 0) return;
        int range = Tools.pick(12, 20, 32), others = Tools.pick(3, 8, 40);
        for (Entity en : mc.level.entitiesForRendering()) {
            if (!(en instanceof LivingEntity) || en.isInvisible() || en.distanceToSqr(p) > range * range) continue;
            if (en != p && !PATHS.containsKey(en.getId()) && PATHS.size() >= others) continue;
            if (owner == 1 && en != p || owner == 2 && en == p) continue;
            double dx = en.getX() - en.xo, dy = en.getY() - en.yo, dz = en.getZ() - en.zo;
            if (dx * dx + dy * dy + dz * dz < 0.002) continue;
            double height = en == p ? 0.35 : en.getBbHeight() * 0.5;
            PATHS.computeIfAbsent(en.getId(), id -> new ArrayDeque<>())
                    .addLast(new Point(en.position().add(0, height, 0), ticks));
        }
    }

    @SubscribeEvent
    public static void attack(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || hit == 0 || !e.isAttack() || !(mc.hitResult instanceof EntityHitResult res)) return;
        Entity t = res.getEntity();
        EFFECTS.add(new Hit(t.position().add(0, t.getBbHeight() * 0.6, 0), ticks, hit));
    }

    // мягкий луч: яркая середина, края растворяются
    static void beam(BufferBuilder b, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, double width, int rgb, float alpha) {
        Vec3 a = from.subtract(cam), c = to.subtract(cam);
        Vec3 side = c.subtract(a).cross(a);
        if (side.lengthSqr() < 1.0E-8) return;
        side = side.normalize().scale(width * widthScale / 2);
        for (int k = -1; k <= 1; k += 2) {
            Vec3 edge = side.scale(k);
            point(b, m, a, rgb, alpha);
            point(b, m, c, rgb, alpha);
            point(b, m, c.add(edge), rgb, 0);
            point(b, m, a.add(edge), rgb, 0);
        }
    }

    // ореол, цветное свечение и белая сердцевина
    static void glowBeam(BufferBuilder b, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, double width, int rgb, float alpha) {
        beam(b, m, cam, from, to, width * 5, rgb, alpha * 0.22f);
        beam(b, m, cam, from, to, width * 1.8, rgb, alpha);
        beam(b, m, cam, from, to, width * 0.6, mix(rgb, 0xFFFFFF, 0.75f), alpha);
    }

    // мягкое свечение из текстуры
    static void orb(BufferBuilder b, Matrix4f m, Vec3 cam, Vec3 center, double radius, int rgb, float alpha) {
        Tex.add(Tex.GLOW, center, radius * widthScale * 1.7, 0, rgb, alpha, false);
    }

    static void ring(BufferBuilder b, Matrix4f m, Vec3 cam, Vec3 center, double radius, double width, int rgb, float alpha) {
        Vec3 prev = center.add(radius, 0, 0);
        for (int i = 1; i <= 40; i++) {
            double a = i * Math.PI * 2 / 40;
            Vec3 next = center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            glowBeam(b, m, cam, prev, next, width, rgb, alpha);
            prev = next;
        }
    }

    static void star(BufferBuilder b, Matrix4f m, Vec3 cam, Vec3 c, double size, int rgb, float alpha) {
        Tex.add(Tex.SPARK, c, size * 2.6, c.x * 3 + c.z * 5, rgb, alpha, false);
    }

    static Vec3 randomDir(Random r) {
        return new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.5, r.nextDouble() - 0.5).normalize();
    }

    static void drawEffects(Matrix4f m, Vec3 cam, float partial) {
        if (PATHS.isEmpty() && EFFECTS.isEmpty()) return;
        int base = accent() & 0xFFFFFF;
        float now = ticks + partial;
        startDraw(true);
        RenderSystem.enableDepthTest();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        widthScale = WIDTHS[Extra.TRAIL_WIDTH.v];
        for (ArrayDeque<Point> path : PATHS.values()) {
            Point prev = null;
            int i = 0;
            for (Point pt : path) {
                float fade = Mth.clamp(1 - (now - pt.born) / TRAIL_LIFE, 0, 1);
                i++;
                if (trail >= 9) {
                    Fancy.trail(trail, pt, fade, now, base);
                    prev = pt;
                    continue;
                }
                if (prev != null && prev.pos.distanceToSqr(pt.pos) < 9) {
                    if (trail == 1) {
                        glowBeam(b, m, cam, prev.pos, pt.pos, 0.18 * fade, base, fade);
                    } else if (trail == 2) {
                        for (int k = 0; k < 2; k++) {
                            double a1 = prev.born * 0.7 + k * Math.PI, a2 = pt.born * 0.7 + k * Math.PI;
                            glowBeam(b, m, cam,
                                    prev.pos.add(Math.cos(a1) * 0.4, Math.sin(a1) * 0.3, Math.sin(a1) * 0.4),
                                    pt.pos.add(Math.cos(a2) * 0.4, Math.sin(a2) * 0.3, Math.sin(a2) * 0.4),
                                    0.06, k == 0 ? base : 0xFFFFFF, fade);
                        }
                    } else if (trail == 3) {
                        if (pt.born % 4 == 0) ring(b, m, cam, pt.pos, 0.2 + (1 - fade) * 0.6, 0.04, base, fade);
                    } else if (trail == 4) {
                        Random r = new Random(pt.born * 31L + i);
                        for (int k = 0; k < 2; k++) {
                            Vec3 at = pt.pos.add(randomDir(r).scale(0.45)).add(0, (1 - fade) * 0.4, 0);
                            star(b, m, cam, at, 0.09 * fade, k == 0 ? base : 0xFFFFFF, fade);
                        }
                    } else if (trail == 6) {
                        Random r = new Random(pt.born * 131L);
                        for (int k = 0; k < 8; k++) {
                            Vec3 at = pt.pos.add(randomDir(r).scale(0.25)).add(0, (1 - fade) * (0.5 + r.nextDouble()), 0);
                            int rgb = mix(0xCC1100, 0xFFEE55, fade * r.nextFloat());
                            glowBeam(b, m, cam, at, at.add(0, 0.18 * fade, 0), 0.07 * fade, rgb, fade);
                        }
                    } else if (trail == 7) {
                        Random r = new Random(pt.born * 977L + ticks / 2);
                        for (int k = 0; k < 3; k++) {
                            Vec3 mid = prev.pos.add(pt.pos).scale(0.5).add(randomDir(r).scale(0.5));
                            int rgb = k == 0 ? 0xFFFFFF : base;
                            glowBeam(b, m, cam, prev.pos, mid, 0.035, rgb, fade);
                            glowBeam(b, m, cam, mid, pt.pos, 0.035, rgb, fade);
                            glowBeam(b, m, cam, mid, mid.add(randomDir(r).scale(0.35)), 0.02, base, fade * 0.7f);
                        }
                    } else if (trail == 8) {
                        if (pt.born % 3 == 0) {
                            Random r = new Random(pt.born * 53L);
                            Vec3 c = pt.pos.add(randomDir(r).scale(0.5)).add(0, (1 - fade) * 0.7, 0);
                            double flap = Math.abs(Math.sin(now * 0.8 + pt.born));
                            Vec3 side = new Vec3(r.nextDouble() - 0.5, 0, r.nextDouble() - 0.5).normalize().scale(0.16);
                            for (int k = -1; k <= 1; k += 2) {
                                Vec3 tip = c.add(side.scale(k * (0.4 + flap * 0.6))).add(0, 0.12 * (1 - flap), 0);
                                glowBeam(b, m, cam, c, tip.add(0, 0.07, 0), 0.06 * fade, base, fade);
                                glowBeam(b, m, cam, c, tip.add(0, -0.05, 0), 0.04 * fade, 0xFFFFFF, fade);
                            }
                        }
                    } else if (trail == 5) {
                        for (int k = 0; k < 6; k++) {
                            int rgb = Mth.hsvToRgb(k / 6f, 0.9f, 1f);
                            Vec3 up = new Vec3(0, (k - 2.5) * 0.08, 0);
                            beam(b, m, cam, prev.pos.add(up), pt.pos.add(up), 0.08, rgb, fade * 0.8f);
                        }
                    }
                }
                if (prev != null && prev.pos.distanceToSqr(pt.pos) < 9) {
                    // мягкая дымка вдоль следа
                    if (Tools.QUALITY.v > 0) orb(b, m, cam, prev.pos.add(pt.pos).scale(0.5), 0.15 + 0.2 * fade, base, fade * 0.18f);
                    if (Tools.QUALITY.v > 1) orb(b, m, cam, pt.pos, 0.12 + 0.18 * fade, base, fade * 0.18f);
                }
                if (prev != null && prev.pos.distanceToSqr(pt.pos) < 9) {
                    int age = ticks - pt.born;
                    if (trail == 6) { // пламя и дым
                        Tex.add(Tex.SMOKE, pt.pos.add(0, age * 0.035, 0), 0.25 + age * 0.012, pt.born + now * 0.05,
                                mix(0xFFAA22, 0x992200, 1 - fade), fade * 0.9f, false);
                        Tex.add(Tex.GLOW, pt.pos, 0.45 * fade, 0, 0xFF6A10, fade * 0.7f, false);
                    } else {
                        Tex.add(Tex.SMOKE, pt.pos, 0.28 + (1 - fade) * 0.35, pt.born * 2.4 + now * 0.03, base, fade * 0.35f, false);
                        if (pt.born % 3 == 0) {
                            Random glint = new Random(pt.born * 101L);
                            Tex.add(Tex.SPARK, pt.pos.add(randomDir(glint).scale(0.35)), 0.24 * fade, 0,
                                    mix(base, 0xFFFFFF, 0.5f), fade, false);
                        }
                    }
                }
                // мелкая пыльца вокруг любого следа
                Random dust = new Random(pt.born * 7919L);
                for (int k = 0; k < Tools.pick(0, 2, 4); k++) {
                    Vec3 at = pt.pos.add(randomDir(dust).scale(0.2 + (1 - fade) * 0.7));
                    star(b, m, cam, at, 0.025 * fade, k % 2 == 0 ? base : 0xFFFFFF, fade * 0.8f);
                }
                prev = pt;
            }
        }

        widthScale = WIDTHS[Extra.HIT_SIZE.v];
        float detail = DETAILS[Extra.HIT_COUNT.v] * Tools.pick(35, 70, 100) / 100f;
        for (Hit h : EFFECTS) {
            float t = Mth.clamp((now - h.born) / HIT_LIFE, 0, 1);
            float fade = 1 - t;
            Random r = new Random(h.seed);
            if (h.type >= 9) {
                Fancy.hit(h, t, fade, detail, base, b, m, cam);
                continue;
            }
            orb(b, m, cam, h.pos, 0.5 + t * 1.2, base, fade * fade * 0.8f);
            orb(b, m, cam, h.pos, 0.25 + t * 0.4, 0xFFFFFF, (float) Math.pow(fade, 4));
            // общие слои: вспышка, осколки с гравитацией, кольцо
            Random extra = new Random(h.seed ^ 55L);
            if (t < 0.3f) {
                for (int i = 0; i < 12; i++) {
                    Vec3 d = randomDir(extra).scale(0.9 * (1 - t));
                    glowBeam(b, m, cam, h.pos, h.pos.add(d), 0.09 * (0.3 - t) * 3, 0xFFFFFF, 1 - t * 3);
                }
            }
            for (int i = 0; i < (int) (30 * detail); i++) {
                Vec3 d = randomDir(extra).scale(0.6 + extra.nextDouble() * 1.4);
                Vec3 from = h.pos.add(d.x * t, d.y * t - t * t * 0.9, d.z * t);
                glowBeam(b, m, cam, from, from.add(d.scale(0.08 * fade)), 0.022, i % 2 == 0 ? base : 0xFFFFFF, fade);
            }
            ring(b, m, cam, h.pos.add(0, -0.5, 0), 0.2 + Math.sqrt(t) * 1.3, 0.025 * fade, base, fade * 0.7f);

            float grow = 1 - fade * fade * fade;
            Tex.add(Tex.GLOW, h.pos, 1.5 * fade + 0.2, 0, base, fade, false);
            Tex.add(Tex.SPARK, h.pos, 1.7 * fade * fade, (h.seed % 7) * 0.4, 0xFFFFFF, fade * fade, false);
            Tex.add(Tex.RING, h.pos, 0.2 + grow * 1.7, 0, mix(base, 0xFFFFFF, fade * 0.6f), fade * fade, false);
            Tex.add(Tex.RING, h.pos.add(0, -0.7, 0), 0.3 + grow * 2.1, 0, base, fade * 0.8f, true);
            Random puff = new Random(h.seed ^ 4321L);
            for (int i = 0; i < 7; i++) {
                Vec3 d = randomDir(puff).scale(0.15 + grow * 0.75);
                Tex.add(Tex.SMOKE, h.pos.add(d).add(0, t * 0.3, 0), 0.3 + t * 0.55, i * 0.9 + t * 2,
                        mix(base, 0x504060, t), fade * 0.65f, false);
            }
            if (t < 0.6f) {
                double angle = (h.seed & 1023) * 0.01;
                float cut = 1 - t / 0.6f;
                Tex.add(Tex.SLASH, h.pos, 1.0 + t * 0.9, angle, mix(base, 0xFFFFFF, 0.55f), cut, false);
                if (h.type == 4) Tex.add(Tex.SLASH, h.pos, 1.2 + t, angle + 1.9, 0xFFFFFF, cut, false);
            }
            // горячие искры по дугам: от белого к цвету, с хвостом и отскоком от земли
            Random hot = new Random(h.seed ^ 913L);
            for (int i = 0; i < (int) (24 * detail); i++) {
                Vec3 d = randomDir(hot).scale(1 + hot.nextDouble() * 2.2);
                Vec3 prev = null;
                for (int k = 0; k < 5; k++) {
                    double at = Math.max(0, t - k * 0.035);
                    double y = d.y * at + 0.9 * at - 2.6 * at * at;
                    if (y < -0.9) y = -0.9 + (-0.9 - y) * 0.35;
                    Vec3 next = h.pos.add(d.x * at, y, d.z * at);
                    if (prev != null) {
                        int heat = t < 0.35f ? mix(0xFFFFFF, 0xFFD060, t * 2.8f) : mix(0xFFD060, base, (t - 0.35f) * 1.5f);
                        glowBeam(b, m, cam, prev, next, 0.02 * (1 - k / 5.0), heat, fade * (1 - k / 6f));
                    }
                    prev = next;
                }
                if (i % 3 == 0) orb(b, m, cam, h.pos.add(d.x * t, Math.max(-0.9, d.y * t + 0.9 * t - 2.6 * t * t), d.z * t),
                        0.07 * fade, base, fade);
            }
            // клубы светящейся дымки
            for (int i = 0; i < 10; i++) {
                Vec3 d = randomDir(hot).scale(0.2 + Math.sqrt(t) * 0.8);
                orb(b, m, cam, h.pos.add(d).add(0, t * 0.4, 0), 0.2 + t * 0.45, mix(base, 0x302040, t), fade * 0.22f);
            }
            // мягкая ударная волна лицом к камере
            Vec3 camDir = h.pos.subtract(cam).normalize();
            Vec3 sideAxis = camDir.cross(new Vec3(0, 1, 0.001)).normalize();
            Vec3 upAxis = sideAxis.cross(camDir).normalize();
            double wave = 0.15 + (1 - fade * fade * fade) * 1.5;
            Vec3 last = h.pos.add(sideAxis.scale(wave));
            for (int i = 1; i <= 40; i++) {
                double a = i * Math.PI / 20;
                Vec3 next = h.pos.add(sideAxis.scale(Math.cos(a) * wave)).add(upAxis.scale(Math.sin(a) * wave));
                beam(b, m, cam, last, next, 0.28 * fade, mix(base, 0xFFFFFF, fade), fade * fade * 0.7f);
                last = next;
            }
            // лучи вспышки
            if (t < 0.25f) {
                float power = 1 - t * 4;
                glowBeam(b, m, cam, h.pos.subtract(sideAxis.scale(1.8 * power)), h.pos.add(sideAxis.scale(1.8 * power)), 0.05 * power, base, power);
                glowBeam(b, m, cam, h.pos.subtract(upAxis.scale(1.1 * power)), h.pos.add(upAxis.scale(1.1 * power)), 0.04 * power, base, power);
            }

            if (h.type == 6) {
                for (int k = 0; k < 14; k++) {
                    double lat = -Math.PI / 2 + Math.PI * k / 13;
                    ring(b, m, cam, h.pos.add(0, Math.sin(lat) * (0.3 + t * 1.5), 0), Math.cos(lat) * (0.3 + t * 1.5),
                            0.025 * fade, mix(0xFFFFFF, base, k / 13f), fade);
                }
                for (int i = 0; i < (int) (20 * detail); i++) {
                    Vec3 d = randomDir(r);
                    glowBeam(b, m, cam, h.pos.add(d.scale(t * 2)), h.pos.add(d.scale(t * 2 + 0.8 * fade)), 0.04, base, fade);
                }
            } else if (h.type == 7) {
                for (int k = 0; k < 4; k++) {
                    Vec3 prev = null;
                    for (int i = 0; i <= 24; i++) {
                        double a = i * 0.35 + k * Math.PI / 2 + t * 9;
                        double radius = (0.2 + i / 24.0 * 0.9) * (0.5 + t);
                        Vec3 next = h.pos.add(Math.cos(a) * radius, -0.9 + i * 0.09, Math.sin(a) * radius);
                        if (prev != null) glowBeam(b, m, cam, prev, next, 0.07 * fade, k % 2 == 0 ? base : 0xFFFFFF, fade);
                        prev = next;
                    }
                }
            } else if (h.type == 8) {
                for (int i = 0; i < (int) (14 * detail); i++) {
                    Vec3 d = randomDir(r);
                    Vec3 c = h.pos.add(d.scale(0.2 + Math.sqrt(t) * 1.3));
                    Vec3 tip = c.add(d.scale(0.45 * fade)), back = c.subtract(d.scale(0.15 * fade));
                    Vec3 s1 = d.cross(new Vec3(0, 1, 0)).normalize().scale(0.1 * fade);
                    Vec3 s2 = d.cross(s1).normalize().scale(0.1 * fade);
                    for (Vec3 s : new Vec3[]{s1, s2, s1.scale(-1), s2.scale(-1)}) {
                        glowBeam(b, m, cam, tip, c.add(s), 0.018, base, fade);
                        glowBeam(b, m, cam, back, c.add(s), 0.018, 0xFFFFFF, fade);
                    }
                }
            } else if (h.type == 1) {
                for (int i = 0; i < (int) (28 * detail); i++) {
                    Vec3 d = randomDir(r);
                    double far = 0.3 + t * 1.6;
                    glowBeam(b, m, cam, h.pos.add(d.scale(far)), h.pos.add(d.scale(far + 0.4 * fade)),
                            0.05, i % 3 == 0 ? 0xFFFFFF : base, fade);
                }
            } else if (h.type == 2) {
                ring(b, m, cam, h.pos, 0.2 + t * 1.8, 0.1 * fade, base, fade);
                ring(b, m, cam, h.pos.add(0, 0.4, 0), 0.1 + t * 1.2, 0.06 * fade, 0xFFFFFF, fade);
                ring(b, m, cam, h.pos.add(0, -0.4, 0), 0.1 + t * 1.2, 0.06 * fade, base, fade);
            } else if (h.type == 3) {
                for (int i = 0; i < (int) (3 * detail) + 1; i++) {
                    Vec3 prev = h.pos.add((r.nextDouble() - 0.5), 3, (r.nextDouble() - 0.5));
                    for (int s = 1; s <= 8; s++) {
                        double spread = s == 8 ? 0 : 0.7;
                        Vec3 next = h.pos.add((r.nextDouble() - 0.5) * spread, 3 - s * 0.45, (r.nextDouble() - 0.5) * spread);
                        glowBeam(b, m, cam, prev, next, 0.07 * fade, i == 0 ? 0xFFFFFF : base, fade);
                        prev = next;
                    }
                }
            } else if (h.type == 4) {
                Vec3 look = h.pos.subtract(cam).normalize();
                Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 up = right.cross(look).normalize();
                double len = 0.4 + Math.min(1, t * 3) * 0.9;
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 d = right.add(up.scale(k)).normalize().scale(len);
                    glowBeam(b, m, cam, h.pos.subtract(d), h.pos.add(d), 0.16 * fade, base, fade);
                    beam(b, m, cam, h.pos.subtract(d), h.pos.add(d), 0.05 * fade, 0xFFFFFF, fade);
                }
            } else if (h.type == 5) {
                for (int i = 0; i < (int) (14 * detail); i++) {
                    Vec3 d = randomDir(r).scale(t * 1.5);
                    Vec3 at = h.pos.add(d.x, Math.abs(d.y) + t * 0.8 - t * t * 1.8, d.z);
                    star(b, m, cam, at, 0.16 * fade, Mth.hsvToRgb(r.nextFloat(), 0.5f, 1f), fade);
                }
            }
        }
        tess.end();
        Tex.flush(m, cam);
        endDraw();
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
                drawSky(e.getPoseStack().last().pose(), e.getPartialTick());
            }
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            if (!enabled) return;
            drawEffects(e.getPoseStack().last().pose(), e.getCamera().getPosition(), e.getPartialTick());
            // рамка вокруг того, на кого навёлся
            Entity t = mc.crosshairPickEntity;
            if (target == 0 || t == null) return;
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

    static void startDraw(boolean additive) {
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    static void endDraw() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    static void point(BufferBuilder b, Matrix4f m, Vec3 v, int rgb, float alpha) {
        b.vertex(m, (float) v.x, (float) v.y, (float) v.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Mth.clamp(alpha, 0, 1) * 255))
                .endVertex();
    }

    // направление на небе: поворот вокруг и высота в градусах
    static Vec3 dome(double yaw, double pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec3(Math.cos(p) * Math.cos(y), Math.sin(p), Math.cos(p) * Math.sin(y)).scale(50);
    }

    static int mix(int a, int c, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, c >> 16 & 255);
        int g = (int) Mth.lerp(t, a >> 8 & 255, c >> 8 & 255);
        int bl = (int) Mth.lerp(t, a & 255, c & 255);
        return r << 16 | g << 8 | bl;
    }

    // мягкое круглое пятно: яркий центр, прозрачные края
    static void blob(BufferBuilder b, Matrix4f m, Vec3 center, double radius, int rgb, float alpha) {
        Vec3 n = center.normalize();
        Vec3 u = n.cross(new Vec3(0, 1, 0.01)).normalize().scale(radius);
        Vec3 v = n.cross(u).normalize().scale(radius);
        int parts = radius < 1 ? 6 : 24; // мелким звёздам хватает 6 граней
        for (int i = 0; i < parts; i++) {
            double a = i * Math.PI * 2 / parts, c = (i + 1) * Math.PI * 2 / parts;
            point(b, m, center, rgb, alpha);
            point(b, m, center.add(u.scale(Math.cos(a))).add(v.scale(Math.sin(a))), rgb, 0);
            point(b, m, center.add(u.scale(Math.cos(c))).add(v.scale(Math.sin(c))), rgb, 0);
            point(b, m, center, rgb, alpha);
        }
    }

    static void drawSky(Matrix4f m, float partial) {
        int top = SKIES[sky][0], side = SKIES[sky][1];
        float now = ticks + partial;
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();

        // плавный градиент по куполу
        RenderSystem.disableDepthTest();
        startDraw(false);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int p = -90; p < 90; p += 6) {
            int low = mix(side, top, (float) Math.pow(Mth.clamp(p / 60f, 0, 1), 0.7));
            int high = mix(side, top, (float) Math.pow(Mth.clamp((p + 6) / 60f, 0, 1), 0.7));
            for (int y = 0; y < 360; y += 10) {
                point(b, m, dome(y, p), low, 1);
                point(b, m, dome(y + 10, p), low, 1);
                point(b, m, dome(y + 10, p + 6), high, 1);
                point(b, m, dome(y, p + 6), high, 1);
            }
        }
        tess.end();

        // свечения, звёзды и сияние
        RenderSystem.disableDepthTest();
        startDraw(true);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Random r = new Random(42);
        int stars = (sky == 2 ? 900 : sky == 1 || sky == 3 ? 150 : 400) * Tools.pick(20, 50, 100) / 100;
        for (int i = 0; i < stars; i++) {
            Vec3 at = dome(r.nextDouble() * 360, 8 + r.nextDouble() * 82);
            float twinkle = 0.6f + 0.4f * Mth.sin(now * 0.1f + i);
            blob(b, m, at, 0.08 + Math.pow(r.nextDouble(), 4) * 0.35, 0xFFFFFF, twinkle);
        }
        if (sky == 1) { // закат: большое солнце
            blob(b, m, dome(180, 10), 28, 0xFF6622, 0.6f);
            blob(b, m, dome(180, 10), 9, 0xFFCC66, 0.9f);
            blob(b, m, dome(180, 10), 4, 0xFFFFDD, 1);
        } else if (sky == 2) { // космос: туманности и планета
            int[] colors = {0x5522AA, 0x2244BB, 0xAA2277, 0x116688};
            for (int i = 0; i < 24; i++) {
                blob(b, m, dome(i * 15 + r.nextDouble() * 20, 20 + 25 * Math.sin(i * 0.5) + r.nextDouble() * 10),
                        8 + r.nextDouble() * 10, colors[i % 4], 0.28f);
            }
            blob(b, m, dome(40, 40), 9, 0x4466FF, 0.35f);
            blob(b, m, dome(40, 40), 4, 0x99BBFF, 1);
        } else if (sky == 3) { // розовое: пушистые облака
            for (int i = 0; i < 40; i++) {
                blob(b, m, dome(r.nextDouble() * 360 + now * 0.02, 8 + r.nextDouble() * 35),
                        4 + r.nextDouble() * 8, i % 2 == 0 ? 0xFF88CC : 0xFFE0F0, 0.2f);
            }
        } else if (sky == 4) { // аврора: волны сияния
            int[] colors = {0x22FF88, 0x22CCFF, 0xAA55FF};
            for (int k = 0; k < 3; k++) {
                for (int y = 0; y < 360; y += 4) {
                    double h1 = 18 + k * 13 + 8 * Math.sin(Math.toRadians(y * 3) + now * 0.03 + k);
                    double h2 = 18 + k * 13 + 8 * Math.sin(Math.toRadians((y + 4) * 3) + now * 0.03 + k);
                    float a1 = 0.25f + 0.2f * (float) Math.sin(Math.toRadians(y * 8) - now * 0.05);
                    float a2 = 0.25f + 0.2f * (float) Math.sin(Math.toRadians((y + 4) * 8) - now * 0.05);
                    point(b, m, dome(y, h1), colors[k], a1);
                    point(b, m, dome(y + 4, h2), colors[k], a2);
                    point(b, m, dome(y + 4, h2 + 18), colors[k], 0);
                    point(b, m, dome(y, h1 + 18), colors[k], 0);
                }
            }
        } else if (sky == 5) { // кровавое: красная луна
            blob(b, m, dome(0, 35), 20, 0xFF1100, 0.5f);
            blob(b, m, dome(0, 35), 6, 0xFF5533, 1);
            blob(b, m, dome(0, 35), 4, 0xFF8866, 0.8f);
        }
        tess.end();
        endDraw();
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
        e.getGuiGraphics().drawString(Minecraft.getInstance().font, Lock.unlocked ? "CrazyVisuals 13.0" : "CrazyVisuals 13.0 - нужен код", 4, 4, accent());
    }
}
