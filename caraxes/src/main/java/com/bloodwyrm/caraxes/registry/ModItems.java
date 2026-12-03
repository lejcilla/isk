package com.bloodwyrm.caraxes.registry;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "caraxes");
    public static final RegistryObject<Item> CARAXES_SPAWN_EGG = ITEMS.register(
        "caraxes_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.CARAXES, 8000018, 1836550, new Properties())
    );

    private ModItems() {
    }
}
