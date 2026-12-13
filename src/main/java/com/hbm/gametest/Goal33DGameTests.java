package com.hbm.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.blockentity.machine.MachineFurnaceCombinationBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.NoSpawnBlock;
import com.hbm.handler.ability.IToolAreaAbility;
import com.hbm.handler.ability.IToolHarvestAbility;
import com.hbm.handler.ability.ToolPreset;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.items.LoreItem;
import com.hbm.items.NtmItems;
import com.hbm.items.food.DrinkItem;
import com.hbm.main.NuclearTechMod;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.i18n.I18nUtil;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for Goal33D: the data corrections that follow the original (migration/GOAL33D.md section 1), one test per row of its table.
 * Same template and conventions as {@link Goal33CGameTests}; every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per test as file:line.
 * <p>
 * Real classes and state: the registries, tags, loot tables and recipes the server loaded, the fluid container registry after commonSetup, a
 * spawned wolf, NeoForge FakePlayers that capture the messages sent to them, the command dispatcher, and en_us.json and zh_cn.json read from the
 * mod's classpath. Not evidence: the client (the tool ability screen's tooltips, the recipe label and the tooltips as rendered), a beacon's
 * effects over time, the ender dragon's flight, a dedicated server with real players, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33DGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33d]";

    private static void passed(String test) {
        LOGGER.info("{} {} passed", TAG, test);
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearTechMod.MODID, path);
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static ItemStack silkPickaxe(ServerLevel level) {
        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        return silk;
    }

    private static Map<Item, Integer> drops(GameTestHelper helper, BlockPos rel, Block block, ItemStack tool, Float explosionRadius) {
        LootParams.Builder params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(rel)))
                .withParameter(LootContextParams.TOOL, tool);
        if(explosionRadius != null) params.withParameter(LootContextParams.EXPLOSION_RADIUS, explosionRadius);
        Map<Item, Integer> out = new HashMap<>();
        // explosion_decay leaves a decayed drop as an empty stack in the list; Block.popResource never spawns those
        for(ItemStack s : block.defaultBlockState().getDrops(params)) if(!s.isEmpty()) out.merge(s.getItem(), s.getCount(), Integer::sum);
        return out;
    }

    /** The block's loot table as the server decoded it, encoded back to JSON. */
    private static String lootJson(GameTestHelper helper, Block block) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(block.getLootTable());
        check(table != LootTable.EMPTY, id(block) + " has no loot table");
        return LootTable.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), table).getOrThrow().toString();
    }

    private static JsonObject lang(String file) {
        String path = "/assets/hbmsntm/lang/" + file;
        try(InputStream in = Goal33DGameTests.class.getResourceAsStream(path)) {
            check(in != null, path + " is not on the classpath");
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            check(parsed.isJsonObject(), path + " is not a JSON object");
            return parsed.getAsJsonObject();
        } catch(IOException e) {
            throw new GameTestAssertException("Unexpected " + e);
        }
    }

    /** The hbmsntm members of a vanilla block tag; the file this mod generates for it must not replace the vanilla members. */
    private static Set<String> ownMembers(GameTestHelper helper, TagKey<Block> tag, String file) {
        Set<String> members = new TreeSet<>();
        for(Block b : BuiltInRegistries.BLOCK) {
            if(b.defaultBlockState().is(tag) && BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(NuclearTechMod.MODID)) members.add(BuiltInRegistries.BLOCK.getKey(b).getPath());
        }
        notReplacing(helper, "tags/" + file);
        return members;
    }

    /** Every copy of data/minecraft/{path} that names an hbmsntm entry adds to the tag rather than replacing it. */
    private static void notReplacing(GameTestHelper helper, String path) {
        List<Resource> stack = helper.getLevel().getServer().getResourceManager().getResourceStack(ResourceLocation.withDefaultNamespace(path));
        int own = 0;
        for(Resource r : stack) {
            try(InputStream in = r.open()) {
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if(!json.toString().contains(NuclearTechMod.MODID + ":")) continue;
                own++;
                check(!json.has("replace") || !json.get("replace").getAsBoolean(), "data/minecraft/" + path + " from " + r.sourcePackId() + " replaces the vanilla tag");
            } catch(IOException e) {
                throw new GameTestAssertException("Unexpected " + e);
            }
        }
        check(own == 1, own + " copies of data/minecraft/" + path + " name hbmsntm entries, expected the generated one");
    }

    /** Translation keys and literal texts of a component tree, in order. */
    private static void flatten(Component c, List<String> keys, List<String> literals) {
        if(c.getContents() instanceof TranslatableContents t) {
            keys.add(t.getKey());
            for(Object arg : t.getArgs()) if(arg instanceof Component a) flatten(a, keys, literals);
        } else if(c.getContents() instanceof PlainTextContents p && !p.text().isEmpty()) {
            literals.add(p.text());
        }
        for(Component sibling : c.getSiblings()) flatten(sibling, keys, literals);
    }

    private static FakePlayer capturing(ServerLevel level, String name, List<Component> messages) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), name)) {
            @Override
            public void displayClientMessage(Component component, boolean actionBar) {
                messages.add(component);
            }

            @Override
            public void sendSystemMessage(Component component) {
                messages.add(component);
            }
        };
    }

    // ---------------------------------------------------------------- 1. concrete

    /**
     * ModBlocks.java:1500,1503,1504,1522-1525: concrete_smooth, concrete, concrete_asbestos and the four ducrete blocks are BlockNoSpawn, whose
     * canCreatureSpawn is false for every creature type and whose tooltip is tile.nospawn (BlockNoSpawn.java:22-30). The mossy concrete brick
     * (:1510, BlockGeneric) stays a spawn surface.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_concrete", timeoutTicks = 100)
    public static void concrete_no_spawn(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
            List<Block> concrete = List.of(NtmBlocks.CONCRETE.get(), NtmBlocks.CONCRETE_SMOOTH.get(), NtmBlocks.CONCRETE_ASBESTOS.get(), NtmBlocks.DUCRETE.get(),
                    NtmBlocks.DUCRETE_SMOOTH.get(), NtmBlocks.REINFORCED_DUCRETE.get(), NtmBlocks.BRICK_DUCRETE.get(), NtmBlocks.BRICK_CONCRETE.get());
            for(Block b : concrete) {
                check(b instanceof NoSpawnBlock, id(b) + " is " + b.getClass().getSimpleName() + ", expected NoSpawnBlock");
                for(EntityType<?> type : List.of(EntityType.ZOMBIE, EntityType.SPIDER, EntityType.COW, EntityType.SLIME)) {
                    check(!b.defaultBlockState().isValidSpawn(level, pos, type), id(b) + " is a valid spawn for " + BuiltInRegistries.ENTITY_TYPE.getKey(type));
                }
            }
            BlockState mossy = NtmBlocks.BRICK_CONCRETE_MOSSY.get().defaultBlockState();
            check(mossy.isValidSpawn(level, pos, EntityType.ZOMBIE), "brick_concrete_mossy is no longer a spawn surface");
            for(JsonObject lang : List.of(lang("en_us.json"), lang("zh_cn.json"))) {
                check(lang.has("block.hbmsntm.obj_no_spawn.desc"), "the no-spawn tooltip key is missing");
            }
        }).run();
        passed("concrete_no_spawn");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 2. beacon base

    /**
     * The original's 65 beacon bases: BlockBeaconable (block_lithium, block_slag through BlockLithium and BlockSlag) and the makeBeaconable()
     * calls of ModBlocks.java:1341-1432 (BlockBeaconable.java:15-17, BlockHazard.java:110-118, BlockHazardFalling.java:29-37). NEO has all 65
     * of them; its 14 other block_* blocks (block_electrical_scrap is a vanilla BlockFalling, ModBlocks.java:1382) are not beacon bases in the original.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_beacon", timeoutTicks = 100)
    public static void beacon_base_blocks(GameTestHelper helper) {
        guard(() -> {
            Set<String> expected = new TreeSet<>(List.of("block_uranium", "block_u233", "block_u235", "block_u238", "block_uranium_fuel", "block_thorium",
                    "block_thorium_fuel", "block_neptunium", "block_polonium", "block_mox_fuel", "block_plutonium", "block_pu238", "block_pu239", "block_pu240",
                    "block_pu_mix", "block_plutonium_fuel", "block_titanium", "block_sulfur", "block_niter", "block_copper", "block_red_copper", "block_tungsten",
                    "block_aluminium", "block_steel", "block_tcalloy", "block_cdalloy", "block_lead", "block_bismuth", "block_cadmium", "block_coltan",
                    "block_tantalium", "block_niobium", "block_waste", "block_waste_painted", "block_waste_vitrified", "block_beryllium", "block_schraranium",
                    "block_schrabidium", "block_schrabidate", "block_solinium", "block_schrabidium_fuel", "block_euphemium", "block_dineutronium",
                    "block_magnetized_tungsten", "block_combine_steel", "block_desh", "block_dura_steel", "block_yellowcake", "block_lithium", "block_slag",
                    "block_lanthanium", "block_ra226", "block_actinium", "block_australium", "block_fluorite", "block_trinitite", "block_starmetal",
                    "block_polymer", "block_bakelite", "block_rubber", "block_cobalt", "block_zirconium", "block_white_phosphorus", "block_red_phosphorus",
                    "block_boron"));
            check(expected.size() == 65, "the expected list has " + expected.size() + " entries");
            Set<String> members = ownMembers(helper, BlockTags.BEACON_BASE_BLOCKS, "block/beacon_base_blocks.json");
            check(members.equals(expected), "hbmsntm beacon bases " + members + ", expected " + expected);
            for(String no : List.of("block_scrap", "block_asbestos", "block_foam", "block_meteor", "block_meteor_broken", "block_meteor_cobble", "block_meteor_molten",
                    "block_meteor_treasure", "block_saturnite", "block_smore", "block_fiberglass", "block_insulator", "block_graphite", "block_electrical_scrap")) {
                check(BuiltInRegistries.BLOCK.containsKey(rl(no)), "hbmsntm:" + no + " is not registered");
                check(!BuiltInRegistries.BLOCK.get(rl(no)).defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS), "hbmsntm:" + no + " is a beacon base, the original's is not");
            }
            check(Blocks.IRON_BLOCK.defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS) && Blocks.NETHERITE_BLOCK.defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS),
                    "the vanilla beacon bases are gone");
        }).run();
        passed("beacon_base_blocks");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. boron and lead glass drops

    /**
     * BlockNTMGlass.java:13,25-28,41-44 with ModBlocks.java:1645-1646: boron and lead glass drop nothing (doesDrop false) and themselves with silk
     * touch (canSilkHarvest true). Quartz glass and the reinforced laminate pass doesDrop = true (:1651,:1476) and drop themselves.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_glass_drops", timeoutTicks = 100)
    public static void glass_drops(GameTestHelper helper) {
        guard(() -> {
            BlockPos rel = new BlockPos(4, 1, 4);
            ItemStack silk = silkPickaxe(helper.getLevel());
            for(Block glass : List.of(NtmBlocks.GLASS_BORON.get(), NtmBlocks.GLASS_LEAD.get())) {
                for(ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL))) {
                    Map<Item, Integer> d = drops(helper, rel, glass, tool, null);
                    check(d.isEmpty(), id(glass) + " drops " + d + " with " + tool + ", original nothing");
                }
                Map<Item, Integer> d = drops(helper, rel, glass, silk, null);
                check(d.equals(Map.of(glass.asItem(), 1)), id(glass) + " drops " + d + " with silk touch, expected the block");
            }
            for(Block glass : List.of(NtmBlocks.GLASS_QUARTZ.get(), NtmBlocks.REINFORCED_LAMINATE.get())) {
                Map<Item, Integer> d = drops(helper, rel, glass, new ItemStack(Items.IRON_PICKAXE), null);
                check(d.equals(Map.of(glass.asItem(), 1)), id(glass) + " drops " + d + ", original the block");
            }
        }).run();
        passed("glass_drops");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 4. quartz glass and reinforced laminate

    /**
     * ModBlocks.java:1651 glass_quartz and :1476 reinforced_laminate are BlockNTMGlassCT like the boron glass (:1645): not a normal cube
     * (BlockBreakable, renderAsNormalBlock false), so no spawning, no suffocation, no redstone conduction and no view blocking, and the faces between
     * two blocks of the same glass are not drawn (BlockBreakable.shouldSideBeRendered).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_glass_properties", timeoutTicks = 100)
    public static void glass_properties(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
            for(Block glass : List.of(NtmBlocks.GLASS_QUARTZ.get(), NtmBlocks.REINFORCED_LAMINATE.get())) {
                BlockState state = glass.defaultBlockState();
                check(glass instanceof TransparentBlock, id(glass) + " is " + glass.getClass().getSimpleName() + ", expected TransparentBlock like glass_boron");
                check(!state.isValidSpawn(level, pos, EntityType.ZOMBIE), id(glass) + " is a valid spawn");
                check(!state.isRedstoneConductor(level, pos), id(glass) + " conducts redstone");
                check(!state.isSuffocating(level, pos), id(glass) + " suffocates");
                check(!state.isViewBlocking(level, pos), id(glass) + " blocks the view");
                check(!state.canOcclude(), id(glass) + " occludes");
                for(Direction d : Direction.values()) check(state.skipRendering(state, d), id(glass) + " draws the face towards the same glass on " + d);
                check(!state.skipRendering(Blocks.GLASS.defaultBlockState(), Direction.UP), id(glass) + " hides its face towards vanilla glass");
            }
        }).run();
        passed("glass_properties");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. edible explosives and cement

    /**
     * ModItems.java:2145-2146 ItemLemon(4, 5, true) for ingot_semtex and ingot_c4, :2305 ItemLemon(2, 0.5F, false) for powder_cement: the 1.7.10
     * ItemFood saturation is nutrition x modifier x 2 like the 1.21.1 builder, no effect (ItemLemon.java:30-91 has none for them), wolf food for the
     * first two. ItemLemon.java:77-82: only the semtex bar has a description, item.ingot_semtex.desc (en_US.lang:3198, zh_CN.lang:6008).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_edible", timeoutTicks = 100)
    public static void edible_explosives(GameTestHelper helper) {
        guard(() -> {
            Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(4, 2, 4));
            record Food(Item item, int nutrition, float saturation, boolean wolfFood) { }
            for(Food f : List.of(new Food(NtmItems.INGOT_SEMTEX.get(), 4, 40F, true), new Food(NtmItems.INGOT_C4.get(), 4, 40F, true),
                    new Food(NtmItems.POWDER_CEMENT.get(), 2, 2F, false))) {
                ItemStack stack = new ItemStack(f.item());
                FoodProperties food = stack.getFoodProperties(null);
                check(food != null, id(f.item()) + " is not edible");
                check(food.nutrition() == f.nutrition() && food.saturation() == f.saturation(), id(f.item()) + " food " + food.nutrition() + "/" + food.saturation()
                        + ", expected " + f.nutrition() + "/" + f.saturation());
                check(food.effects().isEmpty() && !food.canAlwaysEat() && food.usingConvertsTo().isEmpty(), id(f.item()) + " food has extras " + food);
                check(stack.is(ItemTags.WOLF_FOOD) == f.wolfFood() && wolf.isFood(stack) == f.wolfFood(), id(f.item()) + " wolf food " + wolf.isFood(stack) + ", expected " + f.wolfFood());

                List<Component> messages = new ArrayList<>();
                FakePlayer player = capturing(helper.getLevel(), "goal33d-eat", messages);
                player.getFoodData().setFoodLevel(0);
                player.getFoodData().setSaturation(0F);
                ItemStack eaten = stack.copy();
                eaten.finishUsingItem(helper.getLevel(), player);
                check(eaten.isEmpty(), id(f.item()) + " was not consumed");
                check(player.getFoodData().getFoodLevel() == f.nutrition(), id(f.item()) + " restored " + player.getFoodData().getFoodLevel() + " food");
                check(player.getActiveEffects().isEmpty(), id(f.item()) + " gave the effects " + player.getActiveEffects());
            }
            check(NtmItems.INGOT_SEMTEX.get() instanceof LoreItem, "ingot_semtex has no description");
            JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
            String key = "item.hbmsntm.ingot_semtex.desc";
            check(en.has(key) && en.get(key).getAsString().equals("Semtex H Plastic Explosive$Performant explosive for many applications.$Edible"), key + " en " + en.get(key));
            check(zh.has(key) && zh.get(key).getAsString().equals("塞姆汀-H 塑胶炸药$用途多样的高性能炸药$可食用"), key + " zh " + zh.get(key));
            check(!en.has("item.hbmsntm.ingot_c4.desc") && !en.has("item.hbmsntm.powder_cement.desc"), "C4 or cement got a description the original does not have");
            check(new ItemStack(Items.BEEF).is(ItemTags.WOLF_FOOD), "the vanilla wolf food is gone");
            notReplacing(helper, "tags/item/wolf_food.json");
            wolf.discard();
        }).run();
        passed("edible_explosives");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 6. glyphid meat

    /** ModItems.java:3589: glyphid_meat is ItemLemon(3, 0.5F, true): 3 food, 3 saturation, wolf food. */
    @GameTest(template = TEMPLATE, batch = "hbm33d_glyphid_meat", timeoutTicks = 100)
    public static void glyphid_meat(GameTestHelper helper) {
        guard(() -> {
            ItemStack meat = new ItemStack(NtmItems.GLYPHID_MEAT.get());
            FoodProperties food = meat.getFoodProperties(null);
            check(food != null && food.nutrition() == 3 && food.saturation() == 3F, "glyphid_meat food " + food + ", expected 3/3.0");
            check(food.effects().isEmpty(), "glyphid_meat has effects " + food.effects());
            Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(4, 2, 4));
            check(meat.is(ItemTags.WOLF_FOOD) && wolf.isFood(meat), "glyphid_meat is not wolf food");
            wolf.discard();
        }).run();
        passed("glyphid_meat");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 7. fluid containers

    /**
     * FluidContainerRegistry.java:35,40-42,47-53,55,57,63,65,67: the 16 rows whose items NEO has, each with its fluid, empty container and amount.
     * The oil ore row (:44) stays unregistered (GOAL11A.md:87). The combination furnace's fluid slot is a plain Slot in the original
     * (ContainerFurnaceCombo.java:24), so the new empty containers going in by hand matches; automation reaches only slots 0 and 1 on both sides
     * (TileEntityFurnaceCombination.java:198-200).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_fluid_containers", timeoutTicks = 100)
    public static void fluid_containers(GameTestHelper helper) {
        guard(() -> {
            record Row(ItemStack full, ItemStack empty, FluidType type, int amount) { }
            ItemStack steelTank = new ItemStack(NtmItems.TANK_STEEL.get());
            ItemStack cell = new ItemStack(NtmItems.CELL_EMPTY.get());
            List<Row> rows = List.of(
                    new Row(new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.BUCKET), Fluids.LAVA, 1000),
                    new Row(new ItemStack(NtmBlocks.BARREL_RED.get()), steelTank, Fluids.DIESEL, 10000),
                    new Row(new ItemStack(NtmBlocks.BARREL_PINK.get()), steelTank, Fluids.KEROSENE, 10000),
                    new Row(new ItemStack(NtmBlocks.BARREL_LOX.get()), steelTank, Fluids.OXYGEN, 10000),
                    new Row(new ItemStack(NtmItems.CELL_DEUTERIUM.get()), cell, Fluids.DEUTERIUM, 1000),
                    new Row(new ItemStack(NtmItems.CELL_TRITIUM.get()), cell, Fluids.TRITIUM, 1000),
                    new Row(new ItemStack(NtmItems.CELL_UF6.get()), cell, Fluids.UF6, 1000),
                    new Row(new ItemStack(NtmItems.CELL_PUF6.get()), cell, Fluids.PUF6, 1000),
                    new Row(new ItemStack(NtmItems.CELL_ANTIMATTER.get()), cell, Fluids.AMAT, 1000),
                    new Row(new ItemStack(NtmItems.CELL_ANTI_SCHARBIDIUM.get()), cell, Fluids.ASCHRAB, 1000),
                    new Row(new ItemStack(NtmItems.CELL_SAS3.get()), cell, Fluids.SAS3, 1000),
                    new Row(new ItemStack(NtmItems.NUGGET_MERCURY.get()), ItemStack.EMPTY, Fluids.MERCURY, 125),
                    new Row(new ItemStack(NtmItems.ROD_ZIRNOX_TRITIUM.get()), new ItemStack(NtmItems.ROD_ZIRNOX_EMPTY.get()), Fluids.TRITIUM, 2000),
                    new Row(new ItemStack(NtmItems.IV_BLOOD.get()), new ItemStack(NtmItems.IV_EMPTY.get()), Fluids.BLOOD, 100),
                    new Row(new ItemStack(Items.EXPERIENCE_BOTTLE), new ItemStack(Items.GLASS_BOTTLE), Fluids.XPJUICE, 100),
                    new Row(MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.MUG), MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.CAN_EMPTY), Fluids.MUG, 100));
            check(rows.size() == 16, rows.size() + " rows");
            for(Row r : rows) {
                String name = r.full() + " " + r.type().getName().getString();
                check(FluidContainerRegistry.getFluidContent(r.full(), r.type()) == r.amount(), name + " holds " + FluidContainerRegistry.getFluidContent(r.full(), r.type()) + ", expected " + r.amount());
                ItemStack empty = FluidContainerRegistry.getEmptyContainer(r.full());
                check(ItemStack.isSameItemSameComponents(empty, r.empty()), name + " empties into " + empty + ", expected " + r.empty());
                if(!r.empty().isEmpty()) {
                    ItemStack full = FluidContainerRegistry.getFullContainer(r.empty(), r.type());
                    check(ItemStack.isSameItemSameComponents(full, r.full()), r.empty() + " fills with " + r.type().getName().getString() + " into " + full + ", expected " + r.full());
                    check(FluidContainerRegistry.isEmptyContainer(r.empty()), r.empty() + " is not an empty container");
                }
            }
            check(FluidContainerRegistry.getFluidContent(new ItemStack(NtmBlocks.ORE_OIL.get()), Fluids.OIL) == 0, "ore_oil holds oil, GOAL11A.md:87 keeps it out");
            check(FluidContainerRegistry.getFluidContent(MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.SMART), Fluids.MUG) == 0, "another drink holds mug root beer");

            // Through a machine's tank: the mug can empties onto a plain empty can already in the output slot (the empty can is the
            // enum item's prototype META 0, so the converted stack must carry no META entry of its own), and the empty can fills back.
            ItemStack plainCan = MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.CAN_EMPTY);
            com.hbm.inventory.fluid.tank.FluidTank tank = new com.hbm.inventory.fluid.tank.FluidTank(Fluids.MUG, 1000);
            net.minecraft.core.NonNullList<ItemStack> tankSlots = net.minecraft.core.NonNullList.withSize(2, ItemStack.EMPTY);
            tankSlots.set(0, MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.MUG));
            tankSlots.set(1, plainCan.copy());
            check(tank.loadTank(helper.getLevel(), 0, 1, tankSlots) && tank.getFill() == 100, "the tank took " + tank.getFill() + " mB from the mug can");
            check(tankSlots.get(0).isEmpty() && tankSlots.get(1).getCount() == 2 && ItemStack.isSameItemSameComponents(tankSlots.get(1), plainCan),
                    "the emptied mug can did not stack onto the plain empty can: " + tankSlots.get(1) + " " + tankSlots.get(1).getComponentsPatch());
            tankSlots.set(0, plainCan.copy());
            tankSlots.set(1, ItemStack.EMPTY);
            check(tank.unloadTank(helper.getLevel(), 0, 1, tankSlots) && tank.getFill() == 0, "the tank kept " + tank.getFill() + " mB after filling an empty can");
            check(ItemStack.isSameItemSameComponents(tankSlots.get(1), MetaHelper.newStack(NtmItems.DRINK, DrinkItem.DrinkType.MUG)), "the empty can filled into " + tankSlots.get(1));

            BlockPos rel = new BlockPos(4, 1, 4);
            helper.setBlock(rel, NtmBlocks.FURNACE_COMBINATION.get());
            check(helper.getBlockEntity(rel) instanceof MachineFurnaceCombinationBlockEntity, "no combination furnace entity");
            MachineFurnaceCombinationBlockEntity furnace = helper.getBlockEntity(rel);
            for(ItemStack empty : List.of(steelTank, cell, new ItemStack(NtmItems.IV_EMPTY.get()), new ItemStack(NtmItems.ROD_ZIRNOX_EMPTY.get()))) {
                check(furnace.canPlaceItem(MachineFurnaceCombinationBlockEntity.SLOT_FLUID_IN, empty), "the combination furnace refuses " + empty);
            }
            for(Direction d : Direction.values()) {
                int[] slots = furnace.getSlotsForFace(d);
                check(slots.length == 2 && slots[0] == MachineFurnaceCombinationBlockEntity.SLOT_INPUT && slots[1] == MachineFurnaceCombinationBlockEntity.SLOT_OUTPUT,
                        "automation reaches other slots on " + d);
            }
        }).run();
        passed("fluid_containers");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 8. language keys for the English-only texts

    /**
     * GUIScreenToolAbility.java:149-155, ToolPreset.java:31-54, ContaminationUtil (N/A, general.na at en_US.lang:1232) and GenericRecipes ("One of:")
     * hard-code English in the original too; NEO's pollution command is its own. The tool ability message is built on the server, so it must
     * carry translation keys; the original's message has no closing bracket (ToolPreset.java:54).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_language_keys", timeoutTicks = 100)
    public static void language_keys(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Map<String, String> english = new java.util.LinkedHashMap<>();
            english.put("tool.ability.preset.reset", "Reset all presets");
            english.put("tool.ability.preset.delete", "Delete current preset");
            english.put("tool.ability.preset.add", "Add new preset");
            english.put("tool.ability.preset.first", "Select first preset");
            english.put("tool.ability.preset.next", "Next preset");
            english.put("tool.ability.preset.previous", "Previous preset");
            english.put("tool.ability.preset.close", "Close window");
            english.put("tool.ability.deactivated", "[Tool ability deactivated]");
            english.put("tool.ability.enabled", "[Enabled ");
            english.put("general.na", "N/A");
            english.put("container.recipe.one_of", "One of:");
            english.put("commands.pollution.set", "SET POLLUTION TO %s");
            english.put("commands.pollution.get", "POLLUTION IS %s");
            JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
            for(Map.Entry<String, String> e : english.entrySet()) {
                check(en.has(e.getKey()) && en.get(e.getKey()).getAsString().equals(e.getValue()), e.getKey() + " en " + en.get(e.getKey()) + ", expected " + e.getValue());
                check(zh.has(e.getKey()) && !zh.get(e.getKey()).getAsString().isBlank(), e.getKey() + " has no Chinese");
            }
            check(zh.get("commands.pollution.set").getAsString().contains("%s") && zh.get("commands.pollution.get").getAsString().contains("%s"), "a Chinese pollution message lost its %s");

            List<String> keys = new ArrayList<>(), literals = new ArrayList<>();
            flatten(new ToolPreset().getMessage(), keys, literals);
            check(keys.equals(List.of("tool.ability.deactivated")) && literals.isEmpty(), "deactivated message " + keys + " " + literals);
            keys.clear();
            literals.clear();
            flatten(new ToolPreset(IToolAreaAbility.RECURSION, 0, IToolHarvestAbility.SILK, 0).getMessage(), keys, literals);
            check(keys.equals(List.of("tool.ability.enabled", IToolAreaAbility.RECURSION.getName(), IToolHarvestAbility.SILK.getName())), "enabled message keys " + keys);
            check(!literals.contains("]") && literals.contains(" + "), "enabled message literals " + literals + ", the original has no closing bracket");

            List<Component> messages = new ArrayList<>();
            FakePlayer player = capturing(level, "goal33d-texts", messages);
            ContaminationUtil.printDiagnosticData(player);
            check(messages.size() == 4, messages.size() + " digamma diagnostic lines");
            keys.clear();
            literals.clear();
            flatten(messages.get(3), keys, literals);
            check(keys.equals(List.of("digamma.playerRes", "general.na")) && literals.isEmpty(), "digamma resistance line " + keys + " " + literals);

            String[] label = new GenericRecipes.ChanceOutputMulti(new GenericRecipes.ChanceOutput(new ItemStack(Items.STONE), 1), new GenericRecipes.ChanceOutput(new ItemStack(Items.DIRT), 1)).getLabel();
            check(label.length == 3 && label[0].equals(I18nUtil.resolveKey("container.recipe.one_of")) && !label[0].equals("One of:"), "the pool label starts with " + label[0]);

            messages.clear();
            player.moveTo(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
            level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "ntmpollution set soot 5");
            check(messages.size() == 1, "pollution set sent " + messages);
            check(messages.get(0).getContents() instanceof TranslatableContents t && t.getKey().equals("commands.pollution.set") && t.getArgs().length == 1 && t.getArgs()[0].equals(5.0F),
                    "pollution set message " + messages.get(0));
            messages.clear();
            level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "ntmpollution get soot");
            check(com.hbm.config.NtmConfig.COMMON.ENABLE_POLLUTION.get(), "pollution is disabled, the get reply cannot be checked");
            check(messages.size() == 1 && messages.get(0).getContents() instanceof TranslatableContents t && t.getKey().equals("commands.pollution.get")
                    && t.getArgs().length == 1 && t.getArgs()[0].equals(5.0F), "pollution get message " + messages);
            level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "ntmpollution set soot 0");
        }).run();
        passed("language_keys");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 9. dead bush soil

    /**
     * BlockDeadPlant.java:34-36: the original's dead plant stands on grass, dirt, waste_earth, dirt_oily and dirt_dead. The oil bubbles place
     * plant_dead there (OilBubbleFeature.java:185-193, SandOilBubbleFeature.java:220-225); the three NTM soils stay in
     * minecraft:dead_bush_may_place_on so that vanilla dead bushes already standing on dead dirt in existing worlds keep their soil.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_dead_bush", timeoutTicks = 100)
    public static void dead_bush_soil(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Set<String> members = ownMembers(helper, BlockTags.DEAD_BUSH_MAY_PLACE_ON, "block/dead_bush_may_place_on.json");
            check(members.equals(new TreeSet<>(List.of("waste_earth", "dirt_oily", "dirt_dead"))), "hbmsntm dead bush soils " + members);
            BlockPos soil = new BlockPos(4, 1, 4);
            for(Block b : List.of(NtmBlocks.WASTE_EARTH.get(), NtmBlocks.DIRT_OILY.get(), NtmBlocks.DIRT_DEAD.get(), Blocks.DIRT, Blocks.SAND, Blocks.STONE)) {
                helper.setBlock(soil, b);
                boolean survives = Blocks.DEAD_BUSH.defaultBlockState().canSurvive(level, helper.absolutePos(soil.above()));
                check(survives == (b != Blocks.STONE), "a dead bush on " + id(b) + " survives " + survives);
            }
        }).run();
        passed("dead_bush_soil");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 10. explosion decay of the ore tables

    /**
     * 1.7.10 Block.dropBlockAsItemWithChance keeps each dropped item with chance 1 / explosion size; the vanilla explosion_decay function is NEO's
     * form of it (already on depthOreDrop and oreDropNoSilk). The 25 oreDrop tables, the 9 oreDropNoFortune tables and the nether fire ore get it.
     * Explosions of this mod do not read the rule (BlockProcessorStandard keeps or drops the whole stack once), so only vanilla explosions change.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_explosion_decay", timeoutTicks = 200)
    public static void ore_explosion_decay(GameTestHelper helper) {
        guard(() -> {
            List<Block> decaying = List.of(NtmBlocks.ORE_ASBESTOS.get(), NtmBlocks.ORE_ASBESTOS_DEEPSLATE.get(), NtmBlocks.ORE_NITER.get(), NtmBlocks.ORE_NITER_DEEPSLATE.get(),
                    NtmBlocks.ORE_COBALT.get(), NtmBlocks.ORE_COBALT_DEEPSLATE.get(), NtmBlocks.ORE_CINNABAR.get(), NtmBlocks.ORE_CINNABAR_DEEPSLATE.get(), NtmBlocks.ORE_FLUORITE.get(),
                    NtmBlocks.ORE_FLUORITE_DEEPSLATE.get(), NtmBlocks.ORE_LIGNITE.get(), NtmBlocks.ORE_RARE.get(), NtmBlocks.ORE_RARE_DEEPSLATE.get(), NtmBlocks.ORE_SULFUR.get(),
                    NtmBlocks.ORE_SULFUR_DEEPSLATE.get(), NtmBlocks.ORE_NETHER_SULFUR.get(), NtmBlocks.ORE_NETHER_COBALT.get(), NtmBlocks.ORE_NETHER_COAL.get(), NtmBlocks.ORE_COLTAN.get(),
                    NtmBlocks.ORE_GNEISS_RARE.get(), NtmBlocks.ORE_GNEISS_ASBESTOS.get(), NtmBlocks.RESOURCE_MALACHITE.get(), NtmBlocks.WASTE_PLANKS.get(), NtmBlocks.FROZEN_DIRT.get(),
                    NtmBlocks.FROZEN_PLANKS.get(),
                    NtmBlocks.ORE_NETHER_SMOLDERING.get(), NtmBlocks.CLUSTER_IRON.get(), NtmBlocks.CLUSTER_TITANIUM.get(), NtmBlocks.CLUSTER_ALUMINIUM.get(), NtmBlocks.CLUSTER_COPPER.get(),
                    NtmBlocks.FROZEN_GRASS.get(), NtmBlocks.FROZEN_LOG.get(), NtmBlocks.BLOCK_METEOR_COBBLE.get(), NtmBlocks.BLOCK_METEOR_BROKEN.get(),
                    NtmBlocks.ORE_NETHER_FIRE.get());
            check(decaying.size() == 35, decaying.size() + " tables");
            for(Block b : decaying) {
                String table = lootJson(helper, b);
                check(table.contains("\"minecraft:explosion_decay\""), id(b) + " loot has no explosion_decay: " + table);
                check(table.contains("minecraft:silk_touch"), id(b) + " loot lost its silk touch branch: " + table);
            }
            String fire = lootJson(helper, NtmBlocks.ORE_NETHER_FIRE.get());
            check(fire.indexOf("explosion_decay") != fire.lastIndexOf("explosion_decay"), "the nether fire ore decays only one of its two drops: " + fire);

            // ore_lignite drops one lignite; an explosion of radius 4 keeps it 1 time in 4. 2000 blasts, Binomial(2000, 0.25): mean 500, sd 19.4
            BlockPos rel = new BlockPos(4, 1, 4);
            ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
            int kept = 0, blasts = 2000;
            for(int i = 0; i < blasts; i++) {
                Map<Item, Integer> d = drops(helper, rel, NtmBlocks.ORE_LIGNITE.get(), plain, 4.0F);
                check(d.isEmpty() || d.equals(Map.of(NtmItems.LIGNITE.get(), 1)), "ore_lignite blast dropped " + d);
                if(!d.isEmpty()) kept++;
            }
            check(kept >= 420 && kept <= 580, "ore_lignite survived " + kept + " of " + blasts + " radius-4 blasts, expected about 500");
            // without an explosion nothing decays
            for(int i = 0; i < 50; i++) {
                Map<Item, Integer> d = drops(helper, rel, NtmBlocks.ORE_LIGNITE.get(), plain, null);
                check(d.equals(Map.of(NtmItems.LIGNITE.get(), 1)), "ore_lignite mined dropped " + d);
            }
        }).run();
        passed("ore_explosion_decay");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 11. shredder blades

    /**
     * ModItems.java:2724-2725: ItemBlades(400) steel and ItemBlades(500) titanium. CraftingManager.java:338-339: each repairs with two of its
     * plates in the "PIP" row; the titanium one is new (blades_titanium_repaired).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_blades", timeoutTicks = 100)
    public static void shredder_blades(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            check(new ItemStack(NtmItems.BLADES_STEEL.get()).getMaxDamage() == 400, "blades_steel durability " + new ItemStack(NtmItems.BLADES_STEEL.get()).getMaxDamage());
            check(new ItemStack(NtmItems.BLADES_TITANIUM.get()).getMaxDamage() == 500, "blades_titanium durability " + new ItemStack(NtmItems.BLADES_TITANIUM.get()).getMaxDamage());
            record Repair(Item blades, Item plate, String recipe) { }
            for(Repair r : List.of(new Repair(NtmItems.BLADES_STEEL.get(), NtmItems.PLATE_STEEL.get(), "blades_steel_repaired"),
                    new Repair(NtmItems.BLADES_TITANIUM.get(), NtmItems.PLATE_TITANIUM.get(), "blades_titanium_repaired"))) {
                ItemStack worn = new ItemStack(r.blades());
                worn.setDamageValue(worn.getMaxDamage());
                CraftingInput input = CraftingInput.of(3, 1, List.of(new ItemStack(r.plate()), worn, new ItemStack(r.plate())));
                var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
                check(found.isPresent() && found.get().id().equals(rl(r.recipe())), "worn " + id(r.blades()) + " repairs through " + found.map(RecipeHolder::id));
                ItemStack result = found.get().value().assemble(input, level.registryAccess());
                check(result.is(r.blades()) && result.getCount() == 1 && result.getDamageValue() == 0, r.recipe() + " gives " + result + " damage " + result.getDamageValue());
            }
        }).run();
        passed("shredder_blades");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 12. yellowcake map colour

    /** ModBlocks.java:1401 with BlockHazardFalling.java:21-23: block_yellowcake is Material.sand, whose map colour is the sand colour. */
    @GameTest(template = TEMPLATE, batch = "hbm33d_yellowcake", timeoutTicks = 100)
    public static void yellowcake_map_color(GameTestHelper helper) {
        guard(() -> {
            BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
            MapColor color = NtmBlocks.BLOCK_YELLOWCAKE.get().defaultBlockState().getMapColor(helper.getLevel(), pos);
            check(color == MapColor.SAND, "block_yellowcake map colour " + color.id + ", expected sand " + MapColor.SAND.id);
        }).run();
        passed("yellowcake_map_color");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 13. tikite and the dragon

    /** ModBlocks.java:1338 with BlockDragonProof.java:14-16: the ender dragon cannot destroy ore_tikite; the other ores stay breakable. */
    @GameTest(template = TEMPLATE, batch = "hbm33d_tikite", timeoutTicks = 100)
    public static void tikite_dragon_immune(GameTestHelper helper) {
        guard(() -> {
            Set<String> members = ownMembers(helper, BlockTags.DRAGON_IMMUNE, "block/dragon_immune.json");
            check(members.equals(Set.of("ore_tikite")), "hbmsntm dragon immune blocks " + members);
            check(Blocks.OBSIDIAN.defaultBlockState().is(BlockTags.DRAGON_IMMUNE), "the vanilla dragon immune blocks are gone");
        }).run();
        passed("tikite_dragon_immune");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 14. oil pipe

    /** ModBlocks.java:2196 BlockNoDrop (BlockNoDrop.java:16-18): no drop when mined, the block with silk touch (Material.iron: a pickaxe). */
    @GameTest(template = TEMPLATE, batch = "hbm33d_oil_pipe", timeoutTicks = 100)
    public static void oil_pipe_drops(GameTestHelper helper) {
        guard(() -> {
            BlockPos rel = new BlockPos(4, 1, 4);
            Block pipe = NtmBlocks.OIL_PIPE.get();
            check(pipe.getLootTable() != null && !lootJson(helper, pipe).isEmpty(), "oil_pipe has no loot table");
            check(pipe.defaultBlockState().requiresCorrectToolForDrops() && pipe.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), "oil_pipe no longer needs a pickaxe");
            for(ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_PICKAXE))) {
                Map<Item, Integer> d = drops(helper, rel, pipe, tool, null);
                check(d.isEmpty(), "oil_pipe drops " + d + " with " + tool);
            }
            Map<Item, Integer> d = drops(helper, rel, pipe, silkPickaxe(helper.getLevel()), null);
            check(d.equals(Map.of(pipe.asItem(), 1)), "oil_pipe drops " + d + " with silk touch, expected itself");
        }).run();
        passed("oil_pipe_drops");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 15. americium fuel

    /**
     * MineralRecipes.java:167-172: two U-238 billets and a reactor-grade americium billet make 3 americium fuel billets; two reactor-grade americium
     * nuggets and four U-238 nuggets make one; one Am-241 and two Am-242 billets make 3 reactor-grade americium billets; two Am-241 and four
     * Am-242 nuggets make one (:169 and :172 repeat :168 and :171 with the "tiny" names, which are the same nuggets in NEO).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33d_americium", timeoutTicks = 100)
    public static void americium_fuel_recipes(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            record Shapeless(String id, Item result, int count, Map<Item, Integer> inputs) { }
            List<Shapeless> rows = List.of(
                    new Shapeless("billet_americium_fuel_from_billets", NtmItems.BILLET_AMERICIUM_FUEL.get(), 3, Map.of(NtmItems.BILLET_U238.get(), 2, NtmItems.BILLET_AM_MIX.get(), 1)),
                    new Shapeless("billet_americium_fuel_from_nuggets", NtmItems.BILLET_AMERICIUM_FUEL.get(), 1, Map.of(NtmItems.NUGGET_AM_MIX.get(), 2, NtmItems.NUGGET_U238.get(), 4)),
                    new Shapeless("billet_am_mix_from_billets", NtmItems.BILLET_AM_MIX.get(), 3, Map.of(NtmItems.BILLET_AM241.get(), 1, NtmItems.BILLET_AM242.get(), 2)),
                    new Shapeless("billet_am_mix_from_nuggets", NtmItems.BILLET_AM_MIX.get(), 1, Map.of(NtmItems.NUGGET_AM241.get(), 2, NtmItems.NUGGET_AM242.get(), 4)));
            for(Shapeless r : rows) {
                var holder = level.getRecipeManager().byKey(rl(r.id()));
                check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "hbmsntm:" + r.id() + " is missing");
                CraftingRecipe recipe = (CraftingRecipe) holder.get().value();
                Map<Item, Integer> seen = new HashMap<>();
                List<ItemStack> grid = new ArrayList<>();
                for(Ingredient ing : recipe.getIngredients()) {
                    ItemStack[] options = ing.getItems();
                    check(options.length == 1, r.id() + " has an ingredient with " + options.length + " options");
                    seen.merge(options[0].getItem(), 1, Integer::sum);
                    grid.add(options[0].copyWithCount(1));
                }
                check(seen.equals(r.inputs()), r.id() + " takes " + seen + ", expected " + r.inputs());
                ItemStack out = recipe.getResultItem(level.registryAccess());
                check(out.is(r.result()) && out.getCount() == r.count(), r.id() + " gives " + out);
                java.util.Collections.reverse(grid);
                while(grid.size() < 6) grid.add(ItemStack.EMPTY);
                CraftingInput input = CraftingInput.of(3, 2, grid);
                check(recipe.matches(input, level), r.id() + " does not match its own ingredients in another order");
            }
        }).run();
        passed("americium_fuel_recipes");
        helper.succeed();
    }
}
