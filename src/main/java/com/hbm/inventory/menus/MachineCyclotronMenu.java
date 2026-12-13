package com.hbm.inventory.menus;

import api.hbm.energymk2.IBatteryItem;
import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.inventory.NtmMenuTypes;
import com.hbm.inventory.SlotCraftingOutput;
import com.hbm.inventory.SlotNonRetarded;
import com.hbm.items.NtmItems;
import com.hbm.items.machine.MachineUpgradeItem;
import com.hbm.util.CompatExternal;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Original ContainerMachineCyclotron: menu slots 0-11 are the machine's slots 0-11, the player inventory follows from 12. */
public class MachineCyclotronMenu extends MenuBase<MachineCyclotronBlockEntity> {

    private static final int MACHINE_SLOTS = 12;

    public MachineCyclotronMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, (MachineCyclotronBlockEntity) CompatExternal.getCoreFromPos(inventory.player.level(), extraData.readBlockPos()));
    }

    public MachineCyclotronMenu(int id, Inventory inventory, MachineCyclotronBlockEntity be) {
        super(NtmMenuTypes.MACHINE_CYCLOTRON.get(), id, be);
        //Input
        this.addSlot(new SlotNonRetarded(be, 0, 11, 18));
        this.addSlot(new SlotNonRetarded(be, 1, 11, 36));
        this.addSlot(new SlotNonRetarded(be, 2, 11, 54));
        //Targets
        this.addSlot(new SlotNonRetarded(be, 3, 101, 18));
        this.addSlot(new SlotNonRetarded(be, 4, 101, 36));
        this.addSlot(new SlotNonRetarded(be, 5, 101, 54));
        //Output
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 6, 131, 18));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 7, 131, 36));
        this.addSlot(new SlotCraftingOutput(inventory.player, be, 8, 131, 54));
        //Battery
        this.addSlot(new SlotNonRetarded(be, 9, 168, 83));
        //Upgrades
        this.addSlot(new SlotNonRetarded(be, 10, 60, 81));
        this.addSlot(new SlotNonRetarded(be, 11, 78, 81));

        this.playerInv(inventory, 15, 133);
    }

    /** Original transferStackInSlot (:56-108). */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if(index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if(!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        // Deliberately not the original's index <= 15 and merge from 16 (:66-67), which took the first four inventory slots for machine slots.
        if(index < MACHINE_SLOTS) {
            if(!this.moveItemStackTo(stack, MACHINE_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if(stack.getItem() instanceof IBatteryItem) {
                if(!this.moveItemStackTo(stack, 9, 10, true)) return ItemStack.EMPTY;
            } else if(stack.getItem() instanceof MachineUpgradeItem) {
                if(!this.moveItemStackTo(stack, 10, 11, true) && !this.moveItemStackTo(stack, 11, 12, true)) return ItemStack.EMPTY;
            } else if(isParticleBox(stack.getItem())) {
                if(!this.moveItemStackTo(stack, 0, 3, true)) return ItemStack.EMPTY;
            } else {
                if(!this.moveItemStackTo(stack, 3, 6, true)) return ItemStack.EMPTY;
            }
        }

        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }

    /** The five boxes the original names (:84-88). */
    private static boolean isParticleBox(Item item) {
        return item == NtmItems.PART_LITHIUM.get()
                || item == NtmItems.PART_BERYLLIUM.get()
                || item == NtmItems.PART_CARBON.get()
                || item == NtmItems.PART_COPPER.get()
                || item == NtmItems.PART_PLUTONIUM.get();
    }
}
