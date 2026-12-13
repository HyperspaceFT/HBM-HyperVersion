package com.hbm.blocks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

/**
 * The bracketed tag lines the original appends after a block item's own tooltip (BlockTags.java: registerTags in init, the colours in
 * EnumBlockTag, drawTooltip at EventPriority.LOW). NEO's heaters call {@link #append} at the end of their appendHoverText, so the tags
 * follow the block's own lines but precede the lines NEO's ItemTooltipEvent handler adds (with advanced tooltips, the tag lists), where
 * the original's LOW handler puts them last.
 */
public final class BlockTooltipTags {

    public enum Tag {
        HEAT_SOURCE(ChatFormatting.RED),
        POLLUTING(ChatFormatting.GRAY);

        public final ChatFormatting color;
        public final String key;

        Tag(ChatFormatting color) {
            this.color = color;
            this.key = "blocktag." + this.name().toLowerCase(Locale.US);
        }

        public Component line() {
            return Component.translatable(this.key).withStyle(this.color);
        }
    }

    private BlockTooltipTags() { }

    /**
     * The original tags the firebox and the oil burner HEAT_SOURCE, POLLUTING and EXHAUST_COMPATIBLE, the electric and heat exchanging heaters
     * HEAT_SOURCE. NEO has no exhaust pipe, and its firebox emits no soot (HeaterFireboxBlockEntity has no pollution call, the original's is
     * TileEntityFireboxBase.java:110), so the firebox keeps HEAT_SOURCE only; the oil burner does pollute (HeaterOilburnerBlockEntity.pollute).
     */
    public static List<Tag> of(Block block) {
        if(block == NtmBlocks.HEATER_OILBURNER.get()) return List.of(Tag.HEAT_SOURCE, Tag.POLLUTING);
        if(block == NtmBlocks.HEATER_FIREBOX.get() || block == NtmBlocks.HEATER_ELECTRIC.get() || block == NtmBlocks.HEATER_HEATEX.get()) return List.of(Tag.HEAT_SOURCE);
        return List.of();
    }

    public static void append(Block block, List<Component> tooltip) {
        for(Tag tag : of(block)) {
            tooltip.add(tag.line());
        }
    }
}
