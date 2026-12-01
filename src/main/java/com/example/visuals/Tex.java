package com.example.visuals;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

// рисование текстур мода
public class Tex {
    static ResourceLocation of(String path) {
        return new ResourceLocation(Visuals.ID, "textures/" + path + ".png");
    }

    static final ResourceLocation GLOW = of("fx/glow"), SPARK = of("fx/spark"), SMOKE = of("fx/smoke"),
            RING = of("fx/ring"), SLASH = of("fx/slash"), CIRCLE = of("fx/circle"), PETAL = of("fx/petal"),
            HEART = of("fx/heart"), SNOW = of("fx/snow"), FEATHER = of("wing/feather");
    private static final ResourceLocation[] ALL = {PETAL, HEART, FEATHER, SMOKE, GLOW, RING, SLASH, SPARK, CIRCLE, SNOW};

    static class Sprite {
        ResourceLocation texture;
        Vec3 pos;
        double size, angle;
        int rgb;
        float alpha;
        boolean flat; // лежит горизонтально
    }

    static final List<Sprite> QUEUE = new ArrayList<>();

    static void add(ResourceLocation texture, Vec3 pos, double size, double angle, int rgb, float alpha, boolean flat) {
        Sprite s = new Sprite();
        s.texture = texture;
        s.pos = pos;
        s.size = size;
        s.angle = angle;
        s.rgb = rgb;
        s.alpha = Mth.clamp(alpha, 0, 1);
        s.flat = flat;
        QUEUE.add(s);
    }

    static void vertex(BufferBuilder b, Matrix4f m, double x, double y, double z, int rgb, float alpha, float u, float v) {
        b.vertex(m, (float) x, (float) y, (float) z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Mth.clamp(alpha, 0, 1) * 255))
                .uv(u, v)
                .endVertex();
    }

    // квадрат по центру и двум полуосям
    static void quad(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up, int rgb, float alpha) {
        Vec3 p = c.subtract(right).add(up), q = c.add(right).add(up);
        Vec3 r = c.add(right).subtract(up), s = c.subtract(right).subtract(up);
        vertex(b, m, p.x, p.y, p.z, rgb, alpha, 0, 0);
        vertex(b, m, q.x, q.y, q.z, rgb, alpha, 1, 0);
        vertex(b, m, r.x, r.y, r.z, rgb, alpha, 1, 1);
        vertex(b, m, s.x, s.y, s.z, rgb, alpha, 0, 1);
    }

    // рисуем всё накопленное: по одной пачке на текстуру
    static void flush(Matrix4f m, Vec3 cam) {
        if (QUEUE.isEmpty()) return;
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        for (ResourceLocation texture : ALL) {
            RenderSystem.setShaderTexture(0, texture);
            // лепестки, сердца и перья непрозрачные, остальное светится
            if (texture == PETAL || texture == HEART || texture == FEATHER) RenderSystem.defaultBlendFunc();
            else RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            for (Sprite s : QUEUE) {
                if (!s.texture.equals(texture)) continue;
                Vec3 c = s.pos.subtract(cam);
                Vec3 right, up;
                if (s.flat) {
                    right = new Vec3(1, 0, 0);
                    up = new Vec3(0, 0, 1);
                } else {
                    right = c.cross(new Vec3(0, 1, 0.001)).normalize();
                    up = right.cross(c).normalize();
                }
                double cos = Math.cos(s.angle), sin = Math.sin(s.angle);
                Vec3 x = right.scale(cos).add(up.scale(sin)).scale(s.size);
                Vec3 y = up.scale(cos).subtract(right.scale(sin)).scale(s.size);
                quad(b, m, c, x, y, s.rgb, s.alpha);
            }
            tess.end();
        }
        QUEUE.clear();
    }
}
