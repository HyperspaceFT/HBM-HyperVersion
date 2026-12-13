package com.hbm.blockentity;

import com.hbm.blockentity.bomb.*;
import com.hbm.blockentity.machine.*;
import com.hbm.blockentity.machine.boiler.MachineHeatBoilerBlockEntity;
import com.hbm.blockentity.machine.boiler.MachineIndustrialBoilerBlockEntity;
import com.hbm.blockentity.machine.heater.*;
import com.hbm.blockentity.machine.oil.MachineCatalyticCrackerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineCokerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineFractionTowerBlockEntity;
import com.hbm.blockentity.machine.oil.FractionSpacerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineFrackingTowerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineOilWellBlockEntity;
import com.hbm.blockentity.machine.oil.MachinePumpjackBlockEntity;
import com.hbm.blockentity.machine.oil.MachineRefineryBlockEntity;
import com.hbm.blockentity.machine.oil.MachineVacuumDistillBlockEntity;
import com.hbm.blockentity.machine.MachineRotaryFurnaceBlockEntity;
import com.hbm.blockentity.machine.rbmk.*;
import com.hbm.blockentity.machine.storage.*;
import com.hbm.blockentity.network.CableBaseBlockEntity;
import com.hbm.blockentity.network.CableGaugeBlockEntity;
import com.hbm.blockentity.network.ConnectorBlockEntity;
import com.hbm.blockentity.network.ConnectorSuperBlockEntity;
import com.hbm.blockentity.network.CraneBoxerBlockEntity;
import com.hbm.blockentity.network.CraneExtractorBlockEntity;
import com.hbm.blockentity.network.CraneGrabberBlockEntity;
import com.hbm.blockentity.network.CraneInserterBlockEntity;
import com.hbm.blockentity.network.CraneUnboxerBlockEntity;
import com.hbm.blockentity.network.CraneRouterBlockEntity;
import com.hbm.blockentity.network.CraneSplitterBlockEntity;
import com.hbm.blockentity.network.CranePartitionerBlockEntity;
import com.hbm.blockentity.network.FlowControlPumpBlockEntity;
import com.hbm.blockentity.network.NetworkSeparatorBlockEntity;
import com.hbm.blockentity.network.PipeAnchorBlockEntity;
import com.hbm.blockentity.network.PylonBlockEntity;
import com.hbm.blockentity.network.PylonLargeBlockEntity;
import com.hbm.blockentity.network.PylonMediumBlockEntity;
import com.hbm.blockentity.network.SubstationBlockEntity;
import com.hbm.blockentity.network.CablePaintableBlockEntity;
import com.hbm.blockentity.network.CableSwitchBlockEntity;
import com.hbm.blockentity.network.FluidCounterValveBlockEntity;
import com.hbm.blockentity.network.FluidValveBlockEntity;
import com.hbm.blockentity.network.MachineDetectorBlockEntity;
import com.hbm.blockentity.network.PipeBaseBlockEntity;
import com.hbm.blockentity.network.PipeGaugeBlockEntity;
import com.hbm.blockentity.network.PipePaintableBlockEntity;
import com.hbm.blockentity.network.RadioTorchReceiverBlockEntity;
import com.hbm.blockentity.network.RadioTorchRelayBlockEntity;
import com.hbm.blockentity.network.RadioTorchSenderBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.bomb.VolcanoBlock.VolcanoCoreBlockEntity;
import com.hbm.blocks.generic.BobbleBlock.BobbleBlockEntity;
import com.hbm.blocks.generic.PlushieBlock.PlushieBlockEntity;
import com.hbm.main.NuclearTechMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@SuppressWarnings("DataFlowIssue") // kill yourself
public class NtmBlockEntityTypes {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, NuclearTechMod.MODID);

    // Machines
    public static final Supplier<BlockEntityType<MachineSolderingStationBlockEntity>> MACHINE_SOLDERING_STATION = BLOCK_ENTITY_TYPES.register(
            "machine_soldering_station",
            () -> BlockEntityType.Builder.of(
                            MachineSolderingStationBlockEntity::new,
                            NtmBlocks.MACHINE_SOLDERING_STATION.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineArcWelderBlockEntity>> MACHINE_ARC_WELDER = BLOCK_ENTITY_TYPES.register(
            "machine_arc_welder",
            () -> BlockEntityType.Builder.of(
                            MachineArcWelderBlockEntity::new,
                            NtmBlocks.MACHINE_ARC_WELDER.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineArcFurnaceBlockEntity>> MACHINE_ARC_FURNACE = BLOCK_ENTITY_TYPES.register(
            "machine_arc_furnace",
            () -> BlockEntityType.Builder.of(
                            MachineArcFurnaceBlockEntity::new,
                            NtmBlocks.MACHINE_ARC_FURNACE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineHeatBoilerBlockEntity>> HEAT_BOILER = BLOCK_ENTITY_TYPES.register(
            "heat_boiler",
            () -> BlockEntityType.Builder.of(
                            MachineHeatBoilerBlockEntity::new,
                            NtmBlocks.HEAT_BOILER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineIndustrialBoilerBlockEntity>> MACHINE_INDUSTRIAL_BOILER = BLOCK_ENTITY_TYPES.register(
            "machine_industrial_boiler",
            () -> BlockEntityType.Builder.of(
                            MachineIndustrialBoilerBlockEntity::new,
                            NtmBlocks.MACHINE_INDUSTRIAL_BOILER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<HeaterFireboxBlockEntity>> HEATER_FIREBOX = BLOCK_ENTITY_TYPES.register(
            "heater_firebox",
            () -> BlockEntityType.Builder.of(
                            HeaterFireboxBlockEntity::new,
                            NtmBlocks.HEATER_FIREBOX.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineStirlingBlockEntity>> MACHINE_STIRLING = BLOCK_ENTITY_TYPES.register(
            "machine_stirling",
            () -> BlockEntityType.Builder.of(
                            MachineStirlingBlockEntity::new,
                            NtmBlocks.MACHINE_STIRLING.get(),
                            NtmBlocks.MACHINE_STIRLING_STEEL.get(),
                            NtmBlocks.MACHINE_STIRLING_CREATIVE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineSteamEngineBlockEntity>> MACHINE_STEAM_ENGINE = BLOCK_ENTITY_TYPES.register(
            "machine_steam_engine",
            () -> BlockEntityType.Builder.of(
                            MachineSteamEngineBlockEntity::new,
                            NtmBlocks.MACHINE_STEAM_ENGINE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachinePumpElectricBlockEntity>> PUMP_ELECTRIC = BLOCK_ENTITY_TYPES.register(
            "pump_electric",
            () -> BlockEntityType.Builder.of(
                            MachinePumpElectricBlockEntity::new,
                            NtmBlocks.PUMP_ELECTRIC.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineCondenserBlockEntity>> MACHINE_CONDENSER = BLOCK_ENTITY_TYPES.register(
            "machine_condenser",
            () -> BlockEntityType.Builder.of(
                            MachineCondenserBlockEntity::new,
                            NtmBlocks.MACHINE_CONDENSER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<HeaterOvenBlockEntity>> HEATER_OVEN = BLOCK_ENTITY_TYPES.register(
            "heater_oven",
            () -> BlockEntityType.Builder.of(
                            HeaterOvenBlockEntity::new,
                            NtmBlocks.HEATER_OVEN.get())
                    .build(null));

    public static final Supplier<BlockEntityType<HeaterOilburnerBlockEntity>> HEATER_OILBURNER = BLOCK_ENTITY_TYPES.register(
            "heater_oilburner",
            () -> BlockEntityType.Builder.of(
                            HeaterOilburnerBlockEntity::new,
                            NtmBlocks.HEATER_OILBURNER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<HeaterElectricBlockEntity>> HEATER_ELECTRIC = BLOCK_ENTITY_TYPES.register(
            "heater_electric",
            () -> BlockEntityType.Builder.of(
                            HeaterElectricBlockEntity::new,
                            NtmBlocks.HEATER_ELECTRIC.get())
                    .build(null));

    public static final Supplier<BlockEntityType<HeaterHeatexBlockEntity>> HEATER_HEATEX = BLOCK_ENTITY_TYPES.register(
            "heater_heatex",
            () -> BlockEntityType.Builder.of(
                            HeaterHeatexBlockEntity::new,
                            NtmBlocks.HEATER_HEATEX.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineShredderBlockEntity>> MACHINE_SHREDDER = BLOCK_ENTITY_TYPES.register(
            "machine_shredder",
            () -> BlockEntityType.Builder.of(
                            MachineShredderBlockEntity::new,
                            NtmBlocks.MACHINE_SHREDDER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineElectricFurnaceBlockEntity>> MACHINE_ELECTRIC_FURNACE = BLOCK_ENTITY_TYPES.register(
            "machine_electric_furnace",
            () -> BlockEntityType.Builder.of(
                            MachineElectricFurnaceBlockEntity::new,
                            NtmBlocks.MACHINE_ELECTRIC_FURNACE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<ReactorZirnoxBlockEntity>> REACTOR_ZIRNOX = BLOCK_ENTITY_TYPES.register("machine_zirnox", () -> BlockEntityType.Builder.of(ReactorZirnoxBlockEntity::new, NtmBlocks.REACTOR_ZIRNOX.get()).build(null));
    public static final Supplier<BlockEntityType<ZirnoxDestroyedBlockEntity>> ZIRNOX_DESTROYED = BLOCK_ENTITY_TYPES.register("zirnox_destroyed", () -> BlockEntityType.Builder.of(ZirnoxDestroyedBlockEntity::new, NtmBlocks.ZIRNOX_DESTROYED.get()).build(null));

    public static final Supplier<BlockEntityType<RBMKBlankBlockEntity>> RBMK_BLANK = BLOCK_ENTITY_TYPES.register("rbmk_blank", () -> BlockEntityType.Builder.of(RBMKBlankBlockEntity::new, NtmBlocks.RBMK_BLANK.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKReflectorBlockEntity>> RBMK_REFLECTOR = BLOCK_ENTITY_TYPES.register("rbmk_reflector", () -> BlockEntityType.Builder.of(RBMKReflectorBlockEntity::new, NtmBlocks.RBMK_REFLECTOR.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKAbsorberBlockEntity>> RBMK_ABSORBER = BLOCK_ENTITY_TYPES.register("rbmk_absorber", () -> BlockEntityType.Builder.of(RBMKAbsorberBlockEntity::new, NtmBlocks.RBMK_ABSORBER.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKModeratorBlockEntity>> RBMK_MODERATOR = BLOCK_ENTITY_TYPES.register("rbmk_moderator", () -> BlockEntityType.Builder.of(RBMKModeratorBlockEntity::new, NtmBlocks.RBMK_MODERATOR.get()).build(null));
    // One type for both fuel channels, as the original's single TileEntityRBMKRod (TileMappings "tileentity_rbmk_rod").
    public static final Supplier<BlockEntityType<RBMKRodBlockEntity>> RBMK_ROD = BLOCK_ENTITY_TYPES.register("rbmk_rod", () -> BlockEntityType.Builder.of(RBMKRodBlockEntity::new, NtmBlocks.RBMK_ROD.get(), NtmBlocks.RBMK_ROD_MOD.get()).build(null));
    // One type for both manual control rods, as the original's single TileEntityRBMKControlManual.
    public static final Supplier<BlockEntityType<RBMKControlManualBlockEntity>> RBMK_CONTROL = BLOCK_ENTITY_TYPES.register("rbmk_control", () -> BlockEntityType.Builder.of(RBMKControlManualBlockEntity::new, NtmBlocks.RBMK_CONTROL.get(), NtmBlocks.RBMK_CONTROL_MOD.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKControlAutoBlockEntity>> RBMK_CONTROL_AUTO = BLOCK_ENTITY_TYPES.register("rbmk_control_auto", () -> BlockEntityType.Builder.of(RBMKControlAutoBlockEntity::new, NtmBlocks.RBMK_CONTROL_AUTO.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKBoilerBlockEntity>> RBMK_BOILER = BLOCK_ENTITY_TYPES.register("rbmk_boiler", () -> BlockEntityType.Builder.of(RBMKBoilerBlockEntity::new, NtmBlocks.RBMK_BOILER.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKHeaterBlockEntity>> RBMK_HEATER = BLOCK_ENTITY_TYPES.register("rbmk_heater", () -> BlockEntityType.Builder.of(RBMKHeaterBlockEntity::new, NtmBlocks.RBMK_HEATER.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKCoolerBlockEntity>> RBMK_COOLER = BLOCK_ENTITY_TYPES.register("rbmk_cooler", () -> BlockEntityType.Builder.of(RBMKCoolerBlockEntity::new, NtmBlocks.RBMK_COOLER.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKStorageBlockEntity>> RBMK_STORAGE = BLOCK_ENTITY_TYPES.register("rbmk_storage", () -> BlockEntityType.Builder.of(RBMKStorageBlockEntity::new, NtmBlocks.RBMK_STORAGE.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKOutgasserBlockEntity>> RBMK_OUTGASSER = BLOCK_ENTITY_TYPES.register("rbmk_outgasser", () -> BlockEntityType.Builder.of(RBMKOutgasserBlockEntity::new, NtmBlocks.RBMK_OUTGASSER.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKConsoleBlockEntity>> RBMK_CONSOLE = BLOCK_ENTITY_TYPES.register("rbmk_console", () -> BlockEntityType.Builder.of(RBMKConsoleBlockEntity::new, NtmBlocks.RBMK_CONSOLE.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKCraneConsoleBlockEntity>> RBMK_CRANE_CONSOLE = BLOCK_ENTITY_TYPES.register("rbmk_crane_console", () -> BlockEntityType.Builder.of(RBMKCraneConsoleBlockEntity::new, NtmBlocks.RBMK_CRANE_CONSOLE.get()).build(null));
    public static final Supplier<BlockEntityType<RBMKAutoloaderBlockEntity>> RBMK_AUTOLOADER = BLOCK_ENTITY_TYPES.register("rbmk_autoloader", () -> BlockEntityType.Builder.of(RBMKAutoloaderBlockEntity::new, NtmBlocks.RBMK_AUTOLOADER.get()).build(null));

    public static final Supplier<BlockEntityType<CraneInserterBlockEntity>> CRANE_INSERTER = BLOCK_ENTITY_TYPES.register("crane_inserter", () -> BlockEntityType.Builder.of(CraneInserterBlockEntity::new, NtmBlocks.CRANE_INSERTER.get()).build(null));
    public static final Supplier<BlockEntityType<CraneExtractorBlockEntity>> CRANE_EXTRACTOR = BLOCK_ENTITY_TYPES.register("crane_extractor", () -> BlockEntityType.Builder.of(CraneExtractorBlockEntity::new, NtmBlocks.CRANE_EXTRACTOR.get()).build(null));
    public static final Supplier<BlockEntityType<CraneGrabberBlockEntity>> CRANE_GRABBER = BLOCK_ENTITY_TYPES.register("crane_grabber", () -> BlockEntityType.Builder.of(CraneGrabberBlockEntity::new, NtmBlocks.CRANE_GRABBER.get()).build(null));
    public static final Supplier<BlockEntityType<CraneBoxerBlockEntity>> CRANE_BOXER = BLOCK_ENTITY_TYPES.register("crane_boxer", () -> BlockEntityType.Builder.of(CraneBoxerBlockEntity::new, NtmBlocks.CRANE_BOXER.get()).build(null));
    public static final Supplier<BlockEntityType<CraneUnboxerBlockEntity>> CRANE_UNBOXER = BLOCK_ENTITY_TYPES.register("crane_unboxer", () -> BlockEntityType.Builder.of(CraneUnboxerBlockEntity::new, NtmBlocks.CRANE_UNBOXER.get()).build(null));
    public static final Supplier<BlockEntityType<CraneRouterBlockEntity>> CRANE_ROUTER = BLOCK_ENTITY_TYPES.register("crane_router", () -> BlockEntityType.Builder.of(CraneRouterBlockEntity::new, NtmBlocks.CRANE_ROUTER.get()).build(null));
    public static final Supplier<BlockEntityType<CraneSplitterBlockEntity>> CRANE_SPLITTER = BLOCK_ENTITY_TYPES.register("crane_splitter", () -> BlockEntityType.Builder.of(CraneSplitterBlockEntity::new, NtmBlocks.CRANE_SPLITTER.get()).build(null));
    public static final Supplier<BlockEntityType<CranePartitionerBlockEntity>> CRANE_PARTITIONER = BLOCK_ENTITY_TYPES.register("crane_partitioner", () -> BlockEntityType.Builder.of(CranePartitionerBlockEntity::new, NtmBlocks.CRANE_PARTITIONER.get()).build(null));

    public static final Supplier<BlockEntityType<RadioTorchReceiverBlockEntity>> RADIO_TORCH_RECEIVER = BLOCK_ENTITY_TYPES.register("radio_torch_receiver", () -> BlockEntityType.Builder.of(RadioTorchReceiverBlockEntity::new, NtmBlocks.RADIO_TORCH_RECEIVER.get()).build(null));
    public static final Supplier<BlockEntityType<RadioTorchSenderBlockEntity>> RADIO_TORCH_SENDER = BLOCK_ENTITY_TYPES.register("radio_torch_sender", () -> BlockEntityType.Builder.of(RadioTorchSenderBlockEntity::new, NtmBlocks.RADIO_TORCH_SENDER.get()).build(null));
    public static final Supplier<BlockEntityType<RadioTorchRelayBlockEntity>> RADIO_TORCH_RELAY = BLOCK_ENTITY_TYPES.register("radio_torch_relay", () -> BlockEntityType.Builder.of(RadioTorchRelayBlockEntity::new, NtmBlocks.RADIO_TORCH_RELAY.get()).build(null));

    public static final Supplier<BlockEntityType<MachineOilWellBlockEntity>> MACHINE_OIL_WELL = BLOCK_ENTITY_TYPES.register("machine_oil_well", () -> BlockEntityType.Builder.of(MachineOilWellBlockEntity::new, NtmBlocks.MACHINE_WELL.get()).build(null));
    public static final Supplier<BlockEntityType<MachinePumpjackBlockEntity>> MACHINE_PUMPJACK = BLOCK_ENTITY_TYPES.register("machine_pumpjack", () -> BlockEntityType.Builder.of(MachinePumpjackBlockEntity::new, NtmBlocks.MACHINE_PUMPJACK.get()).build(null));
    public static final Supplier<BlockEntityType<MachineFrackingTowerBlockEntity>> MACHINE_FRACKING_TOWER = BLOCK_ENTITY_TYPES.register("machine_fracking_tower", () -> BlockEntityType.Builder.of(MachineFrackingTowerBlockEntity::new, NtmBlocks.MACHINE_FRACKING_TOWER.get()).build(null));

    public static final Supplier<BlockEntityType<MachineVacuumDistillBlockEntity>> MACHINE_VACUUM_DISTILL = BLOCK_ENTITY_TYPES.register("machine_vacuum_distill", () -> BlockEntityType.Builder.of(MachineVacuumDistillBlockEntity::new, NtmBlocks.MACHINE_VACUUM_DISTILL.get()).build(null));
    public static final Supplier<BlockEntityType<MachineRotaryFurnaceBlockEntity>> MACHINE_ROTARY_FURNACE = BLOCK_ENTITY_TYPES.register("machine_rotary_furnace", () -> BlockEntityType.Builder.of(MachineRotaryFurnaceBlockEntity::new, NtmBlocks.MACHINE_ROTARY_FURNACE.get()).build(null));

    public static final Supplier<BlockEntityType<MachineRefineryBlockEntity>> MACHINE_REFINERY = BLOCK_ENTITY_TYPES.register(
            "machine_refinery",
            () -> BlockEntityType.Builder.of(
                            MachineRefineryBlockEntity::new,
                            NtmBlocks.MACHINE_REFINERY.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineCatalyticCrackerBlockEntity>> MACHINE_CATALYTIC_CRACKER = BLOCK_ENTITY_TYPES.register(
            "machine_catalytic_cracker",
            () -> BlockEntityType.Builder.of(
                            MachineCatalyticCrackerBlockEntity::new,
                            NtmBlocks.MACHINE_CATALYTIC_CRACKER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineFractionTowerBlockEntity>> MACHINE_FRACTION_TOWER = BLOCK_ENTITY_TYPES.register(
            "machine_fraction_tower",
            () -> BlockEntityType.Builder.of(MachineFractionTowerBlockEntity::new, NtmBlocks.MACHINE_FRACTION_TOWER.get()).build(null));
    public static final Supplier<BlockEntityType<FractionSpacerBlockEntity>> FRACTION_SPACER = BLOCK_ENTITY_TYPES.register(
            "fraction_spacer",
            () -> BlockEntityType.Builder.of(FractionSpacerBlockEntity::new, NtmBlocks.FRACTION_SPACER.get()).build(null));

    public static final Supplier<BlockEntityType<MachineFurnaceCombinationBlockEntity>> FURNACE_COMBINATION = BLOCK_ENTITY_TYPES.register(
            "furnace_combination",
            () -> BlockEntityType.Builder.of(
                            MachineFurnaceCombinationBlockEntity::new,
                            NtmBlocks.FURNACE_COMBINATION.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineCrucibleBlockEntity>> MACHINE_CRUCIBLE = BLOCK_ENTITY_TYPES.register(
            "machine_crucible",
            () -> BlockEntityType.Builder.of(
                            MachineCrucibleBlockEntity::new,
                            NtmBlocks.MACHINE_CRUCIBLE.get())
                    .build(null));
    public static final Supplier<BlockEntityType<FoundryMoldBlockEntity>> FOUNDRY_MOLD = BLOCK_ENTITY_TYPES.register(
            "foundry_mold",
            () -> BlockEntityType.Builder.of(
                            FoundryMoldBlockEntity::new,
                            NtmBlocks.FOUNDRY_MOLD.get())
                    .build(null));
    public static final Supplier<BlockEntityType<FoundryChannelBlockEntity>> FOUNDRY_CHANNEL = BLOCK_ENTITY_TYPES.register(
            "foundry_channel",
            () -> BlockEntityType.Builder.of(
                            FoundryChannelBlockEntity::new,
                            NtmBlocks.FOUNDRY_CHANNEL.get())
                    .build(null));
    public static final Supplier<BlockEntityType<FoundryTankBlockEntity>> FOUNDRY_TANK = BLOCK_ENTITY_TYPES.register(
            "foundry_tank",
            () -> BlockEntityType.Builder.of(
                            FoundryTankBlockEntity::new,
                            NtmBlocks.FOUNDRY_TANK.get())
                    .build(null));
    public static final Supplier<BlockEntityType<FoundryOutletBlockEntity>> FOUNDRY_OUTLET = BLOCK_ENTITY_TYPES.register(
            "foundry_outlet",
            () -> BlockEntityType.Builder.of(
                            FoundryOutletBlockEntity::new,
                            NtmBlocks.FOUNDRY_OUTLET.get())
                    .build(null));
    public static final Supplier<BlockEntityType<FoundryBasinBlockEntity>> FOUNDRY_BASIN = BLOCK_ENTITY_TYPES.register(
            "foundry_basin",
            () -> BlockEntityType.Builder.of(
                            FoundryBasinBlockEntity::new,
                            NtmBlocks.FOUNDRY_BASIN.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineBlastFurnaceBlockEntity>> MACHINE_BLAST_FURNACE = BLOCK_ENTITY_TYPES.register(
            "machine_blast_furnace",
            () -> BlockEntityType.Builder.of(
                            MachineBlastFurnaceBlockEntity::new,
                            NtmBlocks.MACHINE_BLAST_FURNACE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineCompressorBlockEntity>> MACHINE_COMPRESSOR = BLOCK_ENTITY_TYPES.register(
            "machine_compressor",
            () -> BlockEntityType.Builder.of(MachineCompressorBlockEntity::new, NtmBlocks.MACHINE_COMPRESSOR.get()).build(null));

    public static final Supplier<BlockEntityType<MachineCokerBlockEntity>> MACHINE_COKER = BLOCK_ENTITY_TYPES.register(
            "machine_coker",
            () -> BlockEntityType.Builder.of(MachineCokerBlockEntity::new, NtmBlocks.MACHINE_COKER.get()).build(null));

    public static final Supplier<BlockEntityType<MachineMixerBlockEntity>> MACHINE_MIXER = BLOCK_ENTITY_TYPES.register(
            "machine_mixer",
            () -> BlockEntityType.Builder.of(MachineMixerBlockEntity::new, NtmBlocks.MACHINE_MIXER.get()).build(null));

    public static final Supplier<BlockEntityType<MachineCombustionEngineBlockEntity>> MACHINE_COMBUSTION_ENGINE = BLOCK_ENTITY_TYPES.register(
            "machine_combustion_engine",
            () -> BlockEntityType.Builder.of(MachineCombustionEngineBlockEntity::new, NtmBlocks.MACHINE_COMBUSTION_ENGINE.get()).build(null));

    public static final Supplier<BlockEntityType<MachineTurbofanBlockEntity>> MACHINE_TURBOFAN = BLOCK_ENTITY_TYPES.register(
            "machine_turbofan",
            () -> BlockEntityType.Builder.of(MachineTurbofanBlockEntity::new, NtmBlocks.MACHINE_TURBOFAN.get()).build(null));

    public static final Supplier<BlockEntityType<MachineCrystallizerBlockEntity>> MACHINE_CRYSTALLIZER = BLOCK_ENTITY_TYPES.register(
            "machine_crystallizer",
            () -> BlockEntityType.Builder.of(MachineCrystallizerBlockEntity::new, NtmBlocks.MACHINE_CRYSTALLIZER.get()).build(null));

    public static final Supplier<BlockEntityType<MachineWasteDrumBlockEntity>> MACHINE_WASTE_DRUM = BLOCK_ENTITY_TYPES.register(
            "machine_waste_drum",
            () -> BlockEntityType.Builder.of(MachineWasteDrumBlockEntity::new, NtmBlocks.MACHINE_WASTE_DRUM.get()).build(null));

    public static final Supplier<BlockEntityType<MachineDieselBlockEntity>> MACHINE_DIESEL = BLOCK_ENTITY_TYPES.register(
            "machine_diesel",
            () -> BlockEntityType.Builder.of(
                            MachineDieselBlockEntity::new,
                            NtmBlocks.MACHINE_DIESEL.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineRTGBlockEntity>> MACHINE_RTG = BLOCK_ENTITY_TYPES.register(
            "machine_rtg",
            () -> BlockEntityType.Builder.of(
                            MachineRTGBlockEntity::new,
                            NtmBlocks.MACHINE_RTG.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineWoodBurnerBlockEntity>> MACHINE_WOOD_BURNER = BLOCK_ENTITY_TYPES.register(
            "machine_wood_burner",
            () -> BlockEntityType.Builder.of(
                            MachineWoodBurnerBlockEntity::new,
                            NtmBlocks.MACHINE_WOOD_BURNER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineCentrifugeBlockEntity>> MACHINE_CENTRIFUGE = BLOCK_ENTITY_TYPES.register(
            "machine_centrifuge",
            () -> BlockEntityType.Builder.of(
                            MachineCentrifugeBlockEntity::new,
                            NtmBlocks.MACHINE_CENTRIFUGE.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineGasCentrifugeBlockEntity>> MACHINE_GAS_CENTRIFUGE = BLOCK_ENTITY_TYPES.register(
            "machine_gas_centrifuge",
            () -> BlockEntityType.Builder.of(
                            MachineGasCentrifugeBlockEntity::new,
                            NtmBlocks.MACHINE_GAS_CENTRIFUGE.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineChemicalPlantBlockEntity>> MACHINE_CHEMICAL_PLANT = BLOCK_ENTITY_TYPES.register(
            "machine_chemical_plant",
            () -> BlockEntityType.Builder.of(
                            MachineChemicalPlantBlockEntity::new,
                            NtmBlocks.MACHINE_CHEMICAL_PLANT.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachinePUREXBlockEntity>> MACHINE_PUREX = BLOCK_ENTITY_TYPES.register(
            "machine_purex",
            () -> BlockEntityType.Builder.of(
                            MachinePUREXBlockEntity::new,
                            NtmBlocks.MACHINE_PUREX.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineElectrolyserBlockEntity>> MACHINE_ELECTROLYSER = BLOCK_ENTITY_TYPES.register(
            "machine_electrolyser",
            () -> BlockEntityType.Builder.of(
                            MachineElectrolyserBlockEntity::new,
                            NtmBlocks.MACHINE_ELECTROLYSER.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineCyclotronBlockEntity>> MACHINE_CYCLOTRON = BLOCK_ENTITY_TYPES.register(
            "machine_cyclotron",
            () -> BlockEntityType.Builder.of(
                            MachineCyclotronBlockEntity::new,
                            NtmBlocks.MACHINE_CYCLOTRON.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineDeuteriumExtractorBlockEntity>> MACHINE_DEUTERIUM_EXTRACTOR = BLOCK_ENTITY_TYPES.register(
            "machine_deuterium_extractor",
            () -> BlockEntityType.Builder.of(
                            MachineDeuteriumExtractorBlockEntity::new,
                            NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get())
                    .build(null));
    public static final Supplier<BlockEntityType<MachineDeuteriumTowerBlockEntity>> MACHINE_DEUTERIUM_TOWER = BLOCK_ENTITY_TYPES.register(
            "machine_deuterium_tower",
            () -> BlockEntityType.Builder.of(
                            MachineDeuteriumTowerBlockEntity::new,
                            NtmBlocks.MACHINE_DEUTERIUM_TOWER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<BarrelBlockEntity>> BARREL = BLOCK_ENTITY_TYPES.register(
            "barrel",
            () -> BlockEntityType.Builder.of(
                            BarrelBlockEntity::new,
                            NtmBlocks.BARREL_PLASTIC.get(),
                            NtmBlocks.BARREL_STEEL.get(),
                            NtmBlocks.BARREL_CORRODED.get(),
                            NtmBlocks.BARREL_TCALLOY.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineSatLinkerBlockEntity>> MACHINE_SATLINKER = BLOCK_ENTITY_TYPES.register(
            "machine_satlinker",
            () -> BlockEntityType.Builder.of(
                            MachineSatLinkerBlockEntity::new,
                            NtmBlocks.MACHINE_SATLINKER.get())
                    .build(null));

    public static final Supplier<BlockEntityType<CrateIronBlockEntity>> CRATE_IRON = BLOCK_ENTITY_TYPES.register(
            "crate_iron",
            () -> BlockEntityType.Builder.of(
                            CrateIronBlockEntity::new,
                            NtmBlocks.CRATE_IRON.get())
                    .build(null));
    public static final Supplier<BlockEntityType<CrateTungstenBlockEntity>> CRATE_TUNGSTEN = BLOCK_ENTITY_TYPES.register(
            "crate_tungsten",
            () -> BlockEntityType.Builder.of(
                            CrateTungstenBlockEntity::new,
                            NtmBlocks.CRATE_TUNGSTEN.get())
                    .build(null));
    public static final Supplier<BlockEntityType<CrateSteelBlockEntity>> CRATE_STEEL = BLOCK_ENTITY_TYPES.register(
            "crate_steel",
            () -> BlockEntityType.Builder.of(
                            CrateSteelBlockEntity::new,
                            NtmBlocks.CRATE_STEEL.get())
                    .build(null));
    public static final Supplier<BlockEntityType<CrateDeshBlockEntity>> CRATE_DESH = BLOCK_ENTITY_TYPES.register(
            "crate_desh",
            () -> BlockEntityType.Builder.of(
                            CrateDeshBlockEntity::new,
                            NtmBlocks.CRATE_DESH.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachinePressBlockEntity>> PRESS = BLOCK_ENTITY_TYPES.register("press", () -> BlockEntityType.Builder.of(MachinePressBlockEntity::new, NtmBlocks.MACHINE_PRESS.get()).build(null));

    public static final Supplier<BlockEntityType<MachineFluidTankBlockEntity>> FLUID_TANK = BLOCK_ENTITY_TYPES.register("fluid_tank", () -> BlockEntityType.Builder.of(MachineFluidTankBlockEntity::new, NtmBlocks.MACHINE_FLUID_TANK.get()).build(null));
    public static final Supplier<BlockEntityType<ChungusBlockEntity>> MACHINE_CHUNGUS = BLOCK_ENTITY_TYPES.register("machine_chungus", () -> BlockEntityType.Builder.of(ChungusBlockEntity::new, NtmBlocks.MACHINE_CHUNGUS.get()).build(null));
    public static final Supplier<BlockEntityType<MachineIndustrialTurbineBlockEntity>> MACHINE_INDUSTRIAL_TURBINE = BLOCK_ENTITY_TYPES.register("machine_industrial_turbine", () -> BlockEntityType.Builder.of(MachineIndustrialTurbineBlockEntity::new, NtmBlocks.MACHINE_INDUSTRIAL_TURBINE.get()).build(null));

    public static final Supplier<BlockEntityType<BatterySocketBlockEntity>> BATTERY_SOCKET = BLOCK_ENTITY_TYPES.register(
            "battery_socket",
            () -> BlockEntityType.Builder.of(
                            BatterySocketBlockEntity::new,
                            NtmBlocks.MACHINE_BATTERY_SOCKET.get())
                    .build(null));

    public static final Supplier<BlockEntityType<BatteryREDDBlockEntity>> BATTERY_REDD = BLOCK_ENTITY_TYPES.register(
            "battery_redd",
            () -> BlockEntityType.Builder.of(
                            BatteryREDDBlockEntity::new,
                            NtmBlocks.MACHINE_BATTERY_REDD.get())
                    .build(null));

    public static final Supplier<BlockEntityType<MachineAssemblyMachineBlockEntity>> ASSEMBLY_MACHINE = BLOCK_ENTITY_TYPES.register(
            "assembly_machine",
            () -> BlockEntityType.Builder.of(
                            MachineAssemblyMachineBlockEntity::new,
                            NtmBlocks.MACHINE_ASSEMBLY_MACHINE.get())
                    .build(null));

    public static final Supplier<BlockEntityType<ProxyComboBlockEntity>> PROXY_COMBO = BLOCK_ENTITY_TYPES.register("proxy_combo", () -> BlockEntityType.Builder.of(ProxyComboBlockEntity::new).build(null));

    public static final Supplier<BlockEntityType<BobbleBlockEntity>> BOBBLEHEAD = BLOCK_ENTITY_TYPES.register("bobblehead", () -> BlockEntityType.Builder.of(BobbleBlockEntity::new, NtmBlocks.BOBBLEHEAD.get()).build(null));
    public static final Supplier<BlockEntityType<PlushieBlockEntity>> PLUSHIE = BLOCK_ENTITY_TYPES.register("plushie", () -> BlockEntityType.Builder.of(PlushieBlockEntity::new, NtmBlocks.PLUSHIE.get()).build(null));

    public static final Supplier<BlockEntityType<CableBaseBlockEntity>> NETWORK_CABLE = BLOCK_ENTITY_TYPES.register("network_cable", () -> BlockEntityType.Builder.of(CableBaseBlockEntity::new, NtmBlocks.RED_CABLE.get(), NtmBlocks.RED_WIRE_COATED.get()).build(null));
    public static final Supplier<BlockEntityType<PipeBaseBlockEntity>> FLUID_DUCT = BLOCK_ENTITY_TYPES.register("fluid_duct", () -> BlockEntityType.Builder.of(PipeBaseBlockEntity::new, NtmBlocks.FLUID_DUCT_NEO.get()).build(null));
    public static final Supplier<BlockEntityType<CableSwitchBlockEntity>> CABLE_SWITCH = BLOCK_ENTITY_TYPES.register("cable_switch", () -> BlockEntityType.Builder.of(CableSwitchBlockEntity::new, NtmBlocks.CABLE_SWITCH.get(), NtmBlocks.CABLE_DETECTOR.get()).build(null));
    public static final Supplier<BlockEntityType<CableGaugeBlockEntity>> CABLE_GAUGE = BLOCK_ENTITY_TYPES.register("cable_gauge", () -> BlockEntityType.Builder.of(CableGaugeBlockEntity::new, NtmBlocks.RED_CABLE_GAUGE.get()).build(null));
    public static final Supplier<BlockEntityType<CablePaintableBlockEntity>> CABLE_PAINTABLE = BLOCK_ENTITY_TYPES.register("cable_paintable", () -> BlockEntityType.Builder.of(CablePaintableBlockEntity::new, NtmBlocks.RED_CABLE_PAINTABLE.get()).build(null));
    public static final Supplier<BlockEntityType<MachineDetectorBlockEntity>> MACHINE_DETECTOR = BLOCK_ENTITY_TYPES.register("machine_detector", () -> BlockEntityType.Builder.of(MachineDetectorBlockEntity::new, NtmBlocks.MACHINE_DETECTOR.get()).build(null));
    public static final Supplier<BlockEntityType<PipePaintableBlockEntity>> FLUID_DUCT_PAINTABLE = BLOCK_ENTITY_TYPES.register("fluid_duct_paintable", () -> BlockEntityType.Builder.of(PipePaintableBlockEntity::new, NtmBlocks.FLUID_DUCT_PAINTABLE.get()).build(null));
    public static final Supplier<BlockEntityType<PipeGaugeBlockEntity>> FLUID_DUCT_GAUGE = BLOCK_ENTITY_TYPES.register("fluid_duct_gauge", () -> BlockEntityType.Builder.of(PipeGaugeBlockEntity::new, NtmBlocks.FLUID_DUCT_GAUGE.get()).build(null));
    public static final Supplier<BlockEntityType<FluidValveBlockEntity>> FLUID_VALVE = BLOCK_ENTITY_TYPES.register("fluid_valve", () -> BlockEntityType.Builder.of(FluidValveBlockEntity::new, NtmBlocks.FLUID_VALVE.get(), NtmBlocks.FLUID_SWITCH.get()).build(null));
    public static final Supplier<BlockEntityType<FluidCounterValveBlockEntity>> FLUID_COUNTER_VALVE = BLOCK_ENTITY_TYPES.register("fluid_counter_valve", () -> BlockEntityType.Builder.of(FluidCounterValveBlockEntity::new, NtmBlocks.FLUID_COUNTER_VALVE.get()).build(null));

    public static final Supplier<BlockEntityType<PylonBlockEntity>> PYLON = BLOCK_ENTITY_TYPES.register("pylon", () -> BlockEntityType.Builder.of(PylonBlockEntity::new, NtmBlocks.RED_PYLON.get(), NtmBlocks.RED_PYLON_STEEL.get()).build(null));
    public static final Supplier<BlockEntityType<PylonMediumBlockEntity>> PYLON_MEDIUM = BLOCK_ENTITY_TYPES.register("pylon_medium", () -> BlockEntityType.Builder.of(PylonMediumBlockEntity::new, NtmBlocks.RED_PYLON_MEDIUM_WOOD.get(), NtmBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(), NtmBlocks.RED_PYLON_MEDIUM_STEEL.get(), NtmBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get()).build(null));
    public static final Supplier<BlockEntityType<PylonLargeBlockEntity>> PYLON_LARGE = BLOCK_ENTITY_TYPES.register("pylon_large", () -> BlockEntityType.Builder.of(PylonLargeBlockEntity::new, NtmBlocks.RED_PYLON_LARGE.get()).build(null));
    public static final Supplier<BlockEntityType<SubstationBlockEntity>> SUBSTATION = BLOCK_ENTITY_TYPES.register("substation", () -> BlockEntityType.Builder.of(SubstationBlockEntity::new, NtmBlocks.SUBSTATION.get()).build(null));
    public static final Supplier<BlockEntityType<ConnectorBlockEntity>> CONNECTOR = BLOCK_ENTITY_TYPES.register("connector", () -> BlockEntityType.Builder.of(ConnectorBlockEntity::new, NtmBlocks.RED_CONNECTOR.get()).build(null));
    public static final Supplier<BlockEntityType<ConnectorSuperBlockEntity>> CONNECTOR_SUPER = BLOCK_ENTITY_TYPES.register("connector_super", () -> BlockEntityType.Builder.of(ConnectorSuperBlockEntity::new, NtmBlocks.RED_CONNECTOR_SUPER.get()).build(null));
    public static final Supplier<BlockEntityType<PipeAnchorBlockEntity>> PIPE_ANCHOR = BLOCK_ENTITY_TYPES.register("pipe_anchor", () -> BlockEntityType.Builder.of(PipeAnchorBlockEntity::new, NtmBlocks.PIPE_ANCHOR.get()).build(null));
    public static final Supplier<BlockEntityType<FlowControlPumpBlockEntity>> FLOW_CONTROL_PUMP = BLOCK_ENTITY_TYPES.register("flow_control_pump", () -> BlockEntityType.Builder.of(FlowControlPumpBlockEntity::new, NtmBlocks.FLOW_CONTROL_PUMP.get()).build(null));
    public static final Supplier<BlockEntityType<NetworkSeparatorBlockEntity>> NETWORK_SEPARATOR = BLOCK_ENTITY_TYPES.register("network_separator", () -> BlockEntityType.Builder.of(NetworkSeparatorBlockEntity::new, NtmBlocks.NETWORK_SEPARATOR.get()).build(null));

    public static final Supplier<BlockEntityType<TowerSmallBlockEntity>> TOWER_SMALL = BLOCK_ENTITY_TYPES.register("tower_small", () -> BlockEntityType.Builder.of(TowerSmallBlockEntity::new, NtmBlocks.FLUID_DUCT_NEO.get()).build(null));

    public static final Supplier<BlockEntityType<DecontaminatorBlockEntity>> DECONTAMINATOR = BLOCK_ENTITY_TYPES.register(
            "decontaminator",
            () -> BlockEntityType.Builder.of(
                            DecontaminatorBlockEntity::new,
                            NtmBlocks.DECONTAMINATOR.get())
                    .build(null));

    public static final Supplier<BlockEntityType<NukeGadgetBlockEntity>> NUKE_GADGET = BLOCK_ENTITY_TYPES.register("nuke_gadget", () -> BlockEntityType.Builder.of(NukeGadgetBlockEntity::new, NtmBlocks.NUKE_GADGET.get()).build(null));
    public static final Supplier<BlockEntityType<NukeLittleBoyBlockEntity>> NUKE_LITTLE_BOY = BLOCK_ENTITY_TYPES.register("nuke_little_boy", () -> BlockEntityType.Builder.of(NukeLittleBoyBlockEntity::new, NtmBlocks.NUKE_LITTLE_BOY.get()).build(null));
    public static final Supplier<BlockEntityType<NukeFatManBlockEntity>> NUKE_FAT_MAN = BLOCK_ENTITY_TYPES.register("nuke_fat_man", () -> BlockEntityType.Builder.of(NukeFatManBlockEntity::new, NtmBlocks.NUKE_FAT_MAN.get()).build(null));
    public static final Supplier<BlockEntityType<NukeIvyMikeBlockEntity>> NUKE_IVY_MIKE = BLOCK_ENTITY_TYPES.register("nuke_ivy_mike", () -> BlockEntityType.Builder.of(NukeIvyMikeBlockEntity::new, NtmBlocks.NUKE_IVY_MIKE.get()).build(null));
    public static final Supplier<BlockEntityType<NukeTsarBombaBlockEntity>> NUKE_TSAR_BOMBA = BLOCK_ENTITY_TYPES.register("nuke_tsar_bomba", () -> BlockEntityType.Builder.of(NukeTsarBombaBlockEntity::new, NtmBlocks.NUKE_TSAR_BOMBA.get()).build(null));
    public static final Supplier<BlockEntityType<NukePrototypeBlockEntity>> NUKE_PROTOTYPE = BLOCK_ENTITY_TYPES.register("nuke_prototype", () -> BlockEntityType.Builder.of(NukePrototypeBlockEntity::new, NtmBlocks.NUKE_PROTOTYPE.get()).build(null));
    public static final Supplier<BlockEntityType<NukeFleijaBlockEntity>> NUKE_FLEIJA = BLOCK_ENTITY_TYPES.register("nuke_fleija", () -> BlockEntityType.Builder.of(NukeFleijaBlockEntity::new, NtmBlocks.NUKE_FLEIJA.get()).build(null));
    public static final Supplier<BlockEntityType<NukeSoliniumBlockEntity>> NUKE_SOLINUIM = BLOCK_ENTITY_TYPES.register("nuke_solinium", () -> BlockEntityType.Builder.of(NukeSoliniumBlockEntity::new, NtmBlocks.NUKE_SOLINIUM.get()).build(null));
    public static final Supplier<BlockEntityType<NukeN2BlockEntity>> NUKE_N2 = BLOCK_ENTITY_TYPES.register("nuke_n2", () -> BlockEntityType.Builder.of(NukeN2BlockEntity::new, NtmBlocks.NUKE_N2.get()).build(null));
    public static final Supplier<BlockEntityType<NukeBalefireBlockEntity>> NUKE_FSTBMB = BLOCK_ENTITY_TYPES.register("nuke_fstbmb", () -> BlockEntityType.Builder.of(NukeBalefireBlockEntity::new, NtmBlocks.NUKE_FSTBMB.get()).build(null));

    public static final Supplier<BlockEntityType<LaunchPadBlockEntity>> LAUNCH_PAD = BLOCK_ENTITY_TYPES.register("launch_pad", () -> BlockEntityType.Builder.of(LaunchPadBlockEntity::new, NtmBlocks.LAUNCH_PAD.get()).build(null));
    public static final Supplier<BlockEntityType<LaunchPadLargeBlockEntity>> LAUNCH_PAD_LARGE = BLOCK_ENTITY_TYPES.register("launch_pad_large", () -> BlockEntityType.Builder.of(LaunchPadLargeBlockEntity::new, NtmBlocks.LAUNCH_PAD_LARGE.get()).build(null));
    public static final Supplier<BlockEntityType<SoyuzLauncherBlockEntity>> SOYUZ_LAUNCHER = BLOCK_ENTITY_TYPES.register("soyuz_launcher", () -> BlockEntityType.Builder.of(SoyuzLauncherBlockEntity::new, NtmBlocks.SOYUZ_LAUNCHER.get()).build(null));
    public static final Supplier<BlockEntityType<MachineRadarBlockEntity>> MACHINE_RADAR = BLOCK_ENTITY_TYPES.register("machine_radar", () -> BlockEntityType.Builder.of(MachineRadarBlockEntity::new, NtmBlocks.MACHINE_RADAR.get()).build(null));
    public static final Supplier<BlockEntityType<MachineRadarLargeBlockEntity>> MACHINE_RADAR_LARGE = BLOCK_ENTITY_TYPES.register("machine_radar_large", () -> BlockEntityType.Builder.of(MachineRadarLargeBlockEntity::new, NtmBlocks.MACHINE_RADAR_LARGE.get()).build(null));

    public static final Supplier<BlockEntityType<GeigerBlockEntity>> GEIGER_COUNTER = BLOCK_ENTITY_TYPES.register("geiger_counter", () -> BlockEntityType.Builder.of(GeigerBlockEntity::new, NtmBlocks.GEIGER.get()).build(null));

    public static final Supplier<BlockEntityType<LandmineBlockEntity>> LANDMINE = BLOCK_ENTITY_TYPES.register("landmine", () -> BlockEntityType.Builder.of(LandmineBlockEntity::new, NtmBlocks.MINE_AP.get(), NtmBlocks.MINE_HE.get(), NtmBlocks.MINE_SHRAP.get(), NtmBlocks.MINE_FAT.get(), NtmBlocks.MINE_NAVAL.get()).build(null));
    public static final Supplier<BlockEntityType<VolcanoCoreBlockEntity>> VOLCANO_CORE = BLOCK_ENTITY_TYPES.register("volcano_core", () -> BlockEntityType.Builder.of(VolcanoCoreBlockEntity::new, NtmBlocks.VOLCANO_CORE.get(), NtmBlocks.VOLCANO_RAD_CORE.get()).build(null));

    public static final Supplier<BlockEntityType<CrashedBombBlockEntity>> CRASHED_BOMB = BLOCK_ENTITY_TYPES.register("crashed_bomb", () -> BlockEntityType.Builder.of(CrashedBombBlockEntity::new, NtmBlocks.CRASHED_BOMB.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITY_TYPES.register(eventBus);
    }
}
