package br.com.mineflux.mine;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MiningPattern;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.player.Profile;
import java.util.HashSet;
import java.util.LinkedHashSet;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionCatalog.Effect;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Quebras adicionais entram pelo mesmo GameMode e passam pelas proteções e pela coleta normal. */
final class GearMining {
    private static final Set<UUID> EXPANDING = new HashSet<>();

    static void expand(ServerPlayer player, MineManager.Chamber chamber, BlockPos origin, BlockState state,
                       ProgressionCatalog.Synergy synergy) {
        Gear gear = chamber.gear();
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!chamber.mine().generates(id)
                || !EXPANDING.add(player.getUUID())) return;

        int broken = 0;
        boolean blast = false;
        try {
            Point center = new Point(origin.getX(), origin.getY(), origin.getZ());
            var deck=chamber.deck();
            var progression=Profile.of(player).progression();
            double areaBoost=1+progression.skillBonus(Effect.AREA);
            double chainBoost=1+progression.skillBonus(Effect.CHAIN);
            int radius=(int)Math.min(3,Math.ceil((gear==Gear.VOLCANIC ? gear.stats(chamber.gearLevel()).radius()+1 : 1)
                    *deck.factor(FluxCard.FRACTURE)*areaBoost)-1);
            int chain=(int)Math.min(32,Math.ceil((gear==Gear.ABYSSAL ? gear.stats(chamber.gearLevel()).chainLimit()+1 : 1)
                    *deck.factor(FluxCard.DOMINO)*chainBoost)-1);
            if(synergy==ProgressionCatalog.Synergy.ERUPTION) radius=Math.min(3,radius+1);
            if(synergy==ProgressionCatalog.Synergy.ABYSSAL_COLLAPSE) chain=Math.min(32,chain+synergy.extraChain);
            var points=new LinkedHashSet<Point>();
            if(radius>0) points.addAll(MiningPattern.area(center,normal(player.getLookAngle()),radius,
                    p -> eligible(player,chamber,position(p),null)));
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
            for (Point point : points) {
                var round = Profile.of(player).round();
                if (round.used() >= round.capacity() || !MineManager.validLoan(player, player.getMainHandItem())) break;
                BlockPos target = position(point);
                if (eligible(player, chamber, target, null)
                        && player.gameMode.destroyBlock(target)) broken++;
            }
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

    private static BlockPos position(Point p) { return new BlockPos(p.x(), p.y(), p.z()); }

    private GearMining() {}
}
