package com.hbm.gametest;

import com.hbm.blockentity.machine.MachineBlastFurnaceBlockEntity;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.config.NtmConfig;
import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.BlastFurnaceRecipe;
import com.hbm.inventory.recipes.BlastFurnaceRecipes;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for the 1.1 repair round after the unified acceptance: the blast furnace's hot air decay and speed (1.1 small fix 4/4), the
 * electrolyser's dirty marking (1.1 small fix 3/4), and the four blast furnace points brought in line with the original (flue gas per round, the
 * spill of the overflow into the chunk's soot, the fuel cap, the flue gas send rate). Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited as file:line of tileentity/machine/TileEntityMachineBlastFurnace.java (BF below) and
 * TileEntityElectrolyser.java; the electrolyser's dirty marking is NEO's own rule (the original marks only at the end of a round) and is marked NEO.
 * <p>
 * The machines are driven through their public updateEntity() inside one server step, so a count of calls is an exact count of machine updates.
 * Real classes and state: the registered multiblocks placed through the real placement path, the recipe table the server loaded, the pollution
 * handler's per-chunk values read and reset in place, the chunk's unsaved flag. Not evidence: the client (no lava particles or chimney smoke exist
 * in NEO), a dedicated server with real players, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11FixGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11fix]";
    private static final BlockPos FURNACE = new BlockPos(3, 1, 3);

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    private static MachineBlastFurnaceBlockEntity furnace(GameTestHelper helper) {
        SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_BLAST_FURNACE.get(), FURNACE, Direction.NORTH);
        return SmokeTestSupport.blockEntity(helper, FURNACE, MachineBlastFurnaceBlockEntity.class);
    }

    private static void clearFurnace(MachineBlastFurnaceBlockEntity be) {
        for(int i = 0; i < 5; i++) be.setItem(i, ItemStack.EMPTY);
        be.fuel = 0;
        be.progress = 0F;
        be.tanks[0].setFill(0);
        be.tanks[1].setFill(0);
    }

    /** Loads a recipe's inputs, fuel for exactly one round and a progress one update short of the end. */
    private static BlastFurnaceRecipe ready(MachineBlastFurnaceBlockEntity be, ItemStack a, ItemStack b, int duration, int hotAir, int flue) {
        clearFurnace(be);
        be.setItem(MachineBlastFurnaceBlockEntity.SLOT_INPUT_1, a);
        be.setItem(MachineBlastFurnaceBlockEntity.SLOT_INPUT_2, b);
        BlastFurnaceRecipe recipe = BlastFurnaceRecipes.INSTANCE.getRecipe(a, b);
        check(recipe != null && recipe.duration == duration, "the recipe for " + a + " + " + b + " is " + (recipe == null ? "missing" : recipe.duration + " ticks") + ", expected " + duration);
        be.fuel = MachineBlastFurnaceBlockEntity.FUEL_RATE;
        be.progress = 0.9999F;
        be.tanks[0].setFill(hotAir);
        be.tanks[1].setFill(flue);
        return recipe;
    }

    private static float soot(ServerLevel level, BlockPos pos) {
        return PollutionHandler.getPollution(level, pos, PollutionType.SOOT);
    }

    // ---------------------------------------------------------------- L1 hot air (1.1 small fix 4/4)

    // BF:140 the hot air tank becomes (int) (fill * 0.95) on every update, processing or not; BF:111 the speed is clamp(1 + fill * 8 / 4000, 1, 5), read
    // before the decay of the same update. The decay values are the original's arithmetic: 4000, 3800, 3610, 3429, 3257, 3094; 999 -> 949, 19 -> 18, 1 -> 0.
    @GameTest(template = TEMPLATE, batch = "hbm11fix_hot_air", timeoutTicks = 100)
    public static void blast_furnace_hot_air(GameTestHelper helper) {
        guard(() -> {
            MachineBlastFurnaceBlockEntity be = furnace(helper);

            clearFurnace(be);
            int[] idle = { 4_000, 3_800, 3_610, 3_429, 3_257, 3_094 };
            be.tanks[0].setFill(idle[0]);
            for(int i = 1; i < idle.length; i++) {
                be.updateEntity();
                check(!be.isProgressing && be.tanks[0].getFill() == idle[i], "idle update " + i + ": hot air " + be.tanks[0].getFill() + ", expected " + idle[i] + " (BF:140)");
            }
            int[][] edges = { { 999, 949 }, { 19, 18 }, { 1, 0 }, { 0, 0 } };
            for(int[] e : edges) {
                be.tanks[0].setFill(e[0]);
                be.updateEntity();
                check(be.tanks[0].getFill() == e[1], "idle update from " + e[0] + ": hot air " + be.tanks[0].getFill() + ", expected " + e[1] + " (BF:140)");
            }

            // processing: the same decay, and the speed of that update from the fill before it
            BlastFurnaceRecipe steel = BlastFurnaceRecipes.INSTANCE.getRecipe(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Blocks.SAND));
            check(steel != null && steel.duration == 800, "the iron and sand recipe is " + (steel == null ? "missing" : steel.duration + " ticks") + ", expected 800");
            int[][] rows = { { 0, 0 }, { 500, 475 }, { 1_000, 950 }, { 1_500, 1_425 }, { 2_000, 1_900 }, { 4_000, 3_800 } };
            float[] speeds = { 1F, 2F, 3F, 4F, 5F, 5F };
            for(int i = 0; i < rows.length; i++) {
                clearFurnace(be);
                be.setItem(MachineBlastFurnaceBlockEntity.SLOT_INPUT_1, new ItemStack(Items.IRON_INGOT, 2));
                be.setItem(MachineBlastFurnaceBlockEntity.SLOT_INPUT_2, new ItemStack(Blocks.SAND));
                be.fuel = MachineBlastFurnaceBlockEntity.FUEL_RATE;
                be.tanks[0].setFill(rows[i][0]);
                be.updateEntity();
                check(be.isProgressing, "the furnace did not process with hot air " + rows[i][0]);
                check(be.speed == speeds[i], "hot air " + rows[i][0] + ": speed " + be.speed + ", expected " + speeds[i] + " (BF:111)");
                check(Math.abs(be.progress - speeds[i] / 800F) < 1e-6F, "hot air " + rows[i][0] + ": progress " + be.progress + ", expected " + (speeds[i] / 800F) + " (BF:114)");
                check(be.tanks[0].getFill() == rows[i][1], "processing update from " + rows[i][0] + ": hot air " + be.tanks[0].getFill() + ", expected " + rows[i][1] + " (BF:140)");
            }
            clearFurnace(be);
        }).run();
        passed("blast_furnace_hot_air").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- L2 electrolyser dirty marking (1.1 small fix 3/4)

    // NEO: the original marks the electrolyser dirty only through its slot changes; NEO marks the chunk when a battery charges the machine
    // (MachineElectrolyserBlockEntity.updateEntity after chargeTEFromItems), on every update that advances a recipe, and when setPower changes the value
    // (the cable path between updates), so a chunk saved mid-round keeps what the machine holds. Observed through the chunk's unsaved flag, cleared
    // before each act, as CyclotronGameTests.cyclotron_dirty_flag; an unchanged setPower and an idle update leave it clear.
    @GameTest(template = TEMPLATE, batch = "hbm11fix_electrolyser_dirty", timeoutTicks = 100)
    public static void electrolyser_dirty_flag(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = ElectrolyserGameTests.place(helper, Direction.NORTH);
            LevelChunk chunk = helper.getLevel().getChunkAt(be.getBlockPos());
            for(int i = 0; i < be.getContainerSize(); i++) be.setItem(i, ItemStack.EMPTY);
            be.tanks[0].setTankType(Fluids.WATER);
            be.tanks[0].setFill(0);
            be.tanks[1].setTankType(Fluids.HYDROGEN);
            be.tanks[1].setFill(0);
            be.tanks[2].setTankType(Fluids.OXYGEN);
            be.tanks[2].setFill(0);
            be.progressFluid = 0;
            be.progressOre = 0;
            be.setPower(0);

            // setPower: a changed value marks the chunk, the same value does not
            chunk.setUnsaved(false);
            be.setPower(0);
            check(!chunk.isUnsaved(), "setPower to the value it already holds (0) marked the chunk unsaved");
            be.setPower(1_234);
            check(chunk.isUnsaved() && be.getPower() == 1_234, "setPower(1234) did not mark the chunk unsaved");
            chunk.setUnsaved(false);
            be.setPower(1_234);
            check(!chunk.isUnsaved(), "setPower to an unchanged 1,234 marked the chunk unsaved");

            // an idle update (no power, no input, nothing to pour) marks nothing
            be.setPower(0);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.getPower() == 0 && be.progressFluid == 0 && !chunk.isUnsaved(), "an idle update marked the chunk unsaved (power " + be.getPower() + ", progress " + be.progressFluid + ")");

            // a battery charging the machine marks it, with no recipe running (tank 0 is empty)
            be.setItem(MachineElectrolyserBlockEntity.SLOT_BATTERY, new ItemStack(NtmItems.BATTERY_CREATIVE.get()));
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.getPower() > 0 && be.progressFluid == 0, "the creative battery did not charge the electrolyser: power " + be.getPower() + ", progress " + be.progressFluid);
            check(chunk.isUnsaved(), "a battery charge in the update did not mark the chunk unsaved");
            be.setItem(MachineElectrolyserBlockEntity.SLOT_BATTERY, ItemStack.EMPTY);

            // an update in the middle of a round marks it (water: 10 updates per round, TileEntityElectrolyser.java:434-440 via ElectrolyserFluidRecipes.java:27)
            be.setPower(MachineElectrolyserBlockEntity.MAX_POWER);
            be.tanks[0].setFill(4_000);
            be.updateEntity();
            check(be.progressFluid == 1, "the first water update left progress " + be.progressFluid);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progressFluid == 2 && be.getPower() == MachineElectrolyserBlockEntity.MAX_POWER - 2L * MachineElectrolyserBlockEntity.USAGE_FLUID_BASE,
                    "the running update gave progress " + be.progressFluid + ", power " + be.getPower());
            check(chunk.isUnsaved(), "a running update mid-round did not mark the chunk unsaved");

            be.tanks[0].setFill(0);
            be.progressFluid = 0;
            be.setPower(0);
            LOGGER.info("{} electrolyser_dirty_flag: a setPower change, a battery charge and a running update mark the chunk; an unchanged setPower and an idle update do not", TAG);
        }).run();
        passed("electrolyser_dirty_flag").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- blast furnace: flue gas per round and the spill

    // BF:51,122 a finished round adds (int) (fill + 8 * (duration / speed)) mB of flue gas, duration an int and speed a float; BF:123-127 the part over
    // the 1,000 mB tank is released: the fluid's own onFluidRelease 7 blocks above the core (FLUE has none) and FluidTrait.onRelease SPILL at the core,
    // which for FLUE's FT_Polluting adds SOOT_GAS * 5 = 0.001 soot per mB (Fluids.java FLUE; SOOT_GAS = SOOT_PER_SECOND * 0.005, SOOT_PER_SECOND = 1/25),
    // times the pollution multiplier of the config, to the core's chunk; then the tank is set to its capacity.
    @GameTest(template = TEMPLATE, batch = "hbm11fix_flue_gas", timeoutTicks = 100)
    public static void blast_furnace_flue_gas(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(NtmConfig.COMMON.ENABLE_POLLUTION.get(), "pollution is disabled in the config");
            double mult = NtmConfig.COMMON.POLLUTION_MULT.get();
            MachineBlastFurnaceBlockEntity be = furnace(helper);
            BlockPos core = be.getBlockPos();
            check(MachineBlastFurnaceBlockEntity.FLUE_GAS == 8 && be.tanks[1].getMaxFill() == 1_000, "FLUE_GAS " + MachineBlastFurnaceBlockEntity.FLUE_GAS + ", tank " + be.tanks[1].getMaxFill() + " (BF:51,60)");

            // { first input, second input, duration, hot air, flue before, flue gas made (before the cap), speed }
            record Round(String name, ItemStack a, ItemStack b, int duration, int hotAir, int flueBefore, int made, float speed) { }
            Round[] rounds = {
                    // mingrade at speed 5 (hot air 2,000): 8 * 400 / 5 = 640, no spill
                    new Round("mingrade, speed 5", new ItemStack(NtmItems.INGOT_COPPER.get()), new ItemStack(Items.REDSTONE), 400, 2_000, 0, 640, 5F),
                    // mingrade at speed 4.5 (hot air 1,750): 8 * (400 / 4.5) = 711.1 -> 711, no spill
                    new Round("mingrade, speed 4.5", new ItemStack(NtmItems.INGOT_COPPER.get()), new ItemStack(Items.REDSTONE), 400, 1_750, 0, 711, 4.5F),
                    // the same on a tank already at 200: 911, no spill
                    new Round("mingrade, speed 4.5 onto 200", new ItemStack(NtmItems.INGOT_COPPER.get()), new ItemStack(Items.REDSTONE), 400, 1_750, 200, 911, 4.5F),
                    // steel at speed 1 (no hot air): 8 * 800 = 6,400 from empty, spill 5,400
                    new Round("steel, speed 1", new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Blocks.SAND), 800, 0, 0, 6_400, 1F),
                    // steel at speed 3 (hot air 1,000): 8 * (800 / 3) = 2,133.3 -> 2,133, spill 1,133
                    new Round("steel, speed 3", new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Blocks.SAND), 800, 1_000, 0, 2_133, 3F),
                    // mingrade at speed 5 onto a full tank: 1,640, spill 640
                    new Round("mingrade, speed 5 onto 1,000", new ItemStack(NtmItems.INGOT_COPPER.get()), new ItemStack(Items.REDSTONE), 400, 2_000, 1_000, 1_640, 5F)
            };
            StringBuilder log = new StringBuilder();
            for(Round r : rounds) {
                ready(be, r.a(), r.b(), r.duration(), r.hotAir(), r.flueBefore());
                for(PollutionType t : PollutionType.values()) PollutionHandler.setPollution(level, core, t, 0F);
                be.updateEntity();
                check(be.speed == r.speed(), r.name() + ": speed " + be.speed + ", expected " + r.speed() + " (BF:111)");
                check(be.progress == 0F && be.fuel == 0, r.name() + ": the round did not finish (progress " + be.progress + ", fuel " + be.fuel + ")");
                int spill = Math.max(0, r.made() - 1_000);
                int want = Math.min(r.made(), 1_000);
                check(be.tanks[1].getTankType() == Fluids.FLUE && be.tanks[1].getFill() == want, r.name() + ": flue gas " + be.tanks[1].getFill() + ", expected " + want + " (made " + r.made() + ", BF:122,127)");
                float wantSoot = (float) (0.001F * spill * mult);
                float got = soot(level, core);
                check(Math.abs(got - wantSoot) < 1e-4F, r.name() + ": the core's chunk has " + got + " soot, expected " + wantSoot + " (spill " + spill + " x 0.001 x " + mult + ", BF:123-126)");
                for(PollutionType t : PollutionType.values()) {
                    if(t != PollutionType.SOOT) check(PollutionHandler.getPollution(level, core, t) == 0F, r.name() + ": the spill added " + t);
                }
                log.append(r.name()).append(": ").append(be.tanks[1].getFill()).append(" mB, soot ").append(got).append("; ");
            }
            PollutionHandler.setPollution(level, core, PollutionType.SOOT, 0F);
            clearFurnace(be);
            LOGGER.info("{} blast_furnace_flue_gas: {}multiplier {}", TAG, log, mult);
        }).run();
        passed("blast_furnace_flue_gas").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- blast furnace: fuel cap

    // BF:47-49 MAX_FUEL = 1,600 * 24 = 38,400; BF:97-104 a fuel item is taken only when its burn value fits (burnValue <= MAX_FUEL - fuel). Coal gives
    // 1,600 (Goal29AGameTests.blast_furnace_fuel). One coal short of full takes it and ends at 38,400; less room than one coal leaves the coal in the slot.
    @GameTest(template = TEMPLATE, batch = "hbm11fix_fuel_cap", timeoutTicks = 100)
    public static void blast_furnace_fuel_cap(GameTestHelper helper) {
        guard(() -> {
            MachineBlastFurnaceBlockEntity be = furnace(helper);
            check(MachineBlastFurnaceBlockEntity.MAX_FUEL == 38_400, "MAX_FUEL is " + MachineBlastFurnaceBlockEntity.MAX_FUEL + ", expected 38,400 (BF:49)");
            int coal = MachineBlastFurnaceBlockEntity.getBurnTime(new ItemStack(Items.COAL));
            check(coal == 1_600, "coal gives " + coal + " blast furnace fuel, expected 1,600");

            int[][] rows = { { 25_600, 27_200, 1 }, { 38_400 - 1_600, 38_400, 1 }, { 38_400 - 1_599, 38_400 - 1_599, 2 }, { 38_400, 38_400, 2 } };
            for(int[] row : rows) {
                clearFurnace(be);
                be.setItem(MachineBlastFurnaceBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 2));
                be.fuel = row[0];
                be.updateEntity();
                check(be.fuel == row[1] && be.getItem(MachineBlastFurnaceBlockEntity.SLOT_FUEL).getCount() == row[2],
                        "fuel " + row[0] + " with 2 coal: fuel " + be.fuel + ", coal left " + be.getItem(MachineBlastFurnaceBlockEntity.SLOT_FUEL).getCount() + ", expected " + row[1] + " and " + row[2] + " (BF:97-104)");
            }
            clearFurnace(be);
            check(be.getFuelScaled(52) == 0, "an empty furnace shows fuel " + be.getFuelScaled(52));
            be.fuel = 38_400;
            check(be.getFuelScaled(52) == 52, "a full furnace shows fuel " + be.getFuelScaled(52) + " of 52 pixels");
            be.fuel = 19_200;
            check(be.getFuelScaled(52) == 26, "a half full furnace shows fuel " + be.getFuelScaled(52) + " of 52 pixels");
            clearFurnace(be);
        }).run();
        passed("blast_furnace_fuel_cap").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- blast furnace: flue gas send rate

    // BF:330 getProviderSpeed = max(flue fill * 50 / 1,000, 8) in integer arithmetic: 8 when empty, 8 at 100 (5), 25 at 500, 49 at 999, 50 when full.
    @GameTest(template = TEMPLATE, batch = "hbm11fix_provider_speed", timeoutTicks = 100)
    public static void blast_furnace_provider_speed(GameTestHelper helper) {
        guard(() -> {
            MachineBlastFurnaceBlockEntity be = furnace(helper);
            int[][] rows = { { 0, 8 }, { 100, 8 }, { 160, 8 }, { 180, 9 }, { 500, 25 }, { 999, 49 }, { 1_000, 50 } };
            for(int[] row : rows) {
                be.tanks[1].setFill(row[0]);
                long speed = be.getProviderSpeed(Fluids.FLUE, 0);
                check(speed == row[1], "flue gas " + row[0] + ": provider speed " + speed + ", expected " + row[1] + " (BF:330)");
            }
            be.tanks[1].setFill(0);
        }).run();
        passed("blast_furnace_provider_speed").run();
        helper.succeed();
    }
}
