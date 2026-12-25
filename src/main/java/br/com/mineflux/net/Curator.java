package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.CardScreen;
import br.com.mineflux.core.*;
import br.com.mineflux.player.Profile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;
import java.util.stream.IntStream;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Curator {
    private static final Codec<Integer> MODULE_ID = Codec.intRange(0, ToolModule.values().length);
    private static int moduleId(String id) {
        var module = ToolModule.byId(id);
        return module == null ? 0 : module.ordinal() + 1;
    }
    private static String moduleName(int id) { return id == 0 ? "" : ToolModule.values()[id - 1].id; }
    private static final Codec<Arsenal.ModuleSet> PREVIEW_MODULES = RecordCodecBuilder.create(i -> i.group(
            MODULE_ID.fieldOf("h").forGetter(set -> moduleId(set.head())),
            MODULE_ID.fieldOf("c").forGetter(set -> moduleId(set.core())),
            MODULE_ID.fieldOf("s").forGetter(set -> moduleId(set.socket()))
    ).apply(i, (h,c,s) -> new Arsenal.ModuleSet(moduleName(h),moduleName(c),moduleName(s))));
    private static final Codec<Double> METRIC_NUMBER = Codec.DOUBLE.validate(value ->
            Double.isFinite(value) && value >= 0 ? DataResult.success(value)
                    : DataResult.error(() -> "Métrica de prévia inválida"));
    private static final Codec<PresetComparison.Delta> PREVIEW_DELTA = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, BuildComparison.Metric.values().length - 1).fieldOf("m")
                    .forGetter(delta -> delta.metric().ordinal()),
            METRIC_NUMBER.fieldOf("b").forGetter(PresetComparison.Delta::before),
            METRIC_NUMBER.fieldOf("a").forGetter(PresetComparison.Delta::after),
            Codec.BOOL.fieldOf("cap").forGetter(PresetComparison.Delta::afterAtCap)
    ).apply(i, (m,b,a,cap) -> new PresetComparison.Delta(BuildComparison.Metric.values()[m],b,a,cap)));
    private static final Codec<PresetComparison.Preview> PREVIEW = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, FluxBuilds.SLOT_COUNT - 1).fieldOf("slot").forGetter(PresetComparison.Preview::slot),
            Codec.intRange(0, PresetComparison.Status.values().length - 1).fieldOf("status")
                    .forGetter(preview -> preview.status().ordinal()),
            PREVIEW_MODULES.fieldOf("modules").forGetter(PresetComparison.Preview::modules),
            PREVIEW_DELTA.listOf(0, BuildComparison.Metric.values().length).validate(changes ->
                    changes.stream().map(PresetComparison.Delta::metric).distinct().count()==changes.size()
                            ? DataResult.success(changes) : DataResult.error(() -> "Métrica de prévia repetida"))
                    .fieldOf("changes").forGetter(PresetComparison.Preview::changes)
    ).apply(i, (slot,status,modules,changes) -> new PresetComparison.Preview(slot,
            PresetComparison.Status.values()[status],modules,changes)));

    public record View(CardAlbum album,long coins,boolean open,int maxSlots,int maxRarity,boolean editable,
                       String activeSynergy,boolean canShop,List<PresetComparison.Preview> presets) implements CustomPacketPayload {
        public View { presets=List.copyOf(presets); }
        static final Type<View> TYPE=new Type<>(MineFlux.id("album"));
        public static final Codec<View> CODEC=RecordCodecBuilder.create(i->i.group(
                Profile.CARDS.fieldOf("album").forGetter(View::album),Codec.LONG.fieldOf("coins").forGetter(View::coins),
                Codec.BOOL.fieldOf("open").forGetter(View::open),
                Codec.intRange(3,12).fieldOf("maxSlots").forGetter(View::maxSlots),Codec.intRange(0,6).fieldOf("maxRarity").forGetter(View::maxRarity),
                Codec.BOOL.fieldOf("editable").forGetter(View::editable),Codec.STRING.fieldOf("activeSynergy").forGetter(View::activeSynergy),
                Codec.BOOL.fieldOf("canShop").forGetter(View::canShop),
                PREVIEW.listOf(0,FluxBuilds.SLOT_COUNT).validate(previews ->
                        previews.stream().map(PresetComparison.Preview::slot).distinct().count()==previews.size()
                                ? DataResult.success(previews) : DataResult.error(() -> "Espaço de prévia repetido"))
                        .fieldOf("presets").forGetter(View::presets)
        ).apply(i,View::new));
        public Type<View> type(){return TYPE;}
    }
    public record Reveal(FluxCard card,boolean shadow) implements CustomPacketPayload {
        static final Type<Reveal> TYPE=new Type<>(MineFlux.id("arcana_reveal"));
        static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.FriendlyByteBuf,Reveal> CODEC=
                net.minecraft.network.codec.StreamCodec.of((buf,value)->{buf.writeEnum(value.card());buf.writeBoolean(value.shadow());},
                        buf->new Reveal(buf.readEnum(FluxCard.class),buf.readBoolean()));
        public Type<Reveal> type(){return TYPE;}
    }
    public record Request(int action,int card,long revision) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(MineFlux.id("album_action"));
        static final Codec<Request> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.intRange(0,CardAlbum.Action.values().length-1).fieldOf("action").forGetter(Request::action),
                Codec.intRange(0,FluxCard.values().length-1).fieldOf("card").forGetter(Request::card),
                Codec.LONG.fieldOf("revision").forGetter(Request::revision)).apply(i,Request::new));
        public Type<Request> type(){return TYPE;}
    }
    public record BuildRequest(int action,int slot,long revision) implements CustomPacketPayload {
        static final Type<BuildRequest> TYPE=new Type<>(MineFlux.id("build_action"));
        static final Codec<BuildRequest> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.intRange(0,2).fieldOf("action").forGetter(BuildRequest::action),
                Codec.intRange(0,FluxBuilds.SLOT_COUNT-1).fieldOf("slot").forGetter(BuildRequest::slot),
                Codec.LONG.fieldOf("revision").forGetter(BuildRequest::revision)).apply(i,BuildRequest::new));
        public Type<BuildRequest> type(){return TYPE;}
    }
    public static void show(ServerPlayer p,boolean open) {
        Profile profile=Profile.of(p);
        var synergy=ProgressionService.activeSynergy(profile);
        int maxSlots=ProgressionService.maximumCardSlots(profile.progression());
        List<PresetComparison.Preview> presets=IntStream.range(0,FluxBuilds.SLOT_COUNT)
                .mapToObj(slot -> PresetComparison.preview(slot,profile.gear(),profile.cards(),profile.progression(),
                        maxSlots,profile.masteryBlocks(),gear -> Workshop.meetsRequirements(profile,gear)))
                .filter(java.util.Objects::nonNull).toList();
        PacketDistributor.sendToPlayer(p,new View(profile.cards(),profile.coins(),open,maxSlots,
                ProgressionService.maximumCardRarity(profile.progression().level()),
                !profile.round().active(),synergy==null?"":synergy.id,ServerActions.near(p,HubLayout.Role.CURATOR),presets));
    }
    public record Open() implements CustomPacketPayload {
        static final Type<Open> TYPE=new Type<>(MineFlux.id("album_open"));
        static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf,Open> CODEC=
                net.minecraft.network.codec.StreamCodec.unit(new Open());
        public Type<Open> type(){return TYPE;}
    }
    public record Move(int operation,int source,int target,String card,long revision) implements CustomPacketPayload {
        static final Type<Move> TYPE=new Type<>(MineFlux.id("album_move"));
        static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.FriendlyByteBuf,Move> CODEC=
                net.minecraft.network.codec.StreamCodec.of((buf,p)->{buf.writeVarInt(p.operation());buf.writeVarInt(p.source());
                    buf.writeVarInt(p.target());buf.writeUtf(p.card(),32);buf.writeVarLong(p.revision());},
                    buf->new Move(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readUtf(32),buf.readVarLong()));
        public Type<Move> type(){return TYPE;}
    }
    private static void move(ServerPlayer player,Move request){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        if(br.com.mineflux.trial.TrialService.inTrial(player))return;
        Profile profile=Profile.of(player);CardAlbum album=profile.cards();CardAlbum next=album;
        if(!profile.round().active()&&request.revision()==album.revision()){
            int limit=Math.min(album.slots(),ProgressionService.maximumCardSlots(profile.progression()));
            switch(request.operation()){
                case 0 -> next=album.moveToDeck(request.card(),request.target(),ProgressionService.maximumCardSlots(profile.progression()),request.revision());
                case 1 -> {
                    if(request.source()<limit&&(request.target()==-1||request.target()<limit))
                        next=album.moveDeck(request.source(),request.target(),request.revision());
                }
                case 2 -> next=album.quickToggle(request.card(),ProgressionService.maximumCardSlots(profile.progression()),request.revision());
                case 3 -> next=album.clearDeck(request.revision());
                default -> { }
            }
            if(next.deck().size()>limit)next=album;
            if(next!=album)Profile.save(player,profile.withCards(next,0));
        }
        show(player,false);
    }
    private static void build(ServerPlayer player,BuildRequest request) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        Profile profile=Profile.of(player);
        CardAlbum album=profile.cards();
        FluxBuilds builds=album.builds();
        if(profile.round().active()||!br.com.mineflux.hub.HubManager.inHub(player)
                ||!ServerActions.near(player,HubLayout.Role.CURATOR)
                ||request.revision()!=builds.revision()) {
            if(request.revision()!=builds.revision())
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.stale"),true);
            show(player,false);
            return;
        }
        FluxBuilds nextBuilds=builds;
        if(request.action()==0) {
            nextBuilds=builds.save(request.slot(),profile.gear(),album,request.revision());
            if(nextBuilds!=builds) Profile.save(player,profile.withCards(album.withBuilds(nextBuilds),0));
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.saved",
                    request.slot()+1),true);
        } else if(request.action()==1) {
            FluxBuilds.Applied applied=builds.apply(request.slot(),profile.gear(),album,
                    ProgressionService.maximumCardSlots(profile.progression()),request.revision());
            if(applied==null) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.invalid"),true);
            } else {
                Gear selected=applied.gear().active();
                if(selected!=null&&!Workshop.meetsRequirements(profile,selected)) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.locked"),true);
                } else if(applied.gear().arsenal().wideHeadLocked(selected,profile.masteryBlocks())) {
                    player.displayClientMessage(Workshop.wideHeadProgress(profile,selected),true);
                } else if(!applied.gear().equals(profile.gear())||applied.album()!=album) {
                    Profile next=profile.withGear(applied.gear(),0).withCards(applied.album(),0);
                    Profile.save(player,next);
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.applied",
                            request.slot()+1),true);
                } else {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.applied",
                            request.slot()+1),true);
                }
            }
        } else if(request.action()==2) {
            nextBuilds=builds.clear(request.slot(),request.revision());
            if(nextBuilds!=builds) {
                Profile.save(player,profile.withCards(album.withBuilds(nextBuilds),0));
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("build.mineflux.deleted",
                        request.slot()+1),true);
            }
        }
        show(player,false);
    }
    private static void useStand(ServerPlayer player, Request request) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return;
        Profile profile = Profile.of(player);
        var album = profile.cards();
        if (profile.round().active() || player.isSpectator()) return;
        if (!br.com.mineflux.hub.HubManager.inHub(player)) return;
        if (request.revision() != album.revision()) {
            show(player, false);
            return;
        }
        var hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !(hit instanceof net.minecraft.world.phys.BlockHitResult block)) return;
        var pos = block.getBlockPos();
        int slot = HubLayout.cardStandSlot(pos.getX(), pos.getY(), pos.getZ());
        if (slot < 0 || slot != request.card()) return;
        long now = player.serverLevel().getGameTime();
        boolean locked=now<player.getPersistentData().getLong("minefluxWallRevealUntil");
        var pedestal=ArcanaPedestalFlow.inspect(slot,album,true,profile.coins(),
                locked?0:ArcanaPedestalFlow.REVEAL_TICKS);
        if(pedestal.cue()==ArcanaPedestalFlow.Cue.REVEALING){
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("wall.mineflux.revealing"),true);
            return;
        }
        if(locked)return;
        if(pedestal.cue()==ArcanaPedestalFlow.Cue.SHORT_COINS){
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("wall.mineflux.need_coins",pedestal.value()),true);
            return;
        }
        var action=pedestal.action();
        if(action==null || request.action()!=action.ordinal())return;
        FluxCard card=action==CardAlbum.Action.OPEN?FluxCard.EXPANSION:FluxCard.byId(album.pending().get(slot));
        CardAlbum.Change change = change(player, profile, action, card, album.revision());
        if (change.album() != album) {
            var stand=br.com.mineflux.core.ArcanaPavilion.drawStands().get(slot);
            br.com.mineflux.registry.ServiceBlock.engage(player.serverLevel(),stand.x(),stand.y()+1,stand.z());
            player.getPersistentData().putLong("minefluxWallRevealUntil", now + ArcanaPedestalFlow.REVEAL_TICKS);
            if (action == CardAlbum.Action.CHOOSE) {
                boolean equipped = change.album().equipped(card) > album.equipped(card);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        equipped ? "wall.mineflux.equipped" : "wall.mineflux.saved", card.title), true);
            }
            player.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, action == CardAlbum.Action.OPEN ? 0.9F : 1.4F);
        }
        show(player, false);
    }

    private static CardAlbum.Change change(ServerPlayer player, Profile profile,
            CardAlbum.Action action, FluxCard card, long revision) {
        var change = profile.cards().change(action, card, profile.coins(), revision, player.getRandom()::nextInt,
                ProgressionService.maximumCardSlots(profile.progression()),
                ProgressionService.maximumCardRarity(profile.progression().level()));
        if (change.album() != profile.cards()) {
            if (action == CardAlbum.Action.CHOOSE || action == CardAlbum.Action.BUY) {
                double roll=player.getRandom().nextDouble();
                boolean shadow=roll<ArcanaAspect.SHADOW_CHANCE;
                var revealed=change.album().reveal(card,roll);
                change=new CardAlbum.Change(revealed,change.cost(),change.revealed());
                Profile.save(player,profile.withCards(revealed,change.cost()));
                PacketDistributor.sendToPlayer(player,new Reveal(card,shadow));
                var name=net.minecraft.network.chat.Component.translatable("gui.mineflux.arcana.name."+card.id());
                var announcement=shadow
                        ?net.minecraft.network.chat.Component.translatable("card.mineflux.announce.shadow",name,
                                net.minecraft.network.chat.Component.translatable("gui.mineflux.arcana.shadow."+card.id()))
                        :net.minecraft.network.chat.Component.translatable("card.mineflux.announce.light",name);
                player.displayClientMessage(announcement.withColor(shadow?0xE879F9:0xFFD773),false);
                player.serverLevel().sendParticles(player,shadow?net.minecraft.core.particles.ParticleTypes.WITCH:net.minecraft.core.particles.ParticleTypes.END_ROD,false,
                        player.getX(),player.getY()+1,player.getZ(),card.rarity==6?64:24,.55,.8,.55,.08);
                player.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.8F,shadow?.55F:card.rarity==6?1.1F:1.5F);
            } else Profile.save(player, profile.withCards(change.album(), change.cost()));
        }
        return change;
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(View.TYPE,ByteBufCodecs.fromCodec(View.CODEC),(v,ctx)->CardScreen.receive(v));
        registrar.playToClient(Reveal.TYPE,Reveal.CODEC,(v,ctx)->br.com.mineflux.client.ArcanaReveal.receive(v.card(),v.shadow()));
        registrar.playToServer(Open.TYPE,Open.CODEC,(r,ctx)->{if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.isAlive()&&!p.isSpectator())show(p,true);});
        registrar.playToServer(Move.TYPE,Move.CODEC,(r,ctx)->{if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.isAlive()&&!p.isSpectator())move(p,r);});
        registrar.playToServer(BuildRequest.TYPE,ByteBufCodecs.fromCodec(BuildRequest.CODEC),(r,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.isAlive()&&!p.isSpectator())build(p,r);
        });
        registrar.playToServer(Request.TYPE,ByteBufCodecs.fromCodec(Request.CODEC),(r,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)) || !p.isAlive() || p.isSpectator()) return;
            Profile profile=Profile.of(p);
            if(profile.round().active()) return;
            CardAlbum.Action action = CardAlbum.Action.values()[r.action()];
            if (action == CardAlbum.Action.OPEN || action == CardAlbum.Action.CHOOSE) {
                useStand(p, r);
                return;
            }
            if (!ServerActions.near(p,HubLayout.Role.CURATOR)) return;
            change(p, profile, action, FluxCard.values()[r.card()], r.revision());
            show(p, false);
        });
    }
    private Curator() {}
}
