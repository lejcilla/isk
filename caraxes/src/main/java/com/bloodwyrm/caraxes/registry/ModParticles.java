package com.bloodwyrm.caraxes.registry;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, "caraxes");
    public static final RegistryObject<SimpleParticleType> DRAGON_FLAME = PARTICLES.register("dragon_flame", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
