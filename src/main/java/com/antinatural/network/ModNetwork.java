package com.antinatural.network;

import com.antinatural.AntiNatural;
import com.antinatural.entity.AbilityMount;
import com.antinatural.entity.RobustDragon;
import com.antinatural.item.SkillItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class ModNetwork {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(AntiNatural.id("main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, AbilityPacket.class, AbilityPacket::encode, AbilityPacket::decode, AbilityPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, FlightPacket.class, FlightPacket::encode, FlightPacket::decode, FlightPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendFlight(RobustDragon dragon, boolean flying) {
        CHANNEL.sendToServer(new FlightPacket(dragon.getId(), flying));
    }

    public static void sendAbility(SkillItem.Skill skill) {
        CHANNEL.sendToServer(new AbilityPacket(skill));
    }

    /** Rider pressed an ability key. */
    public record AbilityPacket(SkillItem.Skill skill) {
        static void encode(AbilityPacket p, FriendlyByteBuf buf) { buf.writeEnum(p.skill); }
        static AbilityPacket decode(FriendlyByteBuf buf) { return new AbilityPacket(buf.readEnum(SkillItem.Skill.class)); }
        static void handle(AbilityPacket p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.getVehicle() instanceof AbilityMount mount) mount.useSkill(player, p.skill);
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
                if (e instanceof RobustDragon dragon && dragon.getControllingPassenger() == player
                        && (!p.flying || dragon.getStage().canFly())) {
                    dragon.setFlying(p.flying);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
