package com.antinatural.client;

import com.antinatural.AntiNatural;
import com.antinatural.entity.AbilityMount;
import com.antinatural.entity.RobustDragon;
import com.antinatural.item.SkillItem;
import com.antinatural.network.ModNetwork;
import com.antinatural.util.RiderInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AntiNatural.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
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
        boolean onDragon = player.getVehicle() instanceof RobustDragon;
        RiderInput.ascend = onDragon && mc.screen == null && mc.options.keyJump.isDown();
        RiderInput.descend = onDragon && mc.screen == null && ModKeys.DESCEND.isDown();
        boolean mounted = player.getVehicle() instanceof AbilityMount;
        while (ModKeys.PRIMARY.consumeClick()) {
            if (mounted) ModNetwork.sendAbility(SkillItem.Skill.PRIMARY);
        }
        while (ModKeys.SECONDARY.consumeClick()) {
            if (mounted) ModNetwork.sendAbility(SkillItem.Skill.SECONDARY);
        }
    }
}
