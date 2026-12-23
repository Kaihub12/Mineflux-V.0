package br.com.mineflux.client;

import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineRoundViewport;
import br.com.mineflux.core.MineTheme;
import br.com.mineflux.core.MiningFrenzy;
import br.com.mineflux.net.Network;
import java.util.Locale;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Durante a expedição há uma única coluna de instrumentos. O restante da tela pertence à mina. */
final class MineRoundHud {
    private static final int X=MineRoundViewport.PAD, GAP=MineRoundViewport.GAP;
    private static final int SURFACE=0xEA151D28, RULE=0xFF455064, TEXT=0xFFF1F5F9,
            MUTED=0xFFCFDAE6, AMBER=0xFFFFCF77, AQUA=0xFF83E7DD, VIOLET=0xFFE3C8FF;
    private MineRoundHud() {}

    /** O retorno informa se a dica de tutorial (reservada na parte inferior) ainda cabe. */
    static boolean render(GuiGraphics g,Minecraft mc,Network.MineState s,int sidebarLeft,int tutorialTop){
        var rail=MineRoundViewport.fit(g.guiWidth(),g.guiHeight(),sidebarLeft);
        if(!rail.visible())return true;
        Font font=mc.font;
        var mine=MineLayout.Mine.byId(s.round().mine());
        int width=rail.width(),bottom=rail.safeBottom();
        int limit=tutorialTop<0?bottom:Math.min(bottom,tutorialTop-GAP);
        int y=X+MineRoundViewport.HEADER+GAP;
        boolean showTutorial=limit>=y;
        if(!showTutorial)limit=bottom;
        drawVitals(g,font,s,mine,width);
        int noteHeight=10+rail.extractionRows()*(font.lineHeight+2);
        int note=ExtractionHud.renderHeight(g,font,mc,s,X,y,X+width+6,Math.min(limit,y+noteHeight));
        if(note==0&&limit<bottom){
            // O tutorial genérico não impede a leitura de uma instrução de saída que realmente existe.
            note=ExtractionHud.renderHeight(g,font,mc,s,X,y,X+width+6,Math.min(bottom,y+noteHeight));
            if(note>0){showTutorial=false;limit=bottom;}
        }
        if(note>0)y+=note+GAP;

        var arcana=ArcanaFieldHud.read(mc,s);
        // Em área curta, mantenha pelo menos o poder indicado pelo servidor, se couber.
        int roomForStatus=limit-(arcana.compact()==null?0:14+GAP);
        y+=drawStatus(g,font,mc,s,mine,width,y,roomForStatus,rail.statusRows());
        int rows=rail.arcanaRows(y,limit);
        if(arcana.compact()!=null&&rows>0)ArcanaFieldHud.render(g,font,arcana,X,y,width,rows);
        return showTutorial;
    }

    private static void drawVitals(GuiGraphics g, Font font,Network.MineState state,MineLayout.Mine mine,int w){
        var r=state.round();
        int secs=Math.max(0,state.secondsLeft()),used=r.used(),capacity=r.capacity(),x=X,y=X;
        var mineText=Component.translatable("mine.mineflux."+mine.name().toLowerCase(Locale.ROOT));
        int mineral=MineTheme.of(mine).color|0xFF000000;
        String clock=RoundScreen.clock(secs);
        int tw=font.width(clock),tx=x+w-5-tw;
        g.fill(x,y,x+w,y+MineRoundViewport.HEADER,SURFACE);
        g.fill(x,y,x+2,y+MineRoundViewport.HEADER,mineral);
        fit(g,font,mineText,x+7,y+5,tx-x-17,TEXT);
        if(tx-x>=20){
            g.renderOutline(tx-9,y+6,6,6,secs<=10?AMBER:MUTED);
            g.fill(tx-7,y+5,tx-5,y+6,secs<=10?AMBER:MUTED);
            g.fill(tx-6,y+7,tx-5,y+9,secs<=10?AMBER:MUTED);
        }
        g.drawString(font,clock,tx,y+5,secs<=10?AMBER:TEXT,false);
        var counts=RoundScreen.text("capacity",used,capacity);
        if(font.width(counts)>w-12)
            counts=Component.literal(HudNumber.shortValue(used)+" / "+HudNumber.shortValue(capacity));
        boolean full=capacity>0&&used>=capacity;
        fit(g,font,counts,x+7,y+19,w-12,full?AMBER:MUTED);
        int span=w-12,bar=MineRoundViewport.gauge(used,capacity,span);
        g.fill(x+7,y+30,x+7+span,y+33,RULE);
        if(bar>0)g.fill(x+7,y+30,x+7+bar,y+33,full?AMBER:mineral);
    }

