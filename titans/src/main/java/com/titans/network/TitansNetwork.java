package com.titans.network;

import com.titans.Titans;
import com.titans.entity.BlackDragon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class TitansNetwork {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Titans.id("main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private TitansNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, AbilityPacket.class, AbilityPacket::encode, AbilityPacket::decode, AbilityPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, FlightPacket.class, FlightPacket::encode, FlightPacket::decode, FlightPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendFlight(BlackDragon dragon, boolean flying) {
        CHANNEL.sendToServer(new FlightPacket(dragon.getId(), flying));
    }

    public static void sendAbility(boolean breath) {
        CHANNEL.sendToServer(new AbilityPacket(breath));
    }

    /** Rider pressed an ability key: fire breath (true) or roar (false). */
    public record AbilityPacket(boolean breath) {
        static void encode(AbilityPacket p, FriendlyByteBuf buf) { buf.writeBoolean(p.breath); }
        static AbilityPacket decode(FriendlyByteBuf buf) { return new AbilityPacket(buf.readBoolean()); }
        static void handle(AbilityPacket p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.getVehicle() instanceof BlackDragon dragon) dragon.useAbility(player, p.breath);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** The rider's client simulates the dragon and tells the server when it takes off or lands. */
    public record FlightPacket(int entityId, boolean flying) {
        static void encode(FlightPacket p, FriendlyByteBuf buf) { buf.writeVarInt(p.entityId); buf.writeBoolean(p.flying); }
        static FlightPacket decode(FriendlyByteBuf buf) { return new FlightPacket(buf.readVarInt(), buf.readBoolean()); }
        static void handle(FlightPacket p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null) return;
                Entity e = player.level().getEntity(p.entityId);
                if (e instanceof BlackDragon dragon && dragon.getControllingPassenger() == player) dragon.setFlying(p.flying);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
