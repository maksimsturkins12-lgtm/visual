package com.example.visuals;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class Extra {
    static final List<Opt> ALL = new ArrayList<>();

    static class Opt {
        final String key, name;
        final String[] values;
        int v;

        Opt(String key, String name, int def, String... values) {
            this.key = key;
            this.name = name;
            this.v = def;
            this.values = values;
            ALL.add(this);
            apply(this);
        }

        String label() {
            return name + ": " + values[v];
        }

        void next() {
            v = (v + 1) % values.length;
        }
    }

    static final Opt TRAIL_WIDTH = new Opt("trailWidth", "Толщина следа", 1, "Тонкий", "Обычный", "Толстый", "Огромный");
    static final Opt TRAIL_LENGTH = new Opt("trailLength", "Длина следа", 1, "Короткий", "Обычный", "Длинный", "Очень длинный");
    static final Opt HIT_SIZE = new Opt("hitSize", "Толщина удара", 1, "Тонкий", "Обычный", "Толстый", "Огромный");
    static final Opt HIT_COUNT = new Opt("hitCount", "Детали удара", 1, "Мало", "Обычно", "Много", "Максимум");
    static final Opt HIT_TIME = new Opt("hitTime", "Длительность удара", 1, "Короткий", "Обычный", "Долгий");

    static final Opt KEYS = new Opt("keys", "Клавиши на экране", 1, "Выкл", "Вкл");
    static final Opt KEY_STYLE = new Opt("keyStyle", "Стиль клавиш", 0, "Квадраты", "Рамки", "Только буквы");
    static final Opt KEY_SIZE = new Opt("keySize", "Размер клавиш", 1, "Маленький", "Средний", "Большой");
    static final Opt KEY_POS = new Opt("keyPos", "Место клавиш", 0, "Слева снизу", "Слева в центре", "Справа снизу");
    static final Opt ARMOR = new Opt("armor", "Прочность брони", 1, "Выкл", "Проценты", "Числа");
    static final Opt BRIGHT = new Opt("bright", "Fullbright", 0, "Выкл", "Вкл");

    static final Opt SNOW = new Opt("snow", "Частицы меню", 1, "Выкл", "Снег", "Звёзды", "Пузыри");
    static final Opt SNOW_AMOUNT = new Opt("snowAmount", "Количество", 1, "Мало", "Средне", "Много");
    static final Opt GLOW = new Opt("glow", "Сияние меню", 1, "Выкл", "Вкл");

    static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("crazyvisuals.properties");

    static void apply(Opt o) {
        Integer v = saved(o.key);
        if (v != null && v >= 0 && v < o.values.length) o.v = v;
    }

    private static Properties loaded;

    private static Integer saved(String key) {
        if (loaded == null) {
            loaded = new Properties();
            Path file = FMLPaths.CONFIGDIR.get().resolve("crazyvisuals.properties");
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    loaded.load(in);
                } catch (IOException ignored) {
                }
            }
        }
        try {
            String s = loaded.getProperty(key);
            return s == null ? null : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static void save() {
        Properties p = new Properties();
        if (loaded != null) p.putAll(loaded);
        for (Opt o : ALL) p.setProperty(o.key, "" + o.v);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            p.store(out, "CrazyVisuals");
        } catch (IOException ignored) {
        }
    }

    // ---------- Fullbright: ночное зрение только на твоём экране ----------
    private static boolean gaveVision;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            gaveVision = false;
            return;
        }
        if (BRIGHT.v == 1 && ClientEvents.enabled) {
            if (!p.hasEffect(MobEffects.NIGHT_VISION)) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false, false));
                gaveVision = true;
            }
        } else if (gaveVision) {
            p.removeEffect(MobEffects.NIGHT_VISION);
            gaveVision = false;
        }
    }

    // ---------- клавиши и броня ----------
    private static final float[] PRESS = new float[9];

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientEvents.enabled || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        if (KEYS.v == 1) keys(g, mc);
        if (ARMOR.v != 0) armor(g, mc);
    }

    private static void keys(GuiGraphics g, Minecraft mc) {
        Options o = mc.options;
        int s = 16 + KEY_SIZE.v * 4;
        int step = s + 2, w = step * 3 - 2, h = step * 4 - 2;
        int x = KEY_POS.v == 2 ? g.guiWidth() - w - 6 : 6;
        int y = KEY_POS.v == 1 ? (g.guiHeight() - h) / 2 : g.guiHeight() - h - 6;
        int half = (w - 2) / 2, third = (w - 4) / 3;
        key(g, mc, 0, o.keyUp, "W", x + step, y, s, s);
        key(g, mc, 1, o.keyLeft, "A", x, y + step, s, s);
        key(g, mc, 2, o.keyDown, "S", x + step, y + step, s, s);
        key(g, mc, 3, o.keyRight, "D", x + step * 2, y + step, s, s);
        key(g, mc, 4, o.keyAttack, "ЛКМ", x, y + step * 2, half, s);
        key(g, mc, 5, o.keyUse, "ПКМ", x + half + 2, y + step * 2, w - half - 2, s);
        key(g, mc, 6, o.keyShift, "SH", x, y + step * 3, third, s);
        key(g, mc, 7, o.keyJump, "___", x + third + 2, y + step * 3, third, s);
        key(g, mc, 8, o.keySprint, "CT", x + (third + 2) * 2, y + step * 3, w - (third + 2) * 2, s);
    }

    private static void key(GuiGraphics g, Minecraft mc, int id, KeyMapping key, String fallback,
                            int x, int y, int w, int h) {
        PRESS[id] += ((key.isDown() ? 1f : 0f) - PRESS[id]) * 0.35f;
        float p = PRESS[id];
        int rgb = ClientEvents.accent() & 0xFFFFFF;
        // подпись берём из настроек управления, если она короткая
        String name = key.getTranslatedKeyMessage().getString();
        if (name.length() > 3) name = fallback;
        if (KEY_STYLE.v == 0) {
            g.fill(x, y, x + w, y + h, 0x90000000);
            g.fill(x, y, x + w, y + h, ((int) (p * 190) << 24) | rgb);
            g.fill(x, y + h - 1, x + w, y + h, 0xFF000000 | rgb);
        } else if (KEY_STYLE.v == 1) {
            g.fill(x, y, x + w, y + h, ((int) (p * 120) << 24) | rgb);
            g.renderOutline(x, y, w, h, 0xFF000000 | rgb);
        }
        int color = p > 0.5f ? (KEY_STYLE.v == 2 ? 0xFF000000 | rgb : 0xFF000000) : 0xFFFFFFFF;
        g.drawString(mc.font, name, x + (w - mc.font.width(name)) / 2, y + (h - 8) / 2, color, false);
    }

    private static void armor(GuiGraphics g, Minecraft mc) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
        int x = g.guiWidth() - 58, y = g.guiHeight() / 2 - 60;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, x, y);
            if (stack.isDamageableItem()) {
                int max = stack.getMaxDamage(), left = max - stack.getDamageValue();
                int percent = left * 100 / max;
                String text = ARMOR.v == 1 ? percent + "%" : "" + left;
                int color = percent > 50 ? 0xFF55FF55 : percent > 20 ? 0xFFFFDD44 : 0xFFFF4444;
                g.drawString(mc.font, text, x + 20, y + 4, color);
            }
            y += 18;
        }
    }

    // ---------- эффекты меню ----------
    static void menuEffects(GuiGraphics g, int width, int height) {
        float time = (System.currentTimeMillis() % 1000000L) / 1000f;
        int rgb = ClientEvents.accent() & 0xFFFFFF;
        if (GLOW.v == 1) {
            int pulse = 50 + (int) (30 * Math.sin(time * 2));
            g.fillGradient(0, height * 2 / 3, width, height, rgb, (pulse << 24) | rgb);
            g.fillGradient(0, 0, width, height / 4, (pulse << 24) | rgb, rgb);
        }
        if (SNOW.v == 0) return;
        Random r = new Random(7);
        int count = 60 + SNOW_AMOUNT.v * 90;
        for (int i = 0; i < count; i++) {
            float speed = 8 + r.nextFloat() * 30;
            float px = r.nextFloat() * width, py = r.nextFloat() * height;
            int size = 1 + r.nextInt(2);
            int x, y, color;
            if (SNOW.v == 1) {
                x = (int) (px + Math.sin(time + i) * 8);
                y = (int) ((py + time * speed) % height);
                color = 0xD0FFFFFF;
            } else if (SNOW.v == 2) {
                x = (int) px;
                y = (int) py;
                color = ((int) (120 + 120 * Math.sin(time * 3 + i)) << 24) | 0xFFFFFF;
            } else {
                x = (int) (px + Math.sin(time * 2 + i) * 5);
                y = height - (int) ((py + time * speed) % height);
                color = 0xA0000000 | rgb;
            }
            g.fill(x, y, x + size, y + size, color);
        }
    }
}
