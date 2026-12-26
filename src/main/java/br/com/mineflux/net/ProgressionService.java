package br.com.mineflux.net;

import br.com.mineflux.core.Balance;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionCatalog.Effect;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Regras autoritativas de XP, árvores de habilidades, melhorias e sinergias. */
public final class ProgressionService {
    public static final int OPEN=0, BUY_SKILL=1, BUY_UPGRADE=2, RESET=3;
    private static final Map<UUID,Map<String,Long>> COOLDOWNS=new HashMap<>();

    public static void showFromNpc(ServerPlayer player,boolean open) {
        if(!ServerActions.near(player,HubLayout.Role.PROGRESSION)) return;
        show(player,open);
    }

    /** Menu M é um ponto de entrada adicional; as ações continuam validadas pelo servidor e pelo HUB. */
    public static void show(ServerPlayer player,boolean open) {
        if(!player.isAlive()||player.isSpectator()||!HubManager.inHub(player)) return;
        Profile p=Profile.of(player);
        var state=p.progression();
        Synergy synergy=activeSynergy(p);
        String active=synergy==null?"":synergy.id;
        PacketDistributor.sendToPlayer(player,new Network.ProgressionView(p.coins(),state.level(),state.experience(),
                state.experienceForNextLevel(),state.skillPoints(),state.skills(),state.upgrades(),
                p.gear().active()==null?"":p.gear().active().id,p.cards().deck(),active,open));
    }

    public static void handle(ServerPlayer player,Network.ProgressionAction request) {
        if(!player.isAlive()||player.isSpectator()||!HubManager.inHub(player)) return;
        Profile profile=Profile.of(player);
        if(profile.round().active()) return;
        if(request.action()==OPEN){show(player,true);return;}
        ProgressionData data=profile.progression();
        Profile updated=profile;
        boolean changed=false;
        if(request.action()==BUY_SKILL){
            ProgressionCatalog.Node node=ProgressionCatalog.node(request.id());
            if(MiningAttributes.canLearn(data,node,profile.gear().active())){
                updated=profile.withProgression(data.buySkill(node.id()));
                changed=updated.progression()!=data;
            }
        } else if(request.action()==BUY_UPGRADE){
            ProgressionCatalog.Upgrade upgrade=ProgressionCatalog.upgrade(request.id());
            int current=data.upgradeLevel(request.id());
            if(upgrade!=null&&current==request.expectedLevel()&&current<upgrade.maxLevel()){
                long cost=upgrade.costAt(current);
                if(profile.coins()>=cost){
                    updated=profile.withCoins(profile.coins()-cost).withProgression(data.buyUpgrade(request.id()));
                    changed=updated.progression()!=data;
                } else player.displayClientMessage(Component.translatable("msg.mineflux.not_enough",Economy.abbreviated(cost)),true);
            }
        } else if(request.action()==RESET&&data.learnedSkillCount()>0){
            long cost=ProgressionCatalog.resetCost(data);
            if(profile.coins()>=cost){
                updated=profile.withCoins(profile.coins()-cost).withProgression(data.resetSkills());
                changed=updated.progression()!=data;
            } else player.displayClientMessage(Component.translatable("msg.mineflux.not_enough",Economy.abbreviated(cost)),true);
        }
        if(changed){
            Profile.save(player,updated);
            player.playNotifySound(SoundEvents.ANVIL_USE,SoundSource.PLAYERS,0.55F,request.action()==RESET?0.8F:1.35F);
        }
        show(player,false);
    }

    public static Profile awardMining(Profile profile,ServerPlayer player,int acceptedUnits,int mineId,br.com.mineflux.core.CardAlbum deck) {
        return awardMining(profile,player,acceptedUnits,mineId,deck,1);
    }
    public static Profile awardMining(Profile profile,ServerPlayer player,int acceptedUnits,int mineId,br.com.mineflux.core.CardAlbum deck,double aspect) {
        var grant=planMining(profile,acceptedUnits,mineId,deck,aspect);
        grant.notice(player);return grant.profile();
    }

    public static ExperienceGrant planMining(Profile profile,int acceptedUnits,int mineId,br.com.mineflux.core.CardAlbum deck,double aspect) {
        if(acceptedUnits<=0)return planExperience(profile,0);
        long xp=Balance.miningExperience(acceptedUnits,mineId,
                (1+deck.boundedBonus(br.com.mineflux.core.FluxCard.HIEROPHANT,.50))*aspect);
        return planExperience(profile,xp);
    }

    /** Calcula sem efeitos; feedback de confirmação só depois de persistir. */
    public record ExperienceGrant(Profile profile,int levels,long rewardCoins){
        public void notice(ServerPlayer player){
            if(levels<=0)return;
            player.displayClientMessage(Component.translatable("msg.mineflux.level_up",profile.progression().level(),
                    Economy.abbreviated(rewardCoins)),false);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,1.0F,1.1F);
            player.serverLevel().sendParticles(player,ParticleTypes.TOTEM_OF_UNDYING,false,
                    player.getX(),player.getY()+1,player.getZ(),28,.55,.8,.55,.12);
        }
    }
    public static ExperienceGrant planExperience(Profile profile,long xp){
        if(xp<=0)return new ExperienceGrant(profile,0,0);
        ProgressionData.Gain gain=profile.progression().gainExperience(xp);
        long coins=Economy.saturatedAdd(profile.coins(),gain.rewardCoins());
        return new ExperienceGrant(profile.withCoins(coins).withProgression(gain.state()),gain.levels(),gain.rewardCoins());
    }

    /** Compatibilidade da API. Transações internas novas usam planExperience e notice após o save. */
    public static Profile awardExperience(Profile profile,ServerPlayer player,long xp) {
        var grant=planExperience(profile,xp);grant.notice(player);return grant.profile();
    }

    public static Synergy activeSynergy(Profile profile) {
        return MiningAttributes.activeSynergy(profile.progression(),profile.gear(),profile.cards());
    }

    public static boolean tryActivateSynergy(ServerPlayer player,Synergy synergy,ProgressionData progression) {
        if(synergy==null) return false;
        long now=System.currentTimeMillis();
        double reduction=MiningAttributes.cooldownReduction(progression);
        long delay=(long)(10_000*(1-reduction));
        Map<String,Long> last=COOLDOWNS.computeIfAbsent(player.getUUID(),ignored->new HashMap<>());
        long previous=last.getOrDefault(synergy.id,Long.MIN_VALUE);
        if(previous!=Long.MIN_VALUE&&now-previous<delay)return false;
        last.put(synergy.id,now);
        return true;
    }

    public static int maximumCardSlots(ProgressionData data) {
        double bonus=data.upgradeBonus(Effect.CARD_SLOTS)+data.skillBonus(Effect.CARD_SLOTS);
        return (int)Math.clamp(6+Math.floor(bonus),6,12);
    }

    public static int maximumCardRarity(int playerLevel) { return ProgressionCatalog.maximumCardRarity(playerLevel); }

    private ProgressionService() {}
}
