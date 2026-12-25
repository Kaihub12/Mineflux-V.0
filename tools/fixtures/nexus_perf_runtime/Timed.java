package br.com.mineflux.perfqa;
import jdk.jfr.*;
@Name("mineflux.QATick") @Category("MineFlux QA") @StackTrace(false) @Threshold("0 ns")
public final class Timed extends Event {
 public String window,phase; public int index,absoluteTick;
 @Timespan(Timespan.NANOSECONDS) public long tickDuration;
 @DataAmount(DataAmount.BYTES) public long heapUsed;
 public long outerStart,monoStart,monoEnd,outerEnd;
}
