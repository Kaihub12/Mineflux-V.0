package br.com.mineflux.mine;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MiningPattern;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.player.Profile;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.ProgressionCatalog;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Quebras adicionais entram pelo mesmo GameMode e passam pelas proteções e pela coleta normal. */
final class GearMining {
    private static final Set<UUID> EXPANDING = new HashSet<>();

    static boolean derived(ServerPlayer player) { return EXPANDING.contains(player.getUUID()); }

    static void expand(ServerPlayer player, MineManager.Chamber chamber, BlockPos origin, BlockState state,
                       ProgressionCatalog.Synergy synergy) {
        Gear gear = chamber.gear();
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!chamber.mine().generates(id)
                || !EXPANDING.add(player.getUUID())) return;

        int broken = 0;
        boolean blast = false;
        try {
            Point center = point(origin);
            var deck=chamber.deck();
            int radius = chamber.attributes().area();
            int chain = chamber.attributes().chain();
            if(synergy==ProgressionCatalog.Synergy.ERUPTION) radius=Math.min(3,radius+1);
            if(synergy==ProgressionCatalog.Synergy.ABYSSAL_COLLAPSE) chain=Math.min(32,chain+synergy.extraChain);
            var points=new LinkedHashSet<Point>();
            if(radius>0) {
                Vec3 look=player.getLookAngle();
                Axis plane=normal(look);
                points.addAll(MiningPattern.toolArea(center,plane,across(look,plane),radius,chamber.attributes().wideOnly(),
                        p -> eligible(player,chamber,position(p),null)));
            }
            if(chain>0 && id.endsWith("_ore")) points.addAll(MiningPattern.chain(center,chain,
                    p -> eligible(player,chamber,position(p),state)));
            int attraction=(int)Math.min(8,deck.factor(FluxCard.SINGULARITY)-1);
            blast=deck.proc(FluxCard.UNSTABLE,player.getRandom().nextDouble());
            if(blast || attraction>0) {
                for(int distance=1;distance<=3;distance++) {
                    for(int x=-2;x<=2;x++) for(int y=-2;y<=2;y++) for(int z=-2;z<=2;z++) {
                        if(Math.abs(x)+Math.abs(y)+Math.abs(z)!=distance) continue;
                        Point p=new Point(center.x()+x,center.y()+y,center.z()+z);
                        BlockPos target=position(p);
                        if(!eligible(player,chamber,target,null)) continue;
                        if(blast && distance<=2) points.add(p);
                        else if(attraction>0 && BuiltInRegistries.BLOCK.getKey(player.serverLevel()
                                .getBlockState(target).getBlock()).getPath().endsWith("_ore") && points.add(p)) attraction--;
                    }
                }
            }
            broken = breakPoints(player, chamber, points.stream().map(GearMining::position).toList());
        } finally {
            EXPANDING.remove(player.getUUID());
        }
        if (broken > 0) {
            var particle = (blast || gear == Gear.VOLCANIC) ? ParticleTypes.FLAME
                    : (gear == Gear.ABYSSAL ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.ELECTRIC_SPARK);
            player.serverLevel().sendParticles(player, particle,
                    false, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, Math.min(24, broken * 3),
                    0.45, 0.45, 0.45, 0.05);
            if (blast) {
                player.playNotifySound(SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.45F, 1.35F);
            } else if (broken >= 4) {
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.25F);
            }
        }
    }

    static List<BlockPos> activeTargets(ServerPlayer player, MineManager.Chamber chamber, ActivePower power) {
        if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return List.of();

        BlockPos origin = hit.getBlockPos();
        if (!eligible(player, chamber, origin, null)) return List.of();
        Point center = point(origin);
        var targets = new LinkedHashSet<BlockPos>();
        switch (power) {
            case VOLCANIC_WAVE, FRACTURE -> {
                targets.add(origin);
                int radius = power == ActivePower.VOLCANIC_WAVE ? chamber.gear().stats(chamber.gearLevel()).radius() : 2;
                var axis = Axis.valueOf(hit.getDirection().getAxis().name());
                MiningPattern.area(center, axis, radius, p -> eligible(player, chamber, position(p), null))
                        .stream().map(GearMining::position).forEach(targets::add);
            }
            case STRIKE -> {
                var direction = hit.getDirection().getOpposite();
                for (int depth = 0; depth < 2; depth++) {
                    BlockPos pos = origin.relative(direction, depth);
                    if (!eligible(player, chamber, pos, null)) break;
                    targets.add(pos);
                }
            }
            case GEODE_BURST -> {
                return BlockPos.betweenClosedStream(origin.offset(-1, -1, -1), origin.offset(1, 1, 1))
                        .filter(pos -> pos.distManhattan(origin) <= 1 && MineEvents.allowed(player, pos)
                                && (pos.equals(origin) || isOre(player, chamber, pos)))
                        .map(BlockPos::immutable).sorted(Comparator.comparingInt(origin::distManhattan)).limit(4).toList();
            }
            case PLASMA_BORE -> {
                var direction = hit.getDirection().getOpposite();
                for (int depth = 0; depth < 4; depth++) {
                    BlockPos pos = origin.relative(direction, depth);
                    if (!eligible(player, chamber, pos, null)) break;
                    targets.add(pos);
                }
            }
            case ABYSSAL_CHAIN, DOMINO -> {
                if (!isOre(player, chamber, origin)) return List.of();
                targets.add(origin);
                var state = player.serverLevel().getBlockState(origin);
                int limit = power == ActivePower.ABYSSAL_CHAIN ? chamber.gear().stats(chamber.gearLevel()).chainLimit() : 4;
                MiningPattern.chain(center, limit, p -> eligible(player, chamber, position(p), state))
                        .stream().map(GearMining::position).forEach(targets::add);
            }
            case UNSTABLE -> {
                targets.add(origin);
                for (var direction : net.minecraft.core.Direction.values()) {
                    BlockPos pos = origin.relative(direction);
                    if (eligible(player, chamber, pos, null)) targets.add(pos);
                }
            }
            case QUANTUM_PULSE, SINGULARITY -> {
                int limit = power == ActivePower.QUANTUM_PULSE ? 8 : 6;
                return BlockPos.betweenClosedStream(origin.offset(-2, -2, -2), origin.offset(2, 2, 2))
                        .filter(pos -> pos.distManhattan(origin) <= 2 && MineEvents.allowed(player, pos)
                                && isOre(player, chamber, pos))
                        .map(BlockPos::immutable).sorted(Comparator.comparingInt(origin::distManhattan)).limit(limit).toList();
            }
            default -> { }
        }
        return List.copyOf(targets);
    }

    static boolean isOre(ServerPlayer player, MineManager.Chamber chamber, BlockPos pos) {
        var id = BuiltInRegistries.BLOCK.getKey(player.serverLevel().getBlockState(pos).getBlock());
        return (id.getPath().endsWith("_ore") || id.getPath().equals("ancient_debris"))
                && chamber.mine().generates(id.toString());
    }

    static void breakActive(ServerPlayer player, MineManager.Chamber chamber, List<BlockPos> points) {
        if (!EXPANDING.add(player.getUUID())) return;
        try {
            breakPoints(player, chamber, points);
        } finally {
            EXPANDING.remove(player.getUUID());
        }
    }

    private static int breakPoints(ServerPlayer player, MineManager.Chamber chamber, List<BlockPos> points) {
        int broken = 0;
        for (BlockPos target : points) {
            var round = Profile.of(player).round();
            if (round.used() >= round.capacity() || !MineManager.validLoan(player, player.getMainHandItem())) break;
            if (eligible(player, chamber, target, null) && player.gameMode.destroyBlock(target)) broken++;
        }
        return broken;
    }

    private static boolean eligible(ServerPlayer player, MineManager.Chamber chamber, BlockPos pos, BlockState match) {
        if (!MineEvents.allowed(player, pos)) return false;
        BlockState target = player.serverLevel().getBlockState(pos);
        return (match == null || target.is(match.getBlock()))
                && chamber.mine().generates(BuiltInRegistries.BLOCK.getKey(target.getBlock()).toString());
    }

    private static Axis normal(Vec3 look) {
        double x = Math.abs(look.x), y = Math.abs(look.y), z = Math.abs(look.z);
        if (y >= x && y >= z) return Axis.Y;
        return x >= z ? Axis.X : Axis.Z;
    }

    private static Axis across(Vec3 look, Axis normal) {
        return switch (normal) {
            case X -> Axis.Z;
            case Z -> Axis.X;
            case Y -> Math.abs(look.x) >= Math.abs(look.z) ? Axis.Z : Axis.X;
        };
    }

    private static Point point(BlockPos p) { return new Point(p.getX(), p.getY(), p.getZ()); }

    private static BlockPos position(Point p) { return new BlockPos(p.x(), p.y(), p.z()); }

    private GearMining() {}
}
