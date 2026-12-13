package com.hbm.gametest;

import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.inventory.SlotCraftingOutput;
import com.hbm.inventory.SlotNonRetarded;
import com.hbm.inventory.menus.MachineCyclotronMenu;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;
import java.util.UUID;

import static com.hbm.gametest.CyclotronGameTests.CORE;
import static com.hbm.gametest.CyclotronGameTests.describe;
import static com.hbm.gametest.CyclotronGameTests.member;
import static com.hbm.gametest.CyclotronGameTests.place;
import static com.hbm.gametest.CyclotronGameTests.same;
import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1D (migration/1.1/D.md sections 1 and 2, the last item of the machine GameTest bullet of section "证据"), the cyclotron's menu:
 * the slot layout, which items each slot takes through a player's click, shift-clicking and the 12-block range. The machine is in
 * {@link CyclotronGameTests}. Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per check as file:line: inventory/container/ContainerMachineCyclotron.java (the layout
 * :25-53, transferStackInSlot :56-108), tileentity/machine/TileEntityMachineCyclotron.java:340-355 (the boxes and targets), tileentity/TileEntityMachineBase
 * .java:83-94 (12 blocks). NEO's deliberate differences are asserted as NEO and marked so (D.md section 2): the machine slots filter through
 * canPlaceItem (SlotNonRetarded; the original's slots 0-5 and 9 are plain Slots that take anything, ContainerMachineCyclotron.java:25-37), and the
 * shift-click bound is the last machine slot 11, so the first four inventory slots (menu 12-15) are inventory slots (the original's index <= 15 and
 * merge from 16, :66-67, took them for machine slots).
 * <p>
 * Real classes and state: the placed machine, the menu with menu.clicked as a player's left click and quickMoveStack as a shift-click by a NeoForge
 * FakePlayer, the block entity's stillValid. Not evidence: the client screen and its tooltips, the client's prediction of a click against its own recipe
 * table (D.md section 2, no recipe sync), a dedicated server with real players, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class CyclotronMenuGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11d]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    private static FakePlayer player(GameTestHelper helper, MachineCyclotronBlockEntity be) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "hbm11d"));
        BlockPos c = be.getBlockPos();
        p.setPos(c.getX() + 3.5D, c.getY() + 0.5D, c.getZ() + 0.5D);
        p.getInventory().clearContent();
        return p;
    }

    private static void clearAll(MachineCyclotronBlockEntity be, FakePlayer p) {
        for(int i = 0; i < 12; i++) be.setItem(i, ItemStack.EMPTY);
        p.getInventory().clearContent();
    }

    /** One left click with {@code carried} on the cursor; returns what the cursor holds afterwards. */
    private static ItemStack click(AbstractContainerMenu menu, FakePlayer p, int slot, ItemStack carried) {
        menu.setCarried(carried);
        menu.clicked(slot, 0, ClickType.PICKUP, p);
        ItemStack after = menu.getCarried();
        menu.setCarried(ItemStack.EMPTY);
        return after;
    }

    /** {menu slot = machine slot, x, y, output} of ContainerMachineCyclotron.java:24-40. */
    private static final int[][] SLOTS = { { 0, 11, 18, 0 }, { 1, 11, 36, 0 }, { 2, 11, 54, 0 }, { 3, 101, 18, 0 }, { 4, 101, 36, 0 }, { 5, 101, 54, 0 },
            { 6, 131, 18, 1 }, { 7, 131, 36, 1 }, { 8, 131, 54, 1 }, { 9, 168, 83, 0 }, { 10, 60, 81, 0 }, { 11, 78, 81, 0 } };

    // Covers the layout ContainerMachineCyclotron.java:24-53 (machine slots 0-11, then three inventory rows from (15, 133) and the hotbar at y 191) and the
    // slots' rules through clicks: 0-2 take the particle box of any row and 3-5 the target of any row (TE:340-355), 9 a battery (the original's shift-click
    // target for IBatteryItem and battery_creative, :73-75), 10-11 machine upgrades (SlotUpgrade, :39-40), 6-8 nothing (SlotCraftingOutput, :33-35) but
    // they give their product. NEO: 0-5 and 9 refuse other items (the original's plain Slots take anything).
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_menu_slots", timeoutTicks = 100)
    public static void cyclotron_menu_slots(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            FakePlayer p = player(helper, be);
            MachineCyclotronMenu menu = new MachineCyclotronMenu(1, p.getInventory(), be);
            check(menu.slots.size() == 12 + 36, "the menu has " + menu.slots.size() + " slots, expected 12 + 36");
            for(int[] r : SLOTS) {
                Slot slot = menu.slots.get(r[0]);
                check(slot.container == be && slot.getContainerSlot() == r[0] && slot.x == r[1] && slot.y == r[2], "menu slot " + r[0] + " is machine slot " + slot.getContainerSlot()
                        + " at " + slot.x + "," + slot.y + ", expected " + r[0] + " at " + r[1] + "," + r[2]);
                check(r[3] == 1 ? slot instanceof SlotCraftingOutput : slot instanceof SlotNonRetarded, "menu slot " + r[0] + " is a " + slot.getClass().getSimpleName());
            }
            for(int i = 0; i < 36; i++) {
                Slot slot = menu.slots.get(12 + i);
                int invIndex = i < 27 ? i + 9 : i - 27;
                int x = 15 + (i % 9) * 18, y = i < 27 ? 133 + (i / 9) * 18 : 191;
                check(slot.container instanceof Inventory && slot.getContainerSlot() == invIndex && slot.x == x && slot.y == y,
                        "menu slot " + (12 + i) + " is inventory slot " + slot.getContainerSlot() + " at " + slot.x + "," + slot.y + ", expected " + invIndex + " at " + x + "," + y);
            }

            List<Item> boxes = List.of(NtmItems.PART_LITHIUM.get(), NtmItems.PART_BERYLLIUM.get(), NtmItems.PART_CARBON.get(), NtmItems.PART_COPPER.get(), NtmItems.PART_PLUTONIUM.get());
            List<Item> targets = List.of(member("c:dusts/lithium"), NtmItems.POWDER_QUARTZ.get(), member("c:dusts/titanium"), NtmItems.NUGGET_MERCURY.get(), NtmItems.POWDER_CAESIUM.get(),
                    member("c:dusts/plutonium"), NtmItems.PELLET_CHARGED.get());
            List<ItemStack> batteries = List.of(new ItemStack(NtmItems.BATTERY_CREATIVE.get()), new ItemStack(NtmItems.BATTERY_PACK.get()));
            List<ItemStack> upgrades = List.of(new ItemStack(NtmItems.UPGRADE_SPEED_1.get()), new ItemStack(NtmItems.UPGRADE_POWER_3.get()), new ItemStack(NtmItems.UPGRADE_EFFECT_2.get()));
            ItemStack dirt = new ItemStack(Items.DIRT, 3);
            int accepted = 0, refused = 0;
            for(int s = 0; s < 12; s++) {
                List<ItemStack> takes = new java.util.ArrayList<>();
                List<ItemStack> refuses = new java.util.ArrayList<>();
                refuses.add(dirt);
                if(s < 3) {
                    for(Item b : boxes) takes.add(new ItemStack(b, 2));
                    for(Item t : targets) refuses.add(new ItemStack(t, 2));
                } else if(s < 6) {
                    for(Item t : targets) takes.add(new ItemStack(t, 2));
                    for(Item b : boxes) refuses.add(new ItemStack(b, 2));
                } else if(s < 9) {
                    for(Item b : boxes) refuses.add(new ItemStack(b, 2));
                    for(Item t : targets) refuses.add(new ItemStack(t, 2));
                    refuses.addAll(batteries);
                } else if(s == 9) {
                    takes.addAll(batteries);
                    refuses.add(new ItemStack(boxes.get(0)));
                    refuses.addAll(upgrades);
                } else {
                    takes.addAll(upgrades);
                    refuses.addAll(batteries);
                    refuses.add(new ItemStack(targets.get(1)));
                }
                for(ItemStack stack : takes) {
                    ItemStack left = click(menu, p, s, stack.copy());
                    check(left.isEmpty() && same(be.getItem(s), stack), "slot " + s + " refuses " + describe(stack) + " (cursor " + describe(left) + ", slot " + describe(be.getItem(s)) + ")");
                    // and gives it back
                    ItemStack back = click(menu, p, s, ItemStack.EMPTY);
                    check(same(back, stack) && be.getItem(s).isEmpty(), "slot " + s + " did not give " + describe(stack) + " back");
                    accepted++;
                }
                for(ItemStack stack : refuses) {
                    ItemStack left = click(menu, p, s, stack.copy());
                    check(same(left, stack) && be.getItem(s).isEmpty(), "slot " + s + " takes " + describe(stack) + (s >= 6 && s <= 8 ? " (an output slot)" : ""));
                    refused++;
                }
            }
            // an output slot gives its product
            be.setItem(7, new ItemStack(NtmItems.POWDER_FIRE.get(), 4));
            ItemStack product = click(menu, p, 7, ItemStack.EMPTY);
            check(same(product, new ItemStack(NtmItems.POWDER_FIRE.get(), 4)) && be.getItem(7).isEmpty(), "the output slot 7 gave " + describe(product));
            clearAll(be, p);
            LOGGER.info("{} cyclotron_menu_slots: layout as ContainerMachineCyclotron.java:24-53; {} clicks placed, {} clicks refused", TAG, accepted, refused);
        }).run();
        passed("cyclotron_menu_slots").run();
        helper.succeed();
    }

    /** The menu slot of inventory slot k: rows 9-35 from menu 12, the hotbar 0-8 from menu 39 (MenuBase.playerInv). */
    private static int menuSlot(int k) {
        return k >= 9 ? 12 + k - 9 : 39 + k;
    }

    // Covers transferStackInSlot :56-108: from the inventory, a battery (IBatteryItem or battery_creative, :73) goes to 9, an upgrade to 10, else 11 (:77-80),
    // the five particle boxes (:84-88) to 0-2 and everything else to 3-5 (:93-95), each merge from the last slot down (mergeItemStack(.., true)); a full
    // destination leaves the stack where it is; a machine slot goes to the inventory, the hotbar's last slot first. NEO: the bound is machine slot 11, so
    // inventory slots 9-12 (menu 12-15) shift into the machine, and a machine slot can shift into them; anything 0-5 do not take (dirt) stays.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_menu_shift", timeoutTicks = 100)
    public static void cyclotron_menu_shift(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            FakePlayer p = player(helper, be);
            MachineCyclotronMenu menu = new MachineCyclotronMenu(1, p.getInventory(), be);
            Inventory inv = p.getInventory();

            // battery to 9, upgrades to 10 then 11, a third upgrade stays
            clearAll(be, p);
            inv.setItem(20, new ItemStack(NtmItems.BATTERY_CREATIVE.get()));
            inv.setItem(21, new ItemStack(NtmItems.UPGRADE_SPEED_1.get()));
            inv.setItem(22, new ItemStack(NtmItems.UPGRADE_EFFECT_1.get()));
            inv.setItem(23, new ItemStack(NtmItems.UPGRADE_POWER_1.get()));
            menu.quickMoveStack(p, menuSlot(20));
            check(be.getItem(9).is(NtmItems.BATTERY_CREATIVE.get()) && inv.getItem(20).isEmpty(), "the creative battery went to " + describe(be.getItem(9)) + " (:73-75)");
            menu.quickMoveStack(p, menuSlot(21));
            check(be.getItem(10).is(NtmItems.UPGRADE_SPEED_1.get()) && inv.getItem(21).isEmpty(), "the first upgrade went to slot 10: " + describe(be.getItem(10)) + " (:78)");
            menu.quickMoveStack(p, menuSlot(22));
            check(be.getItem(11).is(NtmItems.UPGRADE_EFFECT_1.get()) && inv.getItem(22).isEmpty(), "the second upgrade went to slot 11: " + describe(be.getItem(11)) + " (:79)");
            ItemStack moved = menu.quickMoveStack(p, menuSlot(23));
            check(moved.isEmpty() && inv.getItem(23).is(NtmItems.UPGRADE_POWER_1.get()) && be.getItem(10).is(NtmItems.UPGRADE_SPEED_1.get()), "a third upgrade moved (both slots full, :80 returns null)");
            // a battery pack is an IBatteryItem too, once 9 is free
            be.setItem(9, ItemStack.EMPTY);
            inv.setItem(24, new ItemStack(NtmItems.BATTERY_PACK.get()));
            menu.quickMoveStack(p, menuSlot(24));
            check(be.getItem(9).is(NtmItems.BATTERY_PACK.get()) && inv.getItem(24).isEmpty(), "the battery pack went to " + describe(be.getItem(9)));

            // boxes to 0-2 from slot 2 down, everything else to 3-5 from slot 5 down
            clearAll(be, p);
            inv.setItem(25, new ItemStack(NtmItems.PART_CARBON.get(), 5));
            menu.quickMoveStack(p, menuSlot(25));
            check(same(be.getItem(2), new ItemStack(NtmItems.PART_CARBON.get(), 5)) && be.getItem(0).isEmpty() && be.getItem(1).isEmpty(), "the carbon boxes went to "
                    + describe(be.getItem(0)) + " / " + describe(be.getItem(1)) + " / " + describe(be.getItem(2)) + "; expected slot 2 (mergeItemStack(0, 3, true), :90)");
            inv.setItem(26, new ItemStack(NtmItems.PART_PLUTONIUM.get(), 2));
            menu.quickMoveStack(p, menuSlot(26));
            check(same(be.getItem(1), new ItemStack(NtmItems.PART_PLUTONIUM.get(), 2)), "the plutonium boxes went to " + describe(be.getItem(1)) + ", expected slot 1");
            inv.setItem(27, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 3));
            menu.quickMoveStack(p, menuSlot(27));
            check(same(be.getItem(5), new ItemStack(NtmItems.POWDER_QUARTZ.get(), 3)) && be.getItem(3).isEmpty() && be.getItem(4).isEmpty(), "the quartz dust went to "
                    + describe(be.getItem(3)) + " / " + describe(be.getItem(4)) + " / " + describe(be.getItem(5)) + "; expected slot 5 (mergeItemStack(3, 6, true), :94)");
            inv.setItem(28, new ItemStack(NtmItems.PELLET_CHARGED.get(), 1));
            menu.quickMoveStack(p, menuSlot(28));
            check(same(be.getItem(4), new ItemStack(NtmItems.PELLET_CHARGED.get(), 1)), "the pellet went to " + describe(be.getItem(4)) + ", expected slot 4");
            inv.setItem(29, new ItemStack(Items.DIRT, 6));
            moved = menu.quickMoveStack(p, menuSlot(29));
            check(moved.isEmpty() && same(inv.getItem(29), new ItemStack(Items.DIRT, 6)) && be.getItem(3).isEmpty(), "dirt moved into the target slots");
            // more quartz merges into slot 5 first
            inv.setItem(30, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 4));
            menu.quickMoveStack(p, menuSlot(30));
            check(same(be.getItem(5), new ItemStack(NtmItems.POWDER_QUARTZ.get(), 7)) && inv.getItem(30).isEmpty(), "more quartz did not merge onto slot 5: " + describe(be.getItem(5)));

            // NEO: inventory slots 9-12 (menu 12-15) are inventory slots and shift into the machine
            clearAll(be, p);
            inv.setItem(9, new ItemStack(NtmItems.PART_LITHIUM.get(), 4));
            inv.setItem(12, new ItemStack(member("c:dusts/lithium"), 2));
            menu.quickMoveStack(p, 12);
            menu.quickMoveStack(p, 15);
            check(same(be.getItem(2), new ItemStack(NtmItems.PART_LITHIUM.get(), 4)) && inv.getItem(9).isEmpty(), "menu slot 12 (inventory 9) shifted to " + describe(be.getItem(2))
                    + ", inventory 9 holds " + describe(inv.getItem(9)) + " (NEO: bound 11)");
            check(same(be.getItem(5), new ItemStack(member("c:dusts/lithium"), 2)) && inv.getItem(12).isEmpty(), "menu slot 15 (inventory 12) shifted to " + describe(be.getItem(5)) + " (NEO: bound 11)");

            // a machine slot goes to the hotbar's last slot first
            clearAll(be, p);
            be.setItem(6, new ItemStack(NtmItems.POWDER_FIRE.get(), 2));
            menu.quickMoveStack(p, 6);
            check(be.getItem(6).isEmpty() && same(inv.getItem(8), new ItemStack(NtmItems.POWDER_FIRE.get(), 2)), "the product went to " + describe(inv.getItem(8)) + ", expected hotbar slot 8");
            // NEO: with only inventory slots 9-12 free, a machine slot lands in menu slot 15 (inventory 12)
            clearAll(be, p);
            for(int k = 0; k < 36; k++) if(k < 9 || k > 12) inv.setItem(k, new ItemStack(Items.STONE, 64));
            be.setItem(7, new ItemStack(NtmItems.POWDER_STRONTIUM.get(), 3));
            menu.quickMoveStack(p, 7);
            check(be.getItem(7).isEmpty() && same(inv.getItem(12), new ItemStack(NtmItems.POWDER_STRONTIUM.get(), 3)), "the product with only inventory 9-12 free went to inventory 12 "
                    + describe(inv.getItem(12)) + ", slot 7 holds " + describe(be.getItem(7)) + " (NEO: merge from 12)");
            be.setItem(3, new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2));
            menu.quickMoveStack(p, 3);
            check(be.getItem(3).isEmpty() && same(inv.getItem(11), new ItemStack(NtmItems.POWDER_QUARTZ.get(), 2)), "the target went to " + describe(inv.getItem(11)) + ", expected inventory 11");
            // a full inventory keeps the machine slot
            inv.setItem(9, new ItemStack(Items.STONE, 64));
            inv.setItem(10, new ItemStack(Items.STONE, 64));
            be.setItem(8, new ItemStack(NtmItems.POWDER_IODINE.get(), 1));
            moved = menu.quickMoveStack(p, 8);
            check(moved.isEmpty() && same(be.getItem(8), new ItemStack(NtmItems.POWDER_IODINE.get(), 1)), "a product moved into a full inventory");
            clearAll(be, p);
            LOGGER.info("{} cyclotron_menu_shift: battery 9, upgrades 10 then 11, boxes 0-2 and targets 3-5 from the top, inventory 9-12 shift into the machine and receive from it", TAG);
        }).run();
        passed("cyclotron_menu_shift").run();
        helper.succeed();
    }

    // Covers canInteractWith :110-113 = TileEntityMachineBase.isUseableByPlayer :83-94: this machine still in place and the player's distance squared to
    // the core's centre at most 12 * 12; the opened menu stops being valid once the machine is broken.
    @GameTest(template = TEMPLATE, batch = "hbm11d_cyclotron_menu_range", timeoutTicks = 100)
    public static void cyclotron_menu_range(GameTestHelper helper) {
        guard(() -> {
            MachineCyclotronBlockEntity be = place(helper, Direction.NORTH);
            FakePlayer p = player(helper, be);
            MachineCyclotronMenu menu = new MachineCyclotronMenu(1, p.getInventory(), be);
            BlockPos core = be.getBlockPos();
            double cx = core.getX() + 0.5D, cy = core.getY() + 0.5D, cz = core.getZ() + 0.5D;
            Object[][] spots = { { 11.9D, 0D, 0D, true }, { 0D, 0D, 12D, true }, { 12.1D, 0D, 0D, false }, { 8.5D, 8.5D, 0D, false }, { 0D, -11.9D, 0D, true }, { -6D, 6D, 6D, true } };
            for(Object[] s : spots) {
                p.setPos(cx + (Double) s[0], cy + (Double) s[1], cz + (Double) s[2]);
                boolean want = (Boolean) s[3];
                check(be.stillValid(p) == want && menu.stillValid(p) == want, "at (" + s[0] + ", " + s[1] + ", " + s[2] + ") from the core centre: stillValid " + be.stillValid(p)
                        + ", menu " + menu.stillValid(p) + "; expected " + want + " (TileEntityMachineBase.java:88, range 12)");
            }
            p.setPos(cx + 3D, cy, cz);
            check(menu.stillValid(p), "the menu is not valid 3 blocks away");
            helper.destroyBlock(CORE);
            check(!be.stillValid(p) && !menu.stillValid(p), "the menu of a broken machine is still valid (TileEntityMachineBase.java:84)");
            LOGGER.info("{} cyclotron_menu_range: valid within 12 blocks of the core centre, not beyond, not once broken", TAG);
        }).run();
        passed("cyclotron_menu_range").run();
        helper.succeed();
    }
}
