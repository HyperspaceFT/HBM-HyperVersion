package com.hbm.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.blockentity.machine.storage.MachineFluidTankBlockEntity;
import com.hbm.blocks.BlockTooltipTags;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.blocks.NtmBlocks;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.main.NuclearTechMod;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static com.hbm.gametest.SmokeTestSupport.check;
import static com.hbm.gametest.SmokeTestSupport.guard;

/**
 * Server-side tests for 1.1A (migration/1.1/A.md section 2): the logical part of the tooltip lines adapted from the original
 * 9889c8e8f..a6d198175. Every test has its own batch.
 * <p>
 * Expected values come from the ORIGINAL at a6d198175: BlockTags.java (the heaters' tags and colours), MachineFluidTank.java:211-217 (the
 * tank's five lines and colours) with ItemBlockBase.java:67-73 (their order before the stored contents), and en_US.lang (blocktag.*
 * :221-223, tile.flow_control_pump.desc :5611, tile.network_separator.desc :6017).
 * <p>
 * Real classes and state: the registered blocks, BlockTooltipTags, MachineFluidTankBlock.appendHoverText called with an empty tooltip
 * context, a fresh MachineFluidTankBlockEntity, and en_us.json and zh_cn.json read from the mod's classpath. Not evidence: the client
 * (ITooltipProvider.addStandardInfo goes through Screen.hasShiftDown and cannot run here, so the heaters', the separator's and the
 * pump's tooltips are not built), the rendering of the lines, and 1.7.10 itself.
 */
