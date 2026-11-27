package com.titans;

import com.titans.client.CameraConfig;
import com.titans.network.TitansNetwork;
import com.titans.registry.TitansEntities;
import com.titans.registry.TitansItems;
import com.titans.registry.TitansSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Titans.MODID)
public class Titans {
    public static final String MODID = "titans";

    public Titans() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        TitansEntities.ENTITIES.register(bus);
        TitansItems.ITEMS.register(bus);
        TitansSounds.SOUNDS.register(bus);
        bus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CameraConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.titans.client.ClientInit::init);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(TitansNetwork::register);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
