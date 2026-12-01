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
            "Выкл", "Нимб", "Корона", "Цилиндр", "Волшебник", "Рога", "Ушки", "Китайская", "Санта");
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
        int rows = 8;
        for (int j = 0; j < rows; j++) {
            double t1 = j / (double) rows, t2 = (j + 1) / (double) rows;
            for (int i = 0; i < 64; i++) {
                double p = i * Math.PI / 32, q = (i + 1) * Math.PI / 32;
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

    private static final String[] WING_FILES = {"", "angel", "demon", "butterfly", "neon", "fire", "ice", "rainbow"};

    // крылья: нарисованная текстура на гибкой сетке, поэтому они сгибаются при взмахе
    private static void wings(float time, double sneak) {
        int type = WINGS.v;
        double k = new double[]{0.7, 1, 1.35, 1.8}[SIZE.v];
        float speed = new float[]{0.06f, 0.12f, 0.25f}[SPEED.v];
        double flap = 0.38 + Math.sin(time * speed) * 0.32;
        double root = 1.25 + sneak;
        boolean tinted = type == 3 || type == 4;
        int color = tinted ? tint() : 0xFFFFFF;
        float light = type == 4 || type == 5 || type == 7 ? 1 : ambient;

        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, Tex.of("wing/" + WING_FILES[type]));
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buffer = tess.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        int n = 14;
        for (int side = -1; side <= 1; side += 2) {
            // два слоя дают толщину
            for (int layer = 1; layer >= 0; layer--) {
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                        for (int[] c : corners) {
                            float tu = c[0] / (float) n, tv = c[1] / (float) n;
                            double u = tu * 1.6 * k, h = root + (0.9 - tv * 1.8) * k;
                            double[] p = wp(side, flap, u, h, layer * 0.02);
                            float shadeBy = light * (layer == 1 ? 0.6f : 1f) * (0.82f + 0.18f * (1 - tv));
                            Tex.vertex(buffer, m, p[0], p[1], p[2], ClientEvents.mix(0, color, shadeBy), 1, tu, tv);
                        }
                    }
                }
            }
        }
        tess.end();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    // плащ из сетки: складки, волны на ветру и рисунок
    private static void cape(Player p, float time, double sneak) {
        double move = Math.min(1, Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 4);
        int cols = 28, rows = 44;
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
                double y = top + 0.15 + Math.sin(time * 0.1) * 0.02;
                band(y, 0.2, y, 0.3, 0xFFEE88, 0xFFCC22, 1);
                band(y, 0.3, y, 0.36, 0xFFCC22, 0xFFCC22, 0.3f);
            }
            case 2 -> {
                band(top - 0.03, 0.27, top + 0.08, 0.27, 0xC89018, 0xFFD840, 1);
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
                band(top, 0.26, top + 0.3, 0.14, c, ClientEvents.mix(c, 0, 0.2f), 1);
                band(top + 0.3, 0.14, top + 0.58, 0, ClientEvents.mix(c, 0, 0.2f), c, 1);
                band(top + 0.02, 0.27, top + 0.08, 0.246, 0xFFD840, 0xFFD840, 1);
                for (int i = 0; i < 9; i++) {
                    double a = i * 2.4, y = top + 0.12 + i * 0.045, r = 0.265 - i * 0.027;
                    gem(Math.cos(a) * r, y, Math.sin(a) * r, 0.018, 0xFFE060);
                }
                gem(0, top + 0.62, 0, 0.035, 0xFFE060);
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
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12, x = Math.cos(a), z = Math.sin(a);
                    quad(at(x * 0.545, top - 0.045, z * 0.545), at(x * 0.55 - z * 0.006, top - 0.047, z * 0.55 + x * 0.006),
                            at(-z * 0.003, top + 0.253, x * 0.003), at(0, top + 0.253, 0), 0x604018, 0x604018, 0.7f);
                }
                gem(0, top + 0.28, 0, 0.03, 0xFFD840);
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
