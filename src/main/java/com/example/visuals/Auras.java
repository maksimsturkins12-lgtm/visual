package com.example.visuals;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

// многослойные ауры вокруг игрока
public class Auras {
    private static final ResourceLocation FLAME = Tex.of("fx/flame"), BOLT = Tex.of("fx/bolt");

    private static BufferBuilder buffer;
    private static Matrix4f m;
    private static Vec3 right;
    private static boolean open;

    private static void pass(ResourceLocation texture, boolean additive) {
        finish();
        if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, texture);
        buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        open = true;
    }

    private static void finish() {
        if (open) Tesselator.getInstance().end();
        open = false;
    }

    // картинка лицом к камере
    private static void face(double x, double y, double z, double w, double h, int color, float alpha) {
        Tex.quad(buffer, m, new Vec3(x, y, z), right.scale(w), new Vec3(0, h, 0), color, alpha);
    }

    // картинка на земле или горизонтально в воздухе
    private static void flat(double y, double radius, double angle, int color, float alpha) {
        double c = Math.cos(angle) * radius, s = Math.sin(angle) * radius;
        Tex.quad(buffer, m, new Vec3(0, y, 0), new Vec3(c, 0, s), new Vec3(-s, 0, c), color, alpha);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    private static double hash(int i) {
        return frac(Math.sin(i * 127.1 + 311.7) * 43758.5453);
    }

    static void render(Matrix4f matrix, int type, float time, int c, float body) {
        m = matrix;
        double yaw = Math.toRadians(Minecraft.getInstance().gameRenderer.getMainCamera().getYRot() - body);
        right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        int n = Tools.pick(60, 80, 100); // плотность в процентах
        int light = ClientEvents.mix(c, 0xFFFFFF, 0.6f);
        float pulse = 0.8f + 0.2f * Mth.sin(time * 0.12f);

        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.depthMask(false);

        // мягкий свет под ногами у всех аур
        int ground = type == 5 ? 0xFF6A10 : type == 7 ? 0xFFD850 : type == 8 ? 0x5010A0 : type == 9 ? 0xFF80B8
                : type == 10 ? 0x60C8FF : type == 12 ? 0x6030E0 : c;
        pass(Tex.GLOW, true);
        flat(0.02, 1.5 * pulse, 0, ground, 0.75f);

        switch (type) {
            case 1 -> { // кольца
                pass(Tex.RING, true);
                for (int i = 0; i < 5; i++) {
                    double p = frac(time * 0.012 + i / 5.0);
                    float a = (float) Math.sin(p * Math.PI);
                    flat(p * 2.1, 0.75 + 0.25 * Math.sin(p * Math.PI), time * 0.02, c, a);
                    flat(p * 2.1, 0.6, -time * 0.02, light, a * 0.6f);
                }
                pass(Tex.SPARK, true);
                for (int i = 0; i < n * 24 / 100; i++) {
                    double p = frac(time * 0.01 + hash(i)), a = hash(i + 7) * 6.283 + time * 0.02;
                    face(Math.cos(a) * 0.75, p * 2.2, Math.sin(a) * 0.75, 0.08, 0.08, light, (float) Math.sin(p * Math.PI));
                }
            }
            case 2 -> { // орбы с хвостами
                pass(Tex.GLOW, true);
                for (int i = 0; i < 6; i++) {
                    for (int tail = 0; tail < 16; tail++) {
                        double a = (time - tail * 0.8) * 0.08 + i * Math.PI / 3;
                        double y = 1 + Math.sin(a * 2 + i) * 0.55, s = 0.24 * (1 - tail / 18.0);
                        face(Math.cos(a) * 0.9, y, Math.sin(a) * 0.9, s, s, tail == 0 ? light : c, 1 - tail / 16f);
                    }
                }
                pass(Tex.SPARK, true);
                for (int i = 0; i < 6; i++) {
                    double a = time * 0.08 + i * Math.PI / 3;
                    face(Math.cos(a) * 0.9, 1 + Math.sin(a * 2 + i) * 0.55, Math.sin(a) * 0.9, 0.22, 0.22, 0xFFFFFF, pulse);
                }
            }
            case 3 -> { // двойная спираль
                pass(Tex.GLOW, true);
                for (int k = 0; k < 2; k++) {
                    for (int i = 0; i < n; i++) {
                        double t = i / (double) n, a = t * 12 + time * 0.12 + k * Math.PI;
                        double r = 0.72 - t * 0.18;
                        face(Math.cos(a) * r, t * 2.2, Math.sin(a) * r, 0.12, 0.12, k == 0 ? c : light,
                                (float) Math.sin(t * Math.PI));
                    }
                }
                pass(Tex.SPARK, true);
                for (int i = 0; i < n / 4; i++) {
                    double p = frac(time * 0.015 + hash(i)), a = hash(i + 3) * 6.283;
                    face(Math.cos(a) * 0.9, p * 2.3, Math.sin(a) * 0.9, 0.1, 0.1, 0xFFFFFF, (float) Math.sin(p * Math.PI));
                }
            }
            case 4 -> { // магические круги
                pass(Tex.CIRCLE, true);
                flat(0.03, 1.45, time * 0.02, c, 1);
                flat(0.05, 0.85, -time * 0.045, light, 0.85f);
                flat(2.35 + Math.sin(time * 0.08) * 0.05, 0.55, time * 0.06, c, 0.9f);
                pass(Tex.GLOW, true);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + time * 0.02;
                    face(Math.cos(a) * 1.15, 0.5, Math.sin(a) * 1.15, 0.05, 0.5 * pulse, c, 0.55f);
                }
            }
            case 5 -> { // пламя
                pass(FLAME, true);
                for (int i = 0; i < n * 46 / 100; i++) {
                    double p = frac(time * (0.02 + hash(i) * 0.015) + hash(i + 11));
                    double a = hash(i + 5) * 6.283 + time * 0.01, r = 0.55 + hash(i + 9) * 0.2 - p * 0.25;
                    int color = ClientEvents.mix(0xFFE060, 0xD01000, (float) p);
                    face(Math.cos(a) * r, 0.25 + p * 1.7, Math.sin(a) * r, 0.17 * (1 - p * 0.6), 0.42 * (1 - p * 0.4),
                            color, (float) Math.sin(p * Math.PI));
                }
                pass(Tex.GLOW, true);
                for (int i = 0; i < n * 30 / 100; i++) {
                    double p = frac(time * 0.018 + hash(i + 40)), a = hash(i + 41) * 6.283 + p * 3;
                    face(Math.cos(a) * 0.8, p * 2.6, Math.sin(a) * 0.8, 0.04, 0.04, 0xFFB030, 1 - (float) p);
                }
            }
            case 6 -> { // молнии
                pass(BOLT, true);
                int step = (int) (time / 2);
                for (int i = 0; i < 7; i++) {
                    if (hash(step + i * 31) < 0.35) continue;
                    double a = hash(step + i * 17) * 6.283, r = 0.55 + hash(step + i) * 0.3;
                    double h = 0.35 + hash(step + i * 5) * 0.55;
                    face(Math.cos(a) * r, h + hash(step + i * 9) * 0.9, Math.sin(a) * r, h * 0.45, h, i % 3 == 0 ? 0xFFFFFF : c, 1);
                }
                pass(Tex.RING, true);
                double p = frac(time * 0.05);
                flat(0.05, 0.4 + p * 1.2, 0, light, 1 - (float) p);
                pass(Tex.SPARK, true);
                for (int i = 0; i < n * 20 / 100; i++) {
                    double a = hash(step + i * 3) * 6.283;
                    face(Math.cos(a) * 0.8, hash(step + i * 7) * 2.1, Math.sin(a) * 0.8, 0.11, 0.11, light, 0.9f);
                }
            }
            case 7 -> { // святая: столбы света и нимбы
                pass(Tex.GLOW, true);
                for (int i = 0; i < 10; i++) {
                    double a = i * Math.PI / 5 + time * 0.012;
                    float flicker = 0.4f + 0.35f * Mth.sin(time * 0.1f + i * 1.7f);
                    face(Math.cos(a) * 0.85, 1.2, Math.sin(a) * 0.85, 0.13, 1.5, 0xFFE890, flicker);
                }
                pass(Tex.CIRCLE, true);
                flat(0.03, 1.35, time * 0.015, 0xFFD860, 1);
                pass(Tex.RING, true);
                flat(2.4, 0.6 * pulse, 0, 0xFFF0B0, 0.9f);
                pass(Tex.SPARK, true);
                for (int i = 0; i < n * 36 / 100; i++) {
                    double p = frac(time * 0.008 + hash(i)), a = hash(i + 2) * 6.283, r = 0.3 + hash(i + 4) * 0.9;
                    face(Math.cos(a) * r, p * 2.6, Math.sin(a) * r, 0.11, 0.11, 0xFFFFE0, (float) Math.sin(p * Math.PI));
                }
            }
            case 8 -> { // тьма: чёрный дым и фиолетовые огни
                pass(Tex.SMOKE, false);
                for (int i = 0; i < n * 40 / 100; i++) {
                    double p = frac(time * 0.009 + hash(i)), a = hash(i + 1) * 6.283 + time * 0.015;
                    double r = 0.75 - p * 0.35;
                    face(Math.cos(a) * r, p * 2.1, Math.sin(a) * r, 0.32 + p * 0.2, 0.32 + p * 0.2, 0x0A0414,
                            (float) Math.sin(p * Math.PI));
                }
                pass(Tex.GLOW, true);
                for (int i = 0; i < n * 30 / 100; i++) {
                    double p = frac(time * 0.012 + hash(i + 50)), a = hash(i + 51) * 6.283 - time * 0.04;
                    face(Math.cos(a) * 0.85, p * 2.2, Math.sin(a) * 0.85, 0.08, 0.08, 0xB040FF, (float) Math.sin(p * Math.PI));
                }
                pass(Tex.CIRCLE, true);
                flat(0.04, 1.3, -time * 0.03, 0x9030E0, 0.9f);
            }
            case 9 -> { // сакура: вихрь лепестков
                pass(Tex.PETAL, false);
                for (int i = 0; i < n * 55 / 100; i++) {
                    double p = frac(time * 0.007 + hash(i)), a = hash(i + 1) * 6.283 + time * 0.05;
                    double r = 0.6 + hash(i + 2) * 0.55;
                    face(Math.cos(a) * r, 2.3 - p * 2.3, Math.sin(a) * r, 0.085 * Math.abs(Math.cos(time * 0.1 + i)) + 0.02, 0.085,
                            i % 3 == 0 ? 0xFFE0EE : 0xFF8CC0, (float) Math.min(1, Math.sin(p * Math.PI) * 2));
                }
                pass(Tex.GLOW, true);
                for (int i = 0; i < 12; i++) {
                    double a = i * 0.52 - time * 0.03;
                    face(Math.cos(a) * 0.8, 0.8 + Math.sin(a * 3) * 0.5, Math.sin(a) * 0.8, 0.14, 0.14, 0xFF60A8, 0.5f);
                }
            }
            case 10 -> { // ледяная
                pass(Tex.SNOW, true);
                flat(0.04, 1.35, time * 0.01, 0xA0E0FF, 0.8f);
                for (int i = 0; i < n * 40 / 100; i++) {
                    double p = frac(time * 0.006 + hash(i)), a = hash(i + 1) * 6.283 + time * 0.025;
                    double r = 0.5 + hash(i + 2) * 0.7, s = 0.05 + hash(i + 3) * 0.07;
                    face(Math.cos(a) * r, 2.4 - p * 2.4, Math.sin(a) * r, s, s, 0xE8FAFF, (float) Math.sin(p * Math.PI));
                }
                pass(Tex.SMOKE, true);
                for (int i = 0; i < 10; i++) {
                    double a = i * 0.628 + time * 0.012;
                    face(Math.cos(a) * 0.9, 0.2, Math.sin(a) * 0.9, 0.45, 0.28, 0x60B8F0, 0.7f);
                }
                pass(Tex.SPARK, true);
                for (int i = 0; i < 8; i++) {
                    double a = i * 0.785 - time * 0.04;
                    face(Math.cos(a) * 0.7, 1.1 + Math.sin(time * 0.1 + i) * 0.5, Math.sin(a) * 0.7, 0.16, 0.16, 0xFFFFFF, pulse);
                }
            }
            case 11 -> { // торнадо
                pass(Tex.SMOKE, true);
                for (int i = 0; i < n; i++) {
                    double t = i / (double) n, a = i * 0.9 + time * 0.28;
                    double r = 0.45 + t * 0.7;
                    face(Math.cos(a) * r, t * 2.3, Math.sin(a) * r, 0.22 + t * 0.12, 0.15, ClientEvents.mix(c, 0xFFFFFF, (float) t * 0.5f), 0.55f);
                }
                pass(Tex.RING, true);
                for (int i = 0; i < 6; i++) {
                    double t = i / 6.0;
                    flat(0.1 + t * 2.1, 0.55 + t * 0.75, time * 0.3 + i, light, 0.35f);
                }
            }
            default -> { // галактика
                pass(Tex.SMOKE, true);
                int[] colors = {0x6030E0, 0x2060FF, 0xD030B0};
                for (int i = 0; i < 18; i++) {
                    double a = i * 0.35 + time * 0.014;
                    face(Math.cos(a) * 0.9, 1 + Math.sin(a * 2) * 0.6, Math.sin(a) * 0.9, 0.42, 0.42, colors[i % 3], 0.55f);
                }
                pass(Tex.GLOW, true);
                for (int arm = 0; arm < 3; arm++) {
                    for (int i = 0; i < n * 22 / 100; i++) {
                        double t = i / (n * 0.22), a = arm * 2.094 + t * 3.2 + time * 0.045;
                        double r = 0.35 + t;
                        face(Math.cos(a) * r, 1 + Math.sin(a) * r * 0.3, Math.sin(a) * r, 0.09 * (1.2 - t), 0.09 * (1.2 - t),
                                ClientEvents.mix(0xFFFFFF, colors[arm], (float) t), 1);
                    }
                }
                pass(Tex.SPARK, true);
                for (int i = 0; i < n * 40 / 100; i++) {
                    double a = hash(i) * 6.283 + time * 0.006, r = 0.5 + hash(i + 1) * 0.9;
                    float twinkle = 0.5f + 0.5f * Mth.sin(time * 0.25f + i * 2);
                    face(Math.cos(a) * r, hash(i + 2) * 2.3, Math.sin(a) * r, 0.07, 0.07, 0xFFFFFF, twinkle);
                }
            }
        }
        finish();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }
}
