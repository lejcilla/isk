package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.Personality.Trait;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The dragon's mind: what it perceives, how it feels about it, what it remembers, and which single {@link Activity} it
 * is busy with. It thinks twice a second; the goals only carry out what it decided, so they never pull against each
 * other. Everything is weighed through the dragon's {@link Personality}.
 */
public final class DragonMind {
    public enum Encounter { OBSERVE, APPROACH, INTIMIDATE, CHALLENGE, AVOID }

    private static final int THINK_INTERVAL = 10;
    private static final int MAX_MEMORY = 40;

    private final CaraxesEntity d;
    @Nullable
    private Personality personality;

    // feelings, 0..100
    private float anger;
    private float fear;
    private float irritation;
    private float alert;
    private float curiosity;
    private Mood mood = Mood.RELAXED;

    // memory (saved)
    private final Map<UUID, Float> familiar = new HashMap<>();
    private final Map<UUID, Float> rank = new HashMap<>();
    private float bond = 0.3F;
    @Nullable
    private BlockPos home;
    @Nullable
    private Vec3 stayPos;

    // short-term memory
    private final Map<UUID, Float> grudge = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();
    private int ownerHits;
    private long ownerHitTime;
    private int disturbances;
    private long lastDisturb;
    private int warnings;
    private long lastWarning;

    // what it is doing
    private Activity activity = Activity.IDLE;
    private int activityTicks;
    private int activityLength = 60;
    private boolean activityDone;
    @Nullable
    private TargetReason reason;
    private int combatTicks;
    private int snaps;
    @Nullable
    private Entity fleeFrom;
    @Nullable
    private Vec3 fleePos;
    private int fleeTicks;
    @Nullable
    private Entity focus;
    @Nullable
    private Vec3 focusPos;
    private int focusTicks;
    @Nullable
    private LivingEntity investigate;
    @Nullable
    private Vec3 investigatePos;
    @Nullable
    private CaraxesEntity other;
    @Nullable
    private Encounter encounter;
    @Nullable
    private CaraxesEntity companion;
    @Nullable
    private LivingEntity avoid;
    private int thinkTimer;

    // perception, refreshed every think
    private final List<CaraxesEntity> dragonsNear = new ArrayList<>();
    private int crowd;

    public DragonMind(CaraxesEntity dragon) {
        this.d = dragon;
        this.thinkTimer = dragon.getId() % THINK_INTERVAL;
    }

    // ---- accessors -----------------------------------------------------------------------------------------------

    public Personality personality() {
        if (this.personality == null) {
            this.personality = Personality.roll(this.d.getRandom());
        }
        return this.personality;
    }

    public void setPersonality(Personality p) {
        this.personality = p;
    }

    public Mood mood() {
        return this.mood;
    }

    public Activity activity() {
        return this.activity;
    }

    @Nullable
    public TargetReason reason() {
        return this.reason;
    }

    public float anger() {
        return this.anger;
    }

    public float fear() {
        return this.fear;
    }

    public float irritation() {
        return this.irritation;
    }

    public float bond() {
        return this.bond;
    }

    @Nullable
    public Entity fleeFrom() {
        return this.fleeFrom;
    }

    @Nullable
    public Vec3 fleePos() {
        return this.fleeFrom != null ? this.fleeFrom.position() : this.fleePos;
    }

    public boolean isFleeing() {
        return this.activity == Activity.FLEE && this.fleePos() != null;
    }

    @Nullable
    public Entity focus() {
        return this.focus;
    }

    @Nullable
    public Vec3 focusPos() {
        return this.focus != null ? this.focus.getEyePosition() : this.focusPos;
    }

    @Nullable
    public LivingEntity investigateTarget() {
        return this.investigate;
    }

    @Nullable
    public Vec3 investigatePos() {
        return this.investigate != null ? this.investigate.position() : this.investigatePos;
    }

    @Nullable
    public CaraxesEntity encounterDragon() {
        return this.other;
    }

    @Nullable
    public Encounter encounter() {
        return this.encounter;
    }

    @Nullable
    public CaraxesEntity companion() {
        return this.companion;
    }

    @Nullable
    public LivingEntity avoidTarget() {
        return this.avoid;
    }

    public BlockPos home() {
        return this.home != null ? this.home : this.d.blockPosition();
    }

    @Nullable
    public Vec3 stayPos() {
        return this.stayPos;
    }

    public int crowd() {
        return this.crowd;
    }

    public List<CaraxesEntity> dragonsNear() {
        return this.dragonsNear;
    }

    public int activityTicks() {
        return this.activityTicks;
    }

    public float familiarity(Entity e) {
        if (this.d.isTame() && e.getUUID().equals(this.d.getOwnerUUID())) {
            return 1.0F;
        }
        if (e instanceof CaraxesEntity c && this.sameOwner(c)) {
            return Math.max(0.75F, this.familiar.getOrDefault(e.getUUID(), 0.0F));
        }
        return this.familiar.getOrDefault(e.getUUID(), 0.0F);
    }

    public void addFamiliarity(Entity e, float amount) {
        UUID id = e.getUUID();
        this.familiar.put(id, Mth.clamp(this.familiar.getOrDefault(id, 0.0F) + amount, 0.0F, 1.0F));
        if (this.familiar.size() > MAX_MEMORY) {
            forgetWeakest(this.familiar);
        }
    }

    private static void forgetWeakest(Map<UUID, Float> map) {
        UUID weakest = null;
        float min = Float.MAX_VALUE;
        for (Map.Entry<UUID, Float> en : map.entrySet()) {
            if (Math.abs(en.getValue()) < min) {
                min = Math.abs(en.getValue());
                weakest = en.getKey();
            }
        }
        if (weakest != null) {
            map.remove(weakest);
        }
    }

    // ---- relationships -------------------------------------------------------------------------------------------

    public boolean sameOwner(CaraxesEntity c) {
        return this.d.isTame() && c.isTame() && this.d.getOwnerUUID().equals(c.getOwnerUUID());
    }

    /** A dragon it treats as one of its own: same owner, or one it knows well. */
    public boolean isCompanion(Entity e) {
        return e instanceof CaraxesEntity c && c != this.d && (this.sameOwner(c) || this.familiarity(c) >= 0.6F);
    }

    private boolean isOwner(Entity e) {
        return this.d.isTame() && e.getUUID().equals(this.d.getOwnerUUID());
    }

    private boolean isOwnersPet(Entity e) {
        return this.d.isTame() && e instanceof OwnableEntity o && this.d.getOwnerUUID().equals(o.getOwnerUUID());
    }

