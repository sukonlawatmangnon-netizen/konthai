package com.greatsheep.logic;

import com.greatsheep.entity.GreatSheepPet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/** "King's Gravity": a magic circle that pulls everything inwards, then blasts it away. Used by boss and by the Judgment sword. */
public final class GravityFields {
    private GravityFields() {}

    private static final class Field {
        ServerLevel level; Vec3 c; double r; int windup, pull, t, blast = -1; float dmg; double kb; UUID owner; boolean bossOwner;
    }

    private static final List<Field> FIELDS = new ArrayList<>();

    public static void add(ServerLevel level, Vec3 c, double r, int windup, int pull, float dmg, double kb, UUID owner, boolean bossOwner) {
        Field f = new Field();
        f.level = level; f.c = c; f.r = r; f.windup = windup; f.pull = pull; f.dmg = dmg; f.kb = kb; f.owner = owner; f.bossOwner = bossOwner;
        FIELDS.add(f);
        Fx.sound(level, c, SoundEvents.BEACON_ACTIVATE, 2.0f, 0.5f);
    }

    public static void clear() { FIELDS.clear(); }

    public static void tick() {
        if (FIELDS.isEmpty()) return;
        for (Iterator<Field> it = FIELDS.iterator(); it.hasNext(); ) {
            Field f = it.next();
            f.t++;
            if (f.t <= f.windup + f.pull) {
                if (f.t % 2 == 0) circleVisual(f);
                if (f.t > f.windup) pull(f);
            } else {
                if (f.blast < 0) { f.blast = 0; blast(f); }
                f.blast++;
                double rr = f.r * 1.3 * (f.blast / 8.0);
                Fx.circle(f.level, f.c, rr, (int) Math.min(60, 12 + rr * 3), 0.3, Fx.PURPLE_BIG, 0);
                if (f.blast >= 8) it.remove();
            }
        }
    }

    private static void circleVisual(Field f) {
        double spin = f.t * 0.06;
        Fx.circle(f.level, f.c, f.r, 36, 0.15, Fx.PURPLE, spin);
        Fx.circle(f.level, f.c, f.r * 0.62, 24, 0.15, Fx.PURPLE, -spin * 1.5);
        // hexagram
        for (int tri = 0; tri < 2; tri++) {
            Vec3[] v = new Vec3[3];
            for (int i = 0; i < 3; i++) {
                double a = spin * 0.5 + tri * Math.PI / 3 + i * Math.PI * 2 / 3;
                v[i] = new Vec3(f.c.x + Math.cos(a) * f.r * 0.95, f.c.y + 0.15, f.c.z + Math.sin(a) * f.r * 0.95);
            }
            for (int i = 0; i < 3; i++) Fx.line(f.level, v[i], v[(i + 1) % 3], 8, Fx.PURPLE);
        }
        f.level.sendParticles(ParticleTypes.REVERSE_PORTAL, f.c.x, f.c.y + 0.5, f.c.z, 10, f.r * 0.5, 0.8, f.r * 0.5, 0.05);
        if (f.t > f.windup) f.level.sendParticles(ParticleTypes.END_ROD, f.c.x, f.c.y + 0.3, f.c.z, 3, 0.4, 2.5, 0.4, 0.03);
    }

    private static boolean valid(Field f, LivingEntity e) {
        if (!e.isAlive()) return false;
        if (f.bossOwner) return e instanceof Player p && Fx.targetable(p);
        return !(e instanceof Player) && !(e instanceof GreatSheepPet) && !e.getUUID().equals(f.owner);
    }

    private static void pull(Field f) {
        double reach = f.r * 1.25;
        AABB box = new AABB(f.c, f.c).inflate(reach, 8, reach);
        for (LivingEntity e : f.level.getEntitiesOfClass(LivingEntity.class, box, x -> valid(f, x))) {
            Vec3 d = f.c.subtract(e.position()).multiply(1, 0.2, 1);
            double dist = d.length();
            if (dist > reach || dist < 0.7) continue;
            double s = 0.14 + 0.16 * (1 - dist / reach);
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.82, 1, 0.82).add(d.normalize().scale(s)));
            e.hurtMarked = true;
            e.fallDistance = 0;
        }
    }

    private static void blast(Field f) {
        double reach = f.r * 1.3;
        AABB box = new AABB(f.c, f.c).inflate(reach, 8, reach);
        Entity ow = f.owner == null ? null : f.level.getEntity(f.owner);
        DamageSource src = ow instanceof ServerPlayer p ? f.level.damageSources().playerAttack(p)
                : ow instanceof LivingEntity le ? f.level.damageSources().indirectMagic(le, le) : f.level.damageSources().magic();
        for (LivingEntity e : f.level.getEntitiesOfClass(LivingEntity.class, box, x -> valid(f, x))) {
            e.hurt(src, f.dmg);
            Fx.knock(e, e.position().subtract(f.c), f.kb, 0.85);
        }
        f.level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, f.c.x, f.c.y + 0.5, f.c.z, 1, 0, 0, 0, 0);
        f.level.sendParticles(ParticleTypes.DRAGON_BREATH, f.c.x, f.c.y + 0.5, f.c.z, 80, f.r * 0.4, 0.6, f.r * 0.4, 0.05);
        Fx.sound(f.level, f.c, SoundEvents.GENERIC_EXPLODE, 3.0f, 0.6f);
        Fx.sound(f.level, f.c, SoundEvents.WARDEN_SONIC_BOOM, 2.0f, 0.8f);
        Fx.shake(f.level, f.c, 40, 1.6f, 18);
    }
}
