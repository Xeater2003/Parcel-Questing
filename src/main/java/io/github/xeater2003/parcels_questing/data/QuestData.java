package io.github.xeater2003.parcels_questing.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything read from config/parcels_questing. */
public record QuestData(Map<String, Trader> traders, Map<UUID, Contract> contracts,
                        Map<UUID, EndgameContract> endgame, List<Offer> offers,
                        Map<UUID, DailyContract> daily, Features features, List<String> warnings) {

    private static QuestData current = new QuestData(Map.of(), Map.of(), Map.of(), List.of(),
            Map.of(), Features.ALL, List.of());

    public static QuestData get() {
        return current;
    }

    public static void set(QuestData data) {
        current = data;
    }

    public Job job(UUID id) {
        Contract c = contracts.get(id);
        if (c != null) return c;
        Job other = endgame.get(id);
        return other != null ? other : daily.get(id);
    }

    /** Finds by UUID or, ignoring case, by title. Several results means the name is ambiguous. */
    public List<Job> find(String idOrName) {
        try {
            Job byId = job(UUID.fromString(idOrName));
            if (byId != null) return List.of(byId);
        } catch (IllegalArgumentException ignored) {
        }
        List<Job> found = new ArrayList<>();
        for (Contract c : contracts.values()) {
            if (c.title().equalsIgnoreCase(idOrName)) found.add(c);
        }
        if (found.isEmpty()) {
            for (EndgameContract c : endgame.values()) {
                if (c.title().equalsIgnoreCase(idOrName)) found.add(c);
            }
        }
        if (found.isEmpty()) {
            for (DailyContract c : daily.values()) {
                if (c.title().equalsIgnoreCase(idOrName)) found.add(c);
            }
        }
        return found;
    }

    /** Everything the contract needs, directly or indirectly, with each dependency before what needs it. */
    public List<Contract> dependencies(Contract contract) {
        Map<UUID, Contract> ordered = new LinkedHashMap<>();
        for (UUID id : contract.requires()) visit(id, ordered, new LinkedHashSet<>(Set.of(contract.id())));
        return new ArrayList<>(ordered.values());
    }

    /** All normal contracts, dependencies first. */
    public List<Contract> inOrder() {
        Map<UUID, Contract> ordered = new LinkedHashMap<>();
        for (UUID id : contracts.keySet()) visit(id, ordered, new LinkedHashSet<>());
        return new ArrayList<>(ordered.values());
    }

    private void visit(UUID id, Map<UUID, Contract> ordered, Set<UUID> path) {
        Contract c = contracts.get(id);
        if (c == null || ordered.containsKey(id) || !path.add(id)) return;
        for (UUID dep : c.requires()) visit(dep, ordered, path);
        path.remove(id);
        ordered.put(id, c);
    }

    public List<Contract> dependents(UUID id) {
        return contracts.values().stream().filter(c -> c.requires().contains(id)).toList();
    }
}
