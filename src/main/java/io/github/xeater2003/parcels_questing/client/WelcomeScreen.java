package io.github.xeater2003.parcels_questing.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shown on a player's first join when they have no party team. Uses FTB Teams' own commands. */
public class WelcomeScreen extends Screen {
    private static final int WIDTH = 240;
    private static final int HEIGHT = 150;
    /** null on the first page, otherwise "create" or "join". */
    private String mode;

    public WelcomeScreen() {
        super(Component.literal("Welcome to Parcels & Co."));
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private void button(String label, int x, int y, int w, FlatButton.Style style, Runnable action) {
        addRenderableWidget(new FlatButton(left() + x, top() + y, w, 18, label, style, action).themed(Gui.Theme.MAILBOX));
    }

    private void page(String next) {
        mode = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        if (mode == null) {
            button("Create a team", 20, 88, 96, FlatButton.Style.PRIMARY, () -> page("create"));
            button("Join a team", 124, 88, 96, FlatButton.Style.PRIMARY, () -> page("join"));
            button("Later", 90, 122, 60, FlatButton.Style.PLAIN, this::onClose);
            return;
        }
        EditBox name = new EditBox(font, left() + 30, top() + 80, 180, 18, Component.literal("Team name"));
        name.setHint(Component.literal("Team name"));
        name.setMaxLength(40);
        addRenderableWidget(name);
        setInitialFocus(name);
        button(mode.equals("create") ? "Create" : "Join", 124, 112, 86, FlatButton.Style.PRIMARY, () -> {
            String team = name.getValue().strip();
            if (team.isEmpty()) return;
            minecraft.player.connection.sendCommand("ftbteams party " + mode + " " + team);
            onClose();
        });
        button("Back", 30, 112, 86, FlatButton.Style.PLAIN, () -> page(null));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Gui.window(g, font, Gui.Theme.MAILBOX, left(), top(), WIDTH, HEIGHT, title.getString());
        String text = mode == null
                ? "Contracts belong to teams. Create your own or join a friend's to start delivering."
                : mode.equals("create") ? "Pick a name for your team."
                : "A member has to invite you first. Then type the team's name, or click the invitation in chat.";
        int line = 0;
        for (var part : font.split(Component.literal(text), WIDTH - 30)) {
            g.drawString(font, part, left() + 15, top() + 28 + 11 * line++, Gui.TEXT, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
