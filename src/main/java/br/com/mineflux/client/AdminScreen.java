package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.qa.AdminPolicy;
import br.com.mineflux.core.qa.AdminRequestIdentity;
import br.com.mineflux.core.qa.AdminPolicy.Op;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.net.AdminNet;
import java.lang.ref.WeakReference;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** /mf: typed admin operations plus separate read-only QA tab. Server owns every authorization and nonce. */
public final class AdminScreen extends Screen {
    private enum Phase { IDLE, PREVIEW, CONFIRM, COMMIT }
    private record Intent(Op op,String target,int value,int gear){
        AdminNet.Request request(boolean confirmed,String token,String id){
            return new AdminNet.Request(op.id,target,value,gear,confirmed,token,id);
        }
    }
    private final Screen parent;
    private final WeakReference<ClientPacketListener> connection;
    private final WeakReference<LocalPlayer> player;
    private final WeakReference<ClientLevel> level;
    private static WeakReference<ClientPacketListener> uncertainConnection=new WeakReference<>(null);
    private static String uncertainTarget="";
    private String activeId="";
    private Op op=Op.STATUS;
    private String target="",number="1",token="";
    private int gear;
    private boolean checked,authorized,entered;
    private Phase phase=Phase.IDLE;
    private Intent pending;
    private AdminNet.View data;
    private String status="checking";
    private String canonicalTarget="";
    private long deadline;
    private int x,y,w,h;
    private boolean grid;
    private FluxButton apply;
    private EditBox targetBox,valueBox;

