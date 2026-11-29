package com.hbm.blocks.generic;

import com.hbm.blocks.NtmBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The hemp variant (WEED) of the original BlockNTMFlower: a one-block cross plant without collision that only stays on
 * grass, dirt, farmland, dead dirt and oily dirt (BlockNTMFlower.java:64-93). The original compares Blocks.dirt at any metadata,
 * which in 1.7.10 also covers coarse dirt (1) and podzol (2). canSurvive asks only that list, not the soil's own canSustainPlant, so no other
 * soil keeps it; BushBlock's updateShape drops it once the block below is gone.
 * Its tint (foliage colour in the world, grass colour as an item) is registered in NuclearTechModClient.
 * The original's random-tick growth into the two-block plant_tall or a dead plant (:120-203) is not ported: NEO has no plant_tall.
 */
public class HempBlock extends BushBlock {

    public static final MapCodec<HempBlock> CODEC = simpleCodec(HempBlock::new);

    public HempBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() { return CODEC; }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return this.mayPlaceOn(level.getBlockState(below), level, below);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.FARMLAND)
                || state.is(NtmBlocks.DIRT_DEAD.get()) || state.is(NtmBlocks.DIRT_OILY.get());
    }
}
