package br.com.mineflux.mine;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.net.AdminNet;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Independent parity against the actual Brigadier tree and actual panel executor.
 * Synthetic registry entries in disposable server only. No login/client/GUI,
 * no simulated implementation of profile mutations or command args. */
public final class MfAdminSmoke {
    static final String MARKER="MF_ADMIN_OK Brigadier parity, exact bounds, authorization, confirmation, replay, expiry";
    private static MinecraftServer server;
    private static long expiryAt;
    private static int checks;
    private static Probe op,secondOp,typed,panel,ordinary;
    private static List<ServerPlayer> online;
    private static Map<UUID,ServerPlayer> byId;
    private static final List<Probe> ownProbes=new java.util.ArrayList<>();
    // NeoForge 21.1.244 FakePlayerNetHandler uses ONE static dummy Connection.
    // Registry entries trigger real synchronizeTime/hasChannel. Attach exactly one
    // in-process channel BEFORE exposing probes in PlayerList. No socket, login,
    // real client or negotiated mod payloads; test executors remain unchanged.
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    private static void attachFixtureChannel(FakePlayer probe){
        var dummy=probe.connection.getConnection();
        if(fixtureChannel==null){
            if(dummy.channel()!=null)throw new IllegalStateException("fixture does not own existing fake transport");
            fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
            net.neoforged.neoforge.network.registration.ChannelAttributes.setConnectionType(dummy,
                    net.neoforged.neoforge.network.connection.ConnectionType.OTHER);
            net.neoforged.neoforge.network.registration.ChannelAttributes.setPayloadSetup(dummy,
                    net.neoforged.neoforge.network.registration.NetworkPayloadSetup.empty());
        }
        if(dummy.channel()!=fixtureChannel||!fixtureChannel.isActive())
            throw new IllegalStateException("shared synthetic connection is not attached to owned active channel");
        var setup=net.neoforged.neoforge.network.registration.ChannelAttributes.getPayloadSetup(dummy);
        if(setup==null||!setup.channels().isEmpty())
            throw new IllegalStateException("synthetic transport must not advertise negotiated mod channels");
    }
    private static void closeFixtureChannel(){
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            boolean pending=fixtureChannel.finishAndReleaseAll();
            if(pending||fixtureChannel.isOpen())
                throw new IllegalStateException("fixture transport did not close empty");
        }
    }

    private static State expiryBefore;
    private static Action expiryAction;
    private static String expiryToken;
    private record State(Profile profile,CompoundTag persistent,ListTag inventory,int xp,int xpLevel,CompoundTag disk){}
    private record Action(String id,int value,int gear,String literal){}
    private static final String[] GEAR={"industrial","cristal","magma","broca","abissal","canhao"};

    private static final class Probe extends FakePlayer {
        Probe(ServerLevel l,int n){super(l,new GameProfile(UUID.fromString(String.format("a7c05309-276a-41da-9fc2-0000000000%02d",n)),"FluxAdminQA"+n));attachFixtureChannel(this);}
        @Override public void displayClientMessage(net.minecraft.network.chat.Component text,boolean actionBar){}
    }
    private static void check(boolean b,String label){
        if(!b)throw new IllegalStateException("mf admin fixture: "+label);
        System.out.println("MF_ADMIN_CHECK_OK "+(++checks)+" "+label);
    }
    private static State state(Probe p){
        try{
            var file=p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(p.getUUID()+".dat");
            var disk=net.minecraft.nbt.NbtIo.readCompressed(file,net.minecraft.nbt.NbtAccounter.create(1_048_576));
            return new State(Profile.of(p),p.getPersistentData().copy(),p.getInventory().save(new ListTag()),p.totalExperience,p.experienceLevel,disk);
        }catch(Exception ex){throw new IllegalStateException("fixture profile disk",ex);}
    }
    private static void same(Probe p,State expected,String label){check(state(p).equals(expected),label);}
    private static void online(Probe p){if(!online.contains(p))online.add(p);byId.put(p.getUUID(),p);}
    private static void offline(Probe p){online.remove(p);byId.remove(p.getUUID(),p);}
    private static void cleanup(){
        RuntimeException failure=null;
        for(Probe p:ownProbes){
            if(online!=null)online.remove(p);
            if(byId!=null)byId.remove(p.getUUID(),p);
            try{
                if(p.serverLevel().getEntity(p.getUUID())==p)
                    p.serverLevel().removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }catch(RuntimeException ex){
                if(failure==null)failure=ex;else failure.addSuppressed(ex);
            }
        }
        ownProbes.clear();
        try{closeFixtureChannel();}catch(RuntimeException ex){
            if(failure==null)failure=ex;else failure.addSuppressed(ex);
        }
        if(failure!=null)throw failure;
    }
    public static void stopping(ServerStoppingEvent e){if(server==e.getServer())cleanup();}

    /** NeoForge's PlayerList.getPlayers() is unmodifiable. Fixture-only reflection
     * populates vanilla registry with synthetic players, not player outcomes or service state.
     * Server's actual getPlayer/name resolution and OP list remain in use. */
    @SuppressWarnings("unchecked")
    private static void registry()throws Exception{
        Field l=PlayerList.class.getDeclaredField("players"),r=PlayerList.class.getDeclaredField("playersByUUID");
        l.setAccessible(true);r.setAccessible(true);
        online=(List<ServerPlayer>)l.get(server.getPlayerList());byId=(Map<UUID,ServerPlayer>)r.get(server.getPlayerList());
        check(online.isEmpty()&&byId.isEmpty(),"disposable server has no real clients");
    }
    private static Probe spawn(int n){
        var level=server.overworld();var p=new Probe(level,n);ownProbes.add(p);p.setGameMode(GameType.SURVIVAL);
        var s=level.getSharedSpawnPos();p.moveTo(s.getX()+n*2+.5,s.getY(),s.getZ()+.5,0,0);
        level.addNewPlayer(p);online(p);
        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).putString("fixture_other_mod","preserve");
        // Explicitly attach a sentinel NBT compound if initially absent.
        var d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        d.putString("fixture_other_mod","preserve");p.getPersistentData().put(Player.PERSISTED_NBT_TAG,d);
        Profile.save(p,Profile.EMPTY.withCoins(3210).withVisited());
        p.getInventory().setItem(7,new ItemStack(Items.DIAMOND,3));p.totalExperience=99;p.experienceLevel=12;
        return p;
    }
    private static String name(Probe p){return p.getGameProfile().getName();}
    private static AdminNet.View request(Probe actor,Action a,String target,boolean confirmed,String token){
        var req=new AdminNet.Request(a.id,target,a.value,a.gear,confirmed,token);
        var v=AdminService.execute(actor,req);
        check(req.requestId().equals(v.requestId()),"admin preview/commit/error echoes exact UUID");
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            AdminNet.Request.CODEC.encode(buffer,req);
            check(AdminNet.Request.CODEC.decode(buffer).equals(req)&&buffer.readableBytes()==0,"admin request codec exact");
            buffer.clear();AdminNet.View.CODEC.encode(buffer,v);
            check(AdminNet.View.CODEC.decode(buffer).equals(v)&&buffer.readableBytes()==0,"admin reply codec exact");
        }finally{buffer.release();}
        return v;
    }
    private static String prepare(Probe actor,Action a,Probe target){
        var before=state(target);
        var v=request(actor,a,name(target),false,"");
        check(v.allowed()&&"confirm".equals(v.feedback())&&!v.token().isEmpty(),"server token prepared "+a.id);
        same(target,before,"prepare alone does not mutate "+a.id);
        return v.token();
    }
    private static int command(Probe p,String input)throws CommandSyntaxException{
        return server.getCommands().getDispatcher().execute(input,p.createCommandSourceStack());
    }
    private static void refusedCommand(Probe p,String input)throws Exception{
        try{check(command(p,input)==0,"typed refusal "+input);}
        catch(CommandSyntaxException expected){check(true,"typed syntax refusal "+input);}
    }
    private static void tree() {
        var root=server.getCommands().getDispatcher().getRoot();
        var mf=root.getChild("mf");
        check(mf!=null&&mf.getCommand()!=null&&mf.canUse(op.createCommandSourceStack())
                &&!mf.canUse(ordinary.createCommandSourceStack()),"root OP rule on dedicated");
        var alias=root.getChild("mineflux");
        check(alias!=null&&alias.getRedirect()==mf&&alias.canUse(op.createCommandSourceStack())
                &&!alias.canUse(ordinary.createCommandSourceStack()),"written alias preserved");
        var limits=Map.of("nivel",100,"xp",1_000_000,"moedas",100_000_000,"mochila",10,"gemas",6);
        var actual=new HashSet<String>();mf.getChildren().forEach(c->actual.add(c.getName()));
        check(actual.equals(Set.of("status","minas","nivel","xp","moedas","mochila","gemas","ferramenta")),"exact eight prior admin paths");
        for(var entry:limits.entrySet()){
            var cmd=mf.getChild(entry.getKey());
            check(cmd!=null&&cmd.canUse(op.createCommandSourceStack())&&!cmd.canUse(ordinary.createCommandSourceStack()),"child OP gate "+entry.getKey());
            numerical(cmd,entry.getValue());
        }
        for(String id:List.of("status","minas")){
            var cmd=mf.getChild(id);targetNode(cmd);
            check(!cmd.canUse(ordinary.createCommandSourceStack()),"read/short child OP gate "+id);
        }
        var gear=mf.getChild("ferramenta");check(!gear.canUse(ordinary.createCommandSourceStack()),"gear branch OP gate");
        var variants=new HashSet<String>();gear.getChildren().forEach(c->variants.add(c.getName()));
        check(variants.equals(Set.of(GEAR)),"all six original gear names");
        for(String key:GEAR)numerical(gear.getChild(key),5);
    }
    private static void numerical(CommandNode<CommandSourceStack> parent,int max){
        var n=parent.getChild("valor");
        check(n instanceof ArgumentCommandNode<?,?> a&&a.getType() instanceof IntegerArgumentType v
                &&v.getMinimum()==1&&v.getMaximum()==max,"Brigadier exact 1.."+max+" "+parent.getName());
        targetNode(n);
    }
    private static void targetNode(CommandNode<CommandSourceStack> n){
        check(n.getCommand()!=null,"written self path preserved "+n.getName());
        var t=n.getChild("jogador");
        check(t instanceof ArgumentCommandNode<?,?> a&&a.getType() instanceof EntityArgument&&t.getCommand()!=null,"written player argument preserved "+n.getName());
    }
    private static void parity(Action a)throws Exception {
        var original=state(panel);same(typed,original,"identical prior state "+a.id);
        var token=prepare(op,a,panel);
        check(command(op,"mf "+a.literal+" "+name(typed))==1,"written path actual "+a.literal);
        var result=request(op,a,name(panel),true,token);
        check(result.allowed()&&"done".equals(result.feedback()),"panel path actual "+a.literal+" feedback="+result.feedback());
        same(panel,state(typed),"same profile+NBT+inventory+XP as command "+a.literal);
        var after=state(panel);
        check(!"done".equals(request(op,a,name(panel),true,token).feedback()),"used token cannot repeat "+a.literal);
        same(panel,after,"replay unchanged "+a.literal);
    }
    private static void invalid(Action a,String target)throws Exception{
        var aState=state(op);var pState=state(panel);var tState=state(typed);
        var v=request(op,a,target,false,"");
        check(!"confirm".equals(v.feedback())&&!"done".equals(v.feedback()),"invalid not authorized "+a.id+":"+a.value+":"+a.gear+"/"+target);
        same(op,aState,"owner unchanged on malformed");same(panel,pState,"named target unchanged on malformed");same(typed,tState,"peer unchanged on malformed");
    }
    public static void run(ServerStartedEvent e){
        try{
            server=e.getServer();
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("mf-admin-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_ADMIN_QA_ONLY")
                    &&!Files.exists(Path.of("PASSED")),"disposable fixture guard");
            registry();op=spawn(1);secondOp=spawn(2);typed=spawn(3);panel=spawn(4);ordinary=spawn(5);
            server.getPlayerList().op(op.getGameProfile());server.getPlayerList().op(secondOp.getGameProfile());
            check(op.hasPermissions(2)&&secondOp.hasPermissions(2)&&!ordinary.hasPermissions(2),"actual OP checks");
            check(server.getPlayerList().getPlayer(panel.getUUID())==panel&&server.getPlayerList().getPlayerByName(name(panel))==panel,"actual target resolution");
            tree();
            // Execute read-only status through normal target and self. Opening the
            // /mf root stays distinct from the old textual subcommands.
            var status=new Action("status",0,-1,"status");
            var before=state(panel);
            check(command(op,"mf status "+name(panel))==1,"written status target");
            var report=request(op,status,name(panel),false,"");
            check(report.allowed()&&"status".equals(report.feedback())&&report.coins()==before.profile.coins()
                    &&report.level()==before.profile.progression().level()&&report.tier()==before.profile.tier(),"panel status reflects profile");
            same(panel,before,"status read only");
            check(command(op,"mineflux status "+name(panel))==1,"alias textual path");
            check(!request(ordinary,status,name(panel),false,"").allowed(),"non-OP panel status no leak");
            refusedCommand(ordinary,"mf status "+name(panel));
            refusedCommand(ordinary,"mineflux moedas 1 "+name(panel));
            same(panel,before,"unauthorized paths did not change data");

            var tasks=new ArrayList<Action>(List.of(new Action("minas",0,-1,"minas"),new Action("nivel",11,-1,"nivel 11"),
                    new Action("xp",1003,-1,"xp 1003"),new Action("moedas",900,-1,"moedas 900"),
                    new Action("mochila",3,-1,"mochila 3"),new Action("gemas",6,-1,"gemas 6")));
            for(int i=0;i<GEAR.length;i++)tasks.add(new Action("ferramenta",3,i,"ferramenta "+GEAR[i]+" 3"));
            for(var a:tasks)parity(a);
            // Boundary/refusal behavior is identical to exact typed bounds.
            for(var a:List.of(new Action("nivel",101,-1,""),new Action("xp",1_000_001,-1,""),
                    new Action("moedas",100_000_001,-1,""),new Action("mochila",11,-1,""),
                    new Action("gemas",7,-1,""),new Action("ferramenta",6,0,""),new Action("ferramenta",1,6,""),
                    new Action("moedas",0,-1,""),new Action("moedas",-1,-1,""),new Action("maudito",1,-1,""),
                    new Action("moedas",1,0,"")))invalid(a,name(panel));
            var coins=new Action("moedas",13,-1,"moedas 13");
            for(String wrong:List.of("@a","@s","@e","unknown","../../op",name(panel).toLowerCase(Locale.ROOT)))invalid(coins,wrong);
            refusedCommand(op,"mf moedas 100000001 "+name(panel));
            refusedCommand(op,"mf ferramenta industrial 0 "+name(panel));
            // A lower target legitimately returns unchanged, never downgrade.
            var lower=new Action("ferramenta",1,0,"ferramenta industrial 1");
            before=state(panel);String tok=prepare(op,lower,panel);
            check(command(op,"mf "+lower.literal+" "+name(typed))==0,"typed target not a reduction");
            check("unchanged".equals(request(op,lower,name(panel),true,tok).feedback()),"panel target not a reduction");
            same(panel,before,"lower target unchanged");same(typed,before,"written lower target unchanged");
            // A replay from a previously superseded dialog must not kill the fresh preview.
            var superseded=prepare(op,coins,panel);var fresh=prepare(op,lower,panel);
            check("expired".equals(request(op,coins,name(panel),true,superseded).feedback()),"stale dialog cannot grant coins");
            check("unchanged".equals(request(op,lower,name(panel),true,fresh).feedback()),"stale dialog did not invalidate the current exact confirmation");
            same(panel,before,"old nonce neither granted nor changed the new no-op intent");

            // Missing, cross-operator, altered target/value and stale token rejection.
            before=state(panel);var untouched=state(typed);
            check(!"done".equals(request(op,coins,name(panel),true,"").feedback()),"no confirmation token cannot grant funds");
            check(!request(ordinary,coins,name(panel),false,"").allowed(),"non-OP cannot even prepare");
            tok=prepare(op,coins,panel);
            check(!"done".equals(request(secondOp,coins,name(panel),true,tok).feedback()),"token not portable to another operator");
            check(!"done".equals(request(op,new Action("moedas",14,-1,""),name(panel),true,tok).feedback()),"token binds value");
            check(!"done".equals(request(op,coins,name(typed),true,tok).feedback()),"token binds target");
            same(panel,before,"altered confirmations no grant");same(typed,untouched,"other target unchanged");

            tok=prepare(op,coins,panel);
            check(!"done".equals(request(op,new Action("xp",13,-1,""),name(panel),true,tok).feedback()),"token binds operation");
            same(panel,before,"different operation no grant");
            var tool=new Action("ferramenta",4,0,"");
            tok=prepare(op,tool,panel);
            check(!"done".equals(request(op,new Action("ferramenta",4,1,""),name(panel),true,tok).feedback()),"token binds gear ordinal");
            same(panel,before,"different gear no grant");

            tok=prepare(op,coins,panel);
            var cancel=AdminService.execute(op,new AdminNet.Request("cancel","",0,-1,false,tok));
            check(!"done".equals(cancel.feedback())&&!"done".equals(request(op,coins,name(panel),true,tok).feedback()),"explicit UI cancel consumes pending token");
            same(panel,before,"canceled confirmation did not grant funds");

            tok=prepare(op,coins,panel);server.getPlayerList().deop(op.getGameProfile());
            check(!request(op,coins,name(panel),true,tok).allowed(),"OP permission revalidated on confirm");
            server.getPlayerList().op(op.getGameProfile());
            check(!"done".equals(request(op,coins,name(panel),true,tok).feedback()),"revoked token not reusable");
            same(panel,before,"revocation did not grant funds");

            tok=prepare(op,coins,panel);offline(panel);
            check(!"done".equals(request(op,coins,name(panel),true,tok).feedback()),"offline target denied");
            online(panel);same(panel,before,"offline target not mutated");

            tok=prepare(op,coins,panel);long now=System.currentTimeMillis();
            Profile.save(panel,before.profile.withRound(new MiningRound(UUID.randomUUID().toString(),0,now,now+60_000,
                    128,1,1,Map.of(),-1,0,false,"",0)));
            var active=state(panel);
            check(!"done".equals(request(op,coins,name(panel),true,tok).feedback()),"active round checked again at confirm");
            check(command(op,"mf moedas 13 "+name(panel))==0,"same active guard in typed command");
            same(panel,active,"active refused without losing round");
            Profile.save(panel,before.profile);same(panel,before,"fixture active scenario restored");
            var originalTyped=Profile.of(typed);var originalPanel=Profile.of(panel);
            var pending=new MiningRound(UUID.randomUUID().toString(),0,now-20_000,now,128,1,1,Map.of("minecraft:coal",1),20,20,false,"",0);
            Profile.save(typed,originalTyped.withRound(pending));Profile.save(panel,originalPanel.withRound(pending));
            check(Profile.of(panel).round().pending(),"fixture pending receipt");
            parity(coins);check(Profile.of(panel).round().equals(pending),"existing pending receipt preserved intact");
            Profile.save(typed,Profile.of(typed).withRound(MiningRound.EMPTY));Profile.save(panel,Profile.of(panel).withRound(MiningRound.EMPTY));

            // Explicit self command/target defaults.
            var selfAction=new Action("moedas",17,-1,"moedas 17");var self=state(op);
            var s=request(op,selfAction,"",false,"");
            check("confirm".equals(s.feedback())&&!"".equals(s.token()),"self target preparation without player string");
            check("done".equals(request(op,selfAction,"",true,s.token()).feedback())&&Profile.of(op).coins()==self.profile.coins()+17,"exact self panel target");
            check(command(op,"mf moedas 17")==1&&Profile.of(op).coins()==self.profile.coins()+34,"exact written self target");

            expiryAction=coins;expiryBefore=state(panel);expiryToken=prepare(op,coins,panel);
            expiryAt=server.overworld().getGameTime()+205;
        }catch(Exception ex){failed(ex);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(expiryToken==null||server.overworld().getGameTime()<expiryAt)return;
        try{
            check(!"done".equals(request(op,expiryAction,name(panel),true,expiryToken).feedback()),"server expired token after 205 ticks");
            same(panel,expiryBefore,"expiry unchanged");
            cleanup();
            Files.writeString(Path.of("PASSED"),MARKER+"\n");server.halt(false);expiryToken=null;
        }catch(Exception ex){failed(ex);}
    }
    private static void failed(Exception ex){try{cleanup();}catch(RuntimeException cleanup){ex.addSuppressed(cleanup);}System.err.println("MF_ADMIN_FAILED "+ex);ex.printStackTrace(System.err);throw new IllegalStateException("mf admin dedicated gate",ex);}
    private MfAdminSmoke(){}
}
