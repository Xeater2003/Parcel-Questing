package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.net.ComputerAction;
import io.github.xeater2003.parcels_questing.net.ComputerState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/** A small desktop: Mail, Shop, Notes, the contract Log and a few games. */
public class ComputerScreen extends Screen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 236;
    private static final int ROWS = 7;
    private static final int ROW = 20;
    private static final int TASKBAR = 20;
    /** The app window inside the desktop, and where its content starts. */
    private static final int WINDOW_X = 8;
    private static final int WINDOW_Y = 5;
    private static final int WINDOW_W = 304;
    private static final int WINDOW_H = 206;
    private static final int CONTENT_Y = WINDOW_Y + Gui.TITLE_HEIGHT + 2;
    private static final int PANEL_X = WINDOW_X + 17;
    private static final ResourceLocation WALLPAPER = texture("wallpaper");
    private static final ResourceLocation START = texture("start");
    private static final UUID NONE = new UUID(0, 0);

    private enum App { DESKTOP, MAIL, SHOP, NOTES, LOG, GAMES }

    private ComputerState state;
    private App app = App.DESKTOP;
    /** Which mail or log entry is open, or -1 for the list. */
    private UUID openMail;
    private int openLog = -1;
    private int note;
    private int scroll;
    private UUID confirming;
    private String search = "";
    /** The game being played, or null for the list of games. Kept here so that new mail doesn't restart it. */
    private MiniGame game;
    private Supplier<MiniGame> newGame;
    private String gameName;
    /** Where the play area starts. */
    private static final int GAME_X = WINDOW_X + (WINDOW_W - MiniGame.WIDTH) / 2;
    private static final int GAME_Y = CONTENT_Y + 20;

    public ComputerScreen(ComputerState state) {
        super(Component.literal("Computer"));
        this.state = state;
    }

    void update(ComputerState state) {
        this.state = state;
        rebuildWidgets();
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "textures/gui/" + name + ".png");
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private void send(ComputerAction.Kind kind, UUID id) {
        PacketDistributor.sendToServer(new ComputerAction(state.pos(), kind, id));
    }

    private void button(String label, int x, int y, int w, FlatButton.Style style, Runnable action) {
        addRenderableWidget(new FlatButton(left() + x, top() + y, w, 18, label, style, action));
    }

    private void open(App next) {
        app = next;
        openMail = null;
        openLog = -1;
        game = null;
        confirming = null;
        scroll = 0;
        note = 0;
        rebuildWidgets();
    }

    private void redraw() {
        rebuildWidgets();
    }

    private ComputerState.Mail mail() {
        return state.mails().stream().filter(m -> m.id().equals(openMail)).findFirst().orElse(null);
    }

    private List<ComputerState.Entry> log() {
        String wanted = search.toLowerCase(Locale.ROOT);
        return state.log().stream()
                .filter(e -> e.contract().trader().toLowerCase(Locale.ROOT).contains(wanted)).toList();
    }

    private ComputerState.Listing listing(UUID id) {
        return state.offers().stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
    }

    private void icon(int index, String name, long badge, App target) {
        addRenderableWidget(new DesktopIcon(left() + 10 + index / 4 * (DesktopIcon.WIDTH + 4),
                top() + 8 + index % 4 * (DesktopIcon.HEIGHT + 4), name, badge,
                () -> open(target)));
    }

    private void back() {
        if (game != null) {
            game = null;
            redraw();
        } else if (openMail != null || openLog >= 0) {
            openMail = null;
            openLog = -1;
            scroll = 0;
            redraw();
        } else {
            open(App.DESKTOP);
        }
    }

    @Override
    protected void init() {
        // The start button always leads back to the desktop.
        addRenderableWidget(new FlatButton(left() + 2, top() + HEIGHT - TASKBAR + 2, 20, 16, "", FlatButton.Style.PLAIN,
                () -> open(App.DESKTOP)));
        if (app == App.DESKTOP) {
            VoicePlayer.shown(VoiceInfo.NONE);
            icon(0, "Mail", state.mails().stream().filter(m -> !m.read()).count(), App.MAIL);
            icon(1, "Shop", 0, App.SHOP);
            icon(2, "Notes", 0, App.NOTES);
            icon(3, "Log", 0, App.LOG);
            icon(4, "Games", 0, App.GAMES);
            return;
        }
        addRenderableWidget(new FlatButton(left() + WINDOW_X + WINDOW_W - 17, top() + WINDOW_Y + 2, 14, 12, "x",
                FlatButton.Style.PLAIN, () -> open(App.DESKTOP)));
        if (app == App.GAMES) {
            initGames();
            return;
        }
        addRenderableWidget(new VoiceButton(left() + PANEL_X + 14, top() + CONTENT_Y - 2 + 151, this::voice));
        if (openMail != null || openLog >= 0) {
            button("Back", WINDOW_X + 6, CONTENT_Y + 166, 44, FlatButton.Style.PLAIN, this::back);
        }
        switch (app) {
            case MAIL -> initMail();
            case SHOP -> initShop();
            case NOTES -> {
                if (state.notes().size() > 1) {
                    button("<", WINDOW_X + WINDOW_W - 50, CONTENT_Y + 166, 20, FlatButton.Style.PLAIN, () -> {
                        note = Math.max(0, note - 1);
                        scroll = 0;
                    });
                    button(">", WINDOW_X + WINDOW_W - 26, CONTENT_Y + 166, 20, FlatButton.Style.PLAIN, () -> {
                        note = Math.min(state.notes().size() - 1, note + 1);
                        scroll = 0;
                    });
                }
            }
            case LOG -> initLog();
            default -> {
            }
        }
    }

    /** The line of the contract on screen, if one is. */
    private VoiceInfo voice() {
        if (app == App.NOTES && note < state.notes().size()) return state.notes().get(note).voice();
        if (app == App.LOG && openLog >= 0 && openLog < log().size()) return log().get(openLog).contract().voice();
        var mail = app == App.MAIL && openMail != null ? mail() : null;
        return mail != null && !mail.contract().isEmpty() ? mail.contract().getFirst().voice() : VoiceInfo.NONE;
    }

    private void initMail() {
        if (openMail != null) {
            ComputerState.Mail mail = mail();
            if (mail == null) {
                openMail = null;
            } else if (mail.type().equals("REPLY")) {
                button("Reply", WINDOW_X + WINDOW_W - 66, CONTENT_Y + 166, 60, FlatButton.Style.PRIMARY,
                        () -> minecraft.player.connection.sendCommand("parcels reply " + mail.id()));
            } else if (mail.type().equals("CONTRACT")) {
                button("Accept", WINDOW_X + WINDOW_W - 66, CONTENT_Y + 166, 60, FlatButton.Style.PRIMARY, () -> send(ComputerAction.Kind.ACCEPT, mail.id()));
                return;
            } else {
                if (mail.type().equals("OFFER")) {
                    button("View", WINDOW_X + WINDOW_W - 66, CONTENT_Y + 166, 60, FlatButton.Style.PRIMARY, () -> {
                        UUID offer = mail.target();
                        open(App.SHOP);
                        int index = state.offers().indexOf(listing(offer));
                        scroll = Math.max(0, index);
                        redraw();
                    });
                }
                return;
            }
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, state.mails().size() - ROWS));
        for (int i = 0; i < Math.min(ROWS, state.mails().size()); i++) {
            var mail = state.mails().get(scroll + i);
            String label = (mail.read() ? "" : "● ") + mail.subject();
            button(label, WINDOW_X + 6, CONTENT_Y + 4 + i * ROW, WINDOW_W - 12, FlatButton.Style.ROW, () -> {
                openMail = mail.id();
                scroll = 0;
                if (!mail.read()) send(ComputerAction.Kind.READ, mail.id());
                redraw();
            });
        }
    }

    private void initShop() {
        ComputerState.Listing chosen = confirming == null ? null : listing(confirming);
        if (chosen != null) {
            button("Confirm", 92, 120, 62, FlatButton.Style.PRIMARY, () -> {
                confirming = null;
                send(ComputerAction.Kind.BUY, chosen.id());
                redraw();
            });
            button("Cancel", 166, 120, 62, FlatButton.Style.PLAIN, () -> {
                confirming = null;
                redraw();
            });
            return;
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, state.offers().size() - ROWS));
        for (int i = 0; i < Math.min(ROWS, state.offers().size()); i++) {
            var offer = state.offers().get(scroll + i);
            button("Buy", WINDOW_X + WINDOW_W - 46, CONTENT_Y + 25 + i * ROW, 38, FlatButton.Style.PRIMARY, () -> {
                confirming = offer.id();
                redraw();
            });
        }
    }

    private void initLog() {
        if (openLog >= 0) return;
        EditBox box = new EditBox(font, left() + WINDOW_X + 8, top() + CONTENT_Y + 4, WINDOW_W - 16, 14, Component.literal("Search by trader"));
        box.setHint(Component.literal("Search by trader"));
        box.setValue(search);
        box.setResponder(text -> {
            if (text.equals(search)) return;
            search = text;
            scroll = 0;
            redraw();
        });
        addRenderableWidget(box);
        setFocused(box);
        List<ComputerState.Entry> entries = log();
        scroll = Math.clamp(scroll, 0, Math.max(0, entries.size() - ROWS));
        for (int i = 0; i < Math.min(ROWS, entries.size()); i++) {
            var entry = entries.get(scroll + i);
            int index = scroll + i;
            String label = new SimpleDateFormat("d MMM").format(new Date(entry.time())) + "  "
                    + entry.contract().trader() + ": " + entry.contract().title().getString();
            button(label, WINDOW_X + 6, CONTENT_Y + 22 + i * ROW, WINDOW_W - 12, FlatButton.Style.ROW, () -> {
                openLog = index;
                scroll = 0;
                redraw();
            });
        }
    }

    private void initGames() {
        if (game != null) {
            button("Back", GAME_X, CONTENT_Y, 44, FlatButton.Style.PLAIN, this::back);
            button("New game", GAME_X + MiniGame.WIDTH - 62, CONTENT_Y, 62, FlatButton.Style.PRIMARY,
                    () -> game = newGame.get());
            return;
        }
        int column = 0;
        for (Minesweeper.Level level : Minesweeper.Level.values()) {
            button(level.label, WINDOW_X + 12 + column++ * 96, CONTENT_Y + 30, 88, FlatButton.Style.PRIMARY,
                    () -> play("Minesweeper: " + level.label, () -> new Minesweeper(level)));
        }
        button("Play Pong", WINDOW_X + 12, CONTENT_Y + 82, 88, FlatButton.Style.PRIMARY, () -> play("Pong", Pong::new));
        button("Play Snake", WINDOW_X + 12, CONTENT_Y + 134, 88, FlatButton.Style.PRIMARY, () -> play("Snake", Snake::new));
    }

    private void play(String name, Supplier<MiniGame> factory) {
        gameName = name;
        newGame = factory;
        game = factory.get();
        redraw();
    }

    private void renderGames(GuiGraphics g, int mouseX, int mouseY) {
        if (game == null) {
            text(g, "Minesweeper", WINDOW_X + 12, CONTENT_Y + 10, Gui.TEXT);
            text(g, "Left click opens, right click flags", WINDOW_X + 12, CONTENT_Y + 52, Gui.MUTED);
            text(g, "Pong", WINDOW_X + 12, CONTENT_Y + 70, Gui.TEXT);
            text(g, "W/S, arrows or mouse", WINDOW_X + 108, CONTENT_Y + 87, Gui.MUTED);
            text(g, "Snake", WINDOW_X + 12, CONTENT_Y + 122, Gui.TEXT);
            text(g, "Arrows or WASD", WINDOW_X + 108, CONTENT_Y + 139, Gui.MUTED);
            return;
        }
        String status = game.status();
        text(g, status, GAME_X + (MiniGame.WIDTH - font.width(status)) / 2, CONTENT_Y + 5, Gui.TEXT);
        g.pose().pushPose();
        g.pose().translate(left() + GAME_X, top() + GAME_Y, 0);
        game.draw(g, font, mouseX - left() - GAME_X, mouseY - top() - GAME_Y);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (game == null) return false;
        game.click(mouseX - left() - GAME_X, mouseY - top() - GAME_Y, button);
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = left();
        int y = top();
        // The monitor, then the wallpaper and taskbar.
        Gui.round(g, x - 2, y - 2, WIDTH + 4, HEIGHT + 4, 0xFF1C2230);
        g.blit(WALLPAPER, x, y, WIDTH, HEIGHT, 0, 0, 640, 472, 640, 472);
        g.fill(x, y + HEIGHT - TASKBAR, x + WIDTH, y + HEIGHT, 0xE0202736);
        if (app != App.DESKTOP) {
            Gui.window(g, font, x + WINDOW_X, y + WINDOW_Y, WINDOW_W, WINDOW_H, game != null ? gameName : name(app));
        }
    }

    private static String name(App app) {
        return switch (app) {
            case MAIL -> "Mail";
            case SHOP -> "Shop";
            case NOTES -> "Notes";
            case LOG -> "Contract log";
            case GAMES -> "Games";
            default -> "";
        };
    }

    private void text(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(font, text, left() + x, top() + y, color, false);
    }

    private void taskbar(GuiGraphics g) {
        int y = HEIGHT - TASKBAR + 6;
        g.blit(START, left() + 4, top() + HEIGHT - TASKBAR + 2, 16, 16, 0, 0, 32, 32, 32, 32);
        if (app != App.DESKTOP) {
            Gui.round(g, left() + 26, top() + HEIGHT - TASKBAR + 2, 76, 16, 0x40FFFFFF);
            text(g, font.plainSubstrByWidth(name(app), 68), 31, y, 0xFFFFFFFF);
        }
        long time = (minecraft.level.getDayTime() + 6000) % 24000;
        String clock = String.format("%02d:%02d", time / 1000, time % 1000 * 60 / 1000);
        String status = "Level " + state.level() + "   $" + state.money() + "   " + clock;
        text(g, status, WIDTH - 6 - font.width(status), y, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        ContractPanel.clearHovered();
        super.render(g, mouseX, mouseY, partial);
        taskbar(g);
        int x = left();
        int y = top();
        switch (app) {
            case MAIL -> {
                var mail = openMail == null ? null : mail();
                if (mail == null) {
                    if (state.mails().isEmpty()) text(g, "No e-mails", WINDOW_X + 8, CONTENT_Y + 6, Gui.MUTED);
                } else if (mail.type().equals("CONTRACT")) {
                    scroll = ContractPanel.draw(g, font, Gui.Theme.COMPUTER, mail.contract().getFirst(), x + PANEL_X, y + CONTENT_Y - 2,
                            scroll, mouseX, mouseY);
                } else {
                    int line = 0;
                    for (var part : font.split(Component.literal(mail.body()), WINDOW_W - 24)) {
                        g.drawString(font, part, x + WINDOW_X + 12, y + CONTENT_Y + 10 + 11 * line++, Gui.TEXT, false);
                    }
                }
            }
            case SHOP -> renderShop(g, mouseX, mouseY);
            case GAMES -> renderGames(g, mouseX, mouseY);
            case NOTES -> {
                if (state.notes().isEmpty()) {
                    text(g, "No active tasks", WINDOW_X + 8, CONTENT_Y + 6, Gui.MUTED);
                } else {
                    note = Math.clamp(note, 0, state.notes().size() - 1);
                    scroll = ContractPanel.draw(g, font, Gui.Theme.COMPUTER, state.notes().get(note), x + PANEL_X, y + CONTENT_Y - 2,
                            scroll, mouseX, mouseY);
                    text(g, "Task " + (note + 1) + " of " + state.notes().size(), WINDOW_X + 10, CONTENT_Y + 171, Gui.MUTED);
                }
            }
            case LOG -> {
                if (openLog >= 0 && openLog < log().size()) {
                    scroll = ContractPanel.draw(g, font, Gui.Theme.COMPUTER, log().get(openLog).contract(), x + PANEL_X, y + CONTENT_Y - 2,
                            scroll, mouseX, mouseY);
                } else if (log().isEmpty()) {
                    text(g, "Nothing yet", WINDOW_X + 8, CONTENT_Y + 26, Gui.MUTED);
                }
            }
            default -> {
            }
        }
        // The answer to the last click, as a notification above the taskbar.
        if (!state.message().isEmpty()) {
            int w = font.width(state.message()) + 16;
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            Gui.round(g, x + WIDTH - w - 4, y + HEIGHT - TASKBAR - 20, w, 16, 0xF0252C3D);
            g.drawString(font, state.message(), x + WIDTH - w + 4, y + HEIGHT - TASKBAR - 16, 0xFFFFFFFF, false);
            g.pose().popPose();
        }
    }

    private void renderShop(GuiGraphics g, int mouseX, int mouseY) {
        int x = left();
        int y = top();
        var chosen = confirming == null ? null : listing(confirming);
        if (chosen != null) {
            Gui.round(g, x + 50, y + 62, 220, 86, 0xFFFFFFFF);
            g.renderItem(chosen.item(), x + 152, y + 68);
            String question = "Do you want to buy " + chosen.amount() + "x " + chosen.item().getHoverName().getString();
            text(g, question, (WIDTH - font.width(question)) / 2, 90, Gui.TEXT);
            String price = "for $" + chosen.price() + "?";
            text(g, price, (WIDTH - font.width(price)) / 2, 102, Gui.TEXT);
            // The buttons are drawn again, on top of the card.
            renderables.forEach(r -> r.render(g, mouseX, mouseY, 0));
            return;
        }
        // A fake address bar.
        Gui.round(g, x + WINDOW_X + 6, y + CONTENT_Y + 2, WINDOW_W - 12, 16, Gui.SOFT);
        text(g, "postnet://shop", WINDOW_X + 12, CONTENT_Y + 6, Gui.MUTED);
        if (state.offers().isEmpty()) text(g, "Nothing for sale yet", WINDOW_X + 8, CONTENT_Y + 28, Gui.MUTED);
        for (int i = 0; i < Math.min(ROWS, state.offers().size() - scroll); i++) {
            var offer = state.offers().get(scroll + i);
            int row = CONTENT_Y + 24 + i * ROW;
            g.renderItem(offer.item(), x + WINDOW_X + 8, y + row + 1);
            String name = offer.amount() + "x " + offer.item().getHoverName().getString();
            text(g, font.plainSubstrByWidth(name, 190), WINDOW_X + 30, row + 1, Gui.TEXT);
            text(g, "$" + offer.price() + "  Requires level " + offer.level()
                    + (offer.everyMember() ? "  (each member)" : ""), WINDOW_X + 30, row + 10, Gui.MUTED);
            if (mouseX >= x + WINDOW_X + 8 && mouseX < x + WINDOW_X + 24 && mouseY >= y + row && mouseY < y + row + 18) {
                g.renderTooltip(font, offer.item(), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) Math.signum(dy));
        // Lists are made of buttons, so they are rebuilt; contract text just redraws.
        boolean list = app == App.SHOP && confirming == null || app == App.MAIL && openMail == null
                || app == App.LOG && openLog < 0;
        if (list) redraw();
        return true;
    }

    @Override
    public void removed() {
        VoicePlayer.stop();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!(getFocused() instanceof net.minecraft.client.gui.components.EditBox) && ContractPanel.lookup(key)) return true;
        if (game != null && game.key(key)) {
            // Or a focused button would answer the arrows and space.
            setFocused(null);
            return true;
        }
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
