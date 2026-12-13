package com.hbm.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.NtmMenuTypes;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.SlotCraftingOutput;
import com.hbm.inventory.SlotTakeOnly;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.menus.MachineElectrolyserFluidMenu;
import com.hbm.inventory.menus.MachineElectrolyserMetalMenu;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes.ElectrolysisRecipe;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes.ElectrolysisMetalRecipe;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.hbm.network.toserver.CompoundTagControl;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

import static com.hbm.gametest.ElectrolyserGameTests.CORE;
import static com.hbm.gametest.ElectrolyserGameTests.describe;
import static com.hbm.gametest.ElectrolyserGameTests.place;
import static com.hbm.gametest.ElectrolyserGameTests.ports;
import static com.hbm.gametest.ElectrolyserGameTests.same;
import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1E (migration/1.1/E.md, the GameTest bullet of section "证据"), the electrolysis machine's menus and tables: automation
 * through the proxies' item capability, the two menus' slots and clicks, shift-clicking, opening the last selected page, the sgm / sgf page switch
 * through CompoundTagControl and its 12-block range, the two default recipe tables against the original, and reading recipe files. The machine itself
 * is in {@link ElectrolyserGameTests}. Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per check as file:line: tileentity/machine/TileEntityElectrolyser.java (TE below),
 * inventory/container/ContainerElectrolyserFluid.java and ContainerElectrolyserMetal.java, inventory/gui/GUIElectrolyserFluid.java:42-51 and
 * GUIElectrolyserMetal.java:58-67 (the page buttons send sgm / sgf), tileentity/TileEntityMachineBase.java:83-94 (12 blocks),
 * inventory/recipes/ElectrolyserFluidRecipes.java and ElectrolyserMetalRecipes.java. NEO's deliberate differences are asserted as NEO and marked so:
 * the metal page's shift-click bound (the original's par2 <= 10 / merge from 11, ContainerElectrolyserMetal.java:57-58), the fluid table's duration key
 * (the original tests "duraion", ElectrolyserFluidRecipes.java:85-86), and the refused rows (duration below 1, more byproducts than slots, unknown material).
 * <p>
 * Real classes and state: the placed machine, NeoForge's item capability as registered (SidedInvWrapper on the proxies), the menus with real clicks and
 * quickMoveStack, ServerPlayerGameMode.useItemOn by a NeoForge FakePlayer whose openMenu records the menu the server creates and rebuilds the client
 * menu from the extra data (FakePlayer opens nothing by itself), CompoundTagControl.apply, the live static tables, the recipe file loader on files in a
 * temporary directory under the server's working directory (deleted afterwards; the live tables are restored in the same tick). Not evidence: the client
 * screens, the button clicks and their sound, JEI, a dedicated server with real players and network packets, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class ElectrolyserMenuGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11e]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    /** A FakePlayer that keeps the menus the server opens for it (the stock FakePlayer opens none) and rebuilds each client menu from the extra data. */
    private static class TestPlayer extends FakePlayer {
        final List<AbstractContainerMenu> opened = new ArrayList<>();
        final List<AbstractContainerMenu> clientMenus = new ArrayList<>();
        final List<BlockPos> clientPositions = new ArrayList<>();
        int nextId = 1;

        TestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "hbm11e"));
        }

        @Override public void displayClientMessage(Component component, boolean actionBar) { }
        @Override public void sendSystemMessage(Component component) { }

        @Override
        public OptionalInt openMenu(@Nullable MenuProvider provider, @Nullable Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            if(provider == null) return OptionalInt.empty();
            int id = this.nextId++;
            AbstractContainerMenu menu = provider.createMenu(id, this.getInventory(), this);
            if(menu == null) return OptionalInt.empty();
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), this.registryAccess(), ConnectionType.OTHER);
            try {
                if(extraDataWriter != null) extraDataWriter.accept(buf);
                int start = buf.readerIndex();
                this.clientPositions.add(buf.readBlockPos());
                buf.readerIndex(start);
                this.clientMenus.add(menu.getType().create(id, this.getInventory(), buf));
            } finally {
                buf.release();
            }
            this.opened.add(menu);
            this.containerMenu = menu;
            return OptionalInt.of(id);
        }

        AbstractContainerMenu last() {
            return this.opened.isEmpty() ? null : this.opened.get(this.opened.size() - 1);
        }
    }

    private static TestPlayer player(GameTestHelper helper, MachineElectrolyserBlockEntity be, double dx) {
        TestPlayer p = new TestPlayer(helper.getLevel());
        BlockPos c = be.getBlockPos();
        p.setPos(c.getX() + 0.5D + dx, c.getY() + 0.5D, c.getZ() + 0.5D);
        return p;
    }

    private static void rightClick(TestPlayer p, BlockPos abs) {
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
    }

    private static CompoundTag flag(String... keys) {
        CompoundTag tag = new CompoundTag();
        for(String k : keys) tag.putBoolean(k, true);
        return tag;
    }

    private static String typeOf(AbstractContainerMenu menu) {
        return menu == null ? "none" : String.valueOf(BuiltInRegistries.MENU.getKey(menu.getType()));
    }

    private static void clearAll(MachineElectrolyserBlockEntity be, TestPlayer p) {
        for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
        if(p != null) p.getInventory().clearContent();
    }

    // ---------------------------------------------------------------- 1. automation

    // Covers TE:102-116: every face offers slots 11-20 (getAccessibleSlotsFromSide), only slot 14 accepts and only items with a metal row
    // (isItemValidForSlot, ElectrolyserMetalRecipes.getRecipe), everything but 14 can be extracted (canExtractItem); through NeoForge's item capability
    // on a proxy of each port group and on the core.
    @GameTest(template = TEMPLATE, batch = "hbm11e_automation", timeoutTicks = 100)
    public static void electrolyser_automation(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            check(!be.canPlaceItem(14, new ItemStack(Items.DIRT)) && be.canPlaceItem(14, new ItemStack(NtmItems.CRYSTAL_IRON.get())),
                    "canPlaceItem(14): dirt " + be.canPlaceItem(14, new ItemStack(Items.DIRT)) + ", iron crystal " + be.canPlaceItem(14, new ItemStack(NtmItems.CRYSTAL_IRON.get())));
            for(int slot : new int[] { 0, 1, 3, 5, 11, 15 }) check(!be.canPlaceItem(slot, new ItemStack(NtmItems.CRYSTAL_IRON.get())), "canPlaceItem(" + slot + ") accepts a crystal (TE:110)");

            List<BlockPos> targets = new ArrayList<>();
            List<DirPos> ports = ports(CORE, Direction.NORTH);
            for(int i : new int[] { 1, 5, 10, 14 }) targets.add(ports.get(i).makeCompat());
            targets.add(CORE);
            int handlers = 0;
            for(BlockPos rel : targets) {
                BlockPos abs = helper.absolutePos(rel);
                for(Direction side : Direction.values()) {
                    String label = rel + " side " + side;
                    clearAll(be, null);
                    for(int s = 11; s <= 20; s++) if(s != 14) be.setItem(s, new ItemStack(NtmItems.POWDER_IRON.get(), s - 10));
                    IItemHandler h = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, abs, side);
                    check(h != null && h.getSlots() == 10, label + ": the item handler is " + (h == null ? "missing" : h.getSlots() + " slots") + ", expected slots 11-20");
                    for(int i = 0; i < 10; i++) {
                        int slot = 11 + i;
                        ItemStack want = slot == 14 ? ItemStack.EMPTY : new ItemStack(NtmItems.POWDER_IRON.get(), slot - 10);
                        check(same(h.getStackInSlot(i), want), label + ": handler slot " + i + " shows " + describe(h.getStackInSlot(i)) + ", expected machine slot " + slot);
                        // insertion: only the crystal slot, only crystals with a row
                        ItemStack crystal = new ItemStack(NtmItems.CRYSTAL_IRON.get());
                        ItemStack rest = h.insertItem(i, crystal, true);
                        check(slot == 14 ? rest.isEmpty() : same(rest, crystal), label + ": inserting an iron crystal into slot " + slot + " left " + describe(rest));
                        if(slot != 14) {
                            ItemStack out = h.extractItem(i, 1, true);
                            check(same(out, new ItemStack(NtmItems.POWDER_IRON.get(), 1)), label + ": extracting from slot " + slot + " gave " + describe(out));
                        }
                    }
                    check(same(h.insertItem(3, new ItemStack(Items.DIRT), true), new ItemStack(Items.DIRT)), label + ": dirt goes into the crystal slot");
                    check(same(h.insertItem(3, new ItemStack(NtmItems.CRYSTAL_RARE.get(), 4), false), ItemStack.EMPTY) && same(be.getItem(14), new ItemStack(NtmItems.CRYSTAL_RARE.get(), 4)),
                            label + ": four rare earth crystals did not go into slot 14: " + describe(be.getItem(14)));
                    check(h.extractItem(3, 1, false).isEmpty() && be.getItem(14).getCount() == 4, label + ": the crystal slot gave a crystal back");
                    check(same(h.extractItem(9, 64, false), new ItemStack(NtmItems.POWDER_IRON.get(), 10)) && be.getItem(20).isEmpty(), label + ": slot 20 did not empty");
                    handlers++;
                }
            }
            clearAll(be, null);
            LOGGER.info("{} automation: {} handlers (4 proxies and the core, 6 faces) show slots 11-20, take only metal-row crystals into 14, never give 14", TAG, handlers);
        }).run();
        passed("electrolyser_automation").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. menus

    /** {menu slot, machine slot, x, y, takeOnly} of ContainerElectrolyserFluid.java:24-42. */
    private static final int[][] FLUID_SLOTS = { { 0, 0, 186, 109, 0 }, { 1, 1, 186, 140, 0 }, { 2, 2, 186, 158, 0 }, { 3, 3, 6, 18, 0 }, { 4, 4, 6, 54, 1 },
            { 5, 5, 24, 18, 0 }, { 6, 6, 24, 54, 1 }, { 7, 7, 78, 18, 0 }, { 8, 8, 78, 54, 1 }, { 9, 9, 134, 18, 0 }, { 10, 10, 134, 54, 1 },
            { 11, 11, 154, 18, 1 }, { 12, 12, 154, 36, 1 }, { 13, 13, 154, 54, 1 } };
    /** ContainerElectrolyserMetal.java:23-35: battery, upgrades, the crystal (machine 14), the six byproducts (SlotCraftingOutput). */
    private static final int[][] METAL_SLOTS = { { 0, 0, 186, 109, 0 }, { 1, 1, 186, 140, 0 }, { 2, 2, 186, 158, 0 }, { 3, 14, 10, 22, 0 },
            { 4, 15, 136, 18, 1 }, { 5, 16, 154, 18, 1 }, { 6, 17, 136, 36, 1 }, { 7, 18, 154, 36, 1 }, { 8, 19, 136, 54, 1 }, { 9, 20, 154, 54, 1 } };

    private static void checkLayout(AbstractContainerMenu menu, MachineElectrolyserBlockEntity be, int[][] layout, String page) {
        check(menu.slots.size() == layout.length + 36, page + ": " + menu.slots.size() + " slots, expected " + layout.length + " + 36");
        for(int[] r : layout) {
            Slot slot = menu.slots.get(r[0]);
            check(slot.container == be && slot.getContainerSlot() == r[1] && slot.x == r[2] && slot.y == r[3], page + ": menu slot " + r[0] + " is machine slot "
                    + slot.getContainerSlot() + " at " + slot.x + "," + slot.y + ", expected " + r[1] + " at " + r[2] + "," + r[3]);
            boolean takeOnly = slot instanceof SlotTakeOnly || slot instanceof SlotCraftingOutput;
            check(takeOnly == (r[4] == 1), page + ": menu slot " + r[0] + " is " + slot.getClass().getSimpleName());
        }
        // the player inventory from the first slot after the machine: three rows at y 122, the hotbar at y 180, x from 8 (:44-52 / :37-45)
        for(int i = 0; i < 36; i++) {
            Slot slot = menu.slots.get(layout.length + i);
            int invIndex = i < 27 ? i + 9 : i - 27;
            int x = 8 + (i % 9) * 18, y = i < 27 ? 122 + (i / 9) * 18 : 180;
            check(slot.getContainerSlot() == invIndex && slot.x == x && slot.y == y, page + ": menu slot " + (layout.length + i) + " is inventory slot " + slot.getContainerSlot() + " at " + slot.x + "," + slot.y);
        }
    }

    /** One left click with {@code carried} on the cursor; returns what the cursor holds afterwards. */
    private static ItemStack click(AbstractContainerMenu menu, TestPlayer p, int slot, ItemStack carried) {
        menu.setCarried(carried);
        menu.clicked(slot, 0, ClickType.PICKUP, p);
        ItemStack after = menu.getCarried();
        menu.setCarried(ItemStack.EMPTY);
        return after;
    }

    // Covers the slot layouts of both containers and that the menu slots carry no filter: the plain Slots take any item (the crystal slot, the battery,
    // the upgrades, the fluid identifier and the container inputs), the take-only slots (SlotTakeOnly, SlotCraftingOutput) take nothing.
    @GameTest(template = TEMPLATE, batch = "hbm11e_menu_slots", timeoutTicks = 100)
    public static void electrolyser_menu_slots(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            TestPlayer p = player(helper, be, 3D);
            MachineElectrolyserFluidMenu fluid = new MachineElectrolyserFluidMenu(1, p.getInventory(), be);
            MachineElectrolyserMetalMenu metal = new MachineElectrolyserMetalMenu(2, p.getInventory(), be);
            checkLayout(fluid, be, FLUID_SLOTS, "fluid page");
            checkLayout(metal, be, METAL_SLOTS, "metal page");

            // the metal page: dirt into the crystal slot (a plain Slot, ContainerElectrolyserMetal.java:28), and back out
            ItemStack dirt = new ItemStack(Items.DIRT, 3);
            ItemStack left = click(metal, p, 3, dirt.copy());
            check(left.isEmpty() && same(be.getItem(14), dirt), "clicking dirt into the metal page crystal slot left the cursor " + describe(left) + ", slot 14 " + describe(be.getItem(14)));
            left = click(metal, p, 3, ItemStack.EMPTY);
            check(same(left, dirt) && be.getItem(14).isEmpty(), "picking the dirt back up left " + describe(be.getItem(14)));
            for(int s = 0; s < 3; s++) {
                left = click(metal, p, s, new ItemStack(Items.COBBLESTONE));
                check(left.isEmpty() && be.getItem(s).is(Items.COBBLESTONE), "metal page slot " + s + " refuses cobblestone");
                be.setItem(s, ItemStack.EMPTY);
            }
            for(int s = 4; s < 10; s++) {
                left = click(metal, p, s, dirt.copy());
                check(same(left, dirt) && be.getItem(METAL_SLOTS[s][1]).isEmpty(), "metal page byproduct slot " + s + " took dirt");
            }

            // the fluid page: plain slots 0, 1, 2, 3, 5, 7, 9 take anything; 4, 6, 8, 10-13 take nothing
            for(int[] r : FLUID_SLOTS) {
                left = click(fluid, p, r[0], dirt.copy());
                if(r[4] == 0) {
                    check(left.isEmpty() && same(be.getItem(r[1]), dirt), "fluid page slot " + r[0] + " refuses dirt (" + describe(be.getItem(r[1])) + ")");
                } else {
                    check(same(left, dirt) && be.getItem(r[1]).isEmpty(), "fluid page take-only slot " + r[0] + " took dirt");
                }
                be.setItem(r[1], ItemStack.EMPTY);
            }
            // a take-only slot still gives its item
            be.setItem(11, new ItemStack(NtmItems.POWDER_IRON.get(), 2));
            left = click(fluid, p, 11, ItemStack.EMPTY);
            check(same(left, new ItemStack(NtmItems.POWDER_IRON.get(), 2)) && be.getItem(11).isEmpty(), "the byproduct slot 11 did not give its iron powder");
            be.setItem(15, new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3));
            left = click(metal, p, 4, ItemStack.EMPTY);
            check(same(left, new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)) && be.getItem(15).isEmpty(), "the byproduct slot 15 did not give its lithium");
            clearAll(be, p);
        }).run();
        passed("electrolyser_menu_slots").run();
        helper.succeed();
    }

    // Covers transferStackInSlot of both pages: machine slots go to the inventory (ContainerElectrolyserFluid.java:64-67, Metal :57-60); from the
    // inventory batteries go to 0, upgrades to 1-2, on the fluid page fluid identifiers to 3 and nothing else moves (:70-84), on the metal page everything
    // else goes to the crystal slot (:63-75). NEO: the metal page's machine slots are menu slots 0-9 and the inventory starts at 10, so the first
    // inventory slot moves into the machine (the original's par2 <= 10 / merge from 11 treats it as a machine slot).
    @GameTest(template = TEMPLATE, batch = "hbm11e_menu_shift", timeoutTicks = 100)
    public static void electrolyser_menu_shift(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            TestPlayer p = player(helper, be, 3D);
            MachineElectrolyserMetalMenu metal = new MachineElectrolyserMetalMenu(1, p.getInventory(), be);
            MachineElectrolyserFluidMenu fluid = new MachineElectrolyserFluidMenu(2, p.getInventory(), be);
            var inv = p.getInventory();

            // metal page, first inventory slot (menu 10 = inventory slot 9): a crystal goes into the crystal slot (NEO)
            clearAll(be, p);
            inv.setItem(9, new ItemStack(NtmItems.CRYSTAL_IRON.get(), 5));
            metal.quickMoveStack(p, 10);
            check(same(be.getItem(14), new ItemStack(NtmItems.CRYSTAL_IRON.get(), 5)) && inv.getItem(9).isEmpty(),
                    "metal page: shift-clicking the first inventory slot left slot 14 " + describe(be.getItem(14)) + ", inventory slot 9 " + describe(inv.getItem(9)) + " (NEO: bound 9, inventory from 10)");
            // dirt from another inventory slot also goes to the crystal slot once it is free; while it holds a crystal nothing moves
            inv.setItem(10, new ItemStack(Items.DIRT, 2));
            metal.quickMoveStack(p, 11);
            check(same(inv.getItem(10), new ItemStack(Items.DIRT, 2)) && be.getItem(14).is(NtmItems.CRYSTAL_IRON.get()), "metal page: dirt moved onto the iron crystals");
            be.setItem(14, ItemStack.EMPTY);
            metal.quickMoveStack(p, 11);
            check(same(be.getItem(14), new ItemStack(Items.DIRT, 2)) && inv.getItem(10).isEmpty(), "metal page: dirt did not go into the empty crystal slot (:71-74)");
            // battery to 0, upgrade to 1-2
            inv.setItem(11, new ItemStack(NtmItems.BATTERY_CREATIVE.get()));
            inv.setItem(12, new ItemStack(NtmItems.UPGRADE_SPEED_1.get()));
            metal.quickMoveStack(p, 12);
            metal.quickMoveStack(p, 13);
            check(be.getItem(0).is(NtmItems.BATTERY_CREATIVE.get()) && be.getItem(1).is(NtmItems.UPGRADE_SPEED_1.get()), "metal page: battery / upgrade went to "
                    + describe(be.getItem(0)) + " / " + describe(be.getItem(1)));
            // a byproduct goes to the inventory, the hotbar's last slot first
            be.setItem(15, new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3));
            metal.quickMoveStack(p, 4);
            check(be.getItem(15).isEmpty() && same(inv.getItem(8), new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 3)), "metal page: the byproduct went to " + describe(inv.getItem(8)));
            // the crystal slot itself goes back to the inventory
            metal.quickMoveStack(p, 3);
            check(be.getItem(14).isEmpty(), "metal page: the crystal slot did not empty into the inventory");

            // fluid page: identifier to 3, battery to 0, upgrade to 1-2, anything else stays
            clearAll(be, p);
            inv.setItem(9, new ItemStack(NtmItems.FLUID_IDENTIFIER_MULTI.get()));
            inv.setItem(10, new ItemStack(NtmItems.BATTERY_CREATIVE.get()));
            inv.setItem(11, new ItemStack(NtmItems.UPGRADE_POWER_1.get()));
            inv.setItem(12, new ItemStack(NtmItems.CRYSTAL_IRON.get(), 2));
            fluid.quickMoveStack(p, 14);
            fluid.quickMoveStack(p, 15);
            fluid.quickMoveStack(p, 16);
            ItemStack moved = fluid.quickMoveStack(p, 17);
            check(be.getItem(3).is(NtmItems.FLUID_IDENTIFIER_MULTI.get()) && inv.getItem(9).isEmpty(), "fluid page: the identifier went to " + describe(be.getItem(3)) + " (:78-80)");
            check(be.getItem(0).is(NtmItems.BATTERY_CREATIVE.get()) && be.getItem(1).is(NtmItems.UPGRADE_POWER_1.get()), "fluid page: battery / upgrade went to "
                    + describe(be.getItem(0)) + " / " + describe(be.getItem(1)));
            check(moved.isEmpty() && same(inv.getItem(12), new ItemStack(NtmItems.CRYSTAL_IRON.get(), 2)) && be.getItem(14).isEmpty(), "fluid page: a crystal moved (:82-84 returns null)");
            // machine slots 0-13 go to the inventory
            be.setItem(11, new ItemStack(NtmItems.POWDER_IRON.get(), 4));
            fluid.quickMoveStack(p, 11);
            check(be.getItem(11).isEmpty() && same(inv.getItem(8), new ItemStack(NtmItems.POWDER_IRON.get(), 4)), "fluid page: the byproduct went to " + describe(inv.getItem(8)));
            clearAll(be, p);
        }).run();
        passed("electrolyser_menu_shift").run();
        helper.succeed();
    }

    // Covers provideContainer :540-545 (-1 from onBlockActivated, MachineElectrolyser.java:54-56, opens lastSelectedGUI: 0 the fluid page, else the metal
    // page; the field starts at 0, :72), receiveControl :555-562 (sgm -> 1, sgf -> 0, then the page opens for the player), the NBT key :461 / :482,
    // hasPermission :564-567 = isUseableByPlayer (TileEntityMachineBase.java:83-94: this tile still in place, distance squared to the centre <= 12 * 12).
    @GameTest(template = TEMPLATE, batch = "hbm11e_menu_open", timeoutTicks = 100)
    public static void electrolyser_menu_open(GameTestHelper helper) {
        guard(() -> {
            MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
            BlockPos core = be.getBlockPos();
            MenuType<?> fluidType = NtmMenuTypes.MACHINE_ELECTROLYSER_FLUID.get();
            MenuType<?> metalType = NtmMenuTypes.MACHINE_ELECTROLYSER_METAL.get();
            check(BuiltInRegistries.MENU.getKey(fluidType).equals(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "machine_electrolyser_fluid"))
                    && BuiltInRegistries.MENU.getKey(metalType).equals(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "machine_electrolyser_metal")),
                    "menu ids " + BuiltInRegistries.MENU.getKey(fluidType) + " / " + BuiltInRegistries.MENU.getKey(metalType));
            TestPlayer p = player(helper, be, 3D);
            check(be.getLastSelectedGUI() == 0, "a new machine selects page " + be.getLastSelectedGUI());

            // right-click a front proxy and a top dummy: the fluid page, the client menu found the core from the clicked block
            BlockPos proxy = helper.absolutePos(ports(CORE, Direction.NORTH).get(14).makeCompat());
            BlockPos top = helper.absolutePos(ElectrolyserGameTests.at(CORE, Direction.NORTH, 0, -1, 3));
            for(BlockPos clicked : new BlockPos[] { proxy, top }) {
                int before = p.opened.size();
                rightClick(p, clicked);
                check(p.opened.size() == before + 1 && p.last().getType() == fluidType, "right-clicking " + clicked + " opened " + (p.opened.size() - before) + " menus, last " + typeOf(p.last()));
                AbstractContainerMenu client = p.clientMenus.get(p.clientMenus.size() - 1);
                check(client instanceof MachineElectrolyserFluidMenu f && f.be == be && p.clientPositions.get(p.clientPositions.size() - 1).equals(clicked),
                        "the client menu for " + clicked + " is " + client + " on " + (client instanceof MachineElectrolyserFluidMenu g ? g.be : null));
            }

            // sgm through the control path: page 1, the metal page opens once
            int before = p.opened.size();
            CompoundTagControl.apply(p, flag("sgm"), core);
            check(be.getLastSelectedGUI() == 1 && p.opened.size() == before + 1 && p.last().getType() == metalType,
                    "sgm: page " + be.getLastSelectedGUI() + ", " + (p.opened.size() - before) + " menus opened, last " + typeOf(p.last()) + "; expected 1, 1, the metal page");
            check(p.clientMenus.get(p.clientMenus.size() - 1) instanceof MachineElectrolyserMetalMenu m && m.be == be, "the client metal menu is not on the core");
            before = p.opened.size();
            rightClick(p, proxy);
            check(p.opened.size() == before + 1 && p.last().getType() == metalType, "after sgm a right-click opened " + typeOf(p.last()));
            // the page is saved
            CompoundTag saved = be.saveWithoutMetadata(helper.getLevel().registryAccess());
            MachineElectrolyserBlockEntity loaded = new MachineElectrolyserBlockEntity(be.getBlockPos(), be.getBlockState());
            loaded.loadWithComponents(saved, helper.getLevel().registryAccess());
            check(saved.getInt("lastSelectedGUI") == 1 && loaded.getLastSelectedGUI() == 1, "the selected page did not survive the save: " + saved.get("lastSelectedGUI"));
            check(loaded.createMenu(9, p.getInventory(), p).getType() == metalType, "the loaded machine opens " + typeOf(loaded.createMenu(9, p.getInventory(), p)));

            // sgf back to the fluid page
            before = p.opened.size();
            CompoundTagControl.apply(p, flag("sgf"), core);
            check(be.getLastSelectedGUI() == 0 && p.opened.size() == before + 1 && p.last().getType() == fluidType, "sgf: page " + be.getLastSelectedGUI() + ", last " + typeOf(p.last()));
            // another key changes nothing and opens nothing
            before = p.opened.size();
            CompoundTagControl.apply(p, flag("sgx"), core);
            check(be.getLastSelectedGUI() == 0 && p.opened.size() == before, "a tag without sgm / sgf opened " + (p.opened.size() - before) + " menus");
            // both keys: sgm then sgf (:558-559), page 0
            CompoundTagControl.apply(p, flag("sgm"), core);
            before = p.opened.size();
            CompoundTagControl.apply(p, flag("sgm", "sgf"), core);
            check(be.getLastSelectedGUI() == 0 && p.opened.size() == before + 1 && p.last().getType() == fluidType, "sgm + sgf: page " + be.getLastSelectedGUI() + ", last " + typeOf(p.last()));

            // the 12-block range from the core centre
            double cx = core.getX() + 0.5D, cy = core.getY() + 0.5D, cz = core.getZ() + 0.5D;
            AbstractContainerMenu menu = p.last();
            Object[][] spots = { { 11.9D, 0D, 0D, true }, { 0D, 0D, 12D, true }, { 12.1D, 0D, 0D, false }, { 8.5D, 8.5D, 0D, false }, { 0D, -11.9D, 0D, true } };
            for(Object[] s : spots) {
                p.setPos(cx + (Double) s[0], cy + (Double) s[1], cz + (Double) s[2]);
                boolean want = (Boolean) s[3];
                check(be.hasPermission(p) == want && be.stillValid(p) == want && menu.stillValid(p) == want, "at (" + s[0] + ", " + s[1] + ", " + s[2] + ") from the core centre: permission "
                        + be.hasPermission(p) + ", stillValid " + be.stillValid(p) + ", menu " + menu.stillValid(p) + "; expected " + want);
            }
            p.setPos(cx + 12.1D, cy, cz);
            before = p.opened.size();
            CompoundTagControl.apply(p, flag("sgm"), core);
            check(be.getLastSelectedGUI() == 0 && p.opened.size() == before, "a player 12.1 blocks away switched the page");
            p.setPos(cx + 11.9D, cy, cz);
            CompoundTagControl.apply(p, flag("sgm"), core);
            check(be.getLastSelectedGUI() == 1, "a player 11.9 blocks away could not switch the page");
            // a removed machine is no longer valid
            helper.destroyBlock(CORE);
            check(!be.stillValid(p) && !menu.stillValid(p), "the menu of a broken machine is still valid");
            LOGGER.info("{} menu open: fluid page by default, sgm / sgf switch and persist, one menu per switch, range 12", TAG);
        }).run();
        passed("electrolyser_menu_open").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. the two tables

    record MetalRow(int line, Item crystal, NTMMaterial left, int leftAmount, int leftId, NTMMaterial right, int rightAmount, int rightId, ItemStack... byproducts) { }

    private static final int N = 8, I = 72;

    private static ItemStack s(Item item, int count) {
        return new ItemStack(item, count);
    }

    /**
     * ElectrolyserMetalRecipes.java:39-136 in order; material ids from the original Mats.java (iron 2600 :75, titanium 2200 :118, gold 7900 :76, lead 8200
     * :122, uranium 9200 :89, radium 8826 :106, thorium 9032 :93, plutonium 9400 :94, polonium 8410 :104, copper 2900 :119, tungsten 7400 :120, aluminium 1300
     * :121, beryllium 400 :128, schrabidium 12626 :111, zirconium 4000 :134, boron 500 :131, cobalt 2700 :130, lithium 300 :139, dura _AS + 3 = 33 :60,156).
     * NEO items per E.md section 5: ingot_mercury is NUGGET_MERCURY (registry name nugget_mercury), chunk_ore CRYOLITE is CHUNK_CRYOLITE.
     */
    static List<MetalRow> metalRows() {
        Item li = NtmItems.POWDER_LITHIUM_TINY.get();
        return List.of(
                new MetalRow(39, NtmItems.CRYSTAL_IRON.get(), Mats.MAT_IRON, 6 * I, 2600, Mats.MAT_TITANIUM, 2 * I, 2200, s(li, 3)),
                new MetalRow(44, NtmItems.CRYSTAL_GOLD.get(), Mats.MAT_GOLD, 6 * I, 7900, Mats.MAT_LEAD, 2 * I, 8200, s(li, 3), s(NtmItems.NUGGET_MERCURY.get(), 2)),
                new MetalRow(50, NtmItems.CRYSTAL_URANIUM.get(), Mats.MAT_URANIUM, 6 * I, 9200, Mats.MAT_RADIUM, 4 * N, 8826, s(li, 3)),
                new MetalRow(55, NtmItems.CRYSTAL_THORIUM.get(), Mats.MAT_THORIUM, 6 * I, 9032, Mats.MAT_URANIUM, 2 * I, 9200, s(li, 3)),
                new MetalRow(60, NtmItems.CRYSTAL_PLUTONIUM.get(), Mats.MAT_PLUTONIUM, 6 * I, 9400, Mats.MAT_POLONIUM, 2 * I, 8410, s(li, 3)),
                new MetalRow(65, NtmItems.CRYSTAL_TITANIUM.get(), Mats.MAT_TITANIUM, 6 * I, 2200, Mats.MAT_IRON, 2 * I, 2600, s(li, 3)),
                new MetalRow(70, NtmItems.CRYSTAL_COPPER.get(), Mats.MAT_COPPER, 6 * I, 2900, Mats.MAT_LEAD, 4 * N, 8200, s(li, 3), s(NtmItems.SULFUR.get(), 2)),
                new MetalRow(76, NtmItems.CRYSTAL_TUNGSTEN.get(), Mats.MAT_TUNGSTEN, 6 * I, 7400, Mats.MAT_IRON, 2 * I, 2600, s(li, 3)),
                new MetalRow(81, NtmItems.CRYSTAL_ALUMINIUM.get(), Mats.MAT_ALUMINIUM, 2 * I, 1300, Mats.MAT_IRON, 2 * I, 2600, s(NtmItems.CHUNK_CRYOLITE.get(), 4), s(li, 3)),
                new MetalRow(88, NtmItems.CRYSTAL_BERYLLIUM.get(), Mats.MAT_BERYLLIUM, 6 * I, 400, Mats.MAT_LEAD, 4 * N, 8200, s(li, 3), s(NtmItems.POWDER_QUARTZ.get(), 2)),
                new MetalRow(94, NtmItems.CRYSTAL_LEAD.get(), Mats.MAT_LEAD, 6 * I, 8200, Mats.MAT_GOLD, 2 * I, 7900, s(li, 3)),
                new MetalRow(99, NtmItems.CRYSTAL_SCHRARANIUM.get(), Mats.MAT_SCHRABIDIUM, 5 * N, 12626, Mats.MAT_URANIUM, 2 * N, 9200, s(NtmItems.NUGGET_NEPTUNIUM.get(), 2)),
                new MetalRow(104, NtmItems.CRYSTAL_SCHRABIDIUM.get(), Mats.MAT_SCHRABIDIUM, 6 * I, 12626, Mats.MAT_PLUTONIUM, 2 * I, 9400, s(li, 3)),
                new MetalRow(109, NtmItems.CRYSTAL_RARE.get(), Mats.MAT_ZIRCONIUM, 6 * N, 4000, Mats.MAT_BORON, 2 * N, 500, s(NtmItems.POWDER_DESH_MIX.get(), 3)),
                new MetalRow(114, NtmItems.CRYSTAL_TRIXITE.get(), Mats.MAT_PLUTONIUM, 3 * I, 9400, Mats.MAT_COBALT, 4 * I, 2700, s(NtmItems.POWDER_NIOBIUM.get(), 4), s(NtmItems.POWDER_NITAN_MIX.get(), 2)),
                new MetalRow(120, NtmItems.CRYSTAL_LITHIUM.get(), Mats.MAT_LITHIUM, 6 * I, 300, Mats.MAT_BORON, 2 * I, 500, s(NtmItems.POWDER_QUARTZ.get(), 2), s(NtmItems.FLUORITE.get(), 2)),
                new MetalRow(126, NtmItems.CRYSTAL_STARMETAL.get(), Mats.MAT_DURA, 4 * I, 33, Mats.MAT_COBALT, 4 * I, 2700, s(NtmItems.POWDER_ASTATINE.get(), 3), s(NtmItems.NUGGET_MERCURY.get(), 8)),
                new MetalRow(132, NtmItems.CRYSTAL_COBALT.get(), Mats.MAT_COBALT, 3 * I, 2700, Mats.MAT_IRON, 4 * I, 2600, s(NtmItems.POWDER_COPPER.get(), 4), s(li, 3)));
    }

    private static boolean sameStacks(ItemStack[] a, ItemStack[] b) {
        if(a.length != b.length) return false;
        for(int i = 0; i < a.length; i++) if(!same(a[i], b[i])) return false;
        return true;
    }

    /** The 1.7.10 identity of a stack: item, metadata (NEO's META component, 0 when absent) and count. */
    private static boolean sameStacksByMeta(ItemStack[] a, ItemStack[] b) {
        if(a.length != b.length) return false;
        for(int i = 0; i < a.length; i++) {
            if(a[i].getItem() != b[i].getItem() || MetaHelper.getMeta(a[i]) != MetaHelper.getMeta(b[i]) || a[i].getCount() != b[i].getCount()) return false;
        }
        return true;
    }

    private static String stacks(ItemStack[] a) {
        List<String> out = new ArrayList<>();
        for(ItemStack s : a) out.add(describe(s));
        return out.toString();
    }

    private static void checkItem(Item item, String what) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        check(item != Items.AIR && id.getNamespace().equals(NuclearTechMod.MODID), what + " is " + id + ", not an item of this mod");
    }

    private static boolean sameFluidRow(ElectrolysisRecipe a, ElectrolysisRecipe b) {
        return a.amount == b.amount && a.output1.type == b.output1.type && a.output1.fill == b.output1.fill && a.output2.type == b.output2.type && a.output2.fill == b.output2.fill
                && a.duration == b.duration && sameStacksByMeta(a.byproduct, b.byproduct);
    }

    private static boolean sameMat(MaterialStack a, MaterialStack b) {
        if(a == null || b == null) return a == b;
        return a.material == b.material && a.amount == b.amount;
    }

    private static boolean sameMetalRow(ElectrolysisMetalRecipe a, ElectrolysisMetalRecipe b) {
        return sameMat(a.output1, b.output1) && sameMat(a.output2, b.output2) && a.duration == b.duration && sameStacksByMeta(a.byproduct, b.byproduct);
    }

    // Covers ElectrolyserFluidRecipes.java:26-35 (8 rows, durations :27-28,32 and the default 20 of :118-124) and ElectrolyserMetalRecipes.java:39-136
    // (18 rows, duration 600 of the record :300-; the bedrock ore rows :138-183 wait for MD-10), getRecipe for every crystal (:185-199, the stack size does not
    // matter) and every input / output / byproduct resolving to a NEO fluid or item. NEO keeps the insertion order (LinkedHashMap).
    @GameTest(template = TEMPLATE, batch = "hbm11e_recipe_tables", timeoutTicks = 100)
    public static void electrolyser_recipe_tables(GameTestHelper helper) {
        guard(() -> {
            for(String file : new String[] { "hbmElectrolyzerFluid.json", "hbmElectrolyzerMetal.json" }) {
                File custom = new File(NuclearTechMod.configDir, "hbmRecipes" + File.separator + file);
                check(!custom.exists(), "a custom table is active: " + custom.getAbsolutePath());
            }
            check("hbmElectrolyzerFluid.json".equals(new ElectrolyserFluidRecipes().getFileName()) && "hbmElectrolyzerMetal.json".equals(new ElectrolyserMetalRecipes().getFileName()),
                    "the file names differ from ElectrolyserFluidRecipes.java:64 / ElectrolyserMetalRecipes.java:222");

            List<ElectrolyserGameTests.FluidRow> fluidRows = ElectrolyserGameTests.fluidRows();
            List<FluidType> keys = new ArrayList<>(ElectrolyserFluidRecipes.recipes.keySet());
            check(keys.size() == 8 && fluidRows.size() == 8, "the fluid table has " + keys.size() + " rows, expected 8");
            for(int i = 0; i < 8; i++) {
                ElectrolyserGameTests.FluidRow want = fluidRows.get(i);
                String label = "fluid row " + i + " (ElectrolyserFluidRecipes.java:" + want.line() + ")";
                check(keys.get(i) == want.input(), label + ": key " + keys.get(i).getName().getString() + ", expected " + want.input().getName().getString());
                ElectrolysisRecipe r = ElectrolyserFluidRecipes.getRecipe(want.input());
                check(r != null && r.amount == want.amount() && r.output1.type == want.out1() && r.output1.fill == want.amount1() && r.output2.type == want.out2() && r.output2.fill == want.amount2()
                        && r.duration == want.duration() && sameStacks(r.byproduct, want.byproducts()), label + ": the row is " + (r == null ? "missing" : r.amount + " -> " + r.output1.fill + " "
                        + r.output1.type.getName().getString() + " + " + r.output2.fill + " " + r.output2.type.getName().getString() + ", " + r.duration + " ticks, " + stacks(r.byproduct)));
                for(FluidType t : new FluidType[] { want.input(), want.out1(), want.out2() }) check(Fluids.fromID(t.getID()) == t, label + ": the fluid " + t.getName().getString() + " is not registered");
                check(want.input() != Fluids.NONE && want.out1() != Fluids.NONE, label + ": input or first output is NONE");
                for(ItemStack b : want.byproducts()) checkItem(b.getItem(), label + " byproduct");
            }
            check(ElectrolyserFluidRecipes.getRecipe(null) == null && ElectrolyserFluidRecipes.getRecipe(Fluids.OIL) == null, "a null or OIL lookup found a row (:56-60)");

            List<MetalRow> metalRows = metalRows();
            List<AStack> metalKeys = new ArrayList<>(ElectrolyserMetalRecipes.recipes.keySet());
            check(metalKeys.size() == 18 && metalRows.size() == 18, "the crystal table has " + metalKeys.size() + " rows, expected 18 (:39-136 without the bedrock ore rows)");
            for(int i = 0; i < 18; i++) {
                MetalRow want = metalRows.get(i);
                String label = "crystal row " + i + " (ElectrolyserMetalRecipes.java:" + want.line() + ", " + describe(new ItemStack(want.crystal())) + ")";
                checkItem(want.crystal(), label + " crystal");
                check(metalKeys.get(i) instanceof ComparableStack c && c.item == want.crystal() && c.stacksize == 1, label + ": key " + metalKeys.get(i));
                check(want.left().id == want.leftId() && want.right().id == want.rightId(), label + ": material ids " + want.left().id + " / " + want.right().id + ", the original "
                        + want.leftId() + " / " + want.rightId());
                for(int count : new int[] { 1, 17 }) {
                    ElectrolysisMetalRecipe r = ElectrolyserMetalRecipes.getRecipe(new ItemStack(want.crystal(), count));
                    check(r != null && r.output1 != null && r.output1.material == want.left() && r.output1.amount == want.leftAmount() && r.output2 != null && r.output2.material == want.right()
                            && r.output2.amount == want.rightAmount() && r.duration == 600 && sameStacks(r.byproduct, want.byproducts()), label + " x" + count + ": the row is "
                            + (r == null ? "missing" : (r.output1 == null ? "-" : r.output1.material.names[0] + " " + r.output1.amount) + " / " + (r.output2 == null ? "-" : r.output2.material.names[0]
                            + " " + r.output2.amount) + ", " + r.duration + " ticks, " + stacks(r.byproduct)));
                    check(r == ElectrolyserMetalRecipes.recipes.get(metalKeys.get(i)), label + ": getRecipe does not return the table row");
                }
                for(ItemStack b : want.byproducts()) checkItem(b.getItem(), label + " byproduct");
            }
            check(ElectrolyserMetalRecipes.getRecipe(new ItemStack(Items.DIRT)) == null && ElectrolyserMetalRecipes.getRecipe(ItemStack.EMPTY) == null, "dirt or an empty stack has a crystal row");
            LOGGER.info("{} recipe tables: 8 fluid rows and 18 crystal rows as the original, in order", TAG);
        }).run();
        passed("electrolyser_recipe_tables").run();
        helper.succeed();
    }

    private interface IoCall<T> {
        T call() throws IOException;
    }

    private static <T> T io(IoCall<T> call) {
        try {
            return call.call();
        } catch(IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static File write(Path dir, String name, JsonObject root) {
        Path file = dir.resolve(name);
        io(() -> Files.writeString(file, root.toString(), StandardCharsets.UTF_8));
        return file.toFile();
    }

    private static JsonObject rowOf(JsonArray rows, String inputPart) {
        for(JsonElement e : rows) if(e.getAsJsonObject().get("input").toString().contains(inputPart)) return e.getAsJsonObject().deepCopy();
        throw new IllegalStateException("no template row with input " + inputPart);
    }

    private static JsonObject file(JsonObject... rows) {
        JsonArray array = new JsonArray();
        for(JsonObject r : rows) array.add(r);
        JsonObject root = new JsonObject();
        root.add("recipes", array);
        return root;
    }

    // Covers writeRecipe / readRecipe of both tables (ElectrolyserFluidRecipes.java:77-109, ElectrolyserMetalRecipes.java:235-298) through
    // SerializableRecipe's template writer and file reader: the template read back equals the defaults, durations included (the fluid template writes
    // "duration", :108). NEO: the fluid reader reads "duration" (the original tests the misspelled "duraion", :85-86, so its file rows all ran 20 ticks),
    // and rows with a duration below 1, more byproducts than slots (3 fluid, 6 metal), an unknown material name or a material amount below 1 (the
    // original reads any amount, :247, :254) are skipped while the other rows load.
    // A missing duration stays 20 / 600 (:85, :261), a missing output2 stays null (:251). The live tables are restored in the same tick.
    // A byproduct read from a template has the item, metadata and count of the default one, and merges into a machine byproduct slot that holds the
    // default stack of the same item: the original compares item and damage only (TileEntityElectrolyser.java:327 fluid, :385 metal) and adds the count
    // to the slot (:344-356, :410-422).
    @GameTest(template = TEMPLATE, batch = "hbm11e_recipe_files", timeoutTicks = 100)
    public static void electrolyser_recipe_files(GameTestHelper helper) {
        LinkedHashMap<FluidType, ElectrolysisRecipe> savedFluid = new LinkedHashMap<>(ElectrolyserFluidRecipes.recipes);
        LinkedHashMap<AStack, ElectrolysisMetalRecipe> savedMetal = new LinkedHashMap<>(ElectrolyserMetalRecipes.recipes);
        Path[] dir = new Path[1];
        List<ItemStack[]> readBack = new ArrayList<>();
        try {
            guard(() -> {
                MachineElectrolyserBlockEntity be = place(helper, Direction.NORTH);
                dir[0] = io(() -> Files.createTempDirectory(Path.of("").toAbsolutePath(), "hbm-electrolyser-gametest"));
                ElectrolyserFluidRecipes fluid = new ElectrolyserFluidRecipes();
                ElectrolyserMetalRecipes metal = new ElectrolyserMetalRecipes();

                // fluid template: 8 rows, every row with its duration; read back equal to the defaults
                ElectrolyserFluidRecipes.recipes.clear();
                fluid.registerDefaults();
                LinkedHashMap<FluidType, ElectrolysisRecipe> defaults = new LinkedHashMap<>(ElectrolyserFluidRecipes.recipes);
                File template = dir[0].resolve("_hbmElectrolyzerFluid.json").toFile();
                fluid.writeTemplateFile(template);
                JsonArray written = JsonParser.parseString(io(() -> Files.readString(template.toPath(), StandardCharsets.UTF_8))).getAsJsonObject().getAsJsonArray("recipes");
                int[] durations = { 10, 10, 20, 20, 20, 40, 20, 20 };
                check(written.size() == 8, "the fluid template has " + written.size() + " rows");
                for(int i = 0; i < 8; i++) {
                    JsonObject o = written.get(i).getAsJsonObject();
                    check(o.has("duration") && o.get("duration").getAsInt() == durations[i], "fluid template row " + i + " has duration " + o.get("duration") + ", expected " + durations[i]);
                }
                ElectrolyserFluidRecipes.recipes.clear();
                check(fluid.readRecipeFile(template), "the fluid template was rejected");
                List<FluidType> order = new ArrayList<>(defaults.keySet());
                check(new ArrayList<>(ElectrolyserFluidRecipes.recipes.keySet()).equals(order), "the fluid template read back in another order or count: " + ElectrolyserFluidRecipes.recipes.size());
                for(FluidType t : order) check(sameFluidRow(ElectrolyserFluidRecipes.recipes.get(t), defaults.get(t)), "the fluid template row " + t.getName().getString() + " differs from the default");
                for(FluidType t : order) for(int i = 0; i < defaults.get(t).byproduct.length; i++)
                    readBack.add(new ItemStack[] { defaults.get(t).byproduct[i], ElectrolyserFluidRecipes.recipes.get(t).byproduct[i].copy() });

                // the VITRIOL row read from the template (iron powder 1, mercury 1, ElectrolyserFluidRecipes.java:29) runs into slots that hold the default
                // stacks: canProcessFluid accepts (TE:327 item and damage), processFluids adds to the counts (TE:350-354)
                ElectrolysisRecipe vitriolFile = ElectrolyserFluidRecipes.getRecipe(Fluids.VITRIOL);
                check(vitriolFile != null && vitriolFile != defaults.get(Fluids.VITRIOL), "the live fluid table does not hold the VITRIOL row read from the template");
                for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
                be.tanks[0].setTankType(Fluids.VITRIOL);
                be.tanks[0].setFill(1_000);
                be.setPower(ElectrolyserGameTests.MAX_POWER);
                be.setItem(11, new ItemStack(NtmItems.POWDER_IRON.get(), 5));
                be.setItem(12, new ItemStack(NtmItems.NUGGET_MERCURY.get(), 2));
                check(be.canProcessFluid(), "the file-read VITRIOL row is blocked by default iron powder / mercury in slots 11-12 (TE:327 compares item and damage)");
                be.processFluids();
                check(be.getItem(11).is(NtmItems.POWDER_IRON.get()) && be.getItem(11).getCount() == 6 && be.getItem(12).is(NtmItems.NUGGET_MERCURY.get()) && be.getItem(12).getCount() == 3
                                && be.getItem(13).isEmpty() && be.tanks[0].getFill() == 0,
                        "the file-read VITRIOL row left slot 11 " + describe(be.getItem(11)) + ", slot 12 " + describe(be.getItem(12)) + ", slot 13 " + describe(be.getItem(13))
                                + ", tank 0 " + be.tanks[0].getFill() + "; expected 6 iron powder, 3 mercury, empty, 0 (TE:350-354)");
                for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
                be.setPower(0);

                // bad fluid rows are skipped, the others load
                JsonObject zero = rowOf(written, "WATER");
                zero.addProperty("duration", 0);
                JsonObject negative = rowOf(written, "ALUMINA");
                negative.addProperty("duration", -5);
                JsonObject four = rowOf(written, "HEAVYWATER");
                JsonArray by = rowOf(written, "SLOP").getAsJsonArray("byproducts").deepCopy();
                by.add(by.get(0).deepCopy());
                four.add("byproducts", by);
                JsonObject vitriol = rowOf(written, "VITRIOL");
                vitriol.addProperty("duration", 33);
                JsonObject slop = rowOf(written, "SLOP");
                slop.remove("duration");
                JsonObject redmud = rowOf(written, "REDMUD");
                ElectrolyserFluidRecipes.recipes.clear();
                check(fluid.readRecipeFile(write(dir[0], "fluid-mixed.json", file(zero, negative, four, vitriol, slop, redmud))), "the mixed fluid file was rejected as a whole");
                check(new ArrayList<>(ElectrolyserFluidRecipes.recipes.keySet()).equals(List.of(Fluids.VITRIOL, Fluids.SLOP, Fluids.REDMUD)),
                        "the mixed fluid file loaded " + ElectrolyserFluidRecipes.recipes.size() + " rows, expected VITRIOL, SLOP, REDMUD");
                check(ElectrolyserFluidRecipes.recipes.get(Fluids.VITRIOL).duration == 33, "the VITRIOL row reads duration " + ElectrolyserFluidRecipes.recipes.get(Fluids.VITRIOL).duration + " (NEO reads \"duration\")");
                check(ElectrolyserFluidRecipes.recipes.get(Fluids.SLOP).duration == 20 && ElectrolyserFluidRecipes.recipes.get(Fluids.SLOP).byproduct.length == 3,
                        "the SLOP row without duration reads " + ElectrolyserFluidRecipes.recipes.get(Fluids.SLOP).duration + " (default 20, :85)");
                check(sameFluidRow(ElectrolyserFluidRecipes.recipes.get(Fluids.REDMUD), defaults.get(Fluids.REDMUD)), "the REDMUD row changed");

                // metal template: 18 rows read back equal to the defaults
                ElectrolyserMetalRecipes.recipes.clear();
                metal.registerDefaults();
                LinkedHashMap<AStack, ElectrolysisMetalRecipe> metalDefaults = new LinkedHashMap<>(ElectrolyserMetalRecipes.recipes);
                File metalTemplate = dir[0].resolve("_hbmElectrolyzerMetal.json").toFile();
                metal.writeTemplateFile(metalTemplate);
                JsonArray metalWritten = JsonParser.parseString(io(() -> Files.readString(metalTemplate.toPath(), StandardCharsets.UTF_8))).getAsJsonObject().getAsJsonArray("recipes");
                check(metalWritten.size() == 18, "the crystal template has " + metalWritten.size() + " rows");
                for(JsonElement e : metalWritten) check(e.getAsJsonObject().get("duration").getAsInt() == 600, "a crystal template row has duration " + e.getAsJsonObject().get("duration"));
                ElectrolyserMetalRecipes.recipes.clear();
                check(metal.readRecipeFile(metalTemplate), "the crystal template was rejected");
                List<AStack> metalOrder = new ArrayList<>(metalDefaults.keySet());
                check(new ArrayList<>(ElectrolyserMetalRecipes.recipes.keySet()).equals(metalOrder), "the crystal template read back as " + ElectrolyserMetalRecipes.recipes.size() + " rows or in another order");
                for(AStack k : metalOrder) check(sameMetalRow(ElectrolyserMetalRecipes.recipes.get(k), metalDefaults.get(k)), "the crystal template row " + k + " differs from the default");
                for(AStack k : metalOrder) for(int i = 0; i < metalDefaults.get(k).byproduct.length; i++)
                    readBack.add(new ItemStack[] { metalDefaults.get(k).byproduct[i], ElectrolyserMetalRecipes.recipes.get(k).byproduct[i].copy() });

                // the gold crystal row read from the template (lithium 3, mercury 2, ElectrolyserMetalRecipes.java:44-48) runs into slots that hold the
                // default stacks: canProcessMetal accepts (TE:385 item and damage), processMetal adds to the counts (TE:416-420)
                ElectrolysisMetalRecipe goldFile = ElectrolyserMetalRecipes.getRecipe(new ItemStack(NtmItems.CRYSTAL_GOLD.get()));
                check(goldFile != null && !metalDefaults.containsValue(goldFile), "the live crystal table does not hold the gold row read from the template");
                for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
                be.setItem(14, new ItemStack(NtmItems.CRYSTAL_GOLD.get()));
                be.tanks[3].setTankType(Fluids.NITRIC_ACID);
                be.tanks[3].setFill(1_000);
                be.leftStack = null;
                be.rightStack = null;
                be.setPower(ElectrolyserGameTests.MAX_POWER);
                be.setItem(15, new ItemStack(NtmItems.POWDER_LITHIUM_TINY.get(), 10));
                be.setItem(16, new ItemStack(NtmItems.NUGGET_MERCURY.get(), 4));
                check(be.canProcessMetal(), "the file-read gold row is blocked by default lithium / mercury in slots 15-16 (TE:385 compares item and damage)");
                be.processMetal();
                check(be.getItem(15).is(NtmItems.POWDER_LITHIUM_TINY.get()) && be.getItem(15).getCount() == 13 && be.getItem(16).is(NtmItems.NUGGET_MERCURY.get())
                                && be.getItem(16).getCount() == 6 && be.getItem(14).isEmpty() && be.tanks[3].getFill() == 900,
                        "the file-read gold row left slot 15 " + describe(be.getItem(15)) + ", slot 16 " + describe(be.getItem(16)) + ", crystal " + describe(be.getItem(14))
                                + ", acid " + be.tanks[3].getFill() + "; expected 13 lithium, 6 mercury, no crystal, 900 (TE:416-425)");
                for(int i = 0; i < 21; i++) be.setItem(i, ItemStack.EMPTY);
                be.leftStack = null;
                be.rightStack = null;
                be.setPower(0);

                // bad crystal rows are skipped, the others load
                JsonObject unknown1 = rowOf(metalWritten, "crystal_iron");
                unknown1.getAsJsonArray("output1").set(0, new com.google.gson.JsonPrimitive("Unobtainium"));
                JsonObject unknown2 = rowOf(metalWritten, "crystal_gold");
                unknown2.getAsJsonArray("output2").set(0, new com.google.gson.JsonPrimitive("Unobtainium"));
                JsonObject seven = rowOf(metalWritten, "crystal_uranium");
                JsonArray by7 = new JsonArray();
                for(int i = 0; i < 7; i++) by7.add(seven.getAsJsonArray("byproducts").get(0).deepCopy());
                seven.add("byproducts", by7);
                JsonObject six = rowOf(metalWritten, "crystal_thorium");
                JsonArray by6 = new JsonArray();
                for(int i = 0; i < 6; i++) by6.add(six.getAsJsonArray("byproducts").get(0).deepCopy());
                six.add("byproducts", by6);
                JsonObject zeroMetal = rowOf(metalWritten, "crystal_plutonium");
                zeroMetal.addProperty("duration", 0);
                JsonObject titanium = rowOf(metalWritten, "crystal_titanium");
                titanium.addProperty("duration", 123);
                JsonObject copper = rowOf(metalWritten, "crystal_copper");
                copper.remove("duration");
                JsonObject rare = rowOf(metalWritten, "crystal_rare");
                rare.remove("output2");
                // NEO: a material amount below 1 (an empty heap) refuses the row; the original builds the stack with any amount (:247, :254)
                check(Mats.matByName.get("Iron") == Mats.MAT_IRON, "the material name Iron does not resolve to iron");
                JsonObject noQuanta = rowOf(metalWritten, "crystal_tungsten");
                JsonArray zeroIron = new JsonArray();
                zeroIron.add("Iron");
                zeroIron.add(0);
                noQuanta.add("output1", zeroIron);
                JsonObject negativeQuanta = rowOf(metalWritten, "crystal_lead");
                JsonArray negativeIron = new JsonArray();
                negativeIron.add("Iron");
                negativeIron.add(-8);
                negativeQuanta.add("output2", negativeIron);
                ElectrolyserMetalRecipes.recipes.clear();
                check(metal.readRecipeFile(write(dir[0], "metal-mixed.json", file(unknown1, unknown2, seven, six, zeroMetal, titanium, noQuanta, copper, negativeQuanta, rare))),
                        "the mixed crystal file was rejected as a whole");
                Map<Item, ElectrolysisMetalRecipe> loaded = new LinkedHashMap<>();
                for(Map.Entry<AStack, ElectrolysisMetalRecipe> e : ElectrolyserMetalRecipes.recipes.entrySet()) loaded.put(((ComparableStack) e.getKey()).item, e.getValue());
                check(new ArrayList<>(loaded.keySet()).equals(List.of(NtmItems.CRYSTAL_THORIUM.get(), NtmItems.CRYSTAL_TITANIUM.get(), NtmItems.CRYSTAL_COPPER.get(), NtmItems.CRYSTAL_RARE.get())),
                        "the mixed crystal file loaded " + loaded.size() + " rows, expected thorium (6 byproducts), titanium, copper, rare");
                check(loaded.get(NtmItems.CRYSTAL_THORIUM.get()).byproduct.length == 6, "the thorium row has " + loaded.get(NtmItems.CRYSTAL_THORIUM.get()).byproduct.length + " byproducts");
                check(loaded.get(NtmItems.CRYSTAL_TITANIUM.get()).duration == 123 && loaded.get(NtmItems.CRYSTAL_COPPER.get()).duration == 600,
                        "durations " + loaded.get(NtmItems.CRYSTAL_TITANIUM.get()).duration + " / " + loaded.get(NtmItems.CRYSTAL_COPPER.get()).duration + ", expected 123 and 600 (:261-262)");
                ElectrolysisMetalRecipe rareRow = loaded.get(NtmItems.CRYSTAL_RARE.get());
                check(rareRow.output2 == null && rareRow.output1 != null && rareRow.output1.material == Mats.MAT_ZIRCONIUM && rareRow.output1.amount == 48, "the rare earth row without output2 read as "
                        + rareRow.output1 + " / " + rareRow.output2);
                // every byproduct read back from the two templates has the item, metadata and count of the default one (the 1.7.10 identity, TE:327, :385)
                List<String> differing = new ArrayList<>();
                for(ItemStack[] pair : readBack) {
                    if(pair[0].getItem() != pair[1].getItem() || MetaHelper.getMeta(pair[0]) != MetaHelper.getMeta(pair[1]) || pair[0].getCount() != pair[1].getCount()) {
                        differing.add(describe(pair[0]) + " meta " + MetaHelper.getMeta(pair[0]) + " read back as " + describe(pair[1]) + " meta " + MetaHelper.getMeta(pair[1]));
                    }
                }
                check(!readBack.isEmpty() && differing.isEmpty(), differing.size() + " of " + readBack.size() + " byproducts read back from the templates differ in item, meta or count, e.g. "
                        + (differing.isEmpty() ? "" : differing.get(0)));
                LOGGER.info("{} recipe files: templates 8 / 18 rows read back equal ({} byproducts by item, meta and count), file rows merge into default byproduct stacks,"
                        + " 3 of 6 fluid and 4 of 10 crystal test rows loaded", TAG, readBack.size());
            }).run();
        } finally {
            ElectrolyserFluidRecipes.recipes.clear();
            ElectrolyserFluidRecipes.recipes.putAll(savedFluid);
            ElectrolyserMetalRecipes.recipes.clear();
            ElectrolyserMetalRecipes.recipes.putAll(savedMetal);
            if(dir[0] != null) {
                try(var files = Files.list(dir[0])) {
                    for(Path f : files.toList()) Files.deleteIfExists(f);
                } catch(IOException ignored) { }
                try { Files.deleteIfExists(dir[0]); } catch(IOException ignored) { }
            }
        }
        passed("electrolyser_recipe_files").run();
        helper.succeed();
    }
}
