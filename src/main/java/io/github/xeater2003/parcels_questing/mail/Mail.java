package io.github.xeater2003.parcels_questing.mail;

import io.github.xeater2003.parcels_questing.ModTriggers;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.ServerConfig;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.FriendTier;
import io.github.xeater2003.parcels_questing.data.Trader;
import io.github.xeater2003.parcels_questing.data.ItemSpec;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.Requirement;
import io.github.xeater2003.parcels_questing.item.ContractItem;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Everything that moves through the mailbox: offers, rewards, the starter kit and the morning hand-in. */
public final class Mail {
    private Mail() {
    }

    // --- inbox ---

    /** Puts a stack in the inbox, or in the queue behind it when full. */
    public static void deliver(TeamProgress team, ItemStack stack) {
        if (stack.isEmpty()) return;
        team.waiting.add(stack);
        refill(team);
        team.changed();
    }

    public static void refill(TeamProgress team) {
        for (int i = 0; i < team.inbox.getContainerSize() && !team.waiting.isEmpty(); i++) {
            if (team.inbox.getItem(i).isEmpty()) team.inbox.setItem(i, team.waiting.removeFirst());
        }
    }

    public static void starterKit(TeamProgress team) {
        deliver(team, PackageItem.sealed(false, List.of(
                new ItemStack(ModRegistry.ENVELOPE.get(), 8), new ItemStack(ModRegistry.PARCEL.get(), 4)), "Parcels & Co."));
    }

    // --- contract envelopes ---

    private static boolean isEnvelopeFor(ItemStack stack, UUID contract) {
        return PackageItem.contents(stack).stream().anyMatch(s -> {
            var ref = s.get(ModRegistry.CONTRACT_REF.get());
            return ref != null && (contract == null || ref.id().equals(contract));
        });
    }

    /** Whether a sealed envelope for this contract (any contract if null) is still in the mailbox. */
    public static boolean hasEnvelope(TeamProgress team, UUID contract) {
        return team.inbox.getItems().stream().anyMatch(s -> isEnvelopeFor(s, contract))
                || team.waiting.stream().anyMatch(s -> isEnvelopeFor(s, contract));
    }

    public static void removeEnvelopes(TeamProgress team, UUID contract) {
        for (int i = 0; i < team.inbox.getContainerSize(); i++) {
            if (isEnvelopeFor(team.inbox.getItem(i), contract)) team.inbox.setItem(i, ItemStack.EMPTY);
        }
        team.waiting.removeIf(s -> isEnvelopeFor(s, contract));
    }

    public static void sendOffer(TeamProgress team, Job job) {
        deliver(team, PackageItem.sealed(true, List.of(ContractItem.of(job)), job.trader().name()));
    }

    /** The regular offer: one random eligible contract, if there is room for it. */
    public static boolean offerRandom(Contracts team, boolean ignoreLimits) {
        if (!ignoreLimits && (Contracts.limited(team.progress) >= ServerConfig.MAX_ACTIVE.get()
                || hasEnvelope(team.progress, null))) return false;
        // Challenge contracts are never offered; they start on their own.
        List<Contract> choices = team.eligible().stream().filter(c -> !c.challenge()).toList();
        if (choices.isEmpty()) return false;
        sendOffer(team.progress, choices.get(team.server.overworld().random.nextInt(choices.size())));
        return true;
    }

    /** From the computer level (and in endgame) contracts arrive by e-mail instead of by mail. */
    public static boolean byEmail(TeamProgress team) {
        return team.endgame || team.level() >= ServerConfig.COMPUTER_LEVEL.get();
    }

    // --- rewards ---

    /** The item as full stacks; empty if its mod is not installed. */
    public static List<ItemStack> stacks(ItemSpec spec, HolderLookup.Provider registries) {
        List<ItemStack> stacks = new ArrayList<>();
        var item = BuiltInRegistries.ITEM.getOptional(spec.item()).orElse(null);
        if (item == null) {
            ParcelsQuesting.LOGGER.warn("{} is not installed, skipped", spec.item());
            return stacks;
        }
        ItemStack stack = new ItemStack(item);
        if (spec.components() != null) {
            var patch = Requirement.parseComponents(spec.components(), registries);
            if (patch != null) stack.applyComponents(patch);
        }
        for (int left = spec.amount(); left > 0; left -= stack.getMaxStackSize()) {
            stacks.add(stack.copyWithCount(Math.min(left, stack.getMaxStackSize())));
        }
        return stacks;
    }

