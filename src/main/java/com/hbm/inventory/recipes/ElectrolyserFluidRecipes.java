package com.hbm.inventory.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.items.NtmItems;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map.Entry;

/** Original ElectrolyserFluidRecipes: the fluid page of the electrolysis machine, one recipe per input fluid. */
public class ElectrolyserFluidRecipes extends SerializableRecipe {

    /** The byproducts go to the machine's slots 11-13 by index (original TileEntityElectrolyser.java:323). */
    public static final int MAX_BYPRODUCTS = 3;
    public static final int DEFAULT_DURATION = 20;

    /** Insertion ordered, so rows added later keep the existing rows in place. */
    public static LinkedHashMap<FluidType, ElectrolysisRecipe> recipes = new LinkedHashMap<>();

    /** Original :26-35; NUGGET_MERCURY is the original's ingot_mercury, whose registry name is nugget_mercury. */
    @Override
    public void registerDefaults() {
        recipes.put(Fluids.WATER, new ElectrolysisRecipe(2_000, new FluidStack(Fluids.HYDROGEN, 200), new FluidStack(Fluids.OXYGEN, 200), 10));
        recipes.put(Fluids.HEAVYWATER, new ElectrolysisRecipe(2_000, new FluidStack(Fluids.DEUTERIUM, 200), new FluidStack(Fluids.OXYGEN, 200), 10));
        recipes.put(Fluids.VITRIOL, new ElectrolysisRecipe(1_000, new FluidStack(Fluids.SULFURIC_ACID, 500), new FluidStack(Fluids.CHLORINE, 500), new ItemStack(NtmItems.POWDER_IRON.get()), new ItemStack(NtmItems.NUGGET_MERCURY.get())));
        recipes.put(Fluids.SLOP, new ElectrolysisRecipe(1_000, new FluidStack(Fluids.MERCURY, 250), new FluidStack(Fluids.NONE, 0), new ItemStack(NtmItems.NITER.get(), 2), new ItemStack(NtmItems.POWDER_LIMESTONE.get(), 2), new ItemStack(NtmItems.SULFUR.get())));
        recipes.put(Fluids.REDMUD, new ElectrolysisRecipe(450, new FluidStack(Fluids.MERCURY, 150), new FluidStack(Fluids.LYE, 50), new ItemStack(NtmItems.POWDER_TITANIUM.get(), 3), new ItemStack(NtmItems.POWDER_IRON.get(), 3), new ItemStack(NtmItems.POWDER_ALUMINIUM.get(), 2)));
        recipes.put(Fluids.ALUMINA, new ElectrolysisRecipe(200, new FluidStack(Fluids.CARBONDIOXIDE, 100), new FluidStack(Fluids.NONE, 0), 40, new ItemStack(NtmItems.POWDER_ALUMINIUM.get(), 7), new ItemStack(NtmItems.FLUORITE.get(), 2)));

        recipes.put(Fluids.POTASSIUM_CHLORIDE, new ElectrolysisRecipe(250, new FluidStack(Fluids.CHLORINE, 125), new FluidStack(Fluids.NONE, 0), new ItemStack(NtmItems.DUST.get())));
        recipes.put(Fluids.CALCIUM_CHLORIDE, new ElectrolysisRecipe(250, new FluidStack(Fluids.CHLORINE, 125), new FluidStack(Fluids.CALCIUM_SOLUTION, 125)));
    }

    public static ElectrolysisRecipe getRecipe(FluidType type) {
        if(type == null) return null;
        return recipes.get(type);
    }

    @Override
    public String getFileName() {
        return "hbmElectrolyzerFluid.json";
    }

    @Override
    public Object getRecipeObject() {
        return recipes;
    }

    @Override
    public void deleteRecipes() {
        recipes.clear();
    }

    /** Rows with a duration below 1 or more byproducts than slots are refused; readRecipeLenient skips them when reading a file. */
    @Override
    public void readRecipe(JsonElement recipe) {
        JsonObject obj = (JsonObject) recipe;

        FluidStack input = readFluidStack(obj.get("input").getAsJsonArray());
        FluidStack output1 = readFluidStack(obj.get("output1").getAsJsonArray());
        FluidStack output2 = readFluidStack(obj.get("output2").getAsJsonArray());

        // The original tests the misspelled "duraion" before reading "duration" (:85-86), so an enabled file always ran 20 ticks;
        // NEO reads the key the template writes (:108).
        int duration = DEFAULT_DURATION;
        if(obj.has("duration")) duration = obj.get("duration").getAsInt();
        // The menu divides the progress by the duration.
        if(duration < 1) throw new IllegalArgumentException("duration " + duration + " is below 1");

        ItemStack[] byproducts = new ItemStack[0];
        if(obj.has("byproducts")) byproducts = readItemStackArray(obj.get("byproducts").getAsJsonArray());
        if(byproducts.length > MAX_BYPRODUCTS) throw new IllegalArgumentException(byproducts.length + " byproducts, at most " + MAX_BYPRODUCTS + " fit");

        recipes.put(input.type, new ElectrolysisRecipe(input.fill, output1, output2, duration, byproducts));
    }

    @Override
    public void writeRecipe(Object recipe, JsonWriter writer) throws IOException {
        @SuppressWarnings("unchecked")
        Entry<FluidType, ElectrolysisRecipe> rec = (Entry<FluidType, ElectrolysisRecipe>) recipe;

        writer.name("input"); writeFluidStack(new FluidStack(rec.getKey(), rec.getValue().amount), writer);
        writer.name("output1"); writeFluidStack(rec.getValue().output1, writer);
        writer.name("output2"); writeFluidStack(rec.getValue().output2, writer);

        if(rec.getValue().byproduct != null && rec.getValue().byproduct.length > 0) {
            writer.name("byproducts").beginArray();
            for(ItemStack stack : rec.getValue().byproduct) writeItemStack(stack, writer);
            writer.endArray();
        }

        writer.name("duration").value(rec.getValue().duration);
    }

    public static class ElectrolysisRecipe {

        /** Input amount in mB; the input fluid is the table key. */
        public final int amount;
        public final FluidStack output1;
        public final FluidStack output2;
        public final ItemStack[] byproduct;
        public final int duration;

        public ElectrolysisRecipe(int amount, FluidStack output1, FluidStack output2, ItemStack... byproduct) {
            this(amount, output1, output2, DEFAULT_DURATION, byproduct);
        }

        public ElectrolysisRecipe(int amount, FluidStack output1, FluidStack output2, int duration, ItemStack... byproduct) {
            this.amount = amount;
            this.output1 = output1;
            this.output2 = output2;
            this.byproduct = byproduct;
            this.duration = duration;
        }
    }
}
