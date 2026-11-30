package com.example.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class Cosmetics {
    static final Extra.Opt WINGS = new Extra.Opt("wings", "Крылья", 0,
            "Выкл", "Ангел", "Демон", "Бабочка", "Неон", "Огонь", "Лёд", "Радуга");
    static final Extra.Opt HAT = new Extra.Opt("hat", "Шляпа", 0,
            "Выкл", "Нимб", "Корона", "Цилиндр", "Волшебник", "Рога", "Ушки", "Китайская", "Санта");
    static final Extra.Opt AURA = new Extra.Opt("aura", "Аура", 0, "Выкл", "Кольца", "Орбы", "Спираль", "Руны");
    static final Extra.Opt BACK = new Extra.Opt("cape", "Плащ", 0, "Выкл", "Вкл");
    static final Extra.Opt GLASSES = new Extra.Opt("glasses", "Очки", 0, "Выкл", "Вкл");
    static final Extra.Opt SIZE = new Extra.Opt("wingSize", "Размер крыльев", 1, "Маленькие", "Обычные", "Большие", "Огромные");
    static final Extra.Opt SPEED = new Extra.Opt("wingSpeed", "Взмахи", 1, "Медленно", "Обычно", "Быстро");
    static final Extra.Opt TINT = new Extra.Opt("tint", "Цвет аксессуаров", 0,
            "Как в меню", "Белый", "Чёрный", "Красный", "Золотой", "Розовый", "Синий", "Зелёный");
    static final Extra.Opt WHO = new Extra.Opt("who", "Носят", 0, "Только я", "Все игроки");

    private static final int[] TINTS = {0, 0xF4F4FF, 0x18181E, 0xE0283C, 0xFFC832, 0xFF70C0, 0x3C78FF, 0x40D860};

    private static BufferBuilder b;
    private static Matrix4f m;

    static int tint() {
        return TINT.v == 0 ? ClientEvents.accent() & 0xFFFFFF : TINTS[TINT.v];
    }

    private static void v(double x, double y, double z, int rgb, float a) {
        b.vertex(m, (float) x, (float) y, (float) z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Mth.clamp(a, 0, 1) * 255))
                .endVertex();
    }

    private static void quad(double[] p, double[] q, double[] r, double[] s, int c1, int c2, float a) {
        v(p[0], p[1], p[2], c1, a);
        v(q[0], q[1], q[2], c1, a);
        v(r[0], r[1], r[2], c2, a);
        v(s[0], s[1], s[2], c2, a);
    }

    private static double[] at(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    private static void box(double x1, double y1, double z1, double x2, double y2, double z2, int c) {
        int d = ClientEvents.mix(c, 0, 0.3f), e = ClientEvents.mix(c, 0, 0.5f);
        quad(at(x1, y2, z1), at(x2, y2, z1), at(x2, y2, z2), at(x1, y2, z2), c, c, 1);
        quad(at(x1, y1, z1), at(x2, y1, z1), at(x2, y1, z2), at(x1, y1, z2), e, e, 1);
        quad(at(x1, y1, z1), at(x2, y1, z1), at(x2, y2, z1), at(x1, y2, z1), d, c, 1);
        quad(at(x1, y1, z2), at(x2, y1, z2), at(x2, y2, z2), at(x1, y2, z2), d, c, 1);
        quad(at(x1, y1, z1), at(x1, y1, z2), at(x1, y2, z2), at(x1, y2, z1), e, d, 1);
        quad(at(x2, y1, z1), at(x2, y1, z2), at(x2, y2, z2), at(x2, y2, z1), e, d, 1);
    }

    // круглая лента: конус, цилиндр, кольцо
    private static void band(double y1, double r1, double y2, double r2, int c1, int c2, float a) {
        for (int i = 0; i < 32; i++) {
            double p = i * Math.PI / 16, q = (i + 1) * Math.PI / 16;
            quad(at(Math.cos(p) * r1, y1, Math.sin(p) * r1), at(Math.cos(q) * r1, y1, Math.sin(q) * r1),
                    at(Math.cos(q) * r2, y2, Math.sin(q) * r2), at(Math.cos(p) * r2, y2, Math.sin(p) * r2), c1, c2, a);
        }
    }

    @SubscribeEvent
    public static void render(RenderPlayerEvent.Post e) {
        Player p = e.getEntity();
        if (!ClientEvents.enabled || p.isInvisible() || p.isSleeping() || p.isSwimming() || p.isFallFlying()) return;
        if (WHO.v == 0 && p != Minecraft.getInstance().player) return;
        float partial = e.getPartialTick();
        float time = p.tickCount + partial;
        float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        float head = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
        float pitch = Mth.lerp(partial, p.xRotO, p.getXRot());
        double sneak = p.isCrouching() ? -0.2 : 0;
        PoseStack pose = e.getPoseStack();

        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tess = Tesselator.getInstance();
        b = tess.getBuilder();

        // тело: крылья, плащ, аура
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-body));
        m = pose.last().pose();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        if (WINGS.v != 0) wings(time, sneak);
        if (BACK.v != 0) cape(p, time, sneak);
        if (AURA.v != 0) aura(time);
        tess.end();
        pose.popPose();

        // голова: шляпа и очки
        pose.pushPose();
        pose.translate(0, 1.41 + sneak, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-head));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        m = pose.last().pose();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        if (HAT.v != 0) hat(time);
        if (GLASSES.v != 0) {
            int c = tint();
            for (int s = -1; s <= 1; s += 2) {
                box(s * 0.05, 0.19, 0.245, s * 0.18, 0.27, 0.26, 0x101014);
                box(s * 0.05, 0.27, 0.245, s * 0.19, 0.29, 0.265, c);
                box(s * 0.235, 0.26, 0, s * 0.25, 0.28, 0.26, c);
            }
            box(-0.05, 0.25, 0.245, 0.05, 0.27, 0.26, c);
        }
        tess.end();
        pose.popPose();

        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    private static void wings(float time, double sneak) {
        int type = WINGS.v;
        double scale = new double[]{0.7, 1, 1.35, 1.8}[SIZE.v];
        float speed = new float[]{0.06f, 0.12f, 0.25f}[SPEED.v];
        double flap = 0.35 + Math.sin(time * speed) * 0.3;
        for (int side = -1; side <= 1; side += 2) {
            if (type == 3) { // бабочка: два круглых крыла с узором
                lobe(side, flap, sneak, 0.55 * scale, 35, 0.45 * scale, tint(), 0xFFFFFF);
                lobe(side, flap, sneak, 0.4 * scale, -40, 0.32 * scale, ClientEvents.mix(tint(), 0, 0.3f), tint());
                continue;
            }
            int feathers = 16;
            for (int layer = 0; layer < 2; layer++) {
                for (int i = 0; i < feathers; i++) {
                    float t = i / (float) (feathers - 1);
                    int inner, outer;
                    if (type == 1) { inner = 0xFFFFFF; outer = ClientEvents.mix(0xFFFFFF, tint(), 0.35f); }
                    else if (type == 2) { inner = 0x14080C; outer = ClientEvents.mix(0x33080F, 0xE0283C, t); }
                    else if (type == 4) { inner = tint(); outer = 0xFFFFFF; }
                    else if (type == 5) { inner = 0xFFEE55; outer = ClientEvents.mix(0xFF8800, 0xCC1100, t); }
                    else if (type == 6) { inner = 0xEAFBFF; outer = 0x55AAFF; }
                    else { inner = Mth.hsvToRgb((t + time * 0.01f) % 1f, 0.7f, 1f); outer = inner; }
                    // кость крыла идёт дугой, перья свисают вниз
                    double reach = (0.1 + t * 0.95) * scale * (layer == 0 ? 1 : 0.75);
                    double rise = (Math.sin(t * Math.PI * 0.75) * 0.55 - t * t * 0.15) * scale;
                    double len = (0.25 + Math.sin(t * Math.PI * 0.85) * 0.5) * scale * (layer == 0 ? 1 : 0.55);
                    if (type == 2) len *= i % 3 == 0 ? 1.25 : 0.7;
                    if (type == 5) len *= 1 + 0.2 * Math.sin(time * 0.4 + i);
                    double w = 0.045 * scale;
                    double x = side * (0.08 + reach * Math.cos(flap));
                    double z = -0.16 - layer * 0.015 - reach * Math.sin(flap);
                    double y = 1.25 + sneak + rise;
                    double dx = side * w * Math.cos(flap), dz = -w * Math.sin(flap);
                    double tipX = x + side * len * 0.45 * t;
                    float alpha = type == 4 ? 0.75f : type == 6 ? 0.85f : 1f;
                    quad(at(x - dx, y + 0.04, z - dz), at(x + dx, y + 0.04, z + dz),
                            at(tipX + dx, y - len * 0.8, z + dz), at(tipX - dx * 0.2, y - len, z - dz * 0.2),
                            inner, outer, alpha);
                }
            }
        }
    }

    private static void lobe(int side, double flap, double sneak, double dist, double angle, double radius, int c1, int c2) {
        double a = Math.toRadians(angle);
        double cu = Math.cos(a) * dist, cy = 1.15 + sneak + Math.sin(a) * dist;
        for (int ring = 0; ring < 3; ring++) {
            double r = radius * (1 - ring * 0.32);
            int c = ring == 1 ? c2 : ring == 2 ? 0x201828 : c1;
            for (int i = 0; i < 24; i++) {
                double p = i * Math.PI / 12, q = (i + 1) * Math.PI / 12;
                quad(wingPoint(side, flap, cu, cy, ring), wingPoint(side, flap, cu + Math.cos(p) * r, cy + Math.sin(p) * r, ring),
                        wingPoint(side, flap, cu + Math.cos(q) * r, cy + Math.sin(q) * r, ring),
                        wingPoint(side, flap, cu, cy, ring), c, c, 0.9f);
            }
        }
    }

    private static double[] wingPoint(int side, double flap, double u, double y, int layer) {
        return at(side * (0.05 + u * Math.cos(flap)), y, -0.17 - u * Math.sin(flap) - layer * 0.004);
    }

    private static void cape(Player p, float time, double sneak) {
        double move = Math.min(1, Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 4);
        int c = tint();
        double px = 0, py = 1.4 + sneak, pz = -0.15;
        for (int i = 1; i <= 12; i++) {
            double y = 1.4 + sneak - i * (0.085 - move * 0.035);
            double z = -0.15 - i * (0.008 + move * 0.055) - Math.sin(time * 0.2 + i * 0.5) * 0.004 * i;
            int col = ClientEvents.mix(c, 0, i / 20f);
            quad(at(-0.25, py, pz), at(0.25, py, pz), at(0.25, y, z), at(-0.25, y, z), col, col, 1);
            if (i == 4 || i == 5) {
                double half = i == 4 ? 0.08 : 0.04;
                quad(at(-half, py, pz - 0.003), at(half, py, pz - 0.003), at(half, y, z - 0.003), at(-half, y, z - 0.003),
                        0xFFFFFF, 0xFFFFFF, 1);
            }
            px = 0;
            py = y;
            pz = z;
        }
    }

    private static void aura(float time) {
        int c = tint();
        if (AURA.v == 1) {
            for (int k = 0; k < 3; k++) {
                double y = 0.2 + ((time * 0.02 + k / 3.0) % 1) * 1.7;
                band(y, 0.65, y + 0.04, 0.65, c, 0xFFFFFF, 0.7f);
            }
        } else if (AURA.v == 2) {
            for (int k = 0; k < 5; k++) {
                double a = time * 0.08 + k * Math.PI * 0.4;
                double x = Math.cos(a) * 0.75, z = Math.sin(a) * 0.75, y = 1 + Math.sin(a * 2 + k) * 0.4;
                box(x - 0.05, y - 0.05, z - 0.05, x + 0.05, y + 0.05, z + 0.05, c);
            }
        } else if (AURA.v == 3) {
            for (int i = 0; i < 90; i++) {
                double a = i * 0.25 + time * 0.12, y = i / 45.0;
                double x = Math.cos(a) * 0.6, z = Math.sin(a) * 0.6;
                box(x - 0.02, y, z - 0.02, x + 0.02, y + 0.04, z + 0.02, ClientEvents.mix(c, 0xFFFFFF, i / 90f));
            }
        } else {
            band(0.03, 0.8, 0.03, 0.86, c, c, 0.9f);
            band(0.03, 0.55, 0.03, 0.58, c, c, 0.7f);
            for (int k = 0; k < 8; k++) {
                double a = time * 0.03 + k * Math.PI / 4;
                double x = Math.cos(a) * 0.71, z = Math.sin(a) * 0.71;
                box(x - 0.05, 0.02, z - 0.05, x + 0.05, 0.04, z + 0.05, 0xFFFFFF);
            }
        }
    }

    private static void hat(float time) {
        int c = tint();
        double top = 0.48;
        switch (HAT.v) {
            case 1 -> {
                double y = top + 0.15 + Math.sin(time * 0.1) * 0.02;
                band(y, 0.2, y, 0.3, 0xFFEE88, 0xFFCC22, 1);
                band(y, 0.3, y, 0.36, 0xFFCC22, 0xFFCC22, 0.3f);
            }
            case 2 -> {
                band(top - 0.03, 0.27, top + 0.08, 0.27, 0xC89018, 0xFFD840, 1);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4, x = Math.cos(a) * 0.27, z = Math.sin(a) * 0.27;
                    box(x - 0.035, top + 0.07, z - 0.035, x + 0.035, top + 0.17, z + 0.035, 0xFFD840);
                    box(x - 0.02, top + 0.17, z - 0.02, x + 0.02, top + 0.21, z + 0.02, i % 2 == 0 ? 0xFF3355 : c);
                }
            }
            case 3 -> {
                band(top, 0, top, 0.4, 0x15151A, 0x25252C, 1);
                band(top, 0.24, top + 0.36, 0.25, 0x15151A, 0x303038, 1);
                band(top + 0.36, 0.25, top + 0.36, 0, 0x303038, 0x25252C, 1);
                band(top + 0.04, 0.252, top + 0.11, 0.253, c, c, 1);
            }
            case 4 -> {
                band(top, 0, top, 0.46, c, ClientEvents.mix(c, 0, 0.3f), 1);
                band(top, 0.26, top + 0.3, 0.14, c, ClientEvents.mix(c, 0, 0.2f), 1);
                band(top + 0.3, 0.14, top + 0.58, 0, ClientEvents.mix(c, 0, 0.2f), c, 1);
                band(top + 0.02, 0.27, top + 0.08, 0.246, 0xFFD840, 0xFFD840, 1);
            }
            case 5 -> {
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = 0; i < 7; i++) {
                        double x = s * (0.15 + i * 0.025), y = top - 0.04 + i * 0.045, r = 0.055 - i * 0.007;
                        box(x - r, y, 0.08 - r - i * i * 0.003, x + r, y + 0.05, 0.08 + r - i * i * 0.003,
                                ClientEvents.mix(0x200808, 0xE0283C, i / 7f));
                    }
                }
            }
            case 6 -> {
                for (int s = -1; s <= 1; s += 2) {
                    quad(at(s * 0.24, top, 0.02), at(s * 0.07, top, 0.02), at(s * 0.2, top + 0.2, 0.02), at(s * 0.2, top + 0.2, 0.02), c, c, 1);
                    quad(at(s * 0.21, top + 0.01, 0.025), at(s * 0.11, top + 0.01, 0.025), at(s * 0.19, top + 0.14, 0.025), at(s * 0.19, top + 0.14, 0.025), 0xFFAACC, 0xFFAACC, 1);
                }
            }
            case 7 -> {
                band(top - 0.05, 0.55, top + 0.25, 0, c, ClientEvents.mix(c, 0xFFFFFF, 0.5f), 0.85f);
                band(top - 0.052, 0.56, top - 0.035, 0.52, 0xFFFFFF, 0xFFFFFF, 1);
            }
            case 8 -> {
                band(top - 0.05, 0.28, top + 0.05, 0.28, 0xFFFFFF, 0xDDDDEE, 1);
                band(top + 0.05, 0.26, top + 0.28, 0.12, 0xD01828, 0xE83040, 1);
                band(top + 0.28, 0.12, top + 0.38, 0.03, 0xE83040, 0xD01828, 1);
                box(-0.06, top + 0.33, -0.06, 0.06, top + 0.45, 0.06, 0xFFFFFF);
            }
            default -> {
            }
        }
    }
}
