package com.hbm.config;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonWriter;
import com.hbm.main.NuclearTechMod;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.SellafieldSlakedBlock;
import com.hbm.inventory.NtmTags;
import com.hbm.inventory.RecipesCommon.StateBlock;
import com.hbm.util.Tuple.Pair;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import javax.annotation.Nullable;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.StringJoiner;

public class FalloutConfigJSON {

    public static final List<FalloutEntry> entries = new ArrayList<>();
    public static Random rand = new Random();

    public static final Gson gson = new Gson();

    public static void initialize() {
        File folder = NuclearTechMod.configHbmDir;

        File config = new File(folder.getAbsolutePath() + File.separatorChar + "hbmFallout.json");
        File template = new File(folder.getAbsolutePath() + File.separatorChar + "_hbmFallout.json");

        initDefault();

        if (!config.exists()) {
            writeDefault(template);
        } else {
            List<FalloutEntry> conf = readConfig(config);

            if (conf != null) {
                entries.clear();
                entries.addAll(conf);
            }
        }
    }

    public static void initDefault() {
        addDefaults(entries);
    }

    /** A fresh copy of the default entries, independent of the loaded config. */
    public static List<FalloutEntry> defaultEntries() {
        List<FalloutEntry> list = new ArrayList<>();
        addDefaults(list);
        return list;
    }

    private static void addDefaults(List<FalloutEntry> entries) {

        double woodEffectRange = 65D;

        /* petrify all wooden things possible */
        entries.add(new FalloutEntry()  .mT(BlockTags.LOGS)                                   .prim(new Pair(NtmBlocks.WASTE_LOG.get().defaultBlockState(), 1))   .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mB(Blocks.MUSHROOM_STEM)        .prim(new Pair(NtmBlocks.WASTE_LOG.get().defaultBlockState(), 1))   .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mB(Blocks.BROWN_MUSHROOM_BLOCK) .prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                  .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mB(Blocks.RED_MUSHROOM_BLOCK)   .prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                  .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mB(Blocks.SNOW)                 .prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                  .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mT(BlockTags.PLANKS)                                 .prim(new Pair(NtmBlocks.WASTE_PLANKS.get().defaultBlockState(), 1)).max(woodEffectRange));
        /* destroy all leaves within the radios, kill all leaves outside of it */
        entries.add(new FalloutEntry()  .mT(BlockTags.LEAVES)                                 .prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                     .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mB(NtmBlocks.WASTE_LEAVES.get()).prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                     .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mT(NtmTags.Blocks.PLANTS)                            .prim(new Pair(Blocks.AIR.defaultBlockState(), 1))                     .max(woodEffectRange));
        entries.add(new FalloutEntry()  .mT(BlockTags.LEAVES)                                 .prim(new Pair(NtmBlocks.WASTE_LEAVES.get().defaultBlockState(), 1))   .max(woodEffectRange + 35D));

        entries.add(new FalloutEntry().mB(Blocks.MOSSY_COBBLESTONE).prim(new Pair(Blocks.COAL_ORE.defaultBlockState(), 1)));
        entries.add(new FalloutEntry().mB(NtmBlocks.ORE_NETHER_URANIUM.get()).prim(new Pair(NtmBlocks.ORE_NETHER_SCHRABIDIUM.get().defaultBlockState(), 1), new Pair(NtmBlocks.ORE_NETHER_URANIUM_SCORCHED.get().defaultBlockState(), 99)));

        for (int i = 1; i <= 10; i++) {
            int m = 10 - i;
            entries.add(new FalloutEntry()
                    .prim(
                            new Pair(NtmBlocks.ORE_SELLAFIELD_DIAMOND.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 3),
                            new Pair(NtmBlocks.ORE_SELLAFIELD_EMERALD.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 2)
                    )
                    .c(0.5)
                    .max(i * 5)
                    .sol(true)
                    .mB(Blocks.COAL_ORE));
            entries.add(new FalloutEntry()
                    .prim(new Pair(NtmBlocks.SELLAFIELD_BEDROCK.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 1))
                    .max(i * 5)
                    .sol(true)
                    .mB(Blocks.BEDROCK));
            entries.add(new FalloutEntry()
                    .prim(new Pair(NtmBlocks.SELLAFIELD_BEDROCK.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 1))
                    .max(i * 5)
                    .sol(true)
                    .mB(NtmBlocks.SELLAFIELD_BEDROCK.get()));
            entries.add(new FalloutEntry()
                    .prim(new Pair(NtmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 1))
                    .max(i * 5)
                    .sol(true)
                    .mT(NtmTags.Blocks.ACTUALLY_STONE));
            entries.add(new FalloutEntry()
                    .prim(new Pair(NtmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 1))
                    .max(i * 5)
                    .sol(true)
                    .mT(NtmTags.Blocks.GROUND));
            if (i <= 9) entries.add(new FalloutEntry()
                    .prim(new Pair(NtmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState().setValue(SellafieldSlakedBlock.COLOR_LEVEL, m), 1))
                    .max(i * 5).sol(true)
                    .mB(Blocks.GRASS_BLOCK));
        }

        entries.add(new FalloutEntry() .mB(Blocks.MYCELIUM) .prim(new Pair(NtmBlocks.WASTE_MYCELIUM.get().defaultBlockState(), 1)));
        entries.add(new FalloutEntry() .mB(Blocks.SAND)     .prim(new Pair(NtmBlocks.WASTE_TRINITITE.get().defaultBlockState(), 1))     .c(0.05));
        entries.add(new FalloutEntry() .mB(Blocks.RED_SAND) .prim(new Pair(NtmBlocks.WASTE_TRINITITE_RED.get().defaultBlockState(), 1)) .c(0.05));
        entries.add(new FalloutEntry() .mB(Blocks.CLAY)     .prim(new Pair(Blocks.TERRACOTTA.defaultBlockState(), 1)));

    }

