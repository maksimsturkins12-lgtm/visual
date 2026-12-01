package com.example.visuals;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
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
            "Выкл", "Нимб", "Корона", "Цилиндр", "Волшебник", "Рога демона", "Ушки", "Китайская", "Санта",
            "Бараньи рога", "Оленьи рога", "Ледяные рога", "Венок");
    static final Extra.Opt AURA = new Extra.Opt("aura", "Аура", 0, "Выкл", "Кольца", "Орбы", "Спираль", "Руны");
    static final Extra.Opt BACK = new Extra.Opt("cape", "Плащ", 0,
            "Выкл", "Королевский", "Звёздное небо", "Пламя", "Неон", "Радуга");
    static final Extra.Opt GLASSES = new Extra.Opt("glasses", "Очки", 0, "Выкл", "Вкл");
    static final Extra.Opt SIZE = new Extra.Opt("wingSize", "Размер крыльев", 1, "Маленькие", "Обычные", "Большие", "Огромные");
    static final Extra.Opt SPEED = new Extra.Opt("wingSpeed", "Взмахи", 1, "Медленно", "Обычно", "Быстро");
    static final Extra.Opt TINT = new Extra.Opt("tint", "Цвет аксессуаров", 0,
            "Как в меню", "Белый", "Чёрный", "Красный", "Золотой", "Розовый", "Синий", "Зелёный");
    static final Extra.Opt WHO = new Extra.Opt("who", "Носят", 0, "Только я", "Все игроки");

    private static final int[] TINTS = {0, 0xF4F4FF, 0x18181E, 0xE0283C, 0xFFC832, 0xFF70C0, 0x3C78FF, 0x40D860};

    private static BufferBuilder b;
    private static Matrix4f m;
    private static float ambient = 1; // освещённость места, где стоит игрок

    static int tint() {
        return TINT.v == 0 ? ClientEvents.accent() & 0xFFFFFF : TINTS[TINT.v];
    }

    private static void v(double x, double y, double z, int rgb, float a) {
        b.vertex(m, (float) x, (float) y, (float) z)
                .color((int) ((rgb >> 16 & 255) * ambient), (int) ((rgb >> 8 & 255) * ambient), (int) ((rgb & 255) * ambient), (int) (Mth.clamp(a, 0, 1) * 255))
                .endVertex();
    }

    private static void quad(double[] p, double[] q, double[] r, double[] s, int c1, int c2, float a) {
        v4(p, c1, q, c1, r, c2, s, c2, a);
    }

    // свет по наклону поверхности: тени и блики
    private static int shade(int rgb, double[] p, double[] q, double[] r, double[] s) {
        double ax = r[0] - p[0], ay = r[1] - p[1], az = r[2] - p[2];
        double bx = s[0] - q[0], by = s[1] - q[1], bz = s[2] - q[2];
        double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-9) return rgb;
        double light = Math.abs(nx * 0.35 + ny * 0.75 - nz * 0.56) / len;
        int out = ClientEvents.mix(rgb, 0, (float) ((1 - light) * 0.34));
        return ClientEvents.mix(out, 0xFFFFFF, (float) (Math.pow(light, 14) * 0.22));
    }

    private static void gem(double x, double y, double z, double r, int color) {
        double[][] ring = {at(x + r, y, z), at(x, y, z + r), at(x - r, y, z), at(x, y, z - r)};
        for (int i = 0; i < 4; i++) {
            double[] a = ring[i], c = ring[(i + 1) % 4], up = at(x, y + r * 1.4, z), down = at(x, y - r * 1.4, z);
            int light = ClientEvents.mix(color, 0xFFFFFF, i % 2 == 0 ? 0.55f : 0.15f);
            quad(up, up, a, c, 0xFFFFFF, light, 1);
            quad(down, down, a, c, ClientEvents.mix(color, 0, 0.45f), light, 1);
        }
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

    // круглая лента: конус, цилиндр, кольцо, с боковым светом и фактурой
    private static void band(double y1, double r1, double y2, double r2, int c1, int c2, float a) {
        int rows = Tools.pick(2, 4, 8), parts = Tools.pick(24, 40, 64);
        for (int j = 0; j < rows; j++) {
            double t1 = j / (double) rows, t2 = (j + 1) / (double) rows;
            for (int i = 0; i < parts; i++) {
                double p = i * Math.PI * 2 / parts, q = (i + 1) * Math.PI * 2 / parts;
                vertexOnBand(y1, r1, y2, r2, c1, c2, a, p, t1, i, j);
                vertexOnBand(y1, r1, y2, r2, c1, c2, a, q, t1, i + 1, j);
                vertexOnBand(y1, r1, y2, r2, c1, c2, a, q, t2, i + 1, j + 1);
                vertexOnBand(y1, r1, y2, r2, c1, c2, a, p, t2, i, j + 1);
            }
        }
    }

    private static void vertexOnBand(double y1, double r1, double y2, double r2, int c1, int c2, float a,
                                     double angle, double t, int i, int j) {
        double r = r1 + (r2 - r1) * t;
        int color = lit(ClientEvents.mix(c1, c2, (float) t), angle);
        int noise = Math.floorMod((i % 64) * 73 + j * 151, 11);
        color = ClientEvents.mix(color, noise > 5 ? 0xFFFFFF : 0, Math.abs(noise - 5) * 0.012f);
        color = ClientEvents.mix(color, 0, (float) ((1 - t) * 0.14));
        v(Math.cos(angle) * r, y1 + (y2 - y1) * t, Math.sin(angle) * r, color, a);
    }

    private static int lit(int rgb, double angle) {
        double l = Math.cos(angle - 0.9);
        if (l > 0.97) rgb = ClientEvents.mix(rgb, 0xFFFFFF, (float) ((l - 0.97) * 9));
        return l > 0 ? ClientEvents.mix(rgb, 0xFFFFFF, (float) (l * l * l * 0.35))
                : ClientEvents.mix(rgb, 0, (float) (-l * 0.4));
    }

    @SubscribeEvent
    public static void render(RenderPlayerEvent.Post e) {
        Player p = e.getEntity();
        if (!ClientEvents.enabled || p.isInvisible() || p.isSleeping() || p.isSwimming() || p.isFallFlying()) return;
        if (WHO.v == 0 && p != Minecraft.getInstance().player) return;
        // далёких игроков не наряжаем: их всё равно не разглядеть
        int far = Tools.pick(16, 28, 48);
        if (Minecraft.getInstance().player != null && p.distanceToSqr(Minecraft.getInstance().player) > far * far) return;
        float partial = e.getPartialTick();
        float time = p.tickCount + partial;
        float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        float head = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
        float pitch = Mth.lerp(partial, p.xRotO, p.getXRot());
        double sneak = p.isCrouching() ? -0.2 : 0;
        PoseStack pose = e.getPoseStack();
        float raw = p.level().getMaxLocalRawBrightness(p.blockPosition().above()) / 15f;
        ambient = Extra.BRIGHT.v == 1 ? 1 : 0.35f + 0.65f * raw;
        // огонь, неон и радуга светятся сами
        if (WINGS.v == 4 || WINGS.v == 5 || WINGS.v == 7) ambient = Math.max(ambient, 0.9f);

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
        if (BACK.v != 0) cape(p, time, sneak);
        tess.end();
        if (WINGS.v != 0) wings(time, sneak);
        if (AURA.v != 0) aura(time);
        b = tess.getBuilder();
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

    // точка крыла: u - в сторону, h - вверх, depth - слой
    private static double[] wp(int side, double flap, double u, double h, double depth) {
        // кончик крыла отстаёт от корня, поэтому взмах выглядит живым
        double a = flap * (0.6 + Math.min(1.4, Math.abs(u)) * 0.45);
        return at(side * (0.06 + u * Math.cos(a)), h, -0.17 - u * Math.sin(a) - depth);
    }

    private static void v4(double[] p, int cp, double[] q, int cq, double[] r, int cr, double[] s, int cs, float a) {
        cp = shade(cp, p, q, r, s);
        cq = shade(cq, p, q, r, s);
        cr = shade(cr, p, q, r, s);
        cs = shade(cs, p, q, r, s);
        v(p[0], p[1], p[2], cp, a);
        v(q[0], q[1], q[2], cq, a);
        v(r[0], r[1], r[2], cr, a);
        v(s[0], s[1], s[2], cs, a);
    }

    // объёмные крылья: каждое перо отдельное, плюс круглая кость
    private static void wings(float time, double sneak) {
        int type = WINGS.v;
        double k = new double[]{0.7, 1, 1.35, 1.8}[SIZE.v];
        float speed = new float[]{0.06f, 0.12f, 0.25f}[SPEED.v];
        double flap = 0.38 + Math.sin(time * speed) * 0.32;
        double root = 1.25 + sneak;
        boolean feathers = type != 2 && type != 3;

        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, feathers ? Tex.FEATHER : Tex.of(type == 2 ? "wing/demon" : "wing/butterfly"));
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buffer = tess.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (int side = -1; side <= 1; side += 2) {
            if (feathers) featherWing(buffer, type, side, flap, root, k, time);
            else curvedWing(buffer, type, side, flap, root, k);
        }
        tess.end();

        // кости, когти и тельце
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b = tess.getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int side = -1; side <= 1; side += 2) {
            if (feathers) {
                double[][] path = new double[13][];
                double[] radius = new double[13];
                for (int i = 0; i <= 12; i++) {
                    double[] p = bone(i / 12.0 * 0.96);
                    path[i] = wp(side, flap, p[0] * k, root + p[1] * k, 0.03 * k);
                    radius[i] = (0.045 - i * 0.0030) * k;
                }
                int color = type == 5 ? 0xFFD878 : type == 6 ? 0xD8F4FF : type == 4 ? tint() : 0xECEAF2;
                tube(path, radius, color, color, 8);
            } else if (type == 2) {
                double[][] tips = {{1.30, 0.42}, {1.15, -0.12}, {0.82, -0.48}, {0.44, -0.62}};
                double[] elbow = {0.46, 0.55};
                demonBone(side, flap, root, k, new double[]{0.03, 0.05}, elbow, 0.055, 0.04);
                for (double[] tip : tips) demonBone(side, flap, root, k, elbow, tip, 0.032, 0.006);
                demonBone(side, flap, root, k, elbow, new double[]{0.55, 0.80}, 0.034, 0.002);
            }
        }
        if (type == 3) {
            tube(new double[][]{at(0, root - 0.32, -0.18), at(0, root - 0.15, -0.2), at(0, root + 0.05, -0.2), at(0, root + 0.18, -0.19)},
                    new double[]{0.015, 0.05, 0.065, 0.04}, 0x181020, 0x30243C, 10);
        }
        tess.end();
    }

    private static double[] bone(double t) {
        return new double[]{0.03 + t * 0.9, Math.sin(t * Math.PI * 0.72) * 0.55 - t * t * 0.08};
    }

    private static void featherWing(BufferBuilder buffer, int type, int side, double flap, double root, double k, float time) {
        float light = type == 4 || type == 5 || type == 7 ? 1 : ambient;
        float alpha = type == 4 ? 0.85f : type == 6 ? 0.92f : 1f;
        int[] counts = {21, 19, 17, 15};
        double[] lengths = {1, 0.68, 0.43, 0.24};
        int segments = Tools.pick(3, 4, 6);
        for (int layer = 0; layer < Tools.pick(3, 4, 4); layer++) {
            for (int i = 0; i < counts[layer]; i++) {
                double t = i / (double) (counts[layer] - 1);
                double[] start = bone(t * 0.96);
                double angle = -Math.PI / 2 + Math.pow(t, 1.7) * 1.35 + Math.sin(time * 0.25 + i * 0.8) * 0.018;
                double len = (0.32 + Math.sin(t * Math.PI * 0.8) * 0.28 + t * 0.28) * lengths[layer] * k;
                double width = (0.085 - layer * 0.009) * k;
                int base, tip;
                if (type == 1) { base = 0xFFFFFF; tip = 0xD4DAEE; }
                else if (type == 4) { base = 0xFFFFFF; tip = tint(); }
                else if (type == 5) {
                    base = 0xFFF4A8; tip = ClientEvents.mix(0xFF7800, 0xA80800, (float) t);
                    len *= 1 + 0.15 * Math.sin(time * 0.4 + i * 1.7 + layer);
                }
                else if (type == 6) { base = 0xF6FEFF; tip = 0x3E90F4; }
                else {
                    base = Mth.hsvToRgb((float) (t * 0.8 + time * 0.006) % 1f, 0.4f, 1f);
                    tip = Mth.hsvToRgb((float) (t * 0.8 + 0.12 + time * 0.006) % 1f, 0.85f, 1f);
                }
                if (layer > 1) tip = ClientEvents.mix(base, tip, 0.5f);
                double dx = Math.cos(angle), dy = Math.sin(angle);
                double u = start[0] * k, h = root + start[1] * k + layer * 0.012 * k;
                double depth = layer * 0.028 * k + i * 0.0012;
                for (int seg = 0; seg < segments; seg++) {
                    for (int half = -1; half <= 0; half++) {
                        int[][] corners = {{seg, half}, {seg, half + 1}, {seg + 1, half + 1}, {seg + 1, half}};
                        for (int[] c : corners) {
                            double s = c[0] / (double) segments, across = c[1];
                            // стержень приподнят, кончик загнут: перо получается выпуклым
                            double lift = (across == 0 ? 0.022 : 0) * k - s * s * 0.07 * k;
                            double[] p = wp(side, flap, u + dx * len * s - dy * width * across,
                                    h + dy * len * s + dx * width * across, depth + lift);
                            int color = ClientEvents.mix(base, tip, (float) Math.pow(s, 1.3));
                            double shadow = light * (across < 0 ? 0.78 : across > 0 ? 0.94 : 1) * (0.72 + 0.28 * Math.min(1, s * 2.2));
                            Tex.vertex(buffer, m, p[0], p[1], p[2], ClientEvents.mix(0, color, (float) shadow), alpha,
                                    (float) (0.5 + across * 0.5), (float) s);
                        }
                    }
                }
            }
        }
    }

    // изгиб перепонки в глубину
    private static double billow(int type, double u, double h, double k) {
        if (type == 2) return (Math.sin(u * 2.4) * 0.09 + Math.sin(Math.atan2(h - 0.55, u - 0.46) * 8) * 0.028) * k;
        return Math.sin(Math.min(u, 1.4) / 1.4 * Math.PI) * 0.14 * k;
    }

    private static void curvedWing(BufferBuilder buffer, int type, int side, double flap, double root, double k) {
        int color = type == 3 ? tint() : 0xFFFFFF;
        int n = Tools.pick(10, 16, 22);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] c : corners) {
                    float tu = c[0] / (float) n, tv = c[1] / (float) n;
                    double u = tu * 1.6, h = 0.9 - tv * 1.8;
                    double bend = billow(type, u, h, k);
                    double[] p = wp(side, flap, u * k, root + h * k, bend);
                    double next = billow(type, u + 0.05, h, k);
                    float shadow = ambient * Mth.clamp((float) (0.85 + (next - bend) * 7), 0.5f, 1.1f);
                    Tex.vertex(buffer, m, p[0], p[1], p[2], ClientEvents.mix(0, color, Math.min(1, shadow)), 1, tu, tv);
                }
            }
        }
    }

    private static void demonBone(int side, double flap, double root, double k, double[] from, double[] to, double r1, double r2) {
        double[][] path = new double[11][];
        double[] radius = new double[11];
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            double u = from[0] + (to[0] - from[0]) * t;
            double h = from[1] + (to[1] - from[1]) * t + Math.sin(t * Math.PI) * 0.035;
            path[i] = wp(side, flap, u * k, root + h * k, billow(2, u, h, k) + 0.012);
            radius[i] = (r1 + (r2 - r1) * t) * k * (i == 0 || i == 10 ? 1.15 : 1);
        }
        tube(path, radius, 0x3A0A10, 0x8A2430, 8);
    }

    // круглая трубка вдоль пути: кости, рога, нимб
    private static void tube(double[][] path, double[] radius, int c1, int c2, int sides) {
        sides = Math.min(sides, Tools.pick(5, 8, 12));
        double[][][] rings = new double[path.length][sides + 1][];
        for (int i = 0; i < path.length; i++) {
            double[] a = path[Math.max(0, i - 1)], c = path[Math.min(path.length - 1, i + 1)];
            Vec3 d = new Vec3(c[0] - a[0], c[1] - a[1], c[2] - a[2]).normalize();
            Vec3 n = d.cross(new Vec3(0.13, 0.31, 0.94)).normalize();
            Vec3 o = d.cross(n).normalize();
            for (int j = 0; j <= sides; j++) {
                double q = j * Math.PI * 2 / sides;
                Vec3 off = n.scale(Math.cos(q) * radius[i]).add(o.scale(Math.sin(q) * radius[i]));
                rings[i][j] = at(path[i][0] + off.x, path[i][1] + off.y, path[i][2] + off.z);
            }
        }
        for (int i = 0; i + 1 < path.length; i++) {
            int from = ClientEvents.mix(c1, c2, i / (float) (path.length - 1));
            int to = ClientEvents.mix(c1, c2, (i + 1) / (float) (path.length - 1));
            for (int j = 0; j < sides; j++) {
                v4(rings[i][j], from, rings[i][j + 1], from, rings[i + 1][j + 1], to, rings[i + 1][j], to, 1);
            }
        }
    }

    // трубка по формуле: t идёт от 0 до 1
    private static void curve(int steps, java.util.function.DoubleFunction<double[]> shape,
                              java.util.function.DoubleUnaryOperator radius, int c1, int c2) {
        double[][] path = new double[steps + 1][];
        double[] r = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            path[i] = shape.apply(t);
            r[i] = radius.applyAsDouble(t);
        }
        tube(path, r, c1, c2, 12);
    }

    // плащ из сетки: складки, волны на ветру и рисунок
    private static void cape(Player p, float time, double sneak) {
        double move = Math.min(1, Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 4);
        int cols = Tools.pick(10, 18, 28), rows = Tools.pick(16, 28, 44);
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                v4(capePoint(i, j, cols, rows, time, sneak, move), capeColor(i, j, cols, rows, time),
                        capePoint(i + 1, j, cols, rows, time, sneak, move), capeColor(i + 1, j, cols, rows, time),
                        capePoint(i + 1, j + 1, cols, rows, time, sneak, move), capeColor(i + 1, j + 1, cols, rows, time),
                        capePoint(i, j + 1, cols, rows, time, sneak, move), capeColor(i, j + 1, cols, rows, time), 1);
            }
        }
        box(-0.27, 1.38 + sneak, -0.18, 0.27, 1.43 + sneak, -0.13, 0x8A6418);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 0.2 - 0.045, 1.35 + sneak, -0.19, s * 0.2 + 0.045, 1.45 + sneak, -0.12, 0xE8B830);
            gem(s * 0.2, 1.4 + sneak, -0.2, 0.028, tint());
        }
    }

    private static double[] capePoint(int i, int j, int cols, int rows, float time, double sneak, double move) {
        double x = i / (double) cols - 0.5, t = j / (double) rows;
        double width = 0.5 + t * 0.22;
        double fold = Math.sin(x * 19) * 0.026 * Math.sqrt(t) + Math.sin(x * 41 + t * 4) * 0.007 * t;
        double wave = Math.sin(time * 0.18 - t * 6 + x * 2) * (0.025 + move * 0.06) * t;
        double y = 1.4 + sneak - t * (1.05 - move * 0.45);
        double z = -0.16 - t * (0.1 + move * 0.75) + fold + wave;
        return at(x * width, y, z);
    }

    private static int capeColor(int i, int j, int cols, int rows, float time) {
        float x = i / (float) cols, t = j / (float) rows;
        float shade = (float) (0.5 - 0.5 * Math.sin((x - 0.5) * 19)) * 0.28f;
        // переплетение ткани и мягкая тень под плечами
        shade += ((i + j) % 2) * 0.05f + Math.floorMod(i * 31 + j * 17, 7) * 0.008f + Math.max(0, 0.18f - t);
        boolean border = i <= 1 || i >= cols - 1 || j >= rows - 1;
        int c;
        switch (BACK.v) {
            case 1 -> {
                double emblem = Math.abs(x - 0.5) * 2.2 + Math.abs(t - 0.38) * 3.2;
                c = border ? 0xE8B830 : emblem < 0.55 ? 0xFFD850 : ClientEvents.mix(tint(), 0, t * 0.45f);
            }
            case 2 -> {
                boolean star = Math.floorMod(i * 73 + j * 151, 61) == 0;
                c = star ? 0xFFFFFF : ClientEvents.mix(0x070A28, 0x4A1E78, t + 0.2f * Mth.sin(time * 0.05f + x * 5));
            }
            case 3 -> {
                float heat = t + 0.22f * Mth.sin(time * 0.25f + i * 0.95f) + 0.12f * Mth.sin(time * 0.4f - j * 0.45f);
                c = heat < 0.5f ? 0x180404 : heat < 0.75f ? ClientEvents.mix(0x180404, 0xE03000, (heat - 0.5f) * 4)
                        : ClientEvents.mix(0xE03000, 0xFFE860, Math.min(1, (heat - 0.75f) * 4));
            }
            case 4 -> {
                float pulse = (t * 3 - time * 0.04f) % 1;
                if (pulse < 0) pulse += 1;
                c = border || pulse < 0.12f ? tint() : 0x0C0C14;
            }
            default -> c = Mth.hsvToRgb((t + x * 0.3f + time * 0.01f) % 1f, 0.75f, 1f);
        }
        return ClientEvents.mix(c, 0, shade);
    }

    private static Vec3 vec(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    private static void aura(float time) {
        int c = tint();
        boolean circle = AURA.v == 4;
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, AURA.v == 1 ? Tex.RING : circle ? Tex.CIRCLE : Tex.GLOW);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buffer = tess.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        if (AURA.v == 1) {
            for (int i = 0; i < 4; i++) {
                double phase = (time * 0.015 + i / 4.0) % 1;
                float alpha = (float) Math.sin(phase * Math.PI);
                Tex.quad(buffer, m, vec(0, phase * 2, 0), vec(0.95, 0, 0), vec(0, 0, 0.95), c, alpha);
            }
        } else if (circle) {
            double a = time * 0.025;
            Tex.quad(buffer, m, vec(0, 0.03, 0), vec(Math.cos(a) * 1.25, 0, Math.sin(a) * 1.25),
                    vec(-Math.sin(a) * 1.25, 0, Math.cos(a) * 1.25), c, 1);
            Tex.quad(buffer, m, vec(0, 0.05, 0), vec(Math.cos(-a * 2) * 0.7, 0, Math.sin(-a * 2) * 0.7),
                    vec(-Math.sin(-a * 2) * 0.7, 0, Math.cos(-a * 2) * 0.7), ClientEvents.mix(c, 0xFFFFFF, 0.5f), 0.8f);
        } else {
            int count = AURA.v == 2 ? 6 : 90;
            for (int i = 0; i < count; i++) {
                boolean orbs = AURA.v == 2;
                // у орбов есть хвосты из затухающих копий
                for (int tail = 0; tail < (orbs ? 10 : 1); tail++) {
                    double a = orbs ? (time - tail * 1.2) * 0.08 + i * Math.PI / 3 : i * 0.25 + time * 0.12;
                    double radius = orbs ? 0.85 : 0.65;
                    double y = orbs ? 1 + Math.sin(a * 2 + i) * 0.45 : i / 45.0;
                    double size = orbs ? 0.2 * (1 - tail / 11.0) : 0.09;
                    Vec3 at = vec(Math.cos(a) * radius, y, Math.sin(a) * radius);
                    float alpha = orbs ? 1 - tail / 10f : 0.9f;
                    int color = ClientEvents.mix(c, 0xFFFFFF, orbs && tail == 0 ? 0.6f : 0);
                    Tex.quad(buffer, m, at, vec(size, 0, 0), vec(0, size, 0), color, alpha);
                    Tex.quad(buffer, m, at, vec(0, 0, size), vec(0, size, 0), color, alpha);
                    Tex.quad(buffer, m, at, vec(size, 0, 0), vec(0, 0, size), color, alpha);
                }
            }
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    private static void hat(float time) {
        int c = tint();
        double top = 0.48;
        switch (HAT.v) {
            case 1 -> {
                double y = top + 0.16 + Math.sin(time * 0.1) * 0.02;
                curve(48, t -> at(Math.cos(t * Math.PI * 2) * 0.27, y, Math.sin(t * Math.PI * 2) * 0.27),
                        t -> 0.032, 0xFFE060, 0xFFE060);
                band(y, 0.3, y, 0.42, 0xFFE880, 0xFFE880, 0.22f);
                band(y, 0.24, y, 0.14, 0xFFE880, 0xFFE880, 0.22f);
                for (int i = 0; i < 6; i++) {
                    double a = time * 0.05 + i * Math.PI / 3;
                    gem(Math.cos(a) * 0.27, y + 0.06, Math.sin(a) * 0.27, 0.014, 0xFFF8C0);
                }
            }
            case 2 -> {
                band(top - 0.03, 0.27, top + 0.08, 0.27, 0xC89018, 0xFFD840, 1);
                band(top + 0.0, 0.272, top + 0.045, 0.272, 0x901428, 0xC02040, 1);
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2;
                    curve(12, t -> at(Math.cos(a) * 0.27 * Math.cos(t * Math.PI / 2), top + 0.08 + Math.sin(t * Math.PI / 2) * 0.2,
                            Math.sin(a) * 0.27 * Math.cos(t * Math.PI / 2)), t -> 0.018, 0xD8A020, 0xFFE870);
                }
                gem(0, top + 0.33, 0, 0.045, c);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4, x = Math.cos(a) * 0.27, z = Math.sin(a) * 0.27;
                    box(x - 0.035, top + 0.07, z - 0.035, x + 0.035, top + 0.17, z + 0.035, 0xFFD840);
                    gem(x, top + 0.2, z, 0.022, i % 2 == 0 ? 0xFF3355 : c);
                    gem(Math.cos(a + 0.39) * 0.285, top + 0.025, Math.sin(a + 0.39) * 0.285, 0.024, i % 2 == 0 ? 0x30D0FF : 0xFF3355);
                }
            }
            case 3 -> {
                band(top, 0, top, 0.4, 0x15151A, 0x25252C, 1);
                band(top, 0.24, top + 0.36, 0.25, 0x15151A, 0x303038, 1);
                band(top + 0.36, 0.25, top + 0.36, 0, 0x303038, 0x25252C, 1);
                band(top + 0.04, 0.252, top + 0.11, 0.253, c, c, 1);
                band(top - 0.012, 0.4, top + 0.012, 0.41, 0x08080A, 0x3A3A44, 1);
                box(-0.045, top + 0.045, 0.245, 0.045, top + 0.105, 0.265, 0xE8B830);
            }
            case 4 -> {
                band(top, 0, top, 0.46, c, ClientEvents.mix(c, 0, 0.3f), 1);
                // колпак с загнутым кончиком
                curve(16, t -> at(t * t * t * 0.18, top + t * 0.62 - t * t * t * 0.1, -t * t * 0.14),
                        t -> 0.26 * (1 - t) + 0.008, ClientEvents.mix(c, 0, 0.15f), c);
                band(top + 0.01, 0.275, top + 0.08, 0.248, 0xFFD840, 0xFFD840, 1);
                for (int i = 0; i < 7; i++) {
                    double a = i * 2.4, y = top + 0.12 + i * 0.05, r = 0.27 * (1 - i * 0.075);
                    gem(Math.cos(a) * r, y, Math.sin(a) * r, 0.02, 0xFFE060);
                }
                gem(0.19, top + 0.5, -0.15, 0.04, 0xFFE060);
            }
            case 5 -> {
                for (int s = -1; s <= 1; s += 2) {
                    int side = s;
                    curve(24, t -> at(side * (0.15 + Math.sin(t * 1.9) * 0.2), 0.42 + t * 0.4, 0.1 - Math.sin(t * Math.PI) * 0.12 + t * t * 0.16),
                            t -> (0.085 * (1 - t) + 0.004) * (1 + 0.11 * Math.sin(t * 52) * (1 - t)), 0x1C0A0C, 0xE0303C);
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
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12, x = Math.cos(a), z = Math.sin(a);
                    quad(at(x * 0.545, top - 0.045, z * 0.545), at(x * 0.55 - z * 0.006, top - 0.047, z * 0.55 + x * 0.006),
                            at(-z * 0.003, top + 0.253, x * 0.003), at(0, top + 0.253, 0), 0x604018, 0x604018, 0.7f);
                }
                gem(0, top + 0.28, 0, 0.03, 0xFFD840);
            }
            case 9 -> {
                // бараньи: закручиваются спиралью назад и вниз
                for (int s = -1; s <= 1; s += 2) {
                    int side = s;
                    curve(40, t -> {
                        double a = t * 4.6, r = 0.21 * (1 - t * 0.5);
                        return at(side * (0.2 + t * 0.2), 0.27 + Math.cos(a) * r, -Math.sin(a) * r);
                    }, t -> (0.09 * (1 - t) + 0.012) * (1 + 0.13 * Math.sin(t * 75)), 0x6A5440, 0xE8D4A8);
                }
            }
            case 10 -> {
                // оленьи: ствол и отростки
                for (int s = -1; s <= 1; s += 2) {
                    int side = s;
                    curve(16, t -> at(side * (0.13 + t * 0.38), top - 0.05 + Math.sin(t * 1.8) * 0.45, -t * 0.12),
                            t -> 0.045 * (1 - t) + 0.01, 0x5A3418, 0xD8B078);
                    for (int i = 1; i <= 3; i++) {
                        double base = i * 0.24;
                        double x = 0.13 + base * 0.38, y = top - 0.05 + Math.sin(base * 1.8) * 0.45, z = -base * 0.12;
                        curve(8, t -> at(side * (x + t * 0.05), y + t * (0.24 - base * 0.1), z + t * 0.15 - t * t * 0.05),
                                t -> 0.027 * (1 - t) + 0.006, 0x7A4C28, 0xF0D0A0);
                    }
                }
            }
            case 11 -> {
                // ледяные: гранёные кристаллы
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = 0; i < 4; i++) {
                        double x = s * (0.1 + i * 0.065), len = 0.4 - i * 0.075;
                        tube(new double[][]{at(x, top - 0.08, 0.1 - i * 0.07), at(x + s * len * 0.2, top - 0.08 + len * 0.45, 0.1 - i * 0.08),
                                        at(x + s * len * 0.45, top - 0.08 + len, 0.1 - i * 0.1)},
                                new double[]{0.04, 0.055 - i * 0.008, 0.002}, 0x3070E0, 0xE8FCFF, 5);
                    }
                }
            }
            case 12 -> {
                curve(48, t -> at(Math.cos(t * Math.PI * 2) * 0.275, top - 0.01 + Math.sin(t * 37) * 0.012, Math.sin(t * Math.PI * 2) * 0.275),
                        t -> 0.022, 0x2E7A30, 0x2E7A30);
                int[] flowers = {0xFF5C98, 0xFFFFFF, 0xFFD030, 0xB070FF};
                for (int i = 0; i < 10; i++) {
                    double a = i * Math.PI / 5, x = Math.cos(a) * 0.285, z = Math.sin(a) * 0.285;
                    for (int j = 0; j < 5; j++) {
                        double q = j * Math.PI * 2 / 5;
                        gem(x - Math.sin(a) * Math.cos(q) * 0.04, top + 0.015 + Math.sin(q) * 0.04, z + Math.cos(a) * Math.cos(q) * 0.04,
                                0.028, flowers[i % 4]);
                    }
                    gem(x * 1.08, top + 0.015, z * 1.08, 0.022, 0xFFE040);
                }
            }
            case 8 -> {
                band(top - 0.05, 0.28, top + 0.05, 0.28, 0xFFFFFF, 0xDDDDEE, 1);
                band(top + 0.05, 0.26, top + 0.28, 0.12, 0xD01828, 0xE83040, 1);
                band(top + 0.28, 0.12, top + 0.38, 0.03, 0xE83040, 0xD01828, 1);
                for (int i = 0; i < 40; i++) {
                    double a = i * 2.4, h = 1 - 2 * (i + 0.5) / 40, r = Math.sqrt(1 - h * h) * 0.065;
                    gem(Math.cos(a) * r, top + 0.39 + h * 0.065, Math.sin(a) * r, 0.022, 0xF8F8FF);
                    gem(Math.cos(i * Math.PI / 20) * 0.285, top + (i % 2) * 0.03 - 0.015, Math.sin(i * Math.PI / 20) * 0.285, 0.028, 0xF4F4FC);
                }
            }
            default -> {
            }
        }
    }
}
