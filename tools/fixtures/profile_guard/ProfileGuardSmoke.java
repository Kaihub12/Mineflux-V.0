package br.com.mineflux.player;

import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import br.com.mineflux.registry.ModContent;
import com.mojang.authlib.GameProfile;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.*;
import net.minecraft.server.network.*;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;

/** Overlay for a guarded disposable server only; NOT packaged in the production artifact. */
public final class ProfileGuardSmoke {
    static final UUID A=UUID.fromString("beec0000-0000-4000-8000-000000000001"),B=UUID.fromString("beec0000-0000-4000-8000-000000000002");
    private static int checks;private static long resumedAt;private static boolean success;private static FakePlayer a,b;
    public static final class FaultEvent extends Event implements ICancellableEvent {}
    static void ck(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;System.out.println("PROFILE_GUARD_ASSERT "+why);}
    static Path dir(MinecraftServer s){return s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux");}
    static void guard(MinecraftServer s)throws IOException{
        Path cwd=Path.of(".").toRealPath();if(!cwd.getFileName().toString().equals("profile-guard-world")||
            !Files.readString(cwd.resolve("fixture.guard")).equals("DISPOSABLE_PROFILE_GUARD")||
            !dir(s).toAbsolutePath().normalize().startsWith(cwd))throw new IOException("not disposable QA");
    }
    static void preflight(MinecraftServer s,UUID id,boolean allow){
        int[] result={0,0};
        var listener=new ServerConfigurationPacketListenerImpl(s,new Connection(PacketFlow.SERVERBOUND),
                CommonListenerCookie.createInitial(new GameProfile(id,"GuardProbe"),false)) {
            @Override public void finishCurrentTask(ConfigurationTask.Type t){result[0]++;}
            @Override public void disconnect(Component message){result[1]++;ck(message.getString()!=null&&!message.getString().isBlank(),"specific disconnect message");}
        };
        var event=new RegisterConfigurationTasksEvent(listener);
        ProfileAdmission.register(event);
        ck(event.getConfigurationTasks().size()==1,"one integrity negotiation task");
        event.getConfigurationTasks().remove().start(packet->{throw new AssertionError("no custom traffic");});
        ck(result[0]==(allow?1:0)&&result[1]==(allow?0:1),"admission result "+id+" allow="+allow);
    }
    public static void start(ServerStartedEvent e){
        MinecraftServer s=e.getServer();try{
            guard(s);Files.createDirectories(dir(s));
            a=new FakePlayer(s.overworld(),new GameProfile(A,"GuardA"));b=new FakePlayer(s.overworld(),new GameProfile(B,"GuardB"));
            preflight(s,A,true);
            ck(ProfileStore.load(a).equals(Profile.EMPTY),"new player");
            b.setData(ModContent.PROFILE,Profile.EMPTY.withCoins(700));
            ck(ProfileStore.load(b).coins()==700 && Files.isRegularFile(dir(s).resolve(B+".dat.guard")),"existing attachment adopted before gameplay");
            ProfileStore.write(a,Profile.EMPTY.withCoins(11));
            var source=DiscoveryMigrationLedger.fresh();
            ck(ProfileStore.claimDiscovery(a,source,0).granted()==2500,"real ProfileStore writer credits once");
            var anew=new FakePlayer(s.overworld(),new GameProfile(A,"GuardA"));
            ck(ProfileStore.load(anew).coins()==2511&&ProfileStore.claimDiscovery(anew,source,0).granted()==0,"another player object cannot replay");
            var round=new br.com.mineflux.core.MiningRound("disposable-sale",0,1,1000,32,1,1,java.util.Map.of("minecraft:iron_ore",2),2,130,false,"",0);
            ProfileStore.write(a, ProfileStore.load(a).withRound(round));
            Path ap=dir(s).resolve(A+".dat"),backup=dir(s).resolve(A+".dat.previous");
            byte[] saved=Files.readAllBytes(backup);Files.write(ap,new byte[]{12,88,1});
            int[] nestedLogout={0};
            a.connection=new ServerGamePacketListenerImpl(s,a.connection.getConnection(),a,CommonListenerCookie.createInitial(a.getGameProfile(),false)){
                @Override public void disconnect(Component reason){
                    ck(ProfileStore.held(a),"latch set before synchronous disconnect");
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(a));nestedLogout[0]++;
                }
            };
            ProfileBoundary.listen(NeoForge.EVENT_BUS,FaultEvent.class,f->{
                br.com.mineflux.mine.MineManager.sell(a,round.id());
                throw new AssertionError("effects after failed write must not execute");
            });
            var fault=NeoForge.EVENT_BUS.post(new FaultEvent());
            ck(nestedLogout[0]==1,"nested logout completed exactly once");
            ck(fault.isCanceled()&&ProfileStore.held(a),"failed transaction stopped at event boundary");
            ck(a.getData(ModContent.PROFILE).coins()==2511 && a.getData(ModContent.PROFILE).round().pending(),"failed actual sale did not change balance/receipt");
            var ctx=(net.neoforged.neoforge.network.handling.IPayloadContext)java.lang.reflect.Proxy.newProxyInstance(
                ProfileGuardSmoke.class.getClassLoader(),new Class[]{net.neoforged.neoforge.network.handling.IPayloadContext.class},
                (obj,method,args)->{if(method.getName().equals("player"))return a;throw new AssertionError(method);});
            int[] retries={0};
            ProfileBoundary.packet((payload,context)->{retries[0]++;br.com.mineflux.mine.MineManager.sell(a,round.id());}).handle(null,ctx);
            ck(retries[0]==0,"queued packet for HELD actor discarded before any effect");
            var retry=new FakePlayer(s.overworld(),new GameProfile(A,"GuardA"));
            try{ProfileStore.load(retry);throw new AssertionError("corrupt primary must not become a payout");}
            catch(ProfileBoundary.Held blocked){ck(ProfileStore.held(retry),"new session cannot replay after disk fault");}
            int[] visited={0};
            for(var actor:List.of(a,b))ProfileBoundary.independent(actor,()->{ck(actor==b,"held actor skipped in shared actor iteration");visited[0]++;});
            ck(visited[0]==1,"healthy actor still progresses on the same shared tick");
            preflight(s,A,false);preflight(s,B,true);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(a));
            ck(Arrays.equals(Files.readAllBytes(ap),new byte[]{12,88,1})&&Arrays.equals(saved,Files.readAllBytes(backup)),"logout preserves corrupt bytes and known-good archive");
            ProfileStore.write(b,ProfileStore.load(b).withCoins(701)); ck(ProfileStore.load(b).coins()==701,"healthy second player continues");
            resumedAt=s.getTickCount();success=true;
        }catch(Throwable fail){fail.printStackTrace();s.halt(false);}
    }
    public static void tick(ServerTickEvent.Post e){
        var s=e.getServer();if(!success||s.getTickCount()-resumedAt<5)return;
        try{guard(s);ck(ProfileStore.load(b).coins()==701,"dedicated ticks continued after quarantine");Files.writeString(Path.of("PASSED"),"PROFILE_GUARD_DEDICATED_OK "+checks+"\n");}
        catch(Throwable fail){fail.printStackTrace();}finally{success=false;s.halt(false);}
    }
}
