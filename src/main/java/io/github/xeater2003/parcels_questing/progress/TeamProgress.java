package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.data.Job;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One team's saved progress. Call ProgressData.setDirty() after changing it. */
public class TeamProgress {
    public static class Active {
        public final int levelReceived;
        private long[] progress;
        /** World time when it was accepted, for deadlines; Long.MIN_VALUE if not known. */
        public long started;

        public Active(int levelReceived, long[] progress, long started) {
            this.levelReceived = levelReceived;
            this.progress = progress;
            this.started = started;
        }

        /** Sized to the contract, in case the quest file changed since it was saved. */
        public long[] progress(Job job) {
            if (progress.length != job.wants().size()) progress = Arrays.copyOf(progress, job.wants().size());
            return progress;
        }
    }

    public static final int INBOX_SLOTS = 18;
    public static final int OUTBOX_SLOTS = 9;

    public final SimpleContainer inbox = new SimpleContainer(INBOX_SLOTS);
    public final SimpleContainer outbox = new SimpleContainer(OUTBOX_SLOTS);
    /** Mail waiting for a free inbox slot. */
    public final List<ItemStack> waiting = new ArrayList<>();
    public boolean starterSent;
    public boolean blocksGiven;
    private Runnable onChange = () -> {
    };

    public String teamName = "";
    public long xp;
    public long money;
    public boolean endgame;
    public final Map<UUID, Active> active = new LinkedHashMap<>();
    /** Completed contract ID to completion time (epoch milliseconds). */
    public final Map<UUID, Long> completed = new LinkedHashMap<>();
    public enum EmailType { CONTRACT, OFFER, CONGRATS, TEXT }

    /** target is the contract or offer ID; levelReceived fixes endgame amounts. */
    public record Email(UUID id, EmailType type, UUID target, String text, int levelReceived, boolean read, long time) {
        public Email asRead() {
            return new Email(id, type, target, text, levelReceived, true, time);
        }
    }

    /** Oldest first. */
    public final List<Email> emails = new ArrayList<>();
    /** Shop orders arriving next morning. */
    public final List<ItemStack> deliveries = new ArrayList<>();
    /** Extra friendship per trader on top of completed contracts, set by command. */
    public final Map<String, Integer> friendBonus = new LinkedHashMap<>();
    /** Friendship gifts already sent, as "trader:tier". */
    public final Set<String> friendGifts = new LinkedHashSet<>();
    /** Which reply was given after a contract, as an index into its choices. */
    public final Map<UUID, Integer> choices = new LinkedHashMap<>();
    public boolean computerSent;
    /** The day the team last got a daily contract. */
    public long dailyDay = Long.MIN_VALUE;
    public boolean unlockAll;

    /** Hooks up saving: called whenever a mailbox slot or anything else changes. */
    void onChange(Runnable listener) {
        onChange = listener;
        inbox.addListener(c -> listener.run());
        outbox.addListener(c -> listener.run());
    }

    public void changed() {
        onChange.run();
    }

