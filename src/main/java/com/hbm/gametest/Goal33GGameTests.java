package com.hbm.gametest;

import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blockentity.machine.MachinePumpElectricBlockEntity;
import com.hbm.blockentity.machine.MachineRadarBlockEntity;
import com.hbm.blockentity.machine.MachineRadarLargeBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.config.NtmConfig;
import com.hbm.entity.projectile.Meteor;
import com.hbm.handler.ability.IToolAreaAbility;
import com.hbm.handler.ability.IToolHarvestAbility;
import com.hbm.handler.ability.ToolPreset;
import com.hbm.inventory.NtmCreativeTabs;
import com.hbm.items.NtmItems;
import com.hbm.items.tools.ToolAbilityItem;
import com.hbm.lib.ModEffect;
import com.hbm.main.NuclearTechMod;
import com.hbm.world.MeteorStrikeSystem;
import com.hbm.world.MeteoriteStructure;
import com.hbm.world.feature.SandOilBubbleFeature;
import com.hbm.world.feature.SandOilBubbleFeature.BiomeAt;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for Goal33G, section 2 (the small fixes never seen in game) and section 4 (the 2026-11-24 small fixes): one test per fix,
 * each with its own batch, same template and conventions as {@link Goal33EGameTests}.
 * <p>
 * Expected values come from the ORIGINAL (Hbm-s-Nuclear-Tech-GIT), cited per test as file:line. The two radar fixes (the region-header cache and the
 * per-tick chunk memo) repair NEO-only mechanisms; their expectation is the original's rule that a loaded chunk is written unconditionally and the
 * map is replaced as a whole (TileEntityMachineRadarNT.java:179-201, :246-249).
 * <p>
 * Real classes and state: placed blocks and their stepOn, the tool's mineBlock through ServerPlayerGameMode.destroyBlock on a NeoForge FakePlayer, the
 * meteorite structure on the test level, MeteorStrikeSystem.update on the live server with FakePlayers listed in the loaded levels, standalone radar
 * block entities driven by their own updateEntity (as {@link Goal32TGameTests} does), the pump's checkGround on placed ground, the sand oil bubble
 * feature on an in-memory WorldGenLevel (as {@link Goal32SGameTests}), the registries and the creative tab the server loaded.
 * Not evidence: whether 1.7.10 skips onEntityWalking for a sneaking player (the original BlockOutgas.java:67-81 and BlockOre.java:149-163 have no sneak
 * branch; the premise is in NEO's comments only); the client half of OutgasBlock.stepOn (the particles, and that the gas is placed on the server only,
 * as no ClientLevel exists here); how a sound type is heard; the creative tab as a client draws it; a dedicated server with real players.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33GGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33g]";

    private static void passed(String test) {
        LOGGER.info("{} {} passed", TAG, test);
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    private static List<ItemStack> shown(GameTestHelper helper, CreativeModeTab tab) {
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess()));
        return new ArrayList<>(tab.getDisplayItems());
    }

    private static int nonZero(byte[] map) {
        int n = 0;
        for(byte b : map) if(b != 0) n++;
        return n;
    }

    // ---------------------------------------------------------------- 1. asbestos blocks: gas when stepped on

    private static final int STEPS = 1000;

    /**
     * Calls the block's stepOn {@link #STEPS} times for {@code who} with air above it and returns how many calls left a gas_asbestos above the block;
     * the cell above is reset to air after every call, so each call starts from the same state. Any other block above the cell is a failure.
     */
    private static int gasAfterSteps(GameTestHelper helper, Block block, FakePlayer who) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(8, 1, 8), Blocks.STONE);
        BlockPos rel = new BlockPos(8, 2, 8);
        helper.setBlock(rel, block);
        helper.setBlock(rel.above(), Blocks.AIR);
        BlockPos abs = helper.absolutePos(rel);
        BlockPos above = abs.above();
        BlockState state = level.getBlockState(abs);
        int gas = 0;
        for(int i = 0; i < STEPS; i++) {
            block.stepOn(level, abs, state, who);
            BlockState seen = level.getBlockState(above);
            if(seen.is(NtmBlocks.GAS_ASBESTOS.get())) gas++;
            else check(seen.isAir(), "stepOn on " + level.getBlockState(abs) + " left " + seen + " above it");
            level.setBlock(above, Blocks.AIR.defaultBlockState(), 3);
        }
        return gas;
    }

    private static String bounds(int gas) {
        return gas + " of " + STEPS;
    }

    /**
     * BlockOutgas.java:68-81 onEntityWalking: for a block whose gas is gas_asbestos and with air above it, `world.rand.nextInt(10) == 0` (:74) puts the
     * gas there, so one call in ten (binomial, mean 100 of 1000, standard deviation 9.5: the bounds 60..140 are over four deviations); the blocks are
     * block_asbestos and deco_asbestos (ModBlocks.java:1404, :1445, both BlockOutgas(.., true, ..)). An uranium ore's gas is radon (BlockOutgas.java:40-64),
     * so it releases no asbestos gas, and a block above the cell is left alone (:72 tests for air). That the gas is placed on the server only (not the
     * client) and the particles are client-side: not reachable here.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_asbestos_step_gas", timeoutTicks = 200)
    public static void asbestos_step_gas(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            FakePlayer walker = player(helper, "goal33g-walker");
            for(Block block : List.of(NtmBlocks.BLOCK_ASBESTOS.get(), NtmBlocks.DECO_ASBESTOS.get())) {
                int gas = gasAfterSteps(helper, block, walker);
                check(gas >= 60 && gas <= 140, BuiltInName.of(block) + " released gas on " + bounds(gas) + " steps of a walking player, original one in ten (about 100)");
                LOGGER.info("{} asbestos_step_gas: {} {}", TAG, BuiltInName.of(block), bounds(gas));
            }
            int uranium = gasAfterSteps(helper, NtmBlocks.ORE_URANIUM.get(), walker);
            check(uranium == 0, "ore_uranium released asbestos gas on " + bounds(uranium) + " steps, its gas is radon");

            helper.setBlock(new BlockPos(8, 1, 8), Blocks.STONE);
            BlockPos rel = new BlockPos(8, 2, 8);
            helper.setBlock(rel, NtmBlocks.BLOCK_ASBESTOS.get());
            helper.setBlock(rel.above(), Blocks.STONE);
            BlockPos abs = helper.absolutePos(rel);
            for(int i = 0; i < 200; i++) NtmBlocks.BLOCK_ASBESTOS.get().stepOn(level, abs, level.getBlockState(abs), walker);
            check(level.getBlockState(abs.above()).is(Blocks.STONE), "a block above block_asbestos became " + level.getBlockState(abs.above()) + " after 200 steps");
            helper.setBlock(rel.above(), Blocks.AIR);
            helper.setBlock(rel, Blocks.AIR);
        }).run();
        passed("asbestos_step_gas");
        helper.succeed();
    }

    /**
     * NEO's stepOn returns for an entity that steps carefully (OutgasBlock.java:67). The original BlockOutgas.java:67-81 has no sneak branch; the premise is
     * that 1.7.10's Entity.moveEntity does not call onEntityWalking for a sneaking player (the same premise as BlockOre.java:149-163 in Goal33E's test),
     * and Entity.moveEntity is not readable in the workspace, so the premise is unconfirmed. What is asserted is NEO's own check, not the original's
     * behaviour: a sneaking player releases no gas on block_asbestos and deco_asbestos, while the walking player of the same cell (the control, one in
     * ten) does, so a missing return fails the sneaker's leg.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_asbestos_step_sneak", timeoutTicks = 200)
    public static void asbestos_step_sneak(GameTestHelper helper) {
        guard(() -> {
            FakePlayer walker = player(helper, "goal33g-walker");
            FakePlayer sneaker = player(helper, "goal33g-sneaker");
            sneaker.setShiftKeyDown(true);
            check(sneaker.isSteppingCarefully(), "the sneaking test player is not stepping carefully");
            for(Block block : List.of(NtmBlocks.BLOCK_ASBESTOS.get(), NtmBlocks.DECO_ASBESTOS.get())) {
                int walking = gasAfterSteps(helper, block, walker);
                check(walking >= 60 && walking <= 140, BuiltInName.of(block) + " control: a walking player released gas on " + bounds(walking) + " steps, expected about 100");
                int sneaking = gasAfterSteps(helper, block, sneaker);
                check(sneaking == 0, BuiltInName.of(block) + " released gas on " + bounds(sneaking) + " steps of a sneaking player");
                LOGGER.info("{} asbestos_step_sneak: {} walking {}, sneaking {}", TAG, BuiltInName.of(block), bounds(walking), bounds(sneaking));
            }
            helper.setBlock(new BlockPos(8, 2, 8), Blocks.AIR);
        }).run();
        passed("asbestos_step_sneak");
        helper.succeed();
    }

    /** The registry id of a block, for messages. */
    private static final class BuiltInName {
        static String of(Block block) {
            return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
        }
    }

    // ---------------------------------------------------------------- 2. the area ability's hardness ratio

    /**
     * ItemToolAbility.java:316-323: an extra block is skipped when refStrength / strength > 10f (:321), refStrength being the mined block's strength. The
     * hammer's cube around a stone block (hardness 1.5): an iron block (5.0, ratio 3.3, between the old threshold 2 and 10) is broken with it, obsidian
     * (50, ratio 33) and ancient debris (30, ratio 20) are skipped. The entry is the real server path: ServerPlayerGameMode.destroyBlock on the stone,
     * which calls the tool's mineBlock before the block is removed, so the reference block is still in place when the area ability runs.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_ability_ratio", timeoutTicks = 100)
    public static void ability_extra_block_ratio(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(IToolAreaAbility.HAMMER.isAllowed(), "the hammer ability is switched off in the test config");
            BlockPos refRel = new BlockPos(8, 3, 8), ironRel = new BlockPos(9, 3, 8), obsidianRel = new BlockPos(7, 3, 8), debrisRel = new BlockPos(8, 4, 8);
            helper.setBlock(refRel, Blocks.STONE);
            helper.setBlock(ironRel, Blocks.IRON_BLOCK);
            helper.setBlock(obsidianRel, Blocks.OBSIDIAN);
            helper.setBlock(debrisRel, Blocks.ANCIENT_DEBRIS);
            BlockPos ref = helper.absolutePos(refRel), iron = helper.absolutePos(ironRel), obsidian = helper.absolutePos(obsidianRel), debris = helper.absolutePos(debrisRel);

            ItemStack tool = new ItemStack(NtmItems.SCHRABIDIUM_PICKAXE.get());
            ToolAbilityItem item = (ToolAbilityItem) tool.getItem();
            item.setConfiguration(tool, new ToolAbilityItem.Configuration(new ArrayList<>(List.of(new ToolPreset(), new ToolPreset(IToolAreaAbility.HAMMER, 0, IToolHarvestAbility.NONE, 0))), 1));
            FakePlayer p = player(helper, "goal33g-miner");
            p.setItemInHand(InteractionHand.MAIN_HAND, tool);

            float refStrength = level.getBlockState(ref).getDestroyProgress(p, level, ref);
            float ironRatio = refStrength / level.getBlockState(iron).getDestroyProgress(p, level, iron);
            float obsidianRatio = refStrength / level.getBlockState(obsidian).getDestroyProgress(p, level, obsidian);
            float debrisRatio = refStrength / level.getBlockState(debris).getDestroyProgress(p, level, debris);
            check(ironRatio > 2F && ironRatio < 10F, "the iron block's ratio to stone is " + ironRatio + ", expected between 2 and 10");
            check(obsidianRatio > 10F && debrisRatio > 10F, "the ratios to stone are " + obsidianRatio + " for obsidian and " + debrisRatio + " for ancient debris, expected over 10");

            check(p.gameMode.destroyBlock(ref), "destroyBlock on the stone failed");
            check(level.getBlockState(ref).isAir(), "the mined stone is " + level.getBlockState(ref));
            check(level.getBlockState(iron).isAir(), "the iron block (ratio " + ironRatio + " <= 10) is " + level.getBlockState(iron) + " after the hammer, original ItemToolAbility.java:321 breaks it");
            check(level.getBlockState(obsidian).is(Blocks.OBSIDIAN), "the obsidian (ratio " + obsidianRatio + " > 10) is " + level.getBlockState(obsidian) + ", original ItemToolAbility.java:321 skips it");
            check(level.getBlockState(debris).is(Blocks.ANCIENT_DEBRIS), "the ancient debris (ratio " + debrisRatio + " > 10) is " + level.getBlockState(debris) + ", original ItemToolAbility.java:321 skips it");
            LOGGER.info("{} ability_extra_block_ratio: iron {} broken, obsidian {} and ancient debris {} kept", TAG, ironRatio, obsidianRatio, debrisRatio);
            discardItems(helper);
            helper.setBlock(obsidianRel, Blocks.AIR);
            helper.setBlock(debrisRel, Blocks.AIR);
        }).run();
        passed("ability_extra_block_ratio");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. the meteorite and unbreakable blocks

    /**
     * Meteorite.java:697-707 setBlock: a cell is replaced only when the old block's hardness is not -1 and below 10_000. A stone cube around the meteor's
     * centre holds bedrock at four offsets inside the radius-2.5 sphere that every meteor size contains, and obsidian (hardness 50) at (2, 0, 0) as the
     * control. The structure is generated for one seed of each size (the first draw of generate is nextInt(3): large, medium, small, as the real call
     * with special and damage off); the bedrock stays, the obsidian and the centre are replaced.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_meteorite_bedrock", timeoutTicks = 200)
    public static void meteorite_keeps_unbreakable(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(8, 6, 8));
            int[][] bedrock = { { 1, 0, 0 }, { 0, 2, 0 }, { 0, 0, -2 }, { -1, 1, 1 } };
            long[] seeds = new long[3];
            boolean[] found = new boolean[3];
            for(long s = 1; s < 1000 && !(found[0] && found[1] && found[2]); s++) {
                int size = RandomSource.create(s).nextInt(3);
                if(!found[size]) {
                    found[size] = true;
                    seeds[size] = s;
                }
            }
            check(found[0] && found[1] && found[2], "no seeds for the three meteor sizes");
            for(int size = 0; size < 3; size++) {
                for(int dx = -5; dx <= 5; dx++) for(int dy = -5; dy <= 5; dy++) for(int dz = -5; dz <= 5; dz++) {
                    level.setBlock(centre.offset(dx, dy, dz), Blocks.STONE.defaultBlockState(), 2);
                }
                for(int[] o : bedrock) level.setBlock(centre.offset(o[0], o[1], o[2]), Blocks.BEDROCK.defaultBlockState(), 2);
                level.setBlock(centre.offset(2, 0, 0), Blocks.OBSIDIAN.defaultBlockState(), 2);
                for(int[] o : bedrock) check(level.getBlockState(centre.offset(o[0], o[1], o[2])).getDestroySpeed(level, centre.offset(o[0], o[1], o[2])) == -1.0F, "the bedrock is not unbreakable");

                new MeteoriteStructure().generate(level, RandomSource.create(seeds[size]), centre.getX(), centre.getY(), centre.getZ(), false, false, false);

                for(int[] o : bedrock) {
                    BlockState now = level.getBlockState(centre.offset(o[0], o[1], o[2]));
                    check(now.is(Blocks.BEDROCK), "seed " + seeds[size] + " (size draw " + size + "): the bedrock at offset " + Arrays.toString(o) + " became " + now + ", original Meteorite.java:705 keeps hardness -1");
                }
                BlockState obsidian = level.getBlockState(centre.offset(2, 0, 0));
                check(!obsidian.is(Blocks.OBSIDIAN), "seed " + seeds[size] + ": the obsidian control (hardness 50 < 10000) was kept");
                check(!level.getBlockState(centre).is(Blocks.STONE), "seed " + seeds[size] + ": the centre is still stone");
                int replaced = 0;
                for(int dx = -2; dx <= 2; dx++) for(int dy = -2; dy <= 2; dy++) for(int dz = -2; dz <= 2; dz++) {
                    if(dx * dx + dy * dy + dz * dz > 6) continue;
                    BlockState state = level.getBlockState(centre.offset(dx, dy, dz));
                    if(!state.is(Blocks.STONE) && !state.is(Blocks.BEDROCK)) replaced++;
                }
                check(replaced > 40, "seed " + seeds[size] + ": only " + replaced + " cells of the inner sphere became meteor blocks");
                LOGGER.info("{} meteorite_keeps_unbreakable: seed {} (size draw {}): 4 bedrock kept, obsidian replaced, {} inner cells replaced", TAG, seeds[size], size, replaced);
            }
            for(int dx = -5; dx <= 5; dx++) for(int dy = -5; dy <= 5; dy++) for(int dz = -5; dz <= 5; dz++) {
                level.setBlock(centre.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }).run();
        passed("meteorite_keeps_unbreakable");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 4. meteor strikes: overworld players only

    private static final List<ResourceKey<Level>> METEOR_JOINS = new ArrayList<>();
    private static boolean meteorsArmed;
    private static boolean meteorsListening;

    private static void listenForMeteors() {
        if(meteorsListening) return;
        meteorsListening = true;
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if(!meteorsArmed || !(event.getEntity() instanceof Meteor)) return;
            METEOR_JOINS.add(event.getLevel().dimension());
            event.setCanceled(true);
        });
    }

    private static int joins(ResourceKey<Level> dimension) {
        int n = 0;
        for(ResourceKey<Level> key : METEOR_JOINS) if(key.equals(dimension)) n++;
        return n;
    }

    /**
     * BossSpawnHandler.java:211-256: after the dice (:213) a meteor strikes a random player of the world only if `p.dimension == 0` (:219), and every
     * world rolls (:167-169). One FakePlayer stands in each of the overworld, the Nether and the End (added to the level's live player list and removed
     * again in the same call), the strike chance is 1 so every level's dice hit, showers are off, and MeteorStrikeSystem.update runs once on the server.
     * Meteors joining a level are counted by an EntityJoinLevelEvent listener that is armed only for this call and cancels the join, so no real meteor
     * falls; the config values are restored. The overworld must receive exactly one (otherwise the test would pass vacuously), the Nether and the End none.
     * The original's pedestal charm check (:244-250) and the armour mod scan are not ported and not asserted.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_meteor_dimension", timeoutTicks = 100)
    public static void meteor_strike_overworld_only(GameTestHelper helper) {
        listenForMeteors();
        guard(() -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel overworld = server.getLevel(Level.OVERWORLD), nether = server.getLevel(Level.NETHER), end = server.getLevel(Level.END);
            check(overworld != null && nether != null && end != null, "the test server has not loaded all of the overworld (" + overworld + "), the Nether (" + nether + ") and the End (" + end + ")");
            ModConfigSpec.BooleanValue strikes = NtmConfig.COMMON.ENABLE_METEOR_STRIKES, showers = NtmConfig.COMMON.ENABLE_METEOR_SHOWERS;
            ModConfigSpec.IntValue strikeChance = NtmConfig.COMMON.METEOR_STRIKE_CHACE, showerChance = NtmConfig.COMMON.METEOR_SHOWER_CHACE;
            boolean strikesWas = strikes.get(), showersWas = showers.get();
            int strikeChanceWas = strikeChance.get(), showerChanceWas = showerChance.get();
            FakePlayer inOverworld = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "goal33g-overworld"));
            FakePlayer inNether = new FakePlayer(nether, new GameProfile(UUID.randomUUID(), "goal33g-nether"));
            FakePlayer inEnd = new FakePlayer(end, new GameProfile(UUID.randomUUID(), "goal33g-end"));
            METEOR_JOINS.clear();
            try {
                strikes.set(true);
                showers.set(false);
                strikeChance.set(1);
                showerChance.set(1);
                overworld.players().add(inOverworld);
                nether.players().add(inNether);
                end.players().add(inEnd);
                meteorsArmed = true;
                MeteorStrikeSystem.update(server);
            } finally {
                meteorsArmed = false;
                overworld.players().remove(inOverworld);
                nether.players().remove(inNether);
                end.players().remove(inEnd);
                strikes.set(strikesWas);
                showers.set(showersWas);
                strikeChance.set(strikeChanceWas);
                showerChance.set(showerChanceWas);
            }
            int inOw = joins(Level.OVERWORLD), inNe = joins(Level.NETHER), inEn = joins(Level.END);
            check(inOw == 1, "the overworld received " + inOw + " meteors, expected 1 (a strike chance of 1 always rolls, the player is in the overworld): " + METEOR_JOINS);
            check(inNe == 0, "the Nether received " + inNe + " meteors, original BossSpawnHandler.java:219 strikes only players with dimension 0");
            check(inEn == 0, "the End received " + inEn + " meteors, original BossSpawnHandler.java:219 strikes only players with dimension 0");
            check(strikes.get() == strikesWas && strikeChance.get() == strikeChanceWas && showerChance.get() == showerChanceWas && showers.get() == showersWas, "the config values were not restored");
            LOGGER.info("{} meteor_strike_overworld_only: meteors joined the overworld {}, the Nether {}, the End {}", TAG, inOw, inNe, inEn);
        }).run();
        passed("meteor_strike_overworld_only");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. waste blocks: sound and the trinitite's step effect

    /**
     * ModBlocks.java:1375-1377: block_waste, block_waste_painted and block_waste_vitrified set no step sound (BlockNuclearWaste extends BlockHazard,
     * neither sets one), so the 1.7.10 default stone sound applies (Block.stepSound defaults to soundTypeStone; not readable in the workspace sources).
     * The control is block_euphemium, which sets soundTypeMetal (ModBlocks.java:1389).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_waste_sound", timeoutTicks = 100)
    public static void waste_blocks_stone_sound(GameTestHelper helper) {
        guard(() -> {
            for(Block block : List.of(NtmBlocks.BLOCK_WASTE.get(), NtmBlocks.BLOCK_WASTE_PAINTED.get(), NtmBlocks.BLOCK_WASTE_VITRIFIED.get())) {
                SoundType sound = block.defaultBlockState().getSoundType();
                check(sound == SoundType.STONE, BuiltInName.of(block) + " has the sound type " + sound + ", original default stone");
            }
            SoundType metal = NtmBlocks.BLOCK_EUPHEMIUM.get().defaultBlockState().getSoundType();
            check(metal == SoundType.METAL, "block_euphemium has the sound type " + metal + ", original soundTypeMetal");
            LOGGER.info("{} waste_blocks_stone_sound: block_waste, block_waste_painted and block_waste_vitrified are stone, block_euphemium metal", TAG);
        }).run();
        passed("waste_blocks_stone_sound");
        helper.succeed();
    }

    /**
     * BlockOre.java:161-162: waste_trinitite and waste_trinitite_red give a living entity walking on them the radiation effect for 5 * 20 ticks at
     * amplifier 2. A walking player and a pig get exactly that. The sneaking player gets none: 1.7.10 does not call onEntityWalking for a sneaking
     * player (premise as in Goal33E's molten_meteor_and_trinitite, unconfirmed from the workspace sources: BlockOre.java:149-163 has no sneak test).
     * The sneaking leg asserts NEO's own check; its 1.7.10 basis, Entity.moveEntity, is not readable in the workspace.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_trinitite_effect", timeoutTicks = 100)
    public static void waste_trinitite_step_effect(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(12.5, 2, 12.5));
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos abs = helper.absolutePos(new BlockPos(4, 2, 4));
            for(Block block : List.of(NtmBlocks.WASTE_TRINITITE.get(), NtmBlocks.WASTE_TRINITITE_RED.get())) {
                BlockState state = block.defaultBlockState();
                String name = BuiltInName.of(block);
                FakePlayer walker = player(helper, "goal33g-walker");
                block.stepOn(level, abs, state, walker);
                MobEffectInstance onPlayer = walker.getEffect(ModEffect.RADIATION);
                check(onPlayer != null, name + " gave a walking player no radiation effect");
                check(onPlayer.getDuration() == 100 && onPlayer.getAmplifier() == 2, name + " gave a walking player radiation for " + onPlayer.getDuration() + " ticks at amplifier " + onPlayer.getAmplifier() + ", original 5 * 20 at 2");
                pig.removeAllEffects();
                block.stepOn(level, abs, state, pig);
                MobEffectInstance onPig = pig.getEffect(ModEffect.RADIATION);
                check(onPig != null && onPig.getDuration() == 100 && onPig.getAmplifier() == 2, name + " gave a pig " + onPig + ", original 5 * 20 at amplifier 2");
                // NEO's own sneak check, not a value read from the original (see the method comment)
                FakePlayer sneaker = player(helper, "goal33g-sneaker");
                sneaker.setShiftKeyDown(true);
                block.stepOn(level, abs, state, sneaker);
                check(sneaker.getEffect(ModEffect.RADIATION) == null, name + " gave a sneaking player the radiation effect " + sneaker.getEffect(ModEffect.RADIATION));
            }
            LOGGER.info("{} waste_trinitite_step_effect: radiation 100 ticks at amplifier 2 for a walking player and a pig on both blocks, none for a sneaking player", TAG);
            pig.discard();
        }).run();
        passed("waste_trinitite_step_effect");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 6. block_euphemium is epic

    /**
     * ItemBlockLore.java:57-58 getRarity: epic for block_euphemium (and block_euphemium_cluster, which NEO does not have), rare for gravel_diamond
     * (:54-55). The block's item class is ItemBlockLore (ModBlocks.java:2577).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_euphemium_rarity", timeoutTicks = 100)
    public static void block_euphemium_epic(GameTestHelper helper) {
        guard(() -> {
            Rarity euphemium = new ItemStack(NtmBlocks.BLOCK_EUPHEMIUM.get()).getRarity();
            check(euphemium == Rarity.EPIC, "the block_euphemium item has the rarity " + euphemium + ", original epic");
            Rarity gravel = new ItemStack(NtmBlocks.GRAVEL_DIAMOND.get()).getRarity();
            check(gravel == Rarity.RARE, "the gravel_diamond item has the rarity " + gravel + ", original rare");
            LOGGER.info("{} block_euphemium_epic: block_euphemium {}, gravel_diamond {}", TAG, euphemium, gravel);
        }).run();
        passed("block_euphemium_epic");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 7. the large radar's caches

    /** A radar block entity that lets the test read the region-header cache. */
    private interface Probe {
        Map<Long, BitSet> headers();
    }

    /** The small radar (range 1000); with {@link #savedChunk} set, only that chunk counts as saved on disk. */
    private static final class ProbeRadar extends MachineRadarBlockEntity implements Probe {
        static final long NO_CHUNK = Long.MIN_VALUE;
        long savedChunk = NO_CHUNK;

        ProbeRadar(BlockPos pos, BlockState state) {
            super(NtmBlockEntityTypes.MACHINE_RADAR.get(), pos, state);
        }

        @Override
        protected boolean isChunkSaved(ServerLevel level, int chunkX, int chunkZ) {
            if(this.savedChunk == NO_CHUNK) return super.isChunkSaved(level, chunkX, chunkZ);
            return ChunkPos.asLong(chunkX, chunkZ) == this.savedChunk;
        }

        @Override
        public Map<Long, BitSet> headers() {
            return this.regionHeaders;
        }
    }

    /** The large radar (range 3000). */
    private static final class ProbeLargeRadar extends MachineRadarLargeBlockEntity implements Probe {
        ProbeLargeRadar(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public Map<Long, BitSet> headers() {
            return this.regionHeaders;
        }
    }

    /** The radar's own updateEntity calls trySubscribe at game times divisible by 20 and clears its header cache at those divisible by 400. */
    private static void cleanGameTime(ServerLevel level) {
        long time = level.getGameTime();
        check(time % 20 != 0 && time % 400 != 0, "waiting for a game time that is neither a multiple of 20 nor of 400 (now " + time + ")");
    }

    private static void clearDropsHeaders(ServerLevel level, String name, MachineRadarBlockEntity be, Probe probe) {
        be.setLevel(level);
        be.showMap = true;
        be.updateEntity();
        check(!probe.headers().isEmpty(), name + ": a sweep over unloaded chunks cached no region header, so the test would pass vacuously");
        be.clearFlag = true;
        be.updateEntity();
        check(!be.clearFlag, name + ": the clear flag is still raised after the update");
        check(nonZero(be.map) == 0, name + ": " + nonZero(be.map) + " map cells are not zero after the clear");
        check(probe.headers().isEmpty(), name + ": " + probe.headers().size() + " region headers stay cached after the map was cleared");
    }

    /**
     * TileEntityMachineRadarNT.java:246-249: the clear flag replaces the map with a new one; the original has no header cache and probes every cell of
     * the cleared map again (WorldUtil.java:140-155), so NEO's cache of region headers (read once per sweep) must be dropped with the map. One update
     * with the map on over unloaded chunks fills the cache; with the flag raised the next update (same game time, so the same slice and no 400-tick
     * clear in between) must leave the map zero and the cache empty. Both radars, each at a position far from the test so that nothing near it loads.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_radar_headers", timeoutTicks = 100)
    public static void radar_clear_drops_region_headers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> cleanGameTime(level))
                .thenExecute(guard(() -> {
                    BlockPos pos = new BlockPos(100_000, 10, -100_000);
                    ProbeRadar small = new ProbeRadar(pos, NtmBlocks.MACHINE_RADAR.get().defaultBlockState());
                    clearDropsHeaders(level, "machine_radar", small, small);
                    ProbeLargeRadar large = new ProbeLargeRadar(pos, NtmBlocks.MACHINE_RADAR_LARGE.get().defaultBlockState());
                    clearDropsHeaders(level, "machine_radar_large", large, large);
                }))
                .thenExecute(() -> passed("radar_clear_drops_region_headers"))
                .thenSucceed();
    }

    /**
     * TileEntityMachineRadarNT.java:179-201: a cell whose chunk is loaded is written unconditionally; a chunk that is not loaded costs a load against
     * chunkLoadCap (:190), and once WorldUtil.provideChunk has loaded it the following cells of that chunk are written without a further load. NEO reads
     * a saved chunk at EMPTY status, which hasChunk never reports as loaded, so it remembers the chunks read in the same update. The small radar sits where
     * the first cell of the slice is the west edge of chunk C (cells are 10 blocks apart): cells 0 and 1 lie in C, cell 2 in the next chunk. Only C counts
     * as saved, the cap is 1: cell 0 is the load, cell 1 is written from the memo, cell 2 is not read at all (the cap is spent) and stays 0.
     * The large radar's cells are 30 blocks apart, so every cell of a slice lies in a chunk of its own and cannot reach the memo.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_radar_memo", timeoutTicks = 100)
    public static void radar_empty_chunk_memo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> cleanGameTime(level))
                .thenExecute(guard(() -> {
                    int range = MachineRadarBlockEntity.radarRange;
                    int step = range * 2 / 200;
                    int base = (int) (level.getGameTime() % 400) * 100;
                    int chunkX = 6250, chunkZ = -6250;
                    // MachineRadarBlockEntity.updateEntity: cell i of the slice lies at x = px - range + ((base + i) % 200) * range * 2 / 200, z = pz - range + (base + i) / 200 * range * 2 / 200
                    int px = chunkX * 16 + range - (base % 200) * range * 2 / 200;
                    int pz = chunkZ * 16 + range - base / 200 * range * 2 / 200;
                    int x0 = px - range + (base % 200) * range * 2 / 200;
                    check(x0 == chunkX * 16 && (x0 + step) >> 4 == chunkX && (x0 + 2 * step) >> 4 == chunkX + 1, "the cells of the slice do not fall as planned: x0 " + x0 + ", step " + step);

                    ProbeRadar be = new ProbeRadar(new BlockPos(px, 10, pz), NtmBlocks.MACHINE_RADAR.get().defaultBlockState());
                    be.savedChunk = ChunkPos.asLong(chunkX, chunkZ);
                    be.setLevel(level);
                    be.showMap = true;
                    int capWas = MachineRadarBlockEntity.chunkLoadCap;
                    boolean generateWas = MachineRadarBlockEntity.generateChunks;
                    try {
                        MachineRadarBlockEntity.chunkLoadCap = 1;
                        MachineRadarBlockEntity.generateChunks = false;
                        be.updateEntity();
                    } finally {
                        MachineRadarBlockEntity.chunkLoadCap = capWas;
                        MachineRadarBlockEntity.generateChunks = generateWas;
                    }
                    int cell0 = be.map[base] & 0xFF, cell1 = be.map[base + 1] & 0xFF, cell2 = be.map[base + 2] & 0xFF;
                    check(cell0 >= 50, "cell 0, the load of the saved chunk, is " + cell0 + ", expected a height of at least 50");
                    check(cell1 >= 50, "cell 1, in the chunk read by cell 0, is " + cell1 + ", original TileEntityMachineRadarNT.java:179-180 writes it without a further load");
                    check(cell2 == 0, "cell 2, in a chunk past the spent cap of 1, is " + cell2 + ", expected 0");
                    check(MachineRadarBlockEntity.chunkLoadCap == capWas && MachineRadarBlockEntity.generateChunks == generateWas, "the radar's static settings were not restored");
                    LOGGER.info("{} radar_empty_chunk_memo: slice {}, cells 0, 1, 2 = {}, {}, {}", TAG, base / 100, cell0, cell1, cell2);
                }))
                .thenExecute(() -> passed("radar_empty_chunk_memo"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 8. red sand under tar sand

    /**
     * An in-memory WorldGenLevel over one chunk (x0 .. x0 + 15, z0 .. z0 + 15, 384 layers from y -64), air elsewhere; the calls the sand oil bubble makes
     * (getBlockState, setBlock, the build heights) are answered, every other call is recorded and fails. A trimmed copy of Goal32SGameTests.MemLevel.
     */
    private static final class MemLevel implements InvocationHandler {
        static final int MIN_Y = -64, HEIGHT = 384;
        final int x0, z0;
        final BlockState[] cells = new BlockState[16 * 16 * HEIGHT];
        final Set<String> unexpected = new TreeSet<>();
        int outside;
        final WorldGenLevel proxy;

        MemLevel(int x0, int z0) {
            this.x0 = x0;
            this.z0 = z0;
            Arrays.fill(this.cells, Blocks.AIR.defaultBlockState());
            this.proxy = (WorldGenLevel) Proxy.newProxyInstance(Goal33GGameTests.class.getClassLoader(), new Class<?>[] { WorldGenLevel.class }, this);
        }

        int index(int x, int y, int z) {
            int ix = x - this.x0, iz = z - this.z0, iy = y - MIN_Y;
            if(ix < 0 || ix >= 16 || iz < 0 || iz >= 16 || iy < 0 || iy >= HEIGHT) return -1;
            return (ix * 16 + iz) * HEIGHT + iy;
        }

        BlockState get(int x, int y, int z) {
            int i = index(x, y, z);
            return i < 0 ? Blocks.AIR.defaultBlockState() : this.cells[i];
        }

        void put(int x, int y, int z, BlockState state) {
            this.cells[index(x, y, z)] = state;
        }

        @Override
        public Object invoke(Object self, Method method, Object[] args) {
            switch(method.getName()) {
                case "getBlockState": {
                    BlockPos pos = (BlockPos) args[0];
                    return get(pos.getX(), pos.getY(), pos.getZ());
                }
                case "setBlock":
                    if(args != null && args.length >= 3 && args[0] instanceof BlockPos pos && args[1] instanceof BlockState state) {
                        int i = index(pos.getX(), pos.getY(), pos.getZ());
                        if(i < 0) this.outside++;
                        else this.cells[i] = state;
                        return true;
                    }
                    break;
                case "getMinBuildHeight": return MIN_Y;
                case "getMaxBuildHeight": return MIN_Y + HEIGHT;
                case "hashCode": return System.identityHashCode(self);
                case "equals": return self == args[0];
                case "toString": return "MemLevel(chunk " + (this.x0 >> 4) + ", " + (this.z0 >> 4) + ")";
                default: break;
            }
            this.unexpected.add(method.getName());
            throw new UnsupportedOperationException("MemLevel." + method.getName());
        }
    }

    /** Sand under the bubble: every cell red sand, every cell sand, or the mixed pattern of Goal32SGameTests.fillSand. */
    private enum Fill {
        RED, PLAIN, MIXED;

        boolean red(int x, int z) {
            return switch(this) {
                case RED -> true;
                case PLAIN -> false;
                case MIXED -> ((x >> 1) + z) % 3 == 0;
            };
        }
    }

    /**
     * MapGenBubble.java:73-83 replaces only the block id with the tar sand, so the metadata of a red sand survives under it, and :129-135 turns the
     * surface cell into sand_dirty_red when that metadata is 1, sand_dirty otherwise, whether the cell is sand or tar sand. A seed is searched where the
     * source chunk next to the generating chunk rolls a bubble whose centre lies inside it; the chunk is filled up to the bubble's centre height only, so
     * the ground top lies inside the bubble (the cells within sqrt(radius^2 / 2) of the centre are always tar sand) and the oil spot lands on tar sand.
     * With red sand only no sand_oily may appear and some sand_oily_red must; with sand only the reverse; with the mixed pattern every oily cell has the
     * colour its column had, and both kinds occur.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_sand_red_oily", timeoutTicks = 200)
    public static void sand_bubble_red_oily(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Holder<Biome> desert = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.DESERT);
            BiomeAt hot = (x, z) -> desert;
            int gx = 6250, gz = -6250;
            int sourceX = gx + 1, sourceZ = gz + 1;

            // the source chunk (gx + 1, gz + 1) puts the bubble's centre in the generating chunk (its centre is block sourceX * 16 - rand(16)): take a seed
            // that rolls it with the centre well inside the chunk; the draw order is MapGenBubble.java:57-65
            long seed = -1;
            int top = -1;
            for(long candidate = 1; candidate < 400_000 && seed < 0; candidate++) {
                if(SandOilBubbleFeature.rolledFrequency(candidate, sourceX, sourceZ, hot) != 66) continue;
                WorldgenRandom random = SandOilBubbleFeature.sourceRandom(candidate, sourceX, sourceZ);
                random.nextInt(66);
                int xCoord = (gx - sourceX) * 16 + random.nextInt(16);
                int zCoord = (gz - sourceZ) * 16 + random.nextInt(16);
                int yCoord = random.nextInt(SandOilBubbleFeature.RANGE_Y) + SandOilBubbleFeature.MIN_Y;
                int centreX = -xCoord, centreZ = -zCoord; // inside the chunk, 0 .. 15
                if(centreX >= 4 && centreX <= 11 && centreZ >= 4 && centreZ <= 11) {
                    seed = candidate;
                    top = yCoord;
                }
            }
            check(seed >= 0, "no seed below 400000 puts a bubble's centre inside the generating chunk");

            int x0 = gx * 16, z0 = gz * 16;
            for(Fill fill : Fill.values()) {
                MemLevel world = new MemLevel(x0, z0);
                for(int x = x0; x < x0 + 16; x++) for(int z = z0; z < z0 + 16; z++) {
                    BlockState sand = fill.red(x, z) ? Blocks.RED_SAND.defaultBlockState() : Blocks.SAND.defaultBlockState();
                    for(int y = 1; y <= top; y++) world.put(x, y, z, sand);
                }
                LongSet replacedRedSand = new LongOpenHashSet();
                boolean placed = false;
                for(int sx = gx - SandOilBubbleFeature.RANGE; sx <= gx + SandOilBubbleFeature.RANGE; sx++) {
                    for(int sz = gz - SandOilBubbleFeature.RANGE; sz <= gz + SandOilBubbleFeature.RANGE; sz++) {
                        placed |= SandOilBubbleFeature.generateFromSource(world.proxy, seed, sx, sz, gx, gz, hot, replacedRedSand);
                    }
                }
                check(placed, fill + ": generating the chunk placed no bubble");
                check(world.unexpected.isEmpty() && world.outside == 0, fill + ": unexpected level calls " + world.unexpected + ", " + world.outside + " writes outside the chunk");

                Block oily = NtmBlocks.SAND_OILY.get(), oilyRed = NtmBlocks.SAND_RED_OILY.get();
                int plainOily = 0, redOily = 0, swapped = 0;
                for(int x = x0; x < x0 + 16; x++) for(int z = z0; z < z0 + 16; z++) for(int y = 1; y <= top + 1; y++) {
                    BlockState state = world.get(x, y, z);
                    if(state.is(oily)) {
                        plainOily++;
                        if(fill.red(x, z)) swapped++;
                    } else if(state.is(oilyRed)) {
                        redOily++;
                        if(!fill.red(x, z)) swapped++;
                    }
                }
                check(swapped == 0, fill + ": " + swapped + " oily sand cells have the other colour than the sand of their column, original MapGenBubble.java:129-135 keeps the metadata");
                switch(fill) {
                    case RED -> check(plainOily == 0 && redOily > 0, "red sand only: " + plainOily + " sand_oily and " + redOily + " sand_oily_red cells, expected none and some");
                    case PLAIN -> check(redOily == 0 && plainOily > 0, "sand only: " + plainOily + " sand_oily and " + redOily + " sand_oily_red cells, expected some and none");
                    case MIXED -> check(plainOily > 0 && redOily > 0, "mixed sand: " + plainOily + " sand_oily and " + redOily + " sand_oily_red cells, expected some of both");
                }
                LOGGER.info("{} sand_bubble_red_oily: seed {}, centre height {}, {}: {} sand_oily, {} sand_oily_red, {} tar sand cells remember red sand", TAG, seed, top, fill, plainOily, redOily, replacedRedSand.size());
            }
        }).run();
        passed("sand_bubble_red_oily");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 9. the electric pump's ground

    /**
     * TileEntityMachinePumpBase.java:27-36 validBlocks holds sand_dirty and sand_dirty_red (NEO's sand_oily and sand_oily_red) among the grass, dirt,
     * sand, mycelium, waste earth, dead dirt and oily dirt; :112-134 checkGround looks at the 3x3 columns four deep below the core, the top layer has to
     * be full blocks (:125) and `validBlocks >= invalidBlocks` (:133) at least half. The pump stands on a 3x3x4 ground of stone and the oily sands:
     * two layers of oily sand over two of stone are 18 against 18 (valid), 17 against 19 is not, and a hole in the first layer fails whatever the count.
     * The real update (updateEntity) stores the result in onGround.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_pump_ground", timeoutTicks = 100)
    public static void pump_oily_sand_ground(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(level.dimensionType().hasSkyLight(), "the test level has no sky light, checkGround fails there");
            Set<Block> valid = MachinePumpElectricBlockEntity.getValidBlocks();
            for(Block block : List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.MYCELIUM, NtmBlocks.WASTE_EARTH.get(), NtmBlocks.DIRT_DEAD.get(), NtmBlocks.DIRT_OILY.get(), NtmBlocks.SAND_OILY.get(), NtmBlocks.SAND_RED_OILY.get())) {
                check(valid.contains(block), BuiltInName.of(block) + " is not valid pump ground, original TileEntityMachinePumpBase.java:27-35 lists it");
            }

            BlockPos coreRel = new BlockPos(8, 7, 8);
            for(int x = 7; x <= 9; x++) for(int z = 7; z <= 9; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            helper.setBlock(coreRel, NtmBlocks.PUMP_ELECTRIC.get().defaultBlockState());
            MachinePumpElectricBlockEntity pump = SmokeTestSupport.blockEntity(helper, coreRel, MachinePumpElectricBlockEntity.class);

            Block oily = NtmBlocks.SAND_OILY.get(), oilyRed = NtmBlocks.SAND_RED_OILY.get(), stone = Blocks.STONE;
            // layers 1 to 4 below the core are y 6, 5, 4, 3; every layer is a full 3x3 of one block, the bottom layer first so each rests on the one below
            record Ground(String name, Block[] layers, boolean oneStoneInLayer2, boolean holeInLayer1, boolean expected) { }
            List<Ground> cases = List.of(
                    new Ground("two layers of sand_oily over stone", new Block[] { oily, oily, stone, stone }, false, false, true),
                    new Ground("two layers of sand_oily_red over stone", new Block[] { oilyRed, oilyRed, stone, stone }, false, false, true),
                    new Ground("sand_oily over sand_oily_red over stone", new Block[] { oily, oilyRed, stone, stone }, false, false, true),
                    new Ground("17 valid blocks against 19", new Block[] { oily, oilyRed, stone, stone }, true, false, false),
                    new Ground("four layers of stone", new Block[] { stone, stone, stone, stone }, false, false, false),
                    new Ground("a hole in the first layer over valid sand", new Block[] { oily, oily, oily, oily }, false, true, false));
            for(Ground g : cases) {
                for(int layer = 3; layer >= 0; layer--) {
                    int y = 6 - layer;
                    for(int x = 7; x <= 9; x++) for(int z = 7; z <= 9; z++) {
                        Block block = g.layers()[layer];
                        if(layer == 1 && g.oneStoneInLayer2() && x == 7 && z == 7) block = stone;
                        if(layer == 0 && g.holeInLayer1() && x == 8 && z == 8) block = Blocks.AIR;
                        helper.setBlock(new BlockPos(x, y, z), block);
                    }
                }
                boolean ground = pump.checkGround();
                check(ground == g.expected(), g.name() + ": checkGround is " + ground + ", original TileEntityMachinePumpBase.java:125-133 gives " + g.expected());
                pump.updateEntity();
                check(pump.onGround == g.expected(), g.name() + ": the pump's update stored onGround " + pump.onGround + ", expected " + g.expected());
            }
            LOGGER.info("{} pump_oily_sand_ground: {} ground layouts, sand_oily and sand_oily_red count as valid ground", TAG, cases.size());
            for(int y = 7; y >= 2; y--) for(int x = 7; x <= 9; x++) for(int z = 7; z <= 9; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }).run();
        passed("pump_oily_sand_ground");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 10. the creative tab

    /**
     * ModBlocks.java:1688-1690 (setCreativeTab(blockTab)) and :2848-2850 (the registration order, which 1.7.10's tab follows): dirt_oily, then sand_dirty
     * and sand_dirty_red (NEO's sand_oily and sand_oily_red) directly after it, in that order. The blocks tab is built as the client builds it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_oily_sand_tab", timeoutTicks = 100)
    public static void oily_sand_creative_tab(GameTestHelper helper) {
        guard(() -> {
            List<ItemStack> items = shown(helper, NtmCreativeTabs.BLOCKS.get());
            int dirt = -1, sand = -1, red = -1;
            for(int i = 0; i < items.size(); i++) {
                if(items.get(i).is(NtmBlocks.DIRT_OILY.asItem())) dirt = i;
                if(items.get(i).is(NtmBlocks.SAND_OILY.asItem())) sand = i;
                if(items.get(i).is(NtmBlocks.SAND_RED_OILY.asItem())) red = i;
            }
            check(dirt >= 0, "dirt_oily is not in the blocks tab");
            check(sand >= 0, "sand_oily is not in the blocks tab, original ModBlocks.java:1689");
            check(red >= 0, "sand_oily_red is not in the blocks tab, original ModBlocks.java:1690");
            check(sand == dirt + 1 && red == sand + 1, "dirt_oily, sand_oily and sand_oily_red are at the tab positions " + dirt + ", " + sand + " and " + red + ", expected consecutive (original ModBlocks.java:2848-2850)");
            LOGGER.info("{} oily_sand_creative_tab: dirt_oily {}, sand_oily {}, sand_oily_red {}", TAG, dirt, sand, red);
        }).run();
        passed("oily_sand_creative_tab");
        helper.succeed();
    }
}
