package com.greatsheep.logic;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.ModRegistry;
import com.greatsheep.data.GreatSheepData;
import com.greatsheep.entity.GreatSheepBoss;
import com.greatsheep.entity.GreatSheepPet;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /greatsheep - admin & testing commands. */
@Mod.EventBusSubscriber(modid = GreatSheepMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModCommands {
    private ModCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("greatsheep").requires(s -> s.hasPermission(2))
                .then(Commands.literal("status").executes(c -> {
                    GreatSheepData d = GreatSheepData.get(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("§dkills=" + d.kills + " pet=" + (d.pet != null) + " bossActive=" + d.bossActive
                            + " bossDefeated=" + d.bossDefeated + " goodEnded=" + d.goodEnded), false);
                    return 1;
                }))
                .then(Commands.literal("kills").then(Commands.argument("n", IntegerArgumentType.integer(0, 9)).executes(c -> {
                    GreatSheepData d = GreatSheepData.get(c.getSource().getServer());
                    d.kills = IntegerArgumentType.getInteger(c, "n"); d.setDirty();
                    c.getSource().sendSuccess(() -> Component.literal("§dkills = " + d.kills), false);
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    var server = c.getSource().getServer();
                    GreatSheepData d = GreatSheepData.get(server);
                    for (ServerLevel l : server.getAllLevels()) {
                        if (d.pet != null) { Entity en = l.getEntity(d.pet); if (en != null) en.discard(); }
                        if (d.boss != null) { Entity en = l.getEntity(d.boss); if (en != null) en.discard(); }
                    }
                    d.reset();
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    d.initialized = true; d.owner = p.getUUID(); d.setDirty();
                    ModEvents.spawnPet(p.serverLevel(), p, d);
                    c.getSource().sendSuccess(() -> Component.literal("§dรีเซ็ตแล้ว — แกะกลับมาอยู่กับเจ้า"), true);
                    return 1;
                }))
                .then(Commands.literal("awaken").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    GreatSheepData d = GreatSheepData.get(c.getSource().getServer());
                    d.kills = 9; d.setDirty();
                    Entity pet = d.pet == null ? null : p.serverLevel().getEntity(d.pet);
                    if (pet instanceof GreatSheepPet gp) gp.hurt(p.damageSources().playerAttack(p), 1000f);
                    return 1;
                }))
                .then(Commands.literal("boss").executes(c -> spawnBoss(c.getSource(), 1))
                        .then(Commands.argument("phase", IntegerArgumentType.integer(1, 3)).executes(c -> spawnBoss(c.getSource(), IntegerArgumentType.getInteger(c, "phase")))))
                .then(Commands.literal("gift").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    give(p, new ItemStack(ModRegistry.HERO_HELMET.get())); give(p, new ItemStack(ModRegistry.HERO_CHESTPLATE.get()));
                    give(p, new ItemStack(ModRegistry.HERO_LEGGINGS.get())); give(p, new ItemStack(ModRegistry.HERO_BOOTS.get()));
                    give(p, new ItemStack(ModRegistry.JUDGMENT.get()));
                    return 1;
                }))
                .then(Commands.literal("ending")
                        .then(Commands.literal("good").executes(c -> { Ending.goodEnding(c.getSource().getServer()); return 1; }))
                        .then(Commands.literal("boss").executes(c -> { Ending.bossEnding(c.getSource().getPlayerOrException().serverLevel()); return 1; }))));
    }

    private static void give(ServerPlayer p, ItemStack s) { if (!p.getInventory().add(s)) p.drop(s, false); }

    private static int spawnBoss(CommandSourceStack src, int phase) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        GreatSheepBoss b = ModRegistry.BOSS.get().create(p.serverLevel());
        if (b == null) return 0;
        b.moveTo(p.getX() + 6, p.getY(), p.getZ() + 6, 0, 0);
        if (phase > 1) b.forcePhase(phase); else b.beginIntro(100);
        p.serverLevel().addFreshEntity(b);
        return 1;
    }
}
