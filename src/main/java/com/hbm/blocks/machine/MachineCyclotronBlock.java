package com.hbm.blocks.machine;

import com.hbm.blockentity.ITickable;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.blocks.DummyBlockType;
import com.hbm.blocks.DummyableBlock;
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

/**
 * Original MachineCyclotron: a 5x5 base three blocks high with the core in the middle of the bottom layer. The decorative plugs
 * (powder_balefire, book_of_, diamond_gavel, coin_maskman, :47-58) are not ported, so a held item never stops the menu from opening.
 */
public class MachineCyclotronBlock extends DummyableBlock {

    public static final MapCodec<MachineCyclotronBlock> CODEC = simpleCodec(MachineCyclotronBlock::new);

    public MachineCyclotronBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<MachineCyclotronBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch(state.getValue(TYPE)) {
            case CORE -> new MachineCyclotronBlockEntity(pos, state);
            // As the original TileEntityProxyCombo().inventory().power().fluid() (:27-28)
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
        return new int[] {2, 0, 2, 2, 2, 2};
    }

    @Override
    public int getOffset() {
        return 2;
    }

    /**
     * The 12 item, power and fluid proxies on the bottom layer (getAllPorts, :91-114), from the same table the block entity connects
     * through (TileEntityMachineCyclotron.getPorts, :68-86). The set is symmetric, so it does not turn with the facing.
     */
    @Override
    protected void fillSpace(Level level, BlockPos pos, Direction dir, int offset) {
        super.fillSpace(level, pos, dir, offset);

        BlockPos core = pos.relative(dir, offset);

        for(DirPos proxy : MachineCyclotronBlockEntity.getPortProxies(core)) {
            this.makeExtra(level, proxy.makeCompat());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return this.standardOpenBehavior(level, pos, player);
    }
}
