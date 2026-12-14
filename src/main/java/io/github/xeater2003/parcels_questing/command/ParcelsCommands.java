package io.github.xeater2003.parcels_questing.command;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.ftb.mods.ftbteams.api.Team;
import io.github.xeater2003.parcels_questing.block.ComputerBlockEntity;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.logistics.Drone;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.logistics.MachineBlockEntity;
import io.github.xeater2003.parcels_questing.logistics.StorageItem;
import io.github.xeater2003.parcels_questing.logistics.StationPart;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import io.github.xeater2003.parcels_questing.data.ItemSpec;
import io.github.xeater2003.parcels_questing.data.Job;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.data.Requirement;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.net.Network;
import io.github.xeater2003.parcels_questing.progress.Choices;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Friendship;
import io.github.xeater2003.parcels_questing.progress.Levels;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.BlockHitResult;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /parcels (alias /pq). Player commands, admin commands and the testing commands from plan section 7. */
public final class ParcelsCommands {
    private static final SimpleCommandExceptionType NO_PARTY = error(
            "Not in a team, create or join one with /ftbteams party");

    private ParcelsCommands() {
    }

    private interface TeamAction {
        int run(CommandContext<CommandSourceStack> ctx, Contracts team, Set<String> flags) throws CommandSyntaxException;
    }

