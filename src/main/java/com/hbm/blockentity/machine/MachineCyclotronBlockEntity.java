package com.hbm.blockentity.machine;

import api.hbm.energymk2.IBatteryItem;
import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import com.hbm.blockentity.IConditionalInvAccess;
import com.hbm.blockentity.IFluidCopiable;
import com.hbm.blockentity.IUpgradeInfoProvider;
import com.hbm.blockentity.MachineBaseBlockEntity;
import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.UpgradeManagerNT;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.menus.MachineCyclotronMenu;
import com.hbm.inventory.recipes.CyclotronRecipes;
import com.hbm.inventory.recipes.CyclotronRecipes.CyclotronRecipe;
import com.hbm.items.machine.MachineUpgradeItem;
import com.hbm.items.machine.MachineUpgradeItem.UpgradeType;
import com.hbm.lib.Library;
import com.hbm.util.fauxpointtwelve.DirPos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;

/**
 * Original TileEntityMachineCyclotron. Slots: 0-2 particle boxes, 3-5 targets, 6-8 products (lane i uses slots i, i + 3 and i + 6),
 * 9 battery, 10-11 upgrades. Tanks: 0 water, 1 spent steam, 2 antimatter. The original's port manager is one network node per tank
 * across all 12 ports; NEO subscribes and provides at each connection position instead. The decorative plugs and their "plugs" save
 * key are not ported.
 */
public class MachineCyclotronBlockEntity extends MachineBaseBlockEntity implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IFluidCopiable, IConditionalInvAccess, IUpgradeInfoProvider {

    public static final int SLOT_BATTERY = 9;
    public static final int SLOT_UPGRADE_FIRST = 10;
    public static final int SLOT_UPGRADE_LAST = 11;
    private static final int INV_SIZE = 12;

    public static final long MAX_POWER = 100_000_000L;
    public static final int CONSUMPTION = 1_000_000;
    public static final int DURATION = 690;

    public long power;
    public int progress;

    public final FluidTank[] tanks = new FluidTank[3];

    public final UpgradeManagerNT upgradeManager = new UpgradeManagerNT(this);

    private AABB renderBox;

    public MachineCyclotronBlockEntity(BlockPos pos, BlockState state) {
        super(NtmBlockEntityTypes.MACHINE_CYCLOTRON.get(), pos, state, INV_SIZE);

        this.tanks[0] = new FluidTank(Fluids.WATER, 32_000);
        this.tanks[1] = new FluidTank(Fluids.SPENTSTEAM, 32_000);
        this.tanks[2] = new FluidTank(Fluids.AMAT, 8_000);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.cyclotron");
    }

    /** Original updateEntity (:93-125): without a running lane the progress drops to zero, there is no partial progress. */
    @Override
    public void updateEntity() {
        if(this.level == null || this.level.isClientSide) return;

        for(DirPos pos : this.getConPos()) {
            this.trySubscribe(this.level, pos);

            for(FluidTank tank : this.getReceivingTanks()) {
                if(tank.getTankType() != Fluids.NONE) this.trySubscribe(tank.getTankType(), this.level, pos);
            }

            for(FluidTank tank : this.getSendingTanks()) {
                if(tank.getTankType() != Fluids.NONE && tank.getFill() > 0) this.tryProvide(tank, this.level, pos);
            }
        }

        long powerBefore = this.power;
        this.power = Library.chargeTEFromItems(this.slots, SLOT_BATTERY, this.power, MAX_POWER);
        // The original marks itself dirty only after a round (:116); NEO also marks the battery charge, every running tick and a
        // progress reset, so a chunk saved mid-round keeps the power, progress and tanks it holds.
        if(this.power != powerBefore) this.setChanged();

        this.upgradeManager.checkSlots(this.slots, SLOT_UPGRADE_FIRST, SLOT_UPGRADE_LAST);

        if(this.canProcess()) {
            this.progress += this.getSpeed();
            this.power -= this.getConsumption();

            int convert = this.getCoolantConsumption();
            this.tanks[0].setFill(this.tanks[0].getFill() - convert);
            this.tanks[1].setFill(this.tanks[1].getFill() + convert);

            if(this.progress >= DURATION) {
                this.process();
                this.progress = 0;
            }
            this.setChanged();

        } else if(this.progress != 0) {
            this.progress = 0;
            this.setChanged();
        }

        this.networkPackNT(25);
    }

