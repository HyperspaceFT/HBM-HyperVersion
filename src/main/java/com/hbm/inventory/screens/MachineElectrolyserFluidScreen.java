package com.hbm.inventory.screens;

import com.hbm.blockentity.machine.MachineElectrolyserBlockEntity;
import com.hbm.inventory.menus.MachineElectrolyserFluidMenu;
import com.hbm.main.NuclearTechMod;
import com.hbm.network.toserver.CompoundTagControl;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Original GUIElectrolyserFluid. */
public class MachineElectrolyserFluidScreen extends InfoScreen<MachineElectrolyserFluidMenu> {

    private static final ResourceLocation TEXTURE = NuclearTechMod.withDefaultNamespace("textures/gui/processing/gui_electrolyser_fluid.png");
    /** The progress bar; also the JEI recipe click area. */
    public static final int PROGRESS_X = 62, PROGRESS_Y = 26, PROGRESS_WIDTH = 12, PROGRESS_HEIGHT = 41;

    private final MachineElectrolyserBlockEntity be;

    public MachineElectrolyserFluidScreen(MachineElectrolyserFluidMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.be = menu.be;
        this.imageWidth = 210;
        this.imageHeight = 204;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);

        this.be.tanks[0].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 42, this.topPos + 18, 16, 52);
        this.be.tanks[1].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 96, this.topPos + 18, 16, 52);
        this.be.tanks[2].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 116, this.topPos + 18, 16, 52);

        this.drawElectricityInfo(guiGraphics, mouseX, mouseY, this.leftPos + 186, this.topPos + 18, 16, 89, this.be.power, MachineElectrolyserBlockEntity.MAX_POWER);

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    /** The button to the metal page (original mouseClicked, :42-51); the server switches the menu. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(this.isHovered(mouseX, mouseY, 8, 82, 54, 12)) {
            this.click();
            CompoundTag data = new CompoundTag();
            data.putBoolean("sgm", true);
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

        int p = (int) (this.be.power * 89 / MachineElectrolyserBlockEntity.MAX_POWER);
        guiGraphics.blit(TEXTURE, this.leftPos + 186, this.topPos + 107 - p, 210, 89 - p, 16, p);

        if(this.be.power >= this.be.usageFluid) {
            guiGraphics.blit(TEXTURE, this.leftPos + 190, this.topPos + 4, 226, 40, 9, 12);
        }

        // The synced duration is at least 1; the guard only covers a block entity that has not been synced yet.
        int e = this.be.progressFluid * 41 / Math.max(this.be.processFluidTime, 1);
        guiGraphics.blit(TEXTURE, this.leftPos + PROGRESS_X, this.topPos + PROGRESS_Y, 226, 0, PROGRESS_WIDTH, e);

        this.be.tanks[0].renderTank(this.leftPos + 42, this.topPos + 70, 0F, 16, 52);
        this.be.tanks[1].renderTank(this.leftPos + 96, this.topPos + 70, 0F, 16, 52);
        this.be.tanks[2].renderTank(this.leftPos + 116, this.topPos + 70, 0F, 16, 52);
    }
}
