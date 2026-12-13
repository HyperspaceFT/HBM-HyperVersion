package com.hbm.inventory.menus;

import api.hbm.energymk2.IBatteryItem;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.inventory.NtmMenuTypes;
import com.hbm.inventory.SlotTakeOnly;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.items.machine.MachineUpgradeItem;
import com.hbm.util.CompatExternal;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Original ContainerElectrolyserFluid: menu slots 0-13 are the machine's slots 0-13. The input slots are plain slots without a filter,
 * as the original; the block entity's canPlaceItem only restricts automation.
 */
public class MachineElectrolyserFluidMenu extends MenuBase<MachineElectrolyserBlockEntity> {

    private static final int MACHINE_SLOTS = 14;

    public MachineElectrolyserFluidMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, (MachineElectrolyserBlockEntity) CompatExternal.getCoreFromPos(inventory.player.level(), extraData.readBlockPos()));
    }

    public MachineElectrolyserFluidMenu(int id, Inventory inventory, MachineElectrolyserBlockEntity be) {
        super(NtmMenuTypes.MACHINE_ELECTROLYSER_FLUID.get(), id, be);
        //Battery
        this.addSlot(new Slot(be, 0, 186, 109));
        //Upgrades
        this.addSlot(new Slot(be, 1, 186, 140));
        this.addSlot(new Slot(be, 2, 186, 158));
        //Fluid ID
        this.addSlot(new Slot(be, 3, 6, 18));
        this.addSlot(new SlotTakeOnly(be, 4, 6, 54));
        //Input
        this.addSlot(new Slot(be, 5, 24, 18));
        this.addSlot(new SlotTakeOnly(be, 6, 24, 54));
        //Output
        this.addSlot(new Slot(be, 7, 78, 18));
        this.addSlot(new SlotTakeOnly(be, 8, 78, 54));
        this.addSlot(new Slot(be, 9, 134, 18));
        this.addSlot(new SlotTakeOnly(be, 10, 134, 54));
        //Byproducts
        this.addSlot(new SlotTakeOnly(be, 11, 154, 18));
        this.addSlot(new SlotTakeOnly(be, 12, 154, 36));
        this.addSlot(new SlotTakeOnly(be, 13, 154, 54));
        this.playerInv(inventory, 8, 122, 180);
    }

    /** Original transferStackInSlot (:55-95): machine slots go to the inventory; from the inventory only batteries, upgrades and fluid identifiers move. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if(index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if(!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if(index < MACHINE_SLOTS) {
            if(!this.moveItemStackTo(stack, MACHINE_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if(stack.getItem() instanceof IBatteryItem) {
                if(!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if(stack.getItem() instanceof MachineUpgradeItem) {
                if(!this.moveItemStackTo(stack, 1, 3, false)) return ItemStack.EMPTY;
            } else if(stack.getItem() instanceof IItemFluidIdentifier) {
                if(!this.moveItemStackTo(stack, 3, 4, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
        }

        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