    private static int drawStatus(GuiGraphics g,Font f,Minecraft mc,Network.MineState s,MineLayout.Mine mine,
                                  int width,int y,int bottom,int maxRows){
        int rh=f.lineHeight+2,rows=Math.min(maxRows,Math.max(0,bottom-y-6)/rh);
        if(rows==0)return 0;
        var section=new Status(g,f,width,y,rh,rows);
        var phase=MineDynamics.Phase.byId(s.dynamicPhase());
        if(s.dynamicZone()>=0&&s.dynamicZone()<4&&(phase==MineDynamics.Phase.ACTIVE||phase==MineDynamics.Phase.WARNING)){
            var zone=Component.translatable(MineDynamics.zoneNameKey(s.dynamicZone()));
            var signal=Component.translatable("hud.mineflux.dynamic."+MineTheme.of(mine).key
                    +(phase==MineDynamics.Phase.ACTIVE?".active":".warning"),zone,s.dynamicSeconds());
            section.add(signal,Component.empty().append(zone).append(" · "+s.dynamicSeconds()+" s"),phase==MineDynamics.Phase.ACTIVE?AQUA:AMBER);
        }
        var frenzy=ClientHandlers.frenzy;
        long tick=mc.level.getGameTime();
        if(frenzy!=null&&frenzy.round().equals(s.round().id())){
            boolean active=frenzy.activeUntil()>tick,cooling=!active&&frenzy.readyAt()>tick,
                    ready=!active&&!cooling&&frenzy.charge()>=MiningFrenzy.MAX_CHARGE;
            if(active||cooling||frenzy.charge()>0){
                var status=active?Component.translatable("hud.mineflux.frenzy.active",(frenzy.activeUntil()-tick+19)/20):
                        cooling?Component.translatable("hud.mineflux.frenzy.cooldown",(frenzy.readyAt()-tick+19)/20):
                        Component.translatable(ready?"hud.mineflux.frenzy.ready":"hud.mineflux.frenzy.charging");
                var line=Component.translatable("hud.mineflux.frenzy.compact",frenzy.charge(),status);
                if(ready&&!ClientSetup.FRENZY_KEY.isUnbound()){
                    var key=ClientSetup.FRENZY_KEY.getTranslatedKeyMessage();
                    line=Component.literal("[").append(key).append("] ").append(line);
                }
                section.add(line,null,active||ready?AQUA:VIOLET);
            }
        }
        var combo=ClientHandlers.combo;
        if(combo!=null&&combo.round().equals(s.round().id())){
            long t=Math.max(0,combo.expires()-tick);
            int count=t>0?combo.count():0;
            if(count>0||combo.charges()>0)section.add(Component.translatable("hud.mineflux.combo",count,(t+19)/20,combo.charges()),null,VIOLET);
        }
        if(s.resetLeft()>=0&&s.resetLeft()<=15)
            section.add(Component.translatable("hud.mineflux.reset",RoundScreen.clock(s.resetLeft())),null,MUTED);
        // Never displace timer, extraction, tutorial, Arcana or a warning to show the gauntlet.
        if(section.count<section.limit){
            var gauntlet=InfinityScreen.hudStatus();
            if(gauntlet!=null)section.add(gauntlet,null,AMBER);
        }
        return section.draw();
    }

    /** Expande no máximo duas linhas; o quadro não existe quando não houver informação contextual. */
    private static final class Status {
        final GuiGraphics g; final Font font; final int w,top,rh,limit;
        final FormattedCharSequence[] text;
        final int[] colors;
        int count;
        Status(GuiGraphics g,Font font,int w,int top,int rh,int limit){
            this.g=g;this.font=font;this.w=w;this.top=top;this.rh=rh;this.limit=limit;
            this.text=new FormattedCharSequence[limit];this.colors=new int[limit];
        }
        void add(Component message,Component fallback,int ink){
            if(count>=limit)return;
            int budget=w-13;
            if(font.width(message)<=budget){push(message.getVisualOrderText(),ink);return;}
            if(count+1<limit){
                var wrapped=font.split(message,budget);
                if(!wrapped.isEmpty()&&wrapped.size()<=Math.min(2,limit-count)){
                    for(var row:wrapped)push(row,ink);
                    return;
                }
            }
            Component label=fallback==null?message:fallback;
            if(font.width(label)>budget)
                label=Component.literal(font.plainSubstrByWidth(label.getString(),Math.max(0,budget-font.width("…")))+"…");
            push(label.getVisualOrderText(),ink);
        }
        private void push(FormattedCharSequence row,int ink){text[count]=row;colors[count++]=ink;}
        private int draw(){
            if(count==0)return 0;
            int h=6+count*rh;
            g.fill(X,top,X+w,top+h,SURFACE);
            for(int i=0;i<count;i++){
                int y=top+3+i*rh;
                g.fill(X+3,y+2,X+5,y+4,colors[i]);
                g.drawString(font,text[i],X+8,y,colors[i],false);
            }
            return h+GAP;
        }
    }

    private static void fit(GuiGraphics g,Font font,Component text,int x,int y,int w,int color){
        if(w<=0)return;
        if(font.width(text)<=w){g.drawString(font,text,x,y,color,false);return;}
        int n=w-font.width("…");
        if(n>0)g.drawString(font,font.plainSubstrByWidth(text.getString(),n)+"…",x,y,color,false);
    }
}
