package com.bloodwyrm.caraxes.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;

public final class CaraxesConfig {
   public static final ForgeConfigSpec SPEC;
   private static final DoubleValue CRUISE_SPEED;
   private static final DoubleValue SPRINT_SPEED;
   private static final DoubleValue POWER_SPEED;
   private static final DoubleValue CLIMB_SPEED;
   private static final DoubleValue MAX_DIVE_SPEED;
   private static final DoubleValue DIVE_ACCELERATION;
   private static final DoubleValue AGILITY;
   private static final DoubleValue TURN_RATE;
   private static final DoubleValue FIRE_AMOUNT;
   private static final DoubleValue FIRE_RANGE;
   private static final DoubleValue FIRE_DAMAGE;
   private static final DoubleValue FIRE_BURN_AMOUNT;
   private static final BooleanValue FIRE_BURNS_BLOCKS;
   private static final BooleanValue AI_FIRE;
   private static final BooleanValue AI_FIRE_BURNS_BLOCKS;
   private static final BooleanValue AI_GRAB_PREY;
   private static final BooleanValue WILD_FIGHT_BACK;
   private static final BooleanValue DRAGON_FIRE_HURTS_DRAGONS;
   private static final BooleanValue SOLID_DRAGONS;
   private static final BooleanValue WATER_EFFECTS;
   private static final DoubleValue WATER_EFFECT_AMOUNT;

   public static double fireBurnAmount() {
      return get(FIRE_BURN_AMOUNT);
   }

   public static double fireAmount() {
      return get(FIRE_AMOUNT);
   }

   public static double fireRange() {
      return get(FIRE_RANGE);
   }

   public static double fireDamage() {
      return get(FIRE_DAMAGE);
   }

   public static boolean fireBurnsBlocks() {
      return SPEC.isLoaded() ? FIRE_BURNS_BLOCKS.get() : FIRE_BURNS_BLOCKS.getDefault();
   }

   public static boolean aiFire() {
      return bool(AI_FIRE);
   }

   public static boolean aiFireBurnsBlocks() {
      return bool(AI_FIRE_BURNS_BLOCKS);
   }

   public static boolean aiGrabPrey() {
      return bool(AI_GRAB_PREY);
   }

   public static boolean wildDragonsFightBack() {
      return bool(WILD_FIGHT_BACK);
   }

   public static boolean dragonFireHurtsDragons() {
      return bool(DRAGON_FIRE_HURTS_DRAGONS);
   }

   public static boolean solidDragons() {
      return bool(SOLID_DRAGONS);
   }

   public static boolean waterEffects() {
      return bool(WATER_EFFECTS);
   }

   public static double waterEffectAmount() {
      return get(WATER_EFFECT_AMOUNT);
   }

   private static boolean bool(BooleanValue value) {
      return SPEC.isLoaded() ? value.get() : value.getDefault();
   }

   private CaraxesConfig() {
   }

   private static double get(DoubleValue value) {
      return SPEC.isLoaded() ? value.get() : value.getDefault();
   }

   public static double cruiseSpeed() {
      return get(CRUISE_SPEED) / 20.0;
   }

   public static double sprintSpeed() {
      return Math.max(get(SPRINT_SPEED), get(CRUISE_SPEED)) / 20.0;
   }

   public static double powerSpeed() {
      return Math.min(get(POWER_SPEED), get(CRUISE_SPEED) * 1.25) / 20.0;
   }

   public static double climbSpeed() {
      return get(CLIMB_SPEED) / 20.0;
   }

   public static double maxDiveSpeed() {
      return Math.max(get(MAX_DIVE_SPEED), get(SPRINT_SPEED)) / 20.0;
   }

   public static double diveAcceleration() {
      return get(DIVE_ACCELERATION) / 20.0;
   }

   public static double agility() {
      return get(AGILITY);
   }

   public static float turnRate() {
      return (float)get(TURN_RATE);
   }

