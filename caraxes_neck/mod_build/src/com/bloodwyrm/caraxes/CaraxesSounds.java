package com.bloodwyrm.caraxes;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.Mood;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;

/**
 * Caraxes's own voice. Only the Caraxes variant uses it; every other dragon keeps
 * the sounds it had.
 *
 * idle   - relaxed rumbles and chirps        growl - irritated / angry / hunting
 * call   - the siren wail, mostly in flight  sleep - slow rumbling breaths
 * warn   - snarl when something comes close  roar  - the full screech
 * bite   - snarl on a bite / prey shake      hurt, death
 * breath - rumble as the fire builds         wing  - wing buffet
 */
public final class CaraxesSounds {
   public static final SoundEvent IDLE = ev("caraxes.idle");
   public static final SoundEvent GROWL = ev("caraxes.growl");
   public static final SoundEvent CALL = ev("caraxes.call");
   public static final SoundEvent SLEEP = ev("caraxes.sleep");
   public static final SoundEvent WARN = ev("caraxes.warn");
   public static final SoundEvent ROAR = ev("caraxes.roar");
   public static final SoundEvent BITE = ev("caraxes.bite");
   public static final SoundEvent HURT = ev("caraxes.hurt");
   public static final SoundEvent DEATH = ev("caraxes.death");
   public static final SoundEvent BREATH = ev("caraxes.breath");
   public static final SoundEvent WING = ev("caraxes.wing");

   private CaraxesSounds() {
   }

   private static SoundEvent ev(String name) {
      return SoundEvent.m_262824_(new ResourceLocation("caraxes", name));
   }

   public static boolean isCaraxes(Entity e) {
      return e != null && "caraxes".equals(DragonSizes.nameOf(e));
   }

   /** Swaps the vanilla stand-ins the mod plays through CaraxesEntity.playSound. */
   public static SoundEvent remap(CaraxesEntity e, SoundEvent s) {
      if (s == null || !isCaraxes(e)) {
         return s;
      } else if (s == SoundEvents.f_12285_) {
         return WARN;
      } else if (s == SoundEvents.f_11894_) {
         return ROAR;
      } else if (s == SoundEvents.f_12357_) {
         return BITE;
      } else {
         return s == SoundEvents.f_11893_ ? WING : s;
      }
   }

   /** The stand-ins were pitched far down to sound big; the real voice plays near natural pitch. */
   public static float pitch(CaraxesEntity e, SoundEvent s, float p) {
      if (s == null || !isCaraxes(e)) {
         return p;
      } else if (s == SoundEvents.f_12285_ || s == SoundEvents.f_11894_ || s == SoundEvents.f_12357_) {
         return 0.93F + e.m_217043_().m_188501_() * 0.14F;
      } else {
         return s == SoundEvents.f_11893_ ? 0.9F + e.m_217043_().m_188501_() * 0.2F : p;
      }
   }

   /** Fire breath: the growl that opens a breath becomes Caraxes's fire rumble. */
   public static SoundEvent breath(CaraxesEntity e, SoundEvent s) {
      return s == SoundEvents.f_11894_ && isCaraxes(e) ? BREATH : s;
   }

   public static SoundEvent ambient(CaraxesEntity e) {
      if (!isCaraxes(e)) {
         return null;
      } else if (e.isAsleep()) {
         return SLEEP;
      } else {
         Mood m = e.getMood();
         if (m == Mood.ANGRY || m == Mood.IRRITATED || m == Mood.DEFENSIVE || e.m_5448_() != null) {
            return GROWL;
         } else if (!e.m_20096_() && !e.m_20069_()) {
            return e.m_217043_().m_188501_() < 0.45F ? CALL : IDLE;
         } else {
            return m == Mood.ALERT && e.m_217043_().m_188501_() < 0.3F ? GROWL : IDLE;
         }
      }
   }

   public static SoundEvent hurt(CaraxesEntity e, SoundEvent fallback) {
      return isCaraxes(e) ? HURT : fallback;
   }

   public static SoundEvent death(CaraxesEntity e, SoundEvent fallback) {
      return isCaraxes(e) ? DEATH : fallback;
   }

   public static float volume(CaraxesEntity e, float v) {
      if (!isCaraxes(e)) {
         return v;
      } else {
         return e.isAsleep() ? 1.2F : 3.0F;
      }
   }

   public static int interval(CaraxesEntity e, int v) {
      if (!isCaraxes(e)) {
         return v;
      } else {
         return e.isAsleep() ? 90 : 200;
      }
   }
}
