package com.hbm.gametest;

import api.hbm.energymk2.IEnergyProviderMK2;
import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.energymk2.Nodespace;
import api.hbm.energymk2.PowerNetMK2;
import api.hbm.fluidmk2.FluidNetMK2;
import api.hbm.fluidmk2.IFluidProviderMK2;
import api.hbm.fluidmk2.IFluidReceiverMK2;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineAssemblyMachineBlockEntity;
import com.hbm.blockentity.machine.MachineDeuteriumExtractorBlockEntity;
import com.hbm.blockentity.machine.MachineDeuteriumTowerBlockEntity;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blockentity.network.PipeBaseBlockEntity;
import com.hbm.blocks.DummyBlockType;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.FluidContainerStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.recipes.AssemblyMachineRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilConstructionRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.items.CastPlateItem;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.hbm.uninos.GenNode;
import com.hbm.uninos.NodeNet;
import com.hbm.uninos.UniNodespace;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1F (migration/1.1/F.md, section "证据"): the deuterium extractor and the deuterium extraction tower, their two anvil rows,
 * the rows they open (ass.ivymike, ass.mikedeut and the deuterium cell crafting) and the whole line from water to deuterium cells.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175 (the six machine files are the same at 9889c8e8f), cited per check as file:line:
 * tileentity/machine/TileEntityDeuteriumExtractor.java (TE below), tileentity/machine/TileEntityDeuteriumTower.java (TOWER),
 * blocks/machine/DeuteriumTower.java, inventory/recipes/anvil/AnvilRecipes.java, inventory/recipes/AssemblyMachineRecipes.java and
 * main/CraftingManager.java. Where NEO deliberately differs (the change marks; the anvil's sour gas containers, F.md section 4) the expectation is
 * NEO's and marked NEO.
 * <p>
 * The processing tests drive the machines through their public updateEntity() inside one server tick, so a count of calls is an exact count of
 * machine updates; the world ticker runs between test steps only. Real classes and state: the registered blocks and block entities (the tower placed
 * through setPlacedBy), real red cables and fluid ducts with their UniNodespace nets, the anvil's public executeConstruction with a mock player, a real
 * electrolyser and assembler, the server's recipe manager. Not evidence: a real client (the look overlay, the tower model, JEI), a dedicated server
 * with real players, saved worlds, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class DeuteriumGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11f]";
    static final BlockPos CORE = new BlockPos(8, 1, 8);

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    static MachineDeuteriumExtractorBlockEntity extractor(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get());
        return SmokeTestSupport.blockEntity(helper, pos, MachineDeuteriumExtractorBlockEntity.class);
    }

    static DummyableBlock towerBlock() {
        return (DummyableBlock) NtmBlocks.MACHINE_DEUTERIUM_TOWER.get();
    }

    static MachineDeuteriumTowerBlockEntity tower(GameTestHelper helper, BlockPos core, Direction dir) {
        SmokeTestSupport.place(helper, towerBlock(), core, dir);
        return SmokeTestSupport.blockEntity(helper, core, MachineDeuteriumTowerBlockEntity.class);
    }

    static void set(MachineDeuteriumExtractorBlockEntity be, long power, int water, int heavyWater) {
        be.power = power;
        be.tanks[0].setFill(water);
        be.tanks[1].setFill(heavyWater);
    }

    static String state(MachineDeuteriumExtractorBlockEntity be) {
        return "power " + be.power + ", water " + be.tanks[0].getFill() + ", heavy water " + be.tanks[1].getFill();
    }

    static void expect(MachineDeuteriumExtractorBlockEntity be, long power, int water, int heavyWater, String what) {
        check(be.power == power && be.tanks[0].getFill() == water && be.tanks[1].getFill() == heavyWater,
                what + ": " + state(be) + ", expected power " + power + ", water " + water + ", heavy water " + heavyWater);
    }

    /** One update from the given state, then the expected state. */
    static void step(MachineDeuteriumExtractorBlockEntity be, long power, int water, int heavyWater, long power2, int water2, int heavyWater2, String what) {
        set(be, power, water, heavyWater);
        be.updateEntity();
        expect(be, power2, water2, heavyWater2, what);
    }

    // ---------------------------------------------------------------- 1. processing

    // Covers TE:20-25 (tanks WATER 1,000 and HEAVYWATER 100), :106-109 (10,000 HE) and the update :42-50 with its gates :72-78: at least a twentieth of
    // the battery (500 HE), at least 100 mB of water and room in the heavy water tank; convert = min(capacity 100, water) / 50, at most the room left;
    // water - 50 x convert, heavy water + convert, power - 500.
    @GameTest(template = TEMPLATE, batch = "hbm11f_extractor_process", timeoutTicks = 100)
    public static void extractor_process(GameTestHelper helper) {
        guard(() -> {
            MachineDeuteriumExtractorBlockEntity be = extractor(helper, CORE);
            check(be.tanks[0].getTankType() == Fluids.WATER && be.tanks[0].getMaxFill() == 1_000 && be.tanks[1].getTankType() == Fluids.HEAVYWATER && be.tanks[1].getMaxFill() == 100,
                    "tanks are " + be.tanks[0].getMaxFill() + " " + be.tanks[0].getTankType().getName().getString() + " / " + be.tanks[1].getMaxFill() + " " + be.tanks[1].getTankType().getName().getString() + " (TE:22-24)");
            check(be.getMaxPower() == 10_000L, "max power " + be.getMaxPower() + " (TE:106-109)");

            step(be, 10_000, 1_000, 0, 9_500, 900, 2, "a full extractor, one update");
            // a run from 1,000 mB of water: ten updates, then the water gate stops it with power to spare
            set(be, 10_000, 1_000, 0);
            for(int i = 0; i < 11; i++) be.updateEntity();
            expect(be, 5_000, 0, 20, "eleven updates from 1,000 mB (ten run)");
            // the power gate at a twentieth of the battery
            step(be, 499, 1_000, 0, 499, 1_000, 0, "499 HE (TE:72-74)");
            step(be, 500, 1_000, 0, 0, 900, 2, "exactly 500 HE");
            // the water gate at 100 mB; 100 to 149 mB still convert 2 (divided first, then multiplied)
            step(be, 10_000, 99, 0, 10_000, 99, 0, "99 mB of water (TE:76-78)");
            step(be, 10_000, 100, 0, 9_500, 0, 2, "100 mB of water");
            step(be, 10_000, 149, 0, 9_500, 49, 2, "149 mB of water");
            // a full heavy water tank stops it (TE:43)
            step(be, 10_000, 1_000, 100, 10_000, 1_000, 100, "a full heavy water tank");
            LOGGER.info("{} extractor_process: 100 mB water -> 2 mB heavy water for 500 HE; gates at 500 HE, 100 mB and a full tank", TAG);
        }).run();
        passed("extractor_process").run();
        helper.succeed();
    }

    // Covers TOWER:15-19 (WATER 50,000, HEAVYWATER 5,000), :62-65 (100,000 HE) and the inherited update TE:42-50: convert = min(5,000, water) / 50, so
    // 5,000 mB of water give 100 mB of heavy water for 5,000 HE; the gates at 5,000 HE, 100 mB of water and a full tank.
    @GameTest(template = TEMPLATE, batch = "hbm11f_tower_process", timeoutTicks = 100)
    public static void tower_process(GameTestHelper helper) {
        guard(() -> {
            MachineDeuteriumTowerBlockEntity be = tower(helper, CORE, Direction.NORTH);
            check(be.tanks[0].getTankType() == Fluids.WATER && be.tanks[0].getMaxFill() == 50_000 && be.tanks[1].getTankType() == Fluids.HEAVYWATER && be.tanks[1].getMaxFill() == 5_000,
                    "tanks are " + be.tanks[0].getMaxFill() + " / " + be.tanks[1].getMaxFill() + " (TOWER:17-18)");
            check(be.getMaxPower() == 100_000L, "max power " + be.getMaxPower() + " (TOWER:62-65)");

            step(be, 100_000, 50_000, 0, 95_000, 45_000, 100, "a full tower, one update");
            set(be, 100_000, 50_000, 0);
            for(int i = 0; i < 25; i++) be.updateEntity();
            expect(be, 50_000, 0, 1_000, "twenty-five updates from 50,000 mB: ten run, then the water is gone with half the power left");
            step(be, 4_999, 50_000, 0, 4_999, 50_000, 0, "4,999 HE");
            step(be, 5_000, 50_000, 0, 0, 45_000, 100, "exactly 5,000 HE");
            step(be, 100_000, 99, 0, 100_000, 99, 0, "99 mB of water");
            // below 5,000 mB the water is the limit: 120 mB convert 2
            step(be, 100_000, 120, 0, 95_000, 20, 2, "120 mB of water");
            step(be, 100_000, 50_000, 5_000, 100_000, 50_000, 5_000, "a full heavy water tank");
            LOGGER.info("{} tower_process: 5,000 mB water -> 100 mB heavy water for 5,000 HE; gates at 5,000 HE, 100 mB and a full tank", TAG);
        }).run();
        passed("tower_process").run();
        helper.succeed();
    }

    // Covers TE:44-45: with less room than the water allows, convert is the room left; the water used is 50 x convert and the power is still a full
    // twentieth (TE:49), not a share of it.
    @GameTest(template = TEMPLATE, batch = "hbm11f_partial_space", timeoutTicks = 100)
    public static void extractor_partial_space(GameTestHelper helper) {
        guard(() -> {
            MachineDeuteriumExtractorBlockEntity be = extractor(helper, CORE);
            step(be, 10_000, 1_000, 99, 9_500, 950, 100, "the extractor with 1 mB of room");
            step(be, 10_000, 120, 99, 9_500, 70, 100, "the extractor with 1 mB of room and 120 mB of water");
            MachineDeuteriumTowerBlockEntity tower = tower(helper, new BlockPos(3, 1, 3), Direction.NORTH);
            step(tower, 100_000, 50_000, 4_999, 95_000, 49_950, 5_000, "the tower with 1 mB of room");
            step(tower, 100_000, 50_000, 4_950, 95_000, 47_500, 5_000, "the tower with 50 mB of room");
            LOGGER.info("{} extractor_partial_space: 1 mB of room converts 1 mB for 50 mB of water and the full 500 / 5,000 HE", TAG);
        }).run();
        passed("extractor_partial_space").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. persistence and the change marks

    private static final Set<String> SAVE_KEYS = Set.of("power", "water", "water_max", "water_type", "water_p", "heavyWater", "heavyWater_max", "heavyWater_type",
            "heavyWater_p", "muffled", "tilted");

    // Covers TE:80-94: power as a long, the tanks under "water" and "heavyWater" (FluidTank.writeToNBT: fill, _max, _type, _p), plus the base class's
    // muffled and tilted; nothing else (no inventory). Both machines, loaded into fresh block entities.
    @GameTest(template = TEMPLATE, batch = "hbm11f_save", timeoutTicks = 100)
    public static void save_round_trip(GameTestHelper helper) {
        guard(() -> {
            RegistryAccess registries = helper.getLevel().registryAccess();
            MachineDeuteriumExtractorBlockEntity extractor = extractor(helper, new BlockPos(3, 1, 3));
            MachineDeuteriumTowerBlockEntity tower = tower(helper, CORE, Direction.EAST);
            Object[][] cases = { { extractor, 7_777L, 333, 44, 1_000, 100 }, { tower, 77_777L, 33_333, 4_444, 50_000, 5_000 } };
            for(Object[] c : cases) {
                MachineDeuteriumExtractorBlockEntity be = (MachineDeuteriumExtractorBlockEntity) c[0];
                String label = be.getClass().getSimpleName();
                set(be, (long) c[1], (int) c[2], (int) c[3]);
                CompoundTag tag = be.saveWithoutMetadata(registries);
                check(tag.getAllKeys().equals(SAVE_KEYS), label + ": keys " + tag.getAllKeys() + ", expected " + SAVE_KEYS);
                check(tag.contains("power", Tag.TAG_LONG) && tag.getLong("power") == (long) c[1], label + ": power " + tag.get("power") + " (TE:91 setLong)");
                check(tag.getInt("water") == (int) c[2] && tag.getInt("water_max") == (int) c[4] && tag.getInt("water_type") == Fluids.WATER.getID(),
                        label + ": water " + tag.get("water") + " / " + tag.get("water_max") + " / " + tag.get("water_type"));
                check(tag.getInt("heavyWater") == (int) c[3] && tag.getInt("heavyWater_max") == (int) c[5] && tag.getInt("heavyWater_type") == Fluids.HEAVYWATER.getID(),
                        label + ": heavyWater " + tag.get("heavyWater") + " / " + tag.get("heavyWater_max") + " / " + tag.get("heavyWater_type"));
                MachineDeuteriumExtractorBlockEntity loaded = be instanceof MachineDeuteriumTowerBlockEntity
                        ? new MachineDeuteriumTowerBlockEntity(be.getBlockPos(), be.getBlockState())
                        : new MachineDeuteriumExtractorBlockEntity(be.getBlockPos(), be.getBlockState());
                loaded.loadWithComponents(tag, registries);
                check(loaded.power == (long) c[1] && loaded.tanks[0].getFill() == (int) c[2] && loaded.tanks[1].getFill() == (int) c[3]
                                && loaded.tanks[0].getMaxFill() == (int) c[4] && loaded.tanks[1].getMaxFill() == (int) c[5]
                                && loaded.tanks[0].getTankType() == Fluids.WATER && loaded.tanks[1].getTankType() == Fluids.HEAVYWATER,
                        label + ": loaded " + state(loaded));
            }
            LOGGER.info("{} save_round_trip: power, water and heavyWater round trip for both machines; keys {}", TAG, SAVE_KEYS);
        }).run();
        passed("save_round_trip").run();
        helper.succeed();
    }

    // NEO: the original never marks the tile dirty (TE:36-54); 1.21 only saves chunks marked unsaved. A change of power through setPower, a fluid
    // transfer that changes a tank and a running update mark the chunk; an unchanged setPower, a refused transfer and an idle update do not.
    @GameTest(template = TEMPLATE, batch = "hbm11f_dirty", timeoutTicks = 100)
    public static void dirty_flag(GameTestHelper helper) {
        guard(() -> {
            MachineDeuteriumExtractorBlockEntity be = extractor(helper, CORE);
            LevelChunk chunk = helper.getLevel().getChunkAt(be.getBlockPos());
            set(be, 0, 0, 0);
            chunk.setUnsaved(false);
            be.setPower(0);
            check(!chunk.isUnsaved(), "setPower to the value it holds marked the chunk");
            check(be.transferPower(1_234) == 0 && be.power == 1_234 && chunk.isUnsaved(), "transferPower(1234) left power " + be.power + ", chunk unsaved " + chunk.isUnsaved());
            chunk.setUnsaved(false);
            check(be.transferFluid(Fluids.HEAVYWATER, 0, 50) == 50 && !chunk.isUnsaved(), "a refused heavy water transfer was taken or marked the chunk");
            check(be.transferFluid(Fluids.WATER, 0, 50) == 0 && be.tanks[0].getFill() == 50 && chunk.isUnsaved(), "50 mB of water in did not fill the tank or mark the chunk");
            chunk.setUnsaved(false);
            be.tanks[1].setFill(10);
            be.useUpFluid(Fluids.HEAVYWATER, 0, 4);
            check(be.tanks[1].getFill() == 6 && chunk.isUnsaved(), "4 mB of heavy water out left " + be.tanks[1].getFill() + ", chunk unsaved " + chunk.isUnsaved());
            // an idle update: 1,234 HE but only 50 mB of water
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.power == 1_234 && be.tanks[0].getFill() == 50 && !chunk.isUnsaved(), "an idle update changed " + state(be) + " or marked the chunk");
            // a running update
            set(be, 10_000, 1_000, 0);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.tanks[1].getFill() == 2 && chunk.isUnsaved(), "a running update left " + state(be) + ", chunk unsaved " + chunk.isUnsaved());
            LOGGER.info("{} dirty_flag: power changes, fluid in and out and a running update mark the chunk; unchanged power, refused fluid and idle updates do not", TAG);
        }).run();
        passed("dirty_flag").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. ports through real networks

    /** A power source with exact numbers, added as a provider to the net of a cable. */
    private static class PowerStub implements IEnergyProviderMK2, IEnergyReceiverMK2 {
        long power;
        final long speed;

        PowerStub(long power, long speed) {
            this.power = power;
            this.speed = speed;
        }

        @Override public long getPower() { return this.power; }
        @Override public void setPower(long power) { this.power = power; }
        @Override public long getMaxPower() { return 1_000_000_000L; }
        @Override public long getProviderSpeed() { return this.speed; }
        @Override public long getReceiverSpeed() { return 0; }
        @Override public boolean isLoaded() { return true; }
    }

    /** A fluid source (fill, speed) or sink (demand) at pressure 0 with exact numbers. */
    private static class FluidStub implements IFluidProviderMK2, IFluidReceiverMK2 {
        long fill;
        final long speed;
        final long demand;
        long received;

        FluidStub(long fill, long speed, long demand) {
            this.fill = fill;
            this.speed = speed;
            this.demand = demand;
        }

        @Override public long getFluidAvailable(FluidType type, int pressure) { return pressure == 0 ? this.fill : 0; }
        @Override public void useUpFluid(FluidType type, int pressure, long amount) { if(pressure == 0) this.fill -= amount; }
        @Override public long getProviderSpeed(FluidType type, int pressure) { return this.speed; }
        @Override public long getReceiverSpeed(FluidType type, int pressure) { return this.demand; }
        @Override public long getDemand(FluidType type, int pressure) { return pressure == 0 ? this.demand : 0; }
        @Override public long transferFluid(FluidType type, int pressure, long amount) {
            this.received += amount;
            return 0;
        }
        @Override public FluidTank[] getAllTanks() { return new FluidTank[0]; }
        @Override public boolean isLoaded() { return true; }
    }

    @SuppressWarnings({ "rawtypes" })
    private static NodeNet net(GameTestHelper helper, BlockPos rel, FluidType type) {
        GenNode node = UniNodespace.getNode(helper.getLevel(), helper.absolutePos(rel), type == null ? Nodespace.THE_POWER_PROVIDER : type.getNetworkProvider());
        if(node == null || !node.hasValidNet()) return null;
        return (NodeNet) node.net;
    }

    private static void duct(GameTestHelper helper, BlockPos rel, FluidType type) {
        helper.setBlock(rel, NtmBlocks.FLUID_DUCT_NEO.get());
        ((PipeBaseBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel))).setFluidType(type);
    }

    /** One connection: a red cable (type null) or a duct of the type, the stub on its net, and the machine it serves. */
    private record Link(BlockPos rel, FluidType type, Object stub, MachineDeuteriumExtractorBlockEntity be, String label) { }

    /**
     * Builds every link, waits until each machine is a receiver of its cable and water nets and a provider of its heavy water nets, feeds the stubs for
     * 40 ticks and checks that each cable and water source lost more than 0 and each heavy water sink got more than 0, with the totals equal to what the
     * machines gained or lost. Machines with power never get water here and the reverse, so nothing is converted while the nets run.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void runLinks(GameTestHelper helper, String name, List<Link> links) {
        guard(() -> {
            for(Link l : links) {
                if(l.type() == null) helper.setBlock(l.rel(), NtmBlocks.RED_CABLE.get());
                else duct(helper, l.rel(), l.type());
            }
        }).run();
        Map<MachineDeuteriumExtractorBlockEntity, long[]> start = new LinkedHashMap<>();
        for(Link l : links) start.putIfAbsent(l.be(), new long[] { l.be().power, l.be().tanks[0].getFill(), l.be().tanks[1].getFill() });
        helper.startSequence()
                .thenWaitUntil(guard(() -> {
                    for(Link l : links) {
                        NodeNet n = net(helper, l.rel(), l.type());
                        if(l.type() == null) check(n instanceof PowerNetMK2 p && p.isSubscribed(l.be()), name + ": " + l.label() + " is not yet a receiver of the cable net at " + l.rel());
                        else if(l.type() == Fluids.WATER) check(n instanceof FluidNetMK2 f && f.isSubscribed(l.be()), name + ": " + l.label() + " is not yet a receiver of the water net at " + l.rel());
                        else check(n instanceof FluidNetMK2 f && f.isProvider(l.be()), name + ": " + l.label() + " is not yet a provider of the heavy water net at " + l.rel());
                    }
                }))
                .thenExecuteFor(40, () -> {
                    for(Link l : links) {
                        NodeNet n = net(helper, l.rel(), l.type());
                        if(n == null) continue;
                        if(l.type() == Fluids.HEAVYWATER) n.addReceiver(l.stub());
                        else n.addProvider(l.stub());
                    }
                })
                .thenExecute(guard(() -> {
                    Map<MachineDeuteriumExtractorBlockEntity, long[]> moved = new LinkedHashMap<>();
                    for(Link l : links) {
                        long[] m = moved.computeIfAbsent(l.be(), k -> new long[3]);
                        if(l.type() == null) {
                            long lost = 100_000_000L - ((PowerStub) l.stub()).power;
                            check(lost > 0, name + ": no power moved through " + l.label() + " at " + l.rel());
                            m[0] += lost;
                        } else if(l.type() == Fluids.WATER) {
                            long lost = 1_000_000L - ((FluidStub) l.stub()).fill;
                            check(lost > 0, name + ": no water moved through " + l.label() + " at " + l.rel());
                            m[1] += lost;
                        } else {
                            long got = ((FluidStub) l.stub()).received;
                            check(got > 0, name + ": no heavy water moved through " + l.label() + " at " + l.rel());
                            m[2] += got;
                        }
                    }
                    for(Map.Entry<MachineDeuteriumExtractorBlockEntity, long[]> e : moved.entrySet()) {
                        MachineDeuteriumExtractorBlockEntity be = e.getKey();
                        long[] s = start.get(be);
                        long[] m = e.getValue();
                        check(be.power - s[0] == m[0] && be.tanks[0].getFill() - s[1] == m[1] && s[2] - be.tanks[1].getFill() == m[2],
                                name + ": a machine ended at " + state(be) + " from power " + s[0] + ", water " + s[1] + ", heavy water " + s[2] + "; the nets moved " + m[0] + " HE, "
                                        + m[1] + " mB water in, " + m[2] + " mB heavy water out");
                    }
                    LOGGER.info("{} {}: {} links moved power, water and heavy water", TAG, name, links.size());
                }))
                .thenExecute(passed(name))
                .thenSucceed();
    }

    private static Link power(BlockPos rel, MachineDeuteriumExtractorBlockEntity be, String label) { return new Link(rel, null, new PowerStub(100_000_000L, 1_000L), be, label); }
    private static Link water(BlockPos rel, MachineDeuteriumExtractorBlockEntity be, String label) { return new Link(rel, Fluids.WATER, new FluidStub(1_000_000L, 10L, 0L), be, label); }
    private static Link heavy(BlockPos rel, MachineDeuteriumExtractorBlockEntity be, String label) { return new Link(rel, Fluids.HEAVYWATER, new FluidStub(0L, 0L, 1L), be, label); }

    // Covers TE:27-28 (TilePortShapes.around: the six neighbours, power and both fluids on each, TileEntityLoadedBase.java:47-51) through real nets: one
    // extractor takes power through cables on up, north and east and sends heavy water through ducts on down, south and west; a second the other way
    // round; a third takes water through ducts on all six sides. The first two hold 100 mB of heavy water and no water, the third no power, so nothing is
    // converted while the nets run.
    @GameTest(template = TEMPLATE, batch = "hbm11f_extractor_ports", timeoutTicks = 300)
    public static void extractor_ports(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 3, 3), b = new BlockPos(9, 3, 3), c = new BlockPos(6, 3, 10);
        MachineDeuteriumExtractorBlockEntity[] be = new MachineDeuteriumExtractorBlockEntity[3];
        guard(() -> {
            be[0] = extractor(helper, a);
            be[1] = extractor(helper, b);
            be[2] = extractor(helper, c);
            set(be[0], 0, 0, 100);
            set(be[1], 0, 0, 100);
            set(be[2], 0, 0, 0);
            for(MachineDeuteriumExtractorBlockEntity m : be) {
                Set<BlockPos> con = new HashSet<>();
                for(DirPos p : m.getConPos()) {
                    check(p.makeCompat().equals(m.getBlockPos().relative(p.getDir())), "connection " + p.makeCompat() + " " + p.getDir() + " is not the neighbour on that side");
                    con.add(p.makeCompat());
                }
                check(con.size() == 6, "the extractor has " + con.size() + " distinct connection positions, expected 6 (TilePortShapes.around)");
            }
        }).run();
        List<Link> links = new ArrayList<>();
        for(Direction d : new Direction[] { Direction.UP, Direction.NORTH, Direction.EAST }) {
            links.add(power(a.relative(d), be[0], "extractor A power " + d));
            links.add(heavy(a.relative(d.getOpposite()), be[0], "extractor A heavy water " + d.getOpposite()));
            links.add(power(b.relative(d.getOpposite()), be[1], "extractor B power " + d.getOpposite()));
            links.add(heavy(b.relative(d), be[1], "extractor B heavy water " + d));
        }
        for(Direction d : Direction.values()) links.add(water(c.relative(d), be[2], "extractor C water " + d));
        runLinks(helper, "extractor_ports", links);
    }

    /**
     * The tower's ports per facing as F.md section 2 tabulates them from TOWER.getPorts (:21-35) with rot = dir.getRotation(DOWN): the four bottom
     * cells relative to the core as (x, z), each with its two outward sides; the first is the core.
     */
    private static final Map<Direction, Object[][]> TOWER_PORTS = Map.of(
            Direction.NORTH, new Object[][] { { 0, 0, Direction.EAST, Direction.NORTH }, { 0, 1, Direction.SOUTH, Direction.EAST }, { -1, 1, Direction.SOUTH, Direction.WEST }, { -1, 0, Direction.NORTH, Direction.WEST } },
            Direction.SOUTH, new Object[][] { { 0, 0, Direction.WEST, Direction.SOUTH }, { 0, -1, Direction.NORTH, Direction.WEST }, { 1, -1, Direction.NORTH, Direction.EAST }, { 1, 0, Direction.SOUTH, Direction.EAST } },
            Direction.WEST, new Object[][] { { 0, 0, Direction.NORTH, Direction.WEST }, { 1, 0, Direction.EAST, Direction.NORTH }, { 1, 1, Direction.EAST, Direction.SOUTH }, { 0, 1, Direction.WEST, Direction.SOUTH } },
            Direction.EAST, new Object[][] { { 0, 0, Direction.SOUTH, Direction.EAST }, { -1, 0, Direction.WEST, Direction.SOUTH }, { -1, -1, Direction.WEST, Direction.NORTH }, { 0, -1, Direction.EAST, Direction.NORTH } });

    // Covers DeuteriumTower.java:38-46 (getDimensions {9, 0, 1, 0, 0, 1}, offset 0: 2 x 2 and ten tall, the core on the placed cell), :47-67 (the three
    // bottom cells besides the core are power and fluid proxies, TileEntityProxyCombo(false, true, true)), TOWER:21-35 (eight connection points one block
    // outside the bottom cells) and :37-50 (the render box) in all four facings; proxies take power and water and refuse heavy water (TE:111-124);
    // breaking the core removes the whole tower.
    @GameTest(template = TEMPLATE, batch = "hbm11f_tower_shape", timeoutTicks = 200)
    public static void tower_shape_and_ports(GameTestHelper helper) {
        guard(() -> {
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                MachineDeuteriumTowerBlockEntity core = tower(helper, CORE, dir);
                set(core, 0, 0, 0);
                Object[][] table = TOWER_PORTS.get(dir);
                Set<BlockPos> base = new LinkedHashSet<>();
                Set<String> wantCon = new HashSet<>();
                for(Object[] row : table) {
                    BlockPos cell = CORE.offset((int) row[0], 0, (int) row[1]);
                    base.add(cell);
                    for(int s = 2; s < 4; s++) wantCon.add(helper.absolutePos(cell).relative((Direction) row[s]) + " " + row[s]);
                }
                // the footprint: the four columns, ten tall, nothing else around
                for(int x = -3; x <= 3; x++) for(int y = 0; y <= 11; y++) for(int z = -3; z <= 3; z++) {
                    BlockPos pos = new BlockPos(CORE.getX() + x, y, CORE.getZ() + z);
                    BlockState st = helper.getBlockState(pos);
                    boolean want = base.contains(new BlockPos(pos.getX(), CORE.getY(), pos.getZ())) && y >= CORE.getY() && y <= CORE.getY() + 9;
                    check(st.is(towerBlock()) == want, "facing " + dir + ": cell " + pos + (want ? " is missing" : " is part of the tower"));
                    if(!want) continue;
                    DummyBlockType type = st.getValue(DummyableBlock.TYPE);
                    BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                    if(pos.equals(CORE)) {
                        check(type == DummyBlockType.CORE && st.getValue(DummyableBlock.FACING) == dir && be == core, "facing " + dir + ": the core is " + st + " / " + be);
                    } else if(y == CORE.getY()) {
                        check(type == DummyBlockType.EXTRA && be instanceof ProxyComboBlockEntity, "facing " + dir + ": bottom cell " + pos + " is " + type + " / " + be);
                        ProxyComboBlockEntity proxy = (ProxyComboBlockEntity) be;
                        String label = "facing " + dir + " proxy " + pos;
                        check(proxy.getBlockEntity() == core, label + " resolves to " + proxy.getBlockEntity());
                        check(proxy.transferPower(1_234) == 0 && core.power == 1_234, label + ": transferPower(1234) gave the core " + core.power);
                        core.power = 0;
                        check(proxy.transferFluid(Fluids.WATER, 0, 500) == 0 && core.tanks[0].getFill() == 500, label + ": 500 mB water gave the core " + core.tanks[0].getFill());
                        core.tanks[0].setFill(0);
                        check(proxy.transferFluid(Fluids.HEAVYWATER, 0, 500) == 500 && core.tanks[1].getFill() == 0, label + ": the proxy accepted heavy water (TE:111-114: only sent)");
                        check(proxy.getContainerSize() == 0, label + ": the proxy exposes " + proxy.getContainerSize() + " slots, expected none (no inventory)");
                    } else {
                        check(type == DummyBlockType.DUMMY && be == null, "facing " + dir + ": cell " + pos + " is " + type + " / " + be);
                    }
                }
                Set<String> con = new HashSet<>();
                for(DirPos p : core.getConPos()) con.add(p.makeCompat() + " " + p.getDir());
                check(core.getConPos().length == 8 && con.equals(wantCon), "facing " + dir + ": connection points " + con + ", expected " + wantCon + " (TOWER:21-35)");
                BlockPos c = helper.absolutePos(CORE);
                AABB box = core.getRenderBoundingBox();
                check(box.minX == c.getX() - 1 && box.minY == c.getY() && box.minZ == c.getZ() - 1 && box.maxX == c.getX() + 2 && box.maxY == c.getY() + 10 && box.maxZ == c.getZ() + 2,
                        "facing " + dir + ": the render box is " + box + " (TOWER:40-54)");
                // breaking the core removes the tower
                helper.destroyBlock(CORE);
                for(BlockPos cell : base) for(int y = 0; y <= 9; y++) check(!helper.getBlockState(cell.above(y)).is(towerBlock()), "facing " + dir + ": " + cell.above(y) + " survived breaking the core");
            }
            LOGGER.info("{} tower_shape_and_ports: 2 x 2 x 10 with three proxies and eight connection points in four facings", TAG);
        }).run();
        passed("tower_shape_and_ports").run();
        helper.succeed();
    }

    // The tower facing west through real nets: a cable at one connection point, a water duct at another and a heavy water duct at a third; the core
    // with 100 mB of heavy water and no water takes power, then water (with no power), and sends heavy water.
    @GameTest(template = TEMPLATE, batch = "hbm11f_tower_nets", timeoutTicks = 300)
    public static void tower_port_nets(GameTestHelper helper) {
        MachineDeuteriumTowerBlockEntity[] holder = new MachineDeuteriumTowerBlockEntity[2];
        guard(() -> {
            holder[0] = tower(helper, new BlockPos(4, 1, 4), Direction.WEST);
            holder[1] = tower(helper, new BlockPos(10, 1, 10), Direction.SOUTH);
            set(holder[0], 0, 0, 100);
            set(holder[1], 0, 0, 0);
        }).run();
        // WEST: core (0,0) north and west, (1,0) east and north, (1,1) east and south, (0,1) west and south
        BlockPos w = new BlockPos(4, 1, 4);
        // SOUTH: core (0,0) west and south, (0,-1) north and west, (1,-1) north and east, (1,0) south and east
        BlockPos s = new BlockPos(10, 1, 10);
        List<Link> links = List.of(
                power(w.offset(0, 0, -1), holder[0], "tower W power at the core's north"),
                power(w.offset(2, 0, 1), holder[0], "tower W power at (1,1)'s east"),
                heavy(w.offset(1, 0, -1), holder[0], "tower W heavy water at (1,0)'s north"),
                heavy(w.offset(0, 0, 2), holder[0], "tower W heavy water at (0,1)'s south"),
                water(s.offset(-1, 0, 0), holder[1], "tower S water at the core's west"),
                water(s.offset(1, 0, -2), holder[1], "tower S water at (1,-1)'s north"),
                water(s.offset(2, 0, 0), holder[1], "tower S water at (1,0)'s east"));
        runLinks(helper, "tower_port_nets", links);
    }

    // ---------------------------------------------------------------- 4. recipes

    private static int rowOf(List<AnvilConstructionRecipe> all, Item output) {
        for(int i = 0; i < all.size(); i++) if(all.get(i).output.size() == 1 && all.get(i).output.get(0).stack.is(output)) return i;
        return -1;
    }

    private static String describe(AStack a) {
        if(a instanceof ComparableStack c) return a.stacksize + "x" + BuiltInRegistries.ITEM.getKey(c.item) + "@" + c.meta;
        if(a instanceof TagStack t) return a.stacksize + "x#" + t.tag.location();
        return a.getClass().getSimpleName() + ":" + a;
    }

    private static int count(Player player, Item item) {
        int n = 0;
        for(ItemStack s : player.getInventory().items) if(s.is(item)) n += s.getCount();
        return n;
    }

    private static ItemStack sourGas(Item tank, int count) {
        return MetaHelper.newStack(tank, count, Fluids.SOURGAS.getID());
    }

    // Covers the original AnvilRecipes.java:466-484 at 9889c8e8f (:452-470 at a6d198175), placed before the large pylon (:486): the extractor at tier 2
    // from 12 sulfur, 4 STEEL.shell(), 6 CU.plateCast() and 2 BASIC circuits; the tower at tier 4 from 2 deuterium filters, 5 STEEL.shell(), 12
    // STEEL.pipe(), 8 asbestos concrete, 16 steel scaffolds and 8 of SOURGAS.getDict(1_000). NEO: the last is any registered container holding 1,000 mB
    // of sour gas (F.md section 4, option B): the universal tank and the lead tank, not the 16,000 mB barrel or a tank of another fluid. Both rows built
    // through the public executeConstruction by a mock player, the inputs taken exactly.
    @GameTest(template = TEMPLATE, batch = "hbm11f_anvil", timeoutTicks = 100)
    public static void anvil_rows(GameTestHelper helper) {
        guard(() -> {
            List<AnvilConstructionRecipe> all = AnvilRecipes.getConstruction();
            int ext = rowOf(all, NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.asItem());
            int tow = rowOf(all, NtmBlocks.MACHINE_DEUTERIUM_TOWER.asItem());
            int pylon = rowOf(all, NtmBlocks.RED_PYLON_LARGE.asItem());
            check(ext >= 0 && tow == ext + 1 && pylon == tow + 1, "rows: extractor " + ext + ", tower " + tow + ", large pylon " + pylon + "; expected three in a row (original order)");
            AnvilConstructionRecipe e = all.get(ext), t = all.get(tow);
            List<String> eIn = new ArrayList<>();
            for(AStack a : e.input) eIn.add(describe(a));
            List<String> eWant = List.of("12xhbmsntm:sulfur@" + MetaHelper.WILDCARD_VALUE, "4xhbmsntm:shell_steel@" + MetaHelper.WILDCARD_VALUE,
                    "6xhbmsntm:plate_cast@" + CastPlateItem.Type.COPPER.ordinal(), "2xhbmsntm:circuit_integrated_board@" + MetaHelper.WILDCARD_VALUE);
            check(eIn.equals(eWant), "extractor inputs " + eIn + ", expected " + eWant);
            check(e.tierLower == 2 && e.tierUpper == -1 && e.getOverlay() == AnvilRecipes.OverlayType.CONSTRUCTION && e.output.size() == 1 && e.output.get(0).stack.getCount() == 1 && e.output.get(0).chance == 1F,
                    "extractor row tier " + e.tierLower + ".." + e.tierUpper + ", overlay " + e.getOverlay());
            List<String> tIn = new ArrayList<>();
            for(int i = 0; i < 5; i++) tIn.add(describe(t.input.get(i)));
            List<String> tWant = List.of("2xhbmsntm:deuterium_filter@" + MetaHelper.WILDCARD_VALUE, "5xhbmsntm:shell_steel@" + MetaHelper.WILDCARD_VALUE,
                    "12xhbmsntm:pipe_steel@" + MetaHelper.WILDCARD_VALUE, "8xhbmsntm:concrete_asbestos@" + MetaHelper.WILDCARD_VALUE, "16xhbmsntm:steel_scaffold@" + MetaHelper.WILDCARD_VALUE);
            check(t.input.size() == 6 && tIn.equals(tWant), "tower inputs " + tIn + " and " + t.input.size() + " in all, expected " + tWant + " and the sour gas containers");
            check(t.input.get(5) instanceof FluidContainerStack fc && fc.type == Fluids.SOURGAS && fc.amount == 1_000 && fc.stacksize == 8, "tower input 5 is " + describe(t.input.get(5)));
            check(t.tierLower == 4 && t.tierUpper == -1 && t.getOverlay() == AnvilRecipes.OverlayType.CONSTRUCTION && t.output.size() == 1 && t.output.get(0).stack.getCount() == 1,
                    "tower row tier " + t.tierLower + ".." + t.tierUpper + ", overlay " + t.getOverlay());
            // what JEI, the anvil screen and the executor export list: the lead and the universal tank of sour gas, eight each, nothing else
            List<ItemStack> shown = t.input.get(5).extractForJEI();
            List<String> shownNames = new ArrayList<>();
            for(ItemStack s : shown) shownNames.add(s.getCount() + "x" + BuiltInRegistries.ITEM.getKey(s.getItem()) + "@" + MetaHelper.getMeta(s));
            List<String> shownWant = List.of("8xhbmsntm:fluid_tank_lead_full@" + Fluids.SOURGAS.getID(), "8xhbmsntm:fluid_tank_full@" + Fluids.SOURGAS.getID());
            check(shownNames.equals(shownWant), "the sour gas containers shown are " + shownNames + ", expected " + shownWant);
            check(t.input.get(5).copy().equals(t.input.get(5)) && t.input.get(5).copy().hashCode() == t.input.get(5).hashCode() && t.input.get(5).copy(3).stacksize == 3
                    && t.input.get(5).compareTo(t.input.get(5).copy()) == 0, "FluidContainerStack copy, equals, hashCode or compareTo");

            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            // the extractor at tier 2, refused at tier 1
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(NtmItems.SULFUR.get(), 12));
            player.getInventory().add(new ItemStack(NtmItems.SHELL_STEEL.get(), 4));
            player.getInventory().add(NtmItems.castPlateIngredient(CastPlateItem.Type.COPPER, 6).toStack());
            player.getInventory().add(new ItemStack(NtmItems.CIRCUIT_INTEGRATED_BOARD.get(), 3));
            check(!AnvilRecipes.executeConstruction(player, 1, ext, 0), "the extractor row ran at tier 1");
            check(AnvilRecipes.executeConstruction(player, 2, ext, 0), "the extractor row did not run at tier 2");
            check(count(player, NtmBlocks.MACHINE_DEUTERIUM_EXTRACTOR.asItem()) == 1 && count(player, NtmItems.SULFUR.get()) == 0 && count(player, NtmItems.SHELL_STEEL.get()) == 0
                    && count(player, NtmItems.PLATE_CAST.get()) == 0 && count(player, NtmItems.CIRCUIT_INTEGRATED_BOARD.get()) == 1, "after the extractor row the inventory is " + player.getInventory().items);

            // the tower: universal tanks, lead tanks and a mix are taken; barrels, another fluid and seven tanks are not
            Object[][] cases = {
                    { "8 universal tanks", new ItemStack[] { sourGas(NtmItems.FLUID_TANK_FULL.get(), 8) }, true },
                    { "8 lead tanks", new ItemStack[] { sourGas(NtmItems.FLUID_TANK_LEAD_FULL.get(), 8) }, true },
                    { "5 universal and 3 lead tanks", new ItemStack[] { sourGas(NtmItems.FLUID_TANK_FULL.get(), 5), sourGas(NtmItems.FLUID_TANK_LEAD_FULL.get(), 3) }, true },
                    { "8 barrels", new ItemStack[] { sourGas(NtmItems.FLUID_BARREL_FULL.get(), 8) }, false },
                    { "8 universal tanks of petroleum gas", new ItemStack[] { MetaHelper.newStack(NtmItems.FLUID_TANK_FULL.get(), 8, Fluids.PETROLEUM.getID()) }, false },
                    { "7 universal tanks", new ItemStack[] { sourGas(NtmItems.FLUID_TANK_FULL.get(), 7) }, false } };
            for(Object[] c : cases) {
                player.getInventory().clearContent();
                player.getInventory().add(new ItemStack(NtmItems.DEUTERIUM_FILTER.get(), 2));
                player.getInventory().add(new ItemStack(NtmItems.SHELL_STEEL.get(), 5));
                player.getInventory().add(new ItemStack(NtmItems.PIPE_STEEL.get(), 12));
                player.getInventory().add(new ItemStack(NtmBlocks.CONCRETE_ASBESTOS.get(), 8));
                player.getInventory().add(new ItemStack(NtmBlocks.STEEL_SCAFFOLD.get(), 16));
                int containers = 0;
                for(ItemStack s : (ItemStack[]) c[1]) {
                    containers += s.getCount();
                    check(player.getInventory().add(s.copy()), c[0] + ": the containers did not fit");
                }
                boolean ok = (boolean) c[2];
                if(ok) check(!AnvilRecipes.executeConstruction(player, 3, tow, 0), c[0] + ": the tower row ran at tier 3");
                check(AnvilRecipes.executeConstruction(player, 4, tow, 0) == ok, c[0] + ": the tower row " + (ok ? "did not run" : "ran") + " at tier 4");
                int left = 0;
                for(ItemStack s : player.getInventory().items) if(s.is(NtmItems.FLUID_TANK_FULL.get()) || s.is(NtmItems.FLUID_TANK_LEAD_FULL.get()) || s.is(NtmItems.FLUID_BARREL_FULL.get())) left += s.getCount();
                if(ok) {
                    check(count(player, NtmBlocks.MACHINE_DEUTERIUM_TOWER.asItem()) == 1 && left == containers - 8 && count(player, NtmItems.DEUTERIUM_FILTER.get()) == 0
                            && count(player, NtmItems.FLUID_TANK_EMPTY.get()) == 0 && count(player, NtmItems.FLUID_TANK_LEAD_EMPTY.get()) == 0,
                            c[0] + ": after the tower row " + left + " containers are left and the inventory is " + player.getInventory().items + " (the whole container is used, no empty one back)");
                } else {
                    check(count(player, NtmBlocks.MACHINE_DEUTERIUM_TOWER.asItem()) == 0 && left == containers && count(player, NtmItems.DEUTERIUM_FILTER.get()) == 2,
                            c[0] + ": a refused row changed the inventory " + player.getInventory().items);
                }
            }
            LOGGER.info("{} anvil_rows: extractor at tier 2 and tower at tier 4 match the original; the tower takes universal and lead tanks of sour gas, not barrels, other fluids or 7", TAG);
        }).run();
        passed("anvil_rows").run();
        helper.succeed();
    }

    // Covers the original AssemblyMachineRecipes.java:663-665 ass.ivymike (600 ticks, 100 HE/t: sphere_steel, 4 AL.shell(), 8 CONTROLLER_ADVANCED,
    // 16 KEY_LIGHTGRAY -> nuke_mike; the 528 pool not carried) and :719-721 ass.mikedeut (600 ticks, 100 HE/t: 16 WEAPONSTEEL.plate(), 16 TI.plate(),
    // 10,000 mB deuterium -> mike_deut), and that ass.warheadthermonuke still takes 4,000 mB of deuterium. ass.ivymike runs once in a real assembler.
    @GameTest(template = TEMPLATE, batch = "hbm11f_assembly", timeoutTicks = 100)
    public static void assembly_rows(GameTestHelper helper) {
        guard(() -> {
            GenericRecipe mike = AssemblyMachineRecipes.INSTANCE.recipeNameMap.get("ass.ivymike");
            GenericRecipe deut = AssemblyMachineRecipes.INSTANCE.recipeNameMap.get("ass.mikedeut");
            check(mike != null && deut != null, "ass.ivymike or ass.mikedeut is not registered");
            check(mike.duration == 600 && mike.power == 100 && deut.duration == 600 && deut.power == 100, "setups " + mike.duration + "/" + mike.power + " and " + deut.duration + "/" + deut.power);
            List<String> mikeIn = new ArrayList<>();
            for(AStack a : mike.inputItem) mikeIn.add(describe(a));
            check(mikeIn.equals(List.of("1xhbmsntm:sphere_steel@" + MetaHelper.WILDCARD_VALUE, "4xhbmsntm:shell_aluminium@" + MetaHelper.WILDCARD_VALUE,
                    "8xhbmsntm:circuit_advanced_control_unit@" + MetaHelper.WILDCARD_VALUE, "16x#" + Tags.Items.DYES_LIGHT_GRAY.location())), "ass.ivymike inputs " + mikeIn);
            check(mike.inputFluid == null || mike.inputFluid.length == 0, "ass.ivymike takes fluids");
            check(mike.getPools() == null && deut.getPools() == null, "a 1.1F row has blueprint pools");
            check(mike.outputItem.length == 1 && mike.outputItem[0].getSingle().is(NtmBlocks.NUKE_IVY_MIKE.get().asItem()) && mike.outputItem[0].getSingle().getCount() == 1, "ass.ivymike output");
            List<String> deutIn = new ArrayList<>();
            for(AStack a : deut.inputItem) deutIn.add(describe(a));
            check(deutIn.equals(List.of("16xhbmsntm:plate_weapon_steel@" + MetaHelper.WILDCARD_VALUE, "16xhbmsntm:plate_titanium@" + MetaHelper.WILDCARD_VALUE)), "ass.mikedeut inputs " + deutIn);
            check(deut.inputFluid != null && deut.inputFluid.length == 1 && deut.inputFluid[0].type == Fluids.DEUTERIUM && deut.inputFluid[0].fill == 10_000 && deut.inputFluid[0].pressure == 0,
                    "ass.mikedeut does not take 10,000 mB of deuterium");
            check(deut.outputItem.length == 1 && deut.outputItem[0].getSingle().is(NtmItems.IVY_MIKE_DEUT.get()) && deut.outputItem[0].getSingle().getCount() == 1, "ass.mikedeut output");
            GenericRecipe warhead = AssemblyMachineRecipes.INSTANCE.recipeNameMap.get("ass.warheadthermonuke");
            check(warhead != null && warhead.inputFluid != null && warhead.inputFluid.length == 1 && warhead.inputFluid[0].type == Fluids.DEUTERIUM && warhead.inputFluid[0].fill == 4_000,
                    "ass.warheadthermonuke does not take 4,000 mB of deuterium");

            List<Item> gray = new ArrayList<>();
            for(var h : BuiltInRegistries.ITEM.getTagOrEmpty(Tags.Items.DYES_LIGHT_GRAY)) gray.add(h.value());
            check(!gray.isEmpty() && !gray.contains(NtmItems.POWDER_TITANIUM.get()), "c:dyes/light_gray is " + gray + " (dyes only)");
            ItemStack bomb = runAssembler(helper, "ass.ivymike", new ItemStack[] { new ItemStack(NtmItems.SPHERE_STEEL.get()), new ItemStack(NtmItems.SHELL_ALUMINIUM.get(), 4),
                    new ItemStack(NtmItems.CIRCUIT_ADVANCED_CONTROL_UNIT.get(), 8), new ItemStack(gray.get(0), 16) }, 0);
            check(bomb.is(NtmBlocks.NUKE_IVY_MIKE.get().asItem()) && bomb.getCount() == 1, "ass.ivymike made " + bomb);
            LOGGER.info("{} assembly_rows: ass.ivymike and ass.mikedeut match the original; ass.ivymike made one nuke_ivy_mike", TAG);
        }).run();
        passed("assembly_rows").run();
        helper.succeed();
    }

    /** Original ModuleMachineBase.java:121-124 with speed 1: progress += min(1 / duration, 1) per powered update until it reaches 1. */
    private static int updatesToComplete(int duration) {
        double progress = 0D;
        int updates = 0;
        while(progress < 1D) {
            progress += Math.min(1D / duration, 1D);
            updates++;
        }
        return updates;
    }

    /**
     * One cycle of a real assembler block entity on the given row: the items into slots 4 and on, the row's deuterium (if any) into the input tank through
     * transferFluid, the power for the cycle; returns slot 16. The deuterium is given as an amount the caller has taken from its source.
     */
    private static ItemStack runAssembler(GameTestHelper helper, String name, ItemStack[] inputs, int deuterium) {
        GenericRecipe recipe = AssemblyMachineRecipes.INSTANCE.recipeNameMap.get(name);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 13));
        MachineAssemblyMachineBlockEntity be = new MachineAssemblyMachineBlockEntity(abs, NtmBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState());
        be.setLevel(helper.getLevel());
        be.assemblerModule.recipe = name;
        be.assemblerModule.setupTanks(recipe);
        if(deuterium > 0) {
            long left = be.transferFluid(Fluids.DEUTERIUM, 0, deuterium);
            check(left == 0 && be.inputTank.getFill() == deuterium, name + ": the assembler took " + (deuterium - left) + " of " + deuterium + " mB of deuterium (tank " + be.inputTank.getMaxFill() + ")");
        }
        for(int i = 0; i < inputs.length; i++) be.slots.set(4 + i, inputs[i].copy());
        int done = updatesToComplete(recipe.duration);
        long start = 2L * recipe.duration * recipe.power + 1_000L;
        be.power = start;
        for(int t = 1; t <= done; t++) {
            be.updateEntity();
            if(t < done) check(be.slots.get(16).isEmpty(), name + " update " + t + ": output " + be.slots.get(16) + " before update " + done);
        }
        check(be.power == start - (long) done * recipe.power, name + ": power " + be.power + " after " + done + " updates");
        for(int i = 0; i < inputs.length; i++) check(be.slots.get(4 + i).isEmpty(), name + ": input slot " + (4 + i) + " still holds " + be.slots.get(4 + i));
        check(be.inputTank.getFill() == 0, name + ": " + be.inputTank.getFill() + " mB left in the input tank");
        LOGGER.info("{} {}: {} updates, output {}", TAG, name, done, be.slots.get(16));
        return be.slots.get(16).copy();
    }

    /** CraftingManager.java:129 at 9889c8e8f: DDD / DTD / DDD with D cell_empty and T mike_deut gives 8 cell_deuterium; returns the grid's remainders. */
    private static NonNullList<ItemStack> craftCells(ServerLevel level, ItemStack tank, List<ItemStack> out) {
        ItemStack d = new ItemStack(NtmItems.CELL_EMPTY.get());
        CraftingInput grid = CraftingInput.of(3, 3, List.of(d.copy(), d.copy(), d.copy(), d.copy(), tank.copy(), d.copy(), d.copy(), d.copy(), d.copy()));
        Optional<RecipeHolder<CraftingRecipe>> holder = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        check(holder.isPresent() && holder.get().id().equals(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "cell_deuterium")),
                "the grid of 8 empty cells around a deuterium tank finds " + holder.map(h -> h.id().toString()).orElse("no recipe"));
        out.add(holder.get().value().assemble(grid, level.registryAccess()));
        return holder.get().value().getRemainingItems(grid);
    }

    // Covers CraftingManager.java:129 at 9889c8e8f (:130 at a6d198175) and ModItems.java:3612 at a6d198175 (mike_deut.setContainerItem(tank_steel)):
    // the grid makes 8 deuterium cells and leaves a steel tank where the deuterium tank was; the cells hold 1,000 mB of deuterium each
    // (FluidContainerRegistry). The empty cells alone or a different centre find no recipe.
    @GameTest(template = TEMPLATE, batch = "hbm11f_cells", timeoutTicks = 100)
    public static void cell_deuterium_craft(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            List<ItemStack> out = new ArrayList<>();
            NonNullList<ItemStack> rest = craftCells(level, new ItemStack(NtmItems.IVY_MIKE_DEUT.get()), out);
            check(out.get(0).is(NtmItems.CELL_DEUTERIUM.get()) && out.get(0).getCount() == 8, "the grid made " + out.get(0));
            for(int i = 0; i < 9; i++) {
                if(i == 4) check(rest.get(i).is(NtmItems.TANK_STEEL.get()) && rest.get(i).getCount() == 1, "the centre leaves " + rest.get(i) + ", expected one steel tank");
                else check(rest.get(i).isEmpty(), "cell " + i + " leaves " + rest.get(i));
            }
            check(new ItemStack(NtmItems.IVY_MIKE_DEUT.get()).getCraftingRemainingItem().is(NtmItems.TANK_STEEL.get()), "ivy_mike_deut has no steel tank remainder");
            check(FluidContainerRegistry.getFluidContent(new ItemStack(NtmItems.CELL_DEUTERIUM.get()), Fluids.DEUTERIUM) == 1_000, "a deuterium cell does not hold 1,000 mB");
            ItemStack d = new ItemStack(NtmItems.CELL_EMPTY.get());
            CraftingInput wrong = CraftingInput.of(3, 3, List.of(d.copy(), d.copy(), d.copy(), d.copy(), new ItemStack(NtmItems.TANK_STEEL.get()), d.copy(), d.copy(), d.copy(), d.copy()));
            check(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, wrong, level).map(h -> !h.id().getPath().equals("cell_deuterium")).orElse(true), "a steel tank in the centre makes deuterium cells");
            LOGGER.info("{} cell_deuterium_craft: 8 empty cells and a deuterium tank make 8 deuterium cells and leave a steel tank", TAG);
        }).run();
        passed("cell_deuterium_craft").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. the whole line

    // F.md "证据": water -> heavy water in the tower (TOWER and TE:42-50), heavy water -> deuterium in the 1.1E electrolyser (ElectrolyserFluidRecipes.java:28:
    // 2,000 mB heavy water to 200 mB deuterium and 200 mB oxygen in 10 updates), the deuterium into an assembler on ass.mikedeut (:719-721) and the
    // deuterium tank into 8 deuterium cells (CraftingManager.java:130). Each stage is fed only by what the stage before it produced, moved with the
    // public fluid calls the networks use (getFluidAvailable / useUpFluid on the sender, transferFluid on the receiver); water and power come from outside.
    // Totals: 50 electrolysis runs, 100,000 mB heavy water, 1,000 tower updates and 5,000,000 mB of water.
    @GameTest(template = TEMPLATE, batch = "hbm11f_line", timeoutTicks = 200)
    public static void water_to_deuterium_line(GameTestHelper helper) {
        guard(() -> {
            MachineDeuteriumTowerBlockEntity tower = tower(helper, new BlockPos(2, 1, 2), Direction.NORTH);
            MachineElectrolyserBlockEntity electrolyser = ElectrolyserGameTests.place(helper, Direction.NORTH);
            for(int i = 0; i < 21; i++) electrolyser.setItem(i, ItemStack.EMPTY);
            set(tower, 0, 0, 0);
            // the fluid identifier's job: tank 0 of the electrolyser set to heavy water
            electrolyser.tanks[0].setTankType(Fluids.HEAVYWATER);
            electrolyser.tanks[0].setFill(0);
            for(int t = 1; t < 4; t++) {
                electrolyser.tanks[t].setTankType(Fluids.NONE);
                electrolyser.tanks[t].setFill(0);
            }
            long water = 0, heavy = 0, towerUpdates = 0, electrolyserUpdates = 0;
            // the tower runs until it has made the 100,000 mB the 50 runs need; the electrolyser runs until it holds 10,000 mB of deuterium
            while(electrolyser.tanks[1].getFill() < 10_000 && electrolyserUpdates < 3_000) {
                if(heavy < 100_000) {
                    // water and power from outside, through the tower's receiver calls
                    int room = 50_000 - tower.tanks[0].getFill();
                    water += room - tower.transferFluid(Fluids.WATER, 0, room);
                    tower.transferPower(tower.getMaxPower() - tower.power);
                    int before = tower.tanks[1].getFill();
                    tower.updateEntity();
                    towerUpdates++;
                    heavy += tower.tanks[1].getFill() - before;
                }
                // heavy water from the tower into the electrolyser
                long offer = tower.getFluidAvailable(Fluids.HEAVYWATER, 0);
                long taken = offer - electrolyser.transferFluid(Fluids.HEAVYWATER, 0, offer);
                tower.useUpFluid(Fluids.HEAVYWATER, 0, taken);
                electrolyser.setPower(MachineElectrolyserBlockEntity.MAX_POWER);
                electrolyser.updateEntity();
                electrolyserUpdates++;
            }
            check(towerUpdates == 1_000 && heavy == 100_000 && tower.tanks[1].getFill() == 0, "the tower ran " + towerUpdates + " updates for " + heavy + " mB of heavy water, " + tower.tanks[1].getFill() + " mB left in it");
            check(water - tower.tanks[0].getFill() == 50L * heavy, "the tower used " + (water - tower.tanks[0].getFill()) + " mB of water for " + heavy + " mB of heavy water, expected 50 per mB");
            check(electrolyser.tanks[1].getTankType() == Fluids.DEUTERIUM && electrolyser.tanks[1].getFill() == 10_000 && electrolyser.tanks[2].getTankType() == Fluids.OXYGEN
                            && electrolyser.tanks[2].getFill() == 10_000 && electrolyser.tanks[0].getFill() == 0,
                    "the electrolyser holds " + electrolyser.tanks[0].getFill() + " heavy water, " + electrolyser.tanks[1].getFill() + " " + electrolyser.tanks[1].getTankType().getName().getString()
                            + ", " + electrolyser.tanks[2].getFill() + " " + electrolyser.tanks[2].getTankType().getName().getString() + " after " + electrolyserUpdates + " updates");

            // the deuterium out of the electrolyser into the assembler
            long deut = electrolyser.getFluidAvailable(Fluids.DEUTERIUM, 0);
            check(deut == 10_000, "the electrolyser offers " + deut + " mB of deuterium");
            electrolyser.useUpFluid(Fluids.DEUTERIUM, 0, deut);
            check(electrolyser.tanks[1].getFill() == 0, "the electrolyser kept " + electrolyser.tanks[1].getFill() + " mB of deuterium");
            ItemStack tank = runAssembler(helper, "ass.mikedeut", new ItemStack[] { new ItemStack(NtmItems.PLATE_WEAPON_STEEL.get(), 16), new ItemStack(NtmItems.PLATE_TITANIUM.get(), 16) }, (int) deut);
            check(tank.is(NtmItems.IVY_MIKE_DEUT.get()) && tank.getCount() == 1, "ass.mikedeut made " + tank);

            List<ItemStack> out = new ArrayList<>();
            NonNullList<ItemStack> rest = craftCells(helper.getLevel(), tank, out);
            check(out.get(0).is(NtmItems.CELL_DEUTERIUM.get()) && out.get(0).getCount() == 8 && rest.get(4).is(NtmItems.TANK_STEEL.get()), "the deuterium tank crafted " + out.get(0) + ", leaving " + rest.get(4));
            LOGGER.info("{} water_to_deuterium_line: {} mB water, {} tower updates, {} mB heavy water, {} electrolyser updates, 10,000 mB deuterium, one deuterium tank, 8 cells and a steel tank",
                    TAG, water - tower.tanks[0].getFill(), towerUpdates, heavy, electrolyserUpdates);
        }).run();
        passed("water_to_deuterium_line").run();
        helper.succeed();
    }
}