    private AdminScreen(Screen parent){
        super(t("title"));this.parent=parent;
        var mc=Minecraft.getInstance();
        connection=new WeakReference<>(mc.getConnection());player=new WeakReference<>(mc.player);level=new WeakReference<>(mc.level);
    }
    static void openFromCommand(){
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.getConnection()!=null)
            mc.setScreen(new AdminScreen(new MenuScreen(HubLayout.Role.GUIDE)));
    }
    private static Component t(String k,Object... args){return Component.translatable("admin.mineflux.panel."+k,args);}
    private static Component name(Op op){return t("op."+op.id);}
    private static Component gearName(int index){return Component.translatable("item.mineflux."+Gear.values()[index].id);}
    private boolean live(){return minecraft!=null&&minecraft.getConnection()!=null&&minecraft.getConnection()==connection.get()
            &&minecraft.player!=null&&minecraft.player==player.get()&&minecraft.level!=null&&minecraft.level==level.get();}
    private boolean idle(){return phase==Phase.IDLE;}
    private boolean reviewRequired(){return connection.get()!=null&&uncertainConnection.get()==connection.get()&&!uncertainTarget.isEmpty();}
    private void reviewUnknown(){
        String affected=canonicalTarget.isEmpty()?(pending==null||pending.target().isEmpty()?actor():pending.target()):canonicalTarget;
        if(connection.get()!=null&&!affected.isEmpty()){uncertainConnection=new WeakReference<>(connection.get());uncertainTarget=affected;}
        clear("unknown",false);data=null;op=Op.STATUS;target=affected;
    }
    private boolean transmit(Intent intent,boolean confirmed,String credential){
        activeId=AdminRequestIdentity.create();
        return send(intent.request(confirmed,credential,activeId));
    }
    private String actor(){return live()?minecraft.player.getGameProfile().getName():"";}
    private int amount(){
        if(op.maximum(MiningConfig.MAX_TIER)==0)return 0;
        try{return Integer.parseInt(number);}catch(NumberFormatException e){return -1;}
    }
    private Intent form(){
        int value=amount(),g=op==Op.GEAR?gear:-1;
        return AdminPolicy.validName(target)&&op.valid(value,g,MiningConfig.MAX_TIER)?new Intent(op,target,value,g):null;
    }
    private boolean send(AdminNet.Request req){
        if(!live())return false;
        try{PacketDistributor.sendToServer(req);return true;}
        catch(IllegalStateException ex){return false;}
    }
    private void request(Intent intent){
        if(!idle()||!live()||intent==null||((!authorized||reviewRequired())&&intent.op()!=Op.STATUS))return;
        pending=intent;token="";canonicalTarget="";data=null;phase=Phase.PREVIEW;
        deadline=System.nanoTime()+8_000_000_000L;status="waiting";
        if(!transmit(intent,false,"")){clear("unavailable",false);}
        rebuildWidgets();
    }
    private void clear(String result,boolean allowed){
        pending=null;phase=Phase.IDLE;token="";activeId="";authorized=allowed;checked=true;status=result;
    }
    private void cancelPreview(){
        if(phase==Phase.CONFIRM&&!token.isEmpty()){
            send(new AdminNet.Request("cancel","",0,-1,false,token,AdminRequestIdentity.create()));
        }
        clear("cancelled",authorized);
    }
    private void commit(){
        if(phase!=Phase.CONFIRM||pending==null||token.isEmpty()||!authorized||!live())return;
        if(System.nanoTime()>=deadline){cancelPreview();status="expired";rebuildWidgets();return;}
        phase=Phase.COMMIT;status="waiting";deadline=System.nanoTime()+8_000_000_000L;
        if(!transmit(pending,true,token))reviewUnknown();
        rebuildWidgets();
    }
    public static void receive(AdminNet.View v){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof AdminScreen s)||!s.live()||!AdminRequestIdentity.matches(s.activeId,v.requestId()))return;
        if(!v.allowed()){
            s.data=null;s.clear("denied",false);s.rebuildWidgets();return;
        }
        Intent p=s.pending;
        if(p==null||s.idle())return;
        String f=v.feedback();
        if("expired".equals(f)&&v.operation().isEmpty()){
            // Ack of a previous local cancel. No current action can use that token.
            return;
        }
        if(!v.operation().isEmpty()&&!v.operation().equals(p.op().id))return;
        String expected=p.target().isEmpty()?s.actor():p.target();
        if(!v.target().isEmpty()&&!v.target().equals(expected))return;
        s.checked=true;s.authorized=true;
        if(s.phase==Phase.PREVIEW&&p.op()!=Op.STATUS&&"confirm".equals(f)&&v.operation().equals(p.op().id)&&v.target().equals(expected)){
            try{if(!UUID.fromString(v.token()).toString().equals(v.token()))throw new IllegalArgumentException();}
            catch(IllegalArgumentException bad){s.clear("invalid",false);s.rebuildWidgets();return;}
            s.token=v.token();s.canonicalTarget=v.target();s.data=v;s.phase=Phase.CONFIRM;s.status="confirm";
            s.deadline=System.nanoTime()+9_000_000_000L;
        }else if(s.phase==Phase.PREVIEW&&p.op()==Op.STATUS&&"status".equals(f)&&v.target().equals(expected)){
            s.data=v;
            if(s.reviewRequired()&&v.target().equals(uncertainTarget)){
                uncertainTarget="";uncertainConnection.clear();s.clear("reconciled",true);
            }else s.clear("status",true);
        }else if(s.phase==Phase.COMMIT&&"done".equals(f)&&v.target().equals(expected)&&v.operation().equals(p.op().id)){
            s.data=v;s.clear("done",true);
        }else if(s.phase==Phase.COMMIT&&("unknown".equals(f)||"unavailable".equals(f))){
            s.reviewUnknown();
        }else if(java.util.Set.of("active","unchanged","invalid","expired","unavailable","wait").contains(f)){
            if(!v.target().isEmpty())s.data=v;
            s.clear(f,true);
        }else return; // stale or ill-formed ACK never authorizes a commit
        s.rebuildWidgets();
    }
    private void choose(Op selected){
        if(!idle())return;op=selected;number="1";status=reviewRequired()?"review_required":authorized?"ready":"denied";data=null;rebuildWidgets();
    }
    private void cycleGear(int delta){if(idle()){gear=Math.floorMod(gear+delta,Gear.values().length);rebuildWidgets();}}
    private void switchTests(){
        if(phase==Phase.COMMIT)return;
        cancelPreview();minecraft.setScreen(new TestsScreen(this));
    }
    private FluxButton button(int a,int b,int c,int d,Component label,Runnable run,boolean active,Component tip){
        var btn=new FluxButton(a,b,c,d,label,v->run.run());btn.active=active;
        if(tip!=null)btn.setTooltip(Tooltip.create(tip));addRenderableWidget(btn);return btn;
    }
    @Override protected void init(){
        w=Math.max(100,Math.min(440,width-8));h=Math.max(126,Math.min(270,height-6));x=(width-w)/2;y=(height-h)/2;
        grid=h>=220;
        if(!entered){
            entered=true;authorized=false;checked=false;data=null;status="checking";
            // Query the server, not client permission bits. Solo no-cheat still has TESTES.
            if(reviewRequired()){op=Op.STATUS;target=uncertainTarget;}
            pending=new Intent(Op.STATUS,reviewRequired()?uncertainTarget:"",0,-1);phase=Phase.PREVIEW;deadline=System.nanoTime()+8_000_000_000L;
            if(!transmit(pending,false,""))clear("unavailable",false);
        }
        int inner=x+8,bw=w-16,split=(bw-4)/2;
        if(phase==Phase.CONFIRM){
            apply=null;button(inner,y+h-45,split,19,t("confirm_send"),this::commit,h>=186,null);
            button(inner+split+4,y+h-45,bw-split-4,19,t("cancel"),()->{cancelPreview();rebuildWidgets();},true,null);
            return;
        }
        button(inner,y+20,split,18,t("admin"),()->{},false,null);
        button(inner+split+4,y+20,bw-split-4,18,Component.translatable("qa.mineflux.ui.tab"),this::switchTests,phase!=Phase.COMMIT,null);
        if(h<186){
            apply=null;
            button(inner,y+h-24,bw,18,t("back"),this::onClose,phase!=Phase.COMMIT,null);
            return;
        }
        int row=y+43;
        if(grid){
            Op[] ops=Op.values();
            for(int i=0;i<ops.length;i++){
                Op choice=ops[i];int col=i%4,ww=(bw-9)/4;
                button(inner+col*(ww+3),row+(i/4)*20,ww,18,name(choice),()->choose(choice),idle()&&choice!=op,t("desc."+choice.id));
            }
            row+=42;
        }else{
            button(inner,row,22,18,Component.literal("<"),()->choose(Op.values()[Math.floorMod(op.ordinal()-1,Op.values().length)]),idle(),null);
            button(inner+24,row,bw-48,18,name(op),()->{},false,t("desc."+op.id));
            button(inner+bw-22,row,22,18,Component.literal(">"),()->choose(Op.values()[(op.ordinal()+1)%Op.values().length]),idle(),null);
            row+=21;
        }
        int label=Math.min(78,bw/3);
        targetBox=new EditBox(font,inner+label,row,bw-label,18,t("target"));
        targetBox.setMaxLength(16);targetBox.setFilter(AdminPolicy::validName);targetBox.setValue(target);
        targetBox.setResponder(v->target=v);targetBox.setEditable(idle());addRenderableWidget(targetBox);
        if(op.maximum(MiningConfig.MAX_TIER)>0){
            valueBox=new EditBox(font,inner+label,row+21,bw-label,18,t("value"));
            valueBox.setMaxLength(9);valueBox.setFilter(v->v.chars().allMatch(c->c>='0'&&c<='9'));
            valueBox.setValue(number);valueBox.setResponder(v->number=v);valueBox.setEditable(idle());addRenderableWidget(valueBox);
        }else valueBox=null;
        if(op==Op.GEAR){
            button(inner,row+42,22,18,Component.literal("<"),()->cycleGear(-1),idle(),null);
            button(inner+24,row+42,bw-48,18,gearName(gear),()->{},false,null);
            button(inner+bw-22,row+42,22,18,Component.literal(">"),()->cycleGear(1),idle(),null);
        }
        apply=button(inner,y+h-45,bw,18,op==Op.STATUS?t("query"):t("preview"),()->request(form()),
                idle()&&form()!=null&&((authorized&&!reviewRequired())||op==Op.STATUS),t("desc."+op.id));
        button(inner,y+h-24,split,18,t("back"),this::onClose,phase!=Phase.COMMIT,null);
        button(inner+split+4,y+h-24,bw-split-4,18,t("close"),()->{cancelPreview();minecraft.setScreen(null);},phase!=Phase.COMMIT,null);
    }
    @Override public void tick(){
        if(!live()){if(apply!=null)apply.active=false;return;}
        if(apply!=null)apply.active=idle()&&form()!=null&&((authorized&&!reviewRequired())||op==Op.STATUS);
        if(!idle()&&System.nanoTime()>deadline){
            if(phase==Phase.CONFIRM)cancelPreview();
            else if(phase==Phase.COMMIT)reviewUnknown();
            else clear("expired",false);
            if(!"unknown".equals(status))status="expired";
            rebuildWidgets();
        }
    }
    private void line(GuiGraphics g,int yy,Component c,int color){Hud.drawFitted(g,font,c,x+8,yy,w-16,color);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float p){
        FluxUi.backdrop(g,width,height);FluxUi.frame(g,x,y,w,h,0xFF55E8E4);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float p){
        super.render(g,mx,my,p);
        line(g,y+7,title,0xFF67E8F9);
        if(phase==Phase.CONFIRM&&pending!=null){
            if(h<186){line(g,y+30,t("confirm_target",canonicalTarget),0xFFF9D69A);line(g,y+46,t("small"),0xFFFFC880);return;}
            line(g,y+30,t("confirm_target",canonicalTarget),0xFFF9D69A);
            line(g,y+44,t("operation",name(pending.op())),0xFFF2F5FA);
            if(pending.op().maximum(MiningConfig.MAX_TIER)>0)
                line(g,y+58,t("amount",pending.value()),0xFFF2F5FA);
            if(pending.op()==Op.GEAR)line(g,y+72,gearName(pending.gear()),0xFFF2F5FA);
            line(g,y+h-68,t("desc."+pending.op().id),0xFFFFC880);
            line(g,y+h-56,t("confirm_warning"),0xFFFFC880);
            return;
        }
        if(h<186){line(g,y+46,t("small"),0xFFFFC880);line(g,y+h-37,t("status."+status),0xFFFFC880);return;}
        int row=y+(grid?85:64);
        int label=Math.min(78,(w-16)/3);
        Hud.drawFitted(g,font,t("target"),x+8,row+4,label-3,0xFFE2E8F0);
        if(valueBox!=null)Hud.drawFitted(g,font,t("value_max",op.maximum(MiningConfig.MAX_TIER)),x+8,row+25,label-3,0xFFE2E8F0);
        if(data!=null&&h>=220&&(op!=Op.GEAR||h>=242)){
            int summaryY=y+h-82;
            line(g,summaryY,t("profile",data.target(),data.level(),data.xp()),0xFFCBD5E1);
            line(g,summaryY+11,t("assets",data.coins(),data.tier(),data.skillPoints()),0xFFCBD5E1);
        }
        line(g,y+h-57,t("status."+(reviewRequired()&&idle()&&!"unknown".equals(status)?"review_required":status)),!checked||!authorized||!idle()?0xFFFFC880:0xFF94E9CD);
    }
    @Override public void onClose(){
        if(phase==Phase.COMMIT)return;
        cancelPreview();minecraft.setScreen(parent);
    }
    @Override public void removed(){
        if(phase==Phase.CONFIRM)cancelPreview(); // never leave an unused nonce live on another menu
        if(phase==Phase.COMMIT)reviewUnknown();
        entered=false;
        super.removed();
    }
    @Override public boolean isPauseScreen(){return false;}
}
