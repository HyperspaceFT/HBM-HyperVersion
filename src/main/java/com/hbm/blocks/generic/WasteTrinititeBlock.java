package com.hbm.blocks.generic;

import com.hbm.lib.ModEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class WasteTrinititeBlock extends Block {

    public WasteTrinititeBlock(Properties properties) {
        super(properties);
    }

    // Original BlockOre.java:161-162: radiation for 5 seconds at amplifier 2; onEntityWalking skipped sneaking players
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (entity.isSteppingCarefully()) return;
        if (entity instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(ModEffect.RADIATION, 5 * 20, 2));
        }
    }

    // Original BlockOre.java:185-187
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.MYCELIUM, pos.getX() + random.nextFloat(), pos.getY() + 1.0625D, pos.getZ() + random.nextFloat(), 0.0D, 0.0D, 0.0D);
        }
    }
}
