package io.github.xeater2003.parcels_questing.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.data.Trader;
import io.github.xeater2003.parcels_questing.data.Voice;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.UUID;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Creates a real FTB party with a mock player and drives the commands.
 * Run with ./gradlew runGameTestServer (needs the converted quests in run/config/parcels_questing).
 */
@GameTestHolder(ParcelsQuesting.MOD_ID)
@PrefixGameTestTemplate(false)
public class CommandGameTest {
    private static final String TARGET = "A Picture of the Cube";

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void commands(GameTestHelper helper) {
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        run(player, "ftbteams party create Testers", true);
        helper.runAfterDelay(5, () -> {
            MailLoop.run(helper, player, () -> ComputerTest.run(helper, player, () -> LogisticsTest.run(helper, player, () -> {
                drive(helper, player);
                TimedTest.run(helper, player);
                FriendTest.run(helper, player);
                ChoiceTest.run(helper, player);
                VehicleTest.run(helper, player, helper::succeed);
            })));
        });
    }

    private static void drive(GameTestHelper helper, ServerPlayer player) {
        var server = player.getServer();
        Contract target = QuestData.get().contracts().values().stream()
                .filter(c -> c.name().equals(TARGET)).findFirst().orElseThrow();
        var teamId = Teams.partyOf(player).orElseThrow().getId();
        java.util.function.Supplier<TeamProgress> team = () -> ProgressData.get(server).teams().get(teamId);
        String quoted = "\"" + TARGET + "\"";

        run(player, "parcels quest reset-all", true);
        run(player, "parcels quest eligible", true);
        run(player, "parcels quest info " + quoted, true);
        run(player, "parcels xp add 30", true);
        helper.assertTrue(team.get().level() == 2, "30 XP should be level 2");
        run(player, "parcels quest tree " + quoted, true);
        run(player, "parcels quest complete-until " + quoted, true);
        helper.assertTrue(team.get().level() >= target.minLevel(), "complete-until should give the level");
        helper.assertTrue(target.requires().stream().allMatch(team.get().completed::containsKey), "dependencies done");
        run(player, "parcels quest eligible", true);
        run(player, "parcels quest fill " + quoted + " 50", true);
        run(player, "parcels active", true);
        run(player, "parcels show " + target.id(), true);
        run(player, "parcels complete " + quoted, true);
        run(player, "parcels complete " + quoted, false);
        run(player, "parcels quest reset " + quoted, true);
        run(player, "parcels quest give " + quoted, true);
        run(player, "parcels quest complete " + quoted + " --no-rewards", true);
        run(player, "parcels balance set 50", true);
        run(player, "parcels balance add -80", true);
        helper.assertTrue(team.get().money == 0, "balance never goes below 0");

        String name = "test_" + System.currentTimeMillis();
        run(player, "parcels backup " + name, true);
        long xp = team.get().xp;
        int completed = team.get().completed.size();
        run(player, "parcels quest complete-all", true);
        helper.assertTrue(team.get().endgame, "complete-all should start endgame");
        run(player, "parcels load " + name, true);
        helper.assertTrue(team.get().xp == xp && team.get().completed.size() == completed && !team.get().endgame,
                "load should restore the backup");

        run(player, "parcels quest complete-level 3", true);
        run(player, "parcels level set 12 --silent", true);
        helper.assertTrue(team.get().xp == 780, "level 12 is 780 XP");
        run(player, "parcels quest reset-all Testers", true);
        helper.assertTrue(team.get().xp == 0 && team.get().completed.isEmpty(), "reset-all wipes progress");
        run(player, "parcels teams", true);
        run(player, "parcels members Testers", true);
        run(player, "pq reload", true);
        run(player, "parcels quest info nothing", false);
        voices(helper);
        run(player, "parcels voice play nothing", false);
        run(player, "parcels remove Testers", true);
        helper.assertTrue(team.get() == null, "remove wipes the progress");
    }

    /** Which file plays when: the contract's own line first, then the trader's greeting. */
    private static void voices(GameTestHelper helper) {
        var greeting = new Voice(JsonParser.parseString("{\"greeting\":\"Bob/Hello.ogg\",\"pitch\":1.2,\"volume\":0.5}").getAsJsonObject());
        var trader = new Trader("bob", "Bob", "", "", false, greeting);
        var own = new Voice(JsonParser.parseString("{\"line\":\"bob/quest\",\"completeLine\":\"bob/done\",\"volume\":1,"
                + "\"subtitles\":[{\"at\":2,\"text\":\"second\"},{\"at\":0,\"text\":\"first\"}]}").getAsJsonObject());
        var spoken = new Contract(UUID.randomUUID(), "A", "", trader, 0, List.of(), false, 0, 0, List.of(), List.of(), null, own, null);
        var silent = new Contract(UUID.randomUUID(), "B", "", trader, 0, List.of(), false, 0, 0, List.of(), List.of(), null, null, null);
        VoiceInfo line = VoiceInfo.of(spoken);
        helper.assertTrue(line.line().equals("bob/quest") && line.volume() == 1 && line.pitch() == 1.2f, "own line");
        helper.assertTrue(line.cueAt(1).equals("first") && line.cueAt(2.5f).equals("second"), "subtitles by time");
        helper.assertTrue(VoiceInfo.completion(spoken).line().equals("bob/done"), "completion line");
        helper.assertTrue(VoiceInfo.of(silent).line().equals("bob/hello") && VoiceInfo.of(silent).volume() == 0.5f, "greeting");
        helper.assertTrue(!VoiceInfo.completion(silent).present(), "no completion line");
    }

    static void run(ServerPlayer player, String command, boolean shouldWork) {
        CommandSource console = new CommandSource() {
            private int lines;

            @Override
            public void sendSystemMessage(Component message) {
                // Keep the log readable: long lists are cut off.
                if (++lines <= 8) ParcelsQuesting.LOGGER.info("    {}", message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = player.createCommandSourceStack().withSource(console).withPermission(2);
        ParcelsQuesting.LOGGER.info("> /{}", command);
        boolean worked;
        try {
            player.getServer().getCommands().getDispatcher().execute(command, source);
            worked = true;
        } catch (CommandSyntaxException e) {
            ParcelsQuesting.LOGGER.info("    (refused) {}", e.getMessage());
            worked = false;
        }
        if (worked != shouldWork) throw new AssertionError("Unexpected result for /" + command);
    }
}
