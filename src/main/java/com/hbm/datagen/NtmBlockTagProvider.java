package com.hbm.datagen;

import com.hbm.blocks.NtmBlocks;
import com.hbm.main.NuclearTechMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

import static com.hbm.inventory.NtmTags.Blocks.*;
import static net.neoforged.neoforge.common.Tags.Blocks.PUMPKINS;

public class NtmBlockTagProvider extends BlockTagsProvider {

    public NtmBlockTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, NuclearTechMod.MODID, existingFileHelper);
    }

    @Override
    @SuppressWarnings("unchecked") // no
    protected void addTags(HolderLookup.Provider provider) {

        this.tag(PLANTS)
                .addTags(
                        BlockTags.FLOWERS,
                        BlockTags.SAPLINGS,
                        BlockTags.CROPS,
                        PUMPKINS
                )
                .add(
                        Blocks.SHORT_GRASS,
                        Blocks.FERN,
                        Blocks.DEAD_BUSH,
                        Blocks.VINE,
                        Blocks.TALL_GRASS,
                        Blocks.LARGE_FERN,
                        NtmBlocks.PLANT_HEMP.get(),
                        NtmBlocks.PLANT_TALL.get(),
                        NtmBlocks.PLANT_DEAD.get()
                );

        // im probably dumb but i dont know any tags like this
        tag(ACTUALLY_STONE)
                .add(Blocks.COAL_ORE)
                .add(Blocks.IRON_ORE)
                .add(Blocks.COPPER_ORE)
                .add(Blocks.LAPIS_ORE)
                .add(Blocks.DIAMOND_ORE)

                .add(Blocks.DEEPSLATE_COAL_ORE)
                .add(Blocks.DEEPSLATE_IRON_ORE)
                .add(Blocks.DEEPSLATE_COPPER_ORE)
                .add(Blocks.DEEPSLATE_LAPIS_ORE)
                .add(Blocks.DEEPSLATE_DIAMOND_ORE)

                .add(Blocks.GRANITE)
                .add(Blocks.ANDESITE)
                .add(Blocks.DIORITE)
                .add(Blocks.DEEPSLATE)
                .add(Blocks.TUFF)
                .add(Blocks.COBBLESTONE)
                .add(Blocks.SANDSTONE)

                .add(NtmBlocks.BRICK_CONCRETE.get())
                .add(NtmBlocks.BRICK_CONCRETE_CRACKED.get())
                .add(NtmBlocks.BRICK_CONCRETE_BROKEN.get())
                .add(NtmBlocks.BRICK_CONCRETE_MOSSY.get())
                .add(NtmBlocks.BRICK_CONCRETE_MARKED.get())
                .add(NtmBlocks.BRICK_LIGHT.get())

                .add(Blocks.STONE);

        tag(GROUND)
                .add(Blocks.GRASS_BLOCK)
                .add(Blocks.MUD)
                .add(Blocks.MUDDY_MANGROVE_ROOTS)
                .add(Blocks.MANGROVE_ROOTS)
                .add(Blocks.GRAVEL)
                .add(Blocks.DIRT_PATH)
                .add(Blocks.MYCELIUM)
                .add(Blocks.SAND)
                .add(Blocks.DIRT);

        this.tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(
                        NtmBlocks.RED_WIRE_COATED.get(),
                        NtmBlocks.RED_CABLE_PAINTABLE.get(),
                        NtmBlocks.RED_CABLE_GAUGE.get(),
                        NtmBlocks.CABLE_SWITCH.get(),
                        NtmBlocks.CABLE_DETECTOR.get(),
                        NtmBlocks.MACHINE_DETECTOR.get(),
                        NtmBlocks.FLUID_DUCT_PAINTABLE.get(),
                        NtmBlocks.FLUID_DUCT_GAUGE.get(),
                        NtmBlocks.FLUID_VALVE.get(),
                        NtmBlocks.FLUID_SWITCH.get(),
                        NtmBlocks.FLUID_COUNTER_VALVE.get(),
                        NtmBlocks.RED_CONNECTOR.get(),
                        NtmBlocks.RED_CONNECTOR_SUPER.get(),
                        NtmBlocks.RED_PYLON.get(),
                        NtmBlocks.RED_PYLON_STEEL.get(),
                        NtmBlocks.RED_PYLON_MEDIUM_STEEL.get(),
                        NtmBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(),
                        NtmBlocks.RED_PYLON_LARGE.get(),
                        NtmBlocks.SUBSTATION.get(),
                        NtmBlocks.PIPE_ANCHOR.get(),
                        NtmBlocks.CONVEYOR.get(),
                        NtmBlocks.CONVEYOR_EXPRESS.get(),
                        NtmBlocks.CONVEYOR_DOUBLE.get(),
                        NtmBlocks.CONVEYOR_TRIPLE.get(),
                        NtmBlocks.CONVEYOR_CHUTE.get(),
                        NtmBlocks.CONVEYOR_LIFT.get(),
                        NtmBlocks.CRANE_EXTRACTOR.get(),
                        NtmBlocks.CRANE_INSERTER.get(),
                        NtmBlocks.CRANE_GRABBER.get(),
                        NtmBlocks.CRANE_BOXER.get(),
                        NtmBlocks.CRANE_UNBOXER.get(),
                        NtmBlocks.CRANE_ROUTER.get(),
                        NtmBlocks.CRANE_SPLITTER.get(),
                        NtmBlocks.CRANE_PARTITIONER.get(),
                        NtmBlocks.FLOW_CONTROL_PUMP.get(),
                        NtmBlocks.NETWORK_SEPARATOR.get(),

                        NtmBlocks.ORE_BASALT.get(),
                        NtmBlocks.RESOURCE_LIMESTONE.get(),
                        NtmBlocks.RESOURCE_BAUXITE.get(),
                        NtmBlocks.RESOURCE_HEMATITE.get(),
                        NtmBlocks.RESOURCE_MALACHITE.get(),
                        NtmBlocks.RESOURCE_CHRYSOTILE.get(),
                        NtmBlocks.RESOURCE_SULFUROUS_STONE.get(),

                        NtmBlocks.ORE_OIL.get(),
                        NtmBlocks.ORE_OIL_EMPTY.get(),
                        NtmBlocks.ORE_BEDROCK_OIL.get(),
                        NtmBlocks.ORE_URANIUM.get(),
                        NtmBlocks.ORE_URANIUM_DEEPSLATE.get(),
                        NtmBlocks.ORE_URANIUM_SCORCHED.get(),
                        NtmBlocks.ORE_BERYLLIUM.get(),
                        NtmBlocks.ORE_BERYLLIUM_DEEPSLATE.get(),
                        NtmBlocks.ORE_TUNGSTEN.get(),
                        NtmBlocks.ORE_TUNGSTEN_DEEPSLATE.get(),
                        NtmBlocks.ORE_TITANIUM.get(),
                        NtmBlocks.ORE_TITANIUM_DEEPSLATE.get(),
                        NtmBlocks.ORE_LEAD.get(),
                        NtmBlocks.ORE_LEAD_DEEPSLATE.get(),
                        NtmBlocks.ORE_ALUMINIUM.get(),
                        NtmBlocks.ORE_ALUMINIUM_DEEPSLATE.get(),
                        NtmBlocks.ORE_ASBESTOS.get(),
                        NtmBlocks.ORE_ASBESTOS_DEEPSLATE.get(),
                        NtmBlocks.ORE_THORIUM.get(),
                        NtmBlocks.ORE_THORIUM_DEEPSLATE.get(),
                        NtmBlocks.ORE_NITER.get(),
                        NtmBlocks.ORE_NITER_DEEPSLATE.get(),
                        NtmBlocks.ORE_COBALT.get(),
                        NtmBlocks.ORE_COBALT_DEEPSLATE.get(),
                        NtmBlocks.ORE_CINNABAR.get(),
                        NtmBlocks.ORE_CINNABAR_DEEPSLATE.get(),
                        NtmBlocks.ORE_FLUORITE.get(),
                        NtmBlocks.ORE_FLUORITE_DEEPSLATE.get(),
                        NtmBlocks.ORE_METEOR_IRON.get(),
                        NtmBlocks.ORE_METEOR_COBALT.get(),
                        NtmBlocks.ORE_METEOR_ALUMINIUM.get(),
                        NtmBlocks.ORE_METEOR_COPPER.get(),
                        NtmBlocks.ORE_METEOR_RARE.get(),
                        NtmBlocks.ORE_RARE.get(),
                        NtmBlocks.ORE_RARE_DEEPSLATE.get(),
                        NtmBlocks.ORE_SULFUR.get(),
                        NtmBlocks.ORE_SULFUR_DEEPSLATE.get(),
                        NtmBlocks.ORE_LIGNITE.get(),
                        NtmBlocks.ORE_SCHRABIDIUM.get(),
                        NtmBlocks.ORE_NETHER_URANIUM.get(),
                        NtmBlocks.ORE_NETHER_URANIUM_SCORCHED.get(),
                        NtmBlocks.ORE_NETHER_PLUTONIUM.get(),
                        NtmBlocks.ORE_NETHER_SCHRABIDIUM.get(),
                        NtmBlocks.ORE_NETHER_TUNGSTEN.get(),
                        NtmBlocks.ORE_NETHER_SULFUR.get(),
                        NtmBlocks.ORE_NETHER_FIRE.get(),
                        NtmBlocks.ORE_NETHER_COAL.get(),
                        NtmBlocks.ORE_NETHER_SMOLDERING.get(),
                        NtmBlocks.ORE_NETHER_COBALT.get(),
                        NtmBlocks.ORE_TIKITE.get(),
                        NtmBlocks.ORE_COLTAN.get(),
                        NtmBlocks.ORE_GNEISS_URANIUM.get(),
                        NtmBlocks.ORE_GNEISS_URANIUM_SCORCHED.get(),
                        NtmBlocks.ORE_GNEISS_SCHRABIDIUM.get(),
                        NtmBlocks.STONE_GNEISS.get(),
                        NtmBlocks.ORE_GNEISS_IRON.get(),
                        NtmBlocks.ORE_GNEISS_GOLD.get(),
                        NtmBlocks.ORE_GNEISS_COPPER.get(),
                        NtmBlocks.ORE_GNEISS_ASBESTOS.get(),
                        NtmBlocks.ORE_GNEISS_LITHIUM.get(),
                        NtmBlocks.ORE_GNEISS_RARE.get(),
                        NtmBlocks.ORE_GNEISS_GAS.get(),
                        NtmBlocks.STONE_DEPTH.get(),
                        NtmBlocks.STONE_DEPTH_NETHER.get(),
                        NtmBlocks.ORE_DEPTH_CINNABAR.get(),
                        NtmBlocks.ORE_DEPTH_ZIRCONIUM.get(),
                        NtmBlocks.ORE_DEPTH_BORAX.get(),
                        NtmBlocks.ORE_DEPTH_NETHER_NEODYMIUM.get(),
                        NtmBlocks.CLUSTER_DEPTH_IRON.get(),
                        NtmBlocks.CLUSTER_DEPTH_TITANIUM.get(),
                        NtmBlocks.CLUSTER_DEPTH_TUNGSTEN.get(),
                        NtmBlocks.ORE_ALEXANDRITE.get(),
                        NtmBlocks.CLUSTER_IRON.get(),
                        NtmBlocks.CLUSTER_TITANIUM.get(),
                        NtmBlocks.CLUSTER_ALUMINIUM.get(),
                        NtmBlocks.CLUSTER_COPPER.get(),
                        NtmBlocks.DECO_RED_COPPER.get(),
                        NtmBlocks.DECO_ALUMINIUM.get(),
                        NtmBlocks.DECO_TUNGSTEN.get(),
                        NtmBlocks.DECO_TITANIUM.get(),
                        NtmBlocks.DECO_LEAD.get(),
                        NtmBlocks.DECO_RUSTY_STEEL.get(),
                        NtmBlocks.DECO_STEEL.get(),
                        NtmBlocks.DECO_RBMK.get(),
                        NtmBlocks.DECO_RBMK_SMOOTH.get(),
                        NtmBlocks.DECO_BERYLLIUM.get(),
                        NtmBlocks.DECONTAMINATOR.get(),
                        NtmBlocks.RAD_ABSORBER.get(),
                        NtmBlocks.RAD_ABSORBER_RED.get(),
                        NtmBlocks.RAD_ABSORBER_GREEN.get(),
                        NtmBlocks.RAD_ABSORBER_PINK.get(),
                        NtmBlocks.BARREL_CORRODED.get(),
                        NtmBlocks.BARREL_STEEL.get(),
                        NtmBlocks.BARREL_PLASTIC.get(),
                        NtmBlocks.BARREL_TCALLOY.get(),
                        NtmBlocks.BLOCK_BERYLLIUM.get(),
                        NtmBlocks.BLOCK_ACTINIUM.get(),
                        NtmBlocks.BLOCK_STEEL.get(),
                        NtmBlocks.BLOCK_ALUMINIUM.get(),
                        NtmBlocks.BLOCK_AUSTRALIUM.get(),
                        NtmBlocks.BLOCK_BISMUTH.get(),
                        NtmBlocks.BLOCK_CADMIUM.get(),
                        NtmBlocks.BLOCK_CDALLOY.get(),
                        NtmBlocks.BLOCK_COLTAN.get(),
                        NtmBlocks.BLOCK_COMBINE_STEEL.get(),
                        NtmBlocks.BLOCK_COPPER.get(),
                        NtmBlocks.BLOCK_DESH.get(),
                        NtmBlocks.BLOCK_DINEUTRONIUM.get(),
                        NtmBlocks.BLOCK_DURA_STEEL.get(),
                        NtmBlocks.BLOCK_EUPHEMIUM.get(),
                        NtmBlocks.BLOCK_LANTHANIUM.get(),
                        NtmBlocks.BLOCK_LEAD.get(),
                        NtmBlocks.BLOCK_LITHIUM.get(),
                        NtmBlocks.BLOCK_MAGNETIZED_TUNGSTEN.get(),
                        NtmBlocks.BLOCK_MOX_FUEL.get(),
                        NtmBlocks.BLOCK_NEPTUNIUM.get(),
                        NtmBlocks.BLOCK_NIOBIUM.get(),
                        NtmBlocks.BLOCK_NITER.get(),
                        NtmBlocks.BLOCK_PLUTONIUM.get(),
                        NtmBlocks.BLOCK_PLUTONIUM_FUEL.get(),
                        NtmBlocks.BLOCK_POLONIUM.get(),
                        NtmBlocks.BLOCK_PU238.get(),
                        NtmBlocks.BLOCK_PU239.get(),
                        NtmBlocks.BLOCK_PU240.get(),
                        NtmBlocks.BLOCK_PU_MIX.get(),
                        NtmBlocks.BLOCK_RA226.get(),
                        NtmBlocks.BLOCK_RED_COPPER.get(),
                        NtmBlocks.BLOCK_SATURNITE.get(),
                        NtmBlocks.BLOCK_SCHRABIDATE.get(),
                        NtmBlocks.BLOCK_SCHRABIDIUM.get(),
                        NtmBlocks.BLOCK_SCHRABIDIUM_FUEL.get(),
                        NtmBlocks.BLOCK_SCHRARANIUM.get(),
                        NtmBlocks.BLOCK_SMORE.get(),
                        NtmBlocks.BLOCK_SOLINIUM.get(),
                        NtmBlocks.BLOCK_SULFUR.get(),
                        NtmBlocks.BLOCK_TANTALIUM.get(),
                        NtmBlocks.BLOCK_TCALLOY.get(),
                        NtmBlocks.BLOCK_THORIUM.get(),
                        NtmBlocks.BLOCK_THORIUM_FUEL.get(),
                        NtmBlocks.BLOCK_TITANIUM.get(),
                        NtmBlocks.BLOCK_TUNGSTEN.get(),
                        NtmBlocks.BLOCK_U233.get(),
                        NtmBlocks.BLOCK_U235.get(),
                        NtmBlocks.BLOCK_U238.get(),
                        NtmBlocks.BLOCK_URANIUM.get(),
                        NtmBlocks.BLOCK_URANIUM_FUEL.get(),
                        NtmBlocks.BLOCK_WASTE.get(),
                        NtmBlocks.BLOCK_WASTE_PAINTED.get(),
                        NtmBlocks.BLOCK_WASTE_VITRIFIED.get(),
                        NtmBlocks.BLOCK_SLAG.get(),
                        NtmBlocks.BLOCK_GRAPHITE.get(),
                        NtmBlocks.BLOCK_BAKELITE.get(),
                        NtmBlocks.BLOCK_BORON.get(),
                        NtmBlocks.BLOCK_COBALT.get(),
                        NtmBlocks.BLOCK_ELECTRICAL_SCRAP.get(),
                        NtmBlocks.BLOCK_FLUORITE.get(),
                        NtmBlocks.BLOCK_POLYMER.get(),
                        NtmBlocks.BLOCK_RUBBER.get(),
                        NtmBlocks.BLOCK_STARMETAL.get(),
                        NtmBlocks.BLOCK_TRINITITE.get(),
                        NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get(),
                        NtmBlocks.BLOCK_ZIRCONIUM.get(),
                        NtmBlocks.BLOCK_METEOR.get(),
                        NtmBlocks.BLOCK_METEOR_MOLTEN.get(),
                        NtmBlocks.BLOCK_METEOR_BROKEN.get(),
                        NtmBlocks.BLOCK_METEOR_COBBLE.get(),
                        NtmBlocks.BLOCK_METEOR_TREASURE.get(),

                        NtmBlocks.BASALT.get(),
                        NtmBlocks.BASALT_SMOOTH.get(),
                        NtmBlocks.BASALT_BRICK.get(),
                        NtmBlocks.BASALT_POLISHED.get(),
                        NtmBlocks.BASALT_TILES.get(),

                        NtmBlocks.ASPHALT.get(),
                        NtmBlocks.ASPHALT_LIGHT.get(),
                        NtmBlocks.REINFORCED_STONE.get(),

                        NtmBlocks.BRICK_CONCRETE.get(),
                        NtmBlocks.BRICK_CONCRETE_MOSSY.get(),
                        NtmBlocks.BRICK_CONCRETE_CRACKED.get(),
                        NtmBlocks.BRICK_CONCRETE_BROKEN.get(),
                        NtmBlocks.BRICK_CONCRETE_MARKED.get(),
                        NtmBlocks.BRICK_OBSIDIAN.get(),
                        NtmBlocks.BRICK_LIGHT.get(),
                        NtmBlocks.BRICK_ASBESTOS.get(),
                        NtmBlocks.BRICK_FIRE.get(),
                        NtmBlocks.REINFORCED_LAMINATE.get(),
                        NtmBlocks.CONCRETE.get(),
                        NtmBlocks.CONCRETE_SMOOTH.get(),
                        NtmBlocks.CONCRETE_ASBESTOS.get(),
                        NtmBlocks.DUCRETE.get(),
                        NtmBlocks.DUCRETE_SMOOTH.get(),
                        NtmBlocks.REINFORCED_DUCRETE.get(),
                        NtmBlocks.BRICK_DUCRETE.get(),
                        NtmBlocks.STEEL_SCAFFOLD.get(),

                        NtmBlocks.BARBED_WIRE.get(),
                        NtmBlocks.SPIKES.get(),

                        NtmBlocks.BRICK_CONCRETE_STAIRS.get(),
                        NtmBlocks.BRICK_CONCRETE_MOSSY_STAIRS.get(),
                        NtmBlocks.BRICK_CONCRETE_CRACKED_STAIRS.get(),
                        NtmBlocks.BRICK_CONCRETE_BROKEN_STAIRS.get(),

                        NtmBlocks.BRICK_CONCRETE_SLAB.get(),
                        NtmBlocks.BRICK_CONCRETE_MOSSY_SLAB.get(),
                        NtmBlocks.BRICK_CONCRETE_CRACKED_SLAB.get(),
                        NtmBlocks.BRICK_CONCRETE_BROKEN_SLAB.get(),

                        NtmBlocks.NUKE_GADGET.get(),
                        NtmBlocks.NUKE_LITTLE_BOY.get(),
                        NtmBlocks.NUKE_FAT_MAN.get(),
                        NtmBlocks.NUKE_IVY_MIKE.get(),
                        NtmBlocks.NUKE_TSAR_BOMBA.get(),
                        NtmBlocks.NUKE_PROTOTYPE.get(),
                        NtmBlocks.NUKE_FLEIJA.get(),
                        NtmBlocks.NUKE_SOLINIUM.get(),
                        NtmBlocks.NUKE_N2.get(),
                        NtmBlocks.NUKE_FSTBMB.get(),

                        NtmBlocks.SELLAFIELD_SLAKED.get(),
                        NtmBlocks.ORE_SELLAFIELD_EMERALD.get(),
                        NtmBlocks.ORE_SELLAFIELD_DIAMOND.get(),

                        NtmBlocks.PRESS_PREHEATER.get(),
                        NtmBlocks.MACHINE_PRESS.get(),
                        NtmBlocks.HEAT_BOILER.get(),
                        NtmBlocks.MACHINE_INDUSTRIAL_BOILER.get(),
                        NtmBlocks.HEATER_FIREBOX.get(),
                        NtmBlocks.MACHINE_STIRLING.get(),
                        NtmBlocks.MACHINE_STIRLING_STEEL.get(),
                        NtmBlocks.MACHINE_STIRLING_CREATIVE.get(),
                        NtmBlocks.MACHINE_STEAM_ENGINE.get(),
                        NtmBlocks.PUMP_ELECTRIC.get(),
                        NtmBlocks.MACHINE_CONDENSER.get(),
                        NtmBlocks.HEATER_OVEN.get(),
                        NtmBlocks.HEATER_OILBURNER.get(),
                        NtmBlocks.HEATER_ELECTRIC.get(),
                        NtmBlocks.HEATER_HEATEX.get(),
                        NtmBlocks.MACHINE_SHREDDER.get(),
                        NtmBlocks.MACHINE_ELECTRIC_FURNACE.get(),
                        NtmBlocks.MACHINE_SOLDERING_STATION.get(),
                        NtmBlocks.MACHINE_WELL.get(),
                        NtmBlocks.MACHINE_PUMPJACK.get(),
                        NtmBlocks.MACHINE_FRACKING_TOWER.get(),
                        NtmBlocks.MACHINE_REFINERY.get(),
                        NtmBlocks.MACHINE_VACUUM_DISTILL.get(),
                        NtmBlocks.MACHINE_ROTARY_FURNACE.get(),
                        NtmBlocks.MACHINE_CATALYTIC_CRACKER.get(),
                        NtmBlocks.MACHINE_FRACTION_TOWER.get(),
                        NtmBlocks.MACHINE_COMPRESSOR.get(),
                        NtmBlocks.MACHINE_COKER.get(),
                        NtmBlocks.MACHINE_MIXER.get(),
                        NtmBlocks.FRACTION_SPACER.get(),
                        NtmBlocks.STEEL_BEAM.get(),
                        NtmBlocks.STEEL_GRATE.get(),
                        NtmBlocks.MACHINE_ARC_FURNACE.get(),
                        NtmBlocks.MACHINE_BLAST_FURNACE.get(),
                        NtmBlocks.MACHINE_COMBUSTION_ENGINE.get(),
                        NtmBlocks.MACHINE_DIESEL.get(),
                        NtmBlocks.MACHINE_RTG.get(),
                        NtmBlocks.MACHINE_TURBOFAN.get(),
                        NtmBlocks.MACHINE_WOOD_BURNER.get(),
                        NtmBlocks.FURNACE_COMBINATION.get(),
                        NtmBlocks.MACHINE_CRUCIBLE.get(),
                        NtmBlocks.FOUNDRY_MOLD.get(),
                        NtmBlocks.FOUNDRY_BASIN.get(),
                        NtmBlocks.FOUNDRY_CHANNEL.get(),
                        NtmBlocks.FOUNDRY_TANK.get(),
                        NtmBlocks.FOUNDRY_OUTLET.get(),
                        NtmBlocks.MACHINE_CENTRIFUGE.get(),
                        NtmBlocks.MACHINE_GAS_CENTRIFUGE.get(),
                        NtmBlocks.MACHINE_CRYSTALLIZER.get(),
                        NtmBlocks.MACHINE_WASTE_DRUM.get(),
                        NtmBlocks.MACHINE_CHEMICAL_PLANT.get(),
                        NtmBlocks.MACHINE_PUREX.get(),
                        NtmBlocks.MACHINE_ELECTROLYSER.get(),
                        NtmBlocks.MACHINE_CYCLOTRON.get(),
                        NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get(),
                        NtmBlocks.MACHINE_DEUTERIUM_TOWER.get(),
                        NtmBlocks.CRATE_IRON.get(),
                        NtmBlocks.CRATE_TUNGSTEN.get(),
                        NtmBlocks.CRATE_STEEL.get(),
                        NtmBlocks.CRATE_DESH.get(),
                        NtmBlocks.TRANSFORMER.get(),

                        NtmBlocks.MACHINE_FLUID_TANK.get(),
                        NtmBlocks.MACHINE_CHUNGUS.get(),
                        NtmBlocks.MACHINE_INDUSTRIAL_TURBINE.get(),
                        NtmBlocks.REACTOR_ZIRNOX.get(),
                        NtmBlocks.ZIRNOX_DESTROYED.get(),
                        NtmBlocks.RBMK_ROD.get(),
                        NtmBlocks.RBMK_ROD_MOD.get(),
                        NtmBlocks.RBMK_CONTROL.get(),
                        NtmBlocks.RBMK_CONTROL_MOD.get(),
                        NtmBlocks.RBMK_CONTROL_AUTO.get(),
                        NtmBlocks.RBMK_BLANK.get(),
                        NtmBlocks.RBMK_REFLECTOR.get(),
                        NtmBlocks.RBMK_ABSORBER.get(),
                        NtmBlocks.RBMK_MODERATOR.get(),
                        NtmBlocks.RBMK_BOILER.get(),
                        NtmBlocks.RBMK_HEATER.get(),
                        NtmBlocks.RBMK_COOLER.get(),
                        NtmBlocks.RBMK_STORAGE.get(),
                        NtmBlocks.RBMK_OUTGASSER.get(),
                        NtmBlocks.RBMK_LOADER.get(),
                        NtmBlocks.RBMK_CONSOLE.get(),
                        NtmBlocks.RBMK_CRANE_CONSOLE.get(),
                        NtmBlocks.RBMK_AUTOLOADER.get(),
                        NtmBlocks.PRIBRIS.get(),
                        NtmBlocks.PRIBRIS_BURNING.get(),
                        NtmBlocks.PRIBRIS_RADIATING.get(),
                        NtmBlocks.CORIUM_BLOCK.get(),
                        NtmBlocks.MACHINE_BATTERY_REDD.get(),
                        NtmBlocks.MACHINE_BATTERY_SOCKET.get(),
                        NtmBlocks.MACHINE_ASSEMBLY_MACHINE.get(),
                        NtmBlocks.LAUNCH_PAD.get(),
                        NtmBlocks.LAUNCH_PAD_LARGE.get(),
                        NtmBlocks.SOYUZ_LAUNCHER.get(),
                        NtmBlocks.MACHINE_RADAR.get(),
                        NtmBlocks.MACHINE_RADAR_LARGE.get(),
                        NtmBlocks.MACHINE_SATLINKER.get(),
                        NtmBlocks.ANVIL.get(),
                        NtmBlocks.STONE_CRACKED.get(),
                        NtmBlocks.BOBBLEHEAD.get(),
                        NtmBlocks.GRAVEL_OBSIDIAN.get(),
                        NtmBlocks.SELLAFIELD_BEDROCK.get(),
                        NtmBlocks.CRASHED_BOMB.get(),
                        NtmBlocks.MINE_AP.get(),
                        NtmBlocks.MINE_HE.get(),
                        NtmBlocks.MINE_SHRAP.get(),
                        NtmBlocks.MINE_FAT.get(),
                        NtmBlocks.MINE_NAVAL.get(),
                        NtmBlocks.DET_CHARGE.get(),
                        NtmBlocks.DET_CORD.get(),
                        NtmBlocks.DET_NUKE.get(),
                        NtmBlocks.DET_MINER.get(),
                        NtmBlocks.BARREL_RED.get(),
                        NtmBlocks.BARREL_PINK.get(),
                        NtmBlocks.BARREL_LOX.get(),
                        NtmBlocks.BARREL_TAINT.get(),
                        NtmBlocks.GEIGER.get(),
                        NtmBlocks.MACHINE_ARC_WELDER.get(),
                        NtmBlocks.EMP_BOMB.get(),
                        NtmBlocks.RED_CABLE.get(),
                        NtmBlocks.FLUID_DUCT_NEO.get(),
                        NtmBlocks.PWR_CONTROLLER.get(),
                        NtmBlocks.VOLCANO_CORE.get(),
                        NtmBlocks.VOLCANO_RAD_CORE.get(),
                        NtmBlocks.OIL_PIPE.get(),
                        NtmBlocks.TAINT.get()
                );

        this.tag(BlockTags.ANVIL).add(NtmBlocks.ANVIL.get());

        this.tag(BlockTags.MINEABLE_WITH_AXE)
                .add(
                        NtmBlocks.WASTE_LOG.get(),
                        NtmBlocks.WASTE_PLANKS.get(),
                        NtmBlocks.FROZEN_LOG.get(),
                        NtmBlocks.FROZEN_PLANKS.get(),
                        // Material.wood in the original (ModBlocks.java:1872-1873)
                        NtmBlocks.RED_PYLON_MEDIUM_WOOD.get(),
                        NtmBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get()
                );

        this.tag(BlockTags.MINEABLE_WITH_SHOVEL)
                .add(
                        NtmBlocks.WASTE_EARTH.get(),
                        NtmBlocks.WASTE_MYCELIUM.get(),
                        NtmBlocks.WASTE_TRINITITE.get(),
                        NtmBlocks.WASTE_TRINITITE_RED.get(),
                        NtmBlocks.FROZEN_DIRT.get(),
                        NtmBlocks.FROZEN_GRASS.get(),
                        NtmBlocks.FALLOUT.get(),
                        NtmBlocks.MOON_TURF.get(),
                        NtmBlocks.BLOCK_RED_PHOSPHORUS.get(),
                        NtmBlocks.SAND_QUARTZ.get(),
                        NtmBlocks.SAND_BORON.get(),
                        NtmBlocks.SAND_LEAD.get(),
                        NtmBlocks.ORE_OIL_SAND.get(),
                        NtmBlocks.DIRT_OILY.get(),
                        NtmBlocks.SAND_OILY.get(),
                        NtmBlocks.SAND_RED_OILY.get(),
                        NtmBlocks.DIRT_DEAD.get(),
                        NtmBlocks.OIL_SPILL.get(),
                        NtmBlocks.BLOCK_SCRAP.get(),
                        NtmBlocks.BLOCK_FOAM.get(),
                        NtmBlocks.BLOCK_YELLOWCAKE.get(),
                        NtmBlocks.GRAVEL_DIAMOND.get()

                );

        this.tag(BlockTags.MINEABLE_WITH_HOE)
                .add(
                        NtmBlocks.WASTE_LEAVES.get(),
                        NtmBlocks.LEAVES_LAYER.get()
                );

        // Original BlockBeaconable, BlockHazard.makeBeaconable and BlockHazardFalling.makeBeaconable (ModBlocks.java:1341-1432):
        // the original's 65 beacon base blocks
        this.tag(BlockTags.BEACON_BASE_BLOCKS)
                .add(
                        NtmBlocks.BLOCK_URANIUM.get(),
                        NtmBlocks.BLOCK_U233.get(),
                        NtmBlocks.BLOCK_U235.get(),
                        NtmBlocks.BLOCK_U238.get(),
                        NtmBlocks.BLOCK_URANIUM_FUEL.get(),
                        NtmBlocks.BLOCK_THORIUM.get(),
                        NtmBlocks.BLOCK_THORIUM_FUEL.get(),
                        NtmBlocks.BLOCK_NEPTUNIUM.get(),
                        NtmBlocks.BLOCK_POLONIUM.get(),
                        NtmBlocks.BLOCK_MOX_FUEL.get(),
                        NtmBlocks.BLOCK_PLUTONIUM.get(),
                        NtmBlocks.BLOCK_PU238.get(),
                        NtmBlocks.BLOCK_PU239.get(),
                        NtmBlocks.BLOCK_PU240.get(),
                        NtmBlocks.BLOCK_PU_MIX.get(),
                        NtmBlocks.BLOCK_PLUTONIUM_FUEL.get(),
                        NtmBlocks.BLOCK_TITANIUM.get(),
                        NtmBlocks.BLOCK_SULFUR.get(),
                        NtmBlocks.BLOCK_NITER.get(),
                        NtmBlocks.BLOCK_COPPER.get(),
                        NtmBlocks.BLOCK_RED_COPPER.get(),
                        NtmBlocks.BLOCK_TUNGSTEN.get(),
                        NtmBlocks.BLOCK_ALUMINIUM.get(),
                        NtmBlocks.BLOCK_STEEL.get(),
                        NtmBlocks.BLOCK_TCALLOY.get(),
                        NtmBlocks.BLOCK_CDALLOY.get(),
                        NtmBlocks.BLOCK_LEAD.get(),
                        NtmBlocks.BLOCK_BISMUTH.get(),
                        NtmBlocks.BLOCK_CADMIUM.get(),
                        NtmBlocks.BLOCK_COLTAN.get(),
                        NtmBlocks.BLOCK_TANTALIUM.get(),
                        NtmBlocks.BLOCK_NIOBIUM.get(),
                        NtmBlocks.BLOCK_WASTE.get(),
                        NtmBlocks.BLOCK_WASTE_PAINTED.get(),
                        NtmBlocks.BLOCK_WASTE_VITRIFIED.get(),
                        NtmBlocks.BLOCK_BERYLLIUM.get(),
                        NtmBlocks.BLOCK_SCHRARANIUM.get(),
                        NtmBlocks.BLOCK_SCHRABIDIUM.get(),
                        NtmBlocks.BLOCK_SCHRABIDATE.get(),
                        NtmBlocks.BLOCK_SOLINIUM.get(),
                        NtmBlocks.BLOCK_SCHRABIDIUM_FUEL.get(),
                        NtmBlocks.BLOCK_EUPHEMIUM.get(),
                        NtmBlocks.BLOCK_DINEUTRONIUM.get(),
                        NtmBlocks.BLOCK_MAGNETIZED_TUNGSTEN.get(),
                        NtmBlocks.BLOCK_COMBINE_STEEL.get(),
                        NtmBlocks.BLOCK_DESH.get(),
                        NtmBlocks.BLOCK_DURA_STEEL.get(),
                        NtmBlocks.BLOCK_YELLOWCAKE.get(),
                        NtmBlocks.BLOCK_LITHIUM.get(),
                        NtmBlocks.BLOCK_LANTHANIUM.get(),
                        NtmBlocks.BLOCK_RA226.get(),
                        NtmBlocks.BLOCK_ACTINIUM.get(),
                        NtmBlocks.BLOCK_SLAG.get(),
                        NtmBlocks.BLOCK_BAKELITE.get(),
                        NtmBlocks.BLOCK_BORON.get(),
                        NtmBlocks.BLOCK_COBALT.get(),
                        NtmBlocks.BLOCK_FLUORITE.get(),
                        NtmBlocks.BLOCK_POLYMER.get(),
                        NtmBlocks.BLOCK_RED_PHOSPHORUS.get(),
                        NtmBlocks.BLOCK_RUBBER.get(),
                        NtmBlocks.BLOCK_STARMETAL.get(),
                        NtmBlocks.BLOCK_TRINITITE.get(),
                        NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get(),
                        NtmBlocks.BLOCK_ZIRCONIUM.get(),
                        NtmBlocks.BLOCK_AUSTRALIUM.get()
                );

        // Original BlockDragonProof (ModBlocks.java:1338)
        this.tag(BlockTags.DRAGON_IMMUNE).add(NtmBlocks.ORE_TIKITE.get());

        // Original BlockDeadPlant.java:34-36 also stands on waste earth, oily dirt and dead dirt; the oil bubbles place plant_dead
        // there, and vanilla dead bushes that already stand on dead dirt in existing worlds keep their soil
        this.tag(BlockTags.DEAD_BUSH_MAY_PLACE_ON).add(NtmBlocks.WASTE_EARTH.get(), NtmBlocks.DIRT_OILY.get(), NtmBlocks.DIRT_DEAD.get());

        // vanilla compat
        this.tag(BlockTags.STRIDER_WARM_BLOCKS).add(NtmBlocks.VOLCANIC_LAVA.get());
    }
}
