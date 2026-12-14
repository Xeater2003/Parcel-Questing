package io.github.xeater2003.parcels_questing.data;

/** A contract that only unlocks at this friendship tier (counted from 1) with a trader. */
public record FriendNeed(String trader, int tier) {
}
