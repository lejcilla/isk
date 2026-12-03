package com.bloodwyrm.caraxes.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public class DragonFlameParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float startSize;
    private final float endSize;
    private final float spin;

    protected DragonFlameParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, 0.0, 0.0, 0.0);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.friction = 0.95F;
        this.gravity = -0.015F;
        this.hasPhysics = true;
        this.lifetime = 20 + this.random.nextInt(12);
        this.startSize = 0.35F + this.random.nextFloat() * 0.25F;
        this.endSize = 2.2F + this.random.nextFloat() * 1.6F;
        this.quadSize = this.startSize;
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.25F;
        this.setSpriteFromAge(sprites);
        this.updateColor(0.0F);
    }

    private void updateColor(float t) {
        float r;
        float g;
        float b;
        if (t < 0.15F) {
            float k = t / 0.15F;
            r = 1.0F;
            g = Mth.lerp(k, 0.95F, 0.75F);
            b = Mth.lerp(k, 0.7F, 0.2F);
        } else if (t < 0.55F) {
            float k = (t - 0.15F) / 0.4F;
            r = 1.0F;
            g = Mth.lerp(k, 0.75F, 0.35F);
            b = Mth.lerp(k, 0.2F, 0.05F);
        } else {
            float k = (t - 0.55F) / 0.45F;
            r = Mth.lerp(k, 1.0F, 0.35F);
            g = Mth.lerp(k, 0.35F, 0.08F);
            b = Mth.lerp(k, 0.05F, 0.03F);
        }

        this.setColor(r, g, b);
        this.alpha = t < 0.7F ? 0.95F : Mth.lerp((t - 0.7F) / 0.3F, 0.95F, 0.0F);
    }

    public void tick() {
        super.tick();
        if (!this.removed) {
            float t = (float)this.age / (float)this.lifetime;
            this.oRoll = this.roll;
            this.roll = this.roll + this.spin;
            this.quadSize = Mth.lerp((float)Math.sqrt((double)t), this.startSize, this.endSize);
            this.updateColor(t);
            this.setSpriteFromAge(this.sprites);
            if (this.onGround) {
                this.xd *= 1.3;
                this.zd *= 1.3;
            }
        }
    }

    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    protected int getLightColor(float partialTick) {
        return 15728880;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new DragonFlameParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
