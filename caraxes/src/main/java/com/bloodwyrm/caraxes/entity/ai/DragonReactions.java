package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * How the rest of the world reacts to dragons, through each creature's own AI: monsters fight back, iron golems step in
 * when a dragon attacks the creatures they guard, goats ram it, passive animals and villagers run from a dragon that is
 * fighting or breathing fire, and dragons hear explosions, thunder and shots.
 */
public final class DragonReactions {
    private record Hit(LivingEntity victim, CaraxesEntity dragon) {
    }

    private static final List<Hit> PENDING = new ArrayList<>();

    private DragonReactions() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(DragonReactions::onHurt);
        MinecraftForge.EVENT_BUS.addListener(DragonReactions::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(DragonReactions::onJoin);
        MinecraftForge.EVENT_BUS.addListener(DragonReactions::onGameEvent);
    }

    // ---- being hurt by a dragon ------------------------------------------------------------------------------------

    private static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(event.getSource().getEntity() instanceof CaraxesEntity dragon) || victim == dragon) {
            return;
        }
        // the victim only remembers its attacker once the hit has landed, so the reactions wait for the end of the tick
        if (PENDING.size() < 256) {
            PENDING.add(new Hit(victim, dragon));
        }
    }

    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        List<Hit> hits = new ArrayList<>(PENDING);
        PENDING.clear();
        for (Hit h : hits) {
            if (h.dragon.isAlive() && !h.victim.isRemoved()) {
                react(h.victim, h.dragon);
            }
        }
    }

    private static void react(LivingEntity victim, CaraxesEntity dragon) {
        ServerLevel level = (ServerLevel)dragon.level();
        // goats stand up for themselves and for the animals around them: they ram it
        if (victim instanceof Goat goat && !victim.isDeadOrDying()) {
            ram(goat, dragon);
        }
        if (victim instanceof Animal && !dragon.mind().spares(victim)) {
            for (Goat g : level.getEntitiesOfClass(Goat.class, victim.getBoundingBox().inflate(16.0, 6.0, 16.0), g -> g != victim && g.isAlive())) {
                ram(g, dragon);
            }
        }
        // a monster it hurt turns on it at once (its own AI would, a moment later, if it lives that long)
        if (victim instanceof Enemy && victim instanceof Mob m && victim.isAlive() && m.getTarget() != dragon && m.canAttack(dragon)) {
            m.setTarget(dragon);
        }
        // iron golems see a dragon attacking the creatures around them as a threat
        boolean guarded = !(victim instanceof Enemy) && !(victim instanceof CaraxesEntity) && !(victim instanceof IronGolem)
            && !dragon.mind().spares(victim) && !victim.getUUID().equals(dragon.getOwnerUUID());
        if (guarded) {
            for (IronGolem golem : level.getEntitiesOfClass(IronGolem.class, victim.getBoundingBox().inflate(24.0, 10.0, 24.0))) {
                if (golem.isAlive() && golem.getTarget() == null && golem.canAttack(dragon)) {
                    golem.setTarget(dragon);
                }
            }
        }
        // monsters around one it attacked turn on it too, when they can
        if (victim instanceof Enemy && victim instanceof Mob) {
            int n = 0;
            for (Mob m : level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(14.0, 6.0, 14.0),
                m -> m != victim && m instanceof Enemy && m.isAlive() && m.getTarget() == null && !(m instanceof NeutralMob nm && !nm.isAngry()))) {
                if (m.canAttack(dragon) && m.getSensing().hasLineOfSight(dragon) && n++ < 6) {
                    m.setTarget(dragon);
                }
            }
        }
    }

    /** Sends a goat at the dragon the way goats ram anything: lower the head and charge. */
    private static void ram(Goat goat, CaraxesEntity dragon) {
        if (goat.isBaby() || goat.isOnFire() || goat.distanceTo(dragon) > 48.0F) {
            return;
        }
        // no panic: it charges instead
        goat.setLastHurtByMob(null);
        goat.getBrain().eraseMemory(MemoryModuleType.RAM_COOLDOWN_TICKS);
        Vec3 at = dragon.position();
        Vec3 from = goat.position();
        Vec3 dir = at.subtract(from).multiply(1.0, 0.0, 1.0);
        if (dir.lengthSqr() > 1.0E-4) {
            // aim a little through its body, so the charge connects
            at = at.add(dir.normalize().scale(2.0));
        }
        goat.getBrain().setMemory(MemoryModuleType.RAM_TARGET, at);
    }

    // ---- running from a dragon -------------------------------------------------------------------------------------

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof PathfinderMob mob)) {
            return;
        }
        boolean prey = mob instanceof Animal && !(mob instanceof Goat) || mob instanceof WanderingTrader;
        if (!prey || mob.getBrain().getMemories().size() > 0) {
            // creatures with a brain (goats, frogs, villagers, ...) are handled separately or fight back
            return;
        }
        mob.goalSelector.addGoal(1, new AvoidEntityGoal<>(mob, CaraxesEntity.class, 20.0F, 1.25, 1.6, e -> scares(mob, e)));
    }

    /** A dragon that is fighting, roaring or breathing fire sends ordinary animals running (not its owner's tame ones). */
    private static boolean scares(PathfinderMob mob, LivingEntity e) {
        if (!(e instanceof CaraxesEntity dragon) || !dragon.isMenacing()) {
            return false;
        }
        if (mob instanceof TamableAnimal t && t.isTame() || mob instanceof AbstractHorse h && h.isTamed()) {
            return false;
        }
        return true;
    }

    /** Called by a menacing dragon twice a second: villagers close by panic, as they would at a raid. */
    public static void frighten(CaraxesEntity dragon) {
        for (Villager v : dragon.level().getEntitiesOfClass(Villager.class, dragon.getBoundingBox().inflate(16.0, 6.0, 16.0))) {
            if (!v.isSleeping()) {
                v.getBrain().setMemory(MemoryModuleType.NEAREST_HOSTILE, dragon);
            }
        }
    }

    // ---- sounds ----------------------------------------------------------------------------------------------------

    private static void onGameEvent(VanillaGameEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        GameEvent ev = event.getVanillaEvent();
        float loud;
        if (ev == GameEvent.EXPLODE || ev == GameEvent.LIGHTNING_STRIKE) {
            loud = 1.0F;
        } else if (ev == GameEvent.SHRIEK) {
            loud = 0.65F;
        } else if (ev == GameEvent.INSTRUMENT_PLAY || ev == GameEvent.ENTITY_ROAR) {
            loud = 0.5F;
        } else if (ev == GameEvent.PRIME_FUSE) {
            loud = 0.4F;
        } else if (ev == GameEvent.PROJECTILE_SHOOT) {
            loud = 0.3F;
        } else {
            return;
        }
        Vec3 pos = event.getEventPosition();
        double r = 16.0 + 48.0 * loud;
        Entity cause = event.getCause();
        for (CaraxesEntity d : event.getLevel().getEntitiesOfClass(CaraxesEntity.class, AABB.ofSize(pos, r * 2.0, r, r * 2.0))) {
            if (d == cause || d.hasPassenger(cause == null ? d : cause) || d.isNoAi()) {
                continue;
            }
            double dist = d.position().distanceTo(pos);
            if (dist < r) {
                d.mind().onSound(pos, loud * (float)(1.0 - 0.6 * dist / r));
            }
        }
    }
}
