package br.com.mineflux.net;
import br.com.mineflux.core.SnapWire;import net.minecraft.server.level.ServerPlayer;import java.util.*;
public final class SnapNet{
 public record Delivery(ServerPlayer recipient,SnapWire.Message message){}
 public static final List<Delivery> sent=new ArrayList<>();public static boolean fail;
 public static void send(ServerPlayer owner,SnapWire.Message msg){if(fail)throw new IllegalStateException("cosmetic channel failure");sent.add(new Delivery(owner,msg));}
}