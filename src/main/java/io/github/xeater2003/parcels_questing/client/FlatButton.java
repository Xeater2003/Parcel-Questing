package io.github.xeater2003.parcels_questing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A flat button: filled (the main action), plain, or a list row with left-aligned text. */
class FlatButton extends Button {
    enum Style { PRIMARY, PLAIN, ROW }

    private final Style style;
    private Gui.Theme theme = Gui.Theme.COMPUTER;

    FlatButton(int x, int y, int width, int height, String label, Style style, Runnable action) {
        super(x, y, width, height, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
        this.style = style;
    }

    FlatButton themed(Gui.Theme theme) {
        this.theme = theme;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        boolean hot = active && isHoveredOrFocused();
        int fill = switch (style) {
            case PRIMARY -> !active ? 0xFFB9BCC4 : hot ? theme.accentHover() : theme.accent();
            case PLAIN -> !active ? 0xFFEDEDEF : hot ? theme.edge() : theme.soft();
            case ROW -> hot ? 0xFFD6E4FF : 0xFFFFFFFF;
        };
        Gui.round(g, getX(), getY(), width, height, fill);
        var font = Minecraft.getInstance().font;
        int color = style == Style.PRIMARY ? 0xFFFFFFFF : active ? Gui.TEXT : Gui.MUTED;
        String label = font.plainSubstrByWidth(getMessage().getString(), width - 8);
        int x = style == Style.ROW ? getX() + 8 : getX() + (width - font.width(label)) / 2;
        g.drawString(font, label, x, getY() + (height - 8) / 2, color, false);
    }
}
