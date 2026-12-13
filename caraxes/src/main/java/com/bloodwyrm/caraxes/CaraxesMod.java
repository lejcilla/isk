package com.bloodwyrm.caraxes;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.dev.DevTests;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.DragonReactions;
import com.bloodwyrm.caraxes.network.CaraxesNetwork;
import com.bloodwyrm.caraxes.registry.ModEntities;
import com.bloodwyrm.caraxes.registry.ModItems;
import com.bloodwyrm.caraxes.registry.ModParticles;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod("caraxes")
public final class CaraxesMod {
    public static final String MOD_ID = "caraxes";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CaraxesMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITY_TYPES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        modBus.addListener(this::onAttributes);
        modBus.addListener(this::onCreativeTabs);
        CaraxesNetwork.register();
        ModLoadingContext.get().registerConfig(Type.COMMON, CaraxesConfig.SPEC);
        DragonReactions.init();
        DevTests.init();
    }

    private void onAttributes(EntityAttributeCreationEvent event) {
        event.put((EntityType)ModEntities.CARAXES.get(), CaraxesEntity.createAttributes().build());
    }

    private void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.CARAXES_SPAWN_EGG);
        }
    }
}
