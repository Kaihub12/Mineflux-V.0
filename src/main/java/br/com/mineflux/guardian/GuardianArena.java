package br.com.mineflux.guardian;

import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Read-only spatial rules for the six individual encounters, on the original 0.51 arena.
 * Lease, entity lifecycle and authorization belong to GuardianService.
 * Never changes a block, loads/generates a chunk, forces a ticket, or moves a bystander.
 */
public final class GuardianArena {
    public static final int MIN_X = -6, MAX_X = 6, MIN_Z = -59, MAX_Z = -47, FLOOR_Y = 64;
    public static final BlockPos CENTER = new BlockPos(0, 65, -54);
    public static final BlockPos ENTRY = new BlockPos(0, 65, -47);
    public static final BlockPos WEST = new BlockPos(-4, 65, -54);
    public static final BlockPos EAST = new BlockPos(4, 65, -54);
    public static final BlockPos NORTH = new BlockPos(0, 65, -57);
    public static final BlockPos SOUTH = ENTRY;
    private static final int FEET_Y = FLOOR_Y + 1;
    private static final int CLEAR_Y = 69;
    // All horizontal coordinates and dimensions in these methods refer to actual world coordinates,
    // not block-relative preview coordinates. The feet of a resting actor are at integer Y=65.
    private static final double EPS = 1.0e-5;
    private static final AABB AREA = new AABB(MIN_X, FEET_Y, MIN_Z, MAX_X + 1, CLEAR_Y + 1, MAX_Z + 1);
    private GuardianArena() {}

    public static Vec3 feet(BlockPos p) {
        return new Vec3(p.getX() + .5, p.getY(), p.getZ() + .5);
    }

