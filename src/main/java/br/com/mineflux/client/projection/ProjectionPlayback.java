package br.com.mineflux.client.projection;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One optional local video reader, one overwritable clock request, one decoded
 * frame mailbox. Decoder never calls rendering or world APIs. Screen exit invalidates
 * the worker immediately and permits another worker only after that thread actually
 * has closed the archive and died. No audio, network or filesystem writes.
 *
 * Session methods are called on the client thread; only Worker runs off that thread.
 */
public final class ProjectionPlayback {
    public enum Status { INACTIVE,OPENING,READY,UNAVAILABLE }
    public record Frame(int index,int width,int height,boolean still,int[] abgr) {}
    private record Request(long elapsedTicks,boolean still) {}
    private record FileStamp(Object key,long size,java.nio.file.attribute.FileTime changed) {
        static FileStamp read(Path path)throws IOException{
            ProjectionVideo.requireUnaliased(path);
            // Check again on every periodic file stamp, not only during initial open.
            if(path.getParent()==null||Files.isSymbolicLink(path)||Files.isSymbolicLink(path.getParent()))
                throw new IOException("projection path is linked");
            var a=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!a.isRegularFile()||!Files.isReadable(path))throw new IOException("no readable projection package");
            return new FileStamp(a.fileKey(),a.size(),a.lastModifiedTime());
        }
    }
    private Worker worker;
    private boolean attempted;

    /** Call each visible client frame. No I/O on this thread. */
    public synchronized Frame sample(Path localPackage,long elapsedTicks,boolean still){
        Objects.requireNonNull(localPackage);
        if(worker!=null && worker.cancelled){
            if(worker.isAlive())return null; // never overlap two decoders, even after interruption delay
            worker=null;
        }
        if(worker==null && !attempted){
            attempted=true;
            worker=new Worker(localPackage.toAbsolutePath().normalize());
            worker.start();
        }
        if(worker==null||worker.cancelled)return null;
        worker.request(new Request(Math.max(0,elapsedTicks),still));
        var frame=worker.latest.getAndSet(null);
        return frame!=null&&frame.still()==still?frame:null;
    }
    public synchronized Status status(){
        if(worker==null||worker.cancelled)return Status.INACTIVE;
        return worker.status;
    }
    /** Does not block on I/O; eventual close executes on the worker in its finally path. */
    public synchronized void suspend(){
        attempted=false;
        if(worker!=null){
            worker.cancel();
            if(!worker.isAlive())worker=null;
        }
    }
    public static int frameIndex(long ticks,int fps,int frames,boolean still) {
        if(fps<1||fps>60||frames<1||frames>1800)throw new IllegalArgumentException("projection clock");
        if(still)return 0;
        return (int)((Math.floorMod(Math.max(0,ticks),20L*frames)*fps/20)%frames);
    }
    /** Game native image in 1.21.1 uses ABGR; JPEG decode produces Java ARGB. */
    static int abgr(int argb){return 0xff000000|((argb&0xff)<<16)|(argb&0xff00)|((argb>>>16)&0xff);}

    private static final class Worker extends Thread {
        private final Path path;
        private final Object gate=new Object();
        private volatile Request desired;
        private volatile boolean cancelled;
        private volatile Status status=Status.OPENING;
        private final AtomicReference<Frame> latest=new AtomicReference<>();
        private Worker(Path path){
            super("MineFlux-local-projection");
            setDaemon(true);
            this.path=path;
        }
        private void request(Request r){
            synchronized(gate){
                if(cancelled||status==Status.UNAVAILABLE||r.equals(desired))return;
                desired=r;gate.notifyAll();
            }
        }
        private void cancel(){
            synchronized(gate){cancelled=true;latest.set(null);gate.notifyAll();}
            interrupt();
        }
        @Override public void run(){
            try{
                if(cancelled)return;
                FileStamp stamp=FileStamp.read(path);
                try(ProjectionVideo reader=ProjectionVideo.open(path)){
                    if(!stamp.equals(FileStamp.read(path)))throw new IOException("projection changed during validation");
                    Request observed=null;
                    int lastIndex=-1;boolean lastStill=false;
                    // READY denotes validated package; rendering waits for first frame.
                    if(cancelled)return;status=Status.READY;
                    long lastCheck=System.nanoTime();
                    while(!cancelled){
                        Request now;
                        // At most once/second even when a still image is being held,
                        // stop displaying a removed/replaced/inaccessible local package.
                        if(System.nanoTime()-lastCheck>=1_000_000_000L){
                            if(!stamp.equals(FileStamp.read(path)))throw new IOException("projection changed");
                            lastCheck=System.nanoTime();
                        }
                        synchronized(gate){
                            if(cancelled)break;
                            now=desired;
                            if(now==null||now.equals(observed)){gate.wait(1000);continue;}
                        }
                        observed=now;
                        int index=frameIndex(now.elapsedTicks(),reader.fps(),reader.frames(),now.still());
                        if(index==lastIndex&&now.still()==lastStill)continue;
                        BufferedImage image=reader.frame(index);
                        try{
                            if(cancelled||Thread.currentThread().isInterrupted())break;
                            if(image.getWidth()!=reader.width()||image.getHeight()!=reader.height())
                                throw new IOException("unexpected image dimensions");
                            int[] pixels=image.getRGB(0,0,reader.width(),reader.height(),null,0,reader.width());
                            for(int i=0;i<pixels.length;i++)pixels[i]=abgr(pixels[i]);
                            // Never queue old frames. On a still/animated transition discard
                            // an already-decoding frame of the wrong mode.
                            synchronized(gate){
                                if(!cancelled&&desired!=null&&now.still()==desired.still()){
                                    latest.set(new Frame(index,reader.width(),reader.height(),now.still(),pixels));
                                    lastIndex=index;lastStill=now.still();
                                }
                            }
                        }finally{image.flush();}
                    }
                }
            }catch(InterruptedException stopped){
                Thread.currentThread().interrupt();
            }catch(IOException|RuntimeException invalid){
                // No file path or contents logged. Missing/invalid is an expected fallback.
                if(!cancelled)status=Status.UNAVAILABLE;
            }finally{
                latest.set(null);
                if(!cancelled)status=Status.UNAVAILABLE;
            }
        }
    }
}
