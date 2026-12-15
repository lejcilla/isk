package com.bloodwyrm.caraxes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * The particles of a dragon's downwash on water. Spawn them through {@link DragonWaterFx}, which sets their size and
 * life after creating them (the same way the fire jet does).
 */
public final class WaterParticles {
    private static final float FOAM_R = 0.86F;
    private static final float FOAM_G = 0.93F;
    private static final float FOAM_B = 1.0F;

    private WaterParticles() {
    }

    /** Emits one flat quad lying on the water, seen from above and from below. */
    static void flatQuad(
        VertexConsumer buf, float cx, float cy, float cz, float half, float angle, float u0, float u1, float v0, float v1,
        float r, float g, float b, float a, int light
    ) {
        float c = Mth.cos(angle) * half;
        float s = Mth.sin(angle) * half;
        // corners (-1,-1), (-1,1), (1,1), (1,-1) rotated about the up axis
        float x0 = cx - c + s;
        float z0 = cz - s - c;
        float x1 = cx - c - s;
        float z1 = cz - s + c;
        float x2 = cx + c - s;
        float z2 = cz + s + c;
        float x3 = cx + c + s;
        float z3 = cz + s - c;
        buf.vertex(x0, cy, z0).uv(u0, v0).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x1, cy, z1).uv(u0, v1).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x2, cy, z2).uv(u1, v1).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x3, cy, z3).uv(u1, v0).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x3, cy, z3).uv(u1, v0).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x2, cy, z2).uv(u1, v1).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x1, cy, z1).uv(u0, v1).color(r, g, b, a).uv2(light).endVertex();
        buf.vertex(x0, cy, z0).uv(u0, v0).color(r, g, b, a).uv2(light).endVertex();
    }

    /**
     * A ring that spreads out over the water and fades: drawn as a band of constant width around a circle (not as one
     * stretched picture), so a big ring stays a thin line instead of turning into a fat blurry halo.
     */
    public static class Ripple extends TextureSheetParticle {
        private float startRadius = 0.4F;
        private float endRadius = 4.0F;
        private float strength = 0.8F;
        private float widthScale = 1.0F;
        private final float wobble1;
        private final float wobble2;
        private final float spin;

        protected Ripple(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            this.pickSprite(sprites);
            this.hasPhysics = false;
            this.gravity = 0.0F;
            this.xd = 0.0;
            this.yd = 0.0;
            this.zd = 0.0;
            this.lifetime = 30;
            this.wobble1 = this.random.nextFloat() * (float) (Math.PI * 2);
            this.wobble2 = this.random.nextFloat() * (float) (Math.PI * 2);
            this.spin = (this.random.nextFloat() - 0.5F) * 0.02F;
            this.setColor(FOAM_R, FOAM_G, FOAM_B);
        }

        /**
         * @param from     radius it starts at
         * @param to       radius it has spread to when it is gone
         * @param life     ticks it lasts
         * @param strength how strongly it shows, 0 to 1
         */
        public Ripple ring(float from, float to, int life, float strength) {
            this.startRadius = from;
            this.endRadius = Math.max(from + 0.1F, to);
            this.lifetime = Math.max(4, life);
            this.strength = Mth.clamp(strength, 0.0F, 1.0F);
            this.widthScale = 0.8F + 0.4F * this.strength;
            return this;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
            }
        }

        @Override
        public boolean shouldCull() {
            // a big ring can be on screen while its centre is not
            return false;
        }

        @Override
        public void render(VertexConsumer buf, Camera camera, float partialTicks) {
            float t = Mth.clamp(((float)this.age + partialTicks) / (float)this.lifetime, 0.0F, 1.0F);
            float spread = 1.0F - (float)Math.pow(1.0F - t, 2.2F);
            float radius = Mth.lerp(spread, this.startRadius, this.endRadius);
            float fadeIn = Mth.clamp(((float)this.age + partialTicks) / 3.0F, 0.0F, 1.0F);
            float a = this.strength * fadeIn * (float)Math.pow(1.0F - t, 1.3F) / (1.0F + radius * 0.035F);
            if (a < 0.01F) {
                return;
            }

            float width = Mth.clamp((0.28F + 0.09F * radius) * this.widthScale, 0.25F, 2.4F);
            Vec3 cam = camera.getPosition();
            float cx = (float)(Mth.lerp((double)partialTicks, this.xo, this.x) - cam.x());
            float cy = (float)(Mth.lerp((double)partialTicks, this.yo, this.y) - cam.y());
            float cz = (float)(Mth.lerp((double)partialTicks, this.zo, this.z) - cam.z());
            int light = this.getLightColor(partialTicks);
            float u0 = this.getU0();
            float u1 = this.getU1();
            float v0 = this.getV0();
            float v1 = this.getV1();
            int segments = Mth.clamp(Math.round(10.0F + radius * 2.4F), 12, 56);
            float turn = this.spin * ((float)this.age + partialTicks);
            float prevA = 0.0F;
            float prevIn = 0.0F;
            float prevOut = 0.0F;

            for (int i = 0; i <= segments; i++) {
                float ang = (float)i / (float)segments * (float) (Math.PI * 2) + turn;
                // a slightly uneven circle, so the rings do not look stamped
                float r = radius * (1.0F + 0.035F * Mth.sin(3.0F * ang + this.wobble1) + 0.02F * Mth.sin(5.0F * ang + this.wobble2));
                float in = Math.max(0.0F, r - width * 0.5F);
                float out = r + width * 0.5F;
                if (i > 0) {
                    float ca = Mth.cos(prevA);
                    float sa = Mth.sin(prevA);
                    float cb = Mth.cos(ang);
                    float sb = Mth.sin(ang);
                    float ax = cx + ca * prevIn;
                    float az = cz + sa * prevIn;
                    float bx = cx + ca * prevOut;
                    float bz = cz + sa * prevOut;
                    float qx = cx + cb * out;
                    float qz = cz + sb * out;
                    float px = cx + cb * in;
                    float pz = cz + sb * in;
                    // top side
                    buf.vertex(ax, cy, az).uv(u0, v0).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(px, cy, pz).uv(u1, v0).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(qx, cy, qz).uv(u1, v1).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(bx, cy, bz).uv(u0, v1).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    // underside, for a camera below the surface
                    buf.vertex(bx, cy, bz).uv(u0, v1).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(qx, cy, qz).uv(u1, v1).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(px, cy, pz).uv(u1, v0).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                    buf.vertex(ax, cy, az).uv(u0, v0).color(this.rCol, this.gCol, this.bCol, a).uv2(light).endVertex();
                }

                prevA = ang;
                prevIn = in;
                prevOut = out;
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Ripple(level, x, y, z, this.sprites);
            }
        }
    }

    /** A patch of white foam lying on the water: it drifts with the push it was given, spreads and breaks up. */
    public static class Foam extends TextureSheetParticle {
        private float startSize = 1.0F;
        private float endSize = 3.0F;
        private float strength = 0.8F;
        private final float angle;
        private final float turn;

        protected Foam(ClientLevel level, double x, double y, double z, double vx, double vz, SpriteSet sprites) {
            super(level, x, y, z);
            this.pickSprite(sprites);
            this.hasPhysics = false;
            this.gravity = 0.0F;
            this.friction = 0.9F;
            this.xd = vx;
            this.yd = 0.0;
            this.zd = vz;
            this.lifetime = 40;
            this.angle = this.random.nextFloat() * (float) (Math.PI * 2);
            this.turn = (this.random.nextFloat() - 0.5F) * 0.03F;
            this.setColor(0.95F, 0.98F, 1.0F);
        }

        public Foam patch(float from, float to, int life, float strength) {
            this.startSize = from;
            this.endSize = to;
            this.lifetime = Math.max(4, life);
            this.strength = Mth.clamp(strength, 0.0F, 1.0F);
            return this;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }

            this.x += this.xd;
            this.z += this.zd;
            this.xd *= (double)this.friction;
            this.zd *= (double)this.friction;
        }

        @Override
        public boolean shouldCull() {
            return false;
        }

        @Override
        public void render(VertexConsumer buf, Camera camera, float partialTicks) {
            float t = Mth.clamp(((float)this.age + partialTicks) / (float)this.lifetime, 0.0F, 1.0F);
            float size = Mth.lerp(1.0F - (1.0F - t) * (1.0F - t), this.startSize, this.endSize);
            float fadeIn = Mth.clamp(((float)this.age + partialTicks) / 2.0F, 0.0F, 1.0F);
            float a = 0.85F * this.strength * fadeIn * (1.0F - t * t);
            if (a < 0.01F) {
                return;
            }

            Vec3 cam = camera.getPosition();
            float cx = (float)(Mth.lerp((double)partialTicks, this.xo, this.x) - cam.x());
            float cy = (float)(Mth.lerp((double)partialTicks, this.yo, this.y) - cam.y());
            float cz = (float)(Mth.lerp((double)partialTicks, this.zo, this.z) - cam.z());
            float angle = this.angle + this.turn * ((float)this.age + partialTicks);
            flatQuad(
                buf, cx, cy, cz, size * 0.5F, angle, this.getU0(), this.getU1(), this.getV0(), this.getV1(),
                this.rCol, this.gCol, this.bCol, a, this.getLightColor(partialTicks)
            );
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Foam(level, x, y, z, vx, vz, this.sprites);
            }
        }
    }

    /** Spray blown off the water: a soft white puff that is thrown outwards, slows down, swells and thins away. */
    public static class Mist extends TextureSheetParticle {
        private float startSize;
        private float endSize;
        private float strength = 0.7F;

        protected Mist(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z);
            this.pickSprite(sprites);
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.hasPhysics = false;
            this.gravity = 0.0F;
            this.friction = 0.9F;
            this.lifetime = 30 + this.random.nextInt(25);
            this.startSize = 0.5F + this.random.nextFloat() * 0.4F;
            this.endSize = this.startSize * (2.4F + this.random.nextFloat());
            this.quadSize = this.startSize;
            this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
            this.oRoll = this.roll;
            this.setColor(0.93F, 0.97F, 1.0F);
            this.alpha = 0.0F;
        }

        public Mist puff(float size, int life, float strength) {
            this.startSize = size;
            this.endSize = size * (2.4F + this.random.nextFloat());
            this.quadSize = size;
            this.lifetime = Math.max(4, life);
            this.strength = Mth.clamp(strength, 0.0F, 1.0F);
            return this;
        }

        @Override
        public void tick() {
            super.tick();
            float t = Mth.clamp((float)this.age / (float)this.lifetime, 0.0F, 1.0F);
            this.quadSize = Mth.lerp(1.0F - (1.0F - t) * (1.0F - t), this.startSize, this.endSize);
            float fadeIn = Mth.clamp((float)this.age / 3.0F, 0.0F, 1.0F);
            this.alpha = 0.6F * this.strength * fadeIn * (1.0F - t) * (1.0F - t);
            // the spray settles a little once its push is spent
            this.yd -= 0.002;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Mist(level, x, y, z, vx, vy, vz, this.sprites);
            }
        }
    }

    /** A drop of water flung up by the wind: flies on the push it was given, falls, and is gone when it lands. */
    public static class Droplet extends TextureSheetParticle {
        protected Droplet(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z);
            this.pickSprite(sprites);
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.gravity = 0.9F;
            this.friction = 0.97F;
            this.hasPhysics = true;
            this.lifetime = 40 + this.random.nextInt(20);
            this.quadSize = 0.12F + this.random.nextFloat() * 0.14F;
            this.setSize(0.05F, 0.05F);
            this.setColor(0.85F, 0.92F, 1.0F);
            this.alpha = 0.9F;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.removed) {
                return;
            }

            if (this.onGround) {
                this.remove();
                return;
            }

            if (this.yd < 0.0) {
                BlockPos pos = BlockPos.containing(this.x, this.y, this.z);
                FluidState fluid = this.level.getFluidState(pos);
                if (fluid.is(FluidTags.WATER) && this.y < (double)((float)pos.getY() + fluid.getHeight(this.level, pos))) {
                    this.remove();
                }
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new Droplet(level, x, y, z, vx, vy, vz, this.sprites);
            }
        }
    }
}
