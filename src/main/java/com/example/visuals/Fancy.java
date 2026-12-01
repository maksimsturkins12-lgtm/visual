package com.example.visuals;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Random;

// новые следы (с 9-го) и удары (с 9-го)
public class Fancy {
    private static Vec3 off(Random r, double scale) {
        return ClientEvents.randomDir(r).scale(scale * (0.3 + r.nextDouble() * 0.7));
    }

    private static void glow(Vec3 p, double size, int rgb, float a) {
        Tex.add(Tex.GLOW, p, size, 0, rgb, a, false);
    }

    private static void spark(Vec3 p, double size, int rgb, float a) {
        Tex.add(Tex.SPARK, p, size, 0, rgb, a, false);
    }

    static void trail(int type, ClientEvents.Point pt, float fade, float now, int base) {
        float age = Math.max(0, now - pt.born);
        Random r = new Random(pt.born * 6151L + (long) (pt.pos.x * 13));
        if (type == 9) { // сакура: лепестки кружатся и падают
            for (int i = 0; i < 4; i++) {
                Vec3 p = pt.pos.add(off(r, 0.55)).add(Math.sin(age * 0.2 + i) * 0.15, -age * 0.012 * (1 + i * 0.3), 0);
                Tex.add(Tex.PETAL, p, 0.11, age * 0.15 + i * 2, i % 2 == 0 ? 0xFF9CC8 : 0xFFD4E8, Math.min(1, fade * 2), false);
            }
            glow(pt.pos, 0.35 * fade, 0xFF70B0, fade * 0.35f);
        } else if (type == 10) { // галактика: туманность и звёзды
            int[] colors = {0x6A30FF, 0x2060FF, 0xD030B0};
            Tex.add(Tex.SMOKE, pt.pos.add(off(r, 0.2)), 0.45 + age * 0.008, pt.born + now * 0.02,
                    colors[Math.floorMod(pt.born / 3, 3)], fade, false);
            glow(pt.pos, 0.4 * fade, 0x5030C0, fade * 0.6f);
            for (int i = 0; i < 7; i++) {
                float twinkle = 0.5f + 0.5f * Mth.sin(now * 0.7f + i * 2 + pt.born);
                spark(pt.pos.add(off(r, 0.6)), 0.05 + r.nextDouble() * 0.12, i % 3 == 0 ? 0xAACCFF : 0xFFFFFF, fade * twinkle);
            }
        } else if (type == 11) { // сердечки всплывают
            for (int i = 0; i < 2; i++) {
                Vec3 p = pt.pos.add(off(r, 0.4)).add(Math.sin(age * 0.25 + i * 3) * 0.1, age * 0.022, 0);
                Tex.add(Tex.HEART, p, 0.12 * (0.6 + fade * 0.5), Math.sin(age * 0.2 + i) * 0.35,
                        i == 0 ? 0xFF3868 : 0xFF8AB4, Math.min(1, fade * 1.8f), false);
                glow(p, 0.22 * fade, 0xFF2060, fade * 0.4f);
            }
        } else if (type == 12) { // снежинки
            for (int i = 0; i < 3; i++) {
                Vec3 p = pt.pos.add(off(r, 0.55)).add(0, -age * 0.01, 0);
                Tex.add(Tex.SNOW, p, 0.07 + r.nextDouble() * 0.07, age * 0.08 + i, 0xDDF4FF, fade, false);
            }
            Tex.add(Tex.SMOKE, pt.pos, 0.3 + age * 0.01, pt.born, 0x70C0FF, fade * 0.45f, false);
        } else if (type == 13) { // перья цвета меню
            for (int i = 0; i < 2; i++) {
                Vec3 p = pt.pos.add(off(r, 0.45)).add(Math.sin(age * 0.18 + i * 2) * 0.22, -age * 0.014, 0);
                Tex.add(Tex.FEATHER, p, 0.17, Math.sin(age * 0.15 + i) * 0.9 + i * 2,
                        ClientEvents.mix(base, 0xFFFFFF, i == 0 ? 0.75f : 0.2f), Math.min(1, fade * 1.7f), false);
            }
            glow(pt.pos, 0.3 * fade, base, fade * 0.4f);
        } else { // кометы: яркое ядро и разноцветная пыль
            glow(pt.pos, 0.5 * fade, ClientEvents.mix(base, 0xFFFFFF, fade * 0.5f), fade * 0.8f);
            for (int i = 0; i < 6; i++) {
                int rgb = Mth.hsvToRgb(r.nextFloat(), 0.55f, 1);
                Vec3 p = pt.pos.add(off(r, 0.3 + (1 - fade) * 0.7)).add(0, -(1 - fade) * 0.4, 0);
                spark(p, 0.14 * fade, rgb, fade);
            }
        }
    }

    // разлёт частиц с гравитацией
    private static Vec3 fly(Vec3 from, Vec3 speed, float t, double gravity) {
        double slow = 1 - (1 - t) * (1 - t);
        return from.add(speed.x * slow, speed.y * slow - gravity * t * t, speed.z * slow);
    }

