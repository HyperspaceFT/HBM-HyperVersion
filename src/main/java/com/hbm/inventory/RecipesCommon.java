package com.hbm.inventory;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.items.NtmItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecipesCommon {

    public static abstract class AStack implements Comparable<AStack> {

        public int stacksize;

        /**
         * Whether the supplied item stack is applicable for a recipe (e.g. anvils). Slightly different from {@code isApplicable}.
         * @param stack the ItemStack to check
         * @param ignoreSize whether stacksize should be ignored entirely or if the ItemStack needs to be >at least< the same stacksize as this' stacksize
         */
        public abstract boolean matchesRecipe(ItemStack stack, boolean ignoreSize);

        public abstract AStack copy();
        public abstract AStack copy(int size);

        /**
         * Generates either an ItemStack or an ArrayList of ItemStacks
         */
        public abstract List<ItemStack> extractForJEI();

        public ItemStack extractForCyclingDisplay(int cycle) {
            List<ItemStack> list = extractForJEI();
            cycle *= 50;

            if(list.isEmpty()) return new ItemStack(NtmItems.NOTHING.get());
            return list.get((int)(System.currentTimeMillis() % (cycle * list.size()) / cycle));
        }

    }

    public static class ComparableStack extends AStack {

        public Item item;
        public int meta;

        public ComparableStack(ItemStack stack) {
            if (stack.isEmpty()) {
                this.item = NtmItems.NOTHING.get();
                this.stacksize = 1;
                return;
            }
            this.item = stack.getItem();
            this.stacksize = stack.getCount();
            this.meta = MetaHelper.getMeta(stack);
        }

        public ComparableStack makeSingular() {
            this.stacksize = 1;
            return this;
        }

        public ComparableStack(Item item) {
            this.item = item;
            this.stacksize = 1;
            this.meta = MetaHelper.WILDCARD_VALUE;
        }

        public ComparableStack(Block item) {
            this.item = item.asItem();
            this.stacksize = 1;
            this.meta = MetaHelper.WILDCARD_VALUE;
        }

        public ComparableStack(Block item, int stacksize) {
            this.item = item.asItem();
            this.stacksize = stacksize;
            this.meta = MetaHelper.WILDCARD_VALUE;
        }

        public ComparableStack(Item item, int stacksize) {
            this(item);
            this.stacksize = stacksize;
        }

        public ComparableStack(Item item, int stacksize, int meta) {
            this(item);
            this.stacksize = stacksize;
            this.meta = meta;
        }

        public ComparableStack(Item item, int stacksize, Enum<?> meta) {
            this(item, stacksize);
            this.meta = meta.ordinal();
        }

        public ItemStack toStack() {
            return MetaHelper.newStack(item, stacksize, meta);
        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + BuiltInRegistries.ITEM.getKey(item).hashCode(); //using the int ID will cause fucky-wuckys if IDs are scrambled
            result = prime * result + stacksize;
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if(this == obj) return true;
            if(obj == null) return false;
            if(getClass() != obj.getClass()) return false;
            ComparableStack other = (ComparableStack) obj;
            if (item == null) {
                if (other.item != null) return false;
            } else if (!item.equals(other.item)) {
                return false;
            }
            if(meta != MetaHelper.WILDCARD_VALUE && other.meta != MetaHelper.WILDCARD_VALUE && meta != other.meta) return false;
            if(stacksize != other.stacksize) return false;
            return true;
        }

        @Override
        public int compareTo(AStack stack) {

            if (stack instanceof ComparableStack comp) {
                int thisID = Item.getId(item);
                int thatID = Item.getId(comp.item);

                if(thisID != thatID) return Integer.compare(thisID, thatID);
                if(this.meta != comp.meta) return Integer.compare(this.meta, comp.meta);
                return Integer.compare(this.stacksize, comp.stacksize);
            }

            return 0;
        }

        @Override
        public ComparableStack copy() {
            return new ComparableStack(item, stacksize, meta);
        }

        @Override
        public ComparableStack copy(int stackSize) {
            return new ComparableStack(item, stackSize, meta);
        }

        @Override
        public boolean matchesRecipe(ItemStack stack, boolean ignoreSize) {

            if (stack == null) return false;
            if (stack.getItem() != this.item) return false;
            if(this.meta != MetaHelper.WILDCARD_VALUE && MetaHelper.getMeta(stack) != this.meta) return false;
            if (!ignoreSize && stack.getCount() < this.stacksize) return false;

            return true;
        }

        @Override
        public List<ItemStack> extractForJEI() {
            return Collections.singletonList(this.toStack());
        }
    }

    public static class TagStack extends AStack {

        public TagKey<Item> tag;

        public TagStack(TagKey<Item> tag) {
            this.tag = tag;
            this.stacksize = 1;
        }

        public TagStack(TagKey<Item> tag, int stacksize) {
            this(tag);
            this.stacksize = stacksize;
        }

        @Override
        public int compareTo(AStack stack) {

            if(stack instanceof TagStack comp) {
                return this.tag.location().compareTo(comp.tag.location());
            }

            //if compared with a TStack, the ODStack will yield
            if(stack instanceof ComparableStack) return -1;

            return 0;
        }

        @Override
        public AStack copy() {
            return new TagStack(tag, stacksize);
        }

        @Override
        public AStack copy(int stacksize) {
            return new TagStack(tag, stacksize);
        }

        @Override
        public boolean matchesRecipe(ItemStack stack, boolean ignoreSize) {

            if(stack.isEmpty()) return false;

            if(!ignoreSize && stack.getCount() < this.stacksize) return false;

            for(TagKey<Item> tagKey : stack.getTags().toList()) {
                if(tagKey.location().equals(this.tag.location())) return true;
            }

            return false;
        }

        @Override
        public List<ItemStack> extractForJEI() {

            List<ItemStack> itemStacks = new ArrayList<>();

            for(Holder<Item> itemHolder : BuiltInRegistries.ITEM.getTagOrEmpty(this.tag)) {
                Item item = itemHolder.value();
                itemStacks.add(new ItemStack(item, this.stacksize));
            }

            return itemStacks;
        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + this.tag.location().hashCode();
            result = prime * result + this.stacksize;
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if(this == obj)
                return true;
            if(obj == null)
                return false;
            if(getClass() != obj.getClass())
                return false;
            TagStack other = (TagStack) obj;
            if(tag == null) {
                if(other.tag != null)
                    return false;
            } else if(!tag.location().equals(other.tag.location())) {
                return false;
            }
            if(this.stacksize != other.stacksize)
                return false;
            return true;
        }

        @Override
        public String toString() {
            return this.stacksize + "x" + this.tag.location();
        }
    }

    /**
     * Any registered container that holds exactly {@code amount} mB of one fluid, the counterpart of the original's
     * {@code OreDictStack(fluid.getDict(amount))}: the original registers every full container under that dictionary name
     * (FluidContainerRegistry.java:98). The containers are read when asked, not when the recipe is built, because recipe tables
     * fill in static initialisers and the containers register in common setup.
     */
    public static class FluidContainerStack extends AStack {

        public final FluidType type;
        public final int amount;

        public FluidContainerStack(FluidType type, int amount, int stacksize) {
            this.type = type;
            this.amount = amount;
            this.stacksize = stacksize;
        }

        @Override
        public boolean matchesRecipe(ItemStack stack, boolean ignoreSize) {
            if(stack == null || stack.isEmpty()) return false;
            if(!ignoreSize && stack.getCount() < this.stacksize) return false;
            return FluidContainerRegistry.getFluidContent(stack, this.type) == this.amount;
        }

        @Override
        public FluidContainerStack copy() {
            return new FluidContainerStack(this.type, this.amount, this.stacksize);
        }

        @Override
        public FluidContainerStack copy(int stacksize) {
            return new FluidContainerStack(this.type, this.amount, stacksize);
        }

        /** Every registered full container of the fluid and amount, in registration order. */
        @Override
        public List<ItemStack> extractForJEI() {
            List<ItemStack> stacks = new ArrayList<>();
            for(FluidContainer container : FluidContainerRegistry.allContainers) {
                if(container.type == this.type && container.content == this.amount) stacks.add(container.fullContainer.copyWithCount(this.stacksize));
            }
            return stacks;
        }

        @Override
        public int compareTo(AStack stack) {
            if(stack instanceof FluidContainerStack other) {
                if(this.type.getID() != other.type.getID()) return Integer.compare(this.type.getID(), other.type.getID());
                if(this.amount != other.amount) return Integer.compare(this.amount, other.amount);
                return Integer.compare(this.stacksize, other.stacksize);
            }
            return 0;
        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + this.type.getUnlocalizedName().hashCode();
            result = prime * result + this.amount;
            result = prime * result + this.stacksize;
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if(this == obj) return true;
            if(obj == null || getClass() != obj.getClass()) return false;
            FluidContainerStack other = (FluidContainerStack) obj;
            return this.type == other.type && this.amount == other.amount && this.stacksize == other.stacksize;
        }

        @Override
        public String toString() {
            return this.stacksize + "x" + this.type.getUnlocalizedName() + "@" + this.amount;
        }
    }

    public static class StateBlock {
        public final BlockState state;

        public StateBlock(BlockState state) {
            this.state = state;
        }

        public StateBlock(Block block) {
            this(block.defaultBlockState());
        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + BuiltInRegistries.BLOCK.getKey(state.getBlock()).hashCode();
            return result;
        }


        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null) return false;
            if (getClass() != obj.getClass()) return false;
            StateBlock other = (StateBlock) obj;
            if (state == null) {
                return other.state == null;
            } else return state.equals(other.state);
        }
    }
}
