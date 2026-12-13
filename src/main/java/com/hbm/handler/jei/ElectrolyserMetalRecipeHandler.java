package com.hbm.handler.jei;

import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes.ElectrolysisMetalRecipe;
import com.hbm.items.CopperScrapsItem;
import com.hbm.items.machine.FluidIconItem;
import com.hbm.main.NuclearTechMod;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Original ElectrolyserMetalHandler; the rows are this side's own table, which is not synced from the server. */
public class ElectrolyserMetalRecipeHandler implements IRecipeCategory<ElectrolyserMetalRecipeHandler.ElectrolyserMetalRecipe> {

    public static final RecipeType<ElectrolyserMetalRecipe> RECIPE_TYPE = RecipeType.create(NuclearTechMod.MODID, "electrolyser_metal", ElectrolyserMetalRecipe.class);

    private final IDrawable background;
    private final IDrawable icon;

    public ElectrolyserMetalRecipeHandler(IGuiHelper guiHelper) {
        this.background = guiHelper.drawableBuilder(NuclearTechMod.withDefaultNamespace("textures/gui/jei/gui_nei.png"), 5, 11, 166, 65).setTextureSize(256, 256).build();
        this.icon = guiHelper.createDrawableItemLike(NtmBlocks.MACHINE_ELECTROLYSER.asItem());
    }

    public static List<ElectrolyserMetalRecipe> getRecipes() {
        List<ElectrolyserMetalRecipe> list = new ArrayList<>();

        for(Map.Entry<AStack, ElectrolysisMetalRecipe> entry : ElectrolyserMetalRecipes.recipes.entrySet()) {
            list.add(new ElectrolyserMetalRecipe(entry.getKey(), entry.getValue()));
        }

        return list;
    }

    @Override public RecipeType<ElectrolyserMetalRecipe> getRecipeType() { return RECIPE_TYPE; }
    // The original titles both categories with the machine name.
    @Override public Component getTitle() { return Component.translatable("block.hbmsntm.machine_electrolyser"); }
    @Override public IDrawable getBackground() { return this.background; }
    @Override public IDrawable getIcon() { return this.icon; }

    /**
     * As the original getRecipes (:201-218): the crystal and the nitric acid every process uses; the two molten stacks as molten scrap
     * icons, then the byproducts.
     */
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ElectrolyserMetalRecipe row, IFocusGroup focuses) {
        ElectrolysisMetalRecipe recipe = row.recipe();

        List<ItemStack> inputs = row.input().extractForJEI();
        var input = builder.addInputSlot(48, 24).setStandardSlotBackground();
        if(!inputs.isEmpty()) input.addItemStacks(inputs);

        builder.addInputSlot(30, 24)
                .setStandardSlotBackground()
                .addItemStack(FluidIconItem.make(Fluids.NITRIC_ACID, MachineElectrolyserBlockEntity.ACID_PER_PROCESS));

        List<ItemStack> outputs = new ArrayList<>();
        if(recipe.output1 != null) outputs.add(CopperScrapsItem.create(recipe.output1, true));
        if(recipe.output2 != null) outputs.add(CopperScrapsItem.create(recipe.output2, true));
        for(ItemStack byproduct : recipe.byproduct) outputs.add(byproduct.copy());

        int[][] coords = ElectrolyserFluidRecipeHandler.getOutputCoords(outputs.size());
        for(int i = 0; i < outputs.size(); i++) {
            builder.addOutputSlot(coords[i][0], coords[i][1])
                    .setStandardSlotBackground()
                    .addItemStack(outputs.get(i));
        }
    }

    public record ElectrolyserMetalRecipe(AStack input, ElectrolysisMetalRecipe recipe) { }
}
