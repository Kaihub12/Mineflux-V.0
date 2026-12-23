package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionOverview;
import br.com.mineflux.core.ExpeditionOverview.Stage;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.StrataSample;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

final class GuideScreen extends Screen {
    private static final Component PATCH_NOTES = Component.translatable("guide.mineflux.patch_notes");
    static final String RESUME_KEY="guide.mineflux.resume.";

    private record ResumeAction(ExpeditionGuide.Action action, Stage stage, String roundId) {}
    private final Screen parent;
    private final List<Component> history;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private enum Control { NOTES, SUMMARY, BRIEFING, CARDS, WORKSHOP, CURATOR, TERMINAL, ACTION, DETAIL, PREVIOUS, NEXT, DONE }
    private enum View {
        NOTES(Control.NOTES,0), OVERVIEW(Control.SUMMARY,1), ROUTE(Control.SUMMARY,1),
        BRIEFING(Control.BRIEFING,2), CARDS(Control.CARDS,3);
        final Control control;
        final int tabIndex;
        View(Control control,int tabIndex){this.control=control;this.tabIndex=tabIndex;}
    }
    private static final int TAB_COUNT=4;
    private record FieldArcana(boolean inMine, ActivePower power) {}
    private enum BriefContext { OUTSIDE, SYNC, OTHER_MINE, ACTIVE_IRON, ENDING }
    private record BriefState(BriefContext context,int vein,int zone,int strata) {}
    private final EnumMap<Control,FluxButton> controls = new EnumMap<>(Control.class);
    private Control focusAfterUpdate;
    private boolean refreshQueued;
    private static final List<NexusNavigation.Target> PREPARATIONS=List.of(NexusNavigation.Target.WORKSHOP,
            NexusNavigation.Target.CURATOR,NexusNavigation.Target.TERMINAL);
    private static ExpeditionGuide.Preparation markedPreparation;
    private View view;
    private FieldArcana shownArcana;
    private BriefState shownBriefing;
    private ExpeditionGuide.Guidance guidance;
    private ExpeditionOverview.Plan shownOverview;
    private ResumeAction shownAction;
    private record GalleryAdvice(MineAccessPlan.Entry next,MineAccessPlan.Entry suggested) {}
    private GalleryAdvice displayedGalleryAdvice;
    private static final int MINE_COUNT=MineLayout.Mine.values().length;
    private static Network.MineState plannedState;
    private static int plannedLevel,plannedUnlocked;
    private static long plannedCoins;
    private static GalleryAdvice cachedGalleryAdvice;
    private int page;
    private int pageSize;
    private GuideLayout.Help layout;

    GuideScreen(Screen parent, boolean tutorial) {
        super(tutorial?Component.translatable(RESUME_KEY+"open"):PATCH_NOTES);
        this.parent = parent;
        view=tutorial?View.OVERVIEW:View.NOTES;
        history = readHistory();
    }

    private static List<Component> readHistory() {
        var id = MineFlux.id("changelog.md");
        try (var reader = net.minecraft.client.Minecraft.getInstance().getResourceManager().openAsReader(id)) {
            return reader.lines().filter(line -> !line.equals("# Changelog")).<Component>map(line -> {
                if (line.startsWith("## ")) return Component.literal(line.substring(3)).withColor(0x67E8F9);
                return Component.literal(line.replace("`", ""));
            }).toList();
        } catch (IOException | java.io.UncheckedIOException error) {
            return List.of(Component.translatable("guide.mineflux.history_missing"));
        }
    }

