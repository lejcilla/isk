package com.antinatural.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

final class TemplatePlacer {
    private TemplatePlacer() {}

    /** Places a template with its pivot at {@code pivotWorld}, clipped to the 3x3 chunks a feature may write to. */
    static boolean place(WorldGenLevel level, ResourceLocation id, BlockPos pivotWorld, BlockPos pivotInTemplate, RandomSource random) {
        Optional<StructureTemplate> template = level.getLevel().getStructureManager().get(id);
        if (template.isEmpty()) return false;
        ChunkPos chunk = new ChunkPos(pivotWorld);
        BoundingBox box = new BoundingBox(chunk.getMinBlockX() - 16, level.getMinBuildHeight(), chunk.getMinBlockZ() - 16,
                chunk.getMaxBlockX() + 16, level.getMaxBuildHeight(), chunk.getMaxBlockZ() + 16);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(Rotation.getRandom(random))
                .setRotationPivot(pivotInTemplate)
                .setBoundingBox(box)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR)
                .setRandom(random);
        BlockPos origin = pivotWorld.offset(-pivotInTemplate.getX(), -pivotInTemplate.getY(), -pivotInTemplate.getZ());
        return template.get().placeInWorld(level, origin, origin, settings, random, 2);
    }
}
