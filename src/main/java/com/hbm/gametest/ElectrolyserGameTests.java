package com.hbm.gametest;

import api.hbm.energymk2.IEnergyProviderMK2;
import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.energymk2.Nodespace;
import api.hbm.energymk2.PowerNetMK2;
import api.hbm.fluidmk2.FluidNetMK2;
import api.hbm.fluidmk2.IFluidProviderMK2;
import api.hbm.fluidmk2.IFluidReceiverMK2;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.FoundryCastingBlockEntity;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blockentity.network.PipeBaseBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.hbm.uninos.GenNode;
import com.hbm.uninos.NodeNet;
import com.hbm.uninos.UniNodespace;
import com.hbm.util.CrucibleUtil;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1E (migration/1.1/E.md, the GameTest bullet of section "证据"), the electrolysis machine: the multiblock in four facings, its 16
 * port proxies and connection positions, power and water through a back, a side and a front port, the eight fluid rows, the fluid rules (byproduct
 * merging, blocked slots, the output retyping, progress kept while blocked), metal rows, the three upgrade formulas, pouring both molten stacks, the new
 * CrucibleUtil overload, and the NBT and sync round trips. The menus, automation and the two recipe tables are in {@link ElectrolyserMenuGameTests}.
 * Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175 (the electrolyser files are the same at 9889c8e8f), cited per check as file:line; the files are
 * blocks/machine/MachineElectrolyser.java, tileentity/machine/TileEntityElectrolyser.java (TE below), inventory/recipes/ElectrolyserFluidRecipes.java,
 * ElectrolyserMetalRecipes.java, util/CrucibleUtil.java, handler/MultiblockHandlerXR.java. Where NEO deliberately differs (the 16 proxies are placed on
 * the port blocks of TE:125-154; an unknown material id reads as no stack) the expectation is NEO's and marked NEO.
 * <p>
 * The processing tests drive the machine through its public updateEntity() inside one server tick, so a count of calls is an exact count of machine
 * updates; the world ticker runs between test steps only. Real classes and state: the registered block and its block entities placed through
 * setPlacedBy, block breaking with neighbour updates, real red cables and fluid ducts with their UniNodespace nets, a real foundry mold and casting
 * basin, NBT through saveWithoutMetadata / loadWithComponents and the sync buffer. Not evidence: a real client (rendering, the stream particles, the
 * screens), a dedicated server with real players, saved worlds from an earlier version, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class ElectrolyserGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11e]";
    static final BlockPos CORE = new BlockPos(8, 1, 8);

    /** TE:57 maxPower. */
    static final long MAX_POWER = 20_000_000L;
    /** TE:58-59 usageOreBase, usageFluidBase. */
    static final int USAGE_BASE = 10_000;
    /** TE:70 maxMaterial = MaterialShapes.BLOCK.q(16): 16 * 9 ingots * 72 quanta (MaterialShapes.java:44,55). */
    static final int MAX_MATERIAL = 16 * 9 * 72;
    /** MaterialShapes.java:37,44 */
    static final int NUGGET = 8, INGOT = 72;

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- placement helpers

    static DummyableBlock block() {
        return (DummyableBlock) NtmBlocks.MACHINE_ELECTROLYSER.get();
    }

    static MachineElectrolyserBlockEntity place(GameTestHelper helper, Direction dir) {
        SmokeTestSupport.place(helper, block(), CORE, dir);
        return SmokeTestSupport.blockEntity(helper, CORE, MachineElectrolyserBlockEntity.class);
    }

    /** f blocks along the facing, s blocks along facing.getClockWise() (the original's getRotation(UP), TE:129), y blocks up. */
    static BlockPos at(BlockPos core, Direction dir, int f, int s, int y) {
        return core.relative(dir, f).relative(dir.getClockWise(), s).above(y);
    }

    /**
     * One MultiblockHandlerXR box {up, down, back, front, +rot, -rot} around a centre (original MultiblockHandlerXR.java:99-116: for SOUTH the array is
     * taken as is, N = behind the facing, S = ahead, W = getRotation(UP) of SOUTH, E = its opposite; the other facings rotate the same way).
     */
    private static void box(Set<BlockPos> cells, BlockPos centre, Direction dir, int up, int down, int back, int front, int plusRot, int minusRot) {
        for(int y = -down; y <= up; y++) for(int f = -back; f <= front; f++) for(int s = -minusRot; s <= plusRot; s++) cells.add(at(centre, dir, f, s, y));
    }

    /**
     * Every cell of the machine: getDimensions {0, 0, 5, 5, 1, 3} (MachineElectrolyser.java:27-29), the seven extra boxes of fillSpace / checkRequirement
     * (:86-92, :112-118) and the five boxes {0, 0, 0, 0, -1, 2} three blocks above the core at +4, +2, 0, -2, -4 along the facing (:93-97, :120-124).
     */
    static Set<BlockPos> cells(BlockPos core, Direction dir) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        box(cells, core, dir, 0, 0, 5, 5, 1, 3);
        box(cells, core, dir, 2, -1, 5, 5, 1, 1);
        box(cells, core, dir, 3, -3, 5, 5, 0, 0);
        box(cells, core, dir, 3, -1, 4, -4, -3, 3);
        box(cells, core, dir, 3, -1, 2, -2, -3, 3);
        box(cells, core, dir, 3, -1, 0, 0, -3, 3);
        box(cells, core, dir, 3, -1, -2, 2, -3, 3);
        box(cells, core, dir, 3, -1, -4, 4, -3, 3);
        for(int step : new int[] { 4, 2, 0, -2, -4 }) box(cells, core.relative(dir, step).above(3), dir, 0, 0, 0, 0, -1, 2);
        return cells;
    }

    /**
     * The 16 ports of TE.getPorts (:125-154) in their order, each as the port block and the side it faces: three at the back (C - 5d + {-r, 0, +r},
     * facing -d), five on the right (C + {-4, -2, 0, 2, 4}d + r, facing r), five on the left (C + {-4..4}d - 3r, facing -r), three at the front
     * (C + 5d + {-r, 0, +r}, facing d). NEO places its 16 proxies on these blocks (E.md section 1, NEO).
     */
    static List<DirPos> ports(BlockPos core, Direction dir) {
        Direction rot = dir.getClockWise();
        List<DirPos> out = new ArrayList<>();
        for(int s : new int[] { -1, 0, 1 }) out.add(new DirPos(at(core, dir, -5, s, 0), dir.getOpposite()));
        for(int f : new int[] { -4, -2, 0, 2, 4 }) out.add(new DirPos(at(core, dir, f, 1, 0), rot));
        for(int f : new int[] { -4, -2, 0, 2, 4 }) out.add(new DirPos(at(core, dir, f, -3, 0), rot.getOpposite()));
        for(int s : new int[] { -1, 0, 1 }) out.add(new DirPos(at(core, dir, 5, s, 0), dir));
        return out;
    }

    static Set<BlockPos> portBlocks(BlockPos core, Direction dir) {
        Set<BlockPos> out = new LinkedHashSet<>();
        for(DirPos p : ports(core, dir)) out.add(p.makeCompat());
        return out;
    }

    static void fill(FluidTank tank, FluidType type, int amount) {
        tank.setTankType(type);
        tank.setFill(amount);
    }

    static void tick(MachineElectrolyserBlockEntity be, int times) {
        for(int i = 0; i < times; i++) be.updateEntity();
    }

    static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getCount() + "x" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b) && a.getCount() == b.getCount();
    }

    // ---------------------------------------------------------------- 1. multiblock

    // Covers MachineElectrolyser.java:27-33 (dimensions, offset 5), :80-102 fillSpace and :104-127 checkRequirement (the same boxes; one occupied block
    // anywhere refuses the placement), the EXTRA proxies (NEO: on the port blocks of TE:125-154), BlockDummyable's removal of the whole machine.
    @GameTest(template = TEMPLATE, batch = "hbm11e_structure", timeoutTicks = 200)
    public static void electrolyser_structure(GameTestHelper helper) {
        guard(() -> {
            DummyableBlock block = block();
            check(block.getOffset() == 5, "getOffset is " + block.getOffset() + ", the original :31-33 gives 5");
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                Set<BlockPos> cells = cells(CORE, dir);
                Set<BlockPos> extras = portBlocks(CORE, dir);
                check(cells.size() == 157, "facing " + dir + ": the expected footprint has " + cells.size() + " cells, expected 55 + 66 + 11 + 15 + 10 = 157");
                check(extras.size() == 16 && cells.containsAll(extras), "facing " + dir + ": the 16 port blocks are not all machine cells");
                SmokeTestSupport.place(helper, block, CORE, dir);
                SmokeTestSupport.assertFootprint(helper, block, CORE, dir, cells, extras, MachineElectrolyserBlockEntity.class);
                helper.destroyBlock(CORE);
                SmokeTestSupport.assertCleared(helper, block, CORE, "facing " + dir + " after breaking the core");
            }

            // breaking any one block removes the whole machine: every cell facing NORTH
            int broken = 0;
            for(BlockPos pos : cells(CORE, Direction.NORTH)) {
                SmokeTestSupport.place(helper, block, CORE, Direction.NORTH);
                check(helper.getBlockState(CORE).is(block), "facing NORTH: the machine was not placed before breaking " + pos);
                helper.destroyBlock(pos);
                SmokeTestSupport.assertCleared(helper, block, CORE, "facing NORTH after breaking " + pos);
                broken++;
            }
            // and in the other facings one block of each kind: a back, side and front proxy, a plain dummy of each extra box and a top block
            int[][] samples = { { -5, 0, 0 }, { 0, 1, 0 }, { 2, -3, 0 }, { 5, 1, 0 }, { -3, -2, 0 }, { 4, 1, 2 }, { -5, 0, 3 }, { 2, -3, 3 }, { -4, -2, 3 }, { 0, -1, 3 } };
            for(Direction dir : new Direction[] { Direction.EAST, Direction.SOUTH, Direction.WEST }) {
                for(int[] s : samples) {
                    BlockPos pos = at(CORE, dir, s[0], s[1], s[2]);
                    SmokeTestSupport.place(helper, block, CORE, dir);
                    check(cells(CORE, dir).contains(pos) && helper.getBlockState(pos).is(block), "facing " + dir + ": sample " + pos + " is not a machine block");
                    helper.destroyBlock(pos);
                    SmokeTestSupport.assertCleared(helper, block, CORE, "facing " + dir + " after breaking " + pos);
                    broken++;
                }
            }

            // one occupied block of any box refuses the whole placement (checkRequirement :110-124): main box, {2,-1,..}, {3,-3,..}, a column, a top box
            int[][] obstacles = { { -5, -3, 0 }, { 0, 1, 2 }, { -5, 0, 3 }, { 4, -3, 2 }, { -4, -2, 3 }, { 2, -1, 3 } };
            int refused = 0;
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                for(int[] o : obstacles) {
                    BlockPos pos = at(CORE, dir, o[0], o[1], o[2]);
                    check(cells(CORE, dir).contains(pos), "obstacle " + pos + " is not a machine cell facing " + dir);
                    helper.setBlock(pos, Blocks.STONE);
                    SmokeTestSupport.place(helper, block, CORE, dir);
                    SmokeTestSupport.assertCleared(helper, block, CORE, "facing " + dir + " with stone at " + pos);
                    check(helper.getBlockState(pos).is(Blocks.STONE), "the obstacle at " + pos + " was replaced");
                    helper.setBlock(pos, Blocks.AIR);
                    refused++;
                }
            }
            LOGGER.info("{} structure: 157 cells and 16 proxies in four facings, {} single-block breaks removed the machine, {} obstructed placements refused", TAG, broken, refused);
        }).run();
        passed("electrolyser_structure").run();
        helper.succeed();
    }

    // Covers MachineElectrolyser.java:20-24 (EXTRA = TileEntityProxyCombo().inventory().power().fluid()), TE.getPorts :125-154 and PortDef.make (the
    // connection is one block beyond the port block along its side), TE:485-502 the render box.
    @GameTest(template = TEMPLATE, batch = "hbm11e_proxies", timeoutTicks = 200)
    public static void electrolyser_proxies(GameTestHelper helper) {
        guard(() -> {
            ItemStack marker = new ItemStack(NtmItems.CRYSTAL_IRON.get(), 5);
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                MachineElectrolyserBlockEntity core = place(helper, dir);
                List<DirPos> want = ports(CORE, dir);
                DirPos[] con = core.getConPos();
                check(con.length == 16, "facing " + dir + ": " + con.length + " connection positions, expected 16");
                for(int i = 0; i < 16; i++) {
                    BlockPos port = helper.absolutePos(want.get(i).makeCompat());
                    Direction side = want.get(i).getDir();
                    BlockPos expected = port.relative(side);
                    check(con[i].makeCompat().equals(expected) && con[i].getDir() == side, "facing " + dir + ": connection " + i + " is " + con[i].makeCompat() + " " + con[i].getDir()
                            + ", expected " + expected + " " + side + " (TE:" + (132 + i + (i >= 3 ? 1 : 0) + (i >= 8 ? 1 : 0) + (i >= 13 ? 1 : 0)) + ")");

                    ProxyComboBlockEntity proxy = SmokeTestSupport.blockEntity(helper, want.get(i).makeCompat(), ProxyComboBlockEntity.class);
                    String label = "facing " + dir + " port " + i;
                    check(proxy.getBlockEntity() == core, label + ": the proxy resolves to " + proxy.getBlockEntity());
                    // inventory
                    check(proxy.getContainerSize() == 21, label + ": the proxy exposes " + proxy.getContainerSize() + " slots, expected 21 (TE:91)");
                    proxy.setItem(14, marker.copy());
                    check(same(core.getItem(14), marker), label + ": the proxy did not write through to the core slot 14");
                    core.setItem(14, ItemStack.EMPTY);
                    // power
                    long left = proxy.transferPower(1_234);
                    check(left == 0 && core.getPower() == 1_234, label + ": transferPower(1234) left " + left + ", the core holds " + core.getPower());
                    check(proxy.getMaxPower() == MAX_POWER && proxy.canConnect(side), label + ": proxy max power " + proxy.getMaxPower() + " or the port refuses its side");
                    core.setPower(0);
                    // fluid
                    long rest = proxy.transferFluid(Fluids.WATER, 0, 500);
                    check(rest == 0 && core.tanks[0].getFill() == 500, label + ": transferFluid(WATER, 500) left " + rest + ", tank 0 holds " + core.tanks[0].getFill());
                    core.tanks[0].setFill(0);
                    FluidTank[] tanks = proxy.getAllTanks();
                    check(tanks.length == 4 && tanks[0] == core.tanks[0] && tanks[3] == core.tanks[3] && proxy.canConnect(Fluids.WATER, side),
                            label + ": the proxy does not expose the core's four tanks or refuses a WATER duct");
                }
                BlockPos c = helper.absolutePos(CORE);
                AABB box = core.getRenderBoundingBox();
                check(box.minX == c.getX() - 5 && box.minY == c.getY() && box.minZ == c.getZ() - 5 && box.maxX == c.getX() + 6 && box.maxY == c.getY() + 4 && box.maxZ == c.getZ() + 6,
                        "facing " + dir + ": the render box is " + box + " (TE:491-498: x-5, y, z-5 .. x+6, y+4, z+6)");
                helper.destroyBlock(CORE);
                SmokeTestSupport.assertCleared(helper, block(), CORE, "facing " + dir);
            }
        }).run();
        passed("electrolyser_proxies").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. power and water through a back, a side and a front port

    /** A power source with exact numbers, added as a provider to the net of the cable at a port. */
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

    /** A WATER source at pressure 0 with exact numbers, added as a provider to the net of the duct at a port. */
    private static class FluidStub implements IFluidProviderMK2, IFluidReceiverMK2 {
        long fill;
        final long speed;

        FluidStub(long fill, long speed) {
            this.fill = fill;
            this.speed = speed;
        }

        @Override public long getFluidAvailable(FluidType type, int pressure) { return pressure == 0 ? this.fill : 0; }
        @Override public void useUpFluid(FluidType type, int pressure, long amount) { if(pressure == 0) this.fill -= amount; }
        @Override public long getProviderSpeed(FluidType type, int pressure) { return this.speed; }
        @Override public long getReceiverSpeed(FluidType type, int pressure) { return 0; }
        @Override public long getDemand(FluidType type, int pressure) { return 0; }
        @Override public long transferFluid(FluidType type, int pressure, long amount) { return amount; }
        @Override public FluidTank[] getAllTanks() { return new FluidTank[0]; }
        @Override public boolean isLoaded() { return true; }
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static NodeNet net(GameTestHelper helper, BlockPos rel, boolean power) {
        GenNode node = UniNodespace.getNode(helper.getLevel(), helper.absolutePos(rel), power ? Nodespace.THE_POWER_PROVIDER : Fluids.WATER.getNetworkProvider());
        if(node == null || !node.hasValidNet()) return null;
        return (NodeNet) node.net;
    }

    /**
     * A red cable at one connection position of the group and a WATER duct at another (TE:161-162: every port is a power and a fluid port; NEO subscribes
     * the core at each connection position, E.md section 1). Once the core is subscribed to both nets, a source on each net feeds it for 40 ticks: the core
     * gains exactly what the power source loses minus what processing water used (usageFluid 10000 per update, TE:175,180), and the water source loses
     * exactly the water in tank 0 plus 2000 per 200 mB of hydrogen made (ElectrolyserFluidRecipes.java:27).
     */
    private static void portFeed(GameTestHelper helper, String name, Direction dir, int cableIndex, int ductIndex) {
        MachineElectrolyserBlockEntity[] holder = new MachineElectrolyserBlockEntity[1];
        BlockPos[] at = new BlockPos[2];
        PowerStub power = new PowerStub(100_000_000L, 100_000L);
        FluidStub water = new FluidStub(1_000_000L, 500L);
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, dir);
            holder[0] = be;
            List<DirPos> ports = ports(CORE, dir);
            at[0] = ports.get(cableIndex).makeCompat().relative(ports.get(cableIndex).getDir());
            at[1] = ports.get(ductIndex).makeCompat().relative(ports.get(ductIndex).getDir());
            helper.setBlock(at[0], NtmBlocks.RED_CABLE.get());
            helper.setBlock(at[1], NtmBlocks.FLUID_DUCT_NEO.get());
            ((PipeBaseBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at[1]))).setFluidType(Fluids.WATER);
        }).run();
        MachineElectrolyserBlockEntity be = holder[0];
        helper.startSequence()
                .thenWaitUntil(guard(() -> {
                    NodeNet cable = net(helper, at[0], true);
                    NodeNet duct = net(helper, at[1], false);
                    check(cable instanceof PowerNetMK2 p && p.isSubscribed(be), name + ": the core is not yet a receiver of the cable net at " + at[0]);
                    check(duct instanceof FluidNetMK2 f && f.isSubscribed(be), name + ": the core is not yet a receiver of the duct net at " + at[1]);
                }))
                .thenExecute(guard(() -> check(be.getPower() == 0 && be.tanks[0].getFill() == 0, name + ": the core already holds power " + be.getPower() + " or water " + be.tanks[0].getFill())))
                .thenExecuteFor(40, () -> {
                    NodeNet cable = net(helper, at[0], true);
                    NodeNet duct = net(helper, at[1], false);
                    if(cable != null) cable.addProvider(power);
                    if(duct != null) duct.addProvider(water);
                })
                .thenExecute(guard(() -> {
                    int processed = be.tanks[1].getFill() / 200;
                    long updates = 10L * processed + be.progressFluid;
                    long lost = 100_000_000L - power.power;
                    check(lost > 0 && be.getPower() > 0, name + ": no power reached the core through " + at[0] + " (source lost " + lost + ")");
                    check(lost == be.getPower() + updates * USAGE_BASE, name + ": the source lost " + lost + ", the core holds " + be.getPower() + " and used " + updates + " x 10000");
                    long taken = 1_000_000L - water.fill;
                    check(taken > 0, name + ": no water reached the core through " + at[1]);
                    check(taken == be.tanks[0].getFill() + 2_000L * processed, name + ": the water source lost " + taken + ", tank 0 holds " + be.tanks[0].getFill() + " and " + processed + " runs used 2000 each");
                    LOGGER.info("{} {}: power {} in through {}, water {} in through {}, {} runs", TAG, name, lost, at[0], taken, at[1], processed);
                }))
                .thenExecute(passed(name))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm11e_port_back", timeoutTicks = 300)
    public static void electrolyser_port_back(GameTestHelper helper) {
        portFeed(helper, "electrolyser_port_back", Direction.NORTH, 0, 2);
    }

    @GameTest(template = TEMPLATE, batch = "hbm11e_port_right", timeoutTicks = 300)
    public static void electrolyser_port_right(GameTestHelper helper) {
        portFeed(helper, "electrolyser_port_right", Direction.EAST, 3, 7);
    }

    @GameTest(template = TEMPLATE, batch = "hbm11e_port_left", timeoutTicks = 300)
    public static void electrolyser_port_left(GameTestHelper helper) {
        portFeed(helper, "electrolyser_port_left", Direction.SOUTH, 8, 12);
    }

    @GameTest(template = TEMPLATE, batch = "hbm11e_port_front", timeoutTicks = 300)
    public static void electrolyser_port_front(GameTestHelper helper) {
        portFeed(helper, "electrolyser_port_front", Direction.WEST, 13, 15);
    }

    @SuppressWarnings("rawtypes")
    private static NodeNet fluidNet(GameTestHelper helper, BlockPos rel, FluidType type) {
        GenNode node = UniNodespace.getNode(helper.getLevel(), helper.absolutePos(rel), type.getNetworkProvider());
        if(node == null || !node.hasValidNet()) return null;
        return (NodeNet) node.net;
    }

    // Covers the output tanks offered to the network: the original's fluid port of the NONE type is inactive (TilePort.java:159-164 isEnabled, the
    // NONE network provider), so a tank of NONE is never a provider. A duct of NONE at the connection position of port 0 and a HYDROGEN duct at that of
    // port 15; with tank 1 HYDROGEN 100 mB and tank 2 NONE 100 mB one update makes the core a provider of the hydrogen net (the control) and not of the
    // NONE net. No power, so canProcessFluid stops before it retypes the outputs (TE:309).
    @SuppressWarnings({ "rawtypes", "unchecked" })
    @GameTest(template = TEMPLATE, batch = "hbm11e_none_tank", timeoutTicks = 200)
    public static void electrolyser_none_tank(GameTestHelper helper) {
        MachineElectrolyserBlockEntity[] holder = new MachineElectrolyserBlockEntity[1];
        BlockPos[] at = new BlockPos[2];
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            holder[0] = be;
            List<DirPos> ports = ports(CORE, Direction.NORTH);
            at[0] = ports.get(0).makeCompat().relative(ports.get(0).getDir());
            at[1] = ports.get(15).makeCompat().relative(ports.get(15).getDir());
            helper.setBlock(at[0], NtmBlocks.FLUID_DUCT_NEO.get());
            helper.setBlock(at[1], NtmBlocks.FLUID_DUCT_NEO.get());
            PipeBaseBlockEntity none = (PipeBaseBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at[0]));
            check(none.getFluidType() == Fluids.NONE, "a new duct is " + none.getFluidType().getName().getString() + ", expected NONE");
            ((PipeBaseBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at[1]))).setFluidType(Fluids.HYDROGEN);
        }).run();
        MachineElectrolyserBlockEntity be = holder[0];
        helper.startSequence()
                .thenWaitUntil(guard(() -> {
                    check(fluidNet(helper, at[0], Fluids.NONE) != null, "the NONE duct at " + at[0] + " has no net yet");
                    check(fluidNet(helper, at[1], Fluids.HYDROGEN) != null, "the HYDROGEN duct at " + at[1] + " has no net yet");
                }))
                .thenExecute(guard(() -> {
                    NodeNet none = fluidNet(helper, at[0], Fluids.NONE);
                    NodeNet hydrogen = fluidNet(helper, at[1], Fluids.HYDROGEN);
                    none.removeProvider(be);
                    hydrogen.removeProvider(be);
                    be.setPower(0);
                    fill(be.tanks[1], Fluids.HYDROGEN, 100);
                    fill(be.tanks[2], Fluids.NONE, 100);
                    be.updateEntity();
                    check(be.tanks[2].getTankType() == Fluids.NONE && be.tanks[2].getFill() == 100, "tank 2 changed to " + be.tanks[2].getFill() + " " + be.tanks[2].getTankType().getName().getString());
                    check(hydrogen.isProvider(be), "control: the core with 100 mB of hydrogen in tank 1 is not a provider of the hydrogen net at " + at[1]);
                    check(!none.isProvider(be), "the core with 100 mB in a NONE tank 2 is a provider of the NONE net at " + at[0]);
                    fill(be.tanks[1], Fluids.HYDROGEN, 0);
                    fill(be.tanks[2], Fluids.OXYGEN, 0);
                }))
                .thenExecute(passed("electrolyser_none_tank"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 3. the fluid page

    /** One fluid row as the original writes it (ElectrolyserFluidRecipes.java:27-35; a row without a duration runs 20 ticks, :118-124). */
    record FluidRow(int line, FluidType input, int amount, FluidType out1, int amount1, FluidType out2, int amount2, int duration, ItemStack... byproducts) { }

    private static ItemStack s(Item item, int count) {
        return new ItemStack(item, count);
    }

    /** NUGGET_MERCURY is the original's ingot_mercury (registry name nugget_mercury, ModItems.java:2258); NEO item for each original item per E.md section 5. */
    static List<FluidRow> fluidRows() {
        return List.of(
                new FluidRow(27, Fluids.WATER, 2_000, Fluids.HYDROGEN, 200, Fluids.OXYGEN, 200, 10),
                new FluidRow(28, Fluids.HEAVYWATER, 2_000, Fluids.DEUTERIUM, 200, Fluids.OXYGEN, 200, 10),
                new FluidRow(29, Fluids.VITRIOL, 1_000, Fluids.SULFURIC_ACID, 500, Fluids.CHLORINE, 500, 20, s(NtmItems.POWDER_IRON.get(), 1), s(NtmItems.NUGGET_MERCURY.get(), 1)),
                new FluidRow(30, Fluids.SLOP, 1_000, Fluids.MERCURY, 250, Fluids.NONE, 0, 20, s(NtmItems.NITER.get(), 2), s(NtmItems.POWDER_LIMESTONE.get(), 2), s(NtmItems.SULFUR.get(), 1)),
                new FluidRow(31, Fluids.REDMUD, 450, Fluids.MERCURY, 150, Fluids.LYE, 50, 20,
                        s(NtmItems.POWDER_TITANIUM.get(), 3), s(NtmItems.POWDER_IRON.get(), 3), s(NtmItems.POWDER_ALUMINIUM.get(), 2)),
                new FluidRow(32, Fluids.ALUMINA, 200, Fluids.CARBONDIOXIDE, 100, Fluids.NONE, 0, 40, s(NtmItems.POWDER_ALUMINIUM.get(), 7), s(NtmItems.FLUORITE.get(), 2)),
                new FluidRow(34, Fluids.POTASSIUM_CHLORIDE, 250, Fluids.CHLORINE, 125, Fluids.NONE, 0, 20, s(NtmItems.DUST.get(), 1)),
                new FluidRow(35, Fluids.CALCIUM_CHLORIDE, 250, Fluids.CHLORINE, 125, Fluids.CALCIUM_SOLUTION, 125, 20));
    }

    /** Empties the slots and tanks the fluid page uses and fills tank 0. */
    private static void resetFluid(MachineElectrolyserBlockEntity be, FluidType input, int amount) {
        for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
        fill(be.tanks[0], input, amount);
        fill(be.tanks[1], Fluids.NONE, 0);
        fill(be.tanks[2], Fluids.NONE, 0);
        be.progressFluid = 0;
        be.progressOre = 0;
        be.setPower(MAX_POWER);
    }

    // Covers TE.updateEntity :164-199 (one pass without overdrive; progress, power per update, process at progress >= getDurationFluid) and
    // canProcessFluid / processFluids :307-357 for all eight rows: the input fed straight into tank 0 (HEAVYWATER and the others have no survival source
    // in NEO, E.md section 6), base durations 10, 10, 20, 20, 20, 40, 20, 20, both outputs including NONE 0, the byproducts into 11 + i.
    @GameTest(template = TEMPLATE, batch = "hbm11e_fluid_rows", timeoutTicks = 100)
    public static void electrolyser_fluid_rows(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            int[] durations = new int[8];
            int i = 0;
            for(FluidRow row : fluidRows()) {
                String label = row.input().getName().getString() + " (ElectrolyserFluidRecipes.java:" + row.line() + ")";
                resetFluid(be, row.input(), row.amount() + 7);
                check(be.getDurationFluid() == row.duration(), label + ": getDurationFluid is " + be.getDurationFluid() + ", expected " + row.duration() + " (TE:434-440)");
                for(int k = 1; k < row.duration(); k++) {
                    be.updateEntity();
                    check(be.progressFluid == k && be.tanks[0].getFill() == row.amount() + 7, label + ": after " + k + " updates progress " + be.progressFluid + ", tank 0 " + be.tanks[0].getFill());
                }
                be.updateEntity();
                check(be.progressFluid == 0 && be.tanks[0].getFill() == 7, label + ": after " + row.duration() + " updates progress " + be.progressFluid + ", tank 0 " + be.tanks[0].getFill() + ", expected 0 and 7");
                check(be.tanks[1].getTankType() == row.out1() && be.tanks[1].getFill() == row.amount1(), label + ": tank 1 holds " + be.tanks[1].getFill() + " " + be.tanks[1].getTankType().getName().getString());
                check(be.tanks[2].getTankType() == row.out2() && be.tanks[2].getFill() == row.amount2(), label + ": tank 2 holds " + be.tanks[2].getFill() + " " + be.tanks[2].getTankType().getName().getString());
                check(be.getPower() == MAX_POWER - (long) row.duration() * USAGE_BASE, label + ": power " + be.getPower() + ", expected " + (MAX_POWER - (long) row.duration() * USAGE_BASE));
                for(int b = 0; b < 3; b++) {
                    ItemStack want = b < row.byproducts().length ? row.byproducts()[b] : ItemStack.EMPTY;
                    check(same(be.getItem(11 + b), want), label + ": slot " + (11 + b) + " holds " + describe(be.getItem(11 + b)) + ", expected " + describe(want));
                }
                durations[i++] = row.duration();
            }
            be.setPower(0);
            LOGGER.info("{} fluid rows: 8 rows once each, durations {}", TAG, java.util.Arrays.toString(durations));
        }).run();
        passed("electrolyser_fluid_rows").run();
        helper.succeed();
    }

    // Covers canProcessFluid :307-333 (power first :309; the outputs retyped :314-315 before the amounts :316-318; a byproduct slot that is empty, or the
    // same item with room :320-330), processFluids :344-356 (stacks merge), and :177-199 (a blocked recipe keeps its progress; nothing resets it).
    @GameTest(template = TEMPLATE, batch = "hbm11e_fluid_rules", timeoutTicks = 100)
    public static void electrolyser_fluid_rules(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            ItemStack iron = new ItemStack(NtmItems.POWDER_IRON.get());
            ItemStack mercury = new ItemStack(NtmItems.NUGGET_MERCURY.get());

            // byproducts merge into the stacks already there
            resetFluid(be, Fluids.VITRIOL, 2_000);
            tick(be, 40);
            check(same(be.getItem(11), s(iron.getItem(), 2)) && same(be.getItem(12), s(mercury.getItem(), 2)) && be.tanks[0].getFill() == 0,
                    "two VITRIOL runs left " + describe(be.getItem(11)) + " / " + describe(be.getItem(12)) + ", tank 0 " + be.tanks[0].getFill() + ", expected 2 iron powder and 2 mercury");

            // a different item in a byproduct slot blocks the recipe; progress is kept while blocked and the run finishes after the remaining updates
            resetFluid(be, Fluids.VITRIOL, 1_000);
            tick(be, 5);
            check(be.progressFluid == 5, "VITRIOL progress " + be.progressFluid + " after 5 updates");
            be.setItem(11, new ItemStack(Items.DIRT));
            check(!be.canProcessFluid(), "dirt in slot 11 does not block the VITRIOL row (TE:327)");
            long power = be.getPower();
            tick(be, 10);
            check(be.progressFluid == 5 && be.tanks[0].getFill() == 1_000 && be.getPower() == power, "while blocked: progress " + be.progressFluid + ", tank 0 " + be.tanks[0].getFill() + ", power used " + (power - be.getPower()));
            be.setItem(11, ItemStack.EMPTY);
            tick(be, 14);
            check(be.progressFluid == 19 && be.tanks[0].getFill() == 1_000, "after unblocking, 14 updates: progress " + be.progressFluid + ", expected 19");
            be.updateEntity();
            check(be.progressFluid == 0 && be.tanks[0].getFill() == 0 && same(be.getItem(11), iron), "the 20th update did not finish the run: progress " + be.progressFluid + ", slot 11 " + describe(be.getItem(11)));

            // a full stack of the same byproduct blocks; one below the limit does not (slot.stackSize + byproduct.stackSize > max, TE:328)
            resetFluid(be, Fluids.VITRIOL, 1_000);
            be.setItem(11, s(iron.getItem(), 64));
            check(!be.canProcessFluid(), "64 iron powder in slot 11 does not block");
            be.setItem(11, s(iron.getItem(), 63));
            check(be.canProcessFluid(), "63 iron powder in slot 11 blocks");
            be.setItem(11, ItemStack.EMPTY);
            be.setItem(12, s(mercury.getItem(), 64));
            check(!be.canProcessFluid(), "64 mercury in slot 12 does not block");
            be.setItem(12, ItemStack.EMPTY);

            // the slot compares item and metadata only (isItemEqual, TE:327): the same item with another meta blocks, a meta 0 component merges with none
            be.setItem(11, MetaHelper.newStack(iron.getItem(), 5, 1));
            check(!be.canProcessFluid(), "iron powder of meta 1 in slot 11 does not block the VITRIOL row (TE:327 compares the damage)");
            be.setItem(11, MetaHelper.newStack(iron.getItem(), 5, 0));
            check(be.canProcessFluid(), "iron powder with a meta 0 component in slot 11 blocks the VITRIOL row (TE:327: same item, damage 0)");
            be.processFluids();
            check(be.getItem(11).is(iron.getItem()) && be.getItem(11).getCount() == 6 && MetaHelper.getMeta(be.getItem(11)) == 0 && same(be.getItem(12), mercury),
                    "VITRIOL onto 5 meta-0 iron powder left slot 11 " + describe(be.getItem(11)) + ", slot 12 " + describe(be.getItem(12)) + "; expected 6 iron powder and 1 mercury (TE:350-354)");

            // not enough input (:316), no room in an output tank (:317-318)
            resetFluid(be, Fluids.WATER, 1_999);
            check(!be.canProcessFluid(), "1999 mB of water runs the 2000 mB row");
            be.tanks[0].setFill(2_000);
            check(be.canProcessFluid(), "2000 mB of water does not run");
            be.tanks[1].setFill(15_801);
            check(!be.canProcessFluid(), "15801 + 200 mB of hydrogen fits a 16000 mB tank");
            be.tanks[1].setFill(15_800);
            check(be.canProcessFluid(), "15800 + 200 mB of hydrogen does not fit");
            be.tanks[1].setFill(0);
            be.tanks[2].setFill(15_801);
            check(!be.canProcessFluid(), "15801 + 200 mB of oxygen fits");

            // the same input fluid keeps the outputs; a different one retypes and so empties them before any amount is checked (:314-316)
            resetFluid(be, Fluids.WATER, 0);
            fill(be.tanks[1], Fluids.HYDROGEN, 1_000);
            fill(be.tanks[2], Fluids.OXYGEN, 600);
            check(!be.canProcessFluid(), "an empty tank 0 runs");
            check(be.tanks[1].getTankType() == Fluids.HYDROGEN && be.tanks[1].getFill() == 1_000 && be.tanks[2].getFill() == 600, "the unchanged input emptied the outputs");
            // without power nothing is retyped (:309 returns first)
            be.setPower(USAGE_BASE - 1);
            fill(be.tanks[0], Fluids.REDMUD, 0);
            check(!be.canProcessFluid() && be.tanks[1].getTankType() == Fluids.HYDROGEN && be.tanks[1].getFill() == 1_000, "without power the outputs were retyped");
            be.setPower(MAX_POWER);
            check(!be.canProcessFluid(), "an empty REDMUD tank runs");
            check(be.tanks[1].getTankType() == Fluids.MERCURY && be.tanks[1].getFill() == 0 && be.tanks[2].getTankType() == Fluids.LYE && be.tanks[2].getFill() == 0,
                    "switching the input to REDMUD left tank 1 " + be.tanks[1].getFill() + " " + be.tanks[1].getTankType().getName().getString() + ", tank 2 " + be.tanks[2].getFill()
                            + " " + be.tanks[2].getTankType().getName().getString() + "; expected MERCURY 0 and LYE 0");
            // through updateEntity as well: hydrogen left over from water is gone after one update with REDMUD in tank 0
            resetFluid(be, Fluids.WATER, 2_000);
            tick(be, 10);
            check(be.tanks[1].getFill() == 200, "water made " + be.tanks[1].getFill() + " mB of hydrogen");
            fill(be.tanks[0], Fluids.REDMUD, 450);
            be.updateEntity();
            check(be.tanks[1].getTankType() == Fluids.MERCURY && be.tanks[1].getFill() == 0 && be.progressFluid == 1, "after switching to REDMUD tank 1 holds "
                    + be.tanks[1].getFill() + " " + be.tanks[1].getTankType().getName().getString() + ", progress " + be.progressFluid);

            // too little power: no progress, no power used (:309)
            resetFluid(be, Fluids.WATER, 2_000);
            be.setPower(USAGE_BASE - 1);
            tick(be, 5);
            check(be.progressFluid == 0 && be.getPower() == USAGE_BASE - 1, "with 9999 HE progress " + be.progressFluid + ", power " + be.getPower());
            be.setPower(0);
        }).run();
        passed("electrolyser_fluid_rules").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 4. the metal page

    record MetalRow(int line, Item crystal, MaterialStack left, MaterialStack right, ItemStack... byproducts) { }

    /** Three rows of ElectrolyserMetalRecipes.java: both outputs nuggets (:109-112), two byproduct kinds (:44-48, :81-85, the cryolite chunk is CHUNK_CRYOLITE). */
    static List<MetalRow> metalSample() {
        return List.of(
                new MetalRow(109, NtmItems.CRYSTAL_RARE.get(), new MaterialStack(Mats.MAT_ZIRCONIUM, 6 * NUGGET), new MaterialStack(Mats.MAT_BORON, 2 * NUGGET),
                        s(NtmItems.POWDER_DESH_MIX.get(), 3)),
                new MetalRow(44, NtmItems.CRYSTAL_GOLD.get(), new MaterialStack(Mats.MAT_GOLD, 6 * INGOT), new MaterialStack(Mats.MAT_LEAD, 2 * INGOT),
                        s(NtmItems.POWDER_LITHIUM_TINY.get(), 3), s(NtmItems.NUGGET_MERCURY.get(), 2)),
                new MetalRow(81, NtmItems.CRYSTAL_ALUMINIUM.get(), new MaterialStack(Mats.MAT_ALUMINIUM, 2 * INGOT), new MaterialStack(Mats.MAT_IRON, 2 * INGOT),
                        s(NtmItems.CHUNK_CRYOLITE.get(), 4), s(NtmItems.POWDER_LITHIUM_TINY.get(), 3)));
    }

    private static void resetMetal(MachineElectrolyserBlockEntity be, Item crystal, int count) {
        for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
        be.setItem(14, new ItemStack(crystal, count));
        fill(be.tanks[0], Fluids.WATER, 0);
        fill(be.tanks[3], Fluids.NITRIC_ACID, 1_000);
        be.leftStack = null;
        be.rightStack = null;
        be.progressFluid = 0;
        be.progressOre = 0;
        be.setPower(MAX_POWER);
    }

    // Covers canProcessMetal :359-391 (a crystal, power, 100 mB of nitric acid, a row; the molten stacks must be the same material and stay within
    // maxMaterial), processMetal :393-426 (left += output1, right += output2, byproducts into 15 + i, 100 mB of acid, one crystal), getDurationMetal
    // :428-433 (600 ticks, ElectrolyserMetalRecipes.java:261 / the record default) and :189-198.
    @GameTest(template = TEMPLATE, batch = "hbm11e_metal_rows", timeoutTicks = 100)
    public static void electrolyser_metal_rows(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            check(MachineElectrolyserBlockEntity.MAX_MATERIAL == MAX_MATERIAL, "maxMaterial is " + MachineElectrolyserBlockEntity.MAX_MATERIAL + ", the original TE:70 gives BLOCK.q(16) = 10368");
            for(MetalRow row : metalSample()) {
                String label = describe(new ItemStack(row.crystal())) + " (ElectrolyserMetalRecipes.java:" + row.line() + ")";
                resetMetal(be, row.crystal(), 2);
                check(be.getDurationMetal() == 600, label + ": getDurationMetal is " + be.getDurationMetal() + ", expected 600");
                tick(be, 599);
                check(be.progressOre == 599 && be.getItem(14).getCount() == 2 && be.tanks[3].getFill() == 1_000 && be.leftStack == null && be.rightStack == null,
                        label + ": after 599 updates progress " + be.progressOre + ", crystals " + be.getItem(14).getCount() + ", acid " + be.tanks[3].getFill());
                be.updateEntity();
                check(be.progressOre == 0 && be.getItem(14).getCount() == 1 && be.tanks[3].getFill() == 900, label + ": after 600 updates progress " + be.progressOre + ", crystals "
                        + be.getItem(14).getCount() + ", acid " + be.tanks[3].getFill() + "; expected 0, 1, 900 (TE:424-425)");
                check(be.leftStack != null && be.leftStack.material == row.left().material && be.leftStack.amount == row.left().amount, label + ": the left stack is "
                        + (be.leftStack == null ? "null" : be.leftStack.material.names[0] + " " + be.leftStack.amount) + ", expected " + row.left().material.names[0] + " " + row.left().amount);
                check(be.rightStack != null && be.rightStack.material == row.right().material && be.rightStack.amount == row.right().amount, label + ": the right stack is "
                        + (be.rightStack == null ? "null" : be.rightStack.material.names[0] + " " + be.rightStack.amount) + ", expected " + row.right().material.names[0] + " " + row.right().amount);
                check(be.getPower() == MAX_POWER - 600L * USAGE_BASE, label + ": power " + be.getPower());
                for(int b = 0; b < 6; b++) {
                    ItemStack want = b < row.byproducts().length ? row.byproducts()[b] : ItemStack.EMPTY;
                    check(same(be.getItem(15 + b), want), label + ": slot " + (15 + b) + " holds " + describe(be.getItem(15 + b)) + ", expected " + describe(want));
                }
                // a second run adds to the same stacks and merges the byproducts
                tick(be, 600);
                check(be.getItem(14).isEmpty() && be.tanks[3].getFill() == 800 && be.leftStack.amount == 2 * row.left().amount && be.rightStack.amount == 2 * row.right().amount,
                        label + ": the second run left crystals " + describe(be.getItem(14)) + ", acid " + be.tanks[3].getFill() + ", stacks " + be.leftStack.amount + " / " + be.rightStack.amount);
                check(be.getItem(15).getCount() == 2 * row.byproducts()[0].getCount(), label + ": slot 15 holds " + describe(be.getItem(15)) + " after two runs");
            }

            ItemStack iron = new ItemStack(NtmItems.CRYSTAL_IRON.get());
            // acid (:363), crystal (:361), a row (:365-366), power (:362)
            resetMetal(be, iron.getItem(), 1);
            be.tanks[3].setFill(99);
            check(!be.canProcessMetal(), "99 mB of nitric acid runs");
            be.tanks[3].setFill(100);
            check(be.canProcessMetal(), "100 mB of nitric acid does not run");
            be.setItem(14, new ItemStack(Items.DIRT));
            check(!be.canProcessMetal(), "dirt in the crystal slot runs");
            be.setItem(14, ItemStack.EMPTY);
            check(!be.canProcessMetal(), "an empty crystal slot runs");
            be.setItem(14, iron.copy());
            be.setPower(USAGE_BASE - 1);
            check(!be.canProcessMetal(), "9999 HE runs");
            be.setPower(MAX_POWER);

            // a different material in either stack stops the row (:369, :374)
            be.leftStack = new MaterialStack(Mats.MAT_COPPER, INGOT);
            check(!be.canProcessMetal(), "a copper left stack takes iron");
            be.leftStack = new MaterialStack(Mats.MAT_IRON, INGOT);
            be.rightStack = new MaterialStack(Mats.MAT_COPPER, INGOT);
            check(!be.canProcessMetal(), "a copper right stack takes titanium");
            be.rightStack = null;
            // maxMaterial (:370): iron 6 ingots = 432 more may bring the stack to exactly 10368, not one quantum beyond
            be.leftStack = new MaterialStack(Mats.MAT_IRON, MAX_MATERIAL - 6 * INGOT);
            check(be.canProcessMetal(), "a left stack of " + (MAX_MATERIAL - 6 * INGOT) + " refuses 432 more (limit 10368)");
            be.leftStack = new MaterialStack(Mats.MAT_IRON, MAX_MATERIAL - 6 * INGOT + 1);
            check(!be.canProcessMetal(), "a left stack of " + (MAX_MATERIAL - 6 * INGOT + 1) + " takes 432 more");
            be.leftStack = null;
            be.rightStack = new MaterialStack(Mats.MAT_TITANIUM, MAX_MATERIAL - 2 * INGOT + 1);
            check(!be.canProcessMetal(), "a right stack of " + (MAX_MATERIAL - 2 * INGOT + 1) + " takes 144 more");
            be.rightStack = new MaterialStack(Mats.MAT_TITANIUM, MAX_MATERIAL - 2 * INGOT);
            check(be.canProcessMetal(), "a right stack of " + (MAX_MATERIAL - 2 * INGOT) + " refuses 144 more");
            // a stopped row keeps its progress
            be.rightStack = null;
            be.progressOre = 0;
            tick(be, 7);
            be.leftStack = new MaterialStack(Mats.MAT_COPPER, INGOT);
            tick(be, 20);
            check(be.progressOre == 7 && be.getItem(14).getCount() == 1, "a stopped metal row has progress " + be.progressOre + ", expected 7");
            be.leftStack = null;
            // a byproduct slot holding another item stops it (:385)
            be.setItem(15, new ItemStack(Items.DIRT));
            check(!be.canProcessMetal(), "dirt in slot 15 does not stop the iron row");
            be.setItem(15, s(NtmItems.POWDER_LITHIUM_TINY.get(), 61));
            check(be.canProcessMetal(), "61 + 3 lithium powder do not fit slot 15");
            be.setItem(15, s(NtmItems.POWDER_LITHIUM_TINY.get(), 62));
            check(!be.canProcessMetal(), "62 + 3 lithium powder fit slot 15");
            // item and metadata only (isItemEqual, TE:385): another meta stops the row, a meta 0 component runs and merges
            be.setItem(15, MetaHelper.newStack(NtmItems.POWDER_LITHIUM_TINY.get(), 10, 2));
            check(!be.canProcessMetal(), "lithium powder of meta 2 in slot 15 does not stop the iron row (TE:385 compares the damage)");
            be.setItem(15, MetaHelper.newStack(NtmItems.POWDER_LITHIUM_TINY.get(), 10, 0));
            check(be.canProcessMetal(), "lithium powder with a meta 0 component in slot 15 stops the iron row (TE:385: same item, damage 0)");
            be.processMetal();
            check(be.getItem(15).is(NtmItems.POWDER_LITHIUM_TINY.get()) && be.getItem(15).getCount() == 13 && MetaHelper.getMeta(be.getItem(15)) == 0,
                    "the iron row onto 10 meta-0 lithium powder left slot 15 " + describe(be.getItem(15)) + "; expected 13 (TE:416-420)");
            be.rightStack = null;
            be.setPower(0);
            be.leftStack = null;
        }).run();
        passed("electrolyser_metal_rows").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. upgrades

    private static ItemStack upgrade(String type, int tier) {
        if(tier == 0) return ItemStack.EMPTY;
        Item item = switch(type) {
            case "speed" -> tier == 1 ? NtmItems.UPGRADE_SPEED_1.get() : tier == 2 ? NtmItems.UPGRADE_SPEED_2.get() : NtmItems.UPGRADE_SPEED_3.get();
            case "power" -> tier == 1 ? NtmItems.UPGRADE_POWER_1.get() : tier == 2 ? NtmItems.UPGRADE_POWER_2.get() : NtmItems.UPGRADE_POWER_3.get();
            default -> tier == 1 ? NtmItems.UPGRADE_OVERDRIVE_1.get() : tier == 2 ? NtmItems.UPGRADE_OVERDRIVE_2.get() : NtmItems.UPGRADE_OVERDRIVE_3.get();
        };
        return new ItemStack(item);
    }

    // Covers the three formulas: usage = base - base * POWER / 4 + base * SPEED in integers (TE:174-175); duration = (int) ceil(base * max(1 - 0.25 *
    // (SPEED - min(POWER, 1)), 0.2)) with base the row's duration, 100 / 600 without a row (:428-440); cycles = min(1 + 2 * OVERDRIVE, 7) (:442-445); the
    // levels are capped at 3 each (:590-597); each pass of the cycle loop uses the power and adds one progress (:177-199).
    @GameTest(template = TEMPLATE, batch = "hbm11e_upgrades", timeoutTicks = 100)
    public static void electrolyser_upgrades(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            // {speed, power, usage, WATER (10), ALUMINA (40), no fluid row (100), iron crystal (600), no crystal (600)}
            int[][] table = {
                    { 0, 0, 10_000, 10, 40, 100, 600, 600 },
                    { 1, 0, 20_000, 8, 30, 75, 450, 450 },
                    { 2, 0, 30_000, 5, 20, 50, 300, 300 },
                    { 3, 0, 40_000, 3, 10, 25, 150, 150 },
                    { 0, 1, 7_500, 13, 50, 125, 750, 750 },   // POWER lengthens the duration by 25 % (speed - min(power, 1) = -1)
                    { 0, 2, 5_000, 13, 50, 125, 750, 750 },
                    { 0, 3, 2_500, 13, 50, 125, 750, 750 },
                    { 1, 1, 17_500, 10, 40, 100, 600, 600 },
                    { 2, 1, 27_500, 8, 30, 75, 450, 450 },
                    { 3, 1, 37_500, 5, 20, 50, 300, 300 },
                    { 3, 3, 32_500, 5, 20, 50, 300, 300 } };
            for(int[] t : table) {
                String label = "SPEED " + t[0] + " POWER " + t[1];
                resetFluid(be, Fluids.WATER, 0);
                be.setPower(0);
                be.setItem(1, upgrade("speed", t[0]));
                be.setItem(2, upgrade("power", t[1]));
                be.updateEntity();
                check(be.usageFluid == t[2] && be.usageOre == t[2], label + ": usage " + be.usageFluid + " / " + be.usageOre + ", expected " + t[2] + " (TE:174-175)");
                check(be.getDurationFluid() == t[3], label + ": WATER duration " + be.getDurationFluid() + ", expected " + t[3]);
                fill(be.tanks[0], Fluids.ALUMINA, 0);
                check(be.getDurationFluid() == t[4], label + ": ALUMINA duration " + be.getDurationFluid() + ", expected " + t[4]);
                fill(be.tanks[0], Fluids.OIL, 0);
                check(be.getDurationFluid() == t[5], label + ": duration without a fluid row " + be.getDurationFluid() + ", expected " + t[5] + " (base 100, TE:436)");
                be.setItem(14, new ItemStack(NtmItems.CRYSTAL_IRON.get()));
                check(be.getDurationMetal() == t[6], label + ": iron crystal duration " + be.getDurationMetal() + ", expected " + t[6]);
                be.setItem(14, ItemStack.EMPTY);
                check(be.getDurationMetal() == t[7], label + ": duration without a crystal " + be.getDurationMetal() + ", expected " + t[7] + " (base 600, TE:430)");
                check(be.getCycleCount() == 1, label + ": " + be.getCycleCount() + " cycles without overdrive");
            }

            // levels add up per type and stop at 3: two SPEED 2 give SPEED 3
            resetFluid(be, Fluids.WATER, 0);
            be.setItem(1, upgrade("speed", 2));
            be.setItem(2, upgrade("speed", 2));
            be.updateEntity();
            check(be.getDurationFluid() == 3 && be.usageFluid == 40_000, "two SPEED 2: duration " + be.getDurationFluid() + ", usage " + be.usageFluid + "; expected SPEED 3: 3 and 40000");

            // cycles 1, 3, 5, 7 for OVERDRIVE 0..3
            int[] cycles = { 1, 3, 5, 7 };
            for(int o = 0; o <= 3; o++) {
                resetFluid(be, Fluids.WATER, 0);
                be.setItem(1, upgrade("overdrive", o));
                be.updateEntity();
                check(be.getCycleCount() == cycles[o], "OVERDRIVE " + o + ": " + be.getCycleCount() + " cycles, expected " + cycles[o]);
                check(be.usageFluid == USAGE_BASE && be.getDurationFluid() == 10, "OVERDRIVE " + o + " changed the usage to " + be.usageFluid + " or the duration to " + be.getDurationFluid());
            }

            // OVERDRIVE 3 on water: 7 passes per update; the 10th pass finishes a run and the loop goes on (progress 14 -> one run and 4)
            resetFluid(be, Fluids.WATER, 16_000);
            be.setItem(1, upgrade("overdrive", 3));
            be.updateEntity();
            check(be.progressFluid == 7 && be.getPower() == MAX_POWER - 7L * USAGE_BASE, "OVERDRIVE 3, one update: progress " + be.progressFluid + ", power used " + (MAX_POWER - be.getPower()));
            be.updateEntity();
            check(be.progressFluid == 4 && be.tanks[1].getFill() == 200 && be.tanks[0].getFill() == 14_000 && be.getPower() == MAX_POWER - 14L * USAGE_BASE,
                    "OVERDRIVE 3, two updates: progress " + be.progressFluid + ", hydrogen " + be.tanks[1].getFill() + ", water " + be.tanks[0].getFill() + ", power used " + (MAX_POWER - be.getPower()));
            // SPEED 3 + OVERDRIVE 3 on water: duration 3, usage 40000, 7 passes: two runs and progress 1
            resetFluid(be, Fluids.WATER, 16_000);
            be.setItem(1, upgrade("overdrive", 3));
            be.setItem(2, upgrade("speed", 3));
            be.updateEntity();
            check(be.progressFluid == 1 && be.tanks[1].getFill() == 400 && be.getPower() == MAX_POWER - 7L * 40_000, "SPEED 3 + OVERDRIVE 3, one update: progress "
                    + be.progressFluid + ", hydrogen " + be.tanks[1].getFill() + ", power used " + (MAX_POWER - be.getPower()) + "; expected 1, 400, 280000");
            for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
            be.setPower(0);
        }).run();
        passed("electrolyser_upgrades").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 6. pouring

    private static FoundryCastingBlockEntity cast(GameTestHelper helper, BlockPos rel, boolean basin, Item mold) {
        helper.setBlock(rel, basin ? NtmBlocks.FOUNDRY_BASIN.get() : NtmBlocks.FOUNDRY_MOLD.get());
        FoundryCastingBlockEntity be = SmokeTestSupport.blockEntity(helper, rel, FoundryCastingBlockEntity.class);
        check(be.insertMold(new ItemStack(mold)), "could not insert " + mold + " at " + rel);
        return be;
    }

    // Covers TE:201-245: the left stack pours from 5.875 blocks behind the core centre (FACING's opposite, :203), the right stack 5.875 blocks ahead
    // (:226), two blocks up, onto an acceptor up to 6 blocks below, at most NUGGET.q(3) * max(cycles * SPEED, 1) quanta per update (:208, :231),
    // whatever the power; an emptied stack becomes null (:220, :243); nothing leaves without an acceptor or with a full one (safe mode).
    @GameTest(template = TEMPLATE, batch = "hbm11e_pouring", timeoutTicks = 200)
    public static void electrolyser_pouring(GameTestHelper helper) {
        guard(() -> {
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                String label = "facing " + dir;
                MachineElectrolyserBlockEntity be = place(helper, dir);
                BlockPos backPos = CORE.relative(dir, -6);
                BlockPos frontPos = CORE.relative(dir, 6);
                FoundryCastingBlockEntity back = cast(helper, backPos, false, NtmItems.MOLD_INGOT.get());
                FoundryCastingBlockEntity front = cast(helper, frontPos, true, NtmItems.MOLD_BLOCK.get());
                check(back.getCapacity() == INGOT && front.getCapacity() == 9 * INGOT, label + ": mold capacities " + back.getCapacity() + " / " + front.getCapacity());

                // left = steel to the back mold, right = iron to the front basin, 24 quanta each per update without upgrades
                be.setPower(0);
                be.leftStack = new MaterialStack(Mats.MAT_STEEL, 100);
                be.rightStack = new MaterialStack(Mats.MAT_IRON, 1_000);
                be.updateEntity();
                check(be.leftStack != null && be.leftStack.amount == 76 && back.type == Mats.MAT_STEEL && back.amount == 24,
                        label + ": the left stack holds " + (be.leftStack == null ? "null" : be.leftStack.amount) + ", the back mold " + back.amount + " " + (back.type == null ? "-" : back.type.names[0])
                                + "; expected 76 and 24 steel (left pours against FACING)");
                check(be.rightStack != null && be.rightStack.amount == 976 && front.type == Mats.MAT_IRON && front.amount == 24,
                        label + ": the right stack holds " + (be.rightStack == null ? "null" : be.rightStack.amount) + ", the front basin " + front.amount + " " + (front.type == null ? "-" : front.type.names[0])
                                + "; expected 976 and 24 iron (right pours along FACING)");
                tick(be, 2);
                check(be.leftStack.amount == 28 && back.amount == INGOT, label + ": after three updates the left stack holds " + be.leftStack.amount + ", the back mold " + back.amount);
                // the mold is full: it accepts nothing and the stack stays
                be.updateEntity();
                check(be.leftStack.amount == 28 && back.amount == INGOT, label + ": a full mold took " + (28 - be.leftStack.amount));
                // an emptied stack becomes null
                back.amount = 0;
                back.type = null;
                be.leftStack = new MaterialStack(Mats.MAT_STEEL, 10);
                be.updateEntity();
                check(be.leftStack == null && back.amount == 10, label + ": pouring the last 10 quanta left " + (be.leftStack == null ? "null" : be.leftStack.amount) + ", the mold holds " + back.amount);
                // no acceptor: nothing leaves
                helper.setBlock(backPos, Blocks.AIR);
                be.leftStack = new MaterialStack(Mats.MAT_STEEL, 50);
                be.updateEntity();
                check(be.leftStack != null && be.leftStack.amount == 50, label + ": without a mold the left stack changed to " + (be.leftStack == null ? "null" : be.leftStack.amount));

                // quanta per update: NUGGET.q(3) * max(cycles * SPEED, 1)
                if(dir == Direction.NORTH) {
                    Object[][] combos = {
                            { "speed", 1, null, 0, 24 }, { "speed", 2, null, 0, 48 }, { "speed", 3, null, 0, 72 }, { "overdrive", 1, null, 0, 24 }, { "overdrive", 3, null, 0, 24 },
                            { "speed", 1, "overdrive", 1, 72 }, { "speed", 2, "overdrive", 2, 240 }, { "speed", 3, "overdrive", 3, 504 } };
                    for(Object[] c : combos) {
                        be.setItem(1, upgrade((String) c[0], (Integer) c[1]));
                        be.setItem(2, c[2] == null ? ItemStack.EMPTY : upgrade((String) c[2], (Integer) c[3]));
                        front.amount = 0;
                        front.type = null;
                        be.rightStack = new MaterialStack(Mats.MAT_IRON, 1_000);
                        be.updateEntity();
                        int want = (Integer) c[4];
                        String what = c[0] + " " + c[1] + (c[2] == null ? "" : " + " + c[2] + " " + c[3]);
                        check(be.rightStack.amount == 1_000 - want && front.amount == want, label + " " + what + ": poured " + (1_000 - be.rightStack.amount) + " / basin " + front.amount + ", expected " + want);
                    }
                    be.setItem(1, ItemStack.EMPTY);
                    be.setItem(2, ItemStack.EMPTY);
                }

                be.leftStack = null;
                be.rightStack = null;
                helper.setBlock(frontPos, Blocks.AIR);
                helper.destroyBlock(CORE);
                SmokeTestSupport.assertCleared(helper, block(), CORE, label);
            }
        }).run();
        passed("electrolyser_pouring").run();
        helper.succeed();
    }

    // Covers the overload the machine uses (NEO CrucibleUtil.pourFullStack with Vec3[] impactHolder; original CrucibleUtil.java:51-80 with tryPourStack
    // :86-104, which writes the hit position into the holder when the acceptor takes the pour): the same return as the seven-argument method, the impact on
    // the acceptor under the ray, no impact and null without an acceptor.
    @GameTest(template = TEMPLATE, batch = "hbm11e_crucible_impact", timeoutTicks = 100)
    public static void electrolyser_crucible_impact(GameTestHelper helper) {
        guard(() -> {
            BlockPos a = new BlockPos(3, 1, 3), b = new BlockPos(6, 1, 3);
            cast(helper, a, false, NtmItems.MOLD_INGOT.get());
            FoundryCastingBlockEntity moldB = cast(helper, b, false, NtmItems.MOLD_INGOT.get());
            BlockPos absA = helper.absolutePos(a), absB = helper.absolutePos(b);

            List<MaterialStack> list = new ArrayList<>(List.of(new MaterialStack(Mats.MAT_STEEL, 100)));
            Vec3[] holder = new Vec3[1];
            MaterialStack poured = CrucibleUtil.pourFullStack(helper.getLevel(), absA.getX() + 0.5D, absA.getY() + 3D, absA.getZ() + 0.5D, 6, list, 24, holder);
            check(poured != null && poured.material == Mats.MAT_STEEL && poured.amount == 24 && list.get(0).amount == 76, "the overload poured " + (poured == null ? "null" : poured.amount) + ", the list holds " + list.get(0).amount);
            check(holder[0] != null && holder[0].x == absA.getX() + 0.5D && holder[0].z == absA.getZ() + 0.5D && holder[0].y >= absA.getY() && holder[0].y <= absA.getY() + 1D,
                    "the impact is " + holder[0] + ", expected on the mold at " + absA);

            List<MaterialStack> list7 = new ArrayList<>(List.of(new MaterialStack(Mats.MAT_STEEL, 100)));
            MaterialStack poured7 = CrucibleUtil.pourFullStack(helper.getLevel(), absB.getX() + 0.5D, absB.getY() + 3D, absB.getZ() + 0.5D, 6, list7, 24);
            check(poured7 != null && poured7.amount == poured.amount && list7.get(0).amount == list.get(0).amount && moldB.amount == 24, "the seven-argument method poured "
                    + (poured7 == null ? "null" : poured7.amount) + ", the overload " + poured.amount);
            // a null holder is allowed
            MaterialStack pouredNull = CrucibleUtil.pourFullStack(helper.getLevel(), absA.getX() + 0.5D, absA.getY() + 3D, absA.getZ() + 0.5D, 6, list, 24, null);
            check(pouredNull != null && pouredNull.amount == 24 && list.get(0).amount == 52, "with a null holder the overload poured " + (pouredNull == null ? "null" : pouredNull.amount));

            // no acceptor under the ray: null, the holder untouched, the stack unchanged
            BlockPos absC = helper.absolutePos(new BlockPos(11, 1, 11));
            Vec3[] none = new Vec3[1];
            List<MaterialStack> listC = new ArrayList<>(List.of(new MaterialStack(Mats.MAT_STEEL, 100)));
            MaterialStack nothing = CrucibleUtil.pourFullStack(helper.getLevel(), absC.getX() + 0.5D, absC.getY() + 3D, absC.getZ() + 0.5D, 6, listC, 24, none);
            check(nothing == null && none[0] == null && listC.get(0).amount == 100, "without an acceptor the overload returned " + nothing + ", impact " + none[0] + ", stack " + listC.get(0).amount);
            LOGGER.info("{} crucible impact: 24 poured, impact {}", TAG, holder[0]);
        }).run();
        passed("electrolyser_crucible_impact").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 7. NBT and sync

    // Covers writeToNBT :464-483 / readFromNBT :447-462 (power long, the two progresses, processFluidTime / processOreTime = the current durations, the
    // left and right stacks only when present and null when absent, tanks t0-t3, lastSelectedGUI) and serialize :265-287 (the order: power, progressFluid,
    // progressOre, usageOre, usageFluid, the two durations, four tanks, two presence flags, then id and amount of each present stack, lastSelectedGUI) with
    // deserialize :289-305. NEO: an unknown material id reads as no stack, and so does an amount below 1, from NBT and from the sync buffer (the
    // original drops a heap once its amount is <= 0, TE:220, :243).
    @GameTest(template = TEMPLATE, batch = "hbm11e_persistence", timeoutTicks = 100)
    public static void electrolyser_persistence(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            RegistryAccess registries = helper.getLevel().registryAccess();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos core = be.getBlockPos();
            player.setPos(core.getX() + 3.5D, core.getY(), core.getZ() + 0.5D);
            CompoundTag sgm = new CompoundTag();
            sgm.putBoolean("sgm", true);
            be.receiveControl(player, sgm);
            check(be.getLastSelectedGUI() == 1, "sgm selected page " + be.getLastSelectedGUI());

            be.setPower(1_234_567L);
            be.progressFluid = 3;
            be.progressOre = 77;
            fill(be.tanks[0], Fluids.ALUMINA, 1_111);
            fill(be.tanks[1], Fluids.CARBONDIOXIDE, 2_222);
            fill(be.tanks[2], Fluids.NONE, 0);
            fill(be.tanks[3], Fluids.NITRIC_ACID, 4_444);
            be.setItem(14, new ItemStack(NtmItems.CRYSTAL_RARE.get(), 3));
            be.setItem(1, upgrade("speed", 1));
            be.upgradeManager.checkSlots(be.slots, 1, 2);
            be.leftStack = new MaterialStack(Mats.MAT_ZIRCONIUM, 48);
            be.rightStack = new MaterialStack(Mats.MAT_BORON, 16);
            check(be.getDurationFluid() == 30 && be.getDurationMetal() == 450, "durations " + be.getDurationFluid() + " / " + be.getDurationMetal() + " before the save");

            CompoundTag tag = be.saveWithoutMetadata(registries);
            check(tag.contains("power", Tag.TAG_LONG) && tag.getLong("power") == 1_234_567L, "save: power is " + tag.get("power"));
            check(tag.getInt("progressFluid") == 3 && tag.getInt("progressOre") == 77, "save: progress " + tag.get("progressFluid") + " / " + tag.get("progressOre"));
            check(tag.contains("processFluidTime", Tag.TAG_INT) && tag.getInt("processFluidTime") == 30 && tag.getInt("processOreTime") == 450,
                    "save: processFluidTime " + tag.get("processFluidTime") + ", processOreTime " + tag.get("processOreTime") + ", expected the current durations 30 and 450 (:471-472)");
            // material ids of the original (Mats.java:134 zirconium 4000, :131 boron 500)
            check(tag.getInt("leftType") == 4000 && tag.getInt("leftAmount") == 48 && tag.getInt("rightType") == 500 && tag.getInt("rightAmount") == 16,
                    "save: stacks " + tag.get("leftType") + "/" + tag.get("leftAmount") + " " + tag.get("rightType") + "/" + tag.get("rightAmount"));
            int[] fills = { 1_111, 2_222, 0, 4_444 };
            FluidType[] types = { Fluids.ALUMINA, Fluids.CARBONDIOXIDE, Fluids.NONE, Fluids.NITRIC_ACID };
            for(int i = 0; i < 4; i++) {
                String k = "t" + i;
                check(tag.getInt(k) == fills[i] && tag.getInt(k + "_max") == 16_000 && tag.getInt(k + "_type") == types[i].getID() && tag.contains(k + "_p"),
                        "save: tank " + k + " is " + tag.get(k) + " / " + tag.get(k + "_max") + " / " + tag.get(k + "_type"));
            }
            check(tag.getInt("lastSelectedGUI") == 1, "save: lastSelectedGUI " + tag.get("lastSelectedGUI"));
            check(!tag.contains("usageOre") && !tag.contains("usageFluid"), "save: usageOre / usageFluid are saved");

            MachineElectrolyserBlockEntity loaded = new MachineElectrolyserBlockEntity(be.getBlockPos(), be.getBlockState());
            loaded.loadWithComponents(tag, registries);
            check(loaded.getPower() == 1_234_567L && loaded.progressFluid == 3 && loaded.progressOre == 77 && loaded.processFluidTime == 30 && loaded.processOreTime == 450,
                    "load: power " + loaded.getPower() + ", progress " + loaded.progressFluid + " / " + loaded.progressOre + ", times " + loaded.processFluidTime + " / " + loaded.processOreTime);
            check(loaded.leftStack != null && loaded.leftStack.material == Mats.MAT_ZIRCONIUM && loaded.leftStack.amount == 48
                    && loaded.rightStack != null && loaded.rightStack.material == Mats.MAT_BORON && loaded.rightStack.amount == 16, "load: the stacks did not come back");
            for(int i = 0; i < 4; i++) check(loaded.tanks[i].getTankType() == types[i] && loaded.tanks[i].getFill() == fills[i], "load: tank " + i + " is " + loaded.tanks[i].getFill());
            check(loaded.getLastSelectedGUI() == 1 && same(loaded.getItem(14), new ItemStack(NtmItems.CRYSTAL_RARE.get(), 3)) && same(loaded.getItem(1), upgrade("speed", 1)),
                    "load: page " + loaded.getLastSelectedGUI() + ", crystal " + describe(loaded.getItem(14)));

            // without stacks no stack keys are written, and reading such a tag clears stacks that were there (:456-459)
            be.leftStack = null;
            be.rightStack = null;
            CompoundTag bare = be.saveWithoutMetadata(registries);
            check(!bare.contains("leftType") && !bare.contains("leftAmount") && !bare.contains("rightType") && !bare.contains("rightAmount"), "save without stacks wrote " + bare.getAllKeys());
            loaded.loadWithComponents(bare, registries);
            check(loaded.leftStack == null && loaded.rightStack == null, "load without stack keys kept the stacks");
            // NEO: an unknown material id reads as no stack
            CompoundTag unknown = bare.copy();
            unknown.putInt("leftType", 987_654);
            unknown.putInt("leftAmount", 72);
            loaded.loadWithComponents(unknown, registries);
            check(loaded.leftStack == null, "an unknown material id loaded a stack");
            // a known material with no quanta reads as no stack (the original drops a heap at amount <= 0, TE:220, :243): leftAmount 0, rightAmount -5
            CompoundTag empty = bare.copy();
            empty.putInt("leftType", 4000);
            empty.putInt("leftAmount", 0);
            empty.putInt("rightType", 500);
            empty.putInt("rightAmount", -5);
            loaded.leftStack = new MaterialStack(Mats.MAT_IRON, 72);
            loaded.rightStack = new MaterialStack(Mats.MAT_IRON, 72);
            loaded.loadWithComponents(empty, registries);
            check(loaded.leftStack == null && loaded.rightStack == null, "NBT leftAmount 0 / rightAmount -5 loaded " + (loaded.leftStack == null ? "null" : loaded.leftStack.amount)
                    + " / " + (loaded.rightStack == null ? "null" : loaded.rightStack.amount));
            empty.putInt("leftAmount", 1);
            loaded.loadWithComponents(empty, registries);
            check(loaded.leftStack != null && loaded.leftStack.material == Mats.MAT_ZIRCONIUM && loaded.leftStack.amount == 1 && loaded.rightStack == null,
                    "NBT leftAmount 1 did not load one quantum of zirconium");

            // sync: the byte order of serialize :265-287
            be.leftStack = new MaterialStack(Mats.MAT_ZIRCONIUM, 48);
            be.rightStack = new MaterialStack(Mats.MAT_BORON, 16);
            be.usageOre = 11_111;
            be.usageFluid = 22_222;
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.OTHER);
            try {
                be.serialize(buf);
                RegistryFriendlyByteBuf copy = new RegistryFriendlyByteBuf(buf.copy(), registries, ConnectionType.OTHER);
                try {
                    copy.readBoolean();
                    copy.readBoolean(); // NEO's LoadedBaseBlockEntity header (muffled, tilted), the original TileEntityMachineBase's super.serialize
                    check(copy.readLong() == 1_234_567L, "sync: power is not first");
                    check(copy.readInt() == 3 && copy.readInt() == 77, "sync: progressFluid, progressOre are not next");
                    check(copy.readInt() == 11_111 && copy.readInt() == 22_222, "sync: usageOre, usageFluid are not next");
                    check(copy.readInt() == 30 && copy.readInt() == 450, "sync: the fluid and metal durations are not next");
                    for(int i = 0; i < 4; i++) {
                        FluidTank t = new FluidTank(Fluids.NONE, 1);
                        t.deserialize(copy);
                        check(t.getTankType() == types[i] && t.getFill() == fills[i] && t.getMaxFill() == 16_000, "sync: tank " + i + " is " + t.getFill() + " " + t.getTankType().getName().getString());
                    }
                    check(copy.readBoolean() && copy.readBoolean(), "sync: the two presence flags are not next");
                    check(copy.readInt() == 4000 && copy.readInt() == 48 && copy.readInt() == 500 && copy.readInt() == 16, "sync: the stacks are not next");
                    check(copy.readInt() == 1 && copy.readableBytes() == 0, "sync: lastSelectedGUI is not last (" + copy.readableBytes() + " bytes left)");
                } finally {
                    copy.release();
                }
                MachineElectrolyserBlockEntity synced = new MachineElectrolyserBlockEntity(be.getBlockPos(), be.getBlockState());
                synced.deserialize(buf);
                check(buf.readableBytes() == 0, "sync: " + buf.readableBytes() + " bytes left unread");
                check(synced.getPower() == 1_234_567L && synced.progressFluid == 3 && synced.progressOre == 77 && synced.usageOre == 11_111 && synced.usageFluid == 22_222
                        && synced.processFluidTime == 30 && synced.processOreTime == 450 && synced.getLastSelectedGUI() == 1, "sync: the scalar fields did not come back");
                check(synced.leftStack != null && synced.leftStack.material == Mats.MAT_ZIRCONIUM && synced.leftStack.amount == 48 && synced.rightStack != null
                        && synced.rightStack.material == Mats.MAT_BORON && synced.rightStack.amount == 16, "sync: the stacks did not come back");
            } finally {
                buf.release();
            }
            // the sync buffer with the presence flags set and amounts 0 / -5 reads as no stacks
            be.leftStack = new MaterialStack(Mats.MAT_ZIRCONIUM, 0);
            be.rightStack = new MaterialStack(Mats.MAT_BORON, -5);
            RegistryFriendlyByteBuf emptyBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.OTHER);
            try {
                be.serialize(emptyBuf);
                MachineElectrolyserBlockEntity synced = new MachineElectrolyserBlockEntity(be.getBlockPos(), be.getBlockState());
                synced.leftStack = new MaterialStack(Mats.MAT_IRON, 72);
                synced.rightStack = new MaterialStack(Mats.MAT_IRON, 72);
                synced.deserialize(emptyBuf);
                check(emptyBuf.readableBytes() == 0 && synced.getLastSelectedGUI() == 1, "sync with amounts 0 / -5: " + emptyBuf.readableBytes() + " bytes left, page " + synced.getLastSelectedGUI());
                check(synced.leftStack == null && synced.rightStack == null, "sync leftAmount 0 / rightAmount -5 read " + (synced.leftStack == null ? "null" : synced.leftStack.amount)
                        + " / " + (synced.rightStack == null ? "null" : synced.rightStack.amount));
            } finally {
                emptyBuf.release();
            }
            be.leftStack = null;
            be.rightStack = null;
            be.setPower(0);
            for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
        }).run();
        passed("electrolyser_persistence").run();
        helper.succeed();
    }
}
