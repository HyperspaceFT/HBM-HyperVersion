package com.hbm.blocks.generic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class WasteEarthBlock extends Block {

    public WasteEarthBlock(Properties properties) {
        super(properties);
    }

    // Original WasteEarth.java:164-169: dead grass and mycelium decay into dirt when the block above is dark and blocks light.
    // getMaxLocalRawBrightness and getLightBlock are the 1.21.1 forms of the 1.7.10 getBlockLightValue and getBlockLightOpacity tests.
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos above = pos.above();
        if (level.getMaxLocalRawBrightness(above) < 4 && level.getBlockState(above).getLightBlock(level, above) > 2) {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
        }
    }
}
