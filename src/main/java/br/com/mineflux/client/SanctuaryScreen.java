package br.com.mineflux.client;

import br.com.mineflux.core.SanctuaryTrial.*;
import br.com.mineflux.net.SanctuaryNet;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Readout of an authoritative altar/arena session. No progress on the client. */
public final class SanctuaryScreen extends Screen {
    private record Entry(Component text,Component tip,Runnable action,boolean active){}
    private SanctuaryNet.View view;
    private Gem gem=Gem.POWER;
    private int page,pages=1;
    private boolean waiting;
    private boolean projectionHelp;
    private int helpPage;
    private List<net.minecraft.util.FormattedCharSequence> helpLines=List.of();
    private int helpRows(){return Math.max(1,(height-76)/10);}
    private void fillProjectionHelp(){
        int w=Math.max(20,Math.min(400,width-24)),x=(width-w)/2;
        helpLines=List.copyOf(font.split(t("projection_help_text"),w));
        int total=Math.max(1,(helpLines.size()+helpRows()-1)/helpRows());
        helpPage=Math.clamp(helpPage,0,total-1);
        int y=height-24;
        var back=new FluxButton(x,y,24,18,Component.literal("<"),b->{helpPage--;rebuildWidgets();});
        back.active=helpPage>0;addRenderableWidget(back);
        var next=new FluxButton(x+26,y,24,18,Component.literal(">"),b->{helpPage++;rebuildWidgets();});
        next.active=helpPage+1<total;addRenderableWidget(next);
        addRenderableWidget(new FluxButton(x+54,y,Math.max(22,w-121),18,t("projection_folder"),b->
                net.minecraft.Util.getPlatform().openPath(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get())));
        addRenderableWidget(new FluxButton(x+w-63,y,63,18,t("projection_back"),b->onClose()));
    }
    private long sentAt;
    public static void receive(SanctuaryNet.View v){
        var mc=Minecraft.getInstance();
        if(v.token().isEmpty()){
            SanctuaryPresentation.accept("",-1,v.revision());
            if(mc.screen instanceof SanctuaryScreen)mc.setScreen(null);
            return;
        }
        SanctuaryPresentation.accept(v.scenario(),v.phase(),v.revision());
        if(mc.screen instanceof SanctuaryScreen screen&&screen.view.token().equals(v.token())){
            if(v.revision()>screen.view.revision()){screen.view=v;screen.waiting=false;screen.rebuildWidgets();}
        }else if(v.open())mc.setScreen(new SanctuaryScreen(v));
    }
    SanctuaryScreen(SanctuaryNet.View v){super(t(v.kind()));view=v;
        for(var g:Gem.values())if((v.recorded()&v.mastered()&g.bit())!=0){gem=g;break;}
    }
    private static Component t(String s,Object... args){return Component.translatable("sanctuary.mineflux."+s,args);}
    private static Component name(Style s){return s==null?t("none"):t("style."+s.id());}
    private Style selected(String map){var a=map.split(",",-1);return gem.ordinal()<a.length?Style.parse(a[gem.ordinal()]):null;}
    private void send(String action,String arg){
        if(waiting)return;waiting=true;sentAt=System.nanoTime();
        PacketDistributor.sendToServer(new SanctuaryNet.Request(action,arg,view.token(),view.revision()));
    }
    private void previousGem(int delta){if(waiting)return;gem=Gem.values()[Math.floorMod(gem.ordinal()+delta,6)];page=0;rebuildWidgets();}
    private Entry item(Component label,Component tip,String verb,String arg,boolean allowed){
        return new Entry(label,tip,()->send(verb,arg),allowed);
    }
    @Override protected void init(){
        if(projectionHelp && view.kind().equals("altar")){fillProjectionHelp();return;}
        projectionHelp=false;
        var items=new ArrayList<Entry>();int bit=gem.bit();
        boolean has=(view.recorded()&bit)!=0,master=(view.mastered()&bit)!=0;
        if(view.kind().equals("altar")){
            if(!has){
                boolean eligible=(view.witnessed()&view.unlocks()&bit)!=0;
                String arg=gem.name();
                items.add(item(t("preview"),t(eligible?"preview_tip":"need_witness_tip"),"preview",arg,eligible));
                if(view.pending().equals("record/"+arg))items.add(item(t("record"),t("record_tip"),"record",arg,eligible));
            }else for(var s:Style.values())if(s.gem==gem){
                items.add(item(t("study_style",name(s)),t("style."+s.id()+".desc"),"study",s.id(),master));
                if(view.pending().equals("style/"+s.id()))
                    items.add(item(t("choose_training"),t("choose_training_tip"),"attune",s.id(),master));
            }
            if(!view.pending().isEmpty())items.add(item(t("cancel"),t("cancel_tip"),"cancel","",true));
            items.add(new Entry(t("projection_help"),t("projection_hint"),()->{projectionHelp=true;helpPage=0;rebuildWidgets();},true));
        }else if(view.guardianActive()){
            if(br.com.mineflux.client.ascension.AscensionClient.view(Minecraft.getInstance())!=null)
                items.add(new Entry(Component.translatable("ascension.mineflux.ui.cancel"),
                        Component.translatable("ascension.mineflux.ui.tip",ClientSetup.infinityTechKey(),ClientSetup.hubKey()),
                        ()->{if(br.com.mineflux.client.ascension.AscensionClient.cancel())onClose();},true));
            else items.add(item(t("guardian_cancel"),t("guardian_cancel_tip"),"guardian",gem.name(),true));
        }else{
            // The classical Flux trial remains under J. This is voluntary entry to a distinct environment.
            boolean six=(view.unlocks()&63)==63;
            boolean validSelection=InfinityScreen.ascensionSelectionAllowed();
            var tip=validSelection?Component.translatable("ascension.mineflux.ui.tip",ClientSetup.infinityTechKey(),ClientSetup.hubKey())
                    :Component.translatable("ascension.mineflux.unlicensed");
            items.add(item(Component.translatable("ascension.mineflux.ui.start"),tip,"ascension","normal",six&&validSelection&&!view.trialActive()));
            items.add(item(Component.translatable("ascension.mineflux.ui.accessible"),tip,"ascension","accessible",six&&validSelection&&!view.trialActive()));
            var activeStyle=selected(view.equipped());
            boolean equippedStyle=(view.mastered()&bit)!=0&&has&&activeStyle!=null;
            items.add(item(t("trial_enter",Integer.bitCount(view.trialRoutes()&3)),t(six?(view.trialWorldStatus().equals("HELD")?"trial_held_tip":"trial_enter_tip"):"trial_need_stones"),"infinite_trial","none",six&&!view.trialActive()&&!view.trialWorldStatus().equals("HELD")));
            if(equippedStyle)items.add(item(t("trial_style",name(activeStyle)),t("trial_style_tip"),"infinite_trial",activeStyle.id(),six&&!view.trialActive()&&!view.trialWorldStatus().equals("HELD")));
            for(var c:Case.values())if(c.gem()==gem)items.add(item(t("scenario."+c.id()),t("scenario."+c.id()+".desc"),"scenario",c.id(),true));
            var active=Case.parse(view.scenario());var style=selected(view.training());
            if(active!=null&&active.gem()==gem&&has&&master&&style!=null){
                if(view.phase()==2&&active.solution==style)
                    items.add(item(t("confirm_equip",name(style)),t("confirm_equip_tip"),"equip","",true));
                else {
                    items.add(item(t("cast"),t("style."+style.id()+".desc"),"cast","",true));
                    items.add(item(t("advance"),t("advance_tip"),"advance","",true));
                }
            }
            if(active!=null)items.add(item(t("cancel"),t("cancel_tip"),"cancel","",true));
            // Preserve the existing exercise order. The server owns eligibility and arena reservation.
            boolean earned=(view.guardianSeals()&bit)!=0;
            boolean eligible=has&&master&&(view.unlocks()&bit)!=0&&selected(view.equipped())!=null;
            items.add(item(t(earned?"guardian_repeat":"guardian"),t(eligible?"guardian_tip":"guardian_need_style"),"guardian",gem.name(),eligible));
        }
        int w=Math.min(440,width-16),x=(width-w)/2;
        int y=Math.min(Math.max(62,height-47),Math.min(110,Math.max(104,height/2-9)));
        int rows=Math.max(1,(height-y-27)/20);
        pages=Math.max(1,(items.size()+rows-1)/rows);page=Math.clamp(page,0,pages-1);
        var prev=new FluxButton(x,24,25,18,Component.literal("<"),b->previousGem(-1));addRenderableWidget(prev);
        var next=new FluxButton(x+w-25,24,25,18,Component.literal(">"),b->previousGem(1));addRenderableWidget(next);
        for(int i=page*rows;i<items.size()&&i<(page+1)*rows;i++){
            var item=items.get(i);var b=new FluxButton(x,y+(i-page*rows)*20,w,18,item.text(),v->item.action.run());
            b.active=item.active&&!waiting;b.setTooltip(Tooltip.create(item.tip));addRenderableWidget(b);
        }
        int fy=height-23;
        var b=new FluxButton(x,fy,25,18,Component.literal("<"),v->{page--;rebuildWidgets();});b.active=page>0;addRenderableWidget(b);
        var n=new FluxButton(x+28,fy,25,18,Component.literal(">"),v->{page++;rebuildWidgets();});n.active=page+1<pages;addRenderableWidget(n);
        addRenderableWidget(new FluxButton(x+w-66,fy,66,18,Component.translatable("gui.mineflux.done"),v->onClose()));
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float p){FluxUi.backdrop(g,width,height);}
    @Override public void render(GuiGraphics g,int mx,int my,float p){
        super.render(g,mx,my,p);
        int w=Math.min(440,width-16),x=(width-w)/2;
        if(projectionHelp){
            Hud.drawFitted(g,font,t("projection_help"),x,8,w,0xFFB2FFE6);
            int box=Math.max(20,Math.min(400,width-24)),left=(width-box)/2;
            for(int i=0;i<helpRows()&&i+helpPage*helpRows()<helpLines.size();i++)
                g.drawString(font,helpLines.get(i+helpPage*helpRows()),left,31+i*10,0xFFE3EBE7);
            int total=Math.max(1,(helpLines.size()+helpRows()-1)/helpRows());
            if(total>1)g.drawCenteredString(font,(helpPage+1)+"/"+total,width/2,height-39,0xFFC5E4CF);
            return;
        }
        Hud.drawFitted(g,font,title,x,8,w,0xFFB2FFE6);
        var label=t("gem."+gem.name().toLowerCase(Locale.ROOT));
        g.drawCenteredString(font,label,width/2,29,0xFFF2F5F0);
        var equipped=selected(view.equipped());var training=selected(view.training());
        Hud.drawFitted(g,font,t(equipped!=null&&(view.mastered()&gem.bit())==0?"inactive_style":"active_style",name(equipped)),x,45,w,0xFFD4E5DC);
        Hud.drawFitted(g,font,t("training_style",name(training)),x,56,w,0xFFD4E5DC);
        int listY=Math.min(Math.max(62,height-47),Math.min(110,Math.max(104,height/2-9))),space=listY-70;
        var feedback=t("feedback."+view.feedback());
        if(space>=9){var lines=font.split(feedback,w);for(int i=0;i<Math.min(lines.size(),space/10+1)&&70+i*10+9<=listY;i++)g.drawString(font,lines.get(i),x,70+i*10,0xFFFFD493);}
        if(view.kind().equals("arena")&&!view.scenario().isEmpty()&&space>=38)
            Hud.drawFitted(g,font,view.scenario().equals("relay")?t("cargo",view.metric()):t("phase."+Math.max(0,view.phase())),x,listY-11,w,0xFFC5E4CF);
        g.drawString(font,(page+1)+"/"+pages,x+57,height-18,0xFFC5E4CF);
        if(mx>=x&&mx<x+w&&my>=70&&my<listY&&space>=9&&font.split(feedback,w).size()>Math.max(1,space/10))
            g.renderTooltip(font,List.of(feedback),Optional.empty(),mx,my);
    }
    @Override public void tick(){if(waiting&&System.nanoTime()-sentAt>2_000_000_000L){waiting=false;rebuildWidgets();}}
    @Override public void onClose(){
        if(projectionHelp){projectionHelp=false;rebuildWidgets();return;}
        PacketDistributor.sendToServer(new SanctuaryNet.Request("close","",view.token(),view.revision()));
        minecraft.setScreen(null);
    }
    @Override public boolean isPauseScreen(){return false;}
}
