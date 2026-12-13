package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

public record EndgameContract(UUID id, Trader trader, long xp, long money, List<Requirement> wants,
                              int base, int offset, double multiplier) implements Job {
    @Override
    public String title() {
        return wants.getFirst().options().getFirst().label();
    }

    @Override
    public long needed(int requirement, int levelReceived) {
        long amount = wants.get(requirement).amount();
        double steps = Math.floor((double) Math.max(levelReceived - base, 0) / offset);
        return Math.max(amount, (long) (amount * Math.pow(multiplier, steps)));
    }
}