    private static void writeDefault(File file) {

        NuclearTechMod.LOGGER.info("No fallout config file found, registering defaults for {}", file.getName());

        try {
            JsonWriter writer = new JsonWriter(new FileWriter(file));
            writer.setIndent("  ");					//pretty formatting
            writer.beginObject();					//initial '{'
            writer.name("entries").beginArray();	//all recipes are stored in an array called "entries"

            for (FalloutEntry entry : entries) {
                writer.beginObject();				//begin object for a single recipe
                entry.write(writer);				//serialize here
                writer.endObject();					//end recipe object
            }

            writer.endArray();						//end recipe array
            writer.endObject();						//final '}'
            writer.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static List<FalloutEntry> readConfig(File config) {

        try {
            JsonObject json = gson.fromJson(new FileReader(config), JsonObject.class);
            JsonArray recipes = json.get("entries").getAsJsonArray();
            List<FalloutEntry> conf = new ArrayList<>();

            for(JsonElement recipe : recipes) {
                FalloutEntry entry = FalloutEntry.readEntry(recipe);
                if(entry != null) conf.add(entry);
            }
            return conf;

        } catch(Exception ex) {
            ex.printStackTrace();
        }

        return null;
    }


    public static class FalloutEntry {
        private Block matchesBlock = null;
        /** Properties the matched state must have; empty matches every state of {@link #matchesBlock}. Stands in for the original's matchesMeta. */
        private Map<Property<?>, Comparable<?>> matchesProperties = Map.of();
        private TagKey<Block> matchesTag = null;
        private boolean matchesOpaque = false;

        //           BlockState / Weight
        private Pair<BlockState, Integer>[] primaryBlocks = null;
        private Pair<BlockState, Integer>[] secondaryBlocks = null;
        private double primaryChance = 1.0D;
        private double minDist = 0.0D;
        private double maxDist = 100.0D;
        private double falloffStart = 0.9D;

        /** Whether the depth value should be decremented when this block is converted */
        private boolean isSolid = false;

        public FalloutEntry clone() {
            FalloutEntry entry = new FalloutEntry();
            entry.mB(matchesBlock, matchesProperties);
            entry.mT(matchesTag);
            entry.mO(matchesOpaque);
            entry.prim(primaryBlocks);
            entry.sec(secondaryBlocks);
            entry.min(minDist);
            entry.max(maxDist);
            entry.fo(falloffStart);
            entry.sol(isSolid);

            return entry;
        }

        public FalloutEntry mB(Block block) { return mB(block, Map.of()); }
        public FalloutEntry mB(Block block, Map<Property<?>, Comparable<?>> properties) { this.matchesBlock = block; this.matchesProperties = properties; return this; }
        public FalloutEntry mT(TagKey<Block> tag) { this.matchesTag = tag; return this; }
        public FalloutEntry mO(boolean opaque) { this.matchesOpaque = opaque; return this; }

        public FalloutEntry prim(Pair<BlockState, Integer>... blocks) { this.primaryBlocks = blocks; return this; }
        public FalloutEntry sec(Pair<BlockState, Integer>... blocks) { this.secondaryBlocks = blocks; return this; }
        public FalloutEntry c(double chance) { this.primaryChance = chance; return this; }
        public FalloutEntry min(double min) { this.minDist = min; return this; }
        public FalloutEntry max(double max) { this.maxDist = max; return this; }
        public FalloutEntry fo(double falloffStart) { this.falloffStart = falloffStart; return this; }
        public FalloutEntry sol(boolean solid) { this.isSolid = solid; return this; }

        public boolean eval(Level level, BlockPos pos, BlockState state, double dist) {

            if (dist > maxDist || dist < minDist) return false;
            if (matchesBlock != null && !state.is(matchesBlock)) return false;
            for (Map.Entry<Property<?>, Comparable<?>> property : matchesProperties.entrySet()) {
                if (!state.getValue(property.getKey()).equals(property.getValue())) return false;
            }
            if (matchesTag != null && !state.is(matchesTag)) return false;
            if (matchesOpaque && !state.isSolidRender(level, pos)) return false;
            if (dist > maxDist * falloffStart && Math.abs(level.random.nextGaussian()) < Math.pow((dist - maxDist * falloffStart) / (maxDist - maxDist * falloffStart), 2D) * 3D) return false;

            StateBlock conversion = chooseRandomOutcome((primaryChance == 1D || rand.nextDouble() < primaryChance) ? primaryBlocks : secondaryBlocks);

            if (conversion != null) {
                Block slaked = NtmBlocks.SELLAFIELD_SLAKED.get();
                Block bedrock = NtmBlocks.SELLAFIELD_BEDROCK.get();
                // The colour level only rises (original FalloutConfigJSON.java:222-223 compared metadata).
                if (conversion.state.is(slaked) && state.is(slaked) && conversion.state.getValue(SellafieldSlakedBlock.COLOR_LEVEL) <= state.getValue(SellafieldSlakedBlock.COLOR_LEVEL)) return false;
                if (conversion.state.is(bedrock) && state.is(bedrock) && conversion.state.getValue(SellafieldSlakedBlock.COLOR_LEVEL) <= state.getValue(SellafieldSlakedBlock.COLOR_LEVEL)) return false;
                if (state.is(bedrock) && !conversion.state.is(bedrock)) return false;
                if (pos.getY() == level.getMinBuildHeight() && !conversion.state.is(bedrock)) return false;
                level.setBlock(pos, conversion.state, 3);
                return true;
            }

            return false;
        }

        private StateBlock chooseRandomOutcome(Pair<BlockState, Integer>[] blocks) {
            if (blocks == null) return null;

            int weight = 0;

            for (Pair<BlockState, Integer> choice : blocks) {
                weight += choice.getValue();
            }

            int r = rand.nextInt(weight);

            for (Pair<BlockState, Integer> choice : blocks) {
                r -= choice.getValue();

                if (r <= 0) {
                    return new StateBlock(choice.getKey());
                }
            }
            return new StateBlock(blocks[0].getKey());
        }

        public boolean isSolid() {
            return this.isSolid;
        }

        public void write(JsonWriter writer) throws IOException {
            if (matchesBlock != null) writer.name("matchesBlock").value(writeBlockMatch(matchesBlock, matchesProperties));
            if (matchesTag != null) writer.name("matchesTag").value(matchesTag.location().toString());
            if (matchesOpaque) writer.name("mustBeOpaque").value(true);
            if (isSolid) writer.name("restrictDepth").value(true);

            if (primaryBlocks != null) { writer.name("primarySubstitution"); writeBlockStateArray(writer, primaryBlocks); }
            if (secondaryBlocks != null) { writer.name("secondarySubstitutions"); writeBlockStateArray(writer, secondaryBlocks); }

            if (primaryChance != 1D) writer.name("chance").value(primaryChance);

            if (minDist != 0.0D) writer.name("minimumDistancePercent").value(minDist);
            if (maxDist != 100.0D) writer.name("maximumDistancePercent").value(maxDist);
            if (falloffStart != 0.9D) writer.name("falloffStartFactor").value(falloffStart);
        }

        /** The JSON object {@link #write} produces for this entry in the config file. */
        public JsonObject toJson() {
            StringWriter out = new StringWriter();
            try {
                JsonWriter writer = new JsonWriter(out);
                writer.beginObject();
                write(writer);
                writer.endObject();
                writer.close();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return JsonParser.parseString(out.toString()).getAsJsonObject();
        }

        /**
         * Reads one config entry. An entry that cannot be parsed is logged and returns null so that the
         * rest of the file still applies; an unparseable substitution element only drops that element.
         */
        @Nullable
        public static FalloutEntry readEntry(JsonElement recipe) {
            try {
                if (!recipe.isJsonObject()) throw new IllegalArgumentException("entry is not an object");

                FalloutEntry entry = new FalloutEntry();
                JsonObject obj = recipe.getAsJsonObject();

                if (obj.has("matchesBlock")) {
                    BlockStateParser.BlockResult match = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), obj.get("matchesBlock").getAsString(), false);
                    entry.mB(match.blockState().getBlock(), Map.copyOf(match.properties()));
                }
                if (obj.has("matchesTag")) entry.mT(TagKey.create(Registries.BLOCK, ResourceLocation.parse(obj.get("matchesTag").getAsString())));
                if (obj.has("mustBeOpaque")) entry.mO(obj.get("mustBeOpaque").getAsBoolean());
                if (obj.has("restrictDepth")) entry.sol(obj.get("restrictDepth").getAsBoolean());

                if (obj.has("primarySubstitution")) entry.prim(readBlockStateArray(obj.get("primarySubstitution")));
                if (obj.has("secondarySubstitutions")) entry.sec(readBlockStateArray(obj.get("secondarySubstitutions")));

                if (obj.has("chance")) entry.c(readFinite(obj, "chance"));

                if (obj.has("minimumDistancePercent")) entry.min(readFinite(obj, "minimumDistancePercent"));
                if (obj.has("maximumDistancePercent")) entry.max(readFinite(obj, "maximumDistancePercent"));
                if (obj.has("falloffStartFactor")) entry.fo(readFinite(obj, "falloffStartFactor"));

                return entry;
            } catch (CommandSyntaxException | RuntimeException e) {
                NuclearTechMod.LOGGER.warn("Skipping fallout config entry {}: {}", recipe, e.getMessage());
                return null;
            }
        }

        /** Gson reads the strings "NaN" and "Infinity" as doubles; the distance checks and the writer need a finite number. */
        private static double readFinite(JsonObject obj, String key) {
            JsonElement element = obj.get(key);
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(key + " is not a number");
            double value = element.getAsDouble();
            if (!Double.isFinite(value)) throw new IllegalArgumentException(key + " is not finite");
            return value;
        }

        private static String writeBlockMatch(Block block, Map<Property<?>, Comparable<?>> properties) {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (properties.isEmpty()) return id;

            StringJoiner joiner = new StringJoiner(",", id + "[", "]");
            for (Map.Entry<Property<?>, Comparable<?>> property : properties.entrySet()) {
                joiner.add(property.getKey().getName() + "=" + valueName(property.getKey(), property.getValue()));
            }
            return joiner.toString();
        }

        @SuppressWarnings("unchecked")
        private static <T extends Comparable<T>> String valueName(Property<T> property, Comparable<?> value) {
            return property.getName((T) value);
        }

        private static String writeBlockState(BlockState state) {
            if (state == state.getBlock().defaultBlockState()) return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            return BlockStateParser.serialize(state);
        }

        private static void writeBlockStateArray(JsonWriter writer, Pair<BlockState, Integer>[] array) throws IOException {
            writer.beginArray();
            writer.setIndent("");

            for (Pair<BlockState, Integer> blockState : array) {
                writer.beginArray();
                writer.value(writeBlockState(blockState.getKey()));
                writer.value(blockState.getValue());
                writer.endArray();
            }

            writer.endArray();
            writer.setIndent("  ");
        }

        private static Pair<BlockState, Integer>[] readBlockStateArray(JsonElement jsonElement) {

            if (!jsonElement.isJsonArray()) throw new IllegalArgumentException("substitution is not an array");

            List<Pair<BlockState, Integer>> blockStates = new ArrayList<>();
            // chooseRandomOutcome sums the weights into an int
            long total = 0;

            for (JsonElement stateBlock : jsonElement.getAsJsonArray()) {
                try {
                    Pair<BlockState, Integer> element = readBlockStateWeight(stateBlock);
                    if (total + element.getValue() > Integer.MAX_VALUE) throw new IllegalArgumentException("the summed weights exceed " + Integer.MAX_VALUE);
                    total += element.getValue();
                    blockStates.add(element);
                } catch (CommandSyntaxException | RuntimeException e) {
                    NuclearTechMod.LOGGER.warn("Skipping fallout config substitution {}: {}", stateBlock, e.getMessage());
                }
            }

            if (blockStates.isEmpty()) throw new IllegalArgumentException("substitution array has no readable element");

            return blockStates.toArray(new Pair[0]);
        }

        private static Pair<BlockState, Integer> readBlockStateWeight(JsonElement stateBlock) throws CommandSyntaxException {
            if (!stateBlock.isJsonArray() || stateBlock.getAsJsonArray().size() != 2) throw new IllegalArgumentException("substitution is not a [block, weight] array");

            JsonArray mBArray = stateBlock.getAsJsonArray();
            BlockState state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), mBArray.get(0).getAsString(), false).blockState();

            JsonElement weightElement = mBArray.get(1);
            if (!weightElement.isJsonPrimitive() || !weightElement.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("weight is not a number");
            int weight = weightElement.getAsBigDecimal().intValueExact();
            // chooseRandomOutcome draws from the summed weights, which must stay positive.
            if (weight < 1) throw new IllegalArgumentException("weight is below 1");

            return new Pair<>(state, weight);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof FalloutEntry other)) return false;
            return matchesBlock == other.matchesBlock
                    && matchesProperties.equals(other.matchesProperties)
                    && Objects.equals(matchesTag, other.matchesTag)
                    && matchesOpaque == other.matchesOpaque
                    && Arrays.equals(primaryBlocks, other.primaryBlocks)
                    && Arrays.equals(secondaryBlocks, other.secondaryBlocks)
                    && Double.compare(primaryChance, other.primaryChance) == 0
                    && Double.compare(minDist, other.minDist) == 0
                    && Double.compare(maxDist, other.maxDist) == 0
                    && Double.compare(falloffStart, other.falloffStart) == 0
                    && isSolid == other.isSolid;
        }

        @Override
        public int hashCode() {
            return Objects.hash(matchesBlock, matchesProperties, matchesTag, matchesOpaque, Arrays.hashCode(primaryBlocks), Arrays.hashCode(secondaryBlocks), primaryChance, minDist, maxDist, falloffStart, isSolid);
        }
    }
}
