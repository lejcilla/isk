package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dragons are solid to each other, like blocks: they cannot walk or fly through one another. A dragon that walks into
 * another one shoves it out of the way (a big dragon shoves a small one easily, two of a size barely move each other)
 * and steps aside to get around it; two dragons that end up inside each other slide apart.
 * <p>
 * Also: dragon fire hurts other dragons (they are fire-proof otherwise) and the burnt dragon fights back.
 */
public final class DragonClash {
    /** The dragon whose fire is hurting someone right now (set around the hurt call in FireBreath). */
    @Nullable
    public static CaraxesEntity burningFrom;

    private static final boolean FIRE_AND_STEEL = detectFireAndSteel();

    private DragonClash() {
    }

    private static boolean detectFireAndSteel() {
        try {
            Class.forName("com.titans_fs.dragons.DragonEntity", false, DragonClash.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** A grown dragon of this mod or of the Fire &amp; Steel dragons in the same jar (eggs are not solid). */
    public static boolean isDragon(@Nullable Entity e) {
        if (e instanceof CaraxesEntity) {
            return true;
        }
        return FIRE_AND_STEEL && e != null && FireAndSteelHook.isGrownDragon(e);
    }

    /** Whether the moving dragon bumps into the other one (instead of passing through it). */
    public static boolean collides(Entity self, Entity other) {
        return CaraxesConfig.solidDragons()
            && isDragon(other)
            && other.isAlive()
            && !other.noPhysics
            && !self.isPassengerOfSameVehicle(other)
            && !other.isPassenger()
            && !self.isPassenger();
    }

    private static double mass(Entity e) {
        double w = Math.max(0.3, e.getBbWidth());
        double h = Math.max(0.3, e.getBbHeight());
        return w * w * h;
    }

    /**
     * Called after a dragon moved by itself with the movement it wanted. If another dragon stopped it, the moving dragon
     * shoves that dragon along and, when nobody steers it, steps aside to walk around.
     */
    public static void afterMove(Mob self, Vec3 wanted) {
        if (!self.horizontalCollision || self.level().isClientSide && !self.isControlledByLocalInstance() || !CaraxesConfig.solidDragons()) {
            return;
        }
        double wx = wanted.x;
        double wz = wanted.z;
        double speed = Math.sqrt(wx * wx + wz * wz);
        if (speed < 1.0E-3) {
            return;
        }
        double dx = wx / speed;
        double dz = wz / speed;
        AABB box = self.getBoundingBox();
        AABB ahead = box.expandTowards(dx * 0.6, 0.0, dz * 0.6).deflate(0.0, 0.05, 0.0);
        List<Entity> hit = self.level().getEntities(self, ahead, e -> collides(self, e));
        if (hit.isEmpty()) {
            return;
        }
        double my = mass(self);
        for (Entity o : hit) {
            double share = my / (my + mass(o));
            // a big dragon shoves a small one out of the way; two of a size hardly move each other
            double push = Math.min(0.6, speed * share * share * 0.9);
            if (!self.level().isClientSide && !o.isVehicle()) {
                o.push(dx * push, 0.0, dz * push);
            }
            if (!self.isVehicle()) {
                // walk around: step to the side away from the other dragon's middle
                double ox = o.getX() - self.getX();
                double oz = o.getZ() - self.getZ();
                double side = dx * oz - dz * ox; // > 0: the other dragon is to the left
                double lx = -dz;
                double lz = dx;
                double dir = side > 0.0 ? -1.0 : 1.0;
                if (Math.abs(side) < 0.05) {
                    dir = (self.getId() & 1) == 0 ? 1.0 : -1.0;
                }
                double step = Math.min(0.2, 0.05 + speed * (1.0 - share) * 0.8);
                self.setDeltaMovement(self.getDeltaMovement().add(lx * dir * step, 0.0, lz * dir * step));
            }
        }
    }

    /** Every tick: dragons standing (or lying) in each other slide apart, and a dragon on another's back slides off. */
    public static void separate(Mob self) {
        if (!CaraxesConfig.solidDragons() || !self.isAlive() || self.isPassenger() || self.noPhysics) {
            return;
        }
        if (self.level().isClientSide ? !self.isControlledByLocalInstance() : self.isVehicle() && self.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player) {
            return;
        }
        AABB box = self.getBoundingBox();
        List<Entity> near = self.level().getEntities(self, box.inflate(0.05), e -> collides(self, e));
        if (near.isEmpty()) {
            return;
        }
        double my = mass(self);
        Vec3 add = Vec3.ZERO;
        for (Entity o : near) {
            AABB ob = o.getBoundingBox();
            double ox = Math.min(box.maxX, ob.maxX) - Math.max(box.minX, ob.minX);
            double oz = Math.min(box.maxZ, ob.maxZ) - Math.max(box.minZ, ob.minZ);
            double oy = Math.min(box.maxY, ob.maxY) - Math.max(box.minY, ob.minY);
            if (ox <= 0.0 || oz <= 0.0) {
                continue;
            }
            Vec3 away = new Vec3(self.getX() - o.getX(), 0.0, self.getZ() - o.getZ());
            if (away.lengthSqr() < 1.0E-4) {
                double a = (self.getId() * 2.399963) % (Math.PI * 2.0);
                away = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            }
            away = away.normalize();
            double share = mass(o) / (my + mass(o)); // the lighter dragon moves more
            if (oy > 0.02) {
                // inside each other: slide apart, faster the deeper they are in
                double depth = Math.min(ox, oz);
                double v = Math.min(0.45, 0.06 + depth * 0.1) * (0.4 + share);
                add = add.add(away.scale(v));
            } else if (self.getY() >= ob.maxY - 0.1) {
                // standing on another dragon's back: slide off it
                add = add.add(away.scale(0.18 * (0.4 + share)));
            }
        }
        if (add.lengthSqr() > 0.0) {
            self.setDeltaMovement(self.getDeltaMovement().add(add));
            self.hasImpulse = true;
        }
    }

    /** A dragon was burnt by another dragon's fire: it fights back. */
    public static void onBurnedByDragon(Entity victim, CaraxesEntity from) {
        if (victim == from || !CaraxesConfig.dragonFireHurtsDragons() || !from.isAlive()) {
            return;
        }
        if (victim instanceof CaraxesEntity c) {
            if (c.isAlive() && !c.isRidden()) {
                c.mind().retaliate(from);
            }
        } else if (victim instanceof Mob m && m.isAlive() && !m.isVehicle() && m.canAttack(from)) {
            m.setTarget(from);
        }
    }

    /** Only loaded when the Fire &amp; Steel dragon class (and GeckoLib) is there. */
    private static final class FireAndSteelHook {
        static boolean isGrownDragon(Entity e) {
            return e instanceof com.titans_fs.dragons.DragonEntity d && !d.isEgg();
        }
    }

    /**
     * On the server, for a dragon a player rides: the rider's own game already stops the dragon at the other dragon, so
     * the server never sees it bump; it shoves the dragon in front while the rider holds forward.
     */
    public static void riderShove(Mob self) {
        if (self.level().isClientSide || !CaraxesConfig.solidDragons() || !(self.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player rider)) {
            return;
        }
        if (rider.zza <= 0.0F) {
            return;
        }
        float yaw = self.getYRot() * ((float)Math.PI / 180.0F);
        double dx = -Math.sin(yaw);
        double dz = Math.cos(yaw);
        AABB ahead = self.getBoundingBox().expandTowards(dx * 0.8, 0.0, dz * 0.8).deflate(0.0, 0.05, 0.0);
        List<Entity> hit = self.level().getEntities(self, ahead, e -> collides(self, e) && !e.getBoundingBox().intersects(self.getBoundingBox().deflate(0.05)));
        if (hit.isEmpty()) {
            return;
        }
        double my = mass(self);
        double speed = self.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * (self.onGround() ? 1.0 : 2.0);
        for (Entity o : hit) {
            if (o.isVehicle()) {
                continue;
            }
            double share = my / (my + mass(o));
            double push = Math.min(0.6, speed * share * share * 0.9);
            o.push(dx * push, 0.0, dz * push);
        }
    }
}
