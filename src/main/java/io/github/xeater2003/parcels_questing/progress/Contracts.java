package io.github.xeater2003.parcels_questing.progress;

import dev.ftb.mods.ftbteams.api.Team;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.Choice;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import io.github.xeater2003.parcels_questing.data.DailyContract;
import io.github.xeater2003.parcels_questing.data.FriendTier;
import io.github.xeater2003.parcels_questing.data.Trader;
import io.github.xeater2003.parcels_questing.data.Rush;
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
import java.util.stream.Collectors;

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
        if (!Choices.open(progress, c.id())) {
            why.add("needs the right reply to " + Choices.parents(c.id()).stream().map(p -> "'" + p.title() + "'")
                    .collect(Collectors.joining(" or ")));
        }
        if (!Friendship.unlocked(progress, c)) {
            why.add("needs friendship " + c.friend().tier() + " with " + c.friend().trader());
        }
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
        progress.active.putIfAbsent(job.id(), activeNow(job, progress.level()));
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
        if (pay && job instanceof Contract contract) {
            Mail.sendRewards(progress, contract, server.registryAccess());
        }
        if (job instanceof Contract) befriend(job.trader().id(), pay);
        Network.toast(server, teamId, "Contract completed", job);
        if (job instanceof Contract contract && Choices.waiting(progress, contract)) askReply(contract);
        checkFinished();
        activateChallenges();
    }

    private void finish(Job job, boolean pay) {
        TeamProgress.Active active = progress.active.remove(job.id());
        Rush rush = rushOf(job);
        boolean onTime = pay && rush != null && active != null && ticksLeft(active, rush) >= 0;
        Emails.removeContract(progress, job.id());
        Mail.removeEnvelopes(progress, job.id());
        if (job instanceof Contract) progress.completed.put(job.id(), System.currentTimeMillis());
        data.setDirty();
        Teams.message(server, teamId, Component.literal("Contract completed: " + job.title()).withStyle(ChatFormatting.GREEN));
        if (pay) {
            progress.money = saturate(progress.money, saturate(job.money(), onTime ? rush.bonusMoney() : 0));
            raiseXp(saturate(progress.xp, saturate(job.xp(), onTime ? rush.bonusXp() : 0)), false);
            if (onTime && (rush.bonusXp() > 0 || rush.bonusMoney() > 0)) {
                Teams.message(server, teamId, Component.literal("Delivered in time! Bonus: +" + rush.bonusXp()
                        + " XP, $" + rush.bonusMoney()).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    // --- rush and daily contracts ---

    public TeamProgress.Active activeNow(Job job, int levelReceived) {
        return new TeamProgress.Active(levelReceived, new long[job.wants().size()], server.overworld().getGameTime());
    }

    /** The job's deadline, if it has one and rush contracts are on. */
    public static Rush rushOf(Job job) {
        return quests().features().rush() ? job.rush() : null;
    }

    /** Negative once late. A contract saved before deadlines existed starts its clock now. */
    public long ticksLeft(TeamProgress.Active active, Rush rush) {
        long now = server.overworld().getGameTime();
        if (active.started == Long.MIN_VALUE) {
            active.started = now;
            data.setDirty();
        }
        return active.started + rush.minutes() * 1200L - now;
    }

    /** Cancels late contracts that are set to be cancelled. They can be offered again later. */
    public void expireLate() {
        for (var entry : List.copyOf(progress.active.entrySet())) {
            Job job = quests().job(entry.getKey());
            Rush rush = job == null ? null : rushOf(job);
            if (rush == null || !rush.cancel() || ticksLeft(entry.getValue(), rush) >= 0) continue;
            progress.active.remove(entry.getKey());
            data.setDirty();
            Teams.message(server, teamId, Component.literal("Too late! Contract cancelled: " + job.title())
                    .withStyle(ChatFormatting.RED));
        }
    }

    /** Gives today's daily contract, replacing yesterday's. */
    public void daily(long day) {
        if (!quests().features().daily()) {
            removeDailies();
            return;
        }
        if (progress.dailyDay == day) return;
        removeDailies();
        List<DailyContract> choices = quests().daily().values().stream()
                .filter(c -> c.minLevel() <= progress.level()).toList();
        if (choices.isEmpty()) return;
        DailyContract job = choices.get(server.overworld().random.nextInt(choices.size()));
        progress.dailyDay = day;
        progress.active.put(job.id(), activeNow(job, progress.level()));
        data.setDirty();
        announce("Daily contract: ", job, ChatFormatting.YELLOW);
        Network.toast(server, teamId, "Daily Contract", job);
    }

    /** Drops a daily contract whose day is over. */
    public void expireDaily(long day) {
        if (progress.dailyDay != day) removeDailies();
    }

    private void removeDailies() {
        if (progress.active.keySet().removeIf(quests().daily()::containsKey)) data.setDirty();
    }

    /** Active contracts that count toward the limits; the daily one doesn't. */
    public static long limited(TeamProgress team) {
        return team.active.keySet().stream().filter(id -> !quests().daily().containsKey(id)).count();
    }

    private void announce(String label, Job job, ChatFormatting color) {
        Teams.message(server, teamId, Component.literal(label + job.title() + " ").withStyle(color)
                .append(Component.literal("[View Contract]").withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/parcels show " + job.id())))));
    }

    // --- replies ---

    private void askReply(Contract c) {
        Teams.message(server, teamId, Component.literal(c.trader().name() + " is waiting for your answer. ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal("[Reply]").withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/parcels reply " + c.id())))));
    }

    /** Gives the team's answer, counted from 0. False if no answer is wanted. */
    public boolean reply(Contract c, int index) {
        if (!Choices.waiting(progress, c) || index < 0 || index >= c.choices().size()) return false;
        progress.choices.put(c.id(), index);
        data.setDirty();
        Choice choice = c.choices().get(index);
        Teams.message(server, teamId, Component.literal("Your team replied: " + choice.text()).withStyle(ChatFormatting.AQUA));
        if (!choice.reply().isBlank()) {
            Teams.message(server, teamId, Component.literal("<" + c.trader().name() + "> " + choice.reply()));
        }
        Network.toast(server, teamId, c.trader().name(), choice.reply().isBlank() ? c.title() : choice.reply(),
                c.trader().skin(), c.trader().hideBody(), VoiceInfo.reply(c, choice.voice()));
        checkFinished();
        activateChallenges();
        progress.changed();
        return true;
    }

    // --- friendship ---

    /** Announces newly reached tiers with a trader and sends their gifts, once each. */
    public void befriend(String traderId, boolean sendGifts) {
        Trader trader = quests().traders().get(traderId);
        if (trader == null || !quests().features().friendship()) return;
        for (int tier = 1; tier <= Friendship.tier(progress, trader); tier++) {
            if (!progress.friendGifts.add(traderId + ":" + tier)) continue;
            data.setDirty();
            if (!sendGifts) continue;
            FriendTier reached = trader.friendship().get(tier - 1);
            String name = Friendship.tierName(trader, tier);
            progress.money = saturate(progress.money, reached.money());
            Mail.sendGift(progress, trader, name, reached, server.registryAccess());
            Teams.message(server, teamId, Component.literal(trader.name() + ": " + name + "!"
                    + (reached.discount() > 0 ? " " + reached.discount() + "% off in the shop." : "")
                    + (reached.money() > 0 ? " +$" + reached.money() : "")).withStyle(ChatFormatting.LIGHT_PURPLE));
            Network.toast(server, teamId, "New friendship level", trader.name() + ": " + name, trader.skin(), trader.hideBody());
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
        // Jumping ahead sends no gifts.
        batch.stream().map(c -> c.trader().id()).distinct().forEach(id -> befriend(id, false));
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
            progress.active.put(c.id(), activeNow(c, progress.level()));
            data.setDirty();
            announce("New Challenge Contract: ", c, ChatFormatting.LIGHT_PURPLE);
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
        progress.choices.clear();
        progress.friendBonus.clear();
        progress.friendGifts.clear();
        progress.dailyDay = Long.MIN_VALUE;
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
                || !quests().contracts().keySet().stream().allMatch(
                        id -> progress.completed.containsKey(id) || Choices.lockedOut(progress, id))) return;
        progress.endgame = true;
        Emails.congratulations(server, teamId, progress);
        Teams.message(server, teamId, Component.literal(
                "Congratulations, you finished the pack! From now on you get random contracts."));
    }

    /** Undoing a completion also takes the team back out of endgame. */
    private void uncomplete(Job job) {
        progress.choices.remove(job.id());
        if (progress.completed.remove(job.id()) != null) progress.endgame = false;
    }

    public static long saturate(long a, long b) {
        long sum = a + b;
        if (((a ^ sum) & (b ^ sum)) < 0) return b > 0 ? Long.MAX_VALUE : 0;
        return Math.max(0, sum);
    }
}
