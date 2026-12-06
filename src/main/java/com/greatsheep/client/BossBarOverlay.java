package com.greatsheep.client;

import com.greatsheep.GreatSheepMod;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Replaces the vanilla boss bar of the Forgotten One with a custom ornate bar. */
@Mod.EventBusSubscriber(modid = GreatSheepMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BossBarOverlay {
    private BossBarOverlay() {}

    private static final int GOLD = 0xFFB8923A, GOLD_L = 0xFFF2D675, GOLD_D = 0xFF6B5218;
    private static final int[] HORN = {0, 0, 5, 3, 4, -3, 4, 3, 7, -6, 3, 4, 8, -10, 3, 4, 7, -13, 3, 3};

    @SubscribeEvent
    public static void onBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent ev = e.getBossEvent();
        Component name = ev.getName();
        if (!(name.getContents() instanceof TranslatableContents tc) || !tc.getKey().startsWith("boss.greatsheep.phase")) return;
        e.setCanceled(true);
        e.setIncrement(44);
        int phase = tc.getKey().charAt(tc.getKey().length() - 1) - '0';
        draw(e.getGuiGraphics(), e.getWindow().getGuiScaledWidth() / 2, e.getY(), ev.getProgress(), phase, name);
    }

    private static int rgb(int r, int g, int b) { return 0xFF000000 | (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255); }

    private static void draw(GuiGraphics g, int cx, int y, float progress, int phase, Component name) {
        Minecraft mc = Minecraft.getInstance();
        long ms = Util.getMillis();
        float pulse = 0.5f + 0.5f * Mth.sin(ms / 400f);
        int barW = 250, barH = 11, x0 = cx - barW / 2, y0 = y + 16;

        // title with glow
        Component title = name.copy().withStyle(ChatFormatting.BOLD);
        int tw = mc.font.width(title);
        g.drawString(mc.font, title, cx - tw / 2 - 1, y + 1, 0xFF2A0A44, false);
        g.drawString(mc.font, title, cx - tw / 2 + 1, y + 1, 0xFF2A0A44, false);
        g.drawString(mc.font, title, cx - tw / 2, y, phase == 3 ? 0xFFFFD966 : phase == 2 ? 0xFFE6A6FF : 0xFFD08CFF, true);

        // aura glow behind the bar
        int ga = (int) (40 + pulse * 40);
        g.fill(x0 - 8, y0 - 5, x0 + barW + 8, y0 + barH + 5, (ga << 24) | 0x6A1FC0);
        g.fill(x0 - 4, y0 - 3, x0 + barW + 4, y0 + barH + 3, ((ga + 30) << 24) | 0x8F45FF);

        // gold frame
        g.fill(x0 - 3, y0 - 3, x0 + barW + 3, y0 + barH + 3, GOLD_D);
        g.fill(x0 - 2, y0 - 2, x0 + barW + 2, y0 + barH + 2, GOLD);
        g.fill(x0 - 2, y0 - 2, x0 + barW + 2, y0 - 1, GOLD_L);
        g.fill(x0 - 1, y0 - 1, x0 + barW + 1, y0 + barH + 1, 0xFF0C0614);

        // fill
        int fw = (int) (barW * Mth.clamp(progress, 0f, 1f));
        float shimmer = (ms / 14f) % (barW + 60) - 30;
        for (int i = 0; i < fw; i += 2) {
            float t = i / (float) barW;
            int r = (int) (70 + 150 * t), gr = (int) (20 + 40 * t), b = (int) (150 + 90 * t);
            float d = Math.abs(i - shimmer);
            if (d < 14) { float k = (14 - d) / 14f * 90; r += k; gr += k * 0.6f; b += k * 0.5f; }
            int w2 = Math.min(2, fw - i);
            g.fill(x0 + i, y0, x0 + i + w2, y0 + barH, rgb(r, gr, b));
            g.fill(x0 + i, y0, x0 + i + w2, y0 + 3, rgb(r + 50, gr + 40, b + 40));
            g.fill(x0 + i, y0 + barH - 2, x0 + i + w2, y0 + barH, rgb(r / 2, gr / 2, b / 2));
        }
        // phase thresholds (66% / 33%)
        for (int k = 1; k <= 2; k++) {
            int px = x0 + (int) (barW * (k == 1 ? 0.33f : 0.66f));
            g.fill(px - 1, y0 - 2, px + 1, y0 + barH + 2, GOLD_L);
            g.fill(px - 2, y0 - 4, px + 2, y0 - 2, GOLD);
            g.fill(px - 1, y0 + barH + 2, px + 1, y0 + barH + 4, GOLD);
        }
        // horns on both sides
        for (int s = -1; s <= 1; s += 2) {
            int bx = s < 0 ? x0 - 4 : x0 + barW + 4;
            for (int i = 0; i < HORN.length; i += 4) {
                int hx = s < 0 ? bx - HORN[i] - HORN[i + 2] : bx + HORN[i];
                int hy = y0 + 5 + HORN[i + 1];
                g.fill(hx, hy, hx + HORN[i + 2], hy + HORN[i + 3], i >= HORN.length - 4 ? 0xFFD9A6FF : 0xFF4A3A66);
                g.fill(hx, hy, hx + HORN[i + 2], hy + 1, GOLD);
            }
            g.fill(bx - (s < 0 ? 3 : 0), y0 - 2, bx + (s < 0 ? 0 : 3), y0 + barH + 2, GOLD);
        }
        // crown on top for the final phase
        if (phase == 3) {
            int cy = y0 - 4;
            g.fill(cx - 12, cy - 3, cx + 12, cy, GOLD);
            for (int i = -12; i <= 8; i += 6) g.fill(cx + i, cy - 8, cx + i + 4, cy - 3, GOLD_L);
            g.fill(cx - 2, cy - 2, cx + 2, cy, 0xFFD9A6FF);
        }
        // phase pips
        for (int i = 1; i <= 3; i++) {
            int px = cx + (i - 2) * 14 - 3, py = y0 + barH + 6;
            int col = i <= phase ? (i == 3 ? 0xFFFFD966 : 0xFFD9A6FF) : 0xFF2A2236;
            g.fill(px, py - 3, px + 6, py + 3, GOLD_D);
            g.fill(px + 1, py - 2, px + 5, py + 2, col);
        }
        // percent
        String pct = (int) Math.ceil(progress * 100) + "%";
        g.drawString(mc.font, pct, x0 + barW - mc.font.width(pct), y0 + barH + 5, 0xFFD9A6FF, true);
        String ph = phase == 1 ? "ร่างที่ ๑ — ตื่น" : phase == 2 ? "ร่างที่ ๒ — ผู้พิทักษ์" : "ร่างที่ ๓ — ราชัน";
        g.drawString(mc.font, ph, x0, y0 + barH + 5, 0xFFB8923A, true);
    }
}
