package com.hbm.gametest;

import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.DeadPlantBlock;
import com.hbm.blocks.generic.MustardWillowBlock;
import com.hbm.blocks.generic.TallPlantBlock;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.NtmTags;
import com.hbm.main.NuclearTechMod;
import com.hbm.world.feature.OilBubbleFeature;
import com.hbm.world.feature.OilSpot;
import com.hbm.world.feature.SandOilBubbleFeature;
import com.hbm.world.feature.SandOilBubbleFeature.BiomeAt;
import com.hbm.world.gen.NtmBiomeModifiers;
import com.hbm.world.gen.NtmConfiguredFeatures;
import com.hbm.world.gen.NtmPlacedFeatures;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers.AddFeaturesBiomeModifier;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1G (migration/1.1/G.md, the "GameTest" bullets of sections 五 and 六): hemp growth into plant_tall, plant_tall itself, the
 * hbmsntm:plants tag, the wild hemp worldgen entries and patch, plant_dead, and plant_dead's placement by the oil spot, both oil bubbles and the
 * bedrock oil deposit's oil spot.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per check as file:line: blocks/generic/BlockNTMFlower.java (FLOWER below),
 * BlockTallPlant.java (TALL), BlockDeadPlant.java (DEAD), world/feature/OilSpot.java (SPOT), world/gen/terrain/MapGenBubble.java (BUBBLE) and
 * MapGenBedrockOil.java (BEDROCK), lib/HbmWorldGen.java and world/generator/DungeonToolbox.java. The 1.7.10 WorldGenFlowers patch (64 tries, 7
 * sideways, 3 up or down) is not in the workspace; G.md marks it unverified and the expectation follows G.md. Where NEO deliberately differs (G.md
 * section 五 "适配" and 六 "本批的放置": the overworld only, no Tom gate, the heightmap, the fluid cells, no FERN from the oil spot) the
 * expectation is NEO's and marked NEO.
 * <p>
 * Real classes and state: the registered blocks and items, their loot tables, BlockState.randomTick with a seeded random source, BoneMealItem.applyBonemeal,
 * real mining through ServerPlayerGameMode.destroyBlock and real right-clicks through ServerPlayerGameMode.useItemOn by a FakePlayer, the server's
 * worldgen registries, the configured hemp patch executed on the test level, OilSpot.generateOilSpot on the test level, and the two oil bubbles' surface
 * spots in an in-memory WorldGenLevel (the oil bubble's private addSurfaceSpot by reflection, the sand oil bubble through its public generateFromSource).
 * Not evidence: a real client (the textures, the tint, the creative tab, JEI), a dedicated server with real players, real chunk generation with the
 * placed feature and the biome modifier, saved worlds, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11GPlantGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11g]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    private static Block hemp() { return NtmBlocks.PLANT_HEMP.get(); }
    private static Block tall() { return NtmBlocks.PLANT_TALL.get(); }
    private static Block dead() { return NtmBlocks.PLANT_DEAD.get(); }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private static BlockState tallState(DoubleBlockHalf half) {
        return tall().defaultBlockState().setValue(TallPlantBlock.HALF, half);
    }

    private static boolean isTall(BlockState state, DoubleBlockHalf half) {
        return state.is(tall()) && state.getValue(TallPlantBlock.HALF) == half;
    }

    private static boolean isDead(BlockState state, DeadPlantBlock.DeadPlantType type) {
        return state.is(dead()) && state.getValue(DeadPlantBlock.SUBTYPE) == type.ordinal();
    }

    private static FakePlayer fakePlayer(GameTestHelper helper, String name, GameType mode) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(mode);
        Vec3 a = helper.absoluteVec(new Vec3(8.5, 1, 8.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    /** Item entities around abs: {plant_hemp count, every other item count}. */
    private static int[] drops(ServerLevel level, BlockPos abs) {
        int hempCount = 0, other = 0;
        for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3))) {
            if(e.getItem().is(NtmBlocks.PLANT_HEMP.get().asItem())) hempCount += e.getItem().getCount();
            else other += e.getItem().getCount();
        }
        return new int[] { hempCount, other };
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    /** Clears rel x, z from y 1 to 10 and puts stone at y 1 and the soil at y 2. */
    private static void column(GameTestHelper helper, int x, int z, Block soil) {
        for(int y = 10; y >= 1; y--) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        helper.setBlock(new BlockPos(x, 2, z), soil);
    }

    /** Puts a hemp on the soil at rel y 2 and returns its relative position (y 3). */
    private static BlockPos hempOn(GameTestHelper helper, int x, int z, Block soil) {
        column(helper, x, z, soil);
        BlockPos p = new BlockPos(x, 3, z);
        helper.setBlock(p, hemp());
        return p;
    }

    private static void placeTall(GameTestHelper helper, BlockPos lower) {
        helper.setBlock(lower, tallState(DoubleBlockHalf.LOWER));
        helper.setBlock(lower.above(), tallState(DoubleBlockHalf.UPPER));
    }

    /** Random ticks the block at abs with the random until it changes or the cap is reached; returns the ticks used, or -1. */
    private static int tickUntilChanged(ServerLevel level, BlockPos abs, RandomSource random, int cap) {
        BlockState start = level.getBlockState(abs);
        for(int i = 1; i <= cap; i++) {
            level.getBlockState(abs).randomTick(level, abs, random);
            if(level.getBlockState(abs) != start) return i;
        }
        return -1;
    }

    // ---------------------------------------------------------------- 五. 1.0.0 hemp

    /**
     * A 1.0.0 world saved plant_hemp without block state properties (G.md 五 "1.0.0 存档与测试"): NbtUtils reads a state of only Name "hbmsntm:plant_hemp"
     * into plant_hemp's default state, plant_hemp still has no property, and the read state stays on grass (FLOWER:68-70, :86-88) through a neighbour update.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_hemp_100", timeoutTicks = 100)
    public static void hemp_100_state(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            CompoundTag saved = new CompoundTag();
            saved.putString("Name", "hbmsntm:plant_hemp");
            BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), saved);
            check(read == hemp().defaultBlockState(), "the 1.0.0 state " + saved + " reads as " + read + ", expected plant_hemp's default state");
            check(hemp().getStateDefinition().getProperties().isEmpty(), "plant_hemp has block state properties " + hemp().getStateDefinition().getProperties() + "; its 1.0.0 state shape has none");

            column(helper, 4, 4, Blocks.GRASS_BLOCK);
            BlockPos p = new BlockPos(4, 3, 4);
            helper.setBlock(p, read);
            BlockPos abs = helper.absolutePos(p);
            // a soil change sends the shape and neighbour updates a BushBlock checks its survival on
            helper.setBlock(p.below(), Blocks.DIRT);
            helper.setBlock(p.below(), Blocks.GRASS_BLOCK);
            check(level.getBlockState(abs) == read && read.canSurvive(level, abs), "the read hemp on grass is " + level.getBlockState(abs) + ", survives " + read.canSurvive(level, abs));
            LOGGER.info("{} hemp_100_state: Name-only plant_hemp reads as the default state and stays on grass", TAG);
        }).run();
        passed("hemp_100_state").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 五. hemp growth

    /**
     * FLOWER:121-133 random tick: grows when the block above is air (:152-153), nextFloat() < 0.33F (:164-165) and nextInt(3) == 0 (:130), about one tick
     * in nine (0.33 / 3 = 0.11). FLOWER:178-188: on dirt_dead or dirt_oily it becomes plant_dead GENERIC, otherwise the two-block plant_tall (lower meta 0,
     * upper meta 8). G.md 五: on grass, dirt, coarse dirt and podzol (1.7.10 Blocks.dirt at any metadata) and farmland the grown plant stays; nothing grows
     * with a block above.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_hemp_growth", timeoutTicks = 200)
    public static void hemp_growth(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            RandomSource random = RandomSource.create(1101L);

            // grows into plant_tall on the living soils, and the grown plant survives a neighbour update there
            for(Block soil : List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.FARMLAND)) {
                BlockPos p = hempOn(helper, 4, 4, soil);
                BlockPos abs = helper.absolutePos(p);
                int ticks = tickUntilChanged(level, abs, random, 2_000);
                check(ticks > 0, "hemp on " + id(soil) + " did not grow in 2,000 random ticks");
                check(isTall(level.getBlockState(abs), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(abs.above()), DoubleBlockHalf.UPPER),
                        "hemp on " + id(soil) + " grew into " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()) + ", original FLOWER:185-188 plant_tall lower and upper");
                level.neighborChanged(abs, Blocks.AIR, abs.below());
                level.neighborChanged(abs.above(), Blocks.AIR, abs);
                check(isTall(level.getBlockState(abs), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(abs.above()), DoubleBlockHalf.UPPER),
                        "the grown plant on " + id(soil) + " did not stay: " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()));
                check(drops(level, abs)[0] == 0, "growing on " + id(soil) + " dropped hemp");
            }

            // dead and oily dirt: the growth turns it into plant_dead GENERIC, one block, nothing above
            for(Block soil : List.of(NtmBlocks.DIRT_DEAD.get(), NtmBlocks.DIRT_OILY.get())) {
                BlockPos p = hempOn(helper, 6, 4, soil);
                BlockPos abs = helper.absolutePos(p);
                int ticks = tickUntilChanged(level, abs, random, 2_000);
                check(ticks > 0, "hemp on " + id(soil) + " did not change in 2,000 random ticks");
                check(isDead(level.getBlockState(abs), DeadPlantBlock.DeadPlantType.GENERIC) && level.getBlockState(abs.above()).isAir(),
                        "hemp on " + id(soil) + " became " + level.getBlockState(abs) + " under " + level.getBlockState(abs.above()) + ", original FLOWER:179-181 plant_dead GENERIC");
            }

            // no growth with a block above (FLOWER:152-153)
            BlockPos covered = hempOn(helper, 8, 4, Blocks.GRASS_BLOCK);
            helper.setBlock(covered.above(), Blocks.STONE);
            check(tickUntilChanged(level, helper.absolutePos(covered), random, 1_000) < 0, "hemp under stone changed: " + level.getBlockState(helper.absolutePos(covered)));
            helper.setBlock(covered.above(), Blocks.SHORT_GRASS);
            check(tickUntilChanged(level, helper.absolutePos(covered), random, 1_000) < 0, "hemp under short grass changed (original needs air above, FLOWER:153)");

            // the rate: single ticks on a fresh hemp, the plant reset after each growth
            int n = 2_700, grown = 0;
            BlockPos rate = hempOn(helper, 10, 4, Blocks.GRASS_BLOCK);
            BlockPos rateAbs = helper.absolutePos(rate);
            for(int i = 0; i < n; i++) {
                level.getBlockState(rateAbs).randomTick(level, rateAbs, random);
                if(!level.getBlockState(rateAbs).is(hemp())) {
                    grown++;
                    helper.setBlock(rate.above(), Blocks.AIR);
                    helper.setBlock(rate, hemp());
                }
            }
            // 0.33 x 1/3 = 0.11 per tick: 297 of 2,700, sd 16.3
            check(grown >= 230 && grown <= 365, grown + " growths in " + n + " random ticks, original 0.33 x 1/3 = 0.11 per tick (about 297)");
            LOGGER.info("{} hemp_growth: plant_tall on grass, dirt, coarse dirt, podzol and farmland, plant_dead GENERIC on dead and oily dirt, none under a block, {} growths in {} ticks", TAG, grown, n);
        }).run();
        discardItems(helper);
        passed("hemp_growth").run();
        helper.succeed();
    }

    /**
     * Bone meal (1.7.10 IGrowable through ItemDye.applyBonemeal): FLOWER:137-156 the condition (air above for WEED), :164-165 the chance 0.33, :173-188 the
     * same growth without the random tick's 1/3. TALL:247: plant_tall (WEED) is no bone meal target. A refused target keeps the bone meal.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_bonemeal", timeoutTicks = 200)
    public static void hemp_bonemeal(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);

            // the small plant: each application succeeds with 0.33
            BlockPos p = hempOn(helper, 4, 4, Blocks.GRASS_BLOCK);
            BlockPos abs = helper.absolutePos(p);
            int n = 600, grown = 0, consumed = 0;
            for(int i = 0; i < n; i++) {
                ItemStack meal = new ItemStack(Items.BONE_MEAL, 2);
                check(BoneMealItem.applyBonemeal(meal, level, abs, player), "bone meal was refused by the hemp at try " + i);
                consumed += 2 - meal.getCount();
                if(!level.getBlockState(abs).is(hemp())) {
                    check(isTall(level.getBlockState(abs), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(abs.above()), DoubleBlockHalf.UPPER),
                            "bone meal grew " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()));
                    grown++;
                    helper.setBlock(p.above(), Blocks.AIR);
                    helper.setBlock(p, hemp());
                }
            }
            // 0.33 x 600 = 198, sd 11.5
            check(grown >= 150 && grown <= 246, grown + " growths in " + n + " bone meals, original 0.33 (FLOWER:165), about 198");
            check(consumed == n, consumed + " bone meal used in " + n + " applications, each application uses one");

            // on dead dirt bone meal gives the dead plant too (FLOWER:179-181)
            BlockPos d = hempOn(helper, 6, 4, NtmBlocks.DIRT_DEAD.get());
            BlockPos dAbs = helper.absolutePos(d);
            for(int i = 0; i < 200 && level.getBlockState(dAbs).is(hemp()); i++) BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, dAbs, player);
            check(isDead(level.getBlockState(dAbs), DeadPlantBlock.DeadPlantType.GENERIC), "bone meal on hemp on dirt_dead left " + level.getBlockState(dAbs));

            // a block above refuses the bone meal (FLOWER:152-153)
            BlockPos c = hempOn(helper, 8, 4, Blocks.GRASS_BLOCK);
            helper.setBlock(c.above(), Blocks.STONE);
            ItemStack kept = new ItemStack(Items.BONE_MEAL, 3);
            check(!BoneMealItem.applyBonemeal(kept, level, helper.absolutePos(c), player) && kept.getCount() == 3 && level.getBlockState(helper.absolutePos(c)).is(hemp()),
                    "bone meal on a covered hemp was used (" + kept.getCount() + " left) or changed it to " + level.getBlockState(helper.absolutePos(c)));

            // plant_tall takes none on either half (TALL:247)
            column(helper, 10, 4, Blocks.GRASS_BLOCK);
            BlockPos t = new BlockPos(10, 3, 4);
            placeTall(helper, t);
            for(BlockPos half : List.of(t, t.above())) {
                ItemStack meal = new ItemStack(Items.BONE_MEAL, 3);
                for(int i = 0; i < 30; i++) BoneMealItem.applyBonemeal(meal, level, helper.absolutePos(half), player);
                check(meal.getCount() == 3, "bone meal on plant_tall " + half + " was used: " + meal.getCount() + " left");
            }
            check(isTall(level.getBlockState(helper.absolutePos(t)), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(helper.absolutePos(t.above())), DoubleBlockHalf.UPPER)
                    && level.getBlockState(helper.absolutePos(t.above(2))).isAir(), "bone meal changed plant_tall: " + level.getBlockState(helper.absolutePos(t)) + " / " + level.getBlockState(helper.absolutePos(t.above())));
            LOGGER.info("{} hemp_bonemeal: {} growths in {} bone meals, refused under a block and on plant_tall", TAG, grown, n);
        }).run();
        discardItems(helper);
        passed("hemp_bonemeal").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 五. plant_tall

    /**
     * TALL:201-216 updateTick: only the lower half (:206), and on dirt_dead or dirt_oily it becomes plant_dead BIGFLOWER at once (:211-215); the upper half
     * then loses its support and goes without a drop (:139-145, meta >= 8 drops nothing). On grass the WEED does not grow further (:247). A lower half that
     * loses its soil drops one hemp (:52-78, :139-145) and its upper half goes without a drop.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_tall_soil", timeoutTicks = 200)
    public static void tall_dead_soil(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            RandomSource random = RandomSource.create(1102L);
            check(tallState(DoubleBlockHalf.LOWER).isRandomlyTicking() && !tallState(DoubleBlockHalf.UPPER).isRandomlyTicking(),
                    "random ticking lower " + tallState(DoubleBlockHalf.LOWER).isRandomlyTicking() + ", upper " + tallState(DoubleBlockHalf.UPPER).isRandomlyTicking() + "; original TALL:206 ticks the lower half only");

            for(Block soil : List.of(NtmBlocks.DIRT_DEAD.get(), NtmBlocks.DIRT_OILY.get())) {
                discardItems(helper);
                column(helper, 4, 4, soil);
                BlockPos t = new BlockPos(4, 3, 4);
                placeTall(helper, t);
                BlockPos abs = helper.absolutePos(t);
                level.getBlockState(abs).randomTick(level, abs, random);
                check(isDead(level.getBlockState(abs), DeadPlantBlock.DeadPlantType.BIGFLOWER), "plant_tall on " + id(soil) + " became " + level.getBlockState(abs) + " after one random tick, original TALL:211-215 BIGFLOWER at once");
                check(level.getBlockState(abs.above()).isAir(), "a floating upper half is left above the dead plant: " + level.getBlockState(abs.above()));
                int[] got = drops(level, abs);
                check(got[0] == 0 && got[1] == 0, "the withering dropped " + got[0] + " hemp and " + got[1] + " other items, original TALL:141 drops nothing for the upper half");
            }

            // on grass it stays as it is
            column(helper, 6, 4, Blocks.GRASS_BLOCK);
            BlockPos g = new BlockPos(6, 3, 4);
            placeTall(helper, g);
            BlockPos gAbs = helper.absolutePos(g);
            for(int i = 0; i < 500; i++) level.getBlockState(gAbs).randomTick(level, gAbs, random);
            check(isTall(level.getBlockState(gAbs), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(gAbs.above()), DoubleBlockHalf.UPPER) && level.getBlockState(gAbs.above(2)).isAir(),
                    "plant_tall on grass changed in 500 random ticks: " + level.getBlockState(gAbs) + " / " + level.getBlockState(gAbs.above()));

            // the lower half loses its soil: one hemp, both halves gone
            discardItems(helper);
            helper.setBlock(new BlockPos(6, 2, 4), Blocks.AIR);
            int[] got = drops(level, gAbs);
            check(level.getBlockState(gAbs).isAir() && level.getBlockState(gAbs.above()).isAir(), "plant_tall without soil left " + level.getBlockState(gAbs) + " / " + level.getBlockState(gAbs.above()));
            check(got[0] == 1 && got[1] == 0, "plant_tall without soil dropped " + got[0] + " hemp and " + got[1] + " other items, original TALL:139-145 one hemp from the lower half");
            LOGGER.info("{} tall_dead_soil: dead and oily dirt turn the lower half into BIGFLOWER without an upper half or drops; on grass it stays; without soil one hemp", TAG);
        }).run();
        discardItems(helper);
        passed("tall_dead_soil").run();
        helper.succeed();
    }

    /**
     * TALL:52-78 each half drops one hemp (plant_flower WEED); :178-193 harvesting the lower half also drops the upper one (none in creative mode), so a
     * survival player mining the lower half gets 2; mining the upper half gives 1 and :147-160 turns the lower half back into the small hemp.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_tall_mining", timeoutTicks = 200)
    public static void tall_mining(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            FakePlayer survival = fakePlayer(helper, "v11g-plant-survival", GameType.SURVIVAL);
            FakePlayer creative = fakePlayer(helper, "v11g-plant-creative", GameType.CREATIVE);
            BlockPos t = new BlockPos(4, 3, 4);
            BlockPos abs = helper.absolutePos(t);

            // survival, lower half
            discardItems(helper);
            column(helper, 4, 4, Blocks.GRASS_BLOCK);
            placeTall(helper, t);
            survival.gameMode.destroyBlock(abs);
            int[] got = drops(level, abs);
            check(level.getBlockState(abs).isAir() && level.getBlockState(abs.above()).isAir(), "mining the lower half left " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()));
            check(got[0] == 2 && got[1] == 0, "mining the lower half in survival dropped " + got[0] + " hemp and " + got[1] + " other items, original 2 (TALL:52-78, :188)");

            // survival, upper half
            discardItems(helper);
            column(helper, 4, 4, Blocks.GRASS_BLOCK);
            placeTall(helper, t);
            survival.gameMode.destroyBlock(abs.above());
            got = drops(level, abs);
            check(level.getBlockState(abs.above()).isAir() && level.getBlockState(abs) == hemp().defaultBlockState(),
                    "mining the upper half left " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()) + ", original TALL:153-156 the small hemp below");
            check(got[0] == 1 && got[1] == 0, "mining the upper half in survival dropped " + got[0] + " hemp and " + got[1] + " other items, original 1");

            // creative, lower half
            discardItems(helper);
            column(helper, 4, 4, Blocks.GRASS_BLOCK);
            placeTall(helper, t);
            creative.gameMode.destroyBlock(abs);
            got = drops(level, abs);
            check(level.getBlockState(abs).isAir() && level.getBlockState(abs.above()).isAir(), "creative mining left " + level.getBlockState(abs) + " / " + level.getBlockState(abs.above()));
            check(got[0] == 0 && got[1] == 0, "mining the lower half in creative dropped " + got[0] + " hemp and " + got[1] + " other items, original none (TALL:185-186)");
            LOGGER.info("{} tall_mining: survival lower 2 hemp, upper 1 hemp with the small hemp left, creative none", TAG);
        }).run();
        discardItems(helper);
        passed("tall_mining").run();
        helper.succeed();
    }

    /**
     * TALL:124-126 canPlaceBlockAt needs the block's soil (:128-130) and air above; :196-198 the placed block adds its upper half (meta + 8). G.md 五: a
     * grass or snow layer above refuses it as well (not 1.21's replaceable test). Pick block gives plant_tall (TALL:174-176, NEO's own item).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_tall_place", timeoutTicks = 100)
    public static void tall_item_placement(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Item item = tall().asItem();
            check(item != Items.AIR && BuiltInRegistries.ITEM.getKey(item).toString().equals("hbmsntm:plant_tall"), "plant_tall has the item " + BuiltInRegistries.ITEM.getKey(item));
            FakePlayer player = fakePlayer(helper, "v11g-plant-placer", GameType.SURVIVAL);

            column(helper, 4, 4, Blocks.GRASS_BLOCK);
            BlockPos support = helper.absolutePos(new BlockPos(4, 2, 4));
            ItemStack stack = new ItemStack(item, 4);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false));
            check(isTall(level.getBlockState(support.above()), DoubleBlockHalf.LOWER) && isTall(level.getBlockState(support.above(2)), DoubleBlockHalf.UPPER),
                    "placing plant_tall on grass gave " + level.getBlockState(support.above()) + " / " + level.getBlockState(support.above(2)) + ", original two blocks (TALL:196-198)");
            ItemStack picked = tall().getCloneItemStack(level.getBlockState(support.above(2)), new BlockHitResult(Vec3.atCenterOf(support.above(2)), Direction.UP, support.above(2), false), level, support.above(2), player);
            check(picked.is(item), "pick block on plant_tall gives " + picked);

            for(Block cover : List.of(Blocks.STONE, Blocks.SHORT_GRASS)) {
                column(helper, 6, 4, Blocks.GRASS_BLOCK);
                helper.setBlock(new BlockPos(6, 4, 4), cover);
                BlockPos s2 = helper.absolutePos(new BlockPos(6, 2, 4));
                ItemStack st = new ItemStack(item, 4);
                player.setItemInHand(InteractionHand.MAIN_HAND, st);
                player.gameMode.useItemOn(player, level, st, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(s2).add(0, 0.5, 0), Direction.UP, s2, false));
                check(level.getBlockState(s2.above()).isAir() && level.getBlockState(s2.above(2)).is(cover) && st.getCount() == 4,
                        "plant_tall was placed under " + id(cover) + ": " + level.getBlockState(s2.above()) + ", " + st.getCount() + " left; original refuses it (TALL:125 isAirBlock above)");
            }
            LOGGER.info("{} tall_item_placement: two blocks on grass, refused under stone and short grass, pick block plant_tall", TAG);
        }).run();
        passed("tall_item_placement").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 五. the plants tag

    /** G.md 五 "进植物标签": plant_hemp, plant_tall and plant_dead are Material.plants in the original (FLOWER:30, TALL:36, DEAD:18), so all three are in hbmsntm:plants. */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_tag", timeoutTicks = 100)
    public static void plants_tag(GameTestHelper helper) {
        guard(() -> {
            List<String> missing = new ArrayList<>();
            for(Block b : List.of(hemp(), tall(), dead())) if(!b.defaultBlockState().is(NtmTags.Blocks.PLANTS)) missing.add(id(b));
            for(int i = 0; i < 5; i++) if(!DeadPlantBlock.stateOf(i).is(NtmTags.Blocks.PLANTS)) missing.add("plant_dead subtype " + i);
            if(!tallState(DoubleBlockHalf.UPPER).is(NtmTags.Blocks.PLANTS)) missing.add("plant_tall upper half");
            check(missing.isEmpty(), "not in hbmsntm:plants: " + missing);
            LOGGER.info("{} plants_tag: plant_hemp, plant_tall and plant_dead are in hbmsntm:plants", TAG);
        }).run();
        passed("plants_tag").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 五. wild hemp worldgen

    /**
     * HbmWorldGen.java:83-85: one chunk in 64 calls DungeonToolbox.generateFlowers, which (DungeonToolbox.java:90-96) centres a WorldGenFlowers patch on
     * a random column's getHeightValue. G.md 五: configured hbmsntm:plant_hemp (RANDOM_PATCH, 64 tries, spread 7 and 3), placed hbmsntm:plant_hemp_placed
     * (rarity 1/64, in square, heightmap MOTION_BLOCKING, biome filter), modifier hbmsntm:add_plant_hemp (NEO: #minecraft:is_overworld, TOP_LAYER_MODIFICATION,
     * after vanilla population as the original). The placed feature is read from the registry as Goal32SGameTests.bedrock_oil_rarity does and not executed.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_worldgen", timeoutTicks = 100)
    public static void hemp_worldgen_entries(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            ConfiguredFeature<?, ?> configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(NtmConfiguredFeatures.PLANT_HEMP);
            check(configured != null, "hbmsntm:plant_hemp is not in the configured feature registry");
            check((Object) configured.feature() == Feature.RANDOM_PATCH && configured.config() instanceof RandomPatchConfiguration, "plant_hemp is " + configured.feature() + " with " + configured.config());
            RandomPatchConfiguration patch = (RandomPatchConfiguration) configured.config();
            check(patch.tries() == 64 && patch.xzSpread() == 7 && patch.ySpread() == 3, "plant_hemp patch: " + patch.tries() + " tries, spread " + patch.xzSpread() + " / " + patch.ySpread() + "; WorldGenFlowers 64, 7, 3 (G.md 五)");

            Registry<PlacedFeature> placedRegistry = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
            PlacedFeature placed = placedRegistry.get(NtmPlacedFeatures.PLANT_HEMP_PLACED);
            check(placed != null, "hbmsntm:plant_hemp_placed is not in the placed feature registry");
            check(placed.feature().unwrapKey().map(k -> k.equals(NtmConfiguredFeatures.PLANT_HEMP)).orElse(false), "plant_hemp_placed places " + placed.feature());
            List<String> types = new ArrayList<>();
            int chance = -1;
            String heightmap = null;
            for(PlacementModifier modifier : placed.placement()) {
                Tag tag = PlacementModifier.CODEC.encodeStart(NbtOps.INSTANCE, modifier).getOrThrow();
                check(tag instanceof CompoundTag, "placement modifier " + modifier + " encodes to " + tag);
                CompoundTag c = (CompoundTag) tag;
                types.add(c.getString("type"));
                if(c.getString("type").equals("minecraft:rarity_filter")) chance = c.getInt("chance");
                if(c.getString("type").equals("minecraft:heightmap")) heightmap = c.getString("heightmap");
            }
            check(types.equals(List.of("minecraft:rarity_filter", "minecraft:in_square", "minecraft:heightmap", "minecraft:biome")), "plant_hemp_placed modifiers " + types);
            check(chance == 64, "plant_hemp_placed rarity " + chance + ", original rand.nextInt(64) == 0 (HbmWorldGen.java:83)");
            check("MOTION_BLOCKING".equals(heightmap), "plant_hemp_placed heightmap " + heightmap + ", G.md MOTION_BLOCKING for getHeightValue (DungeonToolbox.java:93)");

            Registry<BiomeModifier> modifiers = level.registryAccess().registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS);
            BiomeModifier modifier = modifiers.get(NtmBiomeModifiers.ADD_PLANT_HEMP);
            check(modifier instanceof AddFeaturesBiomeModifier, "hbmsntm:add_plant_hemp is " + modifier);
            AddFeaturesBiomeModifier add = (AddFeaturesBiomeModifier) modifier;
            check(add.step() == GenerationStep.Decoration.TOP_LAYER_MODIFICATION, "add_plant_hemp step " + add.step() + ", G.md TOP_LAYER_MODIFICATION");
            check(add.biomes().unwrapKey().map(BiomeTags.IS_OVERWORLD::equals).orElse(false), "add_plant_hemp biomes " + add.biomes() + ", NEO #minecraft:is_overworld");
            List<String> features = new ArrayList<>();
            for(Holder<PlacedFeature> h : add.features()) features.add(h.unwrapKey().map(k -> k.location().toString()).orElse("<direct>"));
            check(features.equals(List.of("hbmsntm:plant_hemp_placed")), "add_plant_hemp features " + features);
            LOGGER.info("{} hemp_worldgen_entries: random_patch 64/7/3, placed {} with chance {} and {}, modifier {} in #is_overworld", TAG, types, chance, heightmap, add.step());
        }).run();
        passed("hemp_worldgen_entries").run();
        helper.succeed();
    }

    /**
     * The configured hemp patch executed directly on a grass floor (rel y 2 over stone, air above) with its centre at rel (8, 3, 8): the spread 7 / 3
     * keeps every try inside the 16 x 12 x 16 test area. Each try places plant_hemp only on air where the hemp can stay (G.md 五, the 1.7.10 WorldGenFlowers
     * rule; FLOWER:60-62 canPlaceBlockAt = canBlockStay on the soils :68-70): at least one hemp, each on grass and on a cell that was air.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_patch", timeoutTicks = 100)
    public static void hemp_patch(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            for(int x = 0; x < 16; x++) for(int z = 0; z < 16; z++) column(helper, x, z, Blocks.GRASS_BLOCK);
            // a few stones on the floor and two short grasses: the patch must skip non-air and non-soil cells
            helper.setBlock(new BlockPos(7, 3, 8), Blocks.SHORT_GRASS);
            helper.setBlock(new BlockPos(9, 3, 8), Blocks.SHORT_GRASS);
            helper.setBlock(new BlockPos(8, 2, 7), Blocks.STONE);
            helper.setBlock(new BlockPos(8, 2, 9), Blocks.STONE);
            BlockState[] before = new BlockState[16 * 12 * 16];
            for(int x = 0; x < 16; x++) for(int y = 0; y < 12; y++) for(int z = 0; z < 16; z++) before[(x * 12 + y) * 16 + z] = helper.getBlockState(new BlockPos(x, y, z));

            ConfiguredFeature<?, ?> configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(NtmConfiguredFeatures.PLANT_HEMP);
            check(configured != null, "hbmsntm:plant_hemp is not registered");
            boolean placedAny = configured.place(level, level.getChunkSource().getGenerator(), RandomSource.create(1103L), helper.absolutePos(new BlockPos(8, 3, 8)));

            int count = 0;
            List<String> bad = new ArrayList<>();
            for(int x = 0; x < 16; x++) for(int y = 0; y < 12; y++) for(int z = 0; z < 16; z++) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState now = helper.getBlockState(p);
                BlockState was = before[(x * 12 + y) * 16 + z];
                if(now.is(hemp())) {
                    count++;
                    if(!was.isAir()) bad.add(p + " was " + was);
                    if(!helper.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) bad.add(p + " stands on " + helper.getBlockState(p.below()));
                } else if(now != was) {
                    bad.add(p + " changed from " + was + " to " + now);
                }
            }
            check(placedAny && count >= 1, "the hemp patch placed " + count + " hemp (reported " + placedAny + ")");
            check(bad.isEmpty(), "the hemp patch wrote wrongly: " + bad);
            LOGGER.info("{} hemp_patch: {} hemp placed on grass, each on a cell that was air", TAG, count);
        }).run();
        passed("hemp_patch").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 六. plant_dead

    /**
     * DEAD:34-36 stands on grass, dirt (1.7.10 any metadata: coarse dirt, podzol), waste_earth, dirt_oily and dirt_dead and nothing else (no farmland,
     * stone, sand); :44-49 it goes when the soil goes; :82-84 it drops nothing; :21-27 five subtypes GENERIC, GRASS, FLOWER, BIGFLOWER, FERN placed from
     * the item's META; :18 one shared name (multiName false).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_dead_block", timeoutTicks = 100)
    public static void dead_plant_block(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(BuiltInRegistries.BLOCK.getKey(dead()).toString().equals("hbmsntm:plant_dead"), "PLANT_DEAD is " + BuiltInRegistries.BLOCK.getKey(dead()));
            check(Arrays.stream(DeadPlantBlock.DeadPlantType.values()).map(Enum::name).toList().equals(List.of("GENERIC", "GRASS", "FLOWER", "BIGFLOWER", "FERN")),
                    "subtype order " + Arrays.toString(DeadPlantBlock.DeadPlantType.values()) + ", original DEAD:21-27");
            check(DeadPlantBlock.SUBTYPE.getPossibleValues().size() == 5, "subtype values " + DeadPlantBlock.SUBTYPE.getPossibleValues());

            record Soil(Block block, boolean stays) { }
            List<Soil> soils = List.of(new Soil(Blocks.GRASS_BLOCK, true), new Soil(Blocks.DIRT, true), new Soil(Blocks.COARSE_DIRT, true), new Soil(Blocks.PODZOL, true),
                    new Soil(NtmBlocks.WASTE_EARTH.get(), true), new Soil(NtmBlocks.DIRT_OILY.get(), true), new Soil(NtmBlocks.DIRT_DEAD.get(), true),
                    new Soil(Blocks.STONE, false), new Soil(Blocks.FARMLAND, false), new Soil(Blocks.SAND, false));
            BlockPos above = new BlockPos(4, 3, 4);
            BlockPos abs = helper.absolutePos(above);
            for(Soil soil : soils) {
                column(helper, 4, 4, soil.block());
                check(DeadPlantBlock.stateOf(0).canSurvive(level, abs) == soil.stays(), "plant_dead on " + id(soil.block()) + " survives " + !soil.stays() + ", original DEAD:34-36 " + soil.stays());
            }

            // goes with its soil, without a drop
            for(Soil soil : soils) {
                if(!soil.stays()) continue;
                discardItems(helper);
                column(helper, 4, 4, soil.block());
                helper.setBlock(above, DeadPlantBlock.stateOf(3));
                check(level.getBlockState(abs).is(dead()), "plant_dead did not stay on " + id(soil.block()));
                helper.setBlock(new BlockPos(4, 2, 4), Blocks.AIR);
                int[] got = drops(level, abs);
                check(level.getBlockState(abs).isAir() && got[0] + got[1] == 0, "plant_dead over removed " + id(soil.block()) + " is " + level.getBlockState(abs) + " with " + (got[0] + got[1]) + " items, original DEAD:44-49 gone, :82-84 nothing");
            }

            // no collision, mining drops nothing
            FakePlayer player = fakePlayer(helper, "v11g-dead-plant", GameType.SURVIVAL);
            for(int i = 0; i < 5; i++) {
                discardItems(helper);
                column(helper, 4, 4, Blocks.GRASS_BLOCK);
                helper.setBlock(above, DeadPlantBlock.stateOf(i));
                check(level.getBlockState(abs).getCollisionShape(level, abs).isEmpty(), "plant_dead subtype " + i + " has a collision shape");
                player.gameMode.destroyBlock(abs);
                int[] got = drops(level, abs);
                check(level.getBlockState(abs).isAir() && got[0] + got[1] == 0, "mining plant_dead subtype " + i + " left " + level.getBlockState(abs) + " and dropped " + (got[0] + got[1]) + " items, original DEAD:82-84 none");
            }

            // each subtype placed from the item META reads back; one shared name
            Set<String> names = new TreeSet<>();
            for(int i = 0; i < 5; i++) {
                column(helper, 4, 4, Blocks.GRASS_BLOCK);
                BlockPos support = helper.absolutePos(new BlockPos(4, 2, 4));
                ItemStack stack = MetaHelper.newStack(dead(), 2, i);
                names.add(stack.getDescriptionId());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false));
                BlockState placed = level.getBlockState(abs);
                check(placed.is(dead()) && placed.getValue(DeadPlantBlock.SUBTYPE) == i, "the plant_dead item with META " + i + " placed " + placed);
                ItemStack picked = dead().getCloneItemStack(placed, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false), level, abs, player);
                check(picked.is(dead().asItem()) && MetaHelper.getMeta(picked) == i, "pick block on subtype " + i + " gives " + picked + " META " + MetaHelper.getMeta(picked));
            }
            check(names.equals(Set.of("block.hbmsntm.plant_dead")), "the five subtypes are named " + names + ", original one name (DEAD:18 multiName false)");
            LOGGER.info("{} dead_plant_block: seven soils, not stone, farmland or sand; gone with the soil, no drops; five subtypes from META under one name", TAG);
        }).run();
        discardItems(helper);
        passed("dead_plant_block").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 六. the oil spot on plants

    /**
     * A column on the test area's barrier roof (rel y 13): the runtime oil spot starts at the column's WORLD_SURFACE height (OilSpot.java:47-55), which
     * inside the test area is the roof, so the soil goes on the roof's top (a sturdy face, as SPOT:38 and NEO's OilSpot.java:72 need below the soil) and the
     * plants above it. The cells are saved at the start and restored by restore().
     */
    private static final class RoofColumn {
        static final int CELLS = 6;
        final ServerLevel level;
        final BlockPos base;
        final BlockState[] saved = new BlockState[CELLS];

        RoofColumn(GameTestHelper helper, int relX, int relZ) {
            this.level = helper.getLevel();
            BlockPos a = helper.absolutePos(new BlockPos(relX, 0, relZ));
            this.base = new BlockPos(a.getX(), this.level.getHeight(Heightmap.Types.WORLD_SURFACE, a.getX(), a.getZ()), a.getZ());
            for(int i = 0; i < CELLS; i++) this.saved[i] = this.level.getBlockState(this.base.above(i));
            BlockPos roof = this.base.below();
            check(this.level.getBlockState(roof).isFaceSturdy(this.level, roof, Direction.UP), "the column's top " + this.level.getBlockState(roof) + " at " + roof + " has no sturdy face");
            for(int i = 0; i < CELLS; i++) check(this.saved[i].isAir(), "the cell " + this.base.above(i) + " above the roof is " + this.saved[i]);
        }

        /** Air above, the soil at the base. */
        void reset(Block soil) {
            for(int i = CELLS - 1; i >= 1; i--) this.level.setBlock(this.base.above(i), Blocks.AIR.defaultBlockState(), 3);
            this.level.setBlock(this.base, soil.defaultBlockState(), 3);
        }

        BlockPos at(int dy) { return this.base.above(dy); }
        BlockState get(int dy) { return this.level.getBlockState(this.base.above(dy)); }
        void set(int dy, BlockState state) { this.level.setBlock(this.base.above(dy), state, 3); }

        /** The column's WORLD_SURFACE height must be one above the given cell. */
        void expectSurface(int topDy, String what) {
            int h = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, this.base.getX(), this.base.getZ());
            check(h == this.base.getY() + topDy + 1, what + ": the column's WORLD_SURFACE height is " + h + ", the set-up expects " + (this.base.getY() + topDy + 1));
        }

        void spot(boolean deadPlants) {
            if(deadPlants) OilSpot.generateOilSpot(this.level, this.base.getX(), this.base.getZ(), 0, 1, false, true);
            else OilSpot.generateOilSpot(this.level, this.base.getX(), this.base.getZ(), 0, 1, false);
        }

        void restore() {
            for(int i = CELLS - 1; i >= 0; i--) this.level.setBlock(this.base.above(i), this.saved[i], 3);
        }
    }

    private static void discardItemsAround(ServerLevel level, BlockPos abs) {
        for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4))) e.discard();
    }

    private static boolean deadSoil(BlockState s) {
        return s.is(NtmBlocks.DIRT_DEAD.get()) || s.is(NtmBlocks.DIRT_OILY.get());
    }

    /**
     * SPOT:34-36 mustard willows are skipped (continue); :38 with a full block below and no dead plant already there, :39-48 tall grass becomes GRASS one
     * time in ten and air otherwise, :49-50 a flower FLOWER, :51-52 a double plant or plant_tall BIGFLOWER, :53-56 any other bush (the hemp) GENERIC; the
     * loop goes on and :60-61 grass or dirt below becomes dirt_dead, one in ten dirt_oily. NEO (G.md 六): the upper half of a double plant or plant_tall is
     * cleared so none floats; no FERN. Called with the six-argument (fracking tower) signature, width 0 and one spot per column.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_oil_spot", timeoutTicks = 200)
    public static void oil_spot_plants(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            int runs = 20;
            int oily = 0, soils = 0;
            record Case(String name, RoofColumn col) { }
            List<RoofColumn> all = new ArrayList<>();
            try {
                List<Case> cases = new ArrayList<>();
                int x = 2;
                for(String name : List.of("poppy", "tall grass", "plant_tall", "hemp", "willow")) {
                    RoofColumn col = new RoofColumn(helper, x, 2);
                    all.add(col);
                    cases.add(new Case(name, col));
                    x += 2;
                }
                for(int run = 0; run < runs; run++) {
                    for(Case c : cases) {
                        RoofColumn col = c.col();
                        discardItemsAround(level, col.at(1));
                        col.reset(Blocks.GRASS_BLOCK);
                        int top = 1;
                        switch(c.name()) {
                            case "poppy" -> col.set(1, Blocks.POPPY.defaultBlockState());
                            case "tall grass" -> { DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), col.at(1), 3); top = 2; }
                            case "plant_tall" -> { col.set(1, tallState(DoubleBlockHalf.LOWER)); col.set(2, tallState(DoubleBlockHalf.UPPER)); top = 2; }
                            case "hemp" -> col.set(1, hemp().defaultBlockState());
                            case "willow" -> {
                                col.set(1, NtmBlocks.PLANT_MUSTARD_WILLOW.get().defaultBlockState().setValue(MustardWillowBlock.AGE, 2));
                                col.set(2, NtmBlocks.PLANT_MUSTARD_WILLOW.get().defaultBlockState().setValue(MustardWillowBlock.AGE, 2).setValue(MustardWillowBlock.HALF, DoubleBlockHalf.UPPER));
                                top = 2;
                            }
                            default -> { }
                        }
                        col.expectSurface(top, c.name());
                        BlockState lowerBefore = col.get(1), upperBefore = col.get(2);
                        col.spot(false);

                        BlockState now = col.get(1), up = col.get(2), soil = col.get(0);
                        String where = c.name() + " (run " + run + ")";
                        switch(c.name()) {
                            case "poppy" -> check(isDead(now, DeadPlantBlock.DeadPlantType.FLOWER), where + " became " + now + ", original SPOT:49-50 FLOWER");
                            case "tall grass", "plant_tall" -> {
                                check(isDead(now, DeadPlantBlock.DeadPlantType.BIGFLOWER), where + " became " + now + ", original SPOT:51-52 BIGFLOWER");
                                check(up.isAir(), where + ": a floating upper half is left: " + up);
                            }
                            case "hemp" -> check(isDead(now, DeadPlantBlock.DeadPlantType.GENERIC), where + " became " + now + ", original SPOT:53-54 GENERIC");
                            case "willow" -> check(now == lowerBefore && up == upperBefore, where + " became " + now + " / " + up + ", original SPOT:35-36 skips it");
                            default -> { }
                        }
                        check(deadSoil(soil), where + ": the grass below became " + soil + ", original SPOT:60-61 dirt_dead or dirt_oily");
                        soils++;
                        if(soil.is(NtmBlocks.DIRT_OILY.get())) oily++;
                        if(c.name().equals("plant_tall")) check(drops(level, col.at(1))[0] == 0, "the withered plant_tall dropped hemp in run " + run);
                    }
                }

                // short grass: GRASS one time in ten, air otherwise, never another subtype (SPOT:39-48; NEO no FERN)
                RoofColumn sg = new RoofColumn(helper, 12, 2);
                all.add(sg);
                int grass = 0, air = 0, n = 400;
                for(int run = 0; run < n; run++) {
                    sg.reset(Blocks.GRASS_BLOCK);
                    sg.set(1, Blocks.SHORT_GRASS.defaultBlockState());
                    if(run == 0) sg.expectSurface(1, "short grass");
                    sg.spot(false);
                    BlockState now = sg.get(1);
                    if(isDead(now, DeadPlantBlock.DeadPlantType.GRASS)) grass++;
                    else if(now.isAir()) air++;
                    else check(false, "short grass became " + now + " in run " + run + ", original GRASS or air");
                    check(deadSoil(sg.get(0)), "the grass under short grass became " + sg.get(0));
                }
                // 1/10 of 400 = 40, sd 6
                check(grass >= 18 && grass <= 65 && grass + air == n, grass + " dead grass and " + air + " air from " + n + " short grasses, original one in ten (SPOT:40)");
                LOGGER.info("{} oil_spot_plants: poppy FLOWER, tall grass and plant_tall BIGFLOWER without an upper half, hemp GENERIC, willow kept; {} of {} soils oily; short grass {} GRASS / {} air", TAG, oily, soils, grass, air);
            } finally {
                for(RoofColumn col : all) {
                    col.restore();
                    discardItemsAround(level, col.at(1));
                }
            }
        }).run();
        passed("oil_spot_plants").run();
        helper.succeed();
    }

    /**
     * The original fracking tower's oil spot (SPOT:21-89, called from TileEntityMachineFrackingTower.java:134) never places a dead plant on bare ground;
     * the bedrock oil deposit (BEDROCK:82-85) puts one of a random subtype (:56) on the converted topmost grass or dirt one time in twenty, after the willow
     * (:75-78). NEO: OilSpot's seven-argument call carries that flag; a converted soil under water (or seagrass) gets none, and a cell holding a fluid is not
     * withered, so no plant_dead takes the water's place (OilSpot.java:74-86).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_oil_spot_flag", timeoutTicks = 300)
    public static void oil_spot_dead_plants(GameTestHelper helper) {
        guard(() -> {
            int runs = 600;
            List<RoofColumn> all = new ArrayList<>();
            try {
                // the six-argument call on bare grass or dirt: never a dead plant
                RoofColumn bare = new RoofColumn(helper, 2, 2);
                all.add(bare);
                int none = 0;
                for(int run = 0; run < runs; run++) {
                    bare.reset(run % 2 == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                    if(run == 0) bare.expectSurface(0, "bare grass");
                    bare.spot(false);
                    if(!bare.get(1).isAir()) none++;
                    check(deadSoil(bare.get(0)), "the soil became " + bare.get(0));
                }
                check(none == 0, none + " plants appeared above bare soil in " + runs + " six-argument oil spots, the original fracking tower places none");

                // the bedrock deposit flag: one in twenty, a random subtype, always on dirt_dead or dirt_oily
                RoofColumn flagged = new RoofColumn(helper, 4, 2);
                all.add(flagged);
                int placed = 0;
                int[] subtypes = new int[5];
                for(int run = 0; run < runs; run++) {
                    flagged.reset(run % 2 == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                    flagged.spot(true);
                    BlockState above = flagged.get(1), soil = flagged.get(0);
                    check(deadSoil(soil), "the soil became " + soil);
                    if(above.is(dead())) {
                        placed++;
                        subtypes[above.getValue(DeadPlantBlock.SUBTYPE)]++;
                    } else {
                        check(above.isAir(), "the bedrock oil spot put " + above + " above the soil");
                    }
                }
                // 1/20 of 600 = 30, sd 5.3
                check(placed >= 12 && placed <= 52, placed + " dead plants in " + runs + " bedrock oil spots, original one in twenty (BEDROCK:82)");
                int kinds = 0;
                for(int c : subtypes) if(c > 0) kinds++;
                check(kinds >= 3, "the bedrock oil spot's dead plants have subtypes " + Arrays.toString(subtypes) + ", original a random one of five (BEDROCK:84)");

                // water or seagrass above the converted soil: no dead plant replaces the fluid cell, and the fluid cell is not withered
                List<RoofColumn> wetCols = new ArrayList<>();
                for(int k = 0; k < 3; k++) {
                    RoofColumn col = new RoofColumn(helper, 6 + 2 * k, 2);
                    all.add(col);
                    wetCols.add(col);
                }
                int wet = 0;
                for(int run = 0; run < runs; run++) {
                    for(int k = 0; k < 3; k++) {
                        RoofColumn col = wetCols.get(k);
                        col.reset(k == 1 ? Blocks.DIRT : Blocks.GRASS_BLOCK);
                        col.set(1, k == 2 ? Blocks.SEAGRASS.defaultBlockState() : Blocks.WATER.defaultBlockState());
                        if(run == 0) col.expectSurface(1, "submerged soil " + k);
                        BlockState before = col.get(1);
                        col.spot(true);
                        BlockState after = col.get(1);
                        check(after == before, "run " + run + ": the oil spot with the bedrock flag turned " + before + " over the soil into " + after + ", expected the fluid cell kept (OilSpot.java:77, :84-86)");
                        check(deadSoil(col.get(0)), "the submerged soil became " + col.get(0));
                        wet++;
                    }
                }
                LOGGER.info("{} oil_spot_dead_plants: six-argument call none in {}; bedrock flag {} in {} with subtypes {}; {} submerged soils kept their water", TAG, runs, placed, runs, Arrays.toString(subtypes), wet);
            } finally {
                for(RoofColumn col : all) col.restore();
            }
        }).run();
        passed("oil_spot_dead_plants").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 六. the oil bubbles

    /**
     * An in-memory WorldGenLevel over a box (x0 .. x0 + sx - 1, z0 .. z0 + sz - 1, height layers from minY), air elsewhere. It answers getBlockState,
     * setBlock and the build heights; every other call is recorded and fails. Writes outside the box are counted. A trimmed copy of Goal32SGameTests.MemLevel.
     */
    private static final class MemLevel implements InvocationHandler {
        final int x0, z0, sx, sz, minY, height;
        final BlockState[] cells;
        final Set<String> unexpected = new TreeSet<>();
        int outside;
        final WorldGenLevel proxy;

        MemLevel(int x0, int z0, int sx, int sz, int minY, int height) {
            this.x0 = x0;
            this.z0 = z0;
            this.sx = sx;
            this.sz = sz;
            this.minY = minY;
            this.height = height;
            this.cells = new BlockState[sx * sz * height];
            Arrays.fill(this.cells, Blocks.AIR.defaultBlockState());
            this.proxy = (WorldGenLevel) Proxy.newProxyInstance(V11GPlantGameTests.class.getClassLoader(), new Class<?>[] { WorldGenLevel.class }, this);
        }

        int index(int x, int y, int z) {
            int ix = x - this.x0, iz = z - this.z0, iy = y - this.minY;
            if(ix < 0 || ix >= this.sx || iz < 0 || iz >= this.sz || iy < 0 || iy >= this.height) return -1;
            return (ix * this.sz + iz) * this.height + iy;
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
                case "getMinBuildHeight": return this.minY;
                case "getMaxBuildHeight": return this.minY + this.height;
                case "hashCode": return System.identityHashCode(self);
                case "equals": return self == args[0];
                case "toString": return "MemLevel(" + this.x0 + ", " + this.z0 + ")";
                default: break;
            }
            this.unexpected.add(method.getName());
            throw new UnsupportedOperationException("MemLevel." + method.getName());
        }
    }

    /** Dead plants and dead bushes in the box; plants within one column of the hole's centre are not checked for their soil (the hole rewrites it). */
    private static int scanBubble(MemLevel world, int holeX, int holeZ, int[] subtypes, List<String> bad, String label) {
        int found = 0;
        for(int x = world.x0; x < world.x0 + world.sx; x++) for(int z = world.z0; z < world.z0 + world.sz; z++) {
            for(int y = world.minY; y < world.minY + world.height; y++) {
                BlockState s = world.get(x, y, z);
                if(s.is(Blocks.DEAD_BUSH)) bad.add(label + ": a vanilla dead bush at " + x + " " + y + " " + z);
                if(!s.is(NtmBlocks.PLANT_DEAD.get())) continue;
                found++;
                subtypes[s.getValue(DeadPlantBlock.SUBTYPE)]++;
                boolean hole = Math.abs(x - holeX) <= 1 && Math.abs(z - holeZ) <= 1;
                BlockState soil = world.get(x, y - 1, z);
                if(!hole && !soil.is(NtmBlocks.DIRT_DEAD.get())) bad.add(label + ": a dead plant at " + x + " " + y + " " + z + " stands on " + soil);
            }
        }
        return found;
    }

    /**
     * BUBBLE:93-128 addSurfaceSpot (the oil bubble's surface, OilBubbleFeature.addSurfaceSpot): an outer-ring (not inner, :115-116) grass or dirt at oy == 0
     * becomes dirt_dead (:119) and one time in twenty gets plant_dead of a random subtype of the five (:95, :123-125) above it; the inner ring becomes
     * dirt_oily and gets none. No vanilla dead bush. The private surface spot runs by reflection on a grass floor in an in-memory level, with
     * seeded randoms until every subtype has appeared (at least ten runs).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_oil_bubble", timeoutTicks = 200)
    public static void oil_bubble_dead_plants(GameTestHelper helper) {
        guard(() -> {
            Method surface;
            try {
                surface = OilBubbleFeature.class.getDeclaredMethod("addSurfaceSpot", WorldGenLevel.class, RandomSource.class, int.class, int.class);
                surface.setAccessible(true);
            } catch(ReflectiveOperationException e) {
                throw new IllegalStateException("OilBubbleFeature.addSurfaceSpot(WorldGenLevel, RandomSource, int, int) is not reachable: " + e);
            }
            OilBubbleFeature feature = new OilBubbleFeature(NoneFeatureConfiguration.CODEC);
            int cx = 1_600_008, cz = -1_600_008; // a chunk centre, far from anything
            int[] subtypes = new int[5];
            List<String> bad = new ArrayList<>();
            int runs = 0, plants = 0;
            for(long seed = 1; seed <= 300; seed++) {
                MemLevel world = new MemLevel(cx - 40, cz - 40, 81, 81, 0, 32);
                for(int x = cx - 40; x <= cx + 40; x++) for(int z = cz - 40; z <= cz + 40; z++) {
                    for(int y = 0; y < 20; y++) world.put(x, y, z, Blocks.STONE.defaultBlockState());
                    for(int y = 20; y < 23; y++) world.put(x, y, z, Blocks.DIRT.defaultBlockState());
                    world.put(x, 23, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
                try {
                    surface.invoke(feature, world.proxy, RandomSource.create(seed), cx, cz);
                } catch(ReflectiveOperationException e) {
                    throw new IllegalStateException("addSurfaceSpot failed with seed " + seed + ": " + (e.getCause() == null ? e : e.getCause()));
                }
                check(world.unexpected.isEmpty() && world.outside == 0, "seed " + seed + ": unexpected level calls " + world.unexpected + ", " + world.outside + " writes outside the box");
                plants += scanBubble(world, cx, cz, subtypes, bad, "seed " + seed);
                runs++;
                if(runs >= 10 && Arrays.stream(subtypes).allMatch(c -> c > 0)) break;
            }
            check(bad.isEmpty(), "oil bubble: " + bad.subList(0, Math.min(5, bad.size())) + (bad.size() > 5 ? " and " + (bad.size() - 5) + " more" : ""));
            check(plants > 0 && Arrays.stream(subtypes).allMatch(c -> c > 0), "oil bubble: " + plants + " dead plants in " + runs + " runs with subtypes " + Arrays.toString(subtypes) + ", original all five (BUBBLE:125)");
            LOGGER.info("{} oil_bubble_dead_plants: {} dead plants in {} surface spots, subtypes {}, none a dead bush, each on dirt_dead", TAG, plants, runs, Arrays.toString(subtypes));
        }).run();
        passed("oil_bubble_dead_plants").run();
        helper.succeed();
    }

    /**
     * The sand oil bubble's surface spot (BUBBLE:93-128 through SandOilBubbleFeature.generateFromSource) on a generating chunk of grass over sand: as for the
     * oil bubble, an outer-ring grass gets plant_dead of a random subtype one time in twenty, never the vanilla dead bush. Seeds are searched whose source
     * chunk next to the generating chunk rolls a desert bubble (frequency 66) with its centre inside the generating chunk (the search of
     * Goal33GGameTests.sand_bubble_red_oily); they run until every subtype has appeared (at least ten seeds).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_plant_sand_bubble", timeoutTicks = 300)
    public static void sand_bubble_dead_plants(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Holder<Biome> desert = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.DESERT);
            BiomeAt hot = (x, z) -> desert;
            int gx = 6250, gz = -6250;
            int sourceX = gx + 1, sourceZ = gz + 1;
            int x0 = gx * 16, z0 = gz * 16;
            int[] subtypes = new int[5];
            List<String> bad = new ArrayList<>();
            int seeds = 0, plants = 0;
            for(long candidate = 1; candidate < 2_000_000 && !(seeds >= 10 && Arrays.stream(subtypes).allMatch(c -> c > 0)) && seeds < 400; candidate++) {
                if(SandOilBubbleFeature.rolledFrequency(candidate, sourceX, sourceZ, hot) != 66) continue;
                WorldgenRandom random = SandOilBubbleFeature.sourceRandom(candidate, sourceX, sourceZ);
                random.nextInt(66);
                int xCoord = (gx - sourceX) * 16 + random.nextInt(16);
                int zCoord = (gz - sourceZ) * 16 + random.nextInt(16);
                int centreX = -xCoord, centreZ = -zCoord;
                if(centreX < 4 || centreX > 11 || centreZ < 4 || centreZ > 11) continue;

                MemLevel world = new MemLevel(x0, z0, 16, 16, 0, 128);
                for(int x = x0; x < x0 + 16; x++) for(int z = z0; z < z0 + 16; z++) {
                    for(int y = 1; y < 100; y++) world.put(x, y, z, Blocks.SAND.defaultBlockState());
                    world.put(x, 100, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
                boolean placed = SandOilBubbleFeature.generateFromSource(world.proxy, candidate, sourceX, sourceZ, gx, gz, hot);
                check(placed, "seed " + candidate + ": the source chunk placed no bubble");
                check(world.unexpected.isEmpty() && world.outside == 0, "seed " + candidate + ": unexpected level calls " + world.unexpected + ", " + world.outside + " writes outside the chunk");
                plants += scanBubble(world, x0 + centreX, z0 + centreZ, subtypes, bad, "seed " + candidate);
                seeds++;
            }
            check(seeds >= 10, "only " + seeds + " seeds put a desert bubble's centre into the generating chunk");
            check(bad.isEmpty(), "sand oil bubble: " + bad.subList(0, Math.min(5, bad.size())) + (bad.size() > 5 ? " and " + (bad.size() - 5) + " more" : ""));
            check(plants > 0 && Arrays.stream(subtypes).allMatch(c -> c > 0), "sand oil bubble: " + plants + " dead plants from " + seeds + " seeds with subtypes " + Arrays.toString(subtypes) + ", original all five (BUBBLE:125)");
            LOGGER.info("{} sand_bubble_dead_plants: {} dead plants from {} seeds, subtypes {}, none a dead bush, each on dirt_dead", TAG, plants, seeds, Arrays.toString(subtypes));
        }).run();
        passed("sand_bubble_dead_plants").run();
        helper.succeed();
    }
}
