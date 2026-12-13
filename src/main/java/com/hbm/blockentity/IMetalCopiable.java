package com.hbm.blockentity;

import com.hbm.interfaces.ICopiable;
import com.hbm.inventory.material.Mats;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Original IMetalCopiable: copies the ids of the molten metals a machine holds as the settings tool's matFilter; pasting does nothing. */
public interface IMetalCopiable extends ICopiable {

    /** The settings tool's key for the copied material ids, an int array. */
    String MAT_FILTER = "matFilter";

    int[] getMatsToCopy();

    @Override
    default CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        int[] ids = getMatsToCopy();
        if (ids.length > 0) tag.putIntArray(MAT_FILTER, ids);
        return tag;
    }

    @Override
    default String[] infoForDisplay(Level level, BlockPos pos) {
        int[] ids = getMatsToCopy();
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            names[i] = Mats.matById.get(ids[i]).getDescriptionId();
        }
        return names;
    }

    @Override
    default void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) { }
}
