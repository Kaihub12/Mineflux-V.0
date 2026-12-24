package br.com.mineflux.core.trial;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Server-side pure state of an ephemeral Confluence attempt.
 * The runtime owns player/world/lease, real position, raycast, target and safe floor
 * verification. Never construct this from a network-provided score or coordinates.
 * No clock rewinds, grants, terrain mutations, persistent session or resource effects.
 */
public final class ConfluenceTrial {
    public enum Phase { CARTOGRAPHY, TEAR, EXODUS, COMPLETE, FAILED, CANCELLED }
    public enum Style { NONE, IMPACTO, FRATURA, SALTO, TRAVESSIA, VEU, ESTRUTURA,
        RESGATE, CONDUCAO, SUSTENTACAO, RECOMPOSICAO, FOCO, PERCEPCAO }
    public enum Route { NONE, A, B }
    public enum Shelter { NONE, A, B }
    public enum Action {
        MARK_A, MARK_B, ANCHOR, PLATE_0, PLATE_1, PLATE_2, PLATE_3, CONFIRM,
        SHELTER_A1, SHELTER_A2, SHELTER_B1, SHELTER_B2, EXIT, STYLE
    }
    public enum Result { ACCEPTED, REJECTED, RESET, FAIL, COMPLETE }
    public enum Notice { BEGIN, APPROACH, MARKED, TEAR_READY, ROTATED, UNBALANCED, CHOSEN,
        ESCORT, SHELTERED, WARNING, RESET, STYLE_USED, COMPLETE, TIMEOUT,
        TOO_MANY_RESETS, INVALID_MOVEMENT, CANCELLED }
    public record Point(int x, int z) {}
    public record Preview(int poweredMask, int destinations, boolean dissipator,
                          Shelter availableShelter, boolean valid, boolean leftPowered, boolean rightPowered) {}
    public record Snapshot(Phase phase, Route route, Shelter shelter, Style style, boolean styleUsed,
                           List<Integer> plates, Preview preview, Point echo, Point checkpoint,
                           int progress, int phaseTicks, int ticks, int pressureTicks, int resets,
                           Notice notice, int revision) {
        public Snapshot { plates = List.copyOf(plates); }
    }

    public static final Point START = new Point(15, 7);
    public static final Point APPROACH_A = new Point(7, 11), APPROACH_B = new Point(23, 11);
    public static final Point ALTERNATE_A = new Point(10, 13), ALTERNATE_B = new Point(20, 13);
    public static final int CARTOGRAPHY_LIMIT = 1800, TEAR_LIMIT = 3600, EXODUS_LIMIT = 1800, TOTAL_LIMIT = 7200;
    public static final int FIRST_IMPACT = 180, IMPACT_INTERVAL = 160, WARNING_TICKS = 60;
    public static final int MAX_RESETS = 3, ECHO_LAG = 8;
    private final Style style;
    private Phase phase = Phase.CARTOGRAPHY;
    private Route route = Route.NONE;
    private Shelter shelter = Shelter.NONE;
    private Notice notice = Notice.BEGIN;
    private boolean styleUsed, approachA, approachB, alternateA, alternateB;
    private final ArrayList<Integer> plates = new ArrayList<>(List.of(0, 0, 0, 0));
    private final ArrayDeque<Point> trail = new ArrayDeque<>(ECHO_LAG + 1);
    private Preview preview = ConfluenceBoard.evaluate(Route.NONE, plates);
    private Point actor, echo = START, checkpoint = START;
    private boolean expectingReturn, conduction, grounded;
    private int progress, phaseTicks, ticks, pressureTicks, resets, revision, lastActionTick = -1;

    public ConfluenceTrial(Style style) { this.style = Objects.requireNonNull(style); }

    public static Point target(Action a) {
        return switch (Objects.requireNonNull(a)) {
            case MARK_A -> new Point(7, 16); case MARK_B -> new Point(23, 16);
            case ANCHOR -> new Point(15, 23);
            case PLATE_0 -> new Point(7, 31); case PLATE_1 -> new Point(23, 31);
            case PLATE_2 -> new Point(7, 37); case PLATE_3 -> new Point(23, 37);
            case CONFIRM -> new Point(15, 41);
            case SHELTER_A1 -> new Point(7, 49); case SHELTER_A2 -> new Point(7, 55);
            case SHELTER_B1 -> new Point(23, 49); case SHELTER_B2 -> new Point(23, 55);
            case EXIT -> new Point(15, 60);
            // Untargeted style packets are never accepted; styles act on a physical objective.
            case STYLE -> null;
        };
    }
    public static boolean isNear(Point anchor, int x, int z, int radius) {
        return anchor != null && radius >= 0 && Math.abs((long)x - anchor.x) <= radius
                && Math.abs((long)z - anchor.z) <= radius;
    }
    private static boolean near(Point a, Point b, int radius) {
        return b != null && isNear(a, b.x, b.z, radius);
    }
    private boolean terminal() {
        return phase == Phase.COMPLETE || phase == Phase.FAILED || phase == Phase.CANCELLED;
    }
    private static boolean positionInTrial(int x, int z) { return x >= 0 && x <= 31 && z >= 0 && z <= 63; }

