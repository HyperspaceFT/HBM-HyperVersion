package com.hbm.inventory.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.items.NtmItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Original CyclotronRecipes: a particle box and a target give one product and an amount of antimatter in mB. A lookup takes the first
 * row whose box and target both match; in the default table no two rows of one box match the same target, so the order does not matter.
 * Targets the original names by ore dictionary use the c:dusts tag NEO publishes for them; nether quartz and uranium dust, which have
 * none, and the targets the original names as items use the plain item.
 */
public class CyclotronRecipes extends SerializableRecipe {

    public static final List<CyclotronRecipe> recipes = new ArrayList<>();

    @Override
    public void registerDefaults() {

        // Lithium (original :31-47).
        int liA = 50;

        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("lithium"), NtmItems.POWDER_BERYLLIUM.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("beryllium"), NtmItems.POWDER_BORON.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("boron"), NtmItems.POWDER_COAL.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), item(NtmItems.POWDER_QUARTZ.get()), NtmItems.POWDER_FIRE.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("iron"), NtmItems.POWDER_COBALT.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), item(NtmItems.POWDER_STRONTIUM.get()), NtmItems.POWDER_ZIRCONIUM.get(), liA);
        // The original's ingot_mercury field is registered as nugget_mercury.
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("gold"), NtmItems.NUGGET_MERCURY.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("polonium210"), NtmItems.POWDER_ASTATINE.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), item(NtmItems.POWDER_URANIUM.get()), NtmItems.POWDER_NEPTUNIUM.get(), liA);
        makeRecipe(NtmItems.PART_LITHIUM.get(), dust("neptunium237"), NtmItems.POWDER_PLUTONIUM.get(), liA);

        // Beryllium (original :49-59).
        int beA = 25;

        makeRecipe(NtmItems.PART_BERYLLIUM.get(), dust("lithium"), NtmItems.POWDER_BORON.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), item(NtmItems.POWDER_QUARTZ.get()), NtmItems.SULFUR.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), dust("titanium"), NtmItems.POWDER_IRON.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), dust("cobalt"), NtmItems.POWDER_COPPER.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), item(NtmItems.POWDER_STRONTIUM.get()), NtmItems.POWDER_NIOBIUM.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), item(NtmItems.POWDER_CERIUM.get()), NtmItems.POWDER_NEODYMIUM.get(), beA);
        makeRecipe(NtmItems.PART_BERYLLIUM.get(), dust("thorium232"), NtmItems.POWDER_URANIUM.get(), beA);

        // Carbon (original :61-72).
        int caA = 10;

        makeRecipe(NtmItems.PART_CARBON.get(), dust("boron"), NtmItems.POWDER_ALUMINIUM.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), dust("sulfur"), NtmItems.POWDER_TITANIUM.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), dust("titanium"), NtmItems.POWDER_COBALT.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), item(NtmItems.POWDER_CAESIUM.get()), NtmItems.POWDER_LANTHANIUM.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), item(NtmItems.POWDER_NEODYMIUM.get()), NtmItems.POWDER_GOLD.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), item(NtmItems.NUGGET_MERCURY.get()), NtmItems.POWDER_POLONIUM.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), dust("lead"), NtmItems.POWDER_RA226.get(), caA);
        makeRecipe(NtmItems.PART_CARBON.get(), item(NtmItems.POWDER_ASTATINE.get()), NtmItems.POWDER_ACTINIUM.get(), caA);

        // Copper (original :74-87).
        int coA = 15;

        makeRecipe(NtmItems.PART_COPPER.get(), dust("beryllium"), NtmItems.POWDER_QUARTZ.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), dust("coal"), NtmItems.POWDER_BROMINE.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), dust("titanium"), NtmItems.POWDER_STRONTIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), dust("iron"), NtmItems.POWDER_NIOBIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), item(NtmItems.POWDER_BROMINE.get()), NtmItems.POWDER_IODINE.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), item(NtmItems.POWDER_STRONTIUM.get()), NtmItems.POWDER_NEODYMIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), item(NtmItems.POWDER_NIOBIUM.get()), NtmItems.POWDER_CAESIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), item(NtmItems.POWDER_IODINE.get()), NtmItems.POWDER_POLONIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), item(NtmItems.POWDER_CAESIUM.get()), NtmItems.POWDER_ACTINIUM.get(), coA);
        makeRecipe(NtmItems.PART_COPPER.get(), dust("gold"), NtmItems.POWDER_URANIUM.get(), coA);

        // Plutonium (original :89-96).
        int plA = 100;

        makeRecipe(NtmItems.PART_PLUTONIUM.get(), dust("plutonium"), NtmItems.POWDER_TENNESSINE.get(), plA);
        makeRecipe(NtmItems.PART_PLUTONIUM.get(), item(NtmItems.POWDER_TENNESSINE.get()), NtmItems.POWDER_AUSTRALIUM.get(), plA);
        makeRecipe(NtmItems.PART_PLUTONIUM.get(), item(NtmItems.PELLET_CHARGED.get()), NtmItems.NUGGET_SCHRABIDIUM.get(), 1000);
    }

    private static void makeRecipe(Item part, AStack in, Item out, int antimatter) {
        recipes.add(new CyclotronRecipe(item(part), in, new ItemStack(out), antimatter));
    }

    /** Meta 0 like the original's ComparableStack(Item), so the template file writes the plain item. */
    private static ComparableStack item(Item item) {
        return new ComparableStack(item, 1, 0);
    }

    private static TagStack dust(String name) {
        return new TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "dusts/" + name)));
    }

    /** The first row for this particle box and target (original getOutput, :103-116), or null. */
    public static CyclotronRecipe getRecipe(ItemStack box, ItemStack target) {
        if(box.isEmpty() || target.isEmpty()) return null;

        for(CyclotronRecipe recipe : recipes) {
            if(recipe.particle.matchesRecipe(box, true) && recipe.input.matchesRecipe(target, true)) return recipe;
        }

        return null;
    }

    /** Whether some row takes this item as its particle box. */
    public static boolean isParticle(ItemStack stack) {
        for(CyclotronRecipe recipe : recipes) {
            if(recipe.particle.matchesRecipe(stack, true)) return true;
        }
        return false;
    }

    /** Whether some row takes this item as its target. */
    public static boolean isTarget(ItemStack stack) {
        for(CyclotronRecipe recipe : recipes) {
            if(recipe.input.matchesRecipe(stack, true)) return true;
        }
        return false;
    }

    @Override
    public String getFileName() {
        return "hbmCyclotron.json";
    }

    @Override
    public Object getRecipeObject() {
        return recipes;
    }

    @Override
    public void deleteRecipes() {
        recipes.clear();
    }

    @Override
    public String getComment() {
        return "The particle item, while being an input, has to be defined as an item stack without tag support.";
    }

    /**
     * Original readRecipe (:143-154). The shared readers return an empty stack for a bad entry instead of throwing, so an empty particle box,
     * target or product is refused here, as is a negative antimatter amount; readRecipeLenient then skips the row.
     */
    @Override
    public void readRecipe(JsonElement recipe) {
        JsonObject obj = (JsonObject) recipe;

        ItemStack particle = readItemStack(obj.get("particle").getAsJsonArray());
        AStack input = readAStack(obj.get("input").getAsJsonArray());
        ItemStack output = readItemStack(obj.get("output").getAsJsonArray());
        int antimatter = obj.get("antimatter").getAsInt();

        if(particle.isEmpty()) throw new IllegalArgumentException("particle must be a real item");
        if(input instanceof ComparableStack comparable && (comparable.item == null || comparable.item == Items.AIR || comparable.item == NtmItems.NOTHING.get())) {
            throw new IllegalArgumentException("input must be a real item");
        }
        if(output.isEmpty()) throw new IllegalArgumentException("output must be a real item");
        // The original accepts any amount; a negative one would drain the antimatter tank below zero.
        if(antimatter < 0) throw new IllegalArgumentException("antimatter must not be negative");

        recipes.add(new CyclotronRecipe(new ComparableStack(particle), input, output, antimatter));
    }

    @Override
    public void writeRecipe(Object recipe, JsonWriter writer) throws IOException {
        CyclotronRecipe rec = (CyclotronRecipe) recipe;

        writer.name("particle");
        writeItemStack(rec.particle.toStack(), writer);
        writer.name("input");
        writeAStack(rec.input, writer);
        writer.name("output");
        writeItemStack(rec.output, writer);
        writer.name("antimatter").value(rec.antimatter);
    }

    public static class CyclotronRecipe {

        public final ComparableStack particle;
        public final AStack input;
        public final ItemStack output;
        /** Antimatter added per operation, in mB. */
        public final int antimatter;

        public CyclotronRecipe(ComparableStack particle, AStack input, ItemStack output, int antimatter) {
            this.particle = particle;
            this.input = input;
            this.output = output;
            this.antimatter = antimatter;
        }
    }
}
