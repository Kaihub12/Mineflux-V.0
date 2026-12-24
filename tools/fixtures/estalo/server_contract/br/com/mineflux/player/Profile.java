package br.com.mineflux.player;
import net.minecraft.server.level.ServerPlayer;
public record Profile(Round round){
 public record Round(String id,boolean active){}
 public static Profile of(ServerPlayer p){return new Profile(new Round(p.round,p.active));}
}