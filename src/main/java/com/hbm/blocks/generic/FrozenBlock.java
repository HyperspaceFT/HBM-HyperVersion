package com.hbm.blocks.generic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class FrozenBlock extends Block {

    public FrozenBlock(Properties properties) {
        super(properties);
    }

    // Original BlockOre.java:152-154 and WasteEarth.java:87-89: onEntityWalking skipped sneaking players
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (entity.isSteppingCarefully()) return;
        if (entity instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 2400, 2));
        }
    }
}
