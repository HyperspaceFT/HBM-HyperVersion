package com.hbm.blocks.generic;

import com.hbm.blocks.NtmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The oil deposit (original ore_oil, a BlockOre). Original BlockOre.java:190-196: when a neighbour changes and the block below is an
 * empty deposit, the two swap, so oil sinks layer by layer towards the drill points that empty it.
 */
public class OilOreBlock extends Block {

    public OilOreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if(level.isClientSide) return;

        BlockPos below = pos.below();
        if(level.getBlockState(below).is(NtmBlocks.ORE_OIL_EMPTY.get())) {
            level.setBlock(pos, NtmBlocks.ORE_OIL_EMPTY.get().defaultBlockState(), 3);
            level.setBlock(below, NtmBlocks.ORE_OIL.get().defaultBlockState(), 3);
        }
    }
}
