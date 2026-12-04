package com.bloodwyrm.caraxes.hotd;

/**
 * One of the House of the Dragon / Conquest dragons imported from Fire & Steel (0.19.0): spawn egg colours, hitbox
 * multiplier, rider seat height and the fire mouth offsets.
 */
public record HotdDragon(String name, int eggBase, int eggSpots, float hitbox, double seat, double mouthForward, double mouthUp) {
}
