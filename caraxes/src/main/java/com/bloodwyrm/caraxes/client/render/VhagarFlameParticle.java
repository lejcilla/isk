package com.bloodwyrm.caraxes.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

/** Vhagar's flame: larger, longer-lived billows in an orange-gold ramp. */
public class VhagarFlameParticle extends TintedFlameParticle {
    protected VhagarFlameParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz, sprites, TintedFlameParticle.VHAGAR);
        this.startSize *= 1.9F;
        this.endSize *= 2.1F;
        this.quadSize = this.startSize;
        this.lifetime += 6 + this.random.nextInt(8);
        this.gravity = -0.02F;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new VhagarFlameParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
