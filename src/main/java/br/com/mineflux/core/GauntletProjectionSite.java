package br.com.mineflux.core;

/** Client-facing geometry contract only. No state or affinity to a player, save or item.
 * +Z is the visitor-facing side of the altar; the local model hand is +X (rotated into world -X).
 * No block placement: the R2 altar is already a three-block stack. */
public final class GauntletProjectionSite {
    public static final String DIMENSION = "mineflux:sanctuary";
    public static final int SUPPORT_X = 0, SUPPORT_Y = 67, SUPPORT_Z = 0;
    public static final double X = .5, Y = 68.0, Z = .5;
    public static final double MIN_X = -3.0, MIN_Y = 68.0, MIN_Z = -1.4;
    public static final double MAX_X = 2.6, MAX_Y = 75.5, MAX_Z = 2.9;
    public static final int NEAR_RADIUS = 16, FAR_RADIUS = 24;
    // The hull straddles the four chunks next to the ritual origin.
    public static final int CHUNK_MIN_X = -1, CHUNK_MAX_X = 0, CHUNK_MIN_Z = -1, CHUNK_MAX_Z = 0;
    private GauntletProjectionSite() {}

    /** Distance to center of the whole installation, not distance to the player model's feet.
     * Consult only after checking dimension, frustum, living local camera and renderer options.
     * Reduced motion should use a static held pose, not suppress the presentation. */
    public static boolean inRange(double cameraX, double cameraY, double cameraZ, boolean lowDetail) {
        double dx = cameraX - X, dy = cameraY - (MIN_Y + MAX_Y) * .5, dz = cameraZ - Z;
        int radius = lowDetail ? NEAR_RADIUS : FAR_RADIUS;
        return dx*dx + dy*dy + dz*dz <= radius*radius;
    }
}
