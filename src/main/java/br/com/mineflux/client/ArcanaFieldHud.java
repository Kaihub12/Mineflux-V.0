package br.com.mineflux.client;

import br.com.mineflux.core.ArcanaHudLayout;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.Gear;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.item.ServicePickaxe;
import br.com.mineflux.net.Network;
import br.com.mineflux.registry.ModContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Adapta o snapshot atual às linhas do HUD, sem enviar ações. */
final class ArcanaFieldHud {
    private static final int LIGHT=0xFFE7F0FA, ARCANA=0xFFE4CAFC, WARNING=0xFFFFD773;
    private enum Mark { CARD, TOOL, EFFECT }
    record Line(Component text, int color, Component shortText, Mark mark) {}
    record View(List<Line> lines, Line compact, Component title, int energy) {}
    private static final View NONE=new View(List.of(),null,null,-1);
    private ArcanaFieldHud() {}

    static View read(Minecraft mc,Network.MineState state){
        var p=mc.player;
        var round=state.round();
        if(mc.screen!=null||!p.isAlive()||p.isCreative()||p.isSpectator()||!round.active()
                ||!ArcanaHudHint.inChamber(state.chamberX(),p.getX(),p.getY(),p.getZ()))return NONE;
        var effect=ArcanaHudHint.effect(round,true,state.deckBonus());
        var effectLine=effectLine(effect);
        var power=ClientHandlers.powers;
        if(power==null||!ArcanaHudHint.current(round,true,power.round())
                ||(power.tool()==ActivePower.NONE&&power.card()==ActivePower.NONE))
            return effectLine==null?NONE:new View(List.of(effectLine),effectLine,null,-1);

        var stack=p.getMainHandItem();
        var gear=Gear.byId(round.toolId());
        boolean loan=ServicePickaxe.belongsTo(stack,round.id())&&(gear==null
                ?round.toolId().isEmpty()&&stack.is(ModContent.SERVICE_PICKAXE.get())
                :stack.is(ModContent.gearItem(gear))&&EvolvingTool.level(stack)==round.toolLevel());
        long tick=mc.level.getGameTime();
        var cardState=ArcanaHudHint.readiness(round,true,power.round(),power.card(),power.cardReadyAt(),tick,
                power.energy(),power.cardCost(),loan,state.secondsLeft(),effect);
        var toolState=ArcanaHudHint.readiness(round,true,power.round(),power.tool(),power.toolReadyAt(),tick,
                power.energy(),power.toolCost(),loan,state.secondsLeft(),effect);
        var cardLine=powerLine(power.card(),cardState,ClientSetup.cardPowerKey(),!ClientSetup.CARD_POWER_KEY.isUnbound(),p.isShiftKeyDown(),Mark.CARD);
        var toolLine=powerLine(power.tool(),toolState,ClientSetup.TOOL_POWER_KEY.getTranslatedKeyMessage(),
                !ClientSetup.TOOL_POWER_KEY.isUnbound(),false,Mark.TOOL);
        var owner=ArcanaHudHint.source(power.card());
        var rows=new ArrayList<Line>(3);
        boolean running=switch(effect.kind()){case BOON,COSMIC,SHADOW -> true;default -> false;};
        // O primeiro fato continua verdadeiro mesmo quando cabe só uma linha.
        if(running&&effectLine!=null)rows.add(effectLine);
        if(cardLine!=null)rows.add(cardLine);
        if(toolLine!=null)rows.add(toolLine);
        if(!running&&effectLine!=null)rows.add(effectLine);
        if(rows.isEmpty())return NONE;
        Component title=owner==null?text("powers"):ArcanaText.name(owner);
        return new View(List.copyOf(rows),rows.getFirst(),title,power.energy());
    }

    private static Line effectLine(ArcanaHudHint.Effect effect){
        Component content=switch(effect.kind()){
            case PASSIVE -> text("passive",ArcanaText.name(effect.card()));
            case CONDITIONAL -> text("conditional",ArcanaText.name(effect.card()));
            case BOON -> text("boon",Component.translatable(effect.power().nameKey()),effect.seconds());
            case SHADOW -> Component.translatable("hud.mineflux.shadow",ArcanaText.name(effect.card()),effect.seconds());
            case COSMIC -> Component.translatable("hud.mineflux.cosmic."+effect.phase().name().toLowerCase(Locale.ROOT));
            case NONE,UNKNOWN -> null;
        };
        if(content==null)return null;
        Component shortText=switch(effect.kind()){
            case BOON -> text("active_time",effect.seconds());
            case SHADOW -> text("shadow_time",effect.seconds());
            default -> content;
        };
        int color=switch(effect.kind()){case SHADOW -> WARNING;case BOON,COSMIC -> ARCANA;default -> LIGHT;};
        return new Line(content,color,shortText,Mark.EFFECT);
    }

