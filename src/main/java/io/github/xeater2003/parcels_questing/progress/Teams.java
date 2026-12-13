package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** The only place that talks to FTB Teams. Only party teams have progress. */
public final class Teams {
    private Teams() {
    }

    public static void registerEvents() {
        events();
        TeamEvent.CREATED.register(event -> {
            Team team = event.getTeam();
            ServerPlayer creator = event.getCreator();
            if (!team.isPartyTeam() || creator == null) return;
            MinecraftServer server = creator.getServer();
            // Queued, so the creator is already a member and sees the messages.
            server.tell(new TickTask(server.getTickCount(), () -> {
                Contracts.of(server, team);
                creator.sendSystemMessage(Component.literal(
                        "Your team can now take contracts. Place the mailbox (on its post) and the bulletin board "
                                + "to get started."));
            }));
        });
    }

    private static void events() {
        TeamEvent.PLAYER_JOINED_PARTY.register(event -> {
            ServerPlayer player = event.getPlayer();
            var progress = ProgressData.get(player.getServer()).teams().get(event.getTeam().getId());
            if (progress == null) return;
            player.sendSystemMessage(Component.literal("Your team is level " + progress.level() + " with $"
                    + progress.money + " and " + progress.active.size() + " active contracts."));
        });
        TeamEvent.PLAYER_LEFT_PARTY.register(event -> {
            if (event.getPlayer() != null && !event.getTeamDeleted()) {
                event.getPlayer().sendSystemMessage(Component.literal("Contract progress stays with the team you left."));
            }
        });
        // Saved progress is kept: "/parcels remove" deletes it if it is really not wanted.
        TeamEvent.DELETED.register(event -> ParcelsQuesting.LOGGER.info(
                "Team {} was disbanded; its contract progress is kept", event.getTeam().getShortName()));
    }

    public static Optional<Team> partyOf(ServerPlayer player) {
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player).filter(Team::isPartyTeam);
    }

    public static Iterable<Team> parties() {
        return FTBTeamsAPI.api().getManager().getTeams().stream().filter(Team::isPartyTeam).toList();
    }

    public static Optional<Team> byId(java.util.UUID id) {
        return FTBTeamsAPI.api().getManager().getTeamByID(id);
    }

    public static void message(MinecraftServer server, java.util.UUID teamId, Component text) {
        byId(teamId).ifPresent(t -> t.getOnlineMembers().forEach(p -> p.sendSystemMessage(text)));
    }
}
