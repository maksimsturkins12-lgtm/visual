package com.example.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT)
public class ClientEvents {
    static boolean enabled = true;
    static final KeyMapping TOGGLE = new KeyMapping("Visuals on/off",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "Visuals");
    static final int COLOR = 0xFF55FFFF;

    @Mod.EventBusSubscriber(modid = Visuals.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(TOGGLE);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        while (TOGGLE.consumeClick()) enabled = !enabled;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!enabled || p == null || mc.level == null || mc.isPaused()) return;

        // След за игроком во время бега
        if (p.isSprinting()) {
            mc.level.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0.01, 0);
        }
    }

    // Эффект при ударе
    @SubscribeEvent
    public static void attack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || !e.getEntity().level().isClientSide || e.getEntity() != mc.player) return;
        Entity t = e.getTarget();
        for (int i = 0; i < 15; i++) {
            mc.level.addParticle(ParticleTypes.ENCHANTED_HIT,
                    t.getRandomX(0.8), t.getRandomY(), t.getRandomZ(0.8), 0, 0.1, 0);
        }
    }

    // Свой прицел вместо обычного
    @SubscribeEvent
    public static void crosshair(RenderGuiOverlayEvent.Pre e) {
        if (!enabled || !e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson()) return;
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        g.fill(x - 6, y, x - 2, y + 1, COLOR);
        g.fill(x + 3, y, x + 7, y + 1, COLOR);
        g.fill(x, y - 6, x + 1, y - 2, COLOR);
        g.fill(x, y + 3, x + 1, y + 7, COLOR);
    }

    // HUD: FPS, координаты, направление
    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        GuiGraphics g = e.getGuiGraphics();
        String[] lines = {
                "FPS: " + mc.getFps(),
                "XYZ: " + mc.player.blockPosition().toShortString(),
                "Facing: " + mc.player.getDirection().getName()
        };
        g.fill(4, 4, 134, 40, 0x90000000);
        g.fill(4, 4, 6, 40, COLOR);
        for (int i = 0; i < lines.length; i++) {
            g.drawString(mc.font, lines[i], 10, 8 + i * 11, 0xFFFFFFFF);
        }
    }

    // Подпись в главном меню
    @SubscribeEvent
    public static void menu(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof TitleScreen s)) return;
        e.getGuiGraphics().drawString(Minecraft.getInstance().font, "Visuals 1.0", 4, 4, COLOR);
    }
}
