package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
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
    private static Level world;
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

        void paint(double centerX, double centerZ, double blocksPerPixel) {
            NativeImage img = texture.getPixels();
            if (img == null) return;
            long last = Long.MIN_VALUE;
            int[] data = null;
            for (int px = 0; px < size; px++) {
                for (int pz = 0; pz < size; pz++) {
                    int x = (int) Math.floor(centerX + (px - size / 2) * blocksPerPixel);
                    int z = (int) Math.floor(centerZ + (pz - size / 2) * blocksPerPixel);
                    long k = key(x >> 4, z >> 4);
                    if (k != last) {
                        last = k;
                        data = CHUNKS.get(k);
                    }
                    int rgb = data == null ? 0x14141C : data[(z & 15) * 16 + (x & 15)];
                    // NativeImage хранит цвет как ABGR
                    img.setPixelRGBA(px, pz, 0xFF000000 | (rgb & 255) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 255));
                }
            }
            texture.upload();
        }
    }

    private static void scan(Level level, int cx, int cz, int playerY) {
        if (!level.getChunkSource().hasChunk(cx, cz)) return;
        LevelChunk chunk = level.getChunk(cx, cz);
        int[] data = new int[256];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean roof = level.dimensionType().hasCeiling();
        for (int x = 0; x < 16; x++) {
            int previous = Integer.MIN_VALUE;
            for (int z = 0; z < 16; z++) {
                int y = roof ? playerY + 1 : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                pos.set((cx << 4) + x, y, (cz << 4) + z);
                BlockState state = chunk.getBlockState(pos);
                while (state.getMapColor(level, pos).col == 0 && pos.getY() > level.getMinBuildHeight()) {
                    pos.move(0, -1, 0);
                    state = chunk.getBlockState(pos);
                }
                int rgb = state.getMapColor(level, pos).col;
                // тени по высоте дают рельеф
                if (previous != Integer.MIN_VALUE && pos.getY() != previous) {
                    rgb = ClientEvents.mix(rgb, pos.getY() > previous ? 0xFFFFFF : 0, 0.18f);
                }
                previous = pos.getY();
                data[z * 16 + x] = rgb;
            }
        }
        CHUNKS.put(key(cx, cz), data);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            CHUNKS.clear();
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
            if (mini == null) mini = new Canvas("crazyvisuals_mini", 96);
            mini.paint(mc.player.getX(), mc.player.getZ(), new double[]{0.5, 1, 2}[ZOOM.v]);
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
        int x = g.guiWidth() - size - 6, y = 6;
        int accent = ClientEvents.accent();
        g.fill(x - 2, y - 2, x + size + 2, y + size + 2, accent);
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
        g.blit(mini.id, x, y, size, size, 0, 0, mini.size, mini.size, mini.size, mini.size);
        double scale = size / (mini.size * new double[]{0.5, 1, 2}[ZOOM.v]);
        if (MOBS.v == 1) {
            for (Entity en : mc.level.entitiesForRendering()) {
                if (en == mc.player || !(en instanceof LivingEntity) || en.isInvisible()) continue;
                if (en instanceof Player other && other.isCrouching()) continue;
                int px = x + size / 2 + (int) ((en.getX() - mc.player.getX()) * scale);
                int py = y + size / 2 + (int) ((en.getZ() - mc.player.getZ()) * scale);
                if (px < x || py < y || px > x + size - 2 || py > y + size - 2) continue;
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
        private int frames;

        WorldMap() {
            super(Component.literal("Карта"));
            Minecraft mc = Minecraft.getInstance();
            centerX = mc.player.getX();
            centerZ = mc.player.getZ();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            if (canvas == null) canvas = new Canvas("crazyvisuals_world", 384);
            int size = Math.max(width, height);
            double screenPerBlock = zoom;
            if (dirty || ++frames % 30 == 0) {
                canvas.paint(centerX, centerZ, size / screenPerBlock / canvas.size);
                dirty = false;
            }
            g.blit(canvas.id, (width - size) / 2, (height - size) / 2, size, size, 0, 0,
                    canvas.size, canvas.size, canvas.size, canvas.size);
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
            dirty = true;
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
