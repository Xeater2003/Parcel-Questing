package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.menu.MailboxMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class MailboxScreen extends AbstractContainerScreen<MailboxMenu> {
    public MailboxScreen(MailboxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MailboxMenu.WIDTH;
        imageHeight = 198;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        Gui.window(g, font, Gui.Theme.MAILBOX, leftPos, topPos, imageWidth, imageHeight, title.getString());
        Gui.slots(g, Gui.Theme.MAILBOX, leftPos, topPos, menu.slots);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, "Inbox", 8, 20, Gui.MUTED, false);
        g.drawString(font, "Outbox", 8, 69, Gui.MUTED, false);
        int seconds = menu.ticksLeft() / 20;
        String left = String.format("Next emptying in %02d:%02d", seconds / 60, seconds % 60);
        g.drawString(font, left, imageWidth - 8 - font.width(left), 69, Gui.Theme.MAILBOX.accent(), false);
    }
}
