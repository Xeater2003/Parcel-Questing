package io.github.xeater2003.parcels_questing.data;

public record Trader(String id, String name, String profession, String skin, boolean hideBody, Voice voice) {
    public static final Trader UNKNOWN = new Trader("unknown", "Unknown", "", "", false, null);
}
