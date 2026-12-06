package com.greatsheep.logic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** All spoken lines & name tags live here (Thai). */
public final class Lines {
    private Lines() {}

    private static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static Component petName() {
        String s = "อยากยิ่งใหญ่";
        MutableComponent c = Component.literal("✦ ").withStyle(Style.EMPTY.withColor(0xB06CFF));
        for (int i = 0; i < s.length(); i++) {
            float t = i / (float) (s.length() - 1);
            c.append(Component.literal(String.valueOf(s.charAt(i))).withStyle(Style.EMPTY.withColor(lerp(0xC77DFF, 0xFFD966, t)).withBold(true)));
        }
        c.append(Component.literal(" ✦").withStyle(Style.EMPTY.withColor(0xB06CFF)));
        return c;
    }

    public static Component pet(String text) {
        return Component.literal("[อยากยิ่งใหญ่] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static Component boss(String text) {
        return Component.literal("[ผู้ยิ่งใหญ่ที่ถูกลืม] ").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .append(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }

    public static Component c(String s) { return Component.literal(s); }

    public static Component warning(int kills) {
        int next = kills + 1;
        if (kills <= 0) return c("§e⚠ แกะตัวนี้ไม่เคยทำอะไรผิด... อย่าทำร้ายมันเลย");
        if (kills < 5) return c("§6⚠ ข้าให้อภัยเจ้า... แต่อย่าทำอีก §7(ฆ่าไปแล้ว " + kills + "/10)");
        if (kills == 5) return c("§c⚠ ฆ่าข้าไป ๕ ครั้งแล้ว... ความอดทนของข้ากำลังจะหมด §7(5/10)");
        if (kills < 9) return c("§c§l⚠ อีก " + (10 - kills) + " ครั้ง... ข้าจะไม่ทนอีกต่อไป §7(" + kills + "/10)");
        return c("§4§l☠ ครั้งต่อไป... คือครั้งสุดท้าย §7(9/10)");
    }

    public static String killTitle(int k) {
        return switch (k) {
            case 1 -> "§e⚠ ครั้งที่ 1";
            case 2, 3, 4 -> "§6⚠ ครั้งที่ " + k;
            case 5 -> "§c⚠ ครั้งที่ 5";
            case 9 -> "§4☠ ครั้งที่ 9";
            default -> "§c☠ ครั้งที่ " + k;
        };
    }

    public static String killSub(int k) {
        return switch (k) {
            case 1 -> "§7ข้าจะกลับมา... เพราะข้าเป็นของเจ้า";
            case 2 -> "§7เจ็บนะ... แต่ข้าไม่โกรธ";
            case 3 -> "§7ทำไมเจ้าถึงทำแบบนี้...";
            case 4 -> "§7ข้ายังเชื่อใจเจ้าอยู่";
            case 5 -> "§cข้ายังไม่เกิดอะไรขึ้น... แต่ข้าจำได้ทุกครั้ง";
            case 6 -> "§cเสียงในหัวข้าดังขึ้นเรื่อย ๆ";
            case 7 -> "§cความเชื่อใจของข้ากำลังแตกสลาย";
            case 8 -> "§4ข้าเริ่มจำชื่อของผู้ที่ทำร้ายข้าได้แล้ว";
            default -> "§4หากเจ้าทำอีกครั้ง... ข้าจะไม่ทนอีกต่อไป";
        };
    }

    public static String respawnLine(int k) {
        return switch (k % 4) {
            case 0 -> "ข้ากลับมาแล้ว... เหมือนเดิม";
            case 1 -> "บาาา... ข้ายังอยู่ตรงนี้";
            case 2 -> "เจ้ายังอยู่กับข้าใช่ไหม...";
            default -> "ข้าจะตามเจ้าไป... ไม่ว่าจะเกิดอะไรขึ้น";
        };
    }
}
