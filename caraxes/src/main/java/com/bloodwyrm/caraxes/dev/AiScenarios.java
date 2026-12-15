package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.Activity;
import com.bloodwyrm.caraxes.entity.ai.DragonAction;
import com.bloodwyrm.caraxes.entity.ai.DragonCommand;
import com.bloodwyrm.caraxes.entity.ai.DragonMind;
import com.bloodwyrm.caraxes.entity.ai.Mood;
import com.bloodwyrm.caraxes.entity.ai.Personality;
import com.bloodwyrm.caraxes.entity.ai.Personality.Trait;
import com.bloodwyrm.caraxes.entity.ai.TargetReason;
import com.bloodwyrm.caraxes.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Headless behaviour scenarios for the dragon AI ({@code -Dcaraxes.devtests.run=ai_walkfly:0:ai,...}). Each one builds
 * a flat arena, places dragons with fixed personalities, plays out a situation and logs {@code CXAI <name> RESULT}.
 */
final class AiScenarios {
    private static final List<Scenario> ACTIVE = new ArrayList<>();

    private AiScenarios() {
    }

    static int running() {
        int n = 0;
        for (Scenario s : ACTIVE) {
            if (!s.done) {
                n++;
            }
        }
        return n;
    }

    static boolean any() {
        return !ACTIVE.isEmpty();
    }

    static void start(ServerLevel level, int index, String name) {
        Scenario s = switch (name) {
            case "walkfly" -> new WalkFly();
            case "turn" -> new Turn();
            case "follow" -> new Follow();
            case "stay" -> new Stay();
            case "ownerhits" -> new OwnerHits();
            case "stranger" -> new Stranger();
            case "hostiles" -> new Hostiles();
            case "encounter" -> new Encounter();
            case "friends" -> new Friends();
            case "fire" -> new Fire();
            case "sound" -> new Sound();
            case "jet" -> new JetAim();
            default -> null;
        };
        if (s == null) {
            CaraxesMod.LOGGER.info("CXAI {} RESULT FAIL unknown scenario", name);
            return;
        }
        s.name = name;
        s.level = level;
        BlockPos spawn = level.getSharedSpawnPos();
        s.ox = spawn.getX() + 400 * (index + 1);
        s.oz = spawn.getZ() + 700;
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(6000L);
        s.arena(72);
        s.setup();
        ACTIVE.add(s);
        CaraxesMod.LOGGER.info("CXAI {} start at {} {}", name, s.ox, s.oz);
    }

    static void tickAll() {
        for (Scenario s : ACTIVE) {
            if (!s.done) {
                s.t++;
                try {
                    s.tick();
                } catch (RuntimeException e) {
                    CaraxesMod.LOGGER.error("CXAI {} crashed", s.name, e);
                    s.finish(false, "exception " + e);
                }
                if (!s.done && s.t >= s.limit) {
                    s.timeout();
                }
            }
        }
    }

    // ---- scenario base ---------------------------------------------------------------------------------------------

    abstract static class Scenario {
        String name;
        ServerLevel level;
        int ox;
        int oz;
        int base;
        int t;
        int limit = 1200;
        boolean done;
        final List<Entity> spawned = new ArrayList<>();

        abstract void setup();

        abstract void tick();

        void timeout() {
            this.finish(false, "timed out");
        }

        void arena(int r) {
            for (int cx = this.ox - r - 32 >> 4; cx <= this.ox + r + 32 >> 4; cx++) {
                for (int cz = this.oz - r - 32 >> 4; cz <= this.oz + r + 32 >> 4; cz++) {
                    this.level.setChunkForced(cx, cz, true);
                    this.level.getChunk(cx, cz);
                }
            }
            this.base = Mth.clamp(this.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, this.ox, this.oz), this.level.getMinBuildHeight() + 4, 140);
            fill(this.level, this.ox - r, this.base - 3, this.oz - r, this.ox + r, this.base - 2, this.oz + r, Blocks.STONE.defaultBlockState());
            fill(this.level, this.ox - r, this.base - 1, this.oz - r, this.ox + r, this.base - 1, this.oz + r, Blocks.GRASS_BLOCK.defaultBlockState());
            fill(this.level, this.ox - r, this.base, this.oz - r, this.ox + r, this.base + 40, this.oz + r, Blocks.AIR.defaultBlockState());
        }

        Vec3 at(double dx, double dz) {
            return new Vec3(this.ox + 0.5 + dx, this.base, this.oz + 0.5 + dz);
        }

        CaraxesEntity dragon(double dx, double dz, float yaw, long seed, Trait... traits) {
            CaraxesEntity d = (CaraxesEntity)((EntityType<?>)ModEntities.CARAXES.get()).create(this.level);
            Vec3 p = this.at(dx, dz);
            d.moveTo(p.x, p.y, p.z, yaw, 0.0F);
            d.setYBodyRot(yaw);
            d.setYHeadRot(yaw);
            d.mind().setPersonality(Personality.of(seed, traits));
            this.level.addFreshEntity(d);
            this.spawned.add(d);
            return d;
        }

        TestPlayer player(String nick, double dx, double dz) {
            TestPlayer p = new TestPlayer(this.level, new GameProfile(UUID.randomUUID(), nick));
            Vec3 at = this.at(dx, dz);
            p.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            this.level.addNewPlayer(p);
            this.spawned.add(p);
            return p;
        }

        <T extends Mob> T mob(EntityType<T> type, double dx, double dz) {
            T m = type.create(this.level);
            Vec3 p = this.at(dx, dz);
            m.moveTo(p.x, p.y, p.z, this.level.random.nextFloat() * 360.0F, 0.0F);
            m.finalizeSpawn(this.level, this.level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.COMMAND, null, null);
            m.setPersistenceRequired();
            this.level.addFreshEntity(m);
            this.spawned.add(m);
            return m;
        }

