package com.hbm.inventory.recipes.anvil;

import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.machine.NTMAnvilBlock;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.NtmTags;
import com.hbm.inventory.RecipesCommon;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.FluidContainerStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.items.BoltItem;
import com.hbm.items.CastPlateItem;
import com.hbm.items.NtmItems;
import com.hbm.items.WireDenseItem;
import com.hbm.util.InventoryUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class AnvilRecipes {

    private static final List<AnvilSmithingRecipe> SMITHING_RECIPES = new ArrayList<>();
    private static final List<AnvilConstructionRecipe> CONSTRUCTION_RECIPES = new ArrayList<>();

    static {
        registerSmithing();
        registerConstruction();
    }

    public static List<AnvilSmithingRecipe> getSmithing() {
        return SMITHING_RECIPES;
    }

    public static List<AnvilConstructionRecipe> getConstruction() {
        return CONSTRUCTION_RECIPES;
    }

    public static AnvilConstructionRecipe getConstruction(int index) {
        if(index < 0 || index >= CONSTRUCTION_RECIPES.size()) {
            return null;
        }
        return CONSTRUCTION_RECIPES.get(index);
    }

    public static boolean executeConstruction(Player player, int tier, int recipeIndex, int mode) {
        AnvilConstructionRecipe recipe = getConstruction(recipeIndex);
        if(recipe == null || !recipe.isTierValid(tier)) {
            return false;
        }

        // ORIG AnvilCraftPacket.java:58, single-output recipes repeat until one stack of the output is full
        int repeat = mode == 1 ? (recipe.output.size() > 1 ? 64 : (recipe.output.get(0).stack.getMaxStackSize() / recipe.output.get(0).stack.getCount())) : 1;
        boolean crafted = false;

        for(int i = 0; i < repeat; i++) {
            if(!InventoryUtil.doesPlayerHaveAStacks(player, recipe.input, true)) {
                break;
            }

            for(AnvilOutput output : recipe.output) {
                if(player.getRandom().nextFloat() <= output.chance) {
                    givePlayerStack(player, output.stack.copy());
                }
            }

            crafted = true;
        }

        if(crafted) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }

        return crafted;
    }

    private static void givePlayerStack(Player player, ItemStack stack) {
        if(stack.isEmpty()) {
            return;
        }

        ItemStack copy = stack.copy();
        if(!player.getInventory().add(copy)) {
            player.drop(copy, false);
        }
    }

    private static void registerSmithing() {
        if(!SMITHING_RECIPES.isEmpty()) {
            return;
        }

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.STEEL, NtmItems.INGOT_STEEL.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.STEEL, NtmItems.INGOT_STEEL.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.DESH, NtmItems.INGOT_DESH.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.DESH, NtmItems.INGOT_DESH.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.FERROURANIUM, NtmItems.INGOT_FERROURANIUM.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.FERROURANIUM, NtmItems.INGOT_FERROURANIUM.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.SATURNITE, NtmItems.INGOT_SATURNITE.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.SATURNITE, NtmItems.INGOT_SATURNITE.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.BISMUTH_BRONZE, NtmItems.INGOT_BISMUTH_BRONZE.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.BISMUTH_BRONZE, NtmItems.INGOT_BISMUTH_BRONZE.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.ARSENIC_BRONZE, NtmItems.INGOT_ARSENIC_BRONZE.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.ARSENIC_BRONZE, NtmItems.INGOT_ARSENIC_BRONZE.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.FERRIC_SCHRABIDATE, NtmItems.INGOT_SCHRABIDATE.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.FERRIC_SCHRABIDATE, NtmItems.INGOT_SCHRABIDATE.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.DINEUTRONIUM, NtmItems.INGOT_DINEUTRONIUM.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.DINEUTRONIUM, NtmItems.INGOT_DINEUTRONIUM.get(), 10);

        addUpgrade(NTMAnvilBlock.Variant.IRON, NTMAnvilBlock.Variant.OSMIRIDIUM, NtmItems.INGOT_OSMIRIDIUM.get(), 10);
        addUpgrade(NTMAnvilBlock.Variant.LEAD, NTMAnvilBlock.Variant.OSMIRIDIUM, NtmItems.INGOT_OSMIRIDIUM.get(), 10);

        SMITHING_RECIPES.add(new AnvilSmithingCyanideRecipe());
        SMITHING_RECIPES.add(new AnvilSmithingRenameRecipe());
        SMITHING_RECIPES.add(new AnvilSmithingCastMoldRecipe());
        SMITHING_RECIPES.add(new AnvilSmithingIngotMoldRecipe());
        SMITHING_RECIPES.add(new AnvilSmithingBladeMoldRecipe());
        // The other mainline molds, upstream AnvilRecipes.java:98-126 in upstream order (ingot, cast plate and blade molds above).
        addMoldSmithing(0, NtmItems.MOLD_NUGGET.get(), new ItemStack(Items.GOLD_NUGGET), MaterialShapes.NUGGET, 1);
        addMoldSmithing(1, NtmItems.MOLD_BILLET.get(), new ItemStack(NtmItems.BILLET_URANIUM.get()), MaterialShapes.BILLET, 1);
        addMoldSmithing(3, NtmItems.MOLD_PLATE.get(), new ItemStack(NtmItems.PLATE_IRON.get()), MaterialShapes.PLATE, 1);
        addMoldSmithing(13, NtmItems.MOLD_PLATES_CAST.get(), MetaHelper.newStack(NtmItems.PLATE_CAST.get(), 3, CastPlateItem.Type.IRON.ordinal()), MaterialShapes.CASTPLATE, 3);
        addMoldSmithing(4, NtmItems.MOLD_WIRE.get(), new ItemStack(NtmItems.WIRE_COPPER.get()), MaterialShapes.WIRE, 1);
        SMITHING_RECIPES.add(new AnvilSmithingMoldRecipe(6, new ItemStack(NtmItems.MOLD_BLADES.get()),
                List.of(new ItemStack(NtmItems.BLADES_STEEL.get())),
                List.of(new ItemStack(NtmItems.BLADES_STEEL.get()), new ItemStack(NtmItems.BLADES_TITANIUM.get()))));
        SMITHING_RECIPES.add(new AnvilSmithingMoldRecipe(7, new ItemStack(NtmItems.MOLD_STAMP.get()),
                List.of(new ItemStack(NtmItems.STAMP_IRON_FLAT.get())),
                List.of(new ItemStack(NtmItems.STAMP_STONE_FLAT.get()), new ItemStack(NtmItems.STAMP_IRON_FLAT.get()),
                        new ItemStack(NtmItems.STAMP_STEEL_FLAT.get()), new ItemStack(NtmItems.STAMP_TITANIUM_FLAT.get()),
                        new ItemStack(NtmItems.STAMP_OBSIDIAN_FLAT.get()))));
        addMoldSmithing(8, NtmItems.MOLD_SHELL.get(), new ItemStack(NtmItems.SHELL_STEEL.get()), MaterialShapes.SHELL, 1);
        addMoldSmithing(9, NtmItems.MOLD_PIPE.get(), new ItemStack(NtmItems.PIPE_STEEL.get()), MaterialShapes.PIPE, 1);
        addMoldSmithing(10, NtmItems.MOLD_INGOTS.get(), new ItemStack(Items.IRON_INGOT, 9), MaterialShapes.INGOT, 9);
        addMoldSmithing(11, NtmItems.MOLD_PLATES.get(), new ItemStack(NtmItems.PLATE_IRON.get(), 9), MaterialShapes.PLATE, 9);
        addMoldSmithing(12, NtmItems.MOLD_BLOCK.get(), new ItemStack(Items.IRON_BLOCK), MaterialShapes.BLOCK, 1);
        addMoldSmithing(20, NtmItems.MOLD_WIRE_DENSE.get(), MetaHelper.newStack(NtmItems.WIRE_DENSE.get(), 1, WireDenseItem.Type.RED_COPPER.meta), MaterialShapes.DENSEWIRE, 1);
        addMoldSmithing(21, NtmItems.MOLD_WIRES_DENSE.get(), MetaHelper.newStack(NtmItems.WIRE_DENSE.get(), 9, WireDenseItem.Type.RED_COPPER.meta), MaterialShapes.DENSEWIRE, 9);
    }

    private static void addMoldSmithing(int moldId, ItemLike mold, ItemStack demo, MaterialShapes shape, int count) {
        SMITHING_RECIPES.add(new AnvilSmithingMoldRecipe(moldId, new ItemStack(mold), List.of(demo), shape, count));
    }

    private static void addUpgrade(NTMAnvilBlock.Variant input, NTMAnvilBlock.Variant output, ItemLike ingredient, int amount) {
        ItemStack result = new ItemStack(NtmBlocks.ANVIL.asItem());
        MetaHelper.setMeta(result, output.ordinal());

        SMITHING_RECIPES.add(new AnvilSmithingRecipe(
                1,
                result,
                new ComparableStack(NtmBlocks.ANVIL.asItem(), 1, input.ordinal()),
                new ComparableStack(ingredient.asItem(), amount)
        ));
    }

    private static void registerConstruction() {
        if(!CONSTRUCTION_RECIPES.isEmpty()) {
            return;
        }

        addAnvilRecipe(Items.IRON_INGOT, 1, NtmItems.PLATE_IRON.get(), 1,3);
        addAnvilRecipe(Items.GOLD_INGOT, 1,NtmItems.PLATE_GOLD.get(), 1,3);
        addAnvilRecipe(Items.COPPER_INGOT, 1,NtmItems.PLATE_COPPER.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_TITANIUM.get(), 1, NtmItems.PLATE_TITANIUM.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_ALUMINIUM.get(), 1,NtmItems.PLATE_ALUMINIUM.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_STEEL.get(), 1,NtmItems.PLATE_STEEL.get(), 1, 3);
        addAnvilRecipe(NtmItems.INGOT_LEAD.get(), 1,NtmItems.PLATE_LEAD.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_GUNMETAL.get(), 1,NtmItems.PLATE_GUNMETAL.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_WEAPON_STEEL.get(), 1,NtmItems.PLATE_WEAPON_STEEL.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_SATURNITE.get(), 1,NtmItems.PLATE_SATURNITE.get(), 1, 3);
        addAnvilRecipe(NtmItems.INGOT_DURA_STEEL.get(), 1,NtmItems.PLATE_DURA_STEEL.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_SCHRABIDIUM.get(), 1,NtmItems.PLATE_SCHRABIDIUM.get(), 1,3);
        addAnvilRecipe(NtmItems.INGOT_COMBINE_STEEL.get(), 1,NtmItems.PLATE_COMBINE_STEEL.get(), 1, 3);
        addAnvilRecipe(Items.GOLD_INGOT, 1,NtmItems.WIRE_GOLD.get(), 8, 4);
        addAnvilRecipe(Items.COPPER_INGOT, 1,NtmItems.WIRE_COPPER.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_ALUMINIUM.get(), 1,NtmItems.WIRE_ALUMINIUM.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_ZIRCONIUM.get(), 1,NtmItems.WIRE_ZIRCONIUM.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_LEAD.get(), 1,NtmItems.WIRE_LEAD.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_TUNGSTEN.get(), 1,NtmItems.WIRE_TUNGSTEN.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_SCHRABIDIUM.get(), 1,NtmItems.WIRE_SCHRABIDIUM.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_STEEL.get(), 1,NtmItems.WIRE_STEEL.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_MAGNETIZED_TUNGSTEN.get(), 1,NtmItems.WIRE_MAGNETIZED_TUNGSTEN.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_GRAPHITE.get(), 1,NtmItems.WIRE_CARBON.get(), 8, 4);
        addAnvilRecipe(NtmItems.INGOT_RED_COPPER.get(), 1,NtmItems.WIRE_RED_COPPER.get(), 8, 4);
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_STEEL.get(), 8),
                        new ComparableStack(NtmItems.PLATE_COPPER.get(), 4),
                        new ComparableStack(NtmItems.MOTOR.get(), 2),
                        new ComparableStack(NtmItems.CIRCUIT_VACUUM_TUBE.get(), 4)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_ASSEMBLY_MACHINE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.STONE_BRICKS, 4),
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 32),
                        new ComparableStack(NtmItems.PLATE_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_BLAST_FURNACE.asItem()))
        ).setTier(1).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.STONE_BRICKS, 8),
                        new ComparableStack(Items.BRICK, 16),
                        NtmItems.castPlateIngredient(CastPlateItem.Type.COPPER, 2),
                        new RecipesCommon.TagStack(ItemTags.LOGS, 16),
                },
                new AnvilOutput(new ItemStack(NtmBlocks.FURNACE_COMBINATION.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.STONE_BRICKS, 8),
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 16),
                        new ComparableStack(Items.IRON_INGOT, 4),
                        new ComparableStack(NtmItems.PLATE_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_ROTARY_FURNACE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.CIRCUIT_VACUUM_TUBE.get(), 2),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 4),
                        NtmItems.castPlateIngredient(CastPlateItem.Type.STEEL, 2),
                        new ComparableStack(NtmItems.BOLT.get(), 4, BoltItem.Type.TUNGSTEN.meta)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_SOLDERING_STATION.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_DESH.get(), 4),
                        new ComparableStack(NtmItems.INGOT_DURA_STEEL.get(), 1),
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "powders_plastic")), 2),
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_DESH.asItem(), 4))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.NUGGET_BISMUTH.get(), 2),
                        new ComparableStack(NtmItems.BILLET_U238.get(), 2),
                        new ComparableStack(NtmItems.POWDER_NIOBIUM.get(), 1),
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_BISMUTH.asItem(), 1))
        ).setTier(4).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.PLATE_TITANIUM.get(), 2),
                        new ComparableStack(NtmItems.INGOT_STEEL.get(), 1),
                        new ComparableStack(NtmItems.BOLT.get(), 4, BoltItem.Type.STEEL.meta)
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_ARMOR_TITANIUM.asItem(), 1))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.PLATE_IRON.get(), 6),
                        new ComparableStack(NtmItems.INGOT_NIOBIUM.get(), 1),
                        new ComparableStack(NtmItems.PLATE_ARMOR_TITANIUM.get(), 1),
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_ARMOR_AJR.asItem(), 2))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.PLATE_DURA_STEEL.get(), 4),
                        new ComparableStack(NtmItems.WIRE_TUNGSTEN.get(), 8),
                        new ComparableStack(NtmItems.PLATE_ARMOR_TITANIUM.get(), 1),
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_ARMOR_HEV.asItem(), 1))
        ).setTier(4).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        NtmItems.castPlateIngredient(CastPlateItem.Type.STEEL, 4),
                        new ComparableStack(NtmItems.INGOT_TUNGSTEN.get(), 8),
                        new ComparableStack(NtmItems.ARC_ELECTRODE_GRAPHITE.get(), 2),
                        new ComparableStack(NtmBlocks.TRANSFORMER.get(), 1),
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_ARC_WELDER.asItem(), 1))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.NEUTRON_REFLECTOR.get(), 4),
                        new ComparableStack(NtmItems.INGOT_STARMETAL.get(), 1),
                        new ComparableStack(NtmItems.WIRE_MAGNETIZED_TUNGSTEN.get(), 8),
                },
                new AnvilOutput(new ItemStack(NtmItems.PLATE_ARMOR_LUNAR.asItem(), 1))
        ).setTier(4).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 1),
                        new ComparableStack(NtmItems.PLATE_IRON.get(), 2),
                        NtmItems.castPlateIngredient(CastPlateItem.Type.STEEL, 2),
                        NtmItems.castPlateIngredient(CastPlateItem.Type.DURA_STEEL, 1),
                },
                new AnvilOutput(new ItemStack(NtmItems.MOTOR.asItem(), 2))

        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));
        addAnvilRecipe(NtmItems.PLATE_TITANIUM.get(), 4, NtmItems.SHELL_TITANIUM.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_ALUMINIUM.get(), 4, NtmItems.SHELL_ALUMINIUM.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_COPPER.get(), 4, NtmItems.SHELL_COPPER.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_STEEL.get(), 4, NtmItems.SHELL_STEEL.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_WEAPON_STEEL.get(), 4, NtmItems.SHELL_WEAPON_STEEL.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_SATURNITE.get(), 4, NtmItems.SHELL_SATURNITE.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_IRON.get(), 3, NtmItems.PIPE_IRON.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_COPPER.get(), 3, NtmItems.PIPE_COPPER.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_ALUMINIUM.get(), 3, NtmItems.PIPE_ALUMINIUM.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_LEAD.get(), 3, NtmItems.PIPE_LEAD.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_STEEL.get(), 3, NtmItems.PIPE_STEEL.get(), 1, 1);
        addAnvilRecipe(NtmItems.PLATE_DURA_STEEL.get(), 3, NtmItems.PIPE_DURA_STEEL.get(), 1, 1);
        addAnvilRecipe(NtmItems.INGOT_RUBBER.get(), 3, NtmItems.PIPE_RUBBER.get(), 1, 1);
        addAnvilRecipe(NtmItems.COIL_COPPER.get(), 2, NtmItems.COIL_COPPER_RING.get(), 1, 1);
        addAnvilRecipe(NtmItems.COIL_GOLD.get(), 2, NtmItems.COIL_GOLD_RING.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_STONE_FLAT.get(), 1, NtmItems.STAMP_STONE_PLATE.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_IRON_FLAT.get(), 1, NtmItems.STAMP_IRON_PLATE.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_TITANIUM_FLAT.get(), 1, NtmItems.STAMP_TITANIUM_PLATE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_STEEL_FLAT.get(), 1, NtmItems.STAMP_STEEL_PLATE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_OBSIDIAN_FLAT.get(), 1, NtmItems.STAMP_OBSIDIAN_PLATE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_DESH_FLAT.get(), 1, NtmItems.STAMP_DESH_PLATE.get(), 1, 3);
        addAnvilRecipe(NtmItems.STAMP_STONE_FLAT.get(), 1, NtmItems.STAMP_STONE_WIRE.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_IRON_FLAT.get(), 1, NtmItems.STAMP_IRON_WIRE.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_TITANIUM_FLAT.get(), 1, NtmItems.STAMP_TITANIUM_WIRE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_STEEL_FLAT.get(), 1, NtmItems.STAMP_STEEL_WIRE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_OBSIDIAN_FLAT.get(), 1, NtmItems.STAMP_OBSIDIAN_WIRE.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_DESH_FLAT.get(), 1, NtmItems.STAMP_DESH_WIRE.get(), 1, 3);
        addAnvilRecipe(NtmItems.STAMP_STONE_FLAT.get(), 1, NtmItems.STAMP_STONE_CIRCUIT.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_IRON_FLAT.get(), 1, NtmItems.STAMP_IRON_CIRCUIT.get(), 1, 1);
        addAnvilRecipe(NtmItems.STAMP_TITANIUM_FLAT.get(), 1, NtmItems.STAMP_TITANIUM_CIRCUIT.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_STEEL_FLAT.get(), 1, NtmItems.STAMP_STEEL_CIRCUIT.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_OBSIDIAN_FLAT.get(), 1, NtmItems.STAMP_OBSIDIAN_CIRCUIT.get(), 1, 2);
        addAnvilRecipe(NtmItems.STAMP_DESH_FLAT.get(), 1, NtmItems.STAMP_DESH_CIRCUIT.get(), 1, 3);


        addRecycleRecipe(NtmBlocks.DECO_ALUMINIUM.get(), NtmItems.INGOT_ALUMINIUM.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_BERYLLIUM.get(), NtmItems.INGOT_BERYLLIUM.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_LEAD.get(), NtmItems.INGOT_LEAD.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_RED_COPPER.get(), NtmItems.INGOT_RED_COPPER.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_STEEL.get(), NtmItems.INGOT_STEEL.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_RUSTY_STEEL.get(), NtmItems.INGOT_STEEL.get(), 8, 1);
        addRecycleRecipe(NtmBlocks.DECO_TITANIUM.get(), NtmItems.INGOT_TITANIUM.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_TUNGSTEN.get(), NtmItems.INGOT_TUNGSTEN.get(), 4, 1);
        addRecycleRecipe(NtmBlocks.DECO_ASBESTOS.get(), NtmItems.INGOT_ASBESTOS.get(), 4, 1);

        // Normal upstream motor route; retain the existing cast-plate alternative and list indices.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.PLATE_IRON.get(), 2),
                        new ComparableStack(NtmItems.COIL_COPPER.get()),
                        new ComparableStack(NtmItems.COIL_COPPER_RING.get())
                },
                new AnvilOutput(new ItemStack(NtmItems.MOTOR.get(), 2))
        ).setTier(1).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.FURNACE),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8),
                        new ComparableStack(Items.COPPER_INGOT, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_FIREBOX.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.FURNACE),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_FIREBOX.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 20),
                        new ComparableStack(Items.COPPER_INGOT, 8),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_CRUCIBLE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 20),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_CRUCIBLE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.PLANKS, 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 6),
                        new ComparableStack(Items.COPPER_INGOT, 8),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 4),
                        new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 0)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_STIRLING.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.PLANKS, 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 6),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 4),
                        new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 0)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_STIRLING.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 16),
                        new ComparableStack(NtmItems.INGOT_BERYLLIUM.get(), 6),
                        new ComparableStack(Items.COPPER_INGOT, 4),
                        new ComparableStack(NtmItems.COIL_GOLD.get(), 8),
                        new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 1)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_STIRLING_STEEL.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 16),
                        new ComparableStack(NtmItems.INGOT_BERYLLIUM.get(), 6),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 4),
                        new ComparableStack(NtmItems.COIL_GOLD.get(), 8),
                        new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 1)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_STIRLING_STEEL.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        // ComparableStack(Item, int) is a meta wildcard. The explicit meta 0 keeps the gearless engine (meta 1)
        // out of the with-gear disassembly and limits gear recycling to the plain gear. Outputs stay plain stacks.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.MACHINE_STIRLING.asItem(), 1, 0),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_STEEL.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 8)),
                        new AnvilOutput(new ItemStack(NtmItems.COIL_COPPER.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.GEAR_LARGE.get(), 1))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.MACHINE_STIRLING.asItem(), 1, 1),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_STEEL.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 8)),
                        new AnvilOutput(new ItemStack(NtmItems.COIL_COPPER.get(), 4))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        // Steel engine and steel gear recycling, interleaved with the normal engine's rows as in the original.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.MACHINE_STIRLING_STEEL.asItem(), 1, 0),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_STEEL.get(), 16)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_BERYLLIUM.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.COIL_GOLD.get(), 8)),
                        new AnvilOutput(MetaHelper.newStack(NtmItems.GEAR_LARGE.get(), 1, 1))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 1),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_STEEL.get(), 8)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_TITANIUM.get(), 1))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 0),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_IRON.get(), 8)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 1))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.MACHINE_STIRLING_STEEL.asItem(), 1, 1),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_STEEL.get(), 16)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_BERYLLIUM.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.COIL_GOLD.get(), 8))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        // Steel ingots by item: NEO has no steel ingot tag. The original has no recycling entry for the boiler.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_STEEL.get(), 4),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_COPPER, 16),
                        new ComparableStack(NtmItems.PLATE_POLYMER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEAT_BOILER.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        // The original's ComparableStack(gear_large, 1) means meta 0; NEO's two-argument form is a wildcard. No recycling entry.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmBlocks.REINFORCED_STONE.asItem(), 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 12),
                        new ComparableStack(NtmItems.SHELL_STEEL.get(), 2),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 4),
                        new ComparableStack(NtmItems.GEAR_LARGE.get(), 1, 0)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_STEAM_ENGINE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        // Deuterium extractor and tower, original AnvilRecipes.java:466-484 at 9889c8e8f (:452-470 at a6d198175); no recycling entries.
        // STEEL.shell() and STEEL.pipe() are the steel shell and pipe, CU.plateCast() the copper cast plate, BASIC the integrated circuit
        // board. The original's Fluids.SOURGAS.getDict(1_000) is any registered container holding 1,000 mB of sour gas.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.SULFUR.get(), 12),
                        new ComparableStack(NtmItems.SHELL_STEEL.get(), 4),
                        NtmItems.castPlateIngredient(CastPlateItem.Type.COPPER, 6),
                        new ComparableStack(NtmItems.CIRCUIT_INTEGRATED_BOARD.get(), 2)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.DEUTERIUM_FILTER.get(), 2),
                        new ComparableStack(NtmItems.SHELL_STEEL.get(), 5),
                        new ComparableStack(NtmItems.PIPE_STEEL.get(), 12),
                        new ComparableStack(NtmBlocks.CONCRETE_ASBESTOS.asItem(), 8),
                        new ComparableStack(NtmBlocks.STEEL_SCAFFOLD.asItem(), 16),
                        new FluidContainerStack(Fluids.SOURGAS, 1_000, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_DEUTERIUM_TOWER.asItem()))
        ).setTier(4).setOverlay(OverlayType.CONSTRUCTION));

        // Large pylon and substation, original AnvilRecipes.java:486-502; no recycling entries
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "any_concrete")), 2),
                        new ComparableStack(NtmBlocks.STEEL_SCAFFOLD.asItem(), 8),
                        new ComparableStack(NtmItems.PLATE_POLYMER.get(), 8),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 4)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.RED_PYLON_LARGE.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "any_concrete")), 8),
                        new ComparableStack(NtmItems.INGOT_STEEL.get(), 8),
                        new ComparableStack(NtmItems.PLATE_POLYMER.get(), 12),
                        new ComparableStack(NtmItems.COIL_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.SUBSTATION.asItem(), 2))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        // Heating oven, original AnvilRecipes.java:269-274 and :672-678: one construction entry per copper ingot item,
        // as for the firebox, and the original's disassembly into firebricks and copper.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 4),
                        new ComparableStack(Items.COPPER_INGOT, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_OVEN.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_FIREBRICK.get(), 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 4),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_OVEN.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.HEATER_OVEN.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_FIREBRICK.get(), 16)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_COPPER.get(), 8))
                }
        ).setTier(2).setOverlay(OverlayType.RECYCLING));

        // Fluid burner, original AnvilRecipes.java:283-289: one entry per copper ingot item, as for the firebox.
        // Titanium ingots by item: NEO has no titanium ingot tag. The original has no recycling entry.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.TANK_STEEL.get(), 4),
                        new ComparableStack(NtmItems.PIPE_STEEL.get(), 3),
                        new ComparableStack(NtmItems.INGOT_TITANIUM.get(), 12),
                        new ComparableStack(Items.COPPER_INGOT, 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_OILBURNER.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.TANK_STEEL.get(), 4),
                        new ComparableStack(NtmItems.PIPE_STEEL.get(), 3),
                        new ComparableStack(NtmItems.INGOT_TITANIUM.get(), 12),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_OILBURNER.asItem()))
        ).setTier(2).setOverlay(OverlayType.CONSTRUCTION));

        // Industrial boiler, original AnvilRecipes.java:399-404: one entry per copper ingot item, as for the firebox.
        // Any plastic ingot through ntm:ingots_plastic (the original's ANY_PLASTIC.ingot()). No recycling entry.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        NtmItems.castPlateIngredient(CastPlateItem.Type.STEEL, 8),
                        new ComparableStack(Items.COPPER_INGOT, 8),
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "ingots_plastic")), 4)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_INDUSTRIAL_BOILER.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        NtmItems.castPlateIngredient(CastPlateItem.Type.STEEL, 8),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8),
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "ingots_plastic")), 4)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.MACHINE_INDUSTRIAL_BOILER.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        // Electric groundwater pump, original AnvilRecipes.java:253-260.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(Blocks.STONE_BRICKS, 8),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 16),
                        new ComparableStack(NtmItems.PIPE_LEAD.get(), 4),
                        new ComparableStack(NtmItems.MOTOR.get(), 2),
                        new ComparableStack(NtmItems.CIRCUIT_VACUUM_TUBE.get(), 4)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.PUMP_ELECTRIC.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        // Desh motor, original AnvilRecipes.java:215-217; the dense wire is limited to gold as GOLD.wireDense().
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.MOTOR.get()),
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "ingots_plastic")), 2),
                        new ComparableStack(NtmItems.INGOT_DESH.get(), 2),
                        new ComparableStack(NtmItems.WIRE_DENSE.get(), 1, WireDenseItem.Type.GOLD.meta)
                },
                new AnvilOutput(new ItemStack(NtmItems.MOTOR_DESH.get(), 1))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        // Electric heater, original AnvilRecipes.java:291-298: one entry per copper ingot item; STEEL.plate() is the plate tag.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "ingots_plastic")), 4),
                        new ComparableStack(Items.COPPER_INGOT, 8),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8),
                        new ComparableStack(NtmItems.COIL_TUNGSTEN.get(), 8),
                        new ComparableStack(NtmItems.CIRCUIT_INTEGRATED_BOARD.get(), 1)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_ELECTRIC.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new RecipesCommon.TagStack(ItemTags.create(ResourceLocation.fromNamespaceAndPath("ntm", "ingots_plastic")), 4),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 8),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 8),
                        new ComparableStack(NtmItems.COIL_TUNGSTEN.get(), 8),
                        new ComparableStack(NtmItems.CIRCUIT_INTEGRATED_BOARD.get(), 1)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_ELECTRIC.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        // Heat exchanging heater, original AnvilRecipes.java:300-306. RUBBER.ingot() excludes biorubber, so the exact ingot is used, not ntm:any_rubbers.
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_RUBBER.get(), 4),
                        new ComparableStack(Items.COPPER_INGOT, 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 16),
                        new ComparableStack(NtmItems.PIPE_STEEL.get(), 3)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_HEATEX.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new AStack[] {
                        new ComparableStack(NtmItems.INGOT_RUBBER.get(), 4),
                        new ComparableStack(NtmItems.INGOT_COPPER.get(), 16),
                        new RecipesCommon.TagStack(NtmTags.Items.PLATES_STEEL, 16),
                        new ComparableStack(NtmItems.PIPE_STEEL.get(), 3)
                },
                new AnvilOutput(new ItemStack(NtmBlocks.HEATER_HEATEX.asItem()))
        ).setTier(3).setOverlay(OverlayType.CONSTRUCTION));

        registerRBMKRecycling();
    }

    /**
     * Tier-4 RBMK column recycling, original AnvilRecipes.java:879-973 with :938-973 in the default !enable528 branch (Goal 27B; the
     * tier-4 anvil needs ferrouranium ingots, which no mold casts before Goal 27D). Registered regardless of ENABLE_528, like the NEO
     * crafting recipes of these columns. Not ported: the two ReaSim rows (:913-924, ReaSim columns are deferred) and
     * reactor_research (:963-973, @Deprecated). Upstream's 1:many constructor picks the RECYCLING overlay; all outputs are certain.
     * NEO names: the ADVANCED circuit is circuit_military_grade_board (as in the rbmk_control_auto crafting recipe), STEEL/COPPER
     * shell and pipe metadata items are shell_steel, shell_copper and pipe_copper.
     */
    private static void registerRBMKRecycling() {
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_MODERATOR.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.BLOCK_GRAPHITE.get(), 4))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_ABSORBER.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_BORON.get(), 8))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_REFLECTOR.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.NEUTRON_REFLECTOR.get(), 8))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_CONTROL.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_ABSORBER.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.INGOT_GRAPHITE.get(), 2)),
                        new AnvilOutput(new ItemStack(NtmItems.MOTOR.get(), 2))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_CONTROL_MOD.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_CONTROL.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.BLOCK_GRAPHITE.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.NUGGET_BISMUTH.get(), 4))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_CONTROL_AUTO.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_CONTROL.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.CIRCUIT_MILITARY_GRADE_BOARD.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.CRT_DISPLAY.get(), 1))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_OUTGASSER.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.STEEL_GRATE.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.TANK_STEEL.get(), 1)),
                        new AnvilOutput(new ItemStack(Blocks.HOPPER, 1))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_STORAGE.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.CRATE_STEEL.get(), 2))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_ROD.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.SHELL_STEEL.get(), 2))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_ROD_MOD.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_ROD.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.BLOCK_GRAPHITE.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.NUGGET_BISMUTH.get(), 4))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_BOILER.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmItems.PIPE_COPPER.get(), 6)),
                        new AnvilOutput(new ItemStack(NtmItems.SHELL_COPPER.get(), 2))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(NtmBlocks.RBMK_COOLER.get()),
                new AnvilOutput[] {
                        new AnvilOutput(new ItemStack(NtmBlocks.RBMK_BLANK.get(), 1)),
                        new AnvilOutput(new ItemStack(NtmBlocks.STEEL_GRATE.get(), 4)),
                        new AnvilOutput(new ItemStack(NtmItems.PLATE_POLYMER.get(), 4))
                }
        ).setTier(4).setOverlay(OverlayType.RECYCLING));
    }

    private static void addAnvilRecipe(ItemLike input, int inputCount, ItemLike output, int outputCount, int tier) {
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(input.asItem(), inputCount),
                new AnvilOutput(new ItemStack(output.asItem(), outputCount))
        ).setTier(tier).setOverlay(OverlayType.CONSTRUCTION));
    }

    private static void addRecycleRecipe(ItemLike inputBlock, ItemLike output, int inputCount, int tier) {
        CONSTRUCTION_RECIPES.add(new AnvilConstructionRecipe(
                new ComparableStack(inputBlock.asItem(), inputCount),
                new AnvilOutput(new ItemStack(output.asItem()))
        ).setTier(tier).setOverlay(OverlayType.RECYCLING));
    }

    public static class AnvilConstructionRecipe {
        public final List<AStack> input = new ArrayList<>();
        public final List<AnvilOutput> output = new ArrayList<>();
        public int tierLower = 0;
        public int tierUpper = -1;
        private OverlayType overlay = OverlayType.NONE;

        public AnvilConstructionRecipe(AStack input, AnvilOutput output) {
            this.input.add(input);
            this.output.add(output);
            this.setOverlay(OverlayType.SMITHING);
        }

        public AnvilConstructionRecipe(AStack[] input, AnvilOutput output) {
            Collections.addAll(this.input, input);
            this.output.add(output);
            this.setOverlay(OverlayType.CONSTRUCTION);
        }

        public AnvilConstructionRecipe(AStack input, AnvilOutput[] output) {
            this.input.add(input);
            Collections.addAll(this.output, output);
            this.setOverlay(OverlayType.RECYCLING);
        }

        public AnvilConstructionRecipe(AStack[] input, AnvilOutput[] output) {
            Collections.addAll(this.input, input);
            Collections.addAll(this.output, output);
            this.setOverlay(OverlayType.NONE);
        }

        public AnvilConstructionRecipe setTier(int tier) {
            this.tierLower = tier;
            this.tierUpper = -1;
            return this;
        }

        public AnvilConstructionRecipe setTierRange(int lower, int upper) {
            this.tierLower = lower;
            this.tierUpper = upper;
            return this;
        }

        public boolean isTierValid(int tier) {
            if(this.tierUpper == -1) {
                return tier >= this.tierLower;
            }
            return tier >= this.tierLower && tier <= this.tierUpper;
        }

        public AnvilConstructionRecipe setOverlay(OverlayType overlay) {
            this.overlay = overlay;
            return this;
        }

        public OverlayType getOverlay() {
            return this.overlay;
        }

        public ItemStack getDisplay() {
            return switch(this.overlay) {
                case RECYCLING -> this.getFirstComparableInput();
                default -> this.output.getFirst().stack.copy();
            };
        }

        public boolean matchesSearch(String search) {
            String needle = search.toLowerCase(Locale.US);
            for(String term : this.searchTerms()) {
                if(term.contains(needle)) {
                    return true;
                }
            }
            return false;
        }

        public List<String> searchTerms() {
            List<String> terms = new ArrayList<>();
            for(AStack stack : this.input) {
                for(ItemStack itemStack : stack.extractForJEI()) {
                    terms.add(itemStack.getHoverName().getString().toLowerCase(Locale.US));
                }
            }
            for(AnvilOutput stack : this.output) {
                terms.add(stack.stack.getHoverName().getString().toLowerCase(Locale.US));
            }
            terms.add(Integer.toString(this.tierLower));
            terms.add(Integer.toString(this.tierUpper));
            terms.add(this.overlay.name().toLowerCase(Locale.US));
            return terms;
        }

        private ItemStack getFirstComparableInput() {
            for(AStack stack : this.input) {
                if(stack instanceof ComparableStack comparable) {
                    return comparable.toStack();
                }
            }
            return this.output.getFirst().stack.copy();
        }
    }

    public static class AnvilOutput {
        public final ItemStack stack;
        public final float chance;

        public AnvilOutput(ItemStack stack) {
            this(stack, 1F);
        }

        public AnvilOutput(ItemStack stack, float chance) {
            this.stack = stack;
            this.chance = chance;
        }
    }

    public enum OverlayType {
        NONE,
        CONSTRUCTION,
        RECYCLING,
        SMITHING
    }
}
