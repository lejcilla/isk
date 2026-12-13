package com.bloodwyrm.caraxes.client.render;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

public class TintedFlameParticle extends DragonFlameParticle {
    public static final TintedFlameParticle.Style DROGON = new TintedFlameParticle.Style(
        new float[][]{
            {0.0F, 1.0F, 0.42F, 0.2F}, {0.12F, 0.95F, 0.16F, 0.07F}, {0.35F, 0.55F, 0.06F, 0.04F}, {0.65F, 0.16F, 0.03F, 0.03F}, {1.0F, 0.05F, 0.04F, 0.04F}
        }
    );
    public static final TintedFlameParticle.Style RHAEGAL = new TintedFlameParticle.Style(
        new float[][]{
            {0.0F, 1.0F, 0.92F, 0.55F},
            {0.15F, 1.0F, 0.66F, 0.18F},
            {0.4F, 1.0F, 0.5F, 0.1F},
            {0.65F, 0.62F, 0.62F, 0.1F},
            {0.85F, 0.3F, 0.52F, 0.08F},
            {1.0F, 0.12F, 0.26F, 0.05F}
        }
    );
    public static final TintedFlameParticle.Style VISERION = new TintedFlameParticle.Style(
        new float[][]{{0.0F, 1.0F, 0.97F, 0.78F}, {0.15F, 1.0F, 0.9F, 0.55F}, {0.4F, 1.0F, 0.8F, 0.4F}, {0.7F, 1.0F, 0.66F, 0.3F}, {1.0F, 0.55F, 0.32F, 0.14F}}
    );
    /** Vhagar: a massive white-gold core that burns out through gold and deep orange into dark embers. */
    public static final TintedFlameParticle.Style VHAGAR = new TintedFlameParticle.Style(
        new float[][]{
            {0.0F, 1.0F, 0.97F, 0.8F},
            {0.1F, 1.0F, 0.86F, 0.4F},
            {0.3F, 1.0F, 0.64F, 0.13F},
            {0.55F, 0.98F, 0.42F, 0.06F},
            {0.8F, 0.62F, 0.19F, 0.04F},
            {1.0F, 0.2F, 0.08F, 0.04F}
        }
    );
    /**
     * The Cannibal: a white-green core that burns out through vivid emerald and poison green into black-green smoke.
     * Each entry: age (0..1), red, green, blue.
     */
    public static final TintedFlameParticle.Style CANNIBAL = new TintedFlameParticle.Style(
        new float[][]{
            {0.0F, 0.86F, 1.0F, 0.74F},
            {0.1F, 0.52F, 1.0F, 0.36F},
            {0.3F, 0.2F, 0.96F, 0.16F},
            {0.55F, 0.08F, 0.72F, 0.1F},
            {0.8F, 0.04F, 0.36F, 0.06F},
            {1.0F, 0.03F, 0.12F, 0.04F}
        }
    );
    /**
     * Sunfyre: golden flames. A white-gold core that stays yellow-gold much longer than ordinary fire, then burns out
     * through deep gold and bronze into dark smoke, with almost none of the usual red.
     */
    public static final TintedFlameParticle.Style SUNFYRE = new TintedFlameParticle.Style(
        new float[][]{
            {0.0F, 1.0F, 0.98F, 0.82F},
            {0.12F, 1.0F, 0.92F, 0.5F},
            {0.32F, 1.0F, 0.8F, 0.22F},
            {0.56F, 0.96F, 0.64F, 0.1F},
            {0.8F, 0.6F, 0.4F, 0.07F},
            {1.0F, 0.22F, 0.16F, 0.06F}
        }
    );
    private final float[][] ramp;
    private final float brightness;

    protected TintedFlameParticle(
        ClientLevel var1, double var2, double var4, double var6, double var8, double var10, double var12, SpriteSet var14, TintedFlameParticle.Style var15
    ) {
        super(var1, var2, var4, var6, var8, var10, var12, var14);
        this.ramp = var15.ramp;
        this.brightness = 0.94F + ThreadLocalRandom.current().nextFloat() * 0.06F;
        this.tint(0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            this.tint(this.lifetime > 0 ? (float)this.age / (float)this.lifetime : 1.0F);
        }
    }

    private void tint(float var1) {
        float[][] var2 = this.ramp;
        float var3 = var2[var2.length - 1][1];
        float var4 = var2[var2.length - 1][2];
        float var5 = var2[var2.length - 1][3];
        if (var1 <= var2[0][0]) {
            var3 = var2[0][1];
            var4 = var2[0][2];
            var5 = var2[0][3];
        } else {
            for (int var6 = 1; var6 < var2.length; var6++) {
                if (var1 <= var2[var6][0]) {
                    float var7 = (var1 - var2[var6 - 1][0]) / Math.max(1.0E-4F, var2[var6][0] - var2[var6 - 1][0]);
                    var7 = var7 * var7 * (3.0F - 2.0F * var7);
                    var3 = var2[var6 - 1][1] + (var2[var6][1] - var2[var6 - 1][1]) * var7;
                    var4 = var2[var6 - 1][2] + (var2[var6][2] - var2[var6 - 1][2]) * var7;
                    var5 = var2[var6 - 1][3] + (var2[var6][3] - var2[var6 - 1][3]) * var7;
                    break;
                }
            }
        }

        this.setColor(var3 * this.brightness, var4 * this.brightness, var5 * this.brightness);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final TintedFlameParticle.Style style;

        public Provider(SpriteSet var1, TintedFlameParticle.Style var2) {
            this.sprites = var1;
            this.style = var2;
        }

        public Particle createParticle(SimpleParticleType var1, ClientLevel var2, double var3, double var5, double var7, double var9, double var11, double var13) {
            return new TintedFlameParticle(var2, var3, var5, var7, var9, var11, var13, this.sprites, this.style);
        }
    }

    public static final class Style {
        final float[][] ramp;

        Style(float[][] var1) {
            this.ramp = var1;
        }
    }
}