    /** Original :149-170: power, water and room for the spent steam, and at least one lane with a recipe whose product fits. */
    public boolean canProcess() {

        if(this.power < this.getConsumption()) return false;
        int convert = this.getCoolantConsumption();
        if(this.tanks[0].getFill() < convert) return false;
        if(this.tanks[1].getFill() + convert > this.tanks[1].getMaxFill()) return false;

        for(int i = 0; i < 3; i++) {

            CyclotronRecipe recipe = CyclotronRecipes.getRecipe(this.slots.get(i), this.slots.get(i + 3));
            if(recipe == null) continue;

            ItemStack slot = this.slots.get(i + 6);
            if(slot.isEmpty()) return true;
            if(this.canStack(slot, recipe.output)) return true;
        }

        return false;
    }

    /**
     * Original :172-209: every lane that can run takes one box and one target. An empty product slot takes the whole product stack, a
     * matching one grows by one; the antimatter beyond the tank is discarded after all three lanes.
     */
    public void process() {

        for(int i = 0; i < 3; i++) {

            CyclotronRecipe recipe = CyclotronRecipes.getRecipe(this.slots.get(i), this.slots.get(i + 3));
            if(recipe == null) continue;

            ItemStack slot = this.slots.get(i + 6);

            if(slot.isEmpty()) {
                this.slots.get(i).shrink(1);
                this.slots.get(i + 3).shrink(1);
                this.slots.set(i + 6, recipe.output.copy());
                this.tanks[2].setFill(this.tanks[2].getFill() + recipe.antimatter);
                continue;
            }

            if(this.canStack(slot, recipe.output)) {
                this.slots.get(i).shrink(1);
                this.slots.get(i + 3).shrink(1);
                slot.grow(1);
                this.tanks[2].setFill(this.tanks[2].getFill() + recipe.antimatter);
            }
        }

        if(this.tanks[2].getFill() > this.tanks[2].getMaxFill()) this.tanks[2].setFill(this.tanks[2].getMaxFill());
    }

    /**
     * Same item and meta with the slot below the product's stack limit, as the original (:165, :197). Item and meta only: a product read
     * from a recipe file carries the meta component, the default rows' products do not.
     */
    private boolean canStack(ItemStack slot, ItemStack output) {
        return MetaHelper.compareStacks(slot, output) && slot.getCount() < output.getMaxStackSize();
    }

    /** Original :211-213. */
    public int getSpeed() {
        return this.upgradeManager.getLevel(UpgradeType.SPEED) + 1;
    }

    /** Original :215-219; the speed upgrade does not change it. */
    public int getConsumption() {
        return CONSUMPTION - 100_000 * this.upgradeManager.getLevel(UpgradeType.POWER);
    }

    /** Original :221-225, divided before it is multiplied: effect 3 and speed 3 give 125 * 4 = 500 mB per tick. */
    public int getCoolantConsumption() {
        return 500 / (this.upgradeManager.getLevel(UpgradeType.EFFECT) + 1) * this.getSpeed();
    }

