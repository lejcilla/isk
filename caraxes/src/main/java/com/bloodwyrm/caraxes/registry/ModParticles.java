package com.bloodwyrm.caraxes.registry;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, "caraxes");
    public static final RegistryObject<SimpleParticleType> DRAGON_FLAME = PARTICLES.register("dragon_flame", () -> new SimpleParticleType(true));
    /** The downwash of a dragon flying over water: rings spreading on the surface, foam, spray mist and droplets. */
    public static final RegistryObject<SimpleParticleType> WATER_RIPPLE = PARTICLES.register("water_ripple", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> WATER_FOAM = PARTICLES.register("water_foam", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> WATER_MIST = PARTICLES.register("water_mist", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> WATER_DROPLET = PARTICLES.register("water_droplet", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
