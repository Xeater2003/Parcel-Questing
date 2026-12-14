package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.data.Choice;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.Features;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.net.ComputerState;
import io.github.xeater2003.parcels_questing.progress.Choices;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Replies and the branches they open. */
final class ChoiceTest {
    private ChoiceTest() {
    }

    static void run(GameTestHelper helper, ServerPlayer player) {
        QuestData real = QuestData.get();
        Contract base = real.contracts().values().iterator().next();
        Contract yes = contract(base, "Yes branch", List.of(), "", List.of());
        Contract no = contract(base, "No branch", List.of(), "", List.of());
        Contract after = contract(base, "After no", List.of(no.id()), "", List.of());
        Contract ask = contract(base, "Ask", List.of(), "Well?", List.of(
                new Choice("Yes", List.of(yes.id()), "Great", ""), new Choice("No", List.of(no.id()), "", "")));
        Map<UUID, Contract> contracts = new LinkedHashMap<>();
        for (Contract c : List.of(ask, yes, no, after)) contracts.put(c.id(), c);
        try {
            QuestData.set(new QuestData(real.traders(), contracts, real.endgame(), real.offers(), Map.of(),
                    Features.ALL, List.of()));
            Contracts team = Contracts.of(player.getServer(), Teams.partyOf(player).orElseThrow());
            team.resetAll();
            helper.assertTrue(!team.blockers(yes).isEmpty() && !team.reply(ask, 0), "nothing before completing");

            team.complete(ask, true);
            helper.assertTrue(Choices.waiting(team.progress).contains(ask), "waiting for a reply");
            helper.assertTrue(!team.blockers(yes).isEmpty(), "branch closed until replied");
            helper.assertTrue(ComputerState.of(team, BlockPos.ZERO, "").mails().stream()
                    .anyMatch(m -> m.type().equals("REPLY")), "reply mail");
            helper.assertTrue(team.reply(ask, 0) && !team.reply(ask, 1), "one reply only");
            helper.assertTrue(team.blockers(yes).isEmpty() && !team.blockers(no).isEmpty(), "chosen branch");
            helper.assertTrue(Choices.lockedOut(team.progress, after.id()), "what follows the other branch");

            team.complete(yes, true);
            helper.assertTrue(team.progress.endgame, "endgame without the locked branch");
            team.reset(ask);
            helper.assertTrue(!Choices.lockedOut(team.progress, no.id()), "reset forgets the reply");
            team.resetAll();
        } finally {
            QuestData.set(real);
        }
    }

    private static Contract contract(Contract base, String name, List<UUID> requires, String question, List<Choice> choices) {
        return new Contract(UUID.randomUUID(), name, "", base.trader(), 0, requires, false, 0, 0, base.wants(),
                List.of(), null, null, null, null, question, choices);
    }
}