    /**
     * Exactly one observation per actual server tick; x,z must come from the owner in
     * the intended world with validated floor/collision. Invalid motion fails closed.
     * A RESET requires the runtime to return owner to snapshot().checkpoint() safely
     * before calling tick again, otherwise the attempt fails.
     */
    public Result tick(int x, int z) { return tick(x, z, true); }
    /** Airborne observations advance the time, but cannot certify an approach, shelter or exit. */
    public Result tick(int x, int z, boolean feetOnFloor) {
        if (terminal()) return Result.REJECTED;
        Point now = new Point(x, z);
        if (!positionInTrial(x, z) || (expectingReturn && !near(checkpoint, now, 1))
                || (!expectingReturn && (actor == null ? !near(START, now, 4) : !near(actor, now, 2))))
            return fail(Notice.INVALID_MOVEMENT);
        expectingReturn = false;
        actor = now; grounded = feetOnFloor;
        ticks++; phaseTicks++; revision++;
        int limit = switch (phase) {
            case CARTOGRAPHY -> CARTOGRAPHY_LIMIT;
            case TEAR -> TEAR_LIMIT;
            case EXODUS -> EXODUS_LIMIT;
            default -> 0;
        };
        if (ticks > TOTAL_LIMIT || phaseTicks >= limit) return fail(Notice.TIMEOUT);
        if (grounded && phase == Phase.CARTOGRAPHY && route == Route.NONE) {
            boolean sawA = near(APPROACH_A, actor, 2), sawB = near(APPROACH_B, actor, 2);
            boolean altA = near(ALTERNATE_A, actor, 2), altB = near(ALTERNATE_B, actor, 2);
            if ((!approachA && sawA) || (!approachB && sawB)) notice = Notice.APPROACH;
            approachA |= sawA; approachB |= sawB; alternateA |= altA; alternateB |= altB;
        }
        if (phase != Phase.EXODUS) return Result.ACCEPTED;
        // Follow a short trail of actual server-observed cells, rather than straight lines through walls.
        // This is a logical projection; never spawn pathfinding entities or load arbitrary chunks.
        if (grounded) {
            trail.addLast(actor);
            int lag = conduction ? 1 : ECHO_LAG;
            while (trail.size() > lag) echo = trail.removeFirst();
        }
        if (progress < 2) {
            Point required = shelterPoint(progress);
            if (grounded && near(required, actor, 1) && near(required, echo, 1)) {
                checkpoint = required;
                progress++;
                conduction = false;
                notice = Notice.SHELTERED;
            }
        }
        if (grounded && progress == 2 && near(target(Action.EXIT), actor, 1) && near(target(Action.EXIT), echo, 1)) {
            phase = Phase.COMPLETE; notice = Notice.COMPLETE;
            pressureTicks = 0; trail.clear(); return Result.COMPLETE;
        }
        pressureTicks--;
        if (pressureTicks == WARNING_TICKS) notice = Notice.WARNING;
        if (pressureTicks <= 0) {
            pressureTicks = IMPACT_INTERVAL;
            boolean coveredA = near(shelterPoint(0), actor, 1) && near(shelterPoint(0), echo, 1);
            boolean coveredB = near(shelterPoint(1), actor, 1) && near(shelterPoint(1), echo, 1);
            if (!grounded || !coveredA && !coveredB) {
                if (++resets > MAX_RESETS) return fail(Notice.TOO_MANY_RESETS);
                return reset();
            }
            notice = Notice.SHELTERED;
        }
        return Result.ACCEPTED;
    }

    private Point shelterPoint(int stage) {
        return target(shelter == Shelter.A
                ? (stage == 0 ? Action.SHELTER_A1 : Action.SHELTER_A2)
                : (stage == 0 ? Action.SHELTER_B1 : Action.SHELTER_B2));
    }
    /**
     * Apply only after ray/face/block/hand and current owner identity verification.
     * x,z is owner position (not target). Same-tick replays cannot rotate again.
     */
    public Result act(Action a, int x, int z) {
        if (!actionAllowed(a, x, z, 2)) return Result.REJECTED;
        if (phase == Phase.CARTOGRAPHY) {
            if (a == Action.MARK_A && route == Route.NONE && approachA)
                return mark(Route.A);
            if (a == Action.MARK_B && route == Route.NONE && approachB)
                return mark(Route.B);
            if (a == Action.ANCHOR && route != Route.NONE) {
                phase = Phase.TEAR; phaseTicks = 0; checkpoint = target(a);
                notice = Notice.TEAR_READY; return accepted();
            }
        } else if (phase == Phase.TEAR) {
            int i = plateIndex(a);
            if (i >= 0) {
                rotate(i, 1); refreshPreview(); notice = Notice.ROTATED;
                return accepted();
            }
            if (a == Action.CONFIRM) {
                if (!preview.valid()) {
                    notice = Notice.UNBALANCED;
                    lastActionTick = ticks; revision++;
                    return Result.REJECTED;
                }
                shelter = preview.availableShelter();
                phase = Phase.EXODUS; phaseTicks = 0;
                checkpoint = target(a); echo = actor;
                trail.clear(); pressureTicks = FIRST_IMPACT;
                notice = Notice.CHOSEN; return accepted();
            }
        }
        // Shelter progress and completion depend on observations, never clicks.
        return Result.REJECTED;
    }
    private Result mark(Route selected) {
        route = selected;
        refreshPreview();
        notice = Notice.MARKED;
        return accepted();
    }
    private int plateIndex(Action a) {
        return switch (a) {
            case PLATE_0 -> 0; case PLATE_1 -> 1; case PLATE_2 -> 2; case PLATE_3 -> 3;
            default -> -1;
        };
    }
    private void rotate(int i, int turns) { plates.set(i, Math.floorMod(plates.get(i) + turns, 4)); }
    private void refreshPreview() { preview = ConfluenceBoard.evaluate(route, plates); }
    private Result accepted() { lastActionTick = ticks; revision++; return Result.ACCEPTED; }
    private boolean actionAllowed(Action a, int x, int z, int radius) {
        return !terminal() && !expectingReturn && grounded && a != null && a != Action.STYLE
                && actor != null && actor.x == x && actor.z == z && lastActionTick != ticks
                && isNear(target(a), x, z, radius);
    }

