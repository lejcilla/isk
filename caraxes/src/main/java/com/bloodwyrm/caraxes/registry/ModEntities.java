package com.bloodwyrm.caraxes.registry;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
   public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "caraxes");
   public static final RegistryObject<EntityType<CaraxesEntity>> CARAXES = ENTITY_TYPES.register(
      "caraxes", () -> Builder.of(CaraxesEntity::new, MobCategory.CREATURE).sized(3.5F, 3.9F).clientTrackingRange(16).fireImmune().build("caraxes:caraxes")
   );

   private ModEntities() {
   }
}
