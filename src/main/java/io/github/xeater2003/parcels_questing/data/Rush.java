package io.github.xeater2003.parcels_questing.data;

/** A contract's optional deadline. Late delivery loses the bonus, or with cancel the contract itself. */
public record Rush(int minutes, long bonusXp, long bonusMoney, boolean cancel) {
}
