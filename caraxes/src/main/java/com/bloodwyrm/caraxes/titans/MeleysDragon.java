package com.bloodwyrm.caraxes.titans;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.extra.ExtraDragons;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.RegisterEvent;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD
)
public final class MeleysDragon {
    private static final int EGG_BASE = 10688028;
    private static final int EGG_SPOTS = 13666885;
    public static EntityType<CaraxesEntity> MELEYS;
    public static Item MELEYS_SPAWN_EGG;

    private MeleysDragon() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(
            Registries.ENTITY_TYPE,
            helper -> {
                MELEYS = Builder.of(CaraxesEntity::new, MobCategory.CREATURE)
                    .sized(DragonSizes.hitboxWidth("meleys"), DragonSizes.hitboxHeight("meleys"))
                    .clientTrackingRange(16)
                    .fireImmune()
                    .build("caraxes:meleys");
                helper.register(ExtraDragons.id("meleys"), MELEYS);
            }
        );
        event.register(Registries.ITEM, helper -> {
            MELEYS_SPAWN_EGG = new ForgeSpawnEggItem(() -> MELEYS, 10688028, 13666885, new Properties());
            helper.register(ExtraDragons.id("meleys_spawn_egg"), MELEYS_SPAWN_EGG);
        });
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(MELEYS, CaraxesEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(MELEYS_SPAWN_EGG);
        }
    }
}
