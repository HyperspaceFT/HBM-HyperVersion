package com.hbm.gametest;

import api.hbm.energymk2.IEnergyReceiverMK2.ConnectionPriority;
import api.hbm.energymk2.Nodespace;
import api.hbm.energymk2.PowerNetMK2;
import com.hbm.blockentity.bomb.LandmineBlockEntity;
import com.hbm.blockentity.machine.storage.BatterySocketBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.bomb.CrashedBombBlock;
import com.hbm.blocks.bomb.CrashedBombBlock.DudType;
import com.hbm.blocks.bomb.LandmineBlock;
import com.hbm.blocks.gas.GasFlammableBlock;
import com.hbm.blocks.gas.GasRadonDenseBlock;
import com.hbm.config.NtmConfig;
import com.hbm.entity.logic.NukeExplosionBalefire;
import com.hbm.entity.logic.NukeExplosionMK5;
import com.hbm.entity.projectile.Shrapnel;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.interfaces.IBomb;
import com.hbm.inventory.MetaHelper;
import com.hbm.items.NtmItems;
import com.hbm.items.machine.BatteryPackItem;
import com.hbm.main.NuclearTechMod;
import com.hbm.uninos.UniNodespace;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1B (migration/1.1/B.md section 3): the three gas fixes (UV-04), battery storage (UV-14), the landmines (UV-15)
 * and the crashed bombs (UV-16). Every test has its own batch, hbm11b_cov_&lt;test&gt;.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited beside each group of checks: BlockGasRadonDense.java:55-61 and :78-86,
 * BlockGasFlammable.java:23-27 and :86-95, TileEntityBatteryBase.java:41-77 and :166-170 with TileEntityBatterySocket.java:218-264 and
 * PowerNetMK2.java:73-83, TileEntityLandmine.java:24-81 with Landmine.java:84 and :148-217 and ModBlocks.java:1741-1745, and
 * BlockCrashedBomb.java:89-126.
 * <p>
 * Probability bounds. UV-04 draws the real level random: gas_radon_dense_up_share counts 100000 draws of getFirstDirection, expected 20000
 * UP at 1/5 (sigma 126.5) and accepts 19350..20650, which is 5.14 sigma, so a correct 0.2 fails with probability about 3e-7;
 * gas_radon_dense_vanish_rate counts 60000 ticks of dense radon, expected 2000 vanishings at 1/30 (sigma 44.0) and accepts 1770..2230,
 * 5.23 sigma, about 2e-7. Everything else is scripted or exact.
 * <p>
 * Real classes and state: the registered blocks, real placed battery sockets on a red cable net with real battery packs, real placed mines
 * with their block entities ticking on real server ticks, real pigs, bats, squids, items and a mock Player in the level, and the bombs'
 * IBomb.explode. Explosions are observed through ExplosionEvent.Detonate (centre and radius of the ExplosionVNT); the two nuke entities
 * are captured and discarded before they tick; the 35 conventional blast and the fat mine's 10 blast really run. Not evidence: the client
 * (particles, sounds, the muke mushroom packet), real players and detonator items, a dedicated server, saved-world upgrades, the
 * allocator resolution and the damage processors of the blasts (they are not readable from the event), the naval mine's block effect, and
 * the shape of a finished nuke.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11BCoverageGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11b-cov]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    /** A RandomSource that answers nextInt(bound) from a table keyed by the bound and fails the test on any other bound. */
    private static final class ScriptedRandom extends LegacyRandomSource {
        private final Map<Integer, Integer> answers;

        ScriptedRandom(Map<Integer, Integer> answers) {
            super(0L);
            this.answers = answers;
        }

        @Override
        public int nextInt(int bound) {
            Integer a = answers.get(bound);
            if(a == null) throw new GameTestAssertException("unexpected nextInt(" + bound + ") with scripted answers " + answers);
            return a;
        }
    }

    private record Blast(Vec3 center, float radius) { }

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static boolean listening;

    private static void listen() {
        if(listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((ExplosionEvent.Detonate event) -> BLASTS.add(new Blast(event.getExplosion().center(), event.getExplosion().radius())));
    }

    private static List<Float> blastsAt(Vec3 center) {
        List<Float> out = new ArrayList<>();
        for(Blast b : BLASTS) if(b.center().distanceToSqr(center) < 1e-6) out.add(b.radius());
        return out;
    }

    private static void fill(ServerLevel level, BlockPos center, int rx, int ry, int rz, BlockState state) {
        for(int x = -rx; x <= rx; x++) for(int y = -ry; y <= ry; y++) for(int z = -rz; z <= rz; z++) level.setBlock(center.offset(x, y, z), state, 2);
    }

    // ---------------------------------------------------------------- UV-04 the three gas fixes

    /**
     * BlockGasRadonDense.java:55-61: getFirstDirection answers UP when rand.nextInt(5) == 0 and DOWN otherwise, so UP is 1/5. NEO draws the
     * level's random (GasRadonDenseBlock.java:53). 100000 draws, bounds in the class Javadoc.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_gas_radon_dense_up_share", timeoutTicks = 200)
    public static void gas_radon_dense_up_share(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos p = helper.absolutePos(new BlockPos(8, 4, 8));
            GasRadonDenseBlock radon = (GasRadonDenseBlock) NtmBlocks.GAS_RADON_DENSE.get();
            int draws = 100_000, up = 0, down = 0;
            for(int i = 0; i < draws; i++) {
                Direction d = radon.getFirstDirection(level, p);
                if(d == Direction.UP) up++;
                else if(d == Direction.DOWN) down++;
                else throw new GameTestAssertException("getFirstDirection answered " + d + ", the original answers only UP or DOWN");
            }
            check(up + down == draws, "the draws do not add up: " + up + " + " + down);
            check(up >= 19_350 && up <= 20_650, "UP in " + up + " of " + draws + " draws, original 1/5 = 20000 (accepted 19350..20650)");
            LOGGER.info("{} gas_radon_dense_up_share: {} UP of {} draws", TAG, up, draws);
        }).run();
        passed("gas_radon_dense_up_share").run();
        helper.succeed();
    }

    /**
     * BlockGasRadonDense.java:78-86: on rand.nextInt(30) == 0 the cell becomes air, fallout goes in when BlockFallout.canPlaceBlockAt allows
     * it, and the update returns (:85) so the base class's movement does not run. Without the return the base tick would move the radon
     * (every side but the stone below is air here) and clear the fallout. The tick gets a scripted random: nextInt(20) = 1 (no grass change,
     * :73) and nextInt(30) = 0 or 1. BlockFallout.java:42-50: never on ice or packed ice, on leaves, otherwise on an opaque full block (NEO
     * also refuses blue ice, FalloutBlock.canPlaceBlockAt).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_gas_radon_dense_vanish", timeoutTicks = 200)
    public static void gas_radon_dense_vanish(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos p = helper.absolutePos(new BlockPos(8, 4, 8));
            Block radon = NtmBlocks.GAS_RADON_DENSE.get();
            Block fallout = NtmBlocks.FALLOUT.get();
            Object[][] cases = {
                    { Blocks.STONE, true }, { Blocks.OAK_LEAVES, true },
                    { Blocks.ICE, false }, { Blocks.PACKED_ICE, false }, { Blocks.BLUE_ICE, false },
            };
            for(Object[] c : cases) {
                Block below = (Block) c[0];
                boolean placed = (boolean) c[1];
                fill(level, p, 1, 1, 1, Blocks.AIR.defaultBlockState());
                level.setBlock(p.below(), below.defaultBlockState(), 2);
                level.setBlock(p, radon.defaultBlockState(), 2);
                radon.defaultBlockState().tick(level, p, new ScriptedRandom(Map.of(20, 1, 30, 0)));
                BlockState at = level.getBlockState(p);
                check(placed ? at.is(fallout) : at.isAir(), "dense radon over " + below + " with nextInt(30) = 0 left " + at + ", original " + (placed ? "fallout" : "air") + " (BlockGasRadonDense.java:79-84)");
                for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) {
                    check(!level.getBlockState(p.offset(x, y, z)).is(radon), "dense radon over " + below + " vanished but a radon cell stands at " + x + "," + y + "," + z + " (BlockGasRadonDense.java:85 returns before the base update)");
                }
            }

            // nextInt(30) != 0: the base update runs and the radon moves into the open air around
            fill(level, p, 1, 1, 1, Blocks.AIR.defaultBlockState());
            level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(p, radon.defaultBlockState(), 2);
            radon.defaultBlockState().tick(level, p, new ScriptedRandom(Map.of(20, 1, 30, 1)));
            check(!level.getBlockState(p).is(fallout), "dense radon with nextInt(30) = 1 left fallout at its cell");
            int radons = 0;
            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) if(level.getBlockState(p.offset(x, y, z)).is(radon)) radons++;
            check(radons == 1, "dense radon with nextInt(30) = 1 left " + radons + " radon cells around, original moves it (one)");
            fill(level, p, 1, 1, 1, Blocks.AIR.defaultBlockState());
        }).run();
        passed("gas_radon_dense_vanish").run();
        helper.succeed();
    }

    /**
     * The 1/30 of BlockGasRadonDense.java:78 on the real random: dense radon enclosed in stone (so a miss leaves it in place), over stone
     * (so a hit leaves fallout), ticked 60000 times with the level's random; the cell is no longer radon in 1/30 of them. Bounds in the
     * class Javadoc.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_gas_radon_dense_vanish_rate", timeoutTicks = 200)
    public static void gas_radon_dense_vanish_rate(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos p = helper.absolutePos(new BlockPos(8, 4, 8));
            Block radon = NtmBlocks.GAS_RADON_DENSE.get();
            for(Direction d : Direction.values()) level.setBlock(p.relative(d), Blocks.STONE.defaultBlockState(), 2);
            int trials = 60_000, vanished = 0;
            for(int i = 0; i < trials; i++) {
                level.setBlock(p, radon.defaultBlockState(), 2);
                radon.defaultBlockState().tick(level, p, level.getRandom());
                if(!level.getBlockState(p).is(radon)) vanished++;
            }
            check(vanished >= 1_770 && vanished <= 2_230, "dense radon vanished " + vanished + " of " + trials + " ticks, original 1/30 = 2000 (accepted 1770..2230)");
            LOGGER.info("{} gas_radon_dense_vanish_rate: {} vanishings of {} ticks", TAG, vanished, trials);
            fill(level, p, 1, 1, 1, Blocks.AIR.defaultBlockState());
        }).run();
        passed("gas_radon_dense_vanish_rate").run();
        helper.succeed();
    }

    /**
     * BlockGasFlammable.java:26 lists every torch as a fire source (1.7.10 has one torch block, standing and on a wall); NEO lists TORCH and
     * WALL_TORCH (GasFlammableBlock.java:28). Entry 1, updateTick :55-62: a torch beside the gas makes combust (fire in the cell). Entry 2,
     * onNeighborBlockChange :86-95: a fire source beside the gas schedules an update in 2 ticks, which then burns it; a stone beside it
     * schedules nothing.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_gas_flammable_wall_torch", timeoutTicks = 200)
    public static void gas_flammable_wall_torch(GameTestHelper helper) {
        BlockPos q = new BlockPos(3, 4, 3);
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos p = helper.absolutePos(new BlockPos(8, 4, 8));
            GasFlammableBlock gas = (GasFlammableBlock) NtmBlocks.GAS_FLAMMABLE.get();
            check(gas.isFireSourceForGas(Blocks.WALL_TORCH) && gas.isFireSourceForGas(Blocks.TORCH), "TORCH and WALL_TORCH are not both fire sources");
            check(!gas.isFireSourceForGas(Blocks.STONE), "stone is a fire source");

            // entry 1: the tick
            for(Direction side : new Direction[] { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN }) {
                fill(level, p, 2, 2, 2, Blocks.AIR.defaultBlockState());
                BlockPos torch = p.relative(side);
                if(side == Direction.DOWN) {
                    // DOWN stands for the floor torch, standing on a stone east of the gas
                    torch = p.east();
                    level.setBlock(torch.below(), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(torch, Blocks.TORCH.defaultBlockState(), 2);
                } else {
                    level.setBlock(torch.relative(side), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, side.getOpposite()), 2);
                }
                level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(p, gas.defaultBlockState(), 2);
                gas.defaultBlockState().tick(level, p, level.getRandom());
                check(level.getBlockState(p).is(Blocks.FIRE), "flammable gas with " + level.getBlockState(torch) + " beside it (" + side + ") did not burn through tick: " + level.getBlockState(p));
            }
            // control: no fire source, the scripted roll keeps the cell (nextInt(20) != 0), the gas never turns into fire
            fill(level, p, 2, 2, 2, Blocks.AIR.defaultBlockState());
            level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(p, gas.defaultBlockState(), 2);
            gas.defaultBlockState().tick(level, p, new ScriptedRandom(Map.of(20, 1)));
            check(!level.getBlockState(p).is(Blocks.FIRE), "flammable gas without a fire source burned");
            fill(level, p, 2, 2, 2, Blocks.AIR.defaultBlockState());

            // entry 2: neighborChanged schedules the update, directly
            BlockPos s = helper.absolutePos(new BlockPos(8, 4, 12));
            Block torchBlock = Blocks.WALL_TORCH;
            level.setBlock(s.east().east(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(s.east(), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST), 2);
            level.setBlock(s, gas.defaultBlockState(), 2);
            level.getBlockTicks().clearArea(new BoundingBox(s));
            check(!level.getBlockTicks().hasScheduledTick(s, gas), "a tick is scheduled after clearing");
            gas.neighborChanged(gas.defaultBlockState(), level, s, torchBlock, s.east(), false);
            check(level.getBlockTicks().hasScheduledTick(s, gas), "neighborChanged with a wall torch beside the gas scheduled no update");
            level.getBlockTicks().clearArea(new BoundingBox(s));
            level.setBlock(s.east(), Blocks.STONE.defaultBlockState(), 2);
            gas.neighborChanged(gas.defaultBlockState(), level, s, Blocks.STONE, s.east(), false);
            check(!level.getBlockTicks().hasScheduledTick(s, gas), "neighborChanged with a stone beside the gas scheduled an update");
            fill(level, s, 2, 2, 2, Blocks.AIR.defaultBlockState());

            // end to end: the wall torch placed next to resting gas burns it by the neighbour update alone
            BlockPos qa = helper.absolutePos(q);
            level.setBlock(qa.east().east(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(qa.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(qa, gas.defaultBlockState(), 2);
            level.getBlockTicks().clearArea(new BoundingBox(qa));
            level.setBlock(qa.east(), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST), 3);
        }).run();
        helper.startSequence()
                .thenWaitUntil(guard(() -> check(helper.getBlockState(q).is(Blocks.FIRE), "the gas beside the placed wall torch is " + helper.getBlockState(q) + ", not fire")))
                .thenExecute(guard(() -> fill(helper.getLevel(), helper.absolutePos(q), 2, 2, 2, Blocks.AIR.defaultBlockState())))
                .thenExecute(passed("gas_flammable_wall_torch"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- UV-14 battery storage

    private static final int INPUT = 0, BUFFER = 1, OUTPUT = 2, NONE = 3;
    private static final String[] MODE_NAMES = { "input", "buffer", "output", "none" };
    private static final long LEAD_DISCHARGE = 1_000L, LEAD_CHARGE = 10_000L;

    private static ItemStack lead(boolean full) {
        ItemStack stack = MetaHelper.newStack(NtmItems.BATTERY_PACK.get(), BatteryPackItem.BatteryPackType.BATTERY_LEAD);
        return full ? BatteryPackItem.makeFullBattery(stack) : BatteryPackItem.makeEmptyBattery(stack);
    }

    private static BatterySocketBlockEntity socket(GameTestHelper helper, BlockPos core, Direction facing, boolean full) {
        SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_BATTERY_SOCKET.get(), core, facing);
        BatterySocketBlockEntity be = SmokeTestSupport.blockEntity(helper, core, BatterySocketBlockEntity.class);
        be.setItem(0, lead(full));
        return be;
    }

    private static PowerNetMK2 netOf(GameTestHelper helper, BlockPos core) {
        var node = UniNodespace.getNode(helper.getLevel(), helper.absolutePos(core), Nodespace.THE_POWER_PROVIDER);
        check(node != null && node.hasValidNet() && node.net instanceof PowerNetMK2, "the socket at " + core + " has no valid power net");
        return (PowerNetMK2) node.net;
    }

    private static boolean providerRole(int mode) {
        return mode == OUTPUT || mode == BUFFER;
    }

    private static boolean receiverRole(int mode) {
        return mode == INPUT || mode == BUFFER;
    }

    private record Sample(long tick, long[] charge) { }

    /** One baseline sample, then n more, one per game tick. */
    private static GameTestSequence sample(GameTestSequence seq, GameTestHelper helper, int n, List<Sample> out, BatterySocketBlockEntity... sockets) {
        Runnable take = () -> {
            long[] charge = new long[sockets.length];
            for(int i = 0; i < sockets.length; i++) charge[i] = sockets[i].getPower();
            out.add(new Sample(helper.getTick(), charge));
        };
        seq = seq.thenExecute(take);
        for(int i = 0; i < n; i++) seq = seq.thenIdle(1).thenExecute(take);
        return seq;
    }

    /** Every step between two samples moved exactly perTick[j] * (elapsed ticks) in socket j. */
    private static void checkRates(String label, List<Sample> samples, String[] names, long[] perTick) {
        check(samples.size() >= 2, label + ": fewer than two samples");
        for(int i = 1; i < samples.size(); i++) {
            long dt = samples.get(i).tick() - samples.get(i - 1).tick();
            check(dt >= 1, label + ": the samples are " + dt + " ticks apart");
            for(int j = 0; j < perTick.length; j++) {
                long delta = samples.get(i).charge()[j] - samples.get(i - 1).charge()[j];
                check(delta == perTick[j] * dt, label + ": " + names[j] + " changed by " + delta + " over " + dt + " tick(s), expected " + perTick[j] * dt);
            }
        }
    }

    /**
     * The socket's mode switch (TileEntityBatteryBase.java:73-77): input = receiver only, output = provider only, buffer = both, none =
     * neither; the provider's speed is the pack's discharge rate and the receiver's its charge rate (TileEntityBatterySocket.java:254-264;
     * lead pack: 1000 and 10000 HE/t, ItemBatteryPack.java:34,:52-57). The source socket holds a full lead pack, the sink an empty one, on
     * one red cable; for every pair of modes the network membership of both and the per-tick charge of both are read after the modes
     * settle: the pack discharges 1000 per tick into the sink exactly when the source is output or buffer and the sink is input or buffer,
     * and not otherwise (PowerNetMK2.java:69-83: min(available, demand)). A buffer source is also a receiver on the same net, so it takes
     * back a share of its own output once it is below full; that case is checked as equal and opposite changes with 0 < sink gain <= 1000.
     * Both sockets are set to none between pairs so that no energy is left in flight.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_battery_modes", timeoutTicks = 600)
    public static void battery_modes(GameTestHelper helper) {
        BlockPos sCore = new BlockPos(2, 3, 8), kCore = new BlockPos(9, 3, 8);
        BatterySocketBlockEntity[] sockets = new BatterySocketBlockEntity[2];
        guard(() -> {
            for(int x = 3; x <= 8; x++) helper.setBlock(new BlockPos(x, 3, 8), NtmBlocks.RED_CABLE.get().defaultBlockState());
            sockets[0] = socket(helper, sCore, Direction.EAST, true);
            sockets[1] = socket(helper, kCore, Direction.WEST, false);
            sockets[0].redLow = OUTPUT;
            sockets[1].redLow = INPUT;
        }).run();
        BatterySocketBlockEntity src = sockets[0], sink = sockets[1];

        GameTestSequence seq = helper.startSequence().thenWaitUntil(guard(() -> {
            PowerNetMK2 net = netOf(helper, sCore);
            check(net.isProvider(src) && net.isSubscribed(sink), "the source is not a provider or the sink not a receiver on the net yet");
            check(netOf(helper, kCore) == net, "the two sockets are on different nets");
        }));
        for(int ms = 0; ms < 4; ms++) {
            for(int mk = 0; mk < 4; mk++) {
                final int sourceMode = ms, sinkMode = mk;
                List<Sample> samples = new ArrayList<>();
                // both leave the net first, so energy left over from the previous pair cannot flow while the new modes settle
                seq = seq.thenExecute(guard(() -> {
                    src.redLow = NONE;
                    sink.redLow = NONE;
                })).thenIdle(3).thenExecute(guard(() -> {
                    src.setPower(src.getMaxPower());
                    sink.setPower(0L);
                    src.redLow = (short) sourceMode;
                    sink.redLow = (short) sinkMode;
                })).thenIdle(4);
                seq = sample(seq, helper, 3, samples, src, sink);
                seq = seq.thenExecute(guard(() -> {
                    String label = "source " + MODE_NAMES[sourceMode] + ", sink " + MODE_NAMES[sinkMode];
                    PowerNetMK2 net = netOf(helper, sCore);
                    check(net.isProvider(src) == providerRole(sourceMode), label + ": the source is " + (net.isProvider(src) ? "" : "not ") + "a provider");
                    check(net.isSubscribed(src) == receiverRole(sourceMode), label + ": the source is " + (net.isSubscribed(src) ? "" : "not ") + "a receiver");
                    check(net.isProvider(sink) == providerRole(sinkMode), label + ": the sink is " + (net.isProvider(sink) ? "" : "not ") + "a provider");
                    check(net.isSubscribed(sink) == receiverRole(sinkMode), label + ": the sink is " + (net.isSubscribed(sink) ? "" : "not ") + "a receiver");
                    if(sourceMode == BUFFER && receiverRole(sinkMode)) {
                        // a buffer source is also a receiver on its own net: it takes back a share of its 1000 by demand (PowerNetMK2.java:56-83),
                        // so only the conservation and the bounds are exact
                        for(int i = 1; i < samples.size(); i++) {
                            long dt = samples.get(i).tick() - samples.get(i - 1).tick();
                            long dSource = samples.get(i).charge()[0] - samples.get(i - 1).charge()[0];
                            long dSink = samples.get(i).charge()[1] - samples.get(i - 1).charge()[1];
                            check(dt == 1 && dSource + dSink == 0 && dSink > 0 && dSink <= LEAD_DISCHARGE, label + ": step " + i + " moved source " + dSource + " and sink " + dSink + " over " + dt + " tick(s), expected equal and opposite, 0 < sink <= 1000");
                        }
                    } else {
                        long flow = providerRole(sourceMode) && receiverRole(sinkMode) ? LEAD_DISCHARGE : 0L;
                        checkRates(label, samples, new String[] { "source", "sink" }, new long[] { -flow, flow });
                    }
                }));
            }
        }
        seq.thenExecute(passed("battery_modes")).thenSucceed();
    }

    /**
     * TileEntityBatteryBase.java:166-170: the mode is redLow without a redstone signal at any port and redHigh with one. The sink is
     * none on low and input on high; a redstone block under its core charges it at 1000 per tick (:73-77) and taking it away stops it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_battery_redstone_mode", timeoutTicks = 400)
    public static void battery_redstone_mode(GameTestHelper helper) {
        BlockPos sCore = new BlockPos(2, 3, 8), kCore = new BlockPos(9, 3, 8);
        BatterySocketBlockEntity[] sockets = new BatterySocketBlockEntity[2];
        guard(() -> {
            for(int x = 3; x <= 8; x++) helper.setBlock(new BlockPos(x, 3, 8), NtmBlocks.RED_CABLE.get().defaultBlockState());
            sockets[0] = socket(helper, sCore, Direction.EAST, true);
            sockets[1] = socket(helper, kCore, Direction.WEST, false);
            sockets[0].redLow = OUTPUT;
            sockets[1].redLow = NONE;
            sockets[1].redHigh = INPUT;
        }).run();
        BatterySocketBlockEntity src = sockets[0], sink = sockets[1];
        List<Sample> off = new ArrayList<>(), on = new ArrayList<>(), off2 = new ArrayList<>();
        String[] names = { "source", "sink" };

        GameTestSequence seq = helper.startSequence().thenWaitUntil(guard(() -> check(netOf(helper, sCore).isProvider(src), "the source is not a provider yet"))).thenIdle(3);
        seq = sample(seq, helper, 3, off, src, sink)
                .thenExecute(guard(() -> checkRates("no redstone (low = none)", off, names, new long[] { 0, 0 })))
                .thenExecute(() -> helper.setBlock(kCore.below(), Blocks.REDSTONE_BLOCK))
                .thenIdle(4);
        seq = sample(seq, helper, 3, on, src, sink)
                .thenExecute(guard(() -> checkRates("redstone block (high = input)", on, names, new long[] { -LEAD_DISCHARGE, LEAD_DISCHARGE })))
                .thenExecute(() -> helper.setBlock(kCore.below(), Blocks.AIR))
                .thenIdle(4);
        seq = sample(seq, helper, 3, off2, src, sink)
                .thenExecute(guard(() -> checkRates("redstone removed", off2, names, new long[] { 0, 0 })));
        seq.thenExecute(passed("battery_redstone_mode")).thenSucceed();
    }

    /**
     * PowerNetMK2.java:73-83: the available power (min(charge, discharge rate) = 1000 per tick from a lead pack) is handed to the receivers
     * from the highest priority down, within a priority in proportion to demand (weight = demand / priority demand, truncated). Three
     * empty lead sinks (demand 10000 each) on the cable of one full source: the HIGH one takes all 1000, whichever socket it is; at equal
     * priority the three share 333 each (source loses 999); a HIGH sink that needs only 300 takes 300 and the NORMAL one the other 700 in
     * the same net update. TileEntityBatteryBase.java:47: the default priority is LOW; :60-61: priority 0 and 4 (LOWEST, HIGHEST) become LOW
     * on the next update; :186-190: the priority control cycles LOW, NORMAL, HIGH, LOW.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_battery_priority", timeoutTicks = 600)
    public static void battery_priority(GameTestHelper helper) {
        BlockPos sCore = new BlockPos(2, 3, 8), hCore = new BlockPos(6, 3, 7), nCore = new BlockPos(10, 3, 7), lCore = new BlockPos(8, 3, 9);
        BatterySocketBlockEntity[] s = new BatterySocketBlockEntity[4];
        guard(() -> {
            for(int x = 3; x <= 10; x++) helper.setBlock(new BlockPos(x, 3, 8), NtmBlocks.RED_CABLE.get().defaultBlockState());
            s[0] = socket(helper, sCore, Direction.EAST, true);
            s[1] = socket(helper, hCore, Direction.SOUTH, false);
            s[2] = socket(helper, nCore, Direction.SOUTH, false);
            s[3] = socket(helper, lCore, Direction.NORTH, false);
            s[0].redLow = OUTPUT;
            for(int i = 1; i < 4; i++) s[i].redLow = INPUT;

            BatterySocketBlockEntity fresh = new BatterySocketBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_BATTERY_SOCKET.get().defaultBlockState());
            check(fresh.priority == ConnectionPriority.LOW, "a new socket has the priority " + fresh.priority + ", original LOW (TileEntityBatteryBase.java:47)");
            CompoundTag cycle = new CompoundTag();
            cycle.putBoolean("priority", true);
            ConnectionPriority[] expected = { ConnectionPriority.NORMAL, ConnectionPriority.HIGH, ConnectionPriority.LOW, ConnectionPriority.NORMAL };
            for(ConnectionPriority want : expected) {
                fresh.receiveControl(cycle);
                check(fresh.priority == want, "the priority control gave " + fresh.priority + ", expected " + want + " (TileEntityBatteryBase.java:186-190)");
            }
        }).run();
        String[] names = { "source", "high socket", "normal socket", "low socket" };
        List<Sample> p1 = new ArrayList<>(), p2 = new ArrayList<>(), p3 = new ArrayList<>(), p4 = new ArrayList<>();

        GameTestSequence seq = helper.startSequence().thenWaitUntil(guard(() -> {
            PowerNetMK2 net = netOf(helper, sCore);
            check(net.isProvider(s[0]), "the source is not a provider yet");
            for(int i = 1; i < 4; i++) check(net.isSubscribed(s[i]), "sink " + names[i] + " is not a receiver yet");
        }));

        // reset: LOWEST and HIGHEST become LOW
        seq = seq.thenExecute(guard(() -> {
            s[1].priority = ConnectionPriority.HIGHEST;
            s[3].priority = ConnectionPriority.LOWEST;
            s[2].priority = ConnectionPriority.NORMAL;
        })).thenIdle(3).thenExecute(guard(() -> {
            check(s[1].priority == ConnectionPriority.LOW, "HIGHEST stayed " + s[1].priority + " (TileEntityBatteryBase.java:60-61)");
            check(s[3].priority == ConnectionPriority.LOW, "LOWEST stayed " + s[3].priority + " (TileEntityBatteryBase.java:60-61)");
            check(s[2].priority == ConnectionPriority.NORMAL, "NORMAL became " + s[2].priority);
            s[1].priority = ConnectionPriority.HIGH;
            s[2].priority = ConnectionPriority.NORMAL;
            s[3].priority = ConnectionPriority.LOW;
            resetCharges(s, 0L);
        })).thenIdle(3);

        // the high one takes everything
        seq = sample(seq, helper, 3, p1, s)
                .thenExecute(guard(() -> checkRates("high, normal, low", p1, names, new long[] { -1000, 1000, 0, 0 })))
                .thenExecute(guard(() -> {
                    s[1].priority = ConnectionPriority.NORMAL;
                    s[2].priority = ConnectionPriority.LOW;
                    s[3].priority = ConnectionPriority.HIGH;
                    resetCharges(s, 0L);
                })).thenIdle(3);
        seq = sample(seq, helper, 3, p2, s)
                .thenExecute(guard(() -> checkRates("normal, low, high", p2, names, new long[] { -1000, 0, 0, 1000 })))
                .thenExecute(guard(() -> {
                    for(int i = 1; i < 4; i++) s[i].priority = ConnectionPriority.LOW;
                    resetCharges(s, 0L);
                })).thenIdle(3);

        // equal priority: proportional to demand, 1000 * (10000 / 30000) = 333 each
        seq = sample(seq, helper, 3, p3, s)
                .thenExecute(guard(() -> checkRates("equal priority", p3, names, new long[] { -999, 333, 333, 333 })))
                .thenExecute(guard(() -> {
                    s[1].priority = ConnectionPriority.HIGH;
                    s[2].priority = ConnectionPriority.NORMAL;
                    s[3].priority = ConnectionPriority.LOW;
                    resetCharges(s, 0L);
                    s[1].setPower(s[1].getMaxPower() - 300L);
                    p4.add(new Sample(helper.getTick(), new long[] { s[0].getPower(), s[1].getPower(), s[2].getPower(), s[3].getPower() }));
                }));

        // overflow: the first net update gives the high socket its 300 and the normal one 700 at once, later ones 1000 to the normal one
        for(int i = 0; i < 5; i++) seq = seq.thenIdle(1).thenExecute(() -> p4.add(new Sample(helper.getTick(), new long[] { s[0].getPower(), s[1].getPower(), s[2].getPower(), s[3].getPower() })));
        seq = seq.thenExecute(guard(() -> {
            int first = -1;
            for(int i = 1; i < p4.size(); i++) {
                long[] a = p4.get(i - 1).charge(), b = p4.get(i).charge();
                boolean moved = a[0] != b[0] || a[1] != b[1] || a[2] != b[2] || a[3] != b[3];
                long dt = p4.get(i).tick() - p4.get(i - 1).tick();
                if(first < 0) {
                    if(!moved) continue;
                    first = i;
                    check(dt == 1, "the first transfer spans " + dt + " ticks");
                    check(b[0] - a[0] == -1000 && b[1] - a[1] == 300 && b[2] - a[2] == 700 && b[3] - a[3] == 0,
                            "the first transfer was source " + (b[0] - a[0]) + ", high " + (b[1] - a[1]) + ", normal " + (b[2] - a[2]) + ", low " + (b[3] - a[3]) + ", expected -1000, 300, 700, 0");
                    check(b[1] == s[1].getMaxPower(), "the high socket is not full after its 300");
                } else {
                    check(b[0] - a[0] == -1000L * dt && b[1] - a[1] == 0 && b[2] - a[2] == 1000L * dt && b[3] - a[3] == 0,
                            "after the high socket filled, step " + i + " moved source " + (b[0] - a[0]) + ", high " + (b[1] - a[1]) + ", normal " + (b[2] - a[2]) + ", low " + (b[3] - a[3]));
                }
            }
            check(first >= 0, "nothing was transferred in " + p4.size() + " samples");
        }));
        seq.thenExecute(passed("battery_priority")).thenSucceed();
    }

    private static void resetCharges(BatterySocketBlockEntity[] s, long sinkCharge) {
        s[0].setPower(s[0].getMaxPower());
        for(int i = 1; i < s.length; i++) s[i].setPower(sinkCharge);
    }

    /**
     * TileEntityBatterySocket.java:254-264: the provider speed is the pack's discharge rate in output and buffer mode, else 0; the receiver
     * speed its charge rate in input and buffer mode, else 0. :218-224: the pack may be taken out in output mode when empty and in input mode
     * when full, in no other case. TileEntityBatteryBase.java:177-185: the mode controls step 0 to 3 and wrap to 0.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_battery_mode_rules", timeoutTicks = 100)
    public static void battery_mode_rules(GameTestHelper helper) {
        guard(() -> {
            BatterySocketBlockEntity be = new BatterySocketBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_BATTERY_SOCKET.get().defaultBlockState());
            for(int mode = 0; mode < 4; mode++) {
                be.redLow = (short) mode;
                be.setItem(0, lead(true));
                check(be.getRelevantMode(false) == mode, "the relevant mode without redstone is " + be.getRelevantMode(false) + ", expected " + mode);
                long provide = be.getProviderSpeed(), receive = be.getReceiverSpeed();
                check(provide == (providerRole(mode) ? LEAD_DISCHARGE : 0L), MODE_NAMES[mode] + ": provider speed " + provide);
                check(receive == (receiverRole(mode) ? LEAD_CHARGE : 0L), MODE_NAMES[mode] + ": receiver speed " + receive);

                ItemStack full = lead(true), empty = lead(false), half = lead(false);
                ((BatteryPackItem) half.getItem()).setCharge(half, 5L);
                for(Direction d : Direction.values()) {
                    check(be.canTakeItemThroughFace(0, empty, d) == (mode == OUTPUT), MODE_NAMES[mode] + ": empty pack through " + d);
                    check(be.canTakeItemThroughFace(0, full, d) == (mode == INPUT), MODE_NAMES[mode] + ": full pack through " + d);
                    check(!be.canTakeItemThroughFace(0, half, d), MODE_NAMES[mode] + ": a part-charged pack through " + d);
                }
            }

            BatterySocketBlockEntity ctl = new BatterySocketBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_BATTERY_SOCKET.get().defaultBlockState());
            check(ctl.redLow == INPUT && ctl.redHigh == OUTPUT, "the new socket's modes are " + ctl.redLow + ", " + ctl.redHigh + ", original 0 and 2 (TileEntityBatteryBase.java:44-46)");
            CompoundTag low = new CompoundTag(), high = new CompoundTag();
            low.putBoolean("low", true);
            high.putBoolean("high", true);
            int[] expectedLow = { 1, 2, 3, 0, 1 }, expectedHigh = { 3, 0, 1, 2 };
            for(int e : expectedLow) {
                ctl.receiveControl(low);
                check(ctl.redLow == e, "the low control gave " + ctl.redLow + ", expected " + e);
            }
            for(int e : expectedHigh) {
                ctl.receiveControl(high);
                check(ctl.redHigh == e, "the high control gave " + ctl.redHigh + ", expected " + e);
            }
        }).run();
        passed("battery_mode_rules").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- UV-15 landmines

    private static void stoneFloor(GameTestHelper helper, int y) {
        for(int x = 0; x < 16; x++) for(int z = 0; z < 16; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
    }

    private static LandmineBlockEntity mineAt(GameTestHelper helper, BlockPos rel) {
        return SmokeTestSupport.blockEntity(helper, rel, LandmineBlockEntity.class);
    }

    private static Vec3 centerOf(GameTestHelper helper, BlockPos rel) {
        return Vec3.atCenterOf(helper.absolutePos(rel));
    }

    private static <T extends Mob> T freeze(T mob) {
        mob.setNoGravity(true);
        return mob;
    }

    /**
     * ModBlocks.java:1741-1745: range and height of ap 1.5/1, he 2/5, shrap 1.5/1, fat 2.5/1, naval 2.5/1. TileEntityLandmine.java:35-41:
     * unprimed doubles both, so a living thing between the primed and the doubled reach stops it priming (:61-79: priming needs every
     * non-aquatic, non-ambient living thing out of the doubled box); a primed mine ignores it (the primed box is smaller), and one that comes
     * inside the primed box sets it off (:61-65). The mine at (3,3,3) is ap (primed box x -1.5..+2.5, doubled -3..+4); the pig stands at
     * +3.0, outside the first and inside the second. A control mine far away primes at once, which shows the block entities tick.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_ranges_and_blockers", timeoutTicks = 500)
    public static void landmine_ranges_and_blockers(GameTestHelper helper) {
        listen();
        BlockPos m = new BlockPos(3, 3, 3), c = new BlockPos(12, 3, 12);
        Mob[] pig = new Mob[1];
        guard(() -> {
            Object[][] table = {
                    { NtmBlocks.MINE_AP.get(), 1.5D, 1D }, { NtmBlocks.MINE_HE.get(), 2D, 5D }, { NtmBlocks.MINE_SHRAP.get(), 1.5D, 1D },
                    { NtmBlocks.MINE_FAT.get(), 2.5D, 1D }, { NtmBlocks.MINE_NAVAL.get(), 2.5D, 1D },
            };
            for(Object[] row : table) {
                LandmineBlock block = (LandmineBlock) row[0];
                check(block.range == (double) row[1] && block.height == (double) row[2], block.getDescriptionId() + " has range " + block.range + " and height " + block.height + ", original " + row[1] + " and " + row[2] + " (ModBlocks.java:1741-1745)");
            }
            stoneFloor(helper, 2);
            helper.setBlock(m, NtmBlocks.MINE_AP.get());
            helper.setBlock(c, NtmBlocks.MINE_AP.get());
            pig[0] = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(m.getX() + 3.0, m.getY(), m.getZ() + 0.5));
        }).run();
        LandmineBlockEntity mine = mineAt(helper, m), control = mineAt(helper, c);

        helper.startSequence()
                .thenWaitUntil(guard(() -> check(control.isPrimed, "the control mine is not primed yet")))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(!mine.isPrimed, "the mine primed with a pig between its primed and doubled reach (TileEntityLandmine.java:61-79)");
                    check(helper.getBlockState(m).is(NtmBlocks.MINE_AP.get()), "the unprimed mine is gone");
                    pig[0].discard();
                }))
                .thenWaitUntil(guard(() -> check(mine.isPrimed, "the mine did not prime after the pig left")))
                .thenExecute(guard(() -> pig[0] = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(m.getX() + 3.0, m.getY(), m.getZ() + 0.5))))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(m).is(NtmBlocks.MINE_AP.get()), "the primed mine went off for a pig outside its range 1.5 (TileEntityLandmine.java:61-65)");
                    BLASTS.clear();
                    pig[0].setPos(helper.absoluteVec(new Vec3(m.getX() + 1.5, m.getY(), m.getZ() + 0.5)));
                }))
                .thenWaitUntil(guard(() -> check(helper.getBlockState(m).isAir(), "the primed mine did not go off for a pig inside its range")))
                .thenExecute(guard(() -> {
                    List<Float> blasts = blastsAt(centerOf(helper, m));
                    check(blasts.equals(List.of(3.0F)), "the mine blasted " + blasts + ", original one of 3 (Landmine.java:156-157)");
                    check(helper.getBlockState(c).is(NtmBlocks.MINE_AP.get()), "the control mine went off");
                }))
                .thenExecute(passed("landmine_ranges_and_blockers"))
                .thenSucceed();
    }

    /**
     * TileEntityLandmine.java:49-50 skips water creatures and ambient creatures, :61 only a LivingEntity counts, so an item, a bat and a
     * squid inside the mine's reach do not stop it priming, and a primed mine does not go off for them. :43: with something other than
     * air above the mine it neither primes nor senses (the early return before the entity scan).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_non_blockers_and_roof", timeoutTicks = 500)
    public static void landmine_non_blockers_and_roof(GameTestHelper helper) {
        BlockPos b = new BlockPos(3, 3, 3), r = new BlockPos(12, 3, 12), k = new BlockPos(12, 3, 3);
        guard(() -> {
            stoneFloor(helper, 2);
            helper.setBlock(b, NtmBlocks.MINE_AP.get());
            helper.setBlock(r, NtmBlocks.MINE_AP.get());
            helper.setBlock(k, NtmBlocks.MINE_AP.get());
            helper.setBlock(r.above(), Blocks.STONE);
            helper.spawnItem(Items.STICK, new Vec3(b.getX() + 0.9, b.getY() + 0.2, b.getZ() + 0.5));
            freeze(helper.spawnWithNoFreeWill(EntityType.BAT, new Vec3(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.9)));
            freeze(helper.spawnWithNoFreeWill(EntityType.SQUID, new Vec3(b.getX() + 0.2, b.getY() + 0.5, b.getZ() + 0.5)));
        }).run();
        LandmineBlockEntity bomb = mineAt(helper, b), roofed = mineAt(helper, r), control = mineAt(helper, k);

        helper.startSequence()
                .thenWaitUntil(guard(() -> {
                    check(control.isPrimed, "the control mine is not primed yet");
                    check(bomb.isPrimed, "the mine with an item, a bat and a squid in reach is not primed (TileEntityLandmine.java:49-50, :61)");
                }))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(b).is(NtmBlocks.MINE_AP.get()), "the primed mine went off for an item, a bat or a squid");
                    check(!roofed.isPrimed, "the mine under a stone primed (TileEntityLandmine.java:43)");
                    helper.setBlock(r.above(), Blocks.AIR);
                }))
                .thenWaitUntil(guard(() -> check(roofed.isPrimed, "the mine did not prime once its roof was removed")))
                .thenExecute(passed("landmine_non_blockers_and_roof"))
                .thenSucceed();
    }

    /**
     * TileEntityLandmine.java:35-37 and :53-58: a mine waiting for a player scans a 25 box, ignores every mob, and clears the flag only for
     * a Player; :77-79 it does not prime while waiting. A pig anywhere in the 25 box changes nothing; a (mock) Player in it clears the flag,
     * and the mine then primes, as no one is within its doubled reach.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_waiting_for_player", timeoutTicks = 500)
    public static void landmine_waiting_for_player(GameTestHelper helper) {
        BlockPos w = new BlockPos(8, 3, 8), c = new BlockPos(2, 3, 2);
        Player[] player = new Player[1];
        guard(() -> {
            stoneFloor(helper, 2);
            helper.setBlock(w, NtmBlocks.MINE_AP.get());
            helper.setBlock(c, NtmBlocks.MINE_AP.get());
            mineAt(helper, w).waitingForPlayer = true;
        }).run();
        LandmineBlockEntity waiting = mineAt(helper, w), control = mineAt(helper, c);

        helper.startSequence()
                .thenWaitUntil(guard(() -> check(control.isPrimed, "the control mine is not primed yet")))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(waiting.waitingForPlayer && !waiting.isPrimed, "the waiting mine with nobody around has waiting " + waiting.waitingForPlayer + ", primed " + waiting.isPrimed);
                    helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(13.5, 3, 13.5));
                }))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(waiting.waitingForPlayer && !waiting.isPrimed, "a pig in the 25 box changed the waiting mine: waiting " + waiting.waitingForPlayer + ", primed " + waiting.isPrimed);
                    check(helper.getBlockState(w).is(NtmBlocks.MINE_AP.get()), "the waiting mine went off for a pig");
                    Player p = helper.makeMockPlayer(GameType.SURVIVAL);
                    p.setNoGravity(true);
                    Vec3 at = helper.absoluteVec(new Vec3(14.5, 3, 2.5));
                    p.setPos(at.x, at.y, at.z);
                    check(helper.getLevel().addFreshEntity(p), "the mock player was not added");
                    player[0] = p;
                }))
                .thenWaitUntil(guard(() -> check(!waiting.waitingForPlayer, "the mine still waits with a player in the 25 box")))
                .thenWaitUntil(guard(() -> check(waiting.isPrimed, "the released mine did not prime")))
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(w).is(NtmBlocks.MINE_AP.get()), "the released mine went off");
                    player[0].discard();
                }))
                .thenExecute(passed("landmine_waiting_for_player"))
                .thenSucceed();
    }

    /**
     * Landmine.java:156-178 and :84. ap and shrap: ExplosionVNT of 3 at the block centre, entities only (no block allocator, so a dirt block
     * beside them stays); shrap adds 45 + 5 shrapnel (:177-178); he: 4 at the centre with block allocator and processor, so the dirt
     * beside it is destroyed, and its primed height is 5 (ModBlocks.java:1742: a pig 6.5 up is out of reach, one 4 up sets it off); a
     * redstone signal at the block explodes it (:84-86). Sensing is the real block entity, the pigs are real, and the shrapnel is counted
     * in the tick of the detonation, before it flies.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_detonation_ap_he_shrap", timeoutTicks = 600)
    public static void landmine_detonation_ap_he_shrap(GameTestHelper helper) {
        listen();
        BlockPos ap = new BlockPos(3, 3, 3), shrap = new BlockPos(3, 3, 12), he = new BlockPos(12, 3, 3), rs = new BlockPos(12, 3, 12);
        Mob[] hePig = new Mob[1];
        guard(() -> {
            stoneFloor(helper, 2);
            helper.setBlock(ap, NtmBlocks.MINE_AP.get());
            helper.setBlock(shrap, NtmBlocks.MINE_SHRAP.get());
            helper.setBlock(he, NtmBlocks.MINE_HE.get());
            helper.setBlock(rs, NtmBlocks.MINE_AP.get());
            for(BlockPos d : List.of(ap.west(), ap.north(), shrap.west(), shrap.north(), he.west(), he.east(), he.north(), he.south())) helper.setBlock(d, Blocks.DIRT);
        }).run();
        LandmineBlockEntity[] all = { mineAt(helper, ap), mineAt(helper, shrap), mineAt(helper, he), mineAt(helper, rs) };

        helper.startSequence()
                .thenWaitUntil(guard(() -> { for(LandmineBlockEntity be : all) check(be.isPrimed, "a mine is not primed yet"); }))
                .thenExecute(guard(() -> {
                    BLASTS.clear();
                    helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(ap.getX() + 1.3, ap.getY(), ap.getZ() + 0.5));
                    helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(shrap.getX() + 1.3, shrap.getY(), shrap.getZ() + 0.5));
                    hePig[0] = freeze(helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(he.getX() + 0.5, he.getY() + 6.5, he.getZ() + 0.5)));
                }))
                .thenWaitUntil(guard(() -> check(helper.getBlockState(ap).isAir() && helper.getBlockState(shrap).isAir(), "the ap and shrap mines did not go off")))
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    check(blastsAt(centerOf(helper, ap)).equals(List.of(3.0F)), "the ap mine blasted " + blastsAt(centerOf(helper, ap)) + ", original one of 3 (Landmine.java:156-157)");
                    check(blastsAt(centerOf(helper, shrap)).equals(List.of(3.0F)), "the shrap mine blasted " + blastsAt(centerOf(helper, shrap)) + ", original one of 3 (Landmine.java:170-171)");
                    check(helper.getBlockState(he).is(NtmBlocks.MINE_HE.get()) && blastsAt(centerOf(helper, he)).isEmpty(), "the he mine went off for a pig 6.5 up, beyond its height 5");
                    for(BlockPos d : List.of(ap.west(), ap.north(), shrap.west(), shrap.north())) check(helper.getBlockState(d).is(Blocks.DIRT), "the dirt at " + d + " is " + helper.getBlockState(d) + ", ap and shrap break no blocks (Landmine.java:156-178)");
                    List<Shrapnel> shards = level.getEntitiesOfClass(Shrapnel.class, helper.getBounds().inflate(40));
                    check(shards.size() == 50, "the shrap mine spawned " + shards.size() + " shrapnel, original 45 + 5 (Landmine.java:177-178)");
                    shards.forEach(Shrapnel::discard);
                    hePig[0].setPos(helper.absoluteVec(new Vec3(he.getX() + 0.5, he.getY() + 4.0, he.getZ() + 0.5)));
                }))
                .thenWaitUntil(guard(() -> check(helper.getBlockState(he).isAir(), "the he mine did not go off for a pig 4 up")))
                .thenExecute(guard(() -> {
                    check(blastsAt(centerOf(helper, he)).equals(List.of(4.0F)), "the he mine blasted " + blastsAt(centerOf(helper, he)) + ", original one of 4 (Landmine.java:162-163)");
                    for(BlockPos d : List.of(he.west(), he.east(), he.north(), he.south())) check(helper.getBlockState(d).isAir(), "the dirt at " + d + " is " + helper.getBlockState(d) + ", the he mine breaks blocks (Landmine.java:164-165)");

                    check(helper.getBlockState(rs).is(NtmBlocks.MINE_AP.get()), "the redstone mine is gone before the signal");
                    helper.setBlock(rs.east(), Blocks.REDSTONE_BLOCK);
                    check(helper.getBlockState(rs).isAir(), "the mine beside a redstone block is " + helper.getBlockState(rs) + " (Landmine.java:84-86)");
                    check(blastsAt(centerOf(helper, rs)).equals(List.of(3.0F)), "the redstone mine blasted " + blastsAt(centerOf(helper, rs)) + ", original one of 3");
                }))
                .thenExecute(passed("landmine_detonation_ap_he_shrap"))
                .thenSucceed();
    }

    /**
     * Landmine.java:196-205: the fat mine is an ExplosionVNT of 10 at the block centre with a 64 allocator and block processor, so the stone
     * two blocks away is destroyed; its reach is 2.5 (a pig at +4.5 is out of it, one at +3.0 sets it off). :205 XFactoryCatapult.incrementRad
     * (x, y, z, 1.5): the chunk at the mine gains 50 / 1 * 1.5 = 75 and the ones one chunk off 50 / 2 * 1.5 = 37.5 (:130 of the original's
     * XFactoryCatapult.java:124-131, 50 / (|i| + |j| + 1) * mult). The radiation is read on a second mine set off through IBomb.explode.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_detonation_fat", timeoutTicks = 600)
    public static void landmine_detonation_fat(GameTestHelper helper) {
        listen();
        BlockPos f1 = new BlockPos(4, 3, 8), f2 = new BlockPos(12, 3, 8), stone = new BlockPos(4, 3, 10);
        Mob[] pig = new Mob[1];
        List<BlockPos> chunks = new ArrayList<>();
        List<Float> saved = new ArrayList<>();
        guard(() -> {
            ServerLevel level = helper.getLevel();
            for(BlockPos origin : List.of(helper.absolutePos(f1), helper.absolutePos(f2))) {
                for(int i = -2; i <= 2; i++) for(int j = -2; j <= 2; j++) {
                    BlockPos at = origin.offset(i * 16, 0, j * 16);
                    chunks.add(at);
                    saved.add(ChunkRadiationManager.proxy.getRadiation(level, at));
                }
            }
            stoneFloor(helper, 2);
            helper.setBlock(f1, NtmBlocks.MINE_FAT.get());
            helper.setBlock(stone, Blocks.STONE);
        }).run();
        LandmineBlockEntity mine = mineAt(helper, f1);

        helper.startSequence()
                .thenWaitUntil(guard(() -> check(mine.isPrimed, "the fat mine is not primed yet")))
                .thenExecute(guard(() -> {
                    BLASTS.clear();
                    pig[0] = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(f1.getX() + 4.5, f1.getY(), f1.getZ() + 0.5));
                }))
                .thenIdle(8)
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(f1).is(NtmBlocks.MINE_FAT.get()), "the fat mine went off for a pig outside its range 2.5 (ModBlocks.java:1744)");
                    pig[0].setPos(helper.absoluteVec(new Vec3(f1.getX() + 3.0, f1.getY(), f1.getZ() + 0.5)));
                }))
                .thenWaitUntil(guard(() -> check(helper.getBlockState(f1).isAir(), "the fat mine did not go off for a pig at +3.0, inside its range 2.5")))
                .thenExecute(guard(() -> {
                    List<Float> blasts = blastsAt(centerOf(helper, f1));
                    check(blasts.equals(List.of(10.0F)), "the fat mine blasted " + blasts + ", original one of 10 (Landmine.java:198)");
                    check(helper.getBlockState(stone).isAir(), "the stone two blocks away is " + helper.getBlockState(stone) + ", the fat mine breaks blocks (Landmine.java:199-200)");

                    // the second mine, set off through IBomb, with the chunk radiation read around it
                    ServerLevel level = helper.getLevel();
                    stoneFloor(helper, 2);
                    helper.setBlock(f2, NtmBlocks.MINE_FAT.get());
                    BlockPos abs = helper.absolutePos(f2);
                    float[][] before = new float[5][5];
                    for(int i = -2; i <= 2; i++) for(int j = -2; j <= 2; j++) before[i + 2][j + 2] = ChunkRadiationManager.proxy.getRadiation(level, abs.offset(i * 16, 0, j * 16));
                    IBomb.BombReturnCode code = ((IBomb) NtmBlocks.MINE_FAT.get()).explode(level, abs);
                    check(code == IBomb.BombReturnCode.DETONATED, "the fat mine's explode returned " + code);
                    check(helper.getBlockState(f2).isAir(), "the fat mine is still there after explode");
                    check(blastsAt(centerOf(helper, f2)).equals(List.of(10.0F)), "the IBomb blast was " + blastsAt(centerOf(helper, f2)));
                    int checked = 0;
                    for(int i = -2; i <= 2; i++) for(int j = -2; j <= 2; j++) {
                        if(Math.abs(i) + Math.abs(j) >= 4) continue;
                        BlockPos at = abs.offset(i * 16, 0, j * 16);
                        if(!level.hasChunkAt(at)) continue;
                        float expected = 50F / (Math.abs(i) + Math.abs(j) + 1) * 1.5F;
                        float delta = ChunkRadiationManager.proxy.getRadiation(level, at) - before[i + 2][j + 2];
                        check(Math.abs(delta - expected) < 0.05F, "the chunk at offset " + i + "," + j + " gained " + delta + " radiation, original " + expected + " (XFactoryCatapult.java:124-131)");
                        checked++;
                    }
                    check(level.hasChunkAt(abs), "the mine's own chunk is not loaded");
                    check(checked >= 1, "no chunk radiation was checked");
                    for(int n = 0; n < chunks.size(); n++) ChunkRadiationManager.proxy.setRadiation(level, chunks.get(n), saved.get(n));
                    LOGGER.info("{} landmine_detonation_fat: {} chunks of radiation checked", TAG, checked);
                }))
                .thenExecute(passed("landmine_detonation_fat"))
                .thenSucceed();
    }

    /**
     * Landmine.java:179-195: the naval mine is an ExplosionVNT of 25 centred at (x + 5, y + 5, z + 5), not at the block centre (:180). A pig
     * inside its reach 2.5 sets it off. Only the blast's centre and radius are asserted: the block effect of a radius 25 blast is not run
     * here and the allocator is not readable from the event.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_landmine_detonation_naval", timeoutTicks = 400)
    public static void landmine_detonation_naval(GameTestHelper helper) {
        listen();
        BlockPos n = new BlockPos(3, 3, 3);
        guard(() -> {
            stoneFloor(helper, 2);
            helper.setBlock(n, NtmBlocks.MINE_NAVAL.get());
        }).run();
        LandmineBlockEntity mine = mineAt(helper, n);

        helper.startSequence()
                .thenWaitUntil(guard(() -> check(mine.isPrimed, "the naval mine is not primed yet")))
                .thenExecute(guard(() -> {
                    BLASTS.clear();
                    helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(n.getX() + 3.0, n.getY(), n.getZ() + 0.5));
                }))
                .thenWaitUntil(guard(() -> check(helper.getBlockState(n).isAir(), "the naval mine did not go off for a pig at +3.0, inside its range 2.5")))
                .thenExecute(guard(() -> {
                    BlockPos abs = helper.absolutePos(n);
                    Vec3 at = new Vec3(abs.getX() + 5, abs.getY() + 5, abs.getZ() + 5);
                    List<Float> blasts = blastsAt(at);
                    check(blasts.equals(List.of(25.0F)), "the naval mine blasted " + blasts + " at (x+5, y+5, z+5) (all " + BLASTS + "), original one of 25 (Landmine.java:180)");
                }))
                .thenExecute(passed("landmine_detonation_naval"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- UV-16 crashed bombs

    private static void setBomb(GameTestHelper helper, BlockPos rel, DudType type) {
        helper.setBlock(rel, NtmBlocks.CRASHED_BOMB.get().defaultBlockState().setValue(CrashedBombBlock.SUBTYPE, type.ordinal()));
    }

    private static int falloutAdd(NukeExplosionMK5 nuke) {
        try {
            Field f = NukeExplosionMK5.class.getDeclaredField("falloutAdd");
            f.setAccessible(true);
            return f.getInt(nuke);
        } catch(ReflectiveOperationException e) {
            throw new GameTestAssertException("falloutAdd is not readable: " + e);
        }
    }

    /**
     * BlockCrashedBomb.java:94 the block first becomes air. :96-102 BALEFIRE spawns the balefire entity with destructionRange =
     * (int) (fatmanRadius * 1.25) (BombConfig.java:19: fatmanRadius 35, so 43). :114-117 NUKE: EntityNukeExplosionMK5.statFac(35): the
     * strength is doubled (EntityNukeExplosionMK5.java:159-165, so 70) and the length is half of it, 35, no extra fallout. :119-122 SALTED:
     * statFac(25).moreFallout(25): strength 50, length 25, extra fallout 25. Each bomb goes through IBomb.explode; the entity is captured
     * the tick it is spawned and discarded before it ticks, so no nuke runs. Nothing else is spawned.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_crashed_bomb_entities", timeoutTicks = 200)
    public static void crashed_bomb_entities(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(NtmConfig.COMMON.FATMAN_RADIUS.get() == 35, "fatmanRadius is " + NtmConfig.COMMON.FATMAN_RADIUS.get() + ", the original default is 35");
            CrashedBombBlock block = (CrashedBombBlock) NtmBlocks.CRASHED_BOMB.get();
            stoneFloor(helper, 2);
            for(DudType type : List.of(DudType.BALEFIRE, DudType.NUKE, DudType.SALTED)) {
                BlockPos rel = new BlockPos(3 + type.ordinal() * 4, 3, 8);
                setBomb(helper, rel, type);
                BlockPos abs = helper.absolutePos(rel);
                check(level.getBlockState(abs).is(block), type + ": the bomb is not placed");

                IBomb.BombReturnCode code = block.explode(level, abs);
                check(code == IBomb.BombReturnCode.DETONATED, type + ": explode returned " + code);
                check(level.getBlockState(abs).isAir(), type + ": the bomb block is " + level.getBlockState(abs) + " after explode (BlockCrashedBomb.java:94)");

                AABB near = new AABB(abs).inflate(3);
                List<NukeExplosionBalefire> balefires = level.getEntitiesOfClass(NukeExplosionBalefire.class, near);
                List<NukeExplosionMK5> nukes = level.getEntitiesOfClass(NukeExplosionMK5.class, near);
                switch(type) {
                    case BALEFIRE -> {
                        check(balefires.size() == 1 && nukes.isEmpty(), type + ": spawned " + balefires.size() + " balefire and " + nukes.size() + " mk5 entities, expected 1 and 0");
                        int expected = (int) (35 * 1.25);
                        check(expected == 43 && balefires.get(0).destructionRange == expected, type + ": the balefire destruction range is " + balefires.get(0).destructionRange + ", original 43 (BlockCrashedBomb.java:99)");
                    }
                    case NUKE -> {
                        check(nukes.size() == 1 && balefires.isEmpty(), type + ": spawned " + nukes.size() + " mk5 and " + balefires.size() + " balefire entities, expected 1 and 0");
                        NukeExplosionMK5 nuke = nukes.get(0);
                        check(nuke.strength == 70 && nuke.length == 35, type + ": strength " + nuke.strength + ", length " + nuke.length + ", original 70 and 35 (BlockCrashedBomb.java:115, EntityNukeExplosionMK5.java:159-165)");
                        check(falloutAdd(nuke) == 0 && nuke.fallout, type + ": extra fallout " + falloutAdd(nuke) + ", fallout " + nuke.fallout + ", original 0 and on");
                    }
                    case SALTED -> {
                        check(nukes.size() == 1 && balefires.isEmpty(), type + ": spawned " + nukes.size() + " mk5 and " + balefires.size() + " balefire entities, expected 1 and 0");
                        NukeExplosionMK5 nuke = nukes.get(0);
                        check(nuke.strength == 50 && nuke.length == 25, type + ": strength " + nuke.strength + ", length " + nuke.length + ", original 50 and 25 (BlockCrashedBomb.java:120)");
                        check(falloutAdd(nuke) == 25 && nuke.fallout, type + ": extra fallout " + falloutAdd(nuke) + ", fallout " + nuke.fallout + ", original 25 and on (BlockCrashedBomb.java:120)");
                    }
                    default -> throw new GameTestAssertException("unexpected " + type);
                }
                balefires.forEach(NukeExplosionBalefire::discard);
                nukes.forEach(NukeExplosionMK5::discard);
            }
        }).run();
        passed("crashed_bomb_entities").run();
        helper.succeed();
    }

    /**
     * BlockCrashedBomb.java:104-112: CONVENTIONAL is an ExplosionVNT of 35 at the block centre with a 24 allocator and
     * BlockProcessorStandard().setNoDrop(): the block first becomes air (:94), the blast of 35 is observed through ExplosionEvent.Detonate,
     * the stone floor under it is broken and no cobblestone drops. No nuke entity is spawned. The drop check is meaningful only when
     * enough blocks broke (a drop would come with chance 1/35 each), so at least 256 of the 512 floor blocks must be gone; the blast is
     * real and removes terrain around the test.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_cov_crashed_bomb_conventional", timeoutTicks = 200)
    public static void crashed_bomb_conventional(GameTestHelper helper) {
        listen();
        guard(() -> {
            ServerLevel level = helper.getLevel();
            stoneFloor(helper, 1);
            stoneFloor(helper, 2);
            BlockPos rel = new BlockPos(8, 3, 8);
            setBomb(helper, rel, DudType.CONVENTIONAL);
            BlockPos abs = helper.absolutePos(rel);
            AABB wide = new AABB(abs).inflate(64);
            for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, wide)) if(e.getItem().is(Items.COBBLESTONE)) e.discard();
            BLASTS.clear();

            IBomb.BombReturnCode code = ((IBomb) NtmBlocks.CRASHED_BOMB.get()).explode(level, abs);
            check(code == IBomb.BombReturnCode.DETONATED, "explode returned " + code);
            check(level.getBlockState(abs).isAir(), "the bomb block is " + level.getBlockState(abs) + " after explode (BlockCrashedBomb.java:94)");
            List<Float> blasts = blastsAt(Vec3.atCenterOf(abs));
            check(blasts.equals(List.of(35.0F)), "the conventional bomb blasted " + blasts + " (all " + BLASTS + "), original one of 35 (BlockCrashedBomb.java:105)");
            int gone = 0;
            for(int x = 0; x < 16; x++) for(int z = 0; z < 16; z++) for(int y = 1; y <= 2; y++) if(helper.getBlockState(new BlockPos(x, y, z)).isAir()) gone++;
            check(gone >= 256, "only " + gone + " of 512 floor blocks broke, the no-drop check is too weak");
            int cobble = 0;
            for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, wide)) if(e.getItem().is(Items.COBBLESTONE)) cobble += e.getItem().getCount();
            check(cobble == 0, cobble + " cobblestone dropped from the 35 blast, original setNoDrop (BlockCrashedBomb.java:107)");
            check(level.getEntitiesOfClass(NukeExplosionMK5.class, wide).isEmpty() && level.getEntitiesOfClass(NukeExplosionBalefire.class, wide).isEmpty(), "the conventional bomb spawned a nuke entity");
            LOGGER.info("{} crashed_bomb_conventional: {} of 512 floor blocks broke, no cobblestone dropped", TAG, gone);
        }).run();
        passed("crashed_bomb_conventional").run();
        helper.succeed();
    }
}
