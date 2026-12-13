package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;

class TraderToast implements Toast {
    private final Network.Toast toast;

    TraderToast(Network.Toast toast) {
        this.toast = toast;
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent component, long visibleFor) {
        var font = component.getMinecraft().font;
        Gui.round(g, 0, 1, width(), height() - 2, 0xF0252C3D);
        g.fill(2, 3, 4, height() - 3, Gui.ACCENT);
        Skins.face(g, toast.skin(), 8, 8, 2);
        g.drawString(font, toast.title(), 30, 7, 0xFF8FB8FF, false);
        g.drawString(font, font.plainSubstrByWidth(toast.text(), width() - 34), 30, 18, 0xFFFFFFFF, false);
        return visibleFor < 5000 * component.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }
}
