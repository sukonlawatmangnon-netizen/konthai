package com.greatsheep.net;

import com.greatsheep.GreatSheepMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class NetHandler {
    private NetHandler() {}
    private static final String PROTOCOL = "1";
    public static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(GreatSheepMod.MOD_ID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        CHANNEL.registerMessage(0, FxPacket.class, FxPacket::encode, FxPacket::decode, FxPacket::handle);
    }

    public static void send(ServerPlayer p, FxPacket pkt) {
        if (CHANNEL != null) CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), pkt);
    }
}
