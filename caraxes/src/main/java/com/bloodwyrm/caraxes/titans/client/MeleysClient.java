package com.bloodwyrm.caraxes.titans.client;

import com.bloodwyrm.caraxes.client.render.MeleysRenderer;
import com.bloodwyrm.caraxes.titans.MeleysDragon;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD,
    value = {Dist.CLIENT}
)
public final class MeleysClient {
    private MeleysClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer(MeleysDragon.MELEYS, MeleysRenderer::new);
    }
}
