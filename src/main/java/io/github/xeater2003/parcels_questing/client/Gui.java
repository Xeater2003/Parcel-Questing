package io.github.xeater2003.parcels_questing.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;

/** The shared look: rounded windows and soft slots, in a colour scheme that fits what was opened. */
final class Gui {
    static final int TEXT = 0xFF222B3D;
    static final int MUTED = 0xFF6B7690;
    static final int ACCENT = 0xFF2F6BD8;
    static final int BODY = 0xFFF4F6FB;
    static final int SOFT = 0xFFE4E9F4;
    static final int TITLE_HEIGHT = 16;

    /** accent: title bar and main buttons. soft: rows, bars and empty slots. edge: around slots. */
    record Theme(int accent, int accentHover, int body, int soft, int edge) {
        /** The computer. */
        static final Theme COMPUTER = new Theme(ACCENT, 0xFF4A86F0, BODY, SOFT, 0xFFC3CBDD);
        static final Theme MAILBOX = new Theme(0xFFC1302C, 0xFFDA4A45, 0xFFFBF4F3, 0xFFF3DEDC, 0xFFD9B1AE);
        /** Envelopes, parcels and cardboard boxes. */
        static final Theme CARDBOARD = new Theme(0xFF9A6633, 0xFFB57E47, 0xFFFAF4E8, 0xFFEDDFC4, 0xFFCBB48C);
        /** Contracts from the bulletin board: wood and paper. */
        static final Theme BOARD = new Theme(0xFF6E4524, 0xFF8A5A32, 0xFFFDF8EA, 0xFFF0E5C9, 0xFFD3C29C);
        static final Theme PACKAGER = new Theme(0xFF4F5663, 0xFF6A7282, 0xFFF2F3F5, 0xFFE0E3E8, 0xFFBCC1CB);
        static final Theme LIQUIFIER = new Theme(0xFFB97D00, 0xFFD6960C, 0xFFFFF9E6, 0xFFF8EABA, 0xFFDDC677);
        static final Theme GARAGE = new Theme(0xFF1F7A63, 0xFF2A9A7E, 0xFFF1F8F5, 0xFFDDEDE6, 0xFFA9CFC0);
        static final Theme ROCKET = new Theme(0xFF4A2F7A, 0xFF6542A0, 0xFFF5F2FB, 0xFFE7E0F5, 0xFFC2B3E0);
        static final Theme DRONE = new Theme(0xFF23272F, 0xFF3A404C, 0xFFF6F3E6, 0xFFEAE4C8, 0xFFC9B969);
    }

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
        window(g, font, Theme.COMPUTER, x, y, width, height, title);
    }

    static void window(GuiGraphics g, Font font, Theme theme, int x, int y, int width, int height, String title) {
        round(g, x - 1, y + 2, width + 4, height + 1, 0x50000000);
        round(g, x, y, width, height, theme.body());
        round(g, x, y, width, TITLE_HEIGHT, theme.accent());
        g.fill(x, y + TITLE_HEIGHT - 2, x + width, y + TITLE_HEIGHT, theme.accent());
        g.fill(x, y + TITLE_HEIGHT, x + width, y + TITLE_HEIGHT + 1, theme.edge());
        g.drawString(font, title, x + 7, y + 4, 0xFFFFFFFF, false);
    }

    /** Whether a key press should close a screen: the inventory key, unless the player is typing. */
    static boolean closes(Screen screen, int key, int scanCode) {
        return !(screen.getFocused() instanceof EditBox)
                && Minecraft.getInstance().options.keyInventory.matches(key, scanCode);
    }

    static void slot(GuiGraphics g, Theme theme, int x, int y) {
        round(g, x - 1, y - 1, 18, 18, theme.edge());
        g.fill(x, y, x + 16, y + 16, theme.soft());
    }

    static void slots(GuiGraphics g, Theme theme, int x, int y, Iterable<Slot> slots) {
        for (Slot slot : slots) slot(g, theme, x + slot.x, y + slot.y);
    }
}
