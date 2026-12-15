package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.client.render.CaraxesRenderer;
import com.bloodwyrm.caraxes.client.render.DragonFlameParticle;
import com.bloodwyrm.caraxes.client.render.WaterParticles;
import com.bloodwyrm.caraxes.registry.ModEntities;
import com.bloodwyrm.caraxes.registry.ModParticles;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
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
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer((EntityType)ModEntities.CARAXES.get(), CaraxesRenderer::new);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(CaraxesKeys.DESCEND);
        event.register(CaraxesKeys.FIRE);
        event.register(CaraxesKeys.FREE_CAMERA);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet((ParticleType)ModParticles.DRAGON_FLAME.get(), DragonFlameParticle.Provider::new);
        event.registerSpriteSet(ModParticles.WATER_RIPPLE.get(), WaterParticles.Ripple.Provider::new);
        event.registerSpriteSet(ModParticles.WATER_FOAM.get(), WaterParticles.Foam.Provider::new);
        event.registerSpriteSet(ModParticles.WATER_MIST.get(), WaterParticles.Mist.Provider::new);
        event.registerSpriteSet(ModParticles.WATER_DROPLET.get(), WaterParticles.Droplet.Provider::new);
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new CaraxesAssets());
    }
}