    @Override
    protected void init() {
        lines.clear();
        controls.clear();
        guidance = currentGuidance(minecraft);
        var state=ClientHandlers.mining;
        var round=state==null?null:state.round();
        boolean overview=view==View.OVERVIEW;
        boolean tutorial=view==View.ROUTE;
        boolean canMark=tutorial&&canMark(minecraft,round);
        shownAction=resumeAction(guidance,round);
        boolean hasAction=tutorial&&shownAction.action()!=ExpeditionGuide.Action.NONE;
        layout=GuideLayout.help(width,height,canMark,hasAction||overview);
        pageSize=layout.pageSize();
        displayedGalleryAdvice=canMark?galleryAdvice(ClientHandlers.mining):null;
        List<Component> content=new ArrayList<>();
        if(overview){
            shownOverview=overviewPlan(guidance,state);
            content.add(overview("stage",resumeText(guidance)).copy().withColor(0x67E8F9));
            content.add(overviewText(shownOverview));
            content.add(Component.empty());
            content.add(Component.translatable("guide.mineflux.controls.title").withColor(0x67E8F9));
            for(var key : ClientSetup.guideNavigationKeys())
                content.add(Component.translatable("guide.mineflux.controls.row",
                        Component.translatable(key.getName()),
                        key.isUnbound()?Component.translatable("guide.mineflux.controls.unbound"):key.getTranslatedKeyMessage()));
            content.add(Component.translatable("guide.mineflux.controls.settings"));
        }else if(tutorial){
            content.add(resumeText(guidance).copy().withColor(0x67E8F9));
            if(canMark&&guidance.route()==ExpeditionGuide.Route.PREPARE_TERMINAL){
                var suggested=displayedGalleryAdvice==null?null:displayedGalleryAdvice.suggested();
                content.add(suggested==null?Component.translatable("guide.mineflux.portal.none"):portalInstruction(suggested));
                if(suggested!=null&&!suggested.readyToEnter())content.add(Component.translatable("guide.mineflux.portal.may_unlock"));
            }
            content.add(guidanceText(guidance));
            var stage=ExpeditionOverview.stage(guidance);
            if(stage==Stage.IRON || stage==Stage.ACTIVE&&round!=null&&round.mine()==MineLayout.Mine.IRON.ordinal())
                content.add(briefing("route_hint",briefing("tab")));
            if(!ImpactEffects.minimap()&&(stage==Stage.IRON||stage==Stage.PENDING||canMark))
                content.add(Component.translatable("guide.mineflux.prep.map_off"));
            if(canMark){
                var next=displayedGalleryAdvice==null?null:displayedGalleryAdvice.next();
                if(next!=null&&(guidance.route()==ExpeditionGuide.Route.AFTER_SALE
                        ||(guidance.route()==ExpeditionGuide.Route.PREPARE_TERMINAL
                        &&!next.equals(displayedGalleryAdvice.suggested()))))content.add(nextStatus(next));
            }
            content.addAll(List.of(Component.empty(),
                    ClientSetup.extractionKeyBound()?Component.translatable("guide.mineflux.step_hub", ClientSetup.hubKey(),
                            minecraft.options.keyUse.getTranslatedKeyMessage()):Component.translatable("guide.mineflux.step_hub.walk"),
                    Component.empty(), ClientSetup.menuKeyBound()?Component.translatable("guide.mineflux.step_portal", ClientSetup.menuKey()):Component.translatable("guide.mineflux.step_portal.walk"),
                    Component.empty(), ClientSetup.receiptKeyBound()?Component.translatable("guide.mineflux.step_mine", ClientSetup.roundKey()):Component.translatable("guide.mineflux.step_mine.walk"),
                    Component.empty(), ClientSetup.receiptKeyBound()?Component.translatable("guide.mineflux.step_sell", ClientSetup.roundKey()):Component.translatable("guide.mineflux.step_sell.walk"),
                    Component.empty(), Component.translatable("guide.mineflux.step_upgrade")));
        }else if(view==View.CARDS){
            shownArcana=fieldArcana(minecraft);
            content=arcanaContent(minecraft,shownArcana);
        }else if(view==View.BRIEFING){
            shownBriefing=briefState(minecraft);
            content=briefingContent(minecraft,shownBriefing);
        }else content=history;
        for (Component line : content) {
            if (line.getString().isEmpty()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(line,layout.textWidth()));
        }
        page=GuideLayout.page(page,lines.size(),pageSize);
        tabButton(View.NOTES,PATCH_NOTES,briefing("tab_notes"),PATCH_NOTES);
        tabButton(View.OVERVIEW,overview("tab"),overview("tab_short"),overview("tab"));
        tabButton(View.BRIEFING,briefing("title"),briefing("tab"),briefing("title"));
        tabButton(View.CARDS,arcana("tab"),arcana("tab"),arcana("title"));
        if(canMark){
            var marked=preparationFor(round);
            String receiptId=round.id();
            for(int i=0;i<PREPARATIONS.size();i++){
                var target=PREPARATIONS.get(i);
                var name=Component.translatable("guide.mineflux.prep."+target.name().toLowerCase(Locale.ROOT));
                Component label=marked!=null&&marked.target()==target
                        ?Component.translatable("guide.mineflux.prep.marked",name):name;
                button(Control.valueOf(target.name()),layout.auxiliary(i),label,()->choosePreparation(receiptId,target),true)
                        .setTooltip(Tooltip.create(label));
            }
        }
        var footer=layout.footer();
        if(overview||hasAction){
            var rect=layout.compact()?layout.auxiliary(layout.auxiliaryCount()-1):footer.action();
            if(overview){
                var label=overview("details");
                button(Control.DETAIL,rect,font.width(label)>rect.width()-4?overview("details_short"):label,
                        ()->tab(View.ROUTE),true).setTooltip(Tooltip.create(label));
            }else{
                var action=shownAction;
                button(Control.ACTION,rect,Component.translatable(actionKey(action,rect.width()>=98)),()->request(action),true)
                        .setTooltip(Tooltip.create(Component.translatable(actionKey(action,true))));
            }
        }
        button(Control.PREVIOUS,footer.previous(),Component.literal("<"),()->move(-1,Control.PREVIOUS),page>0);
        button(Control.NEXT,footer.next(),Component.literal(">"),()->move(1,Control.NEXT),page+1<pageCount());
        button(Control.DONE,footer.done(),overview("back"),this::onClose,true);
        var keep=focusAfterUpdate==null?null:controls.get(focusAfterUpdate);
        if(keep!=null&&!keep.active&&(focusAfterUpdate==Control.NEXT||focusAfterUpdate==Control.PREVIOUS))
            keep=controls.get(focusAfterUpdate==Control.NEXT?Control.PREVIOUS:Control.NEXT);
        if(keep==null||!keep.active)keep=controls.get(view.control);
        focusAfterUpdate=null;
        setInitialFocus(keep);
    }

