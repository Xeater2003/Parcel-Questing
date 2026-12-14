package io.github.xeater2003.parcels_questing.client;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Random;

/** A delivery snake: collect parcels and grow. Arrows or WASD steer. */
class Snake extends MiniGame {
    private static final int SIZE = 10;
    private static final int COLUMNS = 28;
    private static final int ROWS = 16;
    private static final int ORIGIN_X = (WIDTH - COLUMNS * SIZE) / 2;
    private static final int ORIGIN_Y = (HEIGHT - ROWS * SIZE) / 2;

    private record Cell(int x, int y) {
    }

    private final Random random = new Random();
    /** Head first. */
    private final ArrayDeque<Cell> body = new ArrayDeque<>();
    /** Turns waiting to be taken, one per step, so two quick presses both count. */
    private final ArrayDeque<Cell> turns = new ArrayDeque<>();
    private Cell direction = new Cell(1, 0);
    private Cell parcel;
    private long next;
    private boolean started;
    private boolean dead;

    Snake() {
        for (int i = 0; i < 3; i++) body.add(new Cell(8 - i, ROWS / 2));
        parcel = new Cell(18, ROWS / 2);
    }

    private void place() {
        if (body.size() == COLUMNS * ROWS) {
            dead = true;
            return;
        }
        do {
            parcel = new Cell(random.nextInt(COLUMNS), random.nextInt(ROWS));
        } while (body.contains(parcel));
    }

    private void step() {
        if (!turns.isEmpty()) direction = turns.poll();
        Cell head = body.peekFirst();
        Cell to = new Cell(head.x() + direction.x(), head.y() + direction.y());
        boolean eats = to.equals(parcel);
        // The end of the tail moves out of the way, unless the snake is growing.
        boolean bites = body.contains(to) && (eats || !to.equals(body.peekLast()));
        if (to.x() < 0 || to.y() < 0 || to.x() >= COLUMNS || to.y() >= ROWS || bites) {
            dead = true;
            return;
        }
        if (!eats) body.pollLast();
        body.addFirst(to);
        if (eats) place();
    }

    @Override
    boolean key(int key) {
        Cell turn = switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> new Cell(0, -1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> new Cell(0, 1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> new Cell(-1, 0);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> new Cell(1, 0);
            default -> null;
        };
        if (turn == null) return false;
        Cell heading = turns.isEmpty() ? direction : turns.peekLast();
        // Never straight back into itself.
        boolean reverse = turn.x() == -heading.x() && turn.y() == -heading.y();
        if (!reverse) {
            if (!turn.equals(heading) && turns.size() < 3) turns.add(turn);
            if (!started) {
                started = true;
                next = Util.getMillis();
            }
        }
        return true;
    }

    @Override
    String status() {
        return "Parcels " + (body.size() - 3);
    }

    @Override
    void draw(GuiGraphics g, Font font, int mouseX, int mouseY) {
        long now = Util.getMillis();
        if (started && !dead && now >= next) {
            step();
            next = now + Math.max(70, 140 - (body.size() - 3) * 3);
        }
        Gui.round(g, ORIGIN_X - 2, ORIGIN_Y - 2, COLUMNS * SIZE + 4, ROWS * SIZE + 4, 0xFF24503A);
        boolean head = true;
        for (Cell cell : body) {
            int x = ORIGIN_X + cell.x() * SIZE;
            int y = ORIGIN_Y + cell.y() * SIZE;
            g.fill(x, y, x + SIZE - 1, y + SIZE - 1, head ? 0xFFC8F27A : 0xFF7FCF5A);
            head = false;
        }
        int x = ORIGIN_X + parcel.x() * SIZE;
        int y = ORIGIN_Y + parcel.y() * SIZE;
        g.fill(x, y + 1, x + SIZE - 1, y + SIZE - 1, 0xFFC9925A);
        g.fill(x + 3, y + 1, x + 6, y + SIZE - 1, 0xFFF3E2B8);
        if (dead) banner(g, font, "Crashed!");
        else if (!started) banner(g, font, "Press an arrow to start");
    }
}
