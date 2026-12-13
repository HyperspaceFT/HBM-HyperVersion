package com.hbm.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.blockentity.IUpgradeInfoProvider;
import com.hbm.blockentity.machine.MachineArcWelderBlockEntity;
import com.hbm.blockentity.machine.MachineShredderBlockEntity;
import com.hbm.blockentity.machine.MachineSolderingStationBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blocks.generic.NoSpawnBlock;
import com.hbm.config.NtmConfig;
import com.hbm.entity.NtmEntityTypes;
import com.hbm.explosion.ExplosionChaos;
import com.hbm.handler.ability.IToolAreaAbility;
import com.hbm.handler.ability.IToolHarvestAbility;
import com.hbm.handler.ability.ToolPreset;
import com.hbm.inventory.MetaHelper;
import com.hbm.inventory.NtmCreativeTabs;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.items.ISatChip;
import com.hbm.items.NtmItems;
import com.hbm.items.food.PillItem;
import com.hbm.items.machine.MachineUpgradeItem.UpgradeType;
import com.hbm.items.special.DangerousDropItem;
import com.hbm.items.special.SatelliteItem.SatType;
import com.hbm.items.tools.ToolAbilityItem;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.lib.ModEffect;
import com.hbm.main.NuclearTechMod;
import com.hbm.network.toclient.InformPlayer;
import com.hbm.registry.NtmDamageTypes;
import com.hbm.registry.tags.NtmDamageTypeTags;
import com.hbm.saveddata.SatelliteSavedData;
import com.hbm.saveddata.satellite.SatelliteBase;
import com.hbm.saveddata.satellite.SatelliteMapper;
import com.hbm.saveddata.satellite.SatelliteRelay;
import com.hbm.saveddata.satellite.XSatelliteRegistry;
import com.hbm.world.feature.OilBubbleFeature;
import com.hbm.world.feature.SandOilBubbleFeature;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for Goal33E: the corrections that follow the original (migration/GOAL33E.md, groups 1 and 2), one test per row.
 * Same template and conventions as {@link Goal33DGameTests}; every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at 9889c8e8f, cited per test as file:line. Where NEO deliberately differs (a decision recorded in the
 * task book) the expectation is marked NEO decision.
 * <p>
 * Real classes and state: the registries, tags, loot tables, recipes and creative tabs the server loaded, placed blocks and block entities ticked by
 * the level, NeoForge FakePlayers that capture their messages (one with a capturing packet listener for the rangefinder's packet), the server's
 * command dispatcher, NeoForge's PlayLevelSoundEvent and ExplosionEvent.Detonate as server-side observers of sounds and explosions, the common config
 * values set and restored in place, and en_us.json and zh_cn.json read from the mod's classpath.
 * Not evidence: anything the client draws or plays (the upgrade panel, which is client code and is not loaded here; the rangefinder's on-screen
 * message; particles; whether a sound is heard), a dedicated server with real players, entity tracking over a real network, saved-world upgrades,
 * and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class Goal33EGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-33e]";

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

    private static JsonObject lang(String file) {
        String path = "/assets/hbmsntm/lang/" + file;
        try(InputStream in = Goal33EGameTests.class.getResourceAsStream(path)) {
            check(in != null, path + " is not on the classpath");
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            check(parsed.isJsonObject(), path + " is not a JSON object");
            return parsed.getAsJsonObject();
        } catch(IOException e) {
            throw new GameTestAssertException("Unexpected " + e);
        }
    }

    private static String text(JsonObject lang, String key) {
        return lang.has(key) && lang.get(key).isJsonPrimitive() ? lang.get(key).getAsString() : null;
    }

    private static String lootJson(GameTestHelper helper, Block block) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(block.getLootTable());
        check(table != LootTable.EMPTY, id(block) + " has no loot table");
        return LootTable.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), table).getOrThrow().toString();
    }

    /** Translation keys of a component tree, in order. */
    private static List<String> keys(Component c) {
        List<String> out = new ArrayList<>();
        if(c.getContents() instanceof TranslatableContents t) out.add(t.getKey());
        for(Component sibling : c.getSiblings()) out.addAll(keys(sibling));
        return out;
    }

    private static class TestPlayer extends FakePlayer {
        final List<Component> messages = new ArrayList<>();

        TestPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
        }

        @Override
        public void displayClientMessage(Component component, boolean actionBar) {
            this.messages.add(component);
        }

        @Override
        public void sendSystemMessage(Component component) {
            this.messages.add(component);
        }
    }

    private static TestPlayer player(GameTestHelper helper, String name) {
        TestPlayer p = new TestPlayer(helper.getLevel(), name);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 a = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.moveTo(a.x, a.y, a.z, 0F, 0F);
        p.getInventory().selected = 0;
        return p;
    }

    /** The real server-side right-click on the top face of a block: the block's useItemOn, then the item's useOn. */
    private static InteractionResult use(ServerLevel level, TestPlayer p, ItemStack stack, BlockPos abs) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
    }

    private static int dropped(ServerLevel level, BlockPos abs, Item item, double inflate) {
        int n = 0;
        for(ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(inflate))) if(e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    private static void discardItems(GameTestHelper helper) {
        for(ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))) e.discard();
    }

    private static List<ItemStack> shown(GameTestHelper helper, CreativeModeTab tab) {
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess()));
        return new ArrayList<>(tab.getDisplayItems());
    }

    private static boolean shows(GameTestHelper helper, CreativeModeTab tab, Item item) {
        for(ItemStack s : shown(helper, tab)) if(s.is(item)) return true;
        return false;
    }

    // ---------------------------------------------------------------- observers: explosions and the shredder's sound

    private record Blast(Vec3 center, float radius) { }

    private record ShredderSound(long time, int progress, float volume, float pitch) { }

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final List<ShredderSound> SHREDDER_SOUNDS = new ArrayList<>();
    @Nullable private static MachineShredderBlockEntity watchedShredder;
    private static boolean listening;

    private static void listen() {
        if(listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((ExplosionEvent.Detonate event) -> BLASTS.add(new Blast(event.getExplosion().center(), event.getExplosion().radius())));
        NeoForge.EVENT_BUS.addListener((PlayLevelSoundEvent.AtPosition event) -> {
            MachineShredderBlockEntity be = watchedShredder;
            if(be == null || event.getSound() == null || event.getSound().value() != SoundEvents.MINECART_RIDING) return;
            if(event.getPosition().distanceToSqr(Vec3.atLowerCornerOf(be.getBlockPos())) > 1e-6) return;
            SHREDDER_SOUNDS.add(new ShredderSound(event.getLevel().getGameTime(), be.progress, event.getOriginalVolume(), event.getOriginalPitch()));
        });
    }

    private static List<Float> blastsAt(Vec3 center) {
        List<Float> out = new ArrayList<>();
        for(Blast b : BLASTS) if(b.center().distanceToSqr(center) < 1e-6) out.add(b.radius());
        return out;
    }

    // ---------------------------------------------------------------- 1. shredder sound

    /**
     * TileEntityMachineShredder.java:245: the counter is reset whenever progress is 0; :261-266: while running, a minecart sound at getVolume(1.0F),
     * pitch 0.75 when the counter is 0, then the counter counts up and wraps at 50. With 60 ticks per item (:35) the sound comes at running ticks 1 and
     * 51 of every item: 50 ticks, then 10, then 50 ... The counter is a plain field, never written to NBT (:300-322 write power and progress only).
     * Whether the sound is heard is client audio and is not evidence here.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_shredder_sound", timeoutTicks = 400)
    public static void shredder_sound(GameTestHelper helper) {
        listen();
        BlockPos rel = new BlockPos(8, 1, 8);
        helper.setBlock(rel, NtmBlocks.MACHINE_SHREDDER.get());
        MachineShredderBlockEntity be = SmokeTestSupport.blockEntity(helper, rel, MachineShredderBlockEntity.class);
        be.setItem(27, new ItemStack(NtmItems.BLADES_STEEL.get()));
        be.setItem(28, new ItemStack(NtmItems.BLADES_STEEL.get()));
        be.setItem(0, new ItemStack(NtmBlocks.CONCRETE.get(), 64));
        be.setPower(be.getMaxPower());
        SHREDDER_SOUNDS.clear();
        watchedShredder = be;
        helper.startSequence()
                .thenWaitUntil(() -> check(SHREDDER_SOUNDS.size() >= 5, SHREDDER_SOUNDS.size() + " shredder sounds so far"))
                .thenExecute(guard(() -> {
                    watchedShredder = null;
                    List<ShredderSound> s = new ArrayList<>(SHREDDER_SOUNDS.subList(0, 5));
                    int[] progress = { 1, 51, 1, 51, 1 };
                    long[] gaps = { 50, 10, 50, 10 };
                    for(int i = 0; i < 5; i++) {
                        check(s.get(i).progress() == progress[i], "sound " + i + " at progress " + s.get(i).progress() + ", expected " + progress[i] + " (running ticks 1 and 51 of each 60-tick item): " + s);
                        check(s.get(i).volume() == 1.0F && s.get(i).pitch() == 0.75F, "sound " + i + " volume " + s.get(i).volume() + " pitch " + s.get(i).pitch() + ", original getVolume(1.0F) and 0.75");
                    }
                    for(int i = 0; i < 4; i++) {
                        long gap = s.get(i + 1).time() - s.get(i).time();
                        check(gap == gaps[i], "gap " + i + " between sounds is " + gap + " ticks, expected " + gaps[i] + ": " + s);
                    }
                    CompoundTag tag = be.saveWithoutMetadata(helper.getLevel().registryAccess());
                    check(!tag.contains("soundCycle"), "the shredder saves soundCycle: " + tag.getAllKeys());
                    check(tag.contains("progress"), "the shredder no longer saves its progress");
                    // an old save that still carries the key loads without error
                    tag.putInt("soundCycle", 30);
                    be.loadWithComponents(tag, helper.getLevel().registryAccess());
                    check(be.createAudioLoop() == null, "the shredder still has a looping sound");
                    LOGGER.info("{} shredder_sound: {}", TAG, s);
                }))
                .thenExecute(() -> passed("shredder_sound"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 2. upgrade panel data

    /**
     * GuiInfoContainer.java:74-98 lists, under upgrade.gui.title, every upgrade type the machine can provide info for with its maximum level.
     * TileEntityMachineArcWelder.java:370-397 and TileEntityMachineSolderingStation.java:348-375: SPEED, POWER and OVERDRIVE, 3 each; the arc welder's
     * speed info is the delay in green and the consumption in red (:378-379). The six keys are en_US.lang:6699-6704 and zh_CN.lang:5632-5637. The
     * panel itself is drawn by the client screen (InfoScreen), which is not loaded on the server: only its inputs are checked.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_upgrade_panel", timeoutTicks = 100)
    public static void upgrade_panel_data(GameTestHelper helper) {
        guard(() -> {
            MachineArcWelderBlockEntity welder = new MachineArcWelderBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_ARC_WELDER.get().defaultBlockState());
            MachineSolderingStationBlockEntity station = new MachineSolderingStationBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState());
            Map<UpgradeType, Integer> expected = Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3, UpgradeType.OVERDRIVE, 3);
            for(IUpgradeInfoProvider machine : List.<IUpgradeInfoProvider>of(welder, station)) {
                String name = machine.getClass().getSimpleName();
                check(machine.getValidUpgrades().equals(expected), name + " valid upgrades " + machine.getValidUpgrades() + ", expected " + expected);
                for(UpgradeType type : List.of(UpgradeType.SPEED, UpgradeType.EFFECT, UpgradeType.POWER, UpgradeType.AFTERBURN, UpgradeType.OVERDRIVE)) {
                    boolean info = machine.canProvideInfo(type, 0, TooltipFlag.NORMAL);
                    check(info == expected.containsKey(type), name + " canProvideInfo(" + type + ") is " + info);
                }
            }
            List<Component> lines = new ArrayList<>();
            welder.provideInfo(UpgradeType.SPEED, 1, lines, TooltipFlag.NORMAL);
            check(lines.size() == 3, "arc welder speed info has " + lines.size() + " lines");
            check(keys(lines.get(1)).contains(IUpgradeInfoProvider.KEY_DELAY) && TextColor.fromLegacyFormat(ChatFormatting.GREEN).equals(lines.get(1).getStyle().getColor()),
                    "arc welder speed line 1 " + lines.get(1) + ", original the delay in green (:378)");
            check(keys(lines.get(2)).contains(IUpgradeInfoProvider.KEY_CONSUMPTION) && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(lines.get(2).getStyle().getColor()),
                    "arc welder speed line 2 " + lines.get(2) + ", original the consumption in red (:379)");

            Map<String, String[]> keys = new LinkedHashMap<>();
            keys.put("upgrade.gui.title", new String[] { "§lAcceptable Upgrades:§r", "§l接受的升级：§r" });
            keys.put("upgrade.gui.afterburner", new String[] { " * §dAfterburner§r: Stacks to level %s", "* §d加力燃烧§r：叠加至%s级" });
            keys.put("upgrade.gui.effectiveness", new String[] { " * §aEffectiveness§r: Stacks to level %s", "* §a效率§r：叠加至%s级" });
            keys.put("upgrade.gui.overdrive", new String[] { " * §7Overdrive§r: Stacks to level %s", "* §7超速传动§r：叠加至%s级" });
            keys.put("upgrade.gui.power", new String[] { " * §9Power-Saving§r: Stacks to level %s", "* §9节能§r：叠加至%s级" });
            keys.put("upgrade.gui.speed", new String[] { " * §4Speed§r: Stacks to level %s", "* §4速度§r：叠加至%s级" });
            JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
            for(Map.Entry<String, String[]> e : keys.entrySet()) {
                check(e.getValue()[0].equals(text(en, e.getKey())), e.getKey() + " en \"" + text(en, e.getKey()) + "\", original \"" + e.getValue()[0] + "\"");
                check(e.getValue()[1].equals(text(zh, e.getKey())), e.getKey() + " zh \"" + text(zh, e.getKey()) + "\", original \"" + e.getValue()[1] + "\"");
            }
            check(!en.has("upgrade.gui.none") && !zh.has("upgrade.gui.none"), "upgrade.gui.none is still in a language file");
        }).run();
        passed("upgrade_panel_data");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 3. satellites

    private static ItemStack sat(SatType type, int freq) {
        ItemStack stack = MetaHelper.newStack(NtmItems.SATELLITE.get(), type);
        ISatChip.setFreqS(stack, freq);
        return stack;
    }

    /**
     * SatelliteRelay.java:28 getType DIMENSIONAL_RELAY and no onOrbit of its own, so SatelliteBase.onOrbit (:129-134) sets the target to the floored x / z.
     * XSatelliteRegistry.java:82-100: an occupied frequency keeps its satellite (onPartDelivered). CommandSatellites.java:40-43: a held ISatChip other than
     * the blank sat_chip is orbited and one is consumed with satellite_orbited, anything else gets not_a_satellite and is kept. NEO decision: the two
     * mining satellites, whose satellites are not ported, are refused like a non-satellite and kept.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_satellites", timeoutTicks = 100)
    public static void satellites(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SatelliteSavedData data = SatelliteSavedData.getData(level);
        int empty = 733_011, occupied = 733_012, relayFreq = 733_013, minerEmpty = 733_014;
        try {
            guard(() -> {
                SatelliteRelay relay = new SatelliteRelay();
                check("DIMENSIONAL_RELAY".equals(relay.getType()), "relay type " + relay.getType());
                XSatelliteRegistry.orbit(level, sat(SatType.RELAY, relayFreq), relayFreq, 100.7, 64, -3.2);
                SatelliteBase placed = data.getSatFromFreq(relayFreq);
                check(placed instanceof SatelliteRelay && placed.targetX == 100 && placed.targetZ == -4, "the relay orbited as " + placed + " target " + (placed == null ? "-" : placed.targetX + " / " + placed.targetZ) + ", expected floor(100.7) / floor(-3.2) = 100 / -4");

                // occupied frequency through the registry: the existing satellite stays
                XSatelliteRegistry.orbit(level, sat(SatType.SPY, occupied), occupied, 0, 64, 0);
                SatelliteBase first = data.getSatFromFreq(occupied);
                check(first instanceof SatelliteMapper, "the spy satellite orbited as " + first);
                XSatelliteRegistry.orbit(level, sat(SatType.RADAR, occupied), occupied, 0, 64, 0);
                check(data.getSatFromFreq(occupied) == first, "a second satellite on frequency " + occupied + " replaced the first: " + data.getSatFromFreq(occupied));

                TestPlayer p = player(helper, "goal33e-sat");
                record Case(String name, ItemStack stack, boolean consumed, String key) { }
                List<Case> cases = List.of(
                        new Case("stick", new ItemStack(Items.STICK), false, "commands.satellite.not_a_satellite"),
                        new Case("sat_chip", ISatChipStack(empty), false, "commands.satellite.not_a_satellite"),
                        new Case("miner on an empty frequency (NEO decision)", sat(SatType.MINER_ASTRO, minerEmpty), false, "commands.satellite.not_a_satellite"),
                        new Case("lunar miner on an occupied frequency (NEO decision)", sat(SatType.MINER_LUNAR, occupied), false, "commands.satellite.not_a_satellite"),
                        new Case("spy on an empty frequency", sat(SatType.SPY, empty), true, "commands.satellite.satellite_orbited"),
                        new Case("radar on an occupied frequency", sat(SatType.RADAR, occupied), true, "commands.satellite.satellite_orbited"));
                for(Case c : cases) {
                    p.messages.clear();
                    ItemStack held = c.stack().copy();
                    p.setItemInHand(InteractionHand.MAIN_HAND, held);
                    level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "ntmsatellites orbit");
                    check(held.isEmpty() == c.consumed(), c.name() + ": consumed " + held.isEmpty() + ", expected " + c.consumed());
                    List<String> got = new ArrayList<>();
                    for(Component m : p.messages) got.addAll(keys(m));
                    check(got.equals(List.of(c.key())), c.name() + ": messages " + got + ", expected " + c.key());
                }
                check(data.getSatFromFreq(minerEmpty) == null, "the refused miner put " + data.getSatFromFreq(minerEmpty) + " into orbit");
                check(data.getSatFromFreq(empty) instanceof SatelliteMapper, "the spy satellite on " + empty + " is " + data.getSatFromFreq(empty));
                check(data.getSatFromFreq(occupied) == first, "the occupied frequency lost its first satellite");
                int ours = 0;
                for(int f : List.of(empty, occupied, relayFreq, minerEmpty)) if(data.getSatFromFreq(f) != null) ours++;
                check(ours == 3, ours + " satellites on the test frequencies, expected 3");
            }).run();
        } finally {
            for(int f : List.of(empty, occupied, relayFreq, minerEmpty)) data.sats.remove(f);
            data.setDirty();
        }
        passed("satellites");
        helper.succeed();
    }

    private static ItemStack ISatChipStack(int freq) {
        ItemStack stack = new ItemStack(NtmItems.SAT_CHIP.get());
        ISatChip.setFreqS(stack, freq);
        return stack;
    }

    // ---------------------------------------------------------------- 4. oil bubble rates

    private static Holder<Biome> biome(ServerLevel level, ResourceKey<Biome> key) {
        return level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
    }

    /**
     * MapGenBubble.java:51-56 with HbmWorld.java:70-75: the oil bubble's 1-in-100 roll is divided by 3 (33) where temperature >= 2 and rainfall < 0.1.
     * 1.7.10 savannas (1.2 and 1.0) never met that, so the three 1.21 savannas keep 100 although they are hot and dry; plains 100. The sand bubble
     * (HbmWorld.java:82-87) is covered in Goal32SGameTests.sand_bubble_biomes.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_oil_bubble", timeoutTicks = 100)
    public static void oil_bubble_biomes(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = new BlockPos(0, 64, 0);
            Map<ResourceKey<Biome>, Integer> expected = new LinkedHashMap<>();
            expected.put(Biomes.DESERT, 33);
            expected.put(Biomes.BADLANDS, 33);
            expected.put(Biomes.SAVANNA, 100);
            expected.put(Biomes.SAVANNA_PLATEAU, 100);
            expected.put(Biomes.WINDSWEPT_SAVANNA, 100);
            expected.put(Biomes.PLAINS, 100);
            for(Map.Entry<ResourceKey<Biome>, Integer> e : expected.entrySet()) {
                int rate = OilBubbleFeature.spawnRate(biome(level, e.getKey()), pos);
                check(rate == e.getValue(), e.getKey().location() + " oil bubble rate " + rate + ", original " + e.getValue());
            }
            for(ResourceKey<Biome> s : List.of(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA)) {
                check(SandOilBubbleFeature.effectiveFrequency(biome(level, s)) == 200 && !SandOilBubbleFeature.canSpawn(biome(level, s)), s.location() + " sand bubble " + SandOilBubbleFeature.effectiveFrequency(biome(level, s)) + " / " + SandOilBubbleFeature.canSpawn(biome(level, s)));
            }
        }).run();
        passed("oil_bubble_biomes");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 5. landmine

    /**
     * Landmine.java:59-62: no item dropped when broken; :97-105: a player break explodes it (mine_ap: radius 3). :107-133: the defuser removes it
     * without a detonation and throws one mine item; the defuser takes no wear. ToolRecipes.java:119: " PS", "P P", " P " with any plastic ingot and a
     * steel plate gives 1 defuser; ModItems.java:3593: the defuser sits in the bomb (nuke) tab.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_landmine", timeoutTicks = 100)
    public static void landmine(GameTestHelper helper) {
        listen();
        guard(() -> {
            ServerLevel level = helper.getLevel();
            for(Block mine : List.of(NtmBlocks.MINE_AP.get(), NtmBlocks.MINE_HE.get(), NtmBlocks.MINE_SHRAP.get(), NtmBlocks.MINE_FAT.get(), NtmBlocks.MINE_NAVAL.get())) {
                check(mine.getLootTable() == BuiltInLootTables.EMPTY, id(mine) + " has the loot table " + mine.getLootTable().location());
            }
            // pickaxe break
            BlockPos rel = new BlockPos(4, 2, 4);
            helper.setBlock(rel.below(), Blocks.STONE);
            helper.setBlock(rel, NtmBlocks.MINE_AP.get());
            BlockPos abs = helper.absolutePos(rel);
            TestPlayer p = player(helper, "goal33e-mine");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            BLASTS.clear();
            check(p.gameMode.destroyBlock(abs), "the pickaxe did not break the mine");
            check(level.getBlockState(abs).isAir(), "the mine is still there: " + level.getBlockState(abs));
            check(dropped(level, abs, NtmBlocks.MINE_AP.get().asItem(), 2) == 0, "the broken mine dropped itself");
            List<Float> blasts = blastsAt(Vec3.atCenterOf(abs));
            check(blasts.equals(List.of(3.0F)), "the broken mine exploded " + blasts + ", expected one blast of radius 3");
            discardItems(helper);

            // defuser
            BlockPos rel2 = new BlockPos(10, 2, 10);
            helper.setBlock(rel2.below(), Blocks.STONE);
            helper.setBlock(rel2, NtmBlocks.MINE_AP.get());
            BlockPos abs2 = helper.absolutePos(rel2);
            ItemStack defuser = new ItemStack(NtmItems.DEFUSER.get());
            BLASTS.clear();
            InteractionResult r = use(level, p, defuser, abs2);
            check(level.getBlockState(abs2).isAir(), "the defuser click returned " + r + " and left " + level.getBlockState(abs2));
            check(blastsAt(Vec3.atCenterOf(abs2)).isEmpty() && BLASTS.isEmpty(), "the defused mine exploded: " + BLASTS);
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs2).inflate(2));
            check(items.size() == 1 && items.get(0).getItem().is(NtmBlocks.MINE_AP.get().asItem()) && items.get(0).getItem().getCount() == 1, "the defuser gave " + items.stream().map(ItemEntity::getItem).toList() + ", expected one mine_ap");
            check(p.getMainHandItem() == defuser && defuser.getDamageValue() == 0, "the defuser took wear: damage " + defuser.getDamageValue());
            check(level.getBlockState(abs2.below()).is(Blocks.STONE), "the defusal destroyed the block below");
            discardItems(helper);

            // recipe
            var holder = level.getRecipeManager().byKey(rl("defuser"));
            check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "hbmsntm:defuser is missing");
            CraftingRecipe recipe = (CraftingRecipe) holder.get().value();
            for(Item plastic : List.of(NtmItems.INGOT_POLYMER.get(), NtmItems.INGOT_BAKELITE.get())) {
                ItemStack P = new ItemStack(plastic), S = new ItemStack(NtmItems.PLATE_STEEL.get()), E = ItemStack.EMPTY;
                CraftingInput grid = CraftingInput.of(3, 3, List.of(E, P, S, P, E, P, E, P, E));
                check(recipe.matches(grid, level), "\" PS\", \"P P\", \" P \" with " + id(plastic) + " does not match the defuser");
                ItemStack out = recipe.assemble(grid, level.registryAccess());
                check(out.is(NtmItems.DEFUSER.get()) && out.getCount() == 1, "the defuser recipe gives " + out);
                CraftingInput noPlate = CraftingInput.of(3, 3, List.of(E, P, P, P, E, P, E, P, E));
                check(!recipe.matches(noPlate, level), "the defuser recipe matches without the steel plate");
            }
            check(shows(helper, NtmCreativeTabs.NUKE.get(), NtmItems.DEFUSER.get()), "the defuser is not in the bomb tab");
        }).run();
        passed("landmine");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 6. molten meteor and trinitite

    /**
     * BlockOre.java:199-204: every tick of the molten meteor block turns it into meteor cobble (no chance); ModBlocks.java:1570 light 0.75 = 11.
     * BlockOre.java:172-173: anything walking on it burns for 5 seconds. 1.7.10 Entity.moveEntity skips onEntityWalking for a sneaking player, so
     * the fire, waste trinitite's radiation (:161-162), frozen dirt's (:152-153) and frozen grass's slowness and waste mycelium's radiation
     * (WasteEarth.java:81-97) all skip a sneaking player. The fizz sound's volume and pitch and the trinitite particles are client-side: not evidence.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_molten_meteor", timeoutTicks = 100)
    public static void molten_meteor_and_trinitite(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(12.5, 2, 12.5));
        guard(() -> {
            ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(4, 2, 4);
            BlockPos abs = helper.absolutePos(rel);
            Block molten = NtmBlocks.BLOCK_METEOR_MOLTEN.get();
            check(molten.defaultBlockState().getLightEmission(level, abs) == 11, "block_meteor_molten light " + molten.defaultBlockState().getLightEmission(level, abs) + ", original 11");
            for(int i = 0; i < 20; i++) {
                helper.setBlock(rel, molten);
                level.getBlockState(abs).randomTick(level, abs, level.random);
                check(level.getBlockState(abs).is(NtmBlocks.BLOCK_METEOR_COBBLE.get()), "random tick " + i + " left " + level.getBlockState(abs) + ", original always cools");
            }
            BlockState moltenState = molten.defaultBlockState();
            pig.clearFire();
            molten.stepOn(level, abs, moltenState, pig);
            check(pig.getRemainingFireTicks() == 100, "the pig burns for " + pig.getRemainingFireTicks() + " ticks, original setFire(5) = 100");
            TestPlayer walker = player(helper, "goal33e-walker");
            molten.stepOn(level, abs, moltenState, walker);
            check(walker.getRemainingFireTicks() == 100, "a walking player burns for " + walker.getRemainingFireTicks() + " ticks");
            TestPlayer sneaker = player(helper, "goal33e-sneaker");
            sneaker.setShiftKeyDown(true);
            molten.stepOn(level, abs, moltenState, sneaker);
            check(sneaker.getRemainingFireTicks() <= 0, "a sneaking player caught fire: " + sneaker.getRemainingFireTicks());

            record Walk(Block block, Holder<net.minecraft.world.effect.MobEffect> effect) { }
            for(Walk w : List.of(new Walk(NtmBlocks.WASTE_TRINITITE.get(), ModEffect.RADIATION), new Walk(NtmBlocks.WASTE_TRINITITE_RED.get(), ModEffect.RADIATION),
                    new Walk(NtmBlocks.WASTE_MYCELIUM.get(), ModEffect.RADIATION), new Walk(NtmBlocks.FROZEN_DIRT.get(), MobEffects.MOVEMENT_SLOWDOWN),
                    new Walk(NtmBlocks.FROZEN_GRASS.get(), MobEffects.MOVEMENT_SLOWDOWN))) {
                TestPlayer sn = player(helper, "goal33e-sn");
                sn.setShiftKeyDown(true);
                w.block().stepOn(level, abs, w.block().defaultBlockState(), sn);
                check(!sn.hasEffect(w.effect()), id(w.block()) + " affected a sneaking player");
                TestPlayer wk = player(helper, "goal33e-wk");
                w.block().stepOn(level, abs, w.block().defaultBlockState(), wk);
                check(wk.hasEffect(w.effect()), id(w.block()) + " did not affect a walking player");
            }
            pig.discard();
        }).run();
        passed("molten_meteor_and_trinitite");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 7. lithium and water

    /**
     * BlockLithium.java:17-36: when a neighbour changes and one of the six neighbours is water, the block is removed without drops and
     * newExplosion(15, no fire, smoking = breaks blocks) goes off at its centre; without water nothing happens. :38-46 onBlockPlaced: the same check
     * when a player places it (the original's only caller is the player's ItemBlock use), so a placement without a player (setPlacedBy with a null
     * placer) does nothing until a neighbour changes.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_lithium", timeoutTicks = 300)
    public static void lithium_water(GameTestHelper helper) {
        listen();
        ServerLevel level = helper.getLevel();
        Block lithium = NtmBlocks.BLOCK_LITHIUM.get();
        BlockPos dry = new BlockPos(2, 2, 2);
        BlockPos water = new BlockPos(8, 2, 8), placed = new BlockPos(9, 2, 8), witness = new BlockPos(11, 2, 8);
        Runnable enclosure = () -> {
            for(BlockPos s : List.of(water.below(), water.west(), water.north(), water.south(), placed.below(), witness, witness.below())) helper.setBlock(s, Blocks.STONE);
            helper.setBlock(water, Blocks.WATER);
        };
        Runnable blasted = guard(() -> {
            check(!helper.getBlockState(placed).is(lithium), "lithium beside water is still there");
            List<Float> blasts = blastsAt(Vec3.atCenterOf(helper.absolutePos(placed)));
            check(blasts.equals(List.of(15.0F)), "explosions at the lithium " + blasts + " (all " + BLASTS + "), original one of strength 15");
            check(helper.getBlockState(witness).isAir(), "the stone two blocks away survived: " + helper.getBlockState(witness));
            check(dropped(level, helper.absolutePos(placed), lithium.asItem(), 3) == 0, "the lithium dropped itself (func_147480_a with false)");
            discardItems(helper);
        });
        helper.startSequence()
                .thenExecute(guard(() -> {
                    // without water
                    helper.setBlock(dry.below(), Blocks.STONE);
                    helper.setBlock(dry, lithium);
                    helper.setBlock(dry.east(), Blocks.STONE);
                    helper.setBlock(dry.above(), Blocks.STONE);
                    check(helper.getBlockState(dry).is(lithium), "lithium without water reacted to a neighbour change");
                    // beside an enclosed water source, placed without a player
                    enclosure.run();
                    BLASTS.clear();
                    helper.setBlock(placed, lithium);
                    lithium.setPlacedBy(level, helper.absolutePos(placed), helper.getBlockState(placed), null, new ItemStack(lithium));
                    check(helper.getBlockState(placed).is(lithium), "setPlacedBy without a placer beside water removed the lithium");
                }))
                .thenIdle(10)
                .thenExecute(guard(() -> {
                    check(helper.getBlockState(placed).is(lithium), "lithium placed without a player beside water reacted without a neighbour change: " + helper.getBlockState(placed));
                    check(BLASTS.isEmpty(), "an explosion happened before the neighbour change: " + BLASTS);
                    helper.setBlock(placed.above(), Blocks.STONE);
                }))
                .thenExecute(blasted)
                .thenExecute(() -> {
                    // clear the crater and whatever water is left, then build the enclosure again
                    for(int x = 0; x < 16; x++) for(int y = -10; y < 8; y++) for(int z = 0; z < 16; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                })
                .thenIdle(5)
                .thenExecute(guard(() -> {
                    enclosure.run();
                    TestPlayer p = player(helper, "goal33e-lithium");
                    BLASTS.clear();
                    // a player's real placement beside water (BlockItem.place -> setPlacedBy with the player)
                    InteractionResult r = use(level, p, new ItemStack(lithium), helper.absolutePos(placed.below()));
                    check(r.consumesAction(), "the placement click returned " + r);
                }))
                .thenExecute(blasted)
                .thenExecute(() -> passed("lithium_water"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 8. chocolate

    /**
     * ItemPill.java:23-26 ItemFood(0) with setAlwaysEdible (ModItems.java:2912), :123-125 10 ticks; :86-93: 1 in 25 an overdose of 1000
     * (ModDamageSource.java:44: absolute and bypasses armour), then digSpeed, moveSpeed and jump, 60 s at level IV, either way. Tab: consumables
     * (ModItems.java:2912). item.chocolate.desc en_US.lang:2435 / zh_CN.lang:2070, death.attack.overdose en_US.lang:933 / zh_CN.lang:751 (1.7.10
     * has one message, so .player repeats it).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_chocolate", timeoutTicks = 100)
    public static void chocolate(GameTestHelper helper) {
        Zombie armoured = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 3.5));
        Zombie control = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(6.5, 2, 3.5));
        Zombie lucky = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(9.5, 2, 3.5));
        for(Zombie z : List.of(armoured, control)) {
            z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            z.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 4));
        }
        lucky.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(guard(() -> {
                    ServerLevel level = helper.getLevel();
                    Item item = NtmItems.CHOCOLATE.get();
                    ItemStack stack = new ItemStack(item);
                    check(item instanceof PillItem, "chocolate is " + item.getClass().getSimpleName() + ", original ItemPill");
                    FoodProperties food = stack.getFoodProperties(null);
                    check(food != null && food.nutrition() == 0 && food.canAlwaysEat(), "chocolate food " + food + ", original 0 hunger, always edible");
                    check(food.effects().isEmpty(), "chocolate food carries effects " + food.effects());

                    var registry = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
                    DamageType type = registry.get(NtmDamageTypes.OVERDOSE);
                    check(type != null && "overdose".equals(type.msgId()), "hbmsntm:overdose " + type);
                    Holder<DamageType> h = registry.getHolderOrThrow(NtmDamageTypes.OVERDOSE);
                    check(h.is(DamageTypeTags.BYPASSES_ARMOR) && h.is(NtmDamageTypeTags.ABSOLUTE) && h.is(DamageTypeTags.BYPASSES_EFFECTS) && h.is(DamageTypeTags.BYPASSES_RESISTANCE),
                            "overdose tags: armor " + h.is(DamageTypeTags.BYPASSES_ARMOR) + " absolute " + h.is(NtmDamageTypeTags.ABSOLUTE) + " effects " + h.is(DamageTypeTags.BYPASSES_EFFECTS) + " resistance " + h.is(DamageTypeTags.BYPASSES_RESISTANCE));
                    check(!h.is(DamageTypeTags.BYPASSES_INVULNERABILITY), "overdose bypasses invulnerability");

                    // a bypass-armour type that is not absolute is stopped by Resistance V; the overdose is not
                    control.hurt(level.damageSources().source(NtmDamageTypes.EUTHANIZED_SELF), 1000);
                    check(control.isAlive() && control.getHealth() == control.getMaxHealth(), "the resistance V control zombie took " + (control.getMaxHealth() - control.getHealth()));
                    PillItem.eatChocolate(armoured, true);
                    check(armoured.isDeadOrDying(), "the overdose left the armoured zombie with Resistance V at " + armoured.getHealth());
                    PillItem.eatChocolate(lucky, false);
                    check(lucky.isAlive() && lucky.getHealth() == lucky.getMaxHealth(), "the chocolate without overdose hurt the zombie");
                    for(var effect : List.of(MobEffects.DIG_SPEED, MobEffects.MOVEMENT_SPEED, MobEffects.JUMP)) {
                        MobEffectInstance e = lucky.getEffect(effect);
                        check(e != null && e.getAmplifier() == 3 && e.getDuration() == 1200, "chocolate effect " + effect.unwrapKey().orElseThrow().location() + " is " + e + ", original 60 s level IV");
                    }

                    // the eating path of a player
                    TestPlayer p = player(helper, "goal33e-choc");
                    check(item.getUseDuration(stack, p) == 10, "chocolate takes " + item.getUseDuration(stack, p) + " ticks, original 10");
                    ItemStack eaten = new ItemStack(item, 2);
                    eaten = eaten.finishUsingItem(level, p);
                    check(eaten.getCount() == 1, "eating left " + eaten.getCount() + " of 2");
                    for(var effect : List.of(MobEffects.DIG_SPEED, MobEffects.MOVEMENT_SPEED, MobEffects.JUMP)) {
                        MobEffectInstance e = p.getEffect(effect);
                        check(e != null && e.getAmplifier() == 3, "eating gave " + effect.unwrapKey().orElseThrow().location() + " " + e);
                    }

                    check(shows(helper, NtmCreativeTabs.CONSUMABLE.get(), item) && !shows(helper, NtmCreativeTabs.PARTS.get(), item), "chocolate is not in the consumable tab only");
                    JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
                    check("Radium Chocolate? Pretty sure this is just meth.".equals(text(en, "item.hbmsntm.chocolate.desc")), "en chocolate.desc " + text(en, "item.hbmsntm.chocolate.desc"));
                    check("镭巧克力？我很确定这是冰毒。".equals(text(zh, "item.hbmsntm.chocolate.desc")), "zh chocolate.desc " + text(zh, "item.hbmsntm.chocolate.desc"));
                    for(String k : List.of("death.attack.overdose", "death.attack.overdose.player")) {
                        check("%1$s overdosed and asphyxiated.".equals(text(en, k)), k + " en " + text(en, k));
                        check("%1$s 上瘾并窒息".equals(text(zh, k)), k + " zh " + text(zh, k));
                    }
                    for(Zombie z : List.of(armoured, control, lucky)) z.discard();
                }))
                .thenExecute(() -> passed("chocolate"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 9. waste earth decay

    /**
     * WasteEarth.java:164-174: on a tick waste_earth and waste_mycelium turn into dirt when the block above has a light value below 4 and an opacity
     * above 2 (cleanupDeadDirt is not in NEO's config). ModBlocks.java:1667: waste_mycelium light 1.0 = 15. Both tick randomly (WasteEarth(.., true)).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_waste_earth", timeoutTicks = 100)
    public static void waste_earth_decay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        record Cell(BlockPos pos, Block soil, Block above, boolean decays) { }
        List<Cell> cells = List.of(
                new Cell(new BlockPos(2, 1, 4), NtmBlocks.WASTE_EARTH.get(), Blocks.STONE, true),
                new Cell(new BlockPos(4, 1, 4), NtmBlocks.WASTE_EARTH.get(), Blocks.AIR, false),
                new Cell(new BlockPos(6, 1, 4), NtmBlocks.WASTE_EARTH.get(), Blocks.GLASS, false),
                new Cell(new BlockPos(8, 1, 4), NtmBlocks.WASTE_MYCELIUM.get(), Blocks.STONE, true),
                new Cell(new BlockPos(10, 1, 4), NtmBlocks.WASTE_MYCELIUM.get(), Blocks.AIR, false));
        helper.startSequence()
                .thenExecute(() -> {
                    for(Cell c : cells) {
                        helper.setBlock(c.pos(), c.soil());
                        helper.setBlock(c.pos().above(), c.above());
                    }
                })
                .thenIdle(10)
                .thenExecute(guard(() -> {
                    for(Cell c : cells) {
                        BlockPos abs = helper.absolutePos(c.pos());
                        BlockState state = level.getBlockState(abs);
                        check(c.soil().defaultBlockState().isRandomlyTicking(), id(c.soil()) + " does not tick randomly");
                        if(c.decays()) check(level.getMaxLocalRawBrightness(abs.above()) < 4, "the light above " + c + " is " + level.getMaxLocalRawBrightness(abs.above()));
                        if(state.is(c.soil())) state.randomTick(level, abs, level.random);
                        boolean dirt = level.getBlockState(abs).is(Blocks.DIRT);
                        check(dirt == c.decays(), id(c.soil()) + " under " + id(c.above()) + " became " + level.getBlockState(abs) + ", expected " + (c.decays() ? "dirt" : "unchanged"));
                    }
                    check(NtmBlocks.WASTE_MYCELIUM.get().defaultBlockState().getLightEmission(level, helper.absolutePos(new BlockPos(0, 1, 0))) == 15, "waste_mycelium light is not 15");
                }))
                .thenExecute(() -> passed("waste_earth_decay"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 10. conveyor tracking

    /** EntityMappings.java:118-119: moving items and packages tracked at 1000; NEO decision: interval 3 (clients interpolate). */
    @GameTest(template = TEMPLATE, batch = "hbm33e_conveyor_tracking", timeoutTicks = 100)
    public static void conveyor_tracking(GameTestHelper helper) {
        guard(() -> {
            for(EntityType<?> type : List.of(NtmEntityTypes.MOVING_ITEM.get(), NtmEntityTypes.MOVING_PACKAGE.get())) {
                check(type.clientTrackingRange() == 1000 && type.updateInterval() == 3, BuiltInRegistries.ENTITY_TYPE.getKey(type) + " range " + type.clientTrackingRange() + " interval " + type.updateInterval() + ", expected 1000 / 3");
            }
        }).run();
        passed("conveyor_tracking");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 11. antimatter cell drop

    /** ItemDrop.java:84-87: an antimatter cell landing with dropCell on goes off as ExplosionVNT(3F).makeAmat(), and the item is gone. */
    @GameTest(template = TEMPLATE, batch = "hbm33e_antimatter_drop", timeoutTicks = 200)
    public static void antimatter_drop(GameTestHelper helper) {
        listen();
        check(NtmConfig.COMMON.DROP_CELL.get(), "dropCell is off");
        for(int x = 6; x <= 10; x++) for(int z = 6; z <= 10; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BLASTS.clear();
        Vec3 at = helper.absoluteVec(new Vec3(8.5, 2.2, 8.5));
        ItemEntity cell = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(NtmItems.CELL_ANTIMATTER.get()));
        cell.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(cell);
        helper.startSequence()
                .thenWaitUntil(() -> check(!cell.isAlive(), "the cell is still lying there"))
                .thenExecute(guard(() -> {
                    List<Float> radii = new ArrayList<>();
                    for(Blast b : BLASTS) if(b.center().distanceTo(at) < 2.0) radii.add(b.radius());
                    check(radii.equals(List.of(3.0F)), "explosions where the cell landed " + radii + " (all " + BLASTS + "), original one of strength 3");
                    discardItems(helper);
                }))
                .thenExecute(() -> passed("antimatter_drop"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 12. weapon tab

    /**
     * MainRegistry.java:156 and WeaponTab.java:9-20: the weapon tab; ItemGunBaseNT.java:138: only A_SIDE, SPECIAL and UTILITY guns join it
     * (gun_maresleg and gun_spas12, XFactory12ga.java:324,377); GunFactory.java:35-37: ammo_standard with every sub-type joins it, ammo_debug and
     * ammo_secret no tab; gun_debug and the legendary gun_hangman (XFactory44.java:189) no tab. NEO order: after missile, before consumable.
     * ModItems.java:2605: casing is in the parts tab.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_weapon_tab", timeoutTicks = 200)
    public static void weapon_tab(GameTestHelper helper) {
        guard(() -> {
            CreativeModeTab weapon = BuiltInRegistries.CREATIVE_MODE_TAB.get(rl("weapon"));
            check(weapon != null && weapon == NtmCreativeTabs.WEAPON.get(), "hbmsntm:weapon is not registered");
            check(weapon.getDisplayName().getContents() instanceof TranslatableContents t && t.getKey().equals("itemGroup.weapon"), "weapon tab title " + weapon.getDisplayName());
            check(weapon.tabsBefore.contains(rl("missile")), "the weapon tab is not placed after missile: " + weapon.tabsBefore);
            check(NtmCreativeTabs.CONSUMABLE.get().tabsBefore.contains(rl("weapon")), "the consumable tab is not placed after weapon: " + NtmCreativeTabs.CONSUMABLE.get().tabsBefore);
            List<CreativeModeTab> sorted = CreativeModeTabRegistry.getSortedCreativeModeTabs();
            if(!sorted.isEmpty()) {
                int m = sorted.indexOf(NtmCreativeTabs.MISSILE.get()), w = sorted.indexOf(weapon), c = sorted.indexOf(NtmCreativeTabs.CONSUMABLE.get());
                check(m >= 0 && m < w && w < c, "sorted tab positions missile " + m + " weapon " + w + " consumable " + c);
            }
            JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
            check("NTM Weapons".equals(text(en, "itemGroup.weapon")) && text(zh, "itemGroup.weapon") != null && !text(zh, "itemGroup.weapon").isBlank(), "itemGroup.weapon en " + text(en, "itemGroup.weapon") + " zh " + text(zh, "itemGroup.weapon"));

            List<ItemStack> contents = shown(helper, weapon);
            List<ItemStack> guns = new ArrayList<>();
            Set<Integer> ammoMetas = new HashSet<>();
            int ammo = 0;
            for(ItemStack s : contents) {
                if(s.is(NtmItems.AMMO_STANDARD.get())) {
                    ammo++;
                    ammoMetas.add(MetaHelper.getMeta(s));
                } else guns.add(s);
            }
            check(guns.size() == 2 && guns.get(0).is(NtmItems.GUN_MARESLEG.get()) && guns.get(1).is(NtmItems.GUN_SPAS12.get()), "the weapon tab's other items " + guns + ", expected gun_maresleg and gun_spas12");
            Set<Integer> all = new TreeSet<>();
            for(GunFactory.Ammo a : GunFactory.Ammo.values()) all.add(a.ordinal());
            check(ammo == all.size() && ammoMetas.equals(all), "ammo_standard shown " + ammo + " times with metas " + new TreeSet<>(ammoMetas) + ", expected every one of the " + all.size() + " sub-types once");

            List<Item> hidden = List.of(NtmItems.GUN_DEBUG.get(), NtmItems.GUN_HANGMAN.get(), NtmItems.AMMO_DEBUG.get(), NtmItems.AMMO_SECRET.get());
            for(CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
                ResourceLocation key = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
                if(key == null || !key.getNamespace().equals(NuclearTechMod.MODID)) continue;
                for(ItemStack s : shown(helper, tab)) for(Item h : hidden) check(!s.is(h), id(h) + " is in the tab " + key);
            }
            check(shows(helper, NtmCreativeTabs.PARTS.get(), NtmItems.CASING.get()), "casing is not in the parts tab");
        }).run();
        passed("weapon_tab");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 13. tool ability switches

    private static int mine(GameTestHelper helper, ItemStack tool, IToolHarvestAbility ability, Block block, Item expect) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(8, 2, 8);
        helper.setBlock(rel, block);
        ToolAbilityItem item = (ToolAbilityItem) tool.getItem();
        item.setConfiguration(tool, new ToolAbilityItem.Configuration(new ArrayList<>(List.of(new ToolPreset(), new ToolPreset(IToolAreaAbility.NONE, 0, ability, 0))), 1));
        TestPlayer p = player(helper, "goal33e-miner");
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        BlockPos abs = helper.absolutePos(rel);
        p.gameMode.destroyBlock(abs);
        check(level.getBlockState(abs).isAir(), "mining left " + level.getBlockState(abs));
        int n = dropped(level, abs, expect, 2);
        discardItems(helper);
        return n;
    }

    /**
     * IToolHarvestAbility.java:70,103,148,192: silk, luck, smelter and shredder are allowed by ToolConfig.abilitySilk / abilityLuck / abilityFurnace /
     * abilityShredder; AvailableAbilities.java:33 leaves a disallowed ability out of the tool's table, so it is not offered, not listed and never used.
     * NEO reads the switch when the table is read (NEO decision: the config is not loaded at item registration).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_tool_abilities", timeoutTicks = 200)
    public static void tool_ability_switches(GameTestHelper helper) {
        record Switch(IToolHarvestAbility ability, ModConfigSpec.BooleanValue value, Block block, Item on, Item off) { }
        List<Switch> switches = List.of(
                new Switch(IToolHarvestAbility.SILK, NtmConfig.COMMON.ABILITY_SILK, Blocks.STONE, Items.STONE, Items.COBBLESTONE),
                new Switch(IToolHarvestAbility.LUCK, NtmConfig.COMMON.ABILITY_LUCK, null, null, null),
                new Switch(IToolHarvestAbility.SMELTER, NtmConfig.COMMON.ABILITY_FURNACE, Blocks.IRON_ORE, Items.IRON_INGOT, Items.RAW_IRON),
                new Switch(IToolHarvestAbility.SHREDDER, NtmConfig.COMMON.ABILITY_SHREDDER, NtmBlocks.CONCRETE.get(), Items.GRAVEL, NtmBlocks.CONCRETE.get().asItem()));
        helper.setBlock(new BlockPos(8, 1, 8), Blocks.STONE);
        guard(() -> {
            ToolAbilityItem pick = (ToolAbilityItem) NtmItems.SCHRABIDIUM_PICKAXE.get();
            for(Switch s : switches) {
                check(s.value().get(), s.ability().getName() + " is switched off in the test config");
                boolean restored = false;
                try {
                    int[] listedLines = new int[2];
                    for(boolean on : new boolean[] { true, false }) {
                        s.value().set(on);
                        check(s.ability().isAllowed() == on, s.ability().getName() + ".isAllowed() is " + s.ability().isAllowed() + " with the switch " + on);
                        ItemStack blank = new ItemStack(pick);
                        boolean offered = false;
                        for(ToolPreset preset : pick.getConfiguration(blank).presets) if(preset.harvestAbility == s.ability()) offered = true;
                        check(offered == on, s.ability().getName() + " offered as a preset " + offered + " with the switch " + on);
                        // the tool ability lines of the tooltip are the gold ones (AvailableAbilities.appendHoverText); the names themselves are
                        // resolved client-side only, so the switch is seen in their count
                        List<Component> tooltip = new ArrayList<>();
                        pick.appendHoverText(blank, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
                        int gold = 0;
                        for(Component c : tooltip) if(TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(c.getStyle().getColor())) gold++;
                        listedLines[on ? 0 : 1] = gold;
                        ItemStack configured = new ItemStack(pick);
                        pick.setConfiguration(configured, new ToolAbilityItem.Configuration(new ArrayList<>(List.of(new ToolPreset(), new ToolPreset(IToolAreaAbility.NONE, 0, s.ability(), 0))), 1));
                        IToolHarvestAbility active = pick.getConfiguration(configured).getActivePreset().harvestAbility;
                        check((active == s.ability()) == on, "a saved " + s.ability().getName() + " preset reads back as " + active.getName() + " with the switch " + on);
                        if(s.block() != null) {
                            int got = mine(helper, new ItemStack(pick), s.ability(), s.block(), s.on());
                            check((got > 0) == on, "mining " + id(s.block()) + " with the " + s.ability().getName() + " preset dropped " + got + " x " + id(s.on()) + " with the switch " + on);
                            if(!on) {
                                int plain = mine(helper, new ItemStack(pick), s.ability(), s.block(), s.off());
                                check(plain > 0, "mining " + id(s.block()) + " with the ability switched off dropped no " + id(s.off()));
                            }
                        }
                    }
                    check(listedLines[1] == listedLines[0] - 1, s.ability().getName() + ": the tooltip lists " + listedLines[0] + " tool abilities with the switch on and " + listedLines[1] + " with it off");
                    s.value().set(true);
                    restored = true;
                    check(s.ability().isAllowed(), s.ability().getName() + " is not allowed again after switching it back on");
                } finally {
                    if(!restored) s.value().set(true);
                }
            }
        }).run();
        passed("tool_ability_switches");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 14. xen crystal

    /**
     * ExplosionChaos.java:224-254: floater(r = 25, h = 75) moves every block with dx² + dy² + dz² < r² / 2 (integer 312) up by 75; :256-305: move
     * names every mob in the search box (radius + 1) Dinnerbone or Grumm (sheep jeb_) and shifts every entity whose eyes are closer than the radius
     * by (0, 75, 0). ItemDrop.java:157-162: crystal_xen calls both when dropped with dropCrys on.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_xen_crystal", timeoutTicks = 100)
    public static void xen_crystal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(8, 2, 8));
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(8.5, 2, 8.5));
        Sheep sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new Vec3(5.5, 2, 5.5));
        Zombie rim = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(8.5, 26, 8.5));
        Zombie far = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(8.5, 30, 8.5));
        guard(() -> {
            check(NtmItems.CRYSTAL_XEN.get() instanceof DangerousDropItem, "crystal_xen is " + NtmItems.CRYSTAL_XEN.get().getClass().getSimpleName());
            check(NtmConfig.COMMON.DROP_CRYSTAL.get(), "dropCrys is off");

            // floater, centred high above the test so that only the placed blocks are in the sphere
            BlockPos f = c.above(100);
            record Probe(BlockPos offset, boolean lifted) { }
            List<Probe> probes = List.of(new Probe(new BlockPos(0, 17, 0), true), new Probe(new BlockPos(0, -18, 0), false),
                    new Probe(new BlockPos(7, 14, 7), true), new Probe(new BlockPos(7, 15, 7), false), new Probe(new BlockPos(-8, -12, -8), true));
            for(Probe p : probes) level.setBlock(f.offset(p.offset()), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            ExplosionChaos.floater(level, f.getX(), f.getY(), f.getZ(), 25, 75);
            for(Probe p : probes) {
                BlockPos at = f.offset(p.offset());
                boolean stayed = level.getBlockState(at).is(Blocks.GOLD_BLOCK), moved = level.getBlockState(at.above(75)).is(Blocks.GOLD_BLOCK);
                check(p.lifted() ? (!stayed && moved) : (stayed && !moved), "offset " + p.offset() + " (" + (p.offset().getX() * p.offset().getX() + p.offset().getY() * p.offset().getY() + p.offset().getZ() * p.offset().getZ())
                        + " vs 312): stayed " + stayed + " moved " + moved);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at.above(75), Blocks.AIR.defaultBlockState(), 3);
            }

            double nearY = near.getY(), sheepY = sheep.getY(), rimY = rim.getY(), farY = far.getY();
            ExplosionChaos.move(level, c.getX(), c.getY(), c.getZ(), 25, 0, 75, 0);
            check(Math.abs(near.getY() - nearY - 75) < 1e-6, "the near zombie moved " + (near.getY() - nearY) + ", expected 75");
            check(Math.abs(sheep.getY() - sheepY - 75) < 1e-6, "the sheep moved " + (sheep.getY() - sheepY));
            String n = near.getCustomName() == null ? null : near.getCustomName().getString();
            check("Dinnerbone".equals(n) || "Grumm".equals(n), "the near zombie is named " + n);
            check(sheep.getCustomName() != null && sheep.getCustomName().getString().equals("jeb_"), "the sheep is named " + sheep.getCustomName());
            // the rim zombie's feet are 24 above the centre: inside the search box, its eyes 25.95 away, not closer than 25
            check(Math.abs(rim.getY() - rimY) < 1e-6, "the rim zombie moved " + (rim.getY() - rimY));
            check(rim.getCustomName() != null, "the rim zombie in the search box was not named");
            check(Math.abs(far.getY() - farY) < 1e-6 && far.getCustomName() == null, "the far zombie was affected: moved " + (far.getY() - farY) + " named " + far.getCustomName());
            for(Entity e : List.of(near, sheep, rim, far)) e.discard();
        }).run();
        passed("xen_crystal");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 15. fertilizer

    /**
     * ItemFertilizer.java:17-45: bone meal on the 3x3x3 around the clicked block, the centre forced to grow (:71-100, force), one item used when
     * anything was fertilized; :47-69 with DispenserBehaviorHandler.java:54-74 the same from a dispenser. PowderRecipes.java:75-76: calcium or any ash,
     * red phosphorus, niter and sulfur give 4 (NEO: the three ashes it has).
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_fertilizer", timeoutTicks = 200)
    public static void fertilizer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos disp = new BlockPos(3, 2, 12), crop = new BlockPos(4, 2, 12);
        helper.startSequence()
                .thenExecute(guard(() -> {
                    TestPlayer p = player(helper, "goal33e-fert");
                    BlockPos centre = new BlockPos(8, 2, 8);
                    for(int trial = 0; trial < 8; trial++) {
                        for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) {
                            helper.setBlock(centre.offset(x, -1, z), Blocks.DIRT);
                            helper.setBlock(centre.offset(x, 0, z), Blocks.OAK_SAPLING);
                        }
                        ItemStack stack = new ItemStack(NtmItems.POWDER_FERTILIZER.get(), 4);
                        use(level, p, stack, helper.absolutePos(centre));
                        BlockState mid = helper.getBlockState(centre);
                        check(!mid.is(Blocks.OAK_SAPLING) || mid.getValue(SaplingBlock.STAGE) == 1, "trial " + trial + ": the centre sapling did not grow: " + mid);
                        check(stack.getCount() == 3, "trial " + trial + ": " + stack.getCount() + " fertilizer left of 4");
                    }
                    for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) {
                        helper.setBlock(centre.offset(x, 0, z), Blocks.AIR);
                        helper.setBlock(centre.offset(x, -1, z), Blocks.AIR);
                    }
                    // dispenser facing a crop
                    helper.setBlock(disp, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
                    helper.setBlock(crop.below(), Blocks.FARMLAND);
                    helper.setBlock(crop, Blocks.WHEAT);
                    DispenserBlockEntity be = helper.getBlockEntity(disp);
                    be.setItem(0, new ItemStack(NtmItems.POWDER_FERTILIZER.get(), 4));
                    BlockPos east = helper.absolutePos(disp);
                    check(helper.absolutePos(crop).equals(east.east()), "the crop is not in front of the dispenser");
                    helper.setBlock(disp.west(), Blocks.REDSTONE_BLOCK);
                }))
                .thenIdle(10)
                .thenExecute(guard(() -> {
                    BlockState wheat = helper.getBlockState(crop);
                    check(wheat.is(Blocks.WHEAT) && wheat.getValue(CropBlock.AGE) > 0, "the dispensed fertilizer left the wheat at " + wheat);
                    DispenserBlockEntity be = helper.getBlockEntity(disp);
                    check(be.getItem(0).getCount() == 3, "the dispenser holds " + be.getItem(0) + ", expected 3 fertilizer");
                    for(String r : List.of("powder_fertilizer_from_calcium", "powder_fertilizer_from_ash")) {
                        var holder = level.getRecipeManager().byKey(rl(r));
                        check(holder.isPresent() && holder.get().value() instanceof CraftingRecipe, "hbmsntm:" + r + " is missing");
                        CraftingRecipe recipe = (CraftingRecipe) holder.get().value();
                        ItemStack out = recipe.getResultItem(level.registryAccess());
                        check(out.is(NtmItems.POWDER_FERTILIZER.get()) && out.getCount() == 4, r + " gives " + out + ", original 4");
                        List<Ingredient> ing = recipe.getIngredients();
                        check(ing.size() == 4, r + " has " + ing.size() + " ingredients");
                        Item first = r.endsWith("calcium") ? NtmItems.POWDER_CALCIUM.get() : NtmItems.POWDER_ASH_WOOD.get();
                        for(Item need : List.of(first, NtmItems.POWDER_FIRE.get(), NtmItems.NITER.get(), NtmItems.SULFUR.get())) {
                            boolean found = false;
                            for(Ingredient i : ing) if(i.test(new ItemStack(need))) found = true;
                            check(found, r + " does not take " + id(need));
                        }
                        if(r.endsWith("ash")) {
                            for(Item ash : List.of(NtmItems.POWDER_ASH_COAL.get(), NtmItems.POWDER_ASH_MISC.get())) {
                                boolean found = false;
                                for(Ingredient i : ing) if(i.test(new ItemStack(ash))) found = true;
                                check(found, r + " does not take " + id(ash));
                            }
                        }
                    }
                }))
                .thenExecute(() -> passed("fertilizer"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 16. rangefinder

    /** Collects the packets the server sends to this player instead of dropping them like FakePlayer's own handler. */
    private static final class PacketSink extends ServerGamePacketListenerImpl {
        final List<Packet<?>> sent = new ArrayList<>();

        PacketSink(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override
        public void send(Packet<?> packet) {
            this.sent.add(packet);
        }

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
            this.sent.add(packet);
        }
    }

    private static List<InformPlayer> informs(PacketSink sink) {
        List<InformPlayer> out = new ArrayList<>();
        for(Packet<?> p : sink.sent) if(p instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof InformPlayer i) out.add(i);
        return out;
    }

    /**
     * ItemRangefinder.java:22-39: from the eyes along the look vector up to 300 blocks, the first block hit; the distance truncated to one decimal
     * plus "m" goes to the player as a PlayerInformPacket with ID_DETONATOR (ServerProxy.java:31: 8) for 5000 ms; a miss sends nothing. The message as
     * shown on screen is client-side and not evidence.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_rangefinder", timeoutTicks = 100)
    public static void rangefinder(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            helper.setBlock(new BlockPos(12, 3, 8), Blocks.STONE);
            TestPlayer p = new TestPlayer(level, "goal33e-range");
            PacketSink sink = new PacketSink(p);
            Vec3 a = helper.absoluteVec(new Vec3(1.5, 2, 8.5));
            p.moveTo(a.x, a.y, a.z, -90F, 0F);
            ItemStack finder = new ItemStack(NtmItems.RANGEFINDER.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, finder);
            finder.use(level, p, InteractionHand.MAIN_HAND);
            List<InformPlayer> got = informs(sink);
            check(got.size() == 1, "the rangefinder sent " + got.size() + " inform packets: " + sink.sent);
            InformPlayer i = got.get(0);
            check(i.component().getString().equals("10.5m") && i.id() == 8 && i.millis() == 5000, "the rangefinder sent \"" + i.component().getString() + "\" id " + i.id() + " for " + i.millis() + " ms, expected \"10.5m\", 8, 5000");
            // the test structure is encased in barriers, so the miss is taken from 200 blocks above it, looking up out of the world
            sink.sent.clear();
            p.moveTo(a.x, a.y + 200, a.z, -90F, -90F);
            finder.use(level, p, InteractionHand.MAIN_HAND);
            check(informs(sink).isEmpty(), "looking at the sky sent " + informs(sink));
        }).run();
        passed("rangefinder");
        helper.succeed();
    }

    // ---------------------------------------------------------------- 17. falling soils

    /** ModBlocks.java:1687-1691: dirt_dead, dirt_oily, sand_dirty, sand_dirty_red and stone_cracked are BlockFalling. */
    @GameTest(template = TEMPLATE, batch = "hbm33e_falling_soils", timeoutTicks = 200)
    public static void falling_soils(GameTestHelper helper) {
        List<Block> soils = List.of(NtmBlocks.DIRT_DEAD.get(), NtmBlocks.DIRT_OILY.get(), NtmBlocks.SAND_OILY.get(), NtmBlocks.SAND_RED_OILY.get(), NtmBlocks.STONE_CRACKED.get());
        helper.startSequence()
                .thenExecute(guard(() -> {
                    for(int i = 0; i < soils.size(); i++) {
                        Block b = soils.get(i);
                        check(b instanceof FallingBlock, id(b) + " is " + b.getClass().getSimpleName() + ", original BlockFalling");
                        int x = 2 + i * 2;
                        helper.setBlock(new BlockPos(x, 1, 3), Blocks.STONE);
                        helper.setBlock(new BlockPos(x, 6, 3), b);
                        helper.setBlock(new BlockPos(x, 1, 10), Blocks.STONE);
                        helper.setBlock(new BlockPos(x, 2, 10), b);
                    }
                }))
                .thenIdle(5)
                .thenExecute(() -> {
                    for(int i = 0; i < soils.size(); i++) helper.setBlock(new BlockPos(2 + i * 2, 2, 11), Blocks.STONE);
                })
                .thenWaitUntil(() -> {
                    for(int i = 0; i < soils.size(); i++) {
                        int x = 2 + i * 2;
                        check(helper.getBlockState(new BlockPos(x, 2, 3)).is(soils.get(i)) && helper.getBlockState(new BlockPos(x, 6, 3)).isAir(), id(soils.get(i)) + " has not landed yet");
                    }
                })
                .thenExecute(guard(() -> {
                    for(int i = 0; i < soils.size(); i++) {
                        check(helper.getBlockState(new BlockPos(2 + i * 2, 2, 10)).is(soils.get(i)), id(soils.get(i)) + " on stone moved after a neighbour update: " + helper.getBlockState(new BlockPos(2 + i * 2, 2, 10)));
                    }
                }))
                .thenExecute(() -> passed("falling_soils"))
                .thenSucceed();
    }

    // ---------------------------------------------------------------- 18. small items handed over from 33D

    /**
     * GenericRecipes.java:340-345: a pool label line is "  " + GRAY + count + "x " + getDisplayName() + " (chance%)". ModBlocks.java:1336:
     * ore_bedrock_oil noMobSpawn. 1.7.10 keeps each drop of an exploded block with chance 1 / size: waste_log, block_meteor_treasure and
     * plant_mustard_willow need the explosion rules. ModBlocks.java:1651 glass_quartz is Material.packedIce (map: ice, note block: harp) and :1476
     * reinforced_laminate Material.rock (stone, bass drum). The generated pickaxe tag lists every block once.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_small_items", timeoutTicks = 100)
    public static void small_items(GameTestHelper helper) {
        guard(() -> {
            ServerLevel level = helper.getLevel();
            String[] label = new GenericRecipes.ChanceOutputMulti(new GenericRecipes.ChanceOutput(new ItemStack(Items.STONE), 1), new GenericRecipes.ChanceOutput(new ItemStack(Items.DIRT), 1)).getLabel();
            check(label.length == 3, "pool label " + String.join(" | ", label));
            check(label[1].equals("  " + ChatFormatting.GRAY + "1x Stone (50.0%)") && label[2].equals("  " + ChatFormatting.GRAY + "1x Dirt (50.0%)"), "pool label lines \"" + label[1] + "\" / \"" + label[2] + "\"");

            BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
            Block oil = NtmBlocks.ORE_BEDROCK_OIL.get();
            check(oil instanceof NoSpawnBlock && !oil.defaultBlockState().isValidSpawn(level, pos, EntityType.ZOMBIE), "ore_bedrock_oil is " + oil.getClass().getSimpleName() + " and a spawn surface");

            // 1.7.10 rolls each drop against the explosion after the drop is chosen: per-drop decay, never an entry condition that would shift the
            // pool's weights or fall through to the next alternative
            for(Block b : List.of(NtmBlocks.WASTE_LOG.get(), NtmBlocks.BLOCK_METEOR_TREASURE.get())) {
                String table = lootJson(helper, b);
                check(!table.contains("minecraft:survives_explosion"), id(b) + " loot has a survives_explosion condition: " + table);
                List<JsonObject> entries = new ArrayList<>();
                itemEntries(JsonParser.parseString(table), entries);
                int decaying = 0;
                for(JsonObject e : entries) {
                    if(e.get("name").getAsString().equals(id(b))) continue; // the silk touch drop
                    check(e.toString().contains("minecraft:explosion_decay"), id(b) + " entry " + e.get("name") + " has no explosion_decay: " + e);
                    decaying++;
                }
                check(decaying == (b == NtmBlocks.WASTE_LOG.get() ? 2 : 12), id(b) + " has " + decaying + " decaying entries");
            }
            JsonObject willow = JsonParser.parseString(lootJson(helper, NtmBlocks.PLANT_MUSTARD_WILLOW.get())).getAsJsonObject();
            JsonArray pools = willow.getAsJsonArray("pools");
            check(pools.size() == 2, "plant_mustard_willow has " + pools.size() + " pools");
            JsonObject sapling = pools.get(0).getAsJsonObject(), leaves = pools.get(1).getAsJsonObject();
            check(sapling.has("conditions") && sapling.get("conditions").toString().contains("minecraft:survives_explosion"), "the mustard willow sapling pool has no pool-level survives_explosion: " + sapling);
            check(!sapling.get("entries").toString().contains("survives_explosion") && !leaves.toString().contains("survives_explosion"), "a mustard willow entry carries survives_explosion: " + willow);
            check(leaves.get("entries").toString().contains("minecraft:explosion_decay"), "the mustard willow leaves have no explosion_decay: " + leaves);

            BlockState quartz = NtmBlocks.GLASS_QUARTZ.get().defaultBlockState(), laminate = NtmBlocks.REINFORCED_LAMINATE.get().defaultBlockState();
            check(quartz.getMapColor(level, pos) == MapColor.ICE && quartz.instrument() == NoteBlockInstrument.HARP, "glass_quartz map " + quartz.getMapColor(level, pos).id + " instrument " + quartz.instrument());
            check(laminate.getMapColor(level, pos) == MapColor.STONE && laminate.instrument() == NoteBlockInstrument.BASEDRUM, "reinforced_laminate map " + laminate.getMapColor(level, pos).id + " instrument " + laminate.instrument());

            int own = 0;
            for(Resource r : level.getServer().getResourceManager().getResourceStack(ResourceLocation.withDefaultNamespace("tags/block/mineable/pickaxe.json"))) {
                try(InputStream in = r.open()) {
                    JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    if(!json.toString().contains(NuclearTechMod.MODID + ":")) continue;
                    own++;
                    JsonArray values = json.getAsJsonArray("values");
                    Set<String> seen = new HashSet<>();
                    List<String> dupes = new ArrayList<>();
                    for(JsonElement e : values) if(!seen.add(e.toString())) dupes.add(e.toString());
                    check(dupes.isEmpty(), "the pickaxe tag from " + r.sourcePackId() + " repeats " + dupes);
                    check(seen.contains("\"hbmsntm:block_meteor_molten\"") && seen.contains("\"hbmsntm:steel_scaffold\""), "the pickaxe tag lost block_meteor_molten or steel_scaffold");
                } catch(IOException e) {
                    throw new GameTestAssertException("Unexpected " + e);
                }
            }
            check(own == 1, own + " pickaxe tag files name hbmsntm blocks");
        }).run();
        passed("small_items");
        helper.succeed();
    }

    /** Every "minecraft:item" loot entry of a decoded table, nested alternatives included. */
    private static void itemEntries(JsonElement e, List<JsonObject> out) {
        if(e.isJsonArray()) {
            for(JsonElement c : e.getAsJsonArray()) itemEntries(c, out);
        } else if(e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if(o.has("type") && o.get("type").getAsString().equals("minecraft:item") && o.has("name")) out.add(o);
            for(Map.Entry<String, JsonElement> m : o.entrySet()) if(m.getKey().equals("entries") || m.getKey().equals("children") || m.getKey().equals("pools")) itemEntries(m.getValue(), out);
        }
    }

    // ---------------------------------------------------------------- 19. config keys

    private static void configKeys(Object config, String prefix, Set<String> out) {
        if(config instanceof com.electronwill.nightconfig.core.UnmodifiableConfig c) {
            for(Map.Entry<String, Object> e : c.valueMap().entrySet()) {
                String path = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
                if(e.getValue() instanceof com.electronwill.nightconfig.core.UnmodifiableConfig) configKeys(e.getValue(), path, out);
                else out.add(path);
            }
        }
    }

    /**
     * WeaponConfig dropCrys (read at ItemDrop.java:157) is wired to the xen crystal, so the common config keeps it; the held-crate switch
     * (ItemBlockStorageCrate.java:40-51) is not ported, so the server config has no crate_open_held (NEO decision of 2026-11-22), and neither has
     * any language key.
     */
    @GameTest(template = TEMPLATE, batch = "hbm33e_config_keys", timeoutTicks = 100)
    public static void config_keys(GameTestHelper helper) {
        guard(() -> {
            Set<String> common = new TreeSet<>(), server = new TreeSet<>();
            configKeys(NtmConfig.COMMON_SPEC.getSpec(), "", common);
            configKeys(NtmConfig.SERVER_SPEC.getSpec(), "", server);
            check(common.stream().anyMatch(k -> k.equals("dropCrys") || k.endsWith(".dropCrys")), "the common config has no dropCrys: " + common);
            check(server.stream().noneMatch(k -> k.contains("crate_open_held")), "the server config still has crate_open_held: " + server);
            check(server.stream().anyMatch(k -> k.contains("crate_keep_contents")), "the server config walk found no crate_keep_contents: " + server);
            JsonObject en = lang("en_us.json"), zh = lang("zh_cn.json");
            for(JsonObject l : List.of(en, zh)) {
                check(!l.has("hbmsntm.configuration.crate_open_held") && !l.has("hbmsntm.configuration.crate_open_held.tooltip"), "a crate_open_held language key remains");
                check(l.has("hbmsntm.configuration.dropCrys") && l.has("hbmsntm.configuration.dropCrys.tooltip"), "dropCrys lost a language key");
            }
        }).run();
        passed("config_keys");
        helper.succeed();
    }
}
