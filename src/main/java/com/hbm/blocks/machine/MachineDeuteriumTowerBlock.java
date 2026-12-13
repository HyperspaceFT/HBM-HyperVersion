package com.hbm.blocks.machine;

import com.hbm.blockentity.ITickable;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineDeuteriumTowerBlockEntity;
import com.hbm.blocks.DummyBlockType;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.ILookOverlay;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Original DeuteriumTower: 2x2 and ten tall, the core on the placed cell. */
public class MachineDeuteriumTowerBlock extends DummyableBlock implements ILookOverlay {

    public static final MapCodec<MachineDeuteriumTowerBlock> CODEC = simpleCodec(MachineDeuteriumTowerBlock::new);

    public MachineDeuteriumTowerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<MachineDeuteriumTowerBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        DummyBlockType type = state.getValue(TYPE);
        return switch(type) {
            case CORE -> new MachineDeuteriumTowerBlockEntity(pos, state);
            // As the original TileEntityProxyCombo(false, true, true): power and fluid, no items (:27-36)
            case EXTRA -> new ProxyComboBlockEntity(pos, state).power().fluid();
            default -> null;
        };
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if(level.isClientSide || state.getValue(TYPE) != DummyBlockType.CORE) return null;
        return (lvl, pos, st, be) -> { if(be instanceof ITickable tickable) tickable.updateEntity(); };
    }

    /** :38-46. */
    @Override
    public int[] getDimensions() {
        return new int[] {9, 0, 1, 0, 0, 1};
    }

    @Override
    public int getOffset() {
        return 0;
    }

    @Override
    protected void fillSpace(Level level, BlockPos pos, Direction dir, int offset) {
        super.fillSpace(level, pos, dir, offset);

        // getAllPorts and fillSpace (:47-67): the four bottom cells become proxies; the core itself stays the core. The block entity
        // connects through the same table.
        BlockPos core = pos.relative(dir, offset);
        for(DirPos port : MachineDeuteriumTowerBlockEntity.getPortProxies(core, dir)) {
            this.makeExtra(level, port.makeCompat());
        }
    }

    @Override
    public void printHook(RenderGuiEvent.Pre event, Level level, BlockPos pos) {
        BlockPos corePos = this.findCore(level, pos);
        if(corePos == null) return;
        if(!(level.getBlockEntity(corePos) instanceof MachineDeuteriumTowerBlockEntity tower)) return;

        ILookOverlay.printGeneric(event, Component.translatable(this.getDescriptionId()), 0xffff00, 0x404000, MachineDeuteriumExtractorBlock.overlayLines(tower));
    }
}
