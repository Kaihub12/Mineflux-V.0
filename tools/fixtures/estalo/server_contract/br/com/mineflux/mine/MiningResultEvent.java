package br.com.mineflux.mine;
import java.util.UUID;import net.minecraft.core.BlockPos;import net.minecraft.server.level.ServerPlayer;
public final class MiningResultEvent{
 public enum Origin {MANUAL,DERIVED}
 public final ServerPlayer miner;public final UUID player;public final String roundId;
 public final BlockPos position;public final int accepted;public final Origin origin;
 public MiningResultEvent(ServerPlayer p,String round,BlockPos pos,int accepted,Origin origin){
  this.miner=p;this.player=p.getUUID();this.roundId=round;this.position=pos;this.accepted=accepted;this.origin=origin;
 }
}