package com.hbm.gametest;

import com.hbm.blockentity.IPersistentNBT;
import com.hbm.blockentity.machine.oil.MachineRefineryBlockEntity;
import com.hbm.blockentity.machine.storage.BarrelBlockEntity;
import com.hbm.blockentity.machine.storage.CrateBaseBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.machine.BarrelBlock;
import com.hbm.blocks.machine.CrateBlock;
import com.hbm.config.NtmConfig;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.BlockProcessorStandard;
import com.hbm.handler.ability.IToolAreaAbility;
import com.hbm.handler.ability.IToolHarvestAbility;
import com.hbm.handler.ability.ToolPreset;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.NtmItems;
import com.hbm.items.tools.ToolAbilityItem;
import com.hbm.main.NuclearTechMod;
import com.hbm.util.TagsUtil;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.Util;
import net.minecraft.advancements.critereon.BlockPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * The assertions of the evergreen suite verify_review_ability_harvest (tools/migration/verify_review_ability_harvest.py with
 * tools/migration/review_fixes/AbilityHarvestRegression.java and DropsBatchRegression.java), ported to the real engine for 1.1G because that
 * batch made the suite's stub world uncompilable (handoff v3). One test per scenario of the suite; each names the suite method it ports, and the
 * expected values come from the suite's own assertions (cited as AbilityHarvestRegression.java:line / DropsBatchRegression.java:line) and, where
 * the suite cites it, the ORIGINAL at a6d198175: items/tool/ItemToolAbility.java (canHarvestBlock :243-253, breakExtraBlock :292-334: empty hand
 * :303-305, effectiveness gate :310-313, strength check :315-324, BreakEvent :326-328, harvest :330-333), handler/ability/IToolHarvestAbility.java
 * (harvestBlock :32-46), handler/ability/IToolAreaAbility.java (EXPLOSION :338-386), blocks/machine/BlockFluidBarrel.java (breakBlock :102-145, the
 * corroded barrel spills no slots :103, getDrops :154-156), blocks/generic/BlockStorageCrate.java (crate_keep_contents off :106-121, on :123-191,
 * breakBlock :259-301), config/ServerConfig.java:22 (crate_keep_contents defaults to true), blocks/BlockDummyable.java (orphan removal :83-89, a
 * core removes nothing behind it :301-310, the body on harvest :390-396), blocks/machine/MachineRefinery.java:104-105 (persistent body).
 * <p>
 * Real classes and state: the registered schrabidium, chlorophyte and mese pickaxes with a configured preset (read back through getConfiguration,
 * so restrictTo applies); real crates, barrels, iron ore, shulker boxes and placed refineries, presses and centrifuges (SmokeTestSupport.place);
 * real mining through ServerPlayerGameMode.destroyBlock; Level.destroyBlock; a vanilla Explosion finalized with BlockInteraction.DESTROY; the
 * EXPLOSION ability's own ExplosionVNT; and ExplosionVNT with BlockProcessorStandard. Observation: listeners on NeoForge.EVENT_BUS registered for
 * the test and removed in finally (the removal is asserted with a probe event): BlockEvent.BreakEvent at HIGHEST (receiving cancelled events, so
 * pre-cancellation is seen, and cancelling chosen positions) and LOWEST (the final outcome); EntityJoinLevelEvent for every dropped ItemEntity
 * (position, stack, and whether its block still stood: a loot pass drops in place, onRemove after the removal); NeighborNotifyEvent for the order
 * blocks change; ExplosionEvent.Start. crate_keep_contents is set per case and restored in finally, and the restore is asserted.
 * <p>
 * Deviations from the handoff's wording and the stub world, each with its reason: the miner is a NeoForge FakePlayer (a ServerPlayer), not
 * GameTestHelper.makeMockPlayer, because ToolAbilityItem.breakExtraBlock returns for any player that is not a ServerPlayer (ToolAbilityItem.java:247),
 * so a mock Player would never break an extra block. The stub's blocks become real ones: OreBlock -> iron ore (vanilla loot: raw iron with ore_drops,
 * so a fortune count is a range 1..1+fortune instead of the stub's 1+fortune; SILK -> iron ore; SMELTER -> iron ingot; SHREDDER -> two iron powder,
 * original ShredderRecipes.java:65 "ore" -> 2 dust, NEO ShredderRecipes.java:380); ContentsBlock -> shulker box (its loot copies the container);
 * COAL_GAS -> white stained glass and GLASS_LIKE -> glass (no tool needed, not pickaxe-mineable, soft enough to pass the strength check under SILK);
 * PLANT -> persistent oak leaves; DIRT_LIKE -> cobweb (needs a tool that is not a pickaxe); HARD -> obsidian (50 / 3 times the iron ore); EVEN ->
 * ancient debris (exactly 10 times the iron ore; it has a furnace recipe, so SMELTER turns it into netherite scrap by the original SMELTER rule,
 * where the stub's EVEN had none); LOOT_MACHINE / PRESS -> the press (a plain body from its loot table). Real multiblocks keep their own shapes (a
 * 3x9x3 refinery whose bottom corners are EXTRA, a 3-tall press, a 4-tall centrifuge without EXTRA parts), so positions are chosen per machine
 * to keep each case's meaning (the first part a hammer reaches, the part on the twin's side). Processing orders: the stub's every permutation and
 * shuffle seed become several real orders: an ordered allocator for ExplosionVNT, and for vanilla explosions the level's random seeded before
 * finalizeExplosion with the order predicted by Util.shuffle on a copy (the prediction is checked against the observed removal order). The vein's
 * shuffle (Collections.shuffle) cannot be seeded, so vein cases repeat and the oracle is driven by the BreakEvents seen.
 * <p>
 * Not ported, with the reason: contracts() (NeoForge source-order checks, which these tests replace by running the real engine) and the mutation pass
 * (not used any more); the shears branch (no NEO ability tool calls setShears(); the original's chainsaw and electric axe are not in NEO); the
 * game-master pre-cancel (no breakable GameMasterBlock exists: command, jigsaw and structure blocks are unbreakable; adventure mode covers the
 * pre-cancel instead); the BlockUpdatePacket a cancelled extra sends (the FakePlayer's connection drops packets); the count and tool identity of
 * spawnAfterBreak calls and of damageTool calls that apply no wear (no observable effect; their consequences are asserted); the centrifuge's EXTRA
 * part (the real centrifuge has none).
 * <p>
 * Not evidence: a real client, a dedicated server with real players and protection mods, saved worlds, enchanted or modded tools beyond these
 * presets, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11GAbilityHarvestGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11g]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    /** The suite's harvest presets, NONE being the vanilla control path (AbilityHarvestRegression.java:21-28). */
    private static final Map<String, IToolHarvestAbility> HARVEST = new LinkedHashMap<>();

    static {
        HARVEST.put("NONE", IToolHarvestAbility.NONE);
        HARVEST.put("SILK", IToolHarvestAbility.SILK);
        HARVEST.put("LUCK", IToolHarvestAbility.LUCK);
        HARVEST.put("SMELTER", IToolHarvestAbility.SMELTER);
        HARVEST.put("SHREDDER", IToolHarvestAbility.SHREDDER);
        HARVEST.put("CENTRIFUGE", IToolHarvestAbility.CENTRIFUGE);
        HARVEST.put("CRYSTALLIZER", IToolHarvestAbility.CRYSTALLIZER);
        HARVEST.put("MERCURY", IToolHarvestAbility.MERCURY);
    }

    private enum Fate { BODY, NO_BODY, INTACT }

    // ---------------------------------------------------------------- the test area

    private static final class World {
        final GameTestHelper helper;
        final ServerLevel level;
        final int sx, sy, sz;
        final List<BlockPos> cells = new ArrayList<>();

        World(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            AABB b = helper.getBounds();
            this.sx = (int) Math.round(b.getXsize());
            this.sy = (int) Math.round(b.getYsize());
            this.sz = (int) Math.round(b.getZsize());
            check(sx >= 16 && sy >= 12 && sz >= 16, "fixture: the template is " + sx + "x" + sy + "x" + sz + ", expected at least 16x12x16");
            for(int x = 0; x < sx; x++) for(int y = 0; y < sy; y++) for(int z = 0; z < sz; z++) cells.add(new BlockPos(x, y, z));
            BlockPos probe = new BlockPos(3, 5, 9);
            check(rel(abs(probe)).equals(probe), "fixture: the test is rotated: " + probe + " maps back to " + rel(abs(probe)));
            // DropsBatchRegression.java:212 (world): no multiblock removal is in progress between scenarios
            check(!DummyableBlock.safeRem, "fixture: DummyableBlock.safeRem is set at the start of the test");
        }

        BlockPos abs(BlockPos rel) { return helper.absolutePos(rel); }

        /** GameTestHelper.relativePos turns the position by 180 degrees in 1.21.1 (GameTestHelper.java:873-878), so subtract the origin instead. */
        BlockPos rel(BlockPos abs) { return abs.subtract(helper.absolutePos(BlockPos.ZERO)); }
        BlockState state(BlockPos rel) { return level.getBlockState(abs(rel)); }
        BlockEntity be(BlockPos rel) { return level.getBlockEntity(abs(rel)); }
        void set(BlockPos rel, BlockState state) { level.setBlock(abs(rel), state, Block.UPDATE_ALL); }

        /** Without neighbor updates, so coreless multiblock parts are not removed as orphans while they are laid out. */
        void setQuiet(BlockPos rel, BlockState state) { level.setBlock(abs(rel), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

        /** Clears every block of the template except barriers, then every item and mob in and around it. */
        void clear() {
            for(BlockPos rel : cells) {
                BlockState s = state(rel);
                if(!s.isAir() && !s.is(Blocks.BARRIER)) set(rel, Blocks.AIR.defaultBlockState());
            }
            for(Entity e : level.getEntitiesOfClass(Entity.class, helper.getBounds().inflate(3), e -> !(e instanceof Player))) e.discard();
        }

        /** A barrel with a tank (water when filled, mode = fill % 4) and two slot stacks, as the stub's (AbilityHarvestRegression.java:79-90). */
        BarrelBlockEntity barrel(BlockPos rel, boolean corroded, int fill) {
            set(rel, (corroded ? NtmBlocks.BARREL_CORRODED : NtmBlocks.BARREL_STEEL).get().defaultBlockState());
            check(be(rel) instanceof BarrelBlockEntity, "fixture: no barrel block entity at " + rel);
            BarrelBlockEntity be = (BarrelBlockEntity) be(rel);
            if(fill > 0) be.tank.setTankType(Fluids.WATER);
            be.tank.setFill(fill);
            be.mode = (short) (fill % 4);
            be.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
            be.setItem(4, marked(Items.STICK, "barrel " + rel));
            return be;
        }

        /** A crate with distinct slot stacks (one with custom data) or an empty one (AbilityHarvestRegression.java:102-120). */
        CrateBaseBlockEntity crate(BlockPos rel, boolean steel, String tag, boolean filled) {
            set(rel, (steel ? NtmBlocks.CRATE_STEEL : NtmBlocks.CRATE_IRON).get().defaultBlockState());
            check(be(rel) instanceof CrateBaseBlockEntity, "fixture: no crate block entity at " + rel);
            CrateBaseBlockEntity be = (CrateBaseBlockEntity) be(rel);
            if(filled) {
                be.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
                be.setItem(5, new ItemStack(Items.PAPER, 3));
                be.setItem(be.getContainerSize() - 1, marked(Items.STICK, tag));
            }
            return be;
        }

        void ore(BlockPos rel) { set(rel, Blocks.IRON_ORE.defaultBlockState()); }

        /** The stand-in for the stub's ContentsBlock: a shulker box whose loot copies its contents (AbilityHarvestRegression.java:46-55). */
        ShulkerBoxBlockEntity box(BlockPos rel, Item load, int count) {
            set(rel, Blocks.SHULKER_BOX.defaultBlockState());
            check(be(rel) instanceof ShulkerBoxBlockEntity, "fixture: no shulker box block entity at " + rel);
            ShulkerBoxBlockEntity be = (ShulkerBoxBlockEntity) be(rel);
            if(load != null) be.setItem(0, new ItemStack(load, count));
            return be;
        }

        /**
         * What the block at rel must leave when broken (AbilityHarvestRegression.java:128-153 crateExpect / expectAt, :288-291 barrelExpect, :191-205
         * ownBody / oreDrops): a barrel its own persistent body (previewed now through the side-effect-free getDrops) and, for steel, its slot stacks;
         * a crate with crate_keep_contents its body with its contents, without it a plain crate and its contents loose; an ore per harvest and
         * fortune; a shulker box itself with its contents. `loot` is whether the loot (body, crate, ore drops) must appear while the block still
         * stands (a loot pass) and `removal` the same for what onRemove spills; null accepts either.
         */
        List<Want> expect(BlockPos rel, String harvest, int fortune, Boolean loot, Boolean removal) {
            BlockState s = state(rel);
            BlockEntity be = be(rel);
            List<Want> out = new ArrayList<>();
            if(be instanceof BarrelBlockEntity barrel) {
                List<ItemStack> preview = barrel.getDrops(s.getBlock());
                check(preview.size() == 1 && barrel.shouldDrop(), "fixture: the barrel preview at " + rel + " is " + preview);
                out.add(Want.of(preview.get(0), loot));
                if(!((BarrelBlock) s.getBlock()).isCorroded()) {
                    for(int i = 0; i < barrel.getContainerSize(); i++) if(!barrel.getItem(i).isEmpty()) out.add(Want.of(barrel.getItem(i), removal));
                }
            } else if(be instanceof CrateBaseBlockEntity crate) {
                if(NtmConfig.SERVER.CRATE_KEEP_CONTENTS.get()) {
                    List<ItemStack> preview = crate.getDrops(s.getBlock());
                    check(preview.size() == 1 && crate.shouldDrop() && TagsUtil.getCustomData(preview.get(0)).contains(IPersistentNBT.NBT_PERSISTENT_KEY),
                            "fixture: the crate preview at " + rel + " is " + preview + " (AbilityHarvestRegression.java:134-135)");
                    out.add(Want.of(preview.get(0), loot));
                } else {
                    out.add(Want.of(new ItemStack(s.getBlock()), loot));
                    for(int i = 0; i < crate.getContainerSize(); i++) if(!crate.getItem(i).isEmpty()) out.add(Want.of(crate.getItem(i), removal));
                }
            } else if(s.is(Blocks.IRON_ORE)) {
                out.addAll(oreWants(harvest, fortune, loot));
            } else if(be instanceof ShulkerBoxBlockEntity box) {
                out.add(Want.of(boxStack(box), loot));
            } else {
                throw new IllegalArgumentException("no expectation for " + s + " at " + rel);
            }
            return out;
        }

        Machine refinery(BlockPos core, int fill) {
            DummyableBlock block = (DummyableBlock) NtmBlocks.MACHINE_REFINERY.get();
            SmokeTestSupport.place(helper, block, core, Direction.NORTH);
            check(be(core) instanceof MachineRefineryBlockEntity, "fixture: no refinery core block entity at " + core);
            ((MachineRefineryBlockEntity) be(core)).tanks[0].setFill(fill);
            return new Machine(this, block, core, 81);
        }

        Machine press(BlockPos core, Direction dir) {
            DummyableBlock block = (DummyableBlock) NtmBlocks.MACHINE_PRESS.get();
            SmokeTestSupport.place(helper, block, core, dir);
            return new Machine(this, block, core, 3);
        }

        Machine centrifuge(BlockPos core) {
            DummyableBlock block = (DummyableBlock) NtmBlocks.MACHINE_CENTRIFUGE.get();
            SmokeTestSupport.place(helper, block, core, Direction.NORTH);
            return new Machine(this, block, core, 4);
        }

        Machine machine(String kind, BlockPos core, int fill) {
            return switch(kind) {
                case "refinery" -> refinery(core, fill);
                case "press" -> press(core, Direction.NORTH);
                default -> centrifuge(core);
            };
        }
    }

    private static ItemStack marked(Item item, String owner) {
        ItemStack s = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("owner", owner);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    private static ItemStack boxStack(ShulkerBoxBlockEntity box) {
        List<ItemStack> items = new ArrayList<>();
        for(int i = 0; i < box.getContainerSize(); i++) items.add(box.getItem(i).copy());
        ItemStack stack = new ItemStack(Blocks.SHULKER_BOX);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        return stack;
    }

    /** AbilityHarvestRegression.java:198-205 oreDrops with the real iron ore: silk -> the ore, smelter -> ingots, shredder -> two powders, else raw ore. */
    private static List<Want> oreWants(String harvest, int fortune, Boolean present) {
        return switch(harvest) {
            case "SILK" -> List.of(Want.of(Items.IRON_ORE, 1, present));
            case "SMELTER" -> List.of(Want.range(Items.IRON_INGOT, 1, 1 + fortune, present));
            case "SHREDDER" -> List.of(Want.of(NtmItems.POWDER_IRON.get(), 2, present));
            default -> List.of(Want.range(Items.RAW_IRON, 1, 1 + fortune, present));
        };
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    private static Holder<Enchantment> enchantment(ServerLevel level, ResourceKey<Enchantment> key) {
        return level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
    }

    private static int enchantmentLevel(ServerLevel level, ItemStack stack, ResourceKey<Enchantment> key) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment(level, key), stack);
    }

    private record Kept(BlockPos rel, BlockState state, BlockEntity be) {
        static Kept of(World w, BlockPos rel) {
            return new Kept(rel, w.state(rel), w.be(rel));
        }

        /** AbilityHarvestRegression.java:268-274, DropsBatchRegression.java:199-207: untouched, block entity kept, crates and barrels still drop. */
        void verify(String label, World w) {
            check(w.state(rel) == state && w.be(rel) == be && (be == null || !be.isRemoved()), label + ": " + rel + " (" + state + ") was touched: now " + w.state(rel));
            if(be instanceof CrateBaseBlockEntity crate) check(crate.shouldDrop(), label + ": the untouched crate at " + rel + " lost its drop flag");
            if(be instanceof BarrelBlockEntity barrel) check(barrel.shouldDrop(), label + ": the untouched barrel at " + rel + " lost its drop flag");
        }
    }

    // ---------------------------------------------------------------- expected drops

    /** An expected drop: an item with its components, a count range, and whether it must appear while its block still stands (null: either). */
    private record Want(ItemStack stack, int min, int max, Boolean present) {
        static Want of(ItemStack stack, Boolean present) {
            return new Want(stack.copy(), stack.getCount(), stack.getCount(), present);
        }

        static Want of(ItemLike item, int count, Boolean present) {
            return of(new ItemStack(item, count), present);
        }

        static Want range(ItemLike item, int min, int max, Boolean present) {
            return new Want(new ItemStack(item), min, max, present);
        }
    }

    private static void addMerged(List<ItemStack> into, ItemStack stack) {
        for(ItemStack s : into) {
            if(ItemStack.isSameItemSameComponents(s, stack)) {
                s.setCount(s.getCount() + stack.getCount());
                return;
            }
        }
        into.add(stack.copy());
    }

    private static String describe(ItemStack s) {
        String patch = s.getComponentsPatch().isEmpty() ? "" : " " + s.getComponentsPatch();
        if(patch.length() > 200) patch = patch.substring(0, 200) + "...";
        return s.getCount() + "x" + id(s.getItem()) + patch;
    }

    private static String describe(List<ItemStack> stacks) {
        List<String> out = new ArrayList<>();
        for(ItemStack s : stacks) out.add(describe(s));
        return out.toString();
    }

    private static String describeJoins(List<Join> joins) {
        List<String> out = new ArrayList<>();
        for(Join j : joins) out.add(describe(j.stack()) + (j.present() ? " (block standing)" : " (block gone)"));
        return out.toString();
    }

    private static String describeWants(List<Want> wants) {
        List<String> out = new ArrayList<>();
        for(Want w : wants) {
            ItemStack s = w.stack().copyWithCount(w.min());
            out.add((w.min() == w.max() ? "" : w.min() + ".." + w.max() + " of ") + describe(s) + (w.present() == null ? "" : w.present() ? " (block standing)" : " (block gone)"));
        }
        return out.toString();
    }

    /** The drops at one position against the expectation: same items and components, counts in range, nothing else, each at the right time. */
    private static void checkDrops(String label, List<Join> got, List<Want> want) {
        List<ItemStack> merged = new ArrayList<>();
        for(Join j : got) addMerged(merged, j.stack());
        List<Want> wants = new ArrayList<>();
        for(Want w : want) {
            int at = -1;
            for(int i = 0; i < wants.size(); i++) if(ItemStack.isSameItemSameComponents(wants.get(i).stack(), w.stack())) at = i;
            if(at < 0) wants.add(w);
            else {
                Want o = wants.get(at);
                wants.set(at, new Want(o.stack(), o.min() + w.min(), o.max() + w.max(), o.present() == w.present() ? o.present() : null));
            }
        }
        boolean ok = true;
        for(Want w : wants) {
            int n = 0;
            for(ItemStack s : merged) if(ItemStack.isSameItemSameComponents(s, w.stack())) n += s.getCount();
            if(n < w.min() || n > w.max()) ok = false;
        }
        for(ItemStack s : merged) if(wants.stream().noneMatch(w -> ItemStack.isSameItemSameComponents(w.stack(), s))) ok = false;
        check(ok, label + " dropped " + describeJoins(got) + ", expected " + describeWants(wants));
        for(Want w : want) {
            if(w.present() == null) continue;
            int wrong = 0;
            for(Join j : got) if(j.present() != w.present() && ItemStack.isSameItemSameComponents(j.stack(), w.stack())) wrong += j.stack().getCount();
            check(wrong == 0, label + ": " + wrong + "x" + id(w.stack().getItem()) + " dropped " + (w.present() ? "after the block was removed, expected from the loot pass while it stood"
                    : "while the block still stood, expected from its removal (onRemove)") + ": " + describeJoins(got));
        }
    }

    // ---------------------------------------------------------------- observers

    private static final class Ev {
        final int seq;
        final BlockPos pos;
        final BlockState state;
        final boolean preCanceled, inPlace;
        final int damage, fortune, silk;
        final GameType mode;
        final BlockEvent.BreakEvent event;
        boolean canceled;
        Boolean note;
        BlockState stateAtNext;

        Ev(int seq, BlockPos pos, BlockState state, boolean preCanceled, boolean inPlace, int damage, int fortune, int silk, GameType mode, BlockEvent.BreakEvent event) {
            this.seq = seq;
            this.pos = pos;
            this.state = state;
            this.preCanceled = preCanceled;
            this.inPlace = inPlace;
            this.damage = damage;
            this.fortune = fortune;
            this.silk = silk;
            this.mode = mode;
            this.event = event;
        }

        @Override
        public String toString() {
            return pos.toShortString() + " " + name(state.getBlock()) + (canceled ? (preCanceled ? " pre-cancelled" : " cancelled") : "");
        }
    }

    private record Join(int seq, BlockPos pos, ItemStack stack, boolean present) { }

    private record Notified(int seq, BlockPos pos, int damage) { }

    /** The test's listeners: every BreakEvent of its player, every dropped item, every block change and every vanilla explosion start in its level. */
    private static final class Journal {
        final World w;
        final FakePlayer player;
        final List<Ev> events = new ArrayList<>();
        final List<Join> joins = new ArrayList<>();
        final List<Notified> notified = new ArrayList<>();
        final List<Explosion> blasts = new ArrayList<>();
        Predicate<Ev> cancel = ev -> false;
        Function<Ev, Boolean> note = ev -> null;
        private int seq;
        private boolean open;
        private final Consumer<BlockEvent.BreakEvent> first = this::onFirst;
        private final Consumer<BlockEvent.BreakEvent> last = this::onLast;
        private final Consumer<EntityJoinLevelEvent> join = this::onJoin;
        private final Consumer<BlockEvent.NeighborNotifyEvent> notify = this::onNotify;
        private final Consumer<ExplosionEvent.Start> start = this::onStart;

        Journal(World w, FakePlayer player) {
            this.w = w;
            this.player = player;
        }

        void open() {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, BlockEvent.BreakEvent.class, first);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, BlockEvent.BreakEvent.class, last);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, join);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, BlockEvent.NeighborNotifyEvent.class, notify);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ExplosionEvent.Start.class, start);
            open = true;
        }

        void close() {
            if(!open) return;
            NeoForge.EVENT_BUS.unregister(first);
            NeoForge.EVENT_BUS.unregister(last);
            NeoForge.EVENT_BUS.unregister(join);
            NeoForge.EVENT_BUS.unregister(notify);
            NeoForge.EVENT_BUS.unregister(start);
            open = false;
        }

        /** After close: a BreakEvent of this player is no longer recorded, so the listeners were removed. */
        void assertClosed(String test) {
            int before = events.size();
            NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(w.level, w.abs(new BlockPos(0, w.sy - 1, 0)), Blocks.BARRIER.defaultBlockState(), player));
            check(events.size() == before, test + ": the BreakEvent listener still records after it was removed");
        }

        void reset() {
            events.clear();
            joins.clear();
            notified.clear();
            blasts.clear();
            cancel = ev -> false;
            note = ev -> null;
        }

        private void onFirst(BlockEvent.BreakEvent e) {
            if(e.getLevel() != w.level || e.getPlayer() != player) return;
            if(!events.isEmpty()) {
                Ev prev = events.get(events.size() - 1);
                prev.stateAtNext = w.state(prev.pos);
            }
            ItemStack hand = player.getMainHandItem();
            Ev ev = new Ev(seq++, w.rel(e.getPos().immutable()), e.getState(), e.isCanceled(), w.level.getBlockState(e.getPos()) == e.getState(),
                    hand.getDamageValue(), enchantmentLevel(w.level, hand, Enchantments.FORTUNE), enchantmentLevel(w.level, hand, Enchantments.SILK_TOUCH),
                    player.gameMode.getGameModeForPlayer(), e);
            ev.note = note.apply(ev);
            events.add(ev);
            if(cancel.test(ev)) e.setCanceled(true);
        }

        private void onLast(BlockEvent.BreakEvent e) {
            for(Ev ev : events) if(ev.event == e) ev.canceled = e.isCanceled();
        }

        private void onJoin(EntityJoinLevelEvent e) {
            if(e.getLevel() != w.level || !(e.getEntity() instanceof ItemEntity item)) return;
            BlockPos abs = BlockPos.containing(item.position());
            joins.add(new Join(seq++, w.rel(abs), item.getItem().copy(), !w.level.getBlockState(abs).isAir()));
        }

        private void onNotify(BlockEvent.NeighborNotifyEvent e) {
            if(e.getLevel() != w.level) return;
            notified.add(new Notified(seq++, w.rel(e.getPos().immutable()), player.getMainHandItem().getDamageValue()));
        }

        private void onStart(ExplosionEvent.Start e) {
            if(e.getLevel() == w.level) blasts.add(e.getExplosion());
        }

        Map<BlockPos, List<Join>> joinsByPos() {
            Map<BlockPos, List<Join>> out = new LinkedHashMap<>();
            for(Join j : joins) out.computeIfAbsent(j.pos(), k -> new ArrayList<>()).add(j);
            return out;
        }

        List<Ev> extras() {
            return events.size() <= 1 ? List.of() : new ArrayList<>(events.subList(1, events.size()));
        }

        Set<BlockPos> uncancelledExtras() {
            Set<BlockPos> out = new LinkedHashSet<>();
            for(Ev ev : extras()) if(!ev.canceled) out.add(ev.pos);
            return out;
        }

        /** The items lying in the area are exactly the ones that joined the level, position by position: no drop escaped the journal. */
        void checkScan(String label) {
            Map<BlockPos, List<ItemStack>> lying = new HashMap<>(), joined = new HashMap<>();
            for(ItemEntity e : w.level.getEntitiesOfClass(ItemEntity.class, w.helper.getBounds().inflate(3))) {
                addMerged(lying.computeIfAbsent(w.rel(BlockPos.containing(e.position())), k -> new ArrayList<>()), e.getItem());
            }
            for(Join j : joins) addMerged(joined.computeIfAbsent(j.pos(), k -> new ArrayList<>()), j.stack());
            boolean same = lying.keySet().equals(joined.keySet());
            if(same) {
                for(BlockPos pos : lying.keySet()) {
                    List<ItemStack> a = lying.get(pos), b = joined.get(pos);
                    if(a.size() != b.size()) same = false;
                    else for(ItemStack s : a) if(b.stream().noneMatch(t -> ItemStack.isSameItemSameComponents(s, t) && s.getCount() == t.getCount())) same = false;
                }
            }
            check(same, label + ": the items lying in the area differ from the drops that joined the level: lying " + lying.keySet() + ", joined " + joined.keySet());
        }
    }

    private static final class Keep {
        final ModConfigSpec.BooleanValue key = NtmConfig.SERVER.CRATE_KEEP_CONTENTS;
        final boolean previous = key.get();

        void set(boolean keep) {
            key.set(keep);
            check(key.get() == keep, "fixture: crate_keep_contents did not take " + keep);
        }

        void restore() {
            key.set(previous);
        }

        void assertRestored(String test) {
            check(key.get() == previous, test + ": crate_keep_contents is " + key.get() + " after the test, expected it restored to " + previous);
        }

        /** ServerConfig.java:57-60 (NEO), original ServerConfig.java:22: crates keep their contents by default. */
        void assertDefault() {
            check(Boolean.TRUE.equals(key.getDefault()), "crate_keep_contents defaults to " + key.getDefault() + ", expected true (original ServerConfig.java:22)");
        }
    }

    @FunctionalInterface
    private interface Body {
        void run(World w, Journal j, Keep keep);
    }

    /** Runs the body with the journal open and crate_keep_contents saved; both are restored in finally and the restore is asserted. */
    private static void run(GameTestHelper helper, String test, Runnable passed, Body body) {
        guard(() -> {
            World w = new World(helper);
            Journal j = new Journal(w, player(w, test));
            Keep keep = new Keep();
            try {
                j.open();
                body.run(w, j, keep);
            } finally {
                j.close();
                keep.restore();
                w.clear();
            }
            j.assertClosed(test);
            keep.assertRestored(test);
        }).run();
        passed.run();
        helper.succeed();
    }

    private static void abilitySwitchesOn() {
        for(ModConfigSpec.BooleanValue v : List.of(NtmConfig.COMMON.ABILITY_SILK, NtmConfig.COMMON.ABILITY_LUCK, NtmConfig.COMMON.ABILITY_FURNACE, NtmConfig.COMMON.ABILITY_SHREDDER,
                NtmConfig.COMMON.ABILITY_CENTRIFUGE, NtmConfig.COMMON.ABILITY_CRYSTALLIZER, NtmConfig.COMMON.ABILITY_MERCURY, NtmConfig.COMMON.ABILITY_VEIN,
                NtmConfig.COMMON.ABILITY_HAMMER, NtmConfig.COMMON.ABILITY_EXPLOSION)) {
            check(v.get(), "fixture: a tool ability switch is off in the test config");
        }
        check(NtmConfig.COMMON.RECURSION_DEPTH.get() >= 100, "fixture: recursionDepth is " + NtmConfig.COMMON.RECURSION_DEPTH.get());
    }

    // ---------------------------------------------------------------- the miner and its tool

    private static FakePlayer player(World w, String test) {
        String name = "h11g" + Integer.toHexString(test.hashCode());
        FakePlayer p = new FakePlayer(w.level, new GameProfile(UUID.nameUUIDFromBytes(("hbm11g:" + test).getBytes(StandardCharsets.UTF_8)), name));
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().selected = 0;
        return p;
    }

    /** CENTRIFUGE and MERCURY live on the chlorophyte pickaxe, CRYSTALLIZER on the mese pickaxe, the rest on the schrabidium pickaxe (NtmItems.java:1176-1195). */
    private static Item toolFor(IToolHarvestAbility harvest) {
        if(harvest == IToolHarvestAbility.CENTRIFUGE || harvest == IToolHarvestAbility.MERCURY) return NtmItems.CHLOROPHYTE_PICKAXE.get();
        if(harvest == IToolHarvestAbility.CRYSTALLIZER) return NtmItems.MESE_PICKAXE.get();
        return NtmItems.SCHRABIDIUM_PICKAXE.get();
    }

    private static int maxVein(Item tool) {
        return tool == NtmItems.SCHRABIDIUM_PICKAXE.get() ? 6 : tool == NtmItems.MESE_PICKAXE.get() ? 2 : 1;
    }

    /**
     * A real ability tool whose active preset is (area, level, harvest); LUCK at level 2 is fortune 3 (AbilityHarvestRegression.java:375, the stub's
     * harvest level 2). The preset is read back through getConfiguration, so restrictTo applied (an EXPLOSION preset keeps no harvest ability). A tool
     * without durability gets 100000 so its wear is observable; a base fortune is enchanted on.
     */
    private static ItemStack tool(World w, Item item, IToolAreaAbility area, int areaLevel, IToolHarvestAbility harvest, int baseFortune) {
        ToolAbilityItem t = (ToolAbilityItem) item;
        int harvestLevel = harvest == IToolHarvestAbility.LUCK ? 2 : 0;
        ItemStack s = new ItemStack(item);
        t.setConfiguration(s, new ToolAbilityItem.Configuration(new ArrayList<>(List.of(new ToolPreset(), new ToolPreset(area, areaLevel, harvest, harvestLevel))), 1));
        ToolPreset active = t.getConfiguration(s).getActivePreset();
        IToolHarvestAbility want = area.allowsHarvest(areaLevel) ? harvest : IToolHarvestAbility.NONE;
        check(active.areaAbility == area && active.areaAbilityLevel == areaLevel && active.harvestAbility == want
                        && active.harvestAbilityLevel == (want == IToolHarvestAbility.NONE ? 0 : harvestLevel),
                "fixture: " + id(item) + " keeps the preset " + active + ", expected " + area.getName() + " " + areaLevel + " / " + want.getName() + " " + harvestLevel);
        if(s.getMaxDamage() <= 0) {
            s.set(DataComponents.MAX_DAMAGE, 100_000);
            s.set(DataComponents.DAMAGE, 0);
        }
        if(baseFortune > 0) s.enchant(enchantment(w.level, Enchantments.FORTUNE), baseFortune);
        check(ToolAbilityItem.canTakeDamage(s), "fixture: " + id(item) + " cannot take wear");
        return s;
    }

    /**
     * Puts the tool in the player's main hand in the given game mode and stands the player on top of rel's column looking straight down, so a
     * flat hammer's ray hits a top face, as the stub's clipResult UP (AbilityHarvestRegression.java:333, IToolAreaAbility.java HAMMER_FLAT).
     */
    private static ItemStack hold(World w, FakePlayer p, ItemStack tool, GameType mode, BlockPos rel) {
        p.setGameMode(mode);
        p.getAbilities().instabuild = mode == GameType.CREATIVE;
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        BlockPos top = rel;
        while(top.getY() + 1 < w.sy && !w.state(top.above()).isAir()) top = top.above();
        Vec3 at = w.helper.absoluteVec(new Vec3(rel.getX() + 0.5, top.getY() + 1, rel.getZ() + 0.5));
        p.moveTo(at.x, at.y, at.z, 0F, 90F);
        return tool;
    }

    /** Stands the player two blocks out from the given face of rel, its eye level with the face's centre, looking straight at it (the flat hammer's plane). */
    private static void aimAt(World w, FakePlayer p, BlockPos rel, Direction face) {
        Vec3 eye = w.helper.absoluteVec(Vec3.atCenterOf(rel).add(face.getStepX() * 2.5, face.getStepY() * 2.5, face.getStepZ() * 2.5));
        float yaw = face.getOpposite().toYRot();
        p.moveTo(eye.x, eye.y - p.getEyeHeight(), eye.z, yaw, 0F);
        // A living entity looks along its head's yaw (LivingEntity.getViewYRot), which moveTo leaves alone.
        p.setYHeadRot(yaw);
        p.yHeadRotO = yaw;
    }

    /**
     * Mines main through ServerPlayerGameMode.destroyBlock and checks the extra-block contract of DropsBatchRegression.java:274-318 (mine): the mined
     * block gets one BreakEvent (from destroyBlock) and breakExtraBlock none for it; every extra that passed the checks gets exactly one, with its
     * own state and the player's game mode, before anything happens there and before any wear; a cancelled one changes nothing and wears nothing;
     * an uncancelled one is broken and wears once. Durability: one for the mined block outside creative plus one per uncancelled extra, none with
     * infinite materials. The tool's enchantments and custom data come back (AbilityHarvestRegression.java:284-285). Returns every BreakEvent.
     */
    private static List<Ev> mine(String label, World w, Journal j, BlockPos main, Predicate<BlockPos> cancelled) {
        FakePlayer p = j.player;
        ItemStack tool = p.getMainHandItem();
        ItemEnchantments enchantments = tool.getEnchantments();
        int before = tool.getDamageValue();
        int wear = p.hasInfiniteMaterials() ? 0 : 1;
        boolean survival = !p.gameMode.isCreative();
        GameType mode = p.gameMode.getGameModeForPlayer();
        BlockState mainState = w.state(main);
        BlockPos mainCoreAbs = mainState.getBlock() instanceof DummyableBlock dummy ? dummy.findCore(w.level, w.abs(main)) : null;
        BlockPos mainCore = mainCoreAbs == null ? null : w.rel(mainCoreAbs);
        check(p.gameMode.destroyBlock(w.abs(main)), label + ": ServerPlayerGameMode.destroyBlock refused the mined block " + main);
        check(tool.getEnchantments().equals(enchantments), label + ": the tool's enchantments are " + tool.getEnchantments() + " after mining, expected them restored to " + enchantments
                + " (AbilityHarvestRegression.java:284)");
        check(!TagsUtil.getCustomData(tool).contains(IToolHarvestAbility.LUCK_BASE_FORTUNE_TAG), label + ": the luck bookkeeping tag stayed on the tool (AbilityHarvestRegression.java:285)");
        check(!j.events.isEmpty() && j.events.get(0).pos.equals(main) && !j.events.get(0).canceled, label + ": the first BreakEvent is not the mined block's own: " + j.events);
        List<Ev> extras = j.extras();
        check(extras.stream().noneMatch(ev -> ev.pos.equals(main)), label + ": breakExtraBlock fired a BreakEvent for the mined block (DropsBatchRegression.java:316)");
        Set<BlockPos> seen = new HashSet<>();
        int damage = before;
        int prevSeq = j.events.get(0).seq;
        for(int i = 0; i < extras.size(); i++) {
            Ev ev = extras.get(i);
            int nextSeq = i + 1 < extras.size() ? extras.get(i + 1).seq : Integer.MAX_VALUE;
            String at = label + ": extra " + ev;
            check(seen.add(ev.pos), at + " fired a second BreakEvent (DropsBatchRegression.java:296)");
            check(ev.inPlace, at + " fired its BreakEvent after the block there had changed (DropsBatchRegression.java:295)");
            check(ev.mode == mode, at + " fired with game mode " + ev.mode + ", expected " + mode + " (DropsBatchRegression.java:299)");
            check(ev.damage == damage, at + " saw tool damage " + ev.damage + " at its BreakEvent, expected " + damage
                    + ": wear before the event, or a missing or extra wear for an earlier extra (DropsBatchRegression.java:295, :308)");
            int from = prevSeq, to = ev.seq;
            // Before the first extra's BreakEvent, destroyBlock has already run playerWillDestroy (it precedes mineBlock in ServerPlayerGameMode.destroyBlock),
            // which drops a mined multiblock's body at its core; that one drop is the mined block's, not this extra's.
            boolean first = i == 0;
            check(j.joins.stream().noneMatch(x -> x.pos().equals(ev.pos) && x.seq() > from && x.seq() < to
                    && !(first && ev.pos.equals(mainCore) && x.stack().is(mainState.getBlock().asItem()))), at + " dropped before its BreakEvent (DropsBatchRegression.java:295)");
            boolean cancel = cancelled.test(ev.pos);
            check(ev.canceled == cancel, at + (ev.canceled ? " was cancelled" : " was not cancelled") + ", expected " + (cancel ? "cancelled" : "uncancelled") + " (DropsBatchRegression.java:300-301)");
            if(cancel) {
                check(j.joins.stream().noneMatch(x -> x.pos().equals(ev.pos) && x.seq() > to && x.seq() < nextSeq), at + " was cancelled but dropped (DropsBatchRegression.java:305)");
                check(ev.stateAtNext == null || ev.stateAtNext == ev.state, at + " was cancelled but became " + ev.stateAtNext + " (DropsBatchRegression.java:306)");
            } else {
                check(ev.stateAtNext == null ? w.state(ev.pos).isAir() : ev.stateAtNext.isAir(), at + " was not cancelled but is not broken (DropsBatchRegression.java:309-310)");
                damage += wear;
            }
            prevSeq = ev.seq;
        }
        int expected = damage + (survival ? wear : 0);
        check(tool.getDamageValue() == expected, label + ": tool damage " + tool.getDamageValue() + " after mining from " + before + ", expected " + expected
                + " (one for the mined block outside creative, one per uncancelled extra, none with infinite materials: DropsBatchRegression.java:268-273, :312-313)");
        return new ArrayList<>(j.events);
    }

    /**
     * AbilityHarvestRegression.java:224-276 (run) for every entry point: drops only at broken blocks; at each broken block exactly its own drops at
     * its own position, at the right time; each broken block removed with its block entity; every kept block untouched; nothing escaped the journal.
     */
    private static void verifyArea(String label, World w, Journal j, Map<BlockPos, List<Want>> broken, List<Kept> kept, List<Machine> machines) {
        Map<BlockPos, List<Join>> got = j.joinsByPos();
        for(Map.Entry<BlockPos, List<Join>> e : got.entrySet()) {
            boolean inMachine = machines.stream().anyMatch(m -> m.contains(e.getKey()));
            check(inMachine || broken.containsKey(e.getKey()), label + ": drops at " + e.getKey() + " where nothing was broken: " + describeJoins(e.getValue())
                    + " (AbilityHarvestRegression.java:234, DropsBatchRegression.java:212-216)");
        }
        for(Map.Entry<BlockPos, List<Want>> e : broken.entrySet()) {
            checkDrops(label + ": " + e.getKey(), got.getOrDefault(e.getKey(), List.of()), e.getValue());
            check(w.state(e.getKey()).isAir() && w.be(e.getKey()) == null, label + ": " + e.getKey() + " is " + w.state(e.getKey()) + " after the break, expected air without its block entity"
                    + " (AbilityHarvestRegression.java:242)");
        }
        for(Kept k : kept) k.verify(label, w);
        j.checkScan(label);
    }

    /** AbilityHarvestRegression.java:279-286 (mine): every broken block got one BreakEvent, nothing else did, and one durability per broken block. */
    private static void mineAll(String label, World w, Journal j, BlockPos main, Map<BlockPos, List<Want>> broken, List<Kept> kept) {
        j.reset();
        List<Ev> events = mine(label, w, j, main, pos -> false);
        Set<BlockPos> at = new HashSet<>();
        for(Ev ev : events) at.add(ev.pos);
        check(at.equals(broken.keySet()), label + ": BreakEvents at " + events + ", expected one at each broken block " + broken.keySet());
        verifyArea(label, w, j, broken, kept, List.of());
    }

    private static List<Kept> keep(World w, Collection<BlockPos> positions) {
        List<Kept> out = new ArrayList<>();
        for(BlockPos pos : positions) out.add(Kept.of(w, pos));
        return out;
    }

    // ---------------------------------------------------------------- multiblocks

    private static final class Machine {
        final World w;
        final DummyableBlock block;
        final BlockPos core;
        final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        final Map<BlockPos, BlockEntity> entities = new HashMap<>();
        final ItemStack body;

        /** A placed multiblock: every part of the template whose core is this one (DropsBatchRegression.java:128-153 place, :156-159 ready). */
        Machine(World w, DummyableBlock block, BlockPos core, int size) {
            this.w = w;
            this.block = block;
            this.core = core;
            check(w.state(core).is(block) && DummyableBlock.isCore(w.state(core)), "fixture: no " + name(block) + " core at " + core + ": " + w.state(core));
            BlockPos coreAbs = w.abs(core);
            for(BlockPos rel : w.cells) {
                BlockState s = w.state(rel);
                if(s.is(block) && coreAbs.equals(block.findCore(w.level, w.abs(rel)))) {
                    parts.put(rel, s);
                    entities.put(rel, w.be(rel));
                }
            }
            check(parts.size() == size, "fixture: the " + name(block) + " at " + core + " has " + parts.size() + " parts, expected " + size);
            if(block == NtmBlocks.MACHINE_REFINERY.get()) {
                List<ItemStack> drops = IPersistentNBT.getDrops(w.level, coreAbs, block);
                check(drops.size() == 1 && TagsUtil.getCustomData(drops.get(0)).contains(IPersistentNBT.NBT_PERSISTENT_KEY), "fixture: the refinery body carries no tanks: " + drops
                        + " (DropsBatchRegression.java:146-148)");
                this.body = drops.get(0);
            } else {
                this.body = new ItemStack(block);
            }
        }

        /** A coreless group laid out as listed (DropsBatchRegression.java:461-470). */
        Machine(World w, DummyableBlock block, Collection<BlockPos> rels) {
            this.w = w;
            this.block = block;
            this.core = null;
            for(BlockPos rel : rels) {
                parts.put(rel, w.state(rel));
                entities.put(rel, w.be(rel));
            }
            this.body = new ItemStack(block);
        }

        boolean contains(BlockPos rel) {
            return parts.containsKey(rel);
        }

        boolean standing() {
            for(Map.Entry<BlockPos, BlockState> e : parts.entrySet()) if(w.state(e.getKey()) != e.getValue()) return false;
            return true;
        }

        String label() {
            return name(block) + (core == null ? " group" : " at " + core.toShortString());
        }

        void intact(String label) {
            for(Map.Entry<BlockPos, BlockState> e : parts.entrySet()) {
                BlockEntity be = entities.get(e.getKey());
                check(w.state(e.getKey()) == e.getValue() && w.be(e.getKey()) == be && (be == null || !be.isRemoved()),
                        label + ": the " + label() + " was touched at " + e.getKey() + ": " + w.state(e.getKey()) + " (DropsBatchRegression.java:168-172)");
            }
        }

        void gone(String label) {
            for(Map.Entry<BlockPos, BlockState> e : parts.entrySet()) {
                BlockEntity be = entities.get(e.getKey());
                check(w.state(e.getKey()).isAir() && w.be(e.getKey()) == null && (be == null || be.isRemoved()),
                        label + ": the " + label() + " left " + w.state(e.getKey()) + " at " + e.getKey() + " (DropsBatchRegression.java:177-181)");
            }
        }

        List<Join> inside(Journal j) {
            List<Join> out = new ArrayList<>();
            for(Join x : j.joins) if(contains(x.pos())) out.add(x);
            return out;
        }

        /**
         * DropsBatchRegression.java:164-188 (fate) with :212-216 (only its body drops inside a machine): untouched, or gone with no body, or gone with
         * exactly its own one body (at `at` when given; dropped while that part stood when `present` is true).
         */
        void fate(String label, Journal j, Fate fate, BlockPos at, Boolean present) {
            List<Join> inside = inside(j);
            for(Join x : inside) check(x.stack().is(block.asItem()), label + ": " + describe(x.stack()) + " dropped inside the " + label() + " at " + x.pos()
                    + ", only its body may (DropsBatchRegression.java:214)");
            if(fate == Fate.INTACT) {
                intact(label);
                check(inside.isEmpty(), label + ": the untouched " + label() + " dropped " + describeJoins(inside));
                return;
            }
            gone(label);
            if(fate == Fate.NO_BODY) {
                check(inside.isEmpty(), label + ": the " + label() + " dropped " + describeJoins(inside) + ", expected no body (DropsBatchRegression.java:182-185)");
                return;
            }
            check(inside.size() == 1 && inside.get(0).stack().getCount() == 1, label + ": the " + label() + " dropped " + describeJoins(inside) + ", expected exactly one body (DropsBatchRegression.java:186)");
            Join b = inside.get(0);
            check(ItemStack.isSameItemSameComponents(b.stack(), body), label + ": the " + label() + " dropped " + describe(b.stack()) + ", expected its own body " + describe(body)
                    + " (DropsBatchRegression.java:187)");
            if(at != null) check(b.pos().equals(at), label + ": the " + label() + "'s body lies at " + b.pos() + ", expected at " + at + " (DropsBatchRegression.java:188)");
            if(present != null) check(b.present() == present, label + ": the " + label() + "'s body dropped " + (b.present() ? "while" : "after") + " its part " + (b.present() ? "stood" : "was gone")
                    + ", expected " + (present ? "while it stood" : "after its removal"));
        }
    }

    /** A vanilla item-dropping explosion over the listed blocks, finalized in the order Util.shuffle gives for the seed; returns that order. */
    private static List<BlockPos> blowVanilla(World w, List<BlockPos> rels, long seed) {
        List<BlockPos> abs = new ArrayList<>();
        for(BlockPos rel : rels) abs.add(w.abs(rel));
        ObjectArrayList<BlockPos> predicted = new ObjectArrayList<>(abs);
        Util.shuffle(predicted, RandomSource.create(seed));
        Vec3 c = Vec3.atCenterOf(abs.get(0));
        Explosion explosion = new Explosion(w.level, null, c.x, c.y, c.z, 4.0F, false, Explosion.BlockInteraction.DESTROY, abs);
        w.level.getRandom().setSeed(seed);
        explosion.finalizeExplosion(false);
        List<BlockPos> out = new ArrayList<>();
        for(BlockPos p : predicted) out.add(w.rel(p));
        return out;
    }

    /** The order the listed blocks changed in, by their first NeighborNotifyEvent. */
    private static List<BlockPos> changeOrder(Journal j, Collection<BlockPos> among) {
        List<BlockPos> out = new ArrayList<>();
        for(Notified n : j.notified) if(among.contains(n.pos()) && !out.contains(n.pos())) out.add(n.pos());
        return out;
    }

    /** An ExplosionVNT over exactly the listed blocks in that order (an ordered allocator), with the given processor and size. */
    private static ExplosionVNT blastVnt(World w, List<BlockPos> rels, BlockProcessorStandard processor, float size) {
        List<BlockPos> abs = new ArrayList<>();
        for(BlockPos rel : rels) abs.add(w.abs(rel));
        Vec3 c = Vec3.atCenterOf(abs.get(0));
        ExplosionVNT vnt = new ExplosionVNT(w.level, c.x, c.y, c.z, size);
        vnt.setBlockAllocator((explosion, level, x, y, z, s) -> new LinkedHashSet<>(abs));
        vnt.setBlockProcessor(processor);
        vnt.explode();
        check(vnt.compat.getToBlow().equals(abs), "the compat explosion lists " + vnt.compat.getToBlow() + ", expected the allocated blocks in order (DropsBatchRegression.java:1001)");
        return vnt;
    }

    /** DropsBatchRegression.java:982-990: setAllDrop, setNoDrop, the default 1 / size chance always met (size 1) or never (size 1e9), setAllDrop with fortune 2. */
    private static BlockProcessorStandard processor(String roll) {
        return switch(roll) {
            case "ALL" -> new BlockProcessorStandard().setAllDrop();
            case "NONE" -> new BlockProcessorStandard().setNoDrop();
            case "FORTUNE" -> new BlockProcessorStandard().setAllDrop().setFortune(2);
            default -> new BlockProcessorStandard();
        };
    }

    private static float rollSize(String roll) {
        return roll.equals("PASS") ? 1.0F : roll.equals("FAIL") ? 1.0E9F : 4.0F;
    }

    private static boolean rollPasses(String roll) {
        return !roll.equals("NONE") && !roll.equals("FAIL");
    }

    private static List<BlockPos> shuffled(List<BlockPos> list, long seed) {
        List<BlockPos> out = new ArrayList<>(list);
        Collections.shuffle(out, new Random(seed));
        return out;
    }

    private static List<BlockPos> reversed(List<BlockPos> list) {
        List<BlockPos> out = new ArrayList<>(list);
        Collections.reverse(out);
        return out;
    }

    private static int silverfish(World w) {
        return w.level.getEntitiesOfClass(Silverfish.class, w.helper.getBounds().inflate(3)).size();
    }

    // ================================================================ AbilityHarvestRegression

    /**
     * AbilityHarvestRegression.java:293-306 (singleBarrels): a steel and a corroded barrel, fills 0, 731 and 16000, every harvest preset (NONE is
     * the vanilla control) and base fortune 0 and 2: exactly its own persistent body at its own position (original BlockFluidBarrel.java:154-156),
     * the steel barrel's slot stacks loose once and the corroded barrel's none (BlockFluidBarrel.java:103), removed, one durability, enchantments
     * and luck bookkeeping restored. The ability path drops the body while the barrel stands, the vanilla path from its removal.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_single_barrels", timeoutTicks = 100)
    public static void single_barrels(GameTestHelper helper) {
        run(helper, "single_barrels", passed("single_barrels"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            int runs = 0;
            for(boolean corroded : new boolean[] { false, true })
            for(int fill : new int[] { 0, 731, 16_000 })
            for(Map.Entry<String, IToolHarvestAbility> h : HARVEST.entrySet())
            for(int baseFortune : new int[] { 0, 2 }) {
                w.clear();
                w.barrel(o, corroded, fill);
                boolean ability = h.getValue() != IToolHarvestAbility.NONE;
                Map<BlockPos, List<Want>> broken = Map.of(o, w.expect(o, h.getKey(), 0, ability, false));
                hold(w, j.player, tool(w, toolFor(h.getValue()), IToolAreaAbility.NONE, 0, h.getValue(), baseFortune), GameType.SURVIVAL, o);
                mineAll("single " + (corroded ? "corroded" : "steel") + " barrel fill " + fill + " " + h.getKey() + " fortune " + baseFortune, w, j, o, broken, List.of());
                runs++;
            }
            LOGGER.info("{} single_barrels: {} single barrels mined, each left exactly its own body (and the steel barrel's slots)", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:308-326 (veinBarrels): the vein (lowest and highest level of the tool) over a seven-barrel cluster with distinct
     * fluids: every cluster barrel leaves its own body at its own position (and the steel slots), the other kind beside it and a same-kind barrel
     * out of reach stay untouched with their drop flags; one durability per barrel.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_vein_barrels", timeoutTicks = 100)
    public static void vein_barrels(GameTestHelper helper) {
        run(helper, "vein_barrels", passed("vein_barrels"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(4, 3, 7);
            List<BlockPos> cluster = List.of(o, o.offset(1, 0, 0), o.offset(2, 0, 0), o.offset(2, 1, 0), o.offset(0, 0, 1), o.offset(1, 1, 1), o.offset(0, -1, 0));
            BlockPos beside = o.offset(-1, 0, 0), far = o.offset(9, 0, 0);
            int runs = 0;
            for(boolean corroded : new boolean[] { false, true })
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER", "MERCURY")) {
                Item item = toolFor(HARVEST.get(h));
                for(int lvl : new int[] { 0, maxVein(item) }) {
                    w.clear();
                    for(int i = 0; i < cluster.size(); i++) w.barrel(cluster.get(i), corroded, i == 3 ? 0 : 100 * i + 17);
                    w.barrel(beside, !corroded, 555);
                    w.barrel(far, corroded, 444);
                    Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                    for(BlockPos pos : cluster) broken.put(pos, w.expect(pos, h, 0, !pos.equals(o) || !h.equals("NONE"), false));
                    List<Kept> kept = keep(w, List.of(beside, far));
                    hold(w, j.player, tool(w, item, IToolAreaAbility.RECURSION, lvl, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                    mineAll("vein " + (corroded ? "corroded" : "steel") + " " + h + " level " + lvl, w, j, o, broken, kept);
                    runs++;
                }
            }
            LOGGER.info("{} vein_barrels: {} barrel veins mined, seven bodies each, the other kind and the far barrel untouched", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:328-369 (areaMixed): hammer (3x3x3) and flat hammer (top face hit) from a barrel or an ore over steel and
     * corroded barrels, ores and shulker boxes: each block leaves its own drops at its own position (ores per harvest, fortune 3 under LUCK), the
     * flat hammer keeps the barrel above, a barrel outside the reach stays.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_area_mixed", timeoutTicks = 100)
    public static void area_mixed(GameTestHelper helper) {
        run(helper, "area_mixed", passed("area_mixed"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            int runs = 0;
            for(IToolAreaAbility area : List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.HAMMER_FLAT))
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER"))
            for(boolean barrelFirst : new boolean[] { true, false }) {
                w.clear();
                if(barrelFirst) w.barrel(o, false, 999); else w.ore(o);
                w.barrel(o.offset(1, 0, 0), false, 101);
                w.barrel(o.offset(-1, 0, 1), true, 202);
                w.barrel(o.offset(0, 0, -1), true, 0);
                w.ore(o.offset(1, 0, 1));
                w.box(o.offset(-1, 0, -1), Items.DIAMOND, 3);
                w.box(o.offset(1, 0, -1), Items.EMERALD, 4);
                w.barrel(o.offset(0, 1, 1), false, 303);
                w.barrel(o.offset(2, 0, 0), false, 404);
                List<BlockPos> keptAt = new ArrayList<>(List.of(o.offset(2, 0, 0)));
                List<BlockPos> targets = new ArrayList<>(List.of(o, o.offset(1, 0, 0), o.offset(-1, 0, 1), o.offset(0, 0, -1), o.offset(1, 0, 1), o.offset(-1, 0, -1), o.offset(1, 0, -1)));
                if(area == IToolAreaAbility.HAMMER) targets.add(o.offset(0, 1, 1)); else keptAt.add(o.offset(0, 1, 1));
                int fortune = h.equals("LUCK") ? 3 : 0;
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : targets) broken.put(pos, w.expect(pos, h, fortune, !pos.equals(o) || !h.equals("NONE"), false));
                List<Kept> kept = keep(w, keptAt);
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), area, 0, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                mineAll(area.getName() + " " + h + (barrelFirst ? " from a barrel" : " from an ore"), w, j, o, broken, kept);
                runs++;
            }
            LOGGER.info("{} area_mixed: {} hammer and flat-hammer digs over barrels, ores and shulker boxes", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:371-398 (ordinaryBlocks): an ore vein keeps each ability's semantics per block at its own position (silk, smelter,
     * shredder, fortune 3 for LUCK over a lower base and the base restored after); the fortune is on the tool while each extra is broken. A vein of
     * shulker boxes drops each box with its own contents, not the first box's.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_ordinary_blocks", timeoutTicks = 100)
    public static void ordinary_blocks(GameTestHelper helper) {
        run(helper, "ordinary_blocks", passed("ordinary_blocks"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            List<BlockPos> vein = List.of(o, o.offset(0, 1, 0), o.offset(0, 2, 0), o.offset(1, 2, 0));
            int luckOres = 0, luckMax = 0;
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER"))
            for(int baseFortune : new int[] { 0, 1 })
            for(int rep = 0; rep < (h.equals("LUCK") ? 5 : 1); rep++) {
                w.clear();
                for(BlockPos pos : vein) w.ore(pos);
                // AbilityHarvestRegression.java:375: LUCK level 2 is fortune 3 over a lower base; silk touch replaces fortune drops
                int fortune = h.equals("LUCK") ? Math.max(baseFortune, 3) : baseFortune;
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : vein) broken.put(pos, oreWants(h, fortune, !pos.equals(o) || !h.equals("NONE")));
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.RECURSION, 0, HARVEST.get(h), baseFortune), GameType.SURVIVAL, o);
                String label = "ore vein " + h + " base fortune " + baseFortune;
                mineAll(label, w, j, o, broken, List.of());
                for(Ev ev : j.extras()) {
                    check(ev.fortune == fortune && ev.silk == (h.equals("SILK") ? 1 : 0), label + ": the tool had fortune " + ev.fortune + " and silk touch " + ev.silk
                            + " while the extra at " + ev.pos + " was broken, expected " + fortune + " and " + (h.equals("SILK") ? 1 : 0));
                }
                if(h.equals("LUCK")) {
                    for(List<Join> at : j.joinsByPos().values()) {
                        int n = 0;
                        for(Join x : at) n += x.stack().getCount();
                        luckMax = Math.max(luckMax, n);
                        luckOres++;
                    }
                }
            }
            // A fortune that never raised a count over 40 ores would mean fortune 3 never reached the loot (ore_drops gives 1 with probability 2/5).
            check(luckMax > 1, "LUCK never gave more than one raw iron over " + luckOres + " ores: fortune 3 did not reach the loot");

            w.clear();
            List<Item> loads = List.of(Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ);
            Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
            for(int i = 0; i < loads.size(); i++) w.box(o.offset(i, 0, 0), loads.get(i), i + 1);
            for(int i = 0; i < loads.size(); i++) broken.put(o.offset(i, 0, 0), w.expect(o.offset(i, 0, 0), "NONE", 0, i > 0, false));
            hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.RECURSION, 0, IToolHarvestAbility.NONE, 0), GameType.SURVIVAL, o);
            mineAll("shulker box vein NONE", w, j, o, broken, List.of());
            LOGGER.info("{} ordinary_blocks: ore veins per harvest and base fortune ({} LUCK ores, largest count {}), and a vein of four shulker boxes each with its own contents", TAG, luckOres, luckMax);
        });
    }

    /**
     * AbilityHarvestRegression.java:400-414 (singleCrates): both crate_keep_contents settings, iron and steel crates, filled and empty, every
     * harvest preset and base fortune 0 and 2: with the setting on one crate carrying exactly its contents (original BlockStorageCrate.java:123-191),
     * off one plain crate and every slot stack loose (:106-121), at its own position, once.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_single_crates", timeoutTicks = 100)
    public static void single_crates(GameTestHelper helper) {
        run(helper, "single_crates", passed("single_crates"), (w, j, keep) -> {
            abilitySwitchesOn();
            keep.assertDefault();
            BlockPos o = new BlockPos(7, 2, 7);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(boolean steel : new boolean[] { false, true })
            for(boolean filled : new boolean[] { true, false })
            for(Map.Entry<String, IToolHarvestAbility> h : HARVEST.entrySet())
            for(int baseFortune : new int[] { 0, 2 }) {
                keep.set(keepContents);
                w.clear();
                w.crate(o, steel, "SINGLE", filled);
                boolean ability = h.getValue() != IToolHarvestAbility.NONE;
                Map<BlockPos, List<Want>> broken = Map.of(o, w.expect(o, h.getKey(), 0, ability, false));
                hold(w, j.player, tool(w, toolFor(h.getValue()), IToolAreaAbility.NONE, 0, h.getValue(), baseFortune), GameType.SURVIVAL, o);
                mineAll("single " + (steel ? "steel" : "iron") + " crate keep " + keepContents + (filled ? " filled " : " empty ") + h.getKey() + " fortune " + baseFortune,
                        w, j, o, broken, List.of());
                runs++;
            }
            LOGGER.info("{} single_crates: {} single crates mined under both crate_keep_contents settings", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:416-435 (veinCrates): the vein over a same-type crate cluster with distinct contents (one empty), both settings:
     * each crate leaves its own drops at its own position; the other type beside it and a far crate stay with their drop flags.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_vein_crates", timeoutTicks = 100)
    public static void vein_crates(GameTestHelper helper) {
        run(helper, "vein_crates", passed("vein_crates"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(4, 3, 7);
            List<BlockPos> cluster = List.of(o, o.offset(1, 0, 0), o.offset(2, 0, 0), o.offset(2, 1, 0), o.offset(0, 0, 1), o.offset(1, 1, 1), o.offset(0, -1, 0));
            BlockPos beside = o.offset(-1, 0, 0), far = o.offset(9, 0, 0);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(boolean steel : new boolean[] { false, true })
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER", "MERCURY")) {
                Item item = toolFor(HARVEST.get(h));
                for(int lvl : new int[] { 0, maxVein(item) }) {
                    keep.set(keepContents);
                    w.clear();
                    for(int i = 0; i < cluster.size(); i++) w.crate(cluster.get(i), steel, "VEIN_" + i, i != 3);
                    w.crate(beside, !steel, "OTHER", true);
                    w.crate(far, steel, "FAR", true);
                    Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                    for(BlockPos pos : cluster) broken.put(pos, w.expect(pos, h, 0, !pos.equals(o) || !h.equals("NONE"), false));
                    List<Kept> kept = keep(w, List.of(beside, far));
                    hold(w, j.player, tool(w, item, IToolAreaAbility.RECURSION, lvl, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                    mineAll("crate vein " + (steel ? "steel" : "iron") + " keep " + keepContents + " " + h + " level " + lvl, w, j, o, broken, kept);
                    runs++;
                }
            }
            LOGGER.info("{} vein_crates: {} crate veins mined under both settings", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:437-467 (areaCrates): hammer and flat hammer from an ore or a filled crate over filled and empty crates of both
     * types, barrels, an ore and a shulker box, both settings and six harvests: each block its own drops at its own position; the flat hammer keeps
     * the crate above; a crate outside the reach stays.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_area_crates", timeoutTicks = 100)
    public static void area_crates(GameTestHelper helper) {
        run(helper, "area_crates", passed("area_crates"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(IToolAreaAbility area : List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.HAMMER_FLAT))
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER", "MERCURY"))
            for(boolean crateMain : new boolean[] { false, true }) {
                keep.set(keepContents);
                w.clear();
                if(crateMain) w.crate(o, false, "MAIN", true); else w.ore(o);
                w.crate(o.offset(1, 0, 0), true, "EAST", true);
                w.crate(o.offset(-1, 0, 1), false, "SOUTH_WEST", false);
                w.barrel(o.offset(0, 0, -1), false, 101);
                w.ore(o.offset(1, 0, 1));
                w.box(o.offset(-1, 0, -1), Items.DIAMOND, 3);
                w.crate(o.offset(1, 0, -1), false, "NORTH_EAST", true);
                w.crate(o.offset(0, 1, 1), true, "ABOVE", true);
                w.barrel(o.offset(-1, 0, 0), true, 202);
                w.crate(o.offset(2, 0, 0), false, "OUTSIDE", true);
                List<BlockPos> keptAt = new ArrayList<>(List.of(o.offset(2, 0, 0)));
                List<BlockPos> targets = new ArrayList<>(List.of(o, o.offset(1, 0, 0), o.offset(-1, 0, 1), o.offset(0, 0, -1), o.offset(1, 0, 1), o.offset(-1, 0, -1),
                        o.offset(1, 0, -1), o.offset(-1, 0, 0)));
                if(area == IToolAreaAbility.HAMMER) targets.add(o.offset(0, 1, 1)); else keptAt.add(o.offset(0, 1, 1));
                int fortune = h.equals("LUCK") ? 3 : 0;
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : targets) broken.put(pos, w.expect(pos, h, fortune, !pos.equals(o) || !h.equals("NONE"), false));
                List<Kept> kept = keep(w, keptAt);
                hold(w, j.player, tool(w, toolFor(HARVEST.get(h)), area, 0, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                mineAll(area.getName() + " crates keep " + keepContents + " " + h + (crateMain ? " from a crate" : " from an ore"), w, j, o, broken, kept);
                runs++;
            }
            LOGGER.info("{} area_crates: {} hammer and flat-hammer digs over crates under both settings", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:469-494 (destroyBlockPaths): Level.destroyBlock(pos, true) emits each block's loot once while it stands and the
     * removal spills only what onRemove owns (keep=false crate contents, steel barrel slots); destroyBlock(pos, false) drops nothing for an ore or a
     * shulker box and only the removal drops for crates and barrels. A crate beside it stays.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_destroy_block_paths", timeoutTicks = 100)
    public static void destroy_block_paths(GameTestHelper helper) {
        run(helper, "destroy_block_paths", passed("destroy_block_paths"), (w, j, keep) -> {
            BlockPos o = new BlockPos(7, 2, 7), neighbour = o.offset(1, 0, 0);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(boolean dropBlock : new boolean[] { true, false })
            for(int kind = 0; kind < 8; kind++) {
                keep.set(keepContents);
                w.clear();
                switch(kind) {
                    case 0 -> w.crate(o, false, "DESTROY", true);
                    case 1 -> w.crate(o, true, "DESTROY", true);
                    case 2 -> w.crate(o, false, "DESTROY", false);
                    case 3 -> w.crate(o, true, "DESTROY", false);
                    case 4 -> w.barrel(o, false, 640);
                    case 5 -> w.barrel(o, true, 640);
                    case 6 -> w.ore(o);
                    default -> w.box(o, Items.EMERALD, 5);
                }
                w.crate(neighbour, false, "NEIGHBOUR", true);
                boolean plain = kind >= 6;
                List<Want> want = dropBlock ? w.expect(o, "NONE", 0, true, false) : plain ? List.of() : w.expect(o, "NONE", 0, false, false);
                List<Kept> kept = keep(w, List.of(neighbour));
                String label = "destroyBlock(" + dropBlock + ") " + name(w.state(o).getBlock()) + " kind " + kind + " keep " + keepContents;
                j.reset();
                check(w.level.destroyBlock(w.abs(o), dropBlock), label + ": destroyBlock did not break the block");
                verifyArea(label, w, j, Map.of(o, want), kept, List.of());
                runs++;
            }
            LOGGER.info("{} destroy_block_paths: {} Level.destroyBlock cases with and without loot", TAG, runs);
        });
    }

    private static final BlockPos IRON_AT = new BlockPos(0, 0, 0), STEEL_AT = new BlockPos(1, 0, 0), BARREL_AT = new BlockPos(2, 0, 0), CORRODED_AT = new BlockPos(3, 0, 0),
            ORE_AT = new BlockPos(4, 0, 0), BOX_AT = new BlockPos(5, 0, 0), KEPT_CRATE = new BlockPos(0, 0, 1), KEPT_BARREL = new BlockPos(2, 0, 1);

    /**
     * AbilityHarvestRegression.java:509-534 (explosions): a vanilla item-dropping explosion over an iron and a steel crate (one of them empty or both
     * filled), a steel and a corroded barrel, an ore and a shulker box, both settings, several processing orders: no two collected stacks merge, so
     * every block leaves exactly its own drops at its own position (ore: one raw iron, no tool); a crate and a barrel beside them stay.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_explosions", timeoutTicks = 100)
    public static void explosions(GameTestHelper helper) {
        run(helper, "explosions", passed("explosions"), (w, j, keep) -> {
            BlockPos o = new BlockPos(4, 2, 7);
            List<BlockPos> blown = new ArrayList<>();
            for(BlockPos d : List.of(IRON_AT, STEEL_AT, BARREL_AT, CORRODED_AT, ORE_AT, BOX_AT)) blown.add(o.offset(d));
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(int empty = 0; empty < 3; empty++)
            for(long seed = 1; seed <= 6; seed++) {
                keep.set(keepContents);
                w.clear();
                w.crate(o.offset(IRON_AT), false, "IRON", empty != 1);
                w.crate(o.offset(STEEL_AT), true, "STEEL", empty != 2);
                w.barrel(o.offset(BARREL_AT), false, 4100);
                w.barrel(o.offset(CORRODED_AT), true, 130);
                w.ore(o.offset(ORE_AT));
                w.box(o.offset(BOX_AT), Items.QUARTZ, 7);
                w.crate(o.offset(KEPT_CRATE), false, "KEPT", true);
                w.barrel(o.offset(KEPT_BARREL), false, 99);
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : blown) broken.put(pos, w.expect(pos, "NONE", 0, null, null));
                List<Kept> kept = keep(w, List.of(o.offset(KEPT_CRATE), o.offset(KEPT_BARREL)));
                String label = "explosion keep " + keepContents + " empty case " + empty + " seed " + seed;
                j.reset();
                List<BlockPos> order = blowVanilla(w, blown, seed);
                check(changeOrder(j, blown).equals(order), label + ": the blocks were removed in the order " + changeOrder(j, blown) + ", predicted " + order);
                verifyArea(label + " order " + order, w, j, broken, kept, List.of());
                runs++;
            }
            LOGGER.info("{} explosions: {} vanilla explosions over crates, barrels, an ore and a shulker box", TAG, runs);
        });
    }

    /**
     * AbilityHarvestRegression.java:536-566 (explosionMerge): equal collected stacks merge in Explosion.addOrAppendStack: empty iron crates with equal
     * contents (setting on) or every iron crate's plain item (setting off) come out as one stack at the first matching crate processed; the loose
     * contents stay at their own crates; nothing is lost or duplicated. The processing order is predicted and checked against the removal order.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_explosion_merge", timeoutTicks = 100)
    public static void explosion_merge(GameTestHelper helper) {
        run(helper, "explosion_merge", passed("explosion_merge"), (w, j, keep) -> {
            BlockPos o = new BlockPos(5, 2, 7);
            BlockPos p = o, q = o.offset(1, 0, 0), s = o.offset(2, 0, 0), r = o.offset(3, 0, 0);
            List<BlockPos> blown = List.of(p, q, s, r);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(long seed = 1; seed <= 8; seed++) {
                keep.set(keepContents);
                w.clear();
                // Empty iron crates p and q have equal custom data with the setting on; with it off every iron crate drops the plain item.
                w.crate(p, false, "P", !keepContents);
                w.crate(q, false, "Q", !keepContents);
                w.crate(s, false, "S", true);
                w.crate(r, true, "R", false);
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : blown) broken.put(pos, w.expect(pos, "NONE", 0, null, null));
                String label = "explosion merge keep " + keepContents + " seed " + seed;
                j.reset();
                List<BlockPos> order = blowVanilla(w, blown, seed);
                check(changeOrder(j, blown).equals(order), label + ": the crates were removed in the order " + changeOrder(j, blown) + ", predicted " + order);
                List<BlockPos> mergeable = new ArrayList<>();
                for(BlockPos pos : order) if(keepContents ? pos.equals(p) || pos.equals(q) : !pos.equals(r)) mergeable.add(pos);
                BlockPos holder = mergeable.get(0);
                ItemStack merged = broken.get(holder).get(0).stack().copyWithCount(mergeable.size());
                for(BlockPos pos : mergeable) {
                    List<Want> want = new ArrayList<>(broken.get(pos));
                    want.remove(0);
                    if(pos.equals(holder)) want.add(Want.of(merged, null));
                    broken.put(pos, want);
                }
                verifyArea(label + " order " + order, w, j, broken, List.of(), List.of());
                runs++;
            }
            LOGGER.info("{} explosion_merge: {} vanilla explosions merging equal crate stacks at the first processed crate", TAG, runs);
        });
    }

    // ================================================================ DropsBatchRegression

    private static List<BlockPos> minedParts(String kind) {
        return switch(kind) {
            // the core, a bottom EXTRA corner, a bottom edge DUMMY, the top centre and a top corner that reaches the core through others
            case "refinery" -> List.of(BlockPos.ZERO, new BlockPos(1, 0, -1), new BlockPos(1, 0, 0), new BlockPos(0, 8, 0), new BlockPos(-1, 8, -1));
            case "press" -> List.of(BlockPos.ZERO, new BlockPos(0, 1, 0), new BlockPos(0, 2, 0));
            default -> List.of(BlockPos.ZERO, new BlockPos(0, 1, 0), new BlockPos(0, 2, 0), new BlockPos(0, 3, 0));
        };
    }

    /**
     * DropsBatchRegression.java:387-405 (directMultiblocks): each part of a refinery (persistent body), a press (plain loot body) and a centrifuge,
     * mined with every harvest preset in survival and with NONE and SILK in creative, a twin of the same machine adjacent: in survival exactly its own
     * one body at the core (playerWillDestroy, while the core stands), in creative none; every part removed; the twin untouched; one BreakEvent;
     * one durability in survival, none in creative.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_direct_multiblocks", timeoutTicks = 100)
    public static void direct_multiblocks(GameTestHelper helper) {
        run(helper, "direct_multiblocks", passed("direct_multiblocks"), (w, j, keep) -> {
            abilitySwitchesOn();
            int runs = 0;
            for(String kind : List.of("refinery", "press", "centrifuge"))
            for(BlockPos part : minedParts(kind))
            for(Map.Entry<String, IToolHarvestAbility> h : HARVEST.entrySet())
            for(GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                if(mode == GameType.CREATIVE && !h.getKey().equals("NONE") && !h.getKey().equals("SILK")) continue;
                w.clear();
                BlockPos c = kind.equals("refinery") ? new BlockPos(4, 1, 7) : new BlockPos(5, 1, 7);
                Machine s1 = w.machine(kind, c, 1111);
                Machine s2 = w.machine(kind, kind.equals("refinery") ? c.offset(3, 0, 0) : c.offset(1, 0, 0), 2222);
                BlockPos main = c.offset(part);
                if(kind.equals("refinery") && part.equals(new BlockPos(1, 0, -1))) check(DummyableBlock.hasExtra(w.state(main)), "fixture: the refinery corner " + main + " is not an EXTRA part");
                hold(w, j.player, tool(w, toolFor(h.getValue()), IToolAreaAbility.NONE, 0, h.getValue(), 0), mode, main);
                String label = "direct " + kind + " part " + part.toShortString() + " " + h.getKey() + " " + mode;
                j.reset();
                List<Ev> events = mine(label, w, j, main, pos -> false);
                check(events.size() == 1, label + ": BreakEvents " + events + ", expected only the mined block's");
                s1.fate(label, j, mode == GameType.CREATIVE ? Fate.NO_BODY : Fate.BODY, c, true);
                s2.fate(label, j, Fate.INTACT, null, null);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(s1, s2));
                runs++;
            }
            LOGGER.info("{} direct_multiblocks: {} multiblock parts mined, one body at the core in survival, none in creative, the twin untouched", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:413-432 (corelessDummies): a lone DUMMY or EXTRA part of a refinery or a press whose core is missing, mined with every
     * preset in survival and creative: playerWillDestroy finds no core and drops nothing; a harvest preset harvests the part itself, so the press (loot
     * body) drops one plain body at the part and the refinery (persistent loot without a core) none; NONE and creative drop none; removed.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_coreless_dummies", timeoutTicks = 100)
    public static void coreless_dummies(GameTestHelper helper) {
        run(helper, "coreless_dummies", passed("coreless_dummies"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            int bodies = 0, runs = 0;
            for(String kind : List.of("refinery", "press"))
            for(boolean extra : new boolean[] { false, true })
            for(Map.Entry<String, IToolHarvestAbility> h : HARVEST.entrySet())
            for(GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                w.clear();
                DummyableBlock block = (DummyableBlock) (kind.equals("refinery") ? NtmBlocks.MACHINE_REFINERY : NtmBlocks.MACHINE_PRESS).get();
                w.setQuiet(o, extra ? block.createExtraState(Direction.EAST) : block.createDummyState(Direction.EAST));
                BlockEntity be = w.be(o);
                check(block.findCore(w.level, w.abs(o)) == null && !(be instanceof IPersistentNBT), "fixture: the coreless part has a core or a persistent block entity (DropsBatchRegression.java:422)");
                hold(w, j.player, tool(w, toolFor(h.getValue()), IToolAreaAbility.NONE, 0, h.getValue(), 0), mode, o);
                String label = "coreless " + kind + (extra ? " EXTRA " : " DUMMY ") + h.getKey() + " " + mode;
                j.reset();
                mine(label, w, j, o, pos -> false);
                boolean body = kind.equals("press") && mode == GameType.SURVIVAL && h.getValue() != IToolHarvestAbility.NONE;
                check(w.state(o).isAir() && w.be(o) == null && (be == null || be.isRemoved()), label + ": the part was not removed: " + w.state(o));
                verifyArea(label, w, j, Map.of(o, body ? List.of(Want.of(block, 1, true)) : List.of()), List.of(), List.of());
                if(body) bodies++;
                runs++;
            }
            check(bodies > 0, "coverage: no coreless part was harvested into a body (DropsBatchRegression.java:1177)");
            LOGGER.info("{} coreless_dummies: {} lone parts mined, {} harvested into one plain body", TAG, runs, bodies);
        });
    }

    /**
     * DropsBatchRegression.java:326-349 (instabuildSurvival): a survival player with instabuild (infinite materials) mines a refinery or a press part
     * with a harvest preset, directly and with the hammer: playerWillDestroy drops nothing, the skip branch harvests nothing and same-structure extras
     * are removed without loot, so no body drops; the hammer does reach extras; the whole machine is removed; no wear is applied.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_instabuild_survival", timeoutTicks = 100)
    public static void instabuild_survival(GameTestHelper helper) {
        run(helper, "instabuild_survival", passed("instabuild_survival"), (w, j, keep) -> {
            abilitySwitchesOn();
            int runs = 0;
            for(String kind : List.of("refinery", "press"))
            for(IToolAreaAbility area : List.of(IToolAreaAbility.NONE, IToolAreaAbility.HAMMER))
            for(BlockPos part : kind.equals("refinery") ? List.of(BlockPos.ZERO, new BlockPos(1, 0, 1), new BlockPos(1, 0, 0), new BlockPos(0, 8, 0)) : minedParts("press"))
            for(String h : List.of("SILK", "LUCK", "SMELTER", "SHREDDER", "MERCURY")) {
                w.clear();
                BlockPos c = new BlockPos(7, 1, 7);
                Machine s1 = w.machine(kind, c, 1111);
                BlockPos main = c.offset(part);
                hold(w, j.player, tool(w, toolFor(HARVEST.get(h)), area, 0, HARVEST.get(h), 0), GameType.SURVIVAL, main);
                j.player.getAbilities().instabuild = true;
                check(j.player.hasInfiniteMaterials() && !j.player.gameMode.isCreative(), "fixture: the player is not a survival player with instabuild");
                String label = "instabuild survival " + kind + " " + (area == IToolAreaAbility.NONE ? "direct" : "hammer") + " from " + part.toShortString() + " " + h;
                j.reset();
                int before = j.player.getMainHandItem().getDamageValue();
                List<Ev> events = mine(label, w, j, main, pos -> false);
                check(j.player.getMainHandItem().getDamageValue() == before, label + ": the tool took wear with infinite materials");
                check(area == IToolAreaAbility.NONE ? events.size() == 1 : events.size() > 1, label + ": BreakEvents " + events + (area == IToolAreaAbility.NONE ? ", expected only the mined block's"
                        : ", expected the hammer to reach extras (DropsBatchRegression.java:345)"));
                s1.fate(label, j, Fate.NO_BODY, null, null);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(s1));
                j.player.getAbilities().instabuild = false;
                runs++;
            }
            LOGGER.info("{} instabuild_survival: {} instabuild survival digs, no body and no wear", TAG, runs);
        });
    }

    /** The suite's AROUND (DropsBatchRegression.java:510-524) around a press or centrifuge column; for the 3x3 refinery the same blocks lie under its bottom layer. */
    private static List<BlockPos> around(String kind, BlockPos c) {
        if(kind.equals("refinery")) {
            return List.of(c.offset(0, -1, -1), c.offset(1, -1, -1), c.offset(-1, -1, -1), c.offset(1, -1, 1), c.offset(0, -1, 1), c.offset(-1, -1, 1), c.offset(0, -1, 0));
        }
        return List.of(c.offset(0, 0, -1), c.offset(1, 0, -1), c.offset(-1, 0, -1), c.offset(1, 0, 1), c.offset(0, 0, 1), c.offset(-1, 1, 1), c.offset(0, 1, 1));
    }

    private static void surround(World w, List<BlockPos> at) {
        w.crate(at.get(0), false, "NORTH", true);
        w.barrel(at.get(1), false, 321);
        w.ore(at.get(2));
        w.ore(at.get(3));
        w.crate(at.get(4), true, "SOUTH", true);
        w.crate(at.get(5), false, "SOUTH_UP", false);
        w.barrel(at.get(6), true, 123);
    }

    /**
     * DropsBatchRegression.java:531-572 (areaMultiblocks) for one machine: vein, hammer and flat hammer from several parts, a twin on either side,
     * crates, barrels and ores around, six harvests, both crate settings: the mined machine drops exactly its one body at its core, the twin one body
     * if any of its parts was an extra and is untouched otherwise, every surrounding block that was an extra its own drops and the rest stay. The
     * centrifuge clears itself in playerWillDestroy, so no extra passes. Coverage as :1173-1174: same-structure extras, twin bodies (one while the mined
     * part still stood) and broken surrounding blocks occur.
     */
    private static void areaMultiblocks(World w, Journal j, Keep keep, String kind) {
        abilitySwitchesOn();
        boolean refinery = kind.equals("refinery"), centrifuge = kind.equals("centrifuge");
        BlockPos c = new BlockPos(7, 1, 7);
        List<BlockPos> mined = refinery ? List.of(c, c.offset(1, 0, 1), c.offset(-1, 0, 1)) : List.of(c, c.offset(0, 2, 0));
        List<BlockPos> around = around(kind, c);
        int sameStructure = 0, twinBodies = 0, twinWhileMinedStood = 0, areaBroken = 0, runs = 0;
        for(IToolAreaAbility area : List.of(IToolAreaAbility.RECURSION, IToolAreaAbility.HAMMER, IToolAreaAbility.HAMMER_FLAT))
        for(boolean twinEast : new boolean[] { true, false })
        for(BlockPos main : mined)
        for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER", "MERCURY"))
        for(int rep = 0; rep < (area == IToolAreaAbility.RECURSION ? 2 : 1); rep++) {
            keep.set(runs % 2 == 0);
            w.clear();
            int step = refinery ? 3 : 1;
            Machine s1 = w.machine(kind, c, 1111);
            Machine s2 = w.machine(kind, c.offset(twinEast ? step : -step, 0, 0), 2222);
            surround(w, around);
            int fortune = h.equals("LUCK") ? 3 : 0;
            Map<BlockPos, List<Want>> candidates = new LinkedHashMap<>();
            for(BlockPos pos : around) candidates.put(pos, w.expect(pos, h, fortune, true, false));
            Map<BlockPos, Kept> snapshot = new LinkedHashMap<>();
            for(BlockPos pos : around) snapshot.put(pos, Kept.of(w, pos));
            hold(w, j.player, tool(w, toolFor(HARVEST.get(h)), area, 0, HARVEST.get(h), 0), GameType.SURVIVAL, main);
            String label = area.getName() + " " + kind + (twinEast ? " twin east" : " twin west") + " from " + main.toShortString() + " " + h + " keep " + (runs % 2 == 0);
            j.reset();
            BlockState minedState = w.state(main);
            j.note = ev -> w.state(main) == minedState;
            List<Ev> events = mine(label, w, j, main, pos -> false);
            Set<BlockPos> hit = j.uncancelledExtras();
            for(BlockPos pos : hit) check(s1.contains(pos) || s2.contains(pos) || candidates.containsKey(pos), label + ": an extra at " + pos + " is neither machine nor a surrounding block");
            Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
            List<Kept> kept = new ArrayList<>();
            for(BlockPos pos : around) {
                if(hit.contains(pos)) broken.put(pos, candidates.get(pos));
                else kept.add(snapshot.get(pos));
            }
            boolean twinHit = hit.stream().anyMatch(s2::contains);
            s1.fate(label, j, Fate.BODY, c, true);
            s2.fate(label, j, twinHit ? Fate.BODY : Fate.INTACT, null, twinHit ? Boolean.TRUE : null);
            verifyArea(label, w, j, broken, kept, List.of(s1, s2));
            if(centrifuge) check(events.size() == 1, label + ": BreakEvents " + events + ", expected none for extras: the centrifuge cleared itself, so the reference is air (DropsBatchRegression.java:566-569)");
            for(Ev ev : j.extras()) {
                if(!ev.canceled && s1.contains(ev.pos)) sameStructure++;
                if(!ev.canceled && s2.contains(ev.pos) && Boolean.TRUE.equals(ev.note)) twinWhileMinedStood++;
            }
            if(twinHit) twinBodies++;
            areaBroken += broken.size();
            runs++;
        }
        if(!centrifuge) {
            check(sameStructure > 0 && twinBodies > 0 && twinWhileMinedStood > 0 && areaBroken > 0, "coverage: same-structure extras " + sameStructure + ", twin bodies " + twinBodies
                    + " (" + twinWhileMinedStood + " while the mined part stood), surrounding blocks broken " + areaBroken + " (DropsBatchRegression.java:1173-1174)");
        }
        LOGGER.info("{} area_multiblocks_{}: {} digs; same-structure extras {}, twin bodies {} ({} while the mined part stood), surrounding blocks broken {}", TAG, kind, runs, sameStructure,
                twinBodies, twinWhileMinedStood, areaBroken);
    }

    /** DropsBatchRegression.java:531-572 (areaMultiblocks), the refinery. */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_area_multiblocks_refinery", timeoutTicks = 100)
    public static void area_multiblocks_refinery(GameTestHelper helper) {
        run(helper, "area_multiblocks_refinery", passed("area_multiblocks_refinery"), (w, j, keep) -> areaMultiblocks(w, j, keep, "refinery"));
    }

    /** DropsBatchRegression.java:531-572 (areaMultiblocks), the press (the suite's loot-table machine). */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_area_multiblocks_press", timeoutTicks = 100)
    public static void area_multiblocks_press(GameTestHelper helper) {
        run(helper, "area_multiblocks_press", passed("area_multiblocks_press"), (w, j, keep) -> areaMultiblocks(w, j, keep, "press"));
    }

    /** DropsBatchRegression.java:531-572 (areaMultiblocks), the centrifuge. */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_area_multiblocks_centrifuge", timeoutTicks = 100)
    public static void area_multiblocks_centrifuge(GameTestHelper helper) {
        run(helper, "area_multiblocks_centrifuge", passed("area_multiblocks_centrifuge"), (w, j, keep) -> areaMultiblocks(w, j, keep, "centrifuge"));
    }

    /**
     * DropsBatchRegression.java:446-508 (corelessGroups): four coreless parts chained to a missing core (a 2x2 group for the press and the refinery, a
     * column for the centrifuge), mined from each part with the hammer or the vein (repeated) under every preset: an extra of the group passes the
     * checks; the press group drops exactly one plain body and the refinery group none, and the whole group is removed. The coreless centrifuge column
     * (pre-existing behavior the suite characterizes, :476-500): each harvested part (an extra that passed, or the mined part if it still stood) drops
     * its own plain body at its own position, NONE never harvests the mined part, every part is removed or untouched, and the mined part is gone.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_coreless_groups", timeoutTicks = 100)
    public static void coreless_groups(GameTestHelper helper) {
        run(helper, "coreless_groups", passed("coreless_groups"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            int pressBodies = 0, columnMultiple = 0, columnPartial = 0, runs = 0;
            for(String kind : List.of("press", "refinery", "centrifuge"))
            for(IToolAreaAbility area : List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.RECURSION))
            for(int mined = 0; mined < 4; mined++)
            for(Map.Entry<String, IToolHarvestAbility> h : HARVEST.entrySet())
            for(int rep = 0; rep < (area == IToolAreaAbility.RECURSION ? 3 : 1); rep++) {
                w.clear();
                boolean column = kind.equals("centrifuge");
                DummyableBlock block = (DummyableBlock) (switch(kind) {
                    case "press" -> NtmBlocks.MACHINE_PRESS;
                    case "refinery" -> NtmBlocks.MACHINE_REFINERY;
                    default -> NtmBlocks.MACHINE_CENTRIFUGE;
                }).get();
                // (0,0,0) points at air; the others reach it through each other (DropsBatchRegression.java:448-453)
                Map<BlockPos, BlockState> layout = new LinkedHashMap<>();
                if(column) {
                    layout.put(o, block.createDummyState(Direction.UP));
                    layout.put(o.offset(0, 1, 0), block.createDummyState(Direction.UP));
                    layout.put(o.offset(0, 2, 0), block.createExtraState(Direction.UP));
                    layout.put(o.offset(0, 3, 0), block.createDummyState(Direction.UP));
                } else {
                    layout.put(o, block.createDummyState(Direction.EAST));
                    layout.put(o.offset(1, 0, 0), block.createDummyState(Direction.EAST));
                    layout.put(o.offset(0, 1, 0), block.createExtraState(Direction.UP));
                    layout.put(o.offset(1, 1, 0), block.createDummyState(Direction.UP));
                }
                for(Map.Entry<BlockPos, BlockState> e : layout.entrySet()) w.setQuiet(e.getKey(), e.getValue());
                Machine s = new Machine(w, block, layout.keySet());
                for(BlockPos pos : layout.keySet()) check(w.state(pos) == layout.get(pos) && block.findCore(w.level, w.abs(pos)) == null, "fixture: coreless group part " + pos + " is " + w.state(pos) + " or has a core");
                BlockPos main = new ArrayList<>(layout.keySet()).get(mined);
                hold(w, j.player, tool(w, toolFor(h.getValue()), area, 0, h.getValue(), 0), GameType.SURVIVAL, main);
                String label = "coreless group " + kind + " " + area.getName() + " from " + main.toShortString() + " " + h.getKey() + " rep " + rep;
                j.reset();
                mine(label, w, j, main, pos -> false);
                Set<BlockPos> harvested = new LinkedHashSet<>();
                for(BlockPos pos : j.uncancelledExtras()) if(s.contains(pos)) harvested.add(pos);
                check(!harvested.isEmpty(), label + ": no extra of the group passed the checks (DropsBatchRegression.java:474)");
                if(column) {
                    List<Join> bodies = s.inside(j);
                    Set<BlockPos> bodyAt = new LinkedHashSet<>();
                    for(Join b : bodies) bodyAt.add(b.pos());
                    boolean mainHarvested = bodyAt.contains(main);
                    check(bodies.size() == bodyAt.size() && bodies.stream().allMatch(b -> ItemStack.isSameItemSameComponents(b.stack(), s.body) && b.stack().getCount() == 1)
                                    && bodyAt.containsAll(harvested) && bodyAt.size() == harvested.size() + (mainHarvested ? 1 : 0)
                                    && (h.getValue() != IToolHarvestAbility.NONE || !mainHarvested),
                            label + ": pre-existing coreless centrifuge behavior: one plain body per harvested part, got " + describeJoins(bodies) + " at " + bodyAt + ", harvested " + harvested
                                    + " (DropsBatchRegression.java:480-484)");
                    int left = 0;
                    for(BlockPos pos : layout.keySet()) {
                        BlockEntity be = s.entities.get(pos);
                        boolean gone = w.state(pos).isAir() && w.be(pos) == null && (be == null || be.isRemoved());
                        boolean untouched = w.state(pos) == layout.get(pos) && w.be(pos) == be && (be == null || !be.isRemoved());
                        check(gone || untouched, label + ": part " + pos + " is neither removed nor untouched: " + w.state(pos) + " (DropsBatchRegression.java:490-492)");
                        if(untouched) left++;
                    }
                    check(left < layout.size() && w.state(main).isAir(), label + ": the mined part or the harvested one stayed (DropsBatchRegression.java:495)");
                    verifyArea(label, w, j, Map.of(), List.of(), List.of(s));
                    if(bodies.size() > 1) columnMultiple++;
                    if(left > 0) columnPartial++;
                } else {
                    s.fate(label, j, kind.equals("press") ? Fate.BODY : Fate.NO_BODY, null, kind.equals("press") ? Boolean.TRUE : null);
                    verifyArea(label, w, j, Map.of(), List.of(), List.of(s));
                    if(kind.equals("press")) pressBodies++;
                }
                runs++;
            }
            check(pressBodies > 0, "coverage: no coreless press group dropped its body (DropsBatchRegression.java:1177)");
            LOGGER.info("{} coreless_groups: {} digs over coreless groups; press group bodies {}, centrifuge columns with several bodies {}, leaving parts {}", TAG, runs, pressBodies,
                    columnMultiple, columnPartial);
        });
    }

    /** The positions a level-0 hammer visits from main, in its order (IToolAreaAbility.java HAMMER: x, then y, then z). */
    private static List<BlockPos> hammerOrder(BlockPos main) {
        List<BlockPos> out = new ArrayList<>();
        for(int a = -1; a <= 1; a++) for(int b = -1; b <= 1; b++) for(int c = -1; c <= 1; c++) if(a != 0 || b != 0 || c != 0) out.add(main.offset(a, b, c));
        return out;
    }

    /**
     * DropsBatchRegression.java:580-623 (sameStructureCancel): a protection listener cancels extras of the structure being mined (SILK): the cancelled
     * parts stay through their own call, the machine still drops exactly its one body at its core and is fully removed. Variants for the hammer: every
     * part cancelled, the first part the hammer reaches, the first two (so the next, uncancelled part's removal clears the cancelled ones). With every
     * extra cancelled the structure stands through all of them and the one wear (the skip branch) comes before anything is removed. The centrifuge has
     * cleared itself before the dig, so no extra of it is reached.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_same_structure_cancel", timeoutTicks = 100)
    public static void same_structure_cancel(GameTestHelper helper) {
        run(helper, "same_structure_cancel", passed("same_structure_cancel"), (w, j, keep) -> {
            abilitySwitchesOn();
            int allCancelled = 0, runs = 0;
            for(String kind : List.of("refinery", "press", "centrifuge"))
            for(IToolAreaAbility area : List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.RECURSION, IToolAreaAbility.HAMMER_FLAT))
            for(int variant = 0; variant < (area == IToolAreaAbility.HAMMER && !kind.equals("centrifuge") ? 3 : 1); variant++)
            for(int rep = 0; rep < (area == IToolAreaAbility.RECURSION ? 3 : 1); rep++) {
                w.clear();
                BlockPos c = kind.equals("refinery") ? new BlockPos(7, 1, 7) : new BlockPos(7, 2, 7);
                Machine s1 = w.machine(kind, c, 1111);
                BlockPos main = kind.equals("refinery") ? c.offset(1, 0, 0) : c.offset(0, 1, 0);
                Set<BlockPos> cancelAt = new HashSet<>();
                if(variant == 0) cancelAt.addAll(s1.parts.keySet());
                else for(BlockPos pos : hammerOrder(main)) if(s1.contains(pos) && cancelAt.size() < variant) cancelAt.add(pos);
                cancelAt.remove(main);
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), area, 0, IToolHarvestAbility.SILK, 0), GameType.SURVIVAL, main);
                // The suite's loot machine is laid out in rows (DropsBatchRegression.java:96-99), so the flat hammer on its top face (:586) reaches its core;
                // the press standing in for it is one column, so the flat hammer is aimed at a side of the mined part, whose plane holds the other two parts.
                if(kind.equals("press") && area == IToolAreaAbility.HAMMER_FLAT) aimAt(w, j.player, main, Direction.EAST);
                String label = "cancel same structure " + kind + " " + area.getName() + " variant " + variant + " rep " + rep;
                j.reset();
                j.cancel = ev -> cancelAt.contains(ev.pos);
                j.note = ev -> s1.standing();
                int before = j.player.getMainHandItem().getDamageValue();
                List<Ev> events = mine(label, w, j, main, cancelAt::contains);
                s1.fate(label, j, Fate.BODY, c, true);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(s1));
                List<Ev> extras = j.extras();
                if(kind.equals("centrifuge")) {
                    check(events.size() == 1, label + ": BreakEvents " + events + ", expected no extra: the centrifuge cleared itself (DropsBatchRegression.java:606-609)");
                } else {
                    check(extras.stream().anyMatch(ev -> ev.canceled && cancelAt.contains(ev.pos)), label + ": no part of the mined structure was cancelled (DropsBatchRegression.java:611)");
                    if(variant == 0) {
                        check(extras.stream().allMatch(ev -> ev.canceled && Boolean.TRUE.equals(ev.note)), label + ": with every extra cancelled the structure did not stand through all of them: " + extras);
                        check(j.player.getMainHandItem().getDamageValue() - before == 1, label + ": the tool took " + (j.player.getMainHandItem().getDamageValue() - before) + " wear, expected one (the skip branch)");
                        check(!j.notified.isEmpty() && j.notified.get(0).damage() == before + 1, label + ": the first block change came at tool damage "
                                + (j.notified.isEmpty() ? "none" : j.notified.get(0).damage()) + ", expected the skip branch's wear (" + (before + 1) + ") before anything is removed (DropsBatchRegression.java:612-621)");
                        allCancelled++;
                    }
                }
                runs++;
            }
            check(allCancelled > 0, "coverage: no all-cancelled run (DropsBatchRegression.java:1178)");
            LOGGER.info("{} same_structure_cancel: {} digs with cancelled same-structure extras, {} with every extra cancelled", TAG, runs, allCancelled);
        });
    }

    /**
     * DropsBatchRegression.java:629-681 (breakEvents): a hammer dig around an ore with ores, a crate, a barrel, a refinery whose EXTRA corner is the only
     * part in reach, a block that needs another tool (cobweb), one more than ten times as hard (obsidian) and one exactly ten times as hard (ancient
     * debris), for no listener, a listener cancelling chosen extras, and adventure mode with a tool that may break only the ore and the ancient debris
     * (the pre-cancel), three harvests and both crate settings: the checks skip the cobweb and the obsidian (no BreakEvent, untouched), the ancient
     * debris passes; each extra that passes fires one BreakEvent with its state and the player's game mode; a cancelled or pre-cancelled one stays;
     * the refinery drops its body at that corner only when nothing cancels it; durability as mine().
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_break_events", timeoutTicks = 100)
    public static void break_events(GameTestHelper helper) {
        run(helper, "break_events", passed("break_events"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(6, 2, 6);
            BlockPos east = o.offset(1, 0, 0), up = o.offset(0, 1, 0), west = o.offset(-1, 0, 0), north = o.offset(0, 0, -1), south = o.offset(0, 0, 1),
                    hard = o.offset(1, 0, 1), even = o.offset(-1, 0, 1), twinPart = o.offset(1, 1, 1);
            int preCancelled = 0, cancelled = 0, runs = 0;
            for(String mode : List.of("plain", "listener", "adventure"))
            for(String h : List.of("NONE", "SILK", "SMELTER"))
            for(boolean keepContents : new boolean[] { true, false }) {
                keep.set(keepContents);
                w.clear();
                w.ore(o);
                w.ore(east);
                w.ore(up);
                w.crate(west, false, "WEST", true);
                w.barrel(north, false, 77);
                w.set(south, Blocks.COBWEB.defaultBlockState());
                w.set(hard, Blocks.OBSIDIAN.defaultBlockState());
                w.set(even, Blocks.ANCIENT_DEBRIS.defaultBlockState());
                Machine twin = w.refinery(o.offset(2, 1, 2), 2222);
                check(twin.contains(twinPart) && DummyableBlock.hasExtra(w.state(twinPart)), "fixture: the refinery's EXTRA corner is not at " + twinPart);
                for(BlockPos pos : hammerOrder(o)) check(!twin.contains(pos) || pos.equals(twinPart), "fixture: another refinery part " + pos + " is in the hammer's reach");
                Map<BlockPos, List<Want>> candidates = new LinkedHashMap<>();
                for(BlockPos pos : List.of(east, up, west, north)) candidates.put(pos, w.expect(pos, h, 0, true, false));
                // The original SMELTER smelts the block's drops; ancient debris has a furnace recipe (netherite scrap), the stub's EVEN had none.
                candidates.put(even, List.of(h.equals("SMELTER") ? Want.of(Items.NETHERITE_SCRAP, 1, true) : Want.of(Items.ANCIENT_DEBRIS, 1, true)));
                List<Want> mined = w.expect(o, h, 0, !h.equals("NONE"), false);
                Map<BlockPos, Kept> snapshot = new LinkedHashMap<>();
                for(BlockPos pos : List.of(east, up, west, north, even, south, hard)) snapshot.put(pos, Kept.of(w, pos));
                ItemStack stack = tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.HAMMER, 0, HARVEST.get(h), 0);
                if(mode.equals("adventure")) {
                    stack.set(DataComponents.CAN_BREAK, new AdventureModePredicate(List.of(BlockPredicate.Builder.block().of(Blocks.IRON_ORE, Blocks.ANCIENT_DEBRIS).build()), true));
                }
                GameType gameType = mode.equals("adventure") ? GameType.ADVENTURE : GameType.SURVIVAL;
                hold(w, j.player, stack, gameType, o);
                // ItemToolAbility.java:315-324: the strength check is refStrength / strength > 10, so exactly ten times passes and more is skipped
                float ref = w.state(o).getDestroyProgress(j.player, w.level, w.abs(o));
                float evenRatio = ref / w.state(even).getDestroyProgress(j.player, w.level, w.abs(even)), hardRatio = ref / w.state(hard).getDestroyProgress(j.player, w.level, w.abs(hard));
                check(evenRatio <= 10F && hardRatio > 10F, "fixture: the ancient debris is " + evenRatio + " and the obsidian " + hardRatio + " times as hard as the ore, expected <= 10 and > 10");
                Set<BlockPos> listenerCancels = Set.of(east, west, twinPart);
                Map<BlockPos, BlockState> pre = new HashMap<>();
                for(BlockPos pos : hammerOrder(o)) pre.put(pos, w.state(pos));
                Predicate<BlockPos> cancel = switch(mode) {
                    case "listener" -> listenerCancels::contains;
                    case "adventure" -> pos -> !pre.get(pos).is(Blocks.IRON_ORE) && !pre.get(pos).is(Blocks.ANCIENT_DEBRIS);
                    default -> pos -> false;
                };
                String label = "break events " + mode + " " + h + " keep " + keepContents;
                j.reset();
                if(mode.equals("listener")) j.cancel = ev -> listenerCancels.contains(ev.pos);
                List<Ev> events = mine(label, w, j, o, cancel);
                Map<BlockPos, Ev> byPos = new HashMap<>();
                for(Ev ev : j.extras()) byPos.put(ev.pos, ev);
                for(BlockPos pos : List.of(south, hard)) check(!byPos.containsKey(pos), label + ": the checks did not skip " + pos + " (" + pre.get(pos) + "): it fired a BreakEvent (DropsBatchRegression.java:668)");
                check(byPos.containsKey(even), label + ": the block exactly ten times as hard fired no BreakEvent, expected it to pass (DropsBatchRegression.java:669)");
                for(BlockPos pos : List.of(east, up, west, north, twinPart)) check(byPos.containsKey(pos), label + ": no BreakEvent for the extra at " + pos);
                check(byPos.keySet().equals(Set.of(east, up, west, north, even, twinPart)), label + ": extras fired at " + byPos.keySet());
                for(Ev ev : byPos.values()) {
                    check(ev.state == pre.get(ev.pos), label + ": the BreakEvent at " + ev.pos + " carries " + ev.state + ", expected " + pre.get(ev.pos) + " (DropsBatchRegression.java:299)");
                    check(ev.preCanceled == (mode.equals("adventure") && cancel.test(ev.pos)), label + ": the BreakEvent at " + ev.pos + (ev.preCanceled ? " was" : " was not") + " pre-cancelled");
                    if(ev.canceled) cancelled++;
                    if(ev.preCanceled) preCancelled++;
                }
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                broken.put(o, mined);
                Set<BlockPos> hit = j.uncancelledExtras();
                List<Kept> kept = new ArrayList<>();
                for(Map.Entry<BlockPos, Kept> e : snapshot.entrySet()) {
                    if(hit.contains(e.getKey())) broken.put(e.getKey(), candidates.get(e.getKey()));
                    else kept.add(e.getValue());
                }
                boolean twinHit = hit.contains(twinPart);
                twin.fate(label, j, twinHit ? Fate.BODY : Fate.INTACT, twinPart, twinHit ? Boolean.TRUE : null);
                check(twinHit == mode.equals("plain"), label + ": the refinery part was " + (twinHit ? "" : "not ") + "harvested, expected only when nothing cancels it (DropsBatchRegression.java:678)");
                verifyArea(label, w, j, broken, kept, List.of(twin));
                runs++;
            }
            check(cancelled > 0 && preCancelled > 0, "coverage: cancelled extras " + cancelled + ", pre-cancelled " + preCancelled + " (DropsBatchRegression.java:1175-1176)");
            LOGGER.info("{} break_events: {} hammer digs; cancelled extras {}, of them pre-cancelled {}; the cobweb and the obsidian always skipped, the ancient debris always passed", TAG,
                    runs, cancelled, preCancelled);
        });
    }

    private static void enclose(World w, BlockState with) {
        for(BlockPos rel : w.cells) {
            if(rel.getX() == 0 || rel.getX() == w.sx - 1 || rel.getZ() == 0 || rel.getZ() == w.sz - 1 || rel.getY() == 0 || rel.getY() == w.sy - 1) w.set(rel, with);
        }
    }

    /**
     * DropsBatchRegression.java:688-757 (explosionAbility): the EXPLOSION ability (mese pickaxe, level 3, inside a barrier box) mined from the core, a
     * DUMMY and an EXTRA part of a refinery, from the press and from a centrifuge part, with a twin, a crate and an ore in the blast, both settings: the
     * preset keeps no harvest ability (restrictTo); no extra block goes through breakExtraBlock (one BreakEvent); the mined machine keeps only the one
     * body playerWillDestroy dropped at its core; the twin drops exactly one body at one of its parts while it stood; the crate and the ore their own
     * drops (one raw iron from the processor's plain pickaxe) while they stood; one cosmetic vanilla explosion of radius 0.1 that keeps blocks. Mining
     * an ore with the ability: a refinery in the blast drops one body through the processor at one of its parts, beside the crate's and the ore's.
     * The stub's allocator lists the blasted blocks (DropsBatchRegression.java:717); the real one casts rays (BlockAllocatorStandard.java:28-63), so the
     * refinery stands on a free layer with the ore and the crate under the mined part, and the twin touches the mined side. From the refinery's core
     * no ray leaves the refinery: a level-3 ray starts below 15 * 1.3 = 19.5 and every 0.3 step through it costs (12 + 0.3) * 0.3 + 0.225, while
     * reaching the twin takes at least six such steps (1.5 blocks); there the twin stays untouched, the one suite case this cannot reproduce.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_explosion_ability", timeoutTicks = 100)
    public static void explosion_ability(GameTestHelper helper) {
        run(helper, "explosion_ability", passed("explosion_ability"), (w, j, keep) -> {
            abilitySwitchesOn();
            enclose(w, Blocks.BARRIER.defaultBlockState());
            try {
                int fromMachine = 0, fromOre = 0, twinBodies = 0, shieldedTwins = 0;
                for(String kind : List.of("refinery", "press", "centrifuge")) {
                    boolean refinery = kind.equals("refinery");
                    BlockPos c = refinery ? new BlockPos(4, 2, 7) : new BlockPos(6, 1, 7);
                    BlockPos twinCore = refinery ? new BlockPos(7, 2, 7) : new BlockPos(7, 1, 7);
                    List<BlockPos> parts = switch(kind) {
                        case "refinery" -> List.of(BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(1, 0, -1));
                        case "press" -> List.of(BlockPos.ZERO, new BlockPos(0, 1, 0));
                        default -> List.of(new BlockPos(0, 2, 0));
                    };
                    for(BlockPos part : parts)
                    for(String h : List.of("NONE", "SILK"))
                    for(boolean keepContents : new boolean[] { true, false }) {
                        BlockPos main = c.offset(part);
                        BlockPos oreAt = refinery ? main.below() : c.offset(0, 0, -1), crateAt = oreAt.offset(-1, 0, 0);
                        boolean shielded = refinery && part.equals(BlockPos.ZERO);
                        keep.set(keepContents);
                        w.clear();
                        Machine s1 = w.machine(kind, c, 1111);
                        Machine s2 = w.machine(kind, twinCore, 2222);
                        if(refinery) check(DummyableBlock.isCore(w.state(main)) == part.equals(BlockPos.ZERO) && DummyableBlock.hasExtra(w.state(main)) == part.equals(new BlockPos(1, 0, -1)),
                                "fixture: the refinery part " + part.toShortString() + " is " + w.state(main) + ", expected the core, a DUMMY and an EXTRA (DropsBatchRegression.java:690)");
                        w.crate(crateAt, true, "BLAST", true);
                        w.ore(oreAt);
                        Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                        broken.put(crateAt, w.expect(crateAt, "NONE", 0, true, false));
                        broken.put(oreAt, List.of(Want.of(Items.RAW_IRON, 1, true)));
                        hold(w, j.player, tool(w, NtmItems.MESE_PICKAXE.get(), IToolAreaAbility.EXPLOSION, 3, HARVEST.get(h), 0), GameType.SURVIVAL, main);
                        String label = "EXPLOSION ability " + kind + " from " + part.toShortString() + " " + h + " keep " + keepContents;
                        j.reset();
                        List<Ev> events = mine(label, w, j, main, pos -> false);
                        check(events.size() == 1, label + ": BreakEvents " + events + ", expected none for extras: the explosion breaks no block through breakExtraBlock (DropsBatchRegression.java:722)");
                        check(j.blasts.size() == 1 && j.blasts.get(0).radius() == 0.1F && j.blasts.get(0).getBlockInteraction() == Explosion.BlockInteraction.KEEP,
                                label + ": vanilla explosions " + j.blasts.size() + ", expected one cosmetic explosion of radius 0.1 that keeps blocks (DropsBatchRegression.java:727-728)");
                        s1.fate(label, j, Fate.BODY, c, true);
                        boolean twinHit = !s2.standing();
                        check(twinHit != shielded, label + ": the blast " + (twinHit ? "reached" : "did not reach") + " the twin, expected " + (shielded
                                ? "it out of reach behind the mined refinery (BlockAllocatorStandard.java:45-63)" : "it in the blast (fixture: DropsBatchRegression.java:717 blasts both twin parts)"));
                        if(shielded) {
                            s2.fate(label, j, Fate.INTACT, null, null);
                            shieldedTwins++;
                        } else {
                            s2.fate(label, j, Fate.BODY, null, true);
                            twinBodies++;
                        }
                        verifyArea(label, w, j, broken, List.of(), List.of(s1, s2));
                        fromMachine++;
                    }
                }
                check(twinBodies == 20 && shieldedTwins == 4, "coverage: twin bodies " + twinBodies + ", twins out of reach " + shieldedTwins + ", expected 20 and 4");
                BlockPos c = new BlockPos(6, 1, 8);
                BlockPos oreAt = c.offset(0, 0, -2), crateAt = c.offset(1, 0, -2);
                for(String h : List.of("NONE", "SILK"))
                for(boolean keepContents : new boolean[] { true, false }) {
                    keep.set(keepContents);
                    w.clear();
                    Machine s1 = w.refinery(c, 1111);
                    w.crate(crateAt, false, "BLAST", true);
                    w.ore(oreAt);
                    Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                    broken.put(crateAt, w.expect(crateAt, "NONE", 0, true, false));
                    // The processor's pickaxe has no ability enchantments: one raw iron, whatever the preset (DropsBatchRegression.java:744)
                    broken.put(oreAt, List.of(Want.of(Items.RAW_IRON, 1, true)));
                    hold(w, j.player, tool(w, NtmItems.MESE_PICKAXE.get(), IToolAreaAbility.EXPLOSION, 3, HARVEST.get(h), 0), GameType.SURVIVAL, oreAt);
                    String label = "EXPLOSION ability from an ore " + h + " keep " + keepContents;
                    j.reset();
                    List<Ev> events = mine(label, w, j, oreAt, pos -> false);
                    check(events.size() == 1 && j.blasts.size() == 1, label + ": BreakEvents " + events + ", vanilla explosions " + j.blasts.size() + ", expected one each");
                    s1.fate(label, j, Fate.BODY, null, true);
                    verifyArea(label, w, j, broken, List.of(), List.of(s1));
                    fromOre++;
                }
                LOGGER.info("{} explosion_ability: {} EXPLOSION digs from a machine part (twin bodies {}, twins out of reach {}), {} from an ore beside a refinery", TAG, fromMachine,
                        twinBodies, shieldedTwins, fromOre);
            } finally {
                enclose(w, Blocks.AIR.defaultBlockState());
            }
        });
    }

    /**
     * DropsBatchRegression.java:1062-1092 (processorMixed) with :1006-1056 (blastExpect, blastOutcome): ExplosionVNT with BlockProcessorStandard over a
     * filled and an empty crate, a steel and a corroded barrel, an infested stone, an asbestos brick and an ore, every drop policy, both settings and
     * several orders: a passing roll emits the loot while the block stands and the removal spills only what onRemove owns (keep=false crate contents,
     * steel barrel slots); a failing roll emits nothing, a crate then drops itself from its removal and a barrel loses its body; the infested stone
     * spawns no silverfish (its loot with the plain pickaxe is empty); the asbestos brick ends as air; drops only at exploded blocks; a crate and a
     * barrel beside them stay.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_processor_mixed", timeoutTicks = 100)
    public static void processor_mixed(GameTestHelper helper) {
        run(helper, "processor_mixed", passed("processor_mixed"), (w, j, keep) -> {
            BlockPos o = new BlockPos(4, 2, 7);
            List<BlockPos> set = new ArrayList<>();
            for(int i = 0; i < 7; i++) set.add(o.offset(i, 0, 0));
            BlockPos keptCrate = o.offset(0, 0, 1), keptBarrel = o.offset(2, 0, 1);
            int runs = 0;
            for(boolean keepContents : new boolean[] { true, false })
            for(String roll : List.of("ALL", "NONE", "PASS", "FAIL", "FORTUNE"))
            for(int ordering = 0; ordering < 4; ordering++) {
                keep.set(keepContents);
                w.clear();
                w.crate(set.get(0), false, "FILLED", true);
                w.crate(set.get(1), true, "EMPTY", false);
                w.barrel(set.get(2), false, 4100);
                w.barrel(set.get(3), true, 130);
                w.set(set.get(4), Blocks.INFESTED_STONE.defaultBlockState());
                w.set(set.get(5), NtmBlocks.BRICK_ASBESTOS.get().defaultBlockState());
                w.ore(set.get(6));
                w.crate(keptCrate, false, "KEPT", true);
                w.barrel(keptBarrel, false, 99);
                List<Kept> kept = keep(w, List.of(keptCrate, keptBarrel));
                boolean pass = rollPasses(roll);
                int fortune = roll.equals("FORTUNE") ? 2 : 0;
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : set) {
                    BlockState s = w.state(pos);
                    List<Want> want;
                    if(s.getBlock() instanceof BarrelBlock) {
                        want = new ArrayList<>(w.expect(pos, "NONE", 0, true, false));
                        // DropsBatchRegression.java:1019-1021: onBlockExploded clears the barrel's drop flag, so a failed roll loses the body
                        if(!pass) want.remove(0);
                    } else if(s.getBlock() instanceof CrateBlock) {
                        want = w.expect(pos, "NONE", 0, pass, false);
                    } else if(s.is(Blocks.INFESTED_STONE)) {
                        want = List.of();
                    } else if(s.is(NtmBlocks.BRICK_ASBESTOS.get())) {
                        want = pass ? List.of(Want.of(NtmBlocks.BRICK_ASBESTOS.get(), 1, true)) : List.of();
                    } else {
                        want = pass ? oreWants("NONE", fortune, true) : List.of();
                    }
                    broken.put(pos, want);
                }
                List<BlockPos> order = switch(ordering) {
                    case 0 -> set;
                    case 1 -> reversed(set);
                    default -> shuffled(set, ordering * 7919L);
                };
                String label = "processor keep " + keepContents + " " + roll + " order " + order;
                j.reset();
                blastVnt(w, order, processor(roll), rollSize(roll));
                check(silverfish(w) == 0, label + ": the infested stone spawned a silverfish, expected none: its loot with the processor's pickaxe is empty (DropsBatchRegression.java:1088)");
                verifyArea(label, w, j, broken, kept, List.of());
                runs++;
            }
            LOGGER.info("{} processor_mixed: {} ExplosionVNT blasts over crates, barrels, an infested stone, an asbestos brick and an ore", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:1095-1129 (processorMultiblocks): ExplosionVNT over every part of one machine in several orders: one body at the first
     * processed part while it stands when the roll passes, none when it fails, all parts gone; and two adjacent refineries, three parts each, several
     * orders: one body each at its own first processed part.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_processor_multiblocks", timeoutTicks = 100)
    public static void processor_multiblocks(GameTestHelper helper) {
        run(helper, "processor_multiblocks", passed("processor_multiblocks"), (w, j, keep) -> {
            int runs = 0;
            for(String kind : List.of("refinery", "press", "centrifuge"))
            for(String roll : List.of("ALL", "PASS", "FAIL", "NONE"))
            for(int ordering = 0; ordering < 4; ordering++) {
                w.clear();
                BlockPos c = kind.equals("refinery") ? new BlockPos(7, 1, 7) : new BlockPos(7, 2, 7);
                Machine s1 = w.machine(kind, c, 1111);
                List<BlockPos> parts = new ArrayList<>(s1.parts.keySet());
                List<BlockPos> order = switch(ordering) {
                    case 0 -> parts;
                    case 1 -> reversed(parts);
                    default -> shuffled(parts, ordering * 104729L);
                };
                String label = "processor " + kind + " " + roll + " first " + order.get(0);
                j.reset();
                blastVnt(w, order, processor(roll), rollSize(roll));
                s1.fate(label, j, rollPasses(roll) ? Fate.BODY : Fate.NO_BODY, order.get(0), true);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(s1));
                runs++;
            }
            for(String roll : List.of("ALL", "PASS"))
            for(int ordering = 0; ordering < 6; ordering++) {
                w.clear();
                Machine a = w.refinery(new BlockPos(4, 1, 7), 1111);
                Machine b = w.refinery(new BlockPos(7, 1, 7), 2222);
                List<BlockPos> set = List.of(a.core, a.core.offset(1, 0, 1), a.core.offset(1, 0, 0), b.core.offset(-1, 0, 1), b.core.offset(0, 0, 1), b.core.offset(0, 8, 0));
                List<BlockPos> order = shuffled(set, 31L * ordering + 1);
                BlockPos firstA = order.stream().filter(a::contains).findFirst().orElseThrow(), firstB = order.stream().filter(b::contains).findFirst().orElseThrow();
                String label = "processor two refineries " + roll + " order " + order;
                j.reset();
                blastVnt(w, order, processor(roll), rollSize(roll));
                a.fate(label, j, Fate.BODY, firstA, true);
                b.fate(label, j, Fate.BODY, firstB, true);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(a, b));
                runs++;
            }
            LOGGER.info("{} processor_multiblocks: {} ExplosionVNT blasts over multiblocks", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:1132-1149 (vanillaExplosions): a vanilla explosion over every part of one machine drops exactly one body at the first
     * processed part in every order; an infested stone in a vanilla explosion still spawns its silverfish, drops nothing and ends as air.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_vanilla_explosions", timeoutTicks = 100)
    public static void vanilla_explosions(GameTestHelper helper) {
        run(helper, "vanilla_explosions", passed("vanilla_explosions"), (w, j, keep) -> {
            int runs = 0;
            for(String kind : List.of("refinery", "press", "centrifuge"))
            for(long seed = 1; seed <= 4; seed++) {
                w.clear();
                BlockPos c = kind.equals("refinery") ? new BlockPos(7, 1, 7) : new BlockPos(7, 2, 7);
                Machine s1 = w.machine(kind, c, 1111);
                String label = "vanilla explosion " + kind + " seed " + seed;
                j.reset();
                List<BlockPos> order = blowVanilla(w, new ArrayList<>(s1.parts.keySet()), seed);
                s1.fate(label + " first " + order.get(0), j, Fate.BODY, order.get(0), null);
                verifyArea(label, w, j, Map.of(), List.of(), List.of(s1));
                runs++;
            }
            w.clear();
            BlockPos o = new BlockPos(7, 2, 7);
            w.set(o, Blocks.INFESTED_STONE.defaultBlockState());
            j.reset();
            blowVanilla(w, List.of(o), 1);
            check(silverfish(w) == 1 && j.joins.isEmpty() && w.state(o).isAir(), "vanilla explosion over an infested stone: " + silverfish(w) + " silverfish, drops " + describeJoins(j.joins)
                    + ", block " + w.state(o) + "; expected one silverfish, no drop and air (DropsBatchRegression.java:1148)");
            LOGGER.info("{} vanilla_explosions: {} vanilla explosions over multiblocks, one body at the first processed part each; the infested stone spawned its silverfish", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:357-384 (isMinedStructureCases): ToolAbilityItem.isMinedStructure is true for any two parts of the same intact
     * structure and false for parts of another structure of the same block, of another multiblock, an ore, air, and coreless dummies; it changes
     * nothing.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_is_mined_structure", timeoutTicks = 100)
    public static void is_mined_structure(GameTestHelper helper) {
        run(helper, "is_mined_structure", passed("is_mined_structure"), (w, j, keep) -> {
            Machine s1 = w.refinery(new BlockPos(4, 1, 4), 1111);
            Machine s2 = w.refinery(new BlockPos(7, 1, 4), 2222);
            Machine other = w.press(new BlockPos(4, 1, 8), Direction.NORTH);
            BlockPos ore = new BlockPos(4, 1, 1), air = new BlockPos(12, 5, 12);
            w.ore(ore);
            DummyableBlock refinery = (DummyableBlock) NtmBlocks.MACHINE_REFINERY.get();
            BlockPos lone = new BlockPos(11, 1, 10), chained = new BlockPos(12, 1, 10);
            w.setQuiet(lone, refinery.createDummyState(Direction.EAST));
            w.setQuiet(chained, refinery.createDummyState(Direction.EAST));
            check(refinery.findCore(w.level, w.abs(lone)) == null && refinery.findCore(w.level, w.abs(chained)) == null, "fixture: the coreless dummies resolve a core");
            List<Kept> all = new ArrayList<>();
            for(BlockPos rel : w.cells) if(!w.state(rel).isAir()) all.add(Kept.of(w, rel));
            j.reset();
            int calls = 0;
            for(BlockPos a : s1.parts.keySet()) for(BlockPos b : s1.parts.keySet()) {
                check(ToolAbilityItem.isMinedStructure(w.level, w.abs(a), w.abs(b)), "isMinedStructure is false for two parts of one refinery: " + a + " / " + b);
                calls++;
            }
            for(BlockPos a : s1.parts.keySet()) for(Machine m : List.of(s2, other)) for(BlockPos b : m.parts.keySet()) {
                check(!ToolAbilityItem.isMinedStructure(w.level, w.abs(a), w.abs(b)) && !ToolAbilityItem.isMinedStructure(w.level, w.abs(b), w.abs(a)),
                        "isMinedStructure is true across structures: " + a + " / " + b + " (" + m.label() + ")");
                calls += 2;
            }
            for(BlockPos a : List.of(ore, air)) {
                check(!ToolAbilityItem.isMinedStructure(w.level, w.abs(a), w.abs(s1.core)) && !ToolAbilityItem.isMinedStructure(w.level, w.abs(s1.core), w.abs(a)), "isMinedStructure is true for " + a);
                calls += 2;
            }
            check(!ToolAbilityItem.isMinedStructure(w.level, w.abs(lone), w.abs(chained)) && !ToolAbilityItem.isMinedStructure(w.level, w.abs(chained), w.abs(lone))
                    && !ToolAbilityItem.isMinedStructure(w.level, w.abs(lone), w.abs(lone)), "isMinedStructure is true for coreless dummies");
            calls += 3;
            check(j.joins.isEmpty() && j.notified.isEmpty(), "isMinedStructure changed something: drops " + describeJoins(j.joins) + ", block changes " + j.notified.size() + " (DropsBatchRegression.java:383)");
            for(Kept k : all) k.verify("isMinedStructure", w);
            LOGGER.info("{} is_mined_structure: {} isMinedStructure calls on two refineries, a press, an ore, air and coreless dummies", TAG, calls);
        });
    }

    /**
     * DropsBatchRegression.java:767-823 (extraEffectiveness): a hammer or flat-hammer dig around an ore, in the plane the flat hammer reaches, with
     * another two ores (effective), white stained glass and glass (no tool needed, not pickaxe-mineable), persistent leaves (a shearable plant) and a
     * cobweb (needs another tool): as the original (canHarvestBlock || canShearBlock, ItemToolAbility.java:310-313, SILK passes :249-250) only the ores
     * are extras, SILK also takes the glass, the stained glass and the leaves, and the cobweb never; a skipped block gets no BreakEvent, no removal, no
     * drop and no wear. Shears are not ported (no NEO ability tool has them).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_extra_effectiveness", timeoutTicks = 100)
    public static void extra_effectiveness(GameTestHelper helper) {
        run(helper, "extra_effectiveness", passed("extra_effectiveness"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7);
            BlockPos east = o.offset(1, 0, 0), far = o.offset(-1, 0, -1), gas = o.offset(-1, 0, 0), glass = o.offset(0, 0, -1), plant = o.offset(0, 0, 1), needsTool = o.offset(1, 0, 1);
            int gatePassed = 0, gateSkipped = 0, runs = 0;
            for(IToolAreaAbility area : List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.HAMMER_FLAT))
            for(String h : List.of("NONE", "SILK", "LUCK", "SMELTER", "SHREDDER")) {
                w.clear();
                w.ore(o);
                w.ore(east);
                w.ore(far);
                w.set(gas, Blocks.WHITE_STAINED_GLASS.defaultBlockState());
                w.set(glass, Blocks.GLASS.defaultBlockState());
                w.set(plant, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                w.set(needsTool, Blocks.COBWEB.defaultBlockState());
                boolean silk = h.equals("SILK");
                int fortune = h.equals("LUCK") ? 3 : 0;
                Map<BlockPos, Boolean> reached = new LinkedHashMap<>();
                reached.put(east, true);
                reached.put(far, true);
                reached.put(gas, silk);
                reached.put(glass, silk);
                reached.put(plant, silk);
                reached.put(needsTool, false);
                Map<BlockPos, List<Want>> candidates = new LinkedHashMap<>();
                for(BlockPos pos : List.of(east, far)) candidates.put(pos, w.expect(pos, h, fortune, true, false));
                candidates.put(gas, List.of(Want.of(Items.WHITE_STAINED_GLASS, 1, true)));
                candidates.put(glass, List.of(Want.of(Items.GLASS, 1, true)));
                candidates.put(plant, List.of(Want.of(Items.OAK_LEAVES, 1, true)));
                Map<BlockPos, Kept> snapshot = new LinkedHashMap<>();
                for(BlockPos pos : reached.keySet()) snapshot.put(pos, Kept.of(w, pos));
                List<Want> mined = w.expect(o, h, fortune, !h.equals("NONE"), false);
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), area, 0, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                String label = "effectiveness " + area.getName() + " " + h;
                j.reset();
                mine(label, w, j, o, pos -> false);
                Set<BlockPos> fired = new HashSet<>();
                for(Ev ev : j.extras()) fired.add(ev.pos);
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                broken.put(o, mined);
                List<Kept> kept = new ArrayList<>();
                for(Map.Entry<BlockPos, Boolean> e : reached.entrySet()) {
                    BlockPos pos = e.getKey();
                    check(fired.contains(pos) == e.getValue(), label + ": " + snapshot.get(pos).state() + " at " + pos + (e.getValue() ? " is not an extra, expected it taken" : " is an extra, expected it skipped")
                            + " (DropsBatchRegression.java:806-818)");
                    boolean noTool = pos.equals(gas) || pos.equals(glass) || pos.equals(plant);
                    if(e.getValue()) {
                        broken.put(pos, candidates.get(pos));
                        if(noTool) gatePassed++;
                    } else {
                        kept.add(snapshot.get(pos));
                        if(noTool) gateSkipped++;
                    }
                }
                verifyArea(label, w, j, broken, kept, List.of());
                runs++;
            }
            check(gatePassed > 0 && gateSkipped > 0, "coverage: no-tool extras passed " + gatePassed + ", skipped " + gateSkipped + " (DropsBatchRegression.java:1181)");
            LOGGER.info("{} extra_effectiveness: {} digs; no-tool blocks taken under SILK {}, skipped otherwise {}", TAG, runs, gatePassed, gateSkipped);
        });
    }

    /**
     * DropsBatchRegression.java:832-868 (gateAroundMachine): a hammer dig from a refinery's front-west EXTRA, with an ore, white stained glass, glass
     * and leaves in the plane the hammer visits before the first other part of the structure: the ore is harvested, the no-tool blocks only under SILK;
     * the first part reached goes through the mined-structure branch (removed without loot, one wear) and its removal clears the rest, so no later
     * part is an extra; the machine drops its one body at the core.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_gate_around_machine", timeoutTicks = 100)
    public static void gate_around_machine(GameTestHelper helper) {
        run(helper, "gate_around_machine", passed("gate_around_machine"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos c = new BlockPos(8, 1, 7);
            BlockPos minedAt = c.offset(-1, 0, -1), ore = new BlockPos(6, 0, 5), gas = new BlockPos(6, 0, 6), glass = new BlockPos(6, 0, 7), plant = new BlockPos(6, 1, 5);
            int runs = 0;
            for(String h : List.of("NONE", "SILK", "SMELTER")) {
                w.clear();
                Machine s1 = w.refinery(c, 1111);
                check(DummyableBlock.hasExtra(w.state(minedAt)), "fixture: " + minedAt + " is not the refinery's EXTRA corner");
                w.ore(ore);
                w.set(gas, Blocks.WHITE_STAINED_GLASS.defaultBlockState());
                w.set(glass, Blocks.GLASS.defaultBlockState());
                w.set(plant, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                boolean silk = h.equals("SILK");
                Map<BlockPos, List<Want>> candidates = new LinkedHashMap<>();
                candidates.put(ore, w.expect(ore, h, 0, true, false));
                candidates.put(gas, List.of(Want.of(Items.WHITE_STAINED_GLASS, 1, true)));
                candidates.put(glass, List.of(Want.of(Items.GLASS, 1, true)));
                candidates.put(plant, List.of(Want.of(Items.OAK_LEAVES, 1, true)));
                Map<BlockPos, Kept> snapshot = new LinkedHashMap<>();
                for(BlockPos pos : candidates.keySet()) snapshot.put(pos, Kept.of(w, pos));
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.HAMMER, 0, HARVEST.get(h), 0), GameType.SURVIVAL, minedAt);
                String label = "effectiveness around a refinery " + h;
                j.reset();
                mine(label, w, j, minedAt, pos -> false);
                List<Ev> partEvents = new ArrayList<>();
                for(Ev ev : j.extras()) if(s1.contains(ev.pos)) partEvents.add(ev);
                check(partEvents.size() == 1 && !partEvents.get(0).canceled, label + ": structure extras " + partEvents + ", expected exactly the first part reached: its removal clears the rest (DropsBatchRegression.java:852-855)");
                Set<BlockPos> hit = j.uncancelledExtras();
                check(hit.contains(ore) && hit.contains(gas) == silk && hit.contains(glass) == silk && hit.contains(plant) == silk, label + ": extras taken " + hit + " (DropsBatchRegression.java:859-860)");
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                List<Kept> kept = new ArrayList<>();
                for(BlockPos pos : candidates.keySet()) {
                    if(hit.contains(pos)) broken.put(pos, candidates.get(pos));
                    else kept.add(snapshot.get(pos));
                }
                s1.fate(label, j, Fate.BODY, c, true);
                verifyArea(label, w, j, broken, kept, List.of(s1));
                runs++;
            }
            LOGGER.info("{} gate_around_machine: {} hammer digs from a refinery corner with no-tool blocks before its first part", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:874-904 (emptyHandExtras): breakExtraBlock with an empty main hand skips every extra (original ItemToolAbility.java:303-305):
     * no BreakEvent, no removal, no drop, no wear, even for a block that needs no tool and is pickaxe-mineable (an empty shulker box) and under SILK. The
     * control with the tool in hand takes the shulker box, and the stained glass only under SILK.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_empty_hand_extras", timeoutTicks = 100)
    public static void empty_hand_extras(GameTestHelper helper) {
        run(helper, "empty_hand_extras", passed("empty_hand_extras"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(7, 2, 7), free = o.offset(1, 0, 0), gas = o.offset(-1, 0, 0);
            int runs = 0;
            for(String h : List.of("NONE", "SILK", "SMELTER"))
            for(boolean empty : new boolean[] { true, false }) {
                w.clear();
                w.ore(o);
                w.box(free, null, 0);
                w.set(gas, Blocks.WHITE_STAINED_GLASS.defaultBlockState());
                ItemStack stack = hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.NONE, 0, HARVEST.get(h), 0), GameType.SURVIVAL, o);
                if(empty) j.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ToolAbilityItem item = (ToolAbilityItem) stack.getItem();
                boolean silk = h.equals("SILK");
                List<Kept> kept = keep(w, List.of(free, gas));
                String label = "extras with " + (empty ? "an empty hand " : "the tool in hand ") + h;
                j.reset();
                item.breakExtraBlock(w.level, w.abs(free), j.player, w.abs(o));
                item.breakExtraBlock(w.level, w.abs(gas), j.player, w.abs(o));
                if(empty) {
                    check(j.events.isEmpty() && j.joins.isEmpty(), label + ": BreakEvents " + j.events + ", drops " + describeJoins(j.joins) + ", expected none (DropsBatchRegression.java:893)");
                    for(Kept k : kept) k.verify(label, w);
                    check(stack.getDamageValue() == 0, label + ": the held-aside tool took wear");
                } else {
                    Set<BlockPos> fired = new HashSet<>();
                    for(Ev ev : j.events) fired.add(ev.pos);
                    int taken = silk ? 2 : 1;
                    check(fired.contains(free) && w.state(free).isAir(), label + ": the control did not take the shulker box (DropsBatchRegression.java:899)");
                    check(fired.contains(gas) == silk && w.state(gas).isAir() == silk, label + ": the control took the stained glass " + fired.contains(gas) + ", expected only under SILK (DropsBatchRegression.java:900)");
                    check(j.events.size() == taken && stack.getDamageValue() == taken, label + ": the control fired " + j.events.size() + " BreakEvents and wore the tool " + stack.getDamageValue()
                            + ", expected " + taken + " (DropsBatchRegression.java:902)");
                }
                runs++;
            }
            LOGGER.info("{} empty_hand_extras: {} direct breakExtraBlock pairs with an empty hand and with the tool", TAG, runs);
        });
    }

    /**
     * DropsBatchRegression.java:911-930 (veinSilkNonEffective): a vein under SILK from white stained glass, a block the pickaxe is not effective for:
     * SILK passes canHarvestBlock (ItemToolAbility.java:249-250), so the two connected stained-glass blocks are taken (two extras), each dropping
     * itself; glass and an ore beside it are not part of the vein and a stained-glass block out of reach stays. Repeated for the vein's shuffle.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_vein_silk_non_effective", timeoutTicks = 100)
    public static void vein_silk_non_effective(GameTestHelper helper) {
        run(helper, "vein_silk_non_effective", passed("vein_silk_non_effective"), (w, j, keep) -> {
            abilitySwitchesOn();
            BlockPos o = new BlockPos(4, 2, 7);
            BlockPos a = o.offset(1, 0, 0), b = o.offset(2, 1, 0), glass = o.offset(0, 0, 1), ore = o.offset(0, 0, -1), faraway = o.offset(8, 0, 0);
            for(int rep = 0; rep < 3; rep++) {
                w.clear();
                for(BlockPos pos : List.of(o, a, b, faraway)) w.set(pos, Blocks.WHITE_STAINED_GLASS.defaultBlockState());
                w.set(glass, Blocks.GLASS.defaultBlockState());
                w.ore(ore);
                List<Kept> kept = keep(w, List.of(glass, ore, faraway));
                Map<BlockPos, List<Want>> broken = new LinkedHashMap<>();
                for(BlockPos pos : List.of(o, a, b)) broken.put(pos, List.of(Want.of(Items.WHITE_STAINED_GLASS, 1, true)));
                hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.RECURSION, 0, IToolHarvestAbility.SILK, 0), GameType.SURVIVAL, o);
                String label = "vein SILK from stained glass rep " + rep;
                mineAll(label, w, j, o, broken, kept);
                check(j.extras().size() == 2, label + ": extras " + j.extras() + ", expected the two connected blocks (DropsBatchRegression.java:925)");
            }
            LOGGER.info("{} vein_silk_non_effective: three SILK veins over stained glass, the glass, the ore and the far block untouched", TAG);
        });
    }

    /**
     * DropsBatchRegression.java:941-973 (coreRemoval): three presses in a row, each core directly behind the previous core (or one lower, so the first
     * core has the second press's dummy behind it), facing north, south, east and west; removing the first press by survival mining (core or dummy),
     * creative mining or Level.removeBlock (core or dummy) removes exactly that press: a core never removes the block behind it (original
     * BlockDummyable.java:301-310, `if(i >= 12) { }`), a dummy still removes the core it points to, the core's removal still clears its dummies. Only
     * survival mining drops the body, at the core; the other presses keep their parts and block entities and drop nothing.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_core_removal", timeoutTicks = 100)
    public static void core_removal(GameTestHelper helper) {
        run(helper, "core_removal", passed("core_removal"), (w, j, keep) -> {
            BlockPos o = new BlockPos(7, 3, 7);
            int runs = 0;
            for(boolean dummyBehind : new boolean[] { false, true })
            for(Direction facing : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST))
            for(String removal : List.of("PLAYER_CORE", "CREATIVE_CORE", "PLAYER_DUMMY", "REMOVE_CORE", "REMOVE_DUMMY")) {
                w.clear();
                Machine p1 = w.press(o, facing);
                Direction back = w.state(o).getValue(DummyableBlock.FACING).getOpposite();
                check(back == facing.getOpposite(), "fixture: the press core faces " + back.getOpposite() + ", expected " + facing);
                BlockPos core2 = dummyBehind ? o.relative(back).below() : o.relative(back), core3 = core2.relative(back);
                Machine p2 = w.press(core2, facing), p3 = w.press(core3, facing);
                BlockState behind = w.state(o.relative(back));
                check(behind.is(p1.block) && DummyableBlock.isCore(behind) != dummyBehind, "fixture: the block behind the first core is " + behind + ", expected a " + (dummyBehind ? "dummy" : "core") + " of the press");
                BlockPos dummy = o.above();
                String label = "core removal " + (dummyBehind ? "dummy behind " : "core behind ") + facing + " " + removal;
                if(removal.startsWith("PLAYER") || removal.startsWith("CREATIVE")) {
                    BlockPos main = removal.equals("PLAYER_DUMMY") ? dummy : o;
                    hold(w, j.player, tool(w, NtmItems.SCHRABIDIUM_PICKAXE.get(), IToolAreaAbility.NONE, 0, IToolHarvestAbility.NONE, 0),
                            removal.startsWith("CREATIVE") ? GameType.CREATIVE : GameType.SURVIVAL, main);
                    j.reset();
                    mine(label, w, j, main, pos -> false);
                } else {
                    j.reset();
                    check(w.level.removeBlock(w.abs(removal.equals("REMOVE_CORE") ? o : dummy), false), label + ": removeBlock did not remove the part");
                }
                boolean body = removal.equals("PLAYER_CORE") || removal.equals("PLAYER_DUMMY");
                p1.fate(label, j, body ? Fate.BODY : Fate.NO_BODY, o, body ? Boolean.TRUE : null);
                p2.fate(label, j, Fate.INTACT, null, null);
                p3.fate(label, j, Fate.INTACT, null, null);
                for(Notified n : j.notified) check(p1.contains(n.pos()), label + ": a block outside the first press changed at " + n.pos() + " (DropsBatchRegression.java:965)");
                verifyArea(label, w, j, Map.of(), List.of(), List.of(p1, p2, p3));
                runs++;
            }
            LOGGER.info("{} core_removal: {} removals of the first of three presses, the other two untouched", TAG, runs);
        });
    }
}