    /**
     * The 12 item, power and fluid proxies on the bottom layer, each paired with the side its port faces, in the order of the original
     * getPorts (:68-86). The set is the same for every facing. MachineCyclotronBlock places its extras from this list so the proxies and
     * the connections cannot drift apart.
     */
    public static DirPos[] getPortProxies(BlockPos core) {
        return new DirPos[] {
                new DirPos(core.offset(2, 0, -1), Direction.EAST),
                new DirPos(core.offset(2, 0, 0), Direction.EAST),
                new DirPos(core.offset(2, 0, 1), Direction.EAST),
                new DirPos(core.offset(-2, 0, -1), Direction.WEST),
                new DirPos(core.offset(-2, 0, 0), Direction.WEST),
                new DirPos(core.offset(-2, 0, 1), Direction.WEST),
                new DirPos(core.offset(-1, 0, 2), Direction.SOUTH),
                new DirPos(core.offset(0, 0, 2), Direction.SOUTH),
                new DirPos(core.offset(1, 0, 2), Direction.SOUTH),
                new DirPos(core.offset(-1, 0, -2), Direction.NORTH),
                new DirPos(core.offset(0, 0, -2), Direction.NORTH),
                new DirPos(core.offset(1, 0, -2), Direction.NORTH)
        };
    }

    /** One block outside each proxy in the direction its port faces (original PortDef.make). */
    public DirPos[] getConPos() {
        DirPos[] proxies = getPortProxies(this.worldPosition);
        DirPos[] conPos = new DirPos[proxies.length];

        for(int i = 0; i < proxies.length; i++) {
            Direction side = proxies[i].getDir();
            conPos[i] = new DirPos(proxies[i].makeCompat().relative(side), side);
        }

        return conPos;
    }

