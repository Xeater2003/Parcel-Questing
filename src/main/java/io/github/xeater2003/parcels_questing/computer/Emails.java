package io.github.xeater2003.parcels_questing.computer;

import io.github.xeater2003.parcels_questing.ServerConfig;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.EndgameContract;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.net.Network;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.TeamProgress.Email;
import io.github.xeater2003.parcels_questing.progress.TeamProgress.EmailType;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.UUID;

/** A team's e-mail inbox: contract, offer, congratulations and plain mails. */
public final class Emails {
    private static final UUID NOTHING = new UUID(0, 0);

    private Emails() {
    }

    private static void add(MinecraftServer server, UUID teamId, TeamProgress team, EmailType type, UUID target,
                            String text, String skin, boolean hideBody, String subject) {
        team.emails.add(new Email(UUID.randomUUID(), type, target, text, team.level(), false, System.currentTimeMillis()));
        team.changed();
        Network.toast(server, teamId, "New E-Mail", subject, skin, hideBody);
    }

    public static void contract(Contracts team, Job job) {
        add(team.server, team.teamId, team.progress, EmailType.CONTRACT, job.id(), "",
                job.trader().skin(), job.trader().hideBody(), job.title());
    }

    public static void offer(MinecraftServer server, UUID teamId, TeamProgress team, Offer offer) {
        add(server, teamId, team, EmailType.OFFER, offer.id(), "", "", false, "Now available in the shop");
    }

    public static void congratulations(MinecraftServer server, UUID teamId, TeamProgress team) {
        add(server, teamId, team, EmailType.CONGRATS, NOTHING, "", "", false, "Congratulations!");
    }

    public static void text(Contracts team, String text) {
        add(team.server, team.teamId, team.progress, EmailType.TEXT, NOTHING, text, "", false, text);
    }

    public static boolean offered(TeamProgress team, UUID job) {
        return team.emails.stream().anyMatch(e -> e.type() == EmailType.CONTRACT && e.target().equals(job));
    }

    public static void removeContract(TeamProgress team, UUID job) {
        if (team.emails.removeIf(e -> e.type() == EmailType.CONTRACT && e.target().equals(job))) team.changed();
    }

    /** Drops mails about things that are no longer in the config files, or already done. */
    public static void prune(TeamProgress team) {
        QuestData quests = QuestData.get();
        boolean removed = team.emails.removeIf(e -> switch (e.type()) {
            case CONTRACT -> quests.job(e.target()) == null || team.active.containsKey(e.target())
                    || team.completed.containsKey(e.target());
            case OFFER -> quests.offers().stream().noneMatch(o -> o.id().equals(e.target()));
            default -> false;
        });
        if (removed) team.changed();
    }

    public static void markRead(TeamProgress team, UUID email) {
        team.emails.replaceAll(e -> e.id().equals(email) ? e.asRead() : e);
        team.changed();
    }

    /** Turns a contract e-mail into an active contract. */
    public static boolean accept(Contracts team, UUID emailId) {
        Email email = team.progress.emails.stream()
                .filter(e -> e.id().equals(emailId) && e.type() == EmailType.CONTRACT).findFirst().orElse(null);
        if (email == null) return false;
        Job job = QuestData.get().job(email.target());
        if (job == null || team.progress.active.containsKey(job.id())) return false;
        team.give(job);
        // Endgame amounts depend on the level when the contract arrived, not when it was accepted.
        team.progress.active.put(job.id(),
                new TeamProgress.Active(email.levelReceived(), new long[job.wants().size()]));
        return true;
    }

    /** The regular contract e-mail, from the computer level on. */
    public static boolean offerRandom(Contracts team, boolean ignoreLimits) {
        TeamProgress progress = team.progress;
        boolean endgame = progress.endgame;
        long unaccepted = progress.emails.stream().filter(e -> e.type() == EmailType.CONTRACT).count();
        int maxMail = endgame ? ServerConfig.ENDGAME_MAX_UNACCEPTED.get() : ServerConfig.EMAIL_MAX_UNACCEPTED.get();
        int maxActive = endgame ? ServerConfig.ENDGAME_MAX_ACTIVE.get() : ServerConfig.EMAIL_MAX_ACTIVE.get();
        if (!ignoreLimits && (unaccepted >= maxMail || progress.active.size() >= maxActive)) return false;
        List<? extends Job> choices;
        if (endgame) {
            choices = QuestData.get().endgame().values().stream()
                    .filter((EndgameContract c) -> !progress.active.containsKey(c.id()) && !offered(progress, c.id()))
                    .toList();
        } else {
            choices = team.eligible().stream().filter((Contract c) -> !c.challenge()).toList();
        }
        if (choices.isEmpty()) return false;
        contract(team, choices.get(team.server.overworld().random.nextInt(choices.size())));
        return true;
    }
}
