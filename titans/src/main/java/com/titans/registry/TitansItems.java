package com.titans.registry;

import com.titans.Titans;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Titans.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TitansItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Titans.MODID);

    public static final RegistryObject<Item> BLACK_DRAGON_SPAWN_EGG = ITEMS.register("black_dragon_spawn_egg",
            () -> new ForgeSpawnEggItem(TitansEntities.BLACK_DRAGON, 0x101010, 0x4a4a4a, new Item.Properties()));

    private TitansItems() {}

    @SubscribeEvent
    public static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(BLACK_DRAGON_SPAWN_EGG);
    }
}
