package br.com.mineflux.client;

import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineWayfinding;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Linha do painel de extração. Não desenha sobre a visão, envia ações ou carrega chunks. */
final class MineNavigationHud {
    static Component rimHint(Minecraft mc,Network.MineState state){
        var player=mc.player;
        if(player==null || mc.level==null || mc.level.dimension()!=MineManager.MINES || state==null)return null;
        if(state.chamberX()!=Integer.MIN_VALUE && !player.isPassenger()
                && br.com.mineflux.core.RimRescue.eligible(state.round(),state.round().id(),state.secondsLeft(),
                        player.getBlockX()-state.chamberX(),player.getBlockY(),player.getBlockZ())) {
            return ClientSetup.extractionKeyBound()?Component.translatable("round.mineflux.rim.hud",ClientSetup.hubKey())
                    :Component.translatable("round.mineflux.rim.guide");
        }
        return null;
    }
    static Component line(Minecraft mc, Network.MineState state, ExtractionDecision.Recommendation decision){
        var player=mc.player;
        if(player==null||mc.level==null||mc.screen!=null||mc.level.dimension()!=MineManager.MINES
                ||player.isSpectator()||player.isCreative()||state==null||!state.round().active())return null;
        boolean iron=state.round().mine()==MineLayout.Mine.IRON.ordinal();
        var pulse=MineDynamics.Phase.byId(state.dynamicPhase());
        int zone=iron&&state.veinStatus()==2&&state.veinZone()==state.dynamicZone()
                &&(pulse==MineDynamics.Phase.WARNING||pulse==MineDynamics.Phase.ACTIVE)?state.veinZone():-1;
        boolean extract=(decision!=null&&decision!=ExtractionDecision.Recommendation.CONTINUE)
                ||(iron&&state.veinStatus()==3);
        var marker=MineWayfinding.resolve(state.round().mine(),state.chamberX(),extract,zone,iron?state.strataSample():0,
                player.getX(),player.getY(),player.getZ(),player.getYRot());
        if(marker==null)return null;
        var title=switch(marker.target()){
            case EXIT -> text("exit");
            case EXIT_RIM -> text("rim");
            case EXIT_LADDER -> text(marker.direction()==MineWayfinding.Direction.UP?"climb":"ladder");
            case VEIN -> text("vein");
            case SAMPLE -> text("sample",marker.minY(),marker.maxY());
        };
        if(marker.direction()==MineWayfinding.Direction.NEAR){
            return switch(marker.target()){
                case SAMPLE -> text("sample_here",title);
                case VEIN -> text("vein_here",title);
                default -> text("here",title);
            };
        }
        String arrow=switch(marker.direction()){
            case FRONT, UP -> "↑";
            case FRONT_RIGHT -> "↗";
            case RIGHT -> "→";
            case BACK_RIGHT -> "↘";
            case BACK, DOWN -> "↓";
            case BACK_LEFT -> "↙";
            case LEFT -> "←";
            case FRONT_LEFT -> "↖";
            default -> "";
        };
        return text("distance",title,arrow,marker.blocks());
    }

    private static Component text(String key,Object... arguments){
        return Component.translatable("hud.mineflux.navigation."+key,arguments);
    }

    private MineNavigationHud() {}
}
