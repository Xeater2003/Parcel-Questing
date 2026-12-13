package io.github.xeater2003.parcels_questing.logistics;

/** slots: packager = item, box/barrel, upgrade. liquifier = energy item, container, upgrade. pad = cargo, upgrade, returned. */
public enum MachineKind {
    PACKAGER(3), LIQUIFIER(3), DRONE_PAD(3);

    public final int slots;

    MachineKind(int slots) {
        this.slots = slots;
    }
}
