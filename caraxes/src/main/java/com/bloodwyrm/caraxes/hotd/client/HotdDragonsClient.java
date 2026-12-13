package com.bloodwyrm.caraxes.hotd.client;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.render.CaraxesRenderer;
import com.bloodwyrm.caraxes.client.render.TintedFlameParticle;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.hotd.HotdDragons;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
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
public final class HotdDragonsClient {
    private HotdDragonsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers event) {
        for (Map.Entry<String, EntityType<CaraxesEntity>> e : HotdDragons.TYPES.entrySet()) {
            DragonProfile profile = DragonProfile.byName(e.getKey());
            if (profile != null) {
                event.registerEntityRenderer(e.getValue(), context -> new CaraxesRenderer(context, profile));
            }
        }
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(HotdDragons.CANNIBAL_FLAME, sprites -> new TintedFlameParticle.Provider(sprites, TintedFlameParticle.CANNIBAL));
        event.registerSpriteSet(HotdDragons.SUNFYRE_FLAME, sprites -> new TintedFlameParticle.Provider(sprites, TintedFlameParticle.SUNFYRE));
    }
}