    /** Its own people: the owner, the owner's animals and its companions. Its fire and jaws avoid them. */
    public boolean spares(Entity e) {
        if (e == this.d.getTarget()) {
            return false;
        }
        return this.isOwner(e) || this.isOwnersPet(e) || this.isCompanion(e) && !(e instanceof CaraxesEntity c && c.getTarget() == this.d);
    }

    /** Above zero: it dominates the other dragon; below: the other one dominates it. */
    public float rankVs(Entity e) {
        return this.rank.getOrDefault(e.getUUID(), 0.0F);
    }

    private void addRank(Entity e, float amount) {
        this.rank.put(e.getUUID(), Mth.clamp(this.rankVs(e) + amount, -3.0F, 3.0F));
        if (this.rank.size() > MAX_MEMORY) {
            forgetWeakest(this.rank);
        }
    }

    public boolean inTerritory() {
        return this.home().closerToCenterThan(this.d.position(), 48.0);
    }

    // ---- strength --------------------------------------------------------------------------------------------------

    /** Rough fighting power: health, armour and how hard it hits. */
    public static float strength(LivingEntity e) {
        double hp = Math.max(1.0, e.getMaxHealth());
        double armor = e.getArmorValue();
        double dmg;
        if (e instanceof CaraxesEntity c) {
            dmg = c.biteDamage();
        } else if (e instanceof Creeper) {
            dmg = 25.0;
        } else {
            dmg = e.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? e.getAttributeValue(Attributes.ATTACK_DAMAGE) : 1.0;
        }
        double condition = 0.45 + 0.55 * e.getHealth() / hp;
        return (float)(Math.sqrt(hp * (1.0 + armor / 20.0)) * Math.sqrt(dmg + 1.0) * condition);
    }

    /** How dangerous {@code e} is compared to this dragon (1 = an even match). */
    public float danger(LivingEntity e) {
        return strength(e) / Math.max(1.0F, strength(this.d));
    }

