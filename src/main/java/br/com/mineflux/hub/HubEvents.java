package br.com.mineflux.hub;

import br.com.mineflux.player.ProfileBoundary;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.core.Economy;
import br.com.mineflux.mine.MiningConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Regras do HUB: primeira entrada, modo aventura, proteção contra dano e queda. */
public final class HubEvents {
    public static void register(IEventBus bus) {
        ProfileBoundary.listen(bus,PlayerEvent.PlayerLoggedInEvent.class,HubEvents::onLogin);
        ProfileBoundary.listen(bus,LivingIncomingDamageEvent.class,HubEvents::onDamage);
        ProfileBoundary.listen(bus,PlayerInteractEvent.RightClickBlock.class,HubEvents::onUseBlock);
        ProfileBoundary.listen(bus,PlayerInteractEvent.EntityInteract.class,(PlayerInteractEvent.EntityInteract e)-> {
            if(e.getLevel() instanceof ServerLevel l&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(l)){e.setCanceled(true);return;}
            if (e.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame frame
                    && frame.getTags().contains("mineflux_nexus_gear_display")){
                if(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&e.getEntity() instanceof ServerPlayer p
                        && HubManager.inHub(p)&&HubManager.validManaged(p.serverLevel(),frame)){
                    var station=NexusInteractions.frame(frame);
                    if(station!=null)NexusInteractions.use(p,station);
                }
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);e.setCanceled(true);
            }
        });
        ProfileBoundary.listen(bus,net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e)-> {
            // Loading a historical entity in QA is inspection, not permission to delete it. Keep foreign/obsolete
            // entities in legacy physically intact; authorization validates identity independently on interaction.
            if(!br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.qa()&&e.getLevel() instanceof ServerLevel level
                    &&level.dimension()==HubManager.HUB&&HubManager.managed(e.getEntity())&&HubManager.isCurrentHub(level)
                    &&!HubManager.validManaged(level,e.getEntity()))e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,PlayerTickEvent.Post.class,HubEvents::onTick);
        ProfileBoundary.listen(bus,BlockEvent.BreakEvent.class,(BlockEvent.BreakEvent e)-> {
            if (e.getPlayer() instanceof ServerPlayer p && (br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(p.level())||
                    p.level().dimension()==HubManager.HUB && (!HubManager.inHub(p) || !p.isCreative()))) {
                e.setCanceled(true);
            }
        });
        ProfileBoundary.listen(bus,BlockEvent.EntityPlaceEvent.class,(BlockEvent.EntityPlaceEvent e)-> {
            if (e.getLevel() instanceof ServerLevel level && (br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(level)||
                    level.dimension() == HubManager.HUB && (!HubManager.isCurrentHub(level) || !(e.getEntity() instanceof ServerPlayer p && p.isCreative())))) {
                e.setCanceled(true);
            }
        });
        ProfileBoundary.listen(bus,PlayerInteractEvent.EntityInteractSpecific.class,(PlayerInteractEvent.EntityInteractSpecific e)->{
            if(e.getLevel() instanceof ServerLevel l&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(l))e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,PlayerInteractEvent.RightClickItem.class,(PlayerInteractEvent.RightClickItem e)->{
            if(e.getLevel() instanceof ServerLevel l&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(l))e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,PlayerInteractEvent.LeftClickBlock.class,(PlayerInteractEvent.LeftClickBlock e)->{
            if(e.getLevel() instanceof ServerLevel l&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(l))e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,net.neoforged.neoforge.event.entity.player.AttackEntityEvent.class,(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(p.level()))e.setCanceled(true);
        });
        ProfileBoundary.listen(bus,net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class,(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e)->{
            if(e.getLevel() instanceof ServerLevel l&&br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(l)){
                e.getAffectedBlocks().clear();e.getAffectedEntities().clear();
            }
        });
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if(br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(player.level()))HubManager.evacuateStaging(player);
        if (player.level().dimension()==HubManager.HUB) {
            boolean migrate = !HubManager.inHub(player);
            if(HubManager.ensureBuilt(player.server)==null) HubManager.heldTravel(player);
            else {
                var feet=player.blockPosition();
                if(migrate || player.serverLevel().getBlockState(feet.below()).isAir() || !player.serverLevel().getBlockState(feet).isAir() || !player.serverLevel().getBlockState(feet.above()).isAir())
                    HubManager.travel(player,HubLayout.Sector.PLAZA);
                if(!Profile.of(player).visited()) Profile.save(player,Profile.of(player).withVisited());
            }
        } else if (!MineManager.inMines(player) && !br.com.mineflux.trial.TrialService.protectedActivity(player) && !Profile.of(player).round().active() && !Profile.of(player).visited()) {
            HubManager.travel(player, HubLayout.Sector.PLAZA);
            if(HubManager.inHub(player)) Profile.save(player, Profile.of(player).withVisited());
        }
        MineManager.recover(player);
        applyGameMode(player);
        Profile.sync(player);
        br.com.mineflux.net.Curator.show(player, false);
    }

    /** HUB em aventura, minas em sobrevivência; o modo original volta ao sair. Criativo/espectador não mudam. */
    private static void applyGameMode(ServerPlayer player) {
        Profile profile = Profile.of(player);
        GameType mode = player.gameMode.getGameModeForPlayer();
        boolean sanctuary = br.com.mineflux.trial.TrialService.protectedActivity(player);
        boolean inside = sanctuary || HubManager.inHub(player) || MineManager.inMines(player);
        if (mode == GameType.CREATIVE || mode == GameType.SPECTATOR) {
            if (!inside && profile.previousMode() >= 0) Profile.save(player, profile.withPreviousMode(-1));
        } else if (inside) {
            GameType wanted = sanctuary || HubManager.inHub(player) ? GameType.ADVENTURE : GameType.SURVIVAL;
            if (profile.previousMode() < 0) Profile.save(player, profile.withPreviousMode(mode.getId()));
            if (mode != wanted) player.setGameMode(wanted);
        } else if (profile.previousMode() >= 0) {
            player.setGameMode(GameType.byId(profile.previousMode()));
            Profile.save(player, profile.withPreviousMode(-1));
        }
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && (HubManager.inHub(player)||br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(player.level()))
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if(br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(event.getLevel())){event.setCanceled(true);return;}
        if (event.getLevel().dimension() != HubManager.HUB) return;
        if(event.getLevel() instanceof ServerLevel l && !HubManager.isCurrentHub(l)) { event.setCanceled(true);return; }
        var pos = event.getPos();
        var station=br.com.mineflux.core.NexusStations.at(pos.getX(),pos.getY(),pos.getZ());
        if(station!=null){
            if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&event.getEntity() instanceof ServerPlayer p)
                NexusInteractions.use(p,station);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);return;
        }
        var lore=br.com.mineflux.core.NexusLore.at(pos.getX(),pos.getY(),pos.getZ());
        if(lore!=null && br.com.mineflux.registry.ModContent.isSeal(lore,event.getLevel().getBlockState(pos).getBlock())){
            if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&event.getEntity() instanceof ServerPlayer p
                    &&p.isAlive()&&!p.isSpectator()&&lore.near(p.getX(),p.getY(),p.getZ())){
                p.displayClientMessage(NexusInteractions.loreMessage(p,lore),false);
                p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.35F,1.25F);
                if(MiningConfig.hubParticleIntensity()>0)
                    p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,6,.3,.25,.3,.01);
            }
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);return;
        }
        var altar=br.com.mineflux.core.EvolutionSanctuary.at(pos.getX(),pos.getY(),pos.getZ());
        if(altar!=null){
            if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && p.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<=36){
                var progress=Profile.of(p).progression();
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("progression.mineflux.altar",
                        net.minecraft.network.chat.Component.translatable("progression.mineflux.path."+altar.path().id()),progress.nodesIn(altar.path()),8),true);
                br.com.mineflux.net.ProgressionService.show(p,true);
            }
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);return;
        }
        if (HubLayout.cardStandSlot(pos.getX(), pos.getY(), pos.getZ()) >= 0) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
        } else if (!event.getEntity().isCreative()) {
            event.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if(br.com.mineflux.hub.rebuild.Nexus42StagingRuntime.dimension(player.level())){
            HubManager.evacuateStaging(player);return;
        }
        // Cobre qualquer forma de entrar ou sair da dimensão (menu, atalho, renascimento).
        if (player.tickCount % 5 == 0) applyGameMode(player);
        if (player.level().dimension()!=HubManager.HUB) return;
        if (!HubManager.inHub(player)){ // Covers admin/other mods teleporting directly into a held layout.
            HubManager.travel(player,HubLayout.Sector.PLAZA);
            return;
        }
        if (player.getY() < HubLayout.FLOOR - 8) HubManager.travel(player, HubLayout.Sector.PLAZA);
        if(player.tickCount%40==0)HubManager.reconcile(player);
        ambient(player);
        discover(player);
        if (player.tickCount % 100 == 0) player.getFoodData().setFoodLevel(20);
    }

    private static void discover(ServerPlayer player) {
        if(player.tickCount%10!=0)return;
        int[][] sites=HubLayout.secretSites();long[] rewards={2500,5000,7500,15000};
        int x=player.getBlockX(),z=player.getBlockZ();
        int i=br.com.mineflux.core.HiddenNexusDiscovery.find(x,player.getBlockY(),z,player.isShiftKeyDown(),sites);
        if(i<0)return;
        if(HiddenNexusData.get(player.serverLevel()).claim(player.getUUID(),i)){
            Profile profile=Profile.of(player);
            Profile.save(player,profile.withCoins(Economy.saturatedAdd(profile.coins(),rewards[i])));
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.mineflux.secret_discovered",Economy.abbreviated(rewards[i])),true);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.65F,1.55F);
            player.serverLevel().sendParticles(player,ParticleTypes.END_ROD,false,x+.5,player.getY()+1,z+.5,18,.6,.8,.6,.03);
        }
    }

    private static void ambient(ServerPlayer player) {
        int intensity=MiningConfig.hubParticleIntensity();
        if(intensity>0 && player.tickCount%18==0){
            for(var a:br.com.mineflux.core.NexusAtmosphere.WATERFALLS){double dx=player.getX()-a[0],dz=player.getZ()-a[1];if(dx*dx+dz*dz<36*36)player.serverLevel().sendParticles(player,ParticleTypes.SPLASH,false,a[0]+.5,HubLayout.FLOOR-4,a[1]+.5,Math.min(6,intensity*2),.3,.7,.3,.02);}
        }
        HubLayout.Sector sector=HubLayout.Sector.at(player.getX(),player.getZ());
        HubLayout.Point point=sector.pos;
        double dx=player.getX()-point.x(),dz=player.getZ()-point.z();
        boolean nearEntrance=dx*dx+dz*dz<=24*24;
        boolean plaza=sector==HubLayout.Sector.PLAZA;
        // O pulso fica no vão do núcleo. O som continua ancorado na entrada da praça.
        if(intensity>0 && player.tickCount%(plaza?30:12)==0
                && (plaza ? Math.hypot(player.getX()-.5,player.getZ()-.5)<30 : nearEntrance)) {
            var particle=switch(sector) {
                case PLAZA -> ParticleTypes.ELECTRIC_SPARK;
                case MARKET -> ParticleTypes.END_ROD;
                case WORKSHOP -> ParticleTypes.SMOKE;
                case ARCHIVE -> ParticleTypes.WITCH;
                case PORTALS -> ParticleTypes.PORTAL;
                case EVOLUTION -> ParticleTypes.END_ROD;
            };
            if(plaza) player.serverLevel().sendParticles(player,particle,false,.5,HubLayout.FLOOR+5.5,.5,1,0,.1,0,0);
            else player.serverLevel().sendParticles(player,particle,false,point.x(),HubLayout.FLOOR+2.2,point.z(),intensity*2,2.0,1.1,2.0,0.01);
        }
        if(nearEntrance&&MiningConfig.hubAmbientSound()&&player.tickCount%240==0){
            var sound=switch(sector){
                case PLAZA -> SoundEvents.BEACON_AMBIENT;
                case WORKSHOP -> SoundEvents.ANVIL_USE;
                case MARKET -> SoundEvents.VILLAGER_AMBIENT;
                case ARCHIVE -> SoundEvents.AMETHYST_BLOCK_CHIME;
                case PORTALS -> SoundEvents.PORTAL_AMBIENT;
                case EVOLUTION -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            };
            player.playNotifySound(sound,SoundSource.AMBIENT,.12F,sector==HubLayout.Sector.WORKSHOP?.72F:1.15F);
        }
    }

    private HubEvents() {}
}
