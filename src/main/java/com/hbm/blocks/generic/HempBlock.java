package com.hbm.blocks.generic;

import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.DeadPlantBlock.DeadPlantType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The hemp variant (WEED) of the original BlockNTMFlower: a one-block cross plant without collision that only stays on
 * grass, dirt, farmland, dead dirt and oily dirt (BlockNTMFlower.java:64-93). The original compares Blocks.dirt at any metadata,
 * which in 1.7.10 also covers coarse dirt (1) and podzol (2). canSurvive asks only that list, not the soil's own canSustainPlant, so no other
 * soil keeps it; BushBlock's updateShape drops it once the block below is gone.
 * Its tint (foliage colour in the world, grass colour as an item) is registered in NuclearTechModClient.
 * It grows on a random tick or with bone meal (:120-203) into the two-block plant_tall, or into a dead plant on dead or oily dirt.
 * It deliberately has no block state property: plant_hemp's saved state shape is frozen.
 */
public class HempBlock extends BushBlock implements BonemealableBlock {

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

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if(this.isValidBonemealTarget(level, pos, state) && this.isBonemealSuccess(level, random, pos, state) && random.nextInt(3) == 0) {
            this.performBonemeal(level, random, pos, state);
        }
    }

    /* grow condition: BlockNTMFlower.java:152-153, air above */
    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos above = pos.above();
        return !level.isOutsideBuildHeight(above) && level.isEmptyBlock(above);
    }

    /* chance: BlockNTMFlower.java:164-165 */
    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < 0.33F;
    }

    /* grow: BlockNTMFlower.java:178-188 */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockState soil = level.getBlockState(pos.below());
        if(soil.is(NtmBlocks.DIRT_DEAD.get()) || soil.is(NtmBlocks.DIRT_OILY.get())) {
            level.setBlock(pos, DeadPlantBlock.stateOf(DeadPlantType.GENERIC), 3);
            return;
        }

        BlockState tall = NtmBlocks.PLANT_TALL.get().defaultBlockState();
        level.setBlock(pos, tall, 3);
        level.setBlock(pos.above(), tall.setValue(TallPlantBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }
}