   static {
      Builder b = new Builder();
      b.comment("How Caraxes flies while you ride him.").push("flight");
      CRUISE_SPEED = b.comment("Normal flying speed (holding W), in blocks per second.").defineInRange("cruiseSpeed", 34.0, 5.0, 120.0);
      SPRINT_SPEED = b.comment("Flying speed while holding Sprint (Ctrl), in blocks per second.").defineInRange("sprintSpeed", 52.0, 5.0, 150.0);
      POWER_SPEED = b.comment(
            "Flying speed while holding Jump (Space) with W, in blocks per second: the dragon beats its wings hard",
            "the whole time and only glides when it heads down. Holding Sprint (Ctrl) too adds 20%."
         )
         .defineInRange("powerSpeed", 78.0, 5.0, 150.0);
      CLIMB_SPEED = b.comment(
            "Top speed when flying straight up, in blocks per second (Sprint adds 25%).",
            "Coming out of a dive you can briefly climb faster than this using the speed you built up."
         )
         .defineInRange("climbSpeed", 32.0, 5.0, 120.0);
      MAX_DIVE_SPEED = b.comment(
            "Top speed in a steep dive, in blocks per second.", "Capped at 180 so multiplayer servers do not reject the movement as 'moved too quickly'."
         )
         .defineInRange("maxDiveSpeed", 130.0, 10.0, 180.0);
      DIVE_ACCELERATION = b.comment("How quickly a dive builds speed, in blocks per second gained every tick.")
         .defineInRange("diveAcceleration", 4.0, 0.5, 20.0);
      AGILITY = b.comment("How sharply Caraxes changes direction (0.05 = sluggish, 1 = instant). Old versions used 0.11.")
         .defineInRange("agility", 0.3, 0.05, 1.0);
      TURN_RATE = b.comment("Fastest left/right turn while flying, in degrees per tick. Old versions used 4.5.").defineInRange("turnRate", 15.0, 2.0, 45.0);
      b.pop();
      b.push("fire");
      FIRE_AMOUNT = b.comment("How much fire comes out (particle amount). 1 = a torrent, 2-3 = an inferno (heavier on FPS).")
         .defineInRange("fireAmount", 1.5, 0.1, 4.0);
      FIRE_RANGE = b.comment("How far the fire reaches, in blocks.").defineInRange("fireRange", 32.0, 8.0, 64.0);
      FIRE_DAMAGE = b.comment("Damage per hit to anything caught in the flames (also sets them on fire).").defineInRange("fireDamage", 8.0, 0.0, 100.0);
      FIRE_BURN_AMOUNT = b.comment(
            "How much of the ground under the fire gets set alight. 1 = almost everything the flames touch, 0.3 = patches, 3 = total firestorm."
         )
         .defineInRange("fireBurnAmount", 1.0, 0.0, 4.0);
      FIRE_BURNS_BLOCKS = b.comment("Whether the fire sets blocks on fire (also respects the mobGriefing gamerule).").define("fireBurnsBlocks", true);
      b.pop();
      b.comment("How dragons behave on their own (when nobody rides them).").push("behaviour");
      AI_FIRE = b.comment("Whether dragons may breathe fire on their own in a fight.").define("aiFire", true);
      AI_FIRE_BURNS_BLOCKS = b.comment("Whether fire a dragon breathes on its own sets blocks alight (also needs fireBurnsBlocks and mobGriefing).")
         .define("aiFireSetsBlocksAlight", true);
      AI_GRAB_PREY = b.comment("Whether dragons may seize smaller creatures in their jaws, shake them and throw them.").define("aiGrabPrey", true);
      WILD_FIGHT_BACK = b.comment("Whether a wild (untamed) dragon turns on a player who hits it and attacks them (not in creative mode).")
         .define("wildDragonsFightBack", true);
      DRAGON_FIRE_HURTS_DRAGONS = b.comment("Whether dragon fire hurts other dragons, and a burnt dragon fights the dragon that burnt it.")
         .define("dragonFireHurtsDragons", true);
      SOLID_DRAGONS = b.comment(
            "Whether dragons are solid to each other like blocks: they cannot walk or fly through one another, a dragon walking",
            "into another one shoves it out of the way (big ones shove small ones easily) or steps around it."
         )
         .define("solidDragons", true);
      b.pop();
      b.comment("Effects you see (read by each player's own game).").push("effects");
      WATER_EFFECTS = b.comment("Whether a dragon flying low over water stirs it up: ripples spreading under its wings, foam and spray.")
         .define("waterEffects", true);
      WATER_EFFECT_AMOUNT = b.comment("How much spray, foam and ripples the wing wind makes on water. 1 = normal, 0.3 = light, 2 = a storm (heavier on FPS).")
         .defineInRange("waterEffectAmount", 1.0, 0.1, 3.0);
      b.pop();
      SPEC = b.build();
   }
}
