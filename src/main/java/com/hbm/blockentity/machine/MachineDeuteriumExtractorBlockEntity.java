package com.hbm.blockentity.machine;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import com.hbm.blockentity.IFluidCopiable;
import com.hbm.blockentity.ITickable;
import com.hbm.blockentity.LoadedBaseBlockEntity;
import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.util.fauxpointtwelve.DirPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Original TileEntityDeuteriumExtractor: no GUI and no inventory; water in, heavy water out, powered. Tank 0 is always water and only
 * received, tank 1 always heavy water and only sent (:20-25, :111-124). The tower is the subclass {@link MachineDeuteriumTowerBlockEntity}
 * with bigger tanks, a bigger battery and its own ports.
 * <p>
 * Neither machine is IPersistentNBT (:15), so a broken machine drops without its power and tanks.
 */
public class MachineDeuteriumExtractorBlockEntity extends LoadedBaseBlockEntity implements ITickable, IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IFluidCopiable {

    /** :106-109. */
    public static final long MAX_POWER = 10_000L;

    public long power = 0;
    public final FluidTank[] tanks = new FluidTank[2];

    public MachineDeuteriumExtractorBlockEntity(BlockPos pos, BlockState state) {
        this(NtmBlockEntityTypes.MACHINE_DEUTERIUM_EXTRACTOR.get(), pos, state, 1_000, 100);
    }

    /** The tower passes its own type, otherwise both blocks would share one block entity type. */
    protected MachineDeuteriumExtractorBlockEntity(BlockEntityType<? extends MachineDeuteriumExtractorBlockEntity> type, BlockPos pos, BlockState state, int water, int heavyWater) {
        super(type, pos, state);
        this.tanks[0] = new FluidTank(Fluids.WATER, water);
        this.tanks[1] = new FluidTank(Fluids.HEAVYWATER, heavyWater);
    }

    @Override
    public void updateEntity() {
        if(this.level == null || this.level.isClientSide) return;

        // :39-40, setupAllPorts and updatePortPIFIFO: power and water subscribed, heavy water provided at every port
        for(DirPos pos : this.getConPos()) {
            this.trySubscribe(this.level, pos);
            this.trySubscribe(this.tanks[0].getTankType(), this.level, pos);
            this.tryProvide(this.tanks[1], this.level, pos);
        }

        // :42-50: dividing first, then multiplying; a full twentieth of the battery is used even when the room left converts less
        if(this.hasPower() && this.hasEnoughWater() && this.tanks[1].getMaxFill() > this.tanks[1].getFill()) {
            int convert = Math.min(this.tanks[1].getMaxFill(), this.tanks[0].getFill()) / 50;
            convert = Math.min(convert, this.tanks[1].getMaxFill() - this.tanks[1].getFill());

            this.tanks[0].setFill(this.tanks[0].getFill() - convert * 50);
            this.tanks[1].setFill(this.tanks[1].getFill() + convert);
            this.power -= this.getMaxPower() / 20;
            // Local strengthening: the original never marks the tile dirty; 1.21 only saves chunks marked unsaved.
            this.setChanged();
        }

        this.networkPackNT(50);
    }

    /** :72-74. */
    public boolean hasPower() {
        return this.power >= this.getMaxPower() / 20;
    }

    /** :76-78. */
    public boolean hasEnoughWater() {
        return this.tanks[0].getFill() >= 100;
    }

    /**
     * The original TilePortShapes.around (:27-28): the six neighbours, power and both fluids on each. The original makes that one port a
     * pass-through node (TileEntityLoadedBase.java:54-66), so cables and ducts meeting at the machine form one net; NEO subscribes at each
     * neighbour on its own and nets do not pass through the machine.
     */
    public DirPos[] getConPos() {
        Direction[] dirs = Direction.values();
        DirPos[] conPos = new DirPos[dirs.length];
        for(int i = 0; i < dirs.length; i++) conPos[i] = new DirPos(this.worldPosition.relative(dirs[i]), dirs[i]);
        return conPos;
    }

    /** :56-70: the base class fields, power, then the two tanks. */
    @Override
    public void serialize(RegistryFriendlyByteBuf buf) {
        super.serialize(buf);
        buf.writeLong(this.power);
        this.tanks[0].serialize(buf);
        this.tanks[1].serialize(buf);
    }

    @Override
    public void deserialize(RegistryFriendlyByteBuf buf) {
        super.deserialize(buf);
        this.power = buf.readLong();
        this.tanks[0].deserialize(buf);
        this.tanks[1].deserialize(buf);
    }

    /** :80-86. */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.power = tag.getLong("power");
        this.tanks[0].readFromNBT(tag, "water");
        this.tanks[1].readFromNBT(tag, "heavyWater");
    }

    /** :88-94. */
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("power", this.power);
        this.tanks[0].writeToNBT(tag, "water");
        this.tanks[1].writeToNBT(tag, "heavyWater");
    }

    @Override
    public void setPower(long power) {
        if(this.power != power) {
            this.power = power;
            this.setChanged();
        }
    }

    @Override
    public long getPower() {
        return this.power;
    }

    @Override
    public long getMaxPower() {
        return MAX_POWER;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long remainder = IFluidStandardTransceiverMK2.super.transferFluid(type, pressure, amount);
        // Network transfers can happen between the machine's ticks.
        if(remainder < amount) this.setChanged();
        return remainder;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        long previous = this.getFluidAvailable(type, pressure);
        IFluidStandardTransceiverMK2.super.useUpFluid(type, pressure, amount);
        if(this.getFluidAvailable(type, pressure) != previous) this.setChanged();
    }

    @Override
    public FluidTank[] getSendingTanks() {
        return new FluidTank[] { this.tanks[1] };
    }

    @Override
    public FluidTank[] getReceivingTanks() {
        return new FluidTank[] { this.tanks[0] };
    }

    @Override
    public FluidTank[] getAllTanks() {
        return this.tanks;
    }

    /** :126-129. */
    @Override
    public FluidTank getTankToPaste() {
        return null;
    }
}
