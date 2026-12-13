package com.hbm.inventory.menus;

import api.hbm.energymk2.IBatteryItem;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.inventory.NtmMenuTypes;
import com.hbm.inventory.SlotCraftingOutput;
import com.hbm.items.machine.MachineUpgradeItem;
import com.hbm.util.CompatExternal;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Original ContainerElectrolyserMetal: menu slots 0-2 are the battery and upgrades, 3 the crystal (machine slot 14), 4-9 the byproducts
 * (machine slots 15-20). The crystal slot is a plain slot without a filter, as the original; the block entity's canPlaceItem only
 * restricts automation.
 */
public class MachineElectrolyserMetalMenu extends MenuBase<MachineElectrolyserBlockEntity> {

    private static final int MACHINE_SLOTS = 10;

    public MachineElectrolyserMetalMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, (MachineElectrolyserBlockEntity) CompatExternal.getCoreFromPos(inventory.player.level(), extraData.readBlockPos()));
    }

    public MachineElectrolyserMetalMenu(int id, Inventory inventory, MachineElectrolyserBlockEntity be) {
        super(NtmMenuTypes.MACHINE_ELECTROLYSER_METAL.get(), id, be);
        //Battery
        this.addSlot(new Slot(be, 0, 186, 109));
        //Upgrades
        this.addSlot(new Slot(be, 1, 186, 140));
        this.addSlot(new Slot(be, 2, 186, 158));
        //Input
        this.addSlot(new Slot(be, MachineElectrolyserBlockEntity.SLOT_CRYSTAL, 10, 22));
        //Outputs
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 15, 136, 18));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 16, 154, 18));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 17, 136, 36));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 18, 154, 36));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 19, 136, 54));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 20, 154, 54));
        this.playerInv(inventory, 8, 122, 180);
    }

    /**
     * Original transferStackInSlot (:48-86): machine slots go to the inventory; from the inventory batteries and upgrades go to their
     * slots and everything else into the crystal slot. Deliberately not the original's bounds (:57-58), which count the first inventory
     * slot (menu slot 10) as a machine slot and merge into the inventory from 11 on.
     */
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
            } else {
                if(!this.moveItemStackTo(stack, 3, 4, false)) return ItemStack.EMPTY;
            }
        }

        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
