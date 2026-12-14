package io.github.xeater2003.parcels_questing.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A game on the computer. It runs only on the client and is forgotten when left.
 * Coordinates are relative to the top left of the play area.
 */
abstract class MiniGame {
    static final int WIDTH = 296;
    static final int HEIGHT = 164;

    /** Moves the game on and draws it. */
    abstract void draw(GuiGraphics g, Font font, int mouseX, int mouseY);

    /** The line above the play area. */
    abstract String status();

    boolean key(int key) {
        return false;
    }

    void click(double x, double y, int button) {
    }

    static void centred(GuiGraphics g, Font font, String text, int y, int color) {
        g.drawString(font, text, (WIDTH - font.width(text)) / 2, y, color, false);
    }

    /** A message over the middle of the play area. */
    static void banner(GuiGraphics g, Font font, String text) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        int w = font.width(text) + 20;
        Gui.round(g, (WIDTH - w) / 2, HEIGHT / 2 - 10, w, 20, 0xF0252C3D);
        centred(g, font, text, HEIGHT / 2 - 4, 0xFFFFFFFF);
        g.pose().popPose();
    }
}
