package com.bloodwyrm.caraxes.extra;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.registry.ModParticles;
import com.bloodwyrm.caraxes.titans.VhagarDragon;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityType;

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
                }
            }
        }

        return (ParticleOptions)(var1 != null ? var1 : (ParticleOptions)ModParticles.DRAGON_FLAME.get());
    }
}
