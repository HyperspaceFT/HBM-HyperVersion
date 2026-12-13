package com.hbm.blocks.bomb;

import com.hbm.entity.effect.EMPBlast;
import com.hbm.explosion.ExplosionNukeGeneric;
import com.hbm.interfaces.IBomb;
import com.hbm.registry.NtmSoundEvents;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

// Original BombFloat as emp_bomb. No onPlace: the original has no onBlockAdded, so a bomb placed on an already powered
// spot waits for the next neighbour change.
public class EmpBombBlock extends Block implements IBomb {

    public EmpBombBlock(Properties properties) {
        super(properties);
    }

    public static final MapCodec<EmpBombBlock> CODEC = simpleCodec(EmpBombBlock::new);
    @Override protected MapCodec<EmpBombBlock> codec() {
        return CODEC;
    }

    // The original detonates inside onNeighborBlockChange. Here a signal schedules a block tick and the bomb detonates on the
    // next tick: 1.21 queues the neighbour updates raised during a neighbour update, so a blast run from neighborChanged would
    // reach a multiblock's remaining parts before DummyableBlock removes them and let them roll scrap, which the original's
    // immediate removal never does. Detonators, the dead man's switch and the missile call explode directly.
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide) {
            if (level.hasNeighborSignal(pos)) {
                level.scheduleTick(pos, this, 1);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        this.explode(level, pos);
    }

    @Override
    public BombReturnCode explode(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            // The original plays the sound at the block's corner coordinates, without +0.5.
            level.playSound(null, pos.getX(), pos.getY(), pos.getZ(), NtmSoundEvents.SPARK_SHOOT.get(), SoundSource.PLAYERS, 5.0F, level.random.nextFloat() * 0.2F + 0.9F);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            ExplosionNukeGeneric.empBlast(level, pos, 50);
            EMPBlast wave = new EMPBlast(level, 50);
            wave.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            level.addFreshEntity(wave);
            return BombReturnCode.DETONATED;
        }
        return BombReturnCode.UNDEFINED;
    }
}
