package br.com.mineflux.client;

import br.com.mineflux.core.qa.QaViews;
import br.com.mineflux.core.qa.AdminRequestIdentity;
import br.com.mineflux.core.qa.QaViews.View;
import br.com.mineflux.core.qa.QaViews.Zone;
import br.com.mineflux.net.TestNet;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Roteiro visual local. Selecionar/copy não teleportam; só um pedido confirmado pelo servidor. */
public final class TestsScreen extends Screen {
    private static final long TIMEOUT=45_000_000_000L;
    private static WeakReference<ClientPacketListener> session=new WeakReference<>(null);
    private static String remembered="",pending="",pendingRequest="",lastMoved="";
    private static WeakReference<TestsScreen> owner=new WeakReference<>(null);
    private static WeakReference<LocalPlayer> requestingPlayer=new WeakReference<>(null);
    private static ResourceKey<Level> originDimension;
    private static UUID actorId;
    private static boolean cancelled,overdue;
    private static Zone rememberedZone;
    private static long requested;
    private final Screen parent;
    private List<View> points=List.of();
    private View selected;
    private Zone zone;
    private int index,objectivePage;
    private TestsLayout layout;
    private boolean authorized,queried,known;
    private long queriedAt;
    private String queryRequest="";
    private String status="checking";
    private FluxButton go,backObjective,nextObjective;

