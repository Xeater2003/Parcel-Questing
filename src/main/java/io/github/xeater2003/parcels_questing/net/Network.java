package io.github.xeater2003.parcels_questing.net;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.client.ClientScreens;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.ItemSpec;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.Requirement;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Network {
    public record OpenContracts(List<ContractView> contracts) implements CustomPacketPayload {
        static final Type<OpenContracts> TYPE = payloadId("open_contracts");
        static final StreamCodec<RegistryFriendlyByteBuf, OpenContracts> CODEC =
                ContractView.CODEC.apply(ByteBufCodecs.list()).map(OpenContracts::new, OpenContracts::contracts);

        @Override
        public Type<OpenContracts> type() {
            return TYPE;
        }
    }

    public record Toast(String title, String text, String skin, boolean hideBody, VoiceInfo voice) implements CustomPacketPayload {
        static final Type<Toast> TYPE = payloadId("toast");
        static final StreamCodec<RegistryFriendlyByteBuf, Toast> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Toast::title, ByteBufCodecs.STRING_UTF8, Toast::text,
                ByteBufCodecs.STRING_UTF8, Toast::skin, ByteBufCodecs.BOOL, Toast::hideBody, VoiceInfo.STREAM, Toast::voice,
                Toast::new);

        @Override
        public Type<Toast> type() {
            return TYPE;
        }
    }

    /** Only for the test command; screens play their lines without asking the server. */
    public record PlayVoice(VoiceInfo voice) implements CustomPacketPayload {
        static final Type<PlayVoice> TYPE = payloadId("play_voice");
        static final StreamCodec<RegistryFriendlyByteBuf, PlayVoice> CODEC =
                VoiceInfo.STREAM.<RegistryFriendlyByteBuf>cast().map(PlayVoice::new, PlayVoice::voice);

        @Override
        public Type<PlayVoice> type() {
            return TYPE;
        }
    }

    public static boolean playVoice(ServerPlayer player, VoiceInfo voice) {
        if (!player.connection.hasChannel(PlayVoice.TYPE)) return false;
        PacketDistributor.sendToPlayer(player, new PlayVoice(voice));
        return true;
    }

    public record ShowWelcome() implements CustomPacketPayload {
        static final Type<ShowWelcome> TYPE = payloadId("welcome");
        static final StreamCodec<RegistryFriendlyByteBuf, ShowWelcome> CODEC = StreamCodec.unit(new ShowWelcome());

        @Override
        public Type<ShowWelcome> type() {
            return TYPE;
        }
    }

    public static boolean welcome(ServerPlayer player) {
        if (!player.connection.hasChannel(ShowWelcome.TYPE)) return false;
        PacketDistributor.sendToPlayer(player, new ShowWelcome());
        return true;
    }

    private Network() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadId(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, path));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        // The lambdas keep client classes from loading on a server.
        registrar.playToClient(OpenContracts.TYPE, OpenContracts.CODEC,
                (payload, context) -> ClientScreens.contracts(payload.contracts()));
        registrar.playToClient(ComputerState.TYPE, ComputerState.CODEC,
                (payload, context) -> ClientScreens.computer(payload));
        registrar.playToServer(ComputerAction.TYPE, ComputerAction.CODEC,
                (payload, context) -> payload.handle((ServerPlayer) context.player()));
        registrar.playToClient(ShowWelcome.TYPE, ShowWelcome.CODEC,
                (payload, context) -> ClientScreens.welcome());
        registrar.playToClient(PlayVoice.TYPE, PlayVoice.CODEC,
                (payload, context) -> ClientScreens.voice(payload.voice()));
        registrar.playToClient(Toast.TYPE, Toast.CODEC, (payload, context) -> ClientScreens.toast(payload));
    }

    /** Returns false when this player's client can't show it (no mod, or a test player). */
    public static boolean openContracts(ServerPlayer player, List<Job> jobs) {
        if (!player.connection.hasChannel(OpenContracts.TYPE)) return false;
        TeamProgress team = Teams.partyOf(player)
                .map(t -> ProgressData.get(player.getServer()).teams().get(t.getId())).orElse(null);
        PacketDistributor.sendToPlayer(player, new OpenContracts(jobs.stream().map(j -> view(j, team, 0)).toList()));
        return true;
    }

    public static void toast(MinecraftServer server, UUID teamId, String title, Job job) {
        boolean completed = title.equals("Contract completed");
        send(server, teamId, new Toast(title, job.title(), job.trader().skin(), job.trader().hideBody(),
                completed ? VoiceInfo.completion(job) : VoiceInfo.NONE));
    }

    public static void toast(MinecraftServer server, UUID teamId, String title, String text, String skin, boolean hideBody) {
        send(server, teamId, new Toast(title, text, skin, hideBody, VoiceInfo.NONE));
    }

    private static void send(MinecraftServer server, UUID teamId, Toast toast) {
        Teams.byId(teamId).ifPresent(team -> team.getOnlineMembers().forEach(player -> {
            if (player.connection.hasChannel(Toast.TYPE)) PacketDistributor.sendToPlayer(player, toast);
        }));
    }

    /** What could satisfy a requirement, to show one icon at a time. Fluids are shown as their bucket. */
    private static List<ItemStack> icons(Requirement requirement) {
        List<ItemStack> icons = new ArrayList<>();
        for (Requirement.Option option : requirement.options()) {
            switch (option.kind()) {
                case ITEM -> BuiltInRegistries.ITEM.getOptional(option.id()).ifPresent(i -> icons.add(new ItemStack(i)));
                case ITEM_TAG -> BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, option.id()))
                        .forEach(holder -> icons.add(new ItemStack(holder.value())));
                case FLUID -> BuiltInRegistries.FLUID.getOptional(option.id())
                        .ifPresent(f -> icons.add(new ItemStack(f.getBucket())));
                case FLUID_TAG -> BuiltInRegistries.FLUID.getTagOrEmpty(TagKey.create(Registries.FLUID, option.id()))
                        .forEach(holder -> icons.add(new ItemStack(holder.value().getBucket())));
            }
        }
        return icons.stream().filter(s -> !s.isEmpty()).limit(16).toList();
    }

    /** levelReceived only matters for a contract that isn't active. */
    static ContractView view(Job job, TeamProgress team, int levelReceived) {
        TeamProgress.Active active = team == null ? null : team.active.get(job.id());
        List<Component> wants = new ArrayList<>();
        for (int i = 0; i < job.wants().size(); i++) {
            Requirement req = job.wants().get(i);
            long need = job.needed(i, active == null ? levelReceived : active.levelReceived);
            String amount = (active == null ? "" : active.progress(job)[i] + "/") + need + (req.isFluid() ? " mB" : "");
            wants.add(Component.literal(amount + "  ").append(req.label()));
        }
        List<List<ItemStack>> icons = job.wants().stream().map(Network::icons).toList();
        List<ItemStack> rewards = new ArrayList<>();
        Contract contract = job instanceof Contract c ? c : null;
        if (contract != null) {
            for (ItemSpec spec : contract.rewards()) {
                BuiltInRegistries.ITEM.getOptional(spec.item()).ifPresent(item -> rewards.add(
                        new ItemStack(item, Math.min(spec.amount(), item.getDefaultMaxStackSize()))));
            }
        }
        var trader = job.trader();
        return new ContractView(Component.literal(job.title()), trader.name(), trader.profession(), trader.skin(),
                trader.hideBody(), contract == null ? "" : contract.description(), wants, rewards, job.xp(), job.money(),
                VoiceInfo.of(job), icons);
    }
}
