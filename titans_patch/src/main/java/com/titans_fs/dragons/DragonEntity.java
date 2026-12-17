package com.titans_fs.dragons;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class DragonEntity extends TamableAnimal implements GeoEntity {
   public static final int EGG = 0;
   public static final int BABY = 1;
   public static final int JUVI = 2;
   public static final int TEEN = 3;
   public static final int ADULT = 4;
   public static final int ELDER = 5;
   private static final String[] STAGE_NAMES = new String[]{"egg", "baby", "juvenile", "teen", "adult", "elder"};
   private static final float[] HEALTH = new float[]{4.0F, 10.0F, 20.0F, 40.0F, 80.0F, 120.0F};
   private static final float[] DAMAGE = new float[]{0.0F, 2.0F, 3.0F, 6.0F, 10.0F, 14.0F};
   private static final float[] WIDTH = new float[]{0.5F, 0.75F, 1.0F, 1.8F, 2.8F, 2.5F};
   private static final float[] HEIGHT = new float[]{0.6F, 0.75F, 1.0F, 2.0F, 3.1F, 3.0F};
   private static final float[] HITBOX_MULT = new float[]{1.0F, 1.125F, 1.5F, 1.125F, 1.25F, 2.5F};
   private static final float[] SCALE_START = new float[]{1.0F, 1.0F, 1.5F, 1.0F, 1.0F, 4.0F};
   private static final float[] SCALE_END = new float[]{1.0F, 1.5F, 2.5F, 1.5F, 2.0F, 4.0F};
   private static final float[][] SEAT = new float[][]{null, null, null, {0.0F, 1.5F, -0.1F}, {0.0F, 2.0F, -0.4F}, {0.0F, 2.3F, 0.2F}};
   private static final int[] GROW_TICKS = new int[]{100, 24000, 36000, 72000, 144000, -1};
   private static final float[] FLY_SPEED = new float[]{0.0F, 0.0F, 0.0F, 0.6F, 0.85F, 1.0F};
   private static final float[] BREATH_RANGE = new float[]{0.0F, 0.0F, 0.0F, 10.0F, 16.0F, 24.0F};
   private static final float[] BREATH_DAMAGE = new float[]{0.0F, 0.0F, 0.0F, 3.0F, 5.0F, 8.0F};
   private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> SADDLED = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> BREATHING = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
   public final DragonSpec spec;
   private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
   private int growthTicks;
   private boolean riderBreathing;
   private int aiBreathTicks;
   private int breathCooldown;

   public DragonEntity(EntityType<? extends TamableAnimal> type, Level level, DragonSpec spec) {
      super(type, level);
      this.spec = spec;
      this.setMaxUpStep(4.0F);
      if (spec.single) {
         this.entityData.set(STAGE, 4);
      }
   }

   public static Builder createAttributes(DragonSpec spec) {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, spec.single ? 300.0 : (double)HEALTH[4])
         .add(Attributes.MOVEMENT_SPEED, 0.25)
         .add(Attributes.ATTACK_DAMAGE, spec.single ? 20.0 : (double)DAMAGE[4])
         .add(Attributes.FOLLOW_RANGE, 40.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
         .add(Attributes.ARMOR, spec.single ? 12.0 : 6.0)
         .add(Attributes.FLYING_SPEED, 0.6);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(STAGE, 0);
      this.entityData.define(VARIANT, 0);
      this.entityData.define(GROWTH, 0);
      this.entityData.define(SADDLED, false);
      this.entityData.define(BREATHING, false);
      this.entityData.define(FLYING, false);
   }

   public int getStage() {
      return this.spec != null && this.spec.single ? 4 : this.entityData.get(STAGE);
   }

   public int getVariant() {
      return this.entityData.get(VARIANT);
   }

   public boolean isSaddled() {
      return this.entityData.get(SADDLED);
   }

   public boolean isBreathing() {
      return this.entityData.get(BREATHING);
   }

   public boolean isDragonFlying() {
      return this.entityData.get(FLYING);
   }

   public void setDragonFlying(boolean f) {
      this.entityData.set(FLYING, f);
      this.setNoGravity(f);
   }

   public boolean isEgg() {
      return this.getStage() == 0;
   }

   public boolean canBeRidden() {
      return this.getStage() >= 3;
   }

   public void setRiderBreathing(boolean on) {
      this.riderBreathing = on && this.getStage() >= 3;
   }

   public void setStage(int stage) {
      if (this.spec.single) {
         stage = 4;
      }

      while (stage < 5 && !this.spec.hasStage(stage)) {
         stage++;
      }

      if (!this.spec.hasStage(stage)) {
         stage = 4;
      }

      this.entityData.set(STAGE, stage);
      this.growthTicks = 0;
      this.entityData.set(GROWTH, 0);
      float hp = this.spec.single ? 300.0F : HEALTH[stage];
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue((double)hp);
      this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(this.spec.single ? 20.0 : (double)DAMAGE[stage]);
      this.setHealth(hp);
      this.refreshDimensions();
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
      super.onSyncedDataUpdated(key);
      if (STAGE.equals(key)) {
         this.refreshDimensions();
      }
   }

   @Override
   public EntityDimensions getDimensions(Pose pose) {
      if (this.spec == null) {
         return super.getDimensions(pose);
      } else if (this.spec.single) {
         return EntityDimensions.scalable(12.0F, 22.0F);
      } else {
         int s = this.getStage();
         return EntityDimensions.scalable(WIDTH[s] * HITBOX_MULT[s], HEIGHT[s] * HITBOX_MULT[s]);
      }
   }

   public float getRenderScale() {
      if (this.spec.single) {
         return 2.8F;
      } else {
         int s = this.getStage();
         float g = Mth.clamp((float)this.entityData.get(GROWTH).intValue() / 1000.0F, 0.0F, 1.0F);
         return Mth.lerp(g, SCALE_START[s], SCALE_END[s]);
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.putInt("Stage", this.getStage());
      tag.putInt("Variant", this.getVariant());
      tag.putInt("GrowthTicks", this.growthTicks);
      tag.putBoolean("Saddled", this.isSaddled());
      tag.putBoolean("DragonFlying", this.isDragonFlying());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      float hp = this.getHealth();
      this.setStage(tag.getInt("Stage"));
      this.setHealth(Math.min(hp, this.getMaxHealth()));
      this.entityData.set(VARIANT, tag.getInt("Variant"));
      this.growthTicks = tag.getInt("GrowthTicks");
      this.entityData.set(SADDLED, tag.getBoolean("Saddled"));
      this.setDragonFlying(tag.getBoolean("DragonFlying"));
      this.syncGrowth();
   }

   @Nullable
   @Override
   public SpawnGroupData finalizeSpawn(
      ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag tag
   ) {
      SpawnGroupData result = super.finalizeSpawn(level, diff, reason, data, tag);
      int n = this.spec.variantCount();
      int roll = this.random.nextInt(10 + n - 1);
      this.entityData.set(VARIANT, roll < 10 ? 0 : roll - 9);
      Player sneaker = FireSteelMod.DragonSpawnEggItem.SNEAK_SPAWNER.get();
      if (!this.spec.single && sneaker == null) {
         this.setStage(0);
      } else {
         this.setStage(4);
         if (sneaker != null) {
            this.tame(sneaker);
         }
      }

      return result;
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(1, new FloatGoal(this));
      this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
      this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true) {
         @Override
         public boolean canUse() {
            return !DragonEntity.this.isEgg() && !DragonEntity.this.isVehicle() && super.canUse();
         }
      });
      this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 12.0F, 4.0F, false) {
         @Override
         public boolean canUse() {
            return !DragonEntity.this.isEgg() && !DragonEntity.this.isVehicle() && !DragonEntity.this.isDragonFlying() && super.canUse();
         }
      });
      this.goalSelector.addGoal(5, new DragonEntity.FlyAroundGoal());
      this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
         @Override
         public boolean canUse() {
            return !DragonEntity.this.isEgg() && !DragonEntity.this.isVehicle() && !DragonEntity.this.isDragonFlying() && super.canUse();
         }
      });
      this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
      this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
      this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
      this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
      this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
         @Override
         public boolean canUse() {
            return DragonEntity.this.getStage() >= 3 && super.canUse();
         }
      });
   }

   @Override
   protected void customServerAiStep() {
      super.customServerAiStep();
      if (this.breathCooldown > 0) {
         this.breathCooldown--;
      }

      LivingEntity t = this.getTarget();
      if (!this.isVehicle()
         && t != null
         && t.isAlive()
         && this.getStage() >= 3
         && this.breathCooldown == 0
         && this.distanceTo(t) < this.breathRange()
         && this.hasLineOfSight(t)) {
         this.aiBreathTicks = 40;
         this.breathCooldown = 140;
      }
   }

   @Override
   public boolean isImmobile() {
      return this.isEgg() || super.isImmobile();
   }

   @Override
   public boolean isPushable() {
      return false; // big heavy animals: nothing pushes them around (eggs stay put too)
   }

   /** Dragons are solid to each other: one cannot walk or fly through another. */
   @Override
   public boolean canCollideWith(Entity other) {
      return !this.isEgg() && com.bloodwyrm.caraxes.entity.DragonClash.collides(this, other) || super.canCollideWith(other);
   }

   @Override
   public void move(MoverType type, Vec3 movement) {
      super.move(type, movement);
      if (!this.isEgg() && (type == MoverType.SELF || type == MoverType.PLAYER)) {
         com.bloodwyrm.caraxes.entity.DragonClash.afterMove(this, movement);
      }
   }

   @Override
   public void aiStep() {
      super.aiStep();
      if (!this.isEgg()) {
         com.bloodwyrm.caraxes.entity.DragonClash.separate(this);
         com.bloodwyrm.caraxes.entity.DragonClash.riderShove(this);
      }
      if (!this.level().isClientSide) {
         if (this.isVehicle()) {
            this.getNavigation().stop();
         }

         if (this.isDragonFlying() && !this.isVehicle()) {
            this.resetFallDistance();
         }

         if (this.isVehicle() && this.onGround() && this.isDragonFlying()) {
            this.setDragonFlying(false);
         }

         this.tickGrowth();
         boolean breath = this.getStage() >= 3 && (this.isVehicle() ? this.riderBreathing : this.aiBreathTicks > 0);
         if (this.aiBreathTicks > 0) {
            this.aiBreathTicks--;
         }

         if (!this.isVehicle()) {
            this.riderBreathing = false;
         }

         if (breath != this.isBreathing()) {
            this.entityData.set(BREATHING, breath);
         }

         if (breath) {
            this.tickBreath();
         }
      }
   }

   private void tickGrowth() {
      int stage = this.getStage();
      if (!this.spec.single) {
         if (stage == 0) {
            if (this.tickCount % 10 == 0 && this.isHeated()) {
               this.growthTicks += 10;
               ((ServerLevel)this.level()).sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
               if (this.growthTicks >= GROW_TICKS[0]) {
                  this.hatch();
               }
            }
         } else if (GROW_TICKS[stage] >= 0 && this.spec.hasStage(stage + 1)) {
            this.growthTicks++;
            if (this.growthTicks >= GROW_TICKS[stage]) {
               this.setStage(stage + 1);
               this.level().playSound(null, this.blockPosition(), FireSteelMod.DRAGON_ROAR.get(), SoundSource.NEUTRAL, 2.0F, 1.0F);
            } else if (this.tickCount % 40 == 0) {
               this.syncGrowth();
            }
         } else {
            if (this.entityData.get(GROWTH) != 1000) {
               this.entityData.set(GROWTH, 1000);
            }
         }
      }
   }

   private void syncGrowth() {
      int stage = this.getStage();
      int total = GROW_TICKS[Mth.clamp(stage, 0, 5)];
      this.entityData.set(GROWTH, total <= 0 ? 1000 : Mth.clamp(this.growthTicks * 1000 / total, 0, 1000));
   }

   private boolean isHeated() {
      BlockPos p = this.blockPosition();
      if (this.level().getBlockState(p.below()).is(Blocks.MAGMA_BLOCK)) {
         return true;
      } else {
         for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
            BlockState s = this.level().getBlockState(q);
            if (s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK) || s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)
               )
             {
               return true;
            }
         }

         return false;
      }
   }

   private void hatch() {
      this.setStage(1);
      this.level().playSound(null, this.blockPosition(), SoundEvents.TURTLE_EGG_HATCH, SoundSource.NEUTRAL, 1.0F, 0.8F);
      ((ServerLevel)this.level()).sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.3, this.getZ(), 12, 0.3, 0.2, 0.3, 0.1);
      Player p = this.level().getNearestPlayer(this, 10.0);
      if (p != null && !this.isTame()) {
         this.tame(p);
      }
   }

   private float breathRange() {
      return this.spec.single ? 84.0F : BREATH_RANGE[this.getStage()];
   }

   public Vec3 mouthPos() {
      float[] m = this.spec.mouth[this.getStage()];
      float s = this.getRenderScale();
      double fwd = Math.max((double)(m[0] * s), (double)this.getBbWidth() * 0.6);
      double up = Math.max((double)(m[1] * s), (double)this.getBbHeight() * 0.5);
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      return new Vec3(this.getX() - (double)Mth.sin(yaw) * fwd, this.getY() + up, this.getZ() + (double)Mth.cos(yaw) * fwd);
   }

   private void tickBreath() {
      ServerLevel sl = (ServerLevel)this.level();
      Entity rider = this.getControllingPassenger();
      Vec3 dir;
      if (rider != null) {
         dir = rider.getLookAngle();
      } else if (this.getTarget() != null) {
         dir = this.getTarget().getEyePosition().subtract(this.mouthPos()).normalize();
      } else {
         dir = this.getLookAngle();
      }

      Vec3 origin = this.mouthPos();
      float range = this.breathRange();
      SimpleParticleType flame = this.spec.blueFire ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;

      for (int i = 0; i < 14; i++) {
         Vec3 v = dir.add(this.random.nextGaussian() * 0.08, this.random.nextGaussian() * 0.08, this.random.nextGaussian() * 0.08);
         double sp = 0.6 + this.random.nextDouble() * (double)range / 14.0;
         sl.sendParticles(flame, origin.x, origin.y, origin.z, 0, v.x, v.y, v.z, sp);
      }

      if (this.tickCount % 3 == 0) {
         sl.sendParticles(ParticleTypes.LARGE_SMOKE, origin.x, origin.y, origin.z, 0, dir.x, dir.y, dir.z, (double)range / 20.0);
      }

      if (this.tickCount % 20 == 0) {
         SoundEvent snd = this.spec.single ? FireSteelMod.VHAGAR_BREATH.get() : SoundEvents.BLAZE_SHOOT;
         sl.playSound(null, origin.x, origin.y, origin.z, snd, SoundSource.NEUTRAL, 2.0F, 0.6F + this.random.nextFloat() * 0.2F);
      }

      if (this.tickCount % 4 == 0) {
         float dmg = this.spec.single ? 10.0F : BREATH_DAMAGE[this.getStage()];
         Vec3 end = origin.add(dir.scale((double)range));
         AABB box = new AABB(origin, end).inflate(2.5);
         LivingEntity owner = this.getOwner();

         for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (e != this && e != owner && !this.hasPassenger(e) && !e.isAlliedTo(this)) {
               if (e instanceof TamableAnimal) {
                  TamableAnimal ta = (TamableAnimal)e;
                  if (owner != null && ta.isOwnedBy(owner)) {
                     continue;
                  }
               }

               Vec3 to = e.position().add(0.0, (double)(e.getBbHeight() / 2.0F), 0.0).subtract(origin);
               double dist = to.length();
               if (!(dist > (double)(range + e.getBbWidth()))
                  && (!(dist > 1.5) || !(to.normalize().dot(dir) < 0.9))
                  && e.hurt(this.damageSources().mobAttack(this), dmg)) {
                  e.setSecondsOnFire(6);
               }
            }
         }

         if (sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && this.random.nextInt(3) == 0) {
            BlockHitResult hit = sl.clip(new ClipContext(origin, end, Block.COLLIDER, Fluid.NONE, this));
            if (hit.getType() == Type.BLOCK) {
               BlockPos firePos = hit.getBlockPos().relative(hit.getDirection());
               if (sl.isEmptyBlock(firePos)) {
                  sl.setBlockAndUpdate(firePos, BaseFireBlock.getState(sl, firePos));
               }
            }
         }
      }
   }

   private static boolean isMeat(ItemStack s) {
      return s.is(Items.BEEF)
         || s.is(Items.CHICKEN)
         || s.is(Items.PORKCHOP)
         || s.is(Items.MUTTON)
         || s.is(Items.RABBIT)
         || s.is(Items.COD)
         || s.is(Items.SALMON)
         || s.is(Items.COOKED_BEEF)
         || s.is(Items.COOKED_CHICKEN)
         || s.is(Items.COOKED_PORKCHOP)
         || s.is(Items.COOKED_MUTTON);
   }

   @Override
   public boolean isFood(ItemStack stack) {
      return false;
   }

   @Override
   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      boolean client = this.level().isClientSide;
      int stage = this.getStage();
      if (this.isEgg()) {
         if (stack.isEmpty() && player.isShiftKeyDown()) {
            if (!client) {
               player.displayClientMessage(
                  Component.literal("This egg needs heat to hatch: put it on a magma block, or next to fire, lava or a lit campfire."), true
               );
            }

            return InteractionResult.sidedSuccess(client);
         } else {
            return InteractionResult.PASS;
         }
      } else if (!isMeat(stack)) {
         if (!this.isTame() || !this.isOwnedBy(player)) {
            return super.mobInteract(player, hand);
         } else if (stack.is(Items.SADDLE) && !this.isSaddled() && this.canBeRidden()) {
            if (!client) {
               if (!player.getAbilities().instabuild) {
                  stack.shrink(1);
               }

               this.entityData.set(SADDLED, true);
               this.playSound(SoundEvents.HORSE_SADDLE, 1.0F, 1.0F);
            }

            return InteractionResult.sidedSuccess(client);
         } else if (stack.is(Items.SHEARS) && this.isSaddled()) {
            if (!client) {
               this.entityData.set(SADDLED, false);
               this.spawnAtLocation(Items.SADDLE);
            }

            return InteractionResult.sidedSuccess(client);
         } else if (stack.isEmpty() && !player.isShiftKeyDown() && this.isSaddled() && this.canBeRidden() && !this.isVehicle()) {
            if (!client) {
               this.setOrderedToSit(false);
               this.setInSittingPose(false);
               player.startRiding(this);
            }

            return InteractionResult.sidedSuccess(client);
         } else if (stack.isEmpty()) {
            if (!client) {
               this.setOrderedToSit(!this.isOrderedToSit());
               this.setInSittingPose(this.isOrderedToSit());
               this.jumping = false;
               this.getNavigation().stop();
               this.setTarget(null);
               player.displayClientMessage(
                  Component.literal(
                     this.getDisplayName().getString()
                        + (this.isOrderedToSit() ? " is staying" : " is following you")
                        + " ("
                        + STAGE_NAMES[this.getStage()]
                        + ")"
                  ),
                  true
               );
            }

            return InteractionResult.sidedSuccess(client);
         } else {
            return super.mobInteract(player, hand);
         }
      } else {
         if (!client) {
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
            }

            this.heal(4.0F);
            if (!this.isTame()) {
               if (stage > 3 && !this.spec.single) {
                  this.level().broadcastEntityEvent(this, (byte)6);
                  player.displayClientMessage(Component.literal("Wild adult dragons cannot be tamed. Raise one from an egg!"), true);
               } else {
                  this.tame(player);
                  this.setOrderedToSit(false);
                  this.level().broadcastEntityEvent(this, (byte)7);
               }
            } else if (GROW_TICKS[stage] > 0 && this.spec.hasStage(stage + 1)) {
               this.growthTicks = this.growthTicks + GROW_TICKS[stage] / 20;
               this.syncGrowth();
               ((ServerLevel)this.level())
                  .sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + (double)this.getBbHeight(), this.getZ(), 6, 0.5, 0.3, 0.5, 0.0);
            }

            this.playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.8F);
         }

         return InteractionResult.sidedSuccess(client);
      }
   }

   @Override
   public boolean doHurtTarget(Entity target) {
      boolean hit = super.doHurtTarget(target);
      if (hit && this.spec.single) {
         this.triggerAnim("attack", "bite");
         this.playSound(FireSteelMod.VHAGAR_BITE.get(), 3.0F, 1.0F);
      }

      return hit;
   }

   @Nullable
   @Override
   public LivingEntity getControllingPassenger() {
      if (this.isSaddled()) {
         Entity var2 = this.getFirstPassenger();
         if (var2 instanceof Player) {
            return (Player)var2;
         }
      }

      return null;
   }

   @Override
   protected void positionRider(Entity passenger, MoveFunction move) {
      if (this.hasPassenger(passenger)) {
         float s = this.getRenderScale();
         float[] seat;
         if (this.spec.single) {
            seat = new float[]{0.0F, 11.4F, 10.2F};
         } else {
            seat = SEAT[Math.max(3, this.getStage())];
         }

         float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
         double fwd = (double)(seat[2] * s);
         double x = this.getX() - (double)Mth.sin(yaw) * fwd;
         double z = this.getZ() + (double)Mth.cos(yaw) * fwd;
         double y = this.getY() + (double)(seat[1] * s) + passenger.getMyRidingOffset();
         move.accept(passenger, x, y, z);
      }
   }

   @Override
   protected void tickRidden(Player player, Vec3 input) {
      super.tickRidden(player, input);
      this.setRot(player.getYRot(), player.getXRot() * 0.5F);
      this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
   }

   @Override
   protected Vec3 getRiddenInput(Player player, Vec3 input) {
      float fwd = player.zza;
      if (fwd < 0.0F) {
         fwd *= 0.3F;
      }

      return new Vec3((double)(player.xxa * 0.5F), 0.0, (double)fwd);
   }

   @Override
   protected float getRiddenSpeed(Player player) {
      return (float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * (RiderInput.boost ? 1.4F : 1.0F);
   }

   @Override
   public void travel(Vec3 input) {
      if (this.isVehicle() && this.getControllingPassenger() instanceof Player p && this.canBeRidden()) {
         boolean up = this.level().isClientSide && RiderInput.up;
         boolean down = this.level().isClientSide && RiderInput.down;
         if (this.onGround() && !up) {
            super.travel(input);
         } else {
            float speed = (this.spec.single ? 1.1F : FLY_SPEED[this.getStage()]) * (RiderInput.boost ? 1.6F : 1.0F);
            Vec3 look = p.getLookAngle();
            Vec3 want = Vec3.ZERO;
            if (p.zza > 0.0F) {
               want = look.scale((double)speed);
            } else if (p.zza < 0.0F) {
               want = look.scale((double)(-speed) * 0.3);
            }

            if (p.xxa != 0.0F) {
               float yaw = this.getYRot() * (float) (Math.PI / 180.0);
               want = want.add((double)(p.xxa * Mth.cos(yaw) * speed) * 0.5, 0.0, (double)(p.xxa * Mth.sin(yaw) * speed) * 0.5);
            }

            double vy = want.y;
            if (up) {
               vy = Math.max(vy, 0.0) + (double)speed * 0.6;
            }

            if (down) {
               vy = Math.min(vy, 0.0) - (double)speed * 0.6;
            }

            want = new Vec3(want.x, vy, want.z);
            Vec3 v = this.getDeltaMovement().scale(0.85).add(want.scale(0.15));
            this.setDeltaMovement(v);
            this.move(MoverType.SELF, v);
            this.resetFallDistance();
            this.calculateEntityAnimation(false);
         }
      } else {
         super.travel(input);
      }
   }

   @Override
   protected void removePassenger(Entity passenger) {
      super.removePassenger(passenger);
      this.riderBreathing = false;
      if (!this.level().isClientSide && !this.onGround() && passenger instanceof LivingEntity le) {
         le.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
      }
   }

   @Override
   public boolean canSprint() {
      return true;
   }

   @Override
   public boolean causeFallDamage(float dist, float mult, DamageSource src) {
      return false;
   }

   @Override
   protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
   }

   @Override
   public boolean isInWall() {
      return this.getStage() < 3 && super.isInWall();
   }

   @Override
   public boolean removeWhenFarAway(double d) {
      return false;
   }

   @Override
   public boolean canBeLeashed(Player player) {
      return !this.isEgg() && super.canBeLeashed(player);
   }

   @Nullable
   @Override
   public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
      return null;
   }

   @Override
   public AABB getBoundingBoxForCulling() {
      return this.spec.single
         ? this.getBoundingBox().inflate(36.0)
         : this.getBoundingBox().inflate((double)(this.getBbWidth() * this.getRenderScale()) * 1.5 + 2.0);
   }

   @Override
   protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recent) {
      super.dropCustomDeathLoot(src, looting, recent);
      if (this.isSaddled()) {
         this.spawnAtLocation(Items.SADDLE);
      }
   }

   @Override
   protected SoundEvent getAmbientSound() {
      if (this.isEgg()) {
         return null;
      } else if (this.spec.single) {
         return this.random.nextInt(4) == 0 ? FireSteelMod.VHAGAR_ROAR.get() : FireSteelMod.VHAGAR_IDLE.get();
      } else {
         return this.getStage() >= 3 ? FireSteelMod.DRAGON_AMBIENT.get() : SoundEvents.PARROT_AMBIENT;
      }
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource src) {
      if (this.isEgg()) {
         return SoundEvents.TURTLE_EGG_CRACK;
      } else if (this.spec.single) {
         return FireSteelMod.VHAGAR_ATTACK.get();
      } else {
         return this.getStage() >= 3 ? FireSteelMod.DRAGON_HURT.get() : SoundEvents.PARROT_HURT;
      }
   }

   @Override
   protected SoundEvent getDeathSound() {
      if (this.isEgg()) {
         return SoundEvents.TURTLE_EGG_BREAK;
      } else if (this.spec.single) {
         return FireSteelMod.VHAGAR_ROAR.get();
      } else {
         return this.getStage() >= 3 ? FireSteelMod.DRAGON_DEATH.get() : SoundEvents.PARROT_DEATH;
      }
   }

   @Override
   protected float getSoundVolume() {
      return this.spec.single ? 4.0F : (this.getStage() >= 3 ? 2.0F : 1.0F);
   }

   @Override
   public int getAmbientSoundInterval() {
      return 300;
   }

   @Override
   public AnimatableInstanceCache getAnimatableInstanceCache() {
      return this.cache;
   }

   public boolean isAirborne() {
      return !this.onGround() && !this.isInWater() && (this.isDragonFlying() || this.isVehicle() || this.getStage() >= 3 && this.getDeltaMovement().y > -0.6);
   }

   private String prefix() {
      return switch (this.getStage()) {
         case 1 -> "b";
         case 2 -> "j";
         case 3 -> "t";
         default -> "";
         case 5 -> "e";
      };
   }

   private RawAnimation stageAnim(String state) {
      RawAnimation a = this.spec.loop(this.prefix() + state);
      if (a == null && (this.getStage() == 3 || this.getStage() == 5)) {
         a = this.spec.loop(state);
      }

      if (a == null && this.getStage() == 2) {
         a = this.spec.loop("b" + state);
      }

      return a;
   }

   private String movementState() {
      double h = Math.sqrt((this.getX() - this.xo) * (this.getX() - this.xo) + (this.getZ() - this.zo) * (this.getZ() - this.zo));
      double vy = this.getY() - this.yo;
      if (this.isAirborne()) {
         if (this.getStage() < 3) {
            return "fly";
         } else if (h < 0.08 && Math.abs(vy) < 0.1) {
            return "stationary";
         } else if (vy > 0.12) {
            return "flyup";
         } else if (vy < -0.35) {
            return "dive";
         } else {
            return vy < -0.08 ? "glide" : "fly";
         }
      } else {
         return h > 0.02 ? "walk" : "idle";
      }
   }

   @Override
   public void registerControllers(ControllerRegistrar controllers) {
      if (this.spec.single) {
         controllers.add(new AnimationController<>(this, "move", 5, state -> {
            String ms = this.movementState();
            RawAnimation a;
            if (this.isInSittingPose() && this.onGround()) {
               a = this.spec.loop("sitting");
            } else if (this.isBreathing()) {
               a = this.spec.loop(this.isAirborne() ? "fly_breath" : "ground_breath");
            } else if (this.isAirborne()) {
               a = this.spec.loop("fly");
            } else if (ms.equals("walk")) {
               a = this.spec.loop("walk");
            } else {
               a = this.spec.loop("land_idle");
            }

            return a == null ? PlayState.STOP : state.setAndContinue(a);
         }));
         AnimationController<DragonEntity> attack = new AnimationController<>(this, "attack", 2, state -> PlayState.STOP);
         RawAnimation bite = this.spec.playOnce("bite");
         if (bite != null) {
            attack.triggerableAnim("bite", bite);
         }

         controllers.add(attack);
      } else {
         controllers.add(new AnimationController<>(this, "move", 5, state -> {
            RawAnimation a = this.isEgg() ? this.spec.loop("egg") : this.stageAnim(this.movementState());
            if (a == null && !this.isEgg()) {
               a = this.stageAnim(this.isAirborne() ? "fly" : "idle");
            }

            if (a == null && !this.isEgg()) {
               a = this.stageAnim("idle");
            }

            return a == null ? PlayState.STOP : state.setAndContinue(a);
         }));
         controllers.add(new AnimationController<>(this, "tilt", 8, state -> {
            if (!this.isEgg() && this.isAirborne()) {
               RawAnimation a = this.stageAnim("tilt");
               return a == null ? PlayState.STOP : state.setAndContinue(a);
            } else {
               return PlayState.STOP;
            }
         }));
         controllers.add(new AnimationController<>(this, "look", 8, state -> {
            if (this.isEgg()) {
               return PlayState.STOP;
            } else {
               RawAnimation a = this.stageAnim(this.isAirborne() ? "look_at_player" : "look_at_playerg");
               return a == null ? PlayState.STOP : state.setAndContinue(a);
            }
         }));
         controllers.add(new AnimationController<>(this, "breath", 3, state -> {
            if (!this.isBreathing()) {
               return PlayState.STOP;
            } else {
               RawAnimation a = this.stageAnim("breath");
               return a == null ? PlayState.STOP : state.setAndContinue(a);
            }
         }));
      }
   }

   class FlyAroundGoal extends Goal {
      private int ticks;
      private Vec3 target;
      private boolean landing;

      FlyAroundGoal() {
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
      }

      @Override
      public boolean canUse() {
         return DragonEntity.this.getStage() >= 3
            && !DragonEntity.this.isVehicle()
            && !DragonEntity.this.isTame()
            && !DragonEntity.this.isOrderedToSit()
            && DragonEntity.this.getTarget() == null
            && (DragonEntity.this.isDragonFlying() || DragonEntity.this.onGround() && DragonEntity.this.random.nextInt(600) == 0);
      }

      @Override
      public boolean canContinueToUse() {
         return DragonEntity.this.isDragonFlying() && !DragonEntity.this.isVehicle() && !DragonEntity.this.isOrderedToSit();
      }

      @Override
      public void start() {
         DragonEntity.this.setDragonFlying(true);
         DragonEntity.this.getNavigation().stop();
         this.ticks = 300 + DragonEntity.this.random.nextInt(600);
         this.landing = false;
         this.pickTarget();
      }

      private void pickTarget() {
         double ang = DragonEntity.this.random.nextDouble() * Math.PI * 2.0;
         double dist = (double)(16 + DragonEntity.this.random.nextInt(32));
         double x = DragonEntity.this.getX() + Math.cos(ang) * dist;
         double z = DragonEntity.this.getZ() + Math.sin(ang) * dist;
         int ground = DragonEntity.this.level().getHeight(Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
         this.target = new Vec3(x, (double)(ground + 12 + DragonEntity.this.random.nextInt(20)), z);
      }

      @Override
      public void tick() {
         if (--this.ticks <= 0 && !this.landing) {
            this.landing = true;
            int ground = DragonEntity.this.level().getHeight(Types.MOTION_BLOCKING, DragonEntity.this.getBlockX(), DragonEntity.this.getBlockZ());
            this.target = new Vec3(
               DragonEntity.this.getX() + DragonEntity.this.getLookAngle().x * 8.0,
               (double)ground,
               DragonEntity.this.getZ() + DragonEntity.this.getLookAngle().z * 8.0
            );
         }

         Vec3 d = this.target.subtract(DragonEntity.this.position());
         if (!this.landing && d.length() < 4.0) {
            this.pickTarget();
         }

         double speed = (double)DragonEntity.FLY_SPEED[DragonEntity.this.getStage()] * 0.6;
         Vec3 want = d.normalize().scale(speed);
         DragonEntity.this.setDeltaMovement(DragonEntity.this.getDeltaMovement().scale(0.9).add(want.scale(0.1)));
         float yaw = (float)(Mth.atan2(d.z, d.x) * 180.0F / (float)Math.PI) - 90.0F;
         DragonEntity.this.setYRot(Mth.approachDegrees(DragonEntity.this.getYRot(), yaw, 4.0F));
         DragonEntity.this.yBodyRot = DragonEntity.this.getYRot();
         if (this.landing && (DragonEntity.this.onGround() || DragonEntity.this.isInWater())) {
            DragonEntity.this.setDragonFlying(false);
         }
      }

      @Override
      public void stop() {
         if (DragonEntity.this.onGround() || DragonEntity.this.isVehicle() || DragonEntity.this.isOrderedToSit()) {
            DragonEntity.this.setDragonFlying(false);
         }
      }
   }
}
