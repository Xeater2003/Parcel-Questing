package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.Features;
import io.github.xeater2003.parcels_questing.data.FriendNeed;
import io.github.xeater2003.parcels_questing.data.FriendTier;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.data.Trader;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Friendship;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Trader friendship. */
final class FriendTest {
    private FriendTest() {
    }

    static void run(GameTestHelper helper, ServerPlayer player) {
        QuestData real = QuestData.get();
        Contract base = real.contracts().values().iterator().next();
        Trader pal = new Trader("pal", "Pal", "", "", false, null,
                List.of(new FriendTier(1, "Mates", 20, 11, List.of(), "Hello!")));
        Contract first = contract(base, pal, null);
        Contract special = contract(base, pal, new FriendNeed("pal", 1));
        Offer offer = real.offers().getFirst();
        try {
            QuestData.set(new QuestData(Map.of("pal", pal), Map.of(first.id(), first, special.id(), special),
                    real.endgame(), real.offers(), Map.of(), Features.ALL, List.of()));
            Contracts team = Contracts.of(player.getServer(), Teams.partyOf(player).orElseThrow());
            team.resetAll();
            helper.assertTrue(!team.blockers(special).isEmpty(), "locked before friendship");
            helper.assertTrue(Shop.price(team.progress, offer) == offer.price(), "no discount yet");

            team.give(first);
            team.complete(first, true);
            helper.assertTrue(team.blockers(special).isEmpty(), "unlocked by friendship");
            helper.assertTrue(team.progress.money == base.money() + 11, "gift money");
            helper.assertTrue(Shop.price(team.progress, offer) == offer.price() - offer.price() * 20 / 100, "discount");
            helper.assertTrue(Friendship.line(team.progress, pal).endsWith("Mates"), "line");

            team.reset(first);
            helper.assertTrue(!team.blockers(special).isEmpty(), "reset locks it again");
            team.resetAll();
        } finally {
            QuestData.set(real);
        }
    }

    private static Contract contract(Contract base, Trader trader, FriendNeed need) {
        return new Contract(UUID.randomUUID(), need == null ? "First" : "Special", "", trader, 0, List.of(), false, 0,
                base.money(), base.wants(), List.of(), null, null, null, need);
    }
}
