package com.hbm.gametest;

import com.hbm.blockentity.machine.MachineArcFurnaceBlockEntity;
import com.hbm.blockentity.machine.MachineCombustionEngineBlockEntity;
import com.hbm.blockentity.machine.MachineCondenserBlockEntity;
import com.hbm.blockentity.machine.MachineDieselBlockEntity;
import com.hbm.blockentity.machine.MachinePumpElectricBlockEntity;
import com.hbm.blockentity.machine.MachineSteamEngineBlockEntity;
import com.hbm.blockentity.machine.MachineStirlingBlockEntity;
import com.hbm.blockentity.machine.MachineTurbofanBlockEntity;
import com.hbm.blockentity.machine.boiler.MachineHeatBoilerBlockEntity;
import com.hbm.blockentity.machine.boiler.MachineIndustrialBoilerBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterElectricBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterFireboxBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterHeatexBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterOilburnerBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.items.NtmItems;
import com.hbm.items.component.NtmDataComponents;
import com.hbm.items.machine.ArcElectrodeItem;
import com.hbm.items.machine.PistonSetItem;
import com.hbm.main.NuclearTechMod;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Core-behaviour tests for the Goal33G power features that had none: stirling-power, heat-boiler, steam-power, industrial-steam, heaters,
 * fluid-burner, diesel-power, combustion-power, turbofan-power and arc-furnace. Same template and conventions as {@link Goal33DGameTests};
 * every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per check as file:line (files under src/main/java/com/hbm/tileentity/machine
 * unless another path is given). The fuel energies come from the original's Fluids.registerCalculatedFuel (Fluids.java:935-958, round
 * :950-958) applied to its spreadsheet rows; the values are worked out in the comments.
 * <p>
 * Each machine is placed the way a player places it (SmokeTestSupport.place for multiblocks, a plain block otherwise), its state is set
 * through its public fields, and its public updateEntity() is called inside one sequence step, so no other block entity ticks between the
 * set-up and the checks. Not evidence: the client (rotor and lid animation, sounds, particles), energy and fluid networks (no cable or duct
 * is attached), pollution amounts, a dedicated server with real players, saved-world upgrades, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33GPowerGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33g-power]";

    private static void passed(String test) {
        LOGGER.info("{} {} passed", TAG, test);
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T placeMultiblock(GameTestHelper helper, net.minecraft.world.level.block.Block block, BlockPos core, Class<T> type) {
        SmokeTestSupport.place(helper, (DummyableBlock) block, core, Direction.NORTH);
        return SmokeTestSupport.blockEntity(helper, core, type);
    }

    // ---------------------------------------------------------------- stirling-power

    /**
     * TileEntityStirling.java:165-180 tryPullHeat takes (int) (stored * diffusion 0.1 (:38)) from the heat source below, :76 turns it into
     * powerBuffer = (long) (heat * efficiency 0.5 (:39)) and :122 resets heat to 0 at the end of the tick. A firebox with 5,000 TU gives
     * 500 TU, 250 HE, and keeps 4,500 TU.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_stirling_power", timeoutTicks = 100)
    public static void g33g_stirling_heat_to_power(GameTestHelper helper) {
        HeaterFireboxBlockEntity firebox = placeMultiblock(helper, NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
        MachineStirlingBlockEntity stirling = placeMultiblock(helper, NtmBlocks.MACHINE_STIRLING.get(), new BlockPos(8, 2, 8), MachineStirlingBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(stirling.hasCog, "a stirling engine placed from the plain item has no cog");
                    firebox.heatEnergy = 5_000;
                    stirling.updateEntity();
                    check(firebox.heatEnergy == 4_500, "firebox heat " + firebox.heatEnergy + ", expected 4500 (10 % pulled, TileEntityStirling.java:170)");
                    check(stirling.powerBuffer == 250L, "powerBuffer " + stirling.powerBuffer + ", expected 250 (500 TU * 0.5, TileEntityStirling.java:76)");
                    check(stirling.heat == 0, "heat " + stirling.heat + " after the tick, expected 0 (TileEntityStirling.java:122)");

                    // 9 TU below: (int) (9 * 0.1) = 0 pulls nothing and the engine makes no power (TileEntityStirling.java:172-176)
                    firebox.heatEnergy = 9;
                    stirling.updateEntity();
                    check(firebox.heatEnergy == 9 && stirling.powerBuffer == 0L, "9 TU: firebox " + firebox.heatEnergy + ", powerBuffer " + stirling.powerBuffer + ", expected 9 and 0");
                }))
                .thenExecute(() -> passed("g33g_stirling_heat_to_power"))
                .thenSucceed();
    }

    /**
     * TileEntityStirling.java:81-109: every tick with heat above maxHeat 300 (the plain engine, :143-145) counts overspeed up; once it exceeds
     * overspeedLimit 300 (:42, :90) the cog is lost (:91), and without a cog powerBuffer drops by one per tick (:117-120). 10,000 TU below gives
     * 1,000 TU a tick: the cog survives 300 ticks and is gone on the 301st, which leaves 500 - 1 = 499 HE.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_stirling_overspeed", timeoutTicks = 100)
    public static void g33g_stirling_overspeed_cog(GameTestHelper helper) {
        HeaterFireboxBlockEntity firebox = placeMultiblock(helper, NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
        MachineStirlingBlockEntity stirling = placeMultiblock(helper, NtmBlocks.MACHINE_STIRLING.get(), new BlockPos(8, 2, 8), MachineStirlingBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    for(int i = 1; i <= 300; i++) {
                        firebox.heatEnergy = 10_000;
                        stirling.updateEntity();
                        check(stirling.hasCog, "the cog was lost after " + i + " overspeed ticks, expected it to survive 300 (TileEntityStirling.java:90)");
                    }
                    check(stirling.getOverspeed() == 300, "overspeed " + stirling.getOverspeed() + " after 300 ticks above 300 TU, expected 300");
                    firebox.heatEnergy = 10_000;
                    stirling.updateEntity();
                    check(!stirling.hasCog, "the cog survived the 301st overspeed tick (TileEntityStirling.java:90-91)");
                    check(stirling.powerBuffer == 499L, "powerBuffer " + stirling.powerBuffer + " on the tick the cog broke, expected 1000 * 0.5 - 1 = 499 (TileEntityStirling.java:76, :117-120)");
                }))
                .thenExecute(() -> passed("g33g_stirling_overspeed_cog"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- heat-boiler

    /**
     * TileEntityHeatBoiler.java:170-193 tryPullHeat takes ceil(diff * 0.1) from the source below, capped at maxHeat 3,200,000 (:52);
     * :211-235 tryConvert runs ops = min(water / 1, steam room / 100, heat / 200) with WATER's first boiler step 200 TU, 1 mB water to 100 mB
     * steam (Fluids.java:629-630, efficiency 1.0 :626). Tanks 16,000 mB water and 1,600,000 mB steam (:59-60).
     * Firebox 100,000 TU: 10,000 TU pulled, 50 ops (950 mB water, 5,000 mB steam); the next tick pulls 9,000 TU for 45 more ops.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_heat_boiler", timeoutTicks = 100)
    public static void g33g_heat_boiler_boils(GameTestHelper helper) {
        HeaterFireboxBlockEntity firebox = placeMultiblock(helper, NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
        MachineHeatBoilerBlockEntity boiler = placeMultiblock(helper, NtmBlocks.HEAT_BOILER.get(), new BlockPos(8, 2, 8), MachineHeatBoilerBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(boiler.tanks[0].getTankType() == Fluids.WATER && boiler.tanks[0].getMaxFill() == 16_000, "input tank " + boiler.tanks[0].getTankType().getName().getString() + "/" + boiler.tanks[0].getMaxFill() + ", expected water/16000 (TileEntityHeatBoiler.java:59)");
                    firebox.heatEnergy = 100_000;
                    boiler.tanks[0].setFill(1_000);
                    boiler.updateEntity();
                    check(boiler.tanks[1].getTankType() == Fluids.STEAM && boiler.tanks[1].getMaxFill() == 1_600_000, "output tank " + boiler.tanks[1].getTankType().getName().getString() + "/" + boiler.tanks[1].getMaxFill() + ", expected steam/1600000 (TileEntityHeatBoiler.java:60, :195-209)");
                    check(firebox.heatEnergy == 90_000, "firebox heat " + firebox.heatEnergy + ", expected 90000 (ceil(100000 * 0.1) pulled, TileEntityHeatBoiler.java:182)");
                    check(boiler.tanks[0].getFill() == 950 && boiler.tanks[1].getFill() == 5_000, "first tick: water " + boiler.tanks[0].getFill() + ", steam " + boiler.tanks[1].getFill() + ", expected 950 and 5000 (50 ops, TileEntityHeatBoiler.java:223-227)");
                    check(boiler.heat == 0 && boiler.isOn, "first tick: heat " + boiler.heat + ", isOn " + boiler.isOn + ", expected 0 and true (TileEntityHeatBoiler.java:227, :233-235)");

                    boiler.updateEntity();
                    check(firebox.heatEnergy == 81_000, "second tick firebox heat " + firebox.heatEnergy + ", expected 81000");
                    check(boiler.tanks[0].getFill() == 905 && boiler.tanks[1].getFill() == 9_500 && boiler.heat == 0, "second tick: water " + boiler.tanks[0].getFill() + ", steam " + boiler.tanks[1].getFill() + ", heat " + boiler.heat + ", expected 905, 9500, 0 (45 ops)");
                    check(!boiler.hasExploded, "the boiler exploded with room in its steam tank");
                }))
                .thenExecute(() -> passed("g33g_heat_boiler_boils"))
                .thenSucceed();
    }

    /**
     * TileEntityHeatBoiler.java:237-256: with no room for one op of steam (outputOps == 0) the boiler explodes: hasExploded, the 3x3 layers
     * two and three above the core and the cell above the core are cleared, the core stays; :79 then skips all processing.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_heat_boiler_burst", timeoutTicks = 100)
    public static void g33g_heat_boiler_overpressure(GameTestHelper helper) {
        BlockPos core = new BlockPos(8, 1, 8);
        MachineHeatBoilerBlockEntity boiler = placeMultiblock(helper, NtmBlocks.HEAT_BOILER.get(), core, MachineHeatBoilerBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    boiler.tanks[0].setFill(1_000);
                    boiler.tanks[1].setFill(1_600_000);
                    boiler.updateEntity();
                    check(boiler.hasExploded, "a boiler with a full steam tank did not explode (TileEntityHeatBoiler.java:237-238)");
                    for(int x = -1; x <= 1; x++) for(int y = 2; y <= 3; y++) for(int z = -1; z <= 1; z++) {
                        BlockPos cell = core.offset(x, y, z);
                        check(helper.getBlockState(cell).isAir(), "cell " + cell + " survived the burst: " + helper.getBlockState(cell) + " (TileEntityHeatBoiler.java:240-245)");
                    }
                    check(helper.getBlockState(core.above()).isAir(), "the cell above the core survived the burst (TileEntityHeatBoiler.java:247)");
                    check(helper.getBlockState(core).is(NtmBlocks.HEAT_BOILER.get()), "the core is gone: " + helper.getBlockState(core));

                    // 100,000 TU would be 500 ops (WATER 200 TU per op) with 1,000 mB water and an empty steam tank, were the boiler not exploded
                    boiler.tanks[0].setFill(1_000);
                    boiler.tanks[1].setFill(0);
                    boiler.heat = 100_000;
                    boiler.updateEntity();
                    check(boiler.tanks[0].getFill() == 1_000 && boiler.tanks[1].getFill() == 0 && boiler.heat == 100_000, "an exploded boiler still converts: water " + boiler.tanks[0].getFill() + ", steam " + boiler.tanks[1].getFill() + ", heat " + boiler.heat + ", expected 1000, 0, 100000 (TileEntityHeatBoiler.java:79)");
                }))
                .thenExecute(() -> passed("g33g_heat_boiler_overpressure"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- steam-power

    /**
     * TileEntitySteamEngine.java:96-104: ops = min(steam / 100, spent-steam room / 1) with STEAM cooling 100 mB to 1 mB of spent steam for
     * 200 HE at turbine efficiency 1.0 (Fluids.java:637), times the engine's efficiency 0.85 (:47); tanks 2,000 and 20 mB (:45-46).
     * 1,000 mB steam: 10 ops, 0 steam, 10 spent, 1,700 HE. 2,000 mB steam with 15 mB spent: the spent tank caps it at 5 ops, 850 HE.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_steam_engine", timeoutTicks = 100)
    public static void g33g_steam_engine_power(GameTestHelper helper) {
        MachineSteamEngineBlockEntity engine = placeMultiblock(helper, NtmBlocks.MACHINE_STEAM_ENGINE.get(), new BlockPos(8, 1, 8), MachineSteamEngineBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(engine.tanks[0].getMaxFill() == 2_000 && engine.tanks[1].getMaxFill() == 20, "tanks " + engine.tanks[0].getMaxFill() + "/" + engine.tanks[1].getMaxFill() + ", expected 2000/20 (TileEntitySteamEngine.java:45-46)");
                    engine.tanks[0].setFill(1_000);
                    engine.tanks[1].setFill(0);
                    engine.updateEntity();
                    check(engine.tanks[0].getFill() == 0 && engine.tanks[1].getFill() == 10, "1000 mB: steam " + engine.tanks[0].getFill() + ", spent " + engine.tanks[1].getFill() + ", expected 0 and 10");
                    check(engine.powerBuffer == 1_700L, "1000 mB: powerBuffer " + engine.powerBuffer + ", expected 10 * 200 * 0.85 = 1700 (TileEntitySteamEngine.java:104)");

                    engine.tanks[0].setFill(2_000);
                    engine.tanks[1].setFill(15);
                    engine.updateEntity();
                    check(engine.tanks[0].getFill() == 1_500 && engine.tanks[1].getFill() == 20, "spent-capped: steam " + engine.tanks[0].getFill() + ", spent " + engine.tanks[1].getFill() + ", expected 1500 and 20 (TileEntitySteamEngine.java:99-101)");
                    check(engine.powerBuffer == 850L, "spent-capped: powerBuffer " + engine.powerBuffer + ", expected 5 * 200 * 0.85 = 850 (it restarts from 0 each tick, :91)");
                }))
                .thenExecute(() -> passed("g33g_steam_engine_power"))
                .thenSucceed();
    }

    /**
     * TileEntityCondenser.java:61-82: converts min(spent steam, water room) 1:1 and sets waterTimer to 20 when it converted anything; the
     * timer counts down by one per tick (:70-71). Tanks 100 and 100 mB (:31-32, :37-38). 60 mB spent with 50 mB water: 50 converted.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_condenser", timeoutTicks = 100)
    public static void g33g_condenser_converts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 1, 8);
        helper.setBlock(pos, NtmBlocks.MACHINE_CONDENSER.get());
        MachineCondenserBlockEntity condenser = SmokeTestSupport.blockEntity(helper, pos, MachineCondenserBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(condenser.tanks[0].getTankType() == Fluids.SPENTSTEAM && condenser.tanks[0].getMaxFill() == 100, "input " + condenser.tanks[0].getTankType().getName().getString() + "/" + condenser.tanks[0].getMaxFill() + ", expected spent steam/100");
                    check(condenser.tanks[1].getTankType() == Fluids.WATER && condenser.tanks[1].getMaxFill() == 100, "output " + condenser.tanks[1].getTankType().getName().getString() + "/" + condenser.tanks[1].getMaxFill() + ", expected water/100");
                    condenser.tanks[0].setFill(60);
                    condenser.tanks[1].setFill(50);
                    condenser.updateEntity();
                    check(condenser.tanks[0].getFill() == 10 && condenser.tanks[1].getFill() == 100, "spent " + condenser.tanks[0].getFill() + ", water " + condenser.tanks[1].getFill() + ", expected 10 and 100 (TileEntityCondenser.java:73-81)");
                    check(condenser.waterTimer == 20, "waterTimer " + condenser.waterTimer + ", expected 20 (TileEntityCondenser.java:80)");
                    condenser.updateEntity();
                    check(condenser.tanks[0].getFill() == 10 && condenser.waterTimer == 19, "full water tank: spent " + condenser.tanks[0].getFill() + ", waterTimer " + condenser.waterTimer + ", expected 10 and 19");
                }))
                .thenExecute(() -> passed("g33g_condenser_converts"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- industrial-steam

    /**
     * TileEntityMachinePumpBase.java:76-95 with TileEntityMachinePumpElectric.java:32-40: on valid ground (:111-134: the top layer of the 3x3
     * by groundDepth 4 (:48) below the core all full cubes (:125), at least half of the blocks valid ground such as dirt (:133)) and at or below
     * groundHeight 70 (:47, :90), a tick with at least 1,000 HE spends 1,000 HE and adds electricSpeed 10,000 mB water (:50) to a 1,000,000 mB
     * tank (TileEntityMachinePumpElectric.java:16). A non-full-cube block in the top layer stops it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_pump_electric", timeoutTicks = 100)
    public static void g33g_electric_pump_water(GameTestHelper helper) {
        BlockPos core = new BlockPos(8, 5, 8);
        for(int x = -1; x <= 1; x++) for(int y = 1; y <= 4; y++) for(int z = -1; z <= 1; z++) helper.setBlock(core.offset(x, -y, z), Blocks.DIRT);
        MachinePumpElectricBlockEntity pump = placeMultiblock(helper, NtmBlocks.PUMP_ELECTRIC.get(), core, MachinePumpElectricBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    int y = helper.absolutePos(core).getY();
                    check(y <= 70, "the test structure puts the pump at y " + y + ", above groundHeight 70; the test cannot run here");
                    check(pump.water.getMaxFill() == 1_000_000, "water tank " + pump.water.getMaxFill() + ", expected 1000000 (TileEntityMachinePumpElectric.java:16)");
                    pump.power = 5_000L;
                    pump.water.setFill(0);
                    pump.updateEntity();
                    check(pump.onGround && pump.isOn, "on dirt: onGround " + pump.onGround + ", isOn " + pump.isOn + ", expected both true (TileEntityMachinePumpBase.java:90-92)");
                    check(pump.power == 4_000L && pump.water.getFill() == 10_000, "power " + pump.power + ", water " + pump.water.getFill() + ", expected 4000 and 10000 (TileEntityMachinePumpElectric.java:38-39)");

                    helper.setBlock(core.offset(-1, -1, -1), Blocks.GLASS);
                    pump.updateEntity();
                    check(!pump.onGround && !pump.isOn, "glass in the top ground layer: onGround " + pump.onGround + ", isOn " + pump.isOn + ", expected false (TileEntityMachinePumpBase.java:125)");
                    check(pump.power == 4_000L && pump.water.getFill() == 10_000, "the pump ran on bad ground: power " + pump.power + ", water " + pump.water.getFill());
                }))
                .thenExecute(() -> passed("g33g_electric_pump_water"))
                .thenSucceed();
    }

    /**
     * TileEntityHeatBoilerIndustrial.java: tanks 64,000 mB water and 6,400,000 mB steam (:51-52), maxHeat 12,800,000 (:45); without a heat
     * source below the heat decays by max(heat / 1000, 1) (:178); tryConvert (:197-222) is the boiler's ops formula and has no explosion branch.
     * Heat 1,000,000 with a full water tank: decays to 999,000, then 4,995 ops (59,005 mB water, 499,500 mB steam, 0 heat). A full steam tank
     * converts nothing and does not explode.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_industrial_boiler", timeoutTicks = 100)
    public static void g33g_industrial_boiler_boils(GameTestHelper helper) {
        MachineIndustrialBoilerBlockEntity boiler = placeMultiblock(helper, NtmBlocks.MACHINE_INDUSTRIAL_BOILER.get(), new BlockPos(8, 1, 8), MachineIndustrialBoilerBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(boiler.tanks[0].getMaxFill() == 64_000, "water tank " + boiler.tanks[0].getMaxFill() + ", expected 64000 (TileEntityHeatBoilerIndustrial.java:51)");
                    boiler.tanks[0].setFill(64_000);
                    boiler.heat = 1_000_000;
                    boiler.updateEntity();
                    check(boiler.tanks[1].getMaxFill() == 6_400_000, "steam tank " + boiler.tanks[1].getMaxFill() + ", expected 6400000 (TileEntityHeatBoilerIndustrial.java:52)");
                    check(boiler.tanks[0].getFill() == 59_005 && boiler.tanks[1].getFill() == 499_500 && boiler.heat == 0,
                            "water " + boiler.tanks[0].getFill() + ", steam " + boiler.tanks[1].getFill() + ", heat " + boiler.heat + ", expected 59005, 499500, 0 (decay :178, 4995 ops :209)");

                    boiler.tanks[0].setFill(1_000);
                    boiler.tanks[1].setFill(6_400_000);
                    boiler.heat = 10_000;
                    boiler.updateEntity();
                    check(!boiler.hasExploded && !boiler.isOn, "full steam tank: hasExploded " + boiler.hasExploded + ", isOn " + boiler.isOn + ", expected false and false");
                    check(boiler.tanks[0].getFill() == 1_000 && boiler.tanks[1].getFill() == 6_400_000, "full steam tank converted: water " + boiler.tanks[0].getFill() + ", steam " + boiler.tanks[1].getFill());
                }))
                .thenExecute(() -> passed("g33g_industrial_boiler_boils"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- heaters

    /**
     * TileEntityHeaterElectric.java:48-65: heatEnergy *= 0.999 (:56), then with setting > 0 and power >= getConsumption() it spends
     * getConsumption() = (long) (setting^1.4 * 200) (:174) and adds getHeatGen() = setting * 100 (:183). Setting 5: 1,903 HE for 500 TU.
     * Heat 1,000 becomes 999 + 500 = 1,499; with 1,902 HE it stays off and the heat decays to (int) (1499 * 0.999) = 1,497.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_heater_electric", timeoutTicks = 100)
    public static void g33g_electric_heater_power_to_heat(GameTestHelper helper) {
        HeaterElectricBlockEntity heater = placeMultiblock(helper, NtmBlocks.HEATER_ELECTRIC.get(), new BlockPos(8, 1, 8), HeaterElectricBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    heater.setting = 5;
                    check(heater.getConsumption() == 1_903L && heater.getHeatGen() == 500, "setting 5: consumption " + heater.getConsumption() + ", heat " + heater.getHeatGen() + ", expected 1903 and 500 (TileEntityHeaterElectric.java:174, :183)");
                    heater.power = 38_060L;
                    heater.heatEnergy = 1_000;
                    heater.updateEntity();
                    check(heater.isOn, "the heater is off with enough power (TileEntityHeaterElectric.java:61-64)");
                    check(heater.power == 36_157L && heater.heatEnergy == 1_499, "power " + heater.power + ", heat " + heater.heatEnergy + ", expected 36157 and 1499");

                    heater.power = 1_902L;
                    heater.updateEntity();
                    check(!heater.isOn && heater.power == 1_902L && heater.heatEnergy == 1_497, "1902 HE: isOn " + heater.isOn + ", power " + heater.power + ", heat " + heater.heatEnergy + ", expected false, 1902, 1497 (TileEntityHeaterElectric.java:56, :61)");
                }))
                .thenExecute(() -> passed("g33g_electric_heater_power_to_heat"))
                .thenSucceed();
    }

    /**
     * TileEntityHeaterHeatex.java:54-72 and tryConvert :111-127: tanks hot coolant and coolant, 24,000 mB each (:42-43); ops = min(hot / 1,
     * coolant room / 1, amountToCool (default 24,000, :35)); heat += 300 TU per op at heat-exchanger efficiency 1.0 (Fluids.java:653).
     * 1,000 mB hot coolant: 1,000 ops, 300,000 TU. With amountToCool 100: 100 ops, 30,000 TU, 900 mB left.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_heater_heatex", timeoutTicks = 100)
    public static void g33g_heatex_cools_fluid(GameTestHelper helper) {
        HeaterHeatexBlockEntity heatex = placeMultiblock(helper, NtmBlocks.HEATER_HEATEX.get(), new BlockPos(8, 1, 8), HeaterHeatexBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(heatex.amountToCool == 24_000 && heatex.tickDelay == 1, "defaults " + heatex.amountToCool + "/" + heatex.tickDelay + ", expected 24000/1 (TileEntityHeaterHeatex.java:35-36)");
                    check(heatex.tanks[0].getTankType() == Fluids.COOLANT_HOT && heatex.tanks[0].getMaxFill() == 24_000, "input " + heatex.tanks[0].getTankType().getName().getString() + "/" + heatex.tanks[0].getMaxFill());
                    heatex.tanks[0].setFill(1_000);
                    heatex.heatEnergy = 0;
                    heatex.updateEntity();
                    check(heatex.tanks[1].getTankType() == Fluids.COOLANT, "output type " + heatex.tanks[1].getTankType().getName().getString() + ", expected coolant");
                    check(heatex.tanks[0].getFill() == 0 && heatex.tanks[1].getFill() == 1_000 && heatex.heatEnergy == 300_000,
                            "hot " + heatex.tanks[0].getFill() + ", cold " + heatex.tanks[1].getFill() + ", heat " + heatex.heatEnergy + ", expected 0, 1000, 300000 (TileEntityHeaterHeatex.java:123-126)");

                    heatex.amountToCool = 100;
                    heatex.tanks[0].setFill(1_000);
                    heatex.tanks[1].setFill(0);
                    heatex.heatEnergy = 0;
                    heatex.updateEntity();
                    check(heatex.tanks[0].getFill() == 900 && heatex.tanks[1].getFill() == 100 && heatex.heatEnergy == 30_000,
                            "amountToCool 100: hot " + heatex.tanks[0].getFill() + ", cold " + heatex.tanks[1].getFill() + ", heat " + heatex.heatEnergy + ", expected 900, 100, 30000 (TileEntityHeaterHeatex.java:121-123)");
                }))
                .thenExecute(() -> passed("g33g_heatex_cools_fluid"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- fluid-burner

    /**
     * TileEntityHeaterOilburner.java:85-111: when on and below maxHeatEnergy 500,000 (:48) it burns toBurn = min(burnRate, fill) (:90) and adds
     * (int) (FT_Flammable / 1000) * toBurn (:94-96); off, it cools by max(heat / 1000, 1) (:109-110); at the cap it neither burns nor cools
     * (:106-107). HEATINGOIL's FT_Flammable: (long) (100000 / 0.31 * 1 * 1 * 1.1 * 1.05 * 1.05) = 391,209, rounded to 391,000 (Fluids.java:717,
     * :937-943, :953), so 391 TU per mB. Burn rate 5 from 1,000 mB: 995 mB and 1,955 TU.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_fluid_burner", timeoutTicks = 100)
    public static void g33g_fluid_burner_burns(GameTestHelper helper) {
        HeaterOilburnerBlockEntity burner = placeMultiblock(helper, NtmBlocks.HEATER_OILBURNER.get(), new BlockPos(8, 1, 8), HeaterOilburnerBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    FT_Flammable flammable = Fluids.HEATINGOIL.getTrait(FT_Flammable.class);
                    check(flammable != null && flammable.getHeatEnergy() == 391_000L, "heating oil FT_Flammable " + (flammable == null ? "missing" : flammable.getHeatEnergy()) + ", expected 391000 (Fluids.java:717)");
                    check(burner.tank.getTankType() == Fluids.HEATINGOIL, "default tank type " + burner.tank.getTankType().getName().getString() + ", expected heating oil");
                    burner.isOn = true;
                    burner.setting = 5;
                    burner.tank.setFill(1_000);
                    burner.heatEnergy = 0;
                    burner.updateEntity();
                    check(burner.tank.getFill() == 995 && burner.heatEnergy == 1_955, "burning: fill " + burner.tank.getFill() + ", heat " + burner.heatEnergy + ", expected 995 and 1955 (TileEntityHeaterOilburner.java:90-96)");

                    burner.isOn = false;
                    burner.updateEntity();
                    check(burner.tank.getFill() == 995 && burner.heatEnergy == 1_954, "off: fill " + burner.tank.getFill() + ", heat " + burner.heatEnergy + ", expected 995 and 1954 (TileEntityHeaterOilburner.java:109-110)");

                    burner.isOn = true;
                    burner.heatEnergy = 500_000;
                    burner.updateEntity();
                    check(burner.tank.getFill() == 995 && burner.heatEnergy == 500_000, "at the cap: fill " + burner.tank.getFill() + ", heat " + burner.heatEnergy + ", expected 995 and 500000 (TileEntityHeaterOilburner.java:87, :106-107)");
                }))
                .thenExecute(() -> passed("g33g_fluid_burner_burns"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- diesel-power

    /**
     * TileEntityMachineDiesel.java:258-279: when on and not powered by redstone (:261) with an acceptable fuel it burns 1 mB a tick (:266) and adds
     * getHEFromFuel = (long) (combustion / 1000 * efficiency) (:243-256), HIGH 0.75 (:59), clamped to powerCap 50,000 (:54, :274-278); LOW fuels
     * give 0 and do not burn (:250). DIESEL's FT_Combustible: (long) (100000 / 0.21 * 1 * 1 * 1.1 * 1.05 * 2.5) = 1,375,000, rounded to
     * 1,370,000 HIGH (Fluids.java:724, :938-946, :952), so 1,370 * 0.75 = 1,027 HE per mB.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_diesel", timeoutTicks = 100)
    public static void g33g_diesel_generator_burns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 1, 8);
        helper.setBlock(pos, NtmBlocks.MACHINE_DIESEL.get());
        MachineDieselBlockEntity diesel = SmokeTestSupport.blockEntity(helper, pos, MachineDieselBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    FT_Combustible fuel = Fluids.DIESEL.getTrait(FT_Combustible.class);
                    check(fuel != null && fuel.getCombustionEnergy() == 1_370_000L && fuel.getGrade() == FT_Combustible.FuelGrade.HIGH, "diesel FT_Combustible " + (fuel == null ? "missing" : fuel.getCombustionEnergy() + " " + fuel.getGrade()) + ", expected 1370000 HIGH (Fluids.java:724)");
                    check(diesel.tank.getTankType() == Fluids.DIESEL && diesel.tank.getMaxFill() == 16_000, "tank " + diesel.tank.getTankType().getName().getString() + "/" + diesel.tank.getMaxFill() + ", expected diesel/16000 (TileEntityMachineDiesel.java:55, :105)");
                    diesel.isOn = true;
                    diesel.tank.setFill(100);
                    diesel.power = 0L;
                    diesel.updateEntity();
                    check(diesel.tank.getFill() == 99 && diesel.power == 1_027L, "one tick: fill " + diesel.tank.getFill() + ", power " + diesel.power + ", expected 99 and 1027 (TileEntityMachineDiesel.java:266, :274-275)");

                    diesel.power = 49_500L;
                    diesel.updateEntity();
                    check(diesel.tank.getFill() == 98 && diesel.power == 50_000L, "near the cap: fill " + diesel.tank.getFill() + ", power " + diesel.power + ", expected 98 and 50000 (TileEntityMachineDiesel.java:276-278)");

                    diesel.updateEntity();
                    check(diesel.tank.getFill() == 97 && diesel.power == 50_000L, "full buffer: fill " + diesel.tank.getFill() + ", power " + diesel.power + ", expected 97 and 50000 (a full buffer still burns, :266)");

                    helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
                    diesel.power = 0L;
                    diesel.updateEntity();
                    check(diesel.tank.getFill() == 97 && diesel.power == 0L, "redstone: fill " + diesel.tank.getFill() + ", power " + diesel.power + ", expected 97 and 0 (TileEntityMachineDiesel.java:261)");
                    helper.setBlock(pos.east(), Blocks.AIR);

                    diesel.tank.setTankType(Fluids.HEATINGOIL);
                    diesel.tank.setFill(100);
                    diesel.updateEntity();
                    check(diesel.tank.getFill() == 100 && diesel.power == 0L, "heating oil (LOW): fill " + diesel.tank.getFill() + ", power " + diesel.power + ", expected 100 and 0 (TileEntityMachineDiesel.java:250, :262)");
                }))
                .thenExecute(() -> passed("g33g_diesel_generator_burns"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- combustion-power

    /**
     * TileEntityMachineCombustionEngine.java:87-111: with a piston set, isOn and setting > 0 it burns toBurn = min(fill * 10 + tenth, setting * 2)
     * tenths of a mB (:87, :95-97) and adds toBurn * (combustion / 10,000) * piston efficiency (:98), keeping fill / 10 mB and fill % 10 tenths
     * (:109-110). Piston efficiencies by grade LOW, MEDIUM, HIGH, AERO, GAS: steel 1.00/0.75/0.25/0, desh 0/0.50/1.00/0.75 (ItemPistons.java:54-56).
     * DIESEL 1,370,000 (Fluids.java:724) is 137 HE per tenth: desh at setting 10 burns 20 tenths for 2,740 HE; steel 685 HE; desh at setting 3
     * from 10 mB burns 6 tenths for 822 HE and leaves 9 mB and 4 tenths.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_combustion_engine", timeoutTicks = 100)
    public static void g33g_combustion_engine_burns(GameTestHelper helper) {
        MachineCombustionEngineBlockEntity engine = placeMultiblock(helper, NtmBlocks.MACHINE_COMBUSTION_ENGINE.get(), new BlockPos(8, 1, 8), MachineCombustionEngineBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    check(engine.tank.getTankType() == Fluids.DIESEL && engine.tank.getMaxFill() == 24_000, "tank " + engine.tank.getTankType().getName().getString() + "/" + engine.tank.getMaxFill() + ", expected diesel/24000 (TileEntityMachineCombustionEngine.java:63)");
                    engine.setItem(MachineCombustionEngineBlockEntity.SLOT_PISTON, MetaHelper.newStack(NtmItems.PISTON_SET.get(), PistonSetItem.Type.DESH));
                    engine.isOn = true;
                    engine.setting = 10;
                    engine.tank.setFill(1_000);
                    engine.tenth = 0;
                    engine.power = 0L;
                    engine.updateEntity();
                    check(engine.power == 2_740L, "desh, setting 10: power " + engine.power + ", expected 20 * 137 * 1.0 = 2740 (TileEntityMachineCombustionEngine.java:98)");
                    check(engine.tank.getFill() == 998 && engine.tenth == 0, "desh, setting 10: fill " + engine.tank.getFill() + " tenth " + engine.tenth + ", expected 998 and 0");

                    engine.setItem(MachineCombustionEngineBlockEntity.SLOT_PISTON, MetaHelper.newStack(NtmItems.PISTON_SET.get(), PistonSetItem.Type.STEEL));
                    engine.power = 0L;
                    engine.updateEntity();
                    check(engine.power == 685L && engine.tank.getFill() == 996, "steel, setting 10: power " + engine.power + ", fill " + engine.tank.getFill() + ", expected 685 and 996 (HIGH 0.25, ItemPistons.java:54)");

                    engine.setItem(MachineCombustionEngineBlockEntity.SLOT_PISTON, MetaHelper.newStack(NtmItems.PISTON_SET.get(), PistonSetItem.Type.DESH));
                    engine.setting = 3;
                    engine.tank.setFill(10);
                    engine.tenth = 0;
                    engine.power = 0L;
                    engine.updateEntity();
                    check(engine.power == 822L && engine.tank.getFill() == 9 && engine.tenth == 4, "desh, setting 3, 10 mB: power " + engine.power + ", fill " + engine.tank.getFill() + ", tenth " + engine.tenth + ", expected 822, 9, 4 (TileEntityMachineCombustionEngine.java:109-110)");

                    engine.setItem(MachineCombustionEngineBlockEntity.SLOT_PISTON, ItemStack.EMPTY);
                    engine.power = 0L;
                    engine.updateEntity();
                    check(engine.power == 0L && engine.tank.getFill() == 9 && engine.tenth == 4, "no piston: power " + engine.power + ", fill " + engine.tank.getFill() + ", tenth " + engine.tenth + ", expected no burn (TileEntityMachineCombustionEngine.java:88)");
                }))
                .thenExecute(() -> passed("g33g_combustion_engine_burns"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- turbofan-power

    /**
     * TileEntityMachineTurbofan.java:143-215: amount = 1 + afterburner (:188) mB a tick, burnValue = AERO combustion / 1000 (:203-205), output =
     * (int) (burnValue * amount * (1 + min(afterburner / 3, 4))) (:210) added to power, consumption = amount (:212); afterburner from AFTERBURN
     * upgrades up to level 3 (:181-182, :528-531). KEROSENE's FT_Combustible: (long) (100000 / 0.09 * 1 * 2 * 1.1 * 1.05 * 1.5) = 3,850,000 AERO
     * (Fluids.java:729, :938-946, :952), burnValue 3,850. No upgrade: 1 mB for 3,850 HE; afterburner 3: 4 mB for 3,850 * 4 * 2 = 30,800 HE.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_turbofan", timeoutTicks = 100)
    public static void g33g_turbofan_burns(GameTestHelper helper) {
        MachineTurbofanBlockEntity turbofan = placeMultiblock(helper, NtmBlocks.MACHINE_TURBOFAN.get(), new BlockPos(8, 1, 8), MachineTurbofanBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    FT_Combustible fuel = Fluids.KEROSENE.getTrait(FT_Combustible.class);
                    check(fuel != null && fuel.getCombustionEnergy() == 3_850_000L && fuel.getGrade() == FT_Combustible.FuelGrade.AERO, "kerosene FT_Combustible " + (fuel == null ? "missing" : fuel.getCombustionEnergy() + " " + fuel.getGrade()) + ", expected 3850000 AERO (Fluids.java:729)");
                    check(turbofan.tank.getTankType() == Fluids.KEROSENE && turbofan.tank.getMaxFill() == 24_000, "tank " + turbofan.tank.getTankType().getName().getString() + "/" + turbofan.tank.getMaxFill() + ", expected kerosene/24000 (TileEntityMachineTurbofan.java:79)");
                    turbofan.tank.setFill(1_000);
                    turbofan.power = 0L;
                    turbofan.updateEntity();
                    check(turbofan.tank.getFill() == 999 && turbofan.power == 3_850L && turbofan.output == 3_850 && turbofan.consumption == 1,
                            "no upgrade: fill " + turbofan.tank.getFill() + ", power " + turbofan.power + ", output " + turbofan.output + ", consumption " + turbofan.consumption + ", expected 999, 3850, 3850, 1 (TileEntityMachineTurbofan.java:209-212)");

                    turbofan.setItem(MachineTurbofanBlockEntity.SLOT_AFTERBURNER, new ItemStack(NtmItems.UPGRADE_AFTERBURN_3.get()));
                    turbofan.power = 0L;
                    turbofan.updateEntity();
                    check(turbofan.afterburner == 3, "afterburner " + turbofan.afterburner + " with upgrade_afterburn_3, expected 3 (TileEntityMachineTurbofan.java:182)");
                    check(turbofan.tank.getFill() == 995 && turbofan.power == 30_800L && turbofan.consumption == 4,
                            "afterburner 3: fill " + turbofan.tank.getFill() + ", power " + turbofan.power + ", consumption " + turbofan.consumption + ", expected 995, 30800, 4 (TileEntityMachineTurbofan.java:188, :210)");
                }))
                .thenExecute(() -> passed("g33g_turbofan_burns"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- arc-furnace

    /**
     * TileEntityMachineArcFurnaceLarge.java:106-157 and :318-354, no upgrade: with the lid up (lid > 0) the queue (25-29) moves into the grid (5-24),
     * at most getMaxInputSize 1 per slot (:80-82, :263-299); with ingredients, three electrodes and delay 0 the lid closes by 1 / 60 a tick (:131);
     * closed, each tick with at least 1,000 HE (:127) spends it and adds 1 / 400 to the progress (:137-140); at 1 the grid becomes the solid output,
     * every electrode takes one use and turns into a burnt electrode once it reaches its durability (:318-354; graphite 10, ItemArcElectrode.java:49),
     * and delay becomes 120 (:145). Sand gives one silicon nugget (ArcFurnaceRecipes.java:53). Afterwards the empty furnace counts the delay down and
     * lifts the lid (:150-156). The tick counts are the original's float arithmetic, recomputed below.
     * The input is one sand in the queue, so the per-slot limit of 1 is never reached here; a queue stack of more than one is not tested.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_arc_furnace", timeoutTicks = 100)
    public static void g33g_arc_furnace_smelts_sand(GameTestHelper helper) {
        MachineArcFurnaceBlockEntity furnace = placeMultiblock(helper, NtmBlocks.MACHINE_ARC_FURNACE.get(), new BlockPos(8, 1, 8), MachineArcFurnaceBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    // TileEntityMachineArcFurnaceLarge.java:131-132, upgrade 0: lid -= 1F / (60F / (0 * 0.5 + 1)), clamped at 0
                    float lid = 1F;
                    int closeTicks = 0;
                    while(lid > 0) {
                        lid -= 1F / (60F / (0 * 0.5 + 1));
                        if(lid < 0) lid = 0;
                        closeTicks++;
                    }
                    // TileEntityMachineArcFurnaceLarge.java:137-141, upgrade 0: progress += 1F / 400 until progress >= 1F
                    float progress = 0F;
                    int processTicks = 0;
                    while(progress < 1F) {
                        progress += 1F / 400;
                        processTicks++;
                    }
                    LOGGER.info("{} arc furnace: lid closes in {} ticks, one smelt takes {} ticks", TAG, closeTicks, processTicks);
                    check(closeTicks >= 60 && closeTicks <= 61 && processTicks >= 400 && processTicks <= 401, "float arithmetic gave " + closeTicks + " / " + processTicks + " ticks");

                    long startPower = 1_000_000L;
                    ItemStack worn = new ItemStack(NtmItems.ARC_ELECTRODE_GRAPHITE.get());
                    worn.set(NtmDataComponents.ARC_ELECTRODE_DURABILITY, 9);
                    furnace.setItem(0, worn);
                    furnace.setItem(1, new ItemStack(NtmItems.ARC_ELECTRODE_GRAPHITE.get()));
                    furnace.setItem(2, new ItemStack(NtmItems.ARC_ELECTRODE_GRAPHITE.get()));
                    furnace.setItem(25, new ItemStack(Items.SAND));
                    furnace.power = startPower;
                    furnace.lid = 1F;
                    furnace.delay = 0;

                    furnace.updateEntity();
                    check(furnace.getItem(25).isEmpty() && furnace.getItem(5).is(Items.SAND) && furnace.getItem(5).getCount() == 1, "queue to grid: queue " + furnace.getItem(25) + ", grid " + furnace.getItem(5) + " (TileEntityMachineArcFurnaceLarge.java:120, :263-299)");
                    for(int i = 1; i < closeTicks; i++) furnace.updateEntity();
                    check(furnace.lid == 0F && furnace.progress == 0F && furnace.power == startPower, "after " + closeTicks + " closing ticks: lid " + furnace.lid + ", progress " + furnace.progress + ", power " + furnace.power + ", expected 0, 0, " + startPower + " (the lid closes before any power is used, :129-133)");

                    for(int i = 1; i < processTicks; i++) furnace.updateEntity();
                    check(furnace.getItem(5).is(Items.SAND) && furnace.isProgressing, "one tick before the end: grid " + furnace.getItem(5) + ", isProgressing " + furnace.isProgressing);
                    check(furnace.power == startPower - (processTicks - 1) * 1_000L, "one tick before the end: power " + furnace.power + ", expected " + (startPower - (processTicks - 1) * 1_000L) + " (1000 HE a tick, :127, :140)");

                    furnace.updateEntity();
                    ItemStack out = furnace.getItem(5);
                    check(out.is(NtmItems.NUGGET_SILICON.get()) && out.getCount() == 1, "output " + out + ", expected 1 silicon nugget (ArcFurnaceRecipes.java:53, TileEntityMachineArcFurnaceLarge.java:325-329)");
                    check(furnace.power == startPower - processTicks * 1_000L, "power " + furnace.power + ", expected " + (startPower - processTicks * 1_000L));
                    check(furnace.delay == 120 && furnace.progress == 0F, "delay " + furnace.delay + ", progress " + furnace.progress + ", expected 120 and 0 (:142-145)");
                    check(furnace.getItem(0).is(NtmItems.ARC_ELECTRODE_GRAPHITE_BURNT.get()), "the electrode at 9 of 10 uses is " + furnace.getItem(0) + ", expected burnt (TileEntityMachineArcFurnaceLarge.java:349-352)");
                    for(int i = 1; i <= 2; i++) {
                        ItemStack electrode = furnace.getItem(i);
                        check(electrode.is(NtmItems.ARC_ELECTRODE_GRAPHITE.get()) && ArcElectrodeItem.getDurability(electrode) == 1, "electrode " + i + " is " + electrode + " with " + ArcElectrodeItem.getDurability(electrode) + " uses, expected graphite with 1 (ItemArcElectrode.java:24-31)");
                    }

                    furnace.updateEntity();
                    check(furnace.delay == 119 && furnace.lid > 0F && furnace.getItem(5).is(NtmItems.NUGGET_SILICON.get()), "after the smelt: delay " + furnace.delay + ", lid " + furnace.lid + ", grid " + furnace.getItem(5) + ", expected 119, lid rising, nugget kept (:150-156)");
                }))
                .thenExecute(() -> passed("g33g_arc_furnace_smelts_sand"))
                .thenSucceed();
    }
}
