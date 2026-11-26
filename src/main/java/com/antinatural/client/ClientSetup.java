package com.antinatural.client;

import com.antinatural.AntiNatural;
import com.antinatural.client.render.DirewolfRenderer;
import com.antinatural.client.render.DragonEggRenderer;
import com.antinatural.client.render.IncubatorRenderer;
import com.antinatural.client.render.RobustDragonRenderer;
import com.antinatural.client.render.UnicornRenderer;
import com.antinatural.registry.ModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AntiNatural.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ROBUST_DRAGON.get(), RobustDragonRenderer::new);
        event.registerEntityRenderer(ModEntities.ROBUST_DRAGON_EGG.get(), DragonEggRenderer::new);
        event.registerEntityRenderer(ModEntities.INCUBATOR.get(), IncubatorRenderer::new);
        event.registerEntityRenderer(ModEntities.DIREWOLF.get(), DirewolfRenderer::new);
        event.registerEntityRenderer(ModEntities.UNICORN.get(), UnicornRenderer::new);
        event.registerEntityRenderer(ModEntities.DRAGON_FIRE_BREATH.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(ModKeys.PRIMARY);
        event.register(ModKeys.SECONDARY);
        event.register(ModKeys.DESCEND);
    }
}
