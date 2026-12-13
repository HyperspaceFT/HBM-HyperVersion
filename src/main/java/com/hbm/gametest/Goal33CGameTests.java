package com.hbm.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.BobbleBlock;
import com.hbm.blocks.generic.PlushieBlock;
import com.hbm.inventory.MetaHelper;
import com.hbm.items.IMetaItem;
import com.hbm.items.NtmItems;
import com.hbm.main.NuclearTechMod;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for Goal33C: the last change of existing names and save formats before 1.0.0 (migration/GOAL33C.md sections 1 and 3, the
 * signed table migration/goal33b-names.md). Same template and conventions as {@link Goal33BGameTests}; every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL: BlockNTMFlower.java:64-108 (the hemp's soil, collision and drop), CraftingManager.java:202-204
 * (rope and string from hemp), ItemBombCaller.java (the caller's metas), and the signed table's product column, whose products are the original
 * recipes' results (CraftingManager.java:446-451 for the barbed wires).
 * <p>
 * Real classes and state: the registries, tags and recipes the server loaded, a survival NeoForge
 * FakePlayer placing the hemp item through ServerPlayerGameMode.useItemOn, the block state definitions, and en_us.json and zh_cn.json read from the
 * mod's classpath. Not evidence: the client (the tint, the model, the tooltip rendering), a dedicated server with real players, the text of the
 * login message as a real client shows it, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33CGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33c]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, path);
    }

    private static List<ItemEntity> items(GameTestHelper helper, BlockPos rel) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(rel)).inflate(2D));
    }

    private static void discardItems(GameTestHelper helper, BlockPos rel) {
        for(ItemEntity entity : items(helper, rel)) entity.discard();
    }

    // ---------------------------------------------------------------- 1. hemp

    /**
     * BlockNTMFlower.java:68-70 canPlaceBlockOn: grass, dirt (in 1.7.10 any metadata, so coarse dirt and podzol too), farmland, dirt_dead, dirt_oily
     * and nothing else, whatever the soil block itself would sustain; :86-88 canBlockStay checks the block
     * below; :73-84 onNeighborBlockChange drops the plant and removes it when the soil is gone; :90-93 getCollisionBoundingBoxFromPool is null.
     * The vanilla BushBlock path (updateShape turns the state to air, Block.updateOrDestroy destroys it with drops) leaves one plant_hemp item.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_hemp", timeoutTicks = 100)
    public static void hemp_block(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(BuiltInRegistries.BLOCK.containsKey(rl("plant_hemp")), "the block hbmsntm:plant_hemp is not registered");
            check(BuiltInRegistries.ITEM.containsKey(rl("plant_hemp")), "the item hbmsntm:plant_hemp is not registered");
            Block hemp = NtmBlocks.PLANT_HEMP.get();
            check(BuiltInRegistries.BLOCK.getKey(hemp).equals(rl("plant_hemp")), "PLANT_HEMP is registered as " + BuiltInRegistries.BLOCK.getKey(hemp));

            BlockPos support = new BlockPos(4, 2, 4);
            BlockPos above = support.above();
            BlockPos absAbove = helper.absolutePos(above);
            BlockPos absSupport = helper.absolutePos(support);

            // BlockNTMFlower.java:68-70: the seven soils keep the hemp; stone, sand and the plant soils of 1.21.1 the original's list lacks do not
            record Soil(Block block, boolean stays) { }
            List<Soil> soils = List.of(new Soil(Blocks.GRASS_BLOCK, true), new Soil(Blocks.DIRT, true), new Soil(Blocks.COARSE_DIRT, true),
                    new Soil(Blocks.PODZOL, true), new Soil(Blocks.FARMLAND, true),
                    new Soil(NtmBlocks.DIRT_DEAD.get(), true), new Soil(NtmBlocks.DIRT_OILY.get(), true),
                    new Soil(Blocks.STONE, false), new Soil(Blocks.SAND, false), new Soil(Blocks.MYCELIUM, false), new Soil(Blocks.MOSS_BLOCK, false),
                    new Soil(Blocks.MUD, false), new Soil(Blocks.ROOTED_DIRT, false));

            FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "goal33c-hemp"));
            player.setGameMode(GameType.SURVIVAL);
            Vec3 pa = helper.absoluteVec(new Vec3(8.5, 1, 8.5));
            player.moveTo(pa.x, pa.y, pa.z, 0F, 0F);

            for(Soil soil : soils) {
                String name = BuiltInRegistries.BLOCK.getKey(soil.block()).toString();
                helper.setBlock(above, Blocks.AIR);
                helper.setBlock(support, soil.block());
                check(hemp.defaultBlockState().canSurvive(level, absAbove) == soil.stays(), "hemp on " + name + ": canSurvive is " + !soil.stays() + ", original canBlockStay " + soil.stays());

                // placing the item by a right click on the top face (BlockNTMFlower.java:60-62 canPlaceBlockAt = canBlockStay)
                ItemStack stack = new ItemStack(hemp.asItem());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absSupport).add(0, 0.5, 0), Direction.UP, absSupport, false);
                player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
                BlockState placed = level.getBlockState(absAbove);
                check(placed.is(hemp) == soil.stays(), "right-clicking hemp onto " + name + " left " + placed + ", original " + (soil.stays() ? "places it" : "refuses it"));
            }
            helper.setBlock(above, Blocks.AIR);
            helper.setBlock(support, Blocks.AIR);

            // BlockNTMFlower.java:90-93: no collision box
            helper.setBlock(support, Blocks.DIRT);
            helper.setBlock(above, hemp.defaultBlockState());
            check(level.getBlockState(absAbove).getCollisionShape(level, absAbove).isEmpty(), "the hemp has a collision shape");

            // BlockNTMFlower.java:73-84: without the soil the plant drops and is removed
            for(Soil soil : soils) {
                if(!soil.stays()) continue;
                String name = BuiltInRegistries.BLOCK.getKey(soil.block()).toString();
                helper.setBlock(above, Blocks.AIR);
                helper.setBlock(support, soil.block());
                helper.setBlock(above, hemp.defaultBlockState());
                check(level.getBlockState(absAbove).is(hemp), "the hemp did not stay on " + name + ": " + level.getBlockState(absAbove));
                discardItems(helper, above);
                helper.setBlock(support, Blocks.AIR);
                check(level.getBlockState(absAbove).isAir(), "the hemp above removed " + name + " is " + level.getBlockState(absAbove) + ", original removes it");
                int count = 0, other = 0;
                for(ItemEntity e : items(helper, above)) {
                    if(e.getItem().is(hemp.asItem())) count += e.getItem().getCount();
                    else other++;
                }
                check(count == 1 && other == 0, "the hemp above removed " + name + " dropped " + count + " plant_hemp and " + other + " other items, original BlockNTMFlower.java:80 dropBlockAsItem drops one");
                discardItems(helper, above);
            }
            helper.setBlock(above, Blocks.AIR);
        }).run();
        passed("hemp_block").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. registry entries

    /**
     * CraftingManager.java:202-203 (the rope is EnumPlantType.ROPE of the original's plant item); ModBlocks ore_lignite (:1253) is the only lignite
     * ore and the only member of c:ores/lignite; the cluster missile's entity type is spelled missile_nuclear_cluster.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_registry", timeoutTicks = 100)
    public static void registry_entries(GameTestHelper helper) {
        guard(() -> {
            check(BuiltInRegistries.ITEM.containsKey(rl("plant_item_rope")), "the item hbmsntm:plant_item_rope is not registered");
            check(BuiltInRegistries.ITEM.getKey(NtmItems.PLANT_ITEM_ROPE.get()).equals(rl("plant_item_rope")), "PLANT_ITEM_ROPE is registered as " + BuiltInRegistries.ITEM.getKey(NtmItems.PLANT_ITEM_ROPE.get()));
            check(BuiltInRegistries.ENTITY_TYPE.containsKey(rl("missile_nuclear_cluster")), "the entity type hbmsntm:missile_nuclear_cluster is not registered");
            check(BuiltInRegistries.BLOCK.containsKey(rl("ore_lignite")) && BuiltInRegistries.ITEM.containsKey(rl("ore_lignite")), "hbmsntm:ore_lignite is not registered");

            TagKey<Item> lignite = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores/lignite"));
            Set<ResourceLocation> members = new TreeSet<>();
            for(Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(lignite)) members.add(BuiltInRegistries.ITEM.getKey(h.value()));
            check(members.equals(Set.of(rl("ore_lignite"))), "the tag c:ores/lignite holds " + members + ", expected ore_lignite only");
        }).run();
        passed("registry_entries").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. bomb caller

    /**
     * ItemBombCaller.java:78-84 lists metas 0-4 and :88-90 hasEffect is meta >= 4, :36 meta 4 is the atomic bomb (:58 statFacABomb). NEO has no
     * bomber for the poison gas (2) and agent orange (3) callers, so its list is 0, 1 and 4, and the crafting recipe hbmsntm:bomb_caller_atomic (ConsumableRecipes.java:33-36) makes meta 4.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_bomb_caller", timeoutTicks = 100)
    public static void bomb_caller_atomic_meta(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Item caller = NtmItems.BOMB_CALLER.get();
            List<ItemStack> listed = new ArrayList<>();
            ((IMetaItem) caller).getSubItems(caller, listed);
            List<Integer> metas = new ArrayList<>();
            for(ItemStack s : listed) metas.add(MetaHelper.getMeta(s));
            check(metas.equals(List.of(0, 1, 4)), "the bomb caller lists the metas " + metas + ", expected [0, 1, 4]");

            // ItemBombCaller.java:88-90 hasEffect: meta >= 4
            check(!MetaHelper.newStack(caller, 1, 0).hasFoil(), "the carpet caller (meta 0) has the glint");
            check(!MetaHelper.newStack(caller, 1, 1).hasFoil(), "the napalm caller (meta 1) has the glint");
            check(MetaHelper.newStack(caller, 1, 4).hasFoil(), "the atomic caller (meta 4) has no glint");

            // ItemBombCaller.java:36 "Type: Atomic bomb" belongs to meta 4
            Item.TooltipContext context = Item.TooltipContext.of(level);
            check(tooltipKeys(caller, 4, context).contains("item.hbmsntm.obj_bomb_caller.desc4"), "the atomic caller's tooltip is " + tooltipKeys(caller, 4, context));
            check(tooltipKeys(caller, 0, context).contains("item.hbmsntm.obj_bomb_caller.desc0"), "the carpet caller's tooltip is " + tooltipKeys(caller, 0, context));
            check(tooltipKeys(caller, 1, context).contains("item.hbmsntm.obj_bomb_caller.desc1"), "the napalm caller's tooltip is " + tooltipKeys(caller, 1, context));

            // the recipes that make a bomb caller, by meta
            TreeMap<String, Integer> callers = new TreeMap<>();
            for(RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack out = h.value().getResultItem(level.registryAccess());
                if(out.is(caller)) callers.put(h.id().toString(), MetaHelper.getMeta(out));
            }
            check(callers.containsKey("hbmsntm:bomb_caller_atomic"), "no recipe hbmsntm:bomb_caller_atomic; the bomb caller recipes are " + callers);
            check(callers.get("hbmsntm:bomb_caller_atomic") == 4, "hbmsntm:bomb_caller_atomic makes meta " + callers.get("hbmsntm:bomb_caller_atomic") + ", expected 4");
            check(callers.values().stream().filter(m -> m == 4).count() == 1, "more than one recipe makes the atomic caller: " + callers);
            check(callers.values().stream().noneMatch(m -> m == 2 || m == 3), "a recipe makes a caller of meta 2 or 3: " + callers);
            check(callers.getOrDefault("hbmsntm:bomb_caller_carpet", -1) == 0, "hbmsntm:bomb_caller_carpet is not meta 0: " + callers);
        }).run();
        passed("bomb_caller_atomic_meta").run();
        helper.succeed();
    }

    private static List<String> tooltipKeys(Item item, int meta, Item.TooltipContext context) {
        List<Component> lines = new ArrayList<>();
        item.appendHoverText(MetaHelper.newStack(item, 1, meta), context, lines, TooltipFlag.NORMAL);
        List<String> keys = new ArrayList<>();
        for(Component c : lines) if(c.getContents() instanceof TranslatableContents t) keys.add(t.getKey());
        return keys;
    }

    // ---------------------------------------------------------------- 4. recipe ids

    /** One row of the table "甲5 的 81 个新名字" in migration/goal33b-names.md: the recipe path, the product item, its count, its META (-1: none stated). */
    private record Row(String id, String item, int count, int meta) { }

    private static Row row(String id, String item, int count, int meta) {
        return new Row(id, item, count, meta);
    }

    // Products as the table states them: the originals' results (CraftingManager.java:202-204, 446-451 and the machine, circuit and tool recipes
    // of the same rows). The barbed wire META is the BarbedWireType ordinal STANDARD 0, FIRE 1, POISON 2, ACID 3, WITHER 4, ULTRADEATH 5 (the
    // original's six blocks, CraftingManager.java:446-451); the bolt META is the material id (7400 tungsten, 8200 lead, 30 steel, 33 dura steel).
    private static final List<Row> ROWS = List.of(
            row("circuit_tantalium_capacitor_from_wire_copper", "circuit_tantalium_capacitor", 1, -1),
            row("circuit_tantalium_capacitor_from_wire_aluminium", "circuit_tantalium_capacitor", 1, -1),
            row("circuit_control_unit_casing_from_ingot_polymer", "circuit_control_unit_casing", 1, -1),
            row("circuit_control_unit_casing_from_ingot_bakelite", "circuit_control_unit_casing", 1, -1),
            row("crt_display", "crt_display", 4, -1),
            row("cell_empty", "cell_empty", 6, -1),
            row("machine_wood_burner", "machine_wood_burner", 1, -1),
            row("machine_battery_socket_from_plate_polymer", "machine_battery_socket", 1, -1),
            row("machine_battery_socket_from_plate_steel", "machine_battery_socket", 1, -1),
            row("ring_starmetal", "ring_starmetal", 1, -1),
            row("ingot_copper_from_wire_copper", "ingot_copper", 1, -1),
            row("ingot_graphite_from_wire_carbon", "ingot_graphite", 1, -1),
            row("gold_ingot_from_wire_gold", "minecraft:gold_ingot", 1, -1),
            row("ingot_schrabidium_from_wire_schrabidium", "ingot_schrabidium", 1, -1),
            row("ingot_tungsten_from_wire_tungsten", "ingot_tungsten", 1, -1),
            row("ingot_aluminium_from_wire_aluminium", "ingot_aluminium", 1, -1),
            row("ingot_red_copper_from_wire_red_copper", "ingot_red_copper", 1, -1),
            row("ingot_magnetized_tungsten_from_wire_magnetized_tungsten", "ingot_magnetized_tungsten", 1, -1),
            row("coil_magnetized_tungsten_from_ingot_steel", "coil_magnetized_tungsten", 1, -1),
            row("coil_magnetized_tungsten_from_iron_ingot", "coil_magnetized_tungsten", 1, -1),
            row("coil_copper_from_iron_ingot", "coil_copper", 1, -1),
            row("coil_copper_from_ingot_steel", "coil_copper", 1, -1),
            row("coil_gold_from_ingot_steel", "coil_gold", 1, -1),
            row("coil_gold_from_iron_ingot", "coil_gold", 1, -1),
            row("coil_gold_ring_from_plate_iron", "coil_gold_ring", 2, -1),
            row("coil_gold_ring_from_plate_steel", "coil_gold_ring", 2, -1),
            row("coil_copper_ring_from_plate_steel", "coil_copper_ring", 2, -1),
            row("coil_copper_ring_from_plate_iron", "coil_copper_ring", 2, -1),
            row("coil_tungsten_from_ingot_steel", "coil_tungsten", 1, -1),
            row("coil_tungsten_from_iron_ingot", "coil_tungsten", 1, -1),
            row("tank_steel", "tank_steel", 2, -1),
            row("catalyst_clay", "catalyst_clay", 1, -1),
            row("deuterium_filter_from_ingot_tcalloy", "deuterium_filter", 1, -1),
            row("deuterium_filter_from_ingot_cdalloy", "deuterium_filter", 1, -1),
            row("fins_flat", "fins_flat", 1, -1),
            row("fins_small_steel", "fins_small_steel", 1, -1),
            row("fins_big_steel", "fins_big_steel", 1, -1),
            row("fins_tri_steel", "fins_tri_steel", 1, -1),
            row("fins_quad_titanium", "fins_quad_titanium", 1, -1),
            row("sphere_steel", "sphere_steel", 1, -1),
            row("pedestal_steel", "pedestal_steel", 1, -1),
            row("blade_titanium", "blade_titanium", 2, -1),
            row("turbine_titanium", "turbine_titanium", 1, -1),
            row("turbine_tungsten", "turbine_tungsten", 1, -1),
            row("flywheel_beryllium", "flywheel_beryllium", 1, -1),
            row("blades_steel", "blades_steel", 1, -1),
            row("blades_titanium", "blades_titanium", 1, -1),
            row("blades_desh", "blades_desh", 1, -1),
            row("ducttape", "ducttape", 4, -1),
            row("plant_item_rope_from_string", "plant_item_rope", 1, -1), // CraftingManager.java:202, three string make one
            row("plant_item_rope_from_plant_hemp", "plant_item_rope", 4, -1), // CraftingManager.java:203, three hemp in a column make four
            row("barbed_wire", "barbed_wire", 16, 0),
            row("barbed_wire_fire_from_powder_fire", "barbed_wire", 8, 1),
            row("barbed_wire_poison", "barbed_wire", 8, 2),
            row("barbed_wire_acid", "barbed_wire", 8, 3),
            row("barbed_wire_wither", "barbed_wire", 8, 4),
            row("barbed_wire_ultradeath", "barbed_wire", 4, 5),
            row("bolt_tungsten_from_ingot_tungsten", "bolt", 16, 7400),
            row("bolt_lead", "bolt", 16, 8200),
            row("bolt_steel", "bolt", 16, 30),
            row("bolt_dura_steel", "bolt", 16, 33),
            row("reacher", "reacher", 1, -1),
            row("oil_detector", "oil_detector", 1, -1),
            row("machine_press", "machine_press", 1, -1),
            row("stamp_stone_flat_from_brick", "stamp_stone_flat", 1, -1),
            row("stamp_iron_flat_from_brick", "stamp_iron_flat", 1, -1),
            row("stamp_steel_flat_from_brick", "stamp_steel_flat", 1, -1),
            row("stamp_titanium_flat_from_brick", "stamp_titanium_flat", 1, -1),
            row("stamp_obsidian_flat_from_brick", "stamp_obsidian_flat", 1, -1),
            row("stamp_desh_flat_from_brick", "stamp_desh_flat", 1, -1),
            row("photo_panel", "photo_panel", 1, -1),
            row("arc_electrode_graphite_from_ingot_graphite", "arc_electrode_graphite", 1, -1),
            row("arc_electrode_graphite_from_coke_petroleum", "arc_electrode_graphite", 1, -1),
            row("arc_electrode_lanthanium", "arc_electrode_lanthanium", 1, -1),
            row("arc_electrode_desh_from_ingot_titanium", "arc_electrode_desh", 1, -1),
            row("arc_electrode_saturnite", "arc_electrode_saturnite", 1, -1),
            row("arc_electrode_desh_from_ingot_tungsten", "arc_electrode_desh", 1, -1),
            row("transformer", "transformer", 1, -1),
            row("crate_iron", "crate_iron", 1, -1),
            row("crate_steel", "crate_steel", 1, -1),
            row("crate_desh", "crate_desh", 1, -1)
    );

    /**
     * Each of the table's 81 product-named recipe ids is loaded with the table's product, and the hemp's string recipe has its own id
     * (CraftingManager.java:204: one hemp makes three string).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_recipe_ids", timeoutTicks = 100)
    public static void recipe_ids(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            var manager = level.getRecipeManager();
            check(ROWS.size() == 81, "the table has " + ROWS.size() + " rows, expected 81");
            Set<String> ids = new HashSet<>();
            for(Row row : ROWS) {
                check(ids.add(row.id()), "the table names " + row.id() + " twice");
                ResourceLocation id = rl(row.id());
                var holder = manager.byKey(id);
                check(holder.isPresent(), "the recipe " + id + " is not loaded");
                ItemStack result = holder.get().value().getResultItem(level.registryAccess());
                ResourceLocation want = row.item().contains(":") ? ResourceLocation.parse(row.item()) : rl(row.item());
                ResourceLocation got = BuiltInRegistries.ITEM.getKey(result.getItem());
                check(got.equals(want), "the recipe " + id + " makes " + got + ", the table says " + want);
                check(result.getCount() == row.count(), "the recipe " + id + " makes " + result.getCount() + " " + got + ", the table says " + row.count());
                if(row.meta() >= 0) check(MetaHelper.getMeta(result) == row.meta(), "the recipe " + id + " makes META " + MetaHelper.getMeta(result) + ", the table says " + row.meta());
            }

            // CraftingManager.java:204: shapeless, one hemp makes three string
            var hemp = manager.byKey(rl("string_from_plant_hemp"));
            check(hemp.isPresent(), "the recipe hbmsntm:string_from_plant_hemp is not loaded");
            check(hemp.get().value() instanceof ShapelessRecipe, "string_from_plant_hemp is " + hemp.get().value().getClass().getSimpleName() + ", expected a shapeless recipe");
            ShapelessRecipe shapeless = (ShapelessRecipe) hemp.get().value();
            check(shapeless.getIngredients().size() == 1, "string_from_plant_hemp has " + shapeless.getIngredients().size() + " ingredients, expected 1");
            check(shapeless.getIngredients().get(0).test(new ItemStack(NtmBlocks.PLANT_HEMP.get())), "string_from_plant_hemp does not accept plant_hemp");
            check(!shapeless.getIngredients().get(0).test(new ItemStack(Items.STRING)), "string_from_plant_hemp accepts string");
            ItemStack string = shapeless.getResultItem(level.registryAccess());
            check(string.is(Items.STRING) && string.getCount() == 3, "string_from_plant_hemp makes " + string + ", expected 3 minecraft:string");

            LOGGER.info("{} recipe_ids: {} named recipes loaded with their products, string_from_plant_hemp checked", TAG, ROWS.size());
        }).run();
        passed("recipe_ids").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. block state ranges

    /**
     * BlockBobble.java:126 takes the item damage modulo BobbleType.values().length and the original's BobbleType has 26 constants with NONE first;
     * NEO's has none (its 25 are the original's 1 to 25, BobbleBlock.java:39 and :111; WOLF, BlockBobble.java:218 at a6d198175, appended last),
     * so the META runs 0 to 24. The placement direction is the original's 16 rotations (BlockBobble.java and BlockPlushie.java:84 {@code ... & 15}), 0 to 15.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_block_state_ranges", timeoutTicks = 100)
    public static void bobble_plushie_state_ranges(GameTestHelper helper) {
        guard(() -> {
            check(BobbleBlock.BobbleType.values().length == 25, "BobbleType has " + BobbleBlock.BobbleType.values().length + " constants, expected 25");
            Block bobble = NtmBlocks.BOBBLEHEAD.get();
            Property<?> meta = bobble.getStateDefinition().getProperty("meta");
            check(meta instanceof IntegerProperty, "the bobblehead has no integer property meta: " + meta);
            check(range(meta).equals(range(0, 24)), "the bobblehead meta takes " + range(meta) + ", expected 0 to 24");
            Property<?> direction = bobble.getStateDefinition().getProperty("direction");
            check(direction instanceof IntegerProperty, "the bobblehead has no integer property direction: " + direction);
            check(range(direction).equals(range(0, 15)), "the bobblehead direction takes " + range(direction) + ", expected 0 to 15");
            check(range(BobbleBlock.DIRECTION).equals(range(0, 15)), "BobbleBlock.DIRECTION takes " + range(BobbleBlock.DIRECTION));

            Block plushie = NtmBlocks.PLUSHIE.get();
            Property<?> plushieDirection = plushie.getStateDefinition().getProperty("direction");
            check(plushieDirection instanceof IntegerProperty, "the plushie has no integer property direction: " + plushieDirection);
            check(range(plushieDirection).equals(range(0, 15)), "the plushie direction takes " + range(plushieDirection) + ", expected 0 to 15");
            check(range(PlushieBlock.DIRECTION).equals(range(0, 15)), "PlushieBlock.DIRECTION takes " + range(PlushieBlock.DIRECTION));
        }).run();
        passed("bobble_plushie_state_ranges").run();
        helper.succeed();
    }

    private static List<Integer> range(Property<?> property) {
        List<Integer> values = new ArrayList<>();
        for(Comparable<?> value : property.getPossibleValues()) values.add((Integer) value);
        values.sort(null);
        return values;
    }

    private static List<Integer> range(int from, int to) {
        List<Integer> values = new ArrayList<>();
        for(int i = from; i <= to; i++) values.add(i);
        return values;
    }

    // ---------------------------------------------------------------- 6. version and login message

    /**
     * The mod version is 1.1.0 (gradle.properties mod_version, read at runtime from the mod container) and the login message names the NEO edition
     * and the version with two arguments in both languages: message.hbmsntm.loaded is NEO's own, with %1$s the edition and %2$s the version.
     * The version is the release under development (migration/README.md, 版本与工作单元的命名; 1.1.0 in migration/1.1/A.md), not original behavior.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33c_version_message", timeoutTicks = 100)
    public static void version_and_login_message(GameTestHelper helper) {
        guard(() -> {
            check("1.1.0".equals(NuclearTechMod.version()), "NuclearTechMod.version() is " + NuclearTechMod.version() + ", expected 1.1.0");
            JsonObject en = lang("en_us.json");
            JsonObject zh = lang("zh_cn.json");
            check(en.has("message.hbmsntm.loaded") && en.has("message.hbmsntm.neo"), "en_us.json lacks message.hbmsntm.loaded or message.hbmsntm.neo");
            String edition = en.get("message.hbmsntm.neo").getAsString();
            String text = String.format(Locale.ROOT, en.get("message.hbmsntm.loaded").getAsString(), edition, NuclearTechMod.version());
            check(edition.equals("Neo Edition"), "the English edition text is " + edition + ", expected Neo Edition");
            check(text.contains("Neo Edition 1.1.0"), "the English login message is \"" + text + "\", expected it to contain Neo Edition 1.1.0");
            check(zh.has("message.hbmsntm.loaded"), "zh_cn.json lacks message.hbmsntm.loaded");
            String zhText = zh.get("message.hbmsntm.loaded").getAsString();
            check(zhText.contains("%1$s") && zhText.contains("%2$s"), "the Chinese login message \"" + zhText + "\" lacks %1$s or %2$s");
            LOGGER.info("{} version_and_login_message: version {}, English \"{}\", Chinese \"{}\"", TAG, NuclearTechMod.version(), text, zhText);
        }).run();
        passed("version_and_login_message").run();
        helper.succeed();
    }

    private static JsonObject lang(String file) {
        String path = "/assets/hbmsntm/lang/" + file;
        try(InputStream in = Goal33CGameTests.class.getResourceAsStream(path)) {
            check(in != null, path + " is not on the classpath");
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            check(parsed.isJsonObject(), path + " is not a JSON object");
            return parsed.getAsJsonObject();
        } catch(IOException e) {
            throw new GameTestAssertException("Unexpected " + e);
        }
    }
}
