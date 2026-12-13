package com.hbm.blockentity.machine;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import com.hbm.blockentity.IFluidCopiable;
import com.hbm.blockentity.IMetalCopiable;
import com.hbm.blockentity.IUpgradeInfoProvider;
import com.hbm.blockentity.MachineBaseBlockEntity;
import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.interfaces.IControlReceiver;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.UpgradeManagerNT;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.menus.MachineElectrolyserFluidMenu;
import com.hbm.inventory.menus.MachineElectrolyserMetalMenu;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes.ElectrolysisRecipe;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes.ElectrolysisMetalRecipe;
import com.hbm.items.machine.MachineUpgradeItem.UpgradeType;
import com.hbm.lib.Library;
import com.hbm.util.BobMathUtil;
import com.hbm.util.CrucibleUtil;
import com.hbm.util.fauxpointtwelve.DirPos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Original TileEntityElectrolyser. Tanks: 0 fluid input, 1 and 2 fluid outputs, 3 nitric acid for the metal page. The original's
 * port manager is one network node across all 16 ports; NEO subscribes and provides at each connection position instead. The settings
 * tool copies the fluids and then the molten metals (IFluidCopiable and IMetalCopiable, original :604-641) and pastes the fluid only.
 */
public class MachineElectrolyserBlockEntity extends MachineBaseBlockEntity implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IFluidCopiable, IMetalCopiable, IControlReceiver, IUpgradeInfoProvider {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_UPGRADE_FIRST = 1;
    public static final int SLOT_UPGRADE_LAST = 2;
    public static final int SLOT_FLUID_ID_IN = 3;
    public static final int SLOT_FLUID_ID_OUT = 4;
    public static final int SLOT_INPUT_IN = 5;
    public static final int SLOT_INPUT_OUT = 6;
    public static final int SLOT_OUTPUT1_IN = 7;
    public static final int SLOT_OUTPUT1_OUT = 8;
    public static final int SLOT_OUTPUT2_IN = 9;
    public static final int SLOT_OUTPUT2_OUT = 10;
    /** First of the three fluid page byproduct slots (11-13). */
    public static final int SLOT_FLUID_BYPRODUCT = 11;
    public static final int SLOT_CRYSTAL = 14;
    /** First of the six metal page byproduct slots (15-20). */
    public static final int SLOT_METAL_BYPRODUCT = 15;
    private static final int INV_SIZE = 21;

    public static final long MAX_POWER = 20_000_000L;
    public static final int USAGE_ORE_BASE = 10_000;
    public static final int USAGE_FLUID_BASE = 10_000;
    /** Nitric acid used per metal process, in mB. */
    public static final int ACID_PER_PROCESS = 100;
    /** Each molten stack holds up to 16 blocks, in quanta. */
    public static final int MAX_MATERIAL = MaterialShapes.BLOCK.q(16);

    /** Automation sees the byproduct slots and the crystal slot on every face (original :103-105). */
    private static final int[] ACCESSIBLE_SLOTS = new int[] {11, 12, 13, 14, 15, 16, 17, 18, 19, 20};

    public long power;
    public int usageOre;
    public int usageFluid;

    public int progressFluid;
    public int processFluidTime = 100;
    public int progressOre;
    public int processOreTime = 600;

    /** The left molten stack, poured against the facing; null when empty. */
    public MaterialStack leftStack;
    /** The right molten stack, poured along the facing; null when empty. */
    public MaterialStack rightStack;

    /** 0 opens the fluid page, anything else the metal page. */
    private int lastSelectedGUI = 0;

    public final FluidTank[] tanks = new FluidTank[4];

    public final UpgradeManagerNT upgradeManager = new UpgradeManagerNT(this);

    private AABB renderBox;

    public MachineElectrolyserBlockEntity(BlockPos pos, BlockState state) {
        super(NtmBlockEntityTypes.MACHINE_ELECTROLYSER.get(), pos, state, INV_SIZE);

        this.tanks[0] = new FluidTank(Fluids.WATER, 16_000);
        this.tanks[1] = new FluidTank(Fluids.HYDROGEN, 16_000);
        this.tanks[2] = new FluidTank(Fluids.OXYGEN, 16_000);
        this.tanks[3] = new FluidTank(Fluids.NITRIC_ACID, 16_000);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.machineElectrolyser");
    }

