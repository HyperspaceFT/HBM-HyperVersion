package com.hbm.gametest;

import api.hbm.energymk2.IEnergyReceiverMK2;
import com.hbm.blockentity.machine.rbmk.RBMKConsoleBlockEntity;
import com.hbm.blockentity.machine.rbmk.RBMKControlAutoBlockEntity;
import com.hbm.blockentity.machine.rbmk.RBMKControlManualBlockEntity;
import com.hbm.blocks.bomb.CrashedBombBlock;
import com.hbm.blocks.generic.BarbedWireBlock;
import com.hbm.blocks.generic.BobbleBlock;
import com.hbm.blocks.generic.DeadPlantBlock;
import com.hbm.blocks.generic.OreBasaltBlock;
import com.hbm.blocks.generic.PlushieBlock;
import com.hbm.blocks.machine.NTMAnvilBlock;
import com.hbm.entity.projectile.RBMKDebris;
import com.hbm.entity.projectile.ZirnoxDebris;
import com.hbm.extprop.HbmLivingAttachments;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.items.CastPlateItem;
import com.hbm.items.EnumMultiItem;
import com.hbm.items.IMetaItem;
import com.hbm.items.component.NtmDataComponents;
import com.hbm.items.weapon.MissileItem;
import com.hbm.items.weapon.sedna.BulletConfig;
import com.hbm.items.weapon.sedna.GunBaseNTItem;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.items.weapon.sedna.factory.XFactory12ga;
import com.hbm.items.weapon.sedna.factory.XFactory44;
import com.hbm.items.weapon.sedna.factory.XFactoryCatapult;
import com.hbm.main.CommonEvents;
import com.hbm.main.NuclearTechMod;
import com.hbm.render.anim.AnimationEnums;
import com.hbm.saveddata.satellite.XSatelliteRegistry;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side test for Goal33B: the export of the saved names and shapes the 1.0.0 frozen lists guard beyond the registry names of
 * {@link Goal32DGameTests#frozen_name_export}. Same template and conventions as {@link Goal32DGameTests}; the test has its own batch.
 * <p>
 * Real classes and state: the registered items, blocks, entity types, attachment types and data component types of the running server,
 * the loaded recipe tables, the satellite and bullet config tables, the material registry, and NEO's own command registration.
 * Not evidence: the client, other mods, 1.7.10 itself, and any key a saved object writes only in a state the test does not reach.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33BGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33b]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    /**
     * Enums whose ordinal NEO saves outside an {@link EnumMultiItem}'s META (the enums of the registered EnumMultiItems are found at
     * runtime). Enums saved by name are not listed. SoyuzPronter.SoyuzSkin is left out: it is a client render class, and the Soyuz
     * entity's saved "Skin" int is the rocket item's META 0-2, whose numbers positional-tables.txt [meta:hbmsntm:missile_soyuz] pins; that
     * section cannot tell which skin each number means, because all three sub-items share one description id.
     */
    private static final List<Class<? extends Enum<?>>> SAVED_ORDINAL_ENUMS = List.of(
            // NtmItems.java:1566 and CastPlateItem.java:23, the META of plate_cast and plate_welded
            CastPlateItem.Type.class,
            // CrashedBombBlock.java:99 block state subtype, :117 from the item META
            CrashedBombBlock.DudType.class,
            // OreBasaltBlock.java:31 block state subtype, :49 from the item META
            OreBasaltBlock.BasaltOreType.class,
            // BarbedWireBlock.java:85 block state subtype, :105 from the item META
            BarbedWireBlock.BarbedWireType.class,
            // NTMAnvilBlock.java:91 block state subtype, :117 from the item META
            NTMAnvilBlock.Variant.class,
            // PlushieBlock.java:47 block state subtype, :67 from the item META
            PlushieBlock.PlushieType.class,
            // BobbleBlock.java:39 block state meta, :54 from the item META
            BobbleBlock.BobbleType.class,
            // DeadPlantBlock.java:38 block state subtype, :63 from the item META
            DeadPlantBlock.DeadPlantType.class,
            // RBMKConsoleBlockEntity.java:440 putByte("t" + i)
            RBMKConsoleBlockEntity.ScreenType.class,
            // RBMKControlAutoBlockEntity.java:119 putInt("function")
            RBMKControlAutoBlockEntity.RBMKFunction.class,
            // RBMKControlManualBlockEntity.java:121 putInt("color")
            RBMKControlManualBlockEntity.RBMKColor.class,
            // BatteryBaseBlockEntity.java:159 putByte("Priority"), FlowControlPumpBlockEntity.java:177 and NetworkSeparatorBlockEntity.java:184 putByte("p")
            IEnergyReceiverMK2.ConnectionPriority.class,
            // LaunchPadLargeBlockEntity.java:70 formFactor = ordinal, :286 putInt("FormFactor")
            MissileItem.MissileFormFactor.class,
            // RBMKDebris.java:191 DEB_TYPE = ordinal, DebrisBase.java:41 putInt("debtype")
            RBMKDebris.DebrisType.class,
            // ZirnoxDebris.java:213 DEB_TYPE = ordinal, DebrisBase.java:41 putInt("debtype")
            ZirnoxDebris.DebrisType.class,
            // GunBaseNTItem.java:382 custom data byte "state_" + index
            GunBaseNTItem.GunState.class,
            // GunBaseNTItem.java:399 custom data int "lastanim_" + index
            AnimationEnums.GunAnimation.class);

    /** The classes whose static BulletConfig fields name the bullet configs (GunFactory.init and the factories it calls). */
    private static final List<Class<?>> BULLET_FACTORIES = List.of(GunFactory.class, XFactory12ga.class, XFactory44.class, XFactoryCatapult.class);

    /**
     * Entity types of this mod that cannot be created or saved in the test level, with the reason; they get no section. Empty: every
     * registered type is created by EntityType.create and saved. A type added here needs its reason.
     */
    private static final Map<String, String> ENTITY_EXCLUDED = Map.of();

    /** A value per persistent data component type of this mod, encoded to find the saved shape; a new type needs a sample here. */
    private static final Map<String, Object> COMPONENT_SAMPLES = Map.of(
            "meta", 1,
            "coltan_x", 1,
            "coltan_z", 1,
            "arc_electrode_durability", 1);

    /**
     * Writes to build/migration/frozen-export/ for tools/migration/frozen_check.py, read from the running server:
     * enum-ordinals.txt (the constants by ordinal of every enum of a registered EnumMultiItem and of {@link #SAVED_ORDINAL_ENUMS});
     * positional-tables.txt (the satellite IDs, the material IDs, the index of each default mixer recipe per output fluid, and the META
     * of the sub-items of every other META item; bullet configs are saved by name and their names are hand-listed in
     * save-format-names.txt, so the export only checks that each config is named after the one static field holding it); block-state-properties.txt
     * (every property and its values per block of this mod); machine-recipes.txt (the names of every GenericRecipes set as loaded, so
     * the 528 recipes follow this run's config); commands.txt (every path of the tree NEO's RegisterCommandsEvent handler builds on a
     * fresh dispatcher); nbt-keys.txt (the key paths and tag types of a fresh entity of every type of this mod, of every attachment type
     * with one contamination effect set, and of a sample of every persistent data component type).
     * <p>
     * What it cannot see: a key an entity or attachment writes only in a state the fresh instance does not have (a set custom name, a
     * target, a non-empty optional list); an enum whose ordinal is saved but which is not listed; a META item that lists no sub-items.
     * The test fails when the game directory is not inside the NEO checkout, when it cannot write, when a bullet config is held by no
     * static field of {@link #BULLET_FACTORIES}, by several, or by a field whose name is not the config's name, when an entity type outside {@link #ENTITY_EXCLUDED}
     * cannot be created or saved, when a persistent component type has no sample, and when two sub-items of an item share a META with
     * different names.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33b_frozen_export", timeoutTicks = 100)
    public static void frozen_shape_export(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            HolderLookup.Provider reg = level.registryAccess();
            Path root = FMLPaths.GAMEDIR.get().toAbsolutePath().getParent();
            check(Files.isRegularFile(root.resolve("build.gradle")), "the game directory " + FMLPaths.GAMEDIR.get() + " is not inside the NEO checkout");
            Path out = root.resolve("build/migration/frozen-export");

            Map<String, List<String>> enums = enumOrdinals();
            Map<String, List<String>> tables = positionalTables();
            Map<String, List<String>> properties = blockStateProperties();
            Map<String, List<String>> recipes = machineRecipes();
            Map<String, List<String>> commands = commands(level);
            Map<String, List<String>> nbt = nbtKeys(level, reg);

            try {
                Files.createDirectories(out);
                Files.writeString(out.resolve("enum-ordinals.txt"), sections(enums), StandardCharsets.UTF_8);
                Files.writeString(out.resolve("positional-tables.txt"), sections(tables), StandardCharsets.UTF_8);
                Files.writeString(out.resolve("block-state-properties.txt"), sections(properties), StandardCharsets.UTF_8);
                Files.writeString(out.resolve("machine-recipes.txt"), sections(recipes), StandardCharsets.UTF_8);
                Files.writeString(out.resolve("commands.txt"), sections(commands), StandardCharsets.UTF_8);
                Files.writeString(out.resolve("nbt-keys.txt"), sections(nbt), StandardCharsets.UTF_8);
            } catch(IOException e) {
                throw new IllegalStateException(e);
            }
            LOGGER.info("{} frozen shape export: {} enums, {} positional tables, {} blocks with properties, {} recipe sets, {} command paths, {} NBT sections ({} entity types excluded), to {}",
                    TAG, enums.size(), tables.size(), properties.size(), recipes.size(), commands.get("commands").size(), nbt.size(), ENTITY_EXCLUDED.size(), out);
        }).run();
        passed("frozen_shape_export").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- enum-ordinals.txt

    private static Map<String, List<String>> enumOrdinals() {
        Set<Class<? extends Enum<?>>> classes = new java.util.LinkedHashSet<>();
        for(Item item : BuiltInRegistries.ITEM) {
            if(ours(BuiltInRegistries.ITEM.getKey(item)) && item instanceof EnumMultiItem multi) classes.add(multi.getEnumClass());
        }
        int discovered = classes.size();
        classes.addAll(SAVED_ORDINAL_ENUMS);
        Map<String, List<String>> sections = new TreeMap<>();
        for(Class<? extends Enum<?>> type : classes) {
            List<String> lines = new ArrayList<>();
            for(Enum<?> constant : type.getEnumConstants()) lines.add(constant.ordinal() + " " + constant.name());
            sections.put(type.getName(), lines);
        }
        check(discovered > 0, "no EnumMultiItem of this mod is registered");
        LOGGER.info("{} enum ordinals: {} enums of EnumMultiItems, {} in total", TAG, discovered, sections.size());
        return sections;
    }

    // ---------------------------------------------------------------- positional-tables.txt

    private static Map<String, List<String>> positionalTables() {
        Map<String, List<String>> sections = new TreeMap<>();

        // SatelliteBase.getID is the satellite's ID in XSatelliteRegistry's fixed table; SatelliteSavedData saves it as "sat_id_" + i
        List<String> satellites = new ArrayList<>();
        XSatelliteRegistry.getSatellites().forEach((id, sat) -> satellites.add(id + " " + sat.getSimpleName()));
        check(!satellites.isEmpty(), "no satellite is registered");
        sections.put("satellite", satellites);

        // Magazines save BulletConfig.getName() as "magtype" + index; the frozen names are hand-listed in save-format-names.txt
        // ([string_values:bullet_config]). The runtime id is not saved, so it is not exported; this only checks that each config's
        // name is the name of the one static field holding it.
        Map<BulletConfig, List<String>> fieldNames = new IdentityHashMap<>();
        for(Class<?> factory : BULLET_FACTORIES) {
            for(Field field : factory.getDeclaredFields()) {
                if(!Modifier.isStatic(field.getModifiers()) || !BulletConfig.class.isAssignableFrom(field.getType())) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(null);
                    if(value != null) fieldNames.computeIfAbsent((BulletConfig) value, k -> new ArrayList<>()).add(field.getName());
                } catch(IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        List<String> bullets = new ArrayList<>();
        Set<String> usedNames = new TreeSet<>();
        for(BulletConfig config : BulletConfig.configs) {
            List<String> names = fieldNames.get(config);
            check(names != null, "the bullet config " + config.getName() + " is held by no static field of " + BULLET_FACTORIES.stream().map(Class::getSimpleName).toList());
            check(names.size() == 1, "the bullet config " + config.getName() + " is held by the fields " + names);
            check(names.get(0).equals(config.getName()), "the bullet config held by " + names.get(0) + " is named " + config.getName());
            check(usedNames.add(config.getName()), "two bullet configs are named " + config.getName());
            bullets.add(config.getName());
        }
        check(!bullets.isEmpty(), "no bullet config exists");

        // NTMMaterial.id, saved by foundries, scraps and the material items' META
        List<String> materials = new ArrayList<>();
        for(Map.Entry<Integer, NTMMaterial> entry : new TreeMap<>(Mats.matById).entrySet()) materials.add(entry.getKey() + " " + entry.getValue().names[0]);
        check(!materials.isEmpty(), "no material is registered");
        sections.put("material", materials);

        // MachineMixerBlockEntity saves the index into the output fluid's recipe array ("recipe")
        Map<FluidType, MixerRecipes.MixerRecipe[]> mixer = MixerRecipes.getDefaultRecipes();
        check(!mixer.isEmpty(), "the mixer has no default recipes");
        for(Map.Entry<FluidType, MixerRecipes.MixerRecipe[]> entry : mixer.entrySet()) {
            List<String> lines = new ArrayList<>();
            MixerRecipes.MixerRecipe[] group = entry.getValue();
            for(int i = 0; i < group.length; i++) lines.add(i + " " + mixerInputs(group[i]));
            sections.put("mixer:" + entry.getKey().getInternalName(), lines);
        }

        // items that save a number of their own in META, by the sub-items they list
        int metaItems = 0;
        for(Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if(!ours(id) || !(item instanceof IMetaItem metaItem) || item instanceof EnumMultiItem) continue;
            List<ItemStack> stacks = new ArrayList<>();
            metaItem.getSubItems(item, stacks);
            TreeMap<Integer, String> byMeta = new TreeMap<>();
            for(ItemStack stack : stacks) {
                if(!stack.has(NtmDataComponents.META.get())) continue;
                int meta = MetaHelper.getMeta(stack);
                String name = nameKey(stack);
                String before = byMeta.putIfAbsent(meta, name);
                check(before == null || before.equals(name), id + " lists the META " + meta + " as " + before + " and as " + name);
            }
            if(byMeta.isEmpty()) continue;
            List<String> lines = new ArrayList<>();
            byMeta.forEach((meta, name) -> lines.add(meta + " " + name));
            sections.put("meta:" + id, lines);
            metaItems++;
        }
        LOGGER.info("{} positional tables: {} satellites, {} bullet configs, {} materials, {} mixer outputs, {} META items", TAG, satellites.size(), bullets.size(), materials.size(), mixer.size(), metaItems);
        return sections;
    }

    private static String mixerInputs(MixerRecipes.MixerRecipe recipe) {
        List<String> parts = new ArrayList<>();
        for(FluidStack fluid : new FluidStack[] { recipe.input1(), recipe.input2() }) {
            // the fluid alone names the recipe; its amount is balance, not part of the saved index
            parts.add(fluid == null ? "-" : fluid.type.getInternalName());
        }
        parts.add(recipe.solidInput() == null ? "-" : ((MixerRecipes.SolidInput) recipe.solidInput()).toJson().toString());
        return String.join(" + ", parts);
    }

    /** The stack's description id, followed by the keys of the translatable arguments of its name (bolts and wires name their material so). */
    private static String nameKey(ItemStack stack) {
        StringBuilder sb = new StringBuilder(stack.getDescriptionId());
        Component name = stack.getItem().getName(stack);
        if(name.getContents() instanceof TranslatableContents t) {
            for(Object arg : t.getArgs()) {
                if(arg instanceof Component c && c.getContents() instanceof TranslatableContents a) sb.append(' ').append(a.getKey());
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- block-state-properties.txt

    private static Map<String, List<String>> blockStateProperties() {
        Map<String, List<String>> sections = new TreeMap<>();
        for(Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if(!ours(id) || block.getStateDefinition().getProperties().isEmpty()) continue;
            List<Property<?>> props = new ArrayList<>(block.getStateDefinition().getProperties());
            props.sort(Comparator.comparing(Property::getName));
            List<String> lines = new ArrayList<>();
            for(Property<?> prop : props) {
                List<String> values = new ArrayList<>();
                for(Comparable<?> value : prop.getPossibleValues()) values.add(valueName(prop, value));
                lines.add(prop.getName() + "=" + String.join(",", values));
            }
            sections.put(id.toString(), lines);
        }
        check(!sections.isEmpty(), "no block of this mod has state properties");
        return sections;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static String valueName(Property property, Comparable value) {
        return property.getName(value);
    }

    // ---------------------------------------------------------------- machine-recipes.txt

    private static Map<String, List<String>> machineRecipes() {
        Map<String, List<String>> sections = new TreeMap<>();
        for(SerializableRecipe handler : SerializableRecipe.recipeHandlers) {
            if(!(handler instanceof GenericRecipes<?> generic)) continue;
            String file = handler.getFileName();
            String name = file == null || file.isEmpty() ? handler.getClass().getSimpleName() : file.endsWith(".json") ? file.substring(0, file.length() - 5) : file;
            check(!sections.containsKey(name), "two recipe sets are named " + name);
            check(!generic.recipeNameMap.isEmpty(), "the recipe set " + name + " holds no recipe");
            sections.put(name, new ArrayList<>(new TreeSet<>(generic.recipeNameMap.keySet())));
        }
        check(!sections.isEmpty(), "no GenericRecipes set is registered");
        return sections;
    }

    // ---------------------------------------------------------------- commands.txt

    private static Map<String, List<String>> commands(ServerLevel level) {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        CommonEvents.registerCommands(new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.DEDICATED, Commands.createValidationContext(level.registryAccess())));
        Set<String> paths = new TreeSet<>();
        commandPaths(dispatcher.getRoot(), "", paths);
        check(!paths.isEmpty(), "NEO's command registration added no command");
        return Map.of("commands", new ArrayList<>(paths));
    }

    /** Children only: a redirect is not followed, so its target's paths appear once, under their own literal. */
    private static void commandPaths(CommandNode<CommandSourceStack> node, String prefix, Set<String> paths) {
        for(CommandNode<CommandSourceStack> child : node.getChildren()) {
            String part = child instanceof ArgumentCommandNode ? "<" + child.getName() + ">" : child.getName();
            String path = prefix.isEmpty() ? part : prefix + " " + part;
            paths.add(path);
            commandPaths(child, path, paths);
        }
    }

    // ---------------------------------------------------------------- nbt-keys.txt

    private static Map<String, List<String>> nbtKeys(ServerLevel level, HolderLookup.Provider reg) {
        Map<String, List<String>> sections = new TreeMap<>();

        List<String> failures = new ArrayList<>();
        int excluded = 0;
        for(EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if(!ours(id)) continue;
            if(ENTITY_EXCLUDED.containsKey(id.getPath())) {
                excluded++;
                continue;
            }
            try {
                Entity entity = type.create(level);
                if(entity == null) {
                    failures.add(id + ": EntityType.create made no instance");
                    continue;
                }
                Set<String> keys = new TreeSet<>();
                keyPaths(entity.saveWithoutId(new CompoundTag()), "", keys);
                sections.put("entity:" + id, new ArrayList<>(keys));
            } catch(RuntimeException e) {
                failures.add(id + ": " + e);
            }
        }
        for(String f : failures) LOGGER.info("{} entity export failure: {}", TAG, f);
        check(failures.isEmpty(), failures.size() + " entity types could not be created or saved; add them to ENTITY_EXCLUDED with a reason or reach them. First: " + (failures.isEmpty() ? "" : failures.get(0)));
        LOGGER.info("{} NBT keys: {} entity types exported, {} excluded", TAG, sections.size(), excluded);

        // every attachment type on one fresh holder, with a contamination effect so the living attachment writes its cont_<i> keys
        FakePlayer holder = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "goal33b-test"));
        List<ResourceLocation> attachmentIds = new ArrayList<>();
        for(AttachmentType<?> type : NeoForgeRegistries.ATTACHMENT_TYPES) {
            ResourceLocation id = NeoForgeRegistries.ATTACHMENT_TYPES.getKey(type);
            if(!ours(id)) continue;
            holder.getData(type);
            attachmentIds.add(id);
        }
        HbmLivingAttachments.addCont(holder, new HbmLivingAttachments.ContaminationEffect(10F, 200, true));
        CompoundTag attachments = holder.serializeAttachments(reg);
        for(ResourceLocation id : attachmentIds) {
            Tag tag = attachments == null ? null : attachments.get(id.toString());
            if(tag == null) {
                // no serializer, or a serializer that failed (NeoForge logs and skips it): either way nothing of it is saved
                LOGGER.info("{} the attachment {} is not serialized", TAG, id);
                continue;
            }
            sections.put("attachment:" + id, shape(tag));
        }

        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, reg);
        for(DataComponentType<?> type : BuiltInRegistries.DATA_COMPONENT_TYPE) {
            ResourceLocation id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if(!ours(id)) continue;
            if(type.codec() == null) {
                LOGGER.info("{} the data component {} is not persistent", TAG, id);
                continue;
            }
            Object sample = COMPONENT_SAMPLES.get(id.getPath());
            check(sample != null, "the data component " + id + " has no sample value in COMPONENT_SAMPLES");
            @SuppressWarnings("unchecked") Codec<Object> codec = (Codec<Object>) type.codec();
            sections.put("data_component:" + id, shape(codec.encodeStart(ops, sample).getOrThrow()));
        }
        return sections;
    }

    /** The key paths of a compound, or the one line "value <type>" for any other tag. */
    private static List<String> shape(Tag tag) {
        Set<String> keys = new TreeSet<>();
        if(tag instanceof CompoundTag) keyPaths(tag, "", keys);
        else keys.add("value " + typeName(tag));
        return new ArrayList<>(keys);
    }

    /**
     * Adds "path type" for every key under {@code tag}: "." joins the keys of nested compounds, "[]" stands for the elements of a list
     * (the union over the elements; a list of compounds gives "X list" and "X[].k type", a list of other tags "X list" and "X[] type").
     * Shared with {@link Goal32DGameTests#block_entity_round_trip}.
     */
    static void keyPaths(Tag tag, String path, Set<String> out) {
        if(tag instanceof CompoundTag compound) {
            for(String key : compound.getAllKeys()) {
                String keyPath = path.isEmpty() ? key : path + "." + key;
                Tag child = compound.get(key);
                out.add(keyPath + " " + typeName(child));
                elements(child, keyPath, out);
            }
        }
    }

    private static void elements(Tag tag, String path, Set<String> out) {
        if(tag instanceof CompoundTag) {
            keyPaths(tag, path, out);
        } else if(tag instanceof ListTag list) {
            for(Tag element : list) {
                if(!(element instanceof CompoundTag)) out.add(path + "[] " + typeName(element));
                elements(element, path + "[]", out);
            }
        }
    }

    private static String typeName(Tag tag) {
        return switch(tag.getId()) {
            case Tag.TAG_BYTE -> "byte";
            case Tag.TAG_SHORT -> "short";
            case Tag.TAG_INT -> "int";
            case Tag.TAG_LONG -> "long";
            case Tag.TAG_FLOAT -> "float";
            case Tag.TAG_DOUBLE -> "double";
            case Tag.TAG_BYTE_ARRAY -> "byte_array";
            case Tag.TAG_STRING -> "string";
            case Tag.TAG_LIST -> "list";
            case Tag.TAG_COMPOUND -> "compound";
            case Tag.TAG_INT_ARRAY -> "int_array";
            case Tag.TAG_LONG_ARRAY -> "long_array";
            default -> throw new IllegalStateException("unknown tag type " + tag.getId());
        };
    }

    // ---------------------------------------------------------------- helpers

    private static boolean ours(ResourceLocation id) {
        return id != null && NuclearTechMod.MODID.equals(id.getNamespace());
    }

    private static String sections(Map<String, List<String>> sections) {
        StringBuilder sb = new StringBuilder();
        for(Map.Entry<String, List<String>> e : new TreeMap<>(sections).entrySet()) {
            sb.append('[').append(e.getKey()).append("]\n");
            for(String line : e.getValue()) sb.append(line).append('\n');
            sb.append('\n');
        }
        return sb.toString();
    }
}