    private static Component arcana(String key,Object... args){
        return Component.translatable("guide.mineflux.arcana."+key,args);
    }

    /** A seleção exibida é a da rodada atual, não a última prévia vista no Pavilhão. */
    private static FieldArcana fieldArcana(Minecraft mc){
        boolean inMine=mc.level!=null&&mc.level.dimension()==MineManager.MINES;
        var state=ClientHandlers.mining;
        var powers=ClientHandlers.powers;
        ActivePower selected=inMine&&state!=null&&state.round().active()&&powers!=null
                &&state.round().id().equals(powers.round())?powers.card():null;
        return new FieldArcana(inMine,selected);
    }

    private static List<Component> arcanaContent(Minecraft mc,FieldArcana state){
        var use=mc.options.keyUse.getTranslatedKeyMessage();
        var album=ClientSetup.CARD_INVENTORY_KEY.getTranslatedKeyMessage();
        var power=ClientSetup.cardPowerKey();
        var sneak=mc.options.keyShift.getTranslatedKeyMessage();
        var content=new ArrayList<Component>();
        content.add(arcana("title").copy().withColor(0x67E8F9));
        if(state.inMine()){
            if(state.power()==null)content.add(arcana("sync"));
            else if(state.power()==ActivePower.NONE)content.add(arcana("no_manual"));
            else content.add(arcana("selected",Component.translatable(state.power().nameKey())));
            content.add(arcana("activate",power));
            content.add(arcana("switch_power",sneak,power));
            content.add(Component.empty());
        }
        content.add(arcana("optional"));
        content.add(Component.empty());
        content.add(arcana("choose",use));
        content.add(arcana("deck",album));
        content.add(Component.empty());
        content.add(arcana("observe"));
        if(!state.inMine()){
            content.add(arcana("activate",power));
            content.add(arcana("switch_power",sneak,power));
        }
        return content;
    }

    private static Component briefing(String key,Object... args){
        return Component.translatable("guide.mineflux.briefing."+key,args);
    }