    private double gap(Entity e) {
        double dx = e.getX() - this.d.getX();
        double dz = e.getZ() - this.d.getZ();
        return Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - (this.d.getBbWidth() + e.getBbWidth()) * 0.5);
    }

    // ---- ticking ---------------------------------------------------------------------------------------------------

    public void tick() {
        this.personality();
        if (this.home == null) {
            this.home = this.d.blockPosition();
        }
        this.activityTicks++;
        if (this.fleeTicks > 0) {
            this.fleeTicks--;
        }
        if (this.focusTicks > 0 && --this.focusTicks == 0) {
            this.focus = null;
            this.focusPos = null;
        }
        if (--this.thinkTimer <= 0) {
            this.thinkTimer = THINK_INTERVAL;
            this.think();
        }
    }

    /** Re-thinks right away (after being hurt, given a command, ...). */
    public void thinkNow() {
        this.thinkTimer = 0;
    }

    /** Something worth reacting to: drops whatever idle thing it was doing so it can choose again. */
    private void interrupt() {
        switch (this.activity) {
            case IDLE, WANDER, REST, SOCIALIZE, SOLITUDE, WATCH -> {
                this.activityDone = true;
                this.thinkNow();
            }
            default -> {
            }
        }
    }

    private void think() {
        this.decay();
        if (!this.d.isRidden()) {
            this.perceive();
            this.updateCombat();
        } else {
            this.clearCombat();
        }
        this.updateMood();
        if (this.activityFinished()) {
            this.chooseActivity();
        }
        this.d.syncMood(this.mood);
        if (this.d.isMenacing()) {
            DragonReactions.frighten(this.d);
        }
    }

    private void decay() {
        Personality p = this.personality();
        float calm = p.composure();
        boolean fighting = this.d.getTarget() != null;
        this.anger = Math.max(0.0F, this.anger - (fighting ? 0.4F : 1.3F) * calm);
        this.irritation = Math.max(0.0F, this.irritation - 0.9F * calm);
        this.fear = Math.max(0.0F, this.fear - (fighting || this.fleeFrom != null ? 0.8F : 2.2F));
        this.alert = Math.max(0.0F, this.alert - 1.8F);
        this.curiosity = Math.max(0.0F, this.curiosity - 1.0F);
        for (Iterator<Map.Entry<UUID, Float>> it = this.grudge.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Float> e = it.next();
            float v = e.getValue() - 0.25F * calm;
            if (v <= 0.0F) {
                it.remove();
            } else {
                e.setValue(v);
            }
        }
        long now = this.d.level().getGameTime();
        if (now - this.ownerHitTime > 1200L) {
            this.ownerHits = 0;
        }
        if (now - this.lastDisturb > 3600L) {
            this.disturbances = 0;
        }
        if (now - this.lastWarning > 1200L) {
            this.warnings = 0;
        }
        if (this.cooldown.size() > 64) {
            this.cooldown.values().removeIf(t -> t < now);
        }
    }

    // ---- perception ------------------------------------------------------------------------------------------------

    private void perceive() {
        Personality p = this.personality();
        LivingEntity owner = this.d.getOwner();
        double r = 30.0 + this.d.getBbWidth();
        AABB box = this.d.getBoundingBox().inflate(r, 16.0, r);
        List<LivingEntity> near = this.d.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this.d && e.isAlive());
        this.dragonsNear.clear();
        this.crowd = 0;
        LivingEntity bestThreat = null;
        float bestThreatScore = 0.0F;
        LivingEntity interesting = null;
        float bestInterest = 0.0F;
        boolean busy = this.d.getTarget() != null || this.isFleeing();

        for (LivingEntity e : near) {
            if (this.d.hasPassenger(e)) {
                continue;
            }
            double gap = this.gap(e);
            if (e instanceof CaraxesEntity c) {
                this.dragonsNear.add(c);
                if (gap < 18.0) {
                    this.crowd++;
                }
                if (gap < 24.0 && c.getTarget() != this.d && this.d.getTarget() != c) {
                    this.addFamiliarity(c, this.sameOwner(c) ? 0.01F : 0.004F);
                }
                continue;
            }
            if (e instanceof Player pl) {
                if (!pl.isSpectator() && !pl.isCreative()) {
                    this.perceivePlayer(pl, gap, busy);
                }
                continue;
            }
            float threat = this.threatScore(e, gap, owner);
            if (threat > bestThreatScore) {
                bestThreatScore = threat;
                bestThreat = e;
            }
            if (!(e instanceof Enemy) && gap < 24.0 && !this.isOwnersPet(e)) {
                float interest = p.curiosity() * (1.0F - this.familiarity(e)) / (1.0F + (float)gap / 10.0F)
                    * (e.getBbWidth() * e.getBbHeight() > 1.0F ? 1.3F : 1.0F);
                if (interest > bestInterest && !this.onCooldown(e)) {
                    bestInterest = interest;
                    interesting = e;
                }
            }
            // sudden, quick movement close by startles it
            if (gap < 10.0 && e.getDeltaMovement().horizontalDistanceSqr() > 0.12 && this.familiarity(e) < 0.5F) {
                this.startle(e, 0.4F);
            }
        }

        if (bestThreat != null) {
            this.alert = Math.max(this.alert, 30.0F + 20.0F * bestThreatScore);
            if (this.focus == null || this.focusTicks < 10) {
                this.lookAt(bestThreat, 40);
            }
        }
        this.pendingThreat = bestThreat;
        this.pendingThreatScore = bestThreatScore;

        if (interesting != null && !busy) {
            this.curiosity = Math.min(100.0F, this.curiosity + bestInterest * 9.0F);
            if (this.curiosity > 45.0F && this.investigate == null && this.investigatePos == null) {
                this.investigate = interesting;
                if (this.activity == Activity.IDLE || this.activity == Activity.WANDER || this.activity == Activity.WATCH) {
                    this.interrupt();
                }
            }
        }
        if (this.investigate != null && (!this.investigate.isAlive() || this.gap(this.investigate) > 40.0)) {
            this.investigate = null;
        }

        if (!busy) {
            this.perceiveDragons();
        }
    }

    @Nullable
    private LivingEntity pendingThreat;
    private float pendingThreatScore;

    private float threatScore(LivingEntity e, double gap, @Nullable LivingEntity owner) {
        if (this.isOwnersPet(e) || this.isOwner(e)) {
            return 0.0F;
        }
        LivingEntity tgt = e instanceof Mob m ? m.getTarget() : null;
        if (tgt == this.d) {
            return 3.0F;
        }
        if (owner != null && tgt == owner) {
            return 2.5F;
        }
        if (tgt != null && this.isCompanion(tgt)) {
            return 2.0F;
        }
        float g = this.grudge.getOrDefault(e.getUUID(), 0.0F);
        if (g > 0.0F) {
            return 1.5F + g / 40.0F;
        }
        if (e instanceof Enemy && !(e instanceof NeutralMob nm && !nm.isAngry())) {
            if (gap < 5.0 + this.d.getBbWidth() * 0.3) {
                return 1.0F;
            }
            if (owner != null && e.distanceTo(owner) < 5.0F) {
                return 0.9F;
            }
            return gap < 16.0 ? 0.3F : 0.0F;
        }
        return 0.0F;
    }

    private void perceivePlayer(Player pl, double gap, boolean busy) {
        Personality p = this.personality();
        if (this.isOwner(pl)) {
            if (gap < 16.0) {
                this.bond = Math.min(1.0F, this.bond + 0.0004F);
            }
            return;
        }
        float fam = this.familiarity(pl);
        if (gap < 16.0 && this.grudge.getOrDefault(pl.getUUID(), 0.0F) <= 0.0F) {
            this.addFamiliarity(pl, 0.0012F);
        }
        float space = 6.0F + p.caution() * 8.0F + p.territoriality() * 4.0F;
        if (gap >= space || busy) {
            return;
        }
        this.alert = Math.max(this.alert, 40.0F);
        if (this.focus == null) {
            this.lookAt(pl, 40);
        }
        boolean food = CaraxesEntity.RAW_MEAT.contains(pl.getMainHandItem().getItem()) || CaraxesEntity.RAW_MEAT.contains(pl.getOffhandItem().getItem());
        if (food) {
            this.curiosity = Math.min(100.0F, this.curiosity + 8.0F * p.curiosity() + 2.0F);
            this.irritation = Math.max(0.0F, this.irritation - 4.0F);
            return;
        }
        if (this.d.isTame()) {
            // a tamed dragon only watches strangers, unless they crowd it
            if (fam < 0.3F && gap < 3.0) {
                this.irritation += 1.5F * p.temper();
            }
            return;
        }
        float close = gap < space * 0.5F ? 1.8F : 1.0F;
        float rate = 6.0F * p.temper() * (1.15F - p.friendliness()) * (1.0F - fam) * (pl.isCrouching() ? 0.5F : 1.0F) * close;
        if (this.inTerritory() && p.territoriality() > 0.5F) {
            rate *= 1.6F;
        }
        this.irritation = Math.min(100.0F, this.irritation + rate);
        this.fear = Math.min(100.0F, this.fear + 5.0F * p.fearfulness() * (1.0F - fam) * (1.0F - p.courage()) * close);
        if (this.fear > 55.0F && p.courage() < 0.5F) {
            this.flee(pl, 160);
            return;
        }
        long now = this.d.level().getGameTime();
        if (this.irritation >= 28.0F && now - this.lastWarning > 70L) {
            this.lastWarning = now;
            this.warnings++;
            this.lookAt(pl, 60);
            this.d.warn(pl);
        }
        if (this.irritation >= 62.0F && this.warnings > Math.max(1, p.tolerance()) && p.aggression() >= 0.32F) {
            this.engage(pl, TargetReason.INTRUDER);
        } else if (this.irritation >= 75.0F && p.aggression() < 0.32F && this.activity != Activity.SOLITUDE) {
            // too polite to fight: it gets up and leaves
            this.avoid = pl;
            this.set(Activity.SOLITUDE, 400);
        }
    }

    private void perceiveDragons() {
        Personality p = this.personality();
        // jealousy: its favourite companion spends time with another dragon
        if (p.jealousy() > 0.5F) {
            CaraxesEntity fav = this.favourite();
            if (fav != null && this.gap(fav) > 12.0) {
                for (CaraxesEntity c : this.dragonsNear) {
                    if (c != fav && c.distanceTo(fav) < 10.0F + c.getBbWidth() && !this.sameOwner(c)) {
                        this.irritation = Math.min(100.0F, this.irritation + 6.0F * p.temper());
                        if (this.irritation > 45.0F && this.encounter == null && !this.onCooldown(c)) {
                            this.startEncounter(c, p.aggression() > 0.55F ? Encounter.CHALLENGE : Encounter.INTIMIDATE);
                        }
                        break;
                    }
                }
            }
        }
        if (this.encounter != null || (this.d.isTame() && this.d.getCommand() != DragonCommand.FREE_ROAM)) {
            for (CaraxesEntity c : this.dragonsNear) {
                if (this.familiarity(c) < 0.5F && this.gap(c) < 30.0) {
                    this.alert = Math.max(this.alert, 35.0F);
                    if (this.focus == null) {
                        this.lookAt(c, 40);
                    }
                }
            }
            return;
        }
        // an unfamiliar dragon: decide how to meet it
        float reactRange = 16.0F + 28.0F * p.initiative();
        CaraxesEntity best = null;
        double bestGap = Double.MAX_VALUE;
        for (CaraxesEntity c : this.dragonsNear) {
            double g = this.gap(c);
            if (this.familiarity(c) < 0.5F && !this.sameOwner(c) && !this.onCooldown(c) && g < bestGap) {
                best = c;
                bestGap = g;
            }
        }
        if (best == null) {
            return;
        }
        this.alert = Math.max(this.alert, 30.0F);
        if (bestGap > reactRange) {
            // it waits for the other to come closer; meanwhile it keeps an eye on it
            if (this.focus == null) {
                this.lookAt(best, 40);
            }
            return;
        }
        this.startEncounter(best, this.chooseEncounter(best));
    }

    /** Weighs how to meet an unfamiliar dragon: two different personalities give two different answers. */
    private Encounter chooseEncounter(CaraxesEntity c) {
        Personality p = this.personality();
        float danger = this.danger(c);
        float r = this.rankVs(c);
        boolean territory = this.inTerritory() && p.territoriality() > 0.45F;
        float challenge = 0.6F * p.aggression() + 0.45F * p.dominance() + (territory ? 0.45F * p.territoriality() : 0.0F)
            + this.anger / 120.0F - 0.3F * p.friendliness() - Math.max(0.0F, danger - 1.0F) * 0.6F + 0.15F * r;
        float intimidate = 0.5F * p.dominance() + (territory ? 0.3F : 0.0F) + 0.2F * p.aggression() - 0.2F * p.friendliness() + 0.1F * r;
        float avoid = 0.55F * (1.0F - p.courage()) + 0.25F * p.caution() + (p.has(Trait.SOLITARY) ? 0.25F : 0.0F)
            + (p.has(Trait.SUBMISSIVE) ? 0.3F : 0.0F) + Math.max(0.0F, danger - 1.0F) * 0.5F - 0.15F * r;
        float approach = 0.55F * p.curiosity() + 0.3F * p.sociability() + 0.4F * p.friendliness() + 0.15F * p.initiative();
        float observe = 0.5F * p.caution() + 0.25F;
        if (this.d.isTame()) {
            challenge -= 0.4F; // a tamed dragon does not pick fights on its own
        }
        Encounter best = Encounter.OBSERVE;
        float bestScore = observe + this.noise();
        float s;
        if ((s = approach + this.noise()) > bestScore) {
            best = Encounter.APPROACH;
            bestScore = s;
        }
        if ((s = intimidate + this.noise()) > bestScore) {
            best = Encounter.INTIMIDATE;
            bestScore = s;
        }
        if ((s = challenge + this.noise()) > bestScore) {
            best = Encounter.CHALLENGE;
            bestScore = s;
        }
        if ((s = avoid + this.noise()) > bestScore) {
            best = Encounter.AVOID;
        }
        return best;
    }

    private float noise() {
        return (this.d.getRandom().nextFloat() - 0.5F) * 0.3F;
    }

    private void startEncounter(CaraxesEntity c, Encounter e) {
        this.other = c;
        this.encounter = e;
        this.setCooldown(c, 1600);
        this.set(Activity.ENCOUNTER, e == Encounter.OBSERVE ? 120 + this.d.getRandom().nextInt(120) : 500);
    }

    @Nullable
    public CaraxesEntity favourite() {
        CaraxesEntity best = null;
        float bestFam = 0.6F;
        for (CaraxesEntity c : this.dragonsNear) {
            float f = this.familiarity(c);
            if (f > bestFam) {
                bestFam = f;
                best = c;
            }
        }
        return best;
    }

    private boolean onCooldown(Entity e) {
        Long until = this.cooldown.get(e.getUUID());
        return until != null && until > this.d.level().getGameTime();
    }

    public void setCooldown(Entity e, int ticks) {
        this.cooldown.put(e.getUUID(), this.d.level().getGameTime() + ticks);
    }

    public void lookAt(Entity e, int ticks) {
        this.focus = e;
        this.focusPos = null;
        this.focusTicks = ticks;
    }

    public void lookAt(Vec3 pos, int ticks) {
        this.focus = null;
        this.focusPos = pos;
        this.focusTicks = ticks;
    }

    private void startle(Entity e, float strength) {
        Personality p = this.personality();
        this.alert = Math.min(100.0F, this.alert + 25.0F * strength);
        this.fear = Math.min(100.0F, this.fear + 18.0F * strength * p.fearfulness() * (1.0F - p.courage()));
        if (this.focus == null) {
            this.lookAt(e, 30);
        }
    }

    // ---- combat decisions ------------------------------------------------------------------------------------------

    private void updateCombat() {
        Personality p = this.personality();
        LivingEntity target = this.d.getTarget();
        if (target != null && !this.stillWantsToFight(target)) {
            this.clearCombat();
            target = null;
        }
        if (this.activity == Activity.FLEE) {
            boolean safe = this.fleePos() == null
                || this.fleeFrom != null && (!this.fleeFrom.isAlive() || this.fleeFrom.distanceTo(this.d) > 56.0F)
                || this.fleeTicks <= 0 && this.fear < 35.0F;
            if (safe) {
                this.fleeFrom = null;
                this.fleePos = null;
                this.finish(Activity.FLEE);
            }
            return;
        }
        if (target != null) {
            return;
        }
        if (this.fear > 60.0F + 35.0F * p.courage() && this.pendingThreat != null) {
            this.flee(this.pendingThreat, 200);
            return;
        }

        // 1. it was attacked
        LivingEntity attacker = this.d.getLastHurtByMob();
        if (attacker != null && attacker.isAlive() && this.d.tickCount - this.d.getLastHurtByMobTimestamp() < 200
            && !this.isOwner(attacker) && !this.isCompanion(attacker)) {
            float threshold = 8.0F + 12.0F * p.tolerance();
            if (this.anger >= threshold || this.grudge.getOrDefault(attacker.getUUID(), 0.0F) > 35.0F) {
                if (this.engage(attacker, TargetReason.SELF_DEFENSE)) {
                    return;
                }
            }
        }

        // 2. its owner is in trouble, or picked a fight
        LivingEntity owner = this.d.getOwner();
        if (owner != null && owner.distanceTo(this.d) < 48.0F) {
            float will = p.protectiveness() + 0.3F * this.bond;
            LivingEntity hurtOwner = owner.getLastHurtByMob();
            if (hurtOwner != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 120 && this.mayFightFor(hurtOwner)
                && (will > 0.42F || hurtOwner instanceof Enemy) && this.engage(hurtOwner, TargetReason.DEFEND_OWNER)) {
                return;
            }
            LivingEntity ownerTarget = owner.getLastHurtMob();
            if (ownerTarget != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && this.mayFightFor(ownerTarget)
                && (ownerTarget instanceof Enemy || ownerTarget instanceof Player || ownerTarget instanceof CaraxesEntity) && will > 0.5F
                && this.engage(ownerTarget, TargetReason.DEFEND_OWNER)) {
                return;
            }
        }

        // 3. a companion is attacked
        if (p.protectiveness() > 0.5F || p.sociability() > 0.7F) {
            for (CaraxesEntity c : this.dragonsNear) {
                if (!this.isCompanion(c) || c.distanceTo(this.d) > 40.0F) {
                    continue;
                }
                LivingEntity x = c.getLastHurtByMob();
                if (x != null && c.tickCount - c.getLastHurtByMobTimestamp() < 100 && x != this.d && this.mayFightFor(x)
                    && this.engage(x, TargetReason.DEFEND_COMPANION)) {
                    return;
                }
            }
        }

        // 4. a hostile creature: only real threats, not everything that moves
        LivingEntity threat = this.pendingThreat;
        float score = this.pendingThreatScore;
        if (threat != null && score > 0.0F && !this.onCooldown(threat)) {
            boolean fight;
            if (score >= 2.0F) {
                fight = true;
            } else if (score >= 0.9F) {
                fight = p.aggression() > 0.5F || p.protectiveness() > 0.7F && this.d.isTame()
                    || p.territoriality() > 0.6F && this.inTerritory() || this.anger > 35.0F || this.mood == Mood.ANGRY;
            } else {
                fight = this.anger > 60.0F && p.aggression() > 0.6F;
            }
            if (fight) {
                this.engage(threat, TargetReason.THREAT);
            } else if (threat instanceof Creeper && this.gap(threat) < 6.0 && p.caution() > 0.35F) {
                this.flee(threat, 80);
            }
        }
    }

    private boolean mayFightFor(LivingEntity e) {
        return e != this.d && e.isAlive() && !this.isOwner(e) && !this.isOwnersPet(e) && !this.isCompanion(e)
            && !(e instanceof Player pl && (pl.isCreative() || pl.isSpectator()));
    }

    private boolean stillWantsToFight(LivingEntity target) {
        Personality p = this.personality();
        if (!target.isAlive() || target.isRemoved() || target.level() != this.d.level()) {
            return false;
        }
        if (target instanceof Player pl && (pl.isCreative() || pl.isSpectator())) {
            return false;
        }
        if (this.reason == null) {
            // a target set from outside (another mod, a command): treat it as self defence
            this.reason = TargetReason.SELF_DEFENSE;
        }
        this.combatTicks += THINK_INTERVAL;
        double dist = this.d.distanceTo(target);
        if (dist > 72.0) {
            return false;
        }
        Vec3 leash = this.leash();
        if (leash != null && target.position().distanceTo(leash) > 30.0 + this.d.getBbWidth()) {
            return false;
        }
        switch (this.reason) {
            case OWNER_WARNING:
                return this.snaps < 1 && this.combatTicks < 160;
            case RIVAL:
                if (target instanceof CaraxesEntity rival && rival.mind().isFleeing()) {
                    // it won: the other one gives way, and both remember it
                    this.addRank(rival, 1.0F);
                    rival.mind().addRank(this.d, -1.0F);
                    this.anger *= 0.4F;
                    return false;
                }
                if (this.anger < 12.0F && this.combatTicks > 300) {
                    return false;
                }
                break;
            case INTRUDER:
                if (this.combatTicks > 200 && (this.anger < 15.0F || target.distanceTo(this.d) > 32.0F)) {
                    return false;
                }
                break;
            case THREAT:
                if (target instanceof Mob m && m.getTarget() == null && this.gap(target) > 14.0 && this.combatTicks > 200) {
                    return false;
                }
                break;
            default:
                if (this.combatTicks > 900 && this.anger < 10.0F) {
                    return false;
                }
        }
        // is it still a fight worth having?
        float danger = this.danger(target);
        float hp = this.d.getHealth() / this.d.getMaxHealth();
        float retreatAt = 0.12F + 0.38F * (1.0F - p.courage()) + (this.mood == Mood.EXHAUSTED ? 0.1F : 0.0F);
        boolean defending = this.reason == TargetReason.DEFEND_OWNER && p.protectiveness() > 0.7F;
        if (hp < retreatAt && danger > 0.25F && !defending) {
            this.flee(target, 300);
            return false;
        }
        if (danger > this.dangerLimit() * 1.25F && !defending) {
            this.flee(target, 240);
            return false;
        }
        return true;
    }

    private float dangerLimit() {
        Personality p = this.personality();
        return 0.75F + 1.25F * p.courage() + this.anger / 200.0F;
    }

    /** Where a staying or following dragon must not stray too far from while fighting. */
    @Nullable
    private Vec3 leash() {
        if (!this.d.isTame()) {
            return null;
        }
        if (this.d.getCommand() == DragonCommand.STAY) {
            return this.stayPos;
        }
        if (this.d.getCommand() == DragonCommand.FOLLOW) {
            LivingEntity owner = this.d.getOwner();
            return owner != null ? owner.position() : null;
        }
        return null;
    }

    /** Starts a fight with {@code target} unless it judges the opponent too dangerous. */
    public boolean engage(LivingEntity target, TargetReason why) {
        if (target == this.d || !target.isAlive() || this.d.isRidden() || !this.d.canAttack(target)) {
            return false;
        }
        if (why != TargetReason.OWNER_WARNING && !this.mayFightFor(target)) {
            return false;
        }
        Personality p = this.personality();
        float danger = this.danger(target);
        boolean defending = why == TargetReason.DEFEND_OWNER && p.protectiveness() > 0.7F;
        if (danger > this.dangerLimit() && !defending && why != TargetReason.OWNER_WARNING) {
            // reconsiders: too strong for it
            this.alert = 100.0F;
            this.lookAt(target, 80);
            if (p.caution() > 0.45F || this.fear + danger * 25.0F > 45.0F) {
                this.flee(target, 200);
            }
            return false;
        }
        this.reason = why;
        this.combatTicks = 0;
        this.snaps = 0;
        this.d.setTarget(target);
        this.d.wakeUp(600);
        this.lookAt(target, 100);
        this.set(Activity.COMBAT, 99999);
        this.anger = Math.max(this.anger, why == TargetReason.OWNER_WARNING ? 20.0F : 40.0F);
        this.other = null;
        this.encounter = null;
        if (target instanceof CaraxesEntity rival && why != TargetReason.OWNER_WARNING) {
            rival.mind().onChallenged(this.d);
        }
        return true;
    }

    public void clearCombat() {
        if (this.d.getTarget() != null) {
            this.d.setTarget(null);
        }
        this.reason = null;
        if (this.activity == Activity.COMBAT) {
            this.finish(Activity.COMBAT);
        }
    }

    public void flee(Entity from, int ticks) {
        this.d.setTarget(null);
        this.reason = null;
        this.fleeFrom = from;
        this.fleePos = null;
        this.fleeTicks = ticks;
        this.fear = Math.max(this.fear, 60.0F);
        this.other = null;
        this.encounter = null;
        this.set(Activity.FLEE, 99999);
    }

    public void fleeFromPos(Vec3 pos, int ticks) {
        this.d.setTarget(null);
        this.reason = null;
        this.fleeFrom = null;
        this.fleePos = pos;
        this.fleeTicks = ticks;
        this.fear = Math.max(this.fear, 60.0F);
        this.set(Activity.FLEE, 99999);
    }

    /** Called by the combat goal after each bite. */
    public void onBite(LivingEntity target) {
        this.snaps++;
        if (this.reason == TargetReason.OWNER_WARNING) {
            this.anger *= 0.45F;
            this.ownerHits = 0;
        }
    }

    // ---- events from the outside ----------------------------------------------------------------------------------

    /** It was hurt by {@code attacker} (may be null for falls, fire, ...). */
    public void onHurt(@Nullable Entity attacker, float amount) {
        Personality p = this.personality();
        this.alert = 100.0F;
        if (!(attacker instanceof LivingEntity living) || attacker == this.d || this.d.hasPassenger(attacker)) {
            this.fear = Math.min(100.0F, this.fear + amount / this.d.getMaxHealth() * 150.0F * p.fearfulness());
            return;
        }
        this.lookAt(living, 80);
        if (this.isOwner(living)) {
            this.onOwnerHit(living, amount);
            return;
        }
        if (this.isCompanion(living)) {
            this.irritation = Math.min(100.0F, this.irritation + 10.0F * p.temper());
            return;
        }
        float danger = this.danger(living);
        float share = amount / this.d.getMaxHealth();
        this.anger = Math.min(100.0F, this.anger + (10.0F + amount * 1.5F) * p.temper() + (share > 0.08F ? 25.0F : 0.0F));
        this.fear = Math.min(100.0F, this.fear + share * 350.0F * p.fearfulness() * (danger > 1.0F ? 1.5F : 0.6F));
        this.grudge.merge(living.getUUID(), 10.0F + amount * 2.0F, Float::sum);
        this.d.wakeUp(1200);
        if (this.d.getTarget() == null && this.activity != Activity.FLEE) {
            float threshold = 8.0F + 12.0F * p.tolerance();
            if (this.anger < threshold && this.fear < 50.0F) {
                // not yet: it turns, bares its teeth and warns
                this.d.warn(living);
            }
        }
        if (living instanceof CaraxesEntity rival && this.d.getTarget() == null) {
            this.addRank(rival, -0.2F);
        }
        this.thinkNow();
    }

    private void onOwnerHit(LivingEntity owner, float amount) {
        Personality p = this.personality();
        long now = this.d.level().getGameTime();
        this.bond = Math.max(0.0F, this.bond - 0.04F);
        this.ownerHits++;
        this.ownerHitTime = now;
        this.anger = Math.min(100.0F, this.anger + 10.0F * p.temper() * (1.25F - this.bond));
        this.fear = Math.min(100.0F, this.fear + 8.0F * p.fearfulness() * (1.0F - p.courage()));
        if (this.fear > 50.0F && p.courage() < 0.45F) {
            this.flee(owner, 100);
        } else if (this.ownerHits > Math.max(1, p.tolerance()) || this.anger > 70.0F) {
            // enough: one warning snap
            this.engage(owner, TargetReason.OWNER_WARNING);
        } else {
            this.d.warn(owner);
        }
    }

    /** Its sleep or rest was disturbed by {@code who}. */
    public void onDisturbed(Entity who) {
        Personality p = this.personality();
        long now = this.d.level().getGameTime();
        this.disturbances = now - this.lastDisturb < 3600L ? this.disturbances + 1 : 1;
        this.lastDisturb = now;
        this.irritation = Math.min(100.0F, this.irritation + 12.0F * p.temper() * this.disturbances);
        this.alert = Math.max(this.alert, 60.0F);
        this.lookAt(who, 80);
        if (this.disturbances >= 2) {
            this.d.warn(who);
        }
        if (this.disturbances >= 3 && who instanceof LivingEntity living && !this.isOwner(living) && !this.d.isTame()
            && (p.has(Trait.SHORT_TEMPERED) || p.aggression() > 0.6F)) {
            this.engage(living, TargetReason.INTRUDER);
        }
    }

    /** It heard something: an explosion, a shot, a roar, ... {@code loudness} 0..1. */
    public void onSound(Vec3 pos, float loudness) {
        Personality p = this.personality();
        if (this.d.isAsleep()) {
            if (loudness > 0.6F || p.has(Trait.SKITTISH) || p.has(Trait.CAUTIOUS) && loudness > 0.3F) {
                this.d.wakeUp(600);
            } else {
                return;
            }
        }
        this.alert = Math.min(100.0F, this.alert + 55.0F * loudness);
        this.fear = Math.min(100.0F, this.fear + 40.0F * loudness * p.fearfulness() * (1.0F - p.courage()));
        if (this.focus == null || loudness > 0.5F) {
            this.lookAt(pos, 50);
        }
        if (this.d.getTarget() != null || this.isFleeing()) {
            return;
        }
        if (this.fear > 45.0F && p.courage() < 0.45F) {
            // it bolts
            this.fleeFromPos(pos, (int)(100 + 120 * loudness));
        } else if (p.curiosity() > 0.55F && loudness < 0.9F && this.investigate == null && this.fear < 30.0F) {
            // it goes to see what that was
            this.curiosity = Math.min(100.0F, this.curiosity + 50.0F * loudness * p.curiosity());
            this.investigatePos = pos;
            this.interrupt();
        } else if (loudness > 0.3F && p.caution() > 0.4F) {
            this.interrupt();
        }
    }

    /** {@code by} roared at it to make it back off. */
    public void onIntimidated(CaraxesEntity by) {
        Personality p = this.personality();
        this.alert = 100.0F;
        this.lookAt(by, 100);
        if (this.d.getTarget() != null || this.isFleeing()) {
            return;
        }
        float mine = this.power(p) + 0.2F * this.rankVs(by) + this.anger / 200.0F;
        Personality q = by.mind().personality();
        // the challenger's character, weighted by how big and strong it is next to this one
        float theirs = by.mind().power(q) * (float)Math.sqrt(Math.max(0.25F, this.danger(by)));
        this.anger = Math.min(100.0F, this.anger + 20.0F * p.aggression() * p.temper());
        this.fear = Math.min(100.0F, this.fear + Math.max(0.0F, theirs - mine) * 60.0F * p.fearfulness());
        if (this.d.isTame() && this.d.getCommand() != DragonCommand.FREE_ROAM) {
            return;
        }
        if (mine + this.noise() > theirs) {
            // it stands its ground
            if (p.aggression() > 0.5F && !this.d.isTame()) {
                this.engage(by, TargetReason.RIVAL);
            } else {
                this.startEncounter(by, Encounter.INTIMIDATE);
            }
        } else {
            // it gives way
            this.addRank(by, -1.0F);
            by.mind().addRank(this.d, 1.0F);
            this.avoid = by;
            this.startEncounter(by, Encounter.AVOID);
        }
    }

    /** {@code by} came up to it to have a look. */
    public void onApproached(CaraxesEntity by) {
        Personality p = this.personality();
        this.alert = Math.max(this.alert, 50.0F);
        this.lookAt(by, 120);
        if (this.d.getTarget() != null || this.isFleeing() || this.activity == Activity.ENCOUNTER) {
            return;
        }
        if (this.d.isTame() && this.d.getCommand() != DragonCommand.FREE_ROAM) {
            return;
        }
        if (this.inTerritory() && p.territoriality() > 0.6F && this.familiarity(by) < 0.4F) {
            this.startEncounter(by, Encounter.INTIMIDATE);
        } else if (p.fearfulness() > 1.4F && this.danger(by) > 0.9F) {
            this.startEncounter(by, Encounter.AVOID);
        } else if (p.friendliness() > 0.5F || p.sociability() > 0.6F) {
            this.addFamiliarity(by, 0.1F);
            this.startEncounter(by, Encounter.APPROACH);
        }
    }

    /** {@code by} attacked it in a dragon fight. */
    void onChallenged(CaraxesEntity by) {
        this.alert = 100.0F;
        this.lookAt(by, 100);
    }

    private float power(Personality p) {
        return 0.5F * p.dominance() + 0.3F * p.courage() + 0.3F * p.aggression();
    }

    /** Called when the encounter goal finished one step; lets the dragons learn about each other. */
    public void encounterResult(CaraxesEntity c, Encounter e) {
        switch (e) {
            case APPROACH -> {
                this.addFamiliarity(c, 0.15F);
                c.mind().addFamiliarity(this.d, 0.1F);
            }
            case OBSERVE -> this.addFamiliarity(c, 0.05F);
            default -> {
            }
        }
    }

    /** Its roar either made {@code c} give way ({@code won}) or did not. */
    public void intimidated(CaraxesEntity c, boolean won) {
        if (won) {
            this.addRank(c, 1.0F);
            c.mind().addRank(this.d, -1.0F);
            this.anger *= 0.5F;
        } else {
            this.addRank(c, -0.3F);
        }
        this.setCooldown(c, 2400);
    }

    /** It ate from a player's hand. */
    public void onFed(Player by) {
        this.addFamiliarity(by, 0.15F);
        this.anger = Math.max(0.0F, this.anger - 30.0F);
        this.irritation = Math.max(0.0F, this.irritation - 40.0F);
        this.fear = Math.max(0.0F, this.fear - 30.0F);
        this.grudge.remove(by.getUUID());
        if (this.isOwner(by)) {
            this.bond = Math.min(1.0F, this.bond + 0.05F);
        }
    }

    public void onTamed(Player by) {
        this.bond = Math.max(this.bond, 0.3F);
        this.familiar.put(by.getUUID(), 1.0F);
        this.grudge.remove(by.getUUID());
        this.anger = 0.0F;
        this.irritation = 0.0F;
        this.fear = 0.0F;
        this.clearCombat();
    }

    public void onRidden() {
        this.bond = Math.min(1.0F, this.bond + 0.0006F);
    }

    /** How likely it is to obey right now. */
    public float willingness() {
        Personality p = this.personality();
        float w = p.obedience() * (0.6F + 0.5F * this.bond);
        if (this.mood == Mood.IRRITATED) {
            w -= 0.25F;
        } else if (this.mood == Mood.ANGRY) {
            w -= 0.45F;
        } else if (this.mood == Mood.CURIOUS && p.has(Trait.STUBBORN)) {
            w -= 0.2F;
        }
        return w;
    }

    public void onCommand(DragonCommand cmd) {
        if (cmd == DragonCommand.STAY) {
            this.stayPos = this.d.position();
        } else if (cmd == DragonCommand.FREE_ROAM) {
            this.home = this.d.blockPosition();
        }
        this.other = null;
        this.encounter = null;
        this.companion = null;
        this.investigate = null;
        this.investigatePos = null;
        if (this.activity != Activity.COMBAT && this.activity != Activity.FLEE) {
            this.activityDone = true;
        }
        this.thinkNow();
    }

    // ---- mood ------------------------------------------------------------------------------------------------------

    private void updateMood() {
        Mood m;
        if (this.d.isExhausted() || this.d.getStamina() < 12.0F) {
            m = Mood.EXHAUSTED;
        } else if (this.activity == Activity.FLEE || this.fear >= 60.0F) {
            m = Mood.FRIGHTENED;
        } else if (this.d.getTarget() != null && (this.reason == TargetReason.DEFEND_OWNER || this.reason == TargetReason.DEFEND_COMPANION)) {
            m = Mood.DEFENSIVE;
        } else if (this.anger >= 55.0F || this.d.getTarget() != null) {
            m = Mood.ANGRY;
        } else if (this.irritation >= 35.0F || this.anger >= 25.0F) {
            m = Mood.IRRITATED;
        } else if (this.alert >= 40.0F || this.activity == Activity.WATCH) {
            m = Mood.ALERT;
        } else if (this.curiosity >= 35.0F || this.activity == Activity.INVESTIGATE) {
            m = Mood.CURIOUS;
        } else {
            m = Mood.RELAXED;
        }
        this.mood = m;
    }

    /** Calm enough to lie down and sleep. */
    public boolean canRest() {
        return (this.mood == Mood.RELAXED || this.mood == Mood.EXHAUSTED || this.mood == Mood.CURIOUS && this.curiosity < 45.0F)
            && this.d.getTarget() == null && !this.isFleeing() && this.alert < 40.0F;
    }

    // ---- activities ------------------------------------------------------------------------------------------------

    private void set(Activity a, int length) {
        if (this.activity != a) {
            this.activityTicks = 0;
        }
        this.activity = a;
        this.activityLength = length;
        this.activityDone = false;
    }

    /** The goal for {@code a} is done with it. */
    public void finish(Activity a) {
        if (this.activity == a) {
            this.activityDone = true;
            if (a == Activity.ENCOUNTER) {
                this.other = null;
                this.encounter = null;
                this.avoid = null;
            } else if (a == Activity.INVESTIGATE) {
                if (this.investigate != null) {
                    this.setCooldown(this.investigate, 2400);
                    this.addFamiliarity(this.investigate, 0.1F);
                }
                this.investigate = null;
                this.investigatePos = null;
                this.curiosity *= 0.3F;
            } else if (a == Activity.SOCIALIZE) {
                this.companion = null;
            } else if (a == Activity.SOLITUDE) {
                this.avoid = null;
            }
        }
    }

    /** Turns an ongoing encounter into another kind (observe -> approach, intimidate -> challenge, ...). */
    public void escalate(Encounter e) {
        if (this.other != null) {
            if (e == Encounter.CHALLENGE) {
                this.engage(this.other, TargetReason.RIVAL);
            } else {
                this.encounter = e;
                this.activityTicks = 0;
                this.activityLength = 500;
            }
        }
    }

    private boolean activityFinished() {
        if (this.activityDone) {
            return true;
        }
        switch (this.activity) {
            case COMBAT:
                return this.d.getTarget() == null;
            case FLEE:
                return this.fleePos() == null;
            case FOLLOW:
                return !this.d.isTame() || this.d.getCommand() != DragonCommand.FOLLOW;
            case STAY:
                return !this.d.isTame() || this.d.getCommand() != DragonCommand.STAY;
            case ENCOUNTER:
                return this.other == null || !this.other.isAlive() || this.activityTicks > this.activityLength;
            default:
                // a command overrides whatever it was doing
                if (this.d.isTame() && this.d.getCommand() != DragonCommand.FREE_ROAM) {
                    return true;
                }
                return this.activityTicks > this.activityLength;
        }
    }

    private void chooseActivity() {
        Personality p = this.personality();
        net.minecraft.util.RandomSource rnd = this.d.getRandom();
        if (this.d.getTarget() != null) {
            this.set(Activity.COMBAT, 99999);
            return;
        }
        if (this.fleePos() != null && this.fleeTicks > 0) {
            this.set(Activity.FLEE, 99999);
            return;
        }
        DragonCommand cmd = this.d.isTame() ? this.d.getCommand() : DragonCommand.FREE_ROAM;
        if (cmd == DragonCommand.STAY) {
            if (this.stayPos == null) {
                this.stayPos = this.d.position();
            }
            this.set(Activity.STAY, 99999);
            return;
        }
        if (cmd == DragonCommand.FOLLOW) {
            this.set(Activity.FOLLOW, 99999);
            return;
        }
        if (this.other != null && this.encounter != null && this.other.isAlive()) {
            this.set(Activity.ENCOUNTER, 500);
            return;
        }
        if (this.d.isExhausted() || this.d.getStamina() < 35.0F) {
            this.set(Activity.REST, 400 + rnd.nextInt(400));
            return;
        }
        if (this.alert >= 50.0F && this.focusPos() != null && p.caution() > 0.4F) {
            this.set(Activity.WATCH, 80 + rnd.nextInt(100));
            return;
        }
        if (this.investigate != null || this.investigatePos != null) {
            if (p.caution() > 0.55F && this.activity != Activity.WATCH && rnd.nextFloat() < 0.6F) {
                // a cautious one watches for a while before it goes to look
                Vec3 at = this.investigatePos();
                if (at != null) {
                    this.lookAt(at, 120);
                }
                this.set(Activity.WATCH, 100 + rnd.nextInt(80));
                return;
            }
            this.set(Activity.INVESTIGATE, 500);
            return;
        }
        if (this.crowd >= 2 && p.sociability() < 0.35F) {
            this.set(Activity.SOLITUDE, 600);
            return;
        }
        CaraxesEntity friend = this.favourite();
        if (friend != null && p.sociability() > 0.5F && this.gap(friend) > 10.0 && rnd.nextFloat() < p.sociability()) {
            this.companion = friend;
            this.set(Activity.SOCIALIZE, 900 + rnd.nextInt(900));
            return;
        }
        float lazy = p.laziness();
        float roll = rnd.nextFloat();
        if (roll < lazy * 0.55F) {
            this.set(Activity.REST, (int)(500 + 1900 * lazy * rnd.nextFloat()));
        } else if (roll < lazy * 0.55F + 0.22F) {
            this.set(Activity.IDLE, 80 + rnd.nextInt(220));
        } else {
            this.set(Activity.WANDER, 1400);
        }
    }

    // ---- saving ----------------------------------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Personality", this.personality().save());
        tag.putFloat("Bond", this.bond);
        if (this.home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(this.home));
        }
        if (this.stayPos != null) {
            tag.putDouble("StayX", this.stayPos.x);
            tag.putDouble("StayY", this.stayPos.y);
            tag.putDouble("StayZ", this.stayPos.z);
        }
        tag.put("Familiar", saveMap(this.familiar));
        tag.put("Rank", saveMap(this.rank));
        return tag;
    }

    public void load(CompoundTag tag) {
        if (tag.contains("Personality")) {
            this.personality = Personality.load(tag.getCompound("Personality"));
        }
        this.bond = tag.contains("Bond") ? tag.getFloat("Bond") : this.bond;
        if (tag.contains("Home")) {
            this.home = NbtUtils.readBlockPos(tag.getCompound("Home"));
        }
        if (tag.contains("StayX")) {
            this.stayPos = new Vec3(tag.getDouble("StayX"), tag.getDouble("StayY"), tag.getDouble("StayZ"));
        }
        loadMap(tag.getList("Familiar", Tag.TAG_COMPOUND), this.familiar);
        loadMap(tag.getList("Rank", Tag.TAG_COMPOUND), this.rank);
    }

    private static ListTag saveMap(Map<UUID, Float> map) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Float> e : map.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", e.getKey());
            c.putFloat("V", e.getValue());
            list.add(c);
        }
        return list;
    }

    private static void loadMap(ListTag list, Map<UUID, Float> map) {
        map.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (c.hasUUID("Id")) {
                map.put(c.getUUID("Id"), c.getFloat("V"));
            }
        }
    }

    public String debug() {
        return String.format("%s %s anger=%.0f fear=%.0f irr=%.0f alert=%.0f cur=%.0f target=%s reason=%s enc=%s",
            this.activity, this.mood, this.anger, this.fear, this.irritation, this.alert, this.curiosity,
            this.d.getTarget() == null ? "-" : this.d.getTarget().getType().toShortString(), this.reason, this.encounter);
    }
}