    static void hit(ClientEvents.Hit h, float t, float fade, float detail, int base,
                    BufferBuilder b, Matrix4f m, Vec3 cam) {
        Random r = new Random(h.seed);
        float grow = 1 - fade * fade * fade;
        int n = (int) (26 * detail);
        if (h.type == 9 || h.type == 10) { // сакура и сердца
            boolean hearts = h.type == 10;
            int main = hearts ? 0xFF3060 : 0xFF8CC0;
            glow(h.pos, 1.4 * fade, main, fade);
            Tex.add(Tex.RING, h.pos, 0.3 + grow * 1.5, 0, main, fade * fade, false);
            Tex.add(hearts ? Tex.HEART : Tex.PETAL, h.pos, 0.3 + grow * 0.6, 0, main, fade * fade, false);
            for (int i = 0; i < n; i++) {
                Vec3 p = fly(h.pos, off(r, 1.7), t, 0.7);
                Tex.add(hearts ? Tex.HEART : Tex.PETAL, p, 0.07 + r.nextDouble() * 0.09,
                        hearts ? Math.sin(t * 5 + i) * 0.4 : t * 7 + i,
                        r.nextBoolean() ? main : 0xFFE0EE, Math.min(1, fade * 2), false);
                if (i % 3 == 0) spark(p, 0.14 * fade, 0xFFFFFF, fade);
            }
        } else if (h.type == 11) { // ледяной взрыв: шипы и снежинки
            glow(h.pos, 1.6 * fade, 0x60C0FF, fade);
            Tex.add(Tex.SNOW, h.pos, 0.3 + grow * 1.1, t * 1.5, 0xE8FAFF, fade, false);
            Tex.add(Tex.RING, h.pos.add(0, -0.7, 0), 0.3 + grow * 2, 0, 0x90E0FF, fade, true);
            for (int i = 0; i < (int) (14 * detail); i++) {
                Vec3 d = ClientEvents.randomDir(r);
                double len = Math.min(1, t * 5) * (0.6 + r.nextDouble() * 0.9);
                for (int part = 0; part < 4; part++) {
                    ClientEvents.glowBeam(b, m, cam, h.pos.add(d.scale(len * part / 4)), h.pos.add(d.scale(len * (part + 1) / 4)),
                            0.09 * (1 - part / 4.5) * fade, 0x80D8FF, fade);
                }
            }
            for (int i = 0; i < n; i++) {
                Tex.add(Tex.SNOW, fly(h.pos, off(r, 1.8), t, 0.5), 0.05 + r.nextDouble() * 0.07, t * 4 + i, 0xFFFFFF, fade, false);
            }
        } else if (h.type == 12) { // чёрная дыра: всё затягивает, потом вспышка
            float pull = Math.min(1, t / 0.65f), boom = Math.max(0, (t - 0.65f) / 0.35f);
            Tex.add(Tex.RING, h.pos, (1 - pull) * 1.8 + 0.15 + boom * 2.2, t * 6, 0xB050FF, fade + 0.3f, false);
            for (int arm = 0; arm < 3; arm++) {
                for (int i = 0; i < (int) (14 * detail); i++) {
                    double k = i / (14.0 * detail);
                    double a = arm * Math.PI * 2 / 3 + k * 4 + t * 12;
                    double radius = (0.2 + k * 1.5) * (1 - pull * 0.85) + boom * 2 * k;
                    Vec3 p = h.pos.add(Math.cos(a) * radius, Math.sin(a * 0.7) * radius * 0.3, Math.sin(a) * radius);
                    glow(p, 0.16 * (1 - (float) k * 0.5f), ClientEvents.mix(0xFFFFFF, 0x7020FF, (float) k), fade + 0.2f);
                }
            }
            Tex.add(Tex.SMOKE, h.pos, 0.5 + boom, t * 8, 0x5010A0, 1 - boom, false);
            if (boom > 0) {
                glow(h.pos, boom * 2.2, 0xC890FF, 1 - boom);
                spark(h.pos, boom * 2.6, 0xFFFFFF, 1 - boom);
            }
        } else if (h.type == 13) { // огненный взрыв: огненный шар, дым, угли
            glow(h.pos, 2 * fade, 0xFF7010, fade);
            glow(h.pos, 0.9 * fade, 0xFFF0B0, fade);
            for (int i = 0; i < 22; i++) {
                Vec3 p = fly(h.pos, off(r, 1.1), t, -0.5);
                int color = t < 0.3f ? ClientEvents.mix(0xFFE860, 0xFF6010, t * 3.3f)
                        : ClientEvents.mix(0xFF6010, 0x601008, (t - 0.3f) * 1.4f);
                Tex.add(Tex.SMOKE, p, 0.25 + t * 0.6, i + t * 3, color, fade, false);
            }
            for (int i = 0; i < n * 2; i++) {
                Vec3 p = fly(h.pos, off(r, 2.4), t, 1.8);
                glow(p, 0.07 * fade + 0.02, i % 3 == 0 ? 0xFFF080 : 0xFF8020, fade);
            }
            Tex.add(Tex.RING, h.pos.add(0, -0.7, 0), 0.3 + grow * 2.4, 0, 0xFF9030, fade, true);
        } else { // фейерверк: три разноцветных залпа
            for (int burst = 0; burst < 3; burst++) {
                float local = (t - burst * 0.18f) / 0.64f;
                if (local < 0 || local > 1) continue;
                float left = 1 - local;
                int color = Mth.hsvToRgb(r.nextFloat(), 0.8f, 1);
                Vec3 centre = h.pos.add(off(r, 0.9)).add(0, 0.4, 0);
                glow(centre, 1.2 * left * left, color, left);
                Random shot = new Random(h.seed + burst);
                for (int i = 0; i < n * 2; i++) {
                    Vec3 speed = ClientEvents.randomDir(shot).scale(1.4);
                    for (int tail = 0; tail < 4; tail++) {
                        Vec3 p = fly(centre, speed, Math.max(0, local - tail * 0.05f), 0.7);
                        glow(p, 0.09 * (1 - tail / 5f), tail == 0 ? 0xFFFFFF : color, left * (1 - tail / 4f));
                    }
                }
            }
        }
    }
}
