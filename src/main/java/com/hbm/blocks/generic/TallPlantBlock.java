package com.hbm.blocks.generic;

import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.DeadPlantBlock.DeadPlantType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import javax.annotation.Nullable;

/**
 * The hemp variant (WEED) of the original BlockTallPlant: the two-block plant that plant_hemp grows into. It stands on the hemp's
 * soils, does not grow further and takes no bone meal (:247). Each half gives one hemp (:52-78); a lower half that loses its upper
 * half falls back to plant_hemp (:147-160), an upper half that loses its lower half vanishes without a drop (:139-145).
 * Its tint (foliage colour in the world, grass colour as an item) is registered in NuclearTechModClient.
 */
public class TallPlantBlock extends BushBlock {

    public static final MapCodec<TallPlantBlock> CODEC = simpleCodec(TallPlantBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public TallPlantBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    /** The original's soils are the hemp's (BlockTallPlant.java:128-130 against BlockNTMFlower), so a grown plant keeps its soil. */
    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.FARMLAND)
                || state.is(NtmBlocks.DIRT_DEAD.get()) || state.is(NtmBlocks.DIRT_OILY.get());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        if(state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return belowState.is(this) && belowState.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return this.mayPlaceOn(belowState, level, below);
    }

    /** Only with air above (BlockTallPlant.java:124-126), not the 1.21 replaceable test that would also allow grass or snow there. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        Level level = context.getLevel();
        if(level.isOutsideBuildHeight(above) || !level.getBlockState(above).isAir()) return null;
        return this.defaultBlockState();
    }

    /** BlockTallPlant.onBlockPlacedBy (:196-198): the placed lower half adds its upper half. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Survival is checked in neighborChanged as the original checkAndDropBlock, so a lost upper half does not drop. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if(level.isClientSide) return;

        if(!state.canSurvive(level, pos)) {
            if(state.getValue(HALF) == DoubleBlockHalf.LOWER) dropResources(state, level, pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            return;
        }

        // A lower half that lost its upper half falls back to the small hemp (BlockTallPlant.java:147-160)
        if(state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            BlockState above = level.getBlockState(pos.above());
            if(!above.is(this) || above.getValue(HALF) != DoubleBlockHalf.UPPER) {
                BlockState hemp = NtmBlocks.PLANT_HEMP.get().defaultBlockState();
                if(hemp.canSurvive(level, pos)) level.setBlock(pos, hemp, 3);
            }
        }
    }

    /** BlockTallPlant.onBlockHarvested (:178-193): breaking the lower half also harvests the upper one, without drops in creative mode. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if(!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            BlockPos above = pos.above();
            BlockState upper = level.getBlockState(above);

            if(upper.is(this) && upper.getValue(HALF) == DoubleBlockHalf.UPPER) {
                if(player.hasInfiniteMaterials()) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    dropResources(upper, level, above, null, player, player.getMainHandItem());
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    /** BlockTallPlant.updateTick (:211-215): on dead or oily dirt the lower half withers at once; the upper half then loses its support. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState soil = level.getBlockState(pos.below());
        if(soil.is(NtmBlocks.DIRT_DEAD.get()) || soil.is(NtmBlocks.DIRT_OILY.get())) {
            level.setBlock(pos, DeadPlantBlock.stateOf(DeadPlantType.BIGFLOWER), 3);
        }
    }
}
