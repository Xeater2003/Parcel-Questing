package io.github.xeater2003.parcels_questing.logistics;

/**
 * Slots: packager = item, box/barrel, upgrade. liquifier = energy item, container, upgrade.
 * Vehicle stations (drone pad, garage, launch pad) = cargo, upgrade, returned, then the other cargo and returned slots.
 */
public enum MachineKind {
    PACKAGER(3, 0), LIQUIFIER(3, 0), DRONE_PAD(3, 1), VAN_GARAGE(9, 4), LAUNCH_PAD(19, 9);

    public static final int UPGRADE = 1;
    public static final int RETURNED = 2;

    public final int slots;
    /** How many things the vehicle carries; 0 for machines without one. */
    public final int cargo;

    MachineKind(int slots, int cargo) {
        this.slots = slots;
        this.cargo = cargo;
    }

    public boolean station() {
        return cargo > 0;
    }

    public boolean isCargo(int slot) {
        return station() && (slot == 0 || slot > RETURNED && slot < RETURNED + cargo);
    }

    public boolean isReturned(int slot) {
        return station() && (slot == RETURNED || slot >= RETURNED + cargo);
    }
}
