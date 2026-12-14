package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

/** A small contract from the daily pool; it lasts one in-game day. */
public record DailyContract(UUID id, String name, String description, Trader trader, int minLevel, long xp, long money,
                            List<Requirement> wants) implements Job {
    @Override
    public String title() {
        return name;
    }
}
