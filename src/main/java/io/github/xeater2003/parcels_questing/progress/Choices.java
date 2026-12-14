package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.QuestData;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Which branches the team's replies opened and closed. */
public final class Choices {
    private Choices() {
    }

    private static boolean on() {
        return QuestData.get().features().choices();
    }

    /** Contracts with a reply that unlocks this one. */
    public static List<Contract> parents(UUID contract) {
        return QuestData.get().contracts().values().stream()
                .filter(c -> c.choices().stream().anyMatch(x -> x.unlocks().contains(contract))).toList();
    }

    private static boolean picked(TeamProgress team, Contract parent, UUID contract) {
        Integer pick = team.choices.get(parent.id());
        return pick != null && pick < parent.choices().size() && parent.choices().get(pick).unlocks().contains(contract);
    }

    /** A branch contract needs its contract done and, with replies on, the right reply. */
    public static boolean open(TeamProgress team, UUID contract) {
        List<Contract> parents = parents(contract);
        return parents.isEmpty() || parents.stream()
                .anyMatch(p -> team.completed.containsKey(p.id()) && (!on() || picked(team, p, contract)));
    }

    /** Whether the replies given mean the team can never get this contract. */
    public static boolean lockedOut(TeamProgress team, UUID contract) {
        return on() && lockedOut(team, contract, new HashSet<>());
    }

    private static boolean lockedOut(TeamProgress team, UUID contract, Set<UUID> seen) {
        if (team.completed.containsKey(contract) || !seen.add(contract)) return false;
        Contract c = QuestData.get().contracts().get(contract);
        if (c == null) return false;
        List<Contract> parents = parents(contract);
        boolean closed = !parents.isEmpty() && parents.stream().allMatch(p -> lockedOut(team, p.id(), seen)
                || team.choices.containsKey(p.id()) && !picked(team, p, contract));
        return closed || c.requires().stream().anyMatch(dep -> lockedOut(team, dep, seen));
    }

    public static boolean waiting(TeamProgress team, Contract c) {
        return on() && !c.choices().isEmpty() && team.completed.containsKey(c.id()) && !team.choices.containsKey(c.id());
    }

    /** Completed contracts that still want a reply. */
    public static List<Contract> waiting(TeamProgress team) {
        return QuestData.get().contracts().values().stream().filter(c -> waiting(team, c)).toList();
    }
}
