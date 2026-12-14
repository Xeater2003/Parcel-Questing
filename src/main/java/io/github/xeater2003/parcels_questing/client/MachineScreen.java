package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.logistics.MachineBlockEntity;
import io.github.xeater2003.parcels_questing.logistics.MachineKind;
import io.github.xeater2003.parcels_questing.logistics.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Boxes and machines: slots, energy and fluid bars, and the liquifier's direction button. */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MachineMenu.WIDTH;
        imageHeight = MachineMenu.inventoryY(menu.kind, menu.slots.size() - 36) + 82;
    }

    private MachineKind kind() {
        return menu.kind == MachineMenu.BOX ? null : MachineKind.values()[menu.kind];
    }

    private Gui.Theme theme() {
        if (kind() == null) return Gui.Theme.CARDBOARD;
        return switch (kind()) {
            case PACKAGER -> Gui.Theme.PACKAGER;
            case LIQUIFIER -> Gui.Theme.LIQUIFIER;
            case DRONE_PAD -> Gui.Theme.DRONE;
            case VAN_GARAGE -> Gui.Theme.GARAGE;
            case LAUNCH_PAD -> Gui.Theme.ROCKET;
        };
    }

    @Override
    protected void init() {
        super.init();
        if (kind() == MachineKind.LIQUIFIER) {
            addRenderableWidget(new FlatButton(leftPos + 70, topPos + 28, 36, 16, "<->", FlatButton.Style.PRIMARY,
                    () -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MachineMenu.MODE_BUTTON)).themed(theme()));
        }
    }

    private void bar(GuiGraphics g, int x, int amount, int color) {
        Gui.round(g, leftPos + x, topPos + 22, 12, 60, theme().soft());
        int height = (int) (58L * amount / MachineBlockEntity.CAPACITY);
        g.fill(leftPos + x + 1, topPos + 81 - height, leftPos + x + 11, topPos + 81, color);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        if (kind() == null) return;
        if (isHovering(8, 22, 12, 60, mouseX, mouseY)) {
            g.renderTooltip(font, Component.literal(menu.data.get(0) + " / " + MachineBlockEntity.CAPACITY + " FE"), mouseX, mouseY);
        }
        if (!kind().station() && isHovering(24, 22, 12, 60, mouseX, mouseY)) {
            g.renderComponentTooltip(font, List.of(Component.literal(menu.data.get(1) + " / " + MachineBlockEntity.CAPACITY + " mB")),
                    mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        Gui.window(g, font, theme(), leftPos, topPos, imageWidth, imageHeight, title.getString());
        Gui.slots(g, theme(), leftPos, topPos, menu.slots);
        if (kind() == null) return;
        bar(g, 8, menu.data.get(0), 0xFFE5484D);
        if (!kind().station()) bar(g, 24, menu.data.get(1), 0xFFF2C230);
    }

    private void label(GuiGraphics g, String text, int center, int y) {
        g.drawString(font, text, center - font.width(text) / 2, y, Gui.MUTED, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        if (kind() == null) return;
        label(g, "Upgrade", 152, kind() == MachineKind.LAUNCH_PAD ? 49 : 73);
        switch (kind()) {
            case PACKAGER -> {
                label(g, "Items", 52, 48);
                label(g, "->", 79, 32);
                label(g, "Box", 106, 48);
            }
            case LIQUIFIER -> {
                label(g, "Power", 52, 48);
                label(g, "Fluid", 124, 48);
                label(g, menu.data.get(2) == 0 ? "FE to liquid" : "Liquid to FE", 88, 64);
            }
            case DRONE_PAD -> {
                label(g, "Send", 70, 48);
                label(g, "Returned", 112, 48);
            }
            case VAN_GARAGE -> {
                label(g, "Send", 61, 64);
                label(g, "Returned", 115, 64);
            }
            case LAUNCH_PAD -> {
                label(g, "Send", 50, 78);
                label(g, "Returned", 108, 78);
            }
        }
    }
}
