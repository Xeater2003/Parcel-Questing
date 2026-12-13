package io.github.xeater2003.parcels_questing.progress;

import dev.ftb.mods.ftbteams.api.Team;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.ServerConfig;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The rules for one team: eligibility, activating, filling and completing contracts, XP and level-ups. */
public class Contracts {
    public final MinecraftServer server;
    public final UUID teamId;
    public final TeamProgress progress;
    private final ProgressData data;

    private Contracts(MinecraftServer server, UUID teamId, TeamProgress progress, ProgressData data) {
        this.server = server;
        this.teamId = teamId;
        this.progress = progress;
        this.data = data;
    }

    /** Gets a team's progress, starting it if the team has none yet. */
    public static Contracts of(MinecraftServer server, Team team) {
        ProgressData data = ProgressData.get(server);
        TeamProgress progress = data.teams().get(team.getId());
        boolean fresh = progress == null;
        if (fresh) {
            progress = new TeamProgress();
            data.add(team.getId(), progress);
        }
        progress.teamName = team.getShortName();
        data.setDirty();
        Contracts contracts = new Contracts(server, team.getId(), progress, data);
        if (fresh) contracts.activateChallenges();
        contracts.welcome(team);
        return contracts;
    }

    /** The starter kit goes in the mailbox; the blocks themselves go to a member who is online. */
    private void welcome(Team team) {
        if (!progress.starterSent) {
            progress.starterSent = true;
            Mail.starterKit(progress);
        }
        if (!progress.blocksGiven) {
            team.getOnlineMembers().stream().findFirst().ifPresent(player -> {
                progress.blocksGiven = true;
                for (var item : List.of(ModRegistry.MAILBOX_POST_ITEM, ModRegistry.MAILBOX_ITEM, ModRegistry.BULLETIN_BOARD_ITEM)) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(item.get()));
                }
            });
        }
        sendComputer();
        data.setDirty();
    }

    /** Once per team: a computer in the mail when they reach the computer level. */
    private void sendComputer() {
        if (progress.computerSent || progress.level() < ServerConfig.COMPUTER_LEVEL.get()) return;
        progress.computerSent = true;
        Mail.deliver(progress, PackageItem.sealed(false,
                List.of(new ItemStack(ModRegistry.COMPUTER_ITEM.get())), "Unknown"));
    }

    /** For a team that only exists in saved data (disbanded in FTB Teams). */
    public static Contracts of(MinecraftServer server, UUID teamId) {
        ProgressData data = ProgressData.get(server);
        TeamProgress progress = data.teams().get(teamId);
        return progress == null ? null : new Contracts(server, teamId, progress, data);
    }

    private static QuestData quests() {
        return QuestData.get();
    }

    /** Why a normal contract can't be offered now; empty means it is eligible. */
    public List<String> blockers(Contract c) {
        List<String> why = new ArrayList<>();
        if (progress.completed.containsKey(c.id())) why.add("already completed");
        if (progress.active.containsKey(c.id())) why.add("already active");
        if (Emails.offered(progress, c.id()) || Mail.hasEnvelope(progress, c.id())) why.add("already offered");
        if (progress.level() < c.minLevel()) why.add("needs level " + c.minLevel());
        for (UUID dep : c.requires()) {
            if (!progress.completed.containsKey(dep)) {
                Contract d = quests().contracts().get(dep);
                why.add("needs '" + (d == null ? dep.toString() : d.title()) + "'");
            }
        }
        return why;
    }

    public List<Contract> eligible() {
        return quests().contracts().values().stream().filter(c -> blockers(c).isEmpty()).toList();
    }

    public void give(Job job) {
        Emails.removeContract(progress, job.id());
        uncomplete(job);
        Mail.removeEnvelopes(progress, job.id());
        progress.active.putIfAbsent(job.id(),
                new TeamProgress.Active(progress.level(), new long[job.wants().size()]));
        data.setDirty();
    }

    /** Sets each requirement to the given share of what is needed, without completing. */
    public void fill(Job job, int percent) {
        TeamProgress.Active active = progress.active.get(job.id());
        long[] have = active.progress(job);
        for (int i = 0; i < have.length; i++) {
            have[i] = (long) (job.needed(i, active.levelReceived) * (percent / 100.0));
        }
        data.setDirty();
    }

    /** Completes a contract whether or not it was active. Without pay there is no XP, money or parcel. */
    public void complete(Job job, boolean pay) {
        finish(job, pay);
        if (pay && job instanceof Contract contract) Mail.sendRewards(progress, contract, server.registryAccess());
        Network.toast(server, teamId, "Contract completed", job);
        checkFinished();
        activateChallenges();
    }

    private void finish(Job job, boolean pay) {
        progress.active.remove(job.id());
        Emails.removeContract(progress, job.id());
        Mail.removeEnvelopes(progress, job.id());
        if (job instanceof Contract) progress.completed.put(job.id(), System.currentTimeMillis());
        data.setDirty();
        Teams.message(server, teamId, Component.literal("Contract completed: " + job.title()).withStyle(ChatFormatting.GREEN));
        if (pay) {
            progress.money = saturate(progress.money, job.money());
            raiseXp(saturate(progress.xp, job.xp()), false);
        }
    }

    /** Takes what the active contracts still need from the stack, oldest contract first. */
    public void accept(ItemStack stack) {
        for (var entry : progress.active.entrySet()) {
            Job job = quests().job(entry.getKey());
            if (job == null) continue;
            long[] have = entry.getValue().progress(job);
            for (int i = 0; i < have.length && !stack.isEmpty(); i++) {
                if (job.wants().get(i).options().stream().noneMatch(o -> o.matches(stack, server.registryAccess()))) continue;
                long need = job.needed(i, entry.getValue().levelReceived) - have[i];
                int taken = (int) Math.max(0, Math.min(need, stack.getCount()));
                have[i] += taken;
                stack.shrink(taken);
                if (taken > 0) data.setDirty();
            }
        }
    }

    /** The same for fluids, out of a barrel. */
    public void accept(FluidStack stack) {
        for (var entry : progress.active.entrySet()) {
            Job job = quests().job(entry.getKey());
            if (job == null) continue;
            long[] have = entry.getValue().progress(job);
            for (int i = 0; i < have.length && !stack.isEmpty(); i++) {
                if (job.wants().get(i).options().stream().noneMatch(o -> o.matches(stack, server.registryAccess()))) continue;
                long need = job.needed(i, entry.getValue().levelReceived) - have[i];
                int taken = (int) Math.max(0, Math.min(need, stack.getAmount()));
                have[i] += taken;
                stack.shrink(taken);
                if (taken > 0) data.setDirty();
            }
        }
    }

    /** Completes every active contract whose requirements are all met. */
    public void completeFilled() {
        for (var entry : List.copyOf(progress.active.entrySet())) {
            Job job = quests().job(entry.getKey());
            if (job == null) continue;
            long[] have = entry.getValue().progress(job);
            boolean done = true;
            for (int i = 0; i < have.length; i++) done &= have[i] >= job.needed(i, entry.getValue().levelReceived);
            if (done) complete(job, true);
        }
    }

    /**
     * Completes a batch in the given order, for jumping ahead: XP and money but no parcels or toasts.
     * Challenge contracts are only handed out once it is done.
     */
    public void completeAll(List<Contract> batch, int reachLevel) {
        for (Contract c : batch) finish(c, true);
        if (progress.xp < Levels.xpFor(reachLevel)) raiseXp(Levels.xpFor(reachLevel), false);
        checkFinished();
        activateChallenges();
    }

    public void setXp(long xp, boolean silent) {
        raiseXp(Math.max(0, xp), silent);
        if (!silent) activateChallenges();
    }

    /** Changes XP and announces a level-up. Challenge contracts are the caller's job. */
    private void raiseXp(long xp, boolean silent) {
        int before = progress.level();
        progress.xp = xp;
        data.setDirty();
        int after = progress.level();
        // A silent change skips the computer parcel for good.
        if (silent && after >= ServerConfig.COMPUTER_LEVEL.get()) progress.computerSent = true;
        if (after > before && !silent) {
            Teams.message(server, teamId, Component.literal("Your team reached level " + after + "!").withStyle(ChatFormatting.GOLD));
            // The level advancement hooks in here (phase 6).
            sendComputer();
            for (Offer offer : quests().offers()) {
                if (offer.levelRequirement() > before && offer.levelRequirement() <= after) {
                    Emails.offer(server, teamId, progress, offer);
                }
            }
        }
    }

    /** Every unlocked challenge contract becomes active at once. */
    public void activateChallenges() {
        for (Contract c : eligible()) {
            if (!c.challenge()) continue;
            progress.active.put(c.id(), new TeamProgress.Active(progress.level(), new long[c.wants().size()]));
            data.setDirty();
            Teams.message(server, teamId, Component.literal("New Challenge Contract: " + c.title() + " ")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(Component.literal("[View Contract]").withStyle(s -> s.withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/parcels show " + c.id())))));
            Network.toast(server, teamId, "New Challenge Contract", c);
        }
    }

    /** Removes every trace of one contract. */
    public void reset(Job job) {
        uncomplete(job);
        progress.active.remove(job.id());
        Emails.removeContract(progress, job.id());
        Mail.removeEnvelopes(progress, job.id());
        data.setDirty();
    }

    public void resetAll() {
        progress.xp = 0;
        progress.money = 0;
        progress.endgame = false;
        progress.active.clear();
        progress.completed.clear();
        progress.emails.clear();
        progress.deliveries.clear();
        progress.computerSent = false;
        progress.unlockAll = false;
        progress.inbox.clearContent();
        progress.outbox.clearContent();
        progress.waiting.clear();
        Mail.starterKit(progress);
        data.setDirty();
        activateChallenges();
    }

    public void setMoney(long money) {
        progress.money = Math.max(0, money);
        data.setDirty();
    }

    public void setEndgame(boolean endgame) {
        progress.endgame = endgame;
        data.setDirty();
    }

    /** The team enters endgame when the last normal contract is done. */
    private void checkFinished() {
        if (progress.endgame || quests().contracts().isEmpty()
                || !progress.completed.keySet().containsAll(quests().contracts().keySet())) return;
        progress.endgame = true;
        Emails.congratulations(server, teamId, progress);
        Teams.message(server, teamId, Component.literal(
                "Congratulations, you finished the pack! From now on you get random contracts."));
    }

    /** Undoing a completion also takes the team back out of endgame. */
    private void uncomplete(Job job) {
        if (progress.completed.remove(job.id()) != null) progress.endgame = false;
    }

    public static long saturate(long a, long b) {
        long sum = a + b;
        if (((a ^ sum) & (b ^ sum)) < 0) return b > 0 ? Long.MAX_VALUE : 0;
        return Math.max(0, sum);
    }
}
