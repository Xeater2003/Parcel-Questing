package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.ModRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public class LetterScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 180;
    private final ModRegistry.LetterData letter;
    private int scroll;

    public LetterScreen(ModRegistry.LetterData letter) {
        super(Component.literal(letter.title()));
        this.letter = letter;
    }

    @Override
    protected void init() {
        addRenderableWidget(new VoiceButton((width + WIDTH) / 2 - 60, (height + HEIGHT) / 2 - 20, letter::voice));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        // A sheet of ruled paper.
        Gui.round(g, x + 2, y + 3, WIDTH, HEIGHT, 0x50000000);
        Gui.round(g, x, y, WIDTH, HEIGHT, 0xFFFDF8EA);
        for (int line = y + 59; line < y + HEIGHT - 20; line += 10) g.fill(x + 10, line, x + WIDTH - 10, line + 1, 0xFFE8DFC6);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        Gui.round(g, x + 8, y + 8, 36, 36, 0xFFBFD6F7);
        Skins.face(g, letter.skin(), x + 10, y + 10, 4);
        g.drawString(font, title, x + 52, y + 14, Gui.TEXT, false);
        g.drawString(font, "from " + letter.trader(), x + 52, y + 27, Gui.MUTED, false);
        List<FormattedCharSequence> lines = font.split(Component.literal(letter.text()), WIDTH - 24);
        int shown = 10;
        scroll = Math.clamp(scroll, 0, Math.max(0, lines.size() - shown));
        for (int i = 0; i < Math.min(shown, lines.size()); i++) {
            g.drawString(font, lines.get(scroll + i), x + 12, y + 50 + i * 10, Gui.TEXT, false);
        }
        g.drawString(font, "- " + letter.trader(), x + 12, y + HEIGHT - 14, Gui.TEXT, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        return true;
    }

    @Override
    public void removed() {
        VoicePlayer.stop();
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
