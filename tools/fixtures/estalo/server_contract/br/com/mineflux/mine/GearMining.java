package br.com.mineflux.mine;
import java.util.*;import java.util.function.Consumer;import net.minecraft.server.level.ServerPlayer;import net.minecraft.core.BlockPos;
final class GearMining{
 interface Driver{void breakActive(ServerPlayer p,List<BlockPos> targets,Consumer<BlockPos> removed);}
 static Driver driver;static int calls,lastGem;static final Set<UUID> EXPANDING=new HashSet<>();
 static boolean derived(ServerPlayer p){return EXPANDING.contains(p.getUUID());}
 static void breakActive(ServerPlayer p,MineManager.Chamber c,List<BlockPos> targets,int gem){breakActive(p,c,targets,gem,null);}
 static void breakActive(ServerPlayer p,MineManager.Chamber c,List<BlockPos> targets,int gem,Consumer<BlockPos> removed){
  calls++;lastGem=gem;
  if(!EXPANDING.add(p.getUUID()))return;
  try{if(driver!=null)driver.breakActive(p,targets,removed==null?pos->{}:removed);}
  finally{EXPANDING.remove(p.getUUID());}
 }
}