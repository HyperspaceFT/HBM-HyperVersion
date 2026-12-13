package com.hbm.items;

import com.hbm.inventory.MetaHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Original ItemGear: meta 0 is the large gear, meta 1 the large steel gear. The plain gear is a stack without the META
 * component (no default META on the item), so gears made before the steel gear existed keep stacking with new ones.
 * Without a default META a crane filter starts in its item-only mode and passes both gears until that slot is set to exact
 * (ModulePatternMatcher); the original's gear has subtypes, so its filter tells them apart from the start.
 */
public class LargeGearItem extends Item implements IMetaItem {

    public LargeGearItem(Properties properties) {
        super(properties);
    }

    @Override
    public void getSubItems(Item item, List<ItemStack> stacks) {
        stacks.add(new ItemStack(item));
        stacks.add(MetaHelper.newStack(item, 1, 1));
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return MetaHelper.getMeta(stack) == 1 ? super.getDescriptionId(stack) + "_steel" : super.getDescriptionId(stack);
    }
}
