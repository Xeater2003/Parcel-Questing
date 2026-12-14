package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Answering a trader: their question and up to three replies. */
public class ReplyScreen extends Screen {
    private static final int WIDTH = 240;
    private static final int HEIGHT = 170;
    private final Network.OpenReply reply;

    public ReplyScreen(Network.OpenReply reply) {
        super(Component.literal(reply.title()));
        this.reply = reply;
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        for (int i = 0; i < reply.options().size(); i++) {
            int number = i + 1;
            addRenderableWidget(new FlatButton(x + 10, y + 86 + i * 21, WIDTH - 20, 18, reply.options().get(i),
                    FlatButton.Style.ROW, () -> {
                minecraft.player.connection.sendCommand("parcels reply " + reply.id() + " " + number);
                onClose();
            }));
        }
        addRenderableWidget(new FlatButton(x + WIDTH - 66, y + HEIGHT - 20, 56, 16, "Not now",
                FlatButton.Style.PLAIN, this::onClose));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        Gui.window(g, font, Gui.Theme.BOARD, x, y, WIDTH, HEIGHT, reply.trader());
        Gui.round(g, x + 8, y + 24, 36, 36, 0xFFBFD6F7);
        Skins.face(g, reply.skin(), x + 10, y + 26, 4);
        String question = reply.question().isBlank() ? "What do you say?" : reply.question();
        List<FormattedCharSequence> lines = font.split(Component.literal(question), WIDTH - 60);
        for (int i = 0; i < Math.min(6, lines.size()); i++) {
            g.drawString(font, lines.get(i), x + 52, y + 24 + i * 10, Gui.TEXT, false);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (Gui.closes(this, key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
