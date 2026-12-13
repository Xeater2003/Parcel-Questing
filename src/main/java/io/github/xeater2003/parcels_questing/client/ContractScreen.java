package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import io.github.xeater2003.parcels_questing.net.ContractView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** One contract per page: the trader on the left, the letter and requirements on the right. */
public class ContractScreen extends Screen {
    private static final int WIDTH = 282;
    private static final int HEIGHT = 216;

    private final List<ContractView> contracts;
    private int page;
    private int scroll;
    private Button previous;
    private Button next;

    public ContractScreen(List<ContractView> contracts) {
        super(Component.literal("Contracts"));
        this.contracts = contracts;
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        previous = addRenderableWidget(new FlatButton(left() + 8, top() + HEIGHT - 22, 20, 16, "<", FlatButton.Style.PLAIN, () -> turn(-1)).themed(Gui.Theme.BOARD));
        next = addRenderableWidget(new FlatButton(left() + 58, top() + HEIGHT - 22, 20, 16, ">", FlatButton.Style.PLAIN, () -> turn(1)).themed(Gui.Theme.BOARD));
        addRenderableWidget(new VoiceButton(left() + 20, top() + 18 + 151,
                () -> contracts.isEmpty() ? VoiceInfo.NONE : contracts.get(page).voice()).themed(Gui.Theme.BOARD));
        turn(0);
    }

    private void turn(int by) {
        page = Math.clamp(page + by, 0, Math.max(0, contracts.size() - 1));
        scroll = 0;
        previous.visible = next.visible = contracts.size() > 1;
        previous.active = page > 0;
        next.active = page < contracts.size() - 1;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Gui.window(g, font, Gui.Theme.BOARD, left(), top(), WIDTH, HEIGHT,
                contracts.size() > 1 ? "Contracts  " + (page + 1) + "/" + contracts.size() : "Contract");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        ContractPanel.clearHovered();
        super.render(g, mouseX, mouseY, partial);
        int x = left();
        int y = top();
        if (contracts.isEmpty()) {
            g.drawString(font, "No active tasks", x + 10, y + 26, Gui.TEXT, false);
            return;
        }
        scroll = ContractPanel.draw(g, font, Gui.Theme.BOARD, contracts.get(page), x + 6, y + 18, scroll, mouseX, mouseY);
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
        if (!(getFocused() instanceof net.minecraft.client.gui.components.EditBox) && ContractPanel.lookup(key)) return true;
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
