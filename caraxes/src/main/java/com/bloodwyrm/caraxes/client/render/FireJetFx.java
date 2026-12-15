package com.bloodwyrm.caraxes.client.render;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;

/** Client side of the fire jet: spawns flames that fly straight to the impact and splash there. */
public final class FireJetFx {
    private FireJetFx() {
    }

    /**
     * One flame of the jet.
     *
     * @param flight ticks until it reaches the impact point (0: it splashes right away)
     * @param normal the face the jet lands on, or null in the open or on a creature
     * @param scale  size of the splash
     */
    public static void flame(
        ParticleOptions type, double x, double y, double z, double vx, double vy, double vz, double flight, @Nullable Vec3 normal, float scale
    ) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, vx, vy, vz);
        if (p instanceof DragonFlameParticle flame) {
            flame.jet(flight, normal, scale);
        }
    }
}
