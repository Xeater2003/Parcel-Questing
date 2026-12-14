package io.github.xeater2003.parcels_questing.data;

/** Which optional features are on (features.json). Everything is on when the file says nothing. */
public record Features(boolean rush, boolean daily, boolean friendship, int maxDiscount,
                       boolean choices) {
    public static final Features ALL = new Features(true, true, true, 50, true);
}
