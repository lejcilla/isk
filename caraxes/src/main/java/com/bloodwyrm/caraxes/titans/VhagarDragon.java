package com.bloodwyrm.caraxes.titans;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.VhagarEntity;
import com.bloodwyrm.caraxes.extra.ExtraDragons;
import net.minecraft.core.particles.SimpleParticleType;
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
public final class VhagarDragon {
    private static final int EGG_BASE = 0x3A4628;
    private static final int EGG_SPOTS = 0xB9A77C;
    public static EntityType<CaraxesEntity> VHAGAR;
    public static Item VHAGAR_SPAWN_EGG;
    public static SimpleParticleType VHAGAR_FLAME;

    private VhagarDragon() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(
            Registries.ENTITY_TYPE,
            helper -> {
                VHAGAR = Builder.<CaraxesEntity>of(VhagarEntity::new, MobCategory.CREATURE)
                    .sized(DragonSizes.hitboxWidth("vhagar"), DragonSizes.hitboxHeight("vhagar"))
                    .clientTrackingRange(24)
                    .fireImmune()
                    .build("caraxes:vhagar");
                helper.register(ExtraDragons.id("vhagar"), VHAGAR);
            }
        );
        event.register(Registries.ITEM, helper -> {
            VHAGAR_SPAWN_EGG = new ForgeSpawnEggItem(() -> VHAGAR, EGG_BASE, EGG_SPOTS, new Properties());
            helper.register(ExtraDragons.id("vhagar_spawn_egg"), VHAGAR_SPAWN_EGG);
        });
        event.register(Registries.PARTICLE_TYPE, helper -> {
            VHAGAR_FLAME = new SimpleParticleType(true);
            helper.register(ExtraDragons.id("vhagar_flame"), VHAGAR_FLAME);
        });
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(VHAGAR, VhagarEntity.createVhagarAttributes().build());
    }

    @SubscribeEvent
    public static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(VHAGAR_SPAWN_EGG);
        }
    }
}
