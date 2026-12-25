package br.com.mineflux.mine;

import br.com.mineflux.core.DuoInvites;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.DuoNet;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DuoService {
    private static final Map<MinecraftServer,DuoInvites> books=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> last=new WeakHashMap<>();
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return books.containsKey(server)&&books.get(server).maintenanceBusy();}
    private static DuoInvites book(ServerPlayer p){return books.computeIfAbsent(p.server,s->new DuoInvites());}
    private static boolean available(ServerPlayer p){
        return p!=null && p.isAlive() && !p.isRemoved() && HubManager.inHub(p) && !p.isSpectator()
                && !p.isCreative() && !Profile.of(p).round().active();
    }
    private static void send(ServerPlayer p,int state,ServerPlayer other,DuoInvites.Offer o){
        if(p!=null)PacketDistributor.sendToPlayer(p,new DuoNet.Notice(state,
                other==null?"":other.getGameProfile().getName(),o.mine(),o.token()));
    }
    static void cancel(ServerPlayer p){
        var b=book(p);
        var o=b.get(p.getUUID());
        if(o!=null && b.remove(p.getUUID(),o.token(),false,0)!=null) notifyCancelled(p,o);
    }
    private static void notifyCancelled(ServerPlayer p,DuoInvites.Offer o){
        send(p,0,null,o);
        send(p.server.getPlayerList().getPlayer(o.other(p.getUUID())),0,null,o);
    }
    static void tick(ServerPlayer p){
        var b=book(p);
        var o=b.get(p.getUUID());
        if(o!=null){
            ServerPlayer other=p.server.getPlayerList().getPlayer(o.other(p.getUUID()));
            var cancelled=b.cancelUnavailable(p.getUUID(),true,available(p),other!=null,available(other),
                    p.server.overworld().getGameTime());
            if(cancelled!=null)notifyCancelled(p,cancelled);
        }
    }
    public static void handle(ServerPlayer p,DuoNet.Action msg){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        var b=book(p);
        var players=p.server.getPlayerList();
        long now=p.server.overworld().getGameTime();
        if(msg.op()==0){
            if(p.tickCount-last.getOrDefault(p,-100)<60){MineManager.hint(p,"invite_wait");return;}
            last.put(p,p.tickCount);
            var other=players.getPlayerByName(msg.name().trim());
            if(!available(p)||!available(other)||other==p||msg.mine()>=Mine.values().length){
                MineManager.hint(p,"invite_unavailable");return;
            }
            var mine=Mine.byId(msg.mine());
            if(!MineManager.readyForDuo(p,mine,new br.com.mineflux.core.MineAdmission.PortalContact()))return;
            var o=b.create(p.getUUID(),other.getUUID(),msg.mine(),now);
            if(o==null){MineManager.hint(p,"invite_busy");return;}
            send(p,1,other,o);send(other,2,p,o);
            return;
        }
        if(msg.op()!=1&&msg.op()!=2)return;
        var o=b.remove(p.getUUID(),msg.token(),msg.op()==1,now);
        if(o==null){MineManager.hint(p,"invite_stale");return;}
        var other=players.getPlayer(o.other(p.getUUID()));
        int state=msg.op()==1?3:0;
        send(p,state,null,o);send(other,state,null,o);
        if(msg.op()==2)return;
        var mine=Mine.byId(o.mine());
        if(!available(p)||!available(other)||!MineManager.readyForDuo(other,mine,null)
                ||!MineManager.readyForDuo(p,mine,null)){
            MineManager.hint(p,"invite_blocked");
            if(other!=null)MineManager.hint(other,"invite_blocked");
            return;
        }
        MineManager.startPair(other,p,mine);
    }
    private DuoService(){}
}
