package com.titans.client;

import com.titans.Titans;
import com.titans.registry.TitansEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Titans.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TitansEntities.BLACK_DRAGON.get(), BlackDragonRenderer::new);
        event.registerEntityRenderer(TitansEntities.DRAGON_FIRE_BREATH.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(TitansKeys.BREATH);
        event.register(TitansKeys.ROAR);
        event.register(TitansKeys.DESCEND);
    }
}
