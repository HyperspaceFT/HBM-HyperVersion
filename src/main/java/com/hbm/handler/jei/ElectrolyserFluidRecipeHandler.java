package com.hbm.handler.jei;

import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes.ElectrolysisRecipe;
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

/** Original ElectrolyserFluidHandler; the rows are this side's own table, which is not synced from the server. */
public class ElectrolyserFluidRecipeHandler implements IRecipeCategory<ElectrolyserFluidRecipeHandler.ElectrolyserFluidRecipe> {

    public static final RecipeType<ElectrolyserFluidRecipe> RECIPE_TYPE = RecipeType.create(NuclearTechMod.MODID, "electrolyser_fluid", ElectrolyserFluidRecipe.class);

    private final IDrawable background;
    private final IDrawable icon;

    public ElectrolyserFluidRecipeHandler(IGuiHelper guiHelper) {
        this.background = guiHelper.drawableBuilder(NuclearTechMod.withDefaultNamespace("textures/gui/jei/gui_nei.png"), 5, 11, 166, 65).setTextureSize(256, 256).build();
        this.icon = guiHelper.createDrawableItemLike(NtmBlocks.MACHINE_ELECTROLYSER.asItem());
    }

    public static List<ElectrolyserFluidRecipe> getRecipes() {
        List<ElectrolyserFluidRecipe> list = new ArrayList<>();

        for(Map.Entry<FluidType, ElectrolysisRecipe> entry : ElectrolyserFluidRecipes.recipes.entrySet()) {
            list.add(new ElectrolyserFluidRecipe(entry.getKey(), entry.getValue()));
        }

        return list;
    }

    @Override public RecipeType<ElectrolyserFluidRecipe> getRecipeType() { return RECIPE_TYPE; }
    // The original titles both categories with the machine name.
    @Override public Component getTitle() { return Component.translatable("block.hbmsntm.machine_electrolyser"); }
    @Override public IDrawable getBackground() { return this.background; }
    @Override public IDrawable getIcon() { return this.icon; }

    /** As the original getRecipes (:38-55): the input fluid; the two output fluids unless NONE, then the byproducts. */
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ElectrolyserFluidRecipe row, IFocusGroup focuses) {
        ElectrolysisRecipe recipe = row.recipe();

        builder.addInputSlot(48, 24)
                .setStandardSlotBackground()
                .addItemStack(FluidIconItem.make(row.input(), recipe.amount));

        List<ItemStack> outputs = new ArrayList<>();
        if(recipe.output1.type != Fluids.NONE) outputs.add(FluidIconItem.make(recipe.output1));
        if(recipe.output2.type != Fluids.NONE) outputs.add(FluidIconItem.make(recipe.output2));
        for(ItemStack byproduct : recipe.byproduct) outputs.add(byproduct.copy());

        int[][] coords = getOutputCoords(outputs.size());
        for(int i = 0; i < outputs.size(); i++) {
            builder.addOutputSlot(coords[i][0], coords[i][1])
                    .setStandardSlotBackground()
                    .addItemStack(outputs.get(i));
        }
    }

    /** Output slot positions of the original universal NEI handler (NEIUniversalHandler.getOutputCoords) for one to eight outputs. */
    static int[][] getOutputCoords(int count) {
        return switch(count) {
            case 1 -> new int[][] { {102, 24} };
            case 2 -> new int[][] { {102, 24}, {120, 24} };
            case 3 -> new int[][] { {102, 24}, {120, 24}, {138, 24} };
            case 4 -> new int[][] { {102, 15}, {120, 15}, {102, 33}, {120, 33} };
            case 5 -> new int[][] { {102, 15}, {120, 15}, {102, 33}, {120, 33}, {138, 24} };
            case 6 -> new int[][] { {102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42} };
            case 7 -> new int[][] { {102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42}, {138, 24} };
            case 8 -> new int[][] { {102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42}, {138, 24}, {138, 42} };
            default -> {
                int[][] slots = new int[count][2];
                for(int i = 0; i < count; i++) slots[i] = new int[] {i % 4 * 18, i / 4 * 18};
                yield slots;
            }
        };
    }

    public record ElectrolyserFluidRecipe(FluidType input, ElectrolysisRecipe recipe) { }
}
