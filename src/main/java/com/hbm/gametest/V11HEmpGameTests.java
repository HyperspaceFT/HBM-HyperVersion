package com.hbm.gametest;

import api.hbm.energymk2.IEnergyHandlerMK2;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.entity.NtmEntityTypes;
import com.hbm.entity.effect.EMPBlast;
import com.hbm.entity.logic.EMP;
import com.hbm.entity.missile.MissileBase;
import com.hbm.explosion.ExplosionNukeGeneric;
import com.hbm.interfaces.IBomb;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1H (migration/1.1/H.md, sections 一 to 六 and 证据): the EMP bomb's redstone and detonator entries, the one-shot EMP blast
 * (radius, drain before the 1 in 5 scrap roll, no chunk loading, no extra scrap from a multiblock's chained removal), the electrical scrap block, the
 * EMP ring entity (lifetime, saved keys), the small EMP missile's impact and rare debris, and the two crafting rows.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per check as file:line: blocks/bomb/BombFloat.java, explosion/ExplosionNukeGeneric.java,
 * util/Compat.java, entity/effect/EntityEMPBlast.java, entity/missile/EntityMissileTier0.java, blocks/BlockDummyable.java, blocks/ModBlocks.java,
 * main/CraftingManager.java and crafting/WeaponRecipes.java. The original's RF branch (ExplosionNukeGeneric.java:440-450) has no NEO counterpart and
 * is not tested.
 * <p>
 * Every test has its own batch: a 50 blast reaches about 35 blocks, beyond the 16x12x16 area, so no other test of the same batch may stand next to it.
 * Tests that only need to see the drain use the four-argument blast with a fixed roll source (never or always scrap), so the result does not depend on
 * the random sequence; the 1 in 5 ratio is measured with a seeded source. Real classes and state: the registered blocks, block entities (the electric
 * furnace as a single-block IEnergyHandlerMK2, the soldering station as a multiblock with power proxies), entities and the server's recipe manager;
 * mining through ServerPlayerGameMode.destroyBlock by a survival FakePlayer. Not evidence: a real client (the ring's render, the spark sound), a
 * dedicated server with real players, saved worlds, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11HEmpGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11h]";
    private static final long CHARGE = 1_000L;

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    /** A random source whose nextInt(bound) always returns {@code roll} (capped at bound - 1): 0 always scraps, 4 never does. */
    private static final class FixedRoll extends LegacyRandomSource {
        private final int roll;

        FixedRoll(int roll) {
            super(0L);
            this.roll = roll;
        }

        @Override
        public int nextInt(int bound) {
            return Math.min(this.roll, bound - 1);
        }
    }

    /** Places an electric furnace (a single-block IEnergyReceiverMK2) at rel and charges it. */
    private static IEnergyHandlerMK2 furnace(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, NtmBlocks.MACHINE_ELECTRIC_FURNACE.get());
        return charge(helper, rel);
    }

    private static IEnergyHandlerMK2 charge(GameTestHelper helper, BlockPos rel) {
        BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        check(be instanceof IEnergyHandlerMK2, "no energy block entity at " + rel + ": " + be);
        IEnergyHandlerMK2 handler = (IEnergyHandlerMK2) be;
        handler.setPower(CHARGE);
        check(handler.getPower() == CHARGE, "the furnace at " + rel + " holds " + handler.getPower() + " after setPower(" + CHARGE + ")");
        return handler;
    }

    private static boolean isScrap(GameTestHelper helper, BlockPos rel) {
        return helper.getBlockState(rel).is(NtmBlocks.BLOCK_ELECTRICAL_SCRAP.get());
    }

    /** The cell was reached by the blast: drained to 0, or rolled into electrical scrap. */
    private static void checkHit(GameTestHelper helper, BlockPos rel, String label) {
        if(isScrap(helper, rel)) return;
        BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        check(be instanceof IEnergyHandlerMK2, label + ": " + rel + " is " + helper.getBlockState(rel) + ", expected the drained furnace or electrical scrap");
        check(((IEnergyHandlerMK2) be).getPower() == 0L, label + ": the furnace at " + rel + " holds " + ((IEnergyHandlerMK2) be).getPower() + ", expected 0 (ExplosionNukeGeneric.java:437)");
    }

    /** The cell was not reached: still the furnace, still charged. */
    private static void checkUntouched(GameTestHelper helper, BlockPos rel, String label) {
        BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        check(be instanceof IEnergyHandlerMK2, label + ": " + rel + " is " + helper.getBlockState(rel) + ", expected the untouched furnace");
        check(((IEnergyHandlerMK2) be).getPower() == CHARGE, label + ": the furnace at " + rel + " holds " + ((IEnergyHandlerMK2) be).getPower() + ", expected " + CHARGE + " (outside the blast)");
    }

    private static List<EMPBlast> rings(GameTestHelper helper, Vec3 abs) {
        return helper.getLevel().getEntitiesOfClass(EMPBlast.class, new AABB(abs, abs).inflate(4D));
    }

    /** BombFloat.java:69-73: one EntityEMPBlast(world, 50) at the block's centre (x + 0.5, y + 0.5, z + 0.5). */
    private static void checkRingAtCentre(GameTestHelper helper, BlockPos bombRel, String label) {
        BlockPos abs = helper.absolutePos(bombRel);
        Vec3 centre = Vec3.atCenterOf(abs);
        List<EMPBlast> found = rings(helper, centre);
        check(found.size() == 1, label + ": " + found.size() + " EMP rings near the bomb, expected one (BombFloat.java:69-73)");
        EMPBlast ring = found.get(0);
        check(ring.position().distanceToSqr(centre) < 1e-9, label + ": the ring is at " + ring.position() + ", expected the block centre " + centre + " (BombFloat.java:70-72)");
        check(ring.getMaxAge() == 50, label + ": the ring's maxAge is " + ring.getMaxAge() + ", expected 50 (BombFloat.java:69)");
        check(helper.getLevel().getEntitiesOfClass(EMP.class, new AABB(centre, centre).inflate(16D)).isEmpty(), label + ": a hbmsntm:emp entity was spawned, the bomb has a one-shot blast only");
    }

    private static void discardRings(GameTestHelper helper) {
        for(EMPBlast e : helper.getLevel().getEntitiesOfClass(EMPBlast.class, helper.getBounds().inflate(8))) e.discard();
    }

    private static FakePlayer breaker(GameTestHelper helper, ItemStack tool) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "v11h-breaker"));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(8.5, 1, 8.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        p.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        return p;
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    /** Breaks the block at rel and returns how many of {@code drop} lie around it afterwards; any other item fails. */
    private static int breakAndCount(GameTestHelper helper, BlockPos rel, ItemStack tool, Item drop, String label) {
        discardItems(helper);
        BlockPos abs = helper.absolutePos(rel);
        check(breaker(helper, tool).gameMode.destroyBlock(abs), label + ": destroyBlock returned false");
        check(helper.getLevel().getBlockState(abs).isAir(), label + ": the break left " + helper.getLevel().getBlockState(abs));
        int count = 0, other = 0;
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2D))) {
            if(e.getItem().is(drop)) count += e.getItem().getCount();
            else other++;
        }
        check(other == 0, label + ": " + other + " item entities of other items");
        discardItems(helper);
        return count;
    }

    /** The blast's visiting order (ExplosionNukeGeneric.java:44-58): x outermost, then y, then z, each ascending. */
    private static final Comparator<BlockPos> XYZ = Comparator.<BlockPos>comparingInt(p -> p.getX()).thenComparingInt(p -> p.getY()).thenComparingInt(p -> p.getZ());

    private static CraftingRecipe crafting(GameTestHelper helper, String path) {
        Optional<RecipeHolder<?>> holder = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, path));
        check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "the crafting recipe hbmsntm:" + path + " is missing");
        return (CraftingRecipe) holder.get().value();
    }

    // ---------------------------------------------------------------- 一. the bomb's entries

    /**
     * BombFloat.java:49-55: onNeighborBlockChange explodes when isBlockIndirectlyGettingPowered; explode (:57-78) turns the block into air (:62), runs
     * empBlast(world, x, y, z, 50) (:68) and spawns the ring at the block centre with maxAge 50 (:69-73). A redstone block set next to the bomb: the bomb
     * is air, a charged electric furnace 3 blocks away is drained or scrapped (ExplosionNukeGeneric.java:436-439), and one ring stands at the centre.
     * NEO detonates on a block tick scheduled by the neighbour change (EmpBombBlock), so the checks wait for the bomb to turn into air.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_redstone", timeoutTicks = 100)
    public static void emp_redstone_trigger(GameTestHelper helper) {
        BlockPos bomb = new BlockPos(8, 2, 8);
        BlockPos machine = new BlockPos(5, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    furnace(helper, machine);
                    helper.setBlock(bomb, NtmBlocks.EMP_BOMB.get());
                    check(helper.getBlockState(bomb).is(NtmBlocks.EMP_BOMB.get()), "the bomb was not placed");
                    check(rings(helper, Vec3.atCenterOf(helper.absolutePos(bomb))).isEmpty(), "a ring exists before the trigger");
                    helper.setBlock(bomb.east(), Blocks.REDSTONE_BLOCK);
                }))
                .thenWaitUntil(() -> check(helper.getBlockState(bomb).isAir(), "the bomb is " + helper.getBlockState(bomb) + " after a redstone block was set next to it, expected air (BombFloat.java:52-53, :62)"))
                .thenExecute(guard(() -> {
                    checkHit(helper, machine, "redstone trigger");
                    checkRingAtCentre(helper, bomb, "redstone trigger");
                    LOGGER.info("{} emp_redstone_trigger: the bomb is air, the furnace {} 3 blocks away, one ring with maxAge 50 at the centre", TAG,
                            isScrap(helper, machine) ? "became electrical scrap" : "was drained to 0");
                    discardRings(helper);
                }))
                .thenExecute(passed("emp_redstone_trigger"))
                .thenSucceed();
    }

    /**
     * BombFloat has no onBlockAdded (BombFloat.java:49-55 is the only trigger): a bomb set on a spot that is already powered stays, and only the next
     * neighbour change (here a stone set on the other side) explodes it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_powered_spot", timeoutTicks = 100)
    public static void emp_placed_powered_waits(GameTestHelper helper) {
        BlockPos bomb = new BlockPos(8, 2, 8);
        BlockPos machine = new BlockPos(11, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    furnace(helper, machine);
                    helper.setBlock(bomb.east(), Blocks.REDSTONE_BLOCK);
                    helper.setBlock(bomb, NtmBlocks.EMP_BOMB.get());
                    check(helper.getLevel().hasNeighborSignal(helper.absolutePos(bomb)), "the bomb's spot is not powered");
                }))
                .thenIdle(5)
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(bomb).is(NtmBlocks.EMP_BOMB.get()), "the bomb set on a powered spot is " + helper.getBlockState(bomb) + " 5 ticks later, expected it still there (no onBlockAdded, BombFloat.java:49-55)");
                    checkUntouched(helper, machine, "powered spot, before the neighbour change");
                    check(rings(helper, Vec3.atCenterOf(helper.absolutePos(bomb))).isEmpty(), "a ring exists although the bomb did not explode");
                    helper.setBlock(bomb.west(), Blocks.STONE);
                }))
                .thenWaitUntil(() -> check(helper.getBlockState(bomb).isAir(), "the bomb is " + helper.getBlockState(bomb) + " after the next neighbour change, expected air (BombFloat.java:50-53)"))
                .thenExecute(guard(() -> {
                    checkHit(helper, machine, "powered spot, after the neighbour change");
                    checkRingAtCentre(helper, bomb, "powered spot, after the neighbour change");
                    discardRings(helper);
                }))
                .thenExecute(passed("emp_placed_powered_waits"))
                .thenSucceed();
    }

    /** BombFloat implements IBomb; explode on the server returns DETONATED (BombFloat.java:77) after the same blast and ring (:62-73). */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_detonator", timeoutTicks = 100)
    public static void emp_detonator_explode(GameTestHelper helper) {
        BlockPos bomb = new BlockPos(8, 2, 8);
        BlockPos machine = new BlockPos(8, 2, 4);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    furnace(helper, machine);
                    helper.setBlock(bomb, NtmBlocks.EMP_BOMB.get());
                    Block block = helper.getBlockState(bomb).getBlock();
                    check(block instanceof IBomb, "emp_bomb is " + block.getClass().getName() + ", expected an IBomb (BombFloat implements IBomb)");
                    IBomb.BombReturnCode code = ((IBomb) block).explode(helper.getLevel(), helper.absolutePos(bomb));
                    check(code == IBomb.BombReturnCode.DETONATED, "explode on the server returned " + code + ", expected DETONATED (BombFloat.java:77)");
                    check(helper.getBlockState(bomb).isAir(), "the bomb is " + helper.getBlockState(bomb) + " after explode, expected air (BombFloat.java:62)");
                    checkHit(helper, machine, "detonator entry");
                    checkRingAtCentre(helper, bomb, "detonator entry");
                    discardRings(helper);
                }))
                .thenExecute(passed("emp_detonator_explode"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 一. the blast

    /**
     * ExplosionNukeGeneric.java:42-61: r = 50, every cell of [-50, 49]^3 with dx^2 + dy^2 + dz^2 < r*r/2 = 1250 (:55) around the integer centre gets emp.
     * (35, 0, 0) is inside (1225), (36, 0, 0) is not (1296), (25, 25, 0) is not (1250, the bound is strict), (25, 24, 0) is (1201); the negative side
     * is the same, (-35, 0, 0) inside and (-36, 0, 0) not. Charged electric furnaces at those offsets, the centres outside the area, a never-scrap roll
     * so only the drain (:437) shows; the furnaces are recharged before each blast and checked right after it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_radius", timeoutTicks = 100)
    public static void emp_radius_edge(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 2, 4), b = new BlockPos(3, 2, 4);
        BlockPos c = new BlockPos(8, 4, 12), d = new BlockPos(8, 3, 12);
        BlockPos e = new BlockPos(14, 2, 8), f = new BlockPos(13, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    for(BlockPos p : List.of(a, b, c, d, e, f)) furnace(helper, p);

                    BlockPos c1 = helper.absolutePos(a).offset(-35, 0, 0);
                    check(helper.absolutePos(b).equals(c1.offset(36, 0, 0)), "geometry: b is not centre + (36, 0, 0)");
                    for(BlockPos p : List.of(a, b, c, d)) charge(helper, p);
                    ExplosionNukeGeneric.empBlast(level, c1, 50, new FixedRoll(4));
                    checkHit(helper, a, "(35, 0, 0), 1225 < 1250");
                    checkUntouched(helper, b, "(36, 0, 0), 1296");
                    checkUntouched(helper, c, "blast 1, a cell more than 40 away");
                    checkUntouched(helper, d, "blast 1, a cell more than 40 away");

                    BlockPos c2 = helper.absolutePos(c).offset(-25, -25, 0);
                    check(helper.absolutePos(d).equals(c2.offset(25, 24, 0)), "geometry: d is not centre + (25, 24, 0)");
                    for(BlockPos p : List.of(c, d)) charge(helper, p);
                    ExplosionNukeGeneric.empBlast(level, c2, 50, new FixedRoll(4));
                    checkUntouched(helper, c, "(25, 25, 0), exactly 1250");
                    checkHit(helper, d, "(25, 24, 0), 1201");

                    BlockPos c3 = helper.absolutePos(e).offset(35, 0, 0);
                    check(helper.absolutePos(f).equals(c3.offset(-36, 0, 0)), "geometry: f is not centre + (-36, 0, 0)");
                    for(BlockPos p : List.of(e, f)) charge(helper, p);
                    ExplosionNukeGeneric.empBlast(level, c3, 50, new FixedRoll(4));
                    checkHit(helper, e, "(-35, 0, 0), 1225");
                    checkUntouched(helper, f, "(-36, 0, 0), 1296");
                    for(BlockPos p : List.of(a, b, c, d, e, f)) check(!isScrap(helper, p), "a never-scrap roll left electrical scrap at " + p);
                    LOGGER.info("{} emp_radius_edge: (35,0,0) (25,24,0) (-35,0,0) drained; (36,0,0) (25,25,0) (-36,0,0) untouched", TAG);
                }))
                .thenExecute(passed("emp_radius_edge"))
                .thenSucceed();
    }

    /**
     * ExplosionNukeGeneric.java:436-439: an IEnergyHandlerMK2 is drained (setPower(0)) and then becomes block_electrical_scrap when nextInt(5) < 1, a
     * 1 in 5 chance per cell. 2000 single-cell emp calls on a charged furnace (replaced after each scrap) with a seeded source: expected 400, standard
     * deviation sqrt(2000 * 0.2 * 0.8) = 17.9; the accepted band 311..489 is +-5 standard deviations, which excludes 1 in 4 (500) and the RF branch's
     * 2 in 5 (800). Every furnace that stays is drained to 0.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_scrap_ratio", timeoutTicks = 100)
    public static void emp_scrap_ratio(GameTestHelper helper) {
        BlockPos rel = new BlockPos(8, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    BlockPos abs = helper.absolutePos(rel);
                    RandomSource random = RandomSource.create(0x11E4L);
                    int trials = 2000, scrap = 0;
                    furnace(helper, rel);
                    for(int i = 0; i < trials; i++) {
                        ExplosionNukeGeneric.emp(level, abs, random);
                        if(isScrap(helper, rel)) {
                            scrap++;
                            furnace(helper, rel);
                        } else {
                            checkHit(helper, rel, "trial " + i);
                            charge(helper, rel);
                        }
                    }
                    check(scrap >= 311 && scrap <= 489, scrap + " of " + trials + " emp calls made electrical scrap, expected 400 +- 89 (1 in 5, ExplosionNukeGeneric.java:438)");
                    LOGGER.info("{} emp_scrap_ratio: {} of {} cells became electrical scrap (expected 400, band 311..489)", TAG, scrap, trials);
                }))
                .thenExecute(passed("emp_scrap_ratio"))
                .thenSucceed();
    }

    /**
     * ExplosionNukeGeneric.java:433 takes the tile through Compat.getTileStandard, which returns null for an unloaded chunk without loading it
     * (Compat.java:266-269). A 50 blast centred in a region whose 7x7 chunks around the centre (the blast reaches at most 3 chunks out) are not
     * loaded: before and after, level.hasChunk is false for all 49.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_unloaded", timeoutTicks = 100)
    public static void emp_unloaded_chunk(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    BlockPos origin = helper.absolutePos(new BlockPos(8, 2, 8));
                    BlockPos centre = null;
                    for(int blocks : new int[] { 400, 800, 1600, 3200 }) {
                        BlockPos candidate = origin.offset(blocks, 0, 0);
                        if(!anyLoaded(level, candidate)) {
                            centre = candidate;
                            break;
                        }
                    }
                    check(centre != null, "no region 400..3200 blocks east of the area has all 49 chunks unloaded; the test cannot set up its premise");
                    ExplosionNukeGeneric.empBlast(level, centre, 50, new FixedRoll(0));
                    int cx = centre.getX() >> 4, cz = centre.getZ() >> 4;
                    for(int x = cx - 3; x <= cx + 3; x++) for(int z = cz - 3; z <= cz + 3; z++) {
                        check(!level.hasChunk(x, z), "the blast loaded chunk " + x + ", " + z + " (Compat.java:266-269 never loads)");
                    }
                    LOGGER.info("{} emp_unloaded_chunk: a 50 blast at {} left the 49 chunks around it unloaded", TAG, centre.toShortString());
                }))
                .thenExecute(passed("emp_unloaded_chunk"))
                .thenSucceed();
    }

    private static boolean anyLoaded(ServerLevel level, BlockPos centre) {
        int cx = centre.getX() >> 4, cz = centre.getZ() >> 4;
        for(int x = cx - 3; x <= cx + 3; x++) for(int z = cz - 3; z <= cz + 3; z++) if(level.hasChunk(x, z)) return true;
        return false;
    }

    /**
     * ExplosionNukeGeneric.java:42-61 visits the cells x outermost, then y, then z, each ascending, and fetches each cell's tile only on its turn (:433).
     * Replacing a part of a multiblock removes the rest of it in the same call (BlockDummyable.java:301-310 breakBlock removes the neighbour toward the
     * core, :83-110 orphans follow), so cells cleared that way are no longer tiles and roll nothing. A soldering station (2x2, core and three power
     * proxies) in a small blast (radius argument 6, all of it inside) with an always-scrap roll: exactly one electrical scrap, at the first footprint cell
     * in that order (a proxy), and the other three cells air.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_multiblock", timeoutTicks = 100)
    public static void emp_multiblock_chain(GameTestHelper helper) {
        BlockPos core = new BlockPos(8, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    DummyableBlock station = (DummyableBlock) NtmBlocks.MACHINE_SOLDERING_STATION.get();
                    List<BlockPos> cells = null;
                    for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                        SmokeTestSupport.place(helper, station, core, dir);
                        List<BlockPos> found = new ArrayList<>();
                        for(BlockPos p : BlockPos.betweenClosed(core.offset(-2, -1, -2), core.offset(2, 1, 2))) {
                            if(helper.getBlockState(p).is(station)) found.add(p.immutable());
                        }
                        check(found.size() == 4, "the soldering station facing " + dir + " has " + found.size() + " cells, expected 4");
                        found.sort(XYZ);
                        if(!station.isCore(helper.getBlockState(found.get(0)))) {
                            cells = found;
                            break;
                        }
                        for(BlockPos p : found) helper.setBlock(p, Blocks.AIR);
                        discardItems(helper);
                    }
                    check(cells != null, "no facing puts a proxy first in x, y, z order");
                    for(BlockPos p : cells) {
                        BlockEntity be = level.getBlockEntity(helper.absolutePos(p));
                        check(be instanceof IEnergyHandlerMK2, "the station cell " + p + " holds " + be + ", expected an energy block entity (core or power proxy)");
                    }
                    charge(helper, core);
                    ExplosionNukeGeneric.empBlast(level, helper.absolutePos(core), 6, new FixedRoll(0));
                    int scrap = 0;
                    for(BlockPos p : BlockPos.betweenClosed(core.offset(-5, -5, -5), core.offset(5, 5, 5))) if(isScrap(helper, p)) scrap++;
                    check(scrap == 1, scrap + " electrical scrap blocks after the blast, expected 1: the cells removed with the station rolled again (ExplosionNukeGeneric.java:433)");
                    check(isScrap(helper, cells.get(0)), "the first cell in x, y, z order " + cells.get(0) + " is " + helper.getBlockState(cells.get(0)) + ", expected electrical scrap");
                    for(BlockPos p : cells.subList(1, cells.size())) check(helper.getBlockState(p).isAir(), "the station cell " + p + " is " + helper.getBlockState(p) + " after the blast, expected air (removed with the station)");
                    discardItems(helper);
                    LOGGER.info("{} emp_multiblock_chain: one scrap at {}, the other three station cells air", TAG, cells.get(0).toShortString());
                }))
                .thenExecute(passed("emp_multiblock_chain"))
                .thenSucceed();
    }

    /**
     * The redstone path with real multiblocks: the original detonates inside onNeighborBlockChange with 1.7.10's immediate notifications, so a scrapped
     * part removes the rest of its structure (BlockDummyable.java:301-310 breakBlock toward the core, :83-115 orphans on the neighbour change) before the
     * blast (ExplosionNukeGeneric.java:42-61, tile fetched per cell at :433) reaches the remaining cells. Per structure, therefore: at most one electrical
     * scrap, and a structure that lost a cell keeps no station block; an untouched structure keeps all four cells. 125 soldering stations (core and three
     * power proxies) fill the area in a 5 x 5 x 5 grid around an EMP bomb that a redstone block triggers, with the level random; two rounds, 250
     * stations. Had the orphans survived until the blast moved on: when the first cell in x, y, z order (a proxy, asserted) rolls scrap (1/5), its chain
     * toward the core leaves the other side cell, later in the order, to roll again (1/5), so a second scrap in one footprint has a chance of at least
     * 1/25 per station, and the chance that none of 250 stations shows it is at most (24/25)^250 = 3.7e-5.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_redstone_multiblocks", timeoutTicks = 400)
    public static void emp_redstone_multiblocks(GameTestHelper helper) {
        DummyableBlock station = (DummyableBlock) NtmBlocks.MACHINE_SOLDERING_STATION.get();
        BlockPos bomb = new BlockPos(7, 11, 7);
        int[] totals = new int[3];
        List<List<BlockPos>> footprints = new ArrayList<>();
        Runnable build = logged("emp_redstone_multiblocks build", () -> {
            for(BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(15, 11, 15))) if(!helper.getBlockState(p).isAir()) helper.setBlock(p.immutable(), Blocks.AIR);
            discardItems(helper);
            discardRings(helper);
            footprints.clear();
            // the facing whose first cell in x, y, z order is a proxy, and its footprint relative to the core
            Direction facing = null;
            List<BlockPos> offsets = null;
            BlockPos probe = new BlockPos(7, 1, 7);
            for(Direction dir : SmokeTestSupport.HORIZONTALS) {
                SmokeTestSupport.place(helper, station, probe, dir);
                List<BlockPos> found = new ArrayList<>();
                for(BlockPos p : BlockPos.betweenClosed(probe.offset(-1, 0, -1), probe.offset(1, 0, 1))) if(helper.getBlockState(p).is(station)) found.add(p.immutable());
                check(found.size() == 4, "a soldering station facing " + dir + " has " + found.size() + " cells, expected 4");
                found.sort(XYZ);
                boolean proxyFirst = !station.isCore(helper.getBlockState(found.get(0)));
                for(BlockPos p : found) helper.setBlock(p, Blocks.AIR);
                if(proxyFirst) {
                    facing = dir;
                    offsets = new ArrayList<>();
                    for(BlockPos p : found) offsets.add(p.subtract(probe));
                    break;
                }
            }
            check(facing != null, "no facing puts a proxy first in x, y, z order");
            discardItems(helper);
            for(int y = 1; y <= 9; y += 2) for(int x = 1; x <= 13; x += 3) for(int z = 1; z <= 13; z += 3) {
                BlockPos core = new BlockPos(x, y, z);
                SmokeTestSupport.place(helper, station, core, facing);
                List<BlockPos> cells = new ArrayList<>();
                for(BlockPos o : offsets) {
                    BlockPos cell = core.offset(o);
                    check(cell.getX() >= 0 && cell.getX() <= 15 && cell.getZ() >= 0 && cell.getZ() <= 15 && helper.getBlockState(cell).is(station), "the station at " + core + " lacks the cell " + cell);
                    cells.add(cell);
                }
                cells.sort(XYZ);
                check(!station.isCore(helper.getBlockState(cells.get(0))), "the first cell in x, y, z order of the station at " + core + " is its core");
                charge(helper, core);
                footprints.add(cells);
            }
            check(footprints.size() == 125, footprints.size() + " stations placed, expected 125");
            helper.setBlock(bomb, NtmBlocks.EMP_BOMB.get());
            helper.setBlock(bomb.east(), Blocks.REDSTONE_BLOCK);
        });
        Runnable evaluate = logged("emp_redstone_multiblocks evaluate", () -> {
            int scrapped = 0, intact = 0;
            for(List<BlockPos> cells : footprints) {
                int scrap = 0, left = 0;
                for(BlockPos p : cells) {
                    if(isScrap(helper, p)) scrap++;
                    else if(helper.getBlockState(p).is(station)) left++;
                }
                check(scrap <= 1, "the station " + cells + " holds " + scrap + " electrical scrap blocks, expected at most one (the rest of a scrapped structure is removed before the blast reaches it)");
                if(scrap == 1) {
                    check(left == 0, "the station " + cells + " lost a cell to scrap but keeps " + left + " station blocks (BlockDummyable.java:83-115)");
                    scrapped++;
                } else {
                    check(left == 4, "the station " + cells + " rolled no scrap but keeps " + left + " of 4 cells");
                    for(BlockPos p : cells) checkHit(helper, p, "intact station");
                    intact++;
                }
            }
            totals[0] += scrapped;
            totals[1] += intact;
            totals[2]++;
            LOGGER.info("{} emp_redstone_multiblocks round {}: {} stations lost one cell to scrap and the rest of the structure, {} stayed whole and drained", TAG, totals[2], scrapped, intact);
        });
        Runnable bombGone = () -> check(helper.getBlockState(bomb).isAir(), "the bomb has not detonated yet");
        helper.startSequence()
                .thenExecute(build)
                .thenWaitUntil(bombGone)
                .thenExecute(evaluate)
                .thenExecute(build)
                .thenWaitUntil(bombGone)
                .thenExecute(evaluate)
                .thenExecute(guard(() -> {
                    check(totals[0] > 0, "no station of 250 rolled scrap; the 1 in 5 roll never fired");
                    discardItems(helper);
                    discardRings(helper);
                    LOGGER.info("{} emp_redstone_multiblocks: 250 stations, {} scrapped with one scrap block each, {} whole", TAG, totals[0], totals[1]);
                }))
                .thenExecute(passed("emp_redstone_multiblocks"))
                .thenSucceed();
    }

    /** Like guard, and logs the failure: a later step's failure replaces the first one in the GameTest report. */
    private static Runnable logged(String step, Runnable task) {
        Runnable guarded = guard(task);
        return () -> {
            try {
                guarded.run();
            } catch(GameTestAssertException e) {
                LOGGER.error("{} {} failed: {}", TAG, step, e.getMessage());
                throw e;
            }
        };
    }

    // ---------------------------------------------------------------- 三. electrical scrap

    /**
     * ModBlocks.java:1382: block_electrical_scrap is a vanilla BlockFalling(Material.iron) with setHardness(2.5F) and setResistance(5.0F): it falls, drops
     * itself, hardness 2.5, resistance 5 * 3 / 5 = 3.0 (the Goal32T reading), and iron needs a pickaxe: nothing bare-handed, itself with a wooden pickaxe.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_electrical_scrap", timeoutTicks = 200)
    public static void electrical_scrap_block(GameTestHelper helper) {
        Block scrap = NtmBlocks.BLOCK_ELECTRICAL_SCRAP.get();
        BlockPos floor = new BlockPos(4, 1, 4), high = new BlockPos(4, 6, 4), landed = new BlockPos(4, 2, 4);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    check(Float.compare(scrap.defaultDestroyTime(), 2.5F) == 0, "block_electrical_scrap hardness " + scrap.defaultDestroyTime() + ", expected 2.5 (ModBlocks.java:1382)");
                    check(Float.compare(scrap.getExplosionResistance(), 3.0F) == 0, "block_electrical_scrap resistance " + scrap.getExplosionResistance() + ", expected 3.0 (ModBlocks.java:1382 setResistance(5.0F))");
                    BlockState state = scrap.defaultBlockState();
                    check(state.requiresCorrectToolForDrops(), "block_electrical_scrap drops without a tool; Material.iron needs a pickaxe");
                    check(!breaker(helper, ItemStack.EMPTY).hasCorrectToolForDrops(state) && breaker(helper, new ItemStack(Items.WOODEN_PICKAXE)).hasCorrectToolForDrops(state),
                            "block_electrical_scrap: bare hand not a correct tool and a wooden pickaxe a correct one expected");
                    helper.setBlock(floor, Blocks.STONE);
                    helper.setBlock(high, scrap);
                }))
                .thenWaitUntil(() -> check(helper.getBlockState(landed).is(scrap), "the scrap has not landed on the stone yet"))
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(high).isAir(), "the scrap stayed at its placed height (BlockFalling)");
                    int bare = breakAndCount(helper, landed, ItemStack.EMPTY, scrap.asItem(), "bare-handed");
                    check(bare == 0, "block_electrical_scrap bare-handed dropped " + bare + ", expected none (Material.iron)");
                    helper.setBlock(landed, scrap);
                    int tooled = breakAndCount(helper, landed, new ItemStack(Items.WOODEN_PICKAXE), scrap.asItem(), "wooden pickaxe");
                    check(tooled == 1, "block_electrical_scrap with a wooden pickaxe dropped " + tooled + ", expected itself once (BlockFalling drops itself)");
                }))
                .thenExecute(passed("electrical_scrap_block"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 四. the ring

    /**
     * EntityEMPBlast.java:49-60: every tick age++, the ring dies once age >= maxAge, scale++ otherwise in step with age; the bomb gives maxAge 50
     * (BombFloat.java:69). Observed after every server tick: alive with scale == age up to age 49, removed on the server with age 50.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_ring_life", timeoutTicks = 200)
    public static void emp_ring_lifetime(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "emp_ring_lifetime", () -> {
            ServerLevel level = helper.getLevel();
            EMPBlast ring = new EMPBlast(level, 50);
            Vec3 at = helper.absoluteVec(new Vec3(8.5, 4.5, 8.5));
            ring.setPos(at);
            check(level.addFreshEntity(ring), "the ring was not added");
            UUID id = ring.getUUID();
            List<String> wrong = new ArrayList<>();
            int[] lastAlive = { -1 };
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        if(!ring.isRemoved()) {
                            if(Float.compare(ring.scale, ring.age) != 0) wrong.add("age " + ring.age + " scale " + ring.scale);
                            lastAlive[0] = ring.age;
                            throw new GameTestAssertException("the ring is still alive at age " + ring.age);
                        }
                    })
                    .thenExecute(guard(() -> {
                        check(wrong.isEmpty(), "scale and age apart while alive: " + wrong);
                        check(ring.age == 50, "the ring was removed at age " + ring.age + ", expected 50 (EntityEMPBlast.java:53, maxAge 50)");
                        check(lastAlive[0] == 49, "the last age seen alive is " + lastAlive[0] + ", expected 49");
                        check(ring.getRemovalReason() == Entity.RemovalReason.DISCARDED && level.getEntity(id) == null, "the ring is not gone from the server level: " + ring.getRemovalReason());
                    }))
                    .thenExecute(passed("emp_ring_lifetime"))
                    .thenSucceed();
        });
    }

    /**
     * EntityEMPBlast.java:62-73 saves and reads age and scale as shorts; maxAge lives only in the data watcher (:25-27, :75-81) and is not saved, so a
     * loaded ring has maxAge 0 and dies on its first tick (:53). The entity type also builds from type and level alone (the frozen export's create).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_ring_save", timeoutTicks = 100)
    public static void emp_ring_save_load(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    check(BuiltInRegistries.ENTITY_TYPE.getKey(NtmEntityTypes.EMP_BLAST.get()).equals(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "emp_blast")), "the ring's type is not hbmsntm:emp_blast");
                    EMPBlast ring = new EMPBlast(level, 50);
                    ring.age = 7;
                    ring.scale = 7;
                    CompoundTag tag = ring.saveWithoutId(new CompoundTag());
                    check(tag.contains("age", Tag.TAG_SHORT) && tag.getShort("age") == 7, "saved age " + tag.get("age") + ", expected the short 7 (EntityEMPBlast.java:70)");
                    check(tag.contains("scale", Tag.TAG_SHORT) && tag.getShort("scale") == 7, "saved scale " + tag.get("scale") + ", expected the short 7 (EntityEMPBlast.java:71)");
                    for(String key : tag.getAllKeys()) check(!key.toLowerCase().contains("maxage"), "the ring saves " + key + "; maxAge is not saved (EntityEMPBlast.java:68-73)");
                    EMPBlast loaded = NtmEntityTypes.EMP_BLAST.get().create(level);
                    check(loaded != null, "hbmsntm:emp_blast cannot be created from type and level");
                    check(loaded.getMaxAge() == 0, "a fresh ring has maxAge " + loaded.getMaxAge() + ", expected the data watcher's 0 (EntityEMPBlast.java:26)");
                    loaded.load(tag);
                    check(loaded.age == 7 && Float.compare(loaded.scale, 7F) == 0, "loaded age " + loaded.age + " scale " + loaded.scale + ", expected 7 and 7 (EntityEMPBlast.java:64-65)");
                    check(loaded.getMaxAge() == 0, "the loaded ring has maxAge " + loaded.getMaxAge() + ", expected 0 (not saved)");
                    loaded.tick();
                    check(loaded.isRemoved(), "the loaded ring survived its first tick with maxAge 0 (EntityEMPBlast.java:53)");
                }))
                .thenExecute(passed("emp_ring_save_load"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 五. the small EMP missile

    /**
     * EntityMissileTier0.java:142-155: onMissileImpact runs empBlast(.., 50) at the missile (:146) and spawns EntityEMPBlast(world, 50) at the missile's
     * exact position, not the block centre (:147-151); there is no EntityEMP (the strong missile's lasting entity); the rare debris is one emp_bomb
     * (:153). The missile is created by its type and impacts at a fractional position next to a charged furnace.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_missile_emp", timeoutTicks = 100)
    public static void missile_emp_impact(GameTestHelper helper) {
        BlockPos machine = new BlockPos(6, 2, 8);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    furnace(helper, machine);
                    MissileBase missile = NtmEntityTypes.MISSILE_EMP.get().create(level);
                    check(missile != null, "hbmsntm:missile_emp cannot be created");
                    Vec3 at = helper.absoluteVec(new Vec3(8.3, 3.7, 8.6));
                    missile.setPos(at);
                    missile.onMissileImpact(null);
                    checkHit(helper, machine, "missile impact");
                    List<EMPBlast> found = rings(helper, at);
                    check(found.size() == 1, found.size() + " rings after the impact, expected one (EntityMissileTier0.java:147-151)");
                    check(found.get(0).position().distanceToSqr(at) < 1e-9, "the ring is at " + found.get(0).position() + ", expected the missile's position " + at + " (EntityMissileTier0.java:148-150)");
                    check(found.get(0).getMaxAge() == 50, "the ring's maxAge is " + found.get(0).getMaxAge() + ", expected 50 (EntityMissileTier0.java:147)");
                    List<EMP> lasting = level.getEntitiesOfClass(EMP.class, new AABB(at, at).inflate(32D));
                    check(lasting.isEmpty(), lasting.size() + " hbmsntm:emp entities after the small EMP missile's impact, expected none (only the one-shot blast)");
                    ItemStack rare = missile.getDebrisRareDrop();
                    check(rare.is(NtmBlocks.EMP_BOMB.get().asItem()) && rare.getCount() == 1, "the rare debris is " + rare + ", expected one emp_bomb (EntityMissileTier0.java:153)");
                    missile.discard();
                    discardRings(helper);
                }))
                .thenExecute(passed("missile_emp_impact"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 六. crafting

    /**
     * CraftingManager.java:523: emp_bomb from LML / LCL / LML, L a lead plate (PB.plate()), M the magnetron, C the military grade circuit
     * (EnumCircuitType.ADVANCED). WeaponRecipes.java:177: missile_emp shapeless from the missile assembly, duct tape and the EMP bomb. Real grids
     * through the server's recipe manager; the shapeless row in two orders.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_emp_crafting", timeoutTicks = 100)
    public static void emp_crafting(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    CraftingRecipe bomb = crafting(helper, "emp_bomb");
                    ItemStack l = new ItemStack(NtmItems.PLATE_LEAD.get()), m = new ItemStack(NtmItems.MAGNETRON.get()), c = new ItemStack(NtmItems.CIRCUIT_MILITARY_GRADE_BOARD.get());
                    CraftingInput grid = CraftingInput.of(3, 3, List.of(l, m, l, l, c, l, l, m, l));
                    check(bomb.matches(grid, level), "LML / LCL / LML does not match hbmsntm:emp_bomb (CraftingManager.java:523)");
                    ItemStack made = bomb.assemble(grid, level.registryAccess());
                    check(made.is(NtmBlocks.EMP_BOMB.get().asItem()) && made.getCount() == 1, "hbmsntm:emp_bomb makes " + made + ", expected one emp_bomb");
                    CraftingInput noCircuit = CraftingInput.of(3, 3, List.of(l, m, l, l, l, l, l, m, l));
                    check(!bomb.matches(noCircuit, level), "a lead plate in the circuit's place matches hbmsntm:emp_bomb");

                    CraftingRecipe missile = crafting(helper, "missile_emp");
                    ItemStack assembly = new ItemStack(NtmItems.MISSILE_ASSEMBLY.get()), tape = new ItemStack(NtmItems.DUCTTAPE.get()), bombItem = new ItemStack(NtmBlocks.EMP_BOMB.get());
                    for(List<ItemStack> order : List.of(List.of(assembly, tape, bombItem), List.of(bombItem, assembly, tape))) {
                        CraftingInput row = CraftingInput.of(3, 1, order);
                        check(missile.matches(row, level), "the order " + order + " does not match hbmsntm:missile_emp (WeaponRecipes.java:177, shapeless)");
                        ItemStack out = missile.assemble(row, level.registryAccess());
                        check(out.is(NtmItems.MISSILE_EMP.get()) && out.getCount() == 1, "hbmsntm:missile_emp makes " + out + ", expected one missile_emp");
                    }
                    check(!missile.matches(CraftingInput.of(2, 1, List.of(assembly, tape)), level), "missile_emp matches without the EMP bomb");
                }))
                .thenExecute(passed("emp_crafting"))
                .thenSucceed();
    }
}