    public int getLastSelectedGUI() {
        return this.lastSelectedGUI;
    }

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
        if(this.power != powerBefore) this.setChanged();
        boolean containers = this.tanks[0].setType(SLOT_FLUID_ID_IN, SLOT_FLUID_ID_OUT, this.slots);
        containers |= this.tanks[0].loadTank(this.level, SLOT_INPUT_IN, SLOT_INPUT_OUT, this.slots);
        containers |= this.tanks[1].unloadTank(this.level, SLOT_OUTPUT1_IN, SLOT_OUTPUT1_OUT, this.slots);
        containers |= this.tanks[2].unloadTank(this.level, SLOT_OUTPUT2_IN, SLOT_OUTPUT2_OUT, this.slots);
        if(containers) this.setChanged();

        this.upgradeManager.checkSlots(this.slots, SLOT_UPGRADE_FIRST, SLOT_UPGRADE_LAST);
        int speedLevel = this.upgradeManager.getLevel(UpgradeType.SPEED);
        int powerLevel = this.upgradeManager.getLevel(UpgradeType.POWER);

        this.usageOre = USAGE_ORE_BASE - USAGE_ORE_BASE * powerLevel / 4 + USAGE_ORE_BASE * speedLevel;
        this.usageFluid = USAGE_FLUID_BASE - USAGE_FLUID_BASE * powerLevel / 4 + USAGE_FLUID_BASE * speedLevel;

        // A blocked recipe keeps its progress, as the original (:177-199).
        for(int i = 0; i < this.getCycleCount(); i++) {
            if(this.canProcessFluid()) {
                this.progressFluid++;
                this.power -= this.usageFluid;

                if(this.progressFluid >= this.getDurationFluid()) {
                    this.processFluids();
                    this.progressFluid = 0;
                }
                this.setChanged();
            }

            if(this.canProcessMetal()) {
                this.progressOre++;
                this.power -= this.usageOre;

                if(this.progressOre >= this.getDurationMetal()) {
                    this.processMetal();
                    this.progressOre = 0;
                }
                this.setChanged();
            }
        }

        // Pouring runs every tick regardless of power; with no acceptor below nothing leaves (original safe mode, :201-245).
        Direction facing = this.getBlockState().getValue(DummyableBlock.FACING);
        int quanta = MaterialShapes.NUGGET.q(3) * Math.max(this.getCycleCount() * speedLevel, 1);
        if(this.leftStack != null) this.leftStack = this.pour(this.leftStack, facing.getOpposite(), quanta);
        if(this.rightStack != null) this.rightStack = this.pour(this.rightStack, facing, quanta);

