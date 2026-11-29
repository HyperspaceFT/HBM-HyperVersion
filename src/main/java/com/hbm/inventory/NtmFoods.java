package com.hbm.inventory;

import net.minecraft.world.food.FoodProperties;

public class NtmFoods {

    public static final FoodProperties SMORE = new FoodProperties.Builder().nutrition(10).saturationModifier(20F).build();
    // Original ModItems.java:3589, ItemLemon(3, 0.5F, true)
    public static final FoodProperties GLYPHID_MEAT = new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build();
    // Original ModItems.java:2145-2146, ItemLemon(4, 5, true) for the semtex and C4 bars, and :2305, ItemLemon(2, 0.5F, false) for
    // cement powder; eating them has no further effect. The wolf food flag (glyphid meat, semtex and C4) is the minecraft:wolf_food item tag.
    public static final FoodProperties EXPLOSIVE_BAR = new FoodProperties.Builder().nutrition(4).saturationModifier(5F).build();
    public static final FoodProperties CEMENT = new FoodProperties.Builder().nutrition(2).saturationModifier(0.5F).build();
}
