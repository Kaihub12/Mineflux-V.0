package br.com.mineflux.client.trial;

import br.com.mineflux.net.TrialNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;
import java.util.ArrayList;

/** Compact, unobtrusive objective within the existing MineFlux HUD layer.
 * The world cues remain available with HUD and particles disabled. */
public final class TrialObjectiveHud {
    private TrialObjectiveHud(){}
    private static final int MINT=0xff8ee2b3, AMBER=0xffffc36c, TEXT=0xffe4e8e4, SOFT=0xffc3c8cc;
    /** Delegate here from Hud.render, passing its scoreboard-safe leftEdge. */
    public static void render(GuiGraphics g,Minecraft mc,int sidebarLeft){
        if(mc.player==null||mc.level==null||mc.options.hideGui||mc.getDebugOverlay().showDebugScreen()
                ||mc.screen!=null)return;
        var v=TrialWorldCues.view(mc);if(v==null)return;
        int w=Math.min(184,Math.min(g.guiWidth()/2-4,sidebarLeft-12));
        // On unusually small screens or a wide scoreboard do not obscure the crosshair.
        if(w<104||g.guiHeight()<100)return;
        int x=8,y=8,pad=7,freedom=w-2*pad;
        int stage=switch(v.phase()){case "CARTOGRAPHY"->1;case "TEAR"->2;case "EXODUS","COMPLETE"->3;default->0;};
        Font f=mc.font;
        Component label=Component.translatable("hud.mineflux.trial.title");
        Component objective=objective(v),status=status(v);
        List<FormattedCharSequence> rows=f.split(objective,freedom);
        List<FormattedCharSequence> sub=status==null?List.of():f.split(status,freedom);
        int maxLines=Math.min(5,Math.max(1,(g.guiHeight()/2-35)/10));
        if(rows.size()+sub.size()>maxLines){
            // Essential instruction comes first. Suppress detail instead of colliding with the hotbar.
            sub=List.of();if(rows.size()>maxLines)return;
        }
        // Optional hints yield before the actual objective and server status.
        List<FormattedCharSequence> hints=new ArrayList<>();
        for(Component hint: hints(v)){
            var lines=f.split(hint,freedom);
            if(rows.size()+sub.size()+hints.size()+lines.size()<=maxLines)hints.addAll(lines);
        }
        int h=27+10*(rows.size()+sub.size()+hints.size());
        g.fill(x+2,y+2,x+w+2,y+h+2,0x55101720);
        g.fillGradient(x,y,x+w,y+h,0xf0182631,0xed101a22);
        g.fill(x,y,x+w,y+1,0xff526264);
        g.fill(x,y+1,x+2,y+h,0xffa98b61);
        drawFitted(g,f,label,x+pad,y+5,freedom-25,BONE());
        if(stage>0)g.drawString(f,stage+"/3",x+w-pad-f.width(stage+"/3"),y+5,TEXT);
        int px=x+pad,barWidth=w-2*pad;
        for(int k=0;k<3;k++){
            int a=px+k*barWidth/3,b=px+(k+1)*barWidth/3-2;
            g.fill(a,y+17,b,y+19,k<stage?MINT:0xff455054);
        }
        for(int i=0;i<rows.size();i++)g.drawString(f,rows.get(i),x+pad,y+23+i*10,TEXT);
        int tint=v.phase().equals("EXODUS")&&v.pressureTicks()<=60?AMBER:SOFT;
        if(v.phase().equals("TEAR")&&v.valid())tint=MINT;
        for(int i=0;i<sub.size();i++)g.drawString(f,sub.get(i),x+pad,y+23+10*(rows.size()+i),tint);
        for(int i=0;i<hints.size();i++)g.drawString(f,hints.get(i),x+pad,y+23+10*(rows.size()+sub.size()+i),0xffa4b5b3);
    }
    private static int BONE(){return 0xffffe3ae;}
    static List<Component> hints(TrialNet.View v){
        if(v.returning())return List.of();
        var hints=new ArrayList<Component>(2);
        hints.add(Component.translatable("hud.mineflux.trial.leave_hint"));
        if(!v.styleUsed()&&switch(v.style()){
            case "SALTO","TRAVESSIA" -> v.phase().equals("CARTOGRAPHY")&&v.route().equals("NONE");
            case "IMPACTO","FRATURA","VEU","ESTRUTURA","FOCO","PERCEPCAO" -> v.phase().equals("TEAR");
            case "RESGATE","CONDUCAO","SUSTENTACAO" -> v.phase().equals("EXODUS");
            case "RECOMPOSICAO" -> v.phase().equals("EXODUS")&&v.progress()>0;
            default -> false;
        })hints.add(Component.translatable("hud.mineflux.trial.style_hint"));
        return hints;
    }
    private static void drawFitted(GuiGraphics g,Font f,Component c,int x,int y,int width,int argb){
        if(f.width(c)<=width){g.drawString(f,c,x,y,argb);return;}
        int budget=width-f.width("…");if(budget>0)g.drawString(f,f.plainSubstrByWidth(c.getString(),budget)+"…",x,y,argb);
    }
    static Component objective(TrialNet.View v){
        String key;
        if(v.returning())key="returning";
        else key=switch(v.phase()){
            case "CARTOGRAPHY"->v.route().equals("NONE")?"route":"anchor";
            case "TEAR"->v.valid()?"confirm":"plates";
            case "EXODUS"->v.pressureTicks()<=60?"shelter":v.progress()>=2?"exit":"escort";
            case "COMPLETE"->"complete";
            case "FAILED"->"failed";
            default->"returning";
        };
        return Component.translatable("hud.mineflux.trial."+key);
    }
    static Component status(TrialNet.View v){
        if(v.returning())return null;
        return switch(v.phase()){
            case "TEAR"->Component.translatable("hud.mineflux.trial.circuit",v.destinations(),
                    Component.translatable("hud.mineflux.trial.leak."+(v.dissipator()?"yes":"no")));
            case "EXODUS"->Component.translatable("hud.mineflux.trial.pressure",v.progress(),Math.max(0,(v.pressureTicks()+19)/20));
            default->null;
        };
    }
}