        void tame(CaraxesEntity d, TestPlayer owner) {
            d.setOwnerUUID(owner.getUUID());
            d.mind().onTamed(owner);
        }

        double flat(Entity a, Vec3 b) {
            double dx = a.getX() - b.x;
            double dz = a.getZ() - b.z;
            return Math.sqrt(dx * dx + dz * dz);
        }

        double flat(Entity a, Entity b) {
            return this.flat(a, b.position());
        }

        String state(CaraxesEntity d) {
            net.minecraft.world.level.pathfinder.Path path = d.getNavigation().getPath();
            return String.format("pos=(%.1f,%.1f,%.1f) fly=%s %s act=%s nav=%s path=%s spd=%.3f zza=%.2f v=%.3f ground=%s", d.getX() - this.ox, d.getY() - this.base,
                d.getZ() - this.oz, d.isFlying(), d.mind().debug(), d.getAction(), d.getNavigation().isInProgress(),
                path == null ? "-" : path.getNextNodeIndex() + "/" + path.getNodeCount() + (path.canReach() ? "" : "!"), d.getSpeed(), d.zza,
                d.getDeltaMovement().horizontalDistance(), d.onGround());
        }

        void log(String fmt, Object... args) {
            CaraxesMod.LOGGER.info("CXAI " + this.name + " t=" + this.t + " " + String.format(fmt, args));
        }

