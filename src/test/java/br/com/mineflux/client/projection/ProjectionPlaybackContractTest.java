package br.com.mineflux.client.projection;

import java.nio.file.*;
import java.time.Duration;

/** Pure controller against actual canonical JPEG decoder. No OpenGL claims. */
public final class ProjectionPlaybackContractTest {
    static void need(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static ProjectionPlayback.Frame waitFrame(ProjectionPlayback p,Path file,long ticks,boolean still,int expected)throws Exception{
        long end=System.nanoTime()+Duration.ofSeconds(8).toNanos();
        while(System.nanoTime()<end){
            var f=p.sample(file,ticks,still);
            if(f!=null&&f.index()==expected&&f.still()==still)return f;
            if(p.status()==ProjectionPlayback.Status.UNAVAILABLE)throw new AssertionError("unexpected unavailable");
            Thread.sleep(5);
        }
        throw new AssertionError("frame timeout");
    }
    static long workers(){return Thread.getAllStackTraces().keySet().stream().filter(t->t.getName().equals("MineFlux-local-projection")&&t.isAlive()).count();}
    static void awaitStopped()throws Exception{
        long end=System.nanoTime()+Duration.ofSeconds(4).toNanos();
        while(workers()>0&&System.nanoTime()<end)Thread.sleep(10);
        need(workers()==0,"worker did not close");
    }
    static void unavailable(ProjectionPlayback p,Path file)throws Exception{
        long end=System.nanoTime()+Duration.ofSeconds(6).toNanos();
        while(System.nanoTime()<end){
            p.sample(file,0,true);if(p.status()==ProjectionPlayback.Status.UNAVAILABLE)return;
            Thread.sleep(10);
        }
        throw new AssertionError("reader did not refuse local source");
    }
    public static void main(String[] args)throws Exception{
        Path fixture=Path.of(args[0]), scratch=Files.createTempDirectory("projection-controller-").toRealPath();
        Path local=scratch.resolve("projection-video.zip");
        Files.copy(fixture,local);
        ProjectionPlayback p=new ProjectionPlayback();
        int[] clocks={0,0,1,1,0,1,1,0,0,1};
        for(int t=0;t<clocks.length;t++)need(ProjectionPlayback.frameIndex(t,12,2,false)==clocks[t],"clock "+t);
        need(ProjectionPlayback.frameIndex(Long.MAX_VALUE,12,1800,false)>=0,"long tick");
        need(ProjectionPlayback.frameIndex(Long.MAX_VALUE,12,1800,true)==0,"still tick");
        need(ProjectionPlayback.abgr(0xffaa1122)==0xff2211aa,"red/blue conversion");
        try{
            var first=waitFrame(p,local,0,false,0);
            need(first.width()==480&&first.height()==416&&first.abgr().length==480*416,"frame format");
            need((first.abgr()[0]&255)>200&&((first.abgr()[0]>>>16)&255)<40,"red source decoded without channel swap");
            var second=waitFrame(p,local,2,false,1);
            need(((second.abgr()[0]>>>16)&255)>200&&(second.abgr()[0]&255)<40,"blue source decoded without channel swap");
            waitFrame(p,local,2,true,0);
            // File revoked or replaced under an already opened still exhibit.
            Files.delete(local);
            unavailable(p,local);
            p.suspend();awaitStopped();
            Files.copy(fixture,local);
            for(int pass=0;pass<12;pass++){
                waitFrame(p,local,0,false,0);
                for(int i=0;i<30;i++){
                    p.suspend();
                    p.sample(local,i,(i&1)==0);
                    need(workers()<=1,"overlapping decode threads");
                }
                p.suspend();awaitStopped();
            }
            // Empty/inaccessible package: no background polling retries per render.
            Files.delete(local);
            unavailable(p,local);awaitStopped();
            for(int i=0;i<50;i++)need(p.sample(local,i,false)==null&&workers()==0,"unavailable retry");
            p.suspend();
            // Reject a linked package instead of following beyond the opt-in path.
            try{Files.createSymbolicLink(local,fixture.toAbsolutePath());}
            catch(UnsupportedOperationException|java.nio.file.FileSystemException noPermission){
                if(!System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("win"))
                    throw noPermission;
                System.out.println("SKIP: local Windows account cannot create symbolic links; require Linux CI symlink coverage.");
                System.out.println("PASS: JPEG, clock, 360 restarts, revocation and ABGR.");
                return;
            }
            unavailable(p,local);awaitStopped();
            Files.delete(local);p.suspend();
            Path real=scratch.resolve("normal"), alias=scratch.resolve("linked");
            Path dir=real.resolve("config/mineflux");
            try{
                Files.createDirectories(dir);Files.copy(fixture,dir.resolve("projection-video.zip"));
                Files.createSymbolicLink(alias,real.toAbsolutePath());
                Path redirected=alias.resolve("config/mineflux/projection-video.zip");
                unavailable(p,redirected);awaitStopped();p.suspend();
                boolean refused=false;
                try(var ignored=ProjectionVideo.open(redirected)){}catch(java.io.IOException expected){refused=true;}
                need(refused,"redirected ancestor should be refused by direct parser too");
            }finally{Files.deleteIfExists(alias);Files.deleteIfExists(dir.resolve("projection-video.zip"));
                Files.deleteIfExists(dir);Files.deleteIfExists(real.resolve("config"));Files.deleteIfExists(real);}
            System.out.println("PASS: real JPEG frames 0/1, reduced still 0, file revocation, 360 rapid restarts, no overlapping workers, absent source and direct/nested symlink fallback, exact ABGR.");
        }finally{p.suspend();awaitStopped();Files.deleteIfExists(local);Files.deleteIfExists(scratch);}
    }
}
