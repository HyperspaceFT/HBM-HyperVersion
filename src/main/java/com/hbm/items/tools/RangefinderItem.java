package com.hbm.items.tools;

import com.hbm.lib.Library;
import com.hbm.main.NuclearTechModClient;
import com.hbm.network.toclient.InformPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Original ItemRangefinder.java:21-39 without the polarized variant. */
public class RangefinderItem extends Item {

    public RangefinderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {

        if(!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            Vec3 start = player.getEyePosition();
            Vec3 end = start.add(player.getLookAngle().scale(300));

            // the original's flags: liquids are passed through, blocks without a collision box are ignored, a miss returns nothing
            BlockHitResult bhr = Library.rayTraceBlocks(level, start, end, false, true, false);

            if(bhr != null && bhr.getType() == HitResult.Type.BLOCK) {
                double dist = start.distanceTo(bhr.getLocation());
                // truncated to one decimal, as the original
                String msg = ((int) (dist * 10D)) / 10D + "m";
                PacketDistributor.sendToPlayer(serverPlayer, new InformPlayer(Component.literal(msg), NuclearTechModClient.ID_DETONATOR, 5000));
            }
        }

        return InteractionResultHolder.pass(player.getItemInHand(usedHand));
    }
}
