package com.hbm.inventory.screens;

import com.hbm.blockentity.machine.MachineCyclotronBlockEntity;
import com.hbm.inventory.menus.MachineCyclotronMenu;
import com.hbm.main.NuclearTechMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Original GUIMachineCyclotron. */
public class MachineCyclotronScreen extends InfoScreen<MachineCyclotronMenu> {

    private static final ResourceLocation TEXTURE = NuclearTechMod.withDefaultNamespace("textures/gui/machine/gui_cyclotron.png");

    private final MachineCyclotronBlockEntity be;

    public MachineCyclotronScreen(MachineCyclotronMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.be = menu.be;
        this.imageWidth = 190;
        this.imageHeight = 215;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);

        this.drawElectricityInfo(guiGraphics, mouseX, mouseY, this.leftPos + 168, this.topPos + 18, 16, 63, this.be.power, MachineCyclotronBlockEntity.MAX_POWER);

        this.be.tanks[0].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 11, this.topPos + 81, 34, 7);
        this.be.tanks[1].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 11, this.topPos + 90, 34, 7);
        this.be.tanks[2].renderTankTooltip(guiGraphics, mouseX, mouseY, this.leftPos + 107, this.topPos + 81, 34, 16);

        this.drawCustomInfoStat(guiGraphics, mouseX, mouseY, this.leftPos + 49, this.topPos + 85, 8, 8, mouseX, mouseY, this.getUpgradeInfo(this.be));

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, 79 - this.font.width(this.title) / 2, 6, 4210752, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, 15, this.imageHeight - 96 + 2, 4210752, false);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);

        int k = (int) (this.be.power * 63 / MachineCyclotronBlockEntity.MAX_POWER);
        guiGraphics.blit(TEXTURE, this.leftPos + 168, this.topPos + 80 - k, 190, 62 - k, 16, k);

        int l = this.be.progress * 34 / MachineCyclotronBlockEntity.DURATION;
        guiGraphics.blit(TEXTURE, this.leftPos + 48, this.topPos + 27, 206, 0, l, 34);

        // The lamp is lit while the drawn bar is wider than zero, from 21 ticks of progress on (original :63-67).
        if(l > 0) {
            guiGraphics.blit(TEXTURE, this.leftPos + 172, this.topPos + 4, 190, 63, 9, 12);
        }

        this.drawInfoPanel(guiGraphics, this.leftPos + 49, this.topPos + 85, 8);

        this.be.tanks[0].renderTank(this.leftPos + 11, this.topPos + 88, 0F, 34, 7, 1);
        this.be.tanks[1].renderTank(this.leftPos + 11, this.topPos + 97, 0F, 34, 7, 1);
        this.be.tanks[2].renderTank(this.leftPos + 107, this.topPos + 97, 0F, 34, 16, 1);
    }
}
