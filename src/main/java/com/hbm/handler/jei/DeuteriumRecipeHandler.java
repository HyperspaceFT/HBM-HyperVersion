package com.hbm.handler.jei;

import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.machine.FluidIconItem;
import com.hbm.main.NuclearTechMod;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Original DeuteriumHandler (NEI key ntmDeuterium): one constant row, 1,000 mB of water to 20 mB of heavy water, with both machines; the
 * title is the extractor's name.
 */
public class DeuteriumRecipeHandler implements IRecipeCategory<DeuteriumRecipeHandler.DeuteriumRecipe> {

    public static final RecipeType<DeuteriumRecipe> RECIPE_TYPE = RecipeType.create(NuclearTechMod.MODID, "deuterium", DeuteriumRecipe.class);

    public static List<DeuteriumRecipe> getRecipes() {
        return List.of(new DeuteriumRecipe(1_000, 20));
    }

    private final IDrawable background;
    private final IDrawable icon;

    public DeuteriumRecipeHandler(IGuiHelper guiHelper) {
        this.background = guiHelper.drawableBuilder(
                NuclearTechMod.withDefaultNamespace("textures/gui/jei/gui_nei.png"),
                5, 11, 166, 65
        ).setTextureSize(256, 256).build();
        this.icon = guiHelper.createDrawableItemLike(NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.asItem());
    }

    @Override
    public RecipeType<DeuteriumRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get().getDescriptionId());
    }

    @Override
    public IDrawable getBackground() {
        return this.background;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DeuteriumRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(38, 23)
                .setStandardSlotBackground()
                .addItemStack(FluidIconItem.make(Fluids.WATER, recipe.water));

        builder.addSlot(RecipeIngredientRole.CATALYST, 74, 23)
                .addItemStacks(List.of(new ItemStack(NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get()), new ItemStack(NtmBlocks.MACHINE_DEUTERIUM_TOWER.get())));

        builder.addOutputSlot(110, 23)
                .setStandardSlotBackground()
                .addItemStack(FluidIconItem.make(Fluids.HEAVYWATER, recipe.heavyWater));
    }

    public record DeuteriumRecipe(int water, int heavyWater) { }
}
