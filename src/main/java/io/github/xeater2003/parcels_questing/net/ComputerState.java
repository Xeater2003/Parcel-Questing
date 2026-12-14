package io.github.xeater2003.parcels_questing.net;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.progress.Choices;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everything the computer screen shows. Sent when it opens and after every action. */
public record ComputerState(BlockPos pos, int level, long money, String message, List<Mail> mails, List<Listing> offers,
                            List<ContractView> notes, List<Entry> log) implements CustomPacketPayload {

    /** contract has one element for a contract mail, otherwise none. */
    public record Mail(UUID id, String type, String subject, String body, boolean read, UUID target,
                       List<ContractView> contract) {
        static final StreamCodec<RegistryFriendlyByteBuf, Mail> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeUUID(m.id);
            buf.writeUtf(m.type);
            buf.writeUtf(m.subject);
            buf.writeUtf(m.body);
            buf.writeBoolean(m.read);
            buf.writeUUID(m.target);
            ContractView.CODEC.apply(ByteBufCodecs.list()).encode(buf, m.contract);
        }, buf -> new Mail(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readUUID(),
                ContractView.CODEC.apply(ByteBufCodecs.list()).decode(buf)));
    }

    public record Listing(UUID id, ItemStack item, int amount, long price, int level, boolean unlocked, boolean everyMember) {
        static final StreamCodec<RegistryFriendlyByteBuf, Listing> CODEC = StreamCodec.of((buf, l) -> {
            buf.writeUUID(l.id);
            ItemStack.STREAM_CODEC.encode(buf, l.item);
            buf.writeVarInt(l.amount);
            buf.writeVarLong(l.price);
            buf.writeVarInt(l.level);
            buf.writeBoolean(l.unlocked);
            buf.writeBoolean(l.everyMember);
        }, buf -> new Listing(buf.readUUID(), ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarLong(),
                buf.readVarInt(), buf.readBoolean(), buf.readBoolean()));
    }

    /** One finished contract in the log. */
    public record Entry(long time, ContractView contract) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.of((buf, e) -> {
            buf.writeLong(e.time);
            ContractView.CODEC.encode(buf, e.contract);
        }, buf -> new Entry(buf.readLong(), ContractView.CODEC.decode(buf)));
    }

    public static final Type<ComputerState> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "computer_state"));

    static final StreamCodec<RegistryFriendlyByteBuf, ComputerState> CODEC = StreamCodec.of((buf, s) -> {
        buf.writeBlockPos(s.pos);
        buf.writeVarInt(s.level);
        buf.writeVarLong(s.money);
        buf.writeUtf(s.message);
        Mail.CODEC.apply(ByteBufCodecs.list()).encode(buf, s.mails);
        Listing.CODEC.apply(ByteBufCodecs.list()).encode(buf, s.offers);
        ContractView.CODEC.apply(ByteBufCodecs.list()).encode(buf, s.notes);
        Entry.CODEC.apply(ByteBufCodecs.list()).encode(buf, s.log);
    }, buf -> new ComputerState(buf.readBlockPos(), buf.readVarInt(), buf.readVarLong(), buf.readUtf(),
            Mail.CODEC.apply(ByteBufCodecs.list()).decode(buf), Listing.CODEC.apply(ByteBufCodecs.list()).decode(buf),
            ContractView.CODEC.apply(ByteBufCodecs.list()).decode(buf), Entry.CODEC.apply(ByteBufCodecs.list()).decode(buf)));

    @Override
    public Type<ComputerState> type() {
        return TYPE;
    }

    public static void send(ServerPlayer player, Contracts team, BlockPos pos, String message) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, of(team, pos, message));
    }

    public static ComputerState of(Contracts team, BlockPos pos, String message) {
        TeamProgress progress = team.progress;
        QuestData quests = QuestData.get();
        Emails.prune(progress);

        List<Mail> mails = new ArrayList<>();
        for (var email : progress.emails.reversed()) {
            String subject = "";
            String body = email.text();
            List<ContractView> contract = List.of();
            switch (email.type()) {
                case CONTRACT -> {
                    Job job = quests.job(email.target());
                    subject = job.trader().name() + ": " + job.title();
                    contract = List.of(Network.view(job, progress, email.levelReceived()));
                }
                case OFFER -> {
                    Offer offer = quests.offers().stream().filter(o -> o.id().equals(email.target())).findFirst().orElseThrow();
                    String item = BuiltInRegistries.ITEM.getOptional(offer.item().item())
                            .map(i -> i.getDescription().getString()).orElse(offer.item().item().toString());
                    subject = "Now available: " + item;
                    body = "Now available: " + item + "\n\nFind it in the Shop for $" + offer.price() + ".";
                }
                case CONGRATS -> {
                    subject = "Congratulations!";
                    body = "Congratulations, you finished the pack!\n\nFrom now on you get random contracts.";
                }
                case TEXT -> subject = body;
            }
            mails.add(new Mail(email.id(), email.type().name(), subject, body, email.read(), email.target(), contract));
        }

        // Replies that are still owed sit on top of the mail.
        for (var c : Choices.waiting(progress)) {
            mails.addFirst(new Mail(c.id(), "REPLY", c.trader().name() + " wants an answer",
                    c.question().isBlank() ? "About '" + c.title() + "': what do you say?" : c.question(), false, c.id(),
                    List.of()));
        }

        List<Listing> offers = new ArrayList<>();
        for (Offer offer : quests.offers()) {
            // Offers of mods that aren't installed can't be bought, so they aren't listed.
            BuiltInRegistries.ITEM.getOptional(offer.item().item()).ifPresent(item -> offers.add(new Listing(offer.id(),
                    new ItemStack(item), offer.item().amount(), Shop.price(progress, offer), offer.levelRequirement(),
                    Shop.available(progress, offer), offer.forEveryMember())));
        }
        offers.removeIf(o -> !o.unlocked);

        List<ContractView> notes = new ArrayList<>();
        progress.active.forEach((id, active) -> {
            Job job = quests.job(id);
            if (job != null) notes.add(Network.view(job, progress, 0));
        });

        List<Entry> log = progress.completed.entrySet().stream()
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                .filter(e -> quests.contracts().containsKey(e.getKey()))
                .map(e -> new Entry(e.getValue(), Network.view(quests.contracts().get(e.getKey()), progress, 0)))
                .toList();

        return new ComputerState(pos, progress.level(), progress.money, message, mails, offers, notes, log);
    }
}
