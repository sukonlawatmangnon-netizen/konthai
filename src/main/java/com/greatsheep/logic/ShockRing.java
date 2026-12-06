package com.greatsheep.logic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** An expanding wave of energy. Players must be airborne (jump!) when it passes to avoid damage. */
public final class ShockRing {
    private final Vec3 c;
    private double r;
    private final double speed, maxR;
    private final float dmg;
    private final Set<UUID> hit = new HashSet<>();
    private int age;

    public ShockRing(Vec3 c, double startR, double speed, double maxR, float dmg) {
        this.c = c; this.r = startR; this.speed = speed; this.maxR = maxR; this.dmg = dmg;
    }

    /** @return true while the ring is still alive */
    public boolean tick(ServerLevel level, LivingEntity owner) {
        r += speed;
        age++;
        if (age % 2 == 0) {
            int pts = (int) Mth.clamp(r * 2.0, 14, 52);
            for (int i = 0; i < pts; i++) {
                double a = (i + age * 0.37) / pts * Math.PI * 2;
                double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                level.sendParticles(Fx.PURPLE_BIG, x, c.y + 0.2, z, 1, 0.15, 0.05, 0.15, 0);
                if (i % 4 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, c.y + 0.5, z, 1, 0.2, 0.3, 0.2, 0.02);
            }
        }
        DamageSource src = owner != null ? level.damageSources().indirectMagic(owner, owner) : level.damageSources().magic();
        for (ServerPlayer sp : level.players()) {
            if (!Fx.targetable(sp) || hit.contains(sp.getUUID())) continue;
            if (Math.abs(sp.getY() - c.y) > 10) continue;
            double dx = sp.getX() - c.x, dz = sp.getZ() - c.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(dist - r) <= 1.3 + speed && sp.onGround()) {
                hit.add(sp.getUUID());
                sp.hurt(src, dmg);
                Fx.knock(sp, new Vec3(dx, 0, dz), 1.1, 0.55);
            }
        }
        return r < maxR;
    }
}