    public static ItemStack letter(Contract contract) {
        ItemStack stack = new ItemStack(ModRegistry.LETTER.get());
        var trader = contract.trader();
        stack.set(ModRegistry.LETTER_DATA.get(), new ModRegistry.LetterData(trader.name(), trader.skin(),
                trader.hideBody(), contract.name(), contract.rewardLetter(), VoiceInfo.completion(contract).present()
                ? VoiceInfo.completion(contract) : VoiceInfo.of(contract)));
        return stack;
    }

    /** Sealed parcels with the rewards and letter, or a sealed envelope for a letter alone. */
    public static void sendRewards(TeamProgress team, Contract contract, HolderLookup.Provider registries) {
        List<ItemStack> items = new ArrayList<>();
        contract.rewards().forEach(spec -> items.addAll(stacks(spec, registries)));
        boolean envelope = items.isEmpty();
        if (contract.rewardLetter() != null) items.add(letter(contract));
        int size = ModRegistry.PARCEL.get().slots;
        for (int i = 0; i < items.size(); i += size) {
            deliver(team, PackageItem.sealed(envelope, items.subList(i, Math.min(i + size, items.size())),
                    contract.trader().name()));
        }
    }

    /** A friendship tier's gift: sealed parcels with its items and note. */
    public static void sendGift(TeamProgress team, Trader trader, String title, FriendTier tier,
                                HolderLookup.Provider registries) {
        List<ItemStack> items = new ArrayList<>();
        tier.gift().forEach(spec -> items.addAll(stacks(spec, registries)));
        boolean envelope = items.isEmpty();
        if (tier.letter() != null && !tier.letter().isBlank()) {
            ItemStack letter = new ItemStack(ModRegistry.LETTER.get());
            letter.set(ModRegistry.LETTER_DATA.get(), new ModRegistry.LetterData(trader.name(), trader.skin(),
                    trader.hideBody(), title, tier.letter(), VoiceInfo.NONE));
            items.add(letter);
        }
        int size = ModRegistry.PARCEL.get().slots;
        for (int i = 0; i < items.size(); i += size) {
            deliver(team, PackageItem.sealed(envelope, items.subList(i, Math.min(i + size, items.size())), trader.name()));
        }
    }

    // --- hand-in ---

    /** Sends off everything in the outbox. What no contract needs stays behind. */
    public static void handIn(Contracts team) {
        team.expireLate();
        var outbox = team.progress.outbox;
        for (int i = 0; i < outbox.getContainerSize(); i++) {
            ItemStack stack = outbox.getItem(i);
            Shipping.ship(team, stack);
            if (stack.isEmpty()) outbox.setItem(i, ItemStack.EMPTY);
        }
        outbox.setChanged();
        team.completeFilled();
    }

    // --- timers ---

    public static long day(MinecraftServer server) {
        return Math.floorDiv(server.overworld().getDayTime() - ServerConfig.HAND_IN_TIME.get(), 24000L);
    }

    public static int ticksUntilHandIn(MinecraftServer server) {
        return (int) (24000 - Math.floorMod(server.overworld().getDayTime() - ServerConfig.HAND_IN_TIME.get(), 24000L));
    }

    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        ProgressData data = ProgressData.get(server);
        // Morning: a new day has started since the last look (also after sleeping or /time).
        long day = day(server);
        boolean morning = data.lastDay != Long.MIN_VALUE && day > data.lastDay;
        if (day != data.lastDay) {
            data.lastDay = day;
            data.setDirty();
        }
        int second = server.getTickCount() / 20;
        if (morning) {
            for (UUID id : List.copyOf(data.teams().keySet())) {
                Contracts team = Contracts.of(server, id);
                handIn(team);
                team.expireDaily(day);
                Shop.deliver(team.progress);
            }
        }
        for (var party : Teams.parties()) {
            if (party.getOnlineMembers().isEmpty()) continue;
            Contracts team = Contracts.of(server, party);
            refill(team.progress);
            team.expireLate();
            team.daily(day);
            // Checked every second, so members who log in or join later get them too.
            int level = team.progress.level();
            for (var player : party.getOnlineMembers()) {
                ModTriggers.LEVEL.get().fire(player, level);
                if (level >= ServerConfig.COMPUTER_LEVEL.get()) ModTriggers.COMPUTER_AGE.get().fire(player, level);
            }
            if (byEmail(team.progress)) {
                if (second % ServerConfig.EMAIL_SECONDS.get() == 0) Emails.offerRandom(team, false);
            } else if (second % ServerConfig.CONTRACT_SECONDS.get() == 0) {
                offerRandom(team, false);
            }
        }
    }
}
