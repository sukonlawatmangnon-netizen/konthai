package com.greatsheep.logic;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.ModRegistry;
import com.greatsheep.data.GreatSheepData;
import com.greatsheep.entity.GreatSheepBoss;
import com.greatsheep.entity.GreatSheepPet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GreatSheepMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModEvents {
    private ModEvents() {}

    private static int misses;

    // ------------------------------------------------------------ spawning / tracking
    public static GreatSheepPet spawnPet(ServerLevel level, ServerPlayer near, GreatSheepData data) {
        GreatSheepPet pet = ModRegistry.PET.get().create(level);
        if (pet == null) return null;
        Vec3 pos = near.position();
        for (int i = 0; i < 10; i++) {
            double x = near.getX() + level.random.nextInt(5) - 2, z = near.getZ() + level.random.nextInt(5) - 2;
            pet.moveTo(x, near.getY(), z, near.getYRot(), 0);
            if (level.noCollision(pet)) { pos = pet.position(); break; }
        }
        pet.moveTo(pos.x, pos.y, pos.z, near.getYRot(), 0);
        pet.setOwnerId(data.owner != null ? data.owner : near.getUUID());
        pet.applyName();
        // forget the old one in any dimension
        if (data.pet != null) for (ServerLevel l : level.getServer().getAllLevels()) {
            Entity old = l.getEntity(data.pet);
            if (old != null) old.discard();
        }
        data.pet = pet.getUUID();
        data.setDirty();
        level.addFreshEntity(pet);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1, pos.z, 20, 0.5, 0.6, 0.5, 0.05);
        return pet;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        GreatSheepData data = GreatSheepData.get(sp.server);
        if (data.initialized) return;
        data.initialized = true;
        data.owner = sp.getUUID();
        data.setDirty();
        spawnPet(sp.serverLevel(), sp, data);
        sp.sendSystemMessage(Component.literal("§d✦ แกะเทาชื่อ ").append(Lines.petName()).append(Component.literal(" §dได้มาอยู่เคียงข้างเจ้าแล้ว ✦")));
        sp.sendSystemMessage(Component.literal("§7จงดูแลมันให้ดี... และอย่าทำร้ายมัน"));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof GreatSheepPet pet)) return;
        MinecraftServer server = e.getLevel().getServer();
        if (server == null) return;
        GreatSheepData data = GreatSheepData.get(server);
        // only the registered pet may exist - this keeps it to exactly one sheep
        if (!data.petMode() || data.pet == null || !data.pet.equals(pet.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Ending.tick();
        GravityFields.tick();
        MinecraftServer server = e.getServer();
        GreatSheepData data = GreatSheepData.get(server);
        if (!data.petMode()) return;

        if (data.respawnTimer > 0) {
            data.respawnTimer--;
            if (data.respawnTimer == 0) {
                ServerPlayer who = data.respawnNear == null ? null : server.getPlayerList().getPlayer(data.respawnNear);
                if (who == null && data.owner != null) who = server.getPlayerList().getPlayer(data.owner);
                if (who == null && !server.getPlayerList().getPlayers().isEmpty()) who = server.getPlayerList().getPlayers().get(0);
                if (who == null) { data.respawnTimer = 1; }
                else {
                    data.respawnTimer = -1;
                    spawnPet(who.serverLevel(), who, data);
                    who.sendSystemMessage(Lines.pet(Lines.respawnLine(data.kills)));
                }
                data.setDirty();
            }
            return;
        }
        if (server.getTickCount() % 40 != 0 || data.respawnTimer >= 0) return;
        ServerPlayer owner = data.owner == null ? null : server.getPlayerList().getPlayer(data.owner);
        if (owner == null) { misses = 0; return; }
        ServerLevel lvl = owner.serverLevel();
        Entity pet = data.pet == null ? null : lvl.getEntity(data.pet);
        if (pet != null && pet.isAlive()) { misses = 0; return; }
        if (owner.tickCount > 200 && ++misses >= 3) {
            misses = 0;
            spawnPet(lvl, owner, data);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent e) {
        Ending.clear();
        GravityFields.clear();
    }

    // ------------------------------------------------------------ the sheep gets hurt
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof GreatSheepPet pet)) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer sp)) return;
        if (pet.tickCount - pet.lastWarnTick < 8) return;
        pet.lastWarnTick = pet.tickCount;
        GreatSheepData data = GreatSheepData.get(sp.server);
        sp.displayClientMessage(Lines.warning(data.kills), true);
        sp.playNotifySound(SoundEvents.SHEEP_HURT, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0f, 0.6f);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity().level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        GreatSheepData data = GreatSheepData.get(server);

        if (e.getEntity() instanceof GreatSheepPet pet) {
            if (!data.petMode() || data.pet == null || !data.pet.equals(pet.getUUID())) return;
            Entity src = e.getSource().getEntity();
            if (src instanceof ServerPlayer killer) {
                data.kills++;
                data.setDirty();
                if (data.kills >= 10) {
                    e.setCanceled(true);
                    awaken(level, pet, killer, data);
                    return;
                }
                int k = data.kills;
                Fx.title(killer, Component.literal(Lines.killTitle(k)), Component.literal(Lines.killSub(k)), 5, 50, 15);
                killer.sendSystemMessage(Lines.pet(Lines.killSub(k).replaceAll("§.", "")));
                if (k == 5) {
                    Fx.shake(level, pet.position(), 40, 0.8f, 20);
                    killer.sendSystemMessage(Component.literal("§c§l⚠ ข้าจะยังไม่ทำอะไร... แต่ความอดทนของข้าเหลืออีกเพียงครึ่งเดียว"));
                }
                data.respawnNear = killer.getUUID();
                data.respawnTimer = 60;
            } else {
                data.respawnTimer = 40;
            }
            data.pet = null;
            data.setDirty();
        } else if (e.getEntity() instanceof EnderDragon) {
            if (data.initialized && !data.goodEnded && !data.bossActive && !data.bossDefeated && data.kills == 0) {
                data.goodEnded = true;
                data.setDirty();
                Ending.later(260, () -> Ending.goodEnding(server));
            }
        }
    }

    private static void awaken(ServerLevel level, GreatSheepPet pet, ServerPlayer killer, GreatSheepData data) {
        Vec3 pos = pet.position();
        data.bossActive = true;
        data.pet = null;
        data.respawnTimer = -1;
        GreatSheepBoss boss = ModRegistry.BOSS.get().create(level);
        pet.discard();
        if (boss == null) return;
        boss.moveTo(pos.x, pos.y, pos.z, pet.getYRot(), 0);
        boss.beginIntro(100);
        data.boss = boss.getUUID();
        data.setDirty();
        level.addFreshEntity(boss);
        Fx.sound(level, pos, SoundEvents.WITHER_SPAWN, 2.0f, 0.6f);
        Fx.shake(level, pos, 60, 1.0f, 20);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof GreatSheepPet || e.getEntity() instanceof GreatSheepBoss) e.setCanceled(true);
    }
}
