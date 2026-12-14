package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

/** trader already has the contract's inline overrides applied. */
public record Contract(UUID id, String name, String description, Trader trader, int minLevel, List<UUID> requires,
                       boolean challenge, long xp, long money, List<Requirement> wants, List<ItemSpec> rewards,
                       String rewardLetter, Voice voice,
                       Rush rush, FriendNeed friend, String question, List<Choice> choices)
        implements Job {
    public Contract(UUID id, String name, String description, Trader trader, int minLevel, List<UUID> requires,
                    boolean challenge, long xp, long money, List<Requirement> wants, List<ItemSpec> rewards,
                    String rewardLetter, Voice voice, Rush rush, FriendNeed friend) {
        this(id, name, description, trader, minLevel, requires, challenge, xp, money, wants, rewards, rewardLetter,
                voice, rush, friend, "", List.of());
    }

    /** Without a friendship requirement. */
    public Contract(UUID id, String name, String description, Trader trader, int minLevel, List<UUID> requires,
                    boolean challenge, long xp, long money, List<Requirement> wants, List<ItemSpec> rewards,
                    String rewardLetter, Voice voice, Rush rush) {
        this(id, name, description, trader, minLevel, requires, challenge, xp, money, wants, rewards, rewardLetter,
                voice, rush, null);
    }

    @Override
    public String title() {
        return name;
    }
}
