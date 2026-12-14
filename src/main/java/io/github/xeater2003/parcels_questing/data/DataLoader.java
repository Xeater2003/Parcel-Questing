package io.github.xeater2003.parcels_questing.data;

import net.minecraft.world.item.ItemStack;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

/** Reads the four JSON files. Problems become warnings; a bad entry is skipped, never fatal. */
public class DataLoader {
    private final HolderLookup.Provider registries;
    private final List<String> warnings = new ArrayList<>();
    /** Missing-mod namespace to the names of things that use it, so one absent mod is one warning. */
    private final Map<String, Set<String>> missingMods = new TreeMap<>();

    private DataLoader(HolderLookup.Provider registries) {
        this.registries = registries;
    }

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(ParcelsQuesting.MOD_ID);
    }

    public record LocalOffer(ItemStack item, long price, int level) {
    }

    /** The shop offers as this machine's config has them, for JEI. Offers of missing mods are left out. */
    public static List<LocalOffer> localOffers() {
        List<LocalOffer> offers = new ArrayList<>();
        DataLoader loader = new DataLoader(null);
        loader.read("offers.json", "offers", json -> BuiltInRegistries.ITEM
                .getOptional(ResourceLocation.parse(json.get("item").getAsString()))
                .ifPresent(item -> offers.add(new LocalOffer(new ItemStack(item, (int) number(json, "amount", 1)),
                        number(json, "price", 0), (int) number(json, "levelRequirement", 0)))));
        return offers;
    }

    public static QuestData load(MinecraftServer server) {
        DataLoader loader = new DataLoader(server.registryAccess());
        Map<String, Trader> traders = new LinkedHashMap<>();
        loader.read("traders.json", "traders", json -> {
            String id = string(json, "id", null);
            if (id == null) throw new IllegalArgumentException("missing \"id\"");
            Trader trader = new Trader(id, string(json, "name", id), string(json, "profession", ""),
                    string(json, "skin", ""), bool(json, "hideBody", false), voice(json),
                    loader.friendship(json, "trader '" + id + "'"));
            if (traders.put(id, trader) != null) loader.warnings.add("traders.json: trader '" + id + "' is defined twice");
        });

        Set<UUID> ids = new HashSet<>();
        Map<UUID, Contract> contracts = new LinkedHashMap<>();
        loader.read("quests.json", "contracts", json -> {
            UUID id = uuid(json, ids);
            String name = string(json, "name", id.toString());
            String where = "contract '" + name + "'";
            List<UUID> requires = new ArrayList<>();
            for (JsonElement e : array(json, "requires")) requires.add(UUID.fromString(e.getAsString()));
            contracts.put(id, new Contract(id, name, string(json, "description", ""),
                    loader.trader(json, traders, where), (int) number(json, "minLevel", 0), requires,
                    bool(json, "challenge", false), number(json, "xp", 0), number(json, "money", 0),
                    loader.requirements(json, where), loader.items(json, "rewards", where),
                    string(json, "rewardLetter", null), voice(json), rush(json), friendNeed(json),
                    string(json, "question", ""), choices(json)));
        });

        Map<UUID, EndgameContract> endgame = new LinkedHashMap<>();
        loader.read("endgame.json", "contracts", json -> {
            UUID id = uuid(json, ids);
            String where = "endgame contract " + id;
            List<Requirement> wants = loader.requirements(json, where);
            if (wants.isEmpty()) throw new IllegalArgumentException("wants nothing");
            endgame.put(id, new EndgameContract(id, loader.trader(json, traders, where),
                    number(json, "xp", 0), number(json, "money", 0), wants, (int) number(json, "base", 0),
                    (int) Math.max(1, number(json, "offset", 1)),
                    json.has("multiplier") ? json.get("multiplier").getAsDouble() : 1.0));
        });

        List<Offer> offers = new ArrayList<>();
        loader.read("offers.json", "offers", json -> {
            UUID id = uuid(json, ids);
            ItemSpec item = loader.item(json, "offer " + id);
            offers.add(new Offer(id, item, number(json, "price", 0), (int) number(json, "levelRequirement", 0),
                    bool(json, "forEveryMember", false)));
        });

        Map<UUID, DailyContract> daily = new LinkedHashMap<>();
        if (Files.exists(folder().resolve("daily.json"))) {
            loader.read("daily.json", "contracts", json -> {
                UUID id = uuid(json, ids);
                String name = string(json, "name", "Daily order");
                String where = "daily contract '" + name + "'";
                List<Requirement> wants = loader.requirements(json, where);
                if (wants.isEmpty()) throw new IllegalArgumentException("wants nothing");
                daily.put(id, new DailyContract(id, name, string(json, "description", ""),
                        loader.trader(json, traders, where), (int) number(json, "minLevel", 0),
                        number(json, "xp", 0), number(json, "money", 0), wants));
            });
        }
        Features features = loader.features();

        loader.checkDependencies(contracts);
        if (features.friendship()) loader.checkFriendships(contracts, traders);
        for (Contract c : contracts.values()) {
            for (Choice choice : c.choices()) {
                for (UUID unlocked : choice.unlocks()) {
                    if (!contracts.containsKey(unlocked) || unlocked.equals(c.id())) {
                        loader.warnings.add("contract '" + c.name() + "': reply '" + choice.text()
                                + "' unlocks a contract that doesn't exist");
                    }
                }
            }
        }
        contracts.values().forEach(c -> loader.checkVoice(c, "contract '" + c.name() + "'"));
        loader.missingMods.forEach((mod, users) -> loader.warnings.add("Mod '" + mod + "' is not installed; "
                + users.size() + " entries use its content, e.g. " + users.iterator().next()));

        QuestData data = new QuestData(Collections.unmodifiableMap(traders), Collections.unmodifiableMap(contracts),
                Collections.unmodifiableMap(endgame), List.copyOf(offers),
                Collections.unmodifiableMap(daily), features, List.copyOf(loader.warnings));
        QuestData.set(data);
        data.warnings().forEach(w -> ParcelsQuesting.LOGGER.warn("[quest data] {}", w));
        ParcelsQuesting.LOGGER.info("Loaded {} contracts, {} traders, {} endgame contracts, {} offers ({} warnings)",
                contracts.size(), traders.size(), endgame.size(), offers.size(), data.warnings().size());
        return data;
    }

    private void read(String file, String listKey, Consumer<JsonObject> entry) {
        Path path = folder().resolve(file);
        if (!Files.exists(path)) {
            warnings.add(file + " not found in " + folder());
            return;
        }
        JsonArray list;
        try (Reader reader = Files.newBufferedReader(path)) {
            list = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray(listKey);
            if (list == null) throw new IllegalStateException("no \"" + listKey + "\" list");
        } catch (IOException | RuntimeException e) {
            warnings.add(file + " could not be read: " + e.getMessage());
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            try {
                entry.accept(list.get(i).getAsJsonObject());
            } catch (RuntimeException e) {
                String name = list.get(i).isJsonObject() && list.get(i).getAsJsonObject().has("name")
                        ? " (" + list.get(i).getAsJsonObject().get("name") + ")" : "";
                warnings.add(file + " entry " + (i + 1) + name + " skipped: " + e.getMessage());
            }
        }
    }

    private Features features() {
        Path path = folder().resolve("features.json");
        if (!Files.exists(path)) return Features.ALL;
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            return new Features(bool(json, "rush", true), bool(json, "daily", true), bool(json, "friendship", true),
                    (int) Math.clamp(number(json, "maxDiscount", 50), 0, 100), bool(json, "choices", true));
        } catch (IOException | RuntimeException e) {
            warnings.add("features.json could not be read: " + e.getMessage());
            return Features.ALL;
        }
    }

    private List<FriendTier> friendship(JsonObject json, String where) {
        List<FriendTier> tiers = new ArrayList<>();
        for (JsonElement e : array(json, "friendship")) {
            JsonObject tier = e.getAsJsonObject();
            tiers.add(new FriendTier((int) Math.max(1, number(tier, "at", 1)), string(tier, "name", ""),
                    (int) Math.clamp(number(tier, "discount", 0), 0, 100), number(tier, "money", 0),
                    items(tier, "gift", where), string(tier, "letter", null)));
        }
        tiers.sort(Comparator.comparingInt(FriendTier::at));
        return List.copyOf(tiers);
    }

    private static FriendNeed friendNeed(JsonObject json) {
        if (!json.has("requiresFriendship")) return null;
        JsonObject need = json.getAsJsonObject("requiresFriendship");
        return new FriendNeed(need.get("trader").getAsString(), (int) Math.max(1, number(need, "tier", 1)));
    }

    /** Warns about friendship contracts nobody could ever unlock. */
    private void checkFriendships(Map<UUID, Contract> contracts, Map<String, Trader> traders) {
        for (Contract c : contracts.values()) {
            FriendNeed need = c.friend();
            if (need == null) continue;
            Trader trader = traders.get(need.trader());
            String where = "contract '" + c.name() + "'";
            if (trader == null || trader.friendship().size() < need.tier()) {
                warnings.add(where + ": trader '" + need.trader() + "' has no friendship tier " + need.tier());
                continue;
            }
            int at = trader.friendship().get(need.tier() - 1).at();
            long open = contracts.values().stream().filter(o -> o.trader().id().equals(need.trader())
                    && (o.friend() == null || !o.friend().trader().equals(need.trader()) || o.friend().tier() < need.tier())).count();
            if (open < at) {
                warnings.add(where + ": needs " + at + " contracts for " + trader.name() + " but only " + open
                        + " can be done before it");
            }
        }
    }

    private static List<Choice> choices(JsonObject json) {
        List<Choice> choices = new ArrayList<>();
        for (JsonElement e : array(json, "choices")) {
            JsonObject choice = e.getAsJsonObject();
            String text = string(choice, "text", "");
            if (text.isBlank() || choices.size() == 3) continue;
            List<UUID> unlocks = new ArrayList<>();
            for (JsonElement id : array(choice, "unlocks")) unlocks.add(UUID.fromString(id.getAsString()));
            choices.add(new Choice(text, List.copyOf(unlocks), string(choice, "reply", ""),
                    VoiceInfo.path(choice, "voice")));
        }
        return List.copyOf(choices);
    }

    private static Rush rush(JsonObject json) {
        long minutes = number(json, "deadline", 0);
        if (minutes <= 0) return null;
        JsonObject bonus = json.has("rushBonus") ? json.getAsJsonObject("rushBonus") : new JsonObject();
        return new Rush((int) Math.min(minutes, 100_000), number(bonus, "xp", 0), number(bonus, "money", 0),
                string(json, "onLate", "drop").equals("cancel"));
    }

    private Trader trader(JsonObject json, Map<String, Trader> traders, String where) {
        Trader base = Trader.UNKNOWN;
        String id = string(json, "trader", null);
        if (id != null) {
            base = traders.getOrDefault(id, Trader.UNKNOWN);
            if (base == Trader.UNKNOWN) warnings.add(where + ": unknown trader '" + id + "'");
        }
        return new Trader(base.id(), string(json, "traderName", base.name()),
                string(json, "profession", base.profession()), string(json, "skin", base.skin()),
                bool(json, "hideBody", base.hideBody()), base.voice(), base.friendship());
    }

    private List<Requirement> requirements(JsonObject json, String where) {
        List<Requirement> wants = new ArrayList<>();
        for (JsonElement e : array(json, "wants")) {
            JsonObject req = e.getAsJsonObject();
            List<Requirement.Option> options = new ArrayList<>();
            if (req.has("anyOf")) {
                for (JsonElement o : req.getAsJsonArray("anyOf")) options.add(option(o.getAsJsonObject(), where));
            } else {
                options.add(option(req, where));
            }
            if (options.isEmpty()) throw new IllegalArgumentException("empty \"anyOf\"");
            if (options.stream().map(Requirement.Option::isFluid).distinct().count() > 1) {
                throw new IllegalArgumentException("\"anyOf\" mixes items and fluids");
            }
            long amount = number(req, "amount", 1);
            if (amount < 1) throw new IllegalArgumentException("amount must be at least 1");
            wants.add(new Requirement(List.copyOf(options), amount));
        }
        return wants;
    }

    private Requirement.Option option(JsonObject json, String where) {
        for (String key : List.of("item", "tag", "fluid", "fluidTag")) {
            if (!json.has(key)) continue;
            String text = json.get(key).getAsString();
            ResourceLocation id = ResourceLocation.parse(text.startsWith("#") ? text.substring(1) : text);
            Requirement.Kind kind = switch (key) {
                case "item" -> text.startsWith("#") ? Requirement.Kind.ITEM_TAG : Requirement.Kind.ITEM;
                case "tag" -> Requirement.Kind.ITEM_TAG;
                case "fluid" -> text.startsWith("#") ? Requirement.Kind.FLUID_TAG : Requirement.Kind.FLUID;
                default -> Requirement.Kind.FLUID_TAG;
            };
            check(kind, id, where);
            return new Requirement.Option(kind, id, components(json, id, where));
        }
        throw new IllegalArgumentException("a requirement needs \"item\", \"tag\", \"fluid\", \"fluidTag\" or \"anyOf\"");
    }

    private void check(Requirement.Kind kind, ResourceLocation id, String where) {
        boolean known = switch (kind) {
            case ITEM -> BuiltInRegistries.ITEM.containsKey(id);
            case FLUID -> BuiltInRegistries.FLUID.containsKey(id);
            case ITEM_TAG -> BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id)).map(t -> t.size() > 0).orElse(false);
            case FLUID_TAG -> BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID, id)).map(t -> t.size() > 0).orElse(false);
        };
        if (known) return;
        boolean tag = kind == Requirement.Kind.ITEM_TAG || kind == Requirement.Kind.FLUID_TAG;
        if (!installed(id.getNamespace()) && !(tag && id.getNamespace().equals("c"))) {
            missingMods.computeIfAbsent(id.getNamespace(), k -> new TreeSet<>()).add(where);
        } else {
            warnings.add(where + ": unknown or empty " + kind.name().toLowerCase().replace('_', ' ') + " '" + id + "'");
        }
    }

    private static boolean installed(String namespace) {
        return namespace.equals("minecraft") || namespace.equals("c") || ModList.get().isLoaded(namespace);
    }

    private String components(JsonObject json, ResourceLocation id, String where) {
        JsonElement e = json.get("components");
        if (e == null) return null;
        String snbt = e.isJsonPrimitive() ? e.getAsString() : e.toString();
        // Components of absent mods can't be read; that is already reported as a missing mod.
        if (installed(id.getNamespace()) && Requirement.parseComponents(snbt, registries) == null) {
            warnings.add(where + ": components of '" + id + "' could not be read: " + snbt);
        }
        return snbt;
    }

    private ItemSpec item(JsonObject json, String where) {
        ResourceLocation id = ResourceLocation.parse(json.get("item").getAsString());
        check(Requirement.Kind.ITEM, id, where);
        return new ItemSpec(id, (int) number(json, "amount", 1), components(json, id, where));
    }

    private List<ItemSpec> items(JsonObject json, String key, String where) {
        List<ItemSpec> items = new ArrayList<>();
        for (JsonElement e : array(json, key)) {
            if (e.getAsJsonObject().has("item")) items.add(item(e.getAsJsonObject(), where));
        }
        return items;
    }

    private void checkVoice(Job job, String where) {
        try {
            for (VoiceInfo voice : List.of(VoiceInfo.of(job), VoiceInfo.completion(job))) {
                if (voice.present() && !Files.exists(folder().resolve("voices").resolve(voice.line() + ".ogg"))) {
                    warnings.add(where + ": voice file voices/" + voice.line() + ".ogg not found");
                }
            }
        } catch (RuntimeException e) {
            warnings.add(where + ": the voice settings could not be read: " + e.getMessage());
        }
    }

    private void checkDependencies(Map<UUID, Contract> contracts) {
        Set<UUID> done = new HashSet<>();
        for (Contract c : contracts.values()) {
            for (UUID dep : c.requires()) {
                if (!contracts.containsKey(dep)) warnings.add("contract '" + c.name() + "': requires missing contract " + dep);
            }
            findLoop(c.id(), contracts, new ArrayList<>(), done);
        }
    }

    private void findLoop(UUID id, Map<UUID, Contract> contracts, List<UUID> path, Set<UUID> done) {
        Contract c = contracts.get(id);
        if (c == null || done.contains(id)) return;
        int seen = path.indexOf(id);
        if (seen >= 0) {
            warnings.add("dependency loop: " + String.join(" -> ",
                    path.subList(seen, path.size()).stream().map(i -> "'" + contracts.get(i).name() + "'").toList()));
            return;
        }
        path.add(id);
        for (UUID dep : c.requires()) findLoop(dep, contracts, path, done);
        path.removeLast();
        done.add(id);
    }

    private static UUID uuid(JsonObject json, Set<UUID> used) {
        UUID id = UUID.fromString(json.get("id").getAsString());
        if (!used.add(id)) throw new IllegalArgumentException("id " + id + " is already used");
        return id;
    }

    private static JsonArray array(JsonObject json, String key) {
        return json.has(key) ? json.getAsJsonArray(key) : new JsonArray();
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }

    private static long number(JsonObject json, String key, long fallback) {
        return json.has(key) ? json.get(key).getAsLong() : fallback;
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.get(key).getAsBoolean() : fallback;
    }

    private static Voice voice(JsonObject json) {
        return json.has("voice") ? new Voice(json.getAsJsonObject("voice")) : null;
    }
}
