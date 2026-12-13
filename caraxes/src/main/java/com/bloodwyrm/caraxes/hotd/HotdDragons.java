package com.bloodwyrm.caraxes.hotd;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.extra.ExtraDragons;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.RegisterEvent;

/** Registers the House of the Dragon and Conquest dragons (models and skins from Fire & Steel Dragons). */
@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD
)
public final class HotdDragons {
    public static final List<HotdDragon> ALL = List.of(
        new HotdDragon("arrax", 12496568, 9867192, 0.86F, 0.7, 0.48, 0.7),
        new HotdDragon("seasmoke", 10001578, 8160669, 1.11F, 1.06, 0.69, 1.01),
        new HotdDragon("vermax", 9265718, 6710605, 0.93F, 0.79, 0.53, 0.78),
        new HotdDragon("sunfyre", 13281689, 11370860, 1.11F, 1.05, 0.71, 1.04),
        new HotdDragon("moondancer", 7968124, 8813703, 0.82F, 0.64, 0.41, 0.61),
        new HotdDragon("tessarion", 10064026, 6639228, 1.01F, 0.91, 0.57, 0.87),
        new HotdDragon("vermithor", 8537914, 6309172, 1.68F, 2.13, 1.35, 2.04),
        new HotdDragon("silverwing", 5527406, 4342614, 1.53F, 1.8, 1.17, 1.72),
        new HotdDragon("sheepstealer", 3022870, 15254076, 1.64F, 1.63, 1.07, 1.61),
        new HotdDragon("grey_ghost", 10133967, 8686512, 1.08F, 1.01, 0.66, 1.0),
        // the Cannibal: second largest dragon of the Dance after Vhagar, bigger than Vermithor (see DragonProfile.CANNIBAL)
        new HotdDragon("cannibal", 1315860, 3463736, 1.85F, 2.53, 1.64, 2.41),
        new HotdDragon("tyraxes", 2893883, 5918589, 0.86F, 0.69, 0.44, 0.66),
        new HotdDragon("morning", 12676989, 11624051, 0.69F, 0.48, 0.3, 0.46),
        new HotdDragon("stormcloud", 8491434, 4343412, 0.78F, 0.59, 0.37, 0.56),
        new HotdDragon("shrykos", 10334883, 8166806, 0.82F, 0.64, 0.4, 0.61),
        new HotdDragon("morghul", 2960208, 3354966, 0.82F, 0.64, 0.41, 0.61),
        new HotdDragon("balerion", 3019542, 525829, 2.2F, 4.24, 2.75, 4.05),
        new HotdDragon("meraxes", 10197135, 9406854, 1.62F, 2.07, 1.31, 2.0)
    );
    private static final Map<String, HotdDragon> BY_NAME = new LinkedHashMap<>();
    public static final Map<String, EntityType<CaraxesEntity>> TYPES = new LinkedHashMap<>();
    public static final Map<String, Item> SPAWN_EGGS = new LinkedHashMap<>();
    /** The Cannibal's green fire. */
    public static SimpleParticleType CANNIBAL_FLAME;
    /** Sunfyre's golden fire. */
    public static SimpleParticleType SUNFYRE_FLAME;

    static {
        for (HotdDragon d : ALL) {
            BY_NAME.put(d.name(), d);
        }
    }

    private HotdDragons() {
    }

    /** The Cannibal's entity type, or null before registration. */
    public static EntityType<CaraxesEntity> cannibal() {
        return TYPES.get("cannibal");
    }

    public static boolean isCannibal(Object type) {
        return type != null && type == TYPES.get("cannibal");
    }

    public static boolean isSunfyre(Object type) {
        return type != null && type == TYPES.get("sunfyre");
    }

    public static HotdDragon get(String name) {
        return name == null ? null : BY_NAME.get(name);
    }

    /** The dragon name of an entity type registered here, or null. */
    public static String nameOf(Object type) {
        for (Map.Entry<String, EntityType<CaraxesEntity>> e : TYPES.entrySet()) {
            if (e.getValue() == type) {
                return e.getKey();
            }
        }

        return null;
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE, helper -> {
            for (HotdDragon d : ALL) {
                String name = d.name();
                EntityType<CaraxesEntity> type = EntityType.Builder.<CaraxesEntity>of(CaraxesEntity::new, MobCategory.CREATURE)
                    .sized(DragonSizes.hitboxWidth(name), DragonSizes.hitboxHeight(name))
                    .clientTrackingRange(16)
                    .fireImmune()
                    .build("caraxes:" + name);
                TYPES.put(name, type);
                helper.register(ExtraDragons.id(name), type);
            }
        });
        event.register(Registries.PARTICLE_TYPE, helper -> {
            CANNIBAL_FLAME = new SimpleParticleType(true);
            helper.register(ExtraDragons.id("cannibal_flame"), CANNIBAL_FLAME);
            SUNFYRE_FLAME = new SimpleParticleType(true);
            helper.register(ExtraDragons.id("sunfyre_flame"), SUNFYRE_FLAME);
        });
        event.register(Registries.ITEM, helper -> {
            for (HotdDragon d : ALL) {
                String name = d.name();
                Item egg = new ForgeSpawnEggItem(() -> TYPES.get(name), d.eggBase(), d.eggSpots(), new Item.Properties());
                SPAWN_EGGS.put(name, egg);
                helper.register(ExtraDragons.id(name + "_spawn_egg"), egg);
            }
        });
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        for (EntityType<CaraxesEntity> type : TYPES.values()) {
            event.put(type, CaraxesEntity.createAttributes().build());
        }
    }

    @SubscribeEvent
    public static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            for (Item egg : SPAWN_EGGS.values()) {
                event.accept(egg);
            }
        }
    }
}
