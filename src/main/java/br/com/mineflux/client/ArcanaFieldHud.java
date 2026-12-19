package br.com.mineflux.client;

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
import net.minecraft.network.chat.Component;

/** Adapta o snapshot atual às linhas do HUD, sem enviar ações. */
final class ArcanaFieldHud {
    private static final int LIGHT=0xFFE7F0FA, ARCANA=0xFFE4CAFC, WARNING=0xFFFFD773;
    record Line(Component text,int color) {}
    record View(List<Line> lines,Line compact) {}
    private static final View NONE=new View(List.of(),null);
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
            return effectLine==null?NONE:new View(List.of(effectLine),effectLine);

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
        var cardLine=powerLine(power.card(),cardState,ClientSetup.cardPowerKey(),!ClientSetup.CARD_POWER_KEY.isUnbound(),p.isShiftKeyDown());
        var toolLine=powerLine(power.tool(),toolState,ClientSetup.TOOL_POWER_KEY.getTranslatedKeyMessage(),
                !ClientSetup.TOOL_POWER_KEY.isUnbound(),false);
        var owner=ArcanaHudHint.source(power.card());
        var rows=new ArrayList<Line>(5);
        boolean running=switch(effect.kind()){case BOON,COSMIC,SHADOW -> true;default -> false;};
        if(running&&effectLine!=null)rows.add(effectLine);
        if(cardLine!=null){
            if(owner!=null)rows.add(new Line(text("selected",ArcanaText.name(owner)),ARCANA));
            rows.add(cardLine);
        }
        if(!running&&effectLine!=null)rows.add(effectLine);
        if(toolLine!=null)rows.add(toolLine);
        rows.add(new Line(Component.translatable("hud.mineflux.energy",power.energy(),ActivePowers.MAX_ENERGY),LIGHT));

        // Em pouco espaço mostre um fato ou um próximo passo, não as duas listas completas.
        Line compact=running?effectLine:cardLine!=null?cardLine:effectLine!=null?effectLine:toolLine;
        return new View(List.copyOf(rows),compact);
    }

    private static Line effectLine(ArcanaHudHint.Effect effect){
        return switch(effect.kind()){
            case PASSIVE -> new Line(text("passive",ArcanaText.name(effect.card())),LIGHT);
            case CONDITIONAL -> new Line(text("conditional",ArcanaText.name(effect.card())),LIGHT);
            case BOON -> new Line(text("boon",Component.translatable(effect.power().nameKey()),effect.seconds()),ARCANA);
            case SHADOW -> new Line(Component.translatable("hud.mineflux.shadow",ArcanaText.name(effect.card()),effect.seconds()),WARNING);
            case COSMIC -> new Line(Component.translatable("hud.mineflux.cosmic."+effect.phase().name().toLowerCase(Locale.ROOT)),ARCANA);
            case NONE,UNKNOWN -> null;
        };
    }

    private static Line powerLine(ActivePower power,ArcanaHudHint.Readiness ready,Component key,boolean bound,boolean crouching){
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
        if(action==ArcanaHudHint.Action.PRESS)return new Line(text("press",key,name),ARCANA);
        if(action==ArcanaHudHint.Action.REFERENCE)status=text("reference",status,key);
        int color=ready.status()==ArcanaHudHint.Status.READY?ARCANA:LIGHT;
        return new Line(text("power",name,status),color);
    }

    private static Component text(String key,Object... args){return Component.translatable("hud.mineflux.field."+key,args);}
}
