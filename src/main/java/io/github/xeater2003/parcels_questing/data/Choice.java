package io.github.xeater2003.parcels_questing.data;

import java.util.List;
import java.util.UUID;

/** One answer the team can give after a contract. reply is what the trader says back; voice may be empty. */
public record Choice(String text, List<UUID> unlocks, String reply, String voice) {
}
