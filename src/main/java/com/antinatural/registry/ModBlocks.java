package com.antinatural.registry;

import com.antinatural.AntiNatural;
import com.antinatural.block.CarvedWeirwoodLogBlock;
import com.antinatural.block.WeirwoodLogBlock;
import com.antinatural.block.WeirwoodSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AntiNatural.MODID);

    public static final RegistryObject<Block> STRIPPED_WEIRWOOD_LOG = BLOCKS.register("stripped_weirwood_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.STRIPPED_BIRCH_LOG).mapColor(MapColor.SNOW)) {
                @Override public boolean isFlammable(BlockState s, BlockGetter l, BlockPos p, Direction d) { return true; }
                @Override public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 5; }
                @Override public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 5; }
            });
    public static final RegistryObject<Block> WEIRWOOD_LOG = BLOCKS.register("weirwood_log",
            () -> new WeirwoodLogBlock(BlockBehaviour.Properties.copy(Blocks.BIRCH_LOG).mapColor(MapColor.SNOW)));
    public static final RegistryObject<Block> CARVED_WEIRWOOD_LOG = BLOCKS.register("carved_weirwood_log",
            () -> new CarvedWeirwoodLogBlock(BlockBehaviour.Properties.copy(Blocks.BIRCH_LOG).mapColor(MapColor.SNOW)));
    public static final RegistryObject<Block> WEIRWOOD_PLANKS = BLOCKS.register("weirwood_planks",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.BIRCH_PLANKS).mapColor(MapColor.SNOW)) {
                @Override public boolean isFlammable(BlockState s, BlockGetter l, BlockPos p, Direction d) { return true; }
                @Override public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 20; }
                @Override public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 5; }
            });
    public static final RegistryObject<Block> WEIRWOOD_LEAVES = BLOCKS.register("weirwood_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_RED)) {
                @Override public boolean isFlammable(BlockState s, BlockGetter l, BlockPos p, Direction d) { return true; }
                @Override public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 60; }
                @Override public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) { return 30; }
            });
    public static final RegistryObject<Block> WEIRWOOD_SAPLING = BLOCKS.register("weirwood_sapling",
            () -> new WeirwoodSaplingBlock(BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING)));

    public static final RegistryObject<Block> NEST_BLOCK_DRY = BLOCKS.register("nest_block_dry",
            () -> new Block(nest().lightLevel(s -> 0)));
    public static final RegistryObject<Block> NEST_BLOCK_EMBERS = BLOCKS.register("nest_block_embers",
            () -> new Block(nest().lightLevel(s -> 3)));
    public static final RegistryObject<Block> NEST_BLOCK_BURNED = BLOCKS.register("nest_block_burned",
            () -> new Block(nest().lightLevel(s -> 5)));

    private static BlockBehaviour.Properties nest() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(1.5f, 3.0f)
                .sound(SoundType.ROOTED_DIRT).requiresCorrectToolForDrops();
    }
}
