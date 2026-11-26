package com.antinatural.worldgen;

import com.antinatural.AntiNatural;
import com.antinatural.block.WeirwoodSaplingBlock;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Bedrock heart:weirwood_tree_feature: the weirwoodv3 structure on grass/dirt in forests and taigas. */
public class WeirwoodTreeFeature extends Feature<NoneFeatureConfiguration> {
    public WeirwoodTreeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        BlockPos pos = new BlockPos(origin.getX(), y, origin.getZ());
        if (!level.getBlockState(pos.below()).is(BlockTags.DIRT) || !level.getFluidState(pos).isEmpty()) return false;
        // need a bit of open space around the trunk
        for (int dy = 1; dy <= 4; dy++) {
            if (!level.isEmptyBlock(pos.above(dy)) && !level.getBlockState(pos.above(dy)).is(BlockTags.LEAVES)) return false;
        }
        return TemplatePlacer.place(level, AntiNatural.id("weirwood_tree"), pos, WeirwoodSaplingBlock.TRUNK, ctx.random());
    }
}
