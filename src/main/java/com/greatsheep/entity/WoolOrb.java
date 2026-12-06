package com.greatsheep.entity;

import com.greatsheep.logic.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Black wool energy orb that falls from the sky (Wool Apocalypse). */
public class WoolOrb extends Entity {
    private double groundY;
    private float radius = 4f, damage = 9f;
    private UUID boss;
    private int age;

    public WoolOrb(EntityType<? extends WoolOrb> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public void setup(double groundY, float radius, float damage, UUID boss) {
        this.groundY = groundY; this.radius = radius; this.damage = damage; this.boss = boss;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag t) { groundY = t.getDouble("GY"); age = 200; }
    @Override protected void addAdditionalSaveData(CompoundTag t) { t.putDouble("GY", groundY); }

    @Override
    public void tick() {
        super.tick();
        age++;
        this.setPos(getX(), getY() - 1.05, getZ());
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1.2, getZ(), 4, 0.5, 0.5, 0.5, 0.02);
            sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + 1.2, getZ(), 2, 0.6, 0.6, 0.6, 0);
            if (age % 3 == 0) Fx.circle(sl, new Vec3(getX(), groundY, getZ()), radius, 18, 0.12, age % 6 == 0 ? Fx.RED : Fx.PURPLE, age * 0.2);
            if (getY() - 1.2 <= groundY || age > 140) explode(sl);
        }
    }

    private void explode(ServerLevel sl) {
        Vec3 c = new Vec3(getX(), groundY, getZ());
        Entity b = boss == null ? null : sl.getEntity(boss);
        DamageSource src = b instanceof LivingEntity le ? sl.damageSources().indirectMagic(le, le) : sl.damageSources().magic();
        for (ServerPlayer sp : Fx.playersNear(sl, c, radius + 3)) {
            if (!Fx.targetable(sp)) continue;
            double dx = sp.getX() - c.x, dz = sp.getZ() - c.z;
            if (Math.sqrt(dx * dx + dz * dz) <= radius && sp.getY() > groundY - 3 && sp.getY() < groundY + 5) {
                sp.hurt(src, damage);
                Fx.knock(sp, new Vec3(dx, 0, dz), 0.9, 0.55);
            }
        }
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y + 1, c.z, 40, radius * 0.4, 0.8, radius * 0.4, 0.15);
        sl.sendParticles(Fx.PURPLE_BIG, c.x, c.y + 1, c.z, 40, radius * 0.4, 0.8, radius * 0.4, 0.1);
        Fx.sound(sl, c, SoundEvents.GENERIC_EXPLODE, 2.5f, 0.7f);
        Fx.shake(sl, c, 30, 0.8f, 10);
        AreaEffectCloud cloud = new AreaEffectCloud(sl, c.x, c.y + 0.1, c.z);
        cloud.setRadius(radius * 0.9f);
        cloud.setDuration(120);
        cloud.setWaitTime(0);
        cloud.setParticle(ParticleTypes.WITCH);
        cloud.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        if (b instanceof LivingEntity le) cloud.setOwner(le);
        sl.addFreshEntity(cloud);
        this.discard();
    }
}
