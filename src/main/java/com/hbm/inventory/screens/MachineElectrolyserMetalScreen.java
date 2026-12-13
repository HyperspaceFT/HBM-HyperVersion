package com.hbm.inventory.screens;

import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.menus.MachineElectrolyserMetalMenu;
import com.hbm.main.NuclearTechMod;
import com.hbm.network.toserver.CompoundTagControl;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Original GUIElectrolyserMetal. */
public class MachineElectrolyserMetalScreen extends InfoScreen<MachineElectrolyserMetalMenu> {

    private static final ResourceLocation TEXTURE = NuclearTechMod.withDefaultNamespace("textures/gui/processing/gui_electrolyser_metal.png");
    /** The progress bar, which fills upwards from y 71; also the JEI recipe click area. */
    public static final int PROGRESS_X = 7, PROGRESS_Y = 45, PROGRESS_WIDTH = 22, PROGRESS_HEIGHT = 26;

    private final MachineElectrolyserBlockEntity be;

    public MachineElectrolyserMetalScreen(MachineElectrolyserMetalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.be = menu.be;
        this.imageWidth = 210;
        this.imageHeight = 204;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);

        this.be.tanks[3].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 36, this.topPos + 18, 16, 52);

        this.drawCustomInfoStat(guiGraphics, mouseX, mouseY, this.leftPos + 58, this.topPos + 18, 34, 42, mouseX, mouseY, this.stackInfo(this.be.leftStack));
        this.drawCustomInfoStat(guiGraphics, mouseX, mouseY, this.leftPos + 96, this.topPos + 18, 34, 42, mouseX, mouseY, this.stackInfo(this.be.rightStack));

        this.drawElectricityInfo(guiGraphics, mouseX, mouseY, this.leftPos + 186, this.topPos + 18, 16, 89, this.be.power, MachineElectrolyserBlockEntity.MAX_POWER);

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    /** The material and its amount in blocks, ingots, nuggets and quanta, or in mB while shift is held; the original's "Empty" is hard-coded English. */
    private Component stackInfo(MaterialStack stack) {
        if(stack == null) return Component.translatable("container.machine_crucible.empty").withStyle(ChatFormatting.RED);
        return Component.empty().append(stack.material.getName()).append(": " + Mats.formatAmount(stack.amount, Screen.hasShiftDown())).withStyle(ChatFormatting.YELLOW);
    }

    /** The button to the fluid page (original mouseClicked, :58-67); the server switches the menu. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(this.isHovered(mouseX, mouseY, 8, 82, 54, 12)) {
            this.click();
            CompoundTag data = new CompoundTag();
            data.putBoolean("sgf", true);
            PacketDistributor.sendToServer(new CompoundTagControl(data, this.be.getBlockPos()));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.imageWidth / 2 - this.font.width(this.title) / 2 - 16, 7, 0xFFFFFF, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, 8, this.imageHeight - 94, 4210752, false);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);

        this.drawMolten(guiGraphics, this.be.leftStack, 58);
        this.drawMolten(guiGraphics, this.be.rightStack, 96);

        int p = (int) (this.be.power * 89 / MachineElectrolyserBlockEntity.MAX_POWER);
        guiGraphics.blit(TEXTURE, this.leftPos + 186, this.topPos + 107 - p, 210, 89 - p, 16, p);

        if(this.be.power >= this.be.usageOre) {
            guiGraphics.blit(TEXTURE, this.leftPos + 190, this.topPos + 4, 226, 25, 9, 12);
        }

        // The synced duration is at least 1; the guard only covers a block entity that has not been synced yet.
        int o = this.be.progressOre * 26 / Math.max(this.be.processOreTime, 1);
        guiGraphics.blit(TEXTURE, this.leftPos + 7, this.topPos + 71 - o, 226, 25 - o, 22, o);

        this.be.tanks[3].renderTank(this.leftPos + 36, this.topPos + 70, 0F, 16, 52);
    }

    /** A molten stack as a bar 34 wide and up to 42 high, tinted in the material's molten colour. */
    private void drawMolten(GuiGraphics guiGraphics, MaterialStack stack, int x) {
        if(stack == null) return;

        int p = stack.amount * 42 / MachineElectrolyserBlockEntity.MAX_MATERIAL;
        int color = stack.material.moltenColor;
        RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
        guiGraphics.blit(TEXTURE, this.leftPos + x, this.topPos + 60 - p, 210, 131 - p, 34, p);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }
}
