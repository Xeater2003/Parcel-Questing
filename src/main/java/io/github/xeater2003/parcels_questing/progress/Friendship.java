package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.FriendTier;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.data.Trader;

/** How friendly a team is with each trader. Counted from completed contracts, so resets undo it. */
public final class Friendship {
    private Friendship() {
    }

    public static int count(TeamProgress team, String trader) {
        var contracts = QuestData.get().contracts();
        int done = (int) team.completed.keySet().stream().map(contracts::get)
                .filter(c -> c != null && c.trader().id().equals(trader)).count();
        return Math.max(0, done + team.friendBonus.getOrDefault(trader, 0));
    }

    /** How many tiers are reached. */
    public static int tier(TeamProgress team, Trader trader) {
        int count = count(team, trader.id());
        return (int) trader.friendship().stream().filter(t -> count >= t.at()).count();
    }

    public static String tierName(Trader trader, int tier) {
        String name = trader.friendship().get(tier - 1).name();
        return name.isEmpty() ? "Friendship " + tier : name;
    }

    /** The shop discount in percent: the best tier of every trader added up, to a limit. */
    public static int discount(TeamProgress team) {
        var quests = QuestData.get();
        if (!quests.features().friendship()) return 0;
        int total = 0;
        for (Trader trader : quests.traders().values()) {
            total += trader.friendship().stream().limit(tier(team, trader)).mapToInt(FriendTier::discount).max().orElse(0);
        }
        return Math.min(total, quests.features().maxDiscount());
    }

    public static boolean unlocked(TeamProgress team, Contract contract) {
        var need = contract.friend();
        if (need == null || !QuestData.get().features().friendship()) return true;
        Trader trader = QuestData.get().traders().get(need.trader());
        return trader != null && tier(team, trader) >= need.tier();
    }

    /** One line for the contract screen, or empty. team may be null. */
    public static String line(TeamProgress team, Trader trader) {
        Trader known = QuestData.get().traders().get(trader.id());
        if (team == null || known == null || known.friendship().isEmpty() || !QuestData.get().features().friendship()) {
            return "";
        }
        int tier = tier(team, known);
        int count = count(team, known.id());
        String hearts = "\u2665".repeat(tier) + "\u2661".repeat(known.friendship().size() - tier);
        String name = tier == 0 ? "" : " " + tierName(known, tier);
        String next = tier == known.friendship().size() ? ""
                : " \u00b7 " + count + "/" + known.friendship().get(tier).at();
        return hearts + name + next;
    }
}
