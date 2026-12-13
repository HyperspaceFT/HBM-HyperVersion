package com.hbm.handler.ability;

import com.hbm.config.NtmConfig;
import com.hbm.items.NtmItems;
import com.hbm.items.tools.ToolAbilityItem;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.CentrifugeRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.util.TagsUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public interface IToolHarvestAbility extends IBaseAbility {
    default void preHarvestAll(int lvl, Level level, Player player, ItemStack tool) { }
    default void postHarvestAll(int lvl, Level level, Player player, ItemStack tool) { }

    default void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
        BlockState state = level.getBlockState(pos);
        // As in the original, each block's drops come from its own position and block entity; refPos is only the block an area dig started from.
        List<ItemStack> drops = Block.getDrops(state, (ServerLevel) level, pos, level.getBlockEntity(pos), player, player.getMainHandItem());
        harvestBlock(level, pos, player, refPos, drops);
    }

    default void harvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos, List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) {
                Block.popResource(level, pos, stack);
            }
        }
        // As Level.destroyBlock -> Block.dropResources does, follow the emitted loot with spawnAfterBreak (dropExperience false, as in
        // CommonHooks.handleBlockDrops) while the block is still in place; persistent blocks such as barrels and crates then skip their
        // onRemove body. Player mining runs it after the removal instead, so anything a block places at its own position here (the
        // asbestos brick's gas) is cleared by the removal below; this path left no gas before the call was added either.
        level.getBlockState(pos).spawnAfterBreak((ServerLevel) level, pos, player.getMainHandItem(), false);
        level.removeBlock(pos, false);

        ToolAbilityItem.damageTool(player.getMainHandItem(), player, 1);
    }

    /**
     * Removes the block without its own drops and drops the converted products at refPos, the block the player actually mined, as the
     * original does for centrifuge, crystallizer and mercury (ItemToolAbility.dropX/Y/Z); an area dig does not scatter them.
     */
    default void convertBlock(Level level, BlockPos pos, Player player, BlockPos refPos, List<ItemStack> products) {
        harvestBlock(level, pos, player, refPos, List.of());
        for (ItemStack stack : products) {
            if (!stack.isEmpty()) {
                Block.popResource(level, refPos, stack);
            }
        }
    }

    default ItemStack getSmeltedResult(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }

        SingleRecipeInput input = new SingleRecipeInput(stack.copy());

        for (var recipeHolder : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
            var recipe = recipeHolder.value();
            if (!recipe.matches(input, level)) {
                continue;
            }

            ItemStack result = recipe.getResultItem(level.registryAccess()).copy();
            if (result.isEmpty()) {
                return ItemStack.EMPTY;
            }

            result.setCount(result.getCount() * stack.getCount());
            return result;
        }

        return ItemStack.EMPTY;
    }

    int SORT_ORDER_BASE = 100;
    String LUCK_BASE_FORTUNE_TAG = "hbm_luck_base_fortune";

    // region handlers
    IToolHarvestAbility NONE = new IToolHarvestAbility() {
        @Override
        public String getName() {
            return "";
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 0;
        }
    };

    IToolHarvestAbility SILK = new IToolHarvestAbility() {
        @Override
        public String getName() {
            return "tool.ability.silktouch";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_SILK.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 1;
        }

        @Override
        public void preHarvestAll(int lvl, Level level, Player player, ItemStack tool) {
            Holder<Enchantment> silkTouch = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
            if (!tool.isEmpty()) {
                EnchantmentHelper.updateEnchantments(tool, mutable -> mutable.set(silkTouch, 1));
            }
        }

        @Override
        public void postHarvestAll(int lvl, Level level, Player player, ItemStack tool) {
            Holder<Enchantment> silkTouch = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
            if (!tool.isEmpty()) {
                EnchantmentHelper.updateEnchantments(tool, mutable -> mutable.set(silkTouch, 0));
            }
        }
    };

    IToolHarvestAbility LUCK = new IToolHarvestAbility() {
        public final int[] powerAtLevel = { 1, 2, 3, 4, 5, 9 };

        @Override
        public String getName() {
            return "tool.ability.luck";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_LUCK.get();
        }

        @Override
        public int levels() {
            return powerAtLevel.length;
        }

        @Override
        public String getExtension(int level) {
            return " (" + powerAtLevel[level] + ")";
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 2;
        }

        @Override
        public void preHarvestAll(int lvl, Level level, Player player, ItemStack tool) {
            if (tool.isEmpty()) {
                return;
            }

            Holder<Enchantment> fortune = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FORTUNE);
            int baseFortune = EnchantmentHelper.getItemEnchantmentLevel(fortune, tool);
            int abilityFortune = powerAtLevel[lvl];

            CompoundTag tag = TagsUtil.getCustomData(tool);
            tag.putInt(LUCK_BASE_FORTUNE_TAG, baseFortune);
            TagsUtil.putCustomData(tool, tag);

            EnchantmentHelper.updateEnchantments(tool, mutable -> mutable.set(fortune, Math.max(baseFortune, abilityFortune)));
        }

        @Override
        public void postHarvestAll(int lvl, Level level, Player player, ItemStack tool) {
            if (tool.isEmpty()) {
                return;
            }

            Holder<Enchantment> fortune = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FORTUNE);
            CompoundTag tag = TagsUtil.getCustomData(tool);
            int baseFortune = tag.contains(LUCK_BASE_FORTUNE_TAG) ? tag.getInt(LUCK_BASE_FORTUNE_TAG) : 0;
            tag.remove(LUCK_BASE_FORTUNE_TAG);
            TagsUtil.putCustomData(tool, tag);

            EnchantmentHelper.updateEnchantments(tool, mutable -> mutable.set(fortune, baseFortune));
        }
    };

    IToolHarvestAbility SMELTER = new IToolHarvestAbility() {

        @Override
        public String getName() {
            return "tool.ability.smelter";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_FURNACE.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 3;
        }

        @Override
        public void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
            BlockState state = level.getBlockState(pos);
            List<ItemStack> drops = Block.getDrops(state, (ServerLevel) level, pos, level.getBlockEntity(pos), player, player.getMainHandItem());
            boolean changed = false;

            for (int i = 0; i < drops.size(); i++) {
                ItemStack stack = drops.get(i);
                ItemStack result = getSmeltedResult(level, stack);
                if (!result.isEmpty()) {
                    drops.set(i, result);
                    changed = true;
                }
            }

            if (changed || !drops.isEmpty()) {
                harvestBlock(level, pos, player, refPos, drops);
            } else {
                harvestBlock(level, pos, player, refPos, Block.getDrops(state, (ServerLevel) level, pos, level.getBlockEntity(pos), player, player.getMainHandItem()));
            }
        }
    };

    IToolHarvestAbility SHREDDER = new IToolHarvestAbility() {

        @Override
        public String getName() {
            return "tool.ability.shredder";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_SHREDDER.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 4;
        }

        @Override
        public void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
            BlockState state = level.getBlockState(pos);
            ItemStack input = new ItemStack(state.getBlock().asItem());

            if (!ShredderRecipes.hasRecipe(input)) {
                IToolHarvestAbility.super.onHarvestBlock(level, pos, player, refPos);
                return;
            }

            ItemStack result = ShredderRecipes.getShredderResult(input);
            if (result.isEmpty()) {
                IToolHarvestAbility.super.onHarvestBlock(level, pos, player, refPos);
                return;
            }

            harvestBlock(level, pos, player, refPos, List.of(result));
        }
    };

    IToolHarvestAbility CENTRIFUGE = new IToolHarvestAbility() {

        @Override
        public String getName() {
            return "tool.ability.centrifuge";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_CENTRIFUGE.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 5;
        }

        @Override
        public void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
            BlockState state = level.getBlockState(pos);
            ItemStack[] result = CentrifugeRecipes.getOutput(new ItemStack(state.getBlock().asItem()));

            // getOutput returns an empty array, not null, for a block without a row
            if (result.length == 0) {
                IToolHarvestAbility.super.onHarvestBlock(level, pos, player, refPos);
                return;
            }

            convertBlock(level, pos, player, refPos, List.of(result));
        }
    };

    IToolHarvestAbility CRYSTALLIZER = new IToolHarvestAbility() {

        @Override
        public String getName() {
            return "tool.ability.crystallizer";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_CRYSTALLIZER.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 6;
        }

        @Override
        public void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
            BlockState state = level.getBlockState(pos);
            CrystallizerRecipes.CrystallizerRecipe result = CrystallizerRecipes.getOutput(new ItemStack(state.getBlock().asItem()), Fluids.PEROXIDE);

            if (result == null) {
                IToolHarvestAbility.super.onHarvestBlock(level, pos, player, refPos);
                return;
            }

            convertBlock(level, pos, player, refPos, List.of(result.output.copy()));
        }
    };

    IToolHarvestAbility MERCURY = new IToolHarvestAbility() {

        @Override
        public String getName() {
            return "tool.ability.mercury";
        }

        @Override
        public boolean isAllowed() {
            return NtmConfig.COMMON.ABILITY_MERCURY.get();
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + 7;
        }

        @Override
        public void onHarvestBlock(Level level, BlockPos pos, Player player, BlockPos refPos) {
            BlockState state = level.getBlockState(pos);
            int mercury = 0;

            // The deepslate ore is NEO's addition: the centrifuge and crystallizer tables give it the same row as the stone ore. In 1.21 the lit
            // redstone ore is a state of the same block, so the original's lit-to-unlit swap is not needed.
            if (state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)) {
                mercury = player.getRandom().nextInt(5) + 4;
            } else if (state.is(Blocks.REDSTONE_BLOCK)) {
                mercury = player.getRandom().nextInt(7) + 8;
            }

            if (mercury <= 0) {
                IToolHarvestAbility.super.onHarvestBlock(level, pos, player, refPos);
                return;
            }

            convertBlock(level, pos, player, refPos, List.of(new ItemStack(NtmItems.NUGGET_MERCURY.get(), mercury)));
        }
    };
    // endregion handlers

    IToolHarvestAbility[] abilities = { NONE, SILK, LUCK, SMELTER, SHREDDER, CENTRIFUGE, CRYSTALLIZER, MERCURY };

    static IToolHarvestAbility getByName(String name) {
        for (IToolHarvestAbility ability : abilities) {
            if (ability.getName().equals(name)) {
                return ability;
            }
        }

        return NONE;
    }
}
