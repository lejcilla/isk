package com.titans.registry;

import com.titans.Titans;
import com.titans.entity.BlackDragon;
import com.titans.entity.DragonFireBreath;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Titans.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TitansEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Titans.MODID);

    public static final RegistryObject<EntityType<BlackDragon>> BLACK_DRAGON = ENTITIES.register("black_dragon",
            () -> EntityType.Builder.of(BlackDragon::new, MobCategory.CREATURE).sized(BlackDragon.WIDTH, BlackDragon.HEIGHT)
                    .fireImmune().clientTrackingRange(16).build("black_dragon"));
    public static final RegistryObject<EntityType<DragonFireBreath>> DRAGON_FIRE_BREATH = ENTITIES.register("dragon_fire_breath",
            () -> EntityType.Builder.<DragonFireBreath>of(DragonFireBreath::new, MobCategory.MISC).sized(0.5f, 0.5f).fireImmune()
                    .clientTrackingRange(8).updateInterval(2).build("dragon_fire_breath"));

    private TitansEntities() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(BLACK_DRAGON.get(), BlackDragon.createAttributes().build());
    }
}
