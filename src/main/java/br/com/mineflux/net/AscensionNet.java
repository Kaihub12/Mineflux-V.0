package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.ascension.AscensionGate;
import br.com.mineflux.ascension.AscensionService;
import br.com.mineflux.core.ascension.AscensionEncounter.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.UUID;

/** Small private views; request can select a licensed intervention or cancel, never claim an action. */
public final class AscensionNet {
    private static boolean token(String s){
        if(s==null||s.length()!=36)return false;
        try{return UUID.fromString(s).toString().equals(s);}catch(IllegalArgumentException ex){return false;}
    }
    public record Request(String token,long revision,long sequence,boolean cancel,int selection) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(MineFlux.id("ascension_request"));
        public Type<Request> type(){return TYPE;}
        public boolean valid(){return AscensionNet.token(token)&&revision>=0&&sequence>0&&sequence<=1_000_000
                &&selection>=-1&&selection<Technique.values().length&&(!cancel||selection==-1);}
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{
            b.writeUtf(p.token,36);b.writeLong(p.revision);b.writeLong(p.sequence);b.writeBoolean(p.cancel);b.writeByte(p.selection);
        },b->new Request(b.readUtf(36),b.readLong(),b.readLong(),b.readBoolean(),b.readByte()));
    }
    public static final int ARM=-1,NO_MARK=-1,NO_VALUE=-1;
    public record View(String token,long revision,boolean active,int phase,int route,int exitRoute,int guard,int technique,
                       int allowed,int selection,int focus,int seals,int misses,int recovered,int exitIndex,
                       int dodge,int decoy,int opening,int objective,int checkpoint,
                       int hardTicks,int phaseTicks,int cooldownTicks,int shelterTicks,int flags,int notice,int proofs,
                       float echoX,float echoZ) implements CustomPacketPayload {
        public static final Type<View> TYPE=new Type<>(MineFlux.id("ascension_view"));
        public Type<View> type(){return TYPE;}
        private static int n(Enum<?> e){return e==null?-1:e.ordinal();}
        private static boolean e(int i,Enum<?>[] all){return i>=-1&&i<all.length;}
        private static boolean mark(int i){return e(i,Mark.values());}
        public boolean valid(){
            return AscensionNet.token(token)&&revision>=0&&e(phase,Phase.values())&&e(route,Route.values())&&e(exitRoute,Route.values())
                    &&e(guard,Guard.values())&&e(technique,Technique.values())&&allowed>=0&&(allowed&~1023)==0
                    &&AscensionGate.validTechnique(selection,allowed)&&focus>=0&&focus<=3&&seals>=0&&seals<=3
                    &&misses>=0&&misses<=4&&recovered>=0&&recovered<=4&&exitIndex>=0&&exitIndex<=4
                    &&mark(dodge)&&mark(decoy)&&mark(opening)&&mark(objective)&&mark(checkpoint)&&hardTicks>=0&&hardTicks<=4800
                    &&phaseTicks>=0&&phaseTicks<=1000&&cooldownTicks>=0&&cooldownTicks<=600&&shelterTicks>=0&&shelterTicks<=228
                    &&flags>=0&&(flags&~511)==0&&e(notice,Notice.values())&&proofs>=0&&proofs<=7
                    // Relative floats are narrowed from bounded real positions; a rare legal value at the open edge
                    // rounds to the edge exactly. The private view is observational, never a source of input.
                    &&Float.isFinite(echoX)&&Float.isFinite(echoZ)
                    &&echoX>=-6.5F&&echoX<=6.5F&&echoZ>=-5.5F&&echoZ<=7.5F;
        }
        public boolean reading(){return (flags&1)!=0;}
        public boolean castUsed(){return (flags&2)!=0;}
        public boolean echoBank(){return (flags&4)!=0;}
        public boolean echoPresent(){return (flags&8)!=0;}
        public static View from(String token,long revision,int selection,int allowed,Snapshot s,Frame echo,int proofs){
            if(s==null)return new View(token,revision,true,ARM,-1,-1,-1,-1,allowed,selection,3,0,0,0,0,
                    -1,-1,-1,Mark.ENTRY.ordinal(),Mark.ENTRY.ordinal(),0,0,0,0,0,-1,proofs,0,0);
            int flags=(s.reading()?1:0)|(s.techniqueUsed()?2:0)|(s.echoBank()?4:0)|(echo!=null?8:0)
                    |(s.echoLinked()?16:0)|(s.paradoxReturn()?32:0)|(s.ruptureCommitted()?64:0)
                    |(s.collapseBank()?128:0)|(s.anchorBank()?256:0);
            return new View(token,revision,true,n(s.phase()),n(s.pledge()),n(s.activeExit()),n(s.guard()),n(s.recent()),allowed,selection,
                    s.focus(),s.seals(),s.misses(),s.recoveryCount(),s.exitIndex(),n(s.dodge()),n(s.decoy()),n(s.opening()),n(s.objective()),
                    n(s.checkpoint()),(int)s.clockRemaining(),(int)s.phaseRemaining(),(int)s.cooldownRemaining(),s.shelterRemaining(),
                    flags,n(s.notice()),proofs,echo==null?0:(float)echo.x(),echo==null?0:(float)echo.z());
        }
        public static View closed(String token,long revision,int proofs){
            return new View(token,revision,false,n(Phase.CANCELLED),-1,-1,-1,-1,0,-1,0,0,0,0,0,
                    -1,-1,-1,-1,-1,0,0,0,0,0,-1,proofs,0,0);
        }
        public static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,v)->{
            b.writeUtf(v.token,36);b.writeLong(v.revision);b.writeBoolean(v.active);
            b.writeByte(v.phase);b.writeByte(v.route);b.writeByte(v.exitRoute);b.writeByte(v.guard);b.writeByte(v.technique);
            b.writeShort(v.allowed);b.writeByte(v.selection);b.writeByte(v.focus);b.writeByte(v.seals);
            b.writeByte(v.misses);b.writeByte(v.recovered);b.writeByte(v.exitIndex);
            b.writeByte(v.dodge);b.writeByte(v.decoy);b.writeByte(v.opening);b.writeByte(v.objective);b.writeByte(v.checkpoint);
            b.writeVarInt(v.hardTicks);b.writeVarInt(v.phaseTicks);b.writeVarInt(v.cooldownTicks);b.writeVarInt(v.shelterTicks);
            b.writeShort(v.flags);b.writeByte(v.notice);b.writeByte(v.proofs);b.writeFloat(v.echoX);b.writeFloat(v.echoZ);
        },b->new View(b.readUtf(36),b.readLong(),b.readBoolean(),
                b.readByte(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),
                b.readUnsignedShort(),b.readByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
                b.readUnsignedByte(),b.readUnsignedByte(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUnsignedShort(),b.readByte(),b.readUnsignedByte(),b.readFloat(),b.readFloat()));
    }
    public static void register(PayloadRegistrar registrar){
        registrar.playToServer(Request.TYPE,Request.CODEC,(req,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.server.isSameThread())AscensionService.request(p,req);
        });
    }
    private AscensionNet(){}
}
