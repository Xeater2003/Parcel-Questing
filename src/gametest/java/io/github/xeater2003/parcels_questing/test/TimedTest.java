package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.DailyContract;
import io.github.xeater2003.parcels_questing.data.Features;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.data.Rush;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Rush and daily contracts. */
final class TimedTest {
    private TimedTest() {
    }

    static void run(GameTestHelper helper, ServerPlayer player) {
        QuestData real = QuestData.get();
        Contract base = real.contracts().values().iterator().next();
        Contract bonus = rush(base, new Rush(10, 7, 9, false));
        Contract strict = rush(base, new Rush(10, 0, 0, true));
        DailyContract daily = new DailyContract(UUID.randomUUID(), "Test Daily", "", base.trader(), 0, 3, 4, base.wants());
        Map<UUID, Contract> contracts = new LinkedHashMap<>(real.contracts());
        contracts.put(bonus.id(), bonus);
        contracts.put(strict.id(), strict);
        try {
            QuestData.set(new QuestData(real.traders(), contracts, real.endgame(), real.offers(),
                    Map.of(daily.id(), daily), Features.ALL, List.of()));
            Contracts team = Contracts.of(player.getServer(), Teams.partyOf(player).orElseThrow());
            team.resetAll();

            team.give(bonus);
            team.complete(bonus, true);
            helper.assertTrue(team.progress.money == base.money() + 9, "on-time rush bonus");

            team.reset(bonus);
            team.setMoney(0);
            team.give(bonus);
            team.progress.active.get(bonus.id()).started -= 10 * 1200 + 1;
            team.complete(bonus, true);
            helper.assertTrue(team.progress.money == base.money(), "late: no bonus");

            team.give(strict);
            team.expireLate();
            helper.assertTrue(team.progress.active.containsKey(strict.id()), "not late yet");
            team.progress.active.get(strict.id()).started -= 10 * 1200 + 1;
            team.expireLate();
            helper.assertTrue(!team.progress.active.containsKey(strict.id()), "late: cancelled");

            team.daily(5);
            helper.assertTrue(team.progress.active.containsKey(daily.id()), "daily given");
            team.complete(daily, true);
            team.daily(5);
            helper.assertTrue(!team.progress.active.containsKey(daily.id()), "one daily a day");
            team.daily(6);
            helper.assertTrue(team.progress.active.containsKey(daily.id()), "next day, next daily");
            team.expireDaily(7);
            helper.assertTrue(!team.progress.active.containsKey(daily.id()), "daily expires");
            team.resetAll();
        } finally {
            QuestData.set(real);
        }
    }

    private static Contract rush(Contract c, Rush rush) {
        return new Contract(UUID.randomUUID(), "Rush " + rush.cancel(), "", c.trader(), 0, List.of(), false, c.xp(),
                c.money(), c.wants(), List.of(), null, null, rush);
    }
}
