package com.hbm.gametest;

import com.hbm.blockentity.bomb.LaunchPadBaseBlockEntity;
import com.hbm.blockentity.bomb.LaunchPadBlockEntity;
import com.hbm.blockentity.machine.MachineAssemblyMachineBlockEntity;
import com.hbm.blockentity.machine.MachineFurnaceCombinationBlockEntity;
import com.hbm.blockentity.machine.MachinePressBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.BobbleBlock;
import com.hbm.blocks.generic.BobbleBlock.BobbleType;
import com.hbm.blocks.generic.PlushieBlock;
import com.hbm.blocks.generic.PlushieBlock.PlushieType;
import com.hbm.entity.missile.MissileBase;
import com.hbm.interfaces.IBomb.BombReturnCode;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.items.NtmItems;
import com.hbm.items.machine.BlueprintFolderItem;
import com.hbm.items.machine.BlueprintsItem;
import com.hbm.items.weapon.MissileItem;
import com.hbm.main.NuclearTechMod;
import com.hbm.world.feature.ColtanDepositFeature;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side core-behaviour tests for Goal33G section 1 (materials and basic machines): one test per feature that had no GameTest asserting
 * what the feature does. Same template and conventions as {@link Goal33EGameTests}; every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per test as file:line; machine timings are replayed from the original's formulas
 * rather than read back from NEO.
 * <p>
 * Real classes and state: the crafting and smelting recipes the server loaded through its RecipeManager, the press, combination furnace and
 * assembler block entities driven through their own updateEntity (unplaced, as Goal32SGameTests.press does, so the count of updates is exact),
 * a placed launch pad ticked by the level, NeoForge FakePlayers using items through ServerPlayerGameMode, the shredder and chemical plant
 * recipe tables, and the coltan deposit's centre function.
 * Not evidence: anything the client draws or plays, a dedicated server with real players, saved-world upgrades, real world generation of the
 * coltan deposit, the missile's flight, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33GMaterialsGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33g-mat]";
    /** An empty crafting cell. */
    private static final ItemLike E = null;

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    /** A 3x3 grid, row-major, null cells empty; the first recipe the RecipeManager finds for it, assembled, or EMPTY. */
    private static ItemStack craft(GameTestHelper helper, ItemLike... cells) {
        check(cells.length == 9, "a grid needs 9 cells, got " + cells.length);
        List<ItemStack> items = new ArrayList<>();
        for(ItemLike cell : cells) items.add(cell == null ? ItemStack.EMPTY : new ItemStack(cell));
        CraftingInput input = CraftingInput.of(3, 3, items);
        ServerLevel level = helper.getLevel();
        Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        return found.map(h -> h.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static void crafts(GameTestHelper helper, String what, ItemLike result, int count, ItemLike... cells) {
        ItemStack out = craft(helper, cells);
        check(out.is(result.asItem()) && out.getCount() == count, what + " crafts " + out + ", expected " + count + " x " + result.asItem());
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(0.5, 2, 0.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    /** The real server-side right-click of {@code stack} on face {@code face} of {@code abs} at {@code hit}. */
    private static void useOn(FakePlayer p, ItemStack stack, BlockPos abs, Direction face, Vec3 hit) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, p.serverLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, abs, false));
    }

    private static List<ItemStack> drops(ServerLevel level, BlockPos abs, Item item) {
        List<ItemStack> out = new ArrayList<>();
        for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1.5))) if(e.getItem().is(item)) out.add(e.getItem());
        return out;
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    private static int count(FakePlayer p, Item item) {
        int n = 0;
        for(int i = 0; i < p.getInventory().getContainerSize(); i++) if(p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    // TileEntityMachinePress.java:26-36 (maxSpeed 400, progressAtMax 25, maxPress 200) and :52-140: a cold press with one coal (1600 burn ticks)
    // loads the coal on update 1, then speeds up by 1 per update and completes its first stroke on update 88 (derivation in
    // Goal32SGameTests.PLATE_TICKS, from the same original lines; the stroke timing does not depend on the recipe).
    private static final int FIRST_STROKE = 88;

    /** Runs a cold press with one coal through its first stroke and returns the output slot; checks nothing comes out before update 88. */
    private static ItemStack pressOnce(GameTestHelper helper, String what, Item stamp, ItemStack input) {
        BlockPos abs = helper.absolutePos(new BlockPos(3, 2, 3));
        MachinePressBlockEntity be = new MachinePressBlockEntity(abs, NtmBlocks.MACHINE_PRESS.get().defaultBlockState());
        be.setLevel(helper.getLevel());
        be.slots.set(0, new ItemStack(Items.COAL));
        be.slots.set(1, new ItemStack(stamp));
        be.slots.set(2, input.copy());
        int before = input.getCount();
        for(int tick = 1; tick <= FIRST_STROKE; tick++) {
            be.updateEntity();
            if(tick < FIRST_STROKE) check(be.slots.get(3).isEmpty(), what + ": the press output " + be.slots.get(3) + " on update " + tick + ", before the first stroke ends on update 88");
        }
        check(be.slots.get(2).getCount() == before - 1, what + ": " + be.slots.get(2).getCount() + " inputs left after the stroke, expected " + (before - 1) + " (decrStackSize(2, 1), TileEntityMachinePress.java:104)");
        return be.slots.get(3).copy();
    }

    /** Original ModuleMachineBase.java:120-124 with speed 1: progress += min(1 / duration, 1) per powered update until it reaches 1. */
    private static int updatesToComplete(int duration) {
        double progress = 0D;
        int updates = 0;
        while(progress < 1D) {
            progress += Math.min(1D / duration, 1D);
            updates++;
        }
        return updates;
    }

    private static MachineAssemblyMachineBlockEntity assembler(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(new BlockPos(5, 2, 5));
        MachineAssemblyMachineBlockEntity be = new MachineAssemblyMachineBlockEntity(abs, NtmBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState());
        be.setLevel(helper.getLevel());
        return be;
    }

    /**
     * Runs one assembler cycle (no upgrades, so speed 1 and power multiplier 1, TileEntityMachineAssemblyMachine.java:108-118) and checks it update by
     * update against the original: each powered update drains exactly {@code powerPerTick} (ModuleMachineBase.java:120) and adds 1 / duration to the
     * progress (:121-122); on the update the progress reaches 1 the inputs are used up and the output is in slot 16 (:124-126, the module's
     * itemOutput(16)); with no inputs left canProcess fails and the progress is 0 (:128-129).
     */
    private static MachineAssemblyMachineBlockEntity runAssembler(GameTestHelper helper, String recipe, int duration, long powerPerTick, ItemStack[] inputs, ItemStack expected) {
        MachineAssemblyMachineBlockEntity be = assembler(helper);
        be.assemblerModule.recipe = recipe;
        for(int i = 0; i < inputs.length; i++) be.slots.set(4 + i, inputs[i].copy());
        long start = 2L * duration * powerPerTick + 1_000L;
        be.power = start;
        int done = updatesToComplete(duration);
        double progress = 0D;
        for(int t = 1; t <= done; t++) {
            be.updateEntity();
            check(be.power == start - t * powerPerTick, recipe + " update " + t + ": power " + be.power + ", expected " + (start - t * powerPerTick) + " (" + powerPerTick + " HE per update)");
            if(t < done) {
                progress += Math.min(1D / duration, 1D);
                check(be.assemblerModule.progress == progress, recipe + " update " + t + ": progress " + be.assemblerModule.progress + ", expected " + progress);
                check(be.slots.get(16).isEmpty(), recipe + " update " + t + ": output " + be.slots.get(16) + " before update " + done);
                for(int i = 0; i < inputs.length; i++) check(be.slots.get(4 + i).getCount() == inputs[i].getCount(), recipe + " update " + t + ": input slot " + (4 + i) + " holds " + be.slots.get(4 + i));
            }
        }
        ItemStack out = be.slots.get(16);
        check(out.is(expected.getItem()) && out.getCount() == expected.getCount(), recipe + ": after " + done + " updates the output is " + out + ", expected " + expected);
        for(int i = 0; i < inputs.length; i++) check(be.slots.get(4 + i).isEmpty(), recipe + ": input slot " + (4 + i) + " still holds " + be.slots.get(4 + i));
        check(be.assemblerModule.progress == 0D, recipe + ": progress " + be.assemblerModule.progress + " after the cycle with no inputs left, expected 0");
        long after = be.power;
        be.updateEntity();
        check(be.power == after && be.assemblerModule.progress == 0D, recipe + ": an update without inputs drained " + (after - be.power) + " HE or made progress " + be.assemblerModule.progress);
        LOGGER.info("{} {}: {} updates of {} HE, output {}", TAG, recipe, done, powerPerTick, out);
        return be;
    }

    // ---------------------------------------------------------------- fireclay

    /**
     * MineralRecipes.java:423-425: 3 clay balls + aluminium dust -> 4 fireclay, 3 clay balls + aluminium ore -> 4, 2 clay balls + limestone + any
     * sand -> 4. SmeltingRecipes.java:120: fireclay smelts to one firebrick ingot for 0.1 xp (the 1.7.10 furnace cooks every item for 200 ticks).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_fireclay", timeoutTicks = 100)
    public static void fireclay_recipes(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    Item clay = Items.CLAY_BALL;
                    crafts(helper, "3 clay + aluminium dust", NtmItems.BALL_FIRECLAY.get(), 4, clay, clay, clay, NtmItems.POWDER_ALUMINIUM.get(), E, E, E, E, E);
                    crafts(helper, "3 clay + aluminium ore", NtmItems.BALL_FIRECLAY.get(), 4, clay, NtmBlocks.ORE_ALUMINIUM.get(), clay, E, clay, E, E, E, E);
                    crafts(helper, "2 clay + limestone + sand", NtmItems.BALL_FIRECLAY.get(), 4, clay, clay, NtmBlocks.RESOURCE_LIMESTONE.get(), Items.SAND, E, E, E, E, E);
                    crafts(helper, "2 clay + limestone + red sand", NtmItems.BALL_FIRECLAY.get(), 4, E, clay, E, Items.RED_SAND, clay, NtmBlocks.RESOURCE_LIMESTONE.get(), E, E, E);
                    // the counts are exact: two clay balls with aluminium dust is no fireclay recipe
                    ItemStack short1 = craft(helper, clay, clay, NtmItems.POWDER_ALUMINIUM.get(), E, E, E, E, E, E);
                    check(!short1.is(NtmItems.BALL_FIRECLAY.get()), "2 clay + aluminium dust crafts " + short1 + ", the original needs 3 clay (MineralRecipes.java:423)");

                    ServerLevel level = helper.getLevel();
                    SingleRecipeInput in = new SingleRecipeInput(new ItemStack(NtmItems.BALL_FIRECLAY.get()));
                    Optional<RecipeHolder<SmeltingRecipe>> smelt = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, in, level);
                    check(smelt.isPresent(), "fireclay has no smelting recipe (SmeltingRecipes.java:120)");
                    SmeltingRecipe recipe = smelt.get().value();
                    ItemStack brick = recipe.assemble(in, level.registryAccess());
                    check(brick.is(NtmItems.INGOT_FIREBRICK.get()) && brick.getCount() == 1, "fireclay smelts to " + brick + ", expected 1 x ingot_firebrick");
                    check(recipe.getExperience() == 0.1F, "fireclay smelting gives " + recipe.getExperience() + " xp, expected 0.1");
                    check(recipe.getCookingTime() == 200, "fireclay smelts in " + recipe.getCookingTime() + " ticks, expected the furnace's 200");
                }))
                .thenExecute(passed("fireclay_recipes"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- electrical components

    /**
     * CraftingManager.java:113-114: glass pane / tungsten or carbon fine wire / polymer plate -> 1 vacuum tube; :116-117 polymer plate / niobium
     * nugget / aluminium or copper fine wire -> 1 capacitor; :118-119 "IAI", "W W" with aluminium dust -> 2 capacitors; :120-121 the tantalium
     * nugget -> 1 tantalium capacitor; :122 polymer plate over copper plate -> 1 printed circuit board; :123 over gold plate -> 4.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_electrical", timeoutTicks = 100)
    public static void electrical_component_recipes(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    Item poly = NtmItems.PLATE_POLYMER.get();
                    Item cuWire = NtmItems.WIRE_COPPER.get();
                    Item alWire = NtmItems.WIRE_ALUMINIUM.get();
                    crafts(helper, "glass pane / tungsten wire / polymer", NtmItems.CIRCUIT_VACUUM_TUBE.get(), 1,
                            E, Items.GLASS_PANE, E, E, NtmItems.WIRE_TUNGSTEN.get(), E, E, poly, E);
                    crafts(helper, "glass pane / carbon wire / polymer", NtmItems.CIRCUIT_VACUUM_TUBE.get(), 1,
                            E, Items.GLASS_PANE, E, E, NtmItems.WIRE_CARBON.get(), E, E, poly, E);
                    for(Item wire : new Item[] { alWire, cuWire }) {
                        crafts(helper, "polymer / niobium nugget / " + wire, NtmItems.CIRCUIT_CAPACITOR.get(), 1,
                                poly, E, E, NtmItems.NUGGET_NIOBIUM.get(), E, E, wire, E, E);
                        crafts(helper, "polymer, aluminium dust, polymer / " + wire + " _ " + wire, NtmItems.CIRCUIT_CAPACITOR.get(), 2,
                                poly, NtmItems.POWDER_ALUMINIUM.get(), poly, wire, E, wire, E, E, E);
                        crafts(helper, "polymer / tantalium nugget / " + wire, NtmItems.CIRCUIT_TANTALIUM_CAPACITOR.get(), 1,
                                E, E, poly, E, E, NtmItems.NUGGET_TANTALIUM.get(), E, E, wire);
                    }
                    crafts(helper, "polymer over copper plate", NtmItems.CIRCUIT_PRINTED_BOARD.get(), 1, poly, E, E, NtmItems.PLATE_COPPER.get(), E, E, E, E, E);
                    crafts(helper, "polymer over gold plate", NtmItems.CIRCUIT_PRINTED_BOARD.get(), 4, E, poly, E, E, NtmItems.PLATE_GOLD.get(), E, E, E, E);
                    // the shapes are not shapeless: copper plate over polymer is no circuit board
                    ItemStack upside = craft(helper, NtmItems.PLATE_COPPER.get(), E, E, poly, E, E, E, E, E);
                    check(!upside.is(NtmItems.CIRCUIT_PRINTED_BOARD.get()), "copper plate over polymer crafts " + upside + ", the original's shape is \"I\", \"P\" (CraftingManager.java:122)");
                }))
                .thenExecute(passed("electrical_component_recipes"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- basic assembly

    /**
     * AssemblyMachineRecipes.java:259-260: ass.shredder, setup(100, 100): 8 steel plates, 4 copper plates and 2 motors make one shredder in 100
     * ticks at 100 HE per tick. Driven through the assembler's own update (TileEntityMachineAssemblyMachine.java:90-127, module
     * ModuleMachineBase.java:117-131 and :188-208). Then the two refusals: below the recipe's power (ModuleMachineBase.java:67) and with a full output
     * slot (:104) nothing is drained and the progress stays 0 (:206-207).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_assembly", timeoutTicks = 100)
    public static void assembler_shredder_cycle(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ItemStack[] inputs = { new ItemStack(NtmItems.PLATE_STEEL.get(), 8), new ItemStack(NtmItems.PLATE_COPPER.get(), 4), new ItemStack(NtmItems.MOTOR.get(), 2) };
                    MachineAssemblyMachineBlockEntity be = runAssembler(helper, "ass.shredder", 100, 100L, inputs, new ItemStack(NtmBlocks.MACHINE_SHREDDER.get()));

                    // below the recipe's 100 HE: no update happens
                    be.slots.set(16, ItemStack.EMPTY);
                    for(int i = 0; i < inputs.length; i++) be.slots.set(4 + i, inputs[i].copy());
                    be.power = 99L;
                    be.updateEntity();
                    check(be.power == 99L && be.assemblerModule.progress == 0D, "with 99 HE the assembler drained to " + be.power + " and made progress " + be.assemblerModule.progress);
                    check(be.slots.get(4).getCount() == 8, "with 99 HE the steel plates went to " + be.slots.get(4));

                    // a full output slot: no update happens
                    be.power = 21_000L;
                    ItemStack full = new ItemStack(NtmBlocks.MACHINE_SHREDDER.get());
                    full.setCount(full.getMaxStackSize());
                    be.slots.set(16, full);
                    be.updateEntity();
                    check(be.power == 21_000L && be.assemblerModule.progress == 0D, "with a full output the assembler drained to " + be.power + " and made progress " + be.assemblerModule.progress);
                }))
                .thenExecute(passed("assembler_shredder_cycle"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- basic thermal processing

    /**
     * TileEntityFurnaceCombination.java:38 (processTime 20_000), :41 (maxHeat 100_000), :70-118 and :170-195. Without a heat source below, tryPullHeat
     * loses max(heat / 1000, 1) per update unless the heat is at maxHeat (:172, :194); then burn = heat / 100, progress += burn, heat -= burn (:74-79);
     * at progress >= 20_000 the progress drops by 20_000, the coal becomes one coal coke and 100 mB coal creosote, and one coal is used up
     * (:81-106, CombinationRecipes.java:41). Without a recipe the progress is 0 and only the heat loss happens (:115-117).
     * The heat is put in through the public field: a heater below would only change where the heat comes from.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_thermal", timeoutTicks = 100)
    public static void combination_furnace_coke(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    BlockPos abs = helper.absolutePos(new BlockPos(8, 3, 8));
                    MachineFurnaceCombinationBlockEntity be = new MachineFurnaceCombinationBlockEntity(abs, NtmBlocks.FURNACE_COMBINATION.get().defaultBlockState());
                    be.setLevel(helper.getLevel());
                    be.slots.set(MachineFurnaceCombinationBlockEntity.SLOT_INPUT, new ItemStack(Items.COAL, 2));
                    be.heat = 100_000;
                    int heat = 100_000;
                    int progress = 0;
                    int doneAt = -1;
                    for(int t = 1; t <= 200 && doneAt < 0; t++) {
                        be.updateEntity();
                        if(heat < 100_000) heat = Math.max(heat - Math.max(heat / 1000, 1), 0);
                        int burn = heat / 100;
                        if(burn > 0) {
                            progress += burn;
                            heat -= burn;
                            if(progress >= 20_000) {
                                progress -= 20_000;
                                doneAt = t;
                            }
                        }
                        check(be.heat == heat && be.progress == progress, "update " + t + ": heat " + be.heat + " progress " + be.progress + ", expected heat " + heat + " progress " + progress);
                        if(doneAt < 0) check(be.slots.get(MachineFurnaceCombinationBlockEntity.SLOT_OUTPUT).isEmpty(), "update " + t + ": output before the progress reached 20000");
                    }
                    check(doneAt > 0, "the furnace never finished a coal in 200 updates");
                    ItemStack coke = be.slots.get(MachineFurnaceCombinationBlockEntity.SLOT_OUTPUT);
                    check(coke.is(NtmItems.COKE_COAL.get()) && coke.getCount() == 1, "the output is " + coke + ", expected 1 x coal coke");
                    check(be.slots.get(MachineFurnaceCombinationBlockEntity.SLOT_INPUT).getCount() == 1, "the input holds " + be.slots.get(MachineFurnaceCombinationBlockEntity.SLOT_INPUT) + ", expected 1 coal left");
                    check(be.tank.getTankType() == Fluids.COALCREOSOTE && be.tank.getFill() == 100, "the tank holds " + be.tank.getFill() + " mB of " + be.tank.getTankType() + ", expected 100 mB coal creosote");

                    // no recipe: progress 0, the heat loss alone
                    MachineFurnaceCombinationBlockEntity idle = new MachineFurnaceCombinationBlockEntity(abs, NtmBlocks.FURNACE_COMBINATION.get().defaultBlockState());
                    idle.setLevel(helper.getLevel());
                    idle.slots.set(MachineFurnaceCombinationBlockEntity.SLOT_INPUT, new ItemStack(Items.STONE));
                    idle.heat = 50_000;
                    idle.progress = 5_000;
                    idle.updateEntity();
                    check(idle.progress == 0 && idle.heat == 49_950, "stone: progress " + idle.progress + " heat " + idle.heat + ", expected 0 and 50000 - 50 = 49950");
                    LOGGER.info("{} combination_furnace_coke: one coal finished on update {} from 100000 heat", TAG, doneAt);
                }))
                .thenExecute(passed("combination_furnace_coke"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- basic carbon materials

    /**
     * PressRecipes.java:68: ANY_COKE.gem() + the flat stamp -> one graphite ingot; :89-93: the WIRE stamp turns one ingot of every material with the
     * WIRE shape into 8 fine wire, and MAT_CARBON (Mats.java:67, setAutogen(WIRE, ...)) has ingotCarbon = ingot_graphite (OreDictManager.java:403),
     * so graphite + the wire stamp -> 8 carbon wire. Each through a real press stroke (TileEntityMachinePress.java:97-104).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_carbon", timeoutTicks = 100)
    public static void carbon_press_outputs(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    for(Item coke : new Item[] { NtmItems.COKE_COAL.get(), NtmItems.COKE_LIGNITE.get(), NtmItems.COKE_PETROLEUM.get() }) {
                        ItemStack out = pressOnce(helper, coke + " + flat stamp", NtmItems.STAMP_IRON_FLAT.get(), new ItemStack(coke, 2));
                        check(out.is(NtmItems.INGOT_GRAPHITE.get()) && out.getCount() == 1, coke + " + flat stamp presses " + out + ", expected 1 x ingot_graphite");
                    }
                    ItemStack wire = pressOnce(helper, "graphite + wire stamp", NtmItems.STAMP_IRON_WIRE.get(), new ItemStack(NtmItems.INGOT_GRAPHITE.get(), 2));
                    check(wire.is(NtmItems.WIRE_CARBON.get()) && wire.getCount() == 8, "graphite + wire stamp presses " + wire + ", expected 8 x wire_carbon");
                }))
                .thenExecute(passed("carbon_press_outputs"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- blueprints

    /**
     * ItemBlueprintFolder.java:49-66: right-clicking a booklet on the server takes one booklet and gives a blueprint for a pool with the booklet's
     * prefix (meta 0 alt., 1 discover.); with no such pool nothing happens. The booklet stacks to 1 (:25).
     * ItemBlueprints.java:68-100: a blueprint copies itself for one paper: outside creative the held stack grows by one (:84-86); without paper
     * (:75) or for a secret. pool (:74) nothing happens.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_blueprints", timeoutTicks = 100)
    public static void blueprint_folder_and_copy(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    Item folder = NtmItems.BLUEPRINT_FOLDER.get();
                    Item blueprints = NtmItems.BLUEPRINTS.get();
                    String[] prefixes = { GenericRecipes.POOL_PREFIX_ALT, GenericRecipes.POOL_PREFIX_DISCOVER };
                    check(!BlueprintFolderItem.getPools(0).isEmpty(), "no alt. blueprint pool is registered");
                    check(!BlueprintFolderItem.getPools(1).isEmpty(), "no discover. blueprint pool is registered");
                    String altPool = null;
                    for(int meta = 0; meta < 2; meta++) {
                        FakePlayer p = player(helper, "folder" + meta);
                        ItemStack booklet = MetaHelper.newStack(folder, meta);
                        check(booklet.getMaxStackSize() == 1, "the booklet stacks to " + booklet.getMaxStackSize() + ", expected 1 (ItemBlueprintFolder.java:25)");
                        p.setItemInHand(InteractionHand.MAIN_HAND, booklet);
                        p.gameMode.useItem(p, level, booklet, InteractionHand.MAIN_HAND);
                        List<String> pools = BlueprintFolderItem.getPools(meta);
                        check(count(p, folder) == 0, "meta " + meta + ": " + count(p, folder) + " booklets left, expected the booklet used up");
                        check(count(p, blueprints) == 1, "meta " + meta + ": " + count(p, blueprints) + " blueprints, expected 1");
                        String pool = null;
                        for(int i = 0; i < p.getInventory().getContainerSize(); i++) {
                            ItemStack s = p.getInventory().getItem(i);
                            if(s.is(blueprints)) pool = BlueprintsItem.grabPool(s);
                        }
                        check(pool != null && pool.startsWith(prefixes[meta]) && pools.contains(pool), "meta " + meta + " gave the pool " + pool + ", expected one of " + pools);
                        if(meta == 0) altPool = pool;
                    }

                    // copying: one paper, the held stack grows by one
                    FakePlayer c = player(helper, "copier");
                    ItemStack held = BlueprintsItem.make(altPool);
                    c.setItemInHand(InteractionHand.MAIN_HAND, held);
                    c.getInventory().setItem(9, new ItemStack(Items.PAPER, 2));
                    c.gameMode.useItem(c, level, held, InteractionHand.MAIN_HAND);
                    ItemStack after = c.getMainHandItem();
                    check(after.is(blueprints) && after.getCount() == 2 && altPool.equals(BlueprintsItem.grabPool(after)), "after copying the hand holds " + after + ", expected 2 blueprints of " + altPool);
                    check(count(c, Items.PAPER) == 1, count(c, Items.PAPER) + " paper left, expected 1");
                    // no paper: nothing
                    c.getInventory().setItem(9, ItemStack.EMPTY);
                    c.gameMode.useItem(c, level, c.getMainHandItem(), InteractionHand.MAIN_HAND);
                    check(c.getMainHandItem().getCount() == 2 && count(c, blueprints) == 2, "without paper the blueprint copied itself: " + c.getMainHandItem());
                    // a secret pool is never copied: secret.psalm is the original's secret pool (AssemblyMachineRecipes.java:937-939); NEO does not
                    // register it, and the copy rule reads only the pool name's prefix (ItemBlueprints.java:74)
                    ItemStack secret = BlueprintsItem.make(GenericRecipes.POOL_PREFIX_SECRET + "psalm");
                    c.setItemInHand(InteractionHand.MAIN_HAND, secret);
                    c.getInventory().setItem(9, new ItemStack(Items.PAPER, 2));
                    c.gameMode.useItem(c, level, secret, InteractionHand.MAIN_HAND);
                    check(c.getMainHandItem().getCount() == 1 && count(c, Items.PAPER) == 2, "a secret blueprint copied: hand " + c.getMainHandItem() + ", paper " + count(c, Items.PAPER));
                    LOGGER.info("{} blueprint_folder_and_copy: alt. booklet gave {}", TAG, altPool);
                }))
                .thenExecute(passed("blueprint_folder_and_copy"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- concrete

    /**
     * PowderRecipes.java:36: limestone dust + 3 clay balls -> 4 cement. CraftingManager.java:363: 2x2 smooth concrete -> 4 concrete; :365-366: a ring of
     * four smooth concrete or concrete around a clay ball -> 4 concrete bricks.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_concrete", timeoutTicks = 100)
    public static void concrete_recipes(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    Item clay = Items.CLAY_BALL;
                    crafts(helper, "limestone dust + 3 clay", NtmItems.POWDER_CEMENT.get(), 4, clay, NtmItems.POWDER_LIMESTONE.get(), clay, E, clay, E, E, E, E);
                    ItemLike smooth = NtmBlocks.CONCRETE_SMOOTH.get();
                    crafts(helper, "2x2 smooth concrete", NtmBlocks.CONCRETE.get(), 4, smooth, smooth, E, smooth, smooth, E, E, E, E);
                    crafts(helper, "smooth concrete ring around clay", NtmBlocks.BRICK_CONCRETE.get(), 4, E, smooth, E, smooth, clay, smooth, E, smooth, E);
                    ItemLike concrete = NtmBlocks.CONCRETE.get();
                    crafts(helper, "concrete ring around clay", NtmBlocks.BRICK_CONCRETE.get(), 4, E, concrete, E, concrete, clay, concrete, E, concrete, E);
                }))
                .thenExecute(passed("concrete_recipes"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- steel structures

    /**
     * CraftingManager.java:459: a column of three steel ingots -> 8 steel beams; :464: a column of three steel scaffolds -> 8; :466: 2x2 steel beams
     * -> 4 steel grates. DecoBlock.java:125-127 and :140-143: the beam's bounds and collision box are the 2/16 column 7/16..9/16, full height.
     * BlockGrate.java:67-85: a grate of meta m is the slab y = m/8 .. m/8 + 1/8, for bounds and collision;
     * :94-103: placed on the bottom face of a block it is meta 7, on the top face meta 0, on a side face floor(hitY * 8).
     * Not covered: meta 9 (the slab -1/8 .. 0, :68) and meta 8, which only the sneaking placement of :105-123 sets; the player here does not sneak.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_steel", timeoutTicks = 100)
    public static void steel_beam_and_grate(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    Item steel = NtmItems.INGOT_STEEL.get();
                    crafts(helper, "a column of steel ingots", NtmBlocks.STEEL_BEAM.get(), 8, E, steel, E, E, steel, E, E, steel, E);
                    ItemLike scaffold = NtmBlocks.STEEL_SCAFFOLD.get();
                    crafts(helper, "a column of steel scaffolds", NtmBlocks.STEEL_BEAM.get(), 8, scaffold, E, E, scaffold, E, E, scaffold, E, E);
                    ItemLike beam = NtmBlocks.STEEL_BEAM.get();
                    crafts(helper, "2x2 steel beams", NtmBlocks.STEEL_GRATE.get(), 4, E, beam, beam, E, beam, beam, E, E, E);

                    BlockPos beamRel = new BlockPos(2, 2, 2);
                    helper.setBlock(beamRel, NtmBlocks.STEEL_BEAM.get().defaultBlockState());
                    BlockPos beamAbs = helper.absolutePos(beamRel);
                    BlockState beamState = level.getBlockState(beamAbs);
                    AABB shape = beamState.getShape(level, beamAbs).bounds();
                    AABB collision = beamState.getCollisionShape(level, beamAbs).bounds();
                    AABB column = new AABB(7 / 16D, 0D, 7 / 16D, 9 / 16D, 1D, 9 / 16D);
                    check(same(shape, column) && same(collision, column), "the steel beam's shape is " + shape + " and collision " + collision + ", expected " + column);

                    // grates placed by a player on the faces of a stone block
                    FakePlayer p = player(helper, "grate");
                    BlockPos stoneRel = new BlockPos(8, 3, 8);
                    helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
                    BlockPos stone = helper.absolutePos(stoneRel);
                    Vec3 c = Vec3.atCenterOf(stone);
                    Hit[] hits = {
                            new Hit(Direction.UP, c.add(0, 0.5, 0), stone.above(), 0),
                            new Hit(Direction.DOWN, c.add(0, -0.5, 0), stone.below(), 7),
                            new Hit(Direction.NORTH, new Vec3(c.x, stone.getY() + 0.3, stone.getZ()), stone.north(), 2),
                            new Hit(Direction.SOUTH, new Vec3(c.x, stone.getY() + 0.55, stone.getZ() + 1), stone.south(), 4),
                            new Hit(Direction.EAST, new Vec3(stone.getX() + 1, stone.getY() + 0.9, c.z), stone.east(), 7),
                            new Hit(Direction.WEST, new Vec3(stone.getX(), stone.getY() + 0.05, c.z), stone.west(), 0) };
                    for(Hit h : hits) {
                        useOn(p, new ItemStack(NtmBlocks.STEEL_GRATE.get()), stone, h.face(), h.at());
                        BlockState placed = level.getBlockState(h.placed());
                        check(placed.is(NtmBlocks.STEEL_GRATE.get()), "clicking the " + h.face() + " face placed " + placed + ", expected a steel grate");
                        AABB box = placed.getShape(level, h.placed()).bounds();
                        AABB coll = placed.getCollisionShape(level, h.placed()).bounds();
                        AABB slab = new AABB(0D, h.meta() * 0.125D, 0D, 1D, h.meta() * 0.125D + 0.125D, 1D);
                        check(same(box, slab) && same(coll, slab), "the " + h.face() + " grate's shape is " + box + " / collision " + coll + ", expected meta " + h.meta() + ": " + slab);
                        level.setBlockAndUpdate(h.placed(), Blocks.AIR.defaultBlockState());
                    }
                }))
                .thenExecute(passed("steel_beam_and_grate"))
                .thenSucceed();
    }

    /** A click on {@code face} at {@code at}, the cell the grate goes to and the original meta it gets. */
    private record Hit(Direction face, Vec3 at, BlockPos placed, int meta) { }

    private static boolean same(AABB a, AABB b) {
        double e = 1e-9;
        return Math.abs(a.minX - b.minX) < e && Math.abs(a.minY - b.minY) < e && Math.abs(a.minZ - b.minZ) < e
                && Math.abs(a.maxX - b.maxX) < e && Math.abs(a.maxY - b.maxY) < e && Math.abs(a.maxZ - b.maxZ) < e;
    }

    // ---------------------------------------------------------------- silicon chips

    /**
     * The silicon chain: MineralRecipes.java:153 with addBillet :510-512: "###", "###" of silicon nuggets -> 1 silicon billet; PressRecipes.java:96:
     * the billet + the CIRCUIT stamp -> one printed silicon wafer (circuit SILICON) on a real press stroke; AssemblyMachineRecipes.java:127-128:
     * ass.chip, setup(50, 250): polymer plate + the wafer + gold fine wire -> one microchip in 50 ticks at 250 HE per tick, run in the assembler.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_silicon", timeoutTicks = 100)
    public static void silicon_chip_chain(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    Item n = NtmItems.NUGGET_SILICON.get();
                    crafts(helper, "two rows of three silicon nuggets", NtmItems.BILLET_SILICON.get(), 1, n, n, n, n, n, n, E, E, E);
                    ItemStack wafer = pressOnce(helper, "silicon billet + circuit stamp", NtmItems.STAMP_IRON_CIRCUIT.get(), new ItemStack(NtmItems.BILLET_SILICON.get(), 1));
                    check(wafer.is(NtmItems.CIRCUIT_PRINTED_SILICON_WAFER.get()) && wafer.getCount() == 1, "silicon billet + circuit stamp presses " + wafer + ", expected 1 x printed silicon wafer");
                    ItemStack[] inputs = { new ItemStack(NtmItems.PLATE_POLYMER.get()), wafer, new ItemStack(NtmItems.WIRE_GOLD.get()) };
                    runAssembler(helper, "ass.chip", 50, 250L, inputs, new ItemStack(NtmItems.CIRCUIT_MICROCHIP.get()));
                }))
                .thenExecute(passed("silicon_chip_chain"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- coltan and niobium

    /**
     * HbmWorldGen.java:159-161: the deposit centre is (int) (gaussian * 1500) for X then Z from a fresh java.util.Random(seed + 5).
     * ShredderRecipes.java:59 and :65 with OreDictManager.java:396 (COLTAN: ingot fragment_coltan, dust powder_coltan_ore, block block_coltan, ore
     * ore_coltan): the ore shreds to 2 crushed coltan, the fragment to 1, the block to 9 (:67-76). ChemicalPlantRecipes.java:317-321: chem.coltancleaning,
     * setup(60, 100): 2 crushed coltan + coal dust, 250 mB peroxide and 500 mB hydrogen -> coltan powder, niobium powder, dust and 500 mB water.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_coltan", timeoutTicks = 100)
    public static void coltan_deposit_and_processing(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    long[] seeds = { 0L, 1L, -1L, 42L, 123_456_789L, -8_765_432_109L, Long.MIN_VALUE, helper.getLevel().getSeed() };
                    for(long seed : seeds) {
                        Random colRand = new Random(seed + 5);
                        int colX = (int) (colRand.nextGaussian() * 1500);
                        int colZ = (int) (colRand.nextGaussian() * 1500);
                        ColtanDepositFeature.DepositCentre centre = ColtanDepositFeature.depositCentre(seed);
                        check(centre.x() == colX && centre.z() == colZ, "seed " + seed + ": deposit centre " + centre + ", expected " + colX + ", " + colZ);
                    }

                    Object[][] shreds = {
                            { new ItemStack(NtmBlocks.ORE_COLTAN.get()), 2 },
                            { new ItemStack(NtmItems.FRAGMENT_COLTAN.get()), 1 },
                            { new ItemStack(NtmBlocks.BLOCK_COLTAN.get()), 9 } };
                    for(Object[] row : shreds) {
                        ItemStack in = (ItemStack) row[0];
                        ItemStack out = ShredderRecipes.getShredderResult(in);
                        check(out.is(NtmItems.POWDER_COLTAN_ORE.get()) && out.getCount() == (Integer) row[1], in + " shreds to " + out + ", expected " + row[1] + " x powder_coltan_ore");
                    }

                    GenericRecipe clean = ChemicalPlantRecipes.INSTANCE.recipeNameMap.get("chem.coltancleaning");
                    check(clean != null, "chem.coltancleaning is not registered");
                    check(clean.duration == 60 && clean.power == 100L, "chem.coltancleaning: " + clean.duration + " ticks, " + clean.power + " HE, expected 60 and 100");
                    check(clean.inputItem != null && clean.inputItem.length == 2, "chem.coltancleaning has " + (clean.inputItem == null ? 0 : clean.inputItem.length) + " item inputs, expected 2");
                    AStack ore = clean.inputItem[0];
                    AStack coal = clean.inputItem[1];
                    check(ore.stacksize == 2 && ore.matchesRecipe(new ItemStack(NtmItems.POWDER_COLTAN_ORE.get(), 2), false), "input 1 is " + ore + ", expected 2 x crushed coltan");
                    check(coal.stacksize == 1 && coal.matchesRecipe(new ItemStack(NtmItems.POWDER_COAL.get()), false), "input 2 is " + coal + ", expected 1 x coal dust");
                    check(clean.inputFluid != null && clean.inputFluid.length == 2, "chem.coltancleaning has " + (clean.inputFluid == null ? 0 : clean.inputFluid.length) + " fluid inputs, expected 2");
                    fluid(clean.inputFluid[0], Fluids.PEROXIDE, 250, "fluid input 1");
                    fluid(clean.inputFluid[1], Fluids.HYDROGEN, 500, "fluid input 2");
                    Item[] outputs = { NtmItems.POWDER_COLTAN.get(), NtmItems.POWDER_NIOBIUM.get(), NtmItems.DUST.get() };
                    check(clean.outputItem != null && clean.outputItem.length == 3, "chem.coltancleaning has " + (clean.outputItem == null ? 0 : clean.outputItem.length) + " item outputs, expected 3");
                    for(int i = 0; i < 3; i++) {
                        ItemStack single = clean.outputItem[i].getSingle();
                        check(single != null && single.is(outputs[i]) && single.getCount() == 1, "output " + (i + 1) + " is " + single + ", expected 1 x " + outputs[i]);
                    }
                    check(clean.outputFluid != null && clean.outputFluid.length == 1, "chem.coltancleaning has " + (clean.outputFluid == null ? 0 : clean.outputFluid.length) + " fluid outputs, expected 1");
                    fluid(clean.outputFluid[0], Fluids.WATER, 500, "fluid output");
                }))
                .thenExecute(passed("coltan_deposit_and_processing"))
                .thenSucceed();
    }

    private static void fluid(FluidStack stack, com.hbm.inventory.fluid.FluidType type, int fill, String what) {
        check(stack != null && stack.type == type && stack.fill == fill, "chem.coltancleaning " + what + " is " + (stack == null ? "none" : stack.fill + " mB " + stack.type) + ", expected " + fill + " mB " + type);
    }

    // ---------------------------------------------------------------- launch pads

    /**
     * TileEntityLaunchPad.java:19-20 (ready when delay <= 0, launch offset 1.0) and :24-41: every update counts delay down and resets it to 100 while the
     * missile or the fuel is missing, so a pad becomes ready 100 updates after it is loaded. TileEntityLaunchPadBase.java:318-330 hasFuel (75_000 HE and
     * fuelCap in both tanks; missile_generic is a V2, ETHANOL_PEROXIDE, fuelCap 4_000, ItemMissile.java:60, :89), :332-347 the missile at
     * (x + 0.5, y + 1, z + 0.5), :358-372 finalizeLaunch (power -= 75_000, each tank -= fuelCap, one missile used), :417-426 launchToCoordinate and
     * :443-445 canLaunch; TileEntityLaunchPad.java:75-78 sets delay 100 after a launch.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_launch_pad", timeoutTicks = 400)
    public static void launch_pad_launch(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "launch_pad_launch", () -> {
            BlockPos core = new BlockPos(8, 1, 8);
            SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.LAUNCH_PAD.get(), core, Direction.NORTH);
            LaunchPadBlockEntity be = SmokeTestSupport.blockEntity(helper, core, LaunchPadBlockEntity.class);
            ServerLevel level = helper.getLevel();
            BlockPos abs = helper.absolutePos(core);
            MissileItem missile = (MissileItem) NtmItems.MISSILE_GENERIC.get();
            long[] loadedAt = new long[1];
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(guard(() -> {
                        check(be.delay == 100 && be.state == LaunchPadBaseBlockEntity.STATE_MISSING, "the empty pad has delay " + be.delay + " state " + be.state + ", expected 100 and missing");
                        check(missile.fuelCap == 4_000, "missile_generic's fuelCap is " + missile.fuelCap + ", expected 4000");
                        be.setItem(0, new ItemStack(missile));
                        be.power = 75_000L;
                        be.tanks[0].setTankType(Fluids.ETHANOL);
                        be.tanks[0].setFill(4_000);
                        be.tanks[1].setTankType(Fluids.PEROXIDE);
                        be.tanks[1].setFill(4_000);
                        // loaded but not ready: delay 100
                        check(be.launchToCoordinate(abs.getX() + 200, abs.getZ()) == BombReturnCode.ERROR_MISSING_COMPONENT, "the pad launched right after loading, with delay " + be.delay);
                        check(be.getItem(0).is(missile) && be.power == 75_000L && be.tanks[0].getFill() == 4_000 && be.tanks[1].getFill() == 4_000, "a refused launch used something up");
                        loadedAt[0] = level.getGameTime();
                    }))
                    .thenWaitUntil(() -> check(be.state == LaunchPadBaseBlockEntity.STATE_READY, "the pad is not ready yet, delay " + be.delay))
                    .thenExecute(guard(() -> {
                        long waited = level.getGameTime() - loadedAt[0];
                        check(be.delay == 0 && waited >= 99 && waited <= 101, "the pad became ready after " + waited + " ticks with delay " + be.delay + ", expected about 100 and 0");
                        int tx = abs.getX() + 200;
                        int tz = abs.getZ();
                        // one HE short, then one mB short in each tank: refused, nothing used
                        be.power = 74_999L;
                        check(be.launchToCoordinate(tx, tz) == BombReturnCode.ERROR_MISSING_COMPONENT, "the pad launched with 74999 HE");
                        be.power = 75_000L;
                        for(int k = 0; k < 2; k++) {
                            be.tanks[k].setFill(3_999);
                            check(be.launchToCoordinate(tx, tz) == BombReturnCode.ERROR_MISSING_COMPONENT, "the pad launched with 3999 mB in tank " + k);
                            be.tanks[k].setFill(4_000);
                        }
                        check(be.getItem(0).is(missile) && be.power == 75_000L, "a refused launch used something up");
                        AABB around = new AABB(abs).inflate(3);
                        check(level.getEntitiesOfClass(MissileBase.class, around).isEmpty(), "a missile exists before the launch");

                        check(be.launchToCoordinate(tx, tz) == BombReturnCode.LAUNCHED, "the ready, fuelled pad did not launch");
                        List<MissileBase> flying = level.getEntitiesOfClass(MissileBase.class, around);
                        check(flying.size() == 1, flying.size() + " missiles after the launch, expected 1");
                        MissileBase m = flying.get(0);
                        Vec3 at = m.position();
                        double ex = abs.getX() + 0.5, ey = abs.getY() + 1.0, ez = abs.getZ() + 0.5;
                        for(MissileBase f : flying) f.discard();
                        check(Math.abs(at.x - ex) < 1e-6 && Math.abs(at.y - ey) < 1e-6 && Math.abs(at.z - ez) < 1e-6, "the missile starts at " + at + ", expected " + ex + ", " + ey + ", " + ez);
                        check(be.getItem(0).isEmpty(), "the pad still holds " + be.getItem(0));
                        check(be.power == 0L, "power " + be.power + " after the launch, expected 75000 - 75000 = 0");
                        check(be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 0, "tanks " + be.tanks[0].getFill() + " / " + be.tanks[1].getFill() + " after the launch, expected 0 / 0");
                        check(be.delay == 100, "delay " + be.delay + " after the launch, expected 100");
                    }))
                    .thenExecute(passed("launch_pad_launch"))
                    .thenSucceed();
        });
    }

    // ---------------------------------------------------------------- bobbleheads and plushies

    /**
     * BlockBobble.java:121-128 and BlockPlushie.java:83-90: placing stores the item's kind and the direction floor((yaw + 180) * 16 / 360 + 0.5) & 15;
     * BlockBobble.java:75-92 and BlockPlushie.java:52-68: a survival player breaking it gets one item of the same kind back. The kinds are compared by
     * enum constant: the original's BobbleType and PlushieType start with NONE (BlockBobble.java:193, BlockPlushie.java:160), which NEO's enums do not
     * have, so NEO's meta is the original's damage minus one.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g_mat_bobble", timeoutTicks = 100)
    public static void bobblehead_plushie_placement(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    FakePlayer p = player(helper, "bobble");
                    BlockPos baseRel = new BlockPos(6, 1, 6);
                    helper.setBlock(baseRel, Blocks.STONE.defaultBlockState());
                    BlockPos base = helper.absolutePos(baseRel);
                    BlockPos top = base.above();
                    float[] yaws = { -180F, -100F, -11.25F, 0F, 11.24F, 45F, 90F, 179F };
                    BobbleBlock bobble = (BobbleBlock) NtmBlocks.BOBBLEHEAD.get();
                    PlushieBlock plushie = (PlushieBlock) NtmBlocks.PLUSHIE.get();
                    int[] bobbleMetas = { 0, BobbleType.BOB.ordinal(), BobbleType.values().length - 1 };
                    int[] plushieMetas = new int[PlushieType.values().length];
                    for(int i = 0; i < plushieMetas.length; i++) plushieMetas[i] = i;
                    for(int pass = 0; pass < 2; pass++) {
                        boolean isBobble = pass == 0;
                        int[] metas = isBobble ? bobbleMetas : plushieMetas;
                        Item item = isBobble ? bobble.asItem() : plushie.asItem();
                        for(int meta : metas) for(float yaw : yaws) {
                            String kind = isBobble ? BobbleType.values()[meta].name() : PlushieType.values()[meta].name();
                            p.setYRot(yaw);
                            useOn(p, MetaHelper.newStack(item, meta), base, Direction.UP, Vec3.atCenterOf(base).add(0, 0.5, 0));
                            BlockState state = level.getBlockState(top);
                            int expectedDir = (int) Math.floor((double) ((yaw + 180.0F) * 16.0F / 360.0F) + 0.5D) & 15;
                            if(isBobble) {
                                check(state.is(bobble), kind + " at yaw " + yaw + " placed " + state);
                                check(bobble.getMeta(state) == meta, kind + " at yaw " + yaw + " placed kind " + BobbleType.values()[bobble.getMeta(state)]);
                                check(state.getValue(BobbleBlock.DIRECTION) == expectedDir, kind + " at yaw " + yaw + ": direction " + state.getValue(BobbleBlock.DIRECTION) + ", expected " + expectedDir);
                            } else {
                                check(state.is(plushie), kind + " at yaw " + yaw + " placed " + state);
                                check(plushie.getMeta(state) == meta, kind + " at yaw " + yaw + " placed kind " + PlushieType.values()[plushie.getMeta(state)]);
                                check(state.getValue(PlushieBlock.DIRECTION) == expectedDir, kind + " at yaw " + yaw + ": direction " + state.getValue(PlushieBlock.DIRECTION) + ", expected " + expectedDir);
                            }
                            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                            p.gameMode.destroyBlock(top);
                            check(level.getBlockState(top).isAir(), kind + ": the block is still there after breaking it: " + level.getBlockState(top));
                            List<ItemStack> dropped = drops(level, top, item);
                            int total = 0;
                            for(ItemStack d : dropped) {
                                total += d.getCount();
                                check(MetaHelper.getMeta(d) == meta, kind + " dropped kind meta " + MetaHelper.getMeta(d) + ", expected " + meta);
                            }
                            check(total == 1, kind + " dropped " + total + " items, expected 1");
                            discardItems(helper);
                        }
                    }
                }))
                .thenExecute(passed("bobblehead_plushie_placement"))
                .thenSucceed();
    }
}
