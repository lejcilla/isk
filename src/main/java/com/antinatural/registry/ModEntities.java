package com.antinatural.registry;

import com.antinatural.AntiNatural;
import com.antinatural.entity.Direwolf;
import com.antinatural.entity.DragonEgg;
import com.antinatural.entity.DragonFireBreath;
import com.antinatural.entity.Incubator;
import com.antinatural.entity.RobustDragon;
import com.antinatural.entity.Unicorn;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = AntiNatural.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AntiNatural.MODID);

    public static final RegistryObject<EntityType<RobustDragon>> ROBUST_DRAGON = ENTITIES.register("robust_dragon",
            () -> EntityType.Builder.of(RobustDragon::new, MobCategory.CREATURE).sized(1.6f, 1.5f).fireImmune()
                    .clientTrackingRange(16).build("robust_dragon"));
    public static final RegistryObject<EntityType<DragonEgg>> ROBUST_DRAGON_EGG = ENTITIES.register("robust_dragon_egg",
            () -> EntityType.Builder.of(DragonEgg::new, MobCategory.MISC).sized(0.6f, 0.9f).clientTrackingRange(10)
                    .build("robust_dragon_egg"));
    public static final RegistryObject<EntityType<Incubator>> INCUBATOR = ENTITIES.register("incubator",
            () -> EntityType.Builder.of(Incubator::new, MobCategory.MISC).sized(1.0f, 1.2f).fireImmune().clientTrackingRange(10)
                    .build("incubator"));
    public static final RegistryObject<EntityType<DragonFireBreath>> DRAGON_FIRE_BREATH = ENTITIES.register("dragon_fire_breath",
            () -> EntityType.Builder.<DragonFireBreath>of(DragonFireBreath::new, MobCategory.MISC).sized(0.5f, 0.5f).fireImmune()
                    .clientTrackingRange(8).updateInterval(2).build("dragon_fire_breath"));
    public static final RegistryObject<EntityType<Direwolf>> DIREWOLF = ENTITIES.register("direwolf",
            () -> EntityType.Builder.of(Direwolf::new, MobCategory.CREATURE).sized(1.0f, 1.2f).clientTrackingRange(10)
                    .build("direwolf"));
    public static final RegistryObject<EntityType<Unicorn>> UNICORN = ENTITIES.register("unicorn",
            () -> EntityType.Builder.of(Unicorn::new, MobCategory.CREATURE).sized(1.4f, 1.6f).clientTrackingRange(10)
                    .build("unicorn"));

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ROBUST_DRAGON.get(), RobustDragon.createAttributes().build());
        event.put(ROBUST_DRAGON_EGG.get(), DragonEgg.createAttributes().build());
        event.put(INCUBATOR.get(), Incubator.createAttributes().build());
        event.put(DIREWOLF.get(), Direwolf.createAttributes().build());
        event.put(UNICORN.get(), Unicorn.createAttributes().build());
    }

    @SubscribeEvent
    public static void spawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(DIREWOLF.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(UNICORN.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
