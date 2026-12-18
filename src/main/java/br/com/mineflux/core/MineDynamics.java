package br.com.mineflux.core;

/** Regras temporárias e isoladas por câmara para as oito minas. */
public final class MineDynamics {
    public static final int CYCLE_TICKS = 1200;
    public static final int WARNING_TICKS = 80;
    public static final int ACTIVE_TICKS = 240;
    // Abre a decisão cedo sem adiantar ou prolongar os 12 segundos de efeito.
    private static final int IRON_NOTICE_TICKS = 160;

    public enum Phase {
        NONE, WAITING, WARNING, ACTIVE;

        public static Phase byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    public record State(int zone, Phase phase, int secondsRemaining, int ticksRemaining) {
        public static final State NONE = new State(-1, Phase.NONE, 0);

        // Construção em segundos inteiros para os casos que não vêm do relógio da câmara.
        public State(int zone, Phase phase, int secondsRemaining) {
            this(zone, phase, secondsRemaining, secondsRemaining * 20);
        }

        public int signalKey() {
            return zone < 0 ? -1 : zone * Phase.values().length + phase.ordinal();
        }
    }

    private final MineLayout.Mine mine;
    private final long startedAt;
    private final int seed;

    public MineDynamics(MineLayout.Mine mine, long startedAt, int seed) {
        this.mine = mine;
        this.startedAt = startedAt;
        this.seed = seed;
    }

    public State state(long gameTime) {
        long elapsed = Math.max(0, gameTime - startedAt);
        long cycle = elapsed / CYCLE_TICKS;
        int cycleTick = (int) (elapsed % CYCLE_TICKS);
        int activeAt = MineTheme.of(mine).warningAt + WARNING_TICKS;
        int warningAt = Math.max(0, activeAt - (mine == MineLayout.Mine.IRON ? IRON_NOTICE_TICKS : WARNING_TICKS));
        int activeEnd = activeAt + ACTIVE_TICKS;
        long zoneCycle = cycle;
        Phase phase;
        int remaining;

        if (cycleTick < warningAt) {
            phase = Phase.WAITING;
            remaining = warningAt - cycleTick;
        } else if (cycleTick < activeAt) {
            phase = Phase.WARNING;
            remaining = activeAt - cycleTick;
        } else if (cycleTick < activeEnd) {
            phase = Phase.ACTIVE;
            remaining = activeEnd - cycleTick;
        } else {
            phase = Phase.WAITING;
            zoneCycle++;
            remaining = CYCLE_TICKS - cycleTick + warningAt;
        }

        int zone = (int) Math.floorMod((long) seed + zoneCycle, 4);
        return new State(zone, phase, (remaining + 19) / 20, remaining);
    }

    public double breakSpeedMultiplier(int localX, int localZ, long gameTime) {
        State state = state(gameTime);
        if (state.phase() != Phase.ACTIVE || zoneAt(localX, localZ) != state.zone()) return 1.0;
        return MineTheme.of(mine).multiplier;
    }

    public static int zoneAt(int localX, int localZ) {
        if (localX < -MineLayout.PIT || localX > MineLayout.PIT
                || localZ < -MineLayout.PIT || localZ > MineLayout.PIT
                || (localX >= -1 && localX <= 1) || (localZ >= -1 && localZ <= 1)) return -1;
        int east = localX > 1 ? 1 : 0;
        int south = localZ > 1 ? 1 : 0;
        return south * 2 + east;
    }

    public static String zoneNameKey(int zone) {
        return switch (zone) {
            case 0 -> "hud.mineflux.dynamic.zone.northwest";
            case 1 -> "hud.mineflux.dynamic.zone.northeast";
            case 2 -> "hud.mineflux.dynamic.zone.southwest";
            case 3 -> "hud.mineflux.dynamic.zone.southeast";
            default -> "hud.mineflux.dynamic.zone.unknown";
        };
    }

    public static int zoneCenterX(int zone) {
        return zone == 1 || zone == 3 ? 5 : -5;
    }

    public static int zoneCenterZ(int zone) {
        return zone == 2 || zone == 3 ? 5 : -5;
    }
}
