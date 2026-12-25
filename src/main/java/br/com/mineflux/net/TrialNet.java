package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.trial.TrialService;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** No client-generated objective, score, teleport coordinates or completion packet. */
public final class TrialNet {
    public record Exit() implements CustomPacketPayload {
        public static final Type<Exit> TYPE=new Type<>(MineFlux.id("trial_exit"));
        @Override public Type<Exit> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,Exit> CODEC=StreamCodec.of((b,p)->{},b->new Exit());
    }
    public record View(String session,long revision,boolean active,boolean returning,
                       String phase,String route,String shelter,String style,boolean styleUsed,
                       List<Integer> plates,int poweredMask,int destinations,boolean dissipator,
                       String availableShelter,boolean valid,boolean leftPowered,boolean rightPowered,
                       int echoX,int echoZ,int checkpointX,int checkpointZ,int progress,
                       int phaseTicks,int ticks,int pressureTicks,int resets,String notice,int routeMedals) implements CustomPacketPayload {
        public View { plates=List.copyOf(plates); if(plates.size()!=4||plates.stream().anyMatch(i->i<0||i>3))throw new IllegalArgumentException("invalid plate board"); }
        public static final Type<View> TYPE=new Type<>(MineFlux.id("trial_view"));
        @Override public Type<View> type(){return TYPE;}
        public static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,v)->{
            b.writeUtf(v.session,36);b.writeLong(v.revision);b.writeBoolean(v.active);b.writeBoolean(v.returning);
            b.writeUtf(v.phase,24);b.writeUtf(v.route,8);b.writeUtf(v.shelter,8);b.writeUtf(v.style,24);b.writeBoolean(v.styleUsed);
            for(int plate:v.plates)b.writeByte(plate);
            b.writeByte(v.poweredMask);b.writeByte(v.destinations);b.writeBoolean(v.dissipator);
            b.writeUtf(v.availableShelter,8);b.writeBoolean(v.valid);b.writeBoolean(v.leftPowered);b.writeBoolean(v.rightPowered);
            b.writeInt(v.echoX);b.writeInt(v.echoZ);b.writeInt(v.checkpointX);b.writeInt(v.checkpointZ);
            b.writeVarInt(v.progress);b.writeVarInt(v.phaseTicks);b.writeVarInt(v.ticks);b.writeVarInt(v.pressureTicks);
            b.writeVarInt(v.resets);b.writeUtf(v.notice,48);b.writeByte(v.routeMedals);
        },b->new View(b.readUtf(36),b.readLong(),b.readBoolean(),b.readBoolean(),
                b.readUtf(24),b.readUtf(8),b.readUtf(8),b.readUtf(24),b.readBoolean(),
                List.of((int)b.readUnsignedByte(),(int)b.readUnsignedByte(),(int)b.readUnsignedByte(),(int)b.readUnsignedByte()),
                b.readUnsignedByte(),b.readUnsignedByte(),b.readBoolean(),b.readUtf(8),
                b.readBoolean(),b.readBoolean(),b.readBoolean(),
                b.readInt(),b.readInt(),b.readInt(),b.readInt(),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(48),b.readUnsignedByte()));
        public static View closed(String token,long revision,int medals){
            return new View(token,revision,false,false,"CANCELLED","NONE","NONE","NONE",false,List.of(0,0,0,0),
                    0,0,false,"NONE",false,false,false,0,0,0,0,0,0,0,0,0,"",medals);
        }
    }
    public static void register(PayloadRegistrar r){
        r.playToServer(Exit.TYPE,Exit.CODEC,(req,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&br.com.mineflux.hub.LegacyMaintenanceFence.actor(p)&&p.server.isSameThread()&&TrialService.inTrial(p))TrialService.cancel(p);
        });
    }
    private TrialNet(){}
}
