package com.hbm.gametest;

import com.hbm.blockentity.NukeBaseBlockEntity;
import com.hbm.blockentity.bomb.NukeFatManBlockEntity;
import com.hbm.blockentity.bomb.NukeFleijaBlockEntity;
import com.hbm.blockentity.bomb.NukeGadgetBlockEntity;
import com.hbm.blockentity.bomb.NukeLittleBoyBlockEntity;
import com.hbm.blockentity.bomb.NukeN2BlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.hazard.HazardEntry;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.menus.NukeFatManMenu;
import com.hbm.inventory.menus.NukeFleijaMenu;
import com.hbm.inventory.menus.NukeGadgetMenu;
import com.hbm.inventory.menus.NukeLittleBoyMenu;
import com.hbm.inventory.menus.NukeN2Menu;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes.CrystallizerRecipe;
import com.hbm.inventory.recipes.RotaryFurnaceRecipes;
import com.hbm.inventory.recipes.RotaryFurnaceRecipes.RotaryFurnaceRecipe;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1C (migration/1.1/C.md sections 1 to 3): the five hand-built bombs filled from their parts, the trinitite drops, the
 * shredder, acidizer and rotary furnace rows, the nineteen crafting and smelting recipes, the trinitite hazard, the glass tag and the glass block. Every
 * test has its own batch. The 22 assembly rows and the plate pool and group are asserted in {@link RecipeCompletionGameTests#assembler_rows}.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per test as file:line. Where the original's 1.7.10 mechanism has no 1.21.1 twin (the
 * ore dictionary dictionaries logWood and plankWood, the dye dictionaries, the block metadata of sand) the NEO twin the batch chose is named in the
 * test and the expectation is marked NEO mapping.
 * <p>
 * Real classes and state: the registered blocks and items, placed block entities and their menus with real clicks (the original's slot layout is
 * found through the slot positions of the original's containers), the loot tables as the server decoded them, the live recipe tables and the
 * server's RecipeManager with real CraftingInput grids and a SingleRecipeInput, the hazard registry, the item tags. Not evidence: a real client (slot
 * drawing, JEI, textures), a dedicated server with real players, saved worlds, detonation of the bombs, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11CGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11c]";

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

    // ---------------------------------------------------------------- items and ids

    private static Item item(String id) {
        ResourceLocation loc = ResourceLocation.parse(id);
        check(BuiltInRegistries.ITEM.containsKey(loc), "no item " + id);
        return BuiltInRegistries.ITEM.get(loc);
    }

    private static String key(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static List<Item> members(TagKey<Item> tag) {
        List<Item> out = new ArrayList<>();
        for(Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) out.add(h.value());
        return out;
    }

    private static TagKey<Item> tag(String id) {
        return ItemTags.create(ResourceLocation.parse(id));
    }

    /** "ns:id", "ns:id@meta" or "#ns:tag" (the first member of the tag). */
    private static ItemStack stack(String spec) {
        if(spec.startsWith("#")) {
            List<Item> members = members(tag(spec.substring(1)));
            check(!members.isEmpty(), spec + " is empty");
            return new ItemStack(members.get(0));
        }
        int at = spec.indexOf('@');
        ItemStack s = new ItemStack(item(at < 0 ? spec : spec.substring(0, at)));
        if(at >= 0) MetaHelper.setMeta(s, Integer.parseInt(spec.substring(at + 1)));
        return s;
    }

    // ---------------------------------------------------------------- a. the five bombs filled from their parts

    /** One part of a hand-built bomb: the slot of the ORIGINAL's tile entity, the slot's position in the original's container, and the item it requires. */
    private record Part(int originalSlot, int x, int y, Supplier<Item> item) { }

    private static Part part(int originalSlot, int x, int y, Supplier<Item> item) {
        return new Part(originalSlot, x, y, item);
    }

    /**
     * Fills the bomb part by part in the original's slot order through the menu: the stack goes on the cursor and the click lands on the menu slot
     * that sits where the original's container drew that slot, so the test does not depend on how NEO numbers its block entity slots. isReady()
     * must be false up to the last part and true after it.
     */
    private static void fill(GameTestHelper helper, NukeBaseBlockEntity be, AbstractContainerMenu menu, Player player, List<Part> parts, String label) {
        check(be.getContainerSize() == parts.size(), label + " has " + be.getContainerSize() + " slots, the original has " + parts.size());
        check(!be.isReady(), label + " is ready while empty");
        for(int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            int menuSlot = -1;
            for(int s = 0; s < menu.slots.size(); s++) {
                Slot slot = menu.slots.get(s);
                if(slot.container == be && slot.x == p.x() && slot.y == p.y()) menuSlot = s;
            }
            check(menuSlot >= 0, label + ": no menu slot at the original's position (" + p.x() + ", " + p.y() + ") of slot " + p.originalSlot());
            check(menu.getCarried().isEmpty(), label + ": the cursor holds " + menu.getCarried());
            menu.setCarried(new ItemStack(p.item().get()));
            menu.clicked(menuSlot, 0, ClickType.PICKUP, player);
            check(menu.slots.get(menuSlot).getItem().is(p.item().get()), label + ": the part " + key(p.item().get()) + " did not go into the slot at (" + p.x() + ", " + p.y() + ")");
            check(menu.getCarried().isEmpty(), label + ": the cursor still holds " + menu.getCarried() + " after the part went in");
            if(i < parts.size() - 1) check(!be.isReady(), label + " is ready after " + (i + 1) + " of " + parts.size() + " parts");
        }
        check(be.isReady(), label + " is not ready with all " + parts.size() + " parts");
    }

    /**
     * TileEntityNukeGadget.java:246-254 isReady: exp1..exp4 (:210-241) the early explosive lenses in slots 1 to 4, slot 0 the gadget wiring, slot 5 the
     * gadget core; six slots (:27). Positions: ContainerNukeGadget.java:19-24.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_nuke_gadget_ready", timeoutTicks = 100)
    public static void nuke_gadget_ready(GameTestHelper helper) {
        guard(() -> {
            BlockPos at = new BlockPos(8, 1, 8);
            helper.setBlock(at, NtmBlocks.NUKE_GADGET.get());
            NukeGadgetBlockEntity be = SmokeTestSupport.blockEntity(helper, at, NukeGadgetBlockEntity.class);
            TestPlayer player = new TestPlayer(helper.getLevel(), "v11c-gadget");
            fill(helper, be, new NukeGadgetMenu(1, player.getInventory(), be), player, List.of(
                    part(0, 26, 35, NtmItems.GADGET_WIREING),
                    part(1, 8, 17, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(2, 44, 17, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(3, 8, 53, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(4, 44, 53, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(5, 98, 35, NtmItems.GADGET_CORE)), "the gadget");
            // :249 the wiring is compared in slot 0 and the core in slot 5: the two exchanged is not ready
            ItemStack wiring = findPart(be, NtmItems.GADGET_WIREING.get());
            ItemStack core = findPart(be, NtmItems.GADGET_CORE.get());
            exchange(be, wiring, core);
            check(!be.isReady(), "the gadget is ready with the wiring and the core exchanged (TileEntityNukeGadget.java:249)");
        }).run();
        passed("nuke_gadget_ready").run();
        helper.succeed();
    }

    /**
     * TileEntityNukeBoy.java:184-191 isReady: slots 0 to 4 the boy shielding, target, bullet, propellant and igniter, in that order (:187). Positions:
     * ContainerNukeBoy.java:19-23.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_nuke_little_boy_ready", timeoutTicks = 100)
    public static void nuke_little_boy_ready(GameTestHelper helper) {
        guard(() -> {
            BlockPos at = new BlockPos(8, 1, 8);
            helper.setBlock(at, NtmBlocks.NUKE_LITTLE_BOY.get());
            NukeLittleBoyBlockEntity be = SmokeTestSupport.blockEntity(helper, at, NukeLittleBoyBlockEntity.class);
            TestPlayer player = new TestPlayer(helper.getLevel(), "v11c-boy");
            fill(helper, be, new NukeLittleBoyMenu(1, player.getInventory(), be), player, List.of(
                    part(0, 26, 36, NtmItems.LITTLE_BOY_SHIELDING),
                    part(1, 44, 36, NtmItems.LITTLE_BOY_TARGET),
                    part(2, 62, 36, NtmItems.LITTLE_BOY_BULLET),
                    part(3, 80, 36, NtmItems.LITTLE_BOY_PROPELLANT),
                    part(4, 98, 36, NtmItems.LITTLE_BOY_IGNITER)), "the little boy");
            // :187 every slot is compared with its own part: the shielding and the target exchanged is not ready
            ItemStack shielding = findPart(be, NtmItems.LITTLE_BOY_SHIELDING.get());
            ItemStack target = findPart(be, NtmItems.LITTLE_BOY_TARGET.get());
            exchange(be, shielding, target);
            check(!be.isReady(), "the little boy is ready with the shielding and the target exchanged (TileEntityNukeBoy.java:187)");
        }).run();
        passed("nuke_little_boy_ready").run();
        helper.succeed();
    }

    /**
     * TileEntityNukeMan.java:220-229 isReady: exp1..exp4 (:183-218) the early explosive lenses in slots 1 to 4, slot 0 the man igniter, slot 5 the man
     * core; six slots (:27). Positions: ContainerNukeMan.java:19-24.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_nuke_fat_man_ready", timeoutTicks = 100)
    public static void nuke_fat_man_ready(GameTestHelper helper) {
        guard(() -> {
            BlockPos at = new BlockPos(8, 1, 8);
            helper.setBlock(at, NtmBlocks.NUKE_FAT_MAN.get());
            NukeFatManBlockEntity be = SmokeTestSupport.blockEntity(helper, at, NukeFatManBlockEntity.class);
            TestPlayer player = new TestPlayer(helper.getLevel(), "v11c-man");
            fill(helper, be, new NukeFatManMenu(1, player.getInventory(), be), player, List.of(
                    part(0, 26, 35, NtmItems.FAT_MAN_IGNITER),
                    part(1, 8, 17, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(2, 44, 17, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(3, 8, 53, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(4, 44, 53, NtmItems.EARLY_EXPLOSIVE_LENSES),
                    part(5, 98, 35, NtmItems.FAT_MAN_CORE)), "the fat man");
            ItemStack igniter = findPart(be, NtmItems.FAT_MAN_IGNITER.get());
            ItemStack core = findPart(be, NtmItems.FAT_MAN_CORE.get());
            exchange(be, igniter, core);
            check(!be.isReady(), "the fat man is ready with the igniter and the core exchanged (TileEntityNukeMan.java:223)");
        }).run();
        passed("nuke_fat_man_ready").run();
        helper.succeed();
    }

    /**
     * TileEntityNukeFleija.java:184-200 isReady: eleven slots (:27), slots 0 and 1 the fleija igniter, slots 2 to 4 the fleija propellant and slots 5 to
     * 10 the fleija core. Positions: ContainerNukeFleija.java:19-29.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_nuke_fleija_ready", timeoutTicks = 100)
    public static void nuke_fleija_ready(GameTestHelper helper) {
        guard(() -> {
            BlockPos at = new BlockPos(8, 1, 8);
            helper.setBlock(at, NtmBlocks.NUKE_FLEIJA.get());
            NukeFleijaBlockEntity be = SmokeTestSupport.blockEntity(helper, at, NukeFleijaBlockEntity.class);
            TestPlayer player = new TestPlayer(helper.getLevel(), "v11c-fleija");
            fill(helper, be, new NukeFleijaMenu(1, player.getInventory(), be), player, List.of(
                    part(0, 8, 36, NtmItems.FLEIJA_IGNITER),
                    part(1, 152, 36, NtmItems.FLEIJA_IGNITER),
                    part(2, 44, 18, NtmItems.FLEIJA_PROPELLANT),
                    part(3, 44, 36, NtmItems.FLEIJA_PROPELLANT),
                    part(4, 44, 54, NtmItems.FLEIJA_PROPELLANT),
                    part(5, 80, 18, NtmItems.FLEIJA_CORE),
                    part(6, 98, 18, NtmItems.FLEIJA_CORE),
                    part(7, 80, 36, NtmItems.FLEIJA_CORE),
                    part(8, 98, 36, NtmItems.FLEIJA_CORE),
                    part(9, 80, 54, NtmItems.FLEIJA_CORE),
                    part(10, 98, 54, NtmItems.FLEIJA_CORE)), "the fleija");
            // :187-197 a propellant in a core slot is not ready
            ItemStack propellant = findPart(be, NtmItems.FLEIJA_PROPELLANT.get());
            ItemStack core = findPart(be, NtmItems.FLEIJA_CORE.get());
            exchange(be, propellant, core);
            check(!be.isReady(), "the fleija is ready with a propellant and a core exchanged (TileEntityNukeFleija.java:189-197)");
        }).run();
        passed("nuke_fleija_ready").run();
        helper.succeed();
    }

    /** TileEntityNukeN2.java:184-198 isReady: twelve slots (:27) of n2 charges. Positions: ContainerNukeN2.java:18-29. */
    @GameTest(template = TEMPLATE, batch = "hbm11c_nuke_n2_ready", timeoutTicks = 100)
    public static void nuke_n2_ready(GameTestHelper helper) {
        guard(() -> {
            BlockPos at = new BlockPos(8, 1, 8);
            helper.setBlock(at, NtmBlocks.NUKE_N2.get());
            NukeN2BlockEntity be = SmokeTestSupport.blockEntity(helper, at, NukeN2BlockEntity.class);
            TestPlayer player = new TestPlayer(helper.getLevel(), "v11c-n2");
            int[][] positions = { { 98, 36 }, { 116, 36 }, { 134, 36 }, { 98, 54 }, { 116, 54 }, { 134, 54 }, { 98, 72 }, { 116, 72 }, { 134, 72 }, { 98, 90 }, { 116, 90 }, { 134, 90 } };
            List<Part> parts = new ArrayList<>();
            for(int i = 0; i < positions.length; i++) parts.add(part(i, positions[i][0], positions[i][1], NtmItems.N2_CHARGE));
            fill(helper, be, new NukeN2Menu(1, player.getInventory(), be), player, parts, "the n2 mine");
            // :186-198 one empty slot is not ready
            be.setItem(11, ItemStack.EMPTY);
            check(!be.isReady(), "the n2 mine is ready with eleven charges (TileEntityNukeN2.java:186)");
        }).run();
        passed("nuke_n2_ready").run();
        helper.succeed();
    }

    private static ItemStack findPart(NukeBaseBlockEntity be, Item item) {
        for(int i = 0; i < be.getContainerSize(); i++) if(be.getItem(i).is(item)) return be.getItem(i);
        throw new GameTestAssertException("no " + key(item) + " in the bomb");
    }

    /** Swaps the contents of the first slots that hold {@code a} and {@code b}. */
    private static void exchange(NukeBaseBlockEntity be, ItemStack a, ItemStack b) {
        int ia = -1, ib = -1;
        for(int i = 0; i < be.getContainerSize(); i++) {
            if(ia < 0 && be.getItem(i) == a) ia = i;
            if(ib < 0 && be.getItem(i) == b) ib = i;
        }
        ItemStack copyA = a.copy(), copyB = b.copy();
        be.setItem(ia, copyB);
        be.setItem(ib, copyA);
    }

    // ---------------------------------------------------------------- b. trinitite drops

    private static Map<Item, Integer> roll(GameTestHelper helper, BlockPos rel, Block block, ItemStack tool) {
        BlockPos abs = helper.absolutePos(rel);
        LootParams.Builder params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(abs))
                .withParameter(LootContextParams.TOOL, tool);
        Map<Item, Integer> out = new HashMap<>();
        for(ItemStack s : block.defaultBlockState().getDrops(params)) out.merge(s.getItem(), s.getCount(), Integer::sum);
        return out;
    }

    private static ItemStack pickaxe(ServerLevel level, ResourceKey<Enchantment> enchantment, int lvl) {
        HolderLookup.RegistryLookup<Enchantment> ench = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        if(enchantment != null) pick.enchant(ench.getOrThrow(enchantment), lvl);
        return pick;
    }

    /**
     * ModBlocks.java:1668-1669: waste_trinitite and waste_trinitite_red are BlockTrinitite with noFortune(). BlockOre.java:62-65 getItemDropped is
     * ModItems.trinitite, :110-122 quantityDropped is 1; :129-139 quantityDroppedWithBonus returns quantityDropped (1) whatever the fortune level when
     * allowFortune is false; :45-48 canSilkHarvest is true except for ore_oil, so silk touch gives the block itself. A hundred fortune III rolls
     * rule out a bonus that only shows now and then.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_trinitite_ore_drops", timeoutTicks = 100)
    public static void trinitite_ore_drops(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(4, 1, 4);
            ItemStack plain = pickaxe(level, null, 0);
            ItemStack fortune = pickaxe(level, Enchantments.FORTUNE, 3);
            ItemStack silk = pickaxe(level, Enchantments.SILK_TOUCH, 1);
            Item trinitite = NtmItems.TRINITITE.get();
            for(Block ore : List.of(NtmBlocks.WASTE_TRINITITE.get(), NtmBlocks.WASTE_TRINITITE_RED.get())) {
                String name = BuiltInRegistries.BLOCK.getKey(ore).toString();
                for(ItemStack none : List.of(ItemStack.EMPTY, plain)) {
                    Map<Item, Integer> d = roll(helper, rel, ore, none);
                    check(d.size() == 1 && d.getOrDefault(trinitite, 0) == 1, name + " dropped " + d + " with " + (none.isEmpty() ? "no tool" : "a plain pickaxe") + ", expected one trinitite");
                }
                for(int i = 0; i < 100; i++) {
                    Map<Item, Integer> d = roll(helper, rel, ore, fortune);
                    check(d.size() == 1 && d.getOrDefault(trinitite, 0) == 1, name + " dropped " + d + " with fortune III (roll " + i + "), expected exactly one trinitite (noFortune, BlockOre.java:129-139)");
                }
                Map<Item, Integer> d = roll(helper, rel, ore, silk);
                check(d.size() == 1 && d.getOrDefault(ore.asItem(), 0) == 1, name + " dropped " + d + " with silk touch, expected the block itself");
            }
        }).run();
        passed("trinitite_ore_drops").run();
        helper.succeed();
    }

    /**
     * ModBlocks.java:1648 glass_trinitite is a BlockNTMGlassCT without the doesDrop flag: BlockNTMGlass.java:13 doesDrop = false, :25-28 quantityDropped
     * is 0 without it, :41-44 canSilkHarvest is true. Fortune does not change that.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_glass_trinitite_drops", timeoutTicks = 100)
    public static void glass_trinitite_drops(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(4, 1, 4);
            Block glass = NtmBlocks.GLASS_TRINITITE.get();
            for(ItemStack tool : List.of(ItemStack.EMPTY, pickaxe(level, null, 0), pickaxe(level, Enchantments.FORTUNE, 3))) {
                Map<Item, Integer> d = roll(helper, rel, glass, tool);
                check(d.isEmpty(), "glass_trinitite dropped " + d + " without silk touch (tool " + tool + "), expected nothing");
            }
            Map<Item, Integer> d = roll(helper, rel, glass, pickaxe(level, Enchantments.SILK_TOUCH, 1));
            check(d.size() == 1 && d.getOrDefault(glass.asItem(), 0) == 1, "glass_trinitite dropped " + d + " with silk touch, expected itself");
        }).run();
        passed("glass_trinitite_drops").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- c. shredder

    private static void checkShredder(ItemStack in, Item out, int count, String why) {
        check(ShredderRecipes.hasRecipe(in), key(in.getItem()) + " has no shredder row (" + why + ")");
        ItemStack got = ShredderRecipes.getShredderResult(in);
        check(got.is(out) && got.getCount() == count, key(in.getItem()) + " shreds to " + got + ", expected " + count + " x " + key(out) + " (" + why + ")");
    }

    /**
     * ShredderRecipes.java:185 enchanted_book -> powder_magic x1, :199 fermented_spider_eye -> powder_poison x3, :200 poisonous_potato -> powder_poison
     * x1. :215-221 every logWood member gives powder_sawdust x4 and every plankWood member x1: NEO mapping, the dictionaries are the members of the
     * 1.21.1 tags minecraft:logs and minecraft:planks (C.md section 2: 40 and 11 items), read from the tags at run time so the list cannot drift.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_shredder_rows", timeoutTicks = 200)
    public static void shredder_rows(GameTestHelper helper) {
        guard(() -> {
            File custom = new File(NuclearTechMod.configDir, "hbmRecipes" + File.separator + "hbmShredder.json");
            check(!custom.exists(), "a custom shredder table is active: " + custom.getAbsolutePath());
            checkShredder(new ItemStack(Items.ENCHANTED_BOOK), NtmItems.POWDER_MAGIC.get(), 1, "ShredderRecipes.java:185");
            // A survival enchanted book carries stored enchantments; the table keys on the item alone.
            checkShredder(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 1)),
                    NtmItems.POWDER_MAGIC.get(), 1, "ShredderRecipes.java:185 (with stored enchantments)");
            checkShredder(new ItemStack(Items.FERMENTED_SPIDER_EYE), NtmItems.POWDER_POISON.get(), 3, "ShredderRecipes.java:199");
            checkShredder(new ItemStack(Items.POISONOUS_POTATO), NtmItems.POWDER_POISON.get(), 1, "ShredderRecipes.java:200");

            List<Item> logs = members(ItemTags.LOGS);
            List<Item> planks = members(ItemTags.PLANKS);
            check(logs.size() == 40, "minecraft:logs has " + logs.size() + " members, C.md expects 40");
            check(planks.size() == 11, "minecraft:planks has " + planks.size() + " members, C.md expects 11");
            for(Item log : logs) checkShredder(new ItemStack(log), NtmItems.POWDER_SAWDUST.get(), 4, "ShredderRecipes.java:220 logWood");
            for(Item plank : planks) checkShredder(new ItemStack(plank), NtmItems.POWDER_SAWDUST.get(), 1, "ShredderRecipes.java:221 plankWood");
            LOGGER.info("{} shredder_rows: enchanted book, fermented spider eye and poisonous potato; {} log items give 4 and {} plank items give 1 sawdust", TAG, logs.size(), planks.size());
        }).run();
        passed("shredder_rows").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- d. acidizer

    /**
     * CrystallizerRecipes.java:55 baseTime 600, :58 sulfur = 500 mB sulfuric acid, :78 registerRecipe(SA326.ore(), crystal_schrabidium .prod(0.05F),
     * sulfur); OreDictManager.java:368 SA326.ore() holds ore_schrabidium, ore_gneiss_schrabidium, ore_nether_schrabidium and
     * ore_sellafield_schrabidium (NEO has no sellafield ore). The default table is read, so a custom file does not matter.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_schrabidium_acidizer", timeoutTicks = 100)
    public static void schrabidium_acidizer(GameTestHelper helper) {
        guard(() -> {
            List<CrystallizerRecipe> defaults = CrystallizerRecipes.getDefaultRecipes();
            for(Block ore : List.of(NtmBlocks.ORE_SCHRABIDIUM.get(), NtmBlocks.ORE_GNEISS_SCHRABIDIUM.get(), NtmBlocks.ORE_NETHER_SCHRABIDIUM.get())) {
                String name = BuiltInRegistries.BLOCK.getKey(ore).toString();
                CrystallizerRecipe row = CrystallizerRecipes.getOutput(defaults, new ItemStack(ore), Fluids.SULFURIC_ACID);
                check(row != null, name + " has no sulfuric acid row");
                check(row.itemAmount() == 1 && row.acidAmount() == 500 && row.acidType() == Fluids.SULFURIC_ACID && row.duration == 600 && row.productivity == 0.05F
                                && row.output().is(NtmItems.CRYSTAL_SCHRABIDIUM.get()) && row.output().getCount() == 1,
                        name + " row: " + row.itemAmount() + " item, " + row.acidAmount() + " mB " + row.acidType().getName() + ", " + row.duration + " ticks, productivity " + row.productivity
                                + ", output " + row.output() + "; expected 1 item, 500 mB sulfuric acid, 600 ticks, 0.05, one crystal_schrabidium");
                check(CrystallizerRecipes.getOutput(defaults, new ItemStack(ore), Fluids.PEROXIDE) == null, name + " has a peroxide row (the original registers only sulfur, :78)");
            }
        }).run();
        passed("schrabidium_acidizer").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- e. rotary furnace

    /**
     * RotaryFurnaceRecipes.java:49: MAT_WEAPONSTEEL INGOT.q(1) (one ingot, 72 units), duration 200, steam 400, GAS_COKER 100 mB, inputs steel ingot x1 and
     * powder_flux x2. The row is found by its inputs and its fluid through the public lookup.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_rotary_weapon_steel", timeoutTicks = 100)
    public static void rotary_weapon_steel(GameTestHelper helper) {
        guard(() -> {
            File custom = new File(NuclearTechMod.configDir, "hbmRecipes" + File.separator + "hbmRotaryFurnace.json");
            check(!custom.exists(), "a custom rotary furnace table is active: " + custom.getAbsolutePath());
            ItemStack steel = new ItemStack(NtmItems.INGOT_STEEL.get());
            ItemStack flux = new ItemStack(NtmItems.POWDER_FLUX.get(), 2);
            RotaryFurnaceRecipe row = RotaryFurnaceRecipes.getRecipe(Fluids.GAS_COKER, steel, flux);
            check(row != null, "no rotary furnace row for a steel ingot and two powder flux with coker gas");
            check(row.output.material == Mats.MAT_WEAPONSTEEL && row.output.amount == 72 && row.duration == 200 && row.steam == 400
                            && row.fluid != null && row.fluid.type == Fluids.GAS_COKER && row.fluid.fill == 100 && row.ingredients.length == 2,
                    "the row makes " + row.output.amount + " of material " + row.output.material.id + ", " + row.duration + " ticks, steam " + row.steam + ", fluid "
                            + (row.fluid == null ? "none" : row.fluid.type.getName() + " " + row.fluid.fill) + "; expected one weapon steel ingot (72), 200, 400, coker gas 100");
            check(RotaryFurnaceRecipes.getRecipe(Fluids.REFORMGAS, steel, flux) == null && RotaryFurnaceRecipes.getRecipe(Fluids.NONE, steel, flux) == null,
                    "the weapon steel row runs without coker gas");
            check(RotaryFurnaceRecipes.getRecipe(Fluids.GAS_COKER, steel, new ItemStack(NtmItems.POWDER_FLUX.get(), 1)) == null, "the weapon steel row runs with one powder flux");
        }).run();
        passed("rotary_weapon_steel").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- f. crafting and smelting

    /**
     * One expected crafting recipe. Shaped: pattern and key; shapeless: the ingredients. {@code wrong} replaces the cell of key {@code wrongKey}
     * (shaped) or the ingredient {@code wrongIndex} (shapeless) and must stop the recipe matching.
     */
    private record Craft(String id, String result, int count, String line, String[] pattern, Map<Character, String> key, List<String> shapeless, char wrongKey, int wrongIndex, String wrong) { }

    private static Map<Character, String> keys(Object... pairs) {
        Map<Character, String> map = new LinkedHashMap<>();
        for(int i = 0; i < pairs.length; i += 2) map.put((Character) pairs[i], (String) pairs[i + 1]);
        return map;
    }

    private static Craft shaped(String id, String result, int count, String line, String[] pattern, Map<Character, String> key, char wrongKey, String wrong) {
        return new Craft(id, result, count, line, pattern, key, null, wrongKey, -1, wrong);
    }

    private static Craft shapeless(String id, String result, int count, String line, List<String> ingredients, int wrongIndex, String wrong) {
        return new Craft(id, result, count, line, null, null, ingredients, ' ', wrongIndex, wrong);
    }

    /** The 12 crafting recipes of C.md section 2 (the five battery_sc fills are batteryCells; det_nuke is checked at the end of crafting_recipes) with the original's patterns and ingredients (CraftingManager.java at a6d198175 unless cited otherwise). */
    private static List<Craft> crafts() {
        String[] claySquare = { "CDC", "DLD", "CDC" };
        return List.of(
                // WeaponRecipes.java:304: D ducttape, E det_charge, R REDSTONE.block() (c:storage_blocks/redstone)
                shaped("n2_charge", "hbmsntm:n2_charge", 1, "WeaponRecipes.java:304", new String[] { " D ", "ERE", " D " },
                        keys('D', "hbmsntm:ducttape", 'E', "hbmsntm:det_charge", 'R', "#c:storage_blocks/redstone"), 'E', "hbmsntm:det_cord"),
                // ToolRecipes.java:105: # ANY_PLASTIC.ingot(), A STEEL.plate(), B circuit BASIC (integrated board)
                shaped("designator", "hbmsntm:designator", 1, "ToolRecipes.java:105", new String[] { "  A", "#B#", "#B#" },
                        keys('#', "#ntm:ingots_plastic", 'A', "#c:plates/steel", 'B', "hbmsntm:circuit_integrated_board"), 'B', "hbmsntm:circuit_military_grade_board"),
                // ToolRecipes.java:106: rangefinder, designator, ANY_PLASTIC.ingot()
                shapeless("designator_range", "hbmsntm:designator_range", 1, "ToolRecipes.java:106",
                        List.of("hbmsntm:rangefinder", "hbmsntm:designator", "#ntm:ingots_plastic"), 0, "hbmsntm:detonator"),
                // CraftingManager.java:264: P ANY_PLASTIC.ingot(), G GOLD.wireFine(), L PB.plate(); meta EMPTY 0
                shaped("battery_sc_empty", "hbmsntm:battery_sc", 1, "CraftingManager.java:264", new String[] { "PGP", "L L", "PGP" },
                        keys('P', "#ntm:ingots_plastic", 'G', "hbmsntm:wire_gold", 'L', "hbmsntm:plate_lead"), 'L', "hbmsntm:plate_iron"),
                // CraftingManager.java:367: ducrete_smooth x4 -> ducrete x4
                shaped("ducrete", "hbmsntm:ducrete", 4, "CraftingManager.java:367", new String[] { "DD", "DD" },
                        keys('D', "hbmsntm:ducrete_smooth"), 'D', "minecraft:stone"),
                // CraftingManager.java:368-369
                shaped("brick_ducrete_from_ducrete_smooth", "hbmsntm:brick_ducrete", 4, "CraftingManager.java:368", claySquare,
                        keys('C', "minecraft:clay_ball", 'D', "hbmsntm:ducrete_smooth", 'L', "hbmsntm:plate_lead"), 'L', "hbmsntm:plate_iron"),
                shaped("brick_ducrete_from_ducrete", "hbmsntm:brick_ducrete", 4, "CraftingManager.java:369", claySquare,
                        keys('C', "minecraft:clay_ball", 'D', "hbmsntm:ducrete", 'L', "hbmsntm:plate_lead"), 'L', "hbmsntm:plate_iron"),
                // CraftingManager.java:370: D brick_ducrete, S plate_steel (the plain item), U U238.billet()
                shaped("reinforced_ducrete", "hbmsntm:reinforced_ducrete", 4, "CraftingManager.java:370", new String[] { "DSD", "SUS", "DSD" },
                        keys('D', "hbmsntm:brick_ducrete", 'S', "hbmsntm:plate_steel", 'U', "hbmsntm:billet_u238"), 'U', "hbmsntm:billet_pu238"),
                // CraftingManager.java:504: spider_eye, REDSTONE.dust(), NETHERQUARTZ.gem() (c:gems/quartz)
                shapeless("powder_poison", "hbmsntm:powder_poison", 4, "CraftingManager.java:504",
                        List.of("minecraft:spider_eye", "minecraft:redstone", "#c:gems/quartz"), 0, "minecraft:fermented_spider_eye"),
                // WeaponRecipes.java:299: L pellet_buckshot over M mine_ap
                shaped("mine_shrap", "hbmsntm:mine_shrap", 1, "WeaponRecipes.java:299", new String[] { "L", "M" },
                        keys('L', "hbmsntm:pellet_buckshot", 'M', "hbmsntm:mine_ap"), 'L', "hbmsntm:nugget_lead"),
                // CraftingManager.java:678-679: sand meta 0 / meta 1 (red sand) and trinitite
                shapeless("waste_trinitite", "hbmsntm:waste_trinitite", 1, "CraftingManager.java:678",
                        List.of("minecraft:sand", "hbmsntm:trinitite"), 0, "minecraft:red_sand"),
                shapeless("waste_trinitite_red", "hbmsntm:waste_trinitite_red", 1, "CraftingManager.java:679",
                        List.of("minecraft:red_sand", "hbmsntm:trinitite"), 0, "minecraft:sand"));
    }

    /** CraftingManager.java:265-266,:267,:269,:271: the empty shell and two billets of the same kind give the filled shell; the meta is the EnumBatterySC ordinal (ItemBatterySC.java:24-35). */
    private record Cell(String id, int meta, String billet, String line) { }

    private static List<Cell> batteryCells() {
        return List.of(
                new Cell("battery_sc_waste", 1, "hbmsntm:billet_nuclear_waste", "CraftingManager.java:265"),
                new Cell("battery_sc_ra226", 2, "hbmsntm:billet_ra226", "CraftingManager.java:266"),
                new Cell("battery_sc_tc99", 3, "hbmsntm:billet_technetium", "CraftingManager.java:267"),
                new Cell("battery_sc_pu238", 5, "hbmsntm:billet_pu238", "CraftingManager.java:269"),
                new Cell("battery_sc_au198", 7, "hbmsntm:billet_au198", "CraftingManager.java:271"));
    }

    private static CraftingInput grid(Craft c, boolean wrong, boolean every) {
        List<ItemStack> cells = new ArrayList<>();
        if(c.pattern() != null) {
            boolean replaced = false;
            for(String rowText : c.pattern()) for(char ch : rowText.toCharArray()) {
                if(ch == ' ') {
                    cells.add(ItemStack.EMPTY);
                } else if(ch == c.wrongKey() && wrong && (every || !replaced)) {
                    cells.add(stack(c.wrong()));
                    replaced = true;
                } else {
                    cells.add(stack(c.key().get(ch)));
                }
            }
            return CraftingInput.of(c.pattern()[0].length(), c.pattern().length, cells);
        }
        for(int i = 0; i < c.shapeless().size(); i++) cells.add(stack(wrong && i == c.wrongIndex() ? c.wrong() : c.shapeless().get(i)));
        return CraftingInput.of(cells.size(), 1, cells);
    }

    private static CraftingRecipe recipe(ServerLevel level, String id) {
        Optional<RecipeHolder<?>> holder = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, id));
        check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "crafting recipe hbmsntm:" + id + " is not loaded");
        return (CraftingRecipe) holder.get().value();
    }

    /**
     * The 12 crafting recipes assembled from the original's patterns: the exact grid gives the original's result and count, one wrong ingredient does
     * not match, every member of a tag ingredient is accepted. Together with {@link #battery_sc_recipes} and {@link #trinitite_smelting} these are the 19
     * recipe ids of C.md section 2; det_nuke (CraftingManager.java:520: PFP / DCD / PFP, P neutron_reflector, F the CONTROLLER circuit, D det_charge,
     * C man_core) is the recipe the recipe manager finds for the original's grid, one det_nuke.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_crafting_recipes", timeoutTicks = 200)
    public static void crafting_recipes(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            List<Craft> list = crafts();
            int memberGrids = 0;
            for(Craft c : list) {
                CraftingRecipe recipe = recipe(level, c.id());
                CraftingInput exact = grid(c, false, false);
                check(recipe.matches(exact, level), c.id() + " does not match the original's grid (" + c.line() + ")");
                ItemStack result = recipe.assemble(exact, level.registryAccess());
                check(result.is(item(c.result())) && result.getCount() == c.count() && MetaHelper.getMeta(result) == 0,
                        c.id() + " yields " + result + " meta " + MetaHelper.getMeta(result) + ", expected " + c.count() + " x " + c.result() + " (" + c.line() + ")");
                check(!recipe.matches(grid(c, true, false), level), c.id() + " still matches with " + c.wrong() + " in place of an ingredient (" + c.line() + ")");
                if(c.key() != null) for(Map.Entry<Character, String> e : c.key().entrySet()) {
                    if(!e.getValue().startsWith("#")) continue;
                    for(Item m : members(tag(e.getValue().substring(1)))) {
                        CraftingInput withMember = grid(new Craft(c.id(), c.result(), c.count(), c.line(), c.pattern(), c.key(), null, e.getKey(), -1, key(m)), true, true);
                        check(recipe.matches(withMember, level), c.id() + " does not accept " + key(m) + " of " + e.getValue() + " for " + e.getKey());
                        memberGrids++;
                    }
                } else for(int i = 0; i < c.shapeless().size(); i++) {
                    if(!c.shapeless().get(i).startsWith("#")) continue;
                    for(Item m : members(tag(c.shapeless().get(i).substring(1)))) {
                        List<String> replaced = new ArrayList<>(c.shapeless());
                        replaced.set(i, key(m));
                        List<ItemStack> cells = new ArrayList<>();
                        for(String spec : replaced) cells.add(stack(spec));
                        check(recipe.matches(CraftingInput.of(cells.size(), 1, cells), level), c.id() + " does not accept " + key(m) + " of " + c.shapeless().get(i));
                        memberGrids++;
                    }
                }
            }
            check(list.size() == 12, "the table lists " + list.size() + " recipes, expected 12 plus the five battery_sc fills");
            Craft detNuke = shaped("det_nuke", "hbmsntm:det_nuke", 1, "CraftingManager.java:520", new String[] { "PFP", "DCD", "PFP" },
                    keys('P', "hbmsntm:neutron_reflector", 'F', "hbmsntm:circuit_control_unit", 'D', "hbmsntm:det_charge", 'C', "hbmsntm:fat_man_core"), 'C', "hbmsntm:gadget_core");
            CraftingInput detGrid = grid(detNuke, false, false);
            Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, detGrid, level);
            check(found.isPresent() && found.get().id().equals(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "det_nuke")),
                    "the recipe manager finds " + found.map(h -> h.id().toString()).orElse("nothing") + " for the original's det_nuke grid (CraftingManager.java:520)");
            ItemStack detResult = found.get().value().assemble(detGrid, level.registryAccess());
            check(detResult.is(item("hbmsntm:det_nuke")) && detResult.getCount() == 1, "the det_nuke grid yields " + detResult + ", expected one det_nuke (CraftingManager.java:520)");
            check(!recipe(level, "det_nuke").matches(grid(detNuke, true, false), level), "det_nuke still matches with a gadget_core in place of the man_core");
            LOGGER.info("{} crafting_recipes: {} recipes match the original's grid and result, wrong grids rejected, {} tag-member grids accepted", TAG, list.size(), memberGrids);
        }).run();
        passed("crafting_recipes").run();
        helper.succeed();
    }

    /**
     * battery_sc: the shell battery_sc_empty makes (CraftingManager.java:264, meta EMPTY 0) with two billets of one kind gives the filled shell of the
     * meta in ItemBatterySC.java:24-35 (CraftingManager.java:265-267,:269,:271 use DictFrame.fromOne(battery_sc, EMPTY), an exact meta 0 stack); a
     * shell of any other meta is not accepted, and neither is a different billet.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_battery_sc_recipes", timeoutTicks = 100)
    public static void battery_sc_recipes(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Craft emptyCraft = crafts().get(3);
            check(emptyCraft.id().equals("battery_sc_empty"), "the table's fourth recipe is " + emptyCraft.id());
            CraftingRecipe empty = recipe(level, "battery_sc_empty");
            ItemStack shell = empty.assemble(grid(emptyCraft, false, false), level.registryAccess());
            check(shell.is(NtmItems.BATTERY_SC.get()) && MetaHelper.getMeta(shell) == 0, "battery_sc_empty yields " + shell + " meta " + MetaHelper.getMeta(shell) + ", expected the shell of meta 0");
            List<Cell> cells = batteryCells();
            for(Cell cell : cells) {
                CraftingRecipe recipe = recipe(level, cell.id());
                ItemStack billet = stack(cell.billet());
                CraftingInput exact = CraftingInput.of(3, 1, List.of(shell.copy(), billet.copy(), billet.copy()));
                check(recipe.matches(exact, level), cell.id() + " does not accept the shell battery_sc_empty makes with two " + cell.billet() + " (" + cell.line() + ")");
                ItemStack result = recipe.assemble(exact, level.registryAccess());
                check(result.is(NtmItems.BATTERY_SC.get()) && result.getCount() == 1 && MetaHelper.getMeta(result) == cell.meta(),
                        cell.id() + " yields " + result + " meta " + MetaHelper.getMeta(result) + ", expected battery_sc meta " + cell.meta() + " (" + cell.line() + ")");
                for(int otherMeta : new int[] { 1, 4, 9 }) {
                    ItemStack other = shell.copy();
                    MetaHelper.setMeta(other, otherMeta);
                    check(!recipe.matches(CraftingInput.of(3, 1, List.of(other, billet.copy(), billet.copy())), level), cell.id() + " accepts a shell of meta " + otherMeta);
                }
                check(!recipe.matches(CraftingInput.of(3, 1, List.of(shell.copy(), billet.copy(), stack("hbmsntm:billet_u238"))), level), cell.id() + " accepts a billet of another kind");
                check(!recipe.matches(CraftingInput.of(2, 1, List.of(shell.copy(), billet.copy())), level), cell.id() + " accepts one billet");
            }
            LOGGER.info("{} battery_sc_recipes: the empty shell and {} filled shells (metas 1, 2, 3, 5, 7) as in the original", TAG, cells.size());
        }).run();
        passed("battery_sc_recipes").run();
        helper.succeed();
    }

    /**
     * SmeltingRecipes.java:129-130: GameRegistry.addSmelting(waste_trinitite and waste_trinitite_red, glass_trinitite, 0.25F). 1.7.10 furnaces cook
     * 200 ticks; NEO's smelting recipe states it.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11c_trinitite_smelting", timeoutTicks = 100)
    public static void trinitite_smelting(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Map<String, Block> rows = new LinkedHashMap<>();
            rows.put("glass_trinitite_from_smelting_waste_trinitite", NtmBlocks.WASTE_TRINITITE.get());
            rows.put("glass_trinitite_from_smelting_waste_trinitite_red", NtmBlocks.WASTE_TRINITITE_RED.get());
            for(Map.Entry<String, Block> e : rows.entrySet()) {
                Optional<RecipeHolder<?>> holder = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, e.getKey()));
                check(holder.isPresent() && holder.get().value() instanceof SmeltingRecipe, e.getKey() + " is not a loaded smelting recipe");
                SmeltingRecipe recipe = (SmeltingRecipe) holder.get().value();
                ItemStack result = recipe.getResultItem(level.registryAccess());
                check(result.is(NtmBlocks.GLASS_TRINITITE.asItem()) && result.getCount() == 1, e.getKey() + " yields " + result + ", expected one glass_trinitite");
                check(recipe.getExperience() == 0.25F && recipe.getCookingTime() == 200, e.getKey() + ": experience " + recipe.getExperience() + ", " + recipe.getCookingTime() + " ticks, expected 0.25 and 200");
                check(recipe.matches(new SingleRecipeInput(new ItemStack(e.getValue())), level), e.getKey() + " does not accept " + e.getValue());
                Block other = e.getValue() == NtmBlocks.WASTE_TRINITITE.get() ? NtmBlocks.WASTE_TRINITITE_RED.get() : NtmBlocks.WASTE_TRINITITE.get();
                check(!recipe.matches(new SingleRecipeInput(new ItemStack(other)), level), e.getKey() + " also accepts " + other);
                check(!recipe.matches(new SingleRecipeInput(new ItemStack(Items.SAND)), level), e.getKey() + " accepts sand");
                // the furnace lookup finds it for its own input
                Optional<RecipeHolder<SmeltingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(e.getValue())), level);
                check(found.isPresent() && found.get().value().getResultItem(level.registryAccess()).is(NtmBlocks.GLASS_TRINITITE.asItem()), "the furnace does not smelt " + e.getValue() + " to glass_trinitite");
            }
        }).run();
        passed("trinitite_smelting").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- g. hazard

    /** HazardRegistry.java:207 HazardSystem.register(trinitite, makeData(RADIATION, trn * ingot)); trn :127 = 0.1F, ingot :134 = 1.0F. :208 is block_trinitite (V11HBlockGameTests.block_hazards), not the glass block. */
    @GameTest(template = TEMPLATE, batch = "hbm11c_trinitite_hazard", timeoutTicks = 100)
    public static void trinitite_hazard(GameTestHelper helper) {
        guard(() -> {
            ItemStack trinitite = new ItemStack(NtmItems.TRINITITE.get());
            float level = HazardSystem.getHazardLevelFromStack(trinitite, HazardRegistry.RADIATION);
            check(Math.abs(level - 0.1F) <= 1e-6F, "trinitite radiation is " + level + ", expected 0.1 (HazardRegistry.java:207)");
            List<HazardEntry> entries = HazardSystem.getHazardsFromStack(trinitite);
            check(entries.size() == 1, "trinitite has " + entries.size() + " hazard entries, expected only the radiation");
            check(HazardSystem.getHazardsFromStack(new ItemStack(NtmBlocks.GLASS_TRINITITE.asItem())).isEmpty(), "the glass_trinitite block carries a hazard (the original registers none)");
        }).run();
        passed("trinitite_hazard").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- h. glass tag

    /** OreDictManager.java:637 registerOre("blockGlass", glass_trinitite); KEY_ANYGLASS = "blockGlass" (:58) is chem.laminate's glass input (ChemicalPlantRecipes.java:371); NEO mapping: c:glass_blocks. */
    @GameTest(template = TEMPLATE, batch = "hbm11c_glass_trinitite_tag", timeoutTicks = 100)
    public static void glass_trinitite_tag(GameTestHelper helper) {
        guard(() -> {
            ItemStack glass = new ItemStack(NtmBlocks.GLASS_TRINITITE.asItem());
            check(glass.is(tag("c:glass_blocks")), "glass_trinitite is not in c:glass_blocks");
            GenericRecipe laminate = ChemicalPlantRecipes.INSTANCE.recipeNameMap.get("chem.laminate");
            check(laminate != null && laminate.inputItem != null, "chem.laminate is not registered");
            boolean accepted = false;
            for(AStack a : laminate.inputItem) {
                if(a instanceof TagStack t && t.tag.equals(tag("c:glass_blocks")) && t.matchesRecipe(glass, false)) accepted = true;
            }
            check(accepted, "chem.laminate's glass input does not accept glass_trinitite");
        }).run();
        passed("glass_trinitite_tag").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- i. glass block

    /** ModBlocks.java:1648: setLightLevel(5F / 15F) (light 5) and setHardness(0.3F) (strength 0.3), like the other glass at :1645-1647. */
    @GameTest(template = TEMPLATE, batch = "hbm11c_glass_trinitite_block", timeoutTicks = 100)
    public static void glass_trinitite_block(GameTestHelper helper) {
        guard(() -> {
            BlockPos rel = new BlockPos(4, 1, 4);
            helper.setBlock(rel, NtmBlocks.GLASS_TRINITITE.get());
            BlockState state = helper.getBlockState(rel);
            check(state.getLightEmission() == 5, "glass_trinitite light is " + state.getLightEmission() + ", expected 5");
            float hardness = state.getDestroySpeed(helper.getLevel(), helper.absolutePos(rel));
            check(hardness == 0.3F, "glass_trinitite hardness is " + hardness + ", expected 0.3");
            check(NtmBlocks.GLASS_BORON.get().defaultBlockState().getLightEmission() == 0, "glass_boron emits light (ModBlocks.java:1645 sets none)");
        }).run();
        passed("glass_trinitite_block").run();
        helper.succeed();
    }

    // The boytarget row (AssemblyMachineRecipes.java:705-706) and the 22 rows of 1.1C are asserted in RecipeCompletionGameTests.
}
