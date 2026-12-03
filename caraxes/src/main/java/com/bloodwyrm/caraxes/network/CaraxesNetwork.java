package com.bloodwyrm.caraxes.network;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CaraxesNetwork {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("caraxes", "main"), () -> "2", "2"::equals, "2"::equals);

    private CaraxesNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(
            0,
            CaraxesNetwork.FlightPacket.class,
            CaraxesNetwork.FlightPacket::encode,
            CaraxesNetwork.FlightPacket::decode,
            CaraxesNetwork.FlightPacket::handle,
            Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
            1,
            CaraxesNetwork.FirePacket.class,
            CaraxesNetwork.FirePacket::encode,
            CaraxesNetwork.FirePacket::decode,
            CaraxesNetwork.FirePacket::handle,
            Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
    }

    public static void sendFire(CaraxesEntity dragon, boolean firing) {
        CHANNEL.sendToServer(new CaraxesNetwork.FirePacket(dragon.getId(), firing));
    }

    public static void sendFlight(CaraxesEntity dragon, boolean flying) {
        CHANNEL.sendToServer(new CaraxesNetwork.FlightPacket(dragon.getId(), (byte)(flying ? 1 : 0)));
    }

    public static void sendTakeoffPrep(CaraxesEntity dragon) {
        CHANNEL.sendToServer(new CaraxesNetwork.FlightPacket(dragon.getId(), (byte)2));
    }

    public static record FirePacket(int entityId, boolean firing) {
        static void encode(CaraxesNetwork.FirePacket p, FriendlyByteBuf buf) {
            buf.writeVarInt(p.entityId);
            buf.writeBoolean(p.firing);
        }

        static CaraxesNetwork.FirePacket decode(FriendlyByteBuf buf) {
            return new CaraxesNetwork.FirePacket(buf.readVarInt(), buf.readBoolean());
        }

        static void handle(CaraxesNetwork.FirePacket p, Supplier<Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.level().getEntity(p.entityId) instanceof CaraxesEntity dragon && dragon.getControllingPassenger() == player) {
                    dragon.setBreathingFire(p.firing);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static record FlightPacket(int entityId, byte state) {
        static final byte LAND = 0;
        static final byte FLY = 1;
        static final byte PREPARE = 2;

        static void encode(CaraxesNetwork.FlightPacket p, FriendlyByteBuf buf) {
            buf.writeVarInt(p.entityId);
            buf.writeByte(p.state);
        }

        static CaraxesNetwork.FlightPacket decode(FriendlyByteBuf buf) {
            return new CaraxesNetwork.FlightPacket(buf.readVarInt(), buf.readByte());
        }

        static void handle(CaraxesNetwork.FlightPacket p, Supplier<Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.level().getEntity(p.entityId) instanceof CaraxesEntity dragon && dragon.getControllingPassenger() == player) {
                    if (p.state == 2) {
                        if (!dragon.isFlying() && dragon.canTakeOff()) {
                            dragon.setPreparingTakeoff(true);
                        }
                    } else {
                        dragon.setPreparingTakeoff(false);
                        dragon.setFlying(p.state == 1);
                    }
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
