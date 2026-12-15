package com.bloodwyrm.caraxes.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class DragonFlameParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    protected float startSize;
    protected float endSize;
    private final float spin;
    /** Jet mode: ticks of straight flight left before the flame reaches its impact point; -1 when not a jet. */
    private int jetLeft = -1;
    private int jetTicks;
    private double lastStep = 1.0;
    @Nullable
    private Vec3 jetNormal;
    private float splashScale = 1.0F;
    private boolean splashed;
    private int splashAge;
    private int splashLife;
    private float sizeAtSplash;
    private float splashSize;
    private boolean hitX;
    private boolean hitY;
    private boolean hitZ;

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

    /**
     * Turns this flame into part of a directed jet: it flies straight (no drag, no drift) for {@code ticks} ticks, or
     * until it hits a block, then splashes: it spreads out along the surface it hit (or bursts in the air when the jet
     * ends in the open), swells into a big billow and rises while it burns out.
     *
     * @param flight ticks of flight to the impact point (fractional: the last step is cut short to land right on it)
     * @param normal the surface the jet ends on, or null when it ends in the air or on a creature
     * @param scale  size of the splash (1 for an ordinary dragon)
     */
    public void jet(double flight, @Nullable Vec3 normal, float scale) {
        int ticks = (int)Math.ceil(Math.max(0.0, flight));
        this.lastStep = ticks > 0 ? Mth.clamp(flight - (double)(ticks - 1), 0.05, 1.0) : 1.0;
        this.jetLeft = ticks;
        this.jetTicks = Math.max(1, ticks);
        this.jetNormal = normal;
        this.splashScale = scale;
        this.friction = 1.0F;
        this.gravity = 0.0F;
        this.startSize *= 0.75F;
        this.quadSize = this.startSize;
        this.splashLife = (int)((14.0F + this.random.nextFloat() * 14.0F) * (0.8F + 0.2F * scale));
        this.lifetime = this.jetLeft + this.splashLife;
    }

    /** Age through the colour ramp: a jet stays white-hot while it flies and burns out only after it splashes. */
    protected float colorAge() {
        if (this.jetLeft < 0 && !this.splashed) {
            return (float)this.age / (float)this.lifetime;
        }

        if (!this.splashed) {
            return 0.12F * Mth.clamp((float)this.age / (float)this.jetTicks, 0.0F, 1.0F);
        }

        return Mth.clamp(0.12F + 0.88F * (float)this.splashAge / (float)Math.max(1, this.splashLife), 0.0F, 1.0F);
    }

    private void splash(double vx, double vy, double vz) {
        this.splashed = true;
        this.splashAge = 0;
        Vec3 n = null;
        if (this.hitY) {
            n = new Vec3(0.0, vy < 0.0 ? 1.0 : -1.0, 0.0);
        } else if (this.hitX) {
            n = new Vec3(vx < 0.0 ? 1.0 : -1.0, 0.0, 0.0);
        } else if (this.hitZ) {
            n = new Vec3(0.0, 0.0, vz < 0.0 ? 1.0 : -1.0);
        } else if (this.jetNormal != null) {
            n = this.jetNormal;
        }

        float k = this.splashScale;
        Vec3 v = new Vec3(vx, vy, vz);
        Vec3 r = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian());
        if (n != null) {
            // spread out along the surface: what was left of the jet's own push carries it on, plus a random splash
            Vec3 along = v.subtract(n.scale(v.dot(n)));
            Vec3 side = r.subtract(n.scale(r.dot(n)));
            side = side.lengthSqr() < 1.0E-4 ? Vec3.ZERO : side.normalize();
            double out = (0.16 + this.random.nextDouble() * 0.42) * (double)k;
            Vec3 nv = along.scale(0.2).add(side.scale(out)).add(n.scale((0.05 + this.random.nextDouble() * 0.17) * (double)k));
            this.xd = nv.x;
            this.yd = nv.y;
            this.zd = nv.z;
        } else {
            // the jet ends in the open (or on a creature): it slows and blooms into a ball of fire
            Vec3 nv = v.scale(0.12).add(r.normalize().scale((0.08 + this.random.nextDouble() * 0.2) * (double)k));
            this.xd = nv.x;
            this.yd = nv.y;
            this.zd = nv.z;
        }

        // the splash billows up as it burns out (hot gas rising), in flames a few blocks across rather than one sheet
        this.friction = 0.88F;
        this.gravity = -0.6F;
        this.sizeAtSplash = this.quadSize;
        this.splashSize = this.endSize * (0.42F + this.random.nextFloat() * 0.33F) * (0.75F + 0.25F * k);
        this.lifetime = this.age + this.splashLife;
    }

    /**
     * Like the vanilla particle collision, but a flame that lands is not frozen in place: it keeps sliding along the
     * ground and walls (which is what makes the fire spread out where the jet lands).
     */
    @Override
    public void move(double dx, double dy, double dz) {
        double ox = dx;
        double oy = dy;
        double oz = dz;
        if (this.hasPhysics && (dx != 0.0 || dy != 0.0 || dz != 0.0) && dx * dx + dy * dy + dz * dz < 10000.0) {
            Vec3 v = Entity.collideBoundingBox(null, new Vec3(dx, dy, dz), this.getBoundingBox(), this.level, List.of());
            dx = v.x;
            dy = v.y;
            dz = v.z;
        }

        if (dx != 0.0 || dy != 0.0 || dz != 0.0) {
            this.setBoundingBox(this.getBoundingBox().move(dx, dy, dz));
            this.setLocationFromBoundingbox();
        }

        this.hitX = ox != dx;
        this.hitY = oy != dy;
        this.hitZ = oz != dz;
        this.onGround = oy != dy && oy < 0.0;
        if (this.hitX) {
            this.xd = 0.0;
        }

        if (this.hitY) {
            this.yd = 0.0;
        }

        if (this.hitZ) {
            this.zd = 0.0;
        }
    }

    public void tick() {
        if (this.jetLeft >= 0 || this.splashed) {
            this.tickJet();
            return;
        }

        super.tick();
        if (!this.removed) {
            float t = this.colorAge();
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

    private void tickJet() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        if (!this.splashed) {
            double vx = this.xd;
            double vy = this.yd;
            double vz = this.zd;
            double step = this.jetLeft == 1 ? this.lastStep : 1.0;
            this.move(vx * step, vy * step, vz * step);
            this.jetLeft--;
            float flown = Mth.clamp((float)this.age / (float)this.jetTicks, 0.0F, 1.0F);
            this.quadSize = this.startSize * (1.0F + 1.6F * flown);
            if (this.hitX || this.hitY || this.hitZ || this.jetLeft <= 0) {
                this.splash(vx, vy, vz);
            }
        } else {
            this.splashAge++;
            this.yd = this.yd - 0.04 * (double)this.gravity;
            this.move(this.xd, this.yd, this.zd);
            this.xd = this.xd * (double)this.friction;
            this.yd = this.yd * (double)this.friction;
            this.zd = this.zd * (double)this.friction;
            if (this.onGround) {
                this.xd *= 0.92;
                this.zd *= 0.92;
            }

            float g = Mth.clamp((float)this.splashAge / 9.0F, 0.0F, 1.0F);
            this.quadSize = Mth.lerp((float)Math.sqrt((double)g), this.sizeAtSplash, this.splashSize);
        }

        this.roll = this.roll + this.spin;
        this.updateColor(this.colorAge());
        this.setSpriteFromAge(this.sprites);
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
