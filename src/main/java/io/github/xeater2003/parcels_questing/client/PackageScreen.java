package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.menu.PackageMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class PackageScreen extends AbstractContainerScreen<PackageMenu> {
    private Button seal;

    public PackageScreen(PackageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PackageMenu.WIDTH;
        imageHeight = 154;
    }

    @Override
    protected void init() {
        super.init();
        seal = addRenderableWidget(new FlatButton(leftPos + imageWidth / 2 - 25, topPos + 45, 50, 17, "Seal", FlatButton.Style.PRIMARY,
                () -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PackageMenu.SEAL_BUTTON)).themed(Gui.Theme.CARDBOARD));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        seal.active = menu.canSeal();
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        Gui.window(g, font, Gui.Theme.CARDBOARD, leftPos, topPos, imageWidth, imageHeight, title.getString());
        Gui.slots(g, Gui.Theme.CARDBOARD, leftPos, topPos, menu.slots);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // The title is in the window's title bar.
    }
}
