package com.greatsheep.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client visual effects (screen shake, flash, cinematic bars, captions). */
public class FxPacket {
    public static final int SHAKE = 0, FLASH = 1, CINEMA = 2, CAPTION = 3;
    public final int type, b, c;
    public final float a;
    public final Component text;

    public FxPacket(int type, float a, int b, int c, Component text) {
        this.type = type; this.a = a; this.b = b; this.c = c; this.text = text;
    }

    public static FxPacket shake(float intensity, int ticks) { return new FxPacket(SHAKE, intensity, ticks, 0, null); }
    public static FxPacket flash(int rgb, int ticks) { return new FxPacket(FLASH, 0, ticks, rgb, null); }
    /** on=true starts the cinematic letterbox; style 0 purple / 1 gold */
    public static FxPacket cinema(boolean on, int style) { return new FxPacket(CINEMA, 0, on ? 1 : 0, style, null); }
    public static FxPacket caption(Component text, int ticks, int rgb) { return new FxPacket(CAPTION, 0, ticks, rgb, text); }

    public static void encode(FxPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.type);
        buf.writeFloat(p.a);
        buf.writeVarInt(p.b);
        buf.writeInt(p.c);
        buf.writeBoolean(p.text != null);
        if (p.text != null) buf.writeComponent(p.text);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        int type = buf.readVarInt();
        float a = buf.readFloat();
        int b = buf.readVarInt();
        int c = buf.readInt();
        Component t = buf.readBoolean() ? buf.readComponent() : null;
        return new FxPacket(type, a, b, c, t);
    }

    public static void handle(FxPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.greatsheep.client.ClientFx.handle(p)));
        ctx.get().setPacketHandled(true);
    }
}
