package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class Maps {
    static final Extra.Opt MINI = new Extra.Opt("minimap", "Миникарта", 1, "Выкл", "Вкл");
    static final Extra.Opt SIZE = new Extra.Opt("mapSize", "Размер", 1, "Маленькая", "Средняя", "Большая");
    static final Extra.Opt ZOOM = new Extra.Opt("mapZoom", "Приближение", 1, "x2", "x1", "x0.5");
    static final Extra.Opt MOBS = new Extra.Opt("mapMobs", "Точки мобов", 1, "Выкл", "Вкл");
    static final Extra.Opt SHAPE = new Extra.Opt("mapShape", "Форма", 0, "Круглая", "Квадратная");

    static final KeyMapping OPEN = new KeyMapping("CrazyVisuals map",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "CrazyVisuals");

    @Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN);
        }
    }

    // изученные чанки: ключ -> 256 цветов
    private static final Map<Long, int[]> CHUNKS = new HashMap<>();
    private static final Map<Long, int[]> HEIGHTS = new HashMap<>();
    private static final Map<BlockState, Integer> COLORS = new HashMap<>();
    private static final Map<Long, BlockState[]> STATES = new HashMap<>();
    private static final Map<BlockState, float[]> DETAIL = new HashMap<>();
    private static Level world;
    private static final ResourceLocation FRAME_ROUND = Tex.of("gui/frame_round");
    private static final ResourceLocation FRAME_SQUARE = Tex.of("gui/frame_square");
    private static int ticks, cursor;
    private static Canvas mini;

    private static long key(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }

    static class Canvas {
        final DynamicTexture texture;
        final ResourceLocation id;
        final int size;

        Canvas(String name, int size) {
            this.size = size;
            this.texture = new DynamicTexture(new NativeImage(size, size, false));
            this.id = Minecraft.getInstance().getTextureManager().register(name, texture);
        }

        void paint(double centerX, double centerZ, double blocksPerPixel, boolean round) {
            NativeImage img = texture.getPixels();
            if (img == null) return;
            double half = size / 2.0;
            for (int px = 0; px < size; px++) {
                for (int pz = 0; pz < size; pz++) {
                    if (round && Math.hypot(px + 0.5 - half, pz + 0.5 - half) > half) {
                        img.setPixelRGBA(px, pz, 0);
                        continue;
                    }
                    int x = (int) Math.floor(centerX + (px - half) * blocksPerPixel);
                    int z = (int) Math.floor(centerZ + (pz - half) * blocksPerPixel);
                    int[] data = CHUNKS.get(key(x >> 4, z >> 4));
                    int rgb = 0x101018;
                    if (data != null) {
                        rgb = data[(z & 15) * 16 + (x & 15)];
                        // вблизи видны пиксели настоящих текстур блоков
                        BlockState[] states = STATES.get(key(x >> 4, z >> 4));
                        if (blocksPerPixel < 0.75 && states != null) {
                            float[] detail = DETAIL.get(states[(z & 15) * 16 + (x & 15)]);
                            if (detail != null) {
                                double wx = centerX + (px - half) * blocksPerPixel, wz = centerZ + (pz - half) * blocksPerPixel;
                                float f = detail[(int) ((wz - Math.floor(wz)) * 16) * 16 + (int) ((wx - Math.floor(wx)) * 16)];
                                rgb = f > 1 ? ClientEvents.mix(rgb, 0xFFFFFF, Math.min(0.5f, f - 1))
                                        : ClientEvents.mix(rgb, 0, Math.min(0.6f, 1 - f));
                            }
                        }
                        // свет с северо-запада по перепаду высот
                        int h = height(x, z, 0);
                        int slope = (h - height(x - 1, z, h)) + (h - height(x, z - 1, h));
                        if (slope > 0) rgb = ClientEvents.mix(rgb, 0xFFFFE0, Math.min(0.3f, slope * 0.09f));
                        else if (slope < 0) rgb = ClientEvents.mix(rgb, 0x000018, Math.min(0.45f, -slope * 0.12f));
                    }
                    // NativeImage хранит цвет как ABGR
                    img.setPixelRGBA(px, pz, 0xFF000000 | (rgb & 255) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 255));
                }
            }
            texture.upload();
        }
    }

    private static int height(int x, int z, int fallback) {
        int[] data = HEIGHTS.get(key(x >> 4, z >> 4));
        return data == null ? fallback : data[(z & 15) * 16 + (x & 15)];
    }

    // средний цвет текстуры блока
    private static int textureColor(BlockState state) {
        return COLORS.computeIfAbsent(state, s -> {
            TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(s);
            long r = 0, g = 0, b = 0, n = 0;
            int w = sprite.contents().width(), h = sprite.contents().height();
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) {
                    int abgr = sprite.getPixelRGBA(0, x, y);
                    if ((abgr >>> 24) < 20) continue;
                    r += abgr & 255;
                    g += abgr >> 8 & 255;
                    b += abgr >> 16 & 255;
                    n++;
                }
            }
            if (n > 0) {
                float average = (r + g + b) / (3f * n);
                float[] detail = new float[256];
                for (int i = 0; i < 256; i++) {
                    int abgr = sprite.getPixelRGBA(0, (i % 16) * w / 16, (i / 16) * h / 16);
                    float value = ((abgr & 255) + (abgr >> 8 & 255) + (abgr >> 16 & 255)) / 3f;
                    detail[i] = (abgr >>> 24) < 20 || average < 1 ? 1 : value / average;
                }
                DETAIL.put(s, detail);
            }
            return n == 0 ? 0x808080 : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
        });
    }

    private static int multiply(int a, int t) {
        int r = (a >> 16 & 255) * (t >> 16 & 255) / 255;
        int g = (a >> 8 & 255) * (t >> 8 & 255) / 255;
        int b = (a & 255) * (t & 255) / 255;
        return r << 16 | g << 8 | b;
    }

    private static void scan(Level level, int cx, int cz, int playerY) {
        if (!level.getChunkSource().hasChunk(cx, cz)) return;
        LevelChunk chunk = level.getChunk(cx, cz);
        int[] data = new int[256];
        int[] heights = new int[256];
        BlockState[] states = new BlockState[256];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean roof = level.dimensionType().hasCeiling();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int y = roof ? playerY + 1 : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                pos.set((cx << 4) + x, y, (cz << 4) + z);
                BlockState state = chunk.getBlockState(pos);
                while (state.getMapColor(level, pos).col == 0 && pos.getY() > level.getMinBuildHeight()) {
                    pos.move(0, -1, 0);
                    state = chunk.getBlockState(pos);
                }
                int rgb;
                int top = pos.getY();
                if (state.getFluidState().is(FluidTags.WATER)) {
                    int water = BiomeColors.getAverageWaterColor(Minecraft.getInstance().level, pos);
                    int depth = 0;
                    while (depth < 24 && chunk.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
                        pos.move(0, -1, 0);
                        depth++;
                    }
                    int floor = textureColor(chunk.getBlockState(pos));
                    rgb = ClientEvents.mix(floor, ClientEvents.mix(water, 0x000830, depth / 40f),
                            Math.min(0.9f, 0.55f + depth * 0.05f));
                } else {
                    rgb = textureColor(state);
                    int tint = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, 0);
                    if (tint != -1) rgb = multiply(rgb, tint);
                }
                heights[z * 16 + x] = top;
                states[z * 16 + x] = state;
                data[z * 16 + x] = rgb;
            }
        }
        HEIGHTS.put(key(cx, cz), heights);
        STATES.put(key(cx, cz), states);
        CHUNKS.put(key(cx, cz), data);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            CHUNKS.clear();
            HEIGHTS.clear();
            STATES.clear();
            DETAIL.clear();
            COLORS.clear();
        }
        if (mc.player == null || mc.level == null) return;
        while (OPEN.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new WorldMap());
        }
        // понемногу за тик, чтобы не было лагов
        int radius = 8, side = radius * 2 + 1;
        int px = mc.player.chunkPosition().x, pz = mc.player.chunkPosition().z;
        for (int i = 0; i < 6; i++) {
            cursor = (cursor + 1) % (side * side);
            scan(mc.level, px + cursor % side - radius, pz + cursor / side - radius, mc.player.getBlockY());
        }
        if (MINI.v == 1 && ++ticks % 5 == 0) {
            if (mini == null) mini = new Canvas("crazyvisuals_mini", 192);
            mini.paint(mc.player.getX(), mc.player.getZ(), new double[]{0.25, 0.5, 1}[ZOOM.v], SHAPE.v == 0);
        }
    }

    private static void arrow(GuiGraphics g, int x, int y, float yaw) {
        double a = Math.toRadians(yaw);
        double dx = -Math.sin(a), dz = Math.cos(a);
        for (int i = -3; i <= 5; i++) {
            int w = Math.max(0, (5 - i) / 2);
            for (int s = -w; s <= w; s++) {
                int px = x + (int) Math.round(dx * i - dz * s), py = y + (int) Math.round(dz * i + dx * s);
                g.fill(px, py, px + 1, py + 1, 0xFFFFFFFF);
            }
        }
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientEvents.enabled || MINI.v == 0 || mini == null || mc.player == null
                || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        int size = new int[]{64, 90, 120}[SIZE.v];
        int x = g.guiWidth() - size - 12, y = 12;
        int accent = ClientEvents.accent();
        boolean round = SHAPE.v == 0;
        double cx = x + size / 2.0, cy = y + size / 2.0;
        RenderSystem.enableBlend();
        g.blit(mini.id, x, y, size, size, 0, 0, mini.size, mini.size, mini.size, mini.size);
        // золотая рамка из текстуры
        int frame = Math.round(size / 0.89f), off = (frame - size) / 2;
        RenderSystem.enableBlend();
        g.blit(round ? FRAME_ROUND : FRAME_SQUARE, x - off, y - off, frame, frame, 0, 0, 512, 512, 512, 512);
        double scale = size / (mini.size * new double[]{0.25, 0.5, 1}[ZOOM.v]);
        if (MOBS.v == 1) {
            for (Entity en : mc.level.entitiesForRendering()) {
                if (en == mc.player || !(en instanceof LivingEntity) || en.isInvisible()) continue;
                if (en instanceof Player other && other.isCrouching()) continue;
                int px = x + size / 2 + (int) ((en.getX() - mc.player.getX()) * scale);
                int py = y + size / 2 + (int) ((en.getZ() - mc.player.getZ()) * scale);
                if (px < x || py < y || px > x + size - 2 || py > y + size - 2) continue;
                if (round && Math.hypot(px - cx, py - cy) > size / 2.0 - 3) continue;
                int c = en instanceof Player ? 0xFFFFFFFF : en instanceof Enemy ? 0xFFFF3333 : 0xFF55FF55;
                g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF000000);
                g.fill(px, py, px + 2, py + 2, c);
            }
        }
        arrow(g, x + size / 2, y + size / 2, mc.player.getYRot());
        g.drawCenteredString(mc.font, "N", x + size / 2, y + 2, accent);
        g.drawCenteredString(mc.font, mc.player.blockPosition().toShortString(), x + size / 2, y + size + 5, 0xFFFFFFFF);
    }

    // ---------- большая карта ----------
    static class WorldMap extends Screen {
        private static Canvas canvas;
        private double centerX, centerZ, zoom = 2;
        private boolean dirty = true;
        private double paintedX, paintedZ, paintedZoom;
        private long paintedAt;

        WorldMap() {
            super(Component.literal("Карта"));
            Minecraft mc = Minecraft.getInstance();
            centerX = mc.player.getX();
            centerZ = mc.player.getZ();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            if (canvas == null) canvas = new Canvas("crazyvisuals_world", 768);
            // картинка больше экрана: при перетаскивании она сдвигается, а не перерисовывается
            int size = Math.max(width, height) * 2;
            double screenPerBlock = zoom;
            double margin = size / 5.0;
            long now = System.currentTimeMillis();
            if (dirty || paintedZoom != zoom || now - paintedAt > 2000
                    || Math.abs(centerX - paintedX) * zoom > margin || Math.abs(centerZ - paintedZ) * zoom > margin) {
                double perPixel = size / zoom / canvas.size;
                // центр по сетке пикселей, чтобы картинка не рябила
                paintedX = Math.round(centerX / perPixel) * perPixel;
                paintedZ = Math.round(centerZ / perPixel) * perPixel;
                paintedZoom = zoom;
                paintedAt = now;
                canvas.paint(paintedX, paintedZ, perPixel, false);
                dirty = false;
            }
            g.fill(0, 0, width, height, 0xFF101018);
            g.pose().pushPose();
            g.pose().translate((width - size) / 2.0 + (paintedX - centerX) * zoom,
                    (height - size) / 2.0 + (paintedZ - centerZ) * zoom, 0);
            g.blit(canvas.id, 0, 0, size, size, 0, 0, canvas.size, canvas.size, canvas.size, canvas.size);
            g.pose().popPose();
            Minecraft mc = Minecraft.getInstance();
            int px = width / 2 + (int) ((mc.player.getX() - centerX) * screenPerBlock);
            int py = height / 2 + (int) ((mc.player.getZ() - centerZ) * screenPerBlock);
            arrow(g, px, py, mc.player.getYRot());
            int mx = (int) Math.floor(centerX + (mouseX - width / 2) / screenPerBlock);
            int mz = (int) Math.floor(centerZ + (mouseY - height / 2) / screenPerBlock);
            g.fill(0, 0, width, 26, 0xB0000000);
            g.drawCenteredString(font, "Карта  |  X: " + mx + "  Z: " + mz, width / 2, 4, ClientEvents.accent());
            g.drawCenteredString(font, "Тяни мышкой - двигать, колесо - масштаб, пробел - к себе", width / 2, 15, 0xFFAAAAAA);
        }

        @Override
        public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
            centerX -= dx / zoom;
            centerZ -= dy / zoom;
            return true;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double delta) {
            zoom = Math.max(0.5, Math.min(8, delta > 0 ? zoom * 1.25 : zoom / 1.25));
            dirty = true;
            return true;
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (key == GLFW.GLFW_KEY_SPACE) {
                centerX = Minecraft.getInstance().player.getX();
                centerZ = Minecraft.getInstance().player.getZ();
                dirty = true;
                return true;
            }
            if (OPEN.matches(key, scan)) {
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
