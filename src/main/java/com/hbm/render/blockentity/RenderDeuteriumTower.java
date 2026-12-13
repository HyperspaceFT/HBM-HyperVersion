package com.hbm.render.blockentity;

import com.hbm.blockentity.machine.MachineDeuteriumTowerBlockEntity;
import com.hbm.blocks.DummyableBlock;
import com.hbm.blocks.NtmBlocks;
import com.hbm.main.ResourceManager;
import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.util.RenderContext;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Original RenderDeuteriumTower. The render distance is 256 blocks as in the original (getMaxRenderDistanceSquared 65,536, TOWER:56-60). */
public class RenderDeuteriumTower extends BlockEntityRendererNT<MachineDeuteriumTowerBlockEntity> implements IBEWLRProvider {

    @Override
    public BlockEntityRenderer<MachineDeuteriumTowerBlockEntity> create(Context context) {
        return new RenderDeuteriumTower();
    }

    @Override
    public void render(MachineDeuteriumTowerBlockEntity be, MultiBufferSource buffer, float partialTicks) {
        Direction facing = be.getBlockState().getValue(DummyableBlock.FACING);

        // The original (:15-35) draws from the core's corner: it turns by 180 degrees, then by the facing's angle, and translates in the turned
        // frame. Combined, the model (x and z -1..1) moves to the centre of the 2x2 footprint and turns by the total angle.
        switch(facing) {
            case NORTH -> {
                RenderContext.translate(0F, 0F, 1F);
                RenderContext.mulPose(Axis.YP.rotationDegrees(180F));
            }
            case SOUTH -> RenderContext.translate(1F, 0F, 0F);
            case WEST -> {
                RenderContext.translate(1F, 0F, 1F);
                RenderContext.mulPose(Axis.YP.rotationDegrees(270F));
            }
            case EAST -> RenderContext.mulPose(Axis.YP.rotationDegrees(90F));
            default -> { }
        }

        RenderSystem.disableCull();
        bindTexture(ResourceManager.DEUTERIUM_TOWER_TEX);
        ResourceManager.deuterium_tower.renderAll();
        RenderSystem.enableCull();
    }

    @Override
    public AABB getRenderBoundingBox(MachineDeuteriumTowerBlockEntity be) {
        return be.getRenderBoundingBox();
    }

    @Override
    public Item getItemForRenderer() {
        return NtmBlocks.MACHINE_DEUTERIUM_TOWER.asItem();
    }

    /** Original ItemRenderLibrary.java:861-873. */
    @Override
    public BlockEntityWithoutLevelRenderer getRenderer() {
        return new ItemRenderBase() {
            @Override
            public void renderInventory(ItemStack stack, MultiBufferSource buffer) {
                RenderContext.translate(0F, -5F, 0F);
                RenderContext.scale(3F, 3F, 3F);
            }

            @Override
            public void renderCommon(ItemStack stack, MultiBufferSource buffer) {
                RenderContext.mulPose(Axis.YP.rotationDegrees(180F));
                RenderContext.scale(0.5F, 0.5F, 0.5F);
                bindTexture(ResourceManager.DEUTERIUM_TOWER_TEX);
                ResourceManager.deuterium_tower.renderAll();
            }
        };
    }
}
