package com.antinatural.registry;

import com.antinatural.AntiNatural;
import com.antinatural.worldgen.DragonNestFeature;
import com.antinatural.worldgen.WeirwoodTreeFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, AntiNatural.MODID);

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> WEIRWOOD_TREE = FEATURES.register("weirwood_tree",
            () -> new WeirwoodTreeFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> WILD_DRAGON_NEST = FEATURES.register("wild_dragon_nest",
            () -> new DragonNestFeature(NoneFeatureConfiguration.CODEC));
}
