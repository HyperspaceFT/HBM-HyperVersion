package com.hbm.blocks.machine;

import com.hbm.blockentity.ITickable;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blocks.DummyBlockType;
import com.hbm.blocks.DummyableBlock;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Original MachineElectrolyser. */
public class MachineElectrolyserBlock extends DummyableBlock {

    /** The boxes beyond the main dimensions around the core, checked and filled as the original (MachineElectrolyser.java:86-92, 112-118). */
    private static final int[][] EXTRA_DIMENSIONS = new int[][] {
            {2, -1, 5, 5, 1, 1},
            {3, -3, 5, 5, 0, 0},
            {3, -1, 4, -4, -3, 3},
            {3, -1, 2, -2, -3, 3},
            {3, -1, 0, 0, -3, 3},
            {3, -1, -2, 2, -3, 3},
            {3, -1, -4, 4, -3, 3}
    };
    /** One box three blocks above the core at each of these steps along the facing (:93-97, 120-124). */
    private static final int[] TOP_STEPS = new int[] {4, 2, 0, -2, -4};
    private static final int[] TOP_DIMENSIONS = new int[] {0, 0, 0, 0, -1, 2};

    public static final MapCodec<MachineElectrolyserBlock> CODEC = simpleCodec(MachineElectrolyserBlock::new);

    public MachineElectrolyserBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<MachineElectrolyserBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        DummyBlockType type = state.getValue(TYPE);
        return switch(type) {
            case CORE -> new MachineElectrolyserBlockEntity(pos, state);
            // As the original TileEntityProxyCombo().inventory().power().fluid()
            case EXTRA -> new ProxyComboBlockEntity(pos, state).inventory().power().fluid();
            default -> null;
        };
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if(state.getValue(TYPE) != DummyBlockType.CORE) return null;
        return (lvl, pos, st, be) -> { if(be instanceof ITickable tickable) tickable.updateEntity(); };
    }

    @Override
    public int[] getDimensions() {
        return new int[] {0, 0, 5, 5, 1, 3};
    }

    @Override
    public int getOffset() {
        return 5;
    }

    @Override
    protected boolean checkRequirement(Level level, BlockPos pos, Direction dir, int offset) {
        if(!super.checkRequirement(level, pos, dir, offset)) return false;

        // The skipped cell is the placed block, as in every NEO multiblock. The original's override shifts to the core first and skips the
        // core cell instead (:105-124), so it could overwrite a solid block there; NEO refuses that placement.
        BlockPos core = pos.relative(dir, offset);

        for(int[] dimensions : EXTRA_DIMENSIONS) {
            if(!MultiblockHandlerXR.checkSpace(level, core, dimensions, pos, dir)) return false;
        }

        for(int step : TOP_STEPS) {
            if(!MultiblockHandlerXR.checkSpace(level, core.relative(dir, step).above(3), TOP_DIMENSIONS, pos, dir)) return false;
        }

        return true;
    }

    @Override
    protected void fillSpace(Level level, BlockPos pos, Direction dir, int offset) {
        super.fillSpace(level, pos, dir, offset);

        BlockPos core = pos.relative(dir, offset);

        for(int[] dimensions : EXTRA_DIMENSIONS) {
            MultiblockHandlerXR.fillSpace(level, core, dimensions, this, dir);
        }

        for(int step : TOP_STEPS) {
            MultiblockHandlerXR.fillSpace(level, core.relative(dir, step).above(3), TOP_DIMENSIONS, this, dir);
        }

        // The 16 item, power and fluid proxies on the core layer (getAllPorts, :58-78 and :99-101), the same positions the block entity
        // connects through (TileEntityElectrolyser.getPorts, :125-154); both come from one table so they cannot drift apart.
        for(DirPos proxy : MachineElectrolyserBlockEntity.getPortProxies(core, dir)) {
            this.makeExtra(level, proxy.makeCompat());
        }
    }

    // The original passes -1 (:54-56), which opens the page selected last.
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return this.standardOpenBehavior(level, pos, player);
    }
}
