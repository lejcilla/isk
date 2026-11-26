package com.antinatural.block;

import com.antinatural.AntiNatural;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Grows into the original "weirwoodv3" structure (now data/antinatural/structures/weirwood_tree.nbt). */
public class WeirwoodSaplingBlock extends SaplingBlock {
    /** Position of the trunk inside the template. */
    public static final BlockPos TRUNK = new BlockPos(5, 0, 5);

    public WeirwoodSaplingBlock(Properties props) {
        super(new AbstractTreeGrower() {
            @Override
            protected @Nullable ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
                return null;
            }
        }, props);
    }

    @Override
    public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (state.getValue(STAGE) == 0) {
            level.setBlock(pos, state.cycle(STAGE), 4);
            return;
        }
        placeTree(level, pos, random, true);
    }

    public static boolean placeTree(ServerLevel level, BlockPos pos, RandomSource random, boolean fromSapling) {
        Optional<StructureTemplate> template = level.getStructureManager().get(AntiNatural.id("weirwood_tree"));
        if (template.isEmpty()) return false;
        Rotation rotation = Rotation.getRandom(random);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setRotationPivot(TRUNK)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR)
                .setRandom(random);
        if (fromSapling) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 4);
        BlockPos origin = pos.offset(-TRUNK.getX(), 0, -TRUNK.getZ());
        template.get().placeInWorld(level, origin, origin, settings, random, 2);
        level.playSound(null, pos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0f, 0.8f);
        return true;
    }
}
