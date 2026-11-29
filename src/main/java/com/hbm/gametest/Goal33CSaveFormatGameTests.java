package com.hbm.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.SellafieldSlakedBlock;
import com.hbm.config.FalloutConfigJSON;
import com.hbm.config.FalloutConfigJSON.FalloutEntry;
import com.hbm.extprop.HbmLivingAttachments;
import com.hbm.items.NtmItems;
import com.hbm.items.weapon.sedna.BulletConfig;
import com.hbm.items.weapon.sedna.GunBaseNTItem;
import com.hbm.items.weapon.sedna.mags.IMagazine;
import com.hbm.items.weapon.sedna.mags.MagazineSingleTypeBase;
import com.hbm.main.NuclearTechMod;
import com.hbm.saveddata.SatelliteSavedData;
import com.hbm.saveddata.satellite.SatelliteBase;
import com.hbm.saveddata.satellite.SatelliteDeathRay;
import com.hbm.saveddata.satellite.SatelliteDetector;
import com.hbm.saveddata.satellite.SatelliteHorizons;
import com.hbm.saveddata.satellite.SatelliteMapper;
import com.hbm.saveddata.satellite.SatellitePrecisionLaser;
import com.hbm.saveddata.satellite.SatelliteRadar;
import com.hbm.saveddata.satellite.SatelliteRelay;
import com.hbm.saveddata.satellite.SatelliteResonator;
import com.hbm.saveddata.satellite.SatelliteScanner;
import com.hbm.saveddata.satellite.XSatelliteRegistry;
import com.hbm.util.Tuple.Pair;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for Goal33C: the four save formats changed before 1.0.0 (satellite IDs, magazine bullet types, hbmFallout.json
 * entries and the contamination effect of the living attachment). Same template and conventions as {@link Goal33BGameTests}; every
 * test has its own batch.
 * <p>
 * Real classes and state: the registered satellite table, SatelliteSavedData save/load, the registered 12 gauge gun and its magazine,
 * ItemStack save/parse with the level's registry access, the bullet config table, FalloutConfigJSON's default entries, JSON reader and
 * eval on real blocks in the test level, and ContaminationEffect save/load. Not evidence: the client, saved worlds written by earlier
 * versions, a real hbmFallout.json in a config directory, and the fallout of an actual explosion.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33CSaveFormatGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33c-save]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    // ---------------------------------------------------------------- satellites

    /** Original XSatelliteRegistry.java:23-36 without 6 (SatelliteMiner), 7 (SatelliteLunarMiner), 11, 12 and 13, which are not ported. */
    private static Map<Integer, Class<? extends SatelliteBase>> expectedSatellites() {
        Map<Integer, Class<? extends SatelliteBase>> map = new LinkedHashMap<>();
        map.put(0, SatelliteMapper.class);          // XSatelliteRegistry.java:23
        map.put(1, SatelliteScanner.class);         // :24
        map.put(2, SatelliteRadar.class);           // :25
        map.put(3, SatelliteDeathRay.class);        // :26
        map.put(4, SatelliteResonator.class);       // :27
        map.put(5, SatelliteRelay.class);           // :28
        map.put(8, SatelliteHorizons.class);        // :31
        map.put(9, SatellitePrecisionLaser.class);  // :32
        map.put(10, SatelliteDetector.class);       // :33
        return map;
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_satellite_table", timeoutTicks = 100)
    public static void satellite_id_table(GameTestHelper helper) {
        guard(() -> {
            Map<Integer, Class<? extends SatelliteBase>> expected = expectedSatellites();
            // original XSatelliteRegistry.java:23-36: the ID table
            check(XSatelliteRegistry.getSatellites().equals(expected), "satellite table " + XSatelliteRegistry.getSatellites() + ", expected " + expected);
            for(Map.Entry<Integer, Class<? extends SatelliteBase>> entry : expected.entrySet()) {
                // original SatelliteBase.java:46-47: getID is the table key of the class
                SatelliteBase sat = newSatellite(entry.getValue());
                check(sat.getID() == entry.getKey(), entry.getValue().getSimpleName() + ".getID() " + sat.getID() + ", expected " + entry.getKey());
                check(XSatelliteRegistry.getId(entry.getValue()) == entry.getKey(), "getId(" + entry.getValue().getSimpleName() + ") " + XSatelliteRegistry.getId(entry.getValue()));
            }
        }).run();
        passed("satellite_id_table").run();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_satellite_roundtrip", timeoutTicks = 100)
    public static void satellite_saved_data_roundtrip(GameTestHelper helper) {
        guard(() -> {
            HolderLookup.Provider reg = helper.getLevel().registryAccess();
            SatelliteSavedData data = new SatelliteSavedData();
            Map<Integer, Integer> idByFreq = new LinkedHashMap<>();
            for(Map.Entry<Integer, Class<? extends SatelliteBase>> entry : expectedSatellites().entrySet()) {
                SatelliteBase sat = newSatellite(entry.getValue());
                sat.targetX = 100 + entry.getKey();
                sat.targetZ = -200 - entry.getKey();
                int freq = 1000 + entry.getKey() * 7;
                data.sats.put(freq, sat);
                idByFreq.put(freq, entry.getKey());
            }
            CompoundTag tag = data.save(new CompoundTag(), reg);

            // original SatelliteSavedData.java:49-63: satCount, then sat_id_i / sat_data_i / sat_freq_i
            check(tag.getInt("satCount") == idByFreq.size(), "satCount " + tag.getInt("satCount") + ", expected " + idByFreq.size());
            for(int i = 0; i < idByFreq.size(); i++) {
                int freq = tag.getInt("sat_freq_" + i);
                check(idByFreq.containsKey(freq), "sat_freq_" + i + " " + freq + " is not a saved frequency");
                check(tag.getInt("sat_id_" + i) == idByFreq.get(freq), "sat_id_" + i + " " + tag.getInt("sat_id_" + i) + " on frequency " + freq + ", expected " + idByFreq.get(freq));
                check(tag.get("sat_data_" + i) instanceof CompoundTag, "sat_data_" + i + " is not a compound");
            }

            // original SatelliteSavedData.java:36-46: load creates each satellite from its ID on its frequency
            SatelliteSavedData loaded = SatelliteSavedData.load(tag, reg);
            check(loaded.sats.keySet().equals(idByFreq.keySet()), "loaded frequencies " + loaded.sats.keySet() + ", expected " + idByFreq.keySet());
            Map<Integer, Class<? extends SatelliteBase>> expected = expectedSatellites();
            for(Map.Entry<Integer, Integer> entry : idByFreq.entrySet()) {
                SatelliteBase sat = loaded.sats.get(entry.getKey());
                check(sat.getClass() == expected.get(entry.getValue()), "frequency " + entry.getKey() + " loaded " + sat.getClass().getSimpleName() + ", expected " + expected.get(entry.getValue()).getSimpleName());
                check(sat.getID() == entry.getValue(), "frequency " + entry.getKey() + " loaded ID " + sat.getID());
                // original SatelliteBase.java:59-60,83 saves the target; SatelliteHorizons does not (original SatelliteHorizons.java:51-58 saves only "used")
                if(sat.getClass() != SatelliteHorizons.class) {
                    check(sat.targetX == 100 + entry.getValue() && sat.targetZ == -200 - entry.getValue(), "frequency " + entry.getKey() + " target " + sat.targetX + " / " + sat.targetZ);
                }
            }
            CompoundTag again = loaded.save(new CompoundTag(), reg);
            check(again.equals(tag), "the reloaded data saves differently: " + again + " vs " + tag);
        }).run();
        passed("satellite_saved_data_roundtrip").run();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_satellite_unknown", timeoutTicks = 100)
    public static void satellite_unknown_ids_skipped(GameTestHelper helper) {
        guard(() -> {
            HolderLookup.Provider reg = helper.getLevel().registryAccess();
            // IDs 6, 7 and 11 are the original's unported satellites (XSatelliteRegistry.java:29,30,34); 0 and 10 are ported (:23,:33)
            int[] ids = { 6, 0, 7, 10, 11 };
            CompoundTag tag = new CompoundTag();
            tag.putInt("satCount", ids.length);
            for(int i = 0; i < ids.length; i++) {
                CompoundTag satData = new CompoundTag();
                satData.putInt("targetX", 10 + i);
                satData.putInt("targetZ", 20 + i);
                satData.putString("tx", "");
                tag.putInt("sat_id_" + i, ids[i]);
                tag.put("sat_data_" + i, satData);
                tag.putInt("sat_freq_" + i, 500 + i);
            }
            SatelliteSavedData loaded = SatelliteSavedData.load(tag, reg);
            check(loaded.sats.keySet().equals(Set.of(501, 503)), "loaded frequencies " + loaded.sats.keySet() + ", expected [501, 503]");
            check(loaded.sats.get(501) instanceof SatelliteMapper && loaded.sats.get(501).targetX == 11, "frequency 501: " + loaded.sats.get(501));
            check(loaded.sats.get(503) instanceof SatelliteDetector && loaded.sats.get(503).targetX == 13, "frequency 503: " + loaded.sats.get(503));
        }).run();
        passed("satellite_unknown_ids_skipped").run();
        helper.succeed();
    }

    private static SatelliteBase newSatellite(Class<? extends SatelliteBase> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch(ReflectiveOperationException e) {
            throw new IllegalStateException("cannot create " + type.getSimpleName(), e);
        }
    }

    // ---------------------------------------------------------------- bullets

    /** The magazine of gun_maresleg, original XFactory12ga.java:324-328: MagazineSingleReload(0, 6) with every 12 gauge config of :307. */
    private static MagazineSingleTypeBase maresleg(ItemStack stack) {
        GunBaseNTItem gun = (GunBaseNTItem) NtmItems.GUN_MARESLEG.get();
        IMagazine<?> mag = gun.getConfig(stack, 0).getReceivers(stack)[0].getMagazine(stack);
        check(mag instanceof MagazineSingleTypeBase, "gun_maresleg's magazine is " + mag);
        MagazineSingleTypeBase single = (MagazineSingleTypeBase) mag;
        check(single.acceptedBullets.size() > 1, "gun_maresleg's magazine accepts " + single.acceptedBullets.size() + " configs");
        return single;
    }

    private static ItemStack roundTrip(ItemStack stack, HolderLookup.Provider reg) {
        Tag saved = stack.save(reg);
        return ItemStack.parse(reg, saved).orElseThrow(() -> new IllegalStateException("cannot parse " + saved));
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_bullet_name", timeoutTicks = 100)
    public static void bullet_type_saved_by_name(GameTestHelper helper) {
        guard(() -> {
            HolderLookup.Provider reg = helper.getLevel().registryAccess();
            ItemStack stack = new ItemStack(NtmItems.GUN_MARESLEG.get());
            MagazineSingleTypeBase mag = maresleg(stack);
            String key = MagazineSingleTypeBase.KEY_MAG_TYPE + mag.index;
            for(int i = 1; i < mag.acceptedBullets.size(); i++) {
                BulletConfig config = mag.acceptedBullets.get(i);
                // original MagazineSingleTypeBase.java:51-54 setType, :40-47 getType: the type set is the type read back
                mag.setType(stack, config);
                ItemStack parsed = roundTrip(stack, reg);
                MagazineSingleTypeBase parsedMag = maresleg(parsed);
                check(parsedMag.getType(parsed, null) == config, "accepted config " + i + " " + config.getName() + " came back as " + parsedMag.getType(parsed, null).getName());
                CompoundTag custom = parsed.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
                // NEO saves the name under the original's key "magtype" + index (original :21, :240-241 saved the runtime int ID)
                check(custom.contains(key, Tag.TAG_STRING) && custom.getString(key).equals(config.getName()), key + " is " + custom.get(key) + ", expected \"" + config.getName() + "\"");
            }
        }).run();
        passed("bullet_type_saved_by_name").run();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_bullet_fallback", timeoutTicks = 100)
    public static void bullet_type_fallback(GameTestHelper helper) {
        guard(() -> {
            HolderLookup.Provider reg = helper.getLevel().registryAccess();
            MagazineSingleTypeBase mag = maresleg(new ItemStack(NtmItems.GUN_MARESLEG.get()));
            BulletConfig first = mag.acceptedBullets.get(0);
            String key = MagazineSingleTypeBase.KEY_MAG_TYPE + mag.index;

            // original MagazineSingleTypeBase.java:44-45: a type the magazine does not accept reads as its first accepted config
            CompoundTag unknown = new CompoundTag();
            unknown.putString(key, "hbm33c_no_such_config");
            CompoundTag oldInt = new CompoundTag();
            oldInt.putInt(key, 3);
            CompoundTag foreign = new CompoundTag();
            BulletConfig notAccepted = BulletConfig.configs.stream().filter(c -> !mag.acceptedBullets.contains(c)).findFirst().orElse(null);
            check(notAccepted != null, "every bullet config is accepted by the 12 gauge magazine");
            foreign.putString(key, notAccepted.getName());

            Map<String, CompoundTag> cases = new LinkedHashMap<>();
            cases.put("unknown name", unknown);
            cases.put("old int", oldInt);
            cases.put("config not accepted", foreign);
            cases.put("missing", null);
            for(Map.Entry<String, CompoundTag> c : cases.entrySet()) {
                ItemStack stack = new ItemStack(NtmItems.GUN_MARESLEG.get());
                if(c.getValue() != null) stack.set(DataComponents.CUSTOM_DATA, CustomData.of(c.getValue()));
                ItemStack parsed = roundTrip(stack, reg);
                BulletConfig type = maresleg(parsed).getType(parsed, null);
                check(type == first, c.getKey() + ": type " + (type == null ? "null" : type.getName()) + ", expected the first accepted config " + first.getName());
            }
        }).run();
        passed("bullet_type_fallback").run();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_bullet_names", timeoutTicks = 100)
    public static void bullet_config_names(GameTestHelper helper) {
        guard(() -> {
            int before = BulletConfig.configs.size();
            boolean threw = false;
            try {
                new BulletConfig("g12");
            } catch(IllegalStateException e) {
                threw = true;
            }
            check(threw, "new BulletConfig(\"g12\") did not throw IllegalStateException");
            check(BulletConfig.configs.size() == before, "the duplicate registered a config: " + before + " -> " + BulletConfig.configs.size());

            Set<String> names = new HashSet<>();
            for(BulletConfig config : BulletConfig.configs) {
                String name = config.getName();
                check(name != null && !name.isEmpty(), "config " + BulletConfig.configs.indexOf(config) + " has no name");
                check(names.add(name), "bullet config name " + name + " is used twice");
                check(BulletConfig.getByName(name) == config, "getByName(" + name + ") is another config");
            }
            LOGGER.info("{} {} bullet configs, all named uniquely", TAG, names.size());
        }).run();
        passed("bullet_config_names").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- hbmFallout.json

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_roundtrip", timeoutTicks = 100)
    public static void fallout_default_entries_roundtrip(GameTestHelper helper) {
        guard(() -> {
            List<FalloutEntry> defaults = FalloutConfigJSON.defaultEntries();
            check(!defaults.isEmpty(), "no default fallout entries");
            for(int i = 0; i < defaults.size(); i++) {
                FalloutEntry entry = defaults.get(i);
                FalloutEntry read = FalloutEntry.readEntry(entry.toJson());
                check(entry.equals(read), "default entry " + i + " " + entry.toJson() + " reads back as " + (read == null ? "null" : read.toJson()));
                check(entry.hashCode() == read.hashCode(), "default entry " + i + " hash differs after the round trip");
            }
            LOGGER.info("{} {} default fallout entries round-trip", TAG, defaults.size());
        }).run();
        passed("fallout_default_entries_roundtrip").run();
        helper.succeed();
    }

    private static FalloutEntry defaultEntry(String matchesBlock, double maxDist) {
        for(FalloutEntry entry : FalloutConfigJSON.defaultEntries()) {
            com.google.gson.JsonObject json = entry.toJson();
            if(!json.has("matchesBlock") || !json.get("matchesBlock").getAsString().equals(matchesBlock)) continue;
            double max = json.has("maximumDistancePercent") ? json.get("maximumDistancePercent").getAsDouble() : 100D;
            if(max == maxDist) return entry;
        }
        throw new IllegalStateException("no default fallout entry matches " + matchesBlock + " up to " + maxDist);
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_states", timeoutTicks = 100)
    public static void fallout_default_entries_match_states(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            for(int x = 1; x <= 5; x += 2) helper.setBlock(new BlockPos(x, 1, 1), Blocks.STONE.defaultBlockState());

            BlockPos snowPos = new BlockPos(1, 2, 1);
            BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3);
            BlockPos grassPos = new BlockPos(3, 2, 1);
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, true);
            BlockPos stemPos = new BlockPos(5, 2, 1);
            BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState().setValue(HugeMushroomBlock.UP, false).setValue(HugeMushroomBlock.DOWN, false);
            check(snow != snow.getBlock().defaultBlockState() && grass != grass.getBlock().defaultBlockState() && stem != stem.getBlock().defaultBlockState(), "a sample state is the default state");
            helper.setBlock(snowPos, snow);
            helper.setBlock(grassPos, grass);
            helper.setBlock(stemPos, stem);
            check(helper.getBlockState(snowPos) == snow && helper.getBlockState(grassPos) == grass && helper.getBlockState(stemPos) == stem,
                    "the samples did not stay placed: " + helper.getBlockState(snowPos) + ", " + helper.getBlockState(grassPos) + ", " + helper.getBlockState(stemPos));

            // original FalloutConfigJSON.java:65: snow layers of any height turn to air within 65
            FalloutEntry snowEntry = defaultEntry("minecraft:snow", 65D);
            check(snowEntry.eval(level, helper.absolutePos(snowPos), snow, 1D), "the snow entry did not convert 3-layer snow");
            check(helper.getBlockState(snowPos).isAir(), "3-layer snow became " + helper.getBlockState(snowPos) + ", expected air");

            // original FalloutConfigJSON.java:86-87,102: i = 1 (max 5) turns grass into sellafield_slaked meta m = 10 - 1 = 9
            FalloutEntry grassEntry = defaultEntry("minecraft:grass_block", 5D);
            check(grassEntry.eval(level, helper.absolutePos(grassPos), grass, 1D), "the grass entry did not convert snowy grass");
            BlockState grassAfter = helper.getBlockState(grassPos);
            check(grassAfter.is(NtmBlocks.SELLAFIELD_SLAKED.get()) && grassAfter.getValue(SellafieldSlakedBlock.COLOR_LEVEL) == 9, "snowy grass became " + grassAfter + ", expected sellafield_slaked color_level 9");

            // original FalloutConfigJSON.java:61-62: the stem (mushroom block meta 10) turns into waste_log within 65
            FalloutEntry stemEntry = defaultEntry("minecraft:mushroom_stem", 65D);
            check(stemEntry.eval(level, helper.absolutePos(stemPos), stem, 1D), "the stem entry did not convert a stem with faces up/down off");
            check(helper.getBlockState(stemPos).is(NtmBlocks.WASTE_LOG.get()), "the stem became " + helper.getBlockState(stemPos) + ", expected waste_log");
        }).run();
        passed("fallout_default_entries_match_states").run();
        helper.succeed();
    }

    private static final String BAD_AND_GOOD_ENTRIES = """
            [
              {"matchesBlock": "hbmsntm:hbm33c_no_such_block", "primarySubstitution": [["minecraft:air", 1]]},
              {"matchesBlock": "minecraft:snow[layers=99]", "primarySubstitution": [["minecraft:air", 1]]},
              {"matchesBlock": "minecraft:snow[colour=red]", "primarySubstitution": [["minecraft:air", 1]]},
              {"matchesBlock": "minecraft:clay", "primarySubstitution": [["minecraft:air", 1]], "maximumDistancePercent": "NaN"},
              {"matchesBlock": "minecraft:clay", "primarySubstitution": [["minecraft:air", 1]], "chance": "Infinity"},
              {"matchesBlock": "minecraft:snow[layers=3]", "primarySubstitution": [["minecraft:air", 1]], "maximumDistancePercent": 50.0},
              {"matchesBlock": "minecraft:clay", "primarySubstitution": [["minecraft:terracotta", 1]]}
            ]
            """;

    @SuppressWarnings("unchecked")
    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_bad_entries", timeoutTicks = 100)
    public static void fallout_bad_entries_skipped(GameTestHelper helper) {
        guard(() -> {
            JsonArray array = JsonParser.parseString(BAD_AND_GOOD_ENTRIES).getAsJsonArray();
            List<FalloutEntry> expectedValid = List.of(
                    new FalloutEntry().mB(Blocks.SNOW, Map.<Property<?>, Comparable<?>>of(SnowLayerBlock.LAYERS, 3)).prim(new Pair<>(Blocks.AIR.defaultBlockState(), 1)).max(50D),
                    new FalloutEntry().mB(Blocks.CLAY).prim(new Pair<>(Blocks.TERRACOTTA.defaultBlockState(), 1)));
            for(int i = 0; i < array.size(); i++) {
                FalloutEntry read = FalloutEntry.readEntry(array.get(i));
                if(i < 5) check(read == null, "bad entry " + i + " " + array.get(i) + " was read as " + (read == null ? null : read.toJson()));
                else check(expectedValid.get(i - 5).equals(read), "valid entry " + i + " " + array.get(i) + " was read as " + (read == null ? "null" : read.toJson()));
            }

            Path root = FMLPaths.GAMEDIR.get().toAbsolutePath().getParent();
            check(Files.isRegularFile(root.resolve("build.gradle")), "the game directory " + FMLPaths.GAMEDIR.get() + " is not inside the NEO checkout");
            Path file = root.resolve("build/migration/verifier/goal33c-save/hbmFallout-bad-entries.json");
            List<FalloutEntry> conf;
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "{\"entries\": " + BAD_AND_GOOD_ENTRIES + "}", StandardCharsets.UTF_8);
                // reflection as the task allows: readConfig(File) is the private reader of hbmFallout.json
                Method readConfig = FalloutConfigJSON.class.getDeclaredMethod("readConfig", File.class);
                readConfig.setAccessible(true);
                conf = (List<FalloutEntry>) readConfig.invoke(null, file.toFile());
            } catch(IOException | ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            check(conf != null, "readConfig returned null for " + file);
            check(conf.equals(expectedValid), "readConfig kept " + conf.size() + " entries " + describe(conf) + ", expected " + describe(expectedValid));
        }).run();
        passed("fallout_bad_entries_skipped").run();
        helper.succeed();
    }

    private static List<String> describe(List<FalloutEntry> entries) {
        List<String> out = new ArrayList<>();
        for(FalloutEntry entry : entries) out.add(entry.toJson().toString());
        return out;
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_substitution", timeoutTicks = 100)
    public static void fallout_substitution_states(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            for(int x = 1; x <= 5; x += 2) {
                helper.setBlock(new BlockPos(x, 1, 1), Blocks.STONE.defaultBlockState());
                helper.setBlock(new BlockPos(x, 2, 1), Blocks.CLAY.defaultBlockState());
            }
            BlockState clay = Blocks.CLAY.defaultBlockState();

            // a single non-default substitution state is placed in full (original FalloutConfigJSON.java:227 setBlock with block and meta)
            FalloutEntry single = readOrFail("{\"matchesBlock\": \"minecraft:clay\", \"primarySubstitution\": [[\"minecraft:snow[layers=5]\", 1]]}");
            BlockPos a = new BlockPos(1, 2, 1);
            check(single.eval(level, helper.absolutePos(a), clay, 1D), "the snow[layers=5] entry did not convert clay");
            BlockState placedA = helper.getBlockState(a);
            check(placedA.is(Blocks.SNOW) && placedA.getValue(SnowLayerBlock.LAYERS) == 5, "clay became " + placedA + ", expected snow layers=5");

            // a weighted array (original FalloutConfigJSON.java:234-253 chooseRandomOutcome) places one of its states
            FalloutEntry weighted = readOrFail("{\"matchesBlock\": \"minecraft:clay\", \"primarySubstitution\": [[\"hbmsntm:sellafield_slaked[color_level=4]\", 1], [\"hbmsntm:sellafield_slaked[color_level=6]\", 3]]}");
            BlockPos b = new BlockPos(3, 2, 1);
            check(weighted.eval(level, helper.absolutePos(b), clay, 1D), "the weighted entry did not convert clay");
            BlockState placedB = helper.getBlockState(b);
            check(placedB.is(NtmBlocks.SELLAFIELD_SLAKED.get()) && (placedB.getValue(SellafieldSlakedBlock.COLOR_LEVEL) == 4 || placedB.getValue(SellafieldSlakedBlock.COLOR_LEVEL) == 6),
                    "clay became " + placedB + ", expected sellafield_slaked color_level 4 or 6");

            // an unreadable element drops only that element; the entry keeps and places the readable one
            FalloutEntry partial = readOrFail("{\"matchesBlock\": \"minecraft:clay\", \"primarySubstitution\": [[\"minecraft:hbm33c_no_such_block\", 1], [\"hbmsntm:sellafield_slaked[color_level=8]\", 1], [\"minecraft:stone\", 0]]}");
            BlockPos c = new BlockPos(5, 2, 1);
            check(partial.eval(level, helper.absolutePos(c), clay, 1D), "the partly readable entry did not convert clay");
            BlockState placedC = helper.getBlockState(c);
            check(placedC.is(NtmBlocks.SELLAFIELD_SLAKED.get()) && placedC.getValue(SellafieldSlakedBlock.COLOR_LEVEL) == 8, "clay became " + placedC + ", expected sellafield_slaked color_level 8");

            // an element whose weight would push the int sum chooseRandomOutcome draws from past Integer.MAX_VALUE is dropped like an unreadable one
            helper.setBlock(new BlockPos(7, 1, 1), Blocks.STONE.defaultBlockState());
            helper.setBlock(new BlockPos(7, 2, 1), Blocks.CLAY.defaultBlockState());
            FalloutEntry heavy = readOrFail("{\"matchesBlock\": \"minecraft:clay\", \"primarySubstitution\": [[\"minecraft:snow[layers=2]\", 2147483647], [\"minecraft:stone\", 1]]}");
            BlockPos d = new BlockPos(7, 2, 1);
            check(heavy.eval(level, helper.absolutePos(d), clay, 1D), "the entry with the heavy weight did not convert clay");
            BlockState placedD = helper.getBlockState(d);
            check(placedD.is(Blocks.SNOW) && placedD.getValue(SnowLayerBlock.LAYERS) == 2, "clay became " + placedD + ", expected snow layers=2");
        }).run();
        passed("fallout_substitution_states").run();
        helper.succeed();
    }

    private static FalloutEntry readOrFail(String json) {
        JsonElement element = JsonParser.parseString(json);
        FalloutEntry entry = FalloutEntry.readEntry(element);
        check(entry != null, "readEntry returned null for " + json);
        return entry;
    }

    @SuppressWarnings("unchecked")
    private static FalloutEntry convert(Block from, BlockState to) {
        return new FalloutEntry().mB(from).prim(new Pair<>(to, 1));
    }

    private static BlockState colour(Block block, int level) {
        return block.defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, level);
    }

    /** Block and colour level only: SellafieldSlakedBlock.onPlace sets its texture VARIANT from the position. */
    private static boolean isColour(BlockState state, Block block, int level) {
        return state.is(block) && state.getValue(SellafieldSlakedBlock.COLOR_LEVEL) == level;
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_colour", timeoutTicks = 100)
    public static void fallout_colour_only_rises(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Block slaked = NtmBlocks.SELLAFIELD_SLAKED.get();
            Block bedrock = NtmBlocks.SELLAFIELD_BEDROCK.get();
            int x = 1;
            for(Block block : List.of(slaked, bedrock)) {
                // original FalloutConfigJSON.java:222 (slaked) and :223 (bedrock): a conversion to the same block at a meta <= the current one is refused
                for(int target : new int[] { 3, 5, 7 }) {
                    BlockPos pos = new BlockPos(x, 2, 1);
                    x += 2;
                    helper.setBlock(pos, colour(block, 5));
                    BlockState start = helper.getBlockState(pos);
                    check(isColour(start, block, 5), "placed " + start + ", expected " + block + " color_level 5");
                    boolean converted = convert(block, colour(block, target)).eval(level, helper.absolutePos(pos), start, 1D);
                    BlockState after = helper.getBlockState(pos);
                    if(target <= 5) check(!converted && after == start, block + " at 5 converted to " + target + ": returned " + converted + ", now " + after);
                    else check(converted && isColour(after, block, target), block + " at 5 not converted to " + target + ": returned " + converted + ", now " + after);
                }
            }
            // original FalloutConfigJSON.java:224: sellafield_bedrock is never replaced by another block
            for(BlockState other : List.of(colour(slaked, 9), Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState())) {
                BlockPos pos = new BlockPos(x, 2, 1);
                x += 2;
                helper.setBlock(pos, colour(bedrock, 2));
                BlockState start = helper.getBlockState(pos);
                check(isColour(start, bedrock, 2), "placed " + start + ", expected sellafield_bedrock color_level 2");
                boolean converted = convert(bedrock, other).eval(level, helper.absolutePos(pos), start, 1D);
                check(!converted && helper.getBlockState(pos) == start, "sellafield_bedrock was replaced by " + other + ": returned " + converted + ", now " + helper.getBlockState(pos));
            }
        }).run();
        passed("fallout_colour_only_rises").run();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_fallout_bottom", timeoutTicks = 100)
    public static void fallout_bottom_layer_only_bedrock(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            Block slaked = NtmBlocks.SELLAFIELD_SLAKED.get();
            Block bedrock = NtmBlocks.SELLAFIELD_BEDROCK.get();
            BlockState stone = Blocks.STONE.defaultBlockState();

            // control inside the structure: the same conversion applies above the bottom layer
            BlockPos inside = new BlockPos(1, 2, 1);
            helper.setBlock(inside, stone);
            check(convert(Blocks.STONE, colour(slaked, 3)).eval(level, helper.absolutePos(inside), stone, 1D) && isColour(helper.getBlockState(inside), slaked, 3),
                    "stone above the bottom layer became " + helper.getBlockState(inside) + ", expected sellafield_slaked color_level 3");

            // original FalloutConfigJSON.java:225 (y == 0; NEO uses the level's minimum build height): only sellafield_bedrock is placed there
            BlockPos column = helper.absolutePos(new BlockPos(3, 0, 3));
            BlockPos bottom = new BlockPos(column.getX(), level.getMinBuildHeight(), column.getZ());
            BlockState original = level.getBlockState(bottom);
            try {
                level.setBlock(bottom, stone, 3);
                check(level.getBlockState(bottom) == stone, "cannot place stone at the bottom layer " + bottom);
                for(BlockState refused : List.of(colour(slaked, 3), Blocks.AIR.defaultBlockState())) {
                    boolean converted = convert(Blocks.STONE, refused).eval(level, bottom, stone, 1D);
                    check(!converted && level.getBlockState(bottom) == stone, "stone at the bottom layer converted to " + refused + ": returned " + converted + ", now " + level.getBlockState(bottom));
                }
                boolean converted = convert(Blocks.STONE, colour(bedrock, 3)).eval(level, bottom, stone, 1D);
                check(converted && isColour(level.getBlockState(bottom), bedrock, 3), "stone at the bottom layer not converted to sellafield_bedrock: returned " + converted + ", now " + level.getBlockState(bottom));
            } finally {
                level.setBlock(bottom, original, 3);
            }
            check(level.getBlockState(bottom) == original, "the bottom block was not restored: " + level.getBlockState(bottom) + ", expected " + original);
        }).run();
        passed("fallout_bottom_layer_only_bedrock").run();
        helper.succeed();
    }

    // ---------------------------------------------------------------- contamination effect

    @GameTest(template = TEMPLATE, batch = "hbm33c_save_contamination", timeoutTicks = 100)
    public static void contamination_effect_roundtrip(GameTestHelper helper) {
        guard(() -> {
            for(boolean ignoreArmor : new boolean[] { true, false }) {
                HbmLivingAttachments.ContaminationEffect effect = new HbmLivingAttachments.ContaminationEffect(5F, 200, ignoreArmor);
                effect.time = 150;
                CompoundTag tag = new CompoundTag();
                effect.save(tag, 0);
                // original HbmLivingProps.java:416-422 writes maxRad, maxTime, time and ignoreArmor inside "cont_" + index; NEO reads them there too
                // (the original's load, :426-430, read three of them from the outer tag)
                check(tag.contains("cont_0", Tag.TAG_COMPOUND), "no compound cont_0 in " + tag);
                CompoundTag inner = tag.getCompound("cont_0");
                check(inner.contains("ignoreArmor", Tag.TAG_BYTE) && inner.getBoolean("ignoreArmor") == ignoreArmor, "cont_0.ignoreArmor is " + inner.get("ignoreArmor") + ", expected " + ignoreArmor);
                check(!tag.contains("ignoreArmor"), "ignoreArmor is also at the top level: " + tag);
                check(tag.getAllKeys().equals(Set.of("cont_0")), "top-level keys " + tag.getAllKeys() + ", expected [cont_0]");
                check(inner.getFloat("maxRad") == 5F && inner.getInt("maxTime") == 200 && inner.getInt("time") == 150, "cont_0 is " + inner);

                HbmLivingAttachments.ContaminationEffect loaded = HbmLivingAttachments.ContaminationEffect.load(tag, 0);
                check(loaded.ignoreArmor == ignoreArmor, "loaded ignoreArmor " + loaded.ignoreArmor + ", expected " + ignoreArmor);
                check(loaded.maxRad == 5F && loaded.maxTime == 200 && loaded.time == 150, "loaded " + loaded.maxRad + " / " + loaded.maxTime + " / " + loaded.time + ", expected 5.0 / 200 / 150");
            }
        }).run();
        passed("contamination_effect_roundtrip").run();
        helper.succeed();
    }
}