    /**
     * The menu slots and automation share this rule: boxes and targets of some row in 0-5, a battery in 9, upgrades in 10-11. The
     * original's menu slots 0-5 and 9 take anything (ContainerMachineCyclotron.java:25-37); NEO's machine menus filter through here.
     */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if(slot < 3) return CyclotronRecipes.isParticle(stack);
        if(slot < 6) return CyclotronRecipes.isTarget(stack);
        if(slot == SLOT_BATTERY) return stack.getItem() instanceof IBatteryItem;
        if(slot == SLOT_UPGRADE_FIRST || slot == SLOT_UPGRADE_LAST) return stack.getItem() instanceof MachineUpgradeItem;
        return false;
    }

    // The core itself exposes no slots, as the original's TileEntityMachineBase defaults; automation goes through the proxies.
    @Override public boolean canPlaceItemThroughFace(int index, ItemStack stack, Direction direction) { return false; }
    @Override public int[] getSlotsForFace(Direction direction) { return new int[0]; }

    /** Original isItemValidForSlot (:340-355): boxes into 0-2 and targets into 3-5 at any proxy. */
    @Override
    public boolean isItemValidForSlot(BlockPos pos, int slot, ItemStack stack) {
        return slot < 6 && this.canPlaceItem(slot, stack);
    }

    /** Original :362-365: only the products come out. */
    @Override
    public boolean canExtractItem(BlockPos pos, int slot, ItemStack stack, Direction direction) {
        return slot >= 6 && slot <= 8;
    }

    /**
     * Original :367-380: each proxy opens one lane plus the products, by the four world directions, not by the block's facing. The three
     * proxies on a side give lanes 0, 1 and 2 from the clockwise side to the other.
     */
    @Override
    public int[] getAccessibleSlotsFromSide(BlockPos pos, Direction direction) {
        BlockPos core = this.worldPosition;

        for(Direction dir : Direction.Plane.HORIZONTAL) {
            Direction rot = dir.getClockWise(); // the original's getRotation(UP)
            int x = core.getX() + dir.getStepX() * 2;
            int z = core.getZ() + dir.getStepZ() * 2;

            if(pos.getX() == x + rot.getStepX() && pos.getZ() == z + rot.getStepZ()) return new int[] {0, 3, 6, 7, 8};
            if(pos.getX() == x && pos.getZ() == z) return new int[] {1, 4, 6, 7, 8};
            if(pos.getX() == x - rot.getStepX() && pos.getZ() == z - rot.getStepZ()) return new int[] {2, 5, 6, 7, 8};
        }

        return new int[] {6, 7, 8};
    }

    @Override
    public void serialize(RegistryFriendlyByteBuf buf) {
        super.serialize(buf);
        buf.writeLong(this.power);
        buf.writeInt(this.progress);
        for(int i = 0; i < 3; i++) this.tanks[i].serialize(buf);
    }

    @Override
    public void deserialize(RegistryFriendlyByteBuf buf) {
        super.deserialize(buf);
        this.power = buf.readLong();
        this.progress = buf.readInt();
        for(int i = 0; i < 3; i++) this.tanks[i].deserialize(buf);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for(int i = 0; i < 3; i++) this.tanks[i].readFromNBT(tag, "t" + i);
        this.progress = tag.getInt("progress");
        this.power = tag.getLong("power");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for(int i = 0; i < 3; i++) this.tanks[i].writeToNBT(tag, "t" + i);
        tag.putInt("progress", this.progress);
        tag.putLong("power", this.power);
    }

    /** Original getRenderBoundingBox (:235-238). */
    public AABB getRenderBoundingBox() {
        if(this.renderBox == null) {
            int x = this.worldPosition.getX();
            int y = this.worldPosition.getY();
            int z = this.worldPosition.getZ();
            this.renderBox = new AABB(x - 2, y, z - 2, x + 3, y + 4, z + 3);
        }
        return this.renderBox;
    }

    @Override public long getPower() { return this.power; }
    // Cables deliver power between the machine's ticks.
    @Override public void setPower(long power) { if(this.power != power) { this.power = power; this.setChanged(); } }
    @Override public long getMaxPower() { return MAX_POWER; }

    @Override public FluidTank[] getAllTanks() { return this.tanks; }
    @Override public FluidTank[] getSendingTanks() { return new FluidTank[] {this.tanks[1], this.tanks[2]}; }
    @Override public FluidTank[] getReceivingTanks() { return new FluidTank[] {this.tanks[0]}; }

    /** The settings tool does not change a tank type here (original :417-420). */
    @Override public FluidTank getTankToPaste() { return null; }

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
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineCyclotronMenu(id, inventory, this);
    }

    /** Original isUseableByPlayer (TileEntityMachineBase.java:83-94): this block entity still in place and within 12 blocks of its centre. */
    @Override
    public boolean stillValid(Player player) {
        if(this.level == null || this.level.getBlockEntity(this.worldPosition) != this) return false;
        return player.distanceToSqr(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D) <= 12D * 12D;
    }

    @Override
    public boolean canProvideInfo(UpgradeType type, int lvl, TooltipFlag flag) {
        return type == UpgradeType.SPEED || type == UpgradeType.POWER || type == UpgradeType.EFFECT;
    }

    /** Original provideInfo (:387-400). */
    @Override
    public void provideInfo(UpgradeType type, int lvl, List<Component> components, TooltipFlag flag) {
        components.add(IUpgradeInfoProvider.getStandardLabel(NtmBlocks.MACHINE_CYCLOTRON.get()));
        if(type == UpgradeType.SPEED) {
            components.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (lvl + 1)) + "%").withStyle(ChatFormatting.GREEN));
            components.add(Component.translatable(KEY_COOLANT_CONSUMPTION, "+" + (lvl * 100) + "%").withStyle(ChatFormatting.RED));
        }
        if(type == UpgradeType.POWER) {
            components.add(Component.translatable(KEY_CONSUMPTION, "-" + (lvl * 10) + "%").withStyle(ChatFormatting.GREEN));
        }
        if(type == UpgradeType.EFFECT) {
            components.add(Component.translatable(KEY_COOLANT_CONSUMPTION, "-" + (100 - 100 / (lvl + 1)) + "%").withStyle(ChatFormatting.GREEN));
        }
    }

    @Override
    public HashMap<UpgradeType, Integer> getValidUpgrades() {
        HashMap<UpgradeType, Integer> upgrades = new HashMap<>();
        upgrades.put(UpgradeType.SPEED, 3);
        upgrades.put(UpgradeType.POWER, 3);
        upgrades.put(UpgradeType.EFFECT, 3);
        return upgrades;
    }
}
