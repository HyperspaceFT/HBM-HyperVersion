package com.hbm.blocks.machine;

import com.hbm.blockentity.ITickable;
import com.hbm.blockentity.machine.MachineDeuteriumExtractorBlockEntity;
import com.hbm.blocks.ILookOverlay;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.util.BobMathUtil;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

/** Original MachineDeuteriumExtractor: a plain textured block (water texture on top and bottom); the block entity connects on all six sides. */
public class MachineDeuteriumExtractorBlock extends BaseEntityBlock implements ILookOverlay {

    public static final MapCodec<MachineDeuteriumExtractorBlock> CODEC = simpleCodec(MachineDeuteriumExtractorBlock::new);

    public MachineDeuteriumExtractorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<MachineDeuteriumExtractorBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineDeuteriumExtractorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if(level.isClientSide) return null;
        return (lvl, pos, st, be) -> { if(be instanceof ITickable tickable) tickable.updateEntity(); };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void printHook(RenderGuiEvent.Pre event, Level level, BlockPos pos) {
        if(!(level.getBlockEntity(pos) instanceof MachineDeuteriumExtractorBlockEntity extractor)) return;
        ILookOverlay.printGeneric(event, Component.translatable(this.getDescriptionId()), 0xffff00, 0x404000, overlayLines(extractor));
    }

    /**
     * The look overlay of both machines (original MachineDeuteriumExtractor.java:55-72, DeuteriumTower.java:69-90): the power line, red below a
     * twentieth of the battery and green otherwise, then one line per tank with only its arrow coloured. The original hardcodes "Power: " in
     * English; NEO translates it.
     */
    public static List<Component> overlayLines(MachineDeuteriumExtractorBlockEntity be) {
        List<Component> text = new ArrayList<>();
        text.add(Component.translatable("deuterium.overlay.power", BobMathUtil.getShortNumber(be.power))
                .withStyle(be.power < be.getMaxPower() / 20 ? ChatFormatting.RED : ChatFormatting.GREEN));

        for(int i = 0; i < be.tanks.length; i++) {
            FluidTank tank = be.tanks[i];
            text.add(Component.empty()
                    .append(i < 1 ? Component.literal("-> ").withStyle(ChatFormatting.GREEN) : Component.literal("<- ").withStyle(ChatFormatting.RED))
                    .append(tank.getTankType().getName())
                    .append(Component.literal(": " + tank.getFill() + "/" + tank.getMaxFill() + "mB")));
        }

        return text;
    }
}
