package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.client.render.FireBeam;
import com.bloodwyrm.caraxes.client.render.FireJetFx;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.extra.FireColors;
import com.bloodwyrm.caraxes.hotd.HotdDragons;
import java.util.HashSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class FireBreath {
   public static final int WINDUP = 12;

   private FireBreath() {
   }

   public static FireBreath.Style style(CaraxesEntity var0) {
      if (var0 instanceof VhagarEntity) {
         return FireBreath.Style.VHAGAR;
      } else {
         return HotdDragons.isCannibal(var0.getType()) ? FireBreath.Style.CANNIBAL : FireBreath.Style.DEFAULT;
      }
   }

   public static boolean flaming(CaraxesEntity var0) {
      return var0.fireTicks > 12;
   }

   public static Vec3 aim(CaraxesEntity var0, float var1) {
      LivingEntity var2 = var0.getControllingPassenger();
      return (var2 != null ? var2.getViewVector(var1) : var0.getViewVector(var1)).normalize();
   }

   public static FireBreath.Jet jet(CaraxesEntity var0, float var1, @Nullable Vec3 var2) {
      FireBreath.Style var3 = style(var0);
      double var4 = CaraxesConfig.fireRange() * var3.range();
      Vec3 var6 = aim(var0, var1);
      Vec3 var7 = var6;
      double var8 = 7.0 * DragonSizes.mouthForward(var0);
      LivingEntity var10 = var0.getControllingPassenger();
      if (var10 != null) {
         Vec3 var11 = crosshair(var0, var10, var1, var4);
         Vec3 var12 = var2 != null ? var2 : headPoint(var0);
         Vec3 var13 = var11.subtract(var12);
         if (var13.lengthSqr() > 4.0) {
            Vec3 var14 = var13.normalize();
            double var15 = Mth.clamp((var14.dot(var6) - 0.15) / 0.35, 0.0, 1.0);
            var7 = var6.scale(1.0 - var15).add(var14.scale(var15)).normalize();
            if (var15 > 0.0) {
               var8 = Math.min(var8, Math.max(0.0, var13.length() - 2.5));
            }
         }
      }

      Vec3 var17 = var2 != null ? var2 : safeMouth(var0, var7, var8);
      return cast(var0, var10, var17, var7, var4);
   }

   public static FireBreath.Jet cast(CaraxesEntity var0, @Nullable LivingEntity var1, Vec3 var2, Vec3 var3, double var4) {
      Level var6 = var0.level();
      Vec3 var7 = var2.add(var3.scale(var4));
      BlockHitResult var8 = var6.clip(new ClipContext(var2, var7, Block.COLLIDER, Fluid.ANY, var0));
      Vec3 var9 = var8.getType() == Type.MISS ? var7 : var8.getLocation();
      EntityHitResult var10 = ProjectileUtil.getEntityHitResult(
         var6, var0, var2, var9, new AABB(var2, var9).inflate(1.5), var2x -> stopsJet(var0, var1, var2x), 0.3F
      );
      if (var10 != null) {
         Vec3 var13 = var10.getLocation();
         return new FireBreath.Jet(var2, var3, var13, var13.distanceTo(var2), null, null, var10.getEntity());
      } else if (var8.getType() == Type.MISS) {
         return new FireBreath.Jet(var2, var3, var7, var4, null, null, null);
      } else {
         Direction var11 = var8.getDirection();
         Vec3 var12 = new Vec3((double)var11.getStepX(), (double)var11.getStepY(), (double)var11.getStepZ());
         return new FireBreath.Jet(var2, var3, var9, var9.distanceTo(var2), var12, var8.getBlockPos(), null);
      }
   }

   private static Vec3 neckBase(CaraxesEntity var0) {
      float var1 = var0.yBodyRot * (float) (Math.PI / 180.0);
      Vec3 var2 = new Vec3((double)(-Mth.sin(var1)), 0.0, (double)Mth.cos(var1));
      return var0.position().add(var2.scale(1.5 * DragonSizes.mouthForward(var0))).add(0.0, 4.3 * DragonSizes.mouthUp(var0), 0.0);
   }

   private static Vec3 headPoint(CaraxesEntity var0) {
      float var1 = var0.yBodyRot * (float) (Math.PI / 180.0);
      Vec3 var2 = new Vec3((double)(-Mth.sin(var1)), 0.0, (double)Mth.cos(var1));
      return neckBase(var0).add(var2.scale(6.5 * DragonSizes.mouthForward(var0)));
   }

   private static Vec3 safeMouth(CaraxesEntity var0, Vec3 var1, double var2) {
      Vec3 var4 = neckBase(var0);
      Vec3 var5 = headPoint(var0).add(var1.scale(var2));
      Vec3 var6 = var5.subtract(var4);
      double var7 = var6.length();
      if (var7 < 0.001) {
         return var5;
      } else {
         BlockHitResult var9 = var0.level().clip(new ClipContext(var4, var5, Block.COLLIDER, Fluid.NONE, var0));
         if (var9.getType() == Type.MISS) {
            return var5;
         } else {
            double var10 = Math.max(0.0, var9.getLocation().distanceTo(var4) - 0.5);
            return var4.add(var6.scale(var10 / var7));
         }
      }
   }

   private static Vec3 crosshair(CaraxesEntity var0, LivingEntity var1, float var2, double var3) {
      Level var5 = var0.level();
      Vec3 var6 = var1.getEyePosition(var2);
      Vec3 var7 = var1.getViewVector(var2);
      Vec3 var8 = var6.add(var7.scale(var3 + 12.0 * DragonSizes.mouthForward(var0)));
      BlockHitResult var9 = var5.clip(new ClipContext(var6, var8, Block.COLLIDER, Fluid.ANY, var1));
      if (var9.getType() != Type.MISS) {
         var8 = var9.getLocation();
      }

      EntityHitResult var10 = ProjectileUtil.getEntityHitResult(
         var5, var1, var6, var8, new AABB(var6, var8).inflate(1.0), var2x -> stopsJet(var0, var1, var2x), 0.3F
      );
      return var10 != null ? var10.getEntity().getBoundingBox().getCenter() : var8;
   }

   private static boolean stopsJet(CaraxesEntity var0, @Nullable LivingEntity var1, Entity var2) {
      return var2 instanceof LivingEntity
         && var2.isAlive()
         && !var2.isSpectator()
         && var2 != var0
         && var2 != var1
         && !var0.hasPassenger(var2)
         && var2.getVehicle() != var0
         && (var1 != null || !var0.mind().spares(var2));
   }

   public static double splashRadius(FireBreath.Style var0, FireBreath.Jet var1) {
      double var2 = (2.0 + var1.length() * 0.05) * var0.burnRadius();
      return var1.landed() ? var2 : var2 * 0.5;
   }

   public static Vec3 approxMouth(CaraxesEntity var0, Vec3 var1) {
      float var2 = var0.yBodyRot * (float) (Math.PI / 180.0);
      Vec3 var3 = new Vec3((double)(-Mth.sin(var2)), 0.0, (double)Mth.cos(var2));
      Vec3 var4 = var0.position().add(var3.scale(1.5 * DragonSizes.mouthForward(var0))).add(0.0, 4.3 * DragonSizes.mouthUp(var0), 0.0);
      return var4.add(var3.scale(6.5 * DragonSizes.mouthForward(var0))).add(var1.scale(7.0 * DragonSizes.mouthForward(var0)));
   }

   public static void tick(CaraxesEntity var0) {
      Level var1 = var0.level();
      if (!var1.isClientSide && var0.isBreathingFire() && (var0.getControllingPassenger() == null && var0.aiFireTicks <= 0 || !var0.isAlive())) {
         var0.setBreathingFire(false);
      }

      if (var0.isBreathingFire()) {
         var0.fireTicks++;
      } else {
         var0.fireTicks = 0;
      }

      if (var0.fireTicks > 0) {
         if (var1.isClientSide) {
            clientTick(var0);
         } else {
            serverTick(var0);
         }
      }
   }

   private static void serverTick(CaraxesEntity var0) {
      Level var1 = var0.level();
      RandomSource var2 = var0.getRandom();
      FireBreath.Style var3 = style(var0);
      if (var0.fireTicks == 1) {
         var1.playSound(
            null,
            var0.getX(),
            var0.getY() + 4.0,
            var0.getZ(),
            SoundEvents.ENDER_DRAGON_GROWL,
            SoundSource.HOSTILE,
            3.0F * var3.volume(),
            (0.75F + var2.nextFloat() * 0.1F) * var3.pitch()
         );
      }

      if (var0.fireTicks > 12) {
         FireBreath.Jet var4 = jet(var0, 1.0F, null);
         Vec3 var5 = var4.dir();
         Vec3 var6 = var4.mouth();
         if (var0.fireTicks == 13) {
            var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 4.0F * var3.volume(), 0.5F * var3.pitch());
         }

         if (var0.fireTicks % 4 == 0) {
            var1.playSound(
               null,
               var6.x,
               var6.y,
               var6.z,
               SoundEvents.FIRECHARGE_USE,
               SoundSource.HOSTILE,
               3.0F * var3.volume(),
               (0.55F + var2.nextFloat() * 0.2F) * var3.pitch()
            );
         }

         if (var0.fireTicks % 9 == 0) {
            var1.playSound(
               null,
               var6.x,
               var6.y,
               var6.z,
               SoundEvents.BLAZE_SHOOT,
               SoundSource.HOSTILE,
               2.5F * var3.volume(),
               (0.4F + var2.nextFloat() * 0.15F) * var3.pitch()
            );
         }

         if (var4.landed() && var0.fireTicks % 6 == 0) {
            Vec3 var7 = var4.end();
            var1.playSound(
               null,
               var7.x,
               var7.y,
               var7.z,
               SoundEvents.GENERIC_BURN,
               SoundSource.HOSTILE,
               1.6F * var3.volume(),
               (0.5F + var2.nextFloat() * 0.2F) * var3.pitch()
            );
         }

         float var22 = (float)(CaraxesConfig.fireDamage() * var3.damage());
         LivingEntity var8 = var0.getControllingPassenger();
         DamageSource var9 = new DamageSource(
            var1.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE), var0, (Entity)(var8 != null ? var8 : var0)
         );
         // dragons are fire-proof, so dragon fire hits other dragons as a plain attack instead of as flames
         DamageSource dragonSrc = new DamageSource(
            var1.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.MOB_ATTACK), var0, var0
         );
         HashSet var10 = new HashSet();
         AABB var11 = new AABB(var6, var4.end()).inflate(1.5 + var3.width());

         for (Entity var13 : var1.getEntities(var0, var11, var2x -> burns(var0, var8, var2x))) {
            Vec3 var14 = var13.getBoundingBox().getCenter();
            Vec3 var15 = var14.subtract(var6);
            double var16 = var15.dot(var5);
            if (!(var16 < -1.0) && !(var16 > var4.length() + 1.0)) {
               double var18 = var15.subtract(var5.scale(var16)).length();
               double var20 = (0.7 + Math.max(0.0, var16) * 0.03) * var3.width() + (double)var13.getBbWidth() * 0.5;
               if (var18 <= var20 && var1.clip(new ClipContext(var6, var14, Block.COLLIDER, Fluid.NONE, var0)).getType() != Type.BLOCK) {
                  burn(var0, var13, var9, dragonSrc, var22, var5.scale(0.15 * var3.push()), var3);
                  var10.add(var13);
               }
            }
         }

         double var23 = splashRadius(var3, var4);
         Vec3 var24 = var4.splashCenter(var23);

         for (Entity var26 : var1.getEntities(var0, new AABB(var24, var24).inflate(var23 + 2.0), var3x -> !var10.contains(var3x) && burns(var0, var8, var3x))) {
            Vec3 var17 = var26.getBoundingBox().getCenter();
            double var27 = Math.max(0.0, var17.distanceTo(var24) - (double)var26.getBbWidth() * 0.5);
            if (var27 <= var23 && var1.clip(new ClipContext(var24, var17, Block.COLLIDER, Fluid.NONE, var0)).getType() != Type.BLOCK) {
               Vec3 var28 = var17.subtract(var24);
               Vec3 var21 = var28.lengthSqr() < 1.0E-4 ? var5 : new Vec3(var28.x, 0.0, var28.z).normalize().add(0.0, 0.3, 0.0);
               burn(var0, var26, var9, dragonSrc, var22 * (float)(1.0 - 0.4 * var27 / var23), var21.scale(0.12 * var3.push()), var3);
            }
         }

         // real fire where the flames touch: on the block the jet hits and in a patch around where it lands
         if (CaraxesConfig.fireBurnsBlocks()
            && (var8 instanceof net.minecraft.world.entity.player.Player
               || CaraxesConfig.aiFireBurnsBlocks() && ForgeEventFactory.getMobGriefingEvent(var1, var0))) {
            burnBlocks(var0, var1, var2, var3, var4, var24, var23);
         }
      }
   }

   /** Sets blocks alight where the jet lands and in a patch around it (not through walls), and along the way where it skims the ground. */
   private static void burnBlocks(CaraxesEntity d, Level level, RandomSource rnd, FireBreath.Style st, FireBreath.Jet j, Vec3 center, double radius) {
      if (j.block() != null && j.normal() != null) {
         Direction face = Direction.getNearest(j.normal().x, j.normal().y, j.normal().z);
         ignite(level, j.block().relative(face));
         ignite(level, j.block().above());
      }

      if (j.entity() != null) {
         BlockPos under = j.entity().blockPosition();
         for (int y = 0; y <= 3; y++) {
            if (ignite(level, under.below(y))) {
               break;
            }
         }
      }

      // the jet skimming over grass, leaves or the ground sets it alight too
      if (d.fireTicks % 2 == 0) {
         int steps = (int)Math.min(48.0, j.length() / 1.5);
         for (int i = 2; i <= steps; i++) {
            if (rnd.nextFloat() < 0.35F) {
               Vec3 at = j.mouth().add(j.dir().scale(j.length() * i / Math.max(1, steps)));
               BlockPos q = BlockPos.containing(at);
               BlockState s = level.getBlockState(q);
               if (!s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty()) {
                  ignite(level, q);
               } else if (s.isAir() && !level.getBlockState(q.below()).isAir()) {
                  ignite(level, q);
               }
            }
         }
      }

      if (!j.landed()) {
         return;
      }

      int tries = (int)Math.max(1L, Math.round(4.0 * CaraxesConfig.fireBurnAmount() * st.burnRadius()));
      for (int i = 0; i < tries; i++) {
         double a = rnd.nextDouble() * Math.PI * 2.0;
         double r = radius * Math.sqrt(rnd.nextDouble());
         int x = Mth.floor(center.x + Math.cos(a) * r);
         int z = Mth.floor(center.z + Math.sin(a) * r);
         int top = Mth.floor(center.y) + 3;
         for (int y = top; y >= top - 8; y--) {
            BlockPos q = new BlockPos(x, y, z);
            if (open(level, q) && !open(level, q.below())) {
               Vec3 qc = Vec3.atCenterOf(q);
               if (level.clip(new ClipContext(center, qc, Block.COLLIDER, Fluid.NONE, d)).getType() != Type.BLOCK) {
                  ignite(level, q);
               }
               break;
            }
         }
      }
   }

   private static boolean open(Level level, BlockPos pos) {
      BlockState s = level.getBlockState(pos);
      return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
   }

   /** Puts fire at pos if it is air or a plant (grass, flowers, snow layer) and fire can stay there. */
   private static boolean ignite(Level level, BlockPos pos) {
      if (!level.isLoaded(pos)) {
         return false;
      }
      BlockState s = level.getBlockState(pos);
      if (!s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty())) {
         return false;
      }
      if (s.getBlock() instanceof BaseFireBlock) {
         return true;
      }
      BlockState fire = BaseFireBlock.getState(level, pos);
      if (!fire.canSurvive(level, pos)) {
         return false;
      }
      level.setBlock(pos, fire, 11);
      return true;
   }

   private static boolean burns(CaraxesEntity var0, @Nullable LivingEntity var1, Entity var2) {
      return var2 instanceof LivingEntity && var2.isAlive() && var2 != var1 && !var0.hasPassenger(var2) && (var1 != null || !var0.mind().spares(var2));
   }

   private static void burn(CaraxesEntity from, Entity var0, DamageSource var1, DamageSource dragonSrc, float var2, Vec3 var3, FireBreath.Style var4) {
      var0.setSecondsOnFire(var4.burnSeconds());
      boolean hit;
      if (DragonClash.isDragon(var0) && CaraxesConfig.dragonFireHurtsDragons()) {
         // a dragon caught in another dragon's fire gets hurt (they are fire-proof otherwise) and fights back
         DragonClash.burningFrom = from;
         try {
            hit = var0.hurt(dragonSrc, var2);
         } finally {
            DragonClash.burningFrom = null;
         }
         if (hit) {
            DragonClash.onBurnedByDragon(var0, from);
         }
      } else {
         hit = var0.hurt(var1, var2);
      }
      if (hit) {
         var0.setDeltaMovement(var0.getDeltaMovement().add(var3));
      }
   }

   private static void clientTick(CaraxesEntity var0) {
      Level var1 = var0.level();
      RandomSource var2 = var0.getRandom();
      FireBreath.Style var3 = style(var0);
      double var4 = CaraxesConfig.fireRange() * var3.range();
      FireBreath.Jet var6 = jet(var0, 1.0F, null);
      Vec3 var7 = var0.clientMouth != null && var0.tickCount - var0.clientMouthTick <= 3 ? var0.clientMouth : null;
      if (var7 != null) {
         Vec3 var8 = var6.end().subtract(var7);
         double var9 = var8.length();
         if (var9 > 1.5 && var8.scale(1.0 / var9).dot(var6.dir()) > 0.2) {
            var6 = new FireBreath.Jet(var7, var8.scale(1.0 / var9), var6.end(), var9, var6.normal(), var6.block(), var6.entity());
         } else {
            var6 = cast(var0, var0.getControllingPassenger(), var7, var6.dir(), var4);
         }
      }

      Vec3 var28 = var6.dir();
      var0.clientFireDir = var28;
      if (var0.fireTicks > 12) {
         double var29 = CaraxesConfig.fireAmount();
         double var11 = Math.min(1.0, (double)(var0.fireTicks - 12) / 4.0);
         double var13 = Math.max(1.6, var4 / 13.0);
         float var15 = (float)var3.width();
         ParticleOptions var16 = FireColors.flame(var0);
         FireBeam var17 = FireJetFx.beam(var0, var0.fireTicks == 13);
         var17.set(var6.mouth(), var6.end(), var6.normal());
         int var18 = (int)Math.round(36.0 * var29 * var11 * var3.particles());

         for (int var19 = 0; var19 < var18; var19++) {
            double var20 = var13 * (0.93 + var2.nextDouble() * 0.14);
            double var22 = (0.012 + var2.nextDouble() * 0.018) * var3.width();
            double var24 = var2.nextDouble();
            double var26 = Math.min(1.0, var20 * var24 / Math.max(0.5, var17.length));
            FireJetFx.beamFlame(var16, var17, var26, var20, var2.nextGaussian() * var22, var2.nextGaussian() * var22, var15);
         }

         if (!((double)(var0.fireTicks - 12) * var13 < var6.length())) {
            double var30 = splashRadius(var3, var6);
            Vec3 var21 = var6.splashCenter(var30);
            boolean var31 = var6.block() != null && !var1.getFluidState(var6.block()).isEmpty();
            if (var31) {
               for (int var23 = 0; var23 < (int)(6.0 * var29 * var3.particles()); var23++) {
                  var1.addAlwaysVisibleParticle(
                     ParticleTypes.CLOUD,
                     true,
                     var21.x + var2.nextGaussian() * var30 * 0.4,
                     var21.y + var2.nextDouble() * 0.5,
                     var21.z + var2.nextGaussian() * var30 * 0.4,
                     var2.nextGaussian() * 0.05,
                     0.12 + var2.nextDouble() * 0.1,
                     var2.nextGaussian() * 0.05
                  );
               }
            } else {
               for (int var32 = 0; var32 < (int)Math.round(4.0 * var29 * var3.particles()); var32++) {
                  Vec3 var33 = var28.scale(var13 * 0.5);
                  FireJetFx.flame(
                     var16,
                     var6.end().x - var28.x * 0.4,
                     var6.end().y - var28.y * 0.4,
                     var6.end().z - var28.z * 0.4,
                     var33.x,
                     var33.y,
                     var33.z,
                     0.0,
                     var6.normal(),
                     var15 * 1.15F
                  );
               }
            }
         }
      }
   }

   public static record Jet(Vec3 mouth, Vec3 dir, Vec3 end, double length, @Nullable Vec3 normal, @Nullable BlockPos block, @Nullable Entity entity) {
      public boolean landed() {
         return this.block != null || this.entity != null;
      }

      public Vec3 splashCenter(double var1) {
         if (this.normal == null) {
            return this.end.subtract(this.dir.scale(0.5));
         } else {
            Vec3 var3 = this.dir.subtract(this.normal.scale(this.dir.dot(this.normal)));
            return this.end.add(this.normal.scale(0.6)).add(var3.scale(Math.min(2.0, var1 * 0.3)));
         }
      }
   }

   public static record Style(
      double range, double width, double damage, int burnSeconds, double rays, double burnRadius, double particles, float pitch, float volume, double push
   ) {
      public static final FireBreath.Style DEFAULT = new FireBreath.Style(1.0, 1.0, 1.0, 8, 1.0, 1.0, 1.0, 1.0F, 1.0F, 1.0);
      public static final FireBreath.Style VHAGAR = new FireBreath.Style(1.8, 1.9, 1.6, 14, 3.0, 1.9, 1.9, 0.68F, 1.5F, 1.8);
      public static final FireBreath.Style CANNIBAL = new FireBreath.Style(1.5, 1.5, 1.35, 11, 2.0, 1.5, 1.5, 0.8F, 1.3F, 1.4);
   }
}
