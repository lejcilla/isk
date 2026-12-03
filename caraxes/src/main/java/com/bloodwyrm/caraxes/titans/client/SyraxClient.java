package com.bloodwyrm.caraxes.titans.client;

import com.bloodwyrm.caraxes.client.render.SyraxRenderer;
import com.bloodwyrm.caraxes.extra.ExtraDragons;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD,
    value = {Dist.CLIENT}
)
public final class SyraxClient {
    private SyraxClient() {
    }

    @SubscribeEvent(
        priority = EventPriority.LOWEST
    )
    public static void registerRenderers(RegisterRenderers event) {
        if (ExtraDragons.SYRAX != null) {
            event.registerEntityRenderer(ExtraDragons.SYRAX, SyraxRenderer::new);
        }
    }
}
