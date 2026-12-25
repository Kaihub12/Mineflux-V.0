package br.com.mineflux.perfqa.mixin;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.SortedArraySet;
@Mixin(ChunkMap.class) public interface ChunkInventory {
 @Invoker("getChunks") Iterable<ChunkHolder> perfQA$holders();

 @Mixin(DistanceManager.class) public interface TicketMap {
  @Accessor("tickets") Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> perfQA$tickets();
  @Accessor("tickingTicketsTracker") TickingTracker perfQA$simulation();
  @Accessor(value="forcedTickets",remap=false) Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> perfQA$forced();
 }
 @Mixin(TickingTracker.class) public interface SimulationMap {
  @Accessor("tickets") Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> perfQA$tickets();
 }
 @Mixin(Ticket.class) public interface TicketKey {
  @Accessor("key") Object perfQA$key();
 }
}
