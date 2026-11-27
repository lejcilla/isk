package com.titans.client;

import com.titans.RiderInput;
import com.titans.Titans;
import com.titans.entity.BlackDragon;
import com.titans.network.TitansNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Titans.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            RiderInput.ascend = RiderInput.descend = false;
            return;
        }
        boolean onDragon = player.getVehicle() instanceof BlackDragon;
        RiderInput.ascend = onDragon && mc.screen == null && mc.options.keyJump.isDown();
        RiderInput.descend = onDragon && mc.screen == null && TitansKeys.DESCEND.isDown();
        while (TitansKeys.BREATH.consumeClick()) {
            if (onDragon) TitansNetwork.sendAbility(true);
        }
        while (TitansKeys.ROAR.consumeClick()) {
            if (onDragon) TitansNetwork.sendAbility(false);
        }
    }
}