    private interface QuestAction {
        int run(CommandContext<CommandSourceStack> ctx, Contracts team, Job job, Set<String> flags) throws CommandSyntaxException;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> root = dispatcher.register(literal("parcels")
                .then(literal("active").executes(c -> active(c, own(c.getSource()))))
                .then(literal("reply").then(quest()
                        .executes(c -> askReply(c))
                        .then(argument("choice", IntegerArgumentType.integer(1, 3)).executes(c -> {
                            Contracts t = own(c.getSource());
                            if (!(job(c) instanceof Contract contract)
                                    || !t.reply(contract, IntegerArgumentType.getInteger(c, "choice") - 1)) {
                                throw error("No answer is wanted for that").create();
                            }
                            return 1;
                        }))))
                .then(literal("show").then(quest().executes(c -> {
                    var player = c.getSource().getPlayer();
                    // A player with the mod gets the contract screen; anyone else gets text.
                    if (player != null && Network.openContracts(player, List.of(job(c)))) return 1;
                    return show(c, job(c));
                })))
                .then(admin("tick")
                        .then(withTeam(literal("mail"), (c, t, f) -> {
                            Mail.handIn(t);
                            return ok(c, "Sent off the outbox of " + t.progress.teamName);
                        }))
                        .then(withTeam(literal("offer"), (c, t, f) -> {
                            boolean email = Mail.byEmail(t.progress);
                            if (!(email ? Emails.offerRandom(t, true) : Mail.offerRandom(t, true))) {
                                throw error("Nothing eligible to offer").create();
                            }
                            return ok(c, "Sent " + t.progress.teamName + " a contract " + (email ? "e-mail" : "envelope"));
                        }))
                        .then(withTeam(literal("daily"), (c, t, f) -> {
                            t.progress.dailyDay = Long.MIN_VALUE;
                            t.daily(Mail.day(c.getSource().getServer()));
                            if (t.progress.dailyDay == Long.MIN_VALUE) {
                                throw error("No daily contract: it is off, or the pool has none for this level").create();
                            }
                            return ok(c, "Gave " + t.progress.teamName + " a new daily contract");
                        }))
                        .then(withTeam(literal("shop"), (c, t, f) -> ok(c,
                                "Delivered " + Shop.deliver(t.progress) + " shop parcels to " + t.progress.teamName))))
                .then(admin("friendship")
                        .then(withTeam(literal("list"), (c, t, f) -> {
                            for (var trader : QuestData.get().traders().values()) {
                                if (trader.friendship().isEmpty()) continue;
                                line(c, trader.name() + " (" + trader.id() + "): " + Friendship.line(t.progress, trader)
                                        + ", " + Friendship.count(t.progress, trader.id()) + " done");
                            }
                            line(c, "Shop discount: " + Friendship.discount(t.progress) + "%");
                            return 1;
                        }))
                        .then(literal("add").then(argument("trader", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(QuestData.get().traders().keySet(), b))
                                .then(withTeam(argument("amount", IntegerArgumentType.integer()), (c, t, f) -> {
                                    String id = StringArgumentType.getString(c, "trader");
                                    if (!QuestData.get().traders().containsKey(id)) throw error("No trader " + id).create();
                                    t.progress.friendBonus.merge(id, IntegerArgumentType.getInteger(c, "amount"), Integer::sum);
                                    t.befriend(id, true);
                                    t.activateChallenges();
                                    t.progress.changed();
                                    return ok(c, "Friendship with " + id + ": " + Friendship.count(t.progress, id));
                                })))))
                .then(admin("rush").then(literal("expire").then(withQuest((c, t, job, f) -> {
                    var rush = Contracts.rushOf(job);
                    var active = t.progress.active.get(job.id());
                    if (rush == null || active == null) throw error("Not an active rush contract").create();
                    active.started = c.getSource().getServer().overworld().getGameTime() - rush.minutes() * 1200L - 1;
                    t.progress.changed();
                    t.expireLate();
                    return ok(c, "The deadline of '" + job.title() + "' has passed");
                }))))
                .then(admin("shop").then(withTeam(literal("unlock-all"), (c, t, f) -> {
                    t.progress.unlockAll = true;
                    t.progress.changed();
                    return ok(c, "Every shop offer is unlocked for " + t.progress.teamName);
                })))
                .then(admin("mail")
                        .then(literal("send")
                                .then(literal("quest").then(withQuest((c, t, job, f) -> {
                                    Emails.contract(t, job);
                                    return ok(c, "E-mailed '" + job.title() + "' to " + t.progress.teamName);
                                })))
                                .then(literal("offer").then(withTeam(offerArgument(), (c, t, f) -> {
                                    Emails.offer(t.server, t.teamId, t.progress, offer(c));
                                    return ok(c, "Sent an offer e-mail to " + t.progress.teamName);
                                })))
                                .then(literal("congratulations").executes(c -> {
                                    Contracts t = own(c.getSource());
                                    Emails.congratulations(t.server, t.teamId, t.progress);
                                    return ok(c, "Sent");
                                }))
                                .then(literal("text").then(argument("text", StringArgumentType.greedyString()).executes(c -> {
                                    Emails.text(own(c.getSource()), StringArgumentType.getString(c, "text"));
                                    return ok(c, "Sent");
                                }))))
                        .then(withTeam(literal("clear"), (c, t, f) -> {
                            t.progress.emails.clear();
                            t.progress.changed();
                            return ok(c, "Cleared the e-mails of " + t.progress.teamName);
                        })))
                .then(admin("charge").executes(ParcelsCommands::charge))
                .then(admin("drone").then(withTeam(literal("finish"), (c, t, f) -> ok(c,
                        "Delivered " + finishDrones(c.getSource().getServer(), t.teamId) + " drones, vans and rockets"))))
                .then(admin("box").then(literal("fill").then(argument("item", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), b))
                        .then(argument("count", IntegerArgumentType.integer(1)).executes(ParcelsCommands::fillBox)))))
                .then(admin("barrel").then(literal("fill").then(argument("fluid", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.FLUID.keySet(), b))
                        .then(argument("mb", IntegerArgumentType.integer(1)).executes(ParcelsCommands::fillBarrel)))))
                .then(admin("letter").then(withQuest((c, t, job, f) -> {
                    if (!(job instanceof Contract contract) || contract.rewardLetter() == null) {
                        throw error("'" + job.title() + "' has no rewardLetter in quests.json").create();
                    }
                    Mail.deliver(t.progress, Mail.letter(contract));
                    return ok(c, "The letter is in the mailbox of " + t.progress.teamName);
                })))
                .then(admin("complete").then(quest().executes(c -> {
                    Contracts team = own(c.getSource());
                    Job job = job(c);
                    if (!team.progress.active.containsKey(job.id())) throw error("'" + job.title() + "' is not active").create();
                    team.complete(job, true);
                    return ok(c, "Completed '" + job.title() + "'");
                })))
                .then(admin("teams").executes(ParcelsCommands::teams))
                .then(admin("members").then(teamArgument().executes(ParcelsCommands::members)))
                .then(admin("remove").then(teamArgument().executes(ParcelsCommands::remove)))
                .then(admin("backup").executes(c -> backup(c, LocalDateTime.now()
                                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))))
                        .then(argument("name", StringArgumentType.word())
                                .executes(c -> backup(c, StringArgumentType.getString(c, "name")))))
                .then(admin("load").then(argument("name", StringArgumentType.word()).executes(ParcelsCommands::load)))
                .then(admin("reload").executes(ParcelsCommands::reload))
                .then(admin("xp")
                        .then(literal("add").then(withTeam(argument("amount", LongArgumentType.longArg()),
                                (c, t, f) -> xp(c, t, Contracts.saturate(t.progress.xp, LongArgumentType.getLong(c, "amount")), f), "--silent")))
                        .then(literal("set").then(withTeam(argument("amount", LongArgumentType.longArg(0)),
                                (c, t, f) -> xp(c, t, LongArgumentType.getLong(c, "amount"), f), "--silent"))))
                .then(admin("level").then(literal("set").then(withTeam(
                        argument("level", IntegerArgumentType.integer(0, Levels.MAX)),
                        (c, t, f) -> xp(c, t, Levels.xpFor(IntegerArgumentType.getInteger(c, "level")), f), "--silent"))))
                .then(admin("balance")
                        .then(literal("add").then(withTeam(argument("amount", LongArgumentType.longArg()),
                                (c, t, f) -> balance(c, t, Contracts.saturate(t.progress.money, LongArgumentType.getLong(c, "amount"))))))
                        .then(literal("set").then(withTeam(argument("amount", LongArgumentType.longArg(0)),
                                (c, t, f) -> balance(c, t, LongArgumentType.getLong(c, "amount"))))))
                .then(admin("endgame")
                        .then(withTeam(literal("on"), (c, t, f) -> {
                            t.setEndgame(true);
                            return ok(c, "Endgame on for " + t.progress.teamName);
                        }))
                        .then(withTeam(literal("off"), (c, t, f) -> {
                            t.setEndgame(false);
                            return ok(c, "Endgame off for " + t.progress.teamName);
                        })))
                .then(admin("welcome").executes(c -> {
                    if (!Network.welcome(c.getSource().getPlayerOrException())) throw error("Your client can't show it").create();
                    return 1;
                }))
                .then(admin("voice").then(literal("play").then(argument("name", StringArgumentType.greedyString())
                        .suggests((c, b) -> {
                            QuestData.get().traders().keySet().forEach(b::suggest);
                            QuestData.get().contracts().values().forEach(q -> b.suggest(q.name()));
                            return b.buildFuture();
                        })
                        .executes(ParcelsCommands::playVoice))))
                .then(admin("quest")
                        .then(literal("give").then(withQuest((c, t, job, f) -> {
                            t.give(job);
                            return ok(c, "'" + job.title() + "' is now active for " + t.progress.teamName);
                        })))
                        .then(literal("offer").then(withQuest((c, t, job, f) -> {
                            boolean email = Mail.byEmail(t.progress);
                            if (email) Emails.contract(t, job);
                            else Mail.sendOffer(t.progress, job);
                            return ok(c, "'" + job.title() + "' sent to " + t.progress.teamName
                                    + (email ? " by e-mail" : "'s mailbox"));
                        })))
                        .then(literal("complete").then(withQuest((c, t, job, f) -> {
                            if (t.progress.completed.containsKey(job.id())) {
                                throw error("'" + job.title() + "' is already completed (use quest reset first)").create();
                            }
                            t.complete(job, !f.contains("--no-rewards"));
                            return ok(c, "Completed '" + job.title() + "' for " + t.progress.teamName
                                    + (f.contains("--no-rewards") ? " (no payment)" : "") + summary(t));
                        }, "--no-rewards")))
                        .then(literal("fill").then(quest()
                                .executes(c -> fill(c, own(c.getSource()), 100))
                                .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                        .executes(c -> fill(c, own(c.getSource()), IntegerArgumentType.getInteger(c, "percent")))
                                        .then(teamArgument().executes(c -> fill(c, team(c), IntegerArgumentType.getInteger(c, "percent")))))
                                .then(teamArgument().executes(c -> fill(c, team(c), 100)))))
                        .then(withTeam(literal("complete-all"), (c, t, f) -> completeMany(c, t,
                                QuestData.get().inOrder(), 0)))
                        .then(literal("complete-level").then(withTeam(argument("level", IntegerArgumentType.integer(0, Levels.MAX)),
                                (c, t, f) -> completeLevel(c, t, IntegerArgumentType.getInteger(c, "level")))))
                        .then(literal("complete-until").then(withQuest(ParcelsCommands::completeUntil, "--include")))
                        .then(literal("reset").then(withQuest((c, t, job, f) -> {
                            t.reset(job);
                            return ok(c, "Reset '" + job.title() + "' for " + t.progress.teamName);
                        })))
                        .then(withTeam(literal("reset-all"), (c, t, f) -> {
                            t.resetAll();
                            return ok(c, "Wiped all progress of " + t.progress.teamName);
                        }))
                        .then(literal("info").then(withQuest((c, t, job, f) -> info(c, t, job))))
                        .then(withTeam(literal("eligible"), (c, t, f) -> eligible(c, t)))
                        .then(literal("tree").then(quest().executes(c -> tree(c, job(c)))))));
        dispatcher.register(literal("pq").redirect(root));
    }

    // --- command building ---

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return literal(name).requires(s -> s.hasPermission(2));
    }

    /** Adds "[team] [--flag]" behind a node. The team defaults to the player's own. */
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withTeam(T node, TeamAction action, String... flags) {
        node.executes(c -> action.run(c, own(c.getSource()), Set.of()));
        var team = teamArgument().executes(c -> action.run(c, team(c), Set.of()));
        for (String flag : flags) {
            node.then(literal(flag).executes(c -> action.run(c, own(c.getSource()), Set.of(flag))));
            team.then(literal(flag).executes(c -> action.run(c, team(c), Set.of(flag))));
        }
        node.then(team);
        return node;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> withQuest(QuestAction action, String... flags) {
        return withTeam(quest(), (c, t, f) -> action.run(c, t, job(c), f), flags);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> quest() {
        SuggestionProvider<CommandSourceStack> suggestions = (c, builder) -> {
            String typed = builder.getRemaining().replace("\"", "").toLowerCase(Locale.ROOT);
            for (Contract contract : QuestData.get().contracts().values()) {
                if (contract.name().toLowerCase(Locale.ROOT).contains(typed)
                        || contract.id().toString().startsWith(typed)) {
                    builder.suggest(quote(contract.name()));
                }
            }
            return builder.buildFuture();
        };
        return argument("quest", StringArgumentType.string()).suggests(suggestions);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> teamArgument() {
        return argument("team", StringArgumentType.string()).suggests((c, builder) -> {
            String typed = builder.getRemaining().replace("\"", "").toLowerCase(Locale.ROOT);
            for (String name : knownTeams(c.getSource().getServer()).values()) {
                if (name.toLowerCase(Locale.ROOT).contains(typed)) builder.suggest(quote(name));
            }
            return builder.buildFuture();
        });
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> offerArgument() {
        return argument("offer", ResourceLocationArgument.id()).suggests((c, builder) -> {
            QuestData.get().offers().forEach(o -> builder.suggest(o.item().item().toString()));
            return builder.buildFuture();
        });
    }

    // --- logistics testing ---

    /** Fills the energy of whatever the player is looking at. */
    private static int charge(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var player = c.getSource().getPlayerOrException();
        var block = (BlockHitResult) player.pick(8, 0, false);
        var state = player.level().getBlockState(block.getBlockPos());
        var target = state.getBlock() instanceof StationPart
                ? StationPart.station(block.getBlockPos(), state) : block.getBlockPos();
        if (player.level().getBlockEntity(target) instanceof ComputerBlockEntity computer) {
            computer.fill();
        } else if (player.level().getBlockEntity(target) instanceof MachineBlockEntity machine) {
            machine.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);
        } else {
            throw error("Look at a computer or machine").create();
        }
        return ok(c, "Charged");
    }

    public static int finishDrones(MinecraftServer server, UUID team) {
        int finished = 0;
        for (var level : server.getAllLevels()) {
            List<Drone> vehicles = new ArrayList<>();
            vehicles.addAll(level.getEntities(Logistics.DRONE.get(), d -> d.state() == Drone.State.UP));
            vehicles.addAll(level.getEntities(Logistics.VAN.get(), d -> d.state() == Drone.State.UP));
            vehicles.addAll(level.getEntities(Logistics.ROCKET.get(), d -> d.state() == Drone.State.UP));
            for (Drone drone : vehicles) {
                if (level.getBlockEntity(drone.pad()) instanceof MachineBlockEntity pad && team.equals(pad.team())) {
                    drone.deliver(pad);
                    // Skip most of the way home too.
                    drone.hurryHome();
                    finished++;
                }
            }
        }
        return finished;
    }

    private static StorageItem held(CommandContext<CommandSourceStack> c, boolean barrel) throws CommandSyntaxException {
        ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
        if (stack.getItem() instanceof StorageItem storage && storage.isBarrel() == barrel) return storage;
        throw error("Hold a " + (barrel ? "barrel" : "cardboard box")).create();
    }

    private static int fillBox(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        StorageItem box = held(c, false);
        var id = ResourceLocationArgument.getId(c, "item");
        var item = BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> error("No item '" + id + "'").create());
        int count = IntegerArgumentType.getInteger(c, "count");
        List<ItemStack> contents = new ArrayList<>();
        for (int i = 0; i < Logistics.BOX_STACKS[box.tier - 1] && count > 0; i++) {
            ItemStack stack = new ItemStack(item, Math.min(count, item.getDefaultMaxStackSize()));
            contents.add(stack);
            count -= stack.getCount();
        }
        PackageItem.setContents(c.getSource().getPlayerOrException().getMainHandItem(), contents);
        return ok(c, count > 0 ? "Filled; " + count + " didn't fit" : "Filled");
    }

    private static int fillBarrel(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        StorageItem barrel = held(c, true);
        var id = ResourceLocationArgument.getId(c, "fluid");
        var fluid = BuiltInRegistries.FLUID.getOptional(id).orElseThrow(() -> error("No fluid '" + id + "'").create());
        int amount = Math.min(IntegerArgumentType.getInteger(c, "mb"), Logistics.BARREL_MB[barrel.tier - 1]);
        c.getSource().getPlayerOrException().getMainHandItem().set(Logistics.FLUID_CONTENT.get(),
                SimpleFluidContent.copyOf(new FluidStack(fluid, amount)));
        return ok(c, "Filled with " + amount + " mB");
    }

    /** A contract's line, or a trader's greeting. */
    private static int playVoice(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "name").replace("\"", "");
        List<Job> jobs = QuestData.get().find(name);
        var trader = QuestData.get().traders().get(name);
        VoiceInfo voice;
        if (!jobs.isEmpty()) {
            voice = VoiceInfo.of(jobs.getFirst());
        } else if (trader != null) {
            String line = trader.voice() == null ? "" : VoiceInfo.path(trader.voice().json(), "greeting");
            voice = new VoiceInfo(line, List.of(), 1, 1);
        } else {
            throw error("No contract or trader '" + name + "'").create();
        }
        if (!voice.present()) throw error("'" + name + "' has no voice line").create();
        Network.playVoice(c.getSource().getPlayerOrException(), voice);
        voice.cues().forEach(cue -> line(c, cue.at() + "s  " + cue.text()));
        return ok(c, "Playing voices/" + voice.line() + ".ogg");
    }

    // --- argument lookup ---

    /** An offer by ID or by item ID. */
    private static Offer offer(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(c, "offer");
        // A bare offer UUID also parses, as a path in the default namespace.
        String text = id.toString();
        return QuestData.get().offers().stream()
                .filter(o -> o.id().toString().equals(id.getPath()) || o.item().item().toString().equals(text))
                .findFirst().orElseThrow(() -> error("No offer '" + text + "'").create());
    }

    private static Job job(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String text = StringArgumentType.getString(c, "quest");
        List<Job> found = QuestData.get().find(text);
        if (found.isEmpty()) throw error("No contract '" + text + "'").create();
        if (found.size() > 1) {
            throw error("Several contracts are called '" + text + "', use an ID: "
                    + String.join(", ", found.stream().map(j -> j.id().toString()).toList())).create();
        }
        return found.getFirst();
    }

    /** Party teams plus teams that only exist in saved data, ID to name. */
    private static Map<UUID, String> knownTeams(MinecraftServer server) {
        Map<UUID, String> teams = new LinkedHashMap<>();
        for (Team team : Teams.parties()) teams.put(team.getId(), team.getShortName());
        ProgressData.get(server).teams().forEach((id, p) -> teams.putIfAbsent(id, p.teamName));
        return teams;
    }

    private static Contracts own(CommandSourceStack source) throws CommandSyntaxException {
        if (source.getPlayer() == null) throw error("Name a team: this is not being run by a player").create();
        Team team = Teams.partyOf(source.getPlayer()).orElseThrow(NO_PARTY::create);
        return Contracts.of(source.getServer(), team);
    }

    private static UUID teamId(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String text = StringArgumentType.getString(c, "team");
        Map<UUID, String> teams = knownTeams(c.getSource().getServer());
        List<UUID> found = teams.entrySet().stream().filter(e -> e.getKey().toString().equalsIgnoreCase(text)
                || e.getValue().equalsIgnoreCase(text)).map(Map.Entry::getKey).toList();
        // FTB short names end in "#1a2b3c4d"; allow leaving that off when it stays unambiguous.
        if (found.isEmpty()) {
            found = teams.entrySet().stream()
                    .filter(e -> e.getValue().split("#")[0].equalsIgnoreCase(text)).map(Map.Entry::getKey).toList();
        }
        if (found.size() != 1) {
            throw error(found.isEmpty() ? "No team '" + text + "' with progress found"
                    : "Several teams match '" + text + "', use the full name").create();
        }
        return found.getFirst();
    }

    private static Contracts team(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        UUID id = teamId(c);
        var party = Teams.byId(id).filter(Team::isPartyTeam);
        return party.isPresent() ? Contracts.of(server, party.get()) : Contracts.of(server, id);
    }

    // --- output ---

    private static SimpleCommandExceptionType error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message));
    }

    private static int ok(CommandContext<CommandSourceStack> c, String message) {
        c.getSource().sendSuccess(() -> Component.literal(message), true);
        return 1;
    }

    private static void line(CommandContext<CommandSourceStack> c, Component text) {
        c.getSource().sendSuccess(() -> text, false);
    }

    private static void line(CommandContext<CommandSourceStack> c, String text) {
        line(c, Component.literal(text));
    }

    private static MutableComponent link(Job job) {
        return Component.literal(job.title()).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/parcels show " + job.id())));
    }

    private static String summary(Contracts t) {
        return " — level " + t.progress.level() + ", " + t.progress.xp + " XP, $" + t.progress.money;
    }

    // --- commands ---

    private static int xp(CommandContext<CommandSourceStack> c, Contracts t, long xp, Set<String> flags) {
        t.setXp(xp, flags.contains("--silent"));
        return ok(c, t.progress.teamName + summary(t));
    }

    private static int balance(CommandContext<CommandSourceStack> c, Contracts t, long money) {
        t.setMoney(money);
        return ok(c, t.progress.teamName + " balance is now $" + t.progress.money);
    }

    private static int fill(CommandContext<CommandSourceStack> c, Contracts t, int percent) throws CommandSyntaxException {
        Job job = job(c);
        boolean wasActive = t.progress.active.containsKey(job.id());
        if (!wasActive) t.give(job);
        t.fill(job, percent);
        return ok(c, "Filled '" + job.title() + "' to " + percent + "%" + (wasActive ? "" : " (made it active first)"));
    }

    private static int completeLevel(CommandContext<CommandSourceStack> c, Contracts t, int level) {
        Set<Contract> batch = new LinkedHashSet<>();
        for (Contract contract : QuestData.get().inOrder()) {
            if (contract.minLevel() > level) continue;
            batch.addAll(QuestData.get().dependencies(contract));
            batch.add(contract);
        }
        return completeMany(c, t, List.copyOf(batch), level);
    }

    private static int completeUntil(CommandContext<CommandSourceStack> c, Contracts t, Job job, Set<String> flags)
            throws CommandSyntaxException {
        if (!(job instanceof Contract target)) throw error("Endgame contracts have no dependencies").create();
        if (t.progress.completed.containsKey(target.id())) {
            throw error("'" + target.title() + "' is already completed (use quest reset first)").create();
        }
        completeMany(c, t, QuestData.get().dependencies(target), target.minLevel());
        if (flags.contains("--include")) {
            t.give(target);
            return ok(c, "'" + target.title() + "' is now active");
        }
        List<String> blockers = t.blockers(target);
        return ok(c, "'" + target.title() + "' is " + (blockers.isEmpty() ? "now eligible" : String.join(", ", blockers)));
    }

    private static int completeMany(CommandContext<CommandSourceStack> c, Contracts t, List<Contract> contracts, int level) {
        List<Contract> open = contracts.stream().filter(q -> !t.progress.completed.containsKey(q.id())).toList();
        t.completeAll(open, level);
        return ok(c, "Completed " + open.size() + " contracts (no parcels) for " + t.progress.teamName + summary(t));
    }

    /** The reply screen, or the choices as clickable text. */
    private static int askReply(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Contracts t = own(c.getSource());
        if (!(job(c) instanceof Contract contract) || !Choices.waiting(t.progress, contract)) {
            throw error("No answer is wanted for that").create();
        }
        var player = c.getSource().getPlayer();
        if (player != null && Network.openReply(player, contract)) return 1;
        if (!contract.question().isBlank()) line(c, contract.question());
        for (int i = 0; i < contract.choices().size(); i++) {
            String command = "/parcels reply " + contract.id() + " " + (i + 1);
            line(c, Component.literal("[" + contract.choices().get(i).text() + "]").withStyle(s -> s
                    .withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))));
        }
        return 1;
    }

    private static int active(CommandContext<CommandSourceStack> c, Contracts t) {
        if (t.progress.active.isEmpty()) {
            line(c, "No active contracts");
            return 0;
        }
        line(c, "Active contracts (click to view):");
        t.progress.active.forEach((id, a) -> {
            Job job = QuestData.get().job(id);
            if (job == null) {
                line(c, "- " + id + " (no longer in the quest files)");
                return;
            }
            line(c, Component.literal("- ").append(link(job)).append(Component.literal(" " + id).withStyle(s -> s
                    .withColor(ChatFormatting.GRAY)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, id.toString())))));
        });
        return t.progress.active.size();
    }

    private static int show(CommandContext<CommandSourceStack> c, Job job) {
        CommandSourceStack source = c.getSource();
        TeamProgress.Active active = null;
        if (source.getPlayer() != null && Teams.partyOf(source.getPlayer()).isPresent()) {
            var progress = ProgressData.get(source.getServer()).teams()
                    .get(Teams.partyOf(source.getPlayer()).get().getId());
            if (progress != null) active = progress.active.get(job.id());
        }
        line(c, Component.literal(job.title()).withStyle(ChatFormatting.GOLD));
        var trader = job.trader();
        line(c, "From " + trader.name() + (trader.profession().isBlank() ? "" : ", " + trader.profession()));
        if (!job.description().isEmpty()) line(c, job.description());
        var rush = Contracts.rushOf(job);
        if (rush != null) {
            line(c, "Rush: " + rush.minutes() + " min, bonus " + rush.bonusXp() + " XP and $" + rush.bonusMoney()
                    + (rush.cancel() ? ", cancelled when late" : ""));
        }
        for (int i = 0; i < job.wants().size(); i++) {
            Requirement req = job.wants().get(i);
            line(c, "- " + (active == null
                    ? req.label() + " x" + job.needed(i, 0) + (req.isFluid() ? " mB" : "")
                    : req.describe(active.progress(job)[i], job.needed(i, active.levelReceived))));
        }
        line(c, "Pays " + job.xp() + " XP and $" + job.money());
        if (job instanceof Contract contract && !contract.rewards().isEmpty()) {
            line(c, "Rewards: " + String.join(", ", contract.rewards().stream()
                    .map((ItemSpec r) -> r.amount() + "x " + r.item()).toList()));
        }
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c, Contracts t, Job job) {
        show(c, job);
        String state;
        TeamProgress.Active active = t.progress.active.get(job.id());
        if (active != null) {
            List<String> parts = new ArrayList<>();
            for (int i = 0; i < job.wants().size(); i++) {
                parts.add(job.wants().get(i).describe(active.progress(job)[i], job.needed(i, active.levelReceived)));
            }
            state = "active — " + String.join("; ", parts);
        } else if (t.progress.completed.containsKey(job.id())) {
            state = "completed";
        } else if (Emails.offered(t.progress, job.id()) || Mail.hasEnvelope(t.progress, job.id())) {
            state = "offered";
        } else if (job instanceof Contract contract) {
            List<String> blockers = t.blockers(contract);
            state = blockers.isEmpty() ? "eligible" : "locked: " + String.join(", ", blockers);
        } else {
            state = "endgame contract, not active";
        }
        line(c, "For " + t.progress.teamName + ": " + state);
        return 1;
    }

    private static int eligible(CommandContext<CommandSourceStack> c, Contracts t) {
        List<Contract> list = t.eligible();
        line(c, t.progress.teamName + summary(t) + ": " + list.size() + " eligible");
        for (Contract contract : list) {
            line(c, Component.literal("- ").append(link(contract)).append(" (level " + contract.minLevel() + ")"));
        }
        if (t.progress.endgame) line(c, "Endgame: random contracts from " + QuestData.get().endgame().size());
        return list.size();
    }

    private static int tree(CommandContext<CommandSourceStack> c, Job job) throws CommandSyntaxException {
        if (!(job instanceof Contract contract)) throw error("Endgame contracts have no dependencies").create();
        QuestData data = QuestData.get();
        line(c, Component.literal(contract.title() + " (level " + contract.minLevel() + ")").withStyle(ChatFormatting.GOLD));
        line(c, "Needs, in order:");
        List<Contract> needs = data.dependencies(contract);
        needs.forEach(d -> line(c, Component.literal("- ").append(link(d)).append(" (level " + d.minLevel() + ")")));
        if (needs.isEmpty()) line(c, "- nothing");
        line(c, "Unlocks:");
        Set<UUID> seen = new LinkedHashSet<>();
        unlocks(c, data, contract.id(), 0, seen);
        if (seen.isEmpty()) line(c, "- nothing");
        return 1;
    }

    private static void unlocks(CommandContext<CommandSourceStack> c, QuestData data, UUID id, int depth, Set<UUID> seen) {
        for (Contract next : data.dependents(id)) {
            if (!seen.add(next.id())) continue;
            line(c, Component.literal("  ".repeat(depth) + "- ").append(link(next)).append(" (level " + next.minLevel() + ")"));
            unlocks(c, data, next.id(), depth + 1, seen);
        }
    }

    private static int teams(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        Map<UUID, String> teams = knownTeams(server);
        if (teams.isEmpty()) line(c, "No teams yet, create one with /ftbteams party create <name>");
        teams.forEach((id, name) -> {
            TeamProgress p = ProgressData.get(server).teams().get(id);
            if (p == null) {
                line(c, "- " + name + ": no progress yet");
                return;
            }
            line(c, "- " + name + ": level " + p.level() + ", " + p.xp + " XP, $" + p.money + ", "
                    + p.active.size() + " active, " + p.completed.size() + "/" + QuestData.get().contracts().size()
                    + " completed" + (p.endgame ? ", endgame" : "")
                    + (Teams.byId(id).isPresent() ? "" : " (disbanded)"));
        });
        return teams.size();
    }

    private static int members(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        Team team = Teams.byId(teamId(c)).orElseThrow(() -> error("That team no longer exists in FTB Teams").create());
        List<String> names = team.getMembers().stream().map(id -> server.getProfileCache() == null ? id.toString()
                : server.getProfileCache().get(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString())).toList();
        line(c, team.getShortName() + ": " + String.join(", ", names));
        return names.size();
    }

    private static int remove(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ProgressData data = ProgressData.get(c.getSource().getServer());
        TeamProgress removed = data.teams().remove(teamId(c));
        if (removed == null) throw error("That team has no progress").create();
        data.setDirty();
        return ok(c, "Removed the progress of " + removed.teamName + " (the FTB team is unchanged)");
    }

    private static int backup(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        try {
            ProgressData.get(server).backup(server, name);
        } catch (IOException | IllegalArgumentException e) {
            throw error("Backup failed: " + e.getMessage()).create();
        }
        return ok(c, "Saved all progress as '" + name + "'");
    }

    private static int load(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        String name = StringArgumentType.getString(c, "name");
        try {
            ProgressData.get(server).restore(server, name);
        } catch (IOException | IllegalArgumentException e) {
            throw error("Load failed: " + e.getMessage()).create();
        }
        return ok(c, "Restored all progress from '" + name + "'");
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        QuestData data = DataLoader.load(c.getSource().getServer());
        data.warnings().stream().limit(20).forEach(w -> line(c, Component.literal(w).withStyle(ChatFormatting.YELLOW)));
        return ok(c, "Loaded " + data.contracts().size() + " contracts, " + data.traders().size() + " traders, "
                + data.endgame().size() + " endgame contracts, " + data.offers().size() + " offers; "
                + data.warnings().size() + " warnings" + (data.warnings().size() > 20 ? " (see the log)" : ""));
    }
}
