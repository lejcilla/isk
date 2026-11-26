package com.antinatural.worldgen;

import com.antinatural.AntiNatural;
import com.antinatural.entity.DragonEgg;
import com.antinatural.entity.RobustDragon;
import com.antinatural.registry.ModEntities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Bedrock dat:wild_dragon_nest_feature + the nest_spawner script: places the nest and then
 * 50% a wild dragon, 20% a dragon guarding an egg, 30% just an egg.
 */
public class DragonNestFeature extends Feature<NoneFeatureConfiguration> {
    private static final BlockPos PIVOT = new BlockPos(15, 0, 15);

    public DragonNestFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        int cx = (ctx.origin().getX() & ~15) + 8;
        int cz = (ctx.origin().getZ() & ~15) + 8;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx, cz);
        // "grounded" / "unburied": reasonably flat dry ground
        int min = y, max = y;
        for (int dx = -12; dx <= 12; dx += 12) {
            for (int dz = -12; dz <= 12; dz += 12) {
                int h = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx + dx, cz + dz);
                min = Math.min(min, h);
                max = Math.max(max, h);
                BlockPos top = new BlockPos(cx + dx, h - 1, cz + dz);
                if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.above()).isEmpty()) return false;
            }
        }
        if (max - min > 4) return false;
        BlockPos center = new BlockPos(cx, y - 1, cz);
        if (!level.getBlockState(center).is(BlockTags.DIRT) && !level.getBlockState(center).is(BlockTags.BASE_STONE_OVERWORLD)
                && !level.getBlockState(center).is(BlockTags.SAND)) return false;
        if (!TemplatePlacer.place(level, AntiNatural.id("wild_dragon_nest"), center, PIVOT, random)) return false;

        double sx = cx + 0.5, sy = y + 0.5, sz = cz + 0.5;
        float yaw = random.nextFloat() * 360f;
        float roll = random.nextFloat();
        if (roll < 0.70f) {
            RobustDragon dragon = ModEntities.ROBUST_DRAGON.get().create(level.getLevel());
            if (dragon != null) {
                dragon.moveTo(sx, sy, sz, yaw, 0);
                dragon.finalizeSpawn(level, level.getCurrentDifficultyAt(center), MobSpawnType.STRUCTURE, null, null);
                dragon.setupWildNestDragon(random);
                level.addFreshEntityWithPassengers(dragon);
            }
        }
        if (roll >= 0.50f) {
            DragonEgg egg = ModEntities.ROBUST_DRAGON_EGG.get().create(level.getLevel());
            if (egg != null) {
                egg.moveTo(sx + 1, sy, sz + 1, yaw, 0);
                egg.setVariant(20);
                level.addFreshEntityWithPassengers(egg);
            }
        }
        return true;
    }
}