    /**
     * A single optional intervention per attempt. Runtime must revalidate the equipped
     * legitimate specialization, normal action target/hand/ray, and lock on each call.
     * None of these effects mutate the real Manopla, mining or a cooldown outside the trial.
     */
    public Result actStyle(Action a, int x, int z) {
        if (styleUsed || style == Style.NONE || !actionAllowed(a, x, z, style == Style.CONDUCAO ? 4 : 2))
            return Result.REJECTED;
        boolean used = false;
        if (phase == Phase.CARTOGRAPHY && route == Route.NONE) {
            boolean aMarker = a == Action.MARK_A, bMarker = a == Action.MARK_B;
            if ((aMarker || bMarker) && (style == Style.SALTO ||
                    style == Style.TRAVESSIA && (aMarker ? alternateA : alternateB))) {
                styleUsed = true;
                mark(aMarker ? Route.A : Route.B);
                notice = Notice.STYLE_USED;
                return Result.ACCEPTED;
            }
        } else if (phase == Phase.TEAR) {
            int i = plateIndex(a);
            if (i >= 0) {
                switch (style) {
                    case IMPACTO -> { rotate(i, 1); rotate(i ^ 2, 1); used = true; }
                    case FRATURA -> { rotate(i, 1); rotate(i ^ 1, 1); used = true; }
                    case VEU -> { rotate(i, 2); used = true; }
                    case ESTRUTURA -> { rotate(i, 1); rotate(i ^ 3, -1); used = true; }
                    default -> {}
                }
                if (used) refreshPreview();
            } else if (a == Action.CONFIRM && (style == Style.FOCO || style == Style.PERCEPCAO)) {
                // Presenter reveals respective hint only; no board is solved on behalf of user.
                used = true;
            }
        } else if (phase == Phase.EXODUS) {
            Point relay = target(a);
            boolean selectedRelay = relay != null && (relay.equals(shelterPoint(0)) || relay.equals(shelterPoint(1)));
            if (selectedRelay) {
                switch (style) {
                    case RESGATE -> {
                        // Both must already be near verified shelter; cannot send echo through walls.
                        if (near(relay, actor, 1) && near(relay, echo, 2)) {
                            echo = actor; trail.clear(); used = true;
                        }
                    }
                    case CONDUCAO -> {
                        // Follow the observed trail more tightly, never teleport projection through terrain.
                        if (!conduction && near(relay, actor, 4) && near(actor, echo, 4)) {
                            conduction = true; used = true;
                        }
                    }
                    case SUSTENTACAO -> {
                        if (near(relay, actor, 1) && pressureTicks > 0) {
                            // A single extra 2s window; the hard attempt clock continues.
                            pressureTicks += 40; used = true;
                        }
                    }
                    case RECOMPOSICAO -> {
                        // Return only to an actually secured checkpoint, not a new shortcut.
                        if (progress > 0 && !near(checkpoint, actor, 1)) {
                            styleUsed = true; lastActionTick = ticks;
                            return reset();
                        }
                    }
                    default -> {}
                }
            }
        }
        if (!used) return Result.REJECTED;
        styleUsed = true; notice = Notice.STYLE_USED; return accepted();
    }
    private Result reset() {
        expectingReturn = true; echo = checkpoint; trail.clear(); conduction = false;
        notice = Notice.RESET; revision++; return Result.RESET;
    }
    private Result fail(Notice reason) {
        phase = Phase.FAILED; notice = reason; pressureTicks = 0;
        trail.clear(); revision++; return Result.FAIL;
    }
    public void cancel() {
        if (terminal()) return;
        phase = Phase.CANCELLED; notice = Notice.CANCELLED; pressureTicks = 0;
        trail.clear(); revision++;
    }
    public Snapshot snapshot() {
        return new Snapshot(phase, route, shelter, style, styleUsed, plates, preview, echo, checkpoint,
                progress, phaseTicks, ticks, pressureTicks, resets, notice, revision);
    }
}
