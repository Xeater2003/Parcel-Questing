package io.github.xeater2003.parcels_questing.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/** Against the computer, first to seven. W and S, the arrows or the mouse move your paddle. */
class Pong extends MiniGame {
    private static final int PADDLE = 28;
    private static final int BALL = 4;
    private static final int GOAL = 7;
    private static final double PLAYER_SPEED = 160;
    /** Slower than a fast ball, so the computer can be beaten. */
    private static final double COMPUTER_SPEED = 95;

    private final Random random = new Random();
    private double player = (HEIGHT - PADDLE) / 2.0;
    private double computer = (HEIGHT - PADDLE) / 2.0;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private int yours;
    private int theirs;
    private long last = Util.getMillis();
    private double wait;
    private int lastMouse = Integer.MIN_VALUE;

    Pong() {
        serve(1);
    }

    private void serve(int direction) {
        x = (WIDTH - BALL) / 2.0;
        y = (HEIGHT - BALL) / 2.0;
        vx = 110 * direction;
        vy = (random.nextDouble() - 0.5) * 120;
        wait = 1;
    }

    private boolean over() {
        return yours == GOAL || theirs == GOAL;
    }

    private static boolean held(int key) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
    }

    private void step(double seconds) {
        int move = (held(GLFW.GLFW_KEY_S) || held(GLFW.GLFW_KEY_DOWN) ? 1 : 0)
                - (held(GLFW.GLFW_KEY_W) || held(GLFW.GLFW_KEY_UP) ? 1 : 0);
        player = Math.clamp(player + move * PLAYER_SPEED * seconds, 0, HEIGHT - PADDLE);
        if (wait > 0) {
            wait -= seconds;
            return;
        }
        double target = (vx > 0 ? y + BALL / 2.0 : HEIGHT / 2.0) - PADDLE / 2.0;
        computer = Math.clamp(computer + Math.clamp(target - computer, -COMPUTER_SPEED * seconds, COMPUTER_SPEED * seconds),
                0, HEIGHT - PADDLE);
        x += vx * seconds;
        y += vy * seconds;
        if (y < 0 || y > HEIGHT - BALL) {
            y = Math.clamp(y, 0, HEIGHT - BALL);
            vy = -vy;
        }
        if (vx < 0 && x <= 10 && x >= 2) bounce(player, 10);
        if (vx > 0 && x + BALL >= WIDTH - 10 && x + BALL <= WIDTH - 2) bounce(computer, WIDTH - 10 - BALL);
        if (x < -BALL) {
            theirs++;
            serve(-1);
        } else if (x > WIDTH) {
            yours++;
            serve(1);
        }
    }

    /** Hitting nearer an end of the paddle sends the ball off more steeply; each hit speeds it up. */
    private void bounce(double paddle, double edge) {
        if (y + BALL < paddle || y > paddle + PADDLE) return;
        double offset = (y + BALL / 2.0 - paddle - PADDLE / 2.0) / (PADDLE / 2.0);
        x = edge;
        vx = -Math.signum(vx) * Math.min(Math.abs(vx) * 1.07, 260);
        vy = offset * 140;
    }

    @Override
    boolean key(int key) {
        return key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_W || key == GLFW.GLFW_KEY_S;
    }

    @Override
    String status() {
        return "You " + yours + "   -   " + theirs + " Computer";
    }

    @Override
    void draw(GuiGraphics g, Font font, int mouseX, int mouseY) {
        long now = Util.getMillis();
        double seconds = Math.min(now - last, 50) / 1000.0;
        last = now;
        // The mouse only takes over when it is moved, so it doesn't fight the keys.
        if (lastMouse != Integer.MIN_VALUE && mouseY != lastMouse && !over()) {
            player = Math.clamp(mouseY - PADDLE / 2.0, 0, HEIGHT - PADDLE);
        }
        lastMouse = mouseY;
        if (!over()) step(seconds);
        Gui.round(g, 0, 0, WIDTH, HEIGHT, 0xFF1C2230);
        for (int line = 4; line < HEIGHT; line += 12) g.fill(WIDTH / 2, line, WIDTH / 2 + 1, line + 6, 0xFF4A5470);
        g.pose().pushPose();
        g.pose().translate(0, player, 0);
        g.fill(6, 0, 10, PADDLE, 0xFFFFFFFF);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, computer, 0);
        g.fill(WIDTH - 10, 0, WIDTH - 6, PADDLE, 0xFFFFB545);
        g.pose().popPose();
        if (over()) {
            banner(g, font, yours == GOAL ? "You win!" : "The computer wins");
        } else {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.fill(0, 0, BALL, BALL, 0xFFFFFFFF);
            g.pose().popPose();
        }
    }
}