    public int level() {
        return Levels.level(xp);
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("teamName", teamName);
        tag.putLong("xp", xp);
        tag.putLong("money", money);
        tag.putBoolean("endgame", endgame);
        ListTag activeList = new ListTag();
        active.forEach((id, a) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putInt("levelReceived", a.levelReceived);
            entry.putLongArray("progress", a.progress);
            entry.putLong("started", a.started);
            activeList.add(entry);
        });
        tag.put("active", activeList);
        ListTag completedList = new ListTag();
        completed.forEach((id, time) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putLong("time", time);
            completedList.add(entry);
        });
        tag.put("completed", completedList);
        ListTag emailList = new ListTag();
        for (Email e : emails) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", e.id());
            entry.putString("type", e.type().name());
            entry.putUUID("target", e.target());
            entry.putString("text", e.text());
            entry.putInt("level", e.levelReceived());
            entry.putBoolean("read", e.read());
            entry.putLong("time", e.time());
            emailList.add(entry);
        }
        tag.put("emails", emailList);
        ListTag deliveryList = new ListTag();
        deliveries.forEach(stack -> deliveryList.add(stack.save(registries)));
        tag.put("deliveries", deliveryList);
        CompoundTag bonus = new CompoundTag();
        friendBonus.forEach(bonus::putInt);
        tag.put("friendBonus", bonus);
        CompoundTag gifts = new CompoundTag();
        friendGifts.forEach(g -> gifts.putBoolean(g, true));
        tag.put("friendGifts", gifts);
        CompoundTag picked = new CompoundTag();
        choices.forEach((id, choice) -> picked.putInt(id.toString(), choice));
        tag.put("choices", picked);
        tag.putBoolean("computerSent", computerSent);
        tag.putLong("dailyDay", dailyDay);
        tag.putBoolean("unlockAll", unlockAll);
        tag.put("outbox", saveSlots(outbox, registries));
        ListTag waitingList = new ListTag();
        waiting.forEach(s -> waitingList.add(s.save(registries)));
        tag.put("waiting", waitingList);
        tag.put("inboxSlots", saveSlots(inbox, registries));
        tag.putBoolean("starterSent", starterSent);
        tag.putBoolean("blocksGiven", blocksGiven);
        return tag;
    }

    static TeamProgress load(CompoundTag tag, HolderLookup.Provider registries) {
        TeamProgress p = new TeamProgress();
        p.teamName = tag.getString("teamName");
        p.xp = tag.getLong("xp");
        p.money = tag.getLong("money");
        p.endgame = tag.getBoolean("endgame");
        for (Tag t : tag.getList("active", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            p.active.put(e.getUUID("id"), new Active(e.getInt("levelReceived"), e.getLongArray("progress"),
                    e.contains("started") ? e.getLong("started") : Long.MIN_VALUE));
        }
        for (Tag t : tag.getList("completed", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            p.completed.put(e.getUUID("id"), e.getLong("time"));
        }
        for (Tag t : tag.getList("emails", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            p.emails.add(new Email(e.getUUID("id"), EmailType.valueOf(e.getString("type")), e.getUUID("target"),
                    e.getString("text"), e.getInt("level"), e.getBoolean("read"), e.getLong("time")));
        }
        for (Tag t : tag.getList("deliveries", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registries, t).ifPresent(p.deliveries::add);
        }
        CompoundTag bonus = tag.getCompound("friendBonus");
        bonus.getAllKeys().forEach(k -> p.friendBonus.put(k, bonus.getInt(k)));
        p.friendGifts.addAll(tag.getCompound("friendGifts").getAllKeys());
        CompoundTag picked = tag.getCompound("choices");
        picked.getAllKeys().forEach(k -> p.choices.put(UUID.fromString(k), picked.getInt(k)));
        p.computerSent = tag.getBoolean("computerSent");
        if (tag.contains("dailyDay")) p.dailyDay = tag.getLong("dailyDay");
        p.unlockAll = tag.getBoolean("unlockAll");
        loadSlots(p.inbox, tag.getList("inboxSlots", Tag.TAG_COMPOUND), registries);
        loadSlots(p.outbox, tag.getList("outbox", Tag.TAG_COMPOUND), registries);
        for (Tag t : tag.getList("waiting", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registries, t).ifPresent(p.waiting::add);
        }
        p.starterSent = tag.getBoolean("starterSent");
        p.blocksGiven = tag.getBoolean("blocksGiven");
        return p;
    }

    /** Unlike SimpleContainer's own tags, this keeps items in their slots. */
    private static ListTag saveSlots(SimpleContainer container, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("slot", i);
            entry.put("item", stack.save(registries));
            list.add(entry);
        }
        return list;
    }

    private static void loadSlots(SimpleContainer container, ListTag list, HolderLookup.Provider registries) {
        for (Tag t : list) {
            CompoundTag entry = (CompoundTag) t;
            int slot = entry.getInt("slot");
            if (slot >= 0 && slot < container.getContainerSize()) {
                ItemStack.parse(registries, entry.getCompound("item")).ifPresent(s -> container.setItem(slot, s));
            }
        }
    }
}
