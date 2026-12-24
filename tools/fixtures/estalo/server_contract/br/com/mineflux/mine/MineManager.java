package br.com.mineflux.mine;
import net.minecraft.server.level.ServerPlayer;
public final class MineManager{
 public record Chamber(Object mine,int x,int cycle,Object powers){public boolean contains(ServerPlayer p){return p.inside;}}
 public static Chamber chamber(ServerPlayer p){return p.chamber;}
 public static boolean inMines(ServerPlayer p){return p.inMines;}
}