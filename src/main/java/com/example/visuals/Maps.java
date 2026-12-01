package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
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

    static final Extra.Opt RES = new Extra.Opt("mapRes", "Чёткость карты", 1, "Обычная", "Высокая", "Ультра");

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

    private static double resolution() {
        return new double[]{1, 1.5, 2}[RES.v];
    }

    private static int miniCanvas() {
        return (int) (256 * resolution());
    }

    private static int miniView() {
        return (int) (192 * resolution());
    }
    private static double paintedX, paintedZ, paintedPer;

    private static double blocksPerPixel() {
        // чем выше чёткость, тем меньше блоков приходится на один пиксель
        return new double[]{0.25, 0.5, 1}[ZOOM.v] / resolution();
    }

    // круглый или квадратный вырез из картинки, плавно сдвинутый за игроком
    private static void drawMini(GuiGraphics g, int x, int y, int size, double playerX, double playerZ, boolean round) {
        g.flush();
        float u = (float) (0.5 + (playerX - paintedX) / (mini.size * paintedPer));
        float v = (float) (0.5 + (playerZ - paintedZ) / (mini.size * paintedPer));
        float uvHalf = 192 / 2f / 256;
        float half = size / 2f, cx = x + half, cy = y + half;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, mini.id);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f matrix = g.pose().last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        if (round) {
            for (int i = 0; i < 96; i++) {
                double a = i * Math.PI / 48, c = (i + 1) * Math.PI / 48;
                corner(b, matrix, cx, cy, half, u, v, uvHalf, 0, 0);
                corner(b, matrix, cx, cy, half, u, v, uvHalf, (float) Math.cos(c), (float) Math.sin(c));
                corner(b, matrix, cx, cy, half, u, v, uvHalf, (float) Math.cos(a), (float) Math.sin(a));
                corner(b, matrix, cx, cy, half, u, v, uvHalf, 0, 0);
            }
        } else {
            corner(b, matrix, cx, cy, half, u, v, uvHalf, -1, -1);
            corner(b, matrix, cx, cy, half, u, v, uvHalf, -1, 1);
            corner(b, matrix, cx, cy, half, u, v, uvHalf, 1, 1);
            corner(b, matrix, cx, cy, half, u, v, uvHalf, 1, -1);
        }
        tess.end();
    }

    private static void corner(BufferBuilder b, Matrix4f m, float cx, float cy, float half, float u, float v,
                               float uvHalf, float dx, float dy) {
        b.vertex(m, cx + dx * half, cy + dy * half, 0).uv(u + dx * uvHalf, v + dy * uvHalf).endVertex();
    }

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
            cachedHeights = null;
            double half = size / 2.0;
            long last = Long.MIN_VALUE;
            int[] data = null;
            BlockState[] states = null;
            BlockState lastState = null;
            float[] detail = null;
            for (int px = 0; px < size; px++) {
                double wx = centerX + (px - half) * blocksPerPixel;
                int x = (int) Math.floor(wx);
                for (int pz = 0; pz < size; pz++) {
                    double wz = centerZ + (pz - half) * blocksPerPixel;
                    int z = (int) Math.floor(wz);
                    long k = key(x >> 4, z >> 4);
                    if (k != last) {
                        last = k;
                        data = CHUNKS.get(k);
                        states = STATES.get(k);
                    }
                    int rgb;
                    if (data == null) {
                        // неизведанное: тёмная клетка
                        rgb = ((x >> 4) + (z >> 4) & 1) == 0 ? 0x12141C : 0x161822;
                    } else {
                        int index = (z & 15) * 16 + (x & 15);
                        rgb = data[index];
                        // вблизи видны пиксели настоящих текстур блоков
                        if (blocksPerPixel < 0.6 && states != null) {
                            if (states[index] != lastState) {
                                lastState = states[index];
                                detail = DETAIL.get(lastState);
                            }
                            if (detail != null) {
                                float f = detail[(int) ((wz - z) * 16) * 16 + (int) ((wx - x) * 16)];
                                rgb = scale(rgb, 1 + (f - 1) * 0.85f);
                            }
                        }
                        rgb = relief(rgb, x, z);
                    }
                    // NativeImage хранит цвет как ABGR
                    img.setPixelRGBA(px, pz, 0xFF000000 | (rgb & 255) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 255));
                }
            }
            texture.upload();
        }
    }

    private static int scale(int rgb, float f) {
        int r = Mth.clamp((int) ((rgb >> 16 & 255) * f), 0, 255);
        int g = Mth.clamp((int) ((rgb >> 8 & 255) * f), 0, 255);
        int b = Mth.clamp((int) ((rgb & 255) * f), 0, 255);
        return r << 16 | g << 8 | b;
    }

    // объём: свет с северо-запада, длинные тени от гор и высота над морем
    private static int relief(int rgb, int x, int z) {
        int h = height(x, z, 0);
        int slope = (h - height(x - 1, z, h)) + (h - height(x, z - 1, h));
        float light = 1 + Mth.clamp(slope * 0.085f, -0.34f, 0.28f);
        int shadow = height(x - 3, z - 3, h) - h;
        if (shadow > 3) light *= 1 - Math.min(0.22f, shadow * 0.018f);
        light *= 1 + Mth.clamp((h - 70) * 0.0022f, -0.14f, 0.18f);
        return scale(rgb, light);
    }

    // сочнее цвета: чуть больше насыщенности и контраста
    private static int vivid(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        float grey = r * 0.3f + g * 0.59f + b * 0.11f;
        int nr = Mth.clamp((int) ((grey + (r - grey) * 1.22f - 110) * 1.07f + 114), 0, 255);
        int ng = Mth.clamp((int) ((grey + (g - grey) * 1.22f - 110) * 1.07f + 114), 0, 255);
        int nb = Mth.clamp((int) ((grey + (b - grey) * 1.22f - 110) * 1.07f + 114), 0, 255);
        return nr << 16 | ng << 8 | nb;
    }

    private static long cachedKey;
    private static int[] cachedHeights;

    private static int height(int x, int z, int fallback) {
        long k = key(x >> 4, z >> 4);
        if (k != cachedKey || cachedHeights == null) {
            cachedKey = k;
            cachedHeights = HEIGHTS.get(k);
        }
        int[] data = cachedHeights;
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
                data[z * 16 + x] = vivid(rgb);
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
        int missing = Tools.pick(3, 5, 8);
        for (int ring = 0; ring <= radius && missing > 0; ring++) {
            for (int dx = -ring; dx <= ring && missing > 0; dx++) {
                for (int dz = -ring; dz <= ring && missing > 0; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || CHUNKS.containsKey(key(px + dx, pz + dz))
                            || !mc.level.getChunkSource().hasChunk(px + dx, pz + dz)) continue;
                    scan(mc.level, px + dx, pz + dz, mc.player.getBlockY());
                    missing--;
                }
            }
        }
        cursor = (cursor + 1) % (side * side);
        scan(mc.level, px + cursor % side - radius, pz + cursor / side - radius, mc.player.getBlockY());
        if (MINI.v == 1) {
            double per = blocksPerPixel();
            if (mini != null && mini.size != miniCanvas()) {
                mc.getTextureManager().release(mini.id);
                mini = null;
            }
            // перерисовываем, когда ушли далеко от центра картинки, или раз в пару секунд
            boolean moved = mini == null || paintedPer != per
                    || Math.max(Math.abs(mc.player.getX() - paintedX), Math.abs(mc.player.getZ() - paintedZ)) > per * miniCanvas() * 0.07;
            if (++ticks % Tools.pick(40, 30, 20) == 0 || moved) {
                if (mini == null) mini = new Canvas("crazyvisuals_mini", miniCanvas());
                // центр по сетке пикселей; картинка с запасом по краям, сдвигаем её каждый кадр
                paintedX = Math.round(mc.player.getX() / per) * per;
                paintedZ = Math.round(mc.player.getZ() / per) * per;
                paintedPer = per;
                mini.paint(paintedX, paintedZ, per, false);
                mini.texture.setFilter(true, false);
            }
        }
    }

    // стрелка игрока: гладкий треугольник с тёмной обводкой
    private static void arrow(GuiGraphics g, double x, double y, float yaw) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(yaw + 180));
        g.pose().scale(0.5f, 0.5f, 1);
        for (int pass = 0; pass < 2; pass++) {
            int grow = pass == 0 ? 2 : 0;
            int color = pass == 0 ? 0xFF101014 : 0xFFFFFFFF;
            for (int row = -10; row <= 8; row++) {
                int wide = (row + 10) / 2;
                int notch = Math.max(0, row - 3);
                if (notch == 0) {
                    g.fill(-wide - grow, row - grow, wide + 1 + grow, row + 1 + grow, color);
                } else {
                    g.fill(-wide - grow, row - grow, -notch + 1 + grow, row + 1 + grow, color);
                    g.fill(notch - grow, row - grow, wide + 1 + grow, row + 1 + grow, color);
                }
            }
        }
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientEvents.enabled || MINI.v == 0 || mini == null || mc.player == null
                || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        int size = new int[]{72, 104, 140}[SIZE.v];
        int x = g.guiWidth() - size - 12, y = 12;
        int accent = ClientEvents.accent();
        boolean round = SHAPE.v == 0;
        double cx = x + size / 2.0, cy = y + size / 2.0;
        RenderSystem.enableBlend();
        double playerX = Mth.lerp(e.getPartialTick(), mc.player.xo, mc.player.getX());
        double playerZ = Mth.lerp(e.getPartialTick(), mc.player.zo, mc.player.getZ());
        drawMini(g, x, y, size, playerX, playerZ, round);
        // золотая рамка из текстуры
        int frame = Math.round(size / 0.89f), off = (frame - size) / 2;
        RenderSystem.enableBlend();
        g.blit(round ? FRAME_ROUND : FRAME_SQUARE, x - off, y - off, frame, frame, 0, 0, 512, 512, 512, 512);
        double scale = size / (mini.size * 0.75 * paintedPer);
        if (MOBS.v == 1) {
            for (Entity en : mc.level.entitiesForRendering()) {
                if (en == mc.player || !(en instanceof LivingEntity) || en.isInvisible()) continue;
                if (en instanceof Player other && other.isCrouching()) continue;
                int px = x + size / 2 + (int) Math.round((Mth.lerp(e.getPartialTick(), en.xo, en.getX()) - playerX) * scale);
                int py = y + size / 2 + (int) Math.round((Mth.lerp(e.getPartialTick(), en.zo, en.getZ()) - playerZ) * scale);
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
        private double centerX, centerZ, zoom = 3;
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
            int wanted = new int[]{512, 768, 1024}[RES.v];
            if (canvas == null || canvas.size != wanted) {
                if (canvas != null) Minecraft.getInstance().getTextureManager().release(canvas.id);
                canvas = new Canvas("crazyvisuals_world", wanted);
                dirty = true;
            }
            // картинка больше экрана: при перетаскивании она сдвигается, а не перерисовывается
            int size = Math.max(width, height) * 3 / 2;
            double screenPerBlock = zoom;
            double margin = size / 8.0;
            long now = System.currentTimeMillis();
            if (dirty || paintedZoom != zoom || now - paintedAt > 6000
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
            if (MOBS.v == 1) {
                for (Entity en : mc.level.entitiesForRendering()) {
                    if (en == mc.player || !(en instanceof LivingEntity) || en.isInvisible()) continue;
                    if (en instanceof Player other && other.isCrouching()) continue;
                    int ex = width / 2 + (int) ((en.getX() - centerX) * screenPerBlock);
                    int ey = height / 2 + (int) ((en.getZ() - centerZ) * screenPerBlock);
                    int c = en instanceof Player ? 0xFFFFFFFF : en instanceof Enemy ? 0xFFFF3333 : 0xFF55FF55;
                    g.fill(ex - 2, ey - 2, ex + 3, ey + 3, 0xFF101014);
                    g.fill(ex - 1, ey - 1, ex + 2, ey + 2, c);
                }
            }
            arrow(g, width / 2.0 + (mc.player.getX() - centerX) * screenPerBlock,
                    height / 2.0 + (mc.player.getZ() - centerZ) * screenPerBlock, mc.player.getYRot());

            int accent = ClientEvents.accent();
            int mx = (int) Math.floor(centerX + (mouseX - width / 2) / screenPerBlock);
            int mz = (int) Math.floor(centerZ + (mouseY - height / 2) / screenPerBlock);
            g.fill(0, 0, width, 26, 0xD00C0E18);
            g.fill(0, 26, width, 27, accent);
            g.drawCenteredString(font, "Карта  |  X: " + mx + "  Z: " + mz, width / 2, 4, accent);
            g.drawCenteredString(font, "Тяни мышкой - двигать, колесо - масштаб, пробел - к себе", width / 2, 15, 0xFFAAAAAA);
            g.renderOutline(1, 28, width - 2, height - 29, 0xFFC8A858);
            // линейка масштаба
            int blocks = zoom >= 8 ? 8 : zoom >= 3 ? 16 : zoom >= 1.2 ? 32 : 128;
            int bar = (int) (blocks * zoom);
            g.fill(8, height - 24, 16 + bar, height - 6, 0xC00C0E18);
            g.fill(12, height - 11, 12 + bar, height - 9, 0xFFFFFFFF);
            g.fill(12, height - 14, 13, height - 9, 0xFFFFFFFF);
            g.fill(11 + bar, height - 14, 12 + bar, height - 9, 0xFFFFFFFF);
            g.drawString(font, blocks + " блоков", 12, height - 22, 0xFFFFFFFF);
            // компас
            g.fill(width - 40, 32, width - 8, 64, 0xC00C0E18);
            g.drawCenteredString(font, "С", width - 24, 35, 0xFFFF5555);
            g.drawCenteredString(font, "Ю", width - 24, 54, 0xFFFFFFFF);
            g.drawCenteredString(font, "З", width - 34, 45, 0xFFFFFFFF);
            g.drawCenteredString(font, "В", width - 14, 45, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
            centerX -= dx / zoom;
            centerZ -= dy / zoom;
            return true;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double delta) {
            zoom = Math.max(0.5, Math.min(16, delta > 0 ? zoom * 1.25 : zoom / 1.25));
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
