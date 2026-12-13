package com.hbm.handler.jei.subtypes;

import com.hbm.inventory.MetaHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * For items whose meta 0 is a stack without the META component: a missing component and an explicit META 0 (as recipe
 * inputs built from ComparableStack.toStack carry) are the same subtype.
 */
public class PlainMetaSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {
    public static final PlainMetaSubtypeInterpreter INSTANCE = new PlainMetaSubtypeInterpreter();

    private PlainMetaSubtypeInterpreter() { }

    @Override
    public @Nullable Object getSubtypeData(ItemStack stack, UidContext context) {
        return MetaHelper.getMeta(stack);
    }

    @Override
    public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
        return Integer.toString(MetaHelper.getMeta(stack));
    }
}
