package br.com.mineflux.perfqa;
import jdk.jfr.*;
import jdk.jfr.consumer.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.locks.LockSupport;
@Name("mineflux.QAClockCalibration") @StackTrace(false) @Threshold("0 ns")
public final class ClockCalibration extends Event {
 public long inner,outer;
 public static long capture(Path file)throws Exception{
  try(Recording r=new Recording()){
   r.enable(ClockCalibration.class).withoutStackTrace().withThreshold(Duration.ZERO);r.start();
   for(int i=0;i<96;i++){
    var e=new ClockCalibration();long a=System.nanoTime();e.begin();long b=System.nanoTime();
    if(i%3==0)LockSupport.parkNanos(1_000_000);else if(i%3==1)for(int j=0;j<500;j++)Thread.onSpinWait();
    long c=System.nanoTime();e.end();long d=System.nanoTime();e.inner=c-b;e.outer=d-a;e.commit();
   }
   r.stop();r.dump(file);
  }
  long error=0;int n=0;
  try(var f=new RecordingFile(file)){while(f.hasMoreEvents()){
   var e=f.readEvent();if(!e.getEventType().getName().equals("mineflux.QAClockCalibration"))continue;
   long lo=e.getLong("inner"),hi=e.getLong("outer"),span=e.getDuration().toNanos();
   if(lo<0||hi<lo||span<0)throw new IllegalStateException("bad clock calibration");n++;
   error=Math.max(error,Math.max(lo-span,span-hi));
  }}
  if(n!=96||error>25_000)throw new IllegalStateException("unusable JFR/nanoTime calibration");
  // 2 us floor includes nanosecond quantization/timer conversion; bounded 4x observed skew.
  return Math.max(2_000,4*error);
 }
}
