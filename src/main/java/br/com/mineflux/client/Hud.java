package br.com.mineflux.client;

import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class Hud {
    record TutorialTip(List<FormattedCharSequence> rows,int width,int height,int top,int seconds) {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.options.hideGui||mc.getDebugOverlay().showDebugScreen()
                ||mc.screen!=null||!mc.player.isAlive()||mc.player.isSpectator()||g.guiWidth()<80||g.guiHeight()<80)return;
        var dimension=mc.level.dimension();
        var state=ClientHandlers.mining;
        if(br.com.mineflux.client.ascension.AscensionClient.view(mc)!=null){
            br.com.mineflux.client.ascension.AscensionClient.hud(g,mc,HudSidebar.leftEdge(mc,g.guiWidth()));
        }else if(dimension.equals(br.com.mineflux.trial.world.TrialWorld.DIMENSION)){
            br.com.mineflux.client.trial.TrialObjectiveHud.render(g,mc,HudSidebar.leftEdge(mc,g.guiWidth()));
        }else if(dimension==HubManager.HUB){
            NexusHud.render(g,mc,state,HudSidebar.leftEdge(mc,g.guiWidth()));
        }else if(dimension==MineManager.MINES){
            int sidebar=HudSidebar.leftEdge(mc,g.guiWidth());
            var tip=tutorialTip(g,mc,state,sidebar);
            boolean drawTip=state==null||!state.round().active()
                    ||MineRoundHud.render(g,mc,state,sidebar,tip==null?-1:tip.top());
            if(drawTip&&tip!=null)renderTutorial(g,mc.font,tip);
            ArcanaReveal.render(g);
        }
    }

    private static final br.com.mineflux.core.TutorialPrompt TUTORIAL=new br.com.mineflux.core.TutorialPrompt();
    static void resetTutorial(){TUTORIAL.reset();}
    static void tickTutorial(Minecraft mc){
        var state=ClientHandlers.mining;
        boolean inMine=mc.level!=null&&mc.level.dimension()==MineManager.MINES;
        boolean inHub=mc.level!=null&&mc.level.dimension()==HubManager.HUB;
        boolean preparing=inHub&&state!=null&&GuideScreen.preparationFor(state.round())!=null;
        // Uma parada escolhida substitui a sugestão genérica de repetir Ferro ou comprar mochila.
        var step=mc.player==null||(!inMine&&!inHub)||state==null||!ImpactEffects.tutorial()||preparing
            ?br.com.mineflux.core.TutorialGuide.Step.COMPLETE
            :br.com.mineflux.core.TutorialGuide.step(state.round(),inMine,ClientHandlers.level,state.tier(),
                    ClientHandlers.coins,state.upgradeCost());
        TUTORIAL.tick(step,mc.screen==null&&!mc.options.hideGui&&!mc.getDebugOverlay().showDebugScreen());
    }
    static TutorialTip tutorialTip(GuiGraphics g,Minecraft mc,Network.MineState state,int sidebarLeft){
        if(mc.screen!=null||!ImpactEffects.tutorial())return null;
        var lesson=TUTORIAL.visible();
        int seconds=state!=null && state.round().active() && ClientHandlers.level<br.com.mineflux.core.FirstPulse.BASIC
                ?ResonanceView.secondsLeft(state.round().id()):0;
        if(seconds==0 && lesson==br.com.mineflux.core.TutorialGuide.Step.COMPLETE)return null;
        int width=Math.min(204,Math.min(g.guiWidth()/2-8,sidebarLeft-12));
        if(width<80)return null;
        long missing=state==null?0:br.com.mineflux.core.TutorialGuide.shortfall(state.upgradeCost(),ClientHandlers.coins);
        var text=Component.translatable("training.mineflux.guide."+lesson.name().toLowerCase(Locale.ROOT),
                ClientSetup.menuKey(),ClientSetup.roundKey(),missing);
        if(state!=null && lesson==br.com.mineflux.core.TutorialGuide.Step.UPGRADE
                && state.upgradedBag()>state.nextBag())
            text=Component.translatable("firstcrystal.mineflux.upgrade",state.nextBag(),state.upgradedBag(),state.upgradeCost());
        if(seconds>0)text=Component.translatable("firstcrystal.mineflux.tip",seconds);
        var rows=mc.font.split(text,width-14);
        int height=rows.size()*10+23,top=g.guiHeight()-54-height;
        return top<8?null:new TutorialTip(rows,width,height,top,seconds);
    }

    static void renderTutorial(GuiGraphics g,Font font,TutorialTip tip){
        int x=8,y=tip.top(),w=tip.width(),h=tip.height();
        g.fill(x,y,x+w,y+h,0xE0101725);g.fill(x,y,x+2,y+h,0xFF55E8E4);
        g.drawString(font,Component.translatable(tip.seconds()>0?"firstcrystal.mineflux.title":"hud.mineflux.tutorial"),x+7,y+5,0xFF55E8E4);
        for(int k=0;k<tip.rows().size();k++)g.drawString(font,tip.rows().get(k),x+7,y+17+k*10,0xFFE1EAF5);
        int rem=tip.seconds()>0?(w-2)*tip.seconds()/6:(w-2)*TUTORIAL.remaining()/br.com.mineflux.core.TutorialPrompt.DURATION;
        if(rem>0)g.fill(x+2,y+h-2,x+2+rem,y+h,0xFF55E8E4);
    }

    static NexusNavigation.Target nexusTarget(Minecraft mc,Network.MineState state){
        return mc.screen==null?nexusAtlasTarget(mc,state):null;
    }

    // The full map uses the same tracked objective while its screen is open.
    static NexusNavigation.Target nexusAtlasTarget(Minecraft mc,Network.MineState state){
        if(state==null||mc.player==null||mc.player.isCreative()||mc.player.isSpectator())return null;
        var selected=GuideScreen.preparationFor(state.round());
        if(selected==null&&!ImpactEffects.tutorial())return null;
        return switch(ExpeditionGuide.destination(ExpeditionGuide.Place.HUB,state.round(),selected)){
            case IRON -> NexusNavigation.Target.FIRST_MINE;
            case MARKET -> NexusNavigation.Target.SELL;
            case WORKSHOP -> NexusNavigation.Target.WORKSHOP;
            case CURATOR -> NexusNavigation.Target.CURATOR;
            case TERMINAL -> NexusNavigation.Target.TERMINAL;
            default -> null;
        };
    }

    static void drawFitted(GuiGraphics g,Font font,Component label,int x,int y,int width,int argb){
        if(width<=0)return;
        if(font.width(label)<=width){g.drawString(font,label,x,y,argb);return;}
        int budget=width-font.width("…");
        if(budget>0)g.drawString(font,font.plainSubstrByWidth(label.getString(),budget)+"…",x,y,argb);
    }

    static Component objectiveName(NexusNavigation.Target target){
        return Component.translatable(switch(target){
            case FIRST_MINE -> "hud.mineflux.gallery.iron";
            case SELL -> "hud.mineflux.objective.dock";
            case WORKSHOP -> "guide.mineflux.prep.workshop";
            case CURATOR -> "guide.mineflux.prep.curator";
            case TERMINAL -> "guide.mineflux.prep.terminal";
        });
    }

    private Hud() {}
}