    /** Veia e Amostra vêm no mesmo snapshot da rodada. Nenhuma oferta é inventada pelo cliente. */
    private static BriefState briefState(Minecraft mc){
        var state=ClientHandlers.mining;
        if(mc.level==null||mc.level.dimension()!=MineManager.MINES)
            return new BriefState(BriefContext.OUTSIDE,0,-1,0);
        if(state==null||!state.round().active())return new BriefState(BriefContext.SYNC,0,-1,0);
        if(state.secondsLeft()<=0)return new BriefState(BriefContext.ENDING,0,-1,0);
        if(state.round().mine()!=MineLayout.Mine.IRON.ordinal())return new BriefState(BriefContext.OTHER_MINE,0,-1,0);
        int vein=state.veinStatus();
        int zone=vein==FerroUnstableVein.HUD_OFFERED?state.dynamicZone()
                :vein==FerroUnstableVein.HUD_IN_PROGRESS?state.veinZone():-1;
        return new BriefState(BriefContext.ACTIVE_IRON,vein,zone,state.strataSample());
    }

    private static List<Component> briefingContent(Minecraft mc,BriefState state){
        var sneak=mc.options.keyShift.getTranslatedKeyMessage();
        var use=mc.options.keyUse.getTranslatedKeyMessage();
        var content=new ArrayList<Component>();
        content.add(briefing("title").copy().withColor(0x67E8F9));
        switch(state.context()){
            case OUTSIDE -> { }
            case SYNC -> content.add(briefing("sync"));
            case ENDING -> content.add(briefing("ending"));
            case OTHER_MINE -> content.add(briefing("other_mine"));
            case ACTIVE_IRON -> {
                switch(state.vein()){
                    case FerroUnstableVein.HUD_OFFERED -> content.add(briefing("live_offer",sneak,use));
                    case FerroUnstableVein.HUD_IN_PROGRESS -> content.add(briefing("live_in_progress"));
                    case FerroUnstableVein.HUD_STABILIZED -> content.add(briefing("live_stable"));
                    default -> content.add(briefing("live_base"));
                }
                if(state.zone()>=0&&state.zone()<4)content.add(briefing("live_zone",
                        Component.translatable(MineDynamics.zoneNameKey(state.zone()))));
                if(StrataSample.complete(state.strata()))content.add(briefing("live_seal"));
                else{
                    var band=StrataSample.nextMissingBand(state.strata());
                    if(band!=null)content.add(briefing("live_band",StrataSample.count(state.strata()),band.minY(),band.maxY()));
                }
            }
        }
        content.add(Component.empty());
        content.add(briefing("common_title").copy().withColor(0x67E8F9));
        content.add(briefing("common"));
        content.add(Component.empty());
        content.add(briefing("vein_title").copy().withColor(0x67E8F9));
        content.add(briefing("accept",sneak,use));
        content.add(briefing("mine_vein",FerroUnstableVein.ORE_BLOCKS));
        content.add(briefing("exit_vein",FerroUnstableVein.BONUS));
        content.add(Component.empty());
        content.add(briefing("sample_title").copy().withColor(0x67E8F9));
        content.add(briefing("sample",Component.translatable("gui.mineflux.mineplan.brief.open"),
                Component.translatable("gui.mineflux.mineplan.brief.sample"),
                Component.translatable("gui.mineflux.mineplan.brief.start_sample")));
        content.add(briefing("seal"));
        return content;
    }

    private void tabButton(View target,Component label,Component shortLabel,Component description){
        var box=tabBox(target);
        var visible=font.width(label)>box.width()-4?shortLabel:label;
        button(target.control,box,visible,()->tab(target),true).setTooltip(Tooltip.create(description));
    }

    private GuideLayout.Rect tabBox(View target){
        var first=layout.tab(0);
        var last=layout.tab(1);
        int gap=3,index=target.tabIndex;
        int width=Math.max(TAB_COUNT,last.right()-first.x()-(TAB_COUNT-1)*gap);
        int start=width*index/TAB_COUNT,end=width*(index+1)/TAB_COUNT;
        return new GuideLayout.Rect(first.x()+index*gap+start,first.y(),end-start,first.height());
    }

    static ExpeditionGuide.Guidance currentGuidance(Minecraft mc){
        var player=mc.player;
        var level=mc.level;
        var state=ClientHandlers.mining;
        if(player==null || level==null)return ExpeditionGuide.resolve(ExpeditionGuide.Place.HUB,null,0,0);
        var place=level.dimension()==HubManager.HUB?ExpeditionGuide.Place.HUB
                :level.dimension()==MineManager.MINES?ExpeditionGuide.Place.MINE:ExpeditionGuide.Place.OTHER;
        var round=state==null?null:state.round();
        var marked=canMark(mc,round)?preparationFor(round):null;
        var gallery=marked==null||marked.target()!=NexusNavigation.Target.TERMINAL?null:markedGallery(state);
        return ExpeditionGuide.resolve(place,round,player.getBlockX(),player.getBlockZ(),marked,
                gallery==null?null:gallery.mine());
    }

    private static boolean canMark(Minecraft mc,MiningRound round){
        return mc.level!=null&&mc.level.dimension()==HubManager.HUB&&mc.player!=null
                &&!mc.player.isCreative()&&!mc.player.isSpectator()
                &&ExpeditionGuide.mayPrepare(ExpeditionGuide.Place.HUB,round);
    }

    static ExpeditionGuide.Preparation preparationFor(MiningRound round){
        markedPreparation=ExpeditionGuide.validPreparation(ExpeditionGuide.Place.HUB,round,markedPreparation);
        return markedPreparation;
    }

    static void resetPreparation(){
        markedPreparation=null;plannedState=null;cachedGalleryAdvice=null;
    }

    private void choosePreparation(String receiptId,NexusNavigation.Target target){
        var round=ClientHandlers.mining==null?null:ClientHandlers.mining.round();
        if(!canMark(minecraft,round))return;
        markedPreparation=ExpeditionGuide.togglePreparation(ExpeditionGuide.Place.HUB,round,markedPreparation,receiptId,target);
        page=0;
        queueRefresh(Control.valueOf(target.name()));
    }

    private static GalleryAdvice galleryAdvice(Network.MineState state){
        if(state==null||state.unlockCosts().size()!=MINE_COUNT)return null;
        int level=ClientHandlers.level,unlocked=ClientHandlers.unlocked;
        long coins=ClientHandlers.coins;
        if(state!=plannedState||level!=plannedLevel||unlocked!=plannedUnlocked||coins!=plannedCoins){
            var plan=MineAccessPlan.of(level,unlocked,coins,state.round(),state.unlockCosts());
            cachedGalleryAdvice=new GalleryAdvice(plan.next().orElse(null),ExpeditionGuide.galleryRecommendation(plan).orElse(null));
            plannedState=state;plannedLevel=level;plannedUnlocked=unlocked;plannedCoins=coins;
        }
        return cachedGalleryAdvice;
    }

    static NexusNavigation.GalleryRoute markedGallery(Network.MineState state){
        if(state==null)return null;
        var marked=preparationFor(state.round());
        if(marked==null||marked.target()!=NexusNavigation.Target.TERMINAL)return null;
        var advice=galleryAdvice(state);
        return advice==null||advice.suggested()==null?null:NexusNavigation.galleryRoute(advice.suggested().mine());
    }

    static Component galleryName(MineLayout.Mine mine,boolean compact){
        return Component.translatable((compact?"hud.mineflux.gallery.":"mine.mineflux.")+mine.name().toLowerCase(Locale.ROOT));
    }

    static Component galleryNumber(NexusNavigation.GalleryRoute route){
        return Component.translatable(route.north()?"guide.mineflux.portal.number_north":"guide.mineflux.portal.number_south",route.bay());
    }

    private static Component portalInstruction(MineAccessPlan.Entry entry){
        var route=NexusNavigation.galleryRoute(entry.mine());
        var symbol=Component.translatable("guide.mineflux.portal.shape."+entry.mine().name().toLowerCase(Locale.ROOT));
        var side=Component.translatable(route.north()?"guide.mineflux.portal.north":"guide.mineflux.portal.south");
        return Component.translatable("guide.mineflux.portal.stop",galleryName(entry.mine(),false),side,route.bay(),symbol);
    }

    private static Component nextStatus(MineAccessPlan.Entry entry){
        String root="guide.mineflux.portal.next.";
        var name=galleryName(entry.mine(),false);
        return switch(entry.status()){
            case READY -> Component.translatable(root+"ready",name);
            case CAN_UNLOCK -> Component.translatable(root+"available",name);
            case NEED_LEVEL -> Component.translatable(root+"level",name,entry.requiredLevel());
            case NEED_COINS -> Component.translatable(root+"coins",name,HudNumber.shortValue(entry.coinsMissing()));
            case NEED_BOTH -> Component.translatable(root+"both",name,entry.requiredLevel(),HudNumber.shortValue(entry.coinsMissing()));
            case PENDING_SALE -> Component.empty();
        };
    }

    /** O menu do Guia reserva só duas linhas acima dos botões. */
    static Component detail(ExpeditionGuide.Guidance guidance){
        return switch(guidance.route()){
            case AFTER_SALE -> Component.translatable("guide.mineflux.prep.menu");
            case PREPARE_WORKSHOP,PREPARE_CURATOR,PREPARE_TERMINAL -> Component.translatable(
                    "guide.mineflux.prep.selected",Component.translatable("guide.mineflux.prep."
                            +guidance.destination().name().toLowerCase(Locale.ROOT)));
            default -> guidanceText(guidance);
        };
    }

    private static Component guidanceText(ExpeditionGuide.Guidance guidance){
        return Component.translatable("guide.mineflux.route."+guidance.route().name().toLowerCase(Locale.ROOT));
    }

    private static Component overview(String key,Object... args){
        return Component.translatable("guide.mineflux.overview."+key,args);
    }

    private static ExpeditionOverview.Plan overviewPlan(ExpeditionGuide.Guidance guidance,Network.MineState state){
        return ExpeditionOverview.resolve(guidance,state==null?null:state.round(),state==null?-1:state.secondsLeft(),
                state==null?FerroUnstableVein.HUD_NONE:state.veinStatus());
    }

    private static Component overviewText(ExpeditionOverview.Plan plan){
        String key=plan.next().name().toLowerCase(Locale.ROOT);
        return switch(plan.next()){
            case MARKED -> overview(key,Component.translatable("guide.mineflux.prep."
                    +plan.marked().name().toLowerCase(Locale.ROOT)));
            default -> overview(key);
        };
    }

    static Component resumeText(ExpeditionGuide.Guidance guidance){
        return Component.translatable(RESUME_KEY+ExpeditionOverview.stage(guidance).name().toLowerCase(Locale.ROOT));
    }

    private static ResumeAction resumeAction(ExpeditionGuide.Guidance guidance,MiningRound round){
        String id=guidance.action()==ExpeditionGuide.Action.OPEN_RECEIPT&&round!=null?round.id():"";
        return new ResumeAction(guidance.action(),ExpeditionOverview.stage(guidance),id);
    }

    private static String actionKey(ResumeAction action,boolean wide){
        return switch(action.action()){
            case ENTER_HUB -> wide?"guide.mineflux.to_plaza":"guide.mineflux.plaza_short";
            case OPEN_RECEIPT -> action.stage()==Stage.ACTIVE
                    ?RESUME_KEY+(wide?"bag":"bag_short")
                    :wide?"guide.mineflux.open_receipt":"guide.mineflux.receipt_short";
            case NONE -> throw new IllegalArgumentException("O passo não oferece botão");
        };
    }

    private void request(ResumeAction expected){
        var state=ClientHandlers.mining;
        if(!expected.equals(resumeAction(currentGuidance(minecraft),state==null?null:state.round()))
                ||expected.action()==ExpeditionGuide.Action.NONE)return;
        int action=expected.action()==ExpeditionGuide.Action.ENTER_HUB?HubLayout.Sector.PLAZA.ordinal():ServerActions.SHOW_ROUND;
        // O clique só pede a entrada explícita na praça ou abre a consulta. Não termina/salva/vende uma rodada.
        minecraft.setScreen(null);
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    @Override public void tick(){
        var state=ClientHandlers.mining;
        if(view==View.OVERVIEW){
            var live=currentGuidance(minecraft);
            if(!overviewPlan(live,state).equals(shownOverview)){
                page=0;
                queueRefresh(focusedControl());
            }
        }else if(view==View.CARDS){
            if(!fieldArcana(minecraft).equals(shownArcana))queueRefresh(focusedControl());
        }else if(view==View.BRIEFING){
            if(!briefState(minecraft).equals(shownBriefing))queueRefresh(focusedControl());
        }else if(view==View.ROUTE){
            var hint=state!=null&&canMark(minecraft,state.round())?galleryAdvice(state):null;
            var live=currentGuidance(minecraft);
            if(ExpeditionOverview.stage(live)!=ExpeditionOverview.stage(guidance))page=0;
            if(!live.equals(guidance)||!resumeAction(live,state==null?null:state.round()).equals(shownAction)
                    ||!Objects.equals(hint,displayedGalleryAdvice))queueRefresh(focusedControl());
        }
        refreshAfterInput();
    }

    @Override public void resize(Minecraft mc,int w,int h){
        focusAfterUpdate=focusedControl();
        super.resize(mc,w,h);
    }

    private Control focusedControl(){
        var focus=getFocused();
        for(var entry:controls.entrySet())if(entry.getValue()==focus)return entry.getKey();
        return null;
    }

    private int pageCount(){return GuideLayout.pages(lines.size(),pageSize);}

    private void tab(View target){
        if(view==target)return;
        view=target;
        page=0;
        queueRefresh(target.control);
    }

    private void move(int delta,Control keep){
        int next=GuideLayout.page(page+delta,lines.size(),pageSize);
        if(next==page)return;
        page=next;
        queueRefresh(keep);
    }

    private void queueRefresh(Control keep){focusAfterUpdate=keep;refreshQueued=true;}
    private void refreshAfterInput(){
        if(!refreshQueued)return;
        refreshQueued=false;
        rebuildWidgets();
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN){
            move(key==GLFW.GLFW_KEY_PAGE_UP?-1:1,focusedControl());
            refreshAfterInput();
            return true;
        }
        boolean handled=super.keyPressed(key,scan,modifiers);
        refreshAfterInput();
        return handled;
    }

    @Override public boolean mouseClicked(double mx,double my,int key){
        boolean handled=super.mouseClicked(mx,my,key);
        refreshAfterInput();
        return handled;
    }

    private FluxButton button(Control id,GuideLayout.Rect box,Component title,Runnable action,boolean active){
        var widget=new FluxButton(box.x(),box.y(),box.width(),box.height(),title,b->action.run());
        widget.active=active;
        controls.put(id,widget);
        return addRenderableWidget(widget);
    }

    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        FluxUi.backdrop(g,width,height);
        var frame=layout.frame();
        FluxUi.frame(g,frame.x(),frame.y(),frame.width(),frame.height(),0xFF55E8E4);
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        super.render(g,mouseX,mouseY,partialTick);
        var selected=tabBox(view);
        g.fill(selected.x()+2,selected.bottom()-2,selected.right()-2,selected.bottom()-1,0xFF67E8F9);
        int start=page*pageSize;
        for(int row=0;row<pageSize&&start+row<lines.size();row++){
            g.drawString(font,lines.get(start+row),layout.textX(),layout.textY()+row*GuideLayout.LINE_HEIGHT,0xFFE2E8F0);
        }
        var footer=layout.footer();
        int labelEnd=(footer.action()==null?footer.done().x():footer.action().x())-2;
        String verbose=(page+1)+" / "+pageCount();
        String shortLabel=(page+1)+"/"+pageCount();
        int limit=labelEnd-footer.counterX();
        if(font.width(verbose)<=limit)g.drawString(font,verbose,footer.counterX(),footer.counterY(),0xFFCBD5E1);
        else if(limit>0){
            float scale=Math.min(1F,(float)limit/Math.max(1,font.width(shortLabel)));
            g.pose().pushPose();
            g.pose().translate(footer.counterX(),footer.counterY(),0);
            g.pose().scale(scale,1F,1F);
            g.drawString(font,shortLabel,0,0,0xFFCBD5E1);
            g.pose().popPose();
        }
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return true; }
}
