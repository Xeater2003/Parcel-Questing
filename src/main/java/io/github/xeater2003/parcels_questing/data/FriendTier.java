package io.github.xeater2003.parcels_questing.data;

import java.util.List;

/** A friendship level with a trader: reached after "at" completed contracts. discount is percent off the shop. */
public record FriendTier(int at, String name, int discount, long money, List<ItemSpec> gift, String letter) {
}
