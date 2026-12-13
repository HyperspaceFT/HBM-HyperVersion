package com.hbm.blocks;

import com.hbm.blocks.network.ConveyorBlock;
import com.hbm.blocks.network.ConveyorChuteBlock;
import com.hbm.blocks.network.ConveyorLiftBlock;
import com.hbm.items.tools.ConveyorWandItem.ConveyorType;
import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blocks.bomb.*;
import com.hbm.blocks.fluids.RadLiquidBlock;
import com.hbm.blocks.fluids.VolcanicLiquidBlock;
import com.hbm.blocks.gas.*;
import com.hbm.blocks.generic.*;
import com.hbm.blocks.machine.*;
import com.hbm.blocks.machine.heater.*;
import com.hbm.blocks.machine.rbmk.*;
import com.hbm.blocks.network.*;
import com.hbm.fluids.NtmFluids;
import com.hbm.items.NtmItems;
import com.hbm.items.block.BlastInfoBlockItem;
import com.hbm.items.block.BlockItemBase;
import com.hbm.items.block.LoreBlockItem;
import com.hbm.main.NuclearTechMod;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class NtmBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearTechMod.MODID);

    // Ores
    public static final DeferredBlock<Block> ORE_OIL = register("ore_oil", () -> new OilOreBlock(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_OIL_EMPTY = register("ore_oil_empty", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_OIL_SAND = register("ore_oil_sand", () -> new ColoredFallingBlock(new ColorRGBA(-12962512), BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(0.6F).sound(SoundType.SAND).mapColor(MapColor.SAND)));
    public static final DeferredBlock<Block> ORE_BEDROCK_OIL = registerBlastInfoBlock("ore_bedrock_oil", () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(-1.0F, 600000.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_URANIUM = register("ore_uranium", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_URANIUM_DEEPSLATE = register("ore_uranium_deepslate", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_URANIUM_SCORCHED = register("ore_uranium_scorched", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_BERYLLIUM = register("ore_beryllium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_BERYLLIUM_DEEPSLATE = register("ore_beryllium_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(9.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_TUNGSTEN = register("ore_tungsten", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_TUNGSTEN_DEEPSLATE = register("ore_tungsten_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_TITANIUM = register("ore_titanium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6F).requiresCorrectToolForDrops().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> ORE_TITANIUM_DEEPSLATE = register("ore_titanium_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> ORE_LEAD = register("ore_lead", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_LEAD_DEEPSLATE = register("ore_lead_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_ALUMINIUM = register("ore_aluminium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_ALUMINIUM_DEEPSLATE = register("ore_aluminium_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_ASBESTOS = register("ore_asbestos", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_ASBESTOS_DEEPSLATE = register("ore_asbestos_deepslate", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(9.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_THORIUM = register("ore_thorium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_THORIUM_DEEPSLATE = register("ore_thorium_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NITER = register("ore_niter", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NITER_DEEPSLATE = register("ore_niter_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_COBALT = register("ore_cobalt", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_COBALT_DEEPSLATE = register("ore_cobalt_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_CINNABAR = register("ore_cinnabar", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_CINNABAR_DEEPSLATE = register("ore_cinnabar_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_FLUORITE = register("ore_fluorite", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_FLUORITE_DEEPSLATE = register("ore_fluorite_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_METEOR_IRON = register("ore_meteor_iron", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> ORE_METEOR_COBALT = register("ore_meteor_cobalt", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> ORE_METEOR_COPPER = register("ore_meteor_copper", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> ORE_METEOR_ALUMINIUM = register("ore_meteor_aluminium", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> ORE_METEOR_RARE = register("ore_meteor_rare", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> ORE_RARE = register("ore_rare", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_RARE_DEEPSLATE = register("ore_rare_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_SULFUR = register("ore_sulfur", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_SULFUR_DEEPSLATE = register("ore_sulfur_deepslate", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F).explosionResistance(6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_LIGNITE = register("ore_lignite", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F, 9.0F).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> ORE_SCHRABIDIUM = register("ore_schrabidium", () -> new RadiatingOreBlock(0.1F, BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F).explosionResistance(360.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_NETHER_URANIUM = register("ore_nether_uranium", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_URANIUM_SCORCHED = register("ore_nether_uranium_scorched", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_PLUTONIUM = register("ore_nether_plutonium", () -> new Block(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_SCHRABIDIUM = register("ore_nether_schrabidium", () -> new Block(BlockBehaviour.Properties.of().strength(15.0F).explosionResistance(360.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_TUNGSTEN = register("ore_nether_tungsten", () -> new Block(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_SULFUR = register("ore_nether_sulfur", () -> new Block(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_FIRE = register("ore_nether_fire", () -> new Block(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ORE_NETHER_COBALT = register("ore_nether_cobalt", () -> new Block(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
    // Original ModBlocks.java:1258-1259: BlockNetherCoal(rock, no random tick, onBreak) with light 10/15, BlockSmolder with light 15
    public static final DeferredBlock<Block> ORE_NETHER_COAL = register("ore_nether_coal", () -> new NetherCoalBlock(false, true, BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops().lightLevel(state -> 10)));
    public static final DeferredBlock<Block> ORE_NETHER_SMOLDERING = register("ore_nether_smoldering", () -> new SmolderBlock(BlockBehaviour.Properties.of().strength(0.4F).explosionResistance(6.0F).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops().lightLevel(state -> 15)));
    public static final DeferredBlock<Block> ORE_TIKITE = register("ore_tikite", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    // Original ModBlocks ore_coltan: hardness 15, setResistance 10 (effective 6), rock material, so any pickaxe
    public static final DeferredBlock<Block> ORE_COLTAN = register("ore_coltan", () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_URANIUM = register("ore_gneiss_uranium", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_URANIUM_SCORCHED = register("ore_gneiss_uranium_scorched", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_SCHRABIDIUM = register("ore_gneiss_schrabidium", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> STONE_GNEISS = register("stone_gneiss", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_IRON = register("ore_gneiss_iron", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_GOLD = register("ore_gneiss_gold", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_COPPER = register("ore_gneiss_copper", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_ASBESTOS = register("ore_gneiss_asbestos", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_LITHIUM = register("ore_gneiss_lithium", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_RARE = register("ore_gneiss_rare", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_GNEISS_GAS = register("ore_gneiss_gas", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(1.5F).explosionResistance(6.0F).sound(SoundType.STONE)));

    //Resource stones
    public static final DeferredBlock<Block> RESOURCE_LIMESTONE = register("resource_limestone", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));
    public static final DeferredBlock<Block> RESOURCE_BAUXITE = register("resource_bauxite", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));
    public static final DeferredBlock<Block> RESOURCE_HEMATITE = register("resource_hematite", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));
    public static final DeferredBlock<Block> RESOURCE_MALACHITE = register("resource_malachite", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));
    public static final DeferredBlock<Block> RESOURCE_CHRYSOTILE = register("resource_chrysotile", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));
    public static final DeferredBlock<Block> RESOURCE_SULFUROUS_STONE = register("resource_sulfurous_stone", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(6.0F).sound(SoundType.NETHERRACK)));

    // Depth rock and its ores: original BlockDepth / BlockDepthOre, unbreakable with setResistance 10 (effective 6)
    public static final DeferredBlock<Block> STONE_DEPTH = register("stone_depth", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> STONE_DEPTH_NETHER = register("stone_depth_nether", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_DEPTH_CINNABAR = register("ore_depth_cinnabar", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_DEPTH_ZIRCONIUM = register("ore_depth_zirconium", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_DEPTH_BORAX = register("ore_depth_borax", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_DEPTH_NETHER_NEODYMIUM = register("ore_depth_nether_neodymium", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_DEPTH_IRON = register("cluster_depth_iron", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_DEPTH_TITANIUM = register("cluster_depth_titanium", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_DEPTH_TUNGSTEN = register("cluster_depth_tungsten", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> ORE_ALEXANDRITE = register("ore_alexandrite", () -> new DepthBlock(BlockBehaviour.Properties.of().strength(-1.0F).explosionResistance(6.0F).sound(SoundType.STONE)));

    // Ore clusters: original BlockCluster
    public static final DeferredBlock<Block> CLUSTER_IRON = register("cluster_iron", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_TITANIUM = register("cluster_titanium", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_ALUMINIUM = register("cluster_aluminium", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> CLUSTER_COPPER = register("cluster_copper", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5.0F).explosionResistance(9.0F).sound(SoundType.STONE)));

    // Basalt ores
    public static final DeferredBlock<Block> ORE_BASALT = registerNew("ore_basalt", () -> new OreBasaltBlock(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(5F, 6.0F).sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));

    // Stone Variants
    public static final DeferredBlock<RotatedPillarBlock> BASALT = register("basalt",          () -> new RotatedPillarBlock(BlockBehaviour.Properties.of().strength(5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> BASALT_SMOOTH =       register("basalt_smooth",   () -> new Block(BlockBehaviour.Properties.of().strength(5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> BASALT_BRICK =        register("basalt_brick",    () -> new Block(BlockBehaviour.Properties.of().strength(5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> BASALT_POLISHED =     register("basalt_polished", () -> new Block(BlockBehaviour.Properties.of().strength(5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> BASALT_TILES =        register("basalt_tiles",    () -> new Block(BlockBehaviour.Properties.of().strength(5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.BASALT).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> STONE_CRACKED =       register("stone_cracked",   () -> new ColoredFallingBlock(new ColorRGBA(-9474193), BlockBehaviour.Properties.of().strength(5.0F).requiresCorrectToolForDrops().explosionResistance(5.0F).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> DIRT_OILY =           register("dirt_oily",       () -> new ColoredFallingBlock(new ColorRGBA(-10598089), BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(0.5F).sound(SoundType.GRAVEL)));
    public static final DeferredBlock<Block> SAND_OILY =           register("sand_oily",       () -> new ColoredFallingBlock(new ColorRGBA(-3948900), BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(0.5F).sound(SoundType.SAND)));
    public static final DeferredBlock<Block> SAND_RED_OILY =       register("sand_oily_red",   () -> new ColoredFallingBlock(new ColorRGBA(-9028329), BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(0.5F).sound(SoundType.SAND)));
    public static final DeferredBlock<Block> DIRT_DEAD =           register("dirt_dead",       () -> new ColoredFallingBlock(new ColorRGBA(-9480893), BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(0.5F).sound(SoundType.GRAVEL)));
    public static final DeferredBlock<Block> OIL_SPILL =           register("oil_spill",       () -> new OilSpillBlock(BlockBehaviour.Properties.of().strength(0.1F).sound(SoundType.SLIME_BLOCK).noOcclusion().isValidSpawn(Blocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never).pushReaction(PushReaction.DESTROY).isRedstoneConductor(NtmBlocks::never)));

    // Blocks
    public static final DeferredBlock<Block> BLOCK_SCRAP = register("block_scrap", () -> new ColoredFallingBlock(new ColorRGBA(-8356741), BlockBehaviour.Properties.of().strength(2.5F, 3.0F).sound(SoundType.GRAVEL)));
    public static final DeferredBlock<Block> BLOCK_ELECTRICAL_SCRAP = register("block_electrical_scrap", () -> new ColoredFallingBlock(new ColorRGBA(0xFF7A6D66), BlockBehaviour.Properties.of().strength(2.5F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));


    public static final DeferredBlock<Block> BLOCK_ACTINIUM = register("block_actinium", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_STEEL = register("block_steel", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_ALUMINIUM = register("block_aluminium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_ASBESTOS = register("block_asbestos", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F, 9.0F).sound(SoundType.WOOL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_AUSTRALIUM = register("block_australium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_BAKELITE = register("block_bakelite", () -> new Block(BlockBehaviour.Properties.of().strength(3.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BLOCK_BERYLLIUM = register("block_beryllium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_BISMUTH = register("block_bismuth", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 54.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_BORON = register("block_boron", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_CADMIUM = register("block_cadmium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 54.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_CDALLOY = register("block_cdalloy", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 42.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_COBALT = register("block_cobalt", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_COLTAN = register("block_coltan", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_COMBINE_STEEL = register("block_combine_steel", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_COPPER = register("block_copper", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_DESH = register("block_desh", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 180.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_DINEUTRONIUM = register("block_dineutronium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 36000.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_DURA_STEEL = register("block_dura_steel", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_EUPHEMIUM = register("block_euphemium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 36000.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)), BlockItem.class, new Properties().rarity(Rarity.EPIC));
    public static final DeferredBlock<Block> BLOCK_FLUORITE = register("block_fluorite", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_FOAM = register("block_foam", () -> new Block(BlockBehaviour.Properties.of().strength(0.5F, 0.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_LANTHANIUM = register("block_lanthanium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_LEAD = register("block_lead", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_LITHIUM = register("block_lithium", () -> new LithiumBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_MAGNETIZED_TUNGSTEN = register("block_magnetized_tungsten", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 45.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_METEOR = register("block_meteor", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F, 216.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_METEOR_MOLTEN = register("block_meteor_molten", () -> new MoltenMeteorBlock(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F, 216.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).lightLevel(state -> 11).randomTicks()));
    public static final DeferredBlock<Block> BLOCK_METEOR_COBBLE = register("block_meteor_cobble", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F, 216.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_METEOR_BROKEN = register("block_meteor_broken", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F, 216.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_METEOR_TREASURE = register("block_meteor_treasure", () -> new Block(BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(15.0F, 216.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_MOX_FUEL = register("block_mox_fuel", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_NEPTUNIUM = register("block_neptunium", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 36.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_NIOBIUM = register("block_niobium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_NITER = register("block_niter", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_PLUTONIUM = register("block_plutonium", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_PLUTONIUM_FUEL = register("block_plutonium_fuel", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_POLONIUM = register("block_polonium", () -> new HotHazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_POLYMER = register("block_polymer", () -> new Block(BlockBehaviour.Properties.of().strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BLOCK_PU238 = register("block_pu238", () -> new HotHazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL).lightLevel(state -> 5)));
    public static final DeferredBlock<Block> BLOCK_PU239 = register("block_pu239", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_PU240 = register("block_pu240", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_PU_MIX = register("block_pu_mix", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_RA226 = register("block_ra226", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_RED_COPPER = register("block_red_copper", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 15.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_RED_PHOSPHORUS = register("block_red_phosphorus", () -> new ColoredFallingBlock(new ColorRGBA(0xFFC70D18), BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.SAND).mapColor(MapColor.SAND)));
    public static final DeferredBlock<Block> BLOCK_RUBBER = register("block_rubber", () -> new Block(BlockBehaviour.Properties.of().strength(3.0F, 9.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BLOCK_SATURNITE = register("block_saturnite", () -> new Block(BlockBehaviour.Properties.of().strength(1.0F, 10.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_SCHRABIDATE = register("block_schrabidate", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.SCHRAB, BlockBehaviour.Properties.of().strength(5.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)), BlockItem.class, new Properties().rarity(Rarity.RARE));
    public static final DeferredBlock<Block> BLOCK_SCHRABIDIUM = register("block_schrabidium", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.SCHRAB, BlockBehaviour.Properties.of().strength(5.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_SCHRABIDIUM_FUEL = register("block_schrabidium_fuel", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.SCHRAB, BlockBehaviour.Properties.of().strength(5.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)), BlockItem.class, new Properties().rarity(Rarity.RARE));
    public static final DeferredBlock<Block> BLOCK_SCHRARANIUM = register("block_schraranium", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.SCHRAB, BlockBehaviour.Properties.of().strength(5.0F, 150.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)), BlockItem.class, new Properties().rarity(Rarity.RARE));
    public static final DeferredBlock<Block> BLOCK_SMORE = register("block_smore", () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_SOLINIUM = register("block_solinium", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.SCHRAB, BlockBehaviour.Properties.of().strength(5.0F, 360.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)), BlockItem.class, new Properties().rarity(Rarity.RARE));
    public static final DeferredBlock<Block> BLOCK_STARMETAL = register("block_starmetal", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 240.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_SULFUR = register("block_sulfur", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_TANTALIUM = register("block_tantalium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_TCALLOY = register("block_tcalloy", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 42.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_THORIUM = register("block_thorium", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_THORIUM_FUEL = register("block_thorium_fuel", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_TITANIUM = register("block_titanium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_TRINITITE = register("block_trinitite", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_TUNGSTEN = register("block_tungsten", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_U233 = register("block_u233", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_U235 = register("block_u235", () -> new HazardBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_U238 = register("block_u238", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_URANIUM = register("block_uranium", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_URANIUM_FUEL = register("block_uranium_fuel", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 30.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_WASTE = register("block_waste", () -> new NuclearWasteBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_WASTE_PAINTED = register("block_waste_painted", () -> new NuclearWasteBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_WASTE_VITRIFIED = register("block_waste_vitrified", () -> new NuclearWasteBlock(HazardBlock.ExtDisplayEffect.RADFOG, BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_WHITE_PHOSPHORUS = register("block_white_phosphorus", () -> new HazardBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BLOCK_YELLOWCAKE = register("block_yellowcake", () -> new HazardFallingBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.SAND).mapColor(MapColor.SAND)));
    public static final DeferredBlock<Block> BLOCK_ZIRCONIUM = register("block_zirconium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_FIBERGLASS = register("block_fiberglass", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 9.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> REINFORCED_LAMINATE = registerNew("reinforced_laminate", () -> new TransparentBlock(BlockBehaviour.Properties.of().strength(15.0F, 180.0F).requiresCorrectToolForDrops().sound(SoundType.GLASS).noOcclusion().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).isValidSpawn(Blocks::never).isRedstoneConductor(NtmBlocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never)));
    public static final DeferredBlock<Block> BLOCK_INSULATOR = register("block_insulator", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> BLOCK_SLAG = register("block_slag", () -> new Block(BlockBehaviour.Properties.of().strength(2.0F, 2.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    // Original ModBlocks.java:1410 BlockGraphite (an empty BlockFlammable subclass): encouragement 30, flammability 5
    public static final DeferredBlock<Block> BLOCK_GRAPHITE = register("block_graphite", () -> new FlammableBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.COLOR_BLACK), 30, 5));

    // Deco Blocks
    public static final DeferredBlock<Block> BOBBLEHEAD = registerNew("bobblehead", () -> new BobbleBlock(BlockBehaviour.Properties.of().noOcclusion().instabreak().mapColor(DyeColor.WHITE)));
    public static final DeferredBlock<Block> PLUSHIE = registerNew("plushie", () -> new PlushieBlock(BlockBehaviour.Properties.of().noOcclusion().instabreak().sound(SoundType.WOOL).mapColor(DyeColor.WHITE)));
    public static final DeferredBlock<Block> PLANT_HEMP = registerNew("plant_hemp", () -> new HempBlock(BlockBehaviour.Properties.of().noCollission().instabreak().randomTicks().sound(SoundType.GRASS).mapColor(DyeColor.GREEN).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> PLANT_TALL = registerNew("plant_tall", () -> new TallPlantBlock(BlockBehaviour.Properties.of().noCollission().instabreak().randomTicks().sound(SoundType.GRASS).mapColor(DyeColor.GREEN).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> PLANT_DEAD = registerNew("plant_dead", () -> new DeadPlantBlock(BlockBehaviour.Properties.of().noLootTable().noCollission().instabreak().sound(SoundType.GRASS).mapColor(MapColor.PLANT).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> PLANT_MUSTARD_WILLOW = register("plant_mustard_willow", () -> new MustardWillowBlock(BlockBehaviour.Properties.of().noCollission().instabreak().randomTicks().sound(SoundType.GRASS).mapColor(MapColor.PLANT).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    // Original ModBlocks.java:1651 (and :1476 for reinforced_laminate): the same BlockNTMGlassCT as the boron and lead glass below
    public static final DeferredBlock<Block> GLASS_QUARTZ = register("glass_quartz", () -> new TransparentBlock(BlockBehaviour.Properties.of().noOcclusion().strength(1.0F, 24.0F).sound(SoundType.GLASS).mapColor(MapColor.ICE).instrument(NoteBlockInstrument.HARP).isValidSpawn(Blocks::never).isRedstoneConductor(NtmBlocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never)));
    // Original ModBlocks.java:1645-1646 (hardness 0.3, glass sound). TransparentBlock hides the faces between identical glass blocks like the original BlockNTMGlassCT;
    // the connected textures are not ported.
    public static final DeferredBlock<Block> GLASS_BORON = register("glass_boron", () -> new TransparentBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(SoundType.GLASS).mapColor(MapColor.NONE).instrument(NoteBlockInstrument.HAT).isValidSpawn(Blocks::never).isRedstoneConductor(NtmBlocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never)));
    public static final DeferredBlock<Block> GLASS_LEAD = register("glass_lead", () -> new TransparentBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(SoundType.GLASS).mapColor(MapColor.NONE).instrument(NoteBlockInstrument.HAT).isValidSpawn(Blocks::never).isRedstoneConductor(NtmBlocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never)));
    // Original ModBlocks.java:1648 (BlockNTMGlassCT, hardness 0.3, setLightLevel(5F / 15F), glass sound); it only drops itself with silk touch like the other glass.
    public static final DeferredBlock<Block> GLASS_TRINITITE = register("glass_trinitite", () -> new TransparentBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(SoundType.GLASS).mapColor(MapColor.NONE).instrument(NoteBlockInstrument.HAT).isValidSpawn(Blocks::never).isRedstoneConductor(NtmBlocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never).lightLevel(state -> 5)));

    // Gravel
    public static final DeferredBlock<Block> GRAVEL_OBSIDIAN = registerBlastInfoBlock("gravel_obsidian", () -> new ColoredFallingBlock(new ColorRGBA(-8356741), BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.GRAVEL).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> GRAVEL_DIAMOND = register("gravel_diamond", () -> new ColoredFallingBlock(new ColorRGBA(-8356741), BlockBehaviour.Properties.of().strength(0.6F).sound(SoundType.GRAVEL).mapColor(MapColor.STONE)), LoreBlockItem.class, new Properties().rarity(Rarity.RARE));
    public static final DeferredBlock<Block> MOON_TURF = register("moon_turf", () -> new ColoredFallingBlock(new ColorRGBA(-176741), BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.SAND).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> SAND_QUARTZ = register("sand_quartz", () -> new ColoredFallingBlock(new ColorRGBA(-845741), BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.SAND).mapColor(MapColor.SNOW)));
    // Original ModBlocks.java:1641 sand_mix (BlockNTMSand BORON and LEAD metas): hardness 0.5, sand sound
    public static final DeferredBlock<Block> SAND_BORON = register("sand_boron", () -> new ColoredFallingBlock(new ColorRGBA(-3553630), BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.SAND).mapColor(MapColor.SAND)));
    public static final DeferredBlock<Block> SAND_LEAD = register("sand_lead", () -> new ColoredFallingBlock(new ColorRGBA(-8026735), BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.SAND).mapColor(MapColor.COLOR_GRAY)));

    // Reinforced Blocks
    public static final DeferredBlock<Block> ASPHALT =       registerBlastInfoBlock("asphalt",       () -> new SpeedyBlock(1.5, BlockBehaviour.Properties.of().strength(15.0F, 72.0F).requiresCorrectToolForDrops()                                  .mapColor(MapColor.COLOR_BLACK)));
    public static final DeferredBlock<Block> ASPHALT_LIGHT = registerBlastInfoBlock("asphalt_light", () -> new SpeedyBlock(1.5, BlockBehaviour.Properties.of().strength(15.0F, 72.0F).requiresCorrectToolForDrops().lightLevel(state -> 15).mapColor(MapColor.SAND)));
    // The original's rock material needs a pickaxe to drop.
    public static final DeferredBlock<Block> REINFORCED_STONE = registerBlastInfoBlock("reinforced_stone", () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 60.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> STEEL_SCAFFOLD = register("steel_scaffold", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 9.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> STEEL_BEAM = register("steel_beam", () -> new SteelBeamBlock(BlockBehaviour.Properties.of().strength(5.0F, 9.0F).sound(SoundType.STONE).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> STEEL_GRATE = register("steel_grate", () -> new SteelGrateBlock(BlockBehaviour.Properties.of().strength(2.0F, 3.0F).sound(ModSoundTypes.GRATE).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);

    // Bricks
    public static final DeferredBlock<Block> BRICK_CONCRETE =         registerBlastInfoBlock("brick_concrete",         () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(15.0F, 96.0F).requiresCorrectToolForDrops().mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BRICK_CONCRETE_MOSSY =   registerBlastInfoBlock("brick_concrete_mossy",   () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 96.0F).requiresCorrectToolForDrops().mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BRICK_CONCRETE_CRACKED = registerBlastInfoBlock("brick_concrete_cracked", () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 36.0F).requiresCorrectToolForDrops().mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BRICK_CONCRETE_BROKEN =  registerBlastInfoBlock("brick_concrete_broken",  () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 27.0F).requiresCorrectToolForDrops().mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BRICK_CONCRETE_MARKED =  registerBlastInfoBlock("brick_concrete_marked",  () -> new WritingBlock(BlockBehaviour.Properties.of().strength(15.0F, 96.0F).requiresCorrectToolForDrops().mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> BRICK_OBSIDIAN =         registerBlastInfoBlock("brick_obsidian",         () -> new Block(BlockBehaviour.Properties.of().strength(15.0F, 72.0F).requiresCorrectToolForDrops().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)));
    public static final DeferredBlock<Block> BRICK_LIGHT =            registerBlastInfoBlock("brick_light",            () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).requiresCorrectToolForDrops().mapColor(MapColor.SAND)));
    public static final DeferredBlock<Block> BRICK_ASBESTOS =         register(              "brick_asbestos",         () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F, 600.0F).requiresCorrectToolForDrops().mapColor(MapColor.SNOW)));
    public static final DeferredBlock<Block> BRICK_FIRE =             registerBlastInfoBlock("brick_fire",             () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 21.0F).requiresCorrectToolForDrops().mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> CONCRETE =               registerBlastInfoBlock("concrete",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(15.0F, 84.0F).requiresCorrectToolForDrops().mapColor(MapColor.SNOW)));
    public static final DeferredBlock<Block> CONCRETE_SMOOTH =        registerBlastInfoBlock("concrete_smooth",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(15.0F, 84.0F).requiresCorrectToolForDrops().mapColor(MapColor.SNOW)));
    public static final DeferredBlock<Block> CONCRETE_ASBESTOS =      registerBlastInfoBlock("concrete_asbestos",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(15.0F, 90.0F).requiresCorrectToolForDrops().mapColor(MapColor.SNOW)));
    public static final DeferredBlock<Block> DUCRETE =                registerBlastInfoBlock("ducrete",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(20.0F, 300.0F).requiresCorrectToolForDrops().mapColor(MapColor.DEEPSLATE)));
    public static final DeferredBlock<Block> DUCRETE_SMOOTH =         registerBlastInfoBlock("ducrete_smooth",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(20.0F, 300.0F).requiresCorrectToolForDrops().mapColor(MapColor.DEEPSLATE)));
    public static final DeferredBlock<Block> REINFORCED_DUCRETE =     registerBlastInfoBlock("reinforced_ducrete",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(20.0F, 600.0F).requiresCorrectToolForDrops().mapColor(MapColor.DEEPSLATE)));
    public static final DeferredBlock<Block> BRICK_DUCRETE =          registerBlastInfoBlock("brick_ducrete",             () -> new NoSpawnBlock(BlockBehaviour.Properties.of().strength(15.0F, 450.0F).requiresCorrectToolForDrops().mapColor(MapColor.DEEPSLATE)));

    public static final DeferredBlock<SlabBlock> BRICK_CONCRETE_SLAB =         register("brick_concrete_slab",         () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 96.0F)));
    public static final DeferredBlock<SlabBlock> BRICK_CONCRETE_MOSSY_SLAB =   register("brick_concrete_mossy_slab",   () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 96.0F)));
    public static final DeferredBlock<SlabBlock> BRICK_CONCRETE_CRACKED_SLAB = register("brick_concrete_cracked_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 36.0F)));
    public static final DeferredBlock<SlabBlock> BRICK_CONCRETE_BROKEN_SLAB =  register("brick_concrete_broken_slab",  () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 27.0F)));

    public static final DeferredBlock<StairBlock> BRICK_CONCRETE_STAIRS =         register("brick_concrete_stairs",         () -> new StairBlock(BRICK_CONCRETE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 96.0F)));
    public static final DeferredBlock<StairBlock> BRICK_CONCRETE_MOSSY_STAIRS =   register("brick_concrete_mossy_stairs",   () -> new StairBlock(BRICK_CONCRETE_MOSSY.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 96.0F)));
    public static final DeferredBlock<StairBlock> BRICK_CONCRETE_CRACKED_STAIRS = register("brick_concrete_cracked_stairs", () -> new StairBlock(BRICK_CONCRETE_CRACKED.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 36.0F)));
    public static final DeferredBlock<StairBlock> BRICK_CONCRETE_BROKEN_STAIRS =  register("brick_concrete_broken_stairs",  () -> new StairBlock(BRICK_CONCRETE_BROKEN.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(BRICK_CONCRETE.get()).strength(15.0F, 27.0F)));

    // Other defensive stuff
    public static final DeferredBlock<Block> BARBED_WIRE = registerNew("barbed_wire", () -> new BarbedWireBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().noCollission()));
    public static final DeferredBlock<Block> SPIKES = register("spikes", () -> new SpikesBlock(BlockBehaviour.Properties.of().strength(2.5F, 3.0F).requiresCorrectToolForDrops().noCollission()));

    // Waste
    public static final DeferredBlock<Block> WASTE_EARTH =         register("waste_earth",         () -> new WasteEarthBlock(     BlockBehaviour.Properties.of().randomTicks().strength(0.6F).sound(SoundType.GRASS).mapColor(MapColor.DIRT)));
    public static final DeferredBlock<Block> WASTE_MYCELIUM =      register("waste_mycelium",      () -> new WasteMyceliumBlock(  BlockBehaviour.Properties.of().randomTicks().strength(0.6F).lightLevel(value -> 15).sound(SoundType.GRASS).mapColor(MapColor.COLOR_LIGHT_GREEN)));
    public static final DeferredBlock<Block> WASTE_TRINITITE =     register("waste_trinitite",     () -> new WasteTrinititeBlock( BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.SAND).mapColor(MapColor.SAND).instrument(NoteBlockInstrument.SNARE)));
    public static final DeferredBlock<Block> WASTE_TRINITITE_RED = register("waste_trinitite_red", () -> new WasteTrinititeBlock( BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.SAND).mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.SNARE)));
    public static final DeferredBlock<RotatedPillarBlock> WASTE_LOG = register("waste_log",    () -> new RotatedPillarBlock( BlockBehaviour.Properties.of().strength(5.0F, 1.5F).sound(SoundType.WOOD).mapColor(MapColor.COLOR_BLACK)));
    public static final DeferredBlock<Block> WASTE_LEAVES =           register("waste_leaves", () -> new WasteLeavesBlock(   BlockBehaviour.Properties.of().strength(0.1F).randomTicks().mapColor(MapColor.COLOR_BROWN).sound(SoundType.GRASS).noOcclusion().isValidSpawn(Blocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never).ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor(NtmBlocks::never)));
    public static final DeferredBlock<Block> WASTE_PLANKS =           register("waste_planks", () -> new Block(              BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.WOOD).mapColor(MapColor.COLOR_BLACK)));
    public static final DeferredBlock<Block> FROZEN_DIRT =             register("frozen_dirt",   () -> new FrozenBlock(        BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.GLASS).mapColor(DyeColor.LIGHT_BLUE)));
    public static final DeferredBlock<Block> FROZEN_GRASS =            register("frozen_grass",  () -> new FrozenBlock(        BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.GLASS).mapColor(DyeColor.WHITE)));
    public static final DeferredBlock<RotatedPillarBlock> FROZEN_LOG = register("frozen_log",    () -> new RotatedPillarBlock( BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.GLASS).mapColor(DyeColor.LIGHT_BLUE)));
    public static final DeferredBlock<Block> FROZEN_PLANKS =           register("frozen_planks", () -> new Block(              BlockBehaviour.Properties.of().strength(0.5F, 1.5F).sound(SoundType.GLASS).mapColor(DyeColor.LIGHT_BLUE)));
    public static final DeferredBlock<Block> LEAVES_LAYER = register("leaves_layer", () -> new LayeringBlock(BlockBehaviour.Properties.of().strength(0.1F).randomTicks().mapColor(MapColor.COLOR_BROWN).sound(SoundType.GRASS).noOcclusion().isValidSpawn(Blocks::never).isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never).ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor(NtmBlocks::never)));
    public static final DeferredBlock<Block> FALLOUT = register("fallout", () -> new FalloutBlock(BlockBehaviour.Properties.of().replaceable().strength(0.1F).sound(SoundType.GRAVEL).mapColor(MapColor.STONE)));
    public static final DeferredBlock<Block> SELLAFIELD_SLAKED = register("sellafield_slaked", () -> new SellafieldSlakedBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).isValidSpawn(Blocks::never).requiresCorrectToolForDrops().strength(5.0F, 5.0F)));
    public static final DeferredBlock<Block> ORE_SELLAFIELD_DIAMOND = register("ore_sellafield_diamond", () -> new SellafieldSlakedBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).isValidSpawn(Blocks::never).requiresCorrectToolForDrops().strength(5.0F, 5.0F)));
    public static final DeferredBlock<Block> ORE_SELLAFIELD_EMERALD = register("ore_sellafield_emerald", () -> new SellafieldSlakedBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).isValidSpawn(Blocks::never).requiresCorrectToolForDrops().strength(5.0F, 5.0F)));
    public static final DeferredBlock<Block> SELLAFIELD_BEDROCK = register("sellafield_bedrock", () -> new SellafieldSlakedBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).isValidSpawn(Blocks::never).noLootTable().strength(-1.0F, 3600000.0F).instrument(NoteBlockInstrument.BASEDRUM)));

    // Nukes
    public static final DeferredBlock<Block> NUKE_GADGET =     register("nuke_gadget",     () -> new NukeGadgetBlock(    BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_LITTLE_BOY = register("nuke_little_boy", () -> new NukeLittleBoyBlock( BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_FAT_MAN =    register("nuke_fat_man",    () -> new NukeFatManBlock(    BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_IVY_MIKE =   register("nuke_ivy_mike",   () -> new NukeIvyMikeBlock(   BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_TSAR_BOMBA = register("nuke_tsar_bomba", () -> new NukeTsarBombaBlock( BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_PROTOTYPE =  register("nuke_prototype",  () -> new NukePrototypeBlock( BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_FLEIJA =     register("nuke_fleija",     () -> new NukeFleijaBlock(    BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_SOLINIUM =   register("nuke_solinium",   () -> new NukeSoliniumBlock(  BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_N2 =         register("nuke_n2",         () -> new NukeN2Block(        BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NUKE_FSTBMB =     register("nuke_fstbmb",     () -> new NukeBalefireBlock(  BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 120.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // Generic Bombs
    // todo add bomb_multi
    public static final DeferredBlock<Block> CRASHED_BOMB = registerNew("crashed_bomb", () -> new CrashedBombBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(-1.0F, 3600.0F).sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DYNAMITE = register("dynamite", () -> new DynamiteBlock( BlockBehaviour.Properties.of().instabreak().ignitedByLava().isRedstoneConductor(NtmBlocks::never).sound(SoundType.GRASS).mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> TNT =      register("tnt",      () -> new TNTBlock(      BlockBehaviour.Properties.of().instabreak().ignitedByLava().isRedstoneConductor(NtmBlocks::never).sound(SoundType.GRASS).mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> SEMTEX =   register("semtex",   () -> new SemtexBlock(   BlockBehaviour.Properties.of().instabreak().ignitedByLava().isRedstoneConductor(NtmBlocks::never).sound(SoundType.GRASS).mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> C4 =       register("c4",       () -> new C4Block(       BlockBehaviour.Properties.of().instabreak().ignitedByLava().isRedstoneConductor(NtmBlocks::never).sound(SoundType.GRASS).mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> FISSURE_BOMB = register("fissure_bomb", () -> new FissureBombBlock(BlockBehaviour.Properties.of().instabreak().ignitedByLava().isRedstoneConductor(NtmBlocks::never).sound(SoundType.GRASS).mapColor(MapColor.FIRE)));

    // Mines
    public static final DeferredBlock<Block> MINE_AP =    register("mine_ap",    () -> new LandmineBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(1.0F, 1.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL), 1.5D, 1D));
    public static final DeferredBlock<Block> MINE_HE =    register("mine_he",    () -> new LandmineBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(1.0F, 1.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL), 2D, 5D));
    public static final DeferredBlock<Block> MINE_SHRAP = register("mine_shrap", () -> new LandmineBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(1.0F, 1.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL), 1.5D, 1D));
    public static final DeferredBlock<Block> MINE_FAT =   register("mine_fat",   () -> new LandmineBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(1.0F, 1.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL), 2.5D, 1D));
    public static final DeferredBlock<Block> MINE_NAVAL = register("mine_naval", () -> new LandmineBlock(BlockBehaviour.Properties.of().noLootTable().noOcclusion().strength(1.0F, 1.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL), 2.5D, 1D));

    // Anvil construction placeholders
    public static final DeferredBlock<Block> DECO_ALUMINIUM = register("deco_aluminium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_BERYLLIUM = register("deco_beryllium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_LEAD = register("deco_lead", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_RED_COPPER = register("deco_red_copper", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_STEEL = register("deco_steel", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    // Original ModBlocks.java:1443-1444: Material.iron, hardness 5 / setResistance 100 (effective 60).
    public static final DeferredBlock<Block> DECO_RBMK = register("deco_rbmk", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 60.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> DECO_RBMK_SMOOTH = register("deco_rbmk_smooth", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 60.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> DECO_RUSTY_STEEL = register("deco_rusty_steel", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_TITANIUM = register("deco_titanium", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_TUNGSTEN = register("deco_tungsten", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> DECO_ASBESTOS = register("deco_asbestos", () -> new OutgasBlock(true, true, BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.METAL)));

    // Block Bombs
    public static final DeferredBlock<Block> DET_CHARGE =  register("det_charge",  () -> new ExplosiveChargeBlock(BlockBehaviour.Properties.of().strength(0.1F, 0.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredBlock<Block> DET_CORD =    register("det_cord",    () -> new DetCordBlock(BlockBehaviour.Properties.of().strength(0.1F, 0.0F).requiresCorrectToolForDrops().noOcclusion().isSuffocating(NtmBlocks::never).isViewBlocking(NtmBlocks::never).sound(SoundType.METAL)));
    public static final DeferredBlock<Block> DET_NUKE =    register("det_nuke",    () -> new ExplosiveChargeBlock(BlockBehaviour.Properties.of().strength(0.1F, 0.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredBlock<Block> DET_MINER =   register("det_miner",   () -> new ExplosiveChargeBlock(BlockBehaviour.Properties.of().strength(0.1F, 0.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredBlock<Block> BARREL_RED =   register("barrel_red",   () -> new RedBarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.5F, 1.5F).requiresCorrectToolForDrops().sound(SoundType.METAL), true));
    public static final DeferredBlock<Block> BARREL_PINK =  register("barrel_pink",  () -> new RedBarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.5F, 1.5F).requiresCorrectToolForDrops().sound(SoundType.METAL), true));
    public static final DeferredBlock<Block> BARREL_LOX =   register("barrel_lox",   () -> new RedBarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.5F, 1.5F).requiresCorrectToolForDrops().sound(SoundType.METAL), false));
    public static final DeferredBlock<Block> BARREL_TAINT = register("barrel_taint", () -> new RedBarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.5F, 1.5F).requiresCorrectToolForDrops().sound(SoundType.METAL), false));

    // Geiger Counter
    public static final DeferredBlock<Block> GEIGER = register("geiger", () -> new GeigerCounterBlock(BlockBehaviour.Properties.of().strength(15.0F, 0.15F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.COLOR_YELLOW)));

    // Machines
    public static final DeferredBlock<Block> ANVIL = registerNew("anvil", () -> new NTMAnvilBlock(BlockBehaviour.Properties.of().strength(5.0F, 60.0F).sound(SoundType.ANVIL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<Block> PRESS_PREHEATER = register("press_preheater", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.FIRE)));
    public static final DeferredBlock<Block> MACHINE_PRESS = register("machine_press", () -> new MachinePressBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    public static final DeferredBlock<Block> HEAT_BOILER = register("heat_boiler", () -> new MachineHeatBoiler(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_INDUSTRIAL_BOILER = register("machine_industrial_boiler", () -> new MachineIndustrialBoiler(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HEATER_FIREBOX = register("heater_firebox", () -> new HeaterFireboxBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_STIRLING = register("machine_stirling", () -> new MachineStirlingBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), MachineStirlingBlock.Variant.NORMAL));
    public static final DeferredBlock<Block> MACHINE_STIRLING_STEEL = register("machine_stirling_steel", () -> new MachineStirlingBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), MachineStirlingBlock.Variant.STEEL));
    public static final DeferredBlock<Block> MACHINE_STIRLING_CREATIVE = register("machine_stirling_creative", () -> new MachineStirlingBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), MachineStirlingBlock.Variant.CREATIVE));
    public static final DeferredBlock<Block> MACHINE_STEAM_ENGINE = register("machine_steam_engine", () -> new MachineSteamEngineBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> PUMP_ELECTRIC = register("pump_electric", () -> new MachinePumpElectricBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_CONDENSER = register("machine_condenser", () -> new MachineCondenserBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HEATER_OVEN = register("heater_oven", () -> new HeaterOvenBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HEATER_OILBURNER = register("heater_oilburner", () -> new HeaterOilburnerBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HEATER_ELECTRIC = register("heater_electric", () -> new HeaterElectricBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HEATER_HEATEX = register("heater_heatex", () -> new HeaterHeatexBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_SHREDDER = register("machine_shredder", () -> new MachineShredderBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Upstream: hardness 5, setResistance 10 (effective 6), light 1.0 while on (machine_electric_furnace_off/_on); NEO keeps one block with LIT.
    public static final DeferredBlock<Block> MACHINE_ELECTRIC_FURNACE = register("machine_electric_furnace", () -> new MachineElectricFurnaceBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().lightLevel(state -> state.getValue(MachineElectricFurnaceBlock.LIT) ? 15 : 0)));
    public static final DeferredBlock<Block> MACHINE_SOLDERING_STATION = register("machine_soldering_station", () -> new MachineSolderingStationBlock(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_ARC_WELDER = register("machine_arc_welder", () -> new MachineArcWelderBlock(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_WELL = registerNew("machine_well", () -> new MachineOilWellBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_PUMPJACK = registerNew("machine_pumpjack", () -> new MachinePumpjackBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_FRACKING_TOWER = registerNew("machine_fracking_tower", () -> new MachineFrackingTowerBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_REFINERY = register("machine_refinery", () -> new MachineRefineryBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_VACUUM_DISTILL = register("machine_vacuum_distill", () -> new MachineVacuumDistillBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_ROTARY_FURNACE = register("machine_rotary_furnace", () -> new MachineRotaryFurnaceBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_CATALYTIC_CRACKER = register("machine_catalytic_cracker", () -> new MachineCatalyticCrackerBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_FRACTION_TOWER = register("machine_fraction_tower", () -> new MachineFractionTowerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);
    public static final DeferredBlock<Block> MACHINE_COMPRESSOR = register("machine_compressor", () -> new MachineCompressorBlock(BlockBehaviour.Properties.of().strength(10.0F, 12.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);
    public static final DeferredBlock<Block> MACHINE_COKER = register("machine_coker", () -> new MachineCokerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);
    public static final DeferredBlock<Block> MACHINE_MIXER = register("machine_mixer", () -> new MachineMixerBlock(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);
    public static final DeferredBlock<Block> FRACTION_SPACER = register("fraction_spacer", () -> new FractionSpacerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()), LoreBlockItem.class);
    // The original is hardness 5 / setResistance 10, effective 6 (ModBlocks.java:1830).
    public static final DeferredBlock<Block> MACHINE_ARC_FURNACE = register("machine_arc_furnace", () -> new MachineArcFurnaceBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> FURNACE_COMBINATION = register("furnace_combination", () -> new MachineFurnaceCombinationBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_CRUCIBLE = register("machine_crucible", () -> new MachineCrucibleBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> FOUNDRY_MOLD = register("foundry_mold", () -> new FoundryMoldBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> FOUNDRY_CHANNEL = register("foundry_channel", () -> new FoundryChannelBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> FOUNDRY_TANK = register("foundry_tank", () -> new FoundryTankBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> FOUNDRY_OUTLET = register("foundry_outlet", () -> new FoundryOutletBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> FOUNDRY_BASIN = register("foundry_basin", () -> new FoundryBasinBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.STONE).mapColor(MapColor.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_BLAST_FURNACE = register("machine_blast_furnace", () -> new MachineBlastFurnaceBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_COMBUSTION_ENGINE = register("machine_combustion_engine", () -> new MachineCombustionEngineBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_TURBOFAN = register("machine_turbofan", () -> new MachineTurbofanBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_DIESEL = register("machine_diesel", () -> new MachineDieselBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    // Original machine_rtg (internal name machine_rtg_grey, ModBlocks.java:1855): hardness 5, setResistance 10 (effective 6).
    public static final DeferredBlock<Block> MACHINE_RTG = register("machine_rtg", () -> new MachineRTGBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_WOOD_BURNER = register("machine_wood_burner", () -> new MachineWoodBurnerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_CENTRIFUGE = register("machine_centrifuge", () -> new MachineCentrifugeBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL).noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_GAS_CENTRIFUGE = register("machine_gas_centrifuge", () -> new MachineGasCentrifugeBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL).noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_CRYSTALLIZER = register("machine_crystallizer", () -> new MachineCrystallizerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_WASTE_DRUM = register("machine_waste_drum", () -> new MachineWasteDrumBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_CHEMICAL_PLANT = register("machine_chemical_plant", () -> new MachineChemicalPlantBlock(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> MACHINE_PUREX = register("machine_purex", () -> new MachinePUREXBlock(BlockBehaviour.Properties.of().strength(5.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    // The original is hardness 10 / setResistance 20, effective 12 (ModBlocks.java:2264).
    public static final DeferredBlock<Block> MACHINE_ELECTROLYSER = register("machine_electrolyser", () -> new MachineElectrolyserBlock(BlockBehaviour.Properties.of().strength(10.0F, 12.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    // The original is hardness 5 / setResistance 10, effective 6 (ModBlocks.java:1807).
    public static final DeferredBlock<Block> MACHINE_CYCLOTRON = register("machine_cyclotron", () -> new MachineCyclotronBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    // The originals are hardness 5 / setResistance 10 and hardness 10 / setResistance 20, effective 6 and 12 (ModBlocks.java:2255-2256).
    public static final DeferredBlock<Block> MACHINE_DEUTERIUM_EXTRACTOR = register("machine_deuterium_extractor", () -> new MachineDeuteriumExtractorBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MACHINE_DEUTERIUM_TOWER = register("machine_deuterium_tower", () -> new MachineDeuteriumTowerBlock(BlockBehaviour.Properties.of().strength(10.0F, 12.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<Block> CRATE_IRON = registerNew("crate_iron", () -> new CrateBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), CrateBlock.Type.IRON));
    public static final DeferredBlock<Block> CRATE_TUNGSTEN = registerNew("crate_tungsten", () -> new CrateBlock(BlockBehaviour.Properties.of().strength(7.5F, 180.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), CrateBlock.Type.TUNGSTEN));
    public static final DeferredBlock<Block> CRATE_STEEL = registerNew("crate_steel", () -> new CrateBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), CrateBlock.Type.STEEL));
    public static final DeferredBlock<Block> CRATE_DESH = registerNew("crate_desh", () -> new CrateBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), CrateBlock.Type.DESH));
    public static final DeferredBlock<Block> BARREL_PLASTIC = registerNew("barrel_plastic", () -> new com.hbm.blocks.machine.BarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(2.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 12_000, false));
    public static final DeferredBlock<Block> EMP_BOMB = register("emp_bomb", () -> new EmpBombBlock(BlockBehaviour.Properties.of().strength(5.0F, 120.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BARREL_STEEL = registerNew("barrel_steel", () -> new com.hbm.blocks.machine.BarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(2.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 16_000, false));
    public static final DeferredBlock<Block> BARREL_CORRODED = registerNew("barrel_corroded", () -> new com.hbm.blocks.machine.BarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(2.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 16_000, true));
    public static final DeferredBlock<Block> BARREL_TCALLOY = registerNew("barrel_tcalloy", () -> new com.hbm.blocks.machine.BarrelBlock(BlockBehaviour.Properties.of().noOcclusion().strength(2.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 24_000, false));
    public static final DeferredBlock<Block> TRANSFORMER = register("transformer", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // Original ModBlocks.java:2234-2235: reactor hardness 5 / setResistance 100 (effective 60), wreck 100 / setResistance 800 (effective 480).
    public static final DeferredBlock<Block> REACTOR_ZIRNOX = register("machine_zirnox", () -> new ReactorZirnoxBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 60.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> ZIRNOX_DESTROYED = register("zirnox_destroyed", () -> new ZirnoxDestroyedBlock(BlockBehaviour.Properties.of().noOcclusion().strength(100.0F, 480.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // RBMK: original ModBlocks.java:2128-2132 (passive columns, hardness 3 / setResistance 30 (effective 18) from RBMKBase.java:52-56, Material.iron)
    // and :2152-2154 (meltdown debris, hardness 50 / setResistance 600 (effective 360)).
    // Fuel channels: original ModBlocks.java:2119-2120, registered before the blank (:3114-3122). RBMKRod.isOpaqueCube is false.
    public static final DeferredBlock<Block> RBMK_ROD = register("rbmk_rod", () -> new RBMKRodBlock(BlockBehaviour.Properties.of().noOcclusion().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), false));
    public static final DeferredBlock<Block> RBMK_ROD_MOD = register("rbmk_rod_mod", () -> new RBMKRodBlock(BlockBehaviour.Properties.of().noOcclusion().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), true));
    // Control rods: original ModBlocks.java:2117-2119, registered after the fuel channels (:3111-3113). Opaque full cubes as the passive columns.
    public static final DeferredBlock<Block> RBMK_CONTROL = register("rbmk_control", () -> new RBMKControlBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), false));
    public static final DeferredBlock<Block> RBMK_CONTROL_MOD = register("rbmk_control_mod", () -> new RBMKControlBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), true));
    public static final DeferredBlock<Block> RBMK_CONTROL_AUTO = register("rbmk_control_auto", () -> new RBMKControlAutoBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> RBMK_BLANK = register("rbmk_blank", () -> new RBMKPassiveBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), NtmBlockEntityTypes.RBMK_BLANK));
    // Steam channel, cooler and fluid heater: original ModBlocks.java:2123, :2129-2130, registered at :3117 and :3123-3124. Opaque full cubes as the passive columns.
    public static final DeferredBlock<Block> RBMK_BOILER = register("rbmk_boiler", () -> new RBMKBoilerBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> RBMK_REFLECTOR = register("rbmk_reflector", () -> new RBMKPassiveBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), NtmBlockEntityTypes.RBMK_REFLECTOR));
    public static final DeferredBlock<Block> RBMK_ABSORBER = register("rbmk_absorber", () -> new RBMKPassiveBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), NtmBlockEntityTypes.RBMK_ABSORBER));
    public static final DeferredBlock<Block> RBMK_MODERATOR = register("rbmk_moderator", () -> new RBMKPassiveBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops(), NtmBlockEntityTypes.RBMK_MODERATOR));
    public static final DeferredBlock<Block> RBMK_COOLER = register("rbmk_cooler", () -> new RBMKCoolerBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> RBMK_HEATER = register("rbmk_heater", () -> new RBMKHeaterBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Storage column: original ModBlocks.java:2134, registered at :3129. An opaque full cube as the passive columns.
    public static final DeferredBlock<Block> RBMK_STORAGE = register("rbmk_storage", () -> new RBMKStorageBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Irradiation channel: original ModBlocks.java:2133, registered at :3128. An opaque full cube as the storage column.
    public static final DeferredBlock<Block> RBMK_OUTGASSER = register("rbmk_outgasser", () -> new RBMKOutgasserBlock(BlockBehaviour.Properties.of().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Steam connector: original ModBlocks.java:2149 (RBMKLoader, Material.iron, hardness 50 / setResistance 60 (effective 36)), registered at :3144.
    public static final DeferredBlock<Block> RBMK_LOADER = register("rbmk_loader", () -> new RBMKLoaderBlock(BlockBehaviour.Properties.of().strength(50.0F, 36.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Console: original ModBlocks.java:2137 (RBMKConsole, Material.iron, hardness 3 / setResistance 30 (effective 18)), registered at :3132.
    public static final DeferredBlock<Block> RBMK_CONSOLE = register("rbmk_console", () -> new RBMKConsoleBlock(BlockBehaviour.Properties.of().noOcclusion().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Crane console: original ModBlocks.java:2138 (RBMKCraneConsole, Material.iron, hardness 3 / setResistance 30 (effective 18)), registered at :3133.
    public static final DeferredBlock<Block> RBMK_CRANE_CONSOLE = register("rbmk_crane_console", () -> new RBMKCraneConsoleBlock(BlockBehaviour.Properties.of().noOcclusion().strength(3.0F, 18.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Autoloader: original ModBlocks.java:2148 (RBMKAutoloader, Material.iron, hardness 50 / setResistance 60 (effective 36)), registered at :3143.
    public static final DeferredBlock<Block> RBMK_AUTOLOADER = register("rbmk_autoloader", () -> new RBMKAutoloaderBlock(BlockBehaviour.Properties.of().noOcclusion().strength(50.0F, 36.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> PRIBRIS = register("pribris", () -> new RBMKDebrisBlock(BlockBehaviour.Properties.of().noOcclusion().strength(50.0F, 360.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> PRIBRIS_BURNING = register("pribris_burning", () -> new RBMKDebrisBurningBlock(BlockBehaviour.Properties.of().noOcclusion().strength(50.0F, 360.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> PRIBRIS_RADIATING = register("pribris_radiating", () -> new RBMKDebrisRadiatingBlock(BlockBehaviour.Properties.of().noOcclusion().strength(50.0F, 360.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops()));
    // Original corium_block (ModBlocks.java:2343, CoriumFinite): material fluidcorium (:1185, brown, immovable), setResistance 500 (effective 300),
    // hardness 100 as block_corium. Light 10 is the corium fluid's luminosity (:2335) at the block's quanta meta 5 (unconfirmed: the Forge fluid source is
    // not available offline). A static solid block in NEO (GOAL24 decision 15).
    public static final DeferredBlock<Block> CORIUM_BLOCK = register("corium_block", () -> new CoriumBlock(BlockBehaviour.Properties.of().strength(100.0F, 300.0F).mapColor(MapColor.COLOR_BROWN).lightLevel(state -> 10).pushReaction(PushReaction.BLOCK).requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> RED_CABLE = register("red_cable", () -> new CableBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.COLOR_BLACK)));

    public static final DeferredBlock<Block> FLUID_DUCT_NEO = registerNew("fluid_duct_neo", () -> new FluidDuctStandardBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(ModSoundTypes.PIPE).mapColor(MapColor.METAL)));
    // power and fluid control blocks, original ModBlocks.java:1862-1894 (Material.iron, hardness 5, setResistance 10 (effective 6))
    public static final DeferredBlock<Block> RED_WIRE_COATED = register("red_wire_coated", () -> new WireCoatedBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_CABLE_PAINTABLE = register("red_cable_paintable", () -> new CablePaintableBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_CABLE_GAUGE = register("red_cable_gauge", () -> new CableGaugeBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CABLE_SWITCH = register("cable_switch", () -> new CableSwitchBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CABLE_DETECTOR = register("cable_detector", () -> new CableDetectorBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_DETECTOR = register("machine_detector", () -> new PowerDetectorBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLUID_DUCT_PAINTABLE = register("fluid_duct_paintable", () -> new FluidDuctPaintableBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLUID_DUCT_GAUGE = register("fluid_duct_gauge", () -> new FluidDuctGaugeBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLUID_VALVE = register("fluid_valve", () -> new FluidValveBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLUID_SWITCH = register("fluid_switch", () -> new FluidSwitchBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLUID_COUNTER_VALVE = register("fluid_counter_valve", () -> new FluidCounterValveBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    // pylons, connectors and the substation, original ModBlocks.java:1868-1877 (hardness 5, setResistance 10 (effective 6); Material.wood for the medium wooden pylons)
    public static final DeferredBlock<Block> RED_CONNECTOR = register("red_connector", () -> new ConnectorRedWireBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_CONNECTOR_SUPER = register("red_connector_super", () -> new ConnectorRedWireSuperBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_PYLON = register("red_pylon", () -> new PylonRedWireBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_PYLON_STEEL = register("red_pylon_steel", () -> new PylonRedWireBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_PYLON_MEDIUM_WOOD = register("red_pylon_medium_wood", () -> new PylonMediumBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.WOOD).mapColor(MapColor.WOOD)));
    public static final DeferredBlock<Block> RED_PYLON_MEDIUM_WOOD_TRANSFORMER = register("red_pylon_medium_wood_transformer", () -> new PylonMediumBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).sound(SoundType.WOOD).mapColor(MapColor.WOOD)));
    public static final DeferredBlock<Block> RED_PYLON_MEDIUM_STEEL = register("red_pylon_medium_steel", () -> new PylonMediumBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_PYLON_MEDIUM_STEEL_TRANSFORMER = register("red_pylon_medium_steel_transformer", () -> new PylonMediumBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RED_PYLON_LARGE = register("red_pylon_large", () -> new PylonLargeBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> SUBSTATION = register("substation", () -> new SubstationBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    // pipe anchor, flow control pump and network separator, original ModBlocks.java:1881,1887,1896 (Material.iron, hardness 5, setResistance 10 (effective 6); the anchor has the pipe step sound)
    public static final DeferredBlock<Block> PIPE_ANCHOR = register("pipe_anchor", () -> new FluidPipeAnchorBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(ModSoundTypes.PIPE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> FLOW_CONTROL_PUMP = register("flow_control_pump", () -> new FlowControlPumpBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // Conveyor belts (original ModBlocks.java:1909-1914: hardness 2, setResistance 2 (effective 1.2), iron material, no creative tab). No block
    // items: they are placed with the conveyor wand, drop the wand of their type, and pick-block returns it.
    public static final DeferredBlock<Block> CONVEYOR =         BLOCKS.register("conveyor",         () -> new ConveyorBlock(conveyorProperties(), ConveyorType.REGULAR));
    public static final DeferredBlock<Block> CONVEYOR_EXPRESS = BLOCKS.register("conveyor_express", () -> new ConveyorBlock(conveyorProperties(), ConveyorType.EXPRESS));
    public static final DeferredBlock<Block> CONVEYOR_DOUBLE =  BLOCKS.register("conveyor_double",  () -> new ConveyorBlock(conveyorProperties(), ConveyorType.DOUBLE));
    public static final DeferredBlock<Block> CONVEYOR_TRIPLE =  BLOCKS.register("conveyor_triple",  () -> new ConveyorBlock(conveyorProperties(), ConveyorType.TRIPLE));
    public static final DeferredBlock<Block> CONVEYOR_CHUTE =   BLOCKS.register("conveyor_chute",   () -> new ConveyorChuteBlock(conveyorProperties()));
    public static final DeferredBlock<Block> CONVEYOR_LIFT =    BLOCKS.register("conveyor_lift",    () -> new ConveyorLiftBlock(conveyorProperties()));
    // Conveyor cranes, original ModBlocks.java:1914-1916,1918-1919 (Material.iron, hardness 5, setResistance 10 (effective 6), machine tab). Pickaxe mining tag
    // with the right tool required for drops (iron material), as the conveyor belts.
    public static final DeferredBlock<Block> CRANE_EXTRACTOR = register("crane_extractor", () -> new CraneExtractorBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_INSERTER = register("crane_inserter", () -> new CraneInserterBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_GRABBER = register("crane_grabber", () -> new CraneGrabberBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_BOXER = register("crane_boxer", () -> new CraneBoxerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_UNBOXER = register("crane_unboxer", () -> new CraneUnboxerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    // Sorter, splitter and acidizer input partitioner, original ModBlocks.java:1917,1920-1921 (Material.iron, hardness 5, setResistance 10 (effective 6), machine tab)
    public static final DeferredBlock<Block> CRANE_ROUTER = register("crane_router", () -> new CraneRouterBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_SPLITTER = register("crane_splitter", () -> new CraneSplitterBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> CRANE_PARTITIONER = register("crane_partitioner", () -> new CranePartitionerBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> NETWORK_SEPARATOR = register("network_separator", () -> new NetworkSeparatorBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RADIO_TORCH_SENDER = register("radio_torch_sender", () -> new RadioTorchSenderBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.1F, 6.0F).sound(ModSoundTypes.PIPE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RADIO_TORCH_RECEIVER  = register("radio_torch_receiver", () -> new RadioTorchReceiverBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.1F, 6.0F).sound(ModSoundTypes.PIPE).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> RADIO_TORCH_RELAY = register("radio_torch_relay", () -> new RadioTorchRelayBlock(BlockBehaviour.Properties.of().noOcclusion().strength(0.1F, 6.0F).sound(ModSoundTypes.PIPE).mapColor(MapColor.METAL)));

    public static final DeferredBlock<Block> MACHINE_BATTERY_SOCKET = register("machine_battery_socket", () -> new MachineBatterySocketBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_BATTERY_REDD = register("machine_battery_redd", () -> new MachineBatteryREDDBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_ASSEMBLY_MACHINE = register("machine_assembly_machine", () -> new MachineAssemblyMachineBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 18.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_FLUID_TANK = register("machine_fluid_tank", () -> new MachineFluidTankBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 12.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_CHUNGUS = register("machine_chungus", () -> new MachineChungusBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_INDUSTRIAL_TURBINE = register("machine_industrial_turbine", () -> new MachineIndustrialTurbineBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).sound(SoundType.METAL).mapColor(MapColor.METAL).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<Block> MACHINE_SATLINKER = register("machine_satlinker", () -> new MachineSatLinkerBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // Absorbers
    public static final DeferredBlock<Block> DECONTAMINATOR = register("decontaminator", () -> new DecontaminatorBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.TERRACOTTA_GREEN)));
    // The original is one block with four METAs (BlockAbsorber.EnumAbsorberTier, ModBlocks.java:2313: hardness 5, setResistance 10 (effective 6), iron material), split into four IDs here.
    // The original sets no step sound, so the 1.7.10 default (stone) applies.
    public static final DeferredBlock<Block> RAD_ABSORBER = register("rad_absorber", () -> new RadAbsorberBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL).randomTicks(), 2.5F));
    public static final DeferredBlock<Block> RAD_ABSORBER_RED = register("rad_absorber_red", () -> new RadAbsorberBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL).randomTicks(), 10F));
    public static final DeferredBlock<Block> RAD_ABSORBER_GREEN = register("rad_absorber_green", () -> new RadAbsorberBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL).randomTicks(), 100F));
    public static final DeferredBlock<Block> RAD_ABSORBER_PINK = register("rad_absorber_pink", () -> new RadAbsorberBlock(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL).randomTicks(), 10000F));

    // PWR
    public static final DeferredBlock<Block> PWR_CONTROLLER = register("pwr_controller", () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops()));
    
    // E
    public static final DeferredBlock<Block> BALEFIRE =     BLOCKS.register("balefire",     () -> new BalefireBlock(     BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).replaceable().noCollission().noOcclusion().strength(0F).lightLevel(state -> 15).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> FIRE_DIGAMMA = BLOCKS.register("fire_digamma", () -> new DigammaFlameBlock( BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).replaceable().noCollission().noOcclusion().strength(0F, 90.0F).lightLevel(state -> 10).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> VOLCANO_CORE =     registerNew("volcano_core",     () -> new VolcanoBlock(BlockBehaviour.Properties.of().strength(-1.0F, 6000.0F).mapColor(MapColor.NETHER)));
    public static final DeferredBlock<Block> VOLCANO_RAD_CORE = registerNew("volcano_rad_core", () -> new VolcanoBlock(BlockBehaviour.Properties.of().strength(-1.0F, 6000.0F).mapColor(DyeColor.GREEN)));

    // Missile Blocks
    public static final DeferredBlock<Block> LAUNCH_PAD = register("launch_pad", () -> new LaunchPadBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> LAUNCH_PAD_LARGE = register("launch_pad_large", () -> new LaunchPadLargeBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> SOYUZ_LAUNCHER = register("soyuz_launcher", () -> new SoyuzLauncherBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_RADAR = register("machine_radar", () -> new MachineRadarBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.METAL).mapColor(MapColor.METAL)));
    public static final DeferredBlock<Block> MACHINE_RADAR_LARGE = register("machine_radar_large", () -> new MachineRadarLargeBlock(BlockBehaviour.Properties.of().noOcclusion().strength(5.0F, 6.0F).requiresCorrectToolForDrops().mapColor(MapColor.METAL).mapColor(MapColor.METAL)));

    // Fluids: original volcanic_lava_block and rad_lava_block (ModBlocks.java:2347,2351: Material.lava, setResistance 500 (effective 300)).
    public static final DeferredBlock<LiquidBlock> VOLCANIC_LAVA = BLOCKS.register("volcanic_lava", () -> new VolcanicLiquidBlock(NtmFluids.VOLCANIC_LAVA.get(), BlockBehaviour.Properties.of().randomTicks().noCollission().replaceable().strength(500.0F, 300.0F).lightLevel(state -> 15).pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY)));
    public static final DeferredBlock<LiquidBlock> RAD_LAVA = BLOCKS.register("rad_lava", () -> new RadLiquidBlock(NtmFluids.RAD_LAVA.get(), BlockBehaviour.Properties.of().randomTicks().noCollission().replaceable().strength(500.0F, 300.0F).lightLevel(state -> 15).pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY)));

    // Other Technical Blocks
    public static final DeferredBlock<Block> GAS_RADON =       register("gas_radon",       () -> new GasRadonBlock(      BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_RADON_DENSE = register("gas_radon_dense", () -> new GasRadonDenseBlock( BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_RADON_TOMB =  register("gas_radon_tomb",  () -> new GasRadonTombBlock(  BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_MELTDOWN =    register("gas_meltdown",    () -> new GasMeltdownBlock(   BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_MONOXIDE =    register("gas_monoxide",    () -> new GasMonoxideBlock(   BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_ASBESTOS =    register("gas_asbestos",    () -> new GasAsbestosBlock(   BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_COAL =        register("gas_coal",        () -> new GasCoalBlock(       BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_FLAMMABLE =   register("gas_flammable",   () -> new GasFlammableBlock(  BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> GAS_EXPLOSIVE =   register("gas_explosive",   () -> new GasExplosiveBlock(  BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()));
    public static final DeferredBlock<Block> OIL_PIPE =        register("oil_pipe",        () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).mapColor(MapColor.METAL)));

    // ???
    public static final DeferredBlock<Block> TAINT = register("taint", () -> new TaintBlock(BlockBehaviour.Properties.of().randomTicks().strength(15.0F, 6.0F).requiresCorrectToolForDrops().noLootTable().mapColor(DyeColor.GRAY)));

    // The original sets no step sound, so the 1.7.10 default (stone) applies.
    private static BlockBehaviour.Properties conveyorProperties() {
        return BlockBehaviour.Properties.of().strength(2.0F, 1.2F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.METAL).noOcclusion();
    }

    public static boolean always(BlockState state, BlockGetter blockGetter, BlockPos pos) { return true; }
    public static boolean never(BlockState state, BlockGetter blockGetter, BlockPos pos) { return false; }
    public static boolean noSpawn(BlockState var1, BlockGetter var2, BlockPos var3, EntityType<?> var4) { return false; }

    private static <T extends Block> DeferredBlock<T> register(String name, Supplier<T> block) {
        DeferredBlock<T> defBlock = BLOCKS.register(name, block);
        NtmItems.ITEMS.register(name, () -> new BlockItem(defBlock.get(), new Properties()));
        return defBlock;
    }

    private static <T extends Block> DeferredBlock<T> registerNew(String name, Supplier<T> block) {
        DeferredBlock<T> defBlock = BLOCKS.register(name, block);
        NtmItems.ITEMS.register(name, () -> new BlockItemBase(defBlock.get(), new Properties()));
        return defBlock;
    }

    private static <T extends Block> DeferredBlock<T> registerBlastInfoBlock(String name, Supplier<T> block) {
        DeferredBlock<T> defBlock = BLOCKS.register(name, block);
        NtmItems.ITEMS.register(name, () -> new BlastInfoBlockItem(defBlock.get(), new Properties()));
        return defBlock;
    }

    private static <T extends Block> DeferredBlock<T> register(String name, Supplier<T> block, Class<? extends BlockItem> clazz, Properties properties) {
        DeferredBlock<T> defBlock = BLOCKS.register(name, block);
        NtmItems.ITEMS.register(name, () -> {
            try {
                return clazz.getConstructor(Block.class, Properties.class).newInstance(defBlock.get(), properties);
            } catch(Exception ignored) {}
            return null;
        });
        return defBlock;
    }

    private static <T extends Block> DeferredBlock<T> register(String name, Supplier<T> block, Class<? extends BlockItem> clazz) { return register(name, block, clazz, new Properties()); }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
