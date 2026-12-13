package io.github.xeater2003.parcels_questing.progress;

/** level = sqrt(0.2 * xp + 0.25) - 0.5, so level n needs 5n(n+1) XP in total. */
public final class Levels {
    public static final int MAX = 1_000_000;

    private Levels() {
    }

    public static double exact(long xp) {
        return Math.sqrt(0.2 * xp + 0.25) - 0.5;
    }

    public static int level(long xp) {
        int level = (int) Math.min(exact(xp), MAX);
        // Guard against rounding right at a level boundary.
        while (level > 0 && xpFor(level) > xp) level--;
        while (level < MAX && xpFor(level + 1) <= xp) level++;
        return level;
    }

    public static long xpFor(int level) {
        return 5L * level * (level + 1L);
    }
}