@GameTestHolder(NuclearTechMod.MODID)
@PrefixGameTestTemplate(false)
public class V11AGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEMPLATE = "gametest_empty";
    private static final String TAG = "[hbm-11a]";

    private static Runnable passed(String test) {
        return () -> LOGGER.info("{} {} passed", TAG, test);
    }

    /**
     * The original tags (BlockTags.java init) the firebox and the oil burner HEAT_SOURCE, POLLUTING, EXHAUST_COMPATIBLE and the electric and
     * heat exchanging heaters HEAT_SOURCE, coloured RED, GRAY, GRAY (EnumBlockTag), keyed blocktag.&lt;name&gt; and worded "[Heat Source]" and
     * "[Polluting]" (en_US.lang:222-223). NEO leaves out EXHAUST_COMPATIBLE (no exhaust pipe) and the firebox's POLLUTING (its firebox emits no
     * soot); the oven has no tag in either.
     */
    @GameTest(template = TEMPLATE, batch = "hbm11a_heater_block_tags", timeoutTicks = 100)
    public static void heater_block_tags(GameTestHelper helper) {
        guard(() -> {
            List<BlockTooltipTags.Tag> heat = List.of(BlockTooltipTags.Tag.HEAT_SOURCE);
            checkTags(NtmBlocks.HEATER_FIREBOX.get(), heat);
            checkTags(NtmBlocks.HEATER_OILBURNER.get(), List.of(BlockTooltipTags.Tag.HEAT_SOURCE, BlockTooltipTags.Tag.POLLUTING));
            checkTags(NtmBlocks.HEATER_ELECTRIC.get(), heat);
            checkTags(NtmBlocks.HEATER_HEATEX.get(), heat);
            checkTags(NtmBlocks.HEATER_OVEN.get(), List.of());

            checkLine(BlockTooltipTags.Tag.HEAT_SOURCE.line(), "blocktag.heat_source", ChatFormatting.RED, "the heat source tag");
            checkLine(BlockTooltipTags.Tag.POLLUTING.line(), "blocktag.polluting", ChatFormatting.GRAY, "the polluting tag");

            List<Component> lines = new ArrayList<>();
            BlockTooltipTags.append(NtmBlocks.HEATER_OILBURNER.get(), lines);
            check(lines.size() == 2, "the oil burner appends " + lines.size() + " tag lines, expected 2");
            checkLine(lines.get(0), "blocktag.heat_source", ChatFormatting.RED, "the oil burner's first tag");
            checkLine(lines.get(1), "blocktag.polluting", ChatFormatting.GRAY, "the oil burner's second tag");

            JsonObject en = lang("en_us.json");
            JsonObject zh = lang("zh_cn.json");
            checkText(en, "blocktag.heat_source", "[Heat Source]");
            checkText(en, "blocktag.polluting", "[Polluting]");
            checkTranslated(zh, "blocktag.heat_source");
            checkTranslated(zh, "blocktag.polluting");
        }).run();
        passed("heater_block_tags").run();
        helper.succeed();
    }

    /**
     * MachineFluidTank.java:211-217 lists, before the stored contents (ItemBlockBase.java:67-73), "Capacity: 256,000mB" in AQUA, "Can store hot
     * fluids" and "Can store corrosive fluids" in GREEN, "Cannot store highly corrosive fluids" and "Cannot store antimatter" in YELLOW. NEO uses
     * its existing keys desc.capacity, desc.canhot, desc.cancor, desc.cannothighcor, desc.cannotam; the capacity is the core's tank, grouped as
     * "256,000". An item without stored contents shows these five lines only; one with a stored tank (the persistent "Tank" data the core writes)
     * shows its fill line in YELLOW after them (MachineFluidTank.java:133-137).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11a_fluid_tank_tooltip", timeoutTicks = 100)
    public static void fluid_tank_tooltip(GameTestHelper helper) {
        guard(() -> {
            ItemStack stack = new ItemStack(NtmBlocks.MACHINE_FLUID_TANK.get().asItem());
            List<Component> lines = new ArrayList<>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            check(lines.size() == 5, "the empty fluid tank item shows " + lines.size() + " lines, expected 5: " + lines);

            MachineFluidTankBlockEntity core = new MachineFluidTankBlockEntity(BlockPos.ZERO, NtmBlocks.MACHINE_FLUID_TANK.get().defaultBlockState());
            check(core.tank.getMaxFill() == 256_000, "the fluid tank holds " + core.tank.getMaxFill() + " mB, expected 256000");
            TranslatableContents capacity = checkLine(lines.get(0), "desc.capacity", ChatFormatting.AQUA, "the capacity line");
            String expected = String.format(Locale.US, "%,d", core.tank.getMaxFill());
            check(expected.equals("256,000"), "the expected capacity text is " + expected);
            check(capacity.getArgs().length == 1 && expected.equals(String.valueOf(capacity.getArgs()[0])),
                    "the capacity line's argument is " + Arrays.toString(capacity.getArgs()) + ", expected " + expected);
            checkLine(lines.get(1), "desc.canhot", ChatFormatting.GREEN, "the hot fluids line");
            checkLine(lines.get(2), "desc.cancor", ChatFormatting.GREEN, "the corrosive fluids line");
            checkLine(lines.get(3), "desc.cannothighcor", ChatFormatting.YELLOW, "the highly corrosive fluids line");
            checkLine(lines.get(4), "desc.cannotam", ChatFormatting.YELLOW, "the antimatter line");

            FluidTank stored = new FluidTank(Fluids.WATER, 256_000);
            stored.setFill(1000);
            CompoundTag persistent = new CompoundTag();
            stored.writeToNBT(persistent, "Tank");
            CompoundTag data = new CompoundTag();
            data.put("persistent", persistent);
            ItemStack filled = new ItemStack(NtmBlocks.MACHINE_FLUID_TANK.get().asItem());
            filled.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            List<Component> filledLines = new ArrayList<>();
            filled.getItem().appendHoverText(filled, Item.TooltipContext.EMPTY, filledLines, TooltipFlag.NORMAL);
            check(filledLines.size() == 6, "the filled fluid tank item shows " + filledLines.size() + " lines, expected 6: " + filledLines);
            checkLine(filledLines.get(0), "desc.capacity", ChatFormatting.AQUA, "the filled tank's first line");
            checkLine(filledLines.get(4), "desc.cannotam", ChatFormatting.YELLOW, "the filled tank's fifth line");
            Component contents = filledLines.get(5);
            check(contents.getString().startsWith("1000/256000mB "), "the stored contents line is \"" + contents.getString() + "\", expected it to start with 1000/256000mB");
            check(Objects.equals(contents.getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.YELLOW)), "the stored contents line is not YELLOW: " + contents.getStyle().getColor());

            JsonObject en = lang("en_us.json");
            JsonObject zh = lang("zh_cn.json");
            for(String key : List.of("desc.capacity", "desc.canhot", "desc.cancor", "desc.cannothighcor", "desc.cannotam")) {
                check(en.has(key), "en_us.json lacks " + key);
                checkTranslated(zh, key);
            }
        }).run();
        passed("fluid_tank_tooltip").run();
        helper.succeed();
    }

    /**
     * The original's BlockNetworkSeparator and FlowControlPump call addStandardInfo, which reads the block's own .desc key: in NEO
     * block.hbmsntm.network_separator.desc and block.hbmsntm.flow_control_pump.desc, worded as the original's tile.*.desc (en_US.lang:6017, :5611).
     */
    @GameTest(template = TEMPLATE, batch = "hbm11a_network_control_desc", timeoutTicks = 100)
    public static void network_control_descriptions(GameTestHelper helper) {
        guard(() -> {
            JsonObject en = lang("en_us.json");
            JsonObject zh = lang("zh_cn.json");
            checkDescription(NtmBlocks.NETWORK_SEPARATOR.get(), "block.hbmsntm.network_separator.desc",
                    "Unidirectional power conductor.$Allows power flow to be throttled$and prioritized.", en, zh);
            checkDescription(NtmBlocks.FLOW_CONTROL_PUMP.get(), "block.hbmsntm.flow_control_pump.desc",
                    "Unidirectional fluid conductor.$Allows flow to be throttled$and prioritized.", en, zh);
        }).run();
        passed("network_control_descriptions").run();
        helper.succeed();
    }

    private static void checkTags(Block block, List<BlockTooltipTags.Tag> expected) {
        List<BlockTooltipTags.Tag> tags = BlockTooltipTags.of(block);
        check(tags.equals(expected), block.getDescriptionId() + " has the tags " + tags + ", expected " + expected);
    }

    private static void checkDescription(Block block, String key, String text, JsonObject en, JsonObject zh) {
        check(block instanceof ITooltipProvider, block.getDescriptionId() + " is not an ITooltipProvider");
        check((block.getDescriptionId() + ".desc").equals(key), block.getDescriptionId() + ".desc is not " + key);
        checkText(en, key, text);
        checkTranslated(zh, key);
        int segments = text.split("\\$").length;
        check(zh.get(key).getAsString().split("\\$").length == segments, "the Chinese " + key + " does not have " + segments + " lines");
    }

    private static TranslatableContents checkLine(Component line, String key, ChatFormatting color, String label) {
        check(line.getContents() instanceof TranslatableContents, label + " is not a translatable component: " + line);
        TranslatableContents contents = (TranslatableContents) line.getContents();
        check(key.equals(contents.getKey()), label + " has the key " + contents.getKey() + ", expected " + key);
        check(Objects.equals(line.getStyle().getColor(), TextColor.fromLegacyFormat(color)), label + " has the colour " + line.getStyle().getColor() + ", expected " + color);
        return contents;
    }

    private static void checkText(JsonObject en, String key, String text) {
        check(en.has(key), "en_us.json lacks " + key);
        check(text.equals(en.get(key).getAsString()), "en_us.json " + key + " is \"" + en.get(key).getAsString() + "\", expected \"" + text + "\"");
    }

    private static void checkTranslated(JsonObject zh, String key) {
        check(zh.has(key) && !zh.get(key).getAsString().isBlank(), "zh_cn.json lacks " + key);
    }

    private static JsonObject lang(String file) {
        String path = "/assets/hbmsntm/lang/" + file;
        try(InputStream in = V11AGameTests.class.getResourceAsStream(path)) {
            check(in != null, path + " is not on the classpath");
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            check(parsed.isJsonObject(), path + " is not a JSON object");
            return parsed.getAsJsonObject();
        } catch(IOException e) {
            throw new GameTestAssertException("Unexpected " + e);
        }
    }
}