    TestsScreen(Screen parent){this(parent,false);}
    private TestsScreen(Screen parent,boolean trusted){
        super(t("title"));
        this.parent=parent;
        bind(Minecraft.getInstance());
        zone=rememberedZone;
        selectList(remembered);
        authorized=trusted;known=trusted;status=trusted?"ready":"checking";
    }
    private static Component t(String key,Object... args){return Component.translatable("qa.mineflux.ui."+key,args);}
    private static void bind(Minecraft mc){
        if(session.get()!=mc.getConnection()||mc.getConnection()==null){
            session=new WeakReference<>(mc.getConnection());
            remembered="";lastMoved="";settle();rememberedZone=null;requested=0;
        }
    }
    private static boolean live(Minecraft mc){return mc.getConnection()!=null&&session.get()==mc.getConnection()&&mc.player!=null;}
    private void selectList(String preferred){
        points=QaViews.all().stream().filter(v->zone==null||v.zone()==zone).toList();
        index=0;
        for(int i=0;i<points.size();i++)if(points.get(i).id().equals(preferred)){index=i;break;}
        select(index);
    }
    private void select(int candidate){
        index=points.isEmpty()?0:Math.clamp(candidate,0,points.size()-1);
        selected=points.isEmpty()?null:points.get(index);objectivePage=0;
        remembered=selected==null?"":selected.id();rememberedZone=zone;
    }
    private void category(int step){
        if(!pending.isEmpty())return;
        Zone[] choices=Zone.values();
        int current=zone==null?0:zone.ordinal()+1;
        for(int attempt=0;attempt<=choices.length;attempt++){
            current=Math.floorMod(current+step,choices.length+1);
            zone=current==0?null:choices[current-1];
            if(zone==null||QaViews.all().stream().anyMatch(v->v.zone()==zone))break;
        }
        selectList("");rebuildWidgets();
    }
    private void move(int step){if(pending.isEmpty()){select(index+step);rebuildWidgets();}}
    private String printCode(){return selected==null?"—":selected.id();}
    private Component name(){return selected==null?t("empty"):Component.translatable(selected.labelKey());}
    private Component objective(){return selected==null?t("empty"):Component.translatable(selected.objectiveKey());}
    private int objectivePages(){
        if(!layout.details())return 1;
        int lines=font.split(objective(),layout.w()-14).size();
        return Math.max(1,(lines+layout.objectiveRows()-1)/layout.objectiveRows());
    }
    private Component categoryLabel(){return zone==null?t("all"):Component.translatable("qa.mineflux.zone."+zone.name().toLowerCase(Locale.ROOT));}
    private boolean waiting(){return !pending.isEmpty();}
    private void requestPermission(){
        if(queried||known||waiting()||!live(minecraft))return;
        queried=true;queriedAt=System.nanoTime();queryRequest=AdminRequestIdentity.create();
        try{PacketDistributor.sendToServer(new TestNet.Request("",queryRequest));}
        catch(IllegalStateException unavailable){known=true;authorized=false;status="denied";}
    }
    private void send(){
        if(!live(minecraft)||minecraft.level==null||!known||!authorized||waiting()||selected==null||selected.manual())return;
        pending=selected.id();pendingRequest=AdminRequestIdentity.create();owner=new WeakReference<>(this);requested=System.nanoTime();status="loading";
        requestingPlayer=new WeakReference<>(minecraft.player);actorId=minecraft.player.getUUID();
        originDimension=minecraft.level.dimension();cancelled=false;overdue=false;
        try{PacketDistributor.sendToServer(new TestNet.Request(pending,pendingRequest));}
        catch(IllegalStateException unavailable){overdue=true;cancelPending(minecraft);status="expired";}
        rebuildWidgets();
    }
    private static void settle(){
        pending="";pendingRequest="";owner.clear();requestingPlayer.clear();originDimension=null;actorId=null;
        cancelled=false;overdue=false;
    }
    private static void cancelPending(Minecraft mc){
        if(pending.isEmpty())return;
        if(mc.getConnection()==null||session.get()!=mc.getConnection()){settle();return;}
        if(!cancelled){
            cancelled=true;
            try{PacketDistributor.sendToServer(new TestNet.Request("__cancel",pendingRequest));}
            catch(IllegalStateException unavailable){/* pending remains blocked until terminal ACK or reconnect */}
        }
    }
    private static boolean arrived(Minecraft mc,String id){
        if(mc.player==null||mc.level==null||actorId==null||!actorId.equals(mc.player.getUUID()))return false;
        var v=QaViews.find(id).orElse(null);
        if(v==null||v.manual())return false;
        ResourceKey<Level> dest=switch(v.zone()){
            case HUB->br.com.mineflux.hub.HubManager.HUB;
            case SANCTUARY->br.com.mineflux.sanctuary.SanctuaryWorld.LEVEL;
            default->null;
        };
        if(dest==null||!dest.equals(mc.level.dimension()))return false;
        if(dest.equals(originDimension)&&requestingPlayer.get()!=mc.player)return false;
        return mc.player.position().distanceToSqr(v.x(),v.y(),v.z())<=4.0;
    }
    /** Server executes all permission/range/target/session checks. Never infer success from local position. */
    public static void receive(TestNet.View v){
        Minecraft mc=Minecraft.getInstance();
        bind(mc);
        if(QaPhotoTour.receive(mc,v))return;
        if(!live(mc))return;
        if("open".equals(v.feedback())&&v.requestId().isEmpty()){
            if(v.allowed()){cancelPending(mc);AdminScreen.openFromCommand();}
            return;
        }
        TestsScreen s=mc.screen instanceof TestsScreen open?open:null;
        String feedback=v.feedback();
        // Permission queries and movement jobs are disjoint, even if both name a point.
        if(s!=null&&AdminRequestIdentity.matches(s.queryRequest,v.requestId())){
            s.queryRequest="";s.known=true;s.authorized=v.allowed();
            s.status=!v.allowed()?"denied":"ready".equals(feedback)?"ready":"busy";
            s.rebuildWidgets();return;
        }
        if(pending.isEmpty()||!AdminRequestIdentity.matches(pendingRequest,v.requestId()))return;
        if(!v.allowed()||"denied".equals(feedback)){
            settle();
            if(s!=null){s.known=true;s.authorized=false;s.status="denied";s.rebuildWidgets();}
            return;
        }
        if(!v.point().isEmpty()&&!pending.equals(v.point()))return;
        if("loading".equals(feedback)){
            if(s!=null&&pending.equals(v.point())){s.status="loading";s.rebuildWidgets();}
            return;
        }
        String attempted=pending;TestsScreen source=owner.get();
        boolean moved=v.allowed()&&"moved".equals(feedback)&&attempted.equals(v.point())&&arrived(mc,attempted);
        settle();
        if(moved){
            lastMoved=attempted;
            mc.gui.getChat().addMessage(t("arrived",attempted));
            if(s!=null&&s==source)mc.setScreen(null);
        }else if(s!=null){
            s.known=true;s.authorized=v.allowed();
            s.status=switch(feedback){
                case "denied","busy","invalid","manual","unsafe","expired","wait","outside" -> feedback;
                default -> "unsafe";
            };s.rebuildWidgets();
        }else mc.gui.getChat().addMessage(t("not_moved",attempted));
    }
    @Override protected void init(){
        bind(minecraft);layout=TestsLayout.fit(width,height);requestPermission();
        var cat=layout.category();var nav=layout.navigation();var actions=layout.actions();var footer=layout.footer();
        button(layout.edgeLeft(cat),Component.literal("<"),()->category(-1),!waiting(),null);
        button(layout.center(cat),t("category",categoryLabel()),()->category(1),!waiting(),t("category_tip"));
        button(layout.edgeRight(cat),Component.literal(">"),()->category(1),!waiting(),null);
        button(layout.edgeLeft(nav),Component.literal("<"),()->move(-1),index>0&&!waiting(),t("previous"));
        button(layout.center(nav),t("count",points.isEmpty()?0:index+1,points.size()),
                ()->minecraft.setScreen(new net.minecraft.client.gui.screens.AlertScreen(
                        ()->minecraft.setScreen(this),t("id",printCode()),t("summary_tip",name(),printCode(),objective()))),
                selected!=null&&!waiting(),t("summary_tip",name(),printCode(),objective()));
        button(layout.edgeRight(nav),Component.literal(">"),()->move(1),index+1<points.size()&&!waiting(),t("next"));
        if(layout.details()){
            int count=objectivePages();objectivePage=Math.clamp(objectivePage,0,count-1);
            var line=layout.objectiveNav();
            backObjective=button(layout.edgeLeft(line),Component.literal("<"),()->{objectivePage--;rebuildWidgets();},objectivePage>0,t("objective_prev"));
            nextObjective=button(layout.edgeRight(line),Component.literal(">"),()->{objectivePage++;rebuildWidgets();},objectivePage+1<count,t("objective_next"));
        }else backObjective=nextObjective=null;
        go=button(layout.wide(actions),t(selected!=null&&selected.manual()?"manual_button":"go"),this::send,
                known&&authorized&&!waiting()&&selected!=null&&!selected.manual(),
                selected!=null&&selected.manual()?objective():t("go_tip"));
        button(layout.narrow(actions),t("copy"),()->minecraft.keyboardHandler.setClipboard(printCode()),selected!=null,t("copy_tip",printCode()));
        boolean photoReady=known&&authorized&&!waiting()&&!QaPhotoTour.running()&&"ready".equals(status);
        button(layout.wide(footer),QaPhotoTour.t("button"),()->{
            if(live(minecraft)&&known&&authorized&&!waiting()&&!QaPhotoTour.running())QaPhotoTour.start(minecraft);
        },photoReady,QaPhotoTour.t("tip"));
        var small=layout.narrow(footer);int cut=(small.w()-2)/2;
        button(new TestsLayout.Rect(small.x(),small.y(),cut,small.h()),t("back"),this::onClose,true,null);
        button(new TestsLayout.Rect(small.x()+cut+2,small.y(),small.w()-cut-2,small.h()),t("close"),()->{cancelPending(minecraft);minecraft.setScreen(null);},true,null);
        if(go.active)setInitialFocus(go);
    }
    private FluxButton button(TestsLayout.Rect rect,Component caption,Runnable click,boolean active,Component tooltip){
        var b=new FluxButton(rect.x(),rect.y(),rect.w(),rect.h(),caption,a->click.run());
        b.active=active;
        if(tooltip!=null)b.setTooltip(Tooltip.create(tooltip));
        addRenderableWidget(b);
        return b;
    }
    @Override public void tick(){
        if(!live(minecraft)){cancelPending(minecraft);authorized=false;known=true;status="denied";if(go!=null)go.active=false;return;}
        long now=System.nanoTime();
        if(!known&&queried&&now-queriedAt>TIMEOUT){queryRequest="";known=true;authorized=false;status="expired";rebuildWidgets();}
        if(waiting()&&!overdue&&now-requested>TIMEOUT){
            // Do not claim arrival or retry automatically. Server bounds its reservation separately.
            overdue=true;cancelPending(minecraft);status="expired";rebuildWidgets();
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        FluxUi.backdrop(g,width,height);
        FluxUi.frame(g,layout.x(),layout.y(),layout.w(),layout.h(),0xFF55E8E4);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);
        int x=layout.x()+7,w=layout.w()-14,y=layout.y()+7;
        if(layout.heading())Hud.drawFitted(g,font,title,x,y,w,0xFF67E8F9);
        int line=layout.infoY();
        if(layout.summary()){
            Hud.drawFitted(g,font,name(),x,line,w,0xFFF0F6FF);
            Hud.drawFitted(g,font,t("id",printCode()),x,line+11,w,0xFF7DE9D8);
        }
        if(selected!=null&&layout.details()){
            View v=selected;
            Component loc=v.manual()?t("manual_location"):
                    t("position",fmt(v.x()),fmt(v.y()),fmt(v.z()),fmt(v.yaw()),fmt(v.pitch()));
            Hud.drawFitted(g,font,loc,x,line+22,w,0xFFC5D8EA);
            Component mode=v.stage()>0?t("stage",v.stage()):Component.translatable(v.zoneKey());
            Hud.drawFitted(g,font,mode,x,line+33,w,0xFFAABBCD);
            var lines=font.split(objective(),w);
            int start=objectivePage*layout.objectiveRows(),stop=Math.min(lines.size(),start+layout.objectiveRows());
            for(int i=start;i<stop;i++)g.drawString(font,lines.get(i),x,layout.objectiveY()+10*(i-start),0xFFE3EBF3);
            if(objectivePages()>1)Hud.drawFitted(g,font,t("goal_pages",objectivePage+1,objectivePages()),
                    layout.center(layout.objectiveNav()).x(),layout.objectiveNav().y()+4,layout.center(layout.objectiveNav()).w(),0xFFAABBCD);
        }
        boolean moved=selected!=null&&selected.id().equals(lastMoved);
        Component state=waiting()?t("status."+(overdue?"timeout":cancelled?"cancelling":"loading")):!known?t("status.checking"):!authorized?t("status."+("expired".equals(status)?"expired":"denied")):
                !"ready".equals(status)?t("status."+status):moved?t("last_position"):t("status.ready");
        Hud.drawFitted(g,font,state,x,layout.statusY(),w,(!known||!authorized||waiting()||!"ready".equals(status))?0xFFFFC880:0xFF80E5C0);
    }
    private static String fmt(double n){return String.format(Locale.ROOT,"%.1f",n);}
    @Override public void onClose(){cancelPending(minecraft);minecraft.setScreen(parent);}
    @Override public void removed(){
        if(owner.get()==this&&!pending.isEmpty())cancelPending(minecraft);
        super.removed();
    }
    @Override public boolean isPauseScreen(){return false;}
}
