package com.hbm.blocks.generic;

import com.hbm.blocks.NtmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

public class MoltenMeteorBlock extends HazardBlock {

    public MoltenMeteorBlock(Properties properties) {
        super(properties);
    }

    // Original BlockOre.java:199-204: every random tick cools the block and plays random.fizz, which NEO ports as FIRE_EXTINGUISH.
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, NtmBlocks.BLOCK_METEOR_COBBLE.get().defaultBlockState(), 3);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F + (level.random.nextFloat() - level.random.nextFloat()) * 0.8F);
    }

    // Original BlockOre.java:172-173: anything walking on it burns for 5 seconds; onEntityWalking skipped sneaking players. 1.7.10 only
    // called it for entities that trigger walking, which no non-living one did (dropped items, XP orbs, arrows, falling blocks, primed
    // TNT, boats, minecarts), while 1.21.1 calls stepOn for every entity on the ground.
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (entity instanceof LivingEntity && !entity.isSteppingCarefully()) entity.igniteForSeconds(5);
    }

    // Original BlockOre.onBlockDestroyedByPlayer (BlockOre.java:228-234): lava replaces the block for any player break, whatever the tool.
    // Block#destroy runs after the player's removal in both survival and creative (ServerPlayerGameMode.removeBlock), unlike playerDestroy.
    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (!level.isClientSide()) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 3);
        }
    }
}
