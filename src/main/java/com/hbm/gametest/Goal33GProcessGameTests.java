package com.hbm.gametest;

import com.hbm.blockentity.machine.MachineArcWelderBlockEntity;
import com.hbm.blockentity.machine.MachineCompressorBlockEntity;
import com.hbm.blockentity.machine.MachineElectricFurnaceBlockEntity;
import com.hbm.blockentity.machine.MachineMixerBlockEntity;
import com.hbm.blockentity.machine.MachineSolderingStationBlockEntity;
import com.hbm.blockentity.machine.oil.MachineCatalyticCrackerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineCokerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineFractionTowerBlockEntity;
import com.hbm.blockentity.machine.oil.MachineRefineryBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.CastPlateItem;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Core-behaviour tests for the Goal33G process features that had none: soldering-chain, electric-furnace, oil-refining, catalytic-cracking,
 * fractionation, fluid-compression, oil-coking and fluid-mixing. Same template and conventions as {@link Goal33DGameTests}; every test has
 * its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per check as file:line (files under src/main/java/com/hbm/tileentity/machine
 * unless another path is given; recipe classes under src/main/java/com/hbm/inventory/recipes).
 * <p>
 * Each machine is placed the way a player places it (SmokeTestSupport.place for multiblocks, a plain block otherwise; the coker as its core
 * alone, see its test), its inputs are set through its public fields and slots, and it is then ticked by the level's own ticker. Once the
 * chunks tick block entities (SmokeTestSupport.whenTicking) the machine updates once per game tick, so every tick the test steps a model of
 * the ORIGINAL's update once per elapsed game tick (with the game time the update sees, for the machines that work on getTotalWorldTime() % N)
 * and compares the machine with it field by field; a final step checks the end state against constants worked out in the comments.
 * Not evidence: the client (animations, sounds, particles), energy and fluid networks (no cable or duct is attached, so nothing is
 * subscribed or provided), pollution amounts, upgrades, a dedicated server with real players, saved-world upgrades, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33GProcessGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33g-process]";
    private static final BlockPos CORE = new BlockPos(8, 1, 8);

    private static void passed(String test) {
        LOGGER.info("{} {} passed", TAG, test);
    }

    private static <T extends BlockEntity> T placeMultiblock(GameTestHelper helper, Block block, Class<T> type) {
        SmokeTestSupport.place(helper, (DummyableBlock) block, CORE, Direction.NORTH);
        return SmokeTestSupport.blockEntity(helper, CORE, type);
    }

    /** The original's update, stepped once per game tick the machine has ticked, and the comparison with the machine. */
    private interface Model {
        /** One update of the original at the game time the update sees. */
        void step(long gameTime);

        /** Null when the machine matches the model, otherwise the mismatches. */
        @Nullable String diff();

        /** Runs after each comparison; a model that feeds the machine (power top-up) does it here, on both sides. */
        default void observed(long gameTime) { }
    }

    /** Collects field mismatches between the machine and the model. */
    private static final class Diff {
        private final StringBuilder out = new StringBuilder();

        Diff eq(String what, long actual, long model) {
            if(actual != model) out.append(what).append(' ').append(actual).append(" (model ").append(model).append("); ");
            return this;
        }

        Diff ok(String what, boolean ok) {
            if(!ok) out.append(what).append("; ");
            return this;
        }

        Diff tank(String what, FluidTank tank, FluidType type, int fill) {
            ok(what + " holds " + tank.getTankType().getUnlocalizedName() + ", model " + type.getUnlocalizedName(), tank.getTankType() == type);
            return eq(what + " fill", tank.getFill(), fill);
        }

        Diff stack(String what, ItemStack actual, ItemStack kind, int count) {
            boolean ok = count == 0 ? actual.isEmpty() : ItemStack.isSameItemSameComponents(actual, kind) && actual.getCount() == count;
            return ok(what + " is " + actual + ", model " + count + " x " + kind.getItem(), ok);
        }

        @Nullable String result() {
            return out.length() == 0 ? null : out.toString();
        }
    }

    /**
     * Steps {@code model} once per elapsed game tick and compares it with the machine on each of {@code window} ticks, then runs {@code verify}.
     * Runs inside thenExecuteFor, where a thrown assertion would only be retried: mismatches are collected and checked afterwards.
     */
    private static void track(GameTestHelper helper, String test, int window, Model model, Runnable verify) {
        ServerLevel level = helper.getLevel();
        long start = level.getGameTime();
        long[] last = { start };
        int[] observations = { 0 };
        List<String> errors = new ArrayList<>();
        helper.startSequence()
                .thenExecuteFor(window, () -> {
                    try {
                        long now = level.getGameTime();
                        for(long t = last[0] + 1; t <= now; t++) model.step(t);
                        last[0] = now;
                        observations[0]++;
                        String diff = model.diff();
                        if(diff != null && errors.size() < 5) errors.add("game time " + now + " (+" + (now - start) + "): " + diff);
                        model.observed(now);
                    } catch(RuntimeException e) {
                        if(errors.size() < 5) errors.add("game time " + level.getGameTime() + ": unexpected " + e);
                    }
                })
                .thenExecute(guard(() -> {
                    check(errors.isEmpty(), test + ": the machine left the original's model: " + errors);
                    check(observations[0] >= window - 2, test + ": only " + observations[0] + " ticks observed of " + window);
                    verify.run();
                    LOGGER.info("{} {}: {} ticks observed from game time {} to {}", TAG, test, observations[0], start, last[0]);
                }))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- soldering-chain

    /**
     * TileEntityMachineSolderingStation.java:104-144: with a recipe, processTime = duration and consumption = recipe consumption without upgrades
     * (:105-106); while canProcess (power >= consumption, :154) progress += 1 and power -= consumption (:111-112); at progress >= processTime
     * progress is reset, the inputs are consumed and the output goes to slot 6 (:114-122); otherwise progress is 0 (:136-137, :140-141).
     * SolderingRecipes.java:44-52: 3 vacuum tubes + 2 capacitors, 4 PCBs, 4 lead fine wire -> 1 analog circuit, 100 ticks, 100 HE/t.
     * Inputs for two circuits and 30,000 HE: two circuits after 200 ticks, 20,000 HE used, then idle.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_soldering", timeoutTicks = 400)
    public static void g33g_soldering_analog_circuit(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_soldering_analog_circuit", () -> {
            MachineSolderingStationBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_SOLDERING_STATION.get(), MachineSolderingStationBlockEntity.class);
            be.setItem(0, new ItemStack(NtmItems.CIRCUIT_VACUUM_TUBE.get(), 6));
            be.setItem(1, new ItemStack(NtmItems.CIRCUIT_CAPACITOR.get(), 4));
            be.setItem(3, new ItemStack(NtmItems.CIRCUIT_PRINTED_BOARD.get(), 8));
            be.setItem(5, new ItemStack(NtmItems.WIRE_LEAD.get(), 8));
            be.power = 30_000L;
            // The update reads getPower(), min(power, maxPower) (:93, :288), and maxPower starts at 2,000 (:49); maxPower then follows max(consumption x 20,
            // power) (:146). Raising maxPower with the power keeps the 30,000 HE, as a machine charged above 2,000 by its last tick would hold.
            be.maxPower = 30_000L;
            ItemStack circuit = new ItemStack(NtmItems.CIRCUIT_ANALOG_BOARD.get());
            Model model = new Model() {
                long power = 30_000L;
                int progress;
                int crafted;

                @Override public void step(long t) {
                    // two recipes' worth of inputs (SolderingRecipes.java:44-52); no recipe or no power: progress 0 (:136-141, :154)
                    if(crafted >= 2 || power < 100) { progress = 0; return; }
                    progress += 1;          // :111
                    power -= 100;           // :112, consumption 100 (SolderingRecipes.java:44)
                    if(progress >= 100) {   // :114, duration 100 (SolderingRecipes.java:44)
                        progress = 0;
                        crafted++;
                    }
                }

                @Override public String diff() {
                    return new Diff().eq("power", be.power, power).eq("progress", be.progress, progress)
                            .stack("slot 0", be.getItem(0), new ItemStack(NtmItems.CIRCUIT_VACUUM_TUBE.get()), 6 - 3 * crafted)
                            .stack("slot 1", be.getItem(1), new ItemStack(NtmItems.CIRCUIT_CAPACITOR.get()), 4 - 2 * crafted)
                            .stack("slot 3", be.getItem(3), new ItemStack(NtmItems.CIRCUIT_PRINTED_BOARD.get()), 8 - 4 * crafted)
                            .stack("slot 5", be.getItem(5), new ItemStack(NtmItems.WIRE_LEAD.get()), 8 - 4 * crafted)
                            .stack("output slot 6", be.getItem(6), circuit, crafted).result();
                }
            };
            track(helper, "g33g_soldering_analog_circuit", 230, model, () -> {
                // two circuits, 2 x 100 ticks x 100 HE = 20,000 HE (SolderingRecipes.java:44)
                check(be.getItem(6).is(NtmItems.CIRCUIT_ANALOG_BOARD.get()) && be.getItem(6).getCount() == 2, "output " + be.getItem(6) + ", expected 2 analog circuits");
                check(be.power == 10_000L, "power " + be.power + ", expected 10000 (30000 - 2 x 100 x 100)");
                check(be.getItem(0).isEmpty() && be.getItem(1).isEmpty() && be.getItem(3).isEmpty() && be.getItem(5).isEmpty(), "inputs left: " + be.getItem(0) + ", " + be.getItem(1) + ", " + be.getItem(3) + ", " + be.getItem(5));
                passed("g33g_soldering_analog_circuit");
            });
        });
    }

    /**
     * TileEntityMachineArcWelder.java:94-133, the same scheme: processTime = duration, consumption = recipe consumption (:95-96), progress += 1 and
     * power -= consumption while canProcess (:100-102), output to slot 3 at progress >= processTime (:104-115), otherwise progress 0 (:125-133).
     * ArcWelderRecipes.java:57-58: 2 steel cast plates -> 1 steel welded plate, 100 ticks, 500 HE/t. Four plates and 120,000 HE: two welded plates
     * after 200 ticks, 100,000 HE used.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_arc_welder", timeoutTicks = 400)
    public static void g33g_arc_welder_steel_plate(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_arc_welder_steel_plate", () -> {
            MachineArcWelderBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_ARC_WELDER.get(), MachineArcWelderBlockEntity.class);
            ItemStack cast = MetaHelper.newStack(NtmItems.PLATE_CAST.get(), 4, CastPlateItem.Type.STEEL);
            ItemStack welded = MetaHelper.newStack(NtmItems.PLATE_WELDED.get(), CastPlateItem.Type.STEEL);
            be.setItem(0, cast.copy());
            be.power = 120_000L;
            // The original update reads getPower(), min(power, maxPower) (:83, :257-258), and maxPower starts at 2,000 (:45); maxPower then follows
            // max(consumption x 20, power) (:135). Raising maxPower with the power keeps the 120,000 HE, as a machine charged above 2,000 by its last
            // tick would hold.
            be.maxPower = 120_000L;
            Model model = new Model() {
                long power = 120_000L;
                int progress;
                int crafted;

                @Override public void step(long t) {
                    if(crafted >= 2 || power < 500) { progress = 0; return; } // two recipes' worth; :125-133
                    progress += 1;          // :101
                    power -= 500;           // :102, consumption 500 (ArcWelderRecipes.java:57)
                    if(progress >= 100) {   // :104, duration 100 (ArcWelderRecipes.java:57)
                        progress = 0;
                        crafted++;
                    }
                }

                @Override public String diff() {
                    return new Diff().eq("power", be.power, power).eq("progress", be.progress, progress)
                            .stack("slot 0", be.getItem(0), cast, 4 - 2 * crafted)
                            .stack("output slot 3", be.getItem(3), welded, crafted).result();
                }
            };
            track(helper, "g33g_arc_welder_steel_plate", 230, model, () -> {
                check(ItemStack.isSameItemSameComponents(be.getItem(3), welded) && be.getItem(3).getCount() == 2, "output " + be.getItem(3) + ", expected 2 steel welded plates");
                check(be.power == 20_000L, "power " + be.power + ", expected 20000 (120000 - 2 x 100 x 500)");
                check(be.getItem(0).isEmpty(), "cast plates left: " + be.getItem(0));
                passed("g33g_arc_welder_steel_plate");
            });
        });
    }

    // ---------------------------------------------------------------- electric-furnace

    /** The electric furnace is a plain block (MachineElectricFurnaceBlock is no DummyableBlock), placed as Goal31BGameTests.capability_machines does. */
    private static MachineElectricFurnaceBlockEntity placeFurnace(GameTestHelper helper) {
        helper.setBlock(CORE, NtmBlocks.MACHINE_ELECTRIC_FURNACE.get().defaultBlockState());
        return SmokeTestSupport.blockEntity(helper, CORE, MachineElectricFurnaceBlockEntity.class);
    }

    /**
     * The original electric furnace update without upgrades (TileEntityMachineElectricFurnace.java:134-182): maxProgress 100 and consumption 50
     * (:42-43, :151-152); the cooldown counts down first (:145-147) and is set to 20 whenever power < consumption (:97 hasPower, :164-166);
     * canProcess needs an input with a smelting result and no cooldown (:100-104); while powered and processing progress++ and
     * power -= consumption (:168-171); at progress >= maxProgress one item is smelted (:175-178, :110-131); otherwise progress is 0 (:180-181).
     */
    private static final class FurnaceModel {
        long power;
        int cooldown;
        int progress;
        int input;
        int output;

        FurnaceModel(long power, int input) {
            this.power = power;
            this.input = input;
        }

        void step() {
            if(cooldown > 0) cooldown--;             // :145-147
            if(power < 50) cooldown = 20;            // :164-166
            if(power >= 50 && input > 0 && cooldown == 0) {
                progress++;                          // :169
                power -= 50;                         // :171
                if(progress >= 100) {                // :175
                    progress = 0;
                    input--;
                    output++;
                }
            } else {
                progress = 0;                        // :180-181
            }
        }

        String diff(MachineElectricFurnaceBlockEntity be) {
            return new Diff().eq("power", be.power, power).eq("progress", be.progress, progress)
                    .stack("input", be.getItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT), new ItemStack(Items.RAW_IRON), input)
                    .stack("output", be.getItem(MachineElectricFurnaceBlockEntity.SLOT_OUTPUT), new ItemStack(Items.IRON_INGOT), output).result();
        }
    }

    /** Two raw iron and 20,000 HE: an ingot every 100 ticks at 50 HE/t (TileEntityMachineElectricFurnace.java:42-43), 10,000 HE used. */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_electric_furnace", timeoutTicks = 400)
    public static void g33g_electric_furnace_smelting(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_electric_furnace_smelting", () -> {
            MachineElectricFurnaceBlockEntity be = placeFurnace(helper);
            be.setItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT, new ItemStack(Items.RAW_IRON, 2));
            be.power = 20_000L;
            FurnaceModel m = new FurnaceModel(20_000L, 2);
            Model model = new Model() {
                @Override public void step(long t) { m.step(); }
                @Override public String diff() { return m.diff(be); }
            };
            track(helper, "g33g_electric_furnace_smelting", 230, model, () -> {
                ItemStack out = be.getItem(MachineElectricFurnaceBlockEntity.SLOT_OUTPUT);
                check(out.is(Items.IRON_INGOT) && out.getCount() == 2, "output " + out + ", expected 2 iron ingots");
                check(be.getItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT).isEmpty(), "input left: " + be.getItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT));
                check(be.power == 10_000L && be.progress == 0, "power " + be.power + ", progress " + be.progress + ", expected 10000 (20000 - 2 x 100 x 50) and 0");
                passed("g33g_electric_furnace_smelting");
            });
        });
    }

    /**
     * Losing power loses the progress and starts a 20-tick cooldown (TileEntityMachineElectricFurnace.java:145-147, :164-166, :180-181).
     * 2,049 HE runs 40 updates (2,000 HE) and leaves 49 HE, below the 50 HE a tick (:43, :97): progress drops to 0 and the cooldown is held at 20.
     * Ten ticks later 10,000 HE are added (a stand-in for a cable): the furnace idles 19 more updates while the cooldown runs out, then smelts the
     * item in a full 100 ticks from progress 0. End: 1 ingot and 49 + 10,000 - 5,000 = 5,049 HE.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_electric_furnace_power_loss", timeoutTicks = 400)
    public static void g33g_electric_furnace_power_loss(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_electric_furnace_power_loss", () -> {
            MachineElectricFurnaceBlockEntity be = placeFurnace(helper);
            be.setItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT, new ItemStack(Items.RAW_IRON, 1));
            be.power = 2_049L;
            FurnaceModel m = new FurnaceModel(2_049L, 1);
            int[] lost = { -1 };
            long[] lostAt = { -1L };
            long[] toppedAt = { -1L };
            int[] maxProgressBeforeLoss = { 0 };
            Model model = new Model() {
                @Override public void step(long t) {
                    int before = m.progress;
                    m.step();
                    if(lostAt[0] < 0 && before > 0 && m.progress == 0 && m.output == 0) {
                        lostAt[0] = t;
                        lost[0] = before;
                    }
                    if(lostAt[0] < 0) maxProgressBeforeLoss[0] = Math.max(maxProgressBeforeLoss[0], m.progress);
                }

                @Override public String diff() { return m.diff(be); }

                @Override public void observed(long now) {
                    if(toppedAt[0] < 0 && lostAt[0] >= 0 && now >= lostAt[0] + 10) {
                        be.power += 10_000L;
                        m.power += 10_000L;
                        toppedAt[0] = now;
                    }
                }
            };
            track(helper, "g33g_electric_furnace_power_loss", 230, model, () -> {
                check(lost[0] == 40, "progress lost at " + lost[0] + ", expected 40 (2049 HE pays 40 updates of 50 HE)");
                check(toppedAt[0] >= 0, "power was never restored");
                ItemStack out = be.getItem(MachineElectricFurnaceBlockEntity.SLOT_OUTPUT);
                check(out.is(Items.IRON_INGOT) && out.getCount() == 1, "output " + out + ", expected 1 iron ingot");
                check(be.getItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT).isEmpty(), "input left: " + be.getItem(MachineElectricFurnaceBlockEntity.SLOT_INPUT));
                check(be.power == 5_049L && be.progress == 0, "power " + be.power + ", progress " + be.progress + ", expected 5049 (49 + 10000 - 100 x 50) and 0");
                LOGGER.info("{} g33g_electric_furnace_power_loss: progress {} lost at game time {}, power restored at {}", TAG, lost[0], lostAt[0], toppedAt[0]);
                passed("g33g_electric_furnace_power_loss");
            });
        });
    }

    // ---------------------------------------------------------------- oil-refining

    /**
     * TileEntityMachineRefinery.java:271-319 refine, once per update: with power >= 5 and 100 mB of input (:282) and room in every output (:284-288),
     * 100 mB of hot oil (:291) become the recipe outputs (:293), sulfur counts up and every maxSulfur 10 (:53) runs one solid goes to slot 11
     * (:295-311), and power -= 5 (:318). RefineryRecipes.java:26-29, :48-54: HOTOIL -> heavy oil 50, naphtha 25, light oil 15, petroleum 10 and
     * sulfur. 1,000 mB and 1,000 HE (maxPower, :54): ten runs, 500/250/150/100 mB, one sulfur, 950 HE.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_refinery", timeoutTicks = 200)
    public static void g33g_refinery_hot_oil(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_refinery_hot_oil", () -> {
            MachineRefineryBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_REFINERY.get(), MachineRefineryBlockEntity.class);
            check(be.tanks[0].getTankType() == Fluids.HOTOIL, "refinery input tank holds " + be.tanks[0].getTankType().getUnlocalizedName() + ", original HOTOIL (:70)");
            be.tanks[0].setFill(1_000);
            be.power = 1_000L;
            ItemStack sulfurItem = new ItemStack(NtmItems.SULFUR.get());
            Model model = new Model() {
                long power = 1_000L;
                int input = 1_000;
                int runs;
                int sulfur;
                int solids;

                @Override public void step(long t) {
                    if(power < 5 || input < 100) return;                  // :282
                    if(50 * (runs + 1) > 24_000) return;                  // :284-288, output tanks 24,000 (:71-74)
                    input -= 100;                                         // :291
                    runs++;                                               // :293
                    sulfur++;                                             // :295
                    if(sulfur >= 10) { sulfur -= 10; solids++; }          // :297-311
                    power -= 5;                                           // :318
                }

                @Override public String diff() {
                    return new Diff().eq("power", be.power, power).eq("sulfur counter", be.sulfur, sulfur)
                            .tank("input", be.tanks[0], Fluids.HOTOIL, input)
                            .tank("heavy oil", be.tanks[1], Fluids.HEAVYOIL, 50 * runs)
                            .tank("naphtha", be.tanks[2], Fluids.NAPHTHA, 25 * runs)
                            .tank("light oil", be.tanks[3], Fluids.LIGHTOIL, 15 * runs)
                            .tank("petroleum", be.tanks[4], Fluids.PETROLEUM, 10 * runs)
                            .stack("slot 11", be.getItem(11), sulfurItem, solids).result();
                }
            };
            track(helper, "g33g_refinery_hot_oil", 20, model, () -> {
                check(be.tanks[0].getFill() == 0, "input " + be.tanks[0].getFill() + " mB, expected 0");
                check(be.tanks[1].getFill() == 500 && be.tanks[2].getFill() == 250 && be.tanks[3].getFill() == 150 && be.tanks[4].getFill() == 100,
                        "outputs " + be.tanks[1].getFill() + "/" + be.tanks[2].getFill() + "/" + be.tanks[3].getFill() + "/" + be.tanks[4].getFill() + ", expected 500/250/150/100 (RefineryRecipes.java:26-29 x 10)");
                check(be.getItem(11).is(NtmItems.SULFUR.get()) && be.getItem(11).getCount() == 1 && be.sulfur == 0, "slot 11 " + be.getItem(11) + ", counter " + be.sulfur + ", expected 1 sulfur and 0");
                check(be.power == 950L, "power " + be.power + ", expected 950 (1000 - 10 x 5)");
                passed("g33g_refinery_hot_oil");
            });
        });
    }

    // ---------------------------------------------------------------- catalytic-cracking

    /**
     * TileEntityMachineCatalyticCracker.java:45: crack() only when getTotalWorldTime() % 5 == 0; :63-82: up to two runs, each taking 100 mB of oil and
     * 200 mB of steam (:73-75) and adding the recipe outputs plus 2 mB of spent steam (:76-78). Tanks :28-32 (bitumen 4,000, steam 8,000, outputs
     * 4,000/4,000/800). CrackingRecipes.java:25-26, :44: BITUMEN -> oil 80 + aromatics 20. 1,000 mB of bitumen and 2,000 mB of steam: five cracking
     * ticks of two runs, 800 oil, 200 aromatics, 20 spent steam.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_cracker", timeoutTicks = 200)
    public static void g33g_cracker_bitumen(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_cracker_bitumen", () -> {
            // The cracker stands 15 blocks high (MachineCatalyticCracker.java:111, box {14, -13, ..}), above the 12-high template, whose barrier
            // casing would fail checkRequirement: the cells above the template are cleared first.
            int cleared = 0;
            for(int x = 0; x < 16; x++) for(int y = 12; y <= 16; y++) for(int z = 0; z < 16; z++) {
                BlockPos rel = new BlockPos(x, y, z);
                if(!helper.getLevel().getBlockState(helper.absolutePos(rel)).isAir()) {
                    helper.setBlock(rel, net.minecraft.world.level.block.Blocks.AIR);
                    cleared++;
                }
            }
            LOGGER.info("{} g33g_cracker_bitumen: {} cells above the template cleared", TAG, cleared);
            MachineCatalyticCrackerBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_CATALYTIC_CRACKER.get(), MachineCatalyticCrackerBlockEntity.class);
            check(be.tanks[0].getTankType() == Fluids.BITUMEN && be.tanks[1].getTankType() == Fluids.STEAM, "cracker input tanks hold " + be.tanks[0].getTankType().getUnlocalizedName() + " and " + be.tanks[1].getTankType().getUnlocalizedName() + ", original BITUMEN and STEAM (:28-29)");
            be.tanks[0].setFill(1_000);
            be.tanks[1].setFill(2_000);
            List<Long> crackTimes = new ArrayList<>();
            Model model = new Model() {
                int bitumen = 1_000;
                int steam = 2_000;
                int runs;

                @Override public void step(long t) {
                    if(t % 5 != 0) return;                                       // :45
                    boolean cracked = false;
                    for(int i = 0; i < 2; i++) {                                 // :72
                        if(bitumen >= 100 && steam >= 200 && 80 * (runs + 1) <= 4_000 && 20 * (runs + 1) <= 4_000 && 2 * (runs + 1) <= 800) { // :73, :84-86
                            bitumen -= 100;                                      // :74
                            steam -= 200;                                        // :75
                            runs++;                                              // :76-78
                            cracked = true;
                        }
                    }
                    if(cracked) crackTimes.add(t);
                }

                @Override public String diff() {
                    return new Diff().tank("bitumen", be.tanks[0], Fluids.BITUMEN, bitumen).tank("steam", be.tanks[1], Fluids.STEAM, steam)
                            .tank("oil", be.tanks[2], Fluids.OIL, 80 * runs)                 // CrackingRecipes.java:25, :44
                            .tank("aromatics", be.tanks[3], Fluids.AROMATICS, 20 * runs)     // CrackingRecipes.java:26, :44
                            .tank("spent steam", be.tanks[4], Fluids.SPENTSTEAM, 2 * runs)  // :78
                            .result();
                }
            };
            track(helper, "g33g_cracker_bitumen", 40, model, () -> {
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 0, "inputs " + be.tanks[0].getFill() + "/" + be.tanks[1].getFill() + " mB, expected 0/0");
                check(be.tanks[2].getFill() == 800 && be.tanks[3].getFill() == 200 && be.tanks[4].getFill() == 20,
                        "outputs " + be.tanks[2].getFill() + "/" + be.tanks[3].getFill() + "/" + be.tanks[4].getFill() + ", expected 800/200/20 (10 runs of 80/20/2)");
                check(crackTimes.size() == 5, "the original cracks on " + crackTimes.size() + " ticks " + crackTimes + ", expected 5 ticks of two runs");
                for(long t : crackTimes) check(t % 5 == 0, "cracking at game time " + t + ", not a multiple of 5");
                LOGGER.info("{} g33g_cracker_bitumen: cracking at game times {}", TAG, crackTimes);
                passed("g33g_cracker_bitumen");
            });
        });
    }

    // ---------------------------------------------------------------- fractionation

    /**
     * TileEntityMachineFractionTower.java:69: fractionate() only when getTotalWorldTime() % 10 == 0; :101-116: one run takes 100 mB of the input and
     * adds the recipe outputs when both fit (:110, :118-120). Tanks :28-30 (4,000 each). FractionRecipes.java:26: HEAVYOIL -> bitumen 30 +
     * smear 70. A single segment with 1,000 mB of heavy oil: one run every 10 ticks, ten runs, 300 bitumen and 700 smear.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_fraction_tower", timeoutTicks = 300)
    public static void g33g_fraction_tower_heavy_oil(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_fraction_tower_heavy_oil", () -> {
            MachineFractionTowerBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_FRACTION_TOWER.get(), MachineFractionTowerBlockEntity.class);
            check(be.tanks[0].getTankType() == Fluids.HEAVYOIL, "fraction tower input holds " + be.tanks[0].getTankType().getUnlocalizedName() + ", original HEAVYOIL (:28)");
            be.tanks[0].setFill(1_000);
            List<Long> runTimes = new ArrayList<>();
            Model model = new Model() {
                int input = 1_000;
                int runs;

                @Override public void step(long t) {
                    if(t % 10 != 0) return;                                                             // :69
                    if(input >= 100 && 30 * (runs + 1) <= 4_000 && 70 * (runs + 1) <= 4_000) {          // :110, :118-120
                        input -= 100;                                                                   // :111
                        runs++;                                                                         // :112-113
                        runTimes.add(t);
                    }
                }

                @Override public String diff() {
                    return new Diff().tank("heavy oil", be.tanks[0], Fluids.HEAVYOIL, input)
                            .tank("bitumen", be.tanks[1], Fluids.BITUMEN, 30 * runs)   // FractionRecipes.java:26
                            .tank("smear", be.tanks[2], Fluids.SMEAR, 70 * runs)       // FractionRecipes.java:26
                            .result();
                }
            };
            track(helper, "g33g_fraction_tower_heavy_oil", 115, model, () -> {
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 300 && be.tanks[2].getFill() == 700,
                        "tanks " + be.tanks[0].getFill() + "/" + be.tanks[1].getFill() + "/" + be.tanks[2].getFill() + ", expected 0/300/700 (10 runs of 30/70)");
                check(runTimes.size() == 10, "the original runs " + runTimes.size() + " times " + runTimes + ", expected 10");
                for(int i = 1; i < runTimes.size(); i++) check(runTimes.get(i) - runTimes.get(i - 1) == 10, "runs " + runTimes + " are not 10 ticks apart");
                LOGGER.info("{} g33g_fraction_tower_heavy_oil: runs at game times {}", TAG, runTimes);
                passed("g33g_fraction_tower_heavy_oil");
            });
        });
    }

    // ---------------------------------------------------------------- fluid-compression

    /**
     * TileEntityMachineCompressorBase.java:64-114 without upgrades: processTime is the recipe duration, or processTimeBase 100 (:45) without a recipe
     * (:81-88); powerRequirement is powerRequirementBase 2,500 (:47, :89). While canProcess (power strictly above powerRequirement, :144, and the
     * input and output amounts fit, :149, :152) progress++ and power -= powerRequirement (:96-98); at progress >= processTime progress is reset and
     * the fluid moves (:100-103, :155-166); otherwise progress is 0 (:106-108). setupTanks (:168-177) gives the output the input type at
     * pressure + 1 without a recipe, the recipe output with one. The 100,000 HE buffer (:41) pays 39 updates, so the test tops the machine up
     * to 100,000 HE after every tick (a stand-in for a cable) and the model counts what was used.
     */
    private static final class CompressorModel implements Model {
        private final MachineCompressorBlockEntity be;
        private final FluidType input;
        private final FluidType output;
        private final int inputAmount;
        private final int outputAmount;
        private final int time;
        long power = MachineCompressorBlockEntity.MAX_POWER;
        long used;
        int progress;
        int in;
        int out;
        int cycles;

        CompressorModel(MachineCompressorBlockEntity be, FluidType input, int fill, FluidType output, int inputAmount, int outputAmount, int time) {
            this.be = be;
            this.input = input;
            this.output = output;
            this.in = fill;
            this.inputAmount = inputAmount;
            this.outputAmount = outputAmount;
            this.time = time;
        }

        @Override public void step(long t) {
            if(power > 2_500 && in >= inputAmount && out + outputAmount <= 16_000) { // :142-153, tanks 16,000 (:54-55)
                progress++;                                                       // :96
                power -= 2_500;                                                   // :98
                used += 2_500;
                if(progress >= time) {                                            // :100
                    progress = 0;
                    in -= inputAmount;                                            // :160, :163
                    out += outputAmount;                                          // :161, :164
                    cycles++;
                }
            } else {
                progress = 0;                                                     // :107
            }
        }

        @Override public String diff() {
            return new Diff().eq("power", be.power, power).eq("progress", be.progress, progress)
                    .tank("input", be.tanks[0], input, in).eq("input pressure", be.tanks[0].getPressure(), 0)
                    .tank("output", be.tanks[1], output, out).eq("output pressure", be.tanks[1].getPressure(), 1).result();
        }

        @Override public void observed(long now) {
            be.power = MachineCompressorBlockEntity.MAX_POWER;
            power = MachineCompressorBlockEntity.MAX_POWER;
        }
    }

    /** No recipe for steam at pressure 0 (CompressorRecipes.java:22-32): 1,000 mB to pressure 1 every 100 ticks at 2,500 HE/t. 2,000 mB: two cycles. */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_compressor_generic", timeoutTicks = 400)
    public static void g33g_compressor_generic(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_compressor_generic", () -> {
            MachineCompressorBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_COMPRESSOR.get(), MachineCompressorBlockEntity.class);
            be.tanks[0].setTankType(Fluids.STEAM);
            be.tanks[0].setFill(2_000);
            be.power = MachineCompressorBlockEntity.MAX_POWER;
            // generic compression: 1,000 mB in, 1,000 mB out (:149, :160-161), the input type at pressure + 1 (:173), 100 ticks (:45, :87)
            CompressorModel model = new CompressorModel(be, Fluids.STEAM, 2_000, Fluids.STEAM, 1_000, 1_000, 100);
            track(helper, "g33g_compressor_generic", 230, model, () -> {
                check(model.cycles == 2, "the original compressed " + model.cycles + " times, expected 2");
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getTankType() == Fluids.STEAM && be.tanks[1].getFill() == 2_000 && be.tanks[1].getPressure() == 1,
                        "input " + be.tanks[0].getFill() + " mB, output " + be.tanks[1].getFill() + " mB " + be.tanks[1].getTankType().getUnlocalizedName() + " at pressure " + be.tanks[1].getPressure() + ", expected 0 and 2000 STEAM at 1");
                check(model.used == 500_000L, "the original used " + model.used + " HE, expected 500000 (2 x 100 x 2500)");
                passed("g33g_compressor_generic");
            });
        });
    }

    /** CompressorRecipes.java:25: PETROLEUM at pressure 0 -> 2,000 mB PETROLEUM at pressure 1 from 2,000 mB in 20 ticks (:83, :88). 4,000 mB: two cycles. */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_compressor_recipe", timeoutTicks = 300)
    public static void g33g_compressor_petroleum(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_compressor_petroleum", () -> {
            MachineCompressorBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_COMPRESSOR.get(), MachineCompressorBlockEntity.class);
            be.tanks[0].setTankType(Fluids.PETROLEUM);
            be.tanks[0].setFill(4_000);
            be.power = MachineCompressorBlockEntity.MAX_POWER;
            CompressorModel model = new CompressorModel(be, Fluids.PETROLEUM, 4_000, Fluids.PETROLEUM, 2_000, 2_000, 20);
            track(helper, "g33g_compressor_petroleum", 60, model, () -> {
                check(model.cycles == 2, "the original compressed " + model.cycles + " times, expected 2");
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getTankType() == Fluids.PETROLEUM && be.tanks[1].getFill() == 4_000 && be.tanks[1].getPressure() == 1,
                        "input " + be.tanks[0].getFill() + " mB, output " + be.tanks[1].getFill() + " mB " + be.tanks[1].getTankType().getUnlocalizedName() + " at pressure " + be.tanks[1].getPressure() + ", expected 0 and 4000 PETROLEUM at 1");
                check(model.used == 100_000L, "the original used " + model.used + " HE, expected 100000 (2 x 20 x 2500)");
                passed("g33g_compressor_petroleum");
            });
        });
    }

    // ---------------------------------------------------------------- oil-coking

    /**
     * TileEntityMachineCoker.java:67-113: tryPullHeat first (:74); without a heat source below the heat drops by max(heat / 1000, 1) (:204), but not
     * at heat >= maxHeat 100,000 (:46, :182). While canProcess (:137-158: enough input, room for the byproduct and the item) burn = heat / 100
     * (:80); progress += burn and heat -= burn (:84-85); at progress >= processTime 20,000 (:43) progress -= 20,000 and the recipe completes
     * (:87-108). CokerRecipes.java:62: BITUMEN 16,000 mB -> 1 petroleum coke + 1,600 mB OIL_COKER. From 100,000 TU this completes on the 23rd
     * update with 413 progress left (worked out from :80-89 and :204), after which the empty input stops it and only the heat decays.
     * The coker is 23 blocks tall (MachineCokerBlock dimensions {22, 0, 1, 1, 1, 1}) and the template 12, so its core is placed alone, as
     * Goal31DGameTests.core does: the core carries the whole update and nothing below it is a heat source.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_coker", timeoutTicks = 200)
    public static void g33g_coker_bitumen(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_coker_bitumen", () -> {
            helper.setBlock(CORE, NtmBlocks.MACHINE_COKER.get().defaultBlockState());
            MachineCokerBlockEntity be = SmokeTestSupport.blockEntity(helper, CORE, MachineCokerBlockEntity.class);
            be.tanks[0].setTankType(Fluids.BITUMEN);
            be.tanks[0].setFill(16_000);
            be.heat = 100_000;
            ItemStack coke = new ItemStack(NtmItems.COKE_PETROLEUM.get());
            int[] updates = { 0 };
            int[] completedOn = { -1 };
            Model model = new Model() {
                int heat = 100_000;
                int progress;
                int input = 16_000;
                int byproduct;
                int made;

                @Override public void step(long t) {
                    updates[0]++;
                    if(heat < 100_000) heat = Math.max(heat - Math.max(heat / 1000, 1), 0);       // :182, :204
                    if(input >= 16_000 && byproduct + 1_600 <= 8_000 && made < 64) {               // :148-154, byproduct tank 8,000 (:55)
                        int burn = heat / 100;                                                     // :80
                        if(burn > 0) {
                            progress += burn;                                                      // :84
                            heat -= burn;                                                          // :85
                            if(progress >= 20_000) {                                               // :87
                                progress -= 20_000;                                                // :89
                                made++;                                                            // :96-102
                                byproduct += 1_600;                                                // :104-106
                                input -= 16_000;                                                   // :108
                                if(completedOn[0] < 0) completedOn[0] = updates[0];
                            }
                        }
                    }
                }

                @Override public String diff() {
                    return new Diff().eq("heat", be.heat, heat).eq("progress", be.progress, progress)
                            .tank("input", be.tanks[0], Fluids.BITUMEN, input)
                            .tank("byproduct", be.tanks[1], Fluids.OIL_COKER, byproduct)
                            .stack("output slot", be.getItem(MachineCokerBlockEntity.SLOT_OUTPUT), coke, made).result();
                }
            };
            track(helper, "g33g_coker_bitumen", 40, model, () -> {
                check(completedOn[0] == 23, "the original completes on update " + completedOn[0] + ", expected 23");
                ItemStack out = be.getItem(MachineCokerBlockEntity.SLOT_OUTPUT);
                check(out.is(NtmItems.COKE_PETROLEUM.get()) && out.getCount() == 1, "output " + out + ", expected 1 petroleum coke (CokerRecipes.java:62)");
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getTankType() == Fluids.OIL_COKER && be.tanks[1].getFill() == 1_600,
                        "input " + be.tanks[0].getFill() + " mB, byproduct " + be.tanks[1].getFill() + " mB, expected 0 and 1600 OIL_COKER (CokerRecipes.java:62)");
                check(be.progress == 413, "progress " + be.progress + ", expected the 413 left over the 20000 on update 23");
                passed("g33g_coker_bitumen");
            });
        });
    }

    // ---------------------------------------------------------------- fluid-mixing

    /**
     * TileEntityMachineMixer.java:70-109 without upgrades: consumption 50 (:85); canProcess (:161-196) sets the input tanks from the recipe of the
     * output type (:176-177) and needs both inputs (:179-180), power >= consumption (:183) and room for the output (:185), then processTime is the
     * recipe's (:194); progress++ and power -= consumption (:94-95); at progress >= processTime the inputs are used and the output added (:102-105,
     * :198-207); otherwise progress is 0 (:107-108). MixerRecipes.java:63: RADIOSOLVENT 1,000 mB from REFORMGAS 750 + CHLORINE 250 in 50 ticks.
     * Inputs for two batches and 10,000 HE (maxPower, :38): two batches after 100 ticks, 5,000 HE used.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_proc_mixer", timeoutTicks = 300)
    public static void g33g_mixer_radiosolvent(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g_mixer_radiosolvent", () -> {
            MachineMixerBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_MIXER.get(), MachineMixerBlockEntity.class);
            be.tanks[2].setTankType(Fluids.RADIOSOLVENT);
            // Only the output type is preset; the machine sets the input tanks from the recipe even without power (:176-177, :182)
            be.canProcess();
            check(be.tanks[0].getTankType() == Fluids.REFORMGAS && be.tanks[1].getTankType() == Fluids.CHLORINE,
                    "input tanks " + be.tanks[0].getTankType().getName().getString() + " / " + be.tanks[1].getTankType().getName().getString() + " after the setup, expected REFORMGAS / CHLORINE (TileEntityMachineMixer.java:176-177, MixerRecipes.java:63)");
            be.tanks[0].setFill(1_500);
            be.tanks[1].setFill(500);
            be.power = 10_000L;
            Model model = new Model() {
                long power = 10_000L;
                int progress;
                int first = 1_500;
                int second = 500;
                int out;

                @Override public void step(long t) {
                    if(first >= 750 && second >= 250 && power >= 50 && out + 1_000 <= 24_000) { // :179-185, output tank 24,000 (:58)
                        progress++;                                                         // :94
                        power -= 50;                                                        // :95
                        if(progress >= 50) {                                                // :102, processTime 50 (MixerRecipes.java:63)
                            first -= 750;                                                   // :203
                            second -= 250;                                                  // :204
                            out += 1_000;                                                   // :206
                            progress = 0;                                                   // :104
                        }
                    } else {
                        progress = 0;                                                       // :108
                    }
                }

                @Override public String diff() {
                    return new Diff().eq("power", be.power, power).eq("progress", be.progress, progress)
                            .tank("first input", be.tanks[0], Fluids.REFORMGAS, first)
                            .tank("second input", be.tanks[1], Fluids.CHLORINE, second)
                            .tank("output", be.tanks[2], Fluids.RADIOSOLVENT, out).result();
                }
            };
            track(helper, "g33g_mixer_radiosolvent", 120, model, () -> {
                check(be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 0 && be.tanks[2].getFill() == 2_000,
                        "tanks " + be.tanks[0].getFill() + "/" + be.tanks[1].getFill() + "/" + be.tanks[2].getFill() + ", expected 0/0/2000 (2 x MixerRecipes.java:63)");
                check(be.power == 5_000L && be.progress == 0, "power " + be.power + ", progress " + be.progress + ", expected 5000 (10000 - 2 x 50 x 50) and 0");
                passed("g33g_mixer_radiosolvent");
            });
        });
    }
}
