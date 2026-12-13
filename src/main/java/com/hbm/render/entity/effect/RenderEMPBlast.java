package com.hbm.render.entity.effect;

import com.hbm.entity.effect.EMPBlast;
import com.hbm.main.ResourceManager;
import com.hbm.render.material.Material;
import com.hbm.render.material.Material.ShadeMode;
import com.hbm.render.util.RenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class RenderEMPBlast extends EntityRenderer<EMPBlast> {

    private static Material material;

    public RenderEMPBlast(EntityRendererProvider.Context context) {
        super(context);

        if(material == null) {
            material = Material.builder().texture(ResourceManager.EMP_BLAST_TEX).lightingMode(ShadeMode.OFF).backfaceCulling(false).build();
        }
    }

    // The scale grows by whole blocks per tick without interpolation, as in the original.
    @Override
    public void render(EMPBlast blast, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {

        RenderContext.setup(poseStack, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        RenderContext.scale(blast.scale, 1F, blast.scale);
        ResourceManager.ring.renderAll(material);

        RenderContext.end();
    }

    @Override public ResourceLocation getTextureLocation(EMPBlast blast) { return ResourceManager.EMP_BLAST_TEX; }
}
