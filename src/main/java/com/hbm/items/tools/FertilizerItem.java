package com.hbm.items.tools;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;

import javax.annotation.Nullable;

/** Original ItemFertilizer.java:17-100: bone meal for the 3x3x3 around the clicked block. */
public class FertilizerItem extends Item {

    public FertilizerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();

        if(player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.PASS;
        }

        boolean didSomething = fertilizeArea(level, pos, player, stack);

        if(didSomething && (player == null || !player.getAbilities().instabuild)) {
            stack.shrink(1);
        }

        return didSomething ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    /** ItemFertilizer.java:47-69, the dispenser path: a fake player, and one item used whenever anything was fertilized. */
    public static boolean useFertilizer(ItemStack stack, ServerLevel level, BlockPos pos) {
        boolean didSomething = fertilizeArea(level, pos, FakePlayerFactory.getMinecraft(level), stack);
        if(didSomething) stack.shrink(1);
        return didSomething;
    }

    private static boolean fertilizeArea(Level level, BlockPos centre, @Nullable Player player, ItemStack stack) {
        boolean didSomething = false;

        for(int i = -1; i <= 1; i++) {
            for(int j = -1; j <= 1; j++) {
                for(int k = -1; k <= 1; k++) {
                    BlockPos pos = centre.offset(i, j, k);
                    boolean success = fertilize(level, pos, player, stack, i == 0 && j == 0 && k == 0);
                    didSomething = didSomething || success;
                    if(success && !level.isClientSide) {
                        // Original playAuxSFX(2005) shows the green particles without a sound; 1.21.1's plant growth event
                        // also plays the bone meal sound, the bee growth event is the same particles in the block alone.
                        level.levelEvent(LevelEvent.PARTICLES_BEE_GROWTH, pos, 15);
                    }
                }
            }
        }

        return didSomething;
    }

    /**
     * ItemFertilizer.java:71-100: a valid target counts as fertilized; the centre ({@code force}) always grows, the others only when
     * their own bone meal roll succeeds. A cancelled BonemealEvent decides the result itself, as BoneMealItem.applyBonemeal does.
     */
    private static boolean fertilize(Level level, BlockPos pos, @Nullable Player player, ItemStack stack, boolean force) {
        BlockState state = level.getBlockState(pos);

        BonemealEvent event = EventHooks.fireBonemealEvent(player, level, pos, state, stack);
        if(event.isCanceled()) {
            return event.isSuccessful();
        }

        if(state.getBlock() instanceof BonemealableBlock growable && growable.isValidBonemealTarget(level, pos, state)) {
            if(level instanceof ServerLevel serverLevel) {
                if(force || growable.isBonemealSuccess(level, level.random, pos, state)) {
                    growable.performBonemeal(serverLevel, level.random, pos, state);
                }
            }

            return true;
        }

        return false;
    }
}
