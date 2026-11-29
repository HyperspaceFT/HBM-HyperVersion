package com.hbm.gametest;

import com.hbm.blockentity.bomb.LaunchPadBaseBlockEntity;
import com.hbm.blockentity.bomb.LaunchPadBlockEntity;
import com.hbm.blockentity.machine.SoyuzLauncherBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.PlushieBlock;
import com.hbm.entity.missile.MissileBase;
import com.hbm.entity.missile.Soyuz;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.AssemblyMachineRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.hbm.util.TagsUtil;
import com.hbm.util.i18n.I18nUtil;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for the second round of Goal 33 small fixes (migration/LOG.md, 2026-11-26): one test per fix that a server can reach, each with
 * its own batch, same template and conventions as {@link Goal33GGameTests}.
 * <p>
 * Expected values come from the ORIGINAL (Hbm-s-Nuclear-Tech-GIT), cited per test as file:line. Real classes and state: the launch pad's own ticker
 * with its redstone counter set directly (the field TileEntityLaunchPadBase.updateRedstonePower drives), a plushie placed by a NeoForge FakePlayer's
 * useItemOn, the Soyuz launcher's liftOff on its core block, the registered blocks' sound types, and the registered assembly recipe's print().
 * Not evidence: the centrifuge's facing (a renderer) and its sound (client), the plushie's squeak volume, how a sound type is heard, the recipe
 * selector as a client draws it, a dedicated server with real players.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33G2GameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33g2]";

    private static void passed(String test) {
        LOGGER.info("{} {} passed", TAG, test);
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(0.5, 2, 0.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    // ---------------------------------------------------------------- 1. launch pad: launch on the rising edge only

    /**
     * TileEntityLaunchPadBase.java:156-160: launchFromDesignator runs only when redstonePower > 0 and prevRedstonePower <= 0, and prevRedstonePower takes
     * redstonePower on every update, so a signal held high launches once, on its rising edge. A missile loaded while the signal stays high is not
     * launched when the pad becomes ready (TileEntityLaunchPad.java:24-41, delay 100); it goes on the next rising edge, after the signal dropped
     * (updateRedstonePower sets -1 when the last source goes, TileEntityLaunchPadBase.java:247-266, :261). missile_generic needs a designator
     * (TileEntityLaunchPadBase.java:377, :394, :438-440: all but the anti-ballistic missile), so slot 1 holds a designator with a target.
     * Would have caught: the level-triggered pad (prevRedstonePower never assigned), which launched the late-loaded missile as soon as it was ready.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g2_launch_pad_edge", timeoutTicks = 400)
    public static void g33g2_launch_pad_rising_edge(GameTestHelper helper) {
        SmokeTestSupport.whenTicking(helper, "g33g2_launch_pad_rising_edge", () -> {
            BlockPos core = new BlockPos(8, 1, 8);
            SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.LAUNCH_PAD.get(), core, Direction.NORTH);
            LaunchPadBlockEntity be = SmokeTestSupport.blockEntity(helper, core, LaunchPadBlockEntity.class);
            ServerLevel level = helper.getLevel();
            BlockPos abs = helper.absolutePos(core);
            AABB around = new AABB(abs).inflate(32);
            long[] readyAt = new long[1];
            helper.startSequence()
                    .thenExecute(guard(() -> {
                        // the signal rises on the empty pad: the edge is spent with nothing to launch
                        be.redstonePower = 1;
                    }))
                    .thenIdle(3)
                    .thenExecute(guard(() -> {
                        check(be.prevRedstonePower == 1, "prevRedstonePower " + be.prevRedstonePower + " with the signal held at 1, expected 1 (TileEntityLaunchPadBase.java:160)");
                        be.setItem(0, new ItemStack(NtmItems.MISSILE_GENERIC.get()));
                        ItemStack designator = new ItemStack(NtmItems.DESIGNATOR.get());
                        CompoundTag target = new CompoundTag();
                        target.putInt("x", abs.getX() + 200);
                        target.putInt("z", abs.getZ());
                        TagsUtil.putCustomData(designator, target);
                        be.setItem(1, designator);
                        be.power = 75_000L;
                        be.tanks[0].setTankType(Fluids.ETHANOL);
                        be.tanks[0].setFill(4_000);
                        be.tanks[1].setTankType(Fluids.PEROXIDE);
                        be.tanks[1].setFill(4_000);
                    }))
                    .thenWaitUntil(() -> check(be.state == LaunchPadBaseBlockEntity.STATE_READY, "the pad is not ready yet, delay " + be.delay))
                    .thenExecute(() -> readyAt[0] = level.getGameTime())
                    .thenIdle(20)
                    .thenExecute(guard(() -> {
                        check(be.redstonePower == 1, "the signal is " + be.redstonePower + ", expected still 1");
                        check(be.getItem(0).is(NtmItems.MISSILE_GENERIC.get()) && be.power == 75_000L && be.tanks[0].getFill() == 4_000 && be.tanks[1].getFill() == 4_000,
                                "the pad launched " + (level.getGameTime() - readyAt[0]) + " ticks after becoming ready with the signal held high and no new rising edge: slot 0 " + be.getItem(0) + ", power " + be.power
                                        + ", tanks " + be.tanks[0].getFill() + " / " + be.tanks[1].getFill() + " (TileEntityLaunchPadBase.java:156-160)");
                        check(level.getEntitiesOfClass(MissileBase.class, around).isEmpty(), "a missile exists with no rising edge");
                        // the signal drops
                        be.redstonePower = -1;
                    }))
                    .thenIdle(3)
                    .thenExecute(guard(() -> {
                        check(be.getItem(0).is(NtmItems.MISSILE_GENERIC.get()), "the falling edge launched the missile");
                        // a new rising edge
                        be.redstonePower = 1;
                    }))
                    .thenIdle(3)
                    .thenExecute(guard(() -> {
                        List<MissileBase> flying = level.getEntitiesOfClass(MissileBase.class, around);
                        int count = flying.size();
                        for(MissileBase m : flying) m.discard();
                        check(be.getItem(0).isEmpty() && be.power == 0L && be.tanks[0].getFill() == 0 && be.tanks[1].getFill() == 0,
                                "the new rising edge did not launch: slot 0 " + be.getItem(0) + ", power " + be.power + ", tanks " + be.tanks[0].getFill() + " / " + be.tanks[1].getFill());
                        check(count == 1, count + " missiles after the rising edge, expected 1");
                        LOGGER.info("{} g33g2_launch_pad_rising_edge: no launch for 20 ticks of a held signal after ready, one missile on the next rising edge", TAG);
                    }))
                    .thenExecute(() -> passed("g33g2_launch_pad_rising_edge"))
                    .thenSucceed();
        });
    }

    // ---------------------------------------------------------------- 2. plushie: an out-of-range META places a valid plushie

    /**
     * BlockPlushie.java:83-90 onBlockPlacedBy: the kind (:88) is PlushieType.values()[Math.abs(stack.getItemDamage()) % PlushieType.values().length], so any
     * damage value places a valid plushie and never throws. NEO keeps the kind in the block state SUBTYPE 0..3 (its enum has no NONE), and the
     * repair folds the item's META with rectify, abs(meta % 4), as BobbleBlock.java:54 does; the exact kind for an out-of-range META is that NEO rule
     * (the original's NONE offset is not reproduced), so what is asserted from the original is that placement succeeds with a valid kind and the
     * placement direction (:84).
     * Would have caught: setValue(SUBTYPE, meta) with meta outside 0..3, which threw IllegalArgumentException out of useItemOn.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g2_plushie_meta", timeoutTicks = 100)
    public static void g33g2_plushie_meta_rectify(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    FakePlayer p = player(helper, "plushie");
                    PlushieBlock plushie = (PlushieBlock) NtmBlocks.PLUSHIE.get();
                    int kinds = PlushieBlock.PlushieType.values().length;
                    check(kinds == 4, "PlushieType has " + kinds + " kinds, expected 4");
                    BlockPos baseRel = new BlockPos(6, 1, 6);
                    helper.setBlock(baseRel, Blocks.STONE.defaultBlockState());
                    BlockPos base = helper.absolutePos(baseRel);
                    BlockPos top = base.above();
                    float yaw = 45F;
                    int expectedDir = (int) Math.floor((double) ((yaw + 180.0F) * 16.0F / 360.0F) + 0.5D) & 15;
                    for(int meta : new int[] { 4, 5, 7, 100, -1, -6, Integer.MAX_VALUE }) {
                        p.setYRot(yaw);
                        ItemStack stack = MetaHelper.newStack(plushie.asItem(), meta);
                        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                        p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(base).add(0, 0.5, 0), Direction.UP, base, false));
                        BlockState state = level.getBlockState(top);
                        check(state.is(plushie), "a plushie item of META " + meta + " placed " + state + ", expected a plushie (BlockPlushie.java:87)");
                        int kind = plushie.getMeta(state);
                        check(kind >= 0 && kind < kinds, "META " + meta + " placed the kind " + kind + ", expected 0.." + (kinds - 1));
                        check(kind == Math.abs(meta % kinds), "META " + meta + " placed the kind " + kind + ", expected rectify's " + Math.abs(meta % kinds) + " (BobbleBlock.java:54)");
                        check(state.getValue(PlushieBlock.DIRECTION) == expectedDir, "META " + meta + ": direction " + state.getValue(PlushieBlock.DIRECTION) + ", expected " + expectedDir + " (BlockPlushie.java:84)");
                        level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
                    }
                }))
                .thenExecute(() -> passed("g33g2_plushie_meta_rectify"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 3. Soyuz launcher: the cargo mode builds its payload

    /**
     * TileEntitySoyuzLauncher.java:233-242 liftOff in mode 1: the payload is slots 9..26 in order, each slot emptied (:235-238), the target the
     * designator's coordinates (:240-241), and slot 0, the rocket, is used (:245). The Soyuz entity holds an 18-entry payload (Soyuz.java:46).
     * Would have caught: add() on the fixed-size NonNullList.withSize(27, EMPTY), which threw UnsupportedOperationException out of liftOff.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g2_soyuz_payload", timeoutTicks = 100)
    public static void g33g2_soyuz_cargo_payload(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    BlockPos rel = new BlockPos(6, 2, 6);
                    helper.setBlock(rel, NtmBlocks.SOYUZ_LAUNCHER.get().defaultBlockState());
                    SoyuzLauncherBlockEntity be = SmokeTestSupport.blockEntity(helper, rel, SoyuzLauncherBlockEntity.class);
                    BlockPos abs = helper.absolutePos(rel);
                    be.mode = 1;
                    be.setItem(0, new ItemStack(Items.DIRT));
                    ItemStack designator = new ItemStack(NtmItems.DESIGNATOR.get());
                    CompoundTag target = new CompoundTag();
                    target.putInt("x", abs.getX() + 300);
                    target.putInt("z", abs.getZ() - 120);
                    TagsUtil.putCustomData(designator, target);
                    be.setItem(1, designator);
                    for(int i = 9; i < 27; i++) be.setItem(i, new ItemStack(i % 2 == 0 ? Items.STONE : Items.COBBLESTONE, i - 8));

                    AABB around = new AABB(abs).inflate(8);
                    check(level.getEntitiesOfClass(Soyuz.class, around).isEmpty(), "a Soyuz exists before the lift-off");
                    be.liftOff();

                    List<Soyuz> rockets = level.getEntitiesOfClass(Soyuz.class, around);
                    check(rockets.size() == 1, rockets.size() + " Soyuz rockets after the lift-off, expected 1");
                    Soyuz soyuz = rockets.get(0);
                    CompoundTag saved = new CompoundTag();
                    soyuz.saveWithoutId(saved);
                    soyuz.discard();
                    NonNullList<ItemStack> payload = NonNullList.withSize(18, ItemStack.EMPTY);
                    ContainerHelper.loadAllItems(saved, payload, level.registryAccess());
                    for(int i = 9; i < 27; i++) {
                        ItemStack got = payload.get(i - 9);
                        check(got.is(i % 2 == 0 ? Items.STONE : Items.COBBLESTONE) && got.getCount() == i - 8, "payload entry " + (i - 9) + " is " + got + ", expected slot " + i + "'s " + (i - 8) + " x " + (i % 2 == 0 ? "stone" : "cobblestone") + " (TileEntitySoyuzLauncher.java:236-238)");
                        check(be.getItem(i).isEmpty(), "slot " + i + " still holds " + be.getItem(i) + " (TileEntitySoyuzLauncher.java:237)");
                    }
                    check(soyuz.mode == 1, "the rocket's mode is " + soyuz.mode + ", expected 1");
                    check(soyuz.targetX == abs.getX() + 300 && soyuz.targetZ == abs.getZ() - 120, "the rocket targets " + soyuz.targetX + ", " + soyuz.targetZ + ", expected the designator's " + (abs.getX() + 300) + ", " + (abs.getZ() - 120) + " (TileEntitySoyuzLauncher.java:240-241)");
                    check(be.getItem(0).isEmpty(), "slot 0 still holds " + be.getItem(0) + " (TileEntitySoyuzLauncher.java:245)");
                }))
                .thenExecute(() -> passed("g33g2_soyuz_cargo_payload"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 4. asbestos blocks: step sounds

    /**
     * ModBlocks.java:1404: block_asbestos sets Block.soundTypeCloth, which is SoundType.WOOL; :1445: deco_asbestos sets no step sound, so the 1.7.10
     * default stone sound applies (Block.stepSound defaults to soundTypeStone; not readable in the workspace sources).
     * Would have caught: both blocks on SoundType.METAL.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g2_asbestos_sound", timeoutTicks = 100)
    public static void g33g2_asbestos_sounds(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    SoundType block = NtmBlocks.BLOCK_ASBESTOS.get().defaultBlockState().getSoundType();
                    check(block == SoundType.WOOL, "block_asbestos has the sound type " + block + ", original soundTypeCloth (ModBlocks.java:1404)");
                    SoundType deco = NtmBlocks.DECO_ASBESTOS.get().defaultBlockState().getSoundType();
                    check(deco == SoundType.STONE, "deco_asbestos has the sound type " + deco + ", original default stone (ModBlocks.java:1445)");
                }))
                .thenExecute(() -> passed("g33g2_asbestos_sounds"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 5. recipe selector text: no square brackets

    /**
     * GenericRecipe.java:132-138 getLocalizedName and the title of print() (:165): without custom localization or a wrapper the name is the icon's
     * getDisplayName() (:135), in 1.7.10 the plain item name; :189-193 input(): each item line is "  " + count + "x " + getDisplayName(). The 1.21.1 name that
     * matches is ItemStack.getHoverName(); ItemStack.getDisplayName() wraps it in square brackets. print() and both names are common code, read here
     * on the server; the client's rendering of the selector is not.
     * Would have caught: the title and every input line built from getDisplayName(), "[Oil Refinery]" and "  8x [Copper Plate]".
     */
    @GameTest(template = TEMPLATE, batch = "hbm33g2_recipe_label", timeoutTicks = 100)
    public static void g33g2_recipe_label_no_brackets(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(guard(() -> {
                    GenericRecipe recipe = AssemblyMachineRecipes.INSTANCE.recipeNameMap.get("ass.machine_refinery");
                    check(recipe != null && recipe.inputItem != null && recipe.inputItem.length >= 2, "ass.machine_refinery has no item inputs");
                    check(!recipe.customLocalization && recipe.nameWrapper == null, "ass.machine_refinery is custom named or wrapped");
                    String plain = recipe.getIcon().getHoverName().getString();
                    check(!plain.isEmpty() && !plain.startsWith("["), "the icon's own name is \"" + plain + "\"");

                    String localized = recipe.getLocalizedName();
                    check(localized.equals(plain), "getLocalizedName is \"" + localized + "\", expected \"" + plain + "\" (GenericRecipe.java:135)");
                    String named = recipe.getName().getString();
                    check(named.equals(plain), "getName is \"" + named + "\", expected \"" + plain + "\"");

                    List<Component> lines = recipe.print();
                    String title = lines.get(0).getString();
                    check(title.equals(plain), "the title line is \"" + title + "\", expected \"" + plain + "\" without brackets");

                    String header = I18nUtil.resolveKey("container.recipe.input") + ":";
                    int at = -1;
                    for(int i = 0; i < lines.size(); i++) if(lines.get(i).getString().equals(header)) { at = i; break; }
                    check(at > 0, "no input header \"" + header + "\" among " + lines.size() + " lines");
                    for(int i = 0; i < recipe.inputItem.length; i++) {
                        AStack in = recipe.inputItem[i];
                        ItemStack display = in.extractForCyclingDisplay(20);
                        String expected = "  " + display.getCount() + "x " + display.getHoverName().getString();
                        String line = lines.get(at + 1 + i).getString();
                        check(line.equals(expected), "input line " + i + " is \"" + line + "\", expected \"" + expected + "\" (GenericRecipe.java:193)");
                        check(!line.contains("["), "input line " + i + " carries a bracket: \"" + line + "\"");
                    }
                    LOGGER.info("{} g33g2_recipe_label_no_brackets: title \"{}\", first input \"{}\"", TAG, title, lines.get(at + 1).getString());
                }))
                .thenExecute(() -> passed("g33g2_recipe_label_no_brackets"))
                .thenSucceed();
    }
}