        void finish(boolean pass, String detail) {
            if (this.done) {
                return;
            }
            this.done = true;
            CaraxesMod.LOGGER.info("CXAI {} RESULT {} after {} ticks: {}", this.name, pass ? "PASS" : "FAIL", this.t, detail);
            for (Entity e : this.spawned) {
                if (e instanceof TestPlayer p) {
                    this.level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
                } else {
                    e.discard();
                }
            }
        }
    }

    /** A stand-in player that can be hurt and that the dragons can see. */
    static final class TestPlayer extends FakePlayer {
        TestPlayer(ServerLevel level, GameProfile profile) {
            super(level, profile);
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }

        @Override
        public void tick() {
            if (this.invulnerableTime > 0) {
                this.invulnerableTime--;
            }
            if (this.hurtTime > 0) {
                this.hurtTime--;
            }
        }

        void walkTo(Vec3 p) {
            this.moveTo(p.x, p.y, p.z, this.getYRot(), this.getXRot());
        }
    }

    // ---- movement --------------------------------------------------------------------------------------------------

    /** Close by it walks; far away it flies and lands near the spot. */
    static final class WalkFly extends Scenario {
        CaraxesEntity near;
        CaraxesEntity far;
        Vec3 nearGoal;
        Vec3 farGoal;
        boolean nearFlew;
        boolean farFlew;
        int nearAt = -1;
        int farAt = -1;

        @Override
        void setup() {
            this.limit = 1600;
            this.near = this.dragon(-40, -20, 0.0F, 1L, Trait.CALM);
            this.far = this.dragon(40, -62, 0.0F, 2L, Trait.CALM);
            this.near.debugNoWander = true;
            this.far.debugNoWander = true;
            this.nearGoal = this.at(-40, 12);
            this.farGoal = this.at(40, 62);
        }

        @Override
        void tick() {
            if (this.t % 20 == 1) {
                if (this.nearAt < 0) {
                    this.near.travelTo(this.nearGoal, 1.0, CaraxesEntity.Urgency.NORMAL);
                }
                if (this.farAt < 0) {
                    this.far.travelTo(this.farGoal, 1.0, CaraxesEntity.Urgency.NORMAL);
                }
            }
            this.nearFlew |= this.near.isFlying() || this.near.isPreparingTakeoff();
            this.farFlew |= this.far.isFlying() || this.far.isPreparingTakeoff();
            if (this.nearAt < 0 && this.flat(this.near, this.nearGoal) < 6.0 && !this.near.isFlying()) {
                this.nearAt = this.t;
            }
            if (this.farAt < 0 && this.flat(this.far, this.farGoal) < 14.0 && !this.far.isFlying() && this.far.onGround()) {
                this.farAt = this.t;
            }
            if (this.t % 100 == 0) {
                this.log("near %s | far %s", this.state(this.near), this.state(this.far));
            }
            if (this.nearAt >= 0 && this.farAt >= 0) {
                boolean pass = !this.nearFlew && this.farFlew;
                this.finish(pass, String.format("32 blocks: walked=%s in %d ticks; 124 blocks: flew=%s, landed %.1f from goal in %d ticks",
                    !this.nearFlew, this.nearAt, this.farFlew, this.flat(this.far, this.farGoal), this.farAt));
            }
        }

        @Override
        void timeout() {
            this.finish(false, String.format("near reached=%d flew=%s dist=%.1f, far reached=%d flew=%s dist=%.1f", this.nearAt, this.nearFlew,
                this.flat(this.near, this.nearGoal), this.farAt, this.farFlew, this.flat(this.far, this.farGoal)));
        }
    }

    /** Turning to a spot behind it: walks round in an arc instead of spinning on the spot. */
    static final class Turn extends Scenario {
        CaraxesEntity d;
        Vec3 goal;
        float lastYaw;
        float maxStep;
        int spinTicks;
        int turnTicks;
        double minDist = Double.MAX_VALUE;

        @Override
        void setup() {
            this.limit = 600;
            this.d = this.dragon(0, 0, 0.0F, 3L, Trait.CALM);
            this.d.debugNoWander = true;
            // facing +z; the goal is 16 blocks behind it
            this.goal = this.at(0, -16);
            this.lastYaw = 0.0F;
        }

        @Override
        void tick() {
            if (this.t < 10) {
                return;
            }
            if (this.t % 20 == 10) {
                this.d.travelTo(this.goal, 1.0, CaraxesEntity.Urgency.CASUAL);
            }
            float step = Math.abs(Mth.wrapDegrees(this.d.getYRot() - this.lastYaw));
            this.lastYaw = this.d.getYRot();
            double moved = Math.sqrt(Math.pow(this.d.getX() - this.d.xo, 2) + Math.pow(this.d.getZ() - this.d.zo, 2));
            if (step > 0.5F) {
                this.turnTicks++;
                this.maxStep = Math.max(this.maxStep, step);
                if (moved < 0.02) {
                    this.spinTicks++;
                }
            }
            if (this.t % 5 == 0 && this.t < 120 || this.t % 20 == 0) {
                this.log("%s yaw=%.1f body=%.1f", this.state(this.d), this.d.getYRot(), this.d.yBodyRot);
            }
            if (this.flat(this.d, this.goal) < 4.0 + this.d.getBbWidth() * 0.5) {
                boolean pass = this.spinTicks <= 6 && this.maxStep <= 6.0F;
                this.finish(pass, String.format("turned for %d ticks, %d of them on the spot, fastest %.1f deg/tick, flew=%s", this.turnTicks, this.spinTicks,
                    this.maxStep, this.d.isFlying()));
            }
        }
    }

    // ---- commands --------------------------------------------------------------------------------------------------

    /** Follows a walking owner on foot; flies after one who got far away. */
    static final class Follow extends Scenario {
        CaraxesEntity d;
        TestPlayer owner;
        boolean flewWalking;
        boolean flewFar;
        double maxGapWalking;
        String phase1 = "?";

        @Override
        void setup() {
            this.limit = 1800;
            this.d = this.dragon(0, -50, 0.0F, 4L, Trait.SOCIAL, Trait.FRIENDLY);
            this.owner = this.player("cx_owner", 0, -40);
            this.tame(this.d, this.owner);
            this.d.setCommand(DragonCommand.FOLLOW);
        }

        @Override
        void tick() {
            if (this.t < 400) {
                // the owner strolls 45 blocks along +z at walking pace
                if (this.t % 10 == 0 && this.t > 40) {
                    double z = Math.min(5.0, -40.0 + (this.t - 40) * 0.15);
                    this.owner.walkTo(this.at(0, z));
                }
                this.flewWalking |= this.d.isFlying() || this.d.isPreparingTakeoff();
            } else if (this.t == 700) {
                this.phase1 = String.format("walking phase: dist=%.1f flew=%s", this.flat(this.d, this.owner), this.flewWalking);
                this.log(this.phase1);
                this.owner.walkTo(this.at(60, 64));
            } else if (this.t > 700) {
                this.flewFar |= this.d.isFlying() || this.d.isPreparingTakeoff();
                if (this.t > 760 && this.flat(this.d, this.owner) < 22.0 && !this.d.isFlying() && this.d.onGround()) {
                    this.finish(!this.flewWalking && this.flewFar,
                        this.phase1 + String.format("; owner moved 64 blocks: flew=%s, now %.1f away", this.flewFar, this.flat(this.d, this.owner)));
                }
            }
            if (this.t % 100 == 0) {
                this.log("%s owner=(%.0f,%.0f) dist=%.1f", this.state(this.d), this.owner.getX() - this.ox, this.owner.getZ() - this.oz, this.flat(this.d, this.owner));
            }
        }

        @Override
        void timeout() {
            this.finish(false, this.phase1 + String.format("; far phase flew=%s dist=%.1f", this.flewFar, this.flat(this.d, this.owner)));
        }
    }

    /** Stays put while the owner walks off; defends itself when attacked, then goes back to its spot. */
    static final class Stay extends Scenario {
        CaraxesEntity d;
        TestPlayer owner;
        Vec3 spot;
        double maxAway;
        double maxAwayBeforeFight;
        int killedAt = -1;
        final List<Mob> husks = new ArrayList<>();

        @Override
        void setup() {
            this.limit = 1800;
            this.d = this.dragon(0, 0, 0.0F, 5L, Trait.PROTECTIVE, Trait.PATIENT);
            this.owner = this.player("cx_owner", 0, 10);
            this.tame(this.d, this.owner);
            this.d.setCommand(DragonCommand.STAY);
            this.spot = this.d.position();
        }

        @Override
        void tick() {
            double away = this.flat(this.d, this.spot);
            this.maxAway = Math.max(this.maxAway, away);
            if (this.t == 20) {
                this.owner.walkTo(this.at(0, 50));
            }
            if (this.t < 300) {
                this.maxAwayBeforeFight = Math.max(this.maxAwayBeforeFight, away);
            }
            if (this.t == 300) {
                for (int i = 0; i < 3; i++) {
                    Mob h = this.mob(EntityType.HUSK, -14 + i * 4, -14);
                    h.setTarget(this.d);
                    this.husks.add(h);
                }
            }
            if (this.t > 300 && this.killedAt < 0 && this.husks.stream().noneMatch(LivingEntity::isAlive)) {
                this.killedAt = this.t;
            }
            if (this.t % 100 == 0) {
                this.log("%s away=%.1f", this.state(this.d), away);
            }
            if (this.killedAt > 0 && this.t > this.killedAt + 40 && away < 5.0 + this.d.getBbWidth() * 0.5 && this.d.getTarget() == null) {
                boolean pass = this.maxAwayBeforeFight < 3.0 && this.maxAway < 34.0 + this.d.getBbWidth();
                this.finish(pass, String.format("stayed (max %.1f before the fight), fought up to %.1f away, husks dead at %d, back on its spot (%.1f)",
                    this.maxAwayBeforeFight, this.maxAway, this.killedAt, away));
            }
        }

        @Override
        void timeout() {
            long alive = this.husks.stream().filter(LivingEntity::isAlive).count();
            this.finish(false, String.format("husks alive=%d, away=%.1f max=%.1f %s", alive, this.flat(this.d, this.spot), this.maxAway, this.state(this.d)));
        }
    }

    // ---- players ---------------------------------------------------------------------------------------------------

    /** The owner keeps hitting it: a patient dragon puts up with more than a short-tempered one, and both only snap once. */
    static final class OwnerHits extends Scenario {
        CaraxesEntity patient;
        CaraxesEntity touchy;
        TestPlayer owner;
        int hits;
        int patientSnapAt = -1;
        int touchySnapAt = -1;
        int patientWarns;
        int touchyWarns;
        DragonAction lastP = DragonAction.NONE;
        DragonAction lastT = DragonAction.NONE;
        float ownerHealthStart;

        @Override
        void setup() {
            this.limit = 900;
            this.patient = this.dragon(-14, 0, 0.0F, 6L, Trait.PATIENT, Trait.CALM, Trait.FRIENDLY);
            this.touchy = this.dragon(14, 0, 0.0F, 7L, Trait.SHORT_TEMPERED, Trait.DOMINANT, Trait.STUBBORN);
            this.owner = this.player("cx_owner", 0, -6);
            this.tame(this.patient, this.owner);
            this.tame(this.touchy, this.owner);
            this.patient.setCommand(DragonCommand.STAY);
            this.touchy.setCommand(DragonCommand.STAY);
            this.ownerHealthStart = this.owner.getHealth();
        }

        @Override
        void tick() {
            DragonAction p = this.patient.getAction();
            DragonAction q = this.touchy.getAction();
            if (p == DragonAction.WARN && this.lastP != DragonAction.WARN) {
                this.patientWarns++;
            }
            if (q == DragonAction.WARN && this.lastT != DragonAction.WARN) {
                this.touchyWarns++;
            }
            this.lastP = p;
            this.lastT = q;
            if (this.t % 40 == 0 && this.hits < 8) {
                this.hits++;
                this.owner.setHealth(this.owner.getMaxHealth());
                if (this.patientSnapAt < 0) {
                    this.patient.hurt(this.level.damageSources().playerAttack(this.owner), 2.0F);
                }
                if (this.touchySnapAt < 0) {
                    this.touchy.hurt(this.level.damageSources().playerAttack(this.owner), 2.0F);
                }
            }
            if (this.patientSnapAt < 0 && this.patient.getTarget() == this.owner) {
                this.patientSnapAt = this.hits;
            }
            if (this.touchySnapAt < 0 && this.touchy.getTarget() == this.owner) {
                this.touchySnapAt = this.hits;
            }
            if (this.t % 40 == 20) {
                this.log("hits=%d patient: %s | touchy: %s", this.hits, this.state(this.patient), this.state(this.touchy));
            }
            if (this.t > 700) {
                boolean released = this.patient.getTarget() != this.owner && this.touchy.getTarget() != this.owner;
                int pa = this.patientSnapAt < 0 ? 99 : this.patientSnapAt;
                int ta = this.touchySnapAt < 0 ? 99 : this.touchySnapAt;
                boolean pass = ta < 99 && ta < pa && released && this.touchyWarns + this.patientWarns > 0;
                this.finish(pass, String.format("short-tempered snapped after %s hits (%d warnings), patient after %s hits (%d warnings); both let it go=%s",
                    ta == 99 ? "never" : ta, this.touchyWarns, pa == 99 ? "never" : pa, this.patientWarns, released));
            }
        }
    }

    /** A stranger loiters close by: an aggressive, territorial wild dragon warns and drives them off; a calm friendly one does not. */
    static final class Stranger extends Scenario {
        CaraxesEntity aggro;
        CaraxesEntity calm;
        TestPlayer a;
        TestPlayer b;
        int aggroWarnAt = -1;
        int aggroAttackAt = -1;
        int calmWarnAt = -1;
        int calmAttackAt = -1;
        final Set<Mood> calmMoods = EnumSet.noneOf(Mood.class);
        final Set<Mood> aggroMoods = EnumSet.noneOf(Mood.class);

        @Override
        void setup() {
            this.limit = 700;
            this.aggro = this.dragon(-30, 0, 0.0F, 8L, Trait.AGGRESSIVE, Trait.TERRITORIAL, Trait.SHORT_TEMPERED);
            this.calm = this.dragon(30, 0, 0.0F, 9L, Trait.CALM, Trait.FRIENDLY, Trait.PATIENT);
            this.a = this.player("cx_stranger_a", -30, 9);
            this.b = this.player("cx_stranger_b", 30, 9);
        }

        @Override
        void tick() {
            // they keep standing just in front of the dragons' heads
            if (this.t % 20 == 0) {
                this.a.walkTo(this.aggro.position().add(0.0, 0.0, 9.0));
                this.b.walkTo(this.calm.position().add(0.0, 0.0, 9.0));
            }
            this.aggroMoods.add(this.aggro.mind().mood());
            this.calmMoods.add(this.calm.mind().mood());
            if (this.aggroWarnAt < 0 && this.aggro.getAction() == DragonAction.WARN) {
                this.aggroWarnAt = this.t;
            }
            if (this.calmWarnAt < 0 && this.calm.getAction() == DragonAction.WARN) {
                this.calmWarnAt = this.t;
            }
            if (this.aggroAttackAt < 0 && this.aggro.getTarget() == this.a) {
                this.aggroAttackAt = this.t;
            }
            if (this.calmAttackAt < 0 && this.calm.getTarget() == this.b) {
                this.calmAttackAt = this.t;
            }
            if (this.t % 50 == 0) {
                this.log("aggressive: %s | calm: %s", this.state(this.aggro), this.state(this.calm));
            }
            if (this.t >= 600) {
                boolean pass = (this.aggroWarnAt >= 0 || this.aggroAttackAt >= 0) && this.calmAttackAt < 0;
                this.finish(pass, String.format("aggressive: warned at %d, attacked at %d, moods %s | calm: warned at %d, attacked at %d, moods %s",
                    this.aggroWarnAt, this.aggroAttackAt, this.aggroMoods, this.calmWarnAt, this.calmAttackAt, this.calmMoods));
            }
        }
    }

    // ---- fighting --------------------------------------------------------------------------------------------------

    /** Husks come for one dragon; it kills them (bites, perhaps seizing and tossing one). A calm dragon leaves an idle husk alone. */
    static final class Hostiles extends Scenario {
        CaraxesEntity fighter;
        CaraxesEntity calm;
        CaraxesEntity bold;
        final List<Mob> attackers = new ArrayList<>();
        Mob idleNearCalm;
        Mob idleNearBold;
        final Set<DragonAction> actions = EnumSet.noneOf(DragonAction.class);
        boolean fired;
        int calmAttacked = -1;
        int boldAttacked = -1;
        int killedAt = -1;

        @Override
        void setup() {
            this.limit = 1400;
            this.fighter = this.dragon(0, -40, 0.0F, 10L, Trait.FEARLESS, Trait.PROTECTIVE);
            this.calm = this.dragon(-40, 30, 0.0F, 11L, Trait.CALM, Trait.CAUTIOUS, Trait.PATIENT);
            this.bold = this.dragon(40, 30, 0.0F, 12L, Trait.AGGRESSIVE, Trait.TERRITORIAL);
            for (int i = 0; i < 4; i++) {
                Mob h = this.mob(EntityType.HUSK, -9 + i * 6, -26);
                this.attackers.add(h);
            }
            this.idleNearCalm = this.mob(EntityType.HUSK, -40, 38);
            this.idleNearBold = this.mob(EntityType.HUSK, 40, 38);
        }

        @Override
        void tick() {
            for (Mob h : this.attackers) {
                if (h.isAlive() && h.getTarget() == null) {
                    h.setTarget(this.fighter);
                }
            }
            this.actions.add(this.fighter.getAction());
            this.fired |= this.fighter.isBreathingFire();
            if (this.calmAttacked < 0 && this.calm.getTarget() == this.idleNearCalm) {
                this.calmAttacked = this.t;
            }
            if (this.boldAttacked < 0 && this.bold.getTarget() == this.idleNearBold) {
                this.boldAttacked = this.t;
            }
            if (this.killedAt < 0 && this.attackers.stream().noneMatch(LivingEntity::isAlive)) {
                this.killedAt = this.t;
            }
            if (this.t % 50 == 0) {
                this.log("fighter: %s hp=%.0f | calm: %s | bold: %s", this.state(this.fighter), this.fighter.getHealth(), this.state(this.calm), this.state(this.bold));
            }
            if (this.killedAt > 0 && this.t >= 500) {
                boolean pass = this.calmAttacked < 0 && this.boldAttacked >= 0;
                this.finish(pass, String.format("4 husks killed by %d (actions %s, fire=%s, hp %.0f); calm dragon attacked idle husk: %s; aggressive one: %s",
                    this.killedAt, this.actions, this.fired, this.fighter.getHealth(), this.calmAttacked >= 0 ? "at " + this.calmAttacked : "no",
                    this.boldAttacked >= 0 ? "at " + this.boldAttacked : "no"));
            }
        }

        @Override
        void timeout() {
            long alive = this.attackers.stream().filter(LivingEntity::isAlive).count();
            this.finish(false, String.format("husks left=%d actions=%s fire=%s calm=%d bold=%d %s", alive, this.actions, this.fired, this.calmAttacked,
                this.boldAttacked, this.state(this.fighter)));
        }
    }

    /** Two strange wild dragons meet: a dominant, territorial one faces down a timid, submissive one. */
    static final class Encounter extends Scenario {
        CaraxesEntity boss;
        CaraxesEntity timid;
        final Set<String> bossDid = new java.util.LinkedHashSet<>();
        final Set<String> timidDid = new java.util.LinkedHashSet<>();

        @Override
        void setup() {
            this.limit = 1500;
            this.boss = this.dragon(-14, 0, 270.0F, 13L, Trait.DOMINANT, Trait.TERRITORIAL, Trait.AGGRESSIVE);
            this.timid = this.dragon(16, 0, 90.0F, 14L, Trait.SUBMISSIVE, Trait.SKITTISH, Trait.CAUTIOUS);
        }

        private static String what(CaraxesEntity d) {
            DragonMind m = d.mind();
            String s = m.activity().name();
            if (m.activity() == Activity.ENCOUNTER && m.encounter() != null) {
                s += ":" + m.encounter();
            }
            if (m.activity() == Activity.COMBAT && m.reason() != null) {
                s += ":" + m.reason();
            }
            return s;
        }

        @Override
        void tick() {
            this.bossDid.add(what(this.boss));
            this.timidDid.add(what(this.timid));
            if (this.t % 50 == 0) {
                this.log("dominant: %s | timid: %s", this.state(this.boss), this.state(this.timid));
            }
            boolean bossActed = this.bossDid.stream().anyMatch(s -> s.contains("INTIMIDATE") || s.contains("CHALLENGE") || s.contains("RIVAL"));
            boolean timidYielded = this.timidDid.stream().anyMatch(s -> s.contains("AVOID") || s.contains("FLEE"));
            if (bossActed && timidYielded && this.t > 200) {
                this.finish(true, String.format("dominant did %s; timid did %s; rank %.1f vs %.1f", this.bossDid, this.timidDid, this.boss.mind().rankVs(this.timid),
                    this.timid.mind().rankVs(this.boss)));
            }
        }

        @Override
        void timeout() {
            this.finish(false, String.format("dominant did %s; timid did %s", this.bossDid, this.timidDid));
        }
    }

    /** Two friendly, sociable dragons that have never met go up to each other and get acquainted, without a fight. */
    static final class Friends extends Scenario {
        CaraxesEntity a;
        CaraxesEntity b;
        boolean fought;
        final Set<String> aDid = new java.util.LinkedHashSet<>();

        @Override
        void setup() {
            this.limit = 1500;
            this.a = this.dragon(-16, 0, 270.0F, 15L, Trait.FRIENDLY, Trait.SOCIAL, Trait.CURIOUS);
            this.b = this.dragon(16, 0, 90.0F, 16L, Trait.FRIENDLY, Trait.SOCIAL, Trait.CALM);
        }

        @Override
        void tick() {
            this.fought |= this.a.getTarget() != null || this.b.getTarget() != null;
            DragonMind m = this.a.mind();
            this.aDid.add(m.activity() + (m.encounter() != null ? ":" + m.encounter() : ""));
            if (this.t % 50 == 0) {
                this.log("a: %s fam=%.2f | b: %s fam=%.2f", this.state(this.a), this.a.mind().familiarity(this.b), this.state(this.b), this.b.mind().familiarity(this.a));
            }
            if (this.a.mind().familiarity(this.b) >= 0.15F && this.t > 100) {
                this.finish(!this.fought, String.format("acquainted (familiarity %.2f / %.2f), fought=%s, a did %s", this.a.mind().familiarity(this.b),
                    this.b.mind().familiarity(this.a), this.fought, this.aDid));
            }
        }

        @Override
        void timeout() {
            this.finish(false, String.format("familiarity %.2f / %.2f fought=%s a did %s", this.a.mind().familiarity(this.b), this.b.mind().familiarity(this.a),
                this.fought, this.aDid));
        }
    }

    // ---- the world's reactions -------------------------------------------------------------------------------------

    /**
     * A dragon goes for a cow in a herd and breathes fire on it: the husk standing by turns on it, the iron golem steps
     * in, goats ram it, cows and sheep run, the villager panics.
     */
    static final class Fire extends Scenario {
        CaraxesEntity d;
        Mob husk;
        Mob cow;
        Mob golem;
        final List<Mob> goats = new ArrayList<>();
        final List<Mob> grazers = new ArrayList<>();
        Villager villager;
        final Map<Mob, Double> startDist = new HashMap<>();
        boolean huskTargets;
        boolean golemTargets;
        boolean goatRam;
        boolean goatHit;
        boolean villagerPanic;
        boolean cowBurnt;
        final Set<Mob> fled = new java.util.HashSet<>();

        @Override
        void setup() {
            this.limit = 500;
            this.d = this.dragon(0, -18, 0.0F, 17L, Trait.AGGRESSIVE, Trait.FEARLESS);
            this.husk = this.mob(EntityType.HUSK, 0, 14);
            this.cow = this.mob(EntityType.COW, 2, 15);
            this.goats.add(this.mob(EntityType.GOAT, -2, 14));
            this.goats.add(this.mob(EntityType.GOAT, -9, 14));
            this.goats.add(this.mob(EntityType.GOAT, -11, 10));
            for (int i = 0; i < 4; i++) {
                this.grazers.add(i % 2 == 0 ? this.mob(EntityType.COW, 10 + i * 2, 6 + i) : this.mob(EntityType.SHEEP, 10 + i * 2, 6 + i));
            }
            this.golem = this.mob(EntityType.IRON_GOLEM, 20, 22);
            this.villager = this.mob(EntityType.VILLAGER, 9, 2);
        }

        @Override
        void tick() {
            if (this.t == 20) {
                for (Mob m : this.grazers) {
                    this.startDist.put(m, this.flat(m, this.d));
                }
                this.d.mind().engage(this.cow, TargetReason.THREAT);
            }
            if (this.t >= 20 && this.t <= 60) {
                this.d.getLookControl().setLookAt(this.cow, 30.0F, 60.0F);
            }
            if (this.t == 30) {
                this.d.breatheFire(40, this.cow);
            }
            this.cowBurnt |= this.cow.isOnFire() || !this.cow.isAlive() || this.cow.getHealth() < this.cow.getMaxHealth();
            this.huskTargets |= this.husk.getTarget() == this.d;
            this.golemTargets |= this.golem.getTarget() == this.d;
            for (Mob g : this.goats) {
                this.goatRam |= g.isAlive() && g.getBrain().hasMemoryValue(MemoryModuleType.RAM_TARGET);
            }
            this.goatHit |= this.d.getLastHurtByMob() != null && this.d.getLastHurtByMob().getType() == EntityType.GOAT;
            this.villagerPanic |= this.villager.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC);
            for (Mob m : this.grazers) {
                if (m.goalSelector.getRunningGoals().anyMatch(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.AvoidEntityGoal
                    || g.getGoal() instanceof net.minecraft.world.entity.ai.goal.PanicGoal)) {
                    this.fled.add(m);
                }
            }
            if (this.t >= 35 && this.t <= 110 && this.t % 5 == 0) {
                this.log("fire=%s fireTicks=%d aiFire=%d head=%.1f pitch=%.1f husk hp=%.1f burning=%s goat0 hp=%.1f cow? %s", this.d.isBreathingFire(), this.d.fireTicks,
                    this.d.aiFireTicks, this.d.yHeadRot, this.d.getXRot(), this.husk.getHealth(), this.husk.isOnFire(), this.goats.get(0).getHealth(),
                    this.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, this.d.getBoundingBox().inflate(40)).stream()
                        .map(c -> String.format("%.0f%s", c.getHealth(), c.isOnFire() ? "F" : "")).toList());
            }
            if (this.t % 50 == 0) {
                this.log("%s husk=%s golem->%s goatRam=%s goatHit=%s villagerPanic=%s", this.state(this.d), this.huskTargets || !this.husk.isAlive(),
                    this.golemTargets, this.goatRam, this.goatHit, this.villagerPanic);
            }
            if (this.t >= 400) {
                double fled = 0.0;
                int n = 0;
                for (Mob m : this.grazers) {
                    if (m.isAlive()) {
                        fled += this.flat(m, this.d) - this.startDist.getOrDefault(m, 0.0);
                        n++;
                    }
                }
                fled = n > 0 ? fled / n : 0.0;
                boolean pass = this.cowBurnt && this.huskTargets && this.golemTargets && (this.goatRam || this.goatHit) && this.fled.size() >= 2 && this.villagerPanic;
                this.finish(pass, String.format("cow burnt by the jet=%s, husk turned on dragon=%s, golem attacked dragon=%s, goats rammed=%s (hit=%s), %d of %d grazers ran (now %.1f blocks further from it), villager panicked=%s",
                    this.cowBurnt, this.huskTargets, this.golemTargets, this.goatRam, this.goatHit, this.fled.size(), this.grazers.size(), fled, this.villagerPanic));
            }
        }
    }

    /**
     * A rider aims at a spot on the ground and breathes fire: the jet converges on the point under the crosshair (not
     * parallel to the view, which would land several blocks off), sets the cow there alight and burns a patch around
     * it, while a cow a few blocks aside is left alone.
     */
    static final class JetAim extends Scenario {
        CaraxesEntity d;
        TestPlayer rider;
        Mob target;
        Mob aside;
        Vec3 aim;
        boolean asideHurt;
        double endMiss = -1.0;
        double parallelMiss = -1.0;
        final Set<BlockPos> fires = new java.util.HashSet<>();
        int phase;
        String first = "";
        boolean firstPass;

        @Override
        void setup() {
            this.limit = 400;
            this.d = this.dragon(0, -10, 0.0F, 5L, Trait.CALM, Trait.PATIENT);
            this.rider = this.player("Rider", 0, -14);
            this.tame(this.d, this.rider);
            this.rider.startRiding(this.d, true);
            this.aim = this.at(-4, 13).add(0.0, 0.05, 0.0);
            this.target = this.mob(EntityType.COW, -4, 13);
            this.target.setNoAi(true);
            this.aside = this.mob(EntityType.COW, -4 + 9, 13);
            this.aside.setNoAi(true);
        }

        private void lookAtAim() {
            Vec3 eye = this.rider.getEyePosition();
            Vec3 to = this.aim.subtract(eye);
            float yaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
            float pitch = (float)Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance()));
            this.rider.setYRot(yaw);
            this.rider.setXRot(pitch);
            this.rider.setYHeadRot(yaw);
            this.rider.yRotO = yaw;
            this.rider.xRotO = pitch;
            this.rider.yHeadRotO = yaw;
        }

        @Override
        void tick() {
            if (this.t >= 20) {
                this.lookAtAim();
            }
            int s = this.phase * 150;
            if (this.phase == 1 && this.t == s + 10) {
                // up in the air, aiming far ahead and down: where a jet parallel to the view lands furthest off
                this.d.setFlying(true);
                this.d.setNoGravity(true);
                this.d.moveTo(this.d.getX(), this.base + 22.0, this.d.getZ(), 0.0F, 0.0F);
                this.aim = this.at(7, 25).add(0.0, 0.05, 0.0);
                this.target.moveTo(this.aim.x, this.base, this.aim.z);
                this.target.setHealth(this.target.getMaxHealth());
                this.target.clearFire();
                this.aside.moveTo(this.aim.x - 9.0, this.base, this.aim.z);
                this.aside.setHealth(this.aside.getMaxHealth());
                this.aside.clearFire();
            }
            if (this.t == s + 40) {
                if (this.d.getControllingPassenger() != this.rider) {
                    this.finish(false, "the rider does not control the dragon");
                    return;
                }
                this.d.setBreathingFire(true);
            }
            if (this.t > s + 40 && this.t <= s + 100) {
                this.d.setBreathingFire(true);
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(this.aim).offset(-16, -2, -16), BlockPos.containing(this.aim).offset(16, 4, 16))) {
                    if (this.level.getBlockState(p).is(Blocks.FIRE)) {
                        this.fires.add(p.immutable());
                    }
                }
            }
            if (this.t > s + 40 && this.t <= s + 70) {
                this.asideHurt |= this.aside.isOnFire() || this.aside.getHealth() < this.aside.getMaxHealth();
            }
            if (this.t == s + 60) {
                com.bloodwyrm.caraxes.entity.FireBreath.Jet j = com.bloodwyrm.caraxes.entity.FireBreath.jet(this.d, 1.0F, null);
                Vec3 look = this.rider.getViewVector(1.0F);
                Vec3 m = com.bloodwyrm.caraxes.entity.FireBreath.approxMouth(this.d, look);
                // where a jet parallel to the view would land (the old way)
                double k = (this.base - m.y) / look.y;
                Vec3 par = m.add(look.scale(k));
                this.parallelMiss = this.flat(this.target, par);
                Vec3 end = j.end();
                this.endMiss = Math.sqrt((end.x - this.aim.x) * (end.x - this.aim.x) + (end.z - this.aim.z) * (end.z - this.aim.z));
                this.log("jet from (%.1f,%.1f,%.1f) to (%.1f,%.1f,%.1f) len=%.1f on=%s; aim (%.1f,%.1f); parallel jet would land (%.1f,%.1f)",
                    j.mouth().x - this.ox, j.mouth().y - this.base, j.mouth().z - this.oz, end.x - this.ox, end.y - this.base, end.z - this.oz, j.length(),
                    j.entity() != null ? j.entity().getType().toShortString() : j.block() != null ? "block" : "air",
                    this.aim.x - this.ox, this.aim.z - this.oz, par.x - this.ox, par.z - this.oz);
            }
            if (this.t == s + 100) {
                this.d.setBreathingFire(false);
            }
            if (this.t == s + 110) {
                double cx = 0.0;
                double cz = 0.0;
                int near = 0;
                double far = 0.0;
                for (BlockPos p : this.fires) {
                    cx += p.getX() + 0.5;
                    cz += p.getZ() + 0.5;
                    double dd = Math.sqrt(Math.pow(p.getX() + 0.5 - this.aim.x, 2) + Math.pow(p.getZ() + 0.5 - this.aim.z, 2));
                    far = Math.max(far, dd);
                    if (dd <= 6.0) {
                        near++;
                    }
                }
                int n = this.fires.size();
                double miss = n == 0 ? 99.0 : Math.sqrt(Math.pow(cx / n - this.aim.x, 2) + Math.pow(cz / n - this.aim.z, 2));
                boolean burnt = this.target.isOnFire() || !this.target.isAlive() || this.target.getHealth() < this.target.getMaxHealth();
                boolean pass = this.endMiss >= 0.0 && this.endMiss < 2.5 && n >= 5 && miss < 3.0 && near >= n * 0.85 && burnt && !this.asideHurt;
                String what = String.format(
                    "%s: jet landed %.1f blocks from the crosshair (a jet parallel to the view: %.1f); %d fires, centred %.1f blocks from it, %d within 6 (furthest %.1f); cow aimed at burnt=%s, cow 9 blocks aside hurt=%s",
                    this.phase == 0 ? "standing" : "hovering 22 up", this.endMiss, this.parallelMiss, n, miss, near, far, burnt, this.asideHurt);
                this.log("%s", what);
                if (this.phase == 0) {
                    for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(this.aim).offset(-16, -2, -16), BlockPos.containing(this.aim).offset(16, 4, 16))) {
                        if (this.level.getBlockState(p).is(Blocks.FIRE)) {
                            this.level.removeBlock(p, false);
                        }
                    }
                    this.first = what;
                    this.firstPass = pass;
                    this.phase = 1;
                    this.fires.clear();
                    this.asideHurt = false;
                    this.endMiss = -1.0;
                } else {
                    this.finish(pass && this.firstPass, this.first + " | " + what);
                }
            }
        }
    }

    /** An explosion nearby: a skittish dragon bolts, a curious, fearless one goes to look. */
    static final class Sound extends Scenario {
        CaraxesEntity skittish;
        CaraxesEntity curious;
        final Set<String> sDid = new java.util.LinkedHashSet<>();
        final Set<String> cDid = new java.util.LinkedHashSet<>();

        @Override
        void setup() {
            this.limit = 600;
            this.skittish = this.dragon(-24, 0, 0.0F, 18L, Trait.SKITTISH, Trait.CAUTIOUS, Trait.SOLITARY);
            this.curious = this.dragon(24, 0, 0.0F, 19L, Trait.CURIOUS, Trait.FEARLESS, Trait.FRIENDLY);
        }

        @Override
        void tick() {
            if (this.t == 40) {
                Vec3 p = this.at(0, 24);
                this.level.explode(null, p.x, p.y + 1.0, p.z, 3.0F, Level.ExplosionInteraction.NONE);
            }
            if (this.t > 40) {
                this.sDid.add(this.skittish.mind().activity() + "/" + this.skittish.mind().mood());
                this.cDid.add(this.curious.mind().activity() + "/" + this.curious.mind().mood());
            }
            if (this.t % 40 == 0) {
                this.log("skittish: %s | curious: %s", this.state(this.skittish), this.state(this.curious));
            }
            if (this.t >= 400) {
                boolean sFled = this.sDid.stream().anyMatch(s -> s.startsWith("FLEE"));
                boolean cLooked = this.cDid.stream().anyMatch(s -> s.startsWith("INVESTIGATE")) && this.cDid.stream().noneMatch(s -> s.startsWith("FLEE"));
                this.finish(sFled && cLooked, String.format("skittish: %s | curious: %s", this.sDid, this.cDid));
            }
        }
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        MutableBlockPos p = new MutableBlockPos();
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    level.setBlock(p.set(x, y, z), state, 2 | 16);
                }
            }
        }
    }
}
