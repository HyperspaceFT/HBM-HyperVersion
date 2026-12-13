package com.hbm.blocks.generic;

import com.hbm.blocks.IMultiBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.HitResult;

/**
 * The original BlockDeadPlant: five withered cross plants under one name, without collision and without drops (:82-84), that only
 * stay on grass, dirt, waste earth, oily dirt and dead dirt (:34-36) and vanish once that soil is gone (:44-49). The original
 * compares Blocks.dirt at any metadata, so coarse dirt and podzol count as dirt, as for hemp.
 */
public class DeadPlantBlock extends BushBlock implements IMultiBlock {

    /** The subtype ordinals are saved with the block state; keep the original order (BlockDeadPlant.java:21-27). */
    public enum DeadPlantType {
        GENERIC,
        GRASS,
        FLOWER,
        BIGFLOWER,
        FERN
    }

    public static final MapCodec<DeadPlantBlock> CODEC = simpleCodec(DeadPlantBlock::new);
    public static final IntegerProperty SUBTYPE = IntegerProperty.create("subtype", 0, DeadPlantType.values().length - 1);

    public DeadPlantBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(SUBTYPE, 0));
    }

    public static BlockState stateOf(int subtype) {
        return NtmBlocks.PLANT_DEAD.get().defaultBlockState().setValue(SUBTYPE, subtype);
    }

    public static BlockState stateOf(DeadPlantType type) {
        return stateOf(type.ordinal());
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SUBTYPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(SUBTYPE, rectify(MetaHelper.getMeta(context.getItemInHand())));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = super.getCloneItemStack(state, target, level, pos, player);
        MetaHelper.setMeta(stack, rectify(this.getMeta(state)));
        return stack;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return this.mayPlaceOn(level.getBlockState(below), level, below);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(NtmBlocks.WASTE_EARTH.get()) || state.is(NtmBlocks.DIRT_OILY.get()) || state.is(NtmBlocks.DIRT_DEAD.get());
    }

    @Override public int getMeta(BlockState state) { return state.getValue(SUBTYPE); }
    @Override public int getSubCount() { return DeadPlantType.values().length; }
}
