package com.hbm.gametest;

import com.hbm.blockentity.machine.MachineCrucibleBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.config.NtmConfig;
import com.hbm.handler.radiation.ChunkRadiationHandler;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.inventory.material.MaterialEntries;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.CopperCastingRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.items.NtmItems;
import com.hbm.items.machine.MoldItem;
import com.hbm.main.NuclearTechMod;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1H (migration/1.1/H.md, sections 七 to 九 and 证据): the 11 new beacon base storage blocks with their 22 storage recipes,
 * beacon levels, item tags, hazards, the falling red phosphorus block, their material table rows (crucible and block mould for the four smeltable
 * ones) and their shredder rows. Hardness, resistance, tool and mineable tag of the 11 and of block_electrical_scrap are rows of
 * Goal32TBlockPropertiesGameTests.block_property_table; the exact count of 65 beacon bases is Goal33DGameTests.beacon_base_blocks.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per check as file:line: blocks/ModBlocks.java, blocks/generic/BlockBeaconable.java,
 * BlockHazard.java and BlockHazardFalling.java, crafting/MineralRecipes.java, hazard/HazardRegistry.java, inventory/OreDictManager.java,
 * inventory/material/Mats.java and MaterialShapes.java, items/machine/ItemMold.java, tileentity/machine/TileEntityCrucible.java and
 * inventory/recipes/ShredderRecipes.java. The beacon's own rules are Minecraft 1.21.1's BeaconBlockEntity (tick: the beam scan up to the
 * WORLD_SURFACE height, then every 80 game ticks updateBase over BlockTags.BEACON_BASE_BLOCKS; the level is saved as "Levels").
 * <p>
 * Real classes and state: the registered blocks and items, the item and block tags as the server loaded them, the server's recipe manager with real
 * CraftingInput grids, vanilla beacons ticking over real bases, the chunk radiation handler, a placed crucible, the mould table and the shredder
 * table; mining through ServerPlayerGameMode.destroyBlock by a survival FakePlayer. Not evidence: a real client (textures, names, the beacon beam
 * render, JEI pages), a dedicated server with real players, saved worlds, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11HBlockGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11h]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    /** One new storage block: the block, its nine-piece item, the original lines of its two MineralRecipes rows, its c:storage_blocks name. */
    private record Storage(Block block, Item piece, String recipes, String tagName) { }

    private static List<Storage> storages() {
        return List.of(
                new Storage(NtmBlocks.BLOCK_FLUORITE.get(), NtmItems.FLUORITE.get(), "MineralRecipes.java:227, :278", "fluorite"),
                new Storage(NtmBlocks.BLOCK_TRINITITE.get(), NtmItems.TRINITITE.get(), "MineralRecipes.java:237, :288", null),
                new Storage(NtmBlocks.BLOCK_STARMETAL.get(), NtmItems.INGOT_STARMETAL.get(), "MineralRecipes.java:253, :300", "starmetal"),
                new Storage(NtmBlocks.BLOCK_POLYMER.get(), NtmItems.INGOT_POLYMER.get(), "MineralRecipes.java:50 (add1To9Pair :434-437)", "polymer"),
                new Storage(NtmBlocks.BLOCK_BAKELITE.get(), NtmItems.INGOT_BAKELITE.get(), "MineralRecipes.java:51 (add1To9Pair :434-437)", "bakelite"),
                new Storage(NtmBlocks.BLOCK_RUBBER.get(), NtmItems.INGOT_RUBBER.get(), "MineralRecipes.java:52 (add1To9Pair :434-437)", "rubber"),
                new Storage(NtmBlocks.BLOCK_COBALT.get(), NtmItems.INGOT_COBALT.get(), "MineralRecipes.java:275, :322", "cobalt"),
                new Storage(NtmBlocks.BLOCK_ZIRCONIUM.get(), NtmItems.INGOT_ZIRCONIUM.get(), "MineralRecipes.java:66 (addMineralSet :453-454)", "zirconium"),
                new Storage(NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get(), NtmItems.INGOT_PHOSPHORUS.get(), "MineralRecipes.java:270, :317", "white_phosphorus"),
                new Storage(NtmBlocks.BLOCK_RED_PHOSPHORUS.get(), NtmItems.POWDER_FIRE.get(), "MineralRecipes.java:271, :318", "red_phosphorus"),
                new Storage(NtmBlocks.BLOCK_BORON.get(), NtmItems.INGOT_BORON.get(), "MineralRecipes.java:40 (add1To9Pair :434-437)", "boron"));
    }

    private static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    private static String path(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static CraftingRecipe crafting(GameTestHelper helper, String path) {
        Optional<RecipeHolder<?>> holder = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, path));
        check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "the crafting recipe hbmsntm:" + path + " is missing");
        return (CraftingRecipe) holder.get().value();
    }

    private static FakePlayer breaker(GameTestHelper helper, ItemStack tool) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "v11h-block-breaker"));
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

    // ---------------------------------------------------------------- 八. storage recipes

    /**
     * The 22 storage rows of MineralRecipes (cited per block): nine pieces in a 3x3 grid make one block, one block makes nine pieces (the original's
     * one-cell shaped row; NEO's shapeless row, ID {@code <piece>_from_<block>}, behaves the same in a grid). Real grids through the server's recipes.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_storage_recipes", timeoutTicks = 100)
    public static void storage_block_recipes(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    int rows = 0;
                    for(Storage s : storages()) {
                        String block = path(s.block()), piece = path(s.piece());
                        CraftingRecipe nine = crafting(helper, block + "_from_9_" + piece);
                        ItemStack p = new ItemStack(s.piece());
                        CraftingInput grid = CraftingInput.of(3, 3, Collections.nCopies(9, p));
                        check(nine.matches(grid, level), "nine " + piece + " do not match " + block + "_from_9_" + piece + " (" + s.recipes() + ")");
                        ItemStack made = nine.assemble(grid, level.registryAccess());
                        check(made.is(s.block().asItem()) && made.getCount() == 1, block + "_from_9_" + piece + " makes " + made + ", expected one " + block + " (" + s.recipes() + ")");
                        CraftingInput eight = CraftingInput.of(3, 3, List.of(p, p, p, p, ItemStack.EMPTY, p, p, p, p));
                        check(!nine.matches(eight, level), "eight " + piece + " match " + block + "_from_9_" + piece);
                        CraftingRecipe back = crafting(helper, piece + "_from_" + block);
                        CraftingInput one = CraftingInput.of(1, 1, List.of(new ItemStack(s.block())));
                        check(back.matches(one, level), "one " + block + " does not match " + piece + "_from_" + block + " (" + s.recipes() + ")");
                        ItemStack out = back.assemble(one, level.registryAccess());
                        check(out.is(s.piece()) && out.getCount() == 9, piece + "_from_" + block + " makes " + out + ", expected nine " + piece + " (" + s.recipes() + ")");
                        rows += 2;
                    }
                    check(rows == 22, rows + " storage rows checked, expected 22");
                    LOGGER.info("{} storage_block_recipes: {} rows craft both ways", TAG, rows);
                }))
                .thenExecute(passed("storage_block_recipes"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 七, 九. beacon bases and tags

    /**
     * ModBlocks.java:1364-1422: the 11 are BlockBeaconable (isBeaconBase true, BlockBeaconable.java:15-17) or BlockHazard / BlockHazardFalling with
     * makeBeaconable() (BlockHazard.java:110-118, BlockHazardFalling.java:29-37); block_electrical_scrap is a vanilla BlockFalling (:1382), not a base.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_beacon_tag", timeoutTicks = 100)
    public static void beacon_base_membership(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    for(Storage s : storages()) check(s.block().defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS), "hbmsntm:" + path(s.block()) + " is not a beacon base, the original's is");
                    check(!NtmBlocks.BLOCK_ELECTRICAL_SCRAP.get().defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS), "block_electrical_scrap is a beacon base, the original's is not (ModBlocks.java:1382)");
                }))
                .thenExecute(passed("beacon_base_membership"))
                .thenSucceed();
    }

    /**
     * A vanilla beacon on a 3x3 of each new block (on a stone floor, so red phosphorus does not fall and the 5x5 below holds no base) reaches level 1;
     * a control beacon on a 3x3 of stone stays at 0. 1.21.1 BeaconBlockEntity.tick: the beam scan has to reach the WORLD_SURFACE height above the beacon
     * (the area is open air above), then every 80 game ticks updateBase counts the layers of BlockTags.BEACON_BASE_BLOCKS; the level is read from the
     * saved "Levels".
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_beacon_levels", timeoutTicks = 400)
    public static void beacon_levels(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "beacon_levels", () -> {
            List<Storage> all = storages();
            List<BlockPos> beacons = new ArrayList<>();
            List<String> names = new ArrayList<>();
            int[] spots = { 1, 5, 9, 13 };
            int i = 0;
            for(int x : spots) for(int z : spots) {
                if(i > all.size()) break;
                Block base = i < all.size() ? all.get(i).block() : Blocks.STONE;
                for(int dx = -1; dx <= 1; dx++) for(int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(new BlockPos(x + dx, 1, z + dz), Blocks.STONE);
                    helper.setBlock(new BlockPos(x + dx, 2, z + dz), base);
                }
                BlockPos beacon = new BlockPos(x, 3, z);
                helper.setBlock(beacon, Blocks.BEACON);
                beacons.add(beacon);
                names.add(path(base));
                i++;
            }
            check(beacons.size() == 12, beacons.size() + " beacons placed, expected 11 and the stone control");
            ServerLevel level = helper.getLevel();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        for(int k = 0; k < 11; k++) {
                            int levels = levels(level, helper.absolutePos(beacons.get(k)));
                            if(levels != 1) throw new GameTestAssertException("the beacon on " + names.get(k) + " is at level " + levels + ", waiting for 1");
                        }
                    })
                    .thenExecute(guard(() -> {
                        for(int k = 0; k < 11; k++) check(levels(level, helper.absolutePos(beacons.get(k))) == 1, "the beacon on " + names.get(k) + " left level 1");
                        int control = levels(level, helper.absolutePos(beacons.get(11)));
                        check(control == 0, "the control beacon on stone is at level " + control + ", expected 0");
                        LOGGER.info("{} beacon_levels: 11 beacons at level 1 on the new blocks, the stone control at 0 (game time {})", TAG, level.getGameTime());
                    }))
                    .thenExecute(passed("beacon_levels"))
                    .thenSucceed();
        });
    }

    private static int levels(ServerLevel level, BlockPos abs) {
        BlockEntity be = level.getBlockEntity(abs);
        check(be instanceof BeaconBlockEntity, "no beacon at " + abs.toShortString());
        return be.saveWithoutMetadata(level.registryAccess()).getInt("Levels");
    }

    /**
     * OreDictManager's .block(...) of the ten with a dictionary frame: :399 cobalt, :400 boron, :405 polymer, :406 bakelite, :408 rubber, :415
     * starmetal, :431 fluorite, :459 white phosphorus, :460 red phosphorus, :472 zirconium; NEO's counterpart is c:storage_blocks/<name> inside
     * c:storage_blocks. block_trinitite has no dictionary name (:637, :641 register glass_trinitite), so it is in no storage block tag.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_item_tags", timeoutTicks = 100)
    public static void storage_block_item_tags(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    TagKey<Item> all = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "storage_blocks"));
                    for(Storage s : storages()) {
                        ItemStack stack = new ItemStack(s.block());
                        if(s.tagName() == null) {
                            List<String> storageTags = new ArrayList<>();
                            stack.getTags().forEach(t -> { if(t.location().getPath().startsWith("storage_blocks")) storageTags.add(t.location().toString()); });
                            check(storageTags.isEmpty(), path(s.block()) + " carries " + storageTags + ", the original has no dictionary name for it");
                            continue;
                        }
                        TagKey<Item> own = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/" + s.tagName()));
                        check(stack.is(own), path(s.block()) + " is not in c:storage_blocks/" + s.tagName());
                        check(stack.is(all), path(s.block()) + " is not in c:storage_blocks");
                    }
                }))
                .thenExecute(passed("storage_block_item_tags"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 九. hazards

    /**
     * HazardRegistry.java:208: block_trinitite RADIATION trn * block = 0.1 * 10 = 1.0 (:127, :142). OreDictManager.java:459 with :870-872:
     * block_white_phosphorus HOT 5 * HazardRegistry.block = 50. The other nine and block_electrical_scrap register nothing. Placed fresh,
     * BlockHazard.onBlockAdded (BlockHazard.java:137-146) takes RADIATION * 0.1 = 0.1 and schedules an update; updateTick (:120-127) adds it to the
     * chunk and reschedules. The white phosphorus block has radiation 0: no update is scheduled and its tick adds nothing.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_block_hazards", timeoutTicks = 100)
    public static void block_hazards(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ItemStack trinitite = new ItemStack(NtmBlocks.BLOCK_TRINITITE.get());
                    float rad = HazardSystem.getHazardLevelFromStack(trinitite, HazardRegistry.RADIATION);
                    check(Math.abs(rad - 1.0F) <= 1e-6F && HazardSystem.getHazardsFromStack(trinitite).size() == 1, "block_trinitite: radiation " + rad + " in "
                            + HazardSystem.getHazardsFromStack(trinitite).size() + " entries, expected one entry of 1.0 (HazardRegistry.java:208)");
                    ItemStack white = new ItemStack(NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get());
                    float hot = HazardSystem.getHazardLevelFromStack(white, HazardRegistry.HOT);
                    check(Math.abs(hot - 50F) <= 1e-5F && HazardSystem.getHazardsFromStack(white).size() == 1, "block_white_phosphorus: hot " + hot + " in "
                            + HazardSystem.getHazardsFromStack(white).size() + " entries, expected one entry of 50 (OreDictManager.java:459, :870-872)");
                    check(Math.abs(HazardSystem.getHazardLevelFromStack(new ItemStack(NtmItems.INGOT_PHOSPHORUS.get()), HazardRegistry.HOT) - 5F) <= 1e-6F, "ingot_phosphorus is no longer HOT 5");
                    List<Block> none = new ArrayList<>();
                    for(Storage s : storages()) if(s.block() != NtmBlocks.BLOCK_TRINITITE.get() && s.block() != NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get()) none.add(s.block());
                    none.add(NtmBlocks.BLOCK_ELECTRICAL_SCRAP.get());
                    check(none.size() == 10, "expected nine storage blocks and the scrap without a hazard, got " + none.size());
                    for(Block b : none) check(HazardSystem.getHazardsFromStack(new ItemStack(b)).isEmpty(), path(b) + " carries " + HazardSystem.getHazardsFromStack(new ItemStack(b)).size() + " hazard entries, expected none");

                    check(NtmConfig.COMMON.ENABLE_CHUNK_RADS.get(), "chunk radiation is disabled in the common config; the placement check needs it");
                    ServerLevel level = helper.getLevel();
                    ChunkRadiationHandler chunkRad = ChunkRadiationManager.proxy;
                    BlockPos rel = new BlockPos(8, 2, 8);
                    BlockPos abs = helper.absolutePos(rel);
                    Block block = NtmBlocks.BLOCK_TRINITITE.get();
                    helper.setBlock(rel, block);
                    check(level.getBlockTicks().hasScheduledTick(abs, block), "a freshly placed block_trinitite scheduled no update (BlockHazard.java:144-145)");
                    float before = chunkRad.getRadiation(level, abs);
                    BlockState state = helper.getBlockState(rel);
                    state.tick(level, abs, level.random);
                    float after = chunkRad.getRadiation(level, abs);
                    check(Math.abs(after - before - 0.1F) <= 1e-5F, "one update of a placed block_trinitite moved the chunk from " + before + " to " + after + ", expected +0.1 (BlockHazard.java:123, rad 1.0 * 0.1)");

                    BlockPos wRel = new BlockPos(4, 2, 4);
                    BlockPos wAbs = helper.absolutePos(wRel);
                    Block wBlock = NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get();
                    helper.setBlock(wRel, wBlock);
                    check(!level.getBlockTicks().hasScheduledTick(wAbs, wBlock), "a placed block_white_phosphorus scheduled an update; its radiation is 0");
                    float wBefore = chunkRad.getRadiation(level, wAbs);
                    helper.getBlockState(wRel).tick(level, wAbs, level.random);
                    check(chunkRad.getRadiation(level, wAbs) == wBefore, "an update of block_white_phosphorus changed the chunk radiation");
                    helper.setBlock(rel, Blocks.AIR);
                    LOGGER.info("{} block_hazards: trinitite block 1.0 rad and +0.1 per update when placed, white phosphorus block HOT 50, ten without a hazard", TAG);
                }))
                .thenExecute(passed("block_hazards"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 七. red phosphorus

    /**
     * ModBlocks.java:1409: block_red_phosphorus is a BlockHazardFalling() (Material.sand, BlockHazardFalling.java:21-23): it falls, drops itself, and
     * sand drops for any tool, bare hand included.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_red_phosphorus", timeoutTicks = 200)
    public static void red_phosphorus_falls(GameTestHelper helper) {
        Block block = NtmBlocks.BLOCK_RED_PHOSPHORUS.get();
        BlockPos floor = new BlockPos(4, 1, 4), high = new BlockPos(4, 6, 4), landed = new BlockPos(4, 2, 4);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    BlockState state = block.defaultBlockState();
                    check(!state.requiresCorrectToolForDrops() && breaker(helper, ItemStack.EMPTY).hasCorrectToolForDrops(state), "block_red_phosphorus needs a tool; sand drops bare-handed");
                    helper.setBlock(floor, Blocks.STONE);
                    helper.setBlock(high, block);
                }))
                .thenWaitUntil(() -> check(helper.getBlockState(landed).is(block), "the red phosphorus block has not landed yet"))
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(high).isAir(), "the red phosphorus block stayed at its placed height");
                    discardItems(helper);
                    BlockPos abs = helper.absolutePos(landed);
                    check(breaker(helper, ItemStack.EMPTY).gameMode.destroyBlock(abs), "destroyBlock returned false");
                    int count = 0, other = 0;
                    for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2D))) {
                        if(e.getItem().is(block.asItem())) count += e.getItem().getCount();
                        else other++;
                    }
                    check(count == 1 && other == 0, "breaking block_red_phosphorus bare-handed left " + count + " of itself and " + other + " other item entities, expected itself once");
                    discardItems(helper);
                }))
                .thenExecute(passed("red_phosphorus_falls"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 八. material table, crucible, mould, shredder

    private record MatRow(Block block, NTMMaterial material, String source) { }

    private static List<MatRow> matRows() {
        return List.of(
                new MatRow(NtmBlocks.BLOCK_COBALT.get(), Mats.MAT_COBALT, "OreDictManager.java:399, Mats.java:130"),
                new MatRow(NtmBlocks.BLOCK_BORON.get(), Mats.MAT_BORON, "OreDictManager.java:400, Mats.java:131"),
                new MatRow(NtmBlocks.BLOCK_ZIRCONIUM.get(), Mats.MAT_ZIRCONIUM, "OreDictManager.java:472, Mats.java:134"),
                new MatRow(NtmBlocks.BLOCK_STARMETAL.get(), Mats.MAT_STAR, "OreDictManager.java:415, Mats.java:158"),
                new MatRow(NtmBlocks.BLOCK_FLUORITE.get(), Mats.MAT_FLUORITE, "OreDictManager.java:431, Mats.java:142"),
                new MatRow(NtmBlocks.BLOCK_RED_PHOSPHORUS.get(), Mats.MAT_PHOSPHORUS, "OreDictManager.java:460, Mats.java:143"),
                new MatRow(NtmBlocks.BLOCK_POLYMER.get(), Mats.MAT_POLYMER, "OreDictManager.java:405, Mats.java:177"),
                new MatRow(NtmBlocks.BLOCK_BAKELITE.get(), Mats.MAT_BAKELITE, "OreDictManager.java:406, Mats.java:178"),
                new MatRow(NtmBlocks.BLOCK_RUBBER.get(), Mats.MAT_RUBBER, "OreDictManager.java:408, Mats.java:179"));
    }

    /**
     * The original's material lookup is dictionary-driven (Mats.java:213-255: a "block" + material name is MaterialShapes.BLOCK of that material), so
     * each .block(...) of a material frame is a BLOCK row: the nine of matRows. block_white_phosphorus (P_WHITE has no material, OreDictManager.java:459)
     * and block_trinitite (no dictionary name) have none.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_material_rows", timeoutTicks = 100)
    public static void material_rows(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    for(MatRow r : matRows()) {
                        List<MaterialEntries.Entry> entries = MaterialEntries.getEntries(new ItemStack(r.block()));
                        boolean found = false;
                        for(MaterialEntries.Entry e : entries) found |= e.material() == r.material() && e.shape() == MaterialShapes.BLOCK;
                        check(found && entries.size() == 1, path(r.block()) + " has the rows " + entries + ", expected one BLOCK row of " + r.material().names[0] + " (" + r.source() + ")");
                    }
                    for(Block b : List.of(NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get(), NtmBlocks.BLOCK_TRINITITE.get())) {
                        check(MaterialEntries.getEntries(new ItemStack(b)).isEmpty(), path(b) + " has material rows " + MaterialEntries.getEntries(new ItemStack(b)) + ", expected none");
                    }
                }))
                .thenExecute(passed("material_rows"))
                .thenSucceed();
    }

    /**
     * The four smeltable ones (makeSmeltable: Mats.java:130 cobalt, :131 boron, :134 zirconium, :158 starmetal) melt in the crucible into one block's
     * worth, MaterialShapes.BLOCK = INGOT * 9 = 648 (MaterialShapes.java:55; TileEntityCrucible trySmelt puts it into the waste stack without a recipe),
     * and the block mould (ItemMold.java:77 MoldBlock 12, getOutput :192-210 and :236-243) casts the storage block of each. The five non-smeltable
     * ones (makeNonSmeltable: :142 fluorite, :143 red phosphorus, :177-179 polymer, bakelite, rubber) do not melt. The casting list (MoldItem.castingRows,
     * original CrucibleRecipes.java:251-269, SMELTABLE only at :255-256) has a block mould row for each of the four and none for the five.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_crucible_mold", timeoutTicks = 100)
    public static void crucible_and_mold(GameTestHelper helper) {
        BlockPos core = new BlockPos(4, 1, 4);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_CRUCIBLE.get(), core, Direction.NORTH);
                    MachineCrucibleBlockEntity be = SmokeTestSupport.blockEntity(helper, core, MachineCrucibleBlockEntity.class);
                    MoldItem.Mold blockMold = MoldItem.moldById(12);
                    check(blockMold != null, "no mould 12 (block)");
                    check(MaterialShapes.BLOCK.q(1) == 648, "MaterialShapes.BLOCK.q(1) is " + MaterialShapes.BLOCK.q(1) + ", expected 648");
                    for(MatRow r : matRows().subList(0, 4)) {
                        ItemStack stack = new ItemStack(r.block());
                        List<Mats.MaterialStack> mats = CopperCastingRecipes.getMaterials(stack);
                        check(mats.size() == 1 && mats.get(0).material == r.material() && mats.get(0).amount == 648, path(r.block()) + " melts into " + describe(mats) + ", expected " + r.material().names[0] + " 648");
                        be.recipeStack.clear();
                        be.wasteStack.clear();
                        for(int i = 0; i < be.slots.size(); i++) be.slots.set(i, ItemStack.EMPTY);
                        be.recipe = MachineCrucibleBlockEntity.NO_RECIPE;
                        check(be.isItemSmeltable(stack), "the crucible refuses " + path(r.block()));
                        be.slots.set(0, stack);
                        be.heat = MachineCrucibleBlockEntity.MAX_HEAT;
                        be.progress = MachineCrucibleBlockEntity.PROCESS_TIME - 1;
                        be.updateEntity();
                        check(be.slots.get(0).isEmpty(), "the crucible did not take " + path(r.block()) + " after one tick at full heat");
                        check(be.wasteStack.size() == 1 && be.wasteStack.get(0).material == r.material() && be.wasteStack.get(0).amount == 648,
                                "the crucible holds " + describe(be.wasteStack) + " after melting " + path(r.block()) + ", expected " + r.material().names[0] + " 648");
                        ItemStack cast = blockMold.getOutput(r.material());
                        check(cast.is(r.block().asItem()) && cast.getCount() == 1, "the block mould casts " + cast + " from " + r.material().names[0] + ", expected one " + path(r.block()));
                    }
                    for(MatRow r : matRows().subList(4, 9)) {
                        List<Mats.MaterialStack> mats = CopperCastingRecipes.getMaterials(new ItemStack(r.block()));
                        check(mats.isEmpty(), path(r.block()) + " melts into " + describe(mats) + ", its material is not smeltable (" + r.source() + ")");
                    }
                    // CrucibleRecipes.java:251-269: the casting list takes SMELTABLE materials only, every mould with an output
                    List<MoldItem.CastingRow> casting = MoldItem.castingRows();
                    for(int k = 0; k < matRows().size(); k++) {
                        MatRow r = matRows().get(k);
                        int found = 0;
                        for(MoldItem.CastingRow row : casting) if(row.mold() == blockMold && row.output().is(r.block().asItem())) found++;
                        boolean smeltable = k < 4;
                        check(found == (smeltable ? 1 : 0), "castingRows holds " + found + " block mould rows for " + path(r.block()) + ", expected " + (smeltable ? 1 : 0) + " (CrucibleRecipes.java:255-256)");
                        if(smeltable) for(MoldItem.CastingRow row : casting) if(row.mold() == blockMold && row.output().is(r.block().asItem()))
                            check(row.material() == r.material() && row.cost() == 648, "the block mould row of " + path(r.block()) + " is " + row.material().names[0] + " cost " + row.cost() + ", expected " + r.material().names[0] + " 648");
                    }
                    be.wasteStack.clear();
                    be.heat = 0;
                    be.progress = 0;
                }))
                .thenExecute(passed("crucible_and_mold"))
                .thenSucceed();
    }

    private static String describe(List<Mats.MaterialStack> stacks) {
        List<String> out = new ArrayList<>();
        for(Mats.MaterialStack s : stacks) out.add(s.material.names[0] + " " + s.amount);
        return out.toString();
    }

    /**
     * ShredderRecipes.java:67-81: a "block" dictionary name shreds into its material's dust, 9 of it, or 4 when the material has neither ingot nor gem
     * (getDustByName / getIngotOrGemByName :360-389); no dust (scrap) means no row. Cobalt, boron, zirconium, polymer and bakelite have an ingot: 9
     * dust; fluorite (dust "fluorite", no ingot or gem) and red phosphorus (dust powder_fire, no ingot) give 4. Starmetal and rubber have no dust,
     * white phosphorus has no dust either (OreDictManager.java:459), and block_trinitite has no dictionary name: no row for those four.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11h_shredder", timeoutTicks = 100)
    public static void shredder_rows(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    Object[][] rows = { { NtmBlocks.BLOCK_COBALT.get(), NtmItems.POWDER_COBALT.get(), 9 }, { NtmBlocks.BLOCK_BORON.get(), NtmItems.POWDER_BORON.get(), 9 },
                            { NtmBlocks.BLOCK_ZIRCONIUM.get(), NtmItems.POWDER_ZIRCONIUM.get(), 9 }, { NtmBlocks.BLOCK_POLYMER.get(), NtmItems.POWDER_POLYMER.get(), 9 },
                            { NtmBlocks.BLOCK_BAKELITE.get(), NtmItems.POWDER_BAKELITE.get(), 9 }, { NtmBlocks.BLOCK_FLUORITE.get(), NtmItems.FLUORITE.get(), 4 },
                            { NtmBlocks.BLOCK_RED_PHOSPHORUS.get(), NtmItems.POWDER_FIRE.get(), 4 } };
                    for(Object[] row : rows) {
                        ItemStack in = new ItemStack((Block) row[0]);
                        check(ShredderRecipes.hasRecipe(in), path((Block) row[0]) + " has no shredder row");
                        ItemStack out = ShredderRecipes.getShredderResult(in);
                        check(out.is((Item) row[1]) && out.getCount() == (int) row[2], path((Block) row[0]) + " shreds into " + out + ", expected " + row[2] + " " + path((Item) row[1]) + " (ShredderRecipes.java:67-81)");
                    }
                    for(Block b : List.of(NtmBlocks.BLOCK_STARMETAL.get(), NtmBlocks.BLOCK_RUBBER.get(), NtmBlocks.BLOCK_WHITE_PHOSPHORUS.get(), NtmBlocks.BLOCK_TRINITITE.get())) {
                        check(!ShredderRecipes.hasRecipe(new ItemStack(b)), path(b) + " has a shredder row; the original has none for it");
                    }
                }))
                .thenExecute(passed("shredder_rows"))
                .thenSucceed();
    }
}
