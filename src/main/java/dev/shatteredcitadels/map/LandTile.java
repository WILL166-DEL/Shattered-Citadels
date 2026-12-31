package dev.shatteredcitadels.map;

/** A square of land seen from above, row by row: map colour id (0 = nothing there), height, and depth of water. */
public record LandTile(byte[] color, short[] height, byte[] water) {
}