    private static boolean finite(Vec3 p) {
        return p != null && Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z);
    }

    /** Horizontal membership plus the only permitted feet heights (standing and ordinary jumping). */
    public static boolean inArena(Vec3 p) {
        return finite(p) && p.x >= MIN_X && p.x < MAX_X + 1
                && p.z >= MIN_Z && p.z < MAX_Z + 1 && p.y >= FEET_Y && p.y < FEET_Y + 2;
    }

    public static boolean inside(Player p) {
        return p != null && SanctuaryWorld.inSanctuary(p) && inArena(p.position());
    }

    public static boolean atEntry(ServerPlayer p) {
        if (!inside(p)) return false;
        Vec3 delta = p.position().subtract(feet(ENTRY));
        return Math.abs(delta.y) <= .01 && delta.x * delta.x + delta.z * delta.z <= 2.25;
    }

    /**
     * Both the arena and adjacent collision-shape lookup columns must be resident.
     * getChunkNow is an observational lookup, never a ticket or synchronous chunk load.
     */
    private static boolean loaded(ServerLevel level, double x0, double z0, double x1, double z1) {
        if (level == null || !Double.isFinite(x0) || !Double.isFinite(z0)
                || !Double.isFinite(x1) || !Double.isFinite(z1)
                || x0 < MIN_X - 1 || z0 < MIN_Z - 1
                || x1 > MAX_X + 2 || z1 > MAX_Z + 2 || x0 > x1 || z0 > z1) return false;
        int cx0 = ((int) Math.floor(x0 - 1)) >> 4;
        int cz0 = ((int) Math.floor(z0 - 1)) >> 4;
        int cx1 = ((int) Math.floor(x1 + 1)) >> 4;
        int cz1 = ((int) Math.floor(z1 + 1)) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) for (int cz = cz0; cz <= cz1; cz++) {
            if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
        }
        return true;
    }

    public static boolean canContinue(ServerLevel level) {
        return level != null && level.getServer().isSameThread()
                && SanctuaryWorld.isReady(level) && loaded(level, MIN_X, MIN_Z, MAX_X + 1, MAX_Z + 1);
    }

    private static boolean floorMatches(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var cell = SanctuaryPlan.get().blocks().get(pos);
        // The 0.51 runtime plan is the authority for these safe positions. No guessed palette;
        // an operator/other mod can change terrain, in which case the encounter fails closed.
        var state = level.getBlockState(pos);
        return cell != null && state.equals(cell.state()) && state.getFluidState().isEmpty()
                && state.isFaceSturdy(level, pos, Direction.UP);
    }

    private static boolean empty(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.getBlockState(pos).isAir() && level.getFluidState(pos).isEmpty();
    }

    private static boolean validRectangle(AABB box) {
        return box.minX >= MIN_X && box.maxX <= MAX_X + 1
                && box.minZ >= MIN_Z && box.maxZ <= MAX_Z + 1
                && box.minY >= FEET_Y - EPS && box.maxY <= CLEAR_Y + 1;
    }

    private static boolean dimensions(double width, double height) {
        return Double.isFinite(width) && Double.isFinite(height)
                && width > 0 && width <= 3.0 && height > 0 && height <= 4.0;
    }

    private static AABB body(Vec3 p, double width, double height) {
        double half = width / 2;
        return new AABB(p.x - half, p.y, p.z - half, p.x + half, p.y + height, p.z + half);
    }

    /** Exclusive Ascension only. Visitors have no role in this lease. Do not bypass actual world collision. */
    private static boolean occupies(Entity actor, ServerPlayer leaseOwner) {
        return !actor.isRemoved() && (leaseOwner==null || actor==leaseOwner || !(actor instanceof ServerPlayer));
    }
    private static boolean clearBox(ServerLevel level, AABB box, Entity except, ServerPlayer leaseOwner) {
        if (!validRectangle(box) || !loaded(level, box.minX, box.minZ, box.maxX, box.maxZ)) return false;
        int x0 = (int) Math.floor(box.minX), x1 = (int) Math.floor(Math.nextDown(box.maxX));
        int z0 = (int) Math.floor(box.minZ), z1 = (int) Math.floor(Math.nextDown(box.maxZ));
        int y1 = (int) Math.floor(Math.nextDown(box.maxY));
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!floorMatches(level, new BlockPos(x, FLOOR_Y, z))) return false;
            for (int y = FEET_Y; y <= y1; y++) if (!empty(level, new BlockPos(x, y, z))) return false;
        }
        // Includes the world border and actual block/entity collision, after verifying that
        // all touched chunks and adjacent collision lookup columns are already available.
        return level.noCollision(except, box)
                && level.getEntities(except, box, e -> occupies(e,leaseOwner)).isEmpty();
    }

    /**
     * Safe landing or guardian step. The whole body and its support must fit, not just its
     * central column. Reject NaN, large boxes, off-floor destinations, fluids, missing terrain,
     * occupants and nonresident chunks. Calling this method never teleports an entity.
     */
    public static boolean canOccupy(ServerLevel level, Vec3 destination, double width, double height, Entity except) {
        return canOccupyFor(level,destination,width,height,except,null);
    }
    public static boolean canOccupyFor(ServerLevel level, Vec3 destination, double width, double height, Entity except, ServerPlayer leaseOwner) {
        if(leaseOwner!=null && (leaseOwner.level()!=level || !leaseOwner.isAlive() || except==null)) return false;
        if (!canContinue(level) || !finite(destination) || !dimensions(width, height)
                || Math.abs(destination.y - FEET_Y) > EPS || !inArena(destination)
                || (except != null && except.level() != level)) return false;
        return clearBox(level, body(destination, width, height), except,leaseOwner);
    }

    public static boolean safeFeet(ServerLevel level, BlockPos pos, double width, double height, Entity except) {
        return pos != null && canOccupy(level, feet(pos), width, height, except);
    }

    /**
     * A short flat step on a swept collision envelope. The actual update is the caller's
     * server-authorized action, with a separate encounter lease and target check.
     */
    public static boolean canStep(ServerLevel level, Entity actor, Vec3 destination) {
        return canStepFor(level,actor,destination,null);
    }
    public static boolean canStepFor(ServerLevel level, Entity actor, Vec3 destination, ServerPlayer leaseOwner) {
        if(leaseOwner!=null && (leaseOwner.level()!=level || !leaseOwner.isAlive() || !(actor instanceof GuardianEntity))) return false;
        if (actor == null || actor.level() != level || actor.isRemoved() || !finite(destination)
                || !inArena(actor.position()) || Math.abs(actor.getY() - FEET_Y) > EPS
                || Math.abs(destination.y - FEET_Y) > EPS || !inArena(destination)
                || actor.position().distanceToSqr(destination) > .36 + EPS
                || !dimensions(actor.getBbWidth(), actor.getBbHeight()) || !canContinue(level)) return false;
        AABB from = body(actor.position(), actor.getBbWidth(), actor.getBbHeight());
        AABB to = body(destination, actor.getBbWidth(), actor.getBbHeight());
        AABB swept = new AABB(Math.min(from.minX, to.minX), from.minY, Math.min(from.minZ, to.minZ),
                Math.max(from.maxX, to.maxX), Math.max(from.maxY, to.maxY), Math.max(from.maxZ, to.maxZ));
        return clearBox(level, swept, actor,leaseOwner);
    }

    /**
     * Entry is physically walkable. This fixed-size scan runs only before starting an
     * encounter, not on every tick; validates all 169 floor columns and 5 clear rows.
     */
    public static boolean safeToStart(ServerLevel level, ServerPlayer owner) {
        return safeToStart(level,owner,false);
    }
    private static boolean safeToStart(ServerLevel level, ServerPlayer owner, boolean privateAscension) {
        if (!canContinue(level) || owner == null || owner.level() != level || !owner.isAlive()
                || owner.isSpectator() || owner.isCreative() || owner.isPassenger() || !atEntry(owner)) return false;
        ServerPlayer leaseOwner=privateAscension?owner:null;
        if (!level.getEntities(owner, AREA, e -> occupies(e,leaseOwner)).isEmpty()) return false;
        for (int x = MIN_X; x <= MAX_X; x++) for (int z = MIN_Z; z <= MAX_Z; z++) {
            if (!floorMatches(level, new BlockPos(x, FLOOR_Y, z))) return false;
            for (int y = FEET_Y; y <= CLEAR_Y; y++) if (!empty(level, new BlockPos(x, y, z))) return false;
        }
        return canOccupyFor(level, owner.position(), owner.getBbWidth(), owner.getBbHeight(), owner,leaseOwner);
    }

    public static boolean canEnterAscension(ServerPlayer p) {
        return p!=null && safeToStart(p.serverLevel(),p,true);
    }
    public static boolean canEnter(ServerPlayer p) {
        return p != null && safeToStart(p.serverLevel(), p);
    }

    /** Visitors cannot revoke another player's lease. Collision checks guard each subsequent movement. */
    public static boolean canContinue(ServerLevel level, ServerPlayer owner, Entity guardian) {
        return canContinue(level) && owner != null && guardian != null && owner.level() == level
                && guardian.level() == level && owner.isAlive() && !owner.isCreative() && !owner.isSpectator()
                && !owner.isPassenger() && inside(owner) && !guardian.isRemoved() && inArena(guardian.position());
    }

    /** Actual occlusion/range, not client assertions. Attack aiming and lease are separate. */
    public static boolean visible(ServerPlayer p, Entity target, double maxRange) {
        if (p == null || target == null || target == p || target.isRemoved() || !p.isAlive()
                || p.level() != target.level() || !inside(p) || !inArena(target.position())
                || !Double.isFinite(maxRange) || maxRange <= 0 || maxRange > 24
                || !canContinue(p.serverLevel())) return false;
        Vec3 origin = p.getEyePosition(), end = target.getBoundingBox().getCenter();
        if (!finite(origin) || !finite(end) || origin.distanceToSqr(end) > maxRange * maxRange
                || !loaded(p.serverLevel(), Math.min(origin.x,end.x), Math.min(origin.z,end.z),
                        Math.max(origin.x,end.x), Math.max(origin.z,end.z))) return false;
        return p.serverLevel().clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }
}
