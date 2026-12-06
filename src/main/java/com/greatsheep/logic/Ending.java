package com.greatsheep.logic;

import com.greatsheep.ModRegistry;
import com.greatsheep.data.GreatSheepData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Delayed task scheduler + the two cinematic endings. */
public final class Ending {
    private Ending() {}

    private static final class Task { int delay; final Runnable r; Task(int d, Runnable r) { delay = d; this.r = r; } }
    private static final List<Task> TASKS = new ArrayList<>();

    public static void later(int delay, Runnable r) { TASKS.add(new Task(Math.max(1, delay), r)); }
    public static void clear() { TASKS.clear(); }

    public static void tick() {
        if (TASKS.isEmpty()) return;
        List<Runnable> run = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (--t.delay <= 0) { run.add(t.r); it.remove(); }
        }
        for (Runnable r : run) {
            try { r.run(); } catch (Exception ex) { ex.printStackTrace(); }
        }
    }

    private static final int PURPLE = 0xD9A6FF, GOLD = 0xFFD966, WHITE = 0xFFFFFF;

    // ======================= BOSS ENDING (boss death) =======================
    public static void bossEnding(ServerLevel level) {
        List<ServerPlayer> all = level.players();
        Fx.cinema(all, true, 0);
        for (ServerPlayer p : all) p.sendSystemMessage(Lines.boss("ข้า... แค่อยากเป็นที่จดจำ..."));
        later(50, () -> level.players().forEach(p -> p.sendSystemMessage(Lines.boss("ข้าเคยเป็นเพียงแกะตัวหนึ่ง... ที่อยากยิ่งใหญ่"))));
        later(80, () -> Fx.caption(level.players(), Component.literal("ผู้ยิ่งใหญ่ที่ถูกลืม"), 90, PURPLE));
        later(130, () -> level.players().forEach(p -> p.sendSystemMessage(Lines.boss("ขอบใจ... ที่ทำให้ข้าได้หลับใหล"))));
        later(210, () -> Fx.caption(level.players(), Component.literal("§l— จบสิ้น —"), 90, WHITE));
        later(290, () -> Fx.caption(level.players(), Component.literal("ตำนานของแกะตัวหนึ่ง... จะไม่ถูกลืมอีกต่อไป"), 120, PURPLE));
        later(430, () -> Fx.caption(level.players(), Component.literal("§lTHE FORGOTTEN KING HAS FALLEN"), 110, GOLD));
        later(560, () -> Fx.cinema(level.players(), false, 0));
    }

    // ======================= GOOD ENDING (dragon killed, sheep never killed) =======================
    public static void goodEnding(MinecraftServer server) {
        GreatSheepData data = GreatSheepData.get(server);
        data.goodEnded = true;
        data.setDirty();
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return;
        List<ServerPlayer> ps = end.players();
        Fx.cinema(ps, true, 1);
        Fx.caption(ps, Component.literal("ในที่สุด... มังกรก็ล้มลง"), 90, WHITE);
        later(100, () -> {
            Entity pet = data.pet == null ? null : end.getEntity(data.pet);
            if (pet instanceof Mob m) { m.getJumpControl().jump(); pet.setDeltaMovement(0, 0.6, 0); }
            end.players().forEach(p -> p.sendSystemMessage(Lines.pet("เจ้าอยู่กับข้ามาตลอด... แม้ข้าจะเป็นแค่แกะตัวเดียว")));
        });
        later(190, () -> Fx.caption(end.players(), Component.literal("แกะตัวหนึ่ง ที่ไม่เคยถูกทำร้าย"), 100, GOLD));
        later(270, () -> {
            Entity pet = data.pet == null ? null : end.getEntity(data.pet);
            Vec3 at = pet != null ? pet.position() : (end.players().isEmpty() ? Vec3.ZERO : end.players().get(0).position());
            if (pet instanceof Mob m) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 400, 0, false, false));
            Fx.lightning(end, at.add(3, 0, 3)); Fx.lightning(end, at.add(-3, 0, -3));
            Fx.firework(end, at.add(0, 2, 0), new int[]{0xB06CFF, 0xFFD966});
            Fx.sound(end, at, SoundEvents.TOTEM_USE, 3.0f, 0.8f);
            end.players().forEach(p -> p.sendSystemMessage(Lines.pet("ข้าไม่เคยอยากเป็นราชา... ข้าแค่อยากมีเพื่อน")));
        });
        later(350, () -> Fx.caption(end.players(), Component.literal("ผู้ยิ่งใหญ่ที่แท้จริง ไม่ต้องการบัลลังก์"), 110, WHITE));
        later(440, () -> {
            for (ServerPlayer p : end.players()) {
                ItemStack[] set = {new ItemStack(ModRegistry.HERO_HELMET.get()), new ItemStack(ModRegistry.HERO_CHESTPLATE.get()),
                        new ItemStack(ModRegistry.HERO_LEGGINGS.get()), new ItemStack(ModRegistry.HERO_BOOTS.get())};
                for (ItemStack s : set) if (!p.getInventory().add(s)) p.drop(s, false);
                Fx.title(p, Component.literal("§6§lเกราะของวีรบุรุษ"), Component.literal("§dของขวัญจากแกะผู้ยิ่งใหญ่"), 10, 80, 30);
                Fx.firework(end, p.position().add(0, 2, 0), new int[]{0xFFD966, 0xFFFFFF, 0xB06CFF});
            }
            Fx.flash(end, Vec3.ZERO, 1.0E6, 0xFFE9A8, 40);
            end.players().forEach(p -> p.sendSystemMessage(Lines.pet("รับไว้เถอะ... เกราะของวีรบุรุษ สำหรับวีรบุรุษของข้า")));
        });
        later(540, () -> Fx.caption(end.players(), Component.literal("§lTHE TRUE GREAT ONE"), 120, GOLD));
        later(680, () -> Fx.caption(end.players(), Component.literal("ขอบคุณที่อยู่ด้วยกันจนจบ"), 100, WHITE));
        later(800, () -> Fx.cinema(end.players(), false, 1));
    }
}
