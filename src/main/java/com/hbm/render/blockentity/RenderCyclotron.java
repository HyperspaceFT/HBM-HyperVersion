package com.hbm.render.blockentity;

import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.main.ResourceManager;
import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.util.RenderContext;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Original RenderCyclotron and its item renderer (ItemRenderLibrary.java:43-56). The machine does not turn with its facing. The plugs
 * are not ported, so the four plug parts always show their empty textures and the text drawn with all four plugged never appears.
 */
public class RenderCyclotron extends BlockEntityRendererNT<MachineCyclotronBlockEntity> implements IBEWLRProvider {

    @Override
    public BlockEntityRenderer<MachineCyclotronBlockEntity> create(Context context) {
        return new RenderCyclotron();
    }

    @Override
    public void render(MachineCyclotronBlockEntity be, MultiBufferSource buffer, float partialTicks) {
        RenderContext.translate(0.5F, 0F, 0.5F);

        RenderSystem.disableCull();
        renderModel();
        RenderSystem.enableCull();
    }

    private void renderModel() {
        bindTexture(ResourceManager.CYCLOTRON_TEX);
        ResourceManager.cyclotron.renderPart("Body");
        bindTexture(ResourceManager.CYCLOTRON_ASHES_TEX);
        ResourceManager.cyclotron.renderPart("B1");
        bindTexture(ResourceManager.CYCLOTRON_BOOK_TEX);
        ResourceManager.cyclotron.renderPart("B2");
        bindTexture(ResourceManager.CYCLOTRON_GAVEL_TEX);
        ResourceManager.cyclotron.renderPart("B3");
        bindTexture(ResourceManager.CYCLOTRON_COIN_TEX);
        ResourceManager.cyclotron.renderPart("B4");
    }

    @Override
    public AABB getRenderBoundingBox(MachineCyclotronBlockEntity be) {
        return be.getRenderBoundingBox();
    }

    @Override
    public Item getItemForRenderer() {
        return NtmBlocks.MACHINE_CYCLOTRON.asItem();
    }

    @Override
    public BlockEntityWithoutLevelRenderer getRenderer() {
        return new ItemRenderBase() {
            @Override
            public void renderInventory(ItemStack stack, MultiBufferSource buffer) {
                RenderContext.translate(0F, -1F, 0F);
                RenderContext.scale(2.75F, 2.75F, 2.75F);
            }

            @Override
            public void renderCommon(ItemStack stack, MultiBufferSource buffer) {
                renderModel();
            }
        };
    }
}
