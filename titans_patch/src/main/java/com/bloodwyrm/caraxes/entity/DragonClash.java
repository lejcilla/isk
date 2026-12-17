package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import java.util.ArrayList;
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

    /** The solid boxes of a dragon: its parts (if it has them) and its own box. */
    public static AABB[] boxesOf(Entity e) {
        if (e instanceof CaraxesEntity c) {
            AABB[] p = c.partBoxes();
            if (p != null) {
                AABB[] all = new AABB[p.length + 1];
                System.arraycopy(p, 0, all, 0, p.length);
                all[p.length] = c.getBoundingBox();
                return all;
            }
        }
        return new AABB[]{e.getBoundingBox()};
    }

    private static AABB union(AABB[] boxes) {
        AABB u = boxes[0];
        for (int i = 1; i < boxes.length; i++) {
            u = u.minmax(boxes[i]);
        }
        return u;
    }

    /** The other dragons near the given area (whole dragons, found by their own box or by any of their parts). */
    public static List<Entity> dragonsNear(Entity self, AABB area) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : self.level().getEntities(self, area, x -> x instanceof DragonPart || isDragon(x))) {
            Entity d = e instanceof DragonPart p ? p.getParent() : e;
            if (d != self && !out.contains(d) && collides(self, d)) {
                out.add(d);
            }
        }
        return out;
    }

    /** Boxes of other dragons that the given dragon's parts may run into. */
    private static List<AABB> obstacles(CaraxesEntity self, AABB area) {
        List<AABB> out = new ArrayList<>();
        for (Entity d : dragonsNear(self, area)) {
            for (AABB b : boxesOf(d)) {
                if (b.intersects(area)) {
                    out.add(b);
                }
            }
        }
        return out;
    }

    /**
     * Cuts the dragon's movement short so that none of its parts (wings, neck, tail, ...) moves into another dragon.
     * Its own box is checked by the game itself afterwards.
     */
    public static Vec3 clipParts(CaraxesEntity self, Vec3 delta) {
        self.partBlocked = false;
        if (!CaraxesConfig.solidDragons() || self.noPhysics || self.isPassenger() || delta.lengthSqr() < 1.0E-10) {
            return delta;
        }
        AABB[] mine = self.partBoxes();
        if (mine == null) {
            return delta;
        }
        List<AABB> obs = obstacles(self, union(mine).expandTowards(delta).inflate(0.5));
        if (obs.isEmpty()) {
            return delta;
        }
        double dy = delta.y;
        for (AABB b : mine) {
            for (AABB o : obs) {
                dy = clipY(b, o, dy);
            }
        }
        double dx = delta.x;
        for (AABB b : mine) {
            AABB m = b.move(0.0, dy, 0.0);
            for (AABB o : obs) {
                dx = clipX(m, o, dx);
            }
        }
        double dz = delta.z;
        for (AABB b : mine) {
            AABB m = b.move(dx, dy, 0.0);
            for (AABB o : obs) {
                dz = clipZ(m, o, dz);
            }
        }
        self.partBlocked = Math.abs(dx - delta.x) > 1.0E-4 || Math.abs(dz - delta.z) > 1.0E-4;
        return new Vec3(dx, dy, dz);
    }

    private static final double EPS = 1.0E-7;

    private static double clipX(AABB b, AABB o, double d) {
        if (o.maxY <= b.minY || o.minY >= b.maxY || o.maxZ <= b.minZ || o.minZ >= b.maxZ) {
            return d;
        }
        if (d > 0.0 && o.minX >= b.maxX - EPS) {
            return Math.max(0.0, Math.min(d, o.minX - b.maxX));
        }
        if (d < 0.0 && o.maxX <= b.minX + EPS) {
            return Math.min(0.0, Math.max(d, o.maxX - b.minX));
        }
        return d;
    }

    private static double clipY(AABB b, AABB o, double d) {
        if (o.maxX <= b.minX || o.minX >= b.maxX || o.maxZ <= b.minZ || o.minZ >= b.maxZ) {
            return d;
        }
        if (d > 0.0 && o.minY >= b.maxY - EPS) {
            return Math.max(0.0, Math.min(d, o.minY - b.maxY));
        }
        if (d < 0.0 && o.maxY <= b.minY + EPS) {
            return Math.min(0.0, Math.max(d, o.maxY - b.minY));
        }
        return d;
    }

    private static double clipZ(AABB b, AABB o, double d) {
        if (o.maxX <= b.minX || o.minX >= b.maxX || o.maxY <= b.minY || o.minY >= b.maxY) {
            return d;
        }
        if (d > 0.0 && o.minZ >= b.maxZ - EPS) {
            return Math.max(0.0, Math.min(d, o.minZ - b.maxZ));
        }
        if (d < 0.0 && o.maxZ <= b.minZ + EPS) {
            return Math.min(0.0, Math.max(d, o.maxZ - b.minZ));
        }
        return d;
    }

    /** Whether any of these boxes is inside another dragon. */
    public static boolean overlapsOthers(Entity self, AABB[] boxes) {
        AABB area = union(boxes);
        for (Entity d : dragonsNear(self, area)) {
            for (AABB o : boxesOf(d)) {
                AABB od = o.deflate(0.02);
                for (AABB b : boxes) {
                    if (b.intersects(od)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Called after a dragon moved by itself with the movement it wanted. If another dragon stopped it, the moving dragon
     * shoves that dragon along and, when nobody steers it, steps aside to walk around.
     */
    public static void afterMove(Mob self, Vec3 wanted) {
        boolean blocked = self.horizontalCollision || self instanceof CaraxesEntity c && c.partBlocked;
        if (!blocked || self.level().isClientSide && !self.isControlledByLocalInstance() || !CaraxesConfig.solidDragons()) {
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
        AABB[] mine = boxesOf(self);
        AABB area = union(mine).expandTowards(dx * 0.8, 0.0, dz * 0.8);
        List<Entity> near = dragonsNear(self, area);
        if (near.isEmpty()) {
            return;
        }
        double my = mass(self);
        for (Entity o : near) {
            if (!touchesAhead(mine, boxesOf(o), dx * 0.8, dz * 0.8)) {
                continue;
            }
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

    private static boolean touchesAhead(AABB[] mine, AABB[] theirs, double ax, double az) {
        for (AABB b : mine) {
            AABB swept = b.expandTowards(ax, 0.0, az);
            for (AABB o : theirs) {
                if (swept.intersects(o)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Every tick: dragons with any part inside another dragon slide apart; a dragon resting on another slides off. */
    public static void separate(Mob self) {
        if (!CaraxesConfig.solidDragons() || !self.isAlive() || self.isPassenger() || self.noPhysics) {
            return;
        }
        if (self.level().isClientSide ? !self.isControlledByLocalInstance() : self.isVehicle() && self.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player) {
            return;
        }
        AABB[] mine = boxesOf(self);
        List<Entity> near = dragonsNear(self, union(mine).inflate(0.1));
        if (near.isEmpty()) {
            return;
        }
        double my = mass(self);
        Vec3 add = Vec3.ZERO;
        for (Entity o : near) {
            double depth = 0.0;
            boolean onTop = false;
            for (AABB b : mine) {
                for (AABB ob : boxesOf(o)) {
                    double ox = Math.min(b.maxX, ob.maxX) - Math.max(b.minX, ob.minX);
                    double oz = Math.min(b.maxZ, ob.maxZ) - Math.max(b.minZ, ob.minZ);
                    double oy = Math.min(b.maxY, ob.maxY) - Math.max(b.minY, ob.minY);
                    if (ox <= 0.0 || oz <= 0.0) {
                        continue;
                    }
                    if (oy > 0.02) {
                        depth = Math.max(depth, Math.min(ox, Math.min(oz, oy)));
                    } else if (oy > -0.1 && b.minY >= ob.maxY - 0.1) {
                        onTop = true;
                    }
                }
            }
            if (depth <= 0.0 && !onTop) {
                continue;
            }
            Vec3 away = new Vec3(self.getX() - o.getX(), 0.0, self.getZ() - o.getZ());
            if (away.lengthSqr() < 1.0E-4) {
                double a = (self.getId() * 2.399963) % (Math.PI * 2.0);
                away = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            }
            away = away.normalize();
            double share = mass(o) / (my + mass(o)); // the lighter dragon moves more
            double v = depth > 0.0 ? Math.min(0.6, 0.08 + depth * 0.15) * (0.4 + share) : 0.18 * (0.4 + share);
            add = add.add(away.scale(v));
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
        AABB[] mine = boxesOf(self);
        List<Entity> hit = new ArrayList<>();
        for (Entity o : dragonsNear(self, union(mine).expandTowards(dx * 0.8, 0.0, dz * 0.8))) {
            if (touchesAhead(mine, boxesOf(o), dx * 0.8, dz * 0.8)) {
                hit.add(o);
            }
        }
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
