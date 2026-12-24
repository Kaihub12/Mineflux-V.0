package net.minecraft.server.level;
import java.util.UUID;
import br.com.mineflux.mine.MineManager;
public class ServerPlayer{
 public int tickCount=0;public UUID uuid=UUID.randomUUID();public Object level=new Object();
 public String round=UUID.randomUUID().toString();public boolean active=true,alive=true,creative=false,spectator=false,inMines=true,inside=true;
 public MineManager.Chamber chamber=new MineManager.Chamber("FLUX",1024,0,new Object());
 public UUID getUUID(){return uuid;}public Object serverLevel(){return level;}
 public boolean isAlive(){return alive;}public boolean isCreative(){return creative;}public boolean isSpectator(){return spectator;}
}