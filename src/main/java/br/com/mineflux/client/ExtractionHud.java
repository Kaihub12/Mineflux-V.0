package br.com.mineflux.client;

import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionHudSpace;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.StrataSample;
import br.com.mineflux.net.Network;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Resumo contextual da rodada, sem ações automáticas nem previsão de tempo até a saída. */
final class ExtractionHud {
    private static final int LIGHT=0xFFE2E8F0, AMBER=0xFFFFD773, PURPLE=0xFFD6AAFF, BLUE=0xFF91F0F4;
    private record Row(FormattedCharSequence text,int color){}
    private ExtractionHud(){}

    private static Component text(String key,Object... args){
        return Component.translatable("hud.mineflux.extract."+key,args);
    }

    static boolean render(GuiGraphics g,Font font,Minecraft mc,Network.MineState state,
                       int left,int top,int rightColumn,int safeBottom){
        var round=state.round();
        if(!round.active()||mc.screen!=null)return false;
        int veins=state.veinStatus(),strata=state.strataSample();
        boolean ready=veins==FerroUnstableVein.HUD_STABILIZED;
        boolean stabilizing=veins==FerroUnstableVein.HUD_IN_PROGRESS,sample=StrataSample.active(strata);
        // A oferta (status 1) já tem actionbar e não representa adesão.
        boolean canStabilize=stabilizing&&state.veinZone()>=0&&state.veinZone()==state.dynamicZone()
                &&MineDynamics.Phase.byId(state.dynamicPhase())==MineDynamics.Phase.ACTIVE;
        Component veinCue=text(canStabilize?"vein_progress":"vein_wait");
        var contract=ready?ExtractionDecision.Contract.CONFIRMED
                :stabilizing?ExtractionDecision.Contract.IN_PROGRESS:ExtractionDecision.Contract.NONE;
        int seconds=Math.max(0,state.secondsLeft());
        var rec=ExtractionDecision.evaluate(round,seconds,contract);
        if(rec==ExtractionDecision.Recommendation.UNAVAILABLE
                ||rec==ExtractionDecision.Recommendation.CONTINUE&&!stabilizing&&!sample)return false;

        int rowHeight=font.lineHeight+2;
        var fit=ExtractionHudSpace.fit(left,top,rightColumn,safeBottom,rowHeight);
        if(fit.rowCount()==0)return false;
        int width=fit.width()-16, rowsMax=fit.rowCount();
        boolean timeOut=seconds==0;
        int accent=rec==ExtractionDecision.Recommendation.EXTRACT_TIME||timeOut?AMBER
                :ready||stabilizing?BLUE:sample?PURPLE:AMBER;
        Component reason=timeOut?text("time_out"):
                switch(rec){
                    case EXTRACT_TIME -> text(ready?"time_vein":"time_short");
                    case EXTRACT_CAPACITY -> text("space_short");
                    case EXTRACT_CONTRACT -> text("vein_ready");
                    case CONTINUE,UNAVAILABLE -> stabilizing?veinCue:sampleLabel(strata);
                };
        var direction=!timeOut&&ImpactEffects.minimap()?MineNavigationHud.line(mc,state,rec):null;
        Component compact=ready&&!timeOut?text("physical_short"):timeOut?text("time_out")
                :stabilizing&&rec==ExtractionDecision.Recommendation.CONTINUE?text(canStabilize?"vein_progress_short":"vein_wait_short")
                :rec==ExtractionDecision.Recommendation.CONTINUE?sampleLabel(strata):text("leave_short");
        // O HUD já mostra tempo e mochila. Aqui, preserve a ação e a orientação.
        var rows=new ArrayList<Row>();
        if(direction!=null&&rowsMax<=3)append(rows,compact,accent,font,width,1);
        if(rows.isEmpty()&&!append(rows,reason,accent,font,width,rowsMax)
                &&!append(rows,compact,accent,font,width,rowsMax))return false;
        if(direction!=null)append(rows,direction,0xFFF4F8FF,font,width,rowsMax);
        if(!timeOut&&ready)append(rows,text("vein_exit",ClientSetup.roundKey()),BLUE,font,width,rowsMax);
        if(!timeOut&&stabilizing&&rec!=ExtractionDecision.Recommendation.CONTINUE
                &&!append(rows,veinCue,BLUE,font,width,rowsMax))
            append(rows,text(canStabilize?"vein_progress_short":"vein_wait_short"),BLUE,font,width,rowsMax);
        if(!timeOut&&sample&&(stabilizing||rec!=ExtractionDecision.Recommendation.CONTINUE))
            append(rows,sampleLabel(strata),PURPLE,font,width,rowsMax);
        if(!timeOut&&!ready&&(rec==ExtractionDecision.Recommendation.EXTRACT_TIME||rec==ExtractionDecision.Recommendation.EXTRACT_CAPACITY))
            append(rows,text("end_hint",ClientSetup.roundKey()),LIGHT,font,width,rowsMax);
        int h=10+rows.size()*rowHeight,w=fit.width();
        g.fill(left,top,left+w,top+h,0xE0101725);
        g.fill(left,top,left+2,top+h,accent);
        int y=top+5;
        for(var row:rows){
            g.drawString(font,row.text(),left+8,y,row.color());
            y+=rowHeight;
        }
        return true;
    }

    private static Component sampleLabel(int strata){
        return StrataSample.complete(strata)?text("strata_complete"):text("strata",StrataSample.count(strata));
    }

    private static boolean append(ArrayList<Row> rows,Component text,int color,Font font,int width,int limit){
        var lines=font.split(text,width);
        if(lines.size()+rows.size()>limit)return false;
        for(var line:lines)rows.add(new Row(line,color));
        return true;
    }
}
