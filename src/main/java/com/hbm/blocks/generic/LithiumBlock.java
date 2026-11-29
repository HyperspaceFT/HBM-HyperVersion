package com.hbm.blocks.generic;

import com.hbm.explosion.vanillant.ExplosionVNT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import javax.annotation.Nullable;

/**
 * The original BlockLithium (BlockLithium.java:11-58): explodes when water touches it and smokes in the rain.
 * The original placement check (onBlockPlaced, :38-46) ran before 1.7.10 set the block, so the block was placed into the crater and
 * usually went off again once water flowed back; here it runs after placement and the block goes with the first explosion. Only a
 * player's placement triggers it, as the original's only caller was the player's ItemBlock use.
 */
public class LithiumBlock extends Block {

    public LithiumBlock(Properties properties) {
        super(properties);
    }

    private static boolean touchesWater(Level level, BlockPos pos) {
        for(Direction dir : Direction.values()) {
            if(level.getFluidState(pos.relative(dir)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static void react(Level level, BlockPos pos) {
        if(!level.isClientSide && touchesWater(level, pos)) {
            level.destroyBlock(pos, false);
            ExplosionVNT.newExplosion(level, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 15F, false, true);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        react(level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if(placer != null) react(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // 1.7.10 canLightningStrikeAt(x, y + 1, z)
        if(level.isRainingAt(pos.above())) {

            float ox = random.nextFloat();
            float oz = random.nextFloat();

            level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + ox, pos.getY() + 1, pos.getZ() + oz, 0.0D, 0.0D, 0.0D);
        }
    }
}
