package io.github.xeater2003.parcels_questing.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;

/** The shared look: rounded windows with a blue title bar, soft slots. */
final class Gui {
    static final int TEXT = 0xFF222B3D;
    static final int MUTED = 0xFF6B7690;
    static final int ACCENT = 0xFF2F6BD8;
    static final int BODY = 0xFFF4F6FB;
    static final int SOFT = 0xFFE4E9F4;
    static final int TITLE_HEIGHT = 16;

    private Gui() {
    }

    /** A rectangle with slightly rounded corners. */
    static void round(GuiGraphics g, int x, int y, int width, int height, int color) {
        g.fill(x + 2, y, x + width - 2, y + height, color);
        g.fill(x + 1, y + 1, x + 2, y + height - 1, color);
        g.fill(x + width - 2, y + 1, x + width - 1, y + height - 1, color);
        g.fill(x, y + 2, x + 1, y + height - 2, color);
        g.fill(x + width - 1, y + 2, x + width, y + height - 2, color);
    }

    static void window(GuiGraphics g, Font font, int x, int y, int width, int height, String title) {
        round(g, x - 1, y + 2, width + 4, height + 1, 0x50000000);
        round(g, x, y, width, height, BODY);
        round(g, x, y, width, TITLE_HEIGHT, ACCENT);
        g.fill(x, y + TITLE_HEIGHT - 2, x + width, y + TITLE_HEIGHT, ACCENT);
        g.fill(x, y + TITLE_HEIGHT, x + width, y + TITLE_HEIGHT + 1, 0xFF2455AE);
        g.drawString(font, title, x + 7, y + 4, 0xFFFFFFFF, false);
    }

    /** Whether a key press should close a screen: the inventory key, unless the player is typing. */
    static boolean closes(Screen screen, int key, int scanCode) {
        return !(screen.getFocused() instanceof EditBox)
                && Minecraft.getInstance().options.keyInventory.matches(key, scanCode);
    }

    static void slot(GuiGraphics g, int x, int y) {
        round(g, x - 1, y - 1, 18, 18, 0xFFC3CBDD);
        g.fill(x, y, x + 16, y + 16, SOFT);
    }

    static void slots(GuiGraphics g, int x, int y, Iterable<Slot> slots) {
        for (Slot slot : slots) slot(g, x + slot.x, y + slot.y);
    }
}
