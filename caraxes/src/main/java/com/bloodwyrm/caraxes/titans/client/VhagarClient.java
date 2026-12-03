package com.bloodwyrm.caraxes.titans.client;

import com.bloodwyrm.caraxes.client.render.VhagarFlameParticle;
import com.bloodwyrm.caraxes.client.render.VhagarRenderer;
import com.bloodwyrm.caraxes.titans.VhagarDragon;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD,
    value = {Dist.CLIENT}
)
public final class VhagarClient {
    private VhagarClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer(VhagarDragon.VHAGAR, VhagarRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(VhagarDragon.VHAGAR_FLAME, VhagarFlameParticle.Provider::new);
    }
}
