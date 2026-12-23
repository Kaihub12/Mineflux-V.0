package br.com.mineflux.client;

import br.com.mineflux.client.MineBriefingHint.Cue;
import br.com.mineflux.core.ExtractionHudSpace;
import br.com.mineflux.core.MineDynamics;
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
        return renderHeight(g,font,mc,state,left,top,rightColumn,safeBottom)>0;
    }

    static int renderHeight(GuiGraphics g,Font font,Minecraft mc,Network.MineState state,
                            int left,int top,int rightColumn,int safeBottom){
        if(mc.screen!=null||mc.player==null||mc.player.isSpectator()||mc.player.isCreative())return 0;
        var view=MineBriefingHint.from(state.round(),state.secondsLeft(),state.veinStatus(),state.veinZone(),
                MineDynamics.Phase.byId(state.dynamicPhase()),state.dynamicZone(),state.strataSample());
        if(view.primary()==Cue.NONE)return 0;

        int rowHeight=font.lineHeight+2;
        var fit=ExtractionHudSpace.fit(left,top,rightColumn,safeBottom,rowHeight);
        if(fit.rowCount()==0)return 0;
        int width=fit.width()-16,limit=fit.rowCount();
        int accent=view.urgent()?AMBER:color(view.primary());
        var rows=new ArrayList<Row>();
        // Uma instrução textual de resgate não é bússola: permanece também no perfil Mínimo.
        var rescue=MineNavigationHud.rimHint(mc,state);
        boolean rescueShown=rescue!=null && (appendOne(rows,rescue,AMBER,font,width,limit)
                ||appendOne(rows,Component.translatable("round.mineflux.rim.button"),AMBER,font,width,limit));
        boolean sampleCombined=!rescueShown&&view.secondary()==Cue.SAMPLE_READY&&view.showEndHint()&&limit==1
                &&appendOne(rows,text("strata_exit_short"),accent,font,width,limit);
        if(!sampleCombined&&!cue(rows,view.primary(),view,accent,font,width,limit)&&!rescueShown)return 0;

        // Se houver só duas linhas, não deixe o marcador sobrescrever o selo já confirmado.
        if(view.secondary()==Cue.SAMPLE_READY&&!sampleCombined)
            cue(rows,view.secondary(),view,PURPLE,font,width,limit);
        // A direção da mina é texto estático, não depende do minimapa gráfico do Nexus.
        if(!rescueShown&&view.showDirection()){
            var direction=MineNavigationHud.line(mc,state,view.decision());
            if(direction!=null)append(rows,direction,LIGHT,font,width,limit);
        }
        var exit=HudActionHint.exit(view,ImpactEffects.tutorial(),
                ClientSetup.extractionKeyBound(),ClientSetup.menuKeyBound());
        if(exit==HudActionHint.Action.PHYSICAL_ONLY)
            appendShortDetail(rows,text("physical_only"),text("physical_short"),BLUE,font,width,limit);
        else if(exit==HudActionHint.Action.EXTRACTION){
            var key=ClientSetup.hubKey(); // A tecla do Nexus abre Extração enquanto estamos na mina.
            appendShortDetail(rows,text("open_extraction",key),text("open_extraction_short",key),LIGHT,font,width,limit);
        }else if(exit==HudActionHint.Action.GUIDE_EXTRACTION){
            var key=ClientSetup.menuKey();
            appendShortDetail(rows,text("guide_extraction",key),text("guide_extraction_short",key),LIGHT,font,width,limit);
        }
        if(view.secondary()!=Cue.SAMPLE_READY&&view.secondary()!=Cue.NONE)
            cue(rows,view.secondary(),view,color(view.secondary()),font,width,limit);

        int h=10+rows.size()*rowHeight,w=fit.width();
        g.fill(left,top,left+w,top+h,0xEA151D28);
        g.fill(left,top,left+2,top+h,accent);
        int y=top+5;
        for(var row:rows){
            g.drawString(font,row.text(),left+8,y,row.color());
            y+=rowHeight;
        }
        return h;
    }

    private static int color(Cue cue){
        return switch(cue){
            case VEIN_OFFER, VEIN_WAIT, VEIN_MINE, VEIN_EXIT, VEIN_INCOMPLETE -> BLUE;
            case SAMPLE_MINE, SAMPLE_READY, SAMPLE_INCOMPLETE -> PURPLE;
            default -> AMBER;
        };
    }

    private static boolean cue(ArrayList<Row> rows,Cue cue,MineBriefingHint.View view,int color,
                               Font font,int width,int limit){
        if(rows.size()>=limit||cue==Cue.NONE)return false;
        var band=view.band();
        String base=switch(cue){
            case TIME_OUT -> "time_out";
            case EXIT_TIME -> "time_short";
            case EXIT_FULL -> "space_short";
            case VEIN_OFFER -> "vein_offer";
            case VEIN_WAIT -> "vein_wait";
            case VEIN_MINE -> "vein_progress";
            case VEIN_EXIT -> view.urgent()?"time_vein":"vein_ready";
            case VEIN_INCOMPLETE -> "vein_incomplete";
            case SAMPLE_MINE -> "strata_mine";
            case SAMPLE_READY -> "strata_complete";
            case SAMPLE_INCOMPLETE -> "strata_incomplete";
            default -> throw new IllegalArgumentException("Cue sem texto: "+cue);
        };
        Component full=switch(cue){
            case SAMPLE_MINE -> text(base,view.sampleCount(),band.minY(),band.maxY());
            case SAMPLE_INCOMPLETE -> text(base,view.sampleCount());
            default -> text(base);
        };
        Component shortText=switch(cue){
            case TIME_OUT -> text("time_out_short");
            case EXIT_TIME -> text("time_short_compact");
            case EXIT_FULL -> text("space_short_compact");
            case VEIN_OFFER -> text("vein_offer_compact");
            case VEIN_WAIT -> text("vein_wait_short");
            case VEIN_MINE -> text("vein_progress_short");
            case VEIN_EXIT -> text("vein_ready_compact");
            case VEIN_INCOMPLETE -> text("vein_incomplete_compact");
            case SAMPLE_MINE -> text("strata_mine_compact",view.sampleCount());
            case SAMPLE_INCOMPLETE -> text("strata_compact",view.sampleCount());
            case SAMPLE_READY -> text("strata_compact",3);
            default -> full;
        };
        if(appendOne(rows,full,color,font,width,limit)||appendOne(rows,shortText,color,font,width,limit))return true;
        // Avisa o que fazer antes de relegar o objetivo à cor. As versões mais curtas não são cortadas.
        Component tiny=switch(cue){
            case VEIN_OFFER -> text("vein_offer_tiny");
            case VEIN_WAIT -> text("vein_wait_tiny");
            case VEIN_MINE -> text("vein_progress_tiny");
            case VEIN_EXIT -> text("vein_exit_tiny");
            case VEIN_INCOMPLETE -> text("vein_incomplete_tiny");
            case SAMPLE_MINE -> text("strata_compact",view.sampleCount());
            default -> shortText;
        };
        // A oferta traz a ação e o local em um único texto. Em uma coluna estreita, prefira
        // quebrar essa instrução antes de cair no rótulo sem ação; nunca acrescente outra instrução igual.
        if(cue==Cue.VEIN_OFFER)
            return append(rows,shortText,color,font,width,limit)||appendOne(rows,tiny,color,font,width,limit);
        return appendOne(rows,tiny,color,font,width,limit)||append(rows,shortText,color,font,width,limit);
    }

    private static void appendShortDetail(ArrayList<Row> rows,Component full,Component fallback,int color,
                                          Font font,int width,int limit){
        if(!appendOne(rows,full,color,font,width,limit)&&!appendOne(rows,fallback,color,font,width,limit))
            append(rows,full,color,font,width,limit);
    }

    private static boolean appendOne(ArrayList<Row> rows,Component text,int color,Font font,int width,int limit){
        if(rows.size()>=limit||font.width(text)>width)return false;
        rows.add(new Row(text.getVisualOrderText(),color));
        return true;
    }

    private static boolean append(ArrayList<Row> rows,Component text,int color,Font font,int width,int limit){
        if(rows.size()>=limit)return false;
        var lines=font.split(text,width);
        if(lines.isEmpty()||lines.size()+rows.size()>limit)return false;
        for(var line:lines)rows.add(new Row(line,color));
        return true;
    }
}
