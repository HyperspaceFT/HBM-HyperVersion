package com.hbm.render.item;

import com.hbm.inventory.MetaHelper;
import com.hbm.main.ResourceManager;
import com.hbm.render.util.RenderContext;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;

/** The large gear as the Stirling model's cog (original ItemRenderLibrary gear_large entry): meta 0 plain, otherwise steel. */
public class RenderLargeGearItem extends ItemRenderBase {

    @Override
    public void renderInventory(ItemStack stack, MultiBufferSource buffer) {
        RenderContext.translate(0F, -7F, 0F);
        RenderContext.scale(6F, 6F, 6F);
        RenderContext.mulPose(Axis.YP.rotationDegrees(-45F));
        RenderContext.mulPose(Axis.XP.rotationDegrees(30F));
        RenderContext.translate(0F, 1.375F, 0F);
        RenderContext.mulPose(Axis.ZP.rotationDegrees((System.currentTimeMillis() % 3600) * 0.1F));
        RenderContext.translate(0F, -1.375F, 0F);
    }

    @Override
    public void renderCommon(ItemStack stack, MultiBufferSource buffer) {
        RenderContext.translate(0F, 0F, -0.875F);

        RenderSystem.setShaderTexture(0, MetaHelper.getMeta(stack) == 0 ? ResourceManager.STIRLING_TEX : ResourceManager.STIRLING_STEEL_TEX);
        ResourceManager.stirling.renderPart("Cog");
    }
}
