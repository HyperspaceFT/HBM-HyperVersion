package com.hbm.handler.jei;

import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.recipes.CyclotronRecipes;
import com.hbm.inventory.recipes.CyclotronRecipes.CyclotronRecipe;
import com.hbm.main.NuclearTechMod;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Original CyclotronRecipeHandler: the particle box, the target and the product, without the antimatter (:42-47). The rows are this
 * side's own table, which is not synced from the server.
 */
public class CyclotronRecipeHandler implements IRecipeCategory<CyclotronRecipe> {

    public static final RecipeType<CyclotronRecipe> RECIPE_TYPE = RecipeType.create(NuclearTechMod.MODID, "cyclotron", CyclotronRecipe.class);

    private static final String TEXTURE = "textures/gui/jei/gui_nei_cyclotron.png";

    private final IDrawable background;
    private final IDrawable icon;

    public CyclotronRecipeHandler(IGuiHelper guiHelper) {
        this.background = guiHelper.drawableBuilder(NuclearTechMod.withDefaultNamespace(TEXTURE), 5, 11, 166, 65).setTextureSize(256, 256).build();
        this.icon = guiHelper.createDrawableItemLike(NtmBlocks.MACHINE_CYCLOTRON.asItem());
    }

    public static List<CyclotronRecipe> getRecipes() {
        return new ArrayList<>(CyclotronRecipes.recipes);
    }

    @Override public RecipeType<CyclotronRecipe> getRecipeType() { return RECIPE_TYPE; }
    @Override public Component getTitle() { return Component.translatable("container.cyclotron"); }
    @Override public IDrawable getBackground() { return this.background; }
    @Override public IDrawable getIcon() { return this.icon; }

    /** The original's slot positions (:46-48). */
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CyclotronRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(21, 24)
                .setStandardSlotBackground()
                .addItemStack(recipe.particle.toStack().copyWithCount(1));

        List<ItemStack> targets = new ArrayList<>();
        for(ItemStack stack : recipe.input.extractForJEI()) targets.add(stack.copyWithCount(1));
        var targetSlot = builder.addInputSlot(75, 24).setStandardSlotBackground();
        if(!targets.isEmpty()) targetSlot.addItemStacks(targets);

        builder.addOutputSlot(129, 24)
                .setStandardSlotBackground()
                .addItemStack(recipe.output.copy());
    }

    /** The original's progress arrow (drawExtras, :130-133), drawn full. */
    @Override
    public void draw(CyclotronRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        guiGraphics.blit(NuclearTechMod.withDefaultNamespace(TEXTURE), 44, 24, 100, 119, 24, 16, 256, 256);
    }
}
