package com.hbm.inventory.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.items.NtmItems;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map.Entry;

/**
 * Original ElectrolyserMetalRecipes: the metal page of the electrolysis machine, a crystal into two molten stacks and byproducts.
 * The bedrock ore rows (:138-183) wait for the bedrock ores (MD-10).
 */
public class ElectrolyserMetalRecipes extends SerializableRecipe {

    /** The byproducts go to the machine's slots 15-20 by index (original TileEntityElectrolyser.java:381). */
    public static final int MAX_BYPRODUCTS = 6;
    public static final int DEFAULT_DURATION = 600;

    /** Insertion ordered, so rows added later keep the existing rows in place. */
    public static LinkedHashMap<AStack, ElectrolysisMetalRecipe> recipes = new LinkedHashMap<>();

    /**
     * Original :39-136. NUGGET_MERCURY is the original's ingot_mercury, whose registry name is nugget_mercury, and CHUNK_CRYOLITE the
     * original's chunk_ore of type CRYOLITE.
     */
    @Override
    public void registerDefaults() {

        recipes.put(key(NtmItems.CRYSTAL_IRON.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_IRON, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_TITANIUM, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_GOLD.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_GOLD, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_LEAD, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3),
                new ItemStack(NtmItems.NUGGET_MERCURY.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_URANIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_URANIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_RADIUM, MaterialShapes.NUGGET.q(4)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_THORIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_THORIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_URANIUM, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_PLUTONIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_PLUTONIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_POLONIUM, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_TITANIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_TITANIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_IRON, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_COPPER.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_COPPER, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_LEAD, MaterialShapes.NUGGET.q(4)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3),
                new ItemStack(NtmItems.SULFUR.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_TUNGSTEN.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_TUNGSTEN, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_IRON, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_ALUMINIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_ALUMINIUM, MaterialShapes.INGOT.q(2)),
                new MaterialStack(Mats.MAT_IRON, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.CHUNK_CRYOLITE.get(), 4),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_BERYLLIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_BERYLLIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_LEAD, MaterialShapes.NUGGET.q(4)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3),
                new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_LEAD.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_LEAD, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_GOLD, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_SCHRARANIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_SCHRABIDIUM, MaterialShapes.NUGGET.q(5)),
                new MaterialStack(Mats.MAT_URANIUM, MaterialShapes.NUGGET.q(2)),
                new ItemStack(NtmItems.NUGGET_NEPTUNIUM.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_SCHRABIDIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_SCHRABIDIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_PLUTONIUM, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_RARE.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_ZIRCONIUM, MaterialShapes.NUGGET.q(6)),
                new MaterialStack(Mats.MAT_BORON, MaterialShapes.NUGGET.q(2)),
                new ItemStack(NtmItems.POWDER_DESH_MIX.get(), 3)));

        recipes.put(key(NtmItems.CRYSTAL_TRIXITE.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_PLUTONIUM, MaterialShapes.INGOT.q(3)),
                new MaterialStack(Mats.MAT_COBALT, MaterialShapes.INGOT.q(4)),
                new ItemStack(NtmItems.POWDER_NIOBIUM.get(), 4),
                new ItemStack(NtmItems.POWDER_NITAN_MIX.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_LITHIUM.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_LITHIUM, MaterialShapes.INGOT.q(6)),
                new MaterialStack(Mats.MAT_BORON, MaterialShapes.INGOT.q(2)),
                new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2),
                new ItemStack(NtmItems.FLUORITE.get(), 2)));

        recipes.put(key(NtmItems.CRYSTAL_STARMETAL.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_DURA, MaterialShapes.INGOT.q(4)),
                new MaterialStack(Mats.MAT_COBALT, MaterialShapes.INGOT.q(4)),
                new ItemStack(NtmItems.POWDER_ASTATINE.get(), 3),
                new ItemStack(NtmItems.NUGGET_MERCURY.get(), 8)));

        recipes.put(key(NtmItems.CRYSTAL_COBALT.get()), new ElectrolysisMetalRecipe(
                new MaterialStack(Mats.MAT_COBALT, MaterialShapes.INGOT.q(3)),
                new MaterialStack(Mats.MAT_IRON, MaterialShapes.INGOT.q(4)),
                new ItemStack(NtmItems.POWDER_COPPER.get(), 4),
                new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));
    }

    /** The original ComparableStack(Item) matches metadata 0 only. */
    private static ComparableStack key(Item item) {
        return new ComparableStack(item, 1, 0);
    }

    /** As the original getRecipe (:185-199): the item first, then each tag the item carries (the original's ore dictionary names). */
    public static ElectrolysisMetalRecipe getRecipe(ItemStack stack) {
        if(stack == null || stack.isEmpty()) return null;

        ElectrolysisMetalRecipe recipe = recipes.get(new ComparableStack(stack).makeSingular());
        if(recipe != null) return recipe;

        for(Iterator<TagKey<Item>> it = stack.getTags().iterator(); it.hasNext(); ) {
            recipe = recipes.get(new TagStack(it.next()));
            if(recipe != null) return recipe;
        }

        return null;
    }

    @Override
    public String getFileName() {
        return "hbmElectrolyzerMetal.json";
    }

    @Override
    public Object getRecipeObject() {
        return recipes;
    }

    @Override
    public void deleteRecipes() {
        recipes.clear();
    }

    /**
     * Rows with an unknown material name (the original keeps a null material, :248,255), more byproducts than slots or a duration below 1
     * are refused; readRecipeLenient skips them when reading a file.
     */
    @Override
    public void readRecipe(JsonElement recipe) {
        JsonObject obj = (JsonObject) recipe;

        AStack input = readAStack(obj.get("input").getAsJsonArray());

        MaterialStack output1 = null;
        MaterialStack output2 = null;

        if(obj.has("output1")) output1 = readMaterialStack(obj.get("output1").getAsJsonArray());
        if(obj.has("output2")) output2 = readMaterialStack(obj.get("output2").getAsJsonArray());

        ItemStack[] byproducts = new ItemStack[0];
        if(obj.has("byproducts")) byproducts = readItemStackArray(obj.get("byproducts").getAsJsonArray());
        if(byproducts.length > MAX_BYPRODUCTS) throw new IllegalArgumentException(byproducts.length + " byproducts, at most " + MAX_BYPRODUCTS + " fit");

        int duration = DEFAULT_DURATION;
        if(obj.has("duration")) duration = obj.get("duration").getAsInt();
        // The menu divides the progress by the duration.
        if(duration < 1) throw new IllegalArgumentException("duration " + duration + " is below 1");

        recipes.put(input, new ElectrolysisMetalRecipe(output1, output2, duration, byproducts));
    }

    private static MaterialStack readMaterialStack(JsonArray array) {
        String name = array.get(0).getAsString();
        NTMMaterial material = Mats.matByName.get(name);
        if(material == null) throw new IllegalArgumentException("unknown material " + name);
        // A heap of no metal could never be poured out and would block the machine.
        int amount = array.get(1).getAsInt();
        if(amount < 1) throw new IllegalArgumentException(amount + " quanta of " + name);
        return new MaterialStack(material, amount);
    }

    @Override
    public void writeRecipe(Object recipe, JsonWriter writer) throws IOException {
        @SuppressWarnings("unchecked")
        Entry<AStack, ElectrolysisMetalRecipe> rec = (Entry<AStack, ElectrolysisMetalRecipe>) recipe;

        writer.name("input"); writeAStack(rec.getKey(), writer);

        if(rec.getValue().output1 != null) {
            writer.name("output1");
            writer.beginArray();
            writer.setIndent("");
            writer.value(rec.getValue().output1.material.names[0]).value(rec.getValue().output1.amount);
            writer.endArray();
            writer.setIndent("  ");
        }

        if(rec.getValue().output2 != null) {
            writer.name("output2");
            writer.beginArray();
            writer.setIndent("");
            writer.value(rec.getValue().output2.material.names[0]).value(rec.getValue().output2.amount);
            writer.endArray();
            writer.setIndent("  ");
        }

        if(rec.getValue().byproduct != null && rec.getValue().byproduct.length > 0) {
            writer.name("byproducts").beginArray();
            for(ItemStack stack : rec.getValue().byproduct) writeItemStack(stack, writer);
            writer.endArray();
        }

        writer.name("duration").value(rec.getValue().duration);
    }

    public static class ElectrolysisMetalRecipe {

        /** The left molten stack, or null. */
        public final MaterialStack output1;
        /** The right molten stack, or null. */
        public final MaterialStack output2;
        public final ItemStack[] byproduct;
        public final int duration;

        public ElectrolysisMetalRecipe(MaterialStack output1, MaterialStack output2, ItemStack... byproduct) {
            this(output1, output2, DEFAULT_DURATION, byproduct);
        }

        public ElectrolysisMetalRecipe(MaterialStack output1, MaterialStack output2, int duration, ItemStack... byproduct) {
            this.output1 = output1;
            this.output2 = output2;
            this.byproduct = byproduct;
            this.duration = duration;
        }
    }
}
