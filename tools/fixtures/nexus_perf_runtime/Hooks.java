package br.com.mineflux.perfqa.mixin;
import br.com.mineflux.perfqa.Driver;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.*;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// NeoForge/Mojmap 1.21.1; a mapping drift must fail bootstrap (no require=0).
@Mixin(MinecraftServer.class) abstract class ServerClock {
 @Inject(method="tickServer(Ljava/util/function/BooleanSupplier;)V",at=@At("HEAD"),require=1)
 private void begin(BooleanSupplier unused,CallbackInfo ci){Driver.head((MinecraftServer)(Object)this);}
 @Inject(method="tickServer(Ljava/util/function/BooleanSupplier;)V",at=@At("RETURN"),require=1)
 private void end(BooleanSupplier unused,CallbackInfo ci){Driver.tail((MinecraftServer)(Object)this);}
}
@Mixin(DistanceManager.class) abstract class Tickets {
 @Inject(method={"addTicket(JLnet/minecraft/server/level/Ticket;)V"},at=@At("HEAD"),require=1)
 private void countAdd(CallbackInfo ci){Driver.quiet("ticket add/renew");}
 @Inject(method={"removeTicket(JLnet/minecraft/server/level/Ticket;)V"},at=@At("HEAD"),require=1)
 private void countRemove(long pos,Ticket<?> t,CallbackInfo ci){Driver.ticketHead(0,this,pos,t);}
 // Primary native set only; NeoForge's second forced-set path is excluded at HEAD by isForceTicks.
 @Redirect(method="removeTicket(JLnet/minecraft/server/level/Ticket;)V",at=@At(value="INVOKE",target="Lnet/minecraft/util/SortedArraySet;remove(Ljava/lang/Object;)Z",ordinal=0),require=1,allow=1)
 private boolean primaryRemove(SortedArraySet<?> members,Object t){return Driver.nativeRemove(0,this,members,t);}
}
@Mixin(TickingTracker.class) abstract class SimulationTickets {
 @Inject(method="addTicket(JLnet/minecraft/server/level/Ticket;)V",at=@At("HEAD"),require=1,allow=1)
 private void add(long pos,Ticket<?> t,CallbackInfo ci){Driver.quiet("simulation ticket add/renew");}
 @Inject(method="removeTicket(JLnet/minecraft/server/level/Ticket;)V",at=@At("HEAD"),require=1,allow=1)
 private void remove(long pos,Ticket<?> t,CallbackInfo ci){Driver.ticketHead(1,this,pos,t);}
 @Redirect(method="removeTicket(JLnet/minecraft/server/level/Ticket;)V",at=@At(value="INVOKE",target="Lnet/minecraft/util/SortedArraySet;remove(Ljava/lang/Object;)Z"),require=1,allow=1)
 private boolean simulationRemove(SortedArraySet<?> members,Object t){return Driver.nativeRemove(1,this,members,t);}
}
@Mixin(EndDragonFight.class) abstract class NativeDragonRelease {
 @Redirect(method="tick()V",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache;removeRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V"),require=1,allow=1)
 private <T> void observe(ServerChunkCache cache,TicketType<T> type,ChunkPos pos,int radius,T key){Driver.dragonRelease(cache,type,pos,radius,key);}
}
@Mixin(ChunkMap.class) abstract class Residency {
 @Inject(method="onFullChunkStatusChange",at=@At("HEAD"),require=1)
 private void fullChange(CallbackInfo ci){Driver.quiet("full/ticking status change");}
}
@Mixin(LevelChunk.class) abstract class Writes {
 @Inject(method="setBlockState",at=@At("HEAD"),require=1)
 private void write(BlockPos p,BlockState st,boolean moved,CallbackInfoReturnable<BlockState> ci){Driver.quiet("LevelChunk.setBlockState");}
}
@Mixin(ChunkStep.class) abstract class Generation {
 @Shadow public abstract ChunkStatus targetStatus();
 @Inject(method="apply",at=@At("HEAD"),require=1)
 private void step(WorldGenContext c,StaticCache2D<GenerationChunkHolder> neighbors,ChunkAccess chunk,CallbackInfoReturnable<CompletableFuture<ChunkAccess>> ci){
   if(Driver.preparing && !chunk.getPersistedStatus().isOrAfter(targetStatus())) Driver.rejectGen("new chunk generation while pinning disposable snapshot: "+chunk.getPos()+" "+targetStatus());
   Driver.quiet("generation/load pipeline active");
 }
}
@Mixin(targets="br.com.mineflux.core.world.NexusJournalStore",remap=false) abstract class Journal {
 @Inject(method="reserve",at=@At("HEAD"),require=1)
 private void write(CallbackInfoReturnable<?> ci){Driver.quiet("journal reserve");}
 @Inject(method="compareAndSet",at=@At("HEAD"),require=1)
 private void cas(CallbackInfoReturnable<Boolean> ci){Driver.quiet("journal CAS");}
}

@Mixin(targets="br.com.mineflux.hub.rebuild.Nexus42GeometryAdapter",remap=false) abstract class StagePrep {
 @Inject(method="prepare",at=@At("HEAD"),require=1)
 private static void prep(CallbackInfoReturnable<?> ci){Driver.quiet("stage.prepare");}
}
@Mixin(targets="br.com.mineflux.hub.rebuild.Nexus42GeometryAdapter$PlanData",remap=false) abstract class StagePlan {
 @Inject(method="apply",at=@At("HEAD"),require=1)
 private void mutate(CallbackInfoReturnable<?> ci){Driver.quiet("stage.apply");}
 @Inject(method="scan",at=@At("HEAD"),require=1)
 private void scan(CallbackInfoReturnable<?> ci){Driver.quiet("stage.scan");}
}
@Mixin(ServerChunkCache.class) abstract class NativeFlush {
 @Inject(method="save(Z)V",at=@At("HEAD"),require=1)
 private void flushGuard(boolean force,CallbackInfo ci){if(force)Driver.quiet("forced synchronous chunk flush");}
}

@Mixin(Ticket.class) abstract class NativeExpiry {
 @Inject(method="timedOut(J)Z",at=@At("RETURN"),require=1)
 private void expiry(CallbackInfoReturnable<Boolean> ci){if(ci.getReturnValueZ())Driver.quiet("native ticket expired");}
}
