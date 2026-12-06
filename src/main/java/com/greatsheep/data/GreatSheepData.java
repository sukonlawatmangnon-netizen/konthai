package com.greatsheep.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** World-wide state of the one and only Great Sheep. */
public class GreatSheepData extends SavedData {
    public boolean initialized;
    public UUID owner, pet, boss, respawnNear;
    public int kills;
    public boolean bossActive, bossDefeated, goodEnded;
    public int respawnTimer = -1;

    public static GreatSheepData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GreatSheepData::load, GreatSheepData::new, "greatsheep");
    }

    public boolean petMode() { return initialized && !bossActive && !bossDefeated; }

    public void reset() {
        initialized = false; owner = pet = boss = respawnNear = null; kills = 0;
        bossActive = bossDefeated = goodEnded = false; respawnTimer = -1; setDirty();
    }

    public static GreatSheepData load(CompoundTag t) {
        GreatSheepData d = new GreatSheepData();
        d.initialized = t.getBoolean("init");
        if (t.hasUUID("owner")) d.owner = t.getUUID("owner");
        if (t.hasUUID("pet")) d.pet = t.getUUID("pet");
        if (t.hasUUID("boss")) d.boss = t.getUUID("boss");
        if (t.hasUUID("near")) d.respawnNear = t.getUUID("near");
        d.kills = t.getInt("kills");
        d.bossActive = t.getBoolean("bossActive");
        d.bossDefeated = t.getBoolean("bossDefeated");
        d.goodEnded = t.getBoolean("goodEnded");
        d.respawnTimer = t.contains("respawn") ? t.getInt("respawn") : -1;
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putBoolean("init", initialized);
        if (owner != null) t.putUUID("owner", owner);
        if (pet != null) t.putUUID("pet", pet);
        if (boss != null) t.putUUID("boss", boss);
        if (respawnNear != null) t.putUUID("near", respawnNear);
        t.putInt("kills", kills);
        t.putBoolean("bossActive", bossActive);
        t.putBoolean("bossDefeated", bossDefeated);
        t.putBoolean("goodEnded", goodEnded);
        t.putInt("respawn", respawnTimer);
        return t;
    }
}
