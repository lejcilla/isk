package com.bloodwyrm.caraxes.extra.client;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.render.CaraxesRenderer;
import com.bloodwyrm.caraxes.client.render.TintedFlameParticle;
import com.bloodwyrm.caraxes.extra.ExtraDragons;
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
public final class ExtraDragonsClient {
    private ExtraDragonsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers var0) {
        var0.registerEntityRenderer(ExtraDragons.SYRAX, var0x -> new CaraxesRenderer(var0x, DragonProfile.SYRAX));
        var0.registerEntityRenderer(ExtraDragons.DROGON, var0x -> new CaraxesRenderer(var0x, DragonProfile.DROGON));
        var0.registerEntityRenderer(ExtraDragons.RHAEGAL, var0x -> new CaraxesRenderer(var0x, DragonProfile.RHAEGAL));
        var0.registerEntityRenderer(ExtraDragons.VISERION, var0x -> new CaraxesRenderer(var0x, DragonProfile.VISERION));
        var0.registerEntityRenderer(ExtraDragons.DREAMFYRE, var0x -> new CaraxesRenderer(var0x, DragonProfile.DREAMFYRE));
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent var0) {
        var0.registerSpriteSet(ExtraDragons.DROGON_FLAME, var0x -> new TintedFlameParticle.Provider(var0x, TintedFlameParticle.DROGON));
        var0.registerSpriteSet(ExtraDragons.RHAEGAL_FLAME, var0x -> new TintedFlameParticle.Provider(var0x, TintedFlameParticle.RHAEGAL));
        var0.registerSpriteSet(ExtraDragons.VISERION_FLAME, var0x -> new TintedFlameParticle.Provider(var0x, TintedFlameParticle.VISERION));
    }
}
