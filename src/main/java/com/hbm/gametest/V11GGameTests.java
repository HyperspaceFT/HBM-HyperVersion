package com.hbm.gametest;

import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blockentity.machine.FoundryOutletBlockEntity;
import com.hbm.blockentity.machine.FoundryTankBlockEntity;
import com.hbm.blockentity.machine.MachineCrucibleBlockEntity;
import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.blockentity.machine.MachineRadarBlockEntity;
import com.hbm.blockentity.machine.MachineRadarLargeBlockEntity;
import com.hbm.blockentity.machine.MachineStirlingBlockEntity;
import com.hbm.blockentity.machine.heater.HeaterFireboxBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.machine.FoundryOutletBlock;
import com.hbm.blocks.machine.MachineStirlingBlock;
import com.hbm.config.NtmConfig;
import com.hbm.entity.projectile.StrayCog;
import com.hbm.handler.ability.IBaseAbility;
import com.hbm.handler.ability.IToolAreaAbility;
import com.hbm.handler.ability.IToolHarvestAbility;
import com.hbm.handler.ability.ToolPreset;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.CentrifugeRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilConstructionRecipe;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilOutput;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.OverlayType;
import com.hbm.items.LargeGearItem;
import com.hbm.items.NtmItems;
import com.hbm.items.component.NtmDataComponents;
import com.hbm.items.tools.ToolAbilityItem;
import com.hbm.main.NtmEventHandler;
import com.hbm.main.NuclearTechMod;
import com.hbm.util.TagsUtil;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1G (migration/1.1/G.md, the "GameTest" bullets of sections 一, 二, 三, 七 and 八): the dead man's switch on death, the large
 * radar's range key, the centrifuge, crystallizer and mercury tool abilities with the area and harvest ability switches (GD-10), the steel and creative
 * stirling engines with the steel gear, and the settings tool on the crucible, the foundry blocks and the electrolyser.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175, cited per check as file:line: main/ModEventHandler.java, tileentity/machine/TileEntityMachineRadarLarge.java,
 * handler/ability/IToolHarvestAbility.java, IToolAreaAbility.java and AvailableAbilities.java, items/tool/ItemToolAbility.java,
 * inventory/recipes/CentrifugeRecipes.java and CrystallizerRecipes.java, tileentity/machine/TileEntityStirling.java, blocks/machine/MachineStirling.java,
 * items/machine/ItemGear.java, entity/projectile/EntityCog.java, inventory/recipes/anvil/AnvilRecipes.java, main/CraftingManager.java,
 * tileentity/IMetalCopiable.java, tileentity/machine/TileEntityCrucible.java, TileEntityFoundryBase.java, TileEntityFoundryOutlet.java and
 * TileEntityElectrolyser.java, items/tool/ItemSettingsTool.java. Where NEO deliberately differs (G.md: the deepslate redstone ore for mercury, the
 * electrolyser's FluidID key, the outlet's FILTERED block state) the expectation is NEO's and marked NEO.
 * <p>
 * Real classes and state: the registered blocks, items and block entities, the server's recipe manager, the common and server config values
 * (set and restored in finally, the restore asserted), real mining through ServerPlayerGameMode.destroyBlock by a survival FakePlayer, real
 * right-clicks through ServerPlayerGameMode.useItemOn, and the GameTest mock Player dying through Player.die (NeoForge posts LivingDeathEvent twice
 * for one death, RadiationMedicineGameTests.java:398-400). Not evidence: a real client (tooltip names, the ability GUI, the radar map, the stirling
 * and gear renders, the settings tool's chat lines), a dedicated server with real players, saved worlds, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11GGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11g]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- helpers

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static FakePlayer fakePlayer(GameTestHelper helper, String name) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    private static Player mockPlayer(GameTestHelper helper, Vec3 rel) {
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(rel);
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    /** Items lying in the box, summed by item. */
    private static Map<Item, Integer> drops(ServerLevel level, AABB box) {
        Map<Item, Integer> got = new LinkedHashMap<>();
        for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box)) got.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
        return got;
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    private static String describe(Map<Item, Integer> m) {
        List<String> out = new ArrayList<>();
        for(Map.Entry<Item, Integer> e : m.entrySet()) out.add(e.getValue() + "x" + id(e.getKey()));
        return out.toString();
    }

    /** The real server-side right-click on the top face: onItemUseFirst, then the block, then the item's useOn. */
    private static InteractionResult use(ServerLevel level, FakePlayer p, ItemStack stack, BlockPos abs) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
    }

    private static InteractionResult sneakUse(ServerLevel level, FakePlayer p, ItemStack stack, BlockPos abs) {
        p.setShiftKeyDown(true);
        try {
            return use(level, p, stack, abs);
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    // ---------------------------------------------------------------- 一. dead man's switch

    private static ItemStack armedSwitch(BlockPos target) {
        ItemStack s = new ItemStack(NtmItems.DETONATOR_DEADMAN.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt("x", target.getX());
        tag.putInt("y", target.getY());
        tag.putInt("z", target.getZ());
        tag.putString("lastUser", "v11g");
        TagsUtil.putCustomData(s, tag);
        return s;
    }

    private static List<ItemStack> deadmanDrops(GameTestHelper helper) {
        List<ItemStack> out = new ArrayList<>();
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2))) {
            if(e.getItem().is(NtmItems.DETONATOR_DEADMAN.get())) out.add(e.getItem());
        }
        return out;
    }

    /**
     * Player.die with a magic source, with keepInventory on for the death and restored after it. The GameTest mock Player is not a ServerPlayer: with
     * keepInventory off its death empties every slot (Inventory.dropAll) but no drop reaches the level (observed in this batch's first run), so the
     * handler's own slot changes could not be told apart. With keepInventory the inventory after the death is the handler's result.
     */
    private static void dieKeepingInventory(GameTestHelper helper, Player p) {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean previous = rule.get();
        try {
            rule.set(true, helper.getLevel().getServer());
            p.die(p.damageSources().magic());
        } finally {
            rule.set(previous, helper.getLevel().getServer());
        }
        check(rule.get() == previous, "keepInventory was not restored to " + previous);
    }

    /**
     * ModEventHandler.java:362-393 (LivingDeathEvent, EventPriority.LOWEST): for a dead player, every detonator_deadman slot with NBT (:373-375) reads x, y, z
     * (:377-379), explodes the IBomb there (:381-383) and empties the slot (:389). The bomb is the miner charge (power 4): it is gone and the dirt above it
     * is broken; the switch's slot is empty and the stick next to it stays. "Exploded once" (NeoForge posts LivingDeathEvent twice for one death): no
     * switch is left to fire again, and a fresh charge set at the same position is still there 20 ticks later (the drop half, ItemDrop.java:41-66, NEO
     * DangerousDropItem, acts after five ticks).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_deadman_bomb", timeoutTicks = 100)
    public static void deadman_bomb(GameTestHelper helper) {
        BlockPos bombRel = new BlockPos(8, 3, 8);
        helper.setBlock(bombRel.below(), Blocks.STONE);
        helper.setBlock(bombRel, NtmBlocks.DET_MINER.get());
        helper.setBlock(bombRel.above(), Blocks.DIRT);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    Player p = mockPlayer(helper, new Vec3(2.5, 1, 2.5));
                    p.getInventory().setItem(5, armedSwitch(helper.absolutePos(bombRel)));
                    p.getInventory().setItem(6, new ItemStack(Items.STICK));
                    dieKeepingInventory(helper, p);
                    check(helper.getBlockState(bombRel).isAir(), "the charge at the switch's position is " + helper.getBlockState(bombRel) + " after the death, expected it detonated (ModEventHandler.java:381-383)");
                    check(helper.getBlockState(bombRel.above()).isAir(), "the dirt above the charge survived, so nothing exploded (ModEventHandler.java:383)");
                    check(p.getInventory().getItem(5).isEmpty(), "the switch's slot holds " + p.getInventory().getItem(5) + " after the death, expected it emptied (ModEventHandler.java:389)");
                    check(p.getInventory().getItem(6).is(Items.STICK), "the stick next to the switch is gone: " + p.getInventory().getItem(6) + ", expected only the switch's slot emptied");
                    check(deadmanDrops(helper).isEmpty(), "a dead man's switch lies in the world after the death");
                    helper.setBlock(bombRel, NtmBlocks.DET_MINER.get());
                }))
                .thenExecuteAfter(20, guard(() -> {
                    check(helper.getBlockState(bombRel).is(NtmBlocks.DET_MINER.get()), "a fresh charge at the switch's position is " + helper.getBlockState(bombRel) + " 20 ticks after the death, expected it untouched: the switch exploded a second time");
                    check(deadmanDrops(helper).isEmpty(), "a dead man's switch lies in the world 20 ticks after the death");
                    discardItems(helper);
                    LOGGER.info("{} deadman_bomb: the charge detonated on death, the switch's slot was emptied, a fresh charge stayed for 20 ticks", TAG);
                }))
                .thenExecute(passed("deadman_bomb"))
                .thenSucceed();
    }

    /**
     * ModEventHandler.java:375-389: a switch whose position holds no IBomb still has its slot emptied (:389 is outside the instanceof check at :381) and
     * nothing explodes; a switch without NBT is left in its slot (:375). Checked through the handler alone and through Player.die.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_deadman_unset", timeoutTicks = 100)
    public static void deadman_not_bomb_and_unset(GameTestHelper helper) {
        BlockPos targetRel = new BlockPos(8, 2, 8);
        helper.setBlock(targetRel, Blocks.STONE);
        helper.setBlock(targetRel.above(), Blocks.DIRT);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    BlockPos target = helper.absolutePos(targetRel);
                    Player alive = mockPlayer(helper, new Vec3(2.5, 1, 2.5));
                    Player dying = mockPlayer(helper, new Vec3(2.5, 1, 2.5));
                    for(Player p : List.of(alive, dying)) {
                        p.getInventory().setItem(0, armedSwitch(target));
                        p.getInventory().setItem(1, new ItemStack(NtmItems.DETONATOR_DEADMAN.get()));
                    }
                    NtmEventHandler.onPlayerDeathLast(new LivingDeathEvent(alive, alive.damageSources().magic()));
                    dieKeepingInventory(helper, dying);
                    for(Player p : List.of(alive, dying)) {
                        String how = p == alive ? "the handler alone" : "Player.die";
                        check(p.getInventory().getItem(0).isEmpty(), how + ": the switch positioned at stone is still in its slot: " + p.getInventory().getItem(0) + " (ModEventHandler.java:389)");
                        ItemStack unset = p.getInventory().getItem(1);
                        check(unset.is(NtmItems.DETONATOR_DEADMAN.get()) && !TagsUtil.hasCustomData(unset), how + ": the switch without a position is " + unset + ", expected it left in its slot (ModEventHandler.java:375)");
                    }
                    check(helper.getBlockState(targetRel).is(Blocks.STONE) && helper.getBlockState(targetRel.above()).is(Blocks.DIRT), "the stone target or the dirt above changed: nothing should explode (ModEventHandler.java:381)");
                    discardItems(helper);
                    LOGGER.info("{} deadman_not_bomb_and_unset: the switch aimed at stone was cleared without an explosion, the unset switch stayed in its slot", TAG);
                }))
                .thenExecute(passed("deadman_not_bomb_and_unset"))
                .thenSucceed();
    }

    /** ModEventHandler.java:369 scans the whole inventory; NEO's offhand slot, which 1.7.10 lacks, is part of it (G.md section 一). */
    @GameTest(template = TEMPLATE, batch = "hbm11g_deadman_offhand", timeoutTicks = 100)
    public static void deadman_offhand(GameTestHelper helper) {
        BlockPos bombRel = new BlockPos(8, 3, 8);
        helper.setBlock(bombRel.below(), Blocks.STONE);
        helper.setBlock(bombRel, NtmBlocks.DET_MINER.get());
        helper.setBlock(bombRel.above(), Blocks.DIRT);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    Player p = mockPlayer(helper, new Vec3(2.5, 1, 2.5));
                    p.setItemSlot(EquipmentSlot.OFFHAND, armedSwitch(helper.absolutePos(bombRel)));
                    p.getInventory().setItem(0, new ItemStack(Items.STICK));
                    dieKeepingInventory(helper, p);
                    check(p.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(), "the offhand still holds " + p.getItemBySlot(EquipmentSlot.OFFHAND) + " after the death");
                    check(p.getInventory().getItem(0).is(Items.STICK), "the stick in slot 0 is gone, so the inventory was not kept");
                    check(helper.getBlockState(bombRel).isAir() && helper.getBlockState(bombRel.above()).isAir(), "the charge or the dirt above it survived the death with the switch in the offhand");
                    discardItems(helper);
                    LOGGER.info("{} deadman_offhand: the offhand switch detonated the charge and was cleared", TAG);
                }))
                .thenExecute(passed("deadman_offhand"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 二. large radar range

    /**
     * TileEntityMachineRadarLarge.java:15 radarLargeRange = 3_000, :24,:29 I:radarLargeRange, :33-35 getRange returns it; the small radar keeps its own
     * 1,000 (TileEntityMachineRadarNT.java:96). Set and restore as Goal31AGameTests.java:1249-1263.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_radar_range", timeoutTicks = 100)
    public static void radar_large_range(GameTestHelper helper) {
        guard(() -> {
            SmokeTestSupport.place(helper, (DummyableBlock) NtmBlocks.MACHINE_RADAR_LARGE.get(), new BlockPos(9, 1, 9), Direction.NORTH);
            MachineRadarLargeBlockEntity large = SmokeTestSupport.blockEntity(helper, new BlockPos(9, 1, 9), MachineRadarLargeBlockEntity.class);
            helper.setBlock(new BlockPos(1, 1, 1), NtmBlocks.MACHINE_RADAR.get());
            MachineRadarBlockEntity small = SmokeTestSupport.blockEntity(helper, new BlockPos(1, 1, 1), MachineRadarBlockEntity.class);
            ModConfigSpec.IntValue key = NtmConfig.SERVER.RADAR_LARGE_RANGE;

            check(key.getDefault() == 3000, "radarLargeRange defaults to " + key.getDefault() + ", expected 3000 (TileEntityMachineRadarLarge.java:15)");
            int previous = key.get();
            check(previous == 3000, "radarLargeRange is " + previous + " in the test config, expected the default 3000");
            check(large.getRange() == 3000 && small.getRange() == 1000, "ranges at the default: large " + large.getRange() + ", small " + small.getRange() + ", expected 3000 and 1000");
            try {
                for(int value : new int[] { 4500, 1 }) {
                    key.set(value);
                    check(large.getRange() == value, "the large radar's range is " + large.getRange() + " with radarLargeRange " + value + " (TileEntityMachineRadarLarge.java:33-35)");
                    check(small.getRange() == 1000, "the small radar's range is " + small.getRange() + " with radarLargeRange " + value + ", expected 1000");
                }
            } finally {
                key.set(previous);
            }
            check(key.get() == previous && large.getRange() == previous, "the config was not restored: radarLargeRange " + key.get() + ", large range " + large.getRange());
            LOGGER.info("{} radar_large_range: default 3000, the large radar follows radarLargeRange (4500, 1), the small radar stays 1000; restored", TAG);
        }).run();
        passed("radar_large_range").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 三. tool abilities

    private static ItemStack configured(Item tool, IToolAreaAbility area, int areaLevel, IToolHarvestAbility harvest) {
        ItemStack s = new ItemStack(tool);
        ((ToolAbilityItem) tool).setConfiguration(s, new ToolAbilityItem.Configuration(new ArrayList<>(List.of(new ToolPreset(), new ToolPreset(area, areaLevel, harvest, 0))), 1));
        return s;
    }

    /** Mines rel with the tool through ServerPlayerGameMode.destroyBlock and returns the items lying around it, then clears them. */
    private static Map<Item, Integer> mine(GameTestHelper helper, ItemStack tool, BlockPos rel, BlockState state) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(rel, state);
        FakePlayer p = fakePlayer(helper, "v11g-miner");
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        BlockPos abs = helper.absolutePos(rel);
        p.gameMode.destroyBlock(abs);
        check(level.getBlockState(abs).isAir(), "mining " + state + " left " + level.getBlockState(abs));
        Map<Item, Integer> got = drops(level, new AABB(abs).inflate(2));
        discardItems(helper);
        return got;
    }

    private static void checkOnlyDrops(Map<Item, Integer> got, String what, Object... pairs) {
        Map<Item, Integer> want = new LinkedHashMap<>();
        for(int i = 0; i < pairs.length; i += 2) want.merge((Item) pairs[i], (int) pairs[i + 1], Integer::sum);
        check(got.equals(want), what + " dropped " + describe(got) + ", expected " + describe(want));
    }

    private static int mercury(Map<Item, Integer> got, String what) {
        check(got.size() == 1 && got.containsKey(NtmItems.NUGGET_MERCURY.get()), what + " dropped " + describe(got) + ", expected mercury only (IToolHarvestAbility.java:321-328, no original drop)");
        return got.get(NtmItems.NUGGET_MERCURY.get());
    }

    /**
     * IToolHarvestAbility.java:243-255 CENTRIFUGE: CentrifugeRecipes.getOutput(block) not null -> no own drop, every product (CentrifugeRecipes.java:63-67
     * iron ore: 3 x powder_iron 1 and 1 gravel); :282-290 CRYSTALLIZER: the peroxide row's output (CrystallizerRecipes.java:61 iron ore -> crystal_iron);
     * :312-328 MERCURY: redstone ore (lit too, :312-314) nextInt(5) + 4, redstone block nextInt(7) + 8 ingot_mercury (NEO nugget_mercury, ModItems.java:2256),
     * no own drop; NEO also takes the deepslate redstone ore (G.md section 三). A block without a row is harvested normally (:36-46 harvestBlock(false)):
     * stone drops cobblestone. Tools: chlorophyte pickaxe (centrifuge, mercury), mese pickaxe (crystallizer), mined by a FakePlayer.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_ability_products", timeoutTicks = 200)
    public static void tool_ability_products(GameTestHelper helper) {
        guard(() -> {
            for(ModConfigSpec.BooleanValue v : List.of(NtmConfig.COMMON.ABILITY_CENTRIFUGE, NtmConfig.COMMON.ABILITY_CRYSTALLIZER, NtmConfig.COMMON.ABILITY_MERCURY)) {
                check(v.get(), "a harvest ability switch is off in the test config");
            }
            Item chloro = NtmItems.CHLOROPHYTE_PICKAXE.get(), mese = NtmItems.MESE_PICKAXE.get();
            BlockPos rel = new BlockPos(8, 2, 8);

            checkOnlyDrops(mine(helper, configured(chloro, IToolAreaAbility.NONE, 0, IToolHarvestAbility.CENTRIFUGE), rel, Blocks.IRON_ORE.defaultBlockState()),
                    "centrifuge on iron ore", NtmItems.POWDER_IRON.get(), 3, Items.GRAVEL, 1);
            checkOnlyDrops(mine(helper, configured(mese, IToolAreaAbility.NONE, 0, IToolHarvestAbility.CRYSTALLIZER), rel, Blocks.IRON_ORE.defaultBlockState()),
                    "crystallizer on iron ore", NtmItems.CRYSTAL_IRON.get(), 1);

            Set<Integer> oreCounts = new TreeSet<>(), blockCounts = new TreeSet<>();
            List<BlockState> ores = List.of(Blocks.REDSTONE_ORE.defaultBlockState(), Blocks.REDSTONE_ORE.defaultBlockState().setValue(RedStoneOreBlock.LIT, true),
                    Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState());
            for(BlockState ore : ores) {
                for(int i = 0; i < 10; i++) {
                    int n = mercury(mine(helper, configured(chloro, IToolAreaAbility.NONE, 0, IToolHarvestAbility.MERCURY), rel, ore), "mercury on " + ore);
                    check(n >= 4 && n <= 8, "mercury on " + ore + " gave " + n + " nuggets, expected 4 to 8 (IToolHarvestAbility.java:319-320 nextInt(5) + 4)");
                    oreCounts.add(n);
                }
            }
            for(int i = 0; i < 15; i++) {
                int n = mercury(mine(helper, configured(chloro, IToolAreaAbility.NONE, 0, IToolHarvestAbility.MERCURY), rel, Blocks.REDSTONE_BLOCK.defaultBlockState()), "mercury on a redstone block");
                check(n >= 8 && n <= 14, "mercury on a redstone block gave " + n + " nuggets, expected 8 to 14 (IToolHarvestAbility.java:321-322 nextInt(7) + 8)");
                blockCounts.add(n);
            }
            check(oreCounts.size() > 1 && blockCounts.size() > 1, "the mercury counts never varied: ore " + oreCounts + ", block " + blockCounts + " (a random count is expected)");

            // no row: the original drop, not an empty one (CentrifugeRecipes.getOutput gives an empty array for no row in NEO)
            ItemStack stone = new ItemStack(Blocks.STONE);
            check(CentrifugeRecipes.getOutput(stone).length == 0 && CrystallizerRecipes.getOutput(stone, Fluids.PEROXIDE) == null, "stone has a centrifuge or crystallizer row; the no-row check needs another block");
            Object[][] noRow = { { chloro, IToolHarvestAbility.CENTRIFUGE }, { mese, IToolHarvestAbility.CRYSTALLIZER }, { chloro, IToolHarvestAbility.MERCURY } };
            for(Object[] r : noRow) {
                IToolHarvestAbility a = (IToolHarvestAbility) r[1];
                checkOnlyDrops(mine(helper, configured((Item) r[0], IToolAreaAbility.NONE, 0, a), rel, Blocks.STONE.defaultBlockState()), a.getName() + " on stone (no row, IToolHarvestAbility.java:36-46)",
                        Items.COBBLESTONE, 1);
            }
            LOGGER.info("{} tool_ability_products: centrifuge 3 powder_iron + gravel, crystallizer crystal_iron, mercury ore {} block {}; stone drops cobblestone with all three", TAG, oreCounts, blockCounts);
        }).run();
        passed("tool_ability_products").run();
        helper.succeed();
    }

    /**
     * IToolHarvestAbility.java:36-41 harvestBlock(true): the block is set to air and the held stack takes damageItem(1). The chlorophyte and mese
     * pickaxes have no durability, so each ability is run here through its onHarvestBlock with a diamond pickaxe in hand.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_ability_wear", timeoutTicks = 100)
    public static void tool_ability_wear(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(8, 2, 8);
            BlockPos abs = helper.absolutePos(rel);
            Object[][] cases = { { IToolHarvestAbility.CENTRIFUGE, Blocks.IRON_ORE, NtmItems.POWDER_IRON.get() }, { IToolHarvestAbility.CRYSTALLIZER, Blocks.IRON_ORE, NtmItems.CRYSTAL_IRON.get() },
                    { IToolHarvestAbility.MERCURY, Blocks.REDSTONE_ORE, NtmItems.NUGGET_MERCURY.get() } };
            for(Object[] c : cases) {
                IToolHarvestAbility a = (IToolHarvestAbility) c[0];
                helper.setBlock(rel, (Block) c[1]);
                FakePlayer p = fakePlayer(helper, "v11g-wear");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                a.onHarvestBlock(level, abs, p, abs);
                check(level.getBlockState(abs).isAir(), a.getName() + " left " + level.getBlockState(abs));
                check(p.getMainHandItem().getDamageValue() == 1, a.getName() + " wore the pickaxe by " + p.getMainHandItem().getDamageValue() + ", expected 1 (IToolHarvestAbility.java:41)");
                Map<Item, Integer> got = drops(level, new AABB(abs).inflate(2));
                check(got.getOrDefault((Item) c[2], 0) > 0, a.getName() + " dropped " + describe(got) + ", expected " + id((Item) c[2]));
                discardItems(helper);
            }
            LOGGER.info("{} tool_ability_wear: centrifuge, crystallizer and mercury each wear the tool by 1", TAG);
        }).run();
        passed("tool_ability_wear").run();
        helper.succeed();
    }

    /**
     * ItemToolAbility.java:198-200 dropX/Y/Z = the block the player mined; IToolHarvestAbility.java:289 spawns the converted product there, so an area dig
     * does not scatter it. Mese pickaxe, hammer level 0 (range 1, IToolAreaAbility.java HAMMER, a 3x3x3 cube) with the crystallizer on 27 iron ores:
     * 27 crystal_iron, every one inside the mined block, no raw iron.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_ability_refpos", timeoutTicks = 100)
    public static void tool_ability_area_refpos(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(NtmConfig.COMMON.ABILITY_HAMMER.get() && NtmConfig.COMMON.ABILITY_CRYSTALLIZER.get(), "the hammer or crystallizer switch is off in the test config");
            BlockPos center = new BlockPos(8, 3, 8);
            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, y, z), Blocks.IRON_ORE);
            FakePlayer p = fakePlayer(helper, "v11g-hammer");
            p.setItemInHand(InteractionHand.MAIN_HAND, configured(NtmItems.MESE_PICKAXE.get(), IToolAreaAbility.HAMMER, 0, IToolHarvestAbility.CRYSTALLIZER));
            BlockPos abs = helper.absolutePos(center);
            p.gameMode.destroyBlock(abs);
            int left = 0;
            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) if(!helper.getBlockState(center.offset(x, y, z)).isAir()) left++;
            check(left == 0, left + " of the 27 iron ores are left after the hammer dig");
            Map<Item, Integer> all = drops(level, helper.getBounds().inflate(2));
            checkOnlyDrops(all, "the hammer dig with the crystallizer", NtmItems.CRYSTAL_IRON.get(), 27);
            AABB mined = new AABB(abs).inflate(0.01);
            int outside = 0;
            for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2))) {
                if(e.getItem().is(NtmItems.CRYSTAL_IRON.get()) && !mined.contains(e.position())) outside += e.getItem().getCount();
            }
            check(outside == 0, outside + " crystal_iron lie outside the mined block, expected all at the mined block (ItemToolAbility.java:198-200, IToolHarvestAbility.java:289)");
            discardItems(helper);
            LOGGER.info("{} tool_ability_area_refpos: 27 iron ores, 27 crystal_iron, all at the mined block", TAG);
        }).run();
        passed("tool_ability_area_refpos").run();
        helper.succeed();
    }

    private static int goldLines(ToolAbilityItem tool) {
        List<Component> tooltip = new ArrayList<>();
        tool.appendHoverText(new ItemStack(tool), Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        int gold = 0;
        for(Component c : tooltip) if(TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(c.getStyle().getColor())) gold++;
        return gold;
    }

    private static boolean offered(ToolAbilityItem tool, IBaseAbility ability) {
        for(ToolPreset preset : tool.getConfiguration(new ItemStack(tool)).presets) if(preset.areaAbility == ability || preset.harvestAbility == ability) return true;
        return false;
    }

    /**
     * AvailableAbilities.java:33-35: an ability whose isAllowed is false never enters the tool's table, so no reader sees it: not offered as a default
     * preset, not listed in the tooltip (one gold line per ability), a saved preset reads back as NONE (restrictTo through maxLevel), and mining uses the
     * plain drop. Switches: IToolHarvestAbility.java:228 abilityCentrifuge, :267 abilityCrystallizer, :302 abilityMercury.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_harvest_switches", timeoutTicks = 200)
    public static void tool_harvest_switches(GameTestHelper helper) {
        record Switch(IToolHarvestAbility ability, ModConfigSpec.BooleanValue value, Item tool, Block block, Item on, Item off) { }
        List<Switch> switches = List.of(
                new Switch(IToolHarvestAbility.CENTRIFUGE, NtmConfig.COMMON.ABILITY_CENTRIFUGE, NtmItems.CHLOROPHYTE_PICKAXE.get(), Blocks.IRON_ORE, NtmItems.POWDER_IRON.get(), Items.RAW_IRON),
                new Switch(IToolHarvestAbility.MERCURY, NtmConfig.COMMON.ABILITY_MERCURY, NtmItems.CHLOROPHYTE_PICKAXE.get(), Blocks.REDSTONE_ORE, NtmItems.NUGGET_MERCURY.get(), Items.REDSTONE),
                new Switch(IToolHarvestAbility.CRYSTALLIZER, NtmConfig.COMMON.ABILITY_CRYSTALLIZER, NtmItems.MESE_PICKAXE.get(), Blocks.IRON_ORE, NtmItems.CRYSTAL_IRON.get(), Items.RAW_IRON));
        guard(() -> {
            BlockPos rel = new BlockPos(8, 2, 8);
            for(Switch s : switches) {
                ToolAbilityItem tool = (ToolAbilityItem) s.tool();
                String name = s.ability().getName();
                check(s.value().get(), name + " is switched off in the test config");
                boolean previous = s.value().get();
                int[] lines = new int[2];
                try {
                    for(boolean on : new boolean[] { true, false }) {
                        s.value().set(on);
                        check(s.ability().isAllowed() == on, name + ".isAllowed() is " + s.ability().isAllowed() + " with the switch " + on);
                        check(offered(tool, s.ability()) == on, name + " offered as a default preset " + offered(tool, s.ability()) + " with the switch " + on + " (AvailableAbilities.java:33-35)");
                        lines[on ? 0 : 1] = goldLines(tool);
                        ItemStack saved = configured(s.tool(), IToolAreaAbility.NONE, 0, s.ability());
                        IToolHarvestAbility read = tool.getConfiguration(saved).getActivePreset().harvestAbility;
                        check(on ? read == s.ability() : read == IToolHarvestAbility.NONE, "a saved " + name + " preset reads back as " + read.getName() + " with the switch " + on);
                        Map<Item, Integer> got = mine(helper, configured(s.tool(), IToolAreaAbility.NONE, 0, s.ability()), rel, s.block().defaultBlockState());
                        check((got.getOrDefault(s.on(), 0) > 0) == on && (got.getOrDefault(s.off(), 0) > 0) == !on,
                                "mining " + s.block() + " with a saved " + name + " preset and the switch " + on + " dropped " + describe(got));
                    }
                    check(lines[1] == lines[0] - 1, name + ": the tooltip lists " + lines[0] + " tool abilities with the switch on and " + lines[1] + " with it off, expected one fewer");
                } finally {
                    s.value().set(previous);
                }
                check(s.value().get() == previous && s.ability().isAllowed(), name + " was not restored");
                LOGGER.info("{} tool_harvest_switches: {} on {} -> off: tooltip {} -> {} lines, no preset, saved preset NONE, plain drop", TAG, name, id(s.tool()), lines[0], lines[1]);
            }
        }).run();
        passed("tool_harvest_switches").run();
        helper.succeed();
    }

    /**
     * GD-10, AvailableAbilities.java:33-35 for the area abilities: IToolAreaAbility.java:65-66 abilityVein (RECURSION), :200-201 and :247-248 abilityHammer
     * (HAMMER and HAMMER_FLAT, one key: two tooltip lines), :345-346 abilityExplosion, all on the mese pickaxe. With the hammer switch off a saved
     * hammer preset reads back as NONE, so a dig takes only the mined block.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_area_switches", timeoutTicks = 200)
    public static void tool_area_switches(GameTestHelper helper) {
        record Switch(String key, ModConfigSpec.BooleanValue value, List<IToolAreaAbility> abilities) { }
        List<Switch> switches = List.of(
                new Switch("abilityVein", NtmConfig.COMMON.ABILITY_VEIN, List.of(IToolAreaAbility.RECURSION)),
                new Switch("hammerAbility", NtmConfig.COMMON.ABILITY_HAMMER, List.of(IToolAreaAbility.HAMMER, IToolAreaAbility.HAMMER_FLAT)),
                new Switch("abilityExplosion", NtmConfig.COMMON.ABILITY_EXPLOSION, List.of(IToolAreaAbility.EXPLOSION)));
        guard(() -> {
            ToolAbilityItem mese = (ToolAbilityItem) NtmItems.MESE_PICKAXE.get();
            BlockPos center = new BlockPos(8, 3, 8);
            for(Switch s : switches) {
                check(s.value().get(), s.key() + " is switched off in the test config");
                boolean previous = s.value().get();
                int[] lines = new int[2];
                try {
                    for(boolean on : new boolean[] { true, false }) {
                        s.value().set(on);
                        for(IToolAreaAbility a : s.abilities()) {
                            check(a.isAllowed() == on, a.getName() + ".isAllowed() is " + a.isAllowed() + " with " + s.key() + " " + on);
                            check(offered(mese, a) == on, a.getName() + " offered as a default preset " + offered(mese, a) + " with " + s.key() + " " + on + " (AvailableAbilities.java:33-35)");
                            IToolAreaAbility read = mese.getConfiguration(configured(mese, a, 0, IToolHarvestAbility.NONE)).getActivePreset().areaAbility;
                            check(on ? read == a : read == IToolAreaAbility.NONE, "a saved " + a.getName() + " preset reads back as " + read.getName() + " with " + s.key() + " " + on);
                        }
                        lines[on ? 0 : 1] = goldLines(mese);
                        if(s.abilities().contains(IToolAreaAbility.HAMMER)) {
                            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, y, z), Blocks.STONE);
                            FakePlayer p = fakePlayer(helper, "v11g-area");
                            p.setItemInHand(InteractionHand.MAIN_HAND, configured(mese, IToolAreaAbility.HAMMER, 0, IToolHarvestAbility.NONE));
                            p.gameMode.destroyBlock(helper.absolutePos(center));
                            int left = 0;
                            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) if(!helper.getBlockState(center.offset(x, y, z)).isAir()) left++;
                            check(left == (on ? 0 : 26), "a saved hammer preset with " + s.key() + " " + on + " left " + left + " of 27 stone, expected " + (on ? 0 : 26));
                            for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) for(int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, y, z), Blocks.AIR);
                            discardItems(helper);
                        }
                    }
                    int k = s.abilities().size();
                    check(lines[1] == lines[0] - k, s.key() + ": the tooltip lists " + lines[0] + " tool abilities on and " + lines[1] + " off, expected " + k + " fewer");
                } finally {
                    s.value().set(previous);
                }
                check(s.value().get() == previous, s.key() + " was not restored");
                for(IToolAreaAbility a : s.abilities()) check(a.isAllowed(), a.getName() + " is not allowed after the restore");
                LOGGER.info("{} tool_area_switches: {} off removes {} tooltip lines ({} -> {}), the default presets and saved presets", TAG, s.key(), s.abilities().size(), lines[0], lines[1]);
            }
        }).run();
        passed("tool_area_switches").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 七. stirling variants and the steel gear

    private static <T extends BlockEntity> T placeMultiblock(GameTestHelper helper, Block block, BlockPos core, Class<T> type) {
        SmokeTestSupport.place(helper, (DummyableBlock) block, core, Direction.NORTH);
        return SmokeTestSupport.blockEntity(helper, core, type);
    }

    /**
     * ModBlocks.java:1765-1767: three MachineStirling blocks sharing TileEntityStirling; TileEntityStirling.java:139-149 decides the variant by block:
     * gear meta 0 / 1 / 2, maxHeat 300 / 1500 / 1500, creative only for machine_stirling_creative. Each block builds the core block entity (the
     * block_entity_round_trip test skips unknown blocks, so this is checked here).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_stirling_blocks", timeoutTicks = 100)
    public static void stirling_block_entities(GameTestHelper helper) {
        guard(() -> {
            Object[][] rows = { { NtmBlocks.MACHINE_STIRLING.get(), MachineStirlingBlock.Variant.NORMAL, 300, 0, new BlockPos(3, 1, 3) },
                    { NtmBlocks.MACHINE_STIRLING_STEEL.get(), MachineStirlingBlock.Variant.STEEL, 1500, 1, new BlockPos(8, 1, 8) },
                    { NtmBlocks.MACHINE_STIRLING_CREATIVE.get(), MachineStirlingBlock.Variant.CREATIVE, 1500, 2, new BlockPos(13, 1, 13) } };
            for(Object[] r : rows) {
                Block block = (Block) r[0];
                String name = BuiltInRegistries.BLOCK.getKey(block).toString();
                check(NtmBlockEntityTypes.MACHINE_STIRLING.get().isValid(block.defaultBlockState()), "the machine_stirling block entity type rejects " + name);
                MachineStirlingBlockEntity be = placeMultiblock(helper, block, (BlockPos) r[4], MachineStirlingBlockEntity.class);
                check(be.getClass() == MachineStirlingBlockEntity.class, name + ": core block entity " + be.getClass().getSimpleName());
                ResourceLocation type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
                check(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, "machine_stirling").equals(type), name + ": core block entity type " + type);
                MachineStirlingBlock.Variant v = (MachineStirlingBlock.Variant) r[1];
                check(be.getVariant() == v && be.maxHeat() == (int) r[2] && v.gearMeta == (int) r[3] && v.isCreative() == (v == MachineStirlingBlock.Variant.CREATIVE),
                        name + ": variant " + be.getVariant() + ", maxHeat " + be.maxHeat() + ", gear meta " + be.getVariant().gearMeta + "; expected " + v + ", " + r[2] + ", " + r[3] + " (TileEntityStirling.java:139-149)");
                check(be.hasCog, name + " placed from the plain item has no cog");
            }
            LOGGER.info("{} stirling_block_entities: normal / steel / creative build MachineStirlingBlockEntity with maxHeat 300 / 1500 / 1500, gear meta 0 / 1 / 2", TAG);
        }).run();
        passed("stirling_block_entities").run();
        helper.succeed();
    }

    /**
     * TileEntityStirling.java:76 powerBuffer = heat * efficiency 0.5; :81 overspeed only while heat > maxHeat() (1500 for the steel engine, :143-145);
     * :90 the cog breaks once overspeed passes 300 (:42); :96 the flying cog carries getGeatMeta() = 1; :119 without a cog powerBuffer drops by one.
     * A firebox with 15,000 TU gives exactly 1,500 TU a tick (10 %), 16,000 TU gives 1,600.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_stirling_steel", timeoutTicks = 100)
    public static void stirling_steel_overspeed(GameTestHelper helper) {
        HeaterFireboxBlockEntity firebox = placeMultiblock(helper, NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
        MachineStirlingBlockEntity stirling = placeMultiblock(helper, NtmBlocks.MACHINE_STIRLING_STEEL.get(), new BlockPos(8, 2, 8), MachineStirlingBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    for(int i = 1; i <= 400; i++) {
                        firebox.heatEnergy = 15_000;
                        stirling.updateEntity();
                        check(stirling.hasCog && stirling.getOverspeed() == 0, "at 1,500 TU the steel engine counted overspeed " + stirling.getOverspeed() + " after " + i + " ticks (TileEntityStirling.java:81, heat > maxHeat)");
                    }
                    check(stirling.powerBuffer == 750L, "powerBuffer " + stirling.powerBuffer + " at 1,500 TU, expected 750 (TileEntityStirling.java:76)");
                    for(int i = 1; i <= 300; i++) {
                        firebox.heatEnergy = 16_000;
                        stirling.updateEntity();
                        check(stirling.hasCog, "the steel engine lost its cog after " + i + " ticks at 1,600 TU, expected it to survive 300 (TileEntityStirling.java:90)");
                    }
                    check(stirling.getOverspeed() == 300, "overspeed " + stirling.getOverspeed() + " after 300 ticks at 1,600 TU, expected 300");
                    firebox.heatEnergy = 16_000;
                    stirling.updateEntity();
                    check(!stirling.hasCog, "the cog survived the 301st overspeed tick (TileEntityStirling.java:90-91)");
                    check(stirling.powerBuffer == 799L, "powerBuffer " + stirling.powerBuffer + " on the tick the cog broke, expected 1600 * 0.5 - 1 = 799 (TileEntityStirling.java:76, :117-120)");
                    List<StrayCog> cogs = helper.getLevel().getEntitiesOfClass(StrayCog.class, helper.getBounds().inflate(4));
                    check(cogs.size() == 1 && cogs.get(0).getMeta() == 1, cogs.size() + " flying cogs, meta " + (cogs.isEmpty() ? "-" : cogs.get(0).getMeta()) + ", expected one with meta 1 (TileEntityStirling.java:96, :139-141)");
                    for(StrayCog c : cogs) c.discard();
                    LOGGER.info("{} stirling_steel_overspeed: 1,500 TU keeps the cog with 750 HE, 1,600 TU breaks it after 300 ticks, the flying cog has meta 1", TAG);
                }))
                .thenExecute(passed("stirling_steel_overspeed"))
                .thenSucceed();
    }

    /** TileEntityStirling.java:76 efficiency 1 for the creative engine, :81 it never counts overspeed (!isCreative()). 100,000 TU below gives 10,000 TU a tick. */
    @GameTest(template = TEMPLATE, batch = "hbm11g_stirling_creative", timeoutTicks = 100)
    public static void stirling_creative(GameTestHelper helper) {
        HeaterFireboxBlockEntity firebox = placeMultiblock(helper, NtmBlocks.HEATER_FIREBOX.get(), new BlockPos(8, 1, 8), HeaterFireboxBlockEntity.class);
        MachineStirlingBlockEntity stirling = placeMultiblock(helper, NtmBlocks.MACHINE_STIRLING_CREATIVE.get(), new BlockPos(8, 2, 8), MachineStirlingBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    firebox.heatEnergy = 16_000;
                    stirling.updateEntity();
                    check(stirling.powerBuffer == 1_600L, "powerBuffer " + stirling.powerBuffer + " at 1,600 TU, expected 1600 (efficiency 1, TileEntityStirling.java:76)");
                    for(int i = 1; i <= 400; i++) {
                        firebox.heatEnergy = 100_000;
                        stirling.updateEntity();
                        check(stirling.hasCog && stirling.getOverspeed() == 0, "the creative engine counted overspeed " + stirling.getOverspeed() + " (cog " + stirling.hasCog + ") after " + i + " ticks at 10,000 TU (TileEntityStirling.java:81)");
                        check(stirling.powerBuffer == 10_000L, "powerBuffer " + stirling.powerBuffer + " at 10,000 TU, expected 10000 (TileEntityStirling.java:76)");
                    }
                    check(helper.getLevel().getEntitiesOfClass(StrayCog.class, helper.getBounds().inflate(4)).isEmpty(), "the creative engine threw a cog");
                    LOGGER.info("{} stirling_creative: power equals heat, 400 ticks at 10,000 TU without overspeed", TAG);
                }))
                .thenExecute(passed("stirling_creative"))
                .thenSucceed();
    }

    /**
     * MachineStirling.java:92-94: a gearless engine takes a gear_large only when its meta equals getGeatMeta() (TileEntityStirling.java:139-141): the plain
     * gear for the normal engine, the steel gear (meta 1) for the steel engine, none for the creative engine (meta 2, ItemGear.java:18-24 has only 0 and 1).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_stirling_gears", timeoutTicks = 100)
    public static void stirling_gear_install(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            FakePlayer p = fakePlayer(helper, "v11g-gear");
            Object[][] rows = { { NtmBlocks.MACHINE_STIRLING.get(), new BlockPos(3, 1, 3), true, false }, { NtmBlocks.MACHINE_STIRLING_STEEL.get(), new BlockPos(8, 1, 8), false, true },
                    { NtmBlocks.MACHINE_STIRLING_CREATIVE.get(), new BlockPos(13, 1, 13), false, false } };
            for(Object[] r : rows) {
                String name = BuiltInRegistries.BLOCK.getKey((Block) r[0]).toString();
                MachineStirlingBlockEntity be = placeMultiblock(helper, (Block) r[0], (BlockPos) r[1], MachineStirlingBlockEntity.class);
                BlockPos abs = helper.absolutePos((BlockPos) r[1]);
                for(int meta : new int[] { 0, 1 }) {
                    boolean fits = meta == 0 ? (boolean) r[2] : (boolean) r[3];
                    be.hasCog = false;
                    ItemStack gear = meta == 0 ? new ItemStack(NtmItems.GEAR_LARGE.get(), 2) : MetaHelper.newStack(NtmItems.GEAR_LARGE.get(), 2, 1);
                    use(level, p, gear, abs);
                    check(be.hasCog == fits, name + " with a gear of meta " + meta + ": cog " + be.hasCog + ", expected " + fits + " (MachineStirling.java:92-94)");
                    check(p.getMainHandItem().getCount() == (fits ? 1 : 2), name + " with a gear of meta " + meta + ": " + p.getMainHandItem().getCount() + " gears left in hand, expected " + (fits ? 1 : 2));
                }
            }
            LOGGER.info("{} stirling_gear_install: the normal engine takes the plain gear, the steel engine the steel gear, the creative engine none", TAG);
        }).run();
        passed("stirling_gear_install").run();
        helper.succeed();
    }

    private static String describe(AStack a) {
        if(a instanceof ComparableStack c) return a.stacksize + "x" + id(c.item);
        if(a instanceof TagStack t) return a.stacksize + "x#" + t.tag.location();
        return a.getClass().getSimpleName() + ":" + a;
    }

    private static boolean recycles(AnvilConstructionRecipe r, Item item, int meta) {
        return r.getOverlay() == OverlayType.RECYCLING && r.input.size() == 1 && r.input.get(0) instanceof ComparableStack c && c.item == item && c.meta == meta;
    }

    private static void checkOutputs(AnvilConstructionRecipe r, String what, Object... want) {
        check(r.tierLower == 2 && r.tierUpper == -1, what + ": tier " + r.tierLower + ".." + r.tierUpper + ", expected 2 (setTier(2))");
        check(r.output.size() * 3 == want.length, what + ": " + r.output.size() + " outputs, expected " + want.length / 3);
        for(int i = 0; i < r.output.size(); i++) {
            AnvilOutput o = r.output.get(i);
            Item item = (Item) want[i * 3];
            int count = (int) want[i * 3 + 1], meta = (int) want[i * 3 + 2];
            check(o.stack.is(item) && o.stack.getCount() == count && MetaHelper.getMeta(o.stack) == meta && o.chance == 1F,
                    what + " output " + i + " is " + o.stack + " meta " + MetaHelper.getMeta(o.stack) + " at " + o.chance + ", expected " + count + "x" + id(item) + " meta " + meta);
        }
    }

    private static Player anvilPlayer(GameTestHelper helper, ItemStack held) {
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        check(p.getInventory().add(held.copy()), "the mock player cannot hold " + held);
        return p;
    }

    private static ItemStack find(Player p, Item item) {
        for(ItemStack s : p.getInventory().items) if(s.is(item)) return s;
        return ItemStack.EMPTY;
    }

    private static CraftingRecipe crafting(GameTestHelper helper, String path) {
        Optional<RecipeHolder<?>> holder = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, path));
        check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "the crafting recipe hbmsntm:" + path + " is missing");
        return (CraftingRecipe) holder.get().value();
    }

    /**
     * AnvilRecipes.java:339-346 the steel engine at tier 2 (16 steel plates, 6 beryllium ingots, 4 copper ingots, 8 gold coils, 1 steel gear), between the
     * normal engine (:330-337) and the steam engine (:348-355); the recycling rows :677-732 in the original order (normal with gear, normal gearless, steel
     * with gear, steel gear -> 8 steel plates + 1 titanium ingot, plain gear, steel gearless). CraftingManager.java:913-914 the plain gear (iron plates around
     * a copper ingot) and the steel gear (steel plates around a titanium ingot, meta 1). ItemGear.java:18-29 lists meta 0 and 1 and names meta 1
     * gear_large_steel; EntityCog.java:64 gives back a gear of the cog's meta. NEO: the plain gear carries no META component, so it stacks with a 1.0.0 gear.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_stirling_rows", timeoutTicks = 100)
    public static void stirling_steel_rows(GameTestHelper helper) {
        guard(() -> {
            Item gear = NtmItems.GEAR_LARGE.get();
            Item steel = NtmBlocks.MACHINE_STIRLING_STEEL.asItem(), normal = NtmBlocks.MACHINE_STIRLING.asItem();
            List<AnvilConstructionRecipe> all = AnvilRecipes.getConstruction();

            // construction rows
            List<Integer> steelRows = new ArrayList<>(), normalRows = new ArrayList<>(), steamRows = new ArrayList<>();
            for(int i = 0; i < all.size(); i++) {
                AnvilConstructionRecipe r = all.get(i);
                if(r.getOverlay() != OverlayType.CONSTRUCTION || r.output.size() != 1) continue;
                if(r.output.get(0).stack.is(steel)) steelRows.add(i);
                if(r.output.get(0).stack.is(normal)) normalRows.add(i);
                if(r.output.get(0).stack.is(NtmBlocks.MACHINE_STEAM_ENGINE.asItem())) steamRows.add(i);
            }
            check(steelRows.size() == 2, steelRows.size() + " construction rows make the steel engine, expected one per copper ingot (minecraft and hbmsntm)");
            check(!normalRows.isEmpty() && !steamRows.isEmpty() && normalRows.get(normalRows.size() - 1) < steelRows.get(0) && steelRows.get(1) < steamRows.get(0),
                    "construction rows: normal " + normalRows + ", steel " + steelRows + ", steam engine " + steamRows + "; expected the steel engine between them (AnvilRecipes.java:330-355)");
            Set<String> coppers = new TreeSet<>();
            for(int i : steelRows) {
                AnvilConstructionRecipe r = all.get(i);
                List<String> in = new ArrayList<>();
                for(AStack a : r.input) in.add(describe(a));
                check(r.input.size() == 5, "steel engine row " + i + " inputs " + in);
                coppers.add(in.get(2));
                List<String> want = List.of("16x#c:plates/steel", "6x" + id(NtmItems.INGOT_BERYLLIUM.get()), in.get(2), "8x" + id(NtmItems.COIL_GOLD.get()), "1x" + id(gear));
                check(in.equals(want), "steel engine row " + i + " inputs " + in + ", expected " + want + " (AnvilRecipes.java:341-345)");
                check(r.input.get(4) instanceof ComparableStack c && c.meta == 1, "steel engine row " + i + " takes a gear of meta " + ((ComparableStack) r.input.get(4)).meta + ", expected the steel gear (meta 1)");
                check(r.output.get(0).stack.getCount() == 1 && r.output.get(0).chance == 1F && r.tierLower == 2 && r.tierUpper == -1,
                        "steel engine row " + i + ": " + r.output.get(0).stack + " at tier " + r.tierLower + ".." + r.tierUpper + ", expected one engine at tier 2");
            }
            check(coppers.equals(new TreeSet<>(Set.of("4x" + id(Items.COPPER_INGOT), "4x" + id(NtmItems.INGOT_COPPER.get())))), "the steel engine rows take copper " + coppers + ", expected 4 of either copper ingot (CU.ingot(), :343)");

            // recycling rows, consecutive in the original order
            int[] order = new int[6];
            Object[][] keys = { { normal, 0 }, { normal, 1 }, { steel, 0 }, { gear, 1 }, { gear, 0 }, { steel, 1 } };
            for(int k = 0; k < 6; k++) {
                order[k] = -1;
                for(int i = 0; i < all.size(); i++) if(recycles(all.get(i), (Item) keys[k][0], (int) keys[k][1])) { check(order[k] < 0, "two recycling rows for " + keys[k][0] + " meta " + keys[k][1]); order[k] = i; }
                check(order[k] >= 0, "no recycling row for " + keys[k][0] + " meta " + keys[k][1]);
            }
            for(int k = 1; k < 6; k++) check(order[k] == order[k - 1] + 1, "recycling rows at " + Arrays.toString(order) + ", expected consecutive in the original order (AnvilRecipes.java:677-732)");
            checkOutputs(all.get(order[2]), "steel engine recycling (AnvilRecipes.java:696-706)", NtmItems.PLATE_STEEL.get(), 16, 0, NtmItems.INGOT_BERYLLIUM.get(), 6, 0,
                    NtmItems.INGOT_COPPER.get(), 4, 0, NtmItems.COIL_GOLD.get(), 8, 0, gear, 1, 1);
            checkOutputs(all.get(order[3]), "steel gear recycling (AnvilRecipes.java:707-714)", NtmItems.PLATE_STEEL.get(), 8, 0, NtmItems.INGOT_TITANIUM.get(), 1, 0);
            checkOutputs(all.get(order[5]), "gearless steel engine recycling (AnvilRecipes.java:723-732)", NtmItems.PLATE_STEEL.get(), 16, 0, NtmItems.INGOT_BERYLLIUM.get(), 6, 0,
                    NtmItems.INGOT_COPPER.get(), 4, 0, NtmItems.COIL_GOLD.get(), 8, 0);

            // executed at tier 2: the steel engine gives a steel gear, the normal engine a plain gear without a component; the gearless steel engine
            // does not match the with-gear row
            Player a = anvilPlayer(helper, new ItemStack(steel));
            check(AnvilRecipes.executeConstruction(a, 2, order[2], 0), "the steel engine recycling row did not execute at tier 2");
            ItemStack back = find(a, gear);
            check(back.getCount() == 1 && MetaHelper.getMeta(back) == 1, "recycling the steel engine gave " + back + " meta " + MetaHelper.getMeta(back) + ", expected one steel gear");
            Player b = anvilPlayer(helper, new ItemStack(normal));
            check(AnvilRecipes.executeConstruction(b, 2, order[0], 0), "the normal engine recycling row did not execute at tier 2");
            ItemStack plain = find(b, gear);
            check(plain.getCount() == 1 && !plain.has(NtmDataComponents.META.get()), "recycling the normal engine gave " + plain + ", expected a plain gear without a META component");
            Player c = anvilPlayer(helper, MetaHelper.newStack(steel, 1, 1));
            check(!AnvilRecipes.executeConstruction(c, 2, order[2], 0), "the gearless steel engine (meta 1) executed the with-gear recycling row");
            check(AnvilRecipes.executeConstruction(c, 2, order[5], 0) && find(c, gear).isEmpty() && find(c, NtmItems.PLATE_STEEL.get()).getCount() == 16,
                    "the gearless steel engine did not recycle into 16 steel plates without a gear");

            // crafting (CraftingManager.java:913-914)
            CraftingRecipe steelGear = crafting(helper, "gear_large_steel");
            ItemStack sp = new ItemStack(NtmItems.PLATE_STEEL.get()), ti = new ItemStack(NtmItems.INGOT_TITANIUM.get());
            CraftingInput sGrid = CraftingInput.of(3, 3, List.of(sp, sp, sp, sp, ti, sp, sp, sp, sp));
            check(steelGear.matches(sGrid, helper.getLevel()), "eight steel plates around a titanium ingot do not match hbmsntm:gear_large_steel");
            ItemStack madeSteel = steelGear.assemble(sGrid, helper.getLevel().registryAccess());
            check(madeSteel.is(gear) && madeSteel.getCount() == 1 && MetaHelper.getMeta(madeSteel) == 1, "hbmsntm:gear_large_steel makes " + madeSteel + " meta " + MetaHelper.getMeta(madeSteel) + ", expected one gear of meta 1");
            CraftingRecipe plainGear = crafting(helper, "gear_large");
            ItemStack ip = new ItemStack(NtmItems.PLATE_IRON.get()), cu = new ItemStack(Items.COPPER_INGOT);
            CraftingInput pGrid = CraftingInput.of(3, 3, List.of(ip, ip, ip, ip, cu, ip, ip, ip, ip));
            check(plainGear.matches(pGrid, helper.getLevel()), "eight iron plates around a copper ingot do not match hbmsntm:gear_large");
            ItemStack madePlain = plainGear.assemble(pGrid, helper.getLevel().registryAccess());
            check(madePlain.is(gear) && !madePlain.has(NtmDataComponents.META.get()) && ItemStack.isSameItemSameComponents(madePlain, new ItemStack(gear)),
                    "hbmsntm:gear_large makes " + madePlain + ", expected a plain gear that stacks with a gear without components (a 1.0.0 gear)");
            check(!ItemStack.isSameItemSameComponents(madePlain, madeSteel), "the plain and the steel gear stack together");

            // the item: two sub items and the steel name (ItemGear.java:18-29)
            List<ItemStack> subs = new ArrayList<>();
            ((LargeGearItem) gear).getSubItems(gear, subs);
            check(subs.size() == 2 && !subs.get(0).has(NtmDataComponents.META.get()) && MetaHelper.getMeta(subs.get(1)) == 1, "gear_large lists " + subs + ", expected the plain gear and meta 1");
            check(new ItemStack(gear).getDescriptionId().equals("item.hbmsntm.gear_large") && MetaHelper.newStack(gear, 1, 1).getDescriptionId().equals("item.hbmsntm.gear_large_steel"),
                    "gear names: " + new ItemStack(gear).getDescriptionId() + " / " + MetaHelper.newStack(gear, 1, 1).getDescriptionId());

            // a flying cog picked up gives a gear of its meta (EntityCog.java:64); meta 0 stays a plain stack
            for(int meta : new int[] { 0, 1 }) {
                Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
                StrayCog cog = new StrayCog(helper.getLevel(), at.x, at.y, at.z).setMeta(meta);
                helper.getLevel().addFreshEntity(cog);
                Player picker = anvilPlayer(helper, new ItemStack(Items.STICK));
                cog.interact(picker, InteractionHand.MAIN_HAND);
                ItemStack got = find(picker, gear);
                boolean ok = got.getCount() == 1 && (meta == 0 ? !got.has(NtmDataComponents.META.get()) : MetaHelper.getMeta(got) == 1);
                check(ok, "picking up a cog of meta " + meta + " gave " + got + " meta " + MetaHelper.getMeta(got) + " (component " + got.has(NtmDataComponents.META.get()) + ")");
                check(cog.isRemoved(), "the picked-up cog of meta " + meta + " is still in the world");
            }
            LOGGER.info("{} stirling_steel_rows: construction rows {}, recycling rows {}, gear recipes, sub items, names and cog pickup as the original", TAG, steelRows, Arrays.toString(order));
        }).run();
        passed("stirling_steel_rows").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 八. settings tool on metals

    private static List<String> infos(CompoundTag data) {
        if(!data.contains("displayInfo", Tag.TAG_LIST)) return null;
        ListTag list = data.getList("displayInfo", Tag.TAG_COMPOUND);
        List<String> out = new ArrayList<>();
        for(int i = 0; i < list.size(); i++) out.add(list.getCompound(i).getString("info"));
        return out;
    }

    private static ItemStack withIndex(ItemStack tool, int index) {
        ItemStack t = tool.copy();
        CompoundTag data = TagsUtil.getCustomData(t);
        data.putInt("copyIndex", index);
        TagsUtil.putCustomData(t, data);
        return t;
    }

    private static ItemStack copyFrom(ServerLevel level, FakePlayer p, BlockPos abs, String what) {
        ItemStack t = new ItemStack(NtmItems.SETTINGS_TOOL.get());
        InteractionResult r = sneakUse(level, p, t, abs);
        check(r == InteractionResult.CONSUME, what + ": the sneaking right-click returned " + r + ", expected CONSUME (ItemSettingsTool.java:122)");
        check(TagsUtil.hasCustomData(t) && TagsUtil.getCustomData(t).contains("tileName"), what + ": the tool holds no copy");
        return t;
    }

    private static void pasteTo(ServerLevel level, FakePlayer p, ItemStack t, BlockPos abs, String what) {
        InteractionResult r = use(level, p, t, abs);
        check(r == InteractionResult.CONSUME, what + ": the right-click returned " + r + ", expected CONSUME (ItemSettingsTool.java:117-122)");
    }

    private static FoundryOutletBlockEntity outlet(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, NtmBlocks.FOUNDRY_OUTLET.get());
        return SmokeTestSupport.blockEntity(helper, rel, FoundryOutletBlockEntity.class);
    }

    private static boolean filtered(GameTestHelper helper, BlockPos rel) {
        return helper.getBlockState(rel).getValue(FoundryOutletBlock.FILTERED);
    }

    private static String mats(List<MaterialStack> stacks) {
        List<String> out = new ArrayList<>();
        for(MaterialStack s : stacks) out.add(s.material.id + ":" + s.amount);
        return out.toString();
    }

    /**
     * IMetalCopiable.java:13-18 copies getMatsToCopy() as matFilter, :20-26 shows each material's name, :28-29 pastes nothing; TileEntityCrucible.java:638-649
     * copies the held metals, the recipe stack before the waste stack. TileEntityFoundryBase.java:148-153 copies the held material, :155-158 pastes nothing,
     * no display entries (ICopiable default null). TileEntityFoundryOutlet.java:128-139 copies invert, invertFilter and a one-entry matFilter, :141-152 pastes
     * each present key and takes matFilter[index] only when index < length, :154-161 shows two or three entries. ItemSettingsTool.java:81-122 pastes
     * whatever the source was and answers every click on a copiable block, so the outlet's own right-click (toggle the redstone inversion) does not run.
     * NEO: the outlet's FILTERED block state follows the filter.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_settings_foundry", timeoutTicks = 100)
    public static void settings_tool_foundry(GameTestHelper helper) {
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    ServerLevel level = helper.getLevel();
                    FakePlayer p = fakePlayer(helper, "v11g-settings");
                    NTMMaterial lead = Mats.MAT_LEAD, iron = Mats.MAT_IRON, gold = Mats.MAT_GOLD;

                    // crucible: lead in the recipe stack, iron in the waste stack -> [lead, iron] (not by id: lead 8200 > iron 2600)
                    BlockPos crucibleRel = new BlockPos(3, 1, 3);
                    MachineCrucibleBlockEntity crucible = placeMultiblock(helper, NtmBlocks.MACHINE_CRUCIBLE.get(), crucibleRel, MachineCrucibleBlockEntity.class);
                    crucible.recipeStack.clear();
                    crucible.wasteStack.clear();
                    crucible.recipeStack.add(new MaterialStack(lead, 100));
                    crucible.wasteStack.add(new MaterialStack(iron, 50));
                    ItemStack fromCrucible = copyFrom(level, p, helper.absolutePos(crucibleRel), "crucible");
                    CompoundTag cData = TagsUtil.getCustomData(fromCrucible);
                    check(Arrays.equals(cData.getIntArray("matFilter"), new int[] { lead.id, iron.id }), "the crucible copy holds matFilter " + Arrays.toString(cData.getIntArray("matFilter"))
                            + ", expected [" + lead.id + ", " + iron.id + "] (recipe stack first, TileEntityCrucible.java:638-649)");
                    check(List.of(lead.getDescriptionId(), iron.getDescriptionId()).equals(infos(cData)), "the crucible copy shows " + infos(cData) + ", expected the two material names (IMetalCopiable.java:20-26)");

                    // copyIndex 1 onto an outlet: the second material becomes the filter; the absent inversion keys leave the outlet's own
                    BlockPos outARel = new BlockPos(12, 1, 2);
                    FoundryOutletBlockEntity outA = outlet(helper, outARel);
                    outA.invertRedstone = true;
                    pasteTo(level, p, withIndex(fromCrucible, 1), helper.absolutePos(outARel), "crucible copy onto an outlet");
                    check(outA.filter == iron && outA.invertRedstone && !outA.invertFilter, "after the crucible paste with copyIndex 1 the outlet has filter " + (outA.filter == null ? null : outA.filter.id)
                            + ", invert " + outA.invertRedstone + ", invertFilter " + outA.invertFilter + "; expected iron, true (kept), false (TileEntityFoundryOutlet.java:141-152)");
                    check(filtered(helper, outARel), "the outlet's FILTERED state is false after the filter was pasted (NEO)");

                    // outlet -> outlet with copyIndex 0: all three settings
                    BlockPos outBRel = new BlockPos(12, 1, 5), outCRel = new BlockPos(12, 1, 8), outDRel = new BlockPos(12, 1, 11);
                    FoundryOutletBlockEntity outB = outlet(helper, outBRel);
                    outB.filter = gold;
                    outB.invertRedstone = true;
                    outB.invertFilter = true;
                    ItemStack fromOutlet = copyFrom(level, p, helper.absolutePos(outBRel), "outlet");
                    CompoundTag oData = TagsUtil.getCustomData(fromOutlet);
                    check(oData.getBoolean("invert") && oData.getBoolean("invertFilter") && Arrays.equals(oData.getIntArray("matFilter"), new int[] { gold.id }),
                            "the outlet copy holds invert " + oData.getBoolean("invert") + ", invertFilter " + oData.getBoolean("invertFilter") + ", matFilter " + Arrays.toString(oData.getIntArray("matFilter")) + " (TileEntityFoundryOutlet.java:128-139)");
                    check(List.of("copytool.invertRedstone", "copytool.invertFilter", gold.getDescriptionId()).equals(infos(oData)), "the outlet copy shows " + infos(oData) + " (TileEntityFoundryOutlet.java:154-161)");
                    FoundryOutletBlockEntity outC = outlet(helper, outCRel);
                    pasteTo(level, p, fromOutlet, helper.absolutePos(outCRel), "outlet copy onto an outlet");
                    check(outC.filter == gold && outC.invertRedstone && outC.invertFilter && filtered(helper, outCRel), "the outlet paste gave filter " + (outC.filter == null ? null : outC.filter.id)
                            + ", invert " + outC.invertRedstone + ", invertFilter " + outC.invertFilter + ", FILTERED " + filtered(helper, outCRel) + "; expected gold, true, true, true");

                    // copyIndex 1 and 2 on the outlet's one-entry matFilter: the filter is not pasted, the inversions are (:146-150)
                    for(int index : new int[] { 1, 2 }) {
                        FoundryOutletBlockEntity outD = outlet(helper, outDRel);
                        outD.filter = null;
                        outD.invertRedstone = false;
                        outD.invertFilter = false;
                        pasteTo(level, p, withIndex(fromOutlet, index), helper.absolutePos(outDRel), "outlet copy with copyIndex " + index);
                        check(outD.filter == null && outD.invertRedstone && outD.invertFilter && !filtered(helper, outDRel), "copyIndex " + index + ": filter " + (outD.filter == null ? null : outD.filter.id)
                                + ", invert " + outD.invertRedstone + ", invertFilter " + outD.invertFilter + "; expected no filter (index >= 1 entry, TileEntityFoundryOutlet.java:148), both inversions");
                    }

                    // a plain click with a fresh tool on an outlet does not toggle its redstone inversion
                    boolean before = outC.invertRedstone;
                    InteractionResult r = use(level, p, new ItemStack(NtmItems.SETTINGS_TOOL.get()), helper.absolutePos(outCRel));
                    check(r == InteractionResult.CONSUME && outC.invertRedstone == before, "a plain click with an empty tool returned " + r + " and left invert " + outC.invertRedstone + ", expected CONSUME and " + before);

                    // pasting onto the crucible and onto a foundry tank changes nothing
                    String crucibleBefore = mats(crucible.recipeStack) + mats(crucible.wasteStack);
                    pasteTo(level, p, fromOutlet, helper.absolutePos(crucibleRel), "outlet copy onto the crucible");
                    check(crucibleBefore.equals(mats(crucible.recipeStack) + mats(crucible.wasteStack)), "the crucible paste changed the stacks to " + mats(crucible.recipeStack) + mats(crucible.wasteStack) + " (IMetalCopiable.java:28-29)");
                    BlockPos tankRel = new BlockPos(4, 1, 12), emptyRel = new BlockPos(7, 1, 12);
                    helper.setBlock(tankRel, NtmBlocks.FOUNDRY_TANK.get());
                    FoundryTankBlockEntity tank = SmokeTestSupport.blockEntity(helper, tankRel, FoundryTankBlockEntity.class);
                    tank.type = lead;
                    tank.amount = 100;
                    pasteTo(level, p, fromCrucible, helper.absolutePos(tankRel), "crucible copy onto a foundry tank");
                    check(tank.type == lead && tank.amount == 100, "the foundry tank paste changed it to " + (tank.type == null ? null : tank.type.id) + " x " + tank.amount + " (TileEntityFoundryBase.java:155-158)");

                    // copying the tank: its material, no display entries; an empty tank copies successfully without matFilter
                    ItemStack fromTank = copyFrom(level, p, helper.absolutePos(tankRel), "foundry tank");
                    CompoundTag tData = TagsUtil.getCustomData(fromTank);
                    check(Arrays.equals(tData.getIntArray("matFilter"), new int[] { lead.id }) && infos(tData) == null,
                            "the tank copy holds matFilter " + Arrays.toString(tData.getIntArray("matFilter")) + ", display " + infos(tData) + "; expected [" + lead.id + "] and none (TileEntityFoundryBase.java:148-153)");
                    helper.setBlock(emptyRel, NtmBlocks.FOUNDRY_TANK.get());
                    ItemStack fromEmpty = copyFrom(level, p, helper.absolutePos(emptyRel), "empty foundry tank");
                    check(!TagsUtil.getCustomData(fromEmpty).contains("matFilter"), "the empty tank copy holds a matFilter (TileEntityFoundryBase.java:151)");
                    LOGGER.info("{} settings_tool_foundry: crucible [lead, iron] -> outlet filter iron at index 1; outlet -> outlet all three; index 1/2 keep no filter; crucible and tank paste nothing; tank copies [lead]", TAG);
                }))
                .thenExecute(passed("settings_tool_foundry"))
                .thenSucceed();
    }

    /**
     * TileEntityElectrolyser.java:604-641: the copy holds the fluids (getFluidIDToCopy, tank order, NEO key FluidID) and matFilter = the left then the right
     * molten stack (:635-641); the display lists the fluid names then the material names (:620-633); the paste only sets the fluid of tank 0
     * (:600-602 getTankToPaste, :614-617).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11g_settings_electrolyser", timeoutTicks = 100)
    public static void settings_tool_electrolyser(GameTestHelper helper) {
        helper.startSequence()
                .thenExecuteAfter(1, guard(() -> {
                    ServerLevel level = helper.getLevel();
                    FakePlayer p = fakePlayer(helper, "v11g-settings");
                    BlockPos core = new BlockPos(8, 1, 8);
                    MachineElectrolyserBlockEntity be = placeMultiblock(helper, NtmBlocks.MACHINE_ELECTROLYSER.get(), core, MachineElectrolyserBlockEntity.class);
                    be.leftStack = new MaterialStack(Mats.MAT_COPPER, 72);
                    be.rightStack = new MaterialStack(Mats.MAT_IRON, 72);
                    be.tanks[0].setTankType(Fluids.HEAVYWATER);

                    ItemStack tool = copyFrom(level, p, helper.absolutePos(core), "electrolyser");
                    CompoundTag data = TagsUtil.getCustomData(tool);
                    int[] fluids = data.getIntArray("FluidID");
                    check(fluids.length > 0 && fluids[0] == Fluids.HEAVYWATER.getID(), "the electrolyser copy holds FluidID " + Arrays.toString(fluids) + ", expected heavy water first (tank 0)");
                    check(Arrays.equals(data.getIntArray("matFilter"), new int[] { Mats.MAT_COPPER.id, Mats.MAT_IRON.id }),
                            "the electrolyser copy holds matFilter " + Arrays.toString(data.getIntArray("matFilter")) + ", expected [copper, iron] (left, right; TileEntityElectrolyser.java:635-641)");
                    List<String> want = new ArrayList<>();
                    for(int f : fluids) want.add(Fluids.fromID(f).getUnlocalizedName());
                    want.add(Mats.MAT_COPPER.getDescriptionId());
                    want.add(Mats.MAT_IRON.getDescriptionId());
                    check(want.equals(infos(data)), "the electrolyser copy shows " + infos(data) + ", expected " + want + " (fluids then metals, TileEntityElectrolyser.java:620-633)");

                    be.tanks[0].setTankType(Fluids.WATER);
                    pasteTo(level, p, tool, helper.absolutePos(core), "electrolyser copy onto the electrolyser");
                    check(be.tanks[0].getTankType() == Fluids.HEAVYWATER, "the paste gave tank 0 " + be.tanks[0].getTankType().getUnlocalizedName() + ", expected heavy water (TileEntityElectrolyser.java:600-602, :614-617)");
                    check(be.leftStack != null && be.leftStack.material == Mats.MAT_COPPER && be.leftStack.amount == 72 && be.rightStack != null && be.rightStack.material == Mats.MAT_IRON && be.rightStack.amount == 72,
                            "the paste changed the molten stacks");
                    LOGGER.info("{} settings_tool_electrolyser: FluidID {} and matFilter [copper, iron] in one copy, display {} entries, the paste set tank 0 only", TAG, Arrays.toString(fluids), want.size());
                }))
                .thenExecute(passed("settings_tool_electrolyser"))
                .thenSucceed();
    }
}
