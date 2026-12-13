package com.hbm.gametest;

import api.hbm.energymk2.IEnergyProviderMK2;
import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.energymk2.Nodespace;
import api.hbm.energymk2.PowerNetMK2;
import api.hbm.fluidmk2.FluidNetMK2;
import api.hbm.fluidmk2.IFluidProviderMK2;
import api.hbm.fluidmk2.IFluidReceiverMK2;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.blockentity.network.PipeBaseBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.recipes.CyclotronRecipes;
import com.hbm.inventory.recipes.CyclotronRecipes.CyclotronRecipe;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.hbm.uninos.GenNode;
import com.hbm.uninos.NodeNet;
import com.hbm.uninos.UniNodespace;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1D (migration/1.1/D.md section 1 and the first bullet of section "证据"), the cyclotron machine: the multiblock in four facings
 * and its single drop, the 12 proxies and connection positions, power and water in and spent steam and antimatter out through real cables and ducts,
 * one full round on three lanes, the stop conditions, the three upgrade formulas, the antimatter cap, the product stacking rule, the NBT round trip and
 * the per-proxy automation lanes. The menu is in {@link CyclotronMenuGameTests}, the recipe table in {@link V11DGameTests}. Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per check as file:line: tileentity/machine/TileEntityMachineCyclotron.java (TE below),
 * blocks/machine/MachineCyclotron.java, blocks/BlockDummyable.java, inventory/recipes/CyclotronRecipes.java. Where NEO deliberately differs (the core
 * exposes no automation slots, as the original's TileEntityMachineBase.getAccessibleSlotsFromSide :138-140; the inventory NBT key) the expectation is
 * NEO's and marked NEO.
 * <p>
 * The processing tests drive the machine through its public updateEntity() inside one server tick, so a count of calls is an exact count of machine
 * updates; the world ticker runs between test steps only. The machine's battery is 100,000,000 HE (TE:45), 100 updates of 1,000,000 HE (TE:46), so
 * the round test refills power, water and the spent steam room before every update (D.md "已知的坑": progress drops to 0 on any update the machine cannot
 * run). Real classes and state: the registered block and its block entities placed through setPlacedBy, block breaking by a NeoForge FakePlayer through
 * ServerPlayerGameMode.destroyBlock, real red cables and fluid ducts with their UniNodespace nets, NeoForge's item capability on the proxies, NBT through
 * saveWithoutMetadata / loadWithComponents. Not evidence: a real client (the screen, the renderer, the plugs), a dedicated server with real players,
 * saved worlds, the client's own recipe table, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class CyclotronGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11d]";
    static final BlockPos CORE = new BlockPos(8, 1, 8);

    /** TE:45 maxPower. */
    static final long MAX_POWER = 100_000_000L;
    /** TE:46 consumption. */
    static final int CONSUMPTION = 1_000_000;
    /** TE:51 duration. */
    static final int DURATION = 690;
    /** TE:224 with no upgrades: 500 / 1 * 1. */
    static final int COOLANT = 500;
    /** TE:61-63 water, spent steam, antimatter. */
    static final int[] CAPACITY = { 32_000, 32_000, 8_000 };

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- placement helpers

    static DummyableBlock block() {
        return (DummyableBlock) NtmBlocks.MACHINE_CYCLOTRON.get();
    }

    static MachineCyclotronBlockEntity place(GameTestHelper helper, Direction dir) {
        SmokeTestSupport.place(helper, block(), CORE, dir);
        return SmokeTestSupport.blockEntity(helper, CORE, MachineCyclotronBlockEntity.class);
    }

    /** MachineCyclotron.java:82-90: getDimensions {2, 0, 2, 2, 2, 2} around the core, offset 2: 5 x 5 on the core's layer and two layers above. */
    static Set<BlockPos> cells(BlockPos core) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        for(int y = 0; y <= 2; y++) for(int x = -2; x <= 2; x++) for(int z = -2; z <= 2; z++) cells.add(core.offset(x, y, z));
        return cells;
    }

    /**
     * The 12 ports of TE.getPorts (:68-86) in their order, as the block relative to the core and the side it faces: (2, 0, -1..1) east, (-2, 0, -1..1)
     * west, (-1..1, 0, 2) south, (-1..1, 0, -2) north. MachineCyclotron.java:91-114 makes the proxies at the same blocks in every facing (rotatePorts
     * turns the symmetric set and BlockDummyable.java:625-628 moves it back onto the core).
     */
    static List<DirPos> ports(BlockPos core) {
        List<DirPos> out = new ArrayList<>();
        for(int z : new int[] { -1, 0, 1 }) out.add(new DirPos(core.offset(2, 0, z), Direction.EAST));
        for(int z : new int[] { -1, 0, 1 }) out.add(new DirPos(core.offset(-2, 0, z), Direction.WEST));
        for(int x : new int[] { -1, 0, 1 }) out.add(new DirPos(core.offset(x, 0, 2), Direction.SOUTH));
        for(int x : new int[] { -1, 0, 1 }) out.add(new DirPos(core.offset(x, 0, -2), Direction.NORTH));
        return out;
    }

    static Set<BlockPos> portBlocks(BlockPos core) {
        Set<BlockPos> out = new LinkedHashSet<>();
        for(DirPos p : ports(core)) out.add(p.makeCompat());
        return out;
    }

    /**
     * TE.getAccessibleSlotsFromSide (:367-380): for the four world directions d (ForgeDirection 2-5) with r = d.getRotation(UP) (NORTH -> EAST, EAST ->
     * SOUTH, SOUTH -> WEST, WEST -> NORTH), the block core + 2d + r opens lane 0, core + 2d lane 1, core + 2d - r lane 2, every other position only the
     * products. Written out per position, relative to the core: the lane, or -1.
     */
    static int lane(int x, int z) {
        int[][] table = {
                // NORTH: d (0, -1), r EAST
                { 1, -2, 0 }, { 0, -2, 1 }, { -1, -2, 2 },
                // SOUTH: d (0, 1), r WEST
                { -1, 2, 0 }, { 0, 2, 1 }, { 1, 2, 2 },
                // WEST: d (-1, 0), r NORTH
                { -2, -1, 0 }, { -2, 0, 1 }, { -2, 1, 2 },
                // EAST: d (1, 0), r SOUTH
                { 2, 1, 0 }, { 2, 0, 1 }, { 2, -1, 2 } };
        for(int[] t : table) if(t[0] == x && t[1] == z) return t[2];
        return -1;
    }

    static void fill(FluidTank tank, int amount) {
        tank.setFill(amount);
    }

    static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getCount() + "x" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + (MetaHelper.getMeta(stack) != 0 ? "@" + MetaHelper.getMeta(stack) : "");
    }

    static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b) && a.getCount() == b.getCount();
    }

    static void clear(MachineCyclotronBlockEntity be) {
        for(int i = 0; i < 12; i++) be.setItem(i, ItemStack.EMPTY);
        fill(be.tanks[0], 0);
        fill(be.tanks[1], 0);
        fill(be.tanks[2], 0);
        be.progress = 0;
        be.setPower(0);
    }

    /** The first registered member of an item tag. */
    static Item member(String tag) {
        for(Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.create(ResourceLocation.parse(tag)))) return h.value();
        check(false, "#" + tag + " has no member");
        return Items.AIR;
    }

    /** Before an update: power, water and spent steam room for one update without upgrades, plus a margin. */
    static void supply(MachineCyclotronBlockEntity be) {
        be.setPower(5_000_000L);
        fill(be.tanks[0], 10_000);
        fill(be.tanks[1], 0);
    }

    // ---------------------------------------------------------------- 1. multiblock

    private static FakePlayer breaker(GameTestHelper helper) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "hbm11d-breaker"));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(8.5, 1, 3.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return p;
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(CORE)).inflate(6D));
    }

    /** Breaks the block at rel bare-handed as a survival player and returns the number of machine items the break left; no other item may drop. */
    private static int breakAndCount(GameTestHelper helper, BlockPos rel, String label) {
        for(ItemEntity e : items(helper)) e.discard();
        BlockPos abs = helper.absolutePos(rel);
        check(breaker(helper).gameMode.destroyBlock(abs), label + ": destroyBlock returned false");
        int machines = 0;
        List<String> other = new ArrayList<>();
        for(ItemEntity e : items(helper)) {
            if(e.getItem().is(block().asItem())) machines += e.getItem().getCount();
            else other.add(describe(e.getItem()));
        }
        check(other.isEmpty(), label + ": other items dropped: " + other);
        for(ItemEntity e : items(helper)) e.discard();
        return machines;
    }

    // Covers MachineCyclotron.java:82-90 (dimensions, offset 2), :91-114 fillSpace with the 12 EXTRA proxies (:27-28 TileEntityProxyCombo with inventory,
    // power and fluid) on the same blocks in all four facings, and BlockDummyable.java:389-397 onBlockHarvested: breaking any block of the machine removes
    // all of it and drops the machine item once, without a tool.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_structure", timeoutTicks = 200)
    public static void cyclotron_structure(GameTestHelper helper) {
        guard(() -> {
            DummyableBlock block = block();
            check(block.getOffset() == 2 && Arrays.equals(block.getDimensions(), new int[] { 2, 0, 2, 2, 2, 2 }),
                    "getOffset " + block.getOffset() + ", getDimensions " + Arrays.toString(block.getDimensions()) + "; the original :82-90 gives 2 and {2, 0, 2, 2, 2, 2}");
            Set<BlockPos> cells = cells(CORE);
            Set<BlockPos> extras = portBlocks(CORE);
            check(cells.size() == 75 && extras.size() == 12 && cells.containsAll(extras), "the expected footprint has " + cells.size() + " cells and " + extras.size() + " proxies");
            int broken = 0;
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                MachineCyclotronBlockEntity core = place(helper, dir);
                SmokeTestSupport.assertFootprint(helper, block, CORE, dir, cells, extras, MachineCyclotronBlockEntity.class);
                for(BlockPos p : extras) {
                    ProxyComboBlockEntity proxy = SmokeTestSupport.blockEntity(helper, p, ProxyComboBlockEntity.class);
                    check(proxy.getBlockEntity() == core, "facing " + dir + ": the proxy at " + p + " resolves to " + proxy.getBlockEntity());
                }
                // one block of each kind in this facing: the core, an east and a north proxy, a corner of the bottom layer, a top corner, the top centre
                for(BlockPos rel : new BlockPos[] { CORE, CORE.offset(2, 0, 0), CORE.offset(-1, 0, -2), CORE.offset(2, 0, 2), CORE.offset(-2, 2, 2), CORE.offset(0, 2, 0) }) {
                    if(!helper.getBlockState(CORE).is(block)) place(helper, dir);
                    String label = "facing " + dir + ", breaking " + rel;
                    int drops = breakAndCount(helper, rel, label);
                    check(drops == 1, label + ": " + drops + " machine items dropped, the original drops one (BlockDummyable.java:389-397)");
                    SmokeTestSupport.assertCleared(helper, block, CORE, label);
                    broken++;
                }
            }
            // facing NORTH, every one of the 75 blocks
            for(BlockPos rel : cells) {
                place(helper, Direction.NORTH);
                check(helper.getBlockState(CORE).is(block), "facing NORTH: the machine was not placed before breaking " + rel);
                int drops = breakAndCount(helper, rel, "facing NORTH, breaking " + rel);
                check(drops == 1, "facing NORTH, breaking " + rel + ": " + drops + " machine items dropped, expected 1");
                SmokeTestSupport.assertCleared(helper, block, CORE, "facing NORTH after breaking " + rel);
                broken++;
            }
            LOGGER.info("{} cyclotron_structure: 75 cells and 12 proxies on the same blocks in four facings; {} bare-handed breaks each removed the machine and dropped one item", TAG, broken);
        }).run();
        passed("cyclotron_structure").run();
        helper.succeed();
    }

    // Covers TE.getPorts :68-86 and PortDef.make (the connection one block beyond each proxy along its side): connection positions core + (3, 0, -1..1)
    // east, (-3, 0, -1..1) west, (-1..1, 0, 3) south, (-1..1, 0, -3) north in every facing; every proxy is an item, power and fluid proxy of the core
    // (MachineCyclotron.java:27-28) that takes power and water (TE:314-327: water received, spent steam and antimatter only sent) and the 12 slots;
    // the render box TE:235-238.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_proxies", timeoutTicks = 200)
    public static void cyclotron_proxies(GameTestHelper helper) {
        guard(() -> {
            ItemStack marker = new ItemStack(NtmItems.POWDER_QUARTZ.get(), 5);
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                MachineCyclotronBlockEntity core = place(helper, dir);
                clear(core);
                List<DirPos> want = ports(CORE);
                DirPos[] con = core.getConPos();
                check(con.length == 12, "facing " + dir + ": " + con.length + " connection positions, expected 12");
                for(int i = 0; i < 12; i++) {
                    BlockPos port = helper.absolutePos(want.get(i).makeCompat());
                    Direction side = want.get(i).getDir();
                    BlockPos expected = port.relative(side);
                    check(con[i].makeCompat().equals(expected) && con[i].getDir() == side, "facing " + dir + ": connection " + i + " is " + con[i].makeCompat() + " " + con[i].getDir()
                            + ", expected " + expected + " " + side + " (TE:" + (71 + i) + ")");

                    ProxyComboBlockEntity proxy = SmokeTestSupport.blockEntity(helper, want.get(i).makeCompat(), ProxyComboBlockEntity.class);
                    String label = "facing " + dir + " port " + i;
                    check(proxy.getBlockEntity() == core, label + ": the proxy resolves to " + proxy.getBlockEntity());
                    check(proxy.getContainerSize() == 12, label + ": the proxy exposes " + proxy.getContainerSize() + " slots, expected 12 (TE:58)");
                    proxy.setItem(3, marker.copy());
                    check(same(core.getItem(3), marker), label + ": the proxy did not write through to the core slot 3");
                    core.setItem(3, ItemStack.EMPTY);
                    long left = proxy.transferPower(1_234);
                    check(left == 0 && core.getPower() == 1_234, label + ": transferPower(1234) left " + left + ", the core holds " + core.getPower());
                    check(proxy.getMaxPower() == MAX_POWER && proxy.canConnect(side), label + ": proxy max power " + proxy.getMaxPower() + " or the port refuses its side");
                    core.setPower(0);
                    long rest = proxy.transferFluid(Fluids.WATER, 0, 500);
                    check(rest == 0 && core.tanks[0].getFill() == 500, label + ": transferFluid(WATER, 500) left " + rest + ", tank 0 holds " + core.tanks[0].getFill());
                    fill(core.tanks[0], 0);
                    check(proxy.transferFluid(Fluids.SPENTSTEAM, 0, 500) == 500 && proxy.transferFluid(Fluids.AMAT, 0, 500) == 500 && core.tanks[1].getFill() == 0 && core.tanks[2].getFill() == 0,
                            label + ": the proxy accepted spent steam or antimatter (TE:314-322: only sent)");
                    FluidTank[] tanks = proxy.getAllTanks();
                    check(tanks.length == 3 && tanks[0] == core.tanks[0] && tanks[1] == core.tanks[1] && tanks[2] == core.tanks[2] && proxy.canConnect(Fluids.WATER, side),
                            label + ": the proxy does not expose the core's three tanks or refuses a WATER duct");
                }
                for(int t = 0; t < 3; t++) check(core.tanks[t].getMaxFill() == CAPACITY[t], "tank " + t + " holds " + core.tanks[t].getMaxFill() + ", expected " + CAPACITY[t] + " (TE:61-63)");
                check(core.tanks[0].getTankType() == Fluids.WATER && core.tanks[1].getTankType() == Fluids.SPENTSTEAM && core.tanks[2].getTankType() == Fluids.AMAT, "the tank types are not water, spent steam, antimatter");
                BlockPos c = helper.absolutePos(CORE);
                AABB box = core.getRenderBoundingBox();
                check(box.minX == c.getX() - 2 && box.minY == c.getY() && box.minZ == c.getZ() - 2 && box.maxX == c.getX() + 3 && box.maxY == c.getY() + 4 && box.maxZ == c.getZ() + 3,
                        "facing " + dir + ": the render box is " + box + " (TE:237: x-2, y, z-2 .. x+3, y+4, z+3)");
                helper.destroyBlock(CORE);
                SmokeTestSupport.assertCleared(helper, block(), CORE, "facing " + dir);
            }
            LOGGER.info("{} cyclotron_proxies: 12 connection positions and proxies in four facings, power and water in, spent steam and antimatter refused", TAG);
        }).run();
        passed("cyclotron_proxies").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. power, water, spent steam and antimatter through real networks

    /** A power source with exact numbers, added as a provider to the net of the cable at a connection position. */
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

    /** A fluid source (fill, speed) or sink (demand) at pressure 0 with exact numbers, added to the net of a duct at a connection position. */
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

    /**
     * A red cable, a WATER duct, a SPENTSTEAM duct and an AMAT duct, each at one connection position (TE:98-99 every port node carries power and the three
     * tanks; NEO subscribes and provides at each connection position, D.md section 2). With 1,000 mB of spent steam and of antimatter in the core and no
     * recipe to run, sources on the cable and the water duct and sinks on the two output ducts for 40 ticks: the core gains exactly what the power and water
     * sources lose (TE:314-327 receives power and water), and the two sinks receive exactly what tanks 1 and 2 lost (only sent).
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void portNets(GameTestHelper helper, String name, Direction facing, BlockPos cable, BlockPos water, BlockPos steam, BlockPos amat) {
        MachineCyclotronBlockEntity[] holder = new MachineCyclotronBlockEntity[1];
        PowerStub power = new PowerStub(100_000_000L, 100_000L);
        FluidStub waterSource = new FluidStub(1_000_000L, 500L, 0L);
        FluidStub steamSink = new FluidStub(0L, 0L, 100L);
        FluidStub amatSink = new FluidStub(0L, 0L, 100L);
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, facing);
            holder[0] = be;
            clear(be);
            fill(be.tanks[1], 1_000);
            fill(be.tanks[2], 1_000);
            Set<BlockPos> con = new LinkedHashSet<>();
            for(DirPos p : be.getConPos()) con.add(p.makeCompat());
            for(BlockPos rel : new BlockPos[] { cable, water, steam, amat }) check(con.contains(helper.absolutePos(rel)), name + ": " + rel + " is not a connection position");
            helper.setBlock(cable, NtmBlocks.RED_CABLE.get());
            duct(helper, water, Fluids.WATER);
            duct(helper, steam, Fluids.SPENTSTEAM);
            duct(helper, amat, Fluids.AMAT);
        }).run();
        MachineCyclotronBlockEntity be = holder[0];
        helper.startSequence()
                .thenWaitUntil(guard(() -> {
                    check(net(helper, cable, null) instanceof PowerNetMK2 p && p.isSubscribed(be), name + ": the core is not yet a receiver of the cable net at " + cable);
                    check(net(helper, water, Fluids.WATER) instanceof FluidNetMK2 f && f.isSubscribed(be), name + ": the core is not yet a receiver of the water net at " + water);
                    check(net(helper, steam, Fluids.SPENTSTEAM) instanceof FluidNetMK2 f && f.isProvider(be), name + ": the core is not yet a provider of the spent steam net at " + steam);
                    check(net(helper, amat, Fluids.AMAT) instanceof FluidNetMK2 f && f.isProvider(be), name + ": the core is not yet a provider of the antimatter net at " + amat);
                }))
                .thenExecute(guard(() -> check(be.getPower() == 0 && be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 1_000 && be.tanks[2].getFill() == 1_000,
                        name + ": before the sources the core holds power " + be.getPower() + ", tanks " + be.tanks[0].getFill() + " / " + be.tanks[1].getFill() + " / " + be.tanks[2].getFill())))
                .thenExecuteFor(40, () -> {
                    NodeNet c = net(helper, cable, null);
                    NodeNet w = net(helper, water, Fluids.WATER);
                    NodeNet s = net(helper, steam, Fluids.SPENTSTEAM);
                    NodeNet a = net(helper, amat, Fluids.AMAT);
                    if(c != null) c.addProvider(power);
                    if(w != null) w.addProvider(waterSource);
                    if(s != null) s.addReceiver(steamSink);
                    if(a != null) a.addReceiver(amatSink);
                })
                .thenExecute(guard(() -> {
                    long lost = 100_000_000L - power.power;
                    check(lost > 0 && be.getPower() == lost, name + ": the power source lost " + lost + ", the core holds " + be.getPower() + " (no recipe, nothing used)");
                    long taken = 1_000_000L - waterSource.fill;
                    check(taken > 0 && be.tanks[0].getFill() == taken, name + ": the water source lost " + taken + ", tank 0 holds " + be.tanks[0].getFill());
                    check(steamSink.received > 0 && steamSink.received == 1_000 - be.tanks[1].getFill(), name + ": the spent steam sink got " + steamSink.received + ", tank 1 holds " + be.tanks[1].getFill());
                    check(amatSink.received > 0 && amatSink.received == 1_000 - be.tanks[2].getFill(), name + ": the antimatter sink got " + amatSink.received + ", tank 2 holds " + be.tanks[2].getFill());
                    check(be.progress == 0, name + ": progress " + be.progress + " without a recipe");
                    LOGGER.info("{} {}: power {} in at {}, water {} in at {}, spent steam {} out at {}, antimatter {} out at {}", TAG, name, lost, cable, taken, water,
                            steamSink.received, steam, amatSink.received, amat);
                }))
                .thenExecute(passed(name))
                .thenSucceed();
    }

    // one connection position in the middle of each side: power from the east, water from the west, spent steam to the south, antimatter to the north
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_port_nets_a", timeoutTicks = 300)
    public static void cyclotron_port_nets_a(GameTestHelper helper) {
        portNets(helper, "cyclotron_port_nets_a", Direction.NORTH, CORE.offset(3, 0, 0), CORE.offset(-3, 0, 0), CORE.offset(0, 0, 3), CORE.offset(0, 0, -3));
    }

    // corner positions with the roles turned: power from the north, water from the south, spent steam to the west, antimatter to the east
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_port_nets_b", timeoutTicks = 300)
    public static void cyclotron_port_nets_b(GameTestHelper helper) {
        portNets(helper, "cyclotron_port_nets_b", Direction.EAST, CORE.offset(1, 0, -3), CORE.offset(-1, 0, 3), CORE.offset(-3, 0, -1), CORE.offset(3, 0, 1));
    }

    // ---------------------------------------------------------------- 3. processing

    // Covers TE.updateEntity :93-125 without upgrades and process :172-209 on three lanes at once: every update while the machine can run adds 1 progress,
    // takes 1,000,000 HE, 500 mB of water and adds 500 mB of spent steam (:105-111, :215-225); at progress 690 (:51, :113) each lane takes one particle box
    // (slot i) and one target (slot i + 3) and puts the product into slot i + 6, the antimatter tank gains each row's amount (CyclotronRecipes.java:34
    // lithium box + lithium dust -> beryllium powder, 50 mB; :86 copper box + gold dust -> uranium powder, 15 mB; :95 plutonium box + pellet_charged ->
    // schrabidium nugget, 1000 mB), and progress returns to 0 (:115). A second round stacks one more product onto each (:197-203).
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_round", timeoutTicks = 100)
    public static void cyclotron_round(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            clear(be);
            be.setItem(0, new ItemStack(NtmItems.PART_LITHIUM.get(), 3));
            be.setItem(3, new ItemStack(member("c:dusts/lithium"), 3));
            be.setItem(1, new ItemStack(NtmItems.PART_COPPER.get(), 3));
            be.setItem(4, new ItemStack(member("c:dusts/gold"), 3));
            be.setItem(2, new ItemStack(NtmItems.PART_PLUTONIUM.get(), 3));
            be.setItem(5, new ItemStack(NtmItems.PELLET_CHARGED.get(), 3));
            ItemStack[] products = { new ItemStack(NtmItems.POWDER_BERYLLIUM.get()), new ItemStack(NtmItems.POWDER_URANIUM.get()), new ItemStack(NtmItems.NUGGET_SCHRABIDIUM.get()) };
            for(int round = 1; round <= 2; round++) {
                for(int k = 1; k <= DURATION; k++) {
                    supply(be);
                    be.updateEntity();
                    String label = "round " + round + ", update " + k;
                    check(be.getPower() == 5_000_000L - CONSUMPTION && be.tanks[0].getFill() == 10_000 - COOLANT && be.tanks[1].getFill() == COOLANT,
                            label + ": power " + be.getPower() + ", water " + be.tanks[0].getFill() + ", spent steam " + be.tanks[1].getFill()
                                    + "; expected 1,000,000 HE used, water -500, spent steam +500 (TE:107-111)");
                    if(k < DURATION) {
                        check(be.progress == k, label + ": progress " + be.progress + ", expected " + k + " (+1 per update, TE:106)");
                        for(int i = 0; i < 3; i++) check(be.getItem(i).getCount() == 4 - round && be.getItem(i + 3).getCount() == 4 - round, label + ": lane " + i + " used its inputs early");
                    }
                }
                check(be.progress == 0, "round " + round + ": progress " + be.progress + " after 690 updates, expected 0 (TE:113-116)");
                for(int i = 0; i < 3; i++) {
                    check(be.getItem(i).getCount() == 3 - round && be.getItem(i + 3).getCount() == 3 - round,
                            "round " + round + ", lane " + i + ": box " + describe(be.getItem(i)) + ", target " + describe(be.getItem(i + 3)) + ", expected " + (3 - round) + " of each (TE:188-189)");
                    ItemStack want = products[i].copyWithCount(round);
                    check(be.getItem(i + 6).is(want.getItem()) && be.getItem(i + 6).getCount() == round,
                            "round " + round + ", lane " + i + ": slot " + (i + 6) + " holds " + describe(be.getItem(i + 6)) + ", expected " + describe(want));
                }
                check(be.tanks[2].getFill() == 1_065 * round, "round " + round + ": antimatter " + be.tanks[2].getFill() + ", expected " + (1_065 * round) + " (50 + 15 + 1000 per round)");
            }
            clear(be);
        }).run();
        passed("cyclotron_round").run();
        helper.succeed();
    }

    /** A machine one update into lane 0 (lithium box + nether quartz dust -> fire powder, CyclotronRecipes.java:37) with progress 100. */
    private static void ready(MachineCyclotronBlockEntity be) {
        clear(be);
        be.setItem(0, new ItemStack(NtmItems.PART_LITHIUM.get(), 4));
        be.setItem(3, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 4));
        supply(be);
        be.progress = 100;
    }

    /** One update that must stop the machine: progress back to 0 (TE:119-121), nothing used. */
    private static void stops(MachineCyclotronBlockEntity be, String what) {
        long power = be.getPower();
        int water = be.tanks[0].getFill(), steam = be.tanks[1].getFill();
        check(!be.canProcess(), what + ": canProcess is true (TE:149-170)");
        be.updateEntity();
        check(be.progress == 0, what + ": progress " + be.progress + " after the update, the original resets it to 0 (TE:119-121)");
        check(be.getPower() == power && be.tanks[0].getFill() == water && be.tanks[1].getFill() == steam,
                what + ": the stopped update used power " + (power - be.getPower()) + ", water " + (water - be.tanks[0].getFill()) + " or added steam " + (be.tanks[1].getFill() - steam));
    }

    /** One update that must run: progress 100 -> 101, one update's power and water used. */
    private static void runs(MachineCyclotronBlockEntity be, String what) {
        long power = be.getPower();
        int water = be.tanks[0].getFill(), steam = be.tanks[1].getFill();
        be.updateEntity();
        check(be.progress == 101 && be.getPower() == power - CONSUMPTION && be.tanks[0].getFill() == water - COOLANT && be.tanks[1].getFill() == steam + COOLANT,
                what + ": progress " + be.progress + ", power used " + (power - be.getPower()) + ", water used " + (water - be.tanks[0].getFill()) + ", expected 101, 1000000, 500 (TE:105-111)");
    }

    // Covers canProcess :149-170: power >= consumption (:151), water >= coolant (:153), spent steam + coolant <= 32,000 (:154), and at least one lane with a
    // recipe whose product slot is empty or holds the same item and damage below its stack limit (:156-167); otherwise progress drops to 0 (:119-121)
    // and nothing is used. A blocked lane does not stop a lane that can run, and process (:174-205) then only runs that lane.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_gates", timeoutTicks = 100)
    public static void cyclotron_gates(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);

            ready(be);
            be.setPower(CONSUMPTION - 1);
            stops(be, "power 999,999");
            ready(be);
            be.setPower(CONSUMPTION);
            runs(be, "power exactly 1,000,000");

            ready(be);
            fill(be.tanks[0], COOLANT - 1);
            stops(be, "water 499 mB");
            ready(be);
            fill(be.tanks[0], COOLANT);
            runs(be, "water exactly 500 mB");

            ready(be);
            fill(be.tanks[1], CAPACITY[1] - COOLANT + 1);
            stops(be, "spent steam 31,501 mB");
            ready(be);
            fill(be.tanks[1], CAPACITY[1] - COOLANT);
            runs(be, "spent steam 31,500 mB");
            check(be.tanks[1].getFill() == CAPACITY[1], "the spent steam tank did not fill to 32,000");

            ready(be);
            be.setItem(6, new ItemStack(NtmItems.POWDER_FIRE.get(), 64));
            stops(be, "a full product slot (64 fire powder)");
            ready(be);
            be.setItem(6, new ItemStack(NtmItems.POWDER_FIRE.get(), 63));
            runs(be, "63 fire powder in the product slot");
            ready(be);
            be.setItem(6, new ItemStack(Items.DIRT));
            stops(be, "dirt in the product slot");
            ready(be);
            be.setItem(6, MetaHelper.newStack(NtmItems.POWDER_FIRE.get(), 1, 1));
            stops(be, "fire powder of damage 1 in the product slot (TE:165 compares the damage)");

            ready(be);
            be.setItem(3, ItemStack.EMPTY);
            stops(be, "no target");
            ready(be);
            be.setItem(0, ItemStack.EMPTY);
            stops(be, "no particle box");
            ready(be);
            be.setItem(0, new ItemStack(NtmItems.PART_COPPER.get()));
            stops(be, "a box without a row for the target (copper box + nether quartz dust)");

            // lane 0 blocked by a full slot, lane 2 can run: the machine runs and the round only uses lane 2
            ready(be);
            be.setItem(6, new ItemStack(NtmItems.POWDER_FIRE.get(), 64));
            be.setItem(2, new ItemStack(NtmItems.PART_BERYLLIUM.get(), 2));
            be.setItem(5, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2));
            runs(be, "lane 0 full, lane 2 free");
            supply(be);
            be.progress = DURATION - 1;
            be.updateEntity();
            check(be.progress == 0 && be.getItem(0).getCount() == 4 && be.getItem(3).getCount() == 4 && be.getItem(6).getCount() == 64,
                    "the blocked lane 0 changed: box " + describe(be.getItem(0)) + ", target " + describe(be.getItem(3)) + ", product " + describe(be.getItem(6)));
            check(be.getItem(2).getCount() == 1 && be.getItem(5).getCount() == 1 && be.getItem(8).is(NtmItems.SULFUR.get()) && be.getItem(8).getCount() == 1 && be.tanks[2].getFill() == 25,
                    "lane 2 (beryllium box + nether quartz dust -> sulfur, 25 mB, CyclotronRecipes.java:53) left box " + describe(be.getItem(2)) + ", product " + describe(be.getItem(8))
                            + ", antimatter " + be.tanks[2].getFill());
            clear(be);
        }).run();
        passed("cyclotron_gates").run();
        helper.succeed();
    }

    private static ItemStack upgrade(String type, int tier) {
        if(tier == 0) return ItemStack.EMPTY;
        Item item = switch(type) {
            case "speed" -> tier == 1 ? NtmItems.UPGRADE_SPEED_1.get() : tier == 2 ? NtmItems.UPGRADE_SPEED_2.get() : NtmItems.UPGRADE_SPEED_3.get();
            case "power" -> tier == 1 ? NtmItems.UPGRADE_POWER_1.get() : tier == 2 ? NtmItems.UPGRADE_POWER_2.get() : NtmItems.UPGRADE_POWER_3.get();
            default -> tier == 1 ? NtmItems.UPGRADE_EFFECT_1.get() : tier == 2 ? NtmItems.UPGRADE_EFFECT_2.get() : NtmItems.UPGRADE_EFFECT_3.get();
        };
        return new ItemStack(item);
    }

    // Covers getSpeed :211-213 (SPEED + 1), getConsumption :215-219 (1,000,000 - 100,000 * POWER, the speed does not change it), getCoolantConsumption
    // :221-225 (500 / (EFFECT + 1) * speed, divided first: EFFECT 2 SPEED 2 gives 166 * 3 = 498), the levels capped at 3 (:402-409), and one update with
    // them (:105-111). The values are written out from the original formulas.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_upgrades", timeoutTicks = 100)
    public static void cyclotron_upgrades(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            // {slot 10 type, tier, slot 11 type, tier, speed, consumption, coolant}
            Object[][] table = {
                    { "speed", 0, "power", 0, 1, 1_000_000, 500 },
                    { "speed", 1, "power", 0, 2, 1_000_000, 1_000 },
                    { "speed", 2, "power", 0, 3, 1_000_000, 1_500 },
                    { "speed", 3, "power", 0, 4, 1_000_000, 2_000 },
                    { "power", 1, "speed", 0, 1, 900_000, 500 },
                    { "power", 2, "speed", 0, 1, 800_000, 500 },
                    { "power", 3, "speed", 0, 1, 700_000, 500 },
                    { "effect", 1, "speed", 0, 1, 1_000_000, 250 },
                    { "effect", 2, "speed", 0, 1, 1_000_000, 166 },
                    { "effect", 3, "speed", 0, 1, 1_000_000, 125 },
                    { "speed", 3, "power", 3, 4, 700_000, 2_000 },
                    { "speed", 2, "power", 2, 3, 800_000, 1_500 },
                    { "speed", 3, "effect", 3, 4, 1_000_000, 500 },
                    { "speed", 2, "effect", 2, 3, 1_000_000, 498 },
                    { "speed", 1, "effect", 2, 2, 1_000_000, 332 },
                    { "speed", 1, "effect", 1, 2, 1_000_000, 500 },
                    { "power", 3, "effect", 3, 1, 700_000, 125 },
                    { "speed", 2, "speed", 2, 4, 1_000_000, 2_000 },    // 2 + 2 capped at 3
                    { "power", 2, "power", 3, 1, 700_000, 500 },        // 2 + 3 capped at 3
                    { "effect", 3, "effect", 1, 1, 1_000_000, 125 } };  // 3 + 1 capped at 3
            for(Object[] t : table) {
                String label = t[0] + " " + t[1] + " + " + t[2] + " " + t[3];
                int speed = (Integer) t[4], consumption = (Integer) t[5], coolant = (Integer) t[6];
                ready(be);
                be.progress = 0;
                be.setItem(10, upgrade((String) t[0], (Integer) t[1]));
                be.setItem(11, upgrade((String) t[2], (Integer) t[3]));
                be.updateEntity();
                check(be.getSpeed() == speed && be.getConsumption() == consumption && be.getCoolantConsumption() == coolant, label + ": speed " + be.getSpeed() + ", consumption "
                        + be.getConsumption() + ", coolant " + be.getCoolantConsumption() + "; expected " + speed + ", " + consumption + ", " + coolant + " (TE:211-225)");
                check(be.progress == speed && be.getPower() == 5_000_000L - consumption && be.tanks[0].getFill() == 10_000 - coolant && be.tanks[1].getFill() == coolant,
                        label + ": one update gave progress " + be.progress + ", used " + (5_000_000L - be.getPower()) + " HE and " + (10_000 - be.tanks[0].getFill()) + " mB water, steam "
                                + be.tanks[1].getFill() + "; expected " + speed + ", " + consumption + ", " + coolant + ", " + coolant);
            }

            // an overdrive upgrade is not one of the three (getValidUpgrades :402-409) and changes nothing
            ready(be);
            be.progress = 0;
            be.setItem(10, new ItemStack(NtmItems.UPGRADE_OVERDRIVE_3.get()));
            be.setItem(11, ItemStack.EMPTY);
            be.updateEntity();
            check(be.getSpeed() == 1 && be.getConsumption() == CONSUMPTION && be.getCoolantConsumption() == COOLANT && be.progress == 1, "an overdrive upgrade changed the machine");

            // SPEED 3 finishes a round after ceil(690 / 4) = 173 updates (progress 692 >= 690, TE:113)
            ready(be);
            be.progress = 0;
            be.setItem(10, upgrade("speed", 3));
            be.setItem(11, ItemStack.EMPTY);
            for(int k = 1; k <= 172; k++) {
                be.setPower(5_000_000L);
                fill(be.tanks[0], 10_000);
                fill(be.tanks[1], 0);
                be.updateEntity();
            }
            check(be.progress == 688 && be.getItem(6).isEmpty(), "SPEED 3: after 172 updates progress " + be.progress + ", product " + describe(be.getItem(6)) + "; expected 688 and none");
            supply(be);
            be.updateEntity();
            check(be.progress == 0 && be.getItem(6).is(NtmItems.POWDER_FIRE.get()) && be.getItem(0).getCount() == 3, "SPEED 3: update 173 gave progress " + be.progress + ", product " + describe(be.getItem(6)));
            clear(be);
        }).run();
        passed("cyclotron_upgrades").run();
        helper.succeed();
    }

    // Covers process :207-208: after the three lanes the antimatter above 8,000 is cut to 8,000; canProcess :149-170 does not look at the antimatter tank,
    // so a full tank does not stop the machine and the products are still made (D.md section 1).
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_antimatter", timeoutTicks = 100)
    public static void cyclotron_antimatter(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            clear(be);
            for(int i = 0; i < 3; i++) {
                be.setItem(i, new ItemStack(NtmItems.PART_PLUTONIUM.get(), 4));
                be.setItem(i + 3, new ItemStack(NtmItems.PELLET_CHARGED.get(), 4));
            }
            // 6,000 + 3 x 1,000 = 9,000 -> 8,000
            fill(be.tanks[2], 6_000);
            supply(be);
            be.progress = DURATION - 1;
            be.updateEntity();
            check(be.progress == 0 && be.tanks[2].getFill() == CAPACITY[2], "6,000 mB plus three plutonium rows gave " + be.tanks[2].getFill() + " mB, expected 8,000 (TE:207-208)");
            for(int i = 0; i < 3; i++) check(be.getItem(i + 6).is(NtmItems.NUGGET_SCHRABIDIUM.get()) && be.getItem(i + 6).getCount() == 1, "lane " + i + " made " + describe(be.getItem(i + 6)));
            // a full tank: the machine still runs, the products are made, the tank stays at 8,000
            supply(be);
            be.progress = 0;
            check(be.canProcess(), "a full antimatter tank stops the machine");
            be.updateEntity();
            check(be.progress == 1 && be.getPower() == 5_000_000L - CONSUMPTION, "with a full antimatter tank the update gave progress " + be.progress);
            supply(be);
            be.progress = DURATION - 1;
            be.updateEntity();
            check(be.progress == 0 && be.tanks[2].getFill() == CAPACITY[2], "a round with a full tank left " + be.tanks[2].getFill() + " mB");
            for(int i = 0; i < 3; i++) check(be.getItem(i + 6).getCount() == 2 && be.getItem(i).getCount() == 2, "lane " + i + " with a full tank: product " + describe(be.getItem(i + 6)) + ", boxes " + describe(be.getItem(i)));
            clear(be);
        }).run();
        passed("cyclotron_antimatter").run();
        helper.succeed();
    }

    // Covers process :186-203: an empty product slot takes the whole product stack of the row (:190), a slot with the same item and damage gains exactly one
    // (:201), up to the product's stack limit (:165, :197). A custom row that makes three flint is added in front of the table for this test (the default
    // rows all make one) and removed afterwards; the item and damage comparison (:165, :197) also lets a product stack that carries NEO's meta component
    // (a stack read from a recipe file, D.md "已知的坑") take the default row's product.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_product_stack", timeoutTicks = 100)
    public static void cyclotron_product_stack(GameTestHelper helper) {
        CyclotronRecipe custom = new CyclotronRecipe(new ComparableStack(NtmItems.PART_LITHIUM.get(), 1, 0), new ComparableStack(Items.COBBLESTONE, 1, 0), new ItemStack(Items.FLINT, 3), 7);
        try {
            guard(() -> {
                MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
                CyclotronRecipes.recipes.add(0, custom);
                clear(be);
                be.setItem(0, new ItemStack(NtmItems.PART_LITHIUM.get(), 5));
                be.setItem(3, new ItemStack(Items.COBBLESTONE, 5));
                supply(be);
                be.progress = DURATION - 1;
                be.updateEntity();
                check(be.getItem(6).is(Items.FLINT) && be.getItem(6).getCount() == 3 && be.tanks[2].getFill() == 7, "the first round put " + describe(be.getItem(6)) + ", antimatter "
                        + be.tanks[2].getFill() + "; expected the whole stack of 3 flint and 7 mB (TE:190)");
                supply(be);
                be.progress = DURATION - 1;
                be.updateEntity();
                check(be.getItem(6).getCount() == 4 && be.tanks[2].getFill() == 14 && be.getItem(0).getCount() == 3, "the second round left " + describe(be.getItem(6)) + ", expected 4 flint (+1, TE:201)");
                // 63 flint: one more round to 64, then the slot is full
                be.setItem(6, new ItemStack(Items.FLINT, 63));
                supply(be);
                be.progress = DURATION - 1;
                be.updateEntity();
                check(be.getItem(6).getCount() == 64, "63 flint became " + describe(be.getItem(6)) + ", expected 64");
                supply(be);
                be.progress = 5;
                check(!be.canProcess(), "a slot of 64 flint does not stop the custom row");
                CyclotronRecipes.recipes.remove(custom);

                // the default lithium row (nether quartz dust -> one fire powder) onto fire powder carrying the meta component (meta 0): it stacks
                clear(be);
                be.setItem(0, new ItemStack(NtmItems.PART_LITHIUM.get(), 2));
                be.setItem(3, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2));
                be.setItem(6, MetaHelper.newStack(NtmItems.POWDER_FIRE.get(), 5, 0));
                supply(be);
                be.progress = DURATION - 1;
                be.updateEntity();
                check(be.getItem(6).is(NtmItems.POWDER_FIRE.get()) && be.getItem(6).getCount() == 6 && MetaHelper.getMeta(be.getItem(6)) == 0,
                        "fire powder with the meta component became " + describe(be.getItem(6)) + ", expected 6 (TE:197 compares item and damage only)");
                clear(be);
            }).run();
        } finally {
            CyclotronRecipes.recipes.remove(custom);
        }
        check(CyclotronRecipes.recipes.size() == 38, "the live table has " + CyclotronRecipes.recipes.size() + " rows after the test");
        passed("cyclotron_product_stack").run();
        helper.succeed();
    }

    // Covers the dirty marking. The original marks the block entity dirty only after a round (TE:116 markDirty inside the progress >= duration branch); NEO
    // deliberately also marks it when power changes (setPower, which a cable calls through transferPower, and the battery in slot 9, TE:98-101), on every tick the
    // machine runs and when progress is reset from a non-zero value (TE:119-121), so a chunk saved mid-round keeps what the machine holds. Observed through the
    // chunk's unsaved flag, cleared before each act (BlockEntity.setChanged -> Level.blockEntityChanged -> LevelChunk.setUnsaved); an update that changes nothing
    // must leave it clear.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_dirty", timeoutTicks = 100)
    public static void cyclotron_dirty_flag(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            LevelChunk chunk = helper.getLevel().getChunkAt(be.getBlockPos());

            // setPower from a cable-style call: a changed value marks the chunk, the same value does not
            clear(be);
            chunk.setUnsaved(false);
            be.setPower(0);
            check(!chunk.isUnsaved(), "setPower to the value it already holds marked the chunk unsaved");
            check(be.transferPower(1_234) == 0 && be.getPower() == 1_234, "transferPower(1234) left power " + be.getPower());
            check(chunk.isUnsaved(), "power received through transferPower did not mark the chunk unsaved");
            chunk.setUnsaved(false);
            be.setPower(1_234);
            check(!chunk.isUnsaved(), "setPower to an unchanged 1,234 marked the chunk unsaved");
            be.setPower(5_678);
            check(chunk.isUnsaved() && be.getPower() == 5_678, "setPower(5678) did not mark the chunk unsaved");

            // an idle update (no recipe, progress 0, no power change) changes nothing and marks nothing
            clear(be);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progress == 0 && be.getPower() == 0 && !chunk.isUnsaved(), "an idle update with progress 0 marked the chunk unsaved (progress " + be.progress + ", power " + be.getPower() + ")");

            // the battery in slot 9 charging the machine (TE:98-101 chargeTEFromItems): power changes, the chunk is marked even though no recipe runs
            be.setItem(9, new ItemStack(NtmItems.BATTERY_CREATIVE.get()));
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.getPower() > 0 && be.progress == 0, "the creative battery did not charge the machine: power " + be.getPower() + ", progress " + be.progress);
            check(chunk.isUnsaved(), "a battery charge in the update did not mark the chunk unsaved");

            // a running tick that does not finish a round (TE:105-111 runs, :113-116 the round and its markDirty are 589 updates away)
            ready(be);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progress == 101 && be.getPower() == 5_000_000L - CONSUMPTION, "the running update gave progress " + be.progress + ", power " + be.getPower());
            check(chunk.isUnsaved(), "a running tick mid-round did not mark the chunk unsaved");

            // progress reset from a non-zero value (TE:119-121): power below the consumption stops the machine; nothing but the progress changes
            ready(be);
            be.setPower(0);
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progress == 0 && be.getPower() == 0, "the stopped update left progress " + be.progress + ", power " + be.getPower());
            check(chunk.isUnsaved(), "a progress reset from 100 did not mark the chunk unsaved");
            // the next update is idle again
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progress == 0 && !chunk.isUnsaved(), "the idle update after the reset marked the chunk unsaved");

            // the end of a round still marks it (TE:116)
            ready(be);
            be.progress = DURATION - 1;
            chunk.setUnsaved(false);
            be.updateEntity();
            check(be.progress == 0 && be.getItem(6).is(NtmItems.POWDER_FIRE.get()) && chunk.isUnsaved(), "the update that ended the round left progress " + be.progress + ", chunk unsaved " + chunk.isUnsaved());
            clear(be);
            LOGGER.info("{} cyclotron_dirty_flag: setPower change, battery charge, a running tick, a progress reset and a finished round mark the chunk; unchanged setPower and idle updates do not", TAG);
        }).run();
        passed("cyclotron_dirty_flag").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 4. persistence

    // Covers writeToNBT :258-268 / readFromNBT :246-256: the tanks under t0, t1, t2 (FluidTank.writeToNBT: fill, _max, _type, _p), progress (int), power
    // (long), the twelve slots (TileEntityMachineBase; NEO: ContainerHelper's "Items"); the plugs byte is not ported (D.md section 2), so no "plugs" key.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_persistence", timeoutTicks = 100)
    public static void cyclotron_persistence(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            RegistryAccess registries = helper.getLevel().registryAccess();
            clear(be);
            be.setPower(12_345_678L);
            be.progress = 321;
            fill(be.tanks[0], 1_111);
            fill(be.tanks[1], 2_222);
            fill(be.tanks[2], 3_333);
            ItemStack[] slots = new ItemStack[12];
            Arrays.fill(slots, ItemStack.EMPTY);
            slots[0] = new ItemStack(NtmItems.PART_LITHIUM.get(), 5);
            slots[2] = new ItemStack(NtmItems.PART_PLUTONIUM.get(), 1);
            slots[3] = new ItemStack(NtmItems.POWDER_QUARTZ.get(), 7);
            slots[5] = new ItemStack(NtmItems.PELLET_CHARGED.get(), 2);
            slots[6] = new ItemStack(NtmItems.POWDER_FIRE.get(), 2);
            slots[8] = new ItemStack(NtmItems.NUGGET_SCHRABIDIUM.get(), 3);
            slots[9] = new ItemStack(NtmItems.BATTERY_CREATIVE.get());
            slots[10] = upgrade("speed", 1);
            slots[11] = upgrade("effect", 2);
            for(int i = 0; i < 12; i++) be.setItem(i, slots[i].copy());

            CompoundTag tag = be.saveWithoutMetadata(registries);
            check(tag.contains("power", Tag.TAG_LONG) && tag.getLong("power") == 12_345_678L, "save: power is " + tag.get("power") + " (TE:266 setLong)");
            check(tag.contains("progress", Tag.TAG_INT) && tag.getInt("progress") == 321, "save: progress is " + tag.get("progress") + " (TE:265 setInteger)");
            int[] fills = { 1_111, 2_222, 3_333 };
            FluidType[] types = { Fluids.WATER, Fluids.SPENTSTEAM, Fluids.AMAT };
            for(int i = 0; i < 3; i++) {
                String k = "t" + i;
                check(tag.getInt(k) == fills[i] && tag.getInt(k + "_max") == CAPACITY[i] && tag.getInt(k + "_type") == types[i].getID() && tag.contains(k + "_p"),
                        "save: tank " + k + " is " + tag.get(k) + " / " + tag.get(k + "_max") + " / " + tag.get(k + "_type") + " / " + tag.get(k + "_p"));
            }
            check(!tag.contains("plugs"), "save: a plugs key is written");
            check(tag.contains("Items", Tag.TAG_LIST), "save: no Items list (NEO inventory key)");

            MachineCyclotronBlockEntity loaded = new MachineCyclotronBlockEntity(be.getBlockPos(), be.getBlockState());
            loaded.loadWithComponents(tag, registries);
            check(loaded.getPower() == 12_345_678L && loaded.progress == 321, "load: power " + loaded.getPower() + ", progress " + loaded.progress);
            for(int i = 0; i < 3; i++) check(loaded.tanks[i].getTankType() == types[i] && loaded.tanks[i].getFill() == fills[i] && loaded.tanks[i].getMaxFill() == CAPACITY[i],
                    "load: tank " + i + " is " + loaded.tanks[i].getFill() + " / " + loaded.tanks[i].getMaxFill());
            for(int i = 0; i < 12; i++) check(same(loaded.getItem(i), slots[i]), "load: slot " + i + " holds " + describe(loaded.getItem(i)) + ", saved " + describe(slots[i]));
            // a tag of an original world with a plugs byte loads the same way and the byte is not written back
            CompoundTag withPlugs = tag.copy();
            withPlugs.putByte("plugs", (byte) 15);
            MachineCyclotronBlockEntity plugged = new MachineCyclotronBlockEntity(be.getBlockPos(), be.getBlockState());
            plugged.loadWithComponents(withPlugs, registries);
            check(plugged.getPower() == 12_345_678L && plugged.progress == 321 && !plugged.saveWithoutMetadata(registries).contains("plugs"), "a tag with plugs did not load or wrote plugs back");
            LOGGER.info("{} cyclotron_persistence: power, progress, t0-t2 and 12 slots round trip; keys {}", TAG, tag.getAllKeys());
            clear(be);
        }).run();
        passed("cyclotron_persistence").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. automation

    // Covers isItemValidForSlot :340-355 (boxes of any row into 0-2, targets of any row into 3-5, nothing else), canInsertItem :357-360, canExtractItem
    // :362-365 (only 6-8) and getAccessibleSlotsFromSide :367-380 (each proxy opens one lane by its world position, whatever the facing; lane i is slots i,
    // i + 3 and the products 6-8), through NeoForge's item capability on every proxy in four facings, from its port side and from above. NEO: the core
    // exposes no slots (the original core is a TileEntityMachineBase, :138-140 returns none).
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_automation", timeoutTicks = 200)
    public static void cyclotron_automation(GameTestHelper helper) {
        guard(() -> {
            ItemStack box = new ItemStack(NtmItems.PART_COPPER.get(), 2);
            ItemStack target = new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2);
            ItemStack product = new ItemStack(NtmItems.POWDER_FIRE.get(), 1);
            int handlers = 0;
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                MachineCyclotronBlockEntity be = place(helper, dir);
                for(DirPos port : ports(CORE)) {
                    BlockPos rel = port.makeCompat();
                    int lane = lane(rel.getX() - CORE.getX(), rel.getZ() - CORE.getZ());
                    check(lane >= 0, "the port " + rel + " has no lane in the original's table");
                    int[] want = { lane, lane + 3, 6, 7, 8 };
                    for(Direction side : new Direction[] { port.getDir(), Direction.UP }) {
                        String label = "facing " + dir + ", proxy " + rel.subtract(CORE) + " side " + side;
                        clear(be);
                        for(int s = 6; s <= 8; s++) be.setItem(s, product.copyWithCount(s - 5));
                        be.setItem(lane, new ItemStack(NtmItems.PART_LITHIUM.get()));
                        be.setItem(lane + 3, new ItemStack(NtmItems.POWDER_STRONTIUM.get()));
                        IItemHandler h = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rel), side);
                        check(h != null && h.getSlots() == 5, label + ": the item handler is " + (h == null ? "missing" : h.getSlots() + " slots") + ", expected lane " + lane + " " + Arrays.toString(want));
                        for(int i = 0; i < 5; i++) check(same(h.getStackInSlot(i), be.getItem(want[i])), label + ": handler slot " + i + " shows " + describe(h.getStackInSlot(i)) + ", expected machine slot " + want[i]);
                        // boxes only into the box slot, targets only into the target slot, nothing into the products
                        be.setItem(lane, ItemStack.EMPTY);
                        be.setItem(lane + 3, ItemStack.EMPTY);
                        check(h.insertItem(0, box.copy(), true).isEmpty() && same(h.insertItem(0, target.copy(), true), target), label + ": the box slot " + lane + " refuses a box or takes a target");
                        check(h.insertItem(1, target.copy(), true).isEmpty() && same(h.insertItem(1, box.copy(), true), box), label + ": the target slot " + (lane + 3) + " refuses a target or takes a box");
                        check(same(h.insertItem(0, new ItemStack(Items.DIRT), true), new ItemStack(Items.DIRT)) && same(h.insertItem(1, new ItemStack(Items.DIRT), true), new ItemStack(Items.DIRT)),
                                label + ": dirt goes into a lane slot");
                        for(int i = 2; i < 5; i++) check(same(h.insertItem(i, product.copy(), true), product) && same(h.insertItem(i, box.copy(), true), box), label + ": the product slot " + want[i] + " takes items");
                        // only the products come out
                        check(h.insertItem(0, box.copy(), false).isEmpty() && same(be.getItem(lane), box), label + ": inserting a box left slot " + lane + " " + describe(be.getItem(lane)));
                        check(h.insertItem(1, target.copy(), false).isEmpty() && same(be.getItem(lane + 3), target), label + ": inserting a target left slot " + (lane + 3) + " " + describe(be.getItem(lane + 3)));
                        check(h.extractItem(0, 1, true).isEmpty() && h.extractItem(1, 1, true).isEmpty(), label + ": a box or target came out (TE:362-365)");
                        for(int i = 2; i < 5; i++) {
                            ItemStack out = h.extractItem(i, 64, false);
                            check(same(out, product.copyWithCount(want[i] - 5)) && be.getItem(want[i]).isEmpty(), label + ": extracting slot " + want[i] + " gave " + describe(out));
                        }
                        handlers++;
                    }
                }
                // NEO: the core offers nothing
                IItemHandler coreHandler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CORE), Direction.UP);
                check(coreHandler == null || coreHandler.getSlots() == 0, "facing " + dir + ": the core exposes " + (coreHandler == null ? 0 : coreHandler.getSlots()) + " slots");
                // the position rule itself: any other position gives only the products (:379); the rule reads x and z only (:374-376)
                BlockPos c = be.getBlockPos();
                check(Arrays.equals(be.getAccessibleSlotsFromSide(c.offset(1, 0, 1), Direction.UP), new int[] { 6, 7, 8 }), "core + (1, 0, 1) does not give only the products");
                check(Arrays.equals(be.getAccessibleSlotsFromSide(c.offset(2, 2, 0), Direction.UP), new int[] { 1, 4, 6, 7, 8 }), "core + (2, 2, 0) does not give lane 1 (the rule ignores y)");
                helper.destroyBlock(CORE);
            }
            // the menu and automation filter (isItemValidForSlot at a proxy position): a box of every row into 0-2, a target of every row into 3-5
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            BlockPos proxy = be.getBlockPos().offset(2, 0, 0);
            for(Item b : List.of(NtmItems.PART_LITHIUM.get(), NtmItems.PART_BERYLLIUM.get(), NtmItems.PART_CARBON.get(), NtmItems.PART_COPPER.get(), NtmItems.PART_PLUTONIUM.get())) {
                for(int s = 0; s < 3; s++) check(be.isItemValidForSlot(proxy, s, new ItemStack(b)), describe(new ItemStack(b)) + " is refused in slot " + s);
                for(int s = 3; s < 12; s++) check(!be.isItemValidForSlot(proxy, s, new ItemStack(b)), describe(new ItemStack(b)) + " is accepted in slot " + s);
            }
            for(Item t : List.of(member("c:dusts/lithium"), NtmItems.POWDER_QUARTZ.get(), NtmItems.PELLET_CHARGED.get(), NtmItems.POWDER_TENNESSINE.get(), member("c:dusts/thorium232"))) {
                for(int s = 3; s < 6; s++) check(be.isItemValidForSlot(proxy, s, new ItemStack(t)), describe(new ItemStack(t)) + " is refused in slot " + s);
                for(int s : new int[] { 0, 1, 2, 6, 7, 8, 9, 10, 11 }) check(!be.isItemValidForSlot(proxy, s, new ItemStack(t)), describe(new ItemStack(t)) + " is accepted in slot " + s);
            }
            helper.destroyBlock(CORE);
            LOGGER.info("{} cyclotron_automation: {} proxy handlers in four facings open their own lane and the products, take boxes and targets only into their slots, give only products", TAG, handlers);
        }).run();
        passed("cyclotron_automation").run();
        helper.succeed();
    }
}
