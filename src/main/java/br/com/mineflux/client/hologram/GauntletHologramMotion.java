package br.com.mineflux.client.hologram;

/** Pure cosmetic exhibit clock. Input is level time (ticks), never inventory or wall-clock time.
 * All animation channels are bounded; no sound, entity spawning, world/state mutation or networking.
 * Sample once per visible exhibit and frame, not once per mesh segment. */
public final class GauntletHologramMotion {
    private GauntletHologramMotion() {}
    public static final int LOOP_TICKS = 320, DEMO_TICKS = 72;
    public static final int POWER = 1, SPACE = 2, REALITY = 4, SOUL = 8, TIME = 16, MIND = 32;
    public enum Phase { PRESENT, THREAD, TRACE, SOCKETS, RESONANCE, HOLD, WITHDRAW, STILL }
    /** Gesture describes a visual sample on a display rig, never an activation of a real ability. */
    public enum Gesture { NONE, COMPRESS, CROSS, REWRITE, TETHER, REWIND, FOCUS }
    public record Frame(Phase phase, double tick, float lift, float sourceLight, float stream,
                        float cuff, float palm, float fingers, float together,
                        boolean reduced, int demoBit, Gesture gesture, float demoMix, float demoTravel) {
        /** Illumination of a projected socket. The physical gauntlet always has six fitted stones.
         * Call after checking geometric presence of its mounting section. */
        public float gemLight(int bit) {
            if (!oneStone(bit)) return 0;
            if (reduced) return bit == demoBit ? .77f : .46f;
            int index = Integer.numberOfTrailingZeros(bit);
            double onset = 112 + 16 * index;
            double individual = pulse(tick, onset, onset + 7, onset + 9, onset + 16);
            float idle = (float)((.32 + .42 * individual + .34 * together) * palm);
            return mix(idle, bit == demoBit ? .9f : .39f, demoMix);
        }
        /** Trail of ink along each stroke; normalized station runs from its authored origin to its tip.
         * The drawing should start at the cuff, not fade an entire finished model into existence. */
        public float inkAt(float drawn, float station) {
            if (!(drawn > 0) || !Float.isFinite(station) || !Float.isFinite(drawn)) return 0;
            if (drawn >= 1) return 1;
            double u = Math.clamp(station, 0f, 1f);
            return (float)ramp(u * .94, u * .94 + .06, drawn);
        }
    }
    public static Frame sample(long tick, boolean reduced, int unlockedMask, int selectedBit, int demoAge) {
        return sample(tick, 0, reduced, unlockedMask, selectedBit, demoAge);
    }
    /** demoAge is simulation ticks since a local, intentional request; -1 means none.
     * Unknown/multibit/locked selections fail closed; a preview of the complete shape is still public. */
    public static Frame sample(long tick, float partialTick, boolean reduced, int unlockedMask, int selectedBit, int demoAge) {
        // Remainder BEFORE conversion to double preserves precision even for very old worlds.
        double pt = Float.isFinite(partialTick) ? Math.clamp(partialTick, 0f, 1f) : 0;
        double t = (Math.floorMod(tick, LOOP_TICKS) + pt) % LOOP_TICKS;
        int b = demoAge >= 0 && demoAge < DEMO_TICKS && oneStone(selectedBit) && (unlockedMask & selectedBit) != 0 ? selectedBit : 0;
        if (reduced) return new Frame(Phase.STILL, 0, 1, .55f, .38f, 1, 1, 1, 0,
                true, b, Gesture.NONE, 0, 0); // stable pose and selection rim only; no pulses or moving trail
        float d = b == 0 ? 0 : (float)pulse(demoAge + pt, 0, 12, 56, DEMO_TICKS);
        float travel = b == 0 ? 0 : (float)ramp(12, 56, demoAge + pt);
        float lift = (float)pulse(t, 0, 40, 292, 320);
        float source = (float)(.29 + .48 * pulse(t, 20, 52, 280, 312));
        float stream = (float)pulse(t, 32, 56, 292, 320);
        float cuff = (float)pulse(t, 48, 71, 302, 320);
        float palm = (float)pulse(t, 65, 91, 292, 311);
        float fingers = (float)pulse(t, 84, 112, 276, 300);
        float together = (float)pulse(t, 208, 228, 238, 250);
        Phase phase = t < 32 ? Phase.PRESENT : t < 64 ? Phase.THREAD : t < 112 ? Phase.TRACE :
                      t < 208 ? Phase.SOCKETS : t < 250 ? Phase.RESONANCE : t < 276 ? Phase.HOLD : Phase.WITHDRAW;
        return new Frame(phase, t, mix(lift, 1, d), mix(source, .8f, d), mix(stream, 1, d),
                mix(cuff, 1, d), mix(palm, 1, d), mix(fingers, 1, d), together,
                false, b, switch(b) { case POWER -> Gesture.COMPRESS; case SPACE -> Gesture.CROSS;
                    case REALITY -> Gesture.REWRITE; case SOUL -> Gesture.TETHER; case TIME -> Gesture.REWIND;
                    case MIND -> Gesture.FOCUS; default -> Gesture.NONE; }, d, travel);
    }
    private static boolean oneStone(int b) { return b > 0 && b <= MIND && (b & (b - 1)) == 0; }
    private static float mix(float a, float b, float k) { return a + (b - a) * k; }
    private static double pulse(double t, double a, double b, double c, double d) { return ramp(a,b,t) * (1-ramp(c,d,t)); }
    private static double ramp(double a, double b, double t) { double x = Math.clamp((t-a)/(b-a),0.0,1.0); return x*x*(3-2*x); }
}
