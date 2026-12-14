package io.github.xeater2003.parcels_questing.data;

import java.util.List;

/** friendship is sorted by the count each tier needs. */
public record Trader(String id, String name, String profession, String skin, boolean hideBody, Voice voice,
                     List<FriendTier> friendship) {
    public static final Trader UNKNOWN = new Trader("unknown", "Unknown", "", "", false, null);

    public Trader(String id, String name, String profession, String skin, boolean hideBody, Voice voice) {
        this(id, name, profession, skin, hideBody, voice, List.of());
    }
}
