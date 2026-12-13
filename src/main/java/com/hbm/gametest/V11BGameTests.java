package com.hbm.gametest;

import api.hbm.entity.RadarEntry;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.blockentity.machine.MachineBlastFurnaceBlockEntity;
import com.hbm.blockentity.machine.MachineCombustionEngineBlockEntity;
import com.hbm.blockentity.machine.MachineDieselBlockEntity;
import com.hbm.blockentity.machine.MachineFurnaceCombinationBlockEntity;
import com.hbm.blockentity.machine.MachineRadarBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterFireboxBlockEntity;
import com.hbm.blockentity.machine.storage.BarrelBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.gas.GasRadonTombBlock;
import com.hbm.blocks.generic.FalloutBlock;
import com.hbm.config.NtmConfig;
import com.hbm.entity.NtmEntityTypes;
import com.hbm.entity.missile.MissileBase;
import com.hbm.entity.projectile.BulletBeamBase;
import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.BoltItem;
import com.hbm.items.NtmItems;
import com.hbm.items.machine.PistonSetItem;
import com.hbm.items.weapon.sedna.BulletConfig;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.main.NuclearTechMod;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1B (migration/1.1/B.md sections 1, 2 and 6): one test per small fix that follows the original. Every test has its own
 * batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per test as file:line. Where the batch decided a case the original's 1.7.10 engine
 * does not settle (blue and frosted ice for fallout, which non-living entities a molten meteor spares, which 1.21.1 plants tomb gas clears), the
 * expectation is marked batch decision.
 * <p>
 * Real classes and state: the registered blocks and items, placed blocks and block entities ticked by the level, the blocks' own entry points
 * (stepOn, tick, neighborChanged, canPlaceBlockAt, getSignal), NeoForge FakePlayers, one with a capturing packet listener that is put into the
 * server's player list for the length of one step so level events reach it, a radar subclass that keeps its contacts (the real scan runs only
 * above y 55), the pollution handler's per-chunk values read and reset in place, and the common config values read.
 * Not evidence: anything only the client draws or plays (the fertilizer's particles and the absent sound, the asbestos gas particles, which are
 * client-only animateTick code and have no test here), the original's 1.7.10 engine itself, and real players.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11BGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11b]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    private static class TestPlayer extends FakePlayer {
        TestPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
        }

        @Override public void displayClientMessage(Component component, boolean actionBar) { }
        @Override public void sendSystemMessage(Component component) { }
    }

    /** Collects the packets the server sends to this player instead of dropping them like FakePlayer's own handler (as Goal33EGameTests). */
    private static final class PacketSink extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent = new ArrayList<>();

        PacketSink(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override public void send(Packet<?> packet) { this.sent.add(packet); }
        @Override public void send(Packet<?> packet, @Nullable PacketSendListener listener) { this.sent.add(packet); }
    }

    /** The server's own player list behind PlayerList.getPlayers' unmodifiable view, which PlayerList.broadcast walks (as Goal32UGameTests reads a private field). */
    @SuppressWarnings("unchecked")
    private static List<ServerPlayer> playerList(ServerLevel level) {
        try {
            Field f = PlayerList.class.getDeclaredField("players");
            f.setAccessible(true);
            return (List<ServerPlayer>) f.get(level.getServer().getPlayerList());
        } catch(ReflectiveOperationException e) {
            throw new GameTestAssertException("PlayerList.players is not readable: " + e);
        }
    }

    private static String name(BlockState state) {
        return state.getBlock().getDescriptionId() + state.getValues();
    }

    // ---------------------------------------------------------------- GD-02 rangefinder

    /**
     * ItemRangefinder.java:29: func_147447_a(start, end, false, true, false), the second true ignoring blocks without a collision box, so short grass,
     * a torch and a flower in the line of sight do not stop the reading; the hit is still the stone 10.5 blocks away (Goal33EGameTests.rangefinder).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_rangefinder", timeoutTicks = 100)
    public static void rangefinder_ignores_no_collision(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            helper.setBlock(new BlockPos(12, 3, 8), Blocks.STONE);
            helper.setBlock(new BlockPos(4, 2, 8), Blocks.DIRT);
            helper.setBlock(new BlockPos(4, 3, 8), Blocks.SHORT_GRASS);
            helper.setBlock(new BlockPos(6, 2, 8), Blocks.STONE);
            helper.setBlock(new BlockPos(6, 3, 8), Blocks.TORCH);
            helper.setBlock(new BlockPos(8, 2, 8), Blocks.DIRT);
            helper.setBlock(new BlockPos(8, 3, 8), Blocks.POPPY);
            for(int x : new int[] { 4, 6, 8 }) {
                BlockState s = helper.getBlockState(new BlockPos(x, 3, 8));
                check(!s.isAir() && s.getCollisionShape(level, helper.absolutePos(new BlockPos(x, 3, 8))).isEmpty() && !s.getShape(level, helper.absolutePos(new BlockPos(x, 3, 8))).isEmpty(),
                        "precondition: " + name(s) + " is not an outlined block without a collision box");
            }
            TestPlayer p = new TestPlayer(level, "v11b-range");
            PacketSink sink = new PacketSink(p);
            Vec3 a = helper.absoluteVec(new Vec3(1.5, 2, 8.5));
            p.moveTo(a.x, a.y, a.z, -90F, 0F);
            ItemStack finder = new ItemStack(NtmItems.RANGEFINDER.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, finder);
            finder.use(level, p, InteractionHand.MAIN_HAND);
            List<String> got = new ArrayList<>();
            for(Packet<?> packet : sink.sent) {
                if(packet instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof com.hbm.network.toclient.InformPlayer i) got.add(i.component().getString());
            }
            check(got.size() == 1 && got.get(0).equals("10.5m"), "the rangefinder read " + got + " through grass, a torch and a poppy, expected [10.5m] (ItemRangefinder.java:29)");
        }).run();
        passed("rangefinder_ignores_no_collision").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- GD-03 fertilizer

    /**
     * ItemFertilizer.java:34: each fertilized cell gets playAuxSFX(2005), the green particles without a sound. 1.21.1's 1505 plays the bone meal
     * sound on the client (LevelRenderer.java:3138-3141), 2011 only spawns HAPPY_VILLAGER in the block (:3280-3281); the event goes to nearby players
     * as a ClientboundLevelEventPacket, which is what the server decides. Whether the client draws particles or plays a sound is not evidence here.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_fertilizer", timeoutTicks = 100)
    public static void fertilizer_level_event(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos crop = new BlockPos(8, 2, 8);
            helper.setBlock(crop.below(), Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT);
            BlockPos abs = helper.absolutePos(crop);
            TestPlayer p = new TestPlayer(level, "v11b-fertilizer");
            PacketSink sink = new PacketSink(p);
            Vec3 at = helper.absoluteVec(new Vec3(8.5, 4, 5.5));
            p.moveTo(at.x, at.y, at.z, 0F, 0F);
            ItemStack stack = new ItemStack(NtmItems.POWDER_FERTILIZER.get(), 4);
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            List<ServerPlayer> players = playerList(level);
            players.add(p);
            try {
                stack.getItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
            } finally {
                players.remove(p);
            }
            check(helper.getBlockState(crop).getValue(CropBlock.AGE) > 0, "the fertilized wheat did not grow: " + helper.getBlockState(crop));
            List<String> events = new ArrayList<>();
            for(Packet<?> packet : sink.sent) {
                if(packet instanceof ClientboundLevelEventPacket e) events.add(e.getType() + "@" + e.getPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString() + "/" + e.getData());
            }
            String want = LevelEvent.PARTICLES_BEE_GROWTH + "@" + crop.toShortString() + "/15";
            check(events.size() == 1 && events.get(0).equals(want), "the fertilizer sent level events " + events + ", expected only " + want + " (2011, particles without the 1505 bone meal sound)");
        }).run();
        passed("fertilizer_level_event").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- GD-05 molten meteor

    /**
     * BlockOre.java:172-173: setFire(5) from onEntityWalking, which 1.7.10 only called for entities that trigger walking (a sneaking player did
     * not). Batch decision: no non-living entity burns (dropped item, XP orb, arrow), as none triggered walking in 1.7.10; a pig and a standing
     * player burn for 5 seconds (100 ticks), a sneaking player does not.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_molten_meteor", timeoutTicks = 100)
    public static void molten_meteor_spares_items(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(8, 1, 8);
            helper.setBlock(rel, NtmBlocks.BLOCK_METEOR_MOLTEN.get());
            BlockPos abs = helper.absolutePos(rel);
            BlockState state = helper.getBlockState(rel);
            Vec3 top = helper.absoluteVec(new Vec3(8.5, 2, 8.5));
            Map<String, Entity> spared = new LinkedHashMap<>();
            spared.put("item", new ItemEntity(level, top.x, top.y, top.z, new ItemStack(NtmItems.POWDER_FERTILIZER.get())));
            spared.put("xp orb", new ExperienceOrb(level, top.x, top.y, top.z, 5));
            Arrow arrow = new Arrow(EntityType.ARROW, level);
            arrow.setPos(top);
            spared.put("arrow", arrow);
            TestPlayer sneaking = new TestPlayer(level, "v11b-sneak");
            sneaking.moveTo(top.x, top.y, top.z);
            sneaking.setShiftKeyDown(true);
            spared.put("sneaking player", sneaking);
            for(Map.Entry<String, Entity> e : spared.entrySet()) {
                state.getBlock().stepOn(level, abs, state, e.getValue());
                check(e.getValue().getRemainingFireTicks() <= 0, "a " + e.getKey() + " on the molten meteor burns for " + e.getValue().getRemainingFireTicks() + " ticks");
            }
            Entity pig = EntityType.PIG.create(level);
            pig.setPos(top);
            TestPlayer standing = new TestPlayer(level, "v11b-stand");
            standing.moveTo(top.x, top.y, top.z);
            for(Entity e : List.of(pig, standing)) {
                state.getBlock().stepOn(level, abs, state, e);
                check(e.getRemainingFireTicks() == 100, e.getType().getDescriptionId() + " on the molten meteor burns for " + e.getRemainingFireTicks() + " ticks, expected 100 (setFire(5), BlockOre.java:173)");
            }
        }).run();
        passed("molten_meteor_spares_items").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- GD-15 combination furnace

    /**
     * TileEntityFurnaceCombination.java:184-190: diff = source - heat; ceil(diff * 0.25) leaves the source in full (:186), and only the furnace is
     * capped at maxHeat 100,000 (:188-189). A firebox with 200,000 TU under a furnace at 99,000: 25,250 leave the firebox, the furnace stops at
     * 100,000. Below the cap: 20,000 under 0 gives 5,000 to each side's account.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_combination_furnace", timeoutTicks = 100)
    public static void combination_furnace_pulls_heat(GameTestHelper helper) {
        guard(() -> {
            SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), Direction.NORTH);
            HeaterFireboxBlockEntity firebox = SmokeTestSupport.blockEntity(helper, new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
            BlockPos abs = helper.absolutePos(new BlockPos(8, 2, 8));
            MachineFurnaceCombinationBlockEntity furnace = new MachineFurnaceCombinationBlockEntity(abs, NtmBlocks.FURNACE_COMBINATION.get().defaultBlockState());
            furnace.setLevel(helper.getLevel());

            firebox.heatEnergy = 200_000;
            furnace.heat = 99_000;
            furnace.updateEntity();
            check(furnace.heat == 100_000 && firebox.heatEnergy == 174_750, "near the cap: furnace " + furnace.heat + ", firebox " + firebox.heatEnergy
                    + ", expected 100000 and 200000 - ceil(101000 * 0.25) = 174750 (TileEntityFurnaceCombination.java:186-189)");

            firebox.heatEnergy = 20_000;
            furnace.heat = 0;
            furnace.updateEntity();
            check(furnace.heat == 5_000 && firebox.heatEnergy == 15_000, "below the cap: furnace " + furnace.heat + ", firebox " + firebox.heatEnergy + ", expected 5000 and 15000");
        }).run();
        passed("combination_furnace_pulls_heat").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- GD-16 diesel generator and combustion engine pollution

    /**
     * TileEntityMachineDiesel.java:270-272 pollute(fuel, BURN, 5F) and TileEntityMachineCombustionEngine.java:101-103 pollute(fuel, BURN, toBurn * 0.5F)
     * when the world time is a multiple of 5; TileEntityMachinePolluting.java:38-62 puts ceil(value * amount * 100) mB into the smoke tank and, once
     * that is full, releases the same overflow / 100 into the world. NEO emits that steady-state overflow directly. DIESEL burns with P_FUEL, SOOT
     * SOOT_REFINED_OIL = 1/25 * 0.025 = 0.001 (Fluids.java:228, :241, :281): the diesel gives ceil(0.5000001) / 100 = 0.01 soot, the combustion
     * engine with a desh piston at setting 10 burns 20 tenths for amount 10 and gives ceil(1.0000001) / 100 = 0.02 (float arithmetic as in the
     * original); POISON and HEAVYMETAL stay 0. Over five consecutive ticks exactly one pollutes. The handler multiplies by pollutionMult.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_engine_pollution", timeoutTicks = 100)
    public static void engines_pollute(GameTestHelper helper) {
        BlockPos dieselRel = new BlockPos(3, 1, 3);
        helper.setBlock(dieselRel, NtmBlocks.MACHINE_DIESEL.get());
        MachineDieselBlockEntity diesel = SmokeTestSupport.blockEntity(helper, dieselRel, MachineDieselBlockEntity.class);
        SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_COMBUSTION_ENGINE.get(), new BlockPos(10, 1, 10), Direction.NORTH);
        MachineCombustionEngineBlockEntity engine = SmokeTestSupport.blockEntity(helper, new BlockPos(10, 1, 10), MachineCombustionEngineBlockEntity.class);
        int[] due = { 0 };
        Runnable step = guard(() -> {
            ServerLevel level = helper.getLevel();
            check(NtmConfig.COMMON.ENABLE_POLLUTION.get(), "pollution is disabled in the config");
            double mult = NtmConfig.COMMON.POLLUTION_MULT.get();
            boolean pollutes = level.getGameTime() % 5 == 0;
            if(pollutes) due[0]++;

            BlockPos dAbs = diesel.getBlockPos();
            for(PollutionType t : PollutionType.values()) PollutionHandler.setPollution(level, dAbs, t, 0F);
            diesel.tank.setTankType(Fluids.DIESEL);
            diesel.tank.setFill(100);
            diesel.isOn = true;
            diesel.updateEntity();
            diesel.isOn = false;
            check(diesel.tank.getFill() == 99, "the diesel generator did not burn: fill " + diesel.tank.getFill());
            checkPollution(level, dAbs, "diesel generator", pollutes ? (float) (0.01F * mult) : 0F);

            BlockPos eAbs = engine.getBlockPos();
            for(PollutionType t : PollutionType.values()) PollutionHandler.setPollution(level, eAbs, t, 0F);
            engine.setItem(MachineCombustionEngineBlockEntity.SLOT_PISTON, MetaHelper.newStack(NtmItems.PISTON_SET.get(), PistonSetItem.Type.DESH));
            engine.tank.setTankType(Fluids.DIESEL);
            engine.tank.setFill(1_000);
            engine.tenth = 0;
            engine.setting = 10;
            engine.isOn = true;
            engine.updateEntity();
            engine.isOn = false;
            check(engine.tank.getFill() == 998, "the combustion engine did not burn 20 tenths: fill " + engine.tank.getFill());
            checkPollution(level, eAbs, "combustion engine", pollutes ? (float) (0.02F * mult) : 0F);
        });
        helper.startSequence()
                .thenExecuteAfter(1, step).thenExecuteAfter(1, step).thenExecuteAfter(1, step).thenExecuteAfter(1, step).thenExecuteAfter(1, step)
                .thenExecute(guard(() -> check(due[0] == 1, due[0] + " of five consecutive ticks were multiples of 5")))
                .thenExecute(passed("engines_pollute"))
                .thenSucceed();
    }

    private static void checkPollution(ServerLevel level, BlockPos abs, String machine, float soot) {
        for(PollutionType t : PollutionType.values()) {
            float want = t == PollutionType.SOOT ? soot : 0F;
            float got = PollutionHandler.getPollution(level, abs, t);
            check(Math.abs(got - want) < 1e-6F, machine + " at world time " + level.getGameTime() + " left " + got + " " + t + ", expected " + want);
        }
    }

    // ---------------------------------------------------------------- GD-27 fallout placement

    /**
     * BlockFallout.java:42-50: not on ice or packed ice (:45), always on leaves (:46), otherwise on an opaque block that blocks movement (:49); the
     * full fallout below (:47) is unreachable in the original, NEO refuses fallout under fallout. Batch decision: blue and frosted ice (vanilla's
     * ice tag) refuse it as well. NEO keeps refusing a cell with fluid.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_fallout_placement", timeoutTicks = 100)
    public static void fallout_placement(GameTestHelper helper) {
        guard(() -> {
            Map<BlockState, Boolean> cases = new LinkedHashMap<>();
            cases.put(Blocks.ICE.defaultBlockState(), false);
            cases.put(Blocks.PACKED_ICE.defaultBlockState(), false);
            cases.put(Blocks.BLUE_ICE.defaultBlockState(), false);
            cases.put(Blocks.FROSTED_ICE.defaultBlockState(), false);
            cases.put(Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), true);
            cases.put(Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), true);
            cases.put(Blocks.STONE.defaultBlockState(), true);
            cases.put(Blocks.DIRT.defaultBlockState(), true);
            cases.put(Blocks.GLASS.defaultBlockState(), false);
            cases.put(NtmBlocks.FALLOUT.get().defaultBlockState(), false);
            cases.put(Blocks.AIR.defaultBlockState(), false);
            int x = 1;
            for(Map.Entry<BlockState, Boolean> c : cases.entrySet()) {
                BlockPos below = new BlockPos(x, 1, 2);
                helper.setBlock(below, c.getKey());
                boolean can = FalloutBlock.canPlaceBlockAt(helper.getLevel(), helper.absolutePos(below.above()));
                check(can == c.getValue(), "fallout on " + name(c.getKey()) + ": " + can + ", expected " + c.getValue() + " (BlockFallout.java:42-50)");
                boolean survives = NtmBlocks.FALLOUT.get().defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(below.above()));
                check(survives == c.getValue(), "fallout survival on " + name(c.getKey()) + ": " + survives);
                x++;
            }
            helper.setBlock(new BlockPos(14, 1, 6), Blocks.STONE);
            helper.setBlock(new BlockPos(14, 2, 6), Blocks.WATER);
            check(!FalloutBlock.canPlaceBlockAt(helper.getLevel(), helper.absolutePos(new BlockPos(14, 2, 6))), "fallout placeable in water");
        }).run();
        passed("fallout_placement").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- GD-28 tomb gas

    /** A random source for one call of the gas's tick: the 1/10 block check always runs, the 1/600 vanish never does. */
    private static final class TombRandom extends LegacyRandomSource {
        TombRandom() { super(11L); }

        @Override
        public int nextInt(int bound) {
            if(bound == 10) return 0;
            if(bound == 600) return 1;
            return super.nextInt(bound);
        }
    }

    /**
     * BlockGasRadonTomb.java:95-96: the block below is cleared when its material is grass, leaves, plants or vine and it is not a normal cube; 1.7.10's
     * leaves are not normal cubes, its ladders (circuits), water, snow and scaffolding-like blocks are none of the four. Batch decision for 1.21.1:
     * leaves, bushes (grass, fern, flowers, saplings, crops) and vines are cleared; a ladder, scaffolding, water, a snow layer and stone stay; a grass
     * block turns into dirt or dead grass (:88-93) instead of being cleared.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_tomb_gas", timeoutTicks = 100)
    public static void tomb_gas_clears_plants(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            GasRadonTombBlock gas = (GasRadonTombBlock) NtmBlocks.GAS_RADON_TOMB.get();
            Map<String, Boolean> results = new LinkedHashMap<>();
            int[] x = { 1 };
            // support, the block the gas sits on, and whether the gas clears it
            record Case(BlockState support, BlockState below, boolean cleared) { }
            List<Case> cases = List.of(
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), true),
                    new Case(Blocks.DIRT.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), true),
                    new Case(Blocks.DIRT.defaultBlockState(), Blocks.FERN.defaultBlockState(), true),
                    new Case(Blocks.DIRT.defaultBlockState(), Blocks.POPPY.defaultBlockState(), true),
                    new Case(Blocks.DIRT.defaultBlockState(), Blocks.OAK_SAPLING.defaultBlockState(), true),
                    new Case(Blocks.FARMLAND.defaultBlockState(), Blocks.WHEAT.defaultBlockState(), true),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true), true),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), false),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.SCAFFOLDING.defaultBlockState(), false),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.WATER.defaultBlockState(), false),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.SNOW.defaultBlockState(), false),
                    new Case(Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), false));
            for(Case c : cases) {
                BlockPos below = new BlockPos(x[0], 2, 4);
                helper.setBlock(below.north(), Blocks.STONE);
                helper.setBlock(below.below(), c.support());
                helper.setBlock(below, c.below());
                helper.setBlock(below.above(), gas);
                BlockState before = helper.getBlockState(below);
                check(before.is(c.below().getBlock()), "precondition: " + name(c.below()) + " did not stay in place: " + name(before));
                gas.tick(helper.getBlockState(below.above()), level, helper.absolutePos(below.above()), new TombRandom());
                boolean cleared = !helper.getBlockState(below).is(c.below().getBlock());
                check(cleared == c.cleared(), "tomb gas over " + name(c.below()) + ": cleared " + cleared + ", expected " + c.cleared() + " (BlockGasRadonTomb.java:95-96)");
                x[0]++;
            }
            BlockPos grass = new BlockPos(14, 2, 10);
            helper.setBlock(grass, Blocks.GRASS_BLOCK);
            helper.setBlock(grass.above(), gas);
            gas.tick(helper.getBlockState(grass.above()), level, helper.absolutePos(grass.above()), new TombRandom());
            BlockState after = helper.getBlockState(grass);
            check(after.is(Blocks.DIRT) || after.is(NtmBlocks.WASTE_EARTH.get()), "tomb gas over a grass block left " + name(after) + ", expected dirt or waste earth (BlockGasRadonTomb.java:88-93)");
        }).run();
        passed("tomb_gas_clears_plants").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- CL-05 BulletBeamBase

    /** EntityBulletBeamBase.java:123-137 (onUpdate calls super.onUpdate() at :134, then expires): one tick runs without recursing, and past expires it is gone. */
    @GameTest(template = TEMPLATE, batch = "hbm11b_bullet_beam", timeoutTicks = 100)
    public static void bullet_beam_ticks(GameTestHelper helper) {
        guard(() -> {
            BulletConfig config = null;
            for(BulletConfig c : BulletConfig.configs) {
                if(c.onUpdate == null) { config = c; break; }
            }
            check(config != null, "no bullet config without onUpdate");
            BulletBeamBase beam = new BulletBeamBase(helper.getLevel(), config, 1F);
            beam.setPos(helper.absoluteVec(new Vec3(8.5, 3, 8.5)));
            beam.tick();
            check(!beam.isRemoved(), "a fresh beam was removed by its first tick");
            beam.tickCount = config.expires + 1;
            beam.tick();
            check(beam.isRemoved(), "a beam past expires " + config.expires + " was not removed (EntityBulletBeamBase.java:136)");
        }).run();
        passed("bullet_beam_ticks").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- MD-15 blast furnace ports

    private static DirPos[] expectedPorts(BlockPos core, Direction dir) {
        return new DirPos[] {
                new DirPos(core.getX() + 2, core.getY(), core.getZ(), Direction.EAST),
                new DirPos(core.getX() - 2, core.getY(), core.getZ(), Direction.WEST),
                new DirPos(core.getX(), core.getY(), core.getZ() + 2, Direction.SOUTH),
                new DirPos(core.getX(), core.getY(), core.getZ() - 2, Direction.NORTH),
                new DirPos(core.getX() + dir.getStepX() * 2, core.getY() + 3, core.getZ() + dir.getStepZ() * 2, dir),
                new DirPos(core.getX() + dir.getStepX() * 2, core.getY() + 5, core.getZ() + dir.getStepZ() * 2, dir),
                new DirPos(core.getX(), core.getY() + 7, core.getZ(), Direction.UP)
        };
    }

    /**
     * TileEntityMachineBlastFurnace.java:65-80: seven ports, the four sides at the core's height, the front at y+3 and y+5 facing the furnace's
     * direction, and the top at y+6 facing up; setupFluidPorts and updatePortFIFO (:92-93) take hot air in and give flue gas out through each. NEO's
     * DirPos is the cell outside the port (the port is the proxy one step back). For all four facings: the ports are where expected and backed by a
     * fluid proxy, flue gas leaves through each upper port into a barrel there, and a barrel on top feeds hot air down through the top port.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_blast_furnace_ports", timeoutTicks = 200)
    public static void blast_furnace_upper_ports(GameTestHelper helper) {
        BlockPos[] cores = { new BlockPos(3, 1, 3), new BlockPos(12, 1, 3), new BlockPos(3, 1, 12), new BlockPos(12, 1, 12) };
        Direction[] facings = { Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH };
        List<MachineBlastFurnaceBlockEntity> furnaces = new ArrayList<>();
        guard(() -> {
            for(int i = 0; i < 4; i++) {
                SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_BLAST_FURNACE.get(), cores[i], facings[i]);
                MachineBlastFurnaceBlockEntity be = SmokeTestSupport.blockEntity(helper, cores[i], MachineBlastFurnaceBlockEntity.class);
                furnaces.add(be);
                Direction dir = be.getBlockState().getValue(DummyableBlock.FACING);
                DirPos[] want = expectedPorts(be.getBlockPos(), dir);
                DirPos[] got = be.getConPos();
                check(got.length == 7, "furnace facing " + dir + " has " + got.length + " ports, expected 7");
                for(int k = 0; k < 7; k++) {
                    check(got[k].makeCompat().equals(want[k].makeCompat()) && got[k].getDir() == want[k].getDir(), "furnace facing " + dir + " port " + k + " is " + got[k].makeCompat() + " " + got[k].getDir() + ", expected " + want[k].makeCompat() + " " + want[k].getDir());
                    BlockPos port = got[k].makeCompat().relative(got[k].getDir().getOpposite());
                    check(helper.getLevel().getBlockEntity(port) instanceof ProxyComboBlockEntity, "furnace facing " + dir + ": no proxy behind port " + k + " at " + port);
                }
            }
        }).run();

        var seq = helper.startSequence();
        for(int k = 4; k < 7; k++) {
            int port = k;
            seq.thenExecute(guard(() -> {
                for(MachineBlastFurnaceBlockEntity be : furnaces) {
                    BlockPos at = be.getConPos()[port].makeCompat();
                    helper.getLevel().setBlockAndUpdate(at, NtmBlocks.BARREL_STEEL.get().defaultBlockState());
                    BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getLevel().getBlockEntity(at);
                    barrel.mode = 0;
                    barrel.tank.setTankType(Fluids.FLUE);
                    be.tanks[1].setTankType(Fluids.FLUE);
                    be.tanks[1].setFill(500);
                }
            }));
            seq.thenWaitUntil(() -> {
                for(MachineBlastFurnaceBlockEntity be : furnaces) {
                    BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getLevel().getBlockEntity(be.getConPos()[port].makeCompat());
                    check(barrel != null && barrel.tank.getFill() > 0, "no flue gas left furnace facing " + be.getBlockState().getValue(DummyableBlock.FACING) + " through port " + port);
                }
            });
            seq.thenExecute(guard(() -> {
                for(MachineBlastFurnaceBlockEntity be : furnaces) {
                    BlockPos at = be.getConPos()[port].makeCompat();
                    BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getLevel().getBlockEntity(at);
                    check(barrel.tank.getFill() + be.tanks[1].getFill() == 500, "flue gas through port " + port + ": barrel " + barrel.tank.getFill() + " + furnace " + be.tanks[1].getFill() + " != 500");
                    be.tanks[1].setFill(0);
                    helper.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                }
            }));
        }
        seq.thenExecute(guard(() -> {
            for(MachineBlastFurnaceBlockEntity be : furnaces) {
                BlockPos at = be.getConPos()[6].makeCompat();
                helper.getLevel().setBlockAndUpdate(at, NtmBlocks.BARREL_STEEL.get().defaultBlockState());
                BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getLevel().getBlockEntity(at);
                barrel.mode = 2;
                barrel.tank.setTankType(Fluids.AIRBLAST);
                barrel.tank.setFill(1_000);
                be.tanks[0].setFill(0);
            }
        }));
        seq.thenWaitUntil(() -> {
            for(MachineBlastFurnaceBlockEntity be : furnaces) {
                check(be.tanks[0].getTankType() == Fluids.AIRBLAST && be.tanks[0].getFill() > 0, "no hot air reached furnace facing " + be.getBlockState().getValue(DummyableBlock.FACING) + " through the top port");
            }
        });
        seq.thenExecute(passed("blast_furnace_upper_ports")).thenSucceed();
    }

    // ---------------------------------------------------------------- MD-53 small radar redstone

    /** The small radar with its contacts held: the scan that refills them runs only above y 55 (radarAltitude), out of a test structure's reach. */
    private static final class HeldRadar extends MachineRadarBlockEntity {
        HeldRadar(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        protected void allocateTargets() { }
    }

    /**
     * MachineRadar.java:62-76: a power source whose weak and strong output on every face is the radar's getRedPower; TileEntityMachineRadarNT.java:
     * 163-166 tells the six neighbours (TilePortShapes.around, :262) when it changes, and TileEntityMachineBase.java:184-203 also the block behind a
     * conductor. A proximity contact at the radar gives 15 (getRedPower). Redstone dust on top, underneath and beside it and the dust behind a stone
     * block go to 15 and back to 0, and a lamp beside it lights.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_radar_redstone", timeoutTicks = 100)
    public static void radar_small_redstone(GameTestHelper helper) {
        BlockPos radarRel = new BlockPos(8, 3, 8);
        BlockPos above = radarRel.above(), below = radarRel.below(), east = radarRel.east(), lamp = radarRel.west(), behind = radarRel.north(2);
        helper.setBlock(below.below(), Blocks.STONE);
        helper.setBlock(east.below(), Blocks.STONE);
        helper.setBlock(behind.below(), Blocks.STONE);
        helper.setBlock(radarRel.north(), Blocks.STONE);
        helper.setBlock(radarRel, NtmBlocks.MACHINE_RADAR.get());
        BlockPos radarAbs = helper.absolutePos(radarRel);
        HeldRadar radar = new HeldRadar(radarAbs, helper.getBlockState(radarRel));
        helper.getLevel().setBlockEntity(radar);
        for(BlockPos w : List.of(above, below, east, behind)) helper.setBlock(w, Blocks.REDSTONE_WIRE);
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        List<BlockPos> wires = List.of(above, below, east, behind);
        helper.startSequence()
                .thenExecuteAfter(3, guard(() -> {
                    check(helper.getLevel().getBlockEntity(radarAbs) == radar, "the held radar is not the block entity at the radar");
                    check(radar.getRedPower() == 0, "red power without contacts is " + radar.getRedPower());
                    for(BlockPos w : wires) check(helper.getBlockState(w).getValue(RedStoneWireBlock.POWER) == 0, "dust at " + w.toShortString() + " is powered before any contact");
                    check(!helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp is lit before any contact");
                    radar.redMode = true;
                    radar.entries.add(new RadarEntry(Component.literal("v11b"), 1, radarAbs, helper.getLevel().dimension(), 0, true));
                    check(radar.getRedPower() == 15, "red power with a contact at the radar is " + radar.getRedPower() + ", expected 15");
                }))
                .thenExecuteAfter(2, guard(() -> {
                    for(BlockPos w : wires) {
                        int power = helper.getBlockState(w).getValue(RedStoneWireBlock.POWER);
                        check(power == 15, "dust at " + w.toShortString() + " has power " + power + " while the radar gives 15 (MachineRadar.java:68-76, TileEntityMachineRadarNT.java:163-166)");
                    }
                    check(helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp beside the radar is not lit");
                    radar.entries.clear();
                }))
                .thenExecuteAfter(2, guard(() -> {
                    for(BlockPos w : wires) {
                        int power = helper.getBlockState(w).getValue(RedStoneWireBlock.POWER);
                        check(power == 0, "dust at " + w.toShortString() + " kept power " + power + " after the radar went to 0");
                    }
                }))
                .thenExecute(passed("radar_small_redstone"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- MD-57 oil deposit swap

    /**
     * BlockOre.java:190-196: when a neighbour of ore_oil changes and the block below is ore_oil_empty, it becomes ore_oil_empty and the block below
     * ore_oil (both with block updates, so the oil keeps sinking). Only ore_oil does this (the other BlockOre blocks' swap is GD-42, kept as is);
     * strength 5 and resistance 6 are unchanged.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_oil_swap", timeoutTicks = 100)
    public static void oil_deposit_sinks(GameTestHelper helper) {
        guard(() -> {
            Block oil = NtmBlocks.ORE_OIL.get(), empty = NtmBlocks.ORE_OIL_EMPTY.get();
            check(oil.defaultBlockState().getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == 5F && oil.getExplosionResistance() == 6F,
                    "ore_oil strength " + oil.defaultBlockState().getDestroySpeed(helper.getLevel(), BlockPos.ZERO) + " / " + oil.getExplosionResistance() + ", expected 5 / 6");
            helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
            helper.setBlock(new BlockPos(4, 2, 4), empty);
            // the upper ore first: placing the lower one then updates only an ore that already has ore below it
            helper.setBlock(new BlockPos(4, 4, 4), oil);
            helper.setBlock(new BlockPos(4, 3, 4), oil);
            check(helper.getBlockState(new BlockPos(4, 2, 4)).is(empty) && helper.getBlockState(new BlockPos(4, 3, 4)).is(oil) && helper.getBlockState(new BlockPos(4, 4, 4)).is(oil),
                    "precondition: placing the column already moved the oil: " + name(helper.getBlockState(new BlockPos(4, 3, 4))));
            helper.setBlock(new BlockPos(5, 3, 4), Blocks.STONE);
            check(helper.getBlockState(new BlockPos(4, 2, 4)).is(oil) && helper.getBlockState(new BlockPos(4, 3, 4)).is(oil) && helper.getBlockState(new BlockPos(4, 4, 4)).is(empty),
                    "after a neighbour update the column is " + helper.getBlockState(new BlockPos(4, 2, 4)).getBlock() + " / " + helper.getBlockState(new BlockPos(4, 3, 4)).getBlock() + " / "
                            + helper.getBlockState(new BlockPos(4, 4, 4)).getBlock() + " (bottom up), expected ore_oil / ore_oil / ore_oil_empty (BlockOre.java:190-196)");

            // ore_oil_empty and other ores over an empty deposit stay where they are
            helper.setBlock(new BlockPos(8, 1, 4), empty);
            helper.setBlock(new BlockPos(8, 2, 4), empty);
            helper.setBlock(new BlockPos(10, 1, 4), empty);
            helper.setBlock(new BlockPos(10, 2, 4), NtmBlocks.ORE_URANIUM.get());
            helper.setBlock(new BlockPos(9, 2, 4), Blocks.STONE);
            check(helper.getBlockState(new BlockPos(8, 2, 4)).is(empty) && helper.getBlockState(new BlockPos(10, 2, 4)).is(NtmBlocks.ORE_URANIUM.get()) && helper.getBlockState(new BlockPos(10, 1, 4)).is(empty),
                    "a block that is not ore_oil swapped with the empty deposit below it");
        }).run();
        passed("oil_deposit_sinks").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- section 6 missile debris

    private record Debris(Item item, int count, int meta) { }

    private static Debris d(ItemLike item, int count) { return new Debris(item.asItem(), count, 0); }

    private static String show(ItemStack s) {
        return s == null ? "none" : s.getCount() + " x " + BuiltInRegistries.ITEM.getKey(s.getItem()) + (s.getItem() instanceof com.hbm.items.IMetaItem ? " meta " + MetaHelper.getMeta(s) : "");
    }

    private static void checkMissile(ServerLevel level, EntityType<? extends MissileBase> type, @Nullable List<Debris> common, @Nullable Debris rare, String source) {
        MissileBase missile = type.create(level);
        check(missile != null, "no " + EntityType.getKey(type));
        String name = EntityType.getKey(type).getPath();
        List<ItemStack> got = missile.getDebris();
        if(common == null) {
            check(got == null, name + " debris " + got + ", expected none (" + source + ")");
        } else {
            List<String> have = new ArrayList<>(), want = new ArrayList<>();
            if(got != null) for(ItemStack g : got) have.add(show(g));
            for(Debris w : common) want.add(show(w.meta() == 0 && !(w.item() instanceof com.hbm.items.IMetaItem) ? new ItemStack(w.item(), w.count()) : MetaHelper.newStack(w.item(), w.count(), w.meta())));
            check(have.equals(want), name + " debris " + have + ", expected " + want + " (" + source + ")");
        }
        ItemStack r = missile.getDebrisRareDrop();
        String wantRare = rare == null ? "none" : show(rare.meta() == 0 && !(rare.item() instanceof com.hbm.items.IMetaItem) ? new ItemStack(rare.item(), rare.count()) : MetaHelper.newStack(rare.item(), rare.count(), rare.meta()));
        check(show(r).equals(wantRare), name + " rare debris " + show(r) + ", expected " + wantRare + " (" + source + ")");
        missile.discard();
    }

    /**
     * The debris tables of the original at 9889c8e8f (getDebris, getDebrisRareDrop; dropped when a missile is shot down, the rare one time in ten:
     * EntityMissileBaseNT.java:271, ExplosionLarge.java:134-163), item, count and subtype per row; the tier-0 EMP missile's rare drop is one
     * emp_bomb (EntityMissileTier0.java:153, the same line at a6d198175). The original's wire_fine and shell aluminium subtypes and powder_ash MISC are NEO's own items (MaterialEntries.java
     * :369-370, NtmItems POWDER_ASH_MISC); bolt keeps its subtype (BoltItem STEEL).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_missile_debris", timeoutTicks = 100)
    public static void missile_debris_tables(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            List<Debris> t0 = List.of(d(NtmItems.WIRE_ALUMINIUM.get(), 4), d(NtmItems.PLATE_TITANIUM.get(), 4), d(NtmItems.SHELL_ALUMINIUM.get(), 2), d(NtmItems.DUCTTAPE.get(), 1));
            String s0 = "EntityMissileTier0.java:36-39";
            checkMissile(level, NtmEntityTypes.MISSILE_MICRO.get(), t0, new Debris(NtmItems.AMMO_STANDARD.get(), 1, GunFactory.Ammo.NUKE_HIGH.ordinal()), s0 + ", :86");
            checkMissile(level, NtmEntityTypes.MISSILE_SCHRABIDIUM.get(), t0, null, s0 + ", :104");
            checkMissile(level, NtmEntityTypes.MISSILE_BHOLE.get(), t0, d(NtmItems.BLACK_HOLE.get(), 1), s0 + ", :119");
            checkMissile(level, NtmEntityTypes.MISSILE_TAINT.get(), t0, d(NtmItems.POWDER_SPARK_MIX.get(), 1), s0 + ", :138");
            checkMissile(level, NtmEntityTypes.MISSILE_EMP.get(), t0, d(NtmBlocks.EMP_BOMB.get(), 1), s0 + ", :153");

            List<Debris> t1 = List.of(d(NtmItems.PLATE_TITANIUM.get(), 4), d(NtmItems.THRUSTER_SMALL.get(), 1));
            String s1 = "EntityMissileTier1.java:24-25";
            checkMissile(level, NtmEntityTypes.MISSILE_GENERIC.get(), t1, d(NtmItems.WARHEAD_GENERIC_SMALL.get(), 1), s1 + ", :38");
            checkMissile(level, NtmEntityTypes.MISSILE_DECOY.get(), t1, d(NtmItems.INGOT_STEEL.get(), 1), s1 + ", :46");
            checkMissile(level, NtmEntityTypes.MISSILE_INCENDIARY.get(), t1, d(NtmItems.WARHEAD_INCENDIARY_SMALL.get(), 1), s1 + ", :56");
            checkMissile(level, NtmEntityTypes.MISSILE_CLUSTER.get(), t1, d(NtmItems.WARHEAD_CLUSTER_SMALL.get(), 1), s1 + ", :68");
            checkMissile(level, NtmEntityTypes.MISSILE_BUSTER.get(), t1, d(NtmItems.WARHEAD_BUSTER_SMALL.get(), 1), s1 + ", :81");

            List<Debris> t2 = List.of(d(NtmItems.PLATE_STEEL.get(), 10), d(NtmItems.PLATE_TITANIUM.get(), 6), d(NtmItems.THRUSTER_MEDIUM.get(), 1));
            String s2 = "EntityMissileTier2.java:26-28";
            checkMissile(level, NtmEntityTypes.MISSILE_STRONG.get(), t2, d(NtmItems.WARHEAD_GENERIC_MEDIUM.get(), 1), s2 + ", :47");
            checkMissile(level, NtmEntityTypes.MISSILE_INCENDIARY_STRONG.get(), t2, d(NtmItems.WARHEAD_INCENDIARY_MEDIUM.get(), 1), s2 + ", :59");
            checkMissile(level, NtmEntityTypes.MISSILE_CLUSTER_STRONG.get(), t2, d(NtmItems.WARHEAD_CLUSTER_MEDIUM.get(), 1), s2 + ", :71");
            checkMissile(level, NtmEntityTypes.MISSILE_BUSTER_STRONG.get(), t2, d(NtmItems.WARHEAD_BUSTER_MEDIUM.get(), 1), s2 + ", :84");
            checkMissile(level, NtmEntityTypes.MISSILE_EMP_STRONG.get(), t2, d(NtmItems.WARHEAD_GENERIC_MEDIUM.get(), 1), s2 + ", :98");

            List<Debris> t3 = List.of(d(NtmItems.PLATE_STEEL.get(), 16), d(NtmItems.PLATE_TITANIUM.get(), 10), d(NtmItems.THRUSTER_LARGE.get(), 1));
            String s3 = "EntityMissileTier3.java:28-30";
            checkMissile(level, NtmEntityTypes.MISSILE_BURST.get(), t3, d(NtmItems.WARHEAD_GENERIC_LARGE.get(), 1), s3 + ", :66");
            checkMissile(level, NtmEntityTypes.MISSILE_INFERNO.get(), t3, d(NtmItems.WARHEAD_INCENDIARY_LARGE.get(), 1), s3 + ", :79");
            checkMissile(level, NtmEntityTypes.MISSILE_RAIN.get(), t3, d(NtmItems.WARHEAD_CLUSTER_LARGE.get(), 1), s3 + ", :91");
            checkMissile(level, NtmEntityTypes.MISSILE_DRILL.get(), t3, d(NtmItems.WARHEAD_BUSTER_LARGE.get(), 1), s3 + ", :108");

            List<Debris> t4 = List.of(d(NtmItems.PLATE_TITANIUM.get(), 16), d(NtmItems.PLATE_STEEL.get(), 20), d(NtmItems.PLATE_ALUMINIUM.get(), 12), d(NtmItems.THRUSTER_LARGE.get(), 1));
            String s4 = "EntityMissileTier4.java:28-31";
            checkMissile(level, NtmEntityTypes.MISSILE_NUCLEAR.get(), t4, d(NtmItems.WARHEAD_NUCLEAR.get(), 1), s4 + ", :72");
            checkMissile(level, NtmEntityTypes.MISSILE_NUCLEAR_CLUSTER.get(), t4, d(NtmItems.WARHEAD_MIRV.get(), 1), "EntityMissileTier4.java:85-88, :91");
            checkMissile(level, NtmEntityTypes.MISSILE_VOLCANO.get(), t4, d(NtmItems.WARHEAD_VOLCANO.get(), 1), s4 + ", :103");
            checkMissile(level, NtmEntityTypes.MISSILE_DOOMSDAY.get(), null, null, "EntityMissileTier4.java:114-115");
            checkMissile(level, NtmEntityTypes.MISSILE_DOOMSDAY_RUSTED.get(), null, null, "EntityMissileTier4.java:114-115, inherited");

            checkMissile(level, NtmEntityTypes.MISSILE_STEALTH.get(), List.of(new Debris(NtmItems.BOLT.get(), 4, BoltItem.Type.STEEL.meta)),
                    d(NtmItems.POWDER_ASH_MISC.get(), 1), "EntityMissileStealth.java:24, :32");
            checkMissile(level, NtmEntityTypes.MISSILE_SHUTTLE.get(), List.of(d(NtmItems.PLATE_STEEL.get(), 8), d(NtmItems.THRUSTER_MEDIUM.get(), 2), d(NtmItems.CANISTER_EMPTY.get(), 1), d(Items.GLASS_PANE, 2)),
                    d(NtmItems.MISSILE_GENERIC.get(), 1), "EntityMissileShuttle.java:50-53, :59-61");
        }).run();
        passed("missile_debris_tables").run();
        helper.succeed();
    }

    /**
     * ExplosionLarge.java:141 and :156 at 9889c8e8f: every dropped debris entity and the rare drop get their own copy of the table's stack. An
     * ItemEntity keeps the stack it is given (setItem does not copy) and merging shrinks the origin's stack, so entities sharing one stack would
     * empty each other.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11b_missile_debris_copies", timeoutTicks = 100)
    public static void missile_debris_drops_copies(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(8, 4, 8)));
            ItemStack plates = new ItemStack(NtmItems.PLATE_STEEL.get(), 16), rare = new ItemStack(NtmItems.WARHEAD_GENERIC_SMALL.get());
            // k = nextInt(17) entities per call: 20 calls give fewer than two with probability below 1e-15; the rare drop is 1 in 10, 200 calls
            for(int i = 0; i < 20; i++) com.hbm.explosion.ExplosionLarge.spawnMissileDebris(level, at.x, at.y, at.z, 0, 0, 0, 0, List.of(plates), null);
            for(int i = 0; i < 200; i++) com.hbm.explosion.ExplosionLarge.spawnMissileDebris(level, at.x, at.y, at.z, 0, 0, 0, 0, null, rare);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(16));
            List<ItemStack> seen = new ArrayList<>();
            int plateEntities = 0, rareEntities = 0;
            for(ItemEntity e : drops) {
                ItemStack s = e.getItem();
                check(s != plates && s != rare, "an ItemEntity holds the table's own stack (ExplosionLarge.java:141, :156 copy it)");
                for(ItemStack o : seen) check(o != s, "two ItemEntities share one stack");
                seen.add(s);
                if(s.is(NtmItems.PLATE_STEEL.get())) { plateEntities++; check(s.getCount() == 16, "a debris entity holds " + s.getCount() + " plates, expected 16"); }
                if(s.is(NtmItems.WARHEAD_GENERIC_SMALL.get())) rareEntities++;
                e.discard();
            }
            check(plateEntities >= 2 && rareEntities >= 1, plateEntities + " plate entities and " + rareEntities + " rare drops, expected at least 2 and 1");
            check(plates.getCount() == 16 && rare.getCount() == 1, "the table's stacks changed");
        }).run();
        passed("missile_debris_drops_copies").run();
        helper.succeed();
    }
}
