package br.com.mineflux.net;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.player.Profile;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Persiste uso aceito e aplica níveis só após confirmação na oficina. */
public final class GearMasteryService {
    public static void recordAcceptedBlock(ServerPlayer player, String gearId, int level, int accepted, long flux) {
        if(Gear.byId(gearId)==null||level<1||accepted<=0)return;
        Profile profile = Profile.of(player);
        Profile next = credit(profile,gearId,level,accepted,flux);
        if(next!=profile)Profile.save(player,next);
    }

    /** Pure projection so a real accepted manual block and its receipt can commit together. */
    public static Profile credit(Profile profile,String gearId,int level,int accepted,long flux){
        Gear gear = Gear.byId(gearId);
        if (gear == null || level < 1 || accepted <= 0) return profile;
        Map<String, Long> blocks = increment(profile.masteryBlocks(), gear.id, 1);
        Map<String, Long> ores = increment(profile.masteryOres(), gear.id, accepted);
        Map<String, Long> coins = increment(profile.masteryFlux(), gear.id, Math.max(0, flux));
        return profile.withMastery(profile.gear(), blocks, ores, coins);
    }

    /** The old manual-event amount: delta of finally stored resources, at the same PRE-MULTIPLIER prices. */
    public static Profile creditLot(Profile before,Profile after,int accepted,boolean manualValidLoan) {
        if(!manualValidLoan||accepted<=0)return after;
        long minedValue=0;
        for(var entry:after.round().resources().entrySet()){
            int gained=Math.max(0,entry.getValue()-before.round().resources().getOrDefault(entry.getKey(),0));
            minedValue=Economy.saturatedAdd(minedValue,Economy.saturatedMultiply(
                    Economy.PRICES.getOrDefault(entry.getKey(),0L),gained));
        }
        return credit(after,after.round().toolId(),after.round().toolLevel(),accepted,minedValue);
    }

    static boolean ready(Profile profile, Gear gear) {
        int next = profile.gear().level(gear) + 1;
        return next <= Gear.MAX_LEVEL && GearMastery.eligible(
                profile.masteryBlocks().getOrDefault(gear.id, 0L),
                profile.masteryOres().getOrDefault(gear.id, 0L),
                profile.masteryFlux().getOrDefault(gear.id, 0L), next);
    }

    static void confirm(ServerPlayer player, Gear gear) {
        Profile profile = Profile.of(player);
        if (gear == null || !ready(profile, gear) || profile.gear().level(gear) == 0) return;
        int current = profile.gear().level(gear);
        GearLoadout next = profile.gear().withLevel(gear, current + 1);
        if (next == profile.gear()) return;
        Profile.save(player, profile.withMastery(next, profile.masteryBlocks(), profile.masteryOres(), profile.masteryFlux()));
        player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1, player.getZ(), 18, .5, .6, .5, .08);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .8F, 1.2F);
    }

    private static Map<String, Long> increment(Map<String, Long> source, String id, long amount) {
        Map<String, Long> result = new HashMap<>(source);
        result.put(id, Economy.saturatedAdd(result.getOrDefault(id, 0L), amount));
        return Map.copyOf(result);
    }

    private GearMasteryService() {}
}
