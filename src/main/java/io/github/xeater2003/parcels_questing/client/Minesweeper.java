package io.github.xeater2003.parcels_questing.client;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Left click opens, right click flags, clicking a satisfied number opens around it. */
class Minesweeper extends MiniGame {
    enum Level {
        EASY("Easy", 9, 9, 10, 16), MEDIUM("Medium", 16, 16, 40, 10), HARD("Hard", 30, 16, 99, 9);

        final String label;
        final int columns;
        final int rows;
        final int mines;
        final int size;

        Level(String label, int columns, int rows, int mines, int size) {
            this.label = label;
            this.columns = columns;
            this.rows = rows;
            this.mines = mines;
            this.size = size;
        }
    }

    private static final int[] NUMBERS = {0, 0xFF2F6BD8, 0xFF2E8B45, 0xFFD13B3B, 0xFF4B2E9B, 0xFF8C3B1E, 0xFF1C8C8C, 0xFF222222, 0xFF666666};

    private final Level level;
    private final boolean[] mine;
    private final boolean[] open;
    private final boolean[] flag;
    /** Set on the first click, so that one is always safe. */
    private long started;
    private long ended;
    private int exploded = -1;
    private boolean won;

    Minesweeper(Level level) {
        this.level = level;
        int cells = level.columns * level.rows;
        mine = new boolean[cells];
        open = new boolean[cells];
        flag = new boolean[cells];
    }

    private int originX() {
        return (WIDTH - level.columns * level.size) / 2;
    }

    private int originY() {
        return (HEIGHT - level.rows * level.size) / 2;
    }

    private boolean over() {
        return won || exploded >= 0;
    }

    private List<Integer> around(int cell) {
        List<Integer> result = new ArrayList<>(8);
        int cx = cell % level.columns;
        int cy = cell / level.columns;
        for (int y = Math.max(0, cy - 1); y <= Math.min(level.rows - 1, cy + 1); y++) {
            for (int x = Math.max(0, cx - 1); x <= Math.min(level.columns - 1, cx + 1); x++) {
                if (x != cx || y != cy) result.add(y * level.columns + x);
            }
        }
        return result;
    }

    private int count(int cell, boolean[] of) {
        int n = 0;
        for (int other : around(cell)) if (of[other]) n++;
        return n;
    }

    private void plant(int first) {
        List<Integer> free = new ArrayList<>();
        List<Integer> safe = around(first);
        for (int i = 0; i < mine.length; i++) if (i != first && !safe.contains(i)) free.add(i);
        Collections.shuffle(free);
        for (int i = 0; i < level.mines; i++) mine[free.get(i)] = true;
        started = Util.getMillis();
    }

    private void reveal(int start) {
        var queue = new ArrayDeque<Integer>();
        queue.add(start);
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            if (open[cell] || flag[cell]) continue;
            open[cell] = true;
            if (mine[cell]) {
                exploded = cell;
            } else if (count(cell, mine) == 0) {
                queue.addAll(around(cell));
            }
        }
    }

    private void finish() {
        if (exploded < 0) {
            for (int i = 0; i < mine.length; i++) if (!mine[i] && !open[i]) return;
            won = true;
        }
        ended = Util.getMillis();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.4f));
    }

    @Override
    void click(double x, double y, int button) {
        int cx = (int) Math.floor((x - originX()) / level.size);
        int cy = (int) Math.floor((y - originY()) / level.size);
        if (over() || cx < 0 || cy < 0 || cx >= level.columns || cy >= level.rows) return;
        int cell = cy * level.columns + cx;
        if (button == 1) {
            if (!open[cell]) flag[cell] = !flag[cell];
            return;
        }
        if (button != 0 || flag[cell]) return;
        if (started == 0) plant(cell);
        if (!open[cell]) {
            reveal(cell);
        } else if (count(cell, mine) == count(cell, flag)) {
            around(cell).forEach(this::reveal);
        }
        finish();
    }

    @Override
    String status() {
        int left = level.mines;
        for (boolean f : flag) if (f) left--;
        long seconds = started == 0 ? 0 : ((ended == 0 ? Util.getMillis() : ended) - started) / 1000;
        return "Mines " + left + "   Time " + seconds;
    }

    @Override
    void draw(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int size = level.size;
        for (int i = 0; i < mine.length; i++) {
            int x = originX() + i % level.columns * size;
            int y = originY() + i / level.columns * size;
            boolean shown = open[i] || exploded >= 0 && mine[i];
            boolean hot = !over() && !shown && mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
            g.fill(x, y, x + size, y + size, 0xFF8A95AC);
            g.fill(x, y, x + size - 1, y + size - 1, i == exploded ? 0xFFF08080 : shown ? 0xFFE4E9F4 : hot ? 0xFFC9D8F5 : 0xFFB4C0DA);
            int mid = size / 2;
            if (shown && mine[i]) {
                int r = Math.max(2, size / 4);
                Gui.round(g, x + mid - r, y + mid - r, r * 2, r * 2, 0xFF1C2230);
            } else if (shown) {
                int n = count(i, mine);
                if (n > 0) {
                    String text = String.valueOf(n);
                    g.drawString(font, text, x + (size - font.width(text) + 1) / 2, y + (size - 7) / 2, NUMBERS[n], false);
                }
            } else if (flag[i] || won && mine[i]) {
                g.fill(x + mid - 1, y + 2, x + mid, y + size - 2, 0xFF1C2230);
                g.fill(x + mid, y + 2, x + size - 2, y + mid, 0xFFD13B3B);
            }
        }
        if (over()) banner(g, font, won ? "Cleared!" : "Boom!");
    }
}
