package com.hbm.inventory;

import com.hbm.blocks.NtmBlocks;
import com.hbm.config.NtmConfig;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.NtmItems;
import com.hbm.items.food.DrinkItem;
import com.hbm.items.component.NtmDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class FluidContainerRegistry {

    // TODO: continue incorporating hashmaps into this
    public static final List<FluidContainer> allContainers = new ArrayList<>();
    private static final HashMap<FluidType, List<FluidContainer>> containerMap = new HashMap<>();

    public static void clearRegistry() {
        allContainers.clear();
        containerMap.clear();
    }

    public static void register() {

        // The vanilla water containers come first, as in the original. A water bottle is the potion item with a water
        // PotionContents patch; other potions share the item, so that component is part of the match.
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.BUCKET), Fluids.WATER, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(PotionContents.createItemStack(Items.POTION, Potions.WATER), new ItemStack(Items.GLASS_BOTTLE), Fluids.WATER, 250));

        // Original FluidContainerRegistry.java:35
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.BUCKET), Fluids.LAVA, 1000));

        // Original FluidContainerRegistry.java:40-42: the three fuel barrels empty into a steel tank
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmBlocks.BARREL_RED.get()), new ItemStack(NtmItems.TANK_STEEL.get()), Fluids.DIESEL, 10000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmBlocks.BARREL_PINK.get()), new ItemStack(NtmItems.TANK_STEEL.get()), Fluids.KEROSENE, 10000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmBlocks.BARREL_LOX.get()), new ItemStack(NtmItems.TANK_STEEL.get()), Fluids.OXYGEN, 10000));

        // Original FluidContainerRegistry.java:45: gas shale holds petroleum gas and leaves nothing behind once emptied. Oil ore (:44)
        // stays out (GOAL11A.md:87).
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmBlocks.ORE_GNEISS_GAS.get()), ItemStack.EMPTY, Fluids.PETROLEUM, NtmConfig.enable528() ? 50 : 250));

        // Original FluidContainerRegistry.java:47-53,55,57,63,65,67; the rows whose items NEO does not have are left out
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_DEUTERIUM.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.DEUTERIUM, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_TRITIUM.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.TRITIUM, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_UF6.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.UF6, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_PUF6.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.PUF6, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_ANTIMATTER.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.AMAT, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_ANTI_SCHARBIDIUM.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.ASCHRAB, 1000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.CELL_SAS3.get()), new ItemStack(NtmItems.CELL_EMPTY.get()), Fluids.SAS3, 1000));
        // the original's ingot_mercury is the mercury droplet, NEO's nugget_mercury
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.NUGGET_MERCURY.get()), ItemStack.EMPTY, Fluids.MERCURY, 125));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.ROD_ZIRNOX_TRITIUM.get()), new ItemStack(NtmItems.ROD_ZIRNOX_EMPTY.get()), Fluids.TRITIUM, 2000));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(NtmItems.IV_BLOOD.get()), new ItemStack(NtmItems.IV_EMPTY.get()), Fluids.BLOOD, 100));
        FluidContainerRegistry.registerContainer(new FluidContainer(new ItemStack(Items.EXPERIENCE_BOTTLE), new ItemStack(Items.GLASS_BOTTLE), Fluids.XPJUICE, 100));
        FluidContainerRegistry.registerContainer(new FluidContainer(MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.MUG), MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.CAN_EMPTY), Fluids.MUG, 100));

        FluidType[] fluids = Fluids.getAll();
        for (int i = 1; i < fluids.length; i++) {

            FluidType type = fluids[i];
            int id = type.getID();

            if (type.hasNoContainer()) continue;

            FluidContainerRegistry.registerContainer(new FluidContainer(MetaHelper.newStack(NtmItems.FLUID_TANK_LEAD_FULL.get(), 1, id), new ItemStack(NtmItems.FLUID_TANK_LEAD_EMPTY.get()), type, 1000));

            if (type.needsLeadContainer()) continue;

            FluidContainerRegistry.registerContainer(new FluidContainer(MetaHelper.newStack(NtmItems.FLUID_TANK_FULL.get(), 1, id), new ItemStack(NtmItems.FLUID_TANK_EMPTY.get()), type, 1000));
            FluidContainerRegistry.registerContainer(new FluidContainer(MetaHelper.newStack(NtmItems.FLUID_BARREL_FULL.get(), 1, id), new ItemStack(NtmItems.FLUID_BARREL_EMPTY.get()), type, 16000));
        }
    }

    public static void registerContainer(FluidContainer con) {
        allContainers.add(con);

        if (!containerMap.containsKey(con.type)) {
            containerMap.put(con.type, new ArrayList<>());
        }

        List<FluidContainer> items = containerMap.get(con.type);
        items.add(con);
    }

    public static int getFluidContent(ItemStack stack, FluidType type) {
        if (stack.isEmpty()) {
            return 0;
        }

        ItemStack sta = stack.copyWithCount(1);
        int meta = MetaHelper.getMeta(sta);

        if (!containerMap.containsKey(type)) {
            return 0;
        }

        for (FluidContainer container : containerMap.get(type)) {
            int containerMeta = MetaHelper.getMeta(container.fullContainer);

            if (container.fullContainer.is(sta.getItem()) && meta == containerMeta && matchesComponents(container.fullContainer, sta)) {
                return container.content;
            }
        }

        return 0;
    }

    public static ItemStack getFullContainer(ItemStack stack, FluidType type) {
        if (stack.isEmpty()) return ItemStack.EMPTY;

        ItemStack sta = stack.copyWithCount(1);

        if (!containerMap.containsKey(type)) return ItemStack.EMPTY;

        for (FluidContainer container : containerMap.get(type)) {
            if (!container.emptyContainer.isEmpty() && MetaHelper.compareStacks(container.emptyContainer, sta) && matchesComponents(container.emptyContainer, sta)) {
                return container.fullContainer.copy();
            }
        }

        return ItemStack.EMPTY;
    }

    /** A registered empty container can be inserted before a machine has selected its fluid. */
    public static boolean isEmptyContainer(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (FluidContainer container : allContainers) {
            if (!container.emptyContainer.isEmpty() && MetaHelper.compareStacks(container.emptyContainer, stack) && matchesComponents(container.emptyContainer, stack)) return true;
        }
        return false;
    }

    public static ItemStack getEmptyContainer(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;

        ItemStack sta = stack.copyWithCount(1);
        int meta = MetaHelper.getMeta(sta);

        for (FluidContainer container : allContainers) {
            int containerMeta = MetaHelper.getMeta(container.fullContainer);

            if (container.fullContainer.is(sta.getItem()) && meta == containerMeta && matchesComponents(container.fullContainer, sta)) {
                return container.emptyContainer.isEmpty() ? ItemStack.EMPTY : container.emptyContainer.copy();
            }
        }

        return ItemStack.EMPTY;
    }

    /**
     * Removes from a converted stack the components that identified the registered container it was made from, besides
     * META which the loader removes itself; e.g. an emptied water bottle must not keep its PotionContents.
     */
    public static void removeContainerIdentity(ItemStack source, ItemStack result) {
        for (FluidContainer container : allContainers) {
            for (ItemStack registered : new ItemStack[] { container.fullContainer, container.emptyContainer }) {
                if (registered.isEmpty() || !MetaHelper.compareStacks(registered, source) || !matchesComponents(registered, source)) continue;
                for (Map.Entry<DataComponentType<?>, Optional<?>> entry : registered.getComponentsPatch().entrySet()) {
                    if (entry.getKey() != NtmDataComponents.META.get()) result.remove(entry.getKey());
                }
            }
        }
    }

    /** Components a registered container carries besides META (only vanilla ones such as the water bottle) must match as well. */
    private static boolean matchesComponents(ItemStack registered, ItemStack stack) {
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : registered.getComponentsPatch().entrySet()) {
            DataComponentType<?> type = entry.getKey();
            if (type == NtmDataComponents.META.get()) continue;
            if (entry.getValue().isPresent() ? !Objects.equals(stack.get(type), entry.getValue().get()) : stack.has(type)) return false;
        }
        return true;
    }
}
