package com.greatsheep.logic;

import com.greatsheep.net.FxPacket;
import com.greatsheep.net.NetHandler;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class Fx {
    private Fx() {}

    public static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.62f, 0.16f, 1.0f), 1.6f);
    public static final DustParticleOptions PURPLE_BIG = new DustParticleOptions(new Vector3f(0.7f, 0.2f, 1.0f), 2.6f);
    public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0f, 0.12f, 0.12f), 1.4f);
    public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.82f, 0.25f), 1.6f);

    public static List<ServerPlayer> playersNear(ServerLevel l, Vec3 p, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        double r2 = r * r;
        for (ServerPlayer sp : l.players()) if (sp.distanceToSqr(p) <= r2) out.add(sp);
        return out;
    }

    public static boolean targetable(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable;
    }

    public static void say(ServerLevel l, Vec3 p, double range, Component msg) {
        for (ServerPlayer sp : playersNear(l, p, range)) sp.sendSystemMessage(msg);
    }

    public static void title(ServerPlayer sp, Component t, Component sub, int in, int stay, int out) {
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        sp.connection.send(new ClientboundSetTitleTextPacket(t));
    }

    public static void titleNear(ServerLevel l, Vec3 p, double r, Component t, Component sub, int in, int stay, int out) {
        for (ServerPlayer sp : playersNear(l, p, r)) title(sp, t, sub, in, stay, out);
    }

    public static void shake(ServerLevel l, Vec3 p, double r, float intensity, int ticks) {
        for (ServerPlayer sp : playersNear(l, p, r)) NetHandler.send(sp, FxPacket.shake(intensity, ticks));
    }

    public static void flash(ServerLevel l, Vec3 p, double r, int rgb, int ticks) {
        for (ServerPlayer sp : playersNear(l, p, r)) NetHandler.send(sp, FxPacket.flash(rgb, ticks));
    }

    public static void sound(ServerLevel l, Vec3 p, SoundEvent s, float vol, float pitch) {
        l.playSound(null, p.x, p.y, p.z, s, SoundSource.HOSTILE, vol, pitch);
    }

    public static void particle(ServerLevel l, ParticleOptions o, double x, double y, double z, int count, double spread, double speed) {
        l.sendParticles(o, x, y, z, count, spread, spread, spread, speed);
    }

    public static void circle(ServerLevel l, Vec3 c, double radius, int points, double yOff, ParticleOptions o, double angOffset) {
        for (int i = 0; i < points; i++) {
            double a = angOffset + (i / (double) points) * Math.PI * 2;
            l.sendParticles(o, c.x + Math.cos(a) * radius, c.y + yOff, c.z + Math.sin(a) * radius, 1, 0.05, 0.03, 0.05, 0);
        }
    }

    public static void line(ServerLevel l, Vec3 a, Vec3 b, int points, ParticleOptions o) {
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            l.sendParticles(o, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    public static void lightning(ServerLevel l, Vec3 p) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
        if (b == null) return;
        b.moveTo(p);
        b.setVisualOnly(true);
        l.addFreshEntity(b);
    }

    public static void knock(Entity e, Vec3 dir, double horizontal, double up) {
        Vec3 d = new Vec3(dir.x, 0, dir.z);
        d = d.lengthSqr() < 1.0E-6 ? Vec3.ZERO : d.normalize();
        e.setDeltaMovement(d.x * horizontal, up, d.z * horizontal);
        e.hurtMarked = true;
    }

    public static void firework(ServerLevel l, Vec3 p, int[] colors) {
        ItemStack st = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag tag = st.getOrCreateTagElement("Fireworks");
        tag.putByte("Flight", (byte) 1);
        ListTag ex = new ListTag();
        CompoundTag e = new CompoundTag();
        e.putByte("Type", (byte) 1);
        e.putIntArray("Colors", colors);
        e.putByte("Trail", (byte) 1);
        e.putByte("Flicker", (byte) 1);
        ex.add(e);
        tag.put("Explosions", ex);
        l.addFreshEntity(new FireworkRocketEntity(l, p.x, p.y, p.z, st));
    }

    // ---- cinematic helpers ----
    public static void cinema(List<ServerPlayer> ps, boolean on, int style) {
        for (ServerPlayer sp : ps) NetHandler.send(sp, FxPacket.cinema(on, style));
    }

    public static void caption(List<ServerPlayer> ps, Component text, int ticks, int rgb) {
        for (ServerPlayer sp : ps) NetHandler.send(sp, FxPacket.caption(text, ticks, rgb));
    }
}
