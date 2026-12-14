package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

/** Anything a team can have active: a normal contract or an endgame one. */
public sealed interface Job permits Contract, EndgameContract, DailyContract {
    UUID id();

    /** Title shown to players. */
    String title();

    Trader trader();

    /** The contract's own voice settings, or null. */
    default Voice voice() {
        return null;
    }

    /** The letter's text; endgame contracts have none. */
    default String description() {
        return "";
    }

    /** The deadline, or null. */
    default Rush rush() {
        return null;
    }

    long xp();

    long money();

    List<Requirement> wants();

    /** The amount needed for one requirement, given the team level when the contract was received. */
    default long needed(int requirement, int levelReceived) {
        return wants().get(requirement).amount();
    }
}
