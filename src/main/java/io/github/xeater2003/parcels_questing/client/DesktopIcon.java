package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** An app on the desktop: picture, name and an optional unread badge. */
class DesktopIcon extends Button {
    static final int WIDTH = 46;
    static final int HEIGHT = 46;
    private final ResourceLocation texture;
    private final long badge;

    DesktopIcon(int x, int y, String name, long badge, Runnable action) {
        super(x, y, WIDTH, HEIGHT, Component.literal(name), b -> action.run(), DEFAULT_NARRATION);
        texture = ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID,
                "textures/gui/icon_" + name.toLowerCase(java.util.Locale.ROOT) + ".png");
        this.badge = badge;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (isHoveredOrFocused()) Gui.round(g, getX(), getY(), width, height, 0x50FFFFFF);
        g.blit(texture, getX() + 7, getY() + 2, 32, 32, 0, 0, 64, 64, 64, 64);
        var font = Minecraft.getInstance().font;
        g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 36, 0xFFFFFFFF);
        if (badge > 0) {
            String count = badge > 9 ? "9+" : String.valueOf(badge);
            Gui.round(g, getX() + 31, getY(), 13, 11, 0xFFE5484D);
            g.drawString(font, count, getX() + 38 - font.width(count) / 2, getY() + 2, 0xFFFFFFFF, false);
        }
    }
}
