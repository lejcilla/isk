package com.bloodwyrm.caraxes.extra;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.hotd.HotdDragons;
import com.bloodwyrm.caraxes.registry.ModParticles;
import com.bloodwyrm.caraxes.titans.VhagarDragon;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3f;

public final class FireColors {
    private FireColors() {
    }

    public static ParticleOptions flame(CaraxesEntity var0) {
        SimpleParticleType var1 = null;
        if (var0 != null) {
            EntityType var2 = var0.getType();
            if (var2 != null) {
                if (var2 == ExtraDragons.DROGON) {
                    var1 = ExtraDragons.DROGON_FLAME;
                } else if (var2 == ExtraDragons.RHAEGAL) {
                    var1 = ExtraDragons.RHAEGAL_FLAME;
                } else if (var2 == ExtraDragons.VISERION) {
                    var1 = ExtraDragons.VISERION_FLAME;
                } else if (var2 == VhagarDragon.VHAGAR) {
                    var1 = VhagarDragon.VHAGAR_FLAME;
                } else if (HotdDragons.isCannibal(var2) && HotdDragons.CANNIBAL_FLAME != null) {
                    var1 = HotdDragons.CANNIBAL_FLAME;
                } else if (HotdDragons.isSunfyre(var2) && HotdDragons.SUNFYRE_FLAME != null) {
                    var1 = HotdDragons.SUNFYRE_FLAME;
                }
            }
        }

        return (ParticleOptions)(var1 != null ? var1 : (ParticleOptions)ModParticles.DRAGON_FLAME.get());
    }

    /** Bright green-white sparks for the Cannibal's mouth (they drift on the air like the vanilla flame). */
    private static final DustParticleOptions CANNIBAL_SPARK = new DustParticleOptions(new Vector3f(0.55F, 1.0F, 0.45F), 1.4F);
    /** Glowing green embers thrown out of the Cannibal's fire, in place of the orange lava sparks. */
    private static final DustParticleOptions CANNIBAL_EMBER = new DustParticleOptions(new Vector3f(0.18F, 0.95F, 0.2F), 2.2F);

    /** Pale gold sparks for Sunfyre's mouth. */
    private static final DustParticleOptions SUNFYRE_SPARK = new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.45F), 1.4F);
    /** Glowing golden embers thrown out of Sunfyre's fire. */
    private static final DustParticleOptions SUNFYRE_EMBER = new DustParticleOptions(new Vector3f(1.0F, 0.74F, 0.12F), 2.2F);

    /** Small flame at the mouth before and during the breath. */
    public static ParticleOptions spark(CaraxesEntity d) {
        if (d != null && HotdDragons.isCannibal(d.getType())) {
            return CANNIBAL_SPARK;
        }

        return d != null && HotdDragons.isSunfyre(d.getType()) ? SUNFYRE_SPARK : ParticleTypes.FLAME;
    }

    /** Embers thrown out along the fire. */
    public static ParticleOptions ember(CaraxesEntity d) {
        if (d != null && HotdDragons.isCannibal(d.getType())) {
            return CANNIBAL_EMBER;
        }

        return d != null && HotdDragons.isSunfyre(d.getType()) ? SUNFYRE_EMBER : ParticleTypes.LAVA;
    }
}
