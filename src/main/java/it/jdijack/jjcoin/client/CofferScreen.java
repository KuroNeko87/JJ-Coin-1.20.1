package it.jdijack.jjcoin.client;

import it.jdijack.jjcoin.JJCoin;
import it.jdijack.jjcoin.menu.CofferMenu;
import it.jdijack.jjcoin.menu.CofferSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** 1.12.2 GuiCofferContainer + GuiContainerExtended: chest-style screen, pile sizes in small print, total value top right. */
public class CofferScreen extends AbstractContainerScreen<CofferMenu> {
    private static final ResourceLocation BACKGROUND = JJCoin.id("textures/gui/coffer.png");
    private static final float COUNT_SCALE = 0.75F;

    public CofferScreen(CofferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    /** Runs after the slots are drawn, with the screen origin at the top-left of the panel. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        String total = String.valueOf(menu.getTotalValue());
        graphics.drawString(font, total, imageWidth - 8 - font.width(total), titleLabelY, 0x404040, false);

        for (Slot slot : menu.slots) {
            if (slot instanceof CofferSlot pile && pile.getPileCount() > 1) {
                drawPileCount(graphics, slot.x, slot.y, String.valueOf(pile.getPileCount()));
            }
        }
    }

    private void drawPileCount(GuiGraphics graphics, int slotX, int slotY, String text) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        // Same placement as 1.12.2 RenderItemExtended: bottom-right corner of the slot, 3/4 size
        float x = slotX + 19 - 2 - font.width(text) * COUNT_SCALE;
        float y = slotY + 6 + 3 + (1.0F / (COUNT_SCALE * COUNT_SCALE) - 1.0F);
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(COUNT_SCALE, COUNT_SCALE, 1.0F);
        graphics.drawString(font, text, 0, 0, 0xFFFFFF, true);
        graphics.pose().popPose();
    }
}