        this.networkPackNT(50);
    }

    /**
     * Pours from the outlet 5.875 blocks from the core centre in the given direction, two blocks up, onto an acceptor up to six blocks
     * below. Returns the stack, or null once it is poured empty. NEO has no foundry stream effect, so the stream is drawn with dust
     * particles in the molten colour, as the rotary furnace; they reach players within the vanilla 32 blocks, the original's stream
     * packet 50 (:218, :241).
     */
    private MaterialStack pour(MaterialStack stack, Direction dir, int quanta) {
        double x = this.worldPosition.getX() + 0.5D + dir.getStepX() * 5.875D;
        double y = this.worldPosition.getY() + 2D;
        double z = this.worldPosition.getZ() + 0.5D + dir.getStepZ() * 5.875D;

        List<MaterialStack> toCast = new ArrayList<>();
        toCast.add(stack);
        Vec3[] impact = new Vec3[1];

        MaterialStack didPour = CrucibleUtil.pourFullStack(this.level, x, y, z, 6, toCast, quanta, impact);
        if(didPour == null) return stack;

        this.setChanged();

        if(this.level instanceof ServerLevel server && impact[0] != null) {
            int color = didPour.material.moltenColor;
            // The original stream length (:217): from the outlet down to the top of the block the stream lands in.
            double length = Math.max(1D, y - (Math.ceil(impact[0].y) - 0.875D));
            server.sendParticles(new DustParticleOptions(new Vector3f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F), 1F),
                    x, y - length / 2D, z, 4, 0.05D, length / 4D, 0.05D, 0D);
        }

        return stack.amount <= 0 ? null : stack;
    }

    /** Original :307-333. The output tanks take this recipe's types before any amount is checked, which empties them when the input fluid changes. */
    public boolean canProcessFluid() {

        if(this.power < this.usageFluid) return false;

        ElectrolysisRecipe recipe = ElectrolyserFluidRecipes.getRecipe(this.tanks[0].getTankType());

        if(recipe == null) return false;
        this.conformOutput(this.tanks[1], recipe.output1.type);
        this.conformOutput(this.tanks[2], recipe.output2.type);
        if(recipe.amount > this.tanks[0].getFill()) return false;
        if(recipe.output1.fill + this.tanks[1].getFill() > this.tanks[1].getMaxFill()) return false;
        if(recipe.output2.fill + this.tanks[2].getFill() > this.tanks[2].getMaxFill()) return false;

        return this.byproductsFit(recipe.byproduct, SLOT_FLUID_BYPRODUCT);
    }

    private void conformOutput(FluidTank tank, FluidType type) {
        if(tank.getTankType() == type) return;
        tank.setTankType(type);
        this.setChanged();
    }

    public void processFluids() {

        ElectrolysisRecipe recipe = ElectrolyserFluidRecipes.getRecipe(this.tanks[0].getTankType());
        this.tanks[0].setFill(this.tanks[0].getFill() - recipe.amount);
        this.tanks[1].setTankType(recipe.output1.type);
        this.tanks[2].setTankType(recipe.output2.type);
        this.tanks[1].setFill(this.tanks[1].getFill() + recipe.output1.fill);
        this.tanks[2].setFill(this.tanks[2].getFill() + recipe.output2.fill);

        this.addByproducts(recipe.byproduct, SLOT_FLUID_BYPRODUCT);
    }

    /** Original :359-391. */
    public boolean canProcessMetal() {

        if(this.slots.get(SLOT_CRYSTAL).isEmpty()) return false;
        if(this.power < this.usageOre) return false;
        if(this.tanks[3].getFill() < ACID_PER_PROCESS) return false;

        ElectrolysisMetalRecipe recipe = ElectrolyserMetalRecipes.getRecipe(this.slots.get(SLOT_CRYSTAL));
        if(recipe == null) return false;

        if(this.leftStack != null && recipe.output1 != null) {
            if(recipe.output1.material != this.leftStack.material) return false;
            if(recipe.output1.amount + this.leftStack.amount > MAX_MATERIAL) return false;
        }

        if(this.rightStack != null && recipe.output2 != null) {
            if(recipe.output2.material != this.rightStack.material) return false;
            if(recipe.output2.amount + this.rightStack.amount > MAX_MATERIAL) return false;
        }

        return this.byproductsFit(recipe.byproduct, SLOT_METAL_BYPRODUCT);
    }

    public void processMetal() {

        ElectrolysisMetalRecipe recipe = ElectrolyserMetalRecipes.getRecipe(this.slots.get(SLOT_CRYSTAL));

        if(recipe.output1 != null) {
            if(this.leftStack == null) {
                this.leftStack = new MaterialStack(recipe.output1.material, recipe.output1.amount);
            } else {
                this.leftStack.amount += recipe.output1.amount;
            }
        }

        if(recipe.output2 != null) {
            if(this.rightStack == null) {
                this.rightStack = new MaterialStack(recipe.output2.material, recipe.output2.amount);
            } else {
                this.rightStack.amount += recipe.output2.amount;
            }
        }

        this.addByproducts(recipe.byproduct, SLOT_METAL_BYPRODUCT);

        this.tanks[3].setFill(this.tanks[3].getFill() - ACID_PER_PROCESS);
        this.removeItem(SLOT_CRYSTAL, 1);
    }

    /** Each byproduct needs its own slot from the first one on to be empty, or to hold the same item with room for the whole stack. */
    private boolean byproductsFit(ItemStack[] byproducts, int firstSlot) {
        if(byproducts == null) return true;

        for(int i = 0; i < byproducts.length; i++) {
            ItemStack slot = this.slots.get(firstSlot + i);
            ItemStack byproduct = byproducts[i];

            if(slot.isEmpty()) continue;
            // Item and meta, as the original isItemEqual (:327): a byproduct read from a recipe file carries the meta component.
            if(!MetaHelper.compareStacks(slot, byproduct)) return false;
            if(slot.getCount() + byproduct.getCount() > slot.getMaxStackSize()) return false;
        }

        return true;
    }

    private void addByproducts(ItemStack[] byproducts, int firstSlot) {
        if(byproducts == null) return;

        for(int i = 0; i < byproducts.length; i++) {
            ItemStack slot = this.slots.get(firstSlot + i);

            if(slot.isEmpty()) {
                this.slots.set(firstSlot + i, byproducts[i].copy());
            } else {
                slot.grow(byproducts[i].getCount());
            }
        }
    }

    /** Original :428-433; 600 ticks without a recipe. */
    public int getDurationMetal() {
        ElectrolysisMetalRecipe result = ElectrolyserMetalRecipes.getRecipe(this.slots.get(SLOT_CRYSTAL));
        int base = result != null ? result.duration : 600;
        return this.getDuration(base);
    }

    /** Original :434-440; 100 ticks without a recipe. */
    public int getDurationFluid() {
        ElectrolysisRecipe result = ElectrolyserFluidRecipes.getRecipe(this.tanks[0].getTankType());
        int base = result != null ? result.duration : 100;
        return this.getDuration(base);
    }

    /** Speed takes 25% per level off the duration, a power upgrade adds 25% once; never below 20%. */
    private int getDuration(int base) {
        int speed = this.upgradeManager.getLevel(UpgradeType.SPEED) - Math.min(this.upgradeManager.getLevel(UpgradeType.POWER), 1);
        return (int) Math.ceil((base * Math.max(1F - 0.25F * speed, 0.2)));
    }

    /** Processing passes per tick: 1, 3, 5 or 7 with overdrive. */
    public int getCycleCount() {
        int speed = this.upgradeManager.getLevel(UpgradeType.OVERDRIVE);
        return Math.min(1 + speed * 2, 7);
    }

    /**
     * The 16 item, power and fluid proxies on the core layer, each paired with the side its port faces, in the order of the original
     * getPorts (:125-154): three at the back, five on the right, five on the left, three at the front. MachineElectrolyserBlock places
     * its extras from this list so the proxies and the connections cannot drift apart.
     */
    public static DirPos[] getPortProxies(BlockPos core, Direction dir) {
        Direction rot = dir.getClockWise(); // the original's getRotation(UP)
        Direction back = dir.getOpposite();
        Direction left = rot.getOpposite();

        return new DirPos[] {
                new DirPos(core.relative(dir, -5).relative(rot, -1), back),
                new DirPos(core.relative(dir, -5), back),
                new DirPos(core.relative(dir, -5).relative(rot, 1), back),

                new DirPos(core.relative(dir, -4).relative(rot, 1), rot),
                new DirPos(core.relative(dir, -2).relative(rot, 1), rot),
                new DirPos(core.relative(rot, 1), rot),
                new DirPos(core.relative(dir, 2).relative(rot, 1), rot),
                new DirPos(core.relative(dir, 4).relative(rot, 1), rot),

                new DirPos(core.relative(dir, -4).relative(rot, -3), left),
                new DirPos(core.relative(dir, -2).relative(rot, -3), left),
                new DirPos(core.relative(rot, -3), left),
                new DirPos(core.relative(dir, 2).relative(rot, -3), left),
                new DirPos(core.relative(dir, 4).relative(rot, -3), left),

                new DirPos(core.relative(dir, 5).relative(rot, -1), dir),
                new DirPos(core.relative(dir, 5), dir),
                new DirPos(core.relative(dir, 5).relative(rot, 1), dir)
        };
    }

    /** One block outside each proxy in the direction its port faces (original PortDef.make). */
    public DirPos[] getConPos() {
        DirPos[] proxies = getPortProxies(this.worldPosition, this.getBlockState().getValue(DummyableBlock.FACING));
        DirPos[] conPos = new DirPos[proxies.length];

        for(int i = 0; i < proxies.length; i++) {
            Direction side = proxies[i].getDir();
            conPos[i] = new DirPos(proxies[i].makeCompat().relative(side), side);
        }

        return conPos;
    }

    @Override
    public int[] getSlotsForFace(Direction direction) {
        return ACCESSIBLE_SLOTS;
    }

    /**
     * Only crystals with a metal recipe go into the crystal slot (original isItemValidForSlot, :107-111). The menu slots are plain slots
     * and do not ask this, so in the menu every slot takes any item, as the original.
     */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_CRYSTAL && ElectrolyserMetalRecipes.getRecipe(stack) != null;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return this.canPlaceItem(slot, stack);
    }

    /** Everything but the crystal comes out (original canExtractItem, :113-116). */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot != SLOT_CRYSTAL;
    }

    @Override
    public void serialize(RegistryFriendlyByteBuf buf) {
        super.serialize(buf);
        buf.writeLong(this.power);
        buf.writeInt(this.progressFluid);
        buf.writeInt(this.progressOre);
        buf.writeInt(this.usageOre);
        buf.writeInt(this.usageFluid);
        buf.writeInt(this.getDurationFluid());
        buf.writeInt(this.getDurationMetal());
        for(int i = 0; i < 4; i++) this.tanks[i].serialize(buf);
        buf.writeBoolean(this.leftStack != null);
        buf.writeBoolean(this.rightStack != null);
        if(this.leftStack != null) {
            buf.writeInt(this.leftStack.material.id);
            buf.writeInt(this.leftStack.amount);
        }
        if(this.rightStack != null) {
            buf.writeInt(this.rightStack.material.id);
            buf.writeInt(this.rightStack.amount);
        }
        buf.writeInt(this.lastSelectedGUI);
    }

    @Override
    public void deserialize(RegistryFriendlyByteBuf buf) {
        super.deserialize(buf);
        this.power = buf.readLong();
        this.progressFluid = buf.readInt();
        this.progressOre = buf.readInt();
        this.usageOre = buf.readInt();
        this.usageFluid = buf.readInt();
        this.processFluidTime = buf.readInt();
        this.processOreTime = buf.readInt();
        for(int i = 0; i < 4; i++) this.tanks[i].deserialize(buf);
        boolean left = buf.readBoolean();
        boolean right = buf.readBoolean();
        this.leftStack = left ? makeStack(buf.readInt(), buf.readInt()) : null;
        this.rightStack = right ? makeStack(buf.readInt(), buf.readInt()) : null;
        this.lastSelectedGUI = buf.readInt();
    }

    /**
     * An unknown material id, or no quanta, leaves the stack empty; the original keeps a null material and fails on the next save
     * (:302-303, 456-459).
     */
    private static MaterialStack makeStack(int id, int amount) {
        NTMMaterial material = Mats.matById.get(id);
        return material != null && amount > 0 ? new MaterialStack(material, amount) : null;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.power = tag.getLong("power");
        this.progressFluid = tag.getInt("progressFluid");
        this.progressOre = tag.getInt("progressOre");
        this.processFluidTime = tag.getInt("processFluidTime");
        this.processOreTime = tag.getInt("processOreTime");
        this.leftStack = tag.contains("leftType") ? makeStack(tag.getInt("leftType"), tag.getInt("leftAmount")) : null;
        this.rightStack = tag.contains("rightType") ? makeStack(tag.getInt("rightType"), tag.getInt("rightAmount")) : null;
        for(int i = 0; i < 4; i++) this.tanks[i].readFromNBT(tag, "t" + i);
        this.lastSelectedGUI = tag.getInt("lastSelectedGUI");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("power", this.power);
        tag.putInt("progressFluid", this.progressFluid);
        tag.putInt("progressOre", this.progressOre);
        tag.putInt("processFluidTime", this.getDurationFluid());
        tag.putInt("processOreTime", this.getDurationMetal());
        if(this.leftStack != null) {
            tag.putInt("leftType", this.leftStack.material.id);
            tag.putInt("leftAmount", this.leftStack.amount);
        }
        if(this.rightStack != null) {
            tag.putInt("rightType", this.rightStack.material.id);
            tag.putInt("rightAmount", this.rightStack.amount);
        }
        for(int i = 0; i < 4; i++) this.tanks[i].writeToNBT(tag, "t" + i);
        tag.putInt("lastSelectedGUI", this.lastSelectedGUI);
    }

    /** Original getRenderBoundingBox (:485-502). */
    public AABB getRenderBoundingBox() {
        if(this.renderBox == null) {
            int x = this.worldPosition.getX();
            int y = this.worldPosition.getY();
            int z = this.worldPosition.getZ();
            this.renderBox = new AABB(x - 5, y, z - 5, x + 6, y + 4, z + 6);
        }
        return this.renderBox;
    }

    @Override public long getPower() { return this.power; }
    // Cables deliver power between the machine's ticks.
    @Override public void setPower(long power) { if(this.power != power) { this.power = power; this.setChanged(); } }
    @Override public long getMaxPower() { return MAX_POWER; }

    @Override public FluidTank[] getAllTanks() { return this.tanks; }
    @Override public FluidTank[] getSendingTanks() { return new FluidTank[] {this.tanks[1], this.tanks[2]}; }
    /** Tank 0 first: IFluidCopiable pastes into the first receiving tank, as the original getTankToPaste (:600-602). */
    @Override public FluidTank[] getReceivingTanks() { return new FluidTank[] {this.tanks[0], this.tanks[3]}; }

    @Override
    public int[] getMatsToCopy() {
        List<Integer> ids = new ArrayList<>();
        if(this.leftStack != null) ids.add(this.leftStack.material.id);
        if(this.rightStack != null) ids.add(this.rightStack.material.id);
        return BobMathUtil.intCollectionToArray(ids);
    }

    /** Both interfaces default the settings methods, so the class combines them: fluids first, then the metals (original :604-641). */
    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag tag = IFluidCopiable.super.getSettings(level, pos);
        int[] mats = this.getMatsToCopy();
        if(mats.length > 0) tag.putIntArray(IMetalCopiable.MAT_FILTER, mats);
        return tag;
    }

    /** Only the fluid half pastes (original :614-617). */
    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        IFluidCopiable.super.pasteSettings(tag, index, level, player, pos);
    }

    @Override
    public String[] infoForDisplay(Level level, BlockPos pos) {
        List<String> names = new ArrayList<>();
        for(String name : IFluidCopiable.super.infoForDisplay(level, pos)) names.add(name);
        for(String name : IMetalCopiable.super.infoForDisplay(level, pos)) names.add(name);
        return names.toArray(new String[0]);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long remainder = IFluidStandardTransceiverMK2.super.transferFluid(type, pressure, amount);
        if(remainder < amount) this.setChanged();
        return remainder;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        long previous = this.getFluidAvailable(type, pressure);
        IFluidStandardTransceiverMK2.super.useUpFluid(type, pressure, amount);
        if(this.getFluidAvailable(type, pressure) != previous) this.setChanged();
    }

    /** The page selected last: 0 the fluid page, anything else the metal page (original provideContainer, :540-545). */
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if(this.lastSelectedGUI == 0) return new MachineElectrolyserFluidMenu(id, inventory, this);
        return new MachineElectrolyserMetalMenu(id, inventory, this);
    }

    /** Original isUseableByPlayer (TileEntityMachineBase.java:83-94): this block entity still in place and within 12 blocks of its centre. */
    @Override
    public boolean stillValid(Player player) {
        if(this.level == null || this.level.getBlockEntity(this.worldPosition) != this) return false;
        return player.distanceToSqr(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D) <= 12D * 12D;
    }

    @Override
    public boolean hasPermission(Player player) {
        return this.stillValid(player);
    }

    /**
     * The page buttons (original :555-562): "sgm" selects the metal page, "sgf" the fluid page, and the selected page opens for the
     * player. Done here only, since CompoundTagControl.apply calls both receiveControl methods and would open the menu twice; a tag
     * without either key changes nothing.
     */
    @Override
    public void receiveControl(Player player, CompoundTag tag) {
        if(!tag.contains("sgm") && !tag.contains("sgf")) return;

        if(tag.contains("sgm")) this.lastSelectedGUI = 1;
        if(tag.contains("sgf")) this.lastSelectedGUI = 0;
        this.setChanged();

        player.openMenu(new SimpleMenuProvider(this, this.getDisplayName()), this.worldPosition);
    }

    @Override
    public void receiveControl(CompoundTag tag) { }

    @Override
    public boolean canProvideInfo(UpgradeType type, int lvl, TooltipFlag flag) {
        return type == UpgradeType.SPEED || type == UpgradeType.POWER || type == UpgradeType.OVERDRIVE;
    }

    @Override
    public void provideInfo(UpgradeType type, int lvl, List<Component> components, TooltipFlag flag) {
        components.add(IUpgradeInfoProvider.getStandardLabel(NtmBlocks.MACHINE_ELECTROLYSER.get()));
        if(type == UpgradeType.SPEED) {
            components.add(Component.translatable(KEY_DELAY, "-" + (lvl * 25) + "%").withStyle(ChatFormatting.GREEN));
            components.add(Component.translatable(KEY_CONSUMPTION, "+" + (lvl * 100) + "%").withStyle(ChatFormatting.RED));
        }
        if(type == UpgradeType.POWER) {
            components.add(Component.translatable(KEY_CONSUMPTION, "-" + (lvl * 25) + "%").withStyle(ChatFormatting.GREEN));
            components.add(Component.translatable(KEY_DELAY, "+25%").withStyle(ChatFormatting.RED));
        }
        if(type == UpgradeType.OVERDRIVE) {
            components.add(Component.translatable(KEY_YES).withStyle(BobMathUtil.getBlink() ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public HashMap<UpgradeType, Integer> getValidUpgrades() {
        HashMap<UpgradeType, Integer> upgrades = new HashMap<>();
        upgrades.put(UpgradeType.SPEED, 3);
        upgrades.put(UpgradeType.POWER, 3);
        upgrades.put(UpgradeType.OVERDRIVE, 3);
        return upgrades;
    }
}