    private static Line powerLine(ActivePower power,ArcanaHudHint.Readiness ready,Component key,boolean bound,boolean crouching,Mark mark){
        if(ready.status()==ArcanaHudHint.Status.ABSENT)return null;
        var status=switch(ready.status()){
            case COOLDOWN -> text("cooldown",ready.cooldownSeconds());
            case SPENT -> text("spent");
            case TOOL -> text("tool");
            case ENERGY -> text("energy",ready.energyMissing());
            case SPACE -> text("space");
            case TIME -> text("time");
            case SACRIFICE -> text("sacrifice");
            case TARGET -> text("target");
            case EFFECT -> text("effect");
            case READY -> text("available");
            case ABSENT -> Component.empty();
        };
        var action=ArcanaHudHint.action(ready,ImpactEffects.tutorial(),bound,crouching);
        var name=Component.translatable(power.nameKey());
        if(action==ArcanaHudHint.Action.PRESS)return new Line(text("press",key,name),0xFF8CE4DE,text("activate_key",key),mark);
        if(action==ArcanaHudHint.Action.REFERENCE)status=text("reference",status,key);
        int color=ready.status()==ArcanaHudHint.Status.READY?ARCANA:LIGHT;
        return new Line(text("power",name,status),color,status,mark);
    }

    /** No máximo 14/24/34 px. Em faixa estreita, o motivo/atalho prevalece sobre um nome cortado. */
    static void render(GuiGraphics g,Font font,View view,int x,int y,int width,int rows){
        if(view==null)return;
        var layout=ArcanaHudLayout.plan(width,rows,view.lines().size(),view.energy()>=0);
        if(layout.count()==0)return;
        int edge=x+width-4;
        g.fill(x,y,x+width,y+layout.height(),0xE3151D28);
        g.fill(x,y,x+2,y+layout.height(),0xFFB8A3DD);
        int ty=y+3;
        if(layout.header()){
            glyph(g,x+5,ty,view.lines().getFirst().mark(),ARCANA);
            int boundary=energy(g,font,view.energy(),edge,ty,edge-(x+15),Math.min(45,font.width(view.title())));
            fit(g,font,view.title(),x+15,ty,boundary-(x+15),ARCANA);
            ty+=10;
        }
        for(int i=0;i<layout.count();i++){
            Line line=view.lines().get(i);
            glyph(g,x+5,ty,line.mark(),line.color());
            int tx=x+15;
            int boundary=!layout.header()&&i==0&&view.energy()>=0
                    ?energy(g,font,view.energy(),edge,ty,edge-tx,font.width(line.text())):edge;
            int budget=boundary-tx;
            Component label=font.width(line.text())<=budget?line.text():line.shortText();
            fit(g,font,label,tx,ty,budget,line.color());
            ty+=10;
        }
    }

    private static int energy(GuiGraphics g,Font font,int energy,int right,int y,int available,int textWidth){
        int current=Math.clamp(energy,0,ActivePowers.MAX_ENERGY);
        String number=current+"/"+ActivePowers.MAX_ENERGY;
        int w=8+font.width(number);
        if(!ArcanaHudLayout.fitsEnergy(available,w,textWidth))return right;
        int x=right-w;
        g.fill(x+3,y,x+6,y+2,0xFF9DE5E1);
        g.fill(x+1,y+2,x+5,y+4,0xFF9DE5E1);
        g.fill(x+3,y+4,x+5,y+6,0xFF9DE5E1);
        g.fill(x+2,y+6,x+4,y+7,0xFF9DE5E1);
        g.drawString(font,number,x+8,y,0xFFD1E8EA,false);
        return x-5;
    }

    private static void glyph(GuiGraphics g,int x,int y,Mark mark,int ink){
        switch(mark){
            case CARD -> {
                g.renderOutline(x,y+1,6,7,ink);
                g.fill(x+2,y+3,x+4,y+5,ink);
            }
            case TOOL -> {
                g.fill(x,y+1,x+5,y+3,ink); g.fill(x+4,y+2,x+6,y+4,ink);
                g.fill(x+3,y+3,x+5,y+5,ink); g.fill(x+2,y+5,x+4,y+6,ink); g.fill(x+1,y+6,x+3,y+8,ink);
            }
            case EFFECT -> { g.fill(x+2,y+1,x+4,y+7,ink);g.fill(x,y+3,x+6,y+5,ink); }
        }
    }

    private static void fit(GuiGraphics g,Font f,Component text,int x,int y,int w,int color){
        if(w<=0)return;
        if(f.width(text)<=w){g.drawString(f,text,x,y,color,false);return;}
        // Ausência de largura nunca permite invadir outro HUD.
        String ellipsis="…";
        int rest=w-f.width(ellipsis);
        if(rest>0)g.drawString(f,f.plainSubstrByWidth(text.getString(),rest)+ellipsis,x,y,color,false);
    }

    private static Component text(String key,Object... args){return Component.translatable("hud.mineflux.field."+key,args);}
}
