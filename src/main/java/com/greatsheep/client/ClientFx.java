package com.greatsheep.client;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.net.FxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client side of the cinematic effects: screen shake, flashes, letterbox bars and big captions. */
@Mod.EventBusSubscriber(modid = GreatSheepMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientFx {
    private ClientFx() {}

    private static int shakeTicks, shakeMax;
    private static float shakeInt;
    private static int flashTicks, flashMax, flashColor;
    private static boolean cinema;
    private static int cinemaStyle, cinemaT;
    private static Component caption;
    private static int capTicks, capMax, capColor;

    public static void handle(FxPacket p) {
        switch (p.type) {
            case FxPacket.SHAKE -> {
                float cur = shakeMax == 0 ? 0 : shakeInt * (shakeTicks / (float) shakeMax);
                if (p.a >= cur) { shakeInt = p.a; shakeTicks = shakeMax = Math.max(1, p.b); }
            }
            case FxPacket.FLASH -> { flashColor = p.c; flashTicks = flashMax = Math.max(1, p.b); }
            case FxPacket.CINEMA -> { cinema = p.b == 1; cinemaStyle = p.c; if (!cinema) { caption = null; capTicks = 0; } }
            case FxPacket.CAPTION -> { caption = p.text; capTicks = capMax = Math.max(20, p.b); capColor = p.c; }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (shakeTicks > 0) shakeTicks--;
        if (flashTicks > 0) flashTicks--;
        if (capTicks > 0) capTicks--;
        if (cinema) cinemaT++; else cinemaT = Math.max(0, cinemaT - 2);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { cinema = false; cinemaT = 0; shakeTicks = 0; flashTicks = 0; capTicks = 0; }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (shakeTicks <= 0) return;
        float k = shakeInt * (shakeTicks / (float) shakeMax) * 1.6f;
        e.setPitch(e.getPitch() + (float) (Math.random() - 0.5) * k);
        e.setYaw(e.getYaw() + (float) (Math.random() - 0.5) * k);
        e.setRoll(e.getRoll() + (float) (Math.random() - 0.5) * k * 0.8f);
    }

    @SubscribeEvent
    public static void gui(RenderGuiEvent.Post e) {
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        Minecraft mc = Minecraft.getInstance();
        if (cinemaT > 0) {
            float ease = Mth.clamp(cinemaT / 30f, 0f, 1f);
            int bar = (int) (h * 0.13f * ease);
            int tint = cinemaStyle == 1 ? 0x2a1c00 : 0x18002a;
            g.fillGradient(0, 0, w, h, ((int) (ease * 70) << 24) | tint, ((int) (ease * 110) << 24) | tint);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
            int accent = cinemaStyle == 1 ? 0xFFFFD966 : 0xFFB06CFF;
            if (bar > 2) { g.fill(0, bar - 1, w, bar, accent); g.fill(0, h - bar, w, h - bar + 1, accent); }
        }
        if (caption != null && capTicks > 0) {
            float a = Math.min(1f, Math.min((capMax - capTicks) / 12f, capTicks / 18f));
            int ai = (int) (a * 255);
            if (ai > 8) {
                g.pose().pushPose();
                g.pose().translate(w / 2f, h * 0.76f, 0);
                g.pose().scale(2.2f, 2.2f, 1f);
                g.drawCenteredString(mc.font, caption, 0, 0, (ai << 24) | capColor);
                g.pose().popPose();
            }
        }
        if (flashTicks > 0) {
            int ai = (int) (flashTicks / (float) flashMax * 215);
            if (ai > 4) g.fill(0, 0, w, h, (ai << 24) | (flashColor & 0xFFFFFF));
        }
    }
}
