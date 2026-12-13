package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

/** trader already has the contract's inline overrides applied. */
public record Contract(UUID id, String name, String description, Trader trader, int minLevel, List<UUID> requires,
                       boolean challenge, long xp, long money, List<Requirement> wants, List<ItemSpec> rewards,
                       String rewardLetter, Voice voice) implements Job {
    @Override
    public String title() {
        return name;
    }
}
