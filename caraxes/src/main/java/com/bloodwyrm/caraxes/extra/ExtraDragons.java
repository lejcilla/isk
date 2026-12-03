package com.bloodwyrm.caraxes.extra;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.ForgeRegistries.Keys;
import net.minecraftforge.registries.MissingMappingsEvent.Mapping;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD
)
public final class ExtraDragons {
    public static final String MOD_ID = "caraxes";
    public static EntityType<CaraxesEntity> SYRAX;
    public static EntityType<CaraxesEntity> DROGON;
    public static EntityType<CaraxesEntity> RHAEGAL;
    public static EntityType<CaraxesEntity> VISERION;
    public static EntityType<CaraxesEntity> DREAMFYRE;
    public static Item SYRAX_SPAWN_EGG;
    public static Item DROGON_SPAWN_EGG;
    public static Item RHAEGAL_SPAWN_EGG;
    public static Item VISERION_SPAWN_EGG;
    public static Item DREAMFYRE_SPAWN_EGG;
    public static SimpleParticleType DROGON_FLAME;
    public static SimpleParticleType RHAEGAL_FLAME;
    public static SimpleParticleType VISERION_FLAME;

    private ExtraDragons() {
    }

    public static ResourceLocation id(String var0) {
        return new ResourceLocation("caraxes", var0);
    }

    private static EntityType<CaraxesEntity> dragonType(String var0) {
        return Builder.of(CaraxesEntity::new, MobCategory.CREATURE)
            .sized(DragonSizes.hitboxWidth(var0), DragonSizes.hitboxHeight(var0))
            .clientTrackingRange(16)
            .fireImmune()
            .build("caraxes:" + var0);
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent var0) {
        var0.register(Registries.ENTITY_TYPE, var0x -> {
            SYRAX = dragonType("syrax");
            DROGON = dragonType("drogon");
            RHAEGAL = dragonType("rhaegal");
            VISERION = dragonType("viserion");
            DREAMFYRE = dragonType("dreamfyre");
            var0x.register(id("syrax"), SYRAX);
            var0x.register(id("drogon"), DROGON);
            var0x.register(id("rhaegal"), RHAEGAL);
            var0x.register(id("viserion"), VISERION);
            var0x.register(id("dreamfyre"), DREAMFYRE);
        });
        var0.register(Registries.ITEM, var0x -> {
            SYRAX_SPAWN_EGG = new ForgeSpawnEggItem(() -> SYRAX, 14267466, 8018462, new Properties());
            DROGON_SPAWN_EGG = new ForgeSpawnEggItem(() -> DROGON, 9311252, 1447446, new Properties());
            RHAEGAL_SPAWN_EGG = new ForgeSpawnEggItem(() -> RHAEGAL, 3103276, 13216074, new Properties());
            VISERION_SPAWN_EGG = new ForgeSpawnEggItem(() -> VISERION, 15590086, 13804090, new Properties());
            DREAMFYRE_SPAWN_EGG = new ForgeSpawnEggItem(() -> DREAMFYRE, 11062752, 15133424, new Properties());
            var0x.register(id("syrax_spawn_egg"), SYRAX_SPAWN_EGG);
            var0x.register(id("drogon_spawn_egg"), DROGON_SPAWN_EGG);
            var0x.register(id("rhaegal_spawn_egg"), RHAEGAL_SPAWN_EGG);
            var0x.register(id("viserion_spawn_egg"), VISERION_SPAWN_EGG);
            var0x.register(id("dreamfyre_spawn_egg"), DREAMFYRE_SPAWN_EGG);
        });
        var0.register(Keys.PARTICLE_TYPES, var0x -> {
            DROGON_FLAME = new SimpleParticleType(true);
            RHAEGAL_FLAME = new SimpleParticleType(true);
            VISERION_FLAME = new SimpleParticleType(true);
            var0x.register(id("drogon_flame"), DROGON_FLAME);
            var0x.register(id("rhaegal_flame"), RHAEGAL_FLAME);
            var0x.register(id("viserion_flame"), VISERION_FLAME);
        });
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent var0) {
        var0.put(SYRAX, CaraxesEntity.createAttributes().build());
        var0.put(DROGON, CaraxesEntity.createAttributes().build());
        var0.put(RHAEGAL, CaraxesEntity.createAttributes().build());
        var0.put(VISERION, CaraxesEntity.createAttributes().build());
        var0.put(DREAMFYRE, CaraxesEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void onCreativeTabs(BuildCreativeModeTabContentsEvent var0) {
        if (var0.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            var0.accept(SYRAX_SPAWN_EGG);
            var0.accept(DROGON_SPAWN_EGG);
            var0.accept(RHAEGAL_SPAWN_EGG);
            var0.accept(VISERION_SPAWN_EGG);
            var0.accept(DREAMFYRE_SPAWN_EGG);
        }
    }

    @EventBusSubscriber(
        modid = "caraxes",
        bus = Bus.FORGE
    )
    public static final class Renames {
        private Renames() {
        }

        @SubscribeEvent
        public static void onMissingMappings(MissingMappingsEvent var0) {
            for (Mapping var2 : var0.getMappings(Keys.ENTITY_TYPES, "caraxes")) {
                if (var2.getKey().getPath().equals("robust_dragon")) {
                    var2.remap(ExtraDragons.DROGON);
                }
            }

            for (Mapping var4 : var0.getMappings(Keys.ITEMS, "caraxes")) {
                if (var4.getKey().getPath().equals("robust_dragon_spawn_egg")) {
                    var4.remap(ExtraDragons.DROGON_SPAWN_EGG);
                }
            }
        }
    }
}
