package br.com.mineflux.player;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Synthetic files only. Simulates interruption after each durable boundary, including no-finally JVM halt. */
public final class VerifiedProfileFileTest {
    record Wallet(int balance, long receipt, int claims) {}
    static final Wallet EMPTY=new Wallet(0,0,0), P1=new Wallet(17,1,1), P2=new Wallet(43,2,3);
    static final VerifiedProfileFile.Codec<Wallet> CODEC=new VerifiedProfileFile.Codec<>(){
        public Wallet decode(byte[] b) throws IOException {
            String s=new String(b,StandardCharsets.UTF_8);String[] p=s.split(":",-1);
            if(p.length!=3)throw new IOException("bad wallet");
            try{return new Wallet(Integer.parseInt(p[0]),Long.parseLong(p[1]),Integer.parseInt(p[2]));}
            catch(NumberFormatException e){throw new IOException("bad numeric wallet",e);}
        }
        public byte[] encode(Wallet w){return (w.balance+":"+w.receipt+":"+w.claims).getBytes(StandardCharsets.UTF_8);}
    };
    static int checks=0;
    interface Run{void go()throws Exception;}
    static void ck(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    static void bad(Run r,String why)throws Exception{try{r.go();}catch(IOException good){checks++;return;}throw new AssertionError(why);}
    static Path newPath(Path root,String name)throws IOException{return Files.createDirectories(root.resolve(name)).resolve("actor.dat");}
    static Path sib(Path p,String ext){return p.resolveSibling(p.getFileName()+ext);}
    static VerifiedProfileFile<Wallet> file(Path p){return new VerifiedProfileFile<>(p,CODEC);}
    static VerifiedProfileFile.View<Wallet> open(VerifiedProfileFile<Wallet> f)throws IOException{return f.read(()->EMPTY);}
    static VerifiedProfileFile.View<Wallet> init(Path p)throws Exception{var f=file(p);return f.write(open(f),P1);}
    static void held(Path p)throws Exception{AtomicInteger called=new AtomicInteger();bad(()->file(p).read(()->{called.incrementAndGet();return EMPTY;}),"should hold");ck(called.get()==0,"no attachment fallback");}
    static Map<String,String> contents(Path p)throws Exception{
        var result=new TreeMap<String,String>();try(var ls=Files.list(p.getParent())){for(var f:ls.toList())result.put(f.getFileName().toString(),VerifiedProfileFile.id(Files.readAllBytes(f)));}return result;
    }
    static boolean same(Path p,Wallet w)throws Exception{return CODEC.decode(Files.readAllBytes(p)).equals(w);}
    public static void main(String[] args)throws Exception{
        if(args.length==3 && args[0].equals("crash")){
            var f=new VerifiedProfileFile<>(Path.of(args[1]),CODEC,VerifiedProfileFile.ATOMIC,phase->{if(phase.equals(args[2]))Runtime.getRuntime().halt(73);});
            f.write(open(f),P2);throw new AssertionError("crash injection not reached");
        }
        Path root=Path.of(args[0]);
        Path p=newPath(root,"normal"); var f=file(p); var no=open(f);
        ck(no.value().equals(EMPTY)&&!Files.exists(p),"new/legacy read only");
        var s=f.write(no,P1); var t=f.write(s,P2);
        ck(same(p,P2)&&same(sib(p,".previous"),P1),"one verified previous");
        ck(open(file(p)).value().equals(P2),"restart latest");
        ck(f.write(t,P2).equals(t),"noop exact receipt");
        var baseline=contents(p);
        bad(()->f.write(s,P1),"stale receipt generation"); ck(contents(p).equals(baseline),"stale protected");
        Path l=newPath(root,"legacy"); Files.write(l,CODEC.encode(P1)); var legacy=open(file(l));
        ck(Files.isRegularFile(sib(l,".guard")),"legacy witnessed on read"); Files.delete(l); held(l);
        Path c=newPath(root,"corrupt-live"); var cached=init(c); Files.write(c,new byte[]{1}); var before=contents(c);
        bad(()->file(c).write(cached,P2),"cached read must not overwrite corruption"); held(c);
        ck(contents(c).equals(before),"corrupt and backup untouched");
        Path m=newPath(root,"missing-current");init(m);Files.delete(m);held(m);
        Path q=newPath(root,"malformed-legacy"); Files.writeString(q,"12:y:3");held(q);ck(!Files.exists(sib(q,".guard")),"invalid legacy not adopted");
        Path b=newPath(root,"torn-previous"); init(b); Files.write(sib(b,".previous"),new byte[]{2}); held(b);
        Path o=newPath(root,"orphan"); Files.write(sib(o,".previous"),CODEC.encode(P1));held(o);
        Path g=newPath(root,"torn-witness");init(g);Files.writeString(sib(g,".guard"),"MF1 LI");held(g);
        Path v=newPath(root,"valid-but-rolled");init(v);Files.copy(sib(v,".previous"),v,StandardCopyOption.REPLACE_EXISTING);held(v);
        Path h=newPath(root,"codec-lossy"); var lossy=new VerifiedProfileFile<>(h,new VerifiedProfileFile.Codec<Wallet>(){
            public Wallet decode(byte[] unused){return EMPTY;} public byte[] encode(Wallet w)throws IOException{return CODEC.encode(w);}
        });
        bad(()->lossy.write(open(lossy),P2),"candidate roundtrip required");ck(contents(h).isEmpty(),"failed candidate untouched");
        Path a=newPath(root,"unsupported-atomic");var av=init(a);var old=Files.readAllBytes(a);var oldPrev=Files.readAllBytes(sib(a,".previous"));
        var noAtomic=new VerifiedProfileFile<>(a,CODEC,(x,y)->{throw new AtomicMoveNotSupportedException(x.toString(),y.toString(),"fixture");},x->{});
        bad(()->noAtomic.write(av,P2),"no non-atomic fallback");ck(Arrays.equals(old,Files.readAllBytes(a))&&Arrays.equals(oldPrev,Files.readAllBytes(sib(a,".previous"))),"original generations survive");held(a);
        for(String phase:List.of("staged","intent","backup","primary","live")){
            Path x=newPath(root,"crash-"+phase);init(x);
            var child=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-cp",System.getProperty("java.class.path"),VerifiedProfileFileTest.class.getName(),"crash",x.toString(),phase).inheritIO().start();
            ck(child.waitFor(15,TimeUnit.SECONDS)&&child.exitValue()==73,"actual separate JVM halt "+phase);
            if(phase.equals("staged"))ck(open(file(x)).value().equals(P1),"pre-intent restart");
            else if(phase.equals("live"))ck(open(file(x)).value().equals(P2),"post-commit restart");
            else held(x);
            ck(same(x,(phase.equals("primary")||phase.equals("live"))?P2:P1),"primary at boundary");
        }
        Path z=newPath(root,"two-writers");var start=init(z);var successes=new AtomicInteger();var conflicts=new AtomicInteger();
        var pool=Executors.newFixedThreadPool(2);var gate=new CountDownLatch(1);List<Future<?>> futures=new ArrayList<>();
        for(int i=0;i<2;i++){final int n=i;futures.add(pool.submit(()->{gate.await();try{file(z).write(start,new Wallet(100+n,2,3));successes.incrementAndGet();}catch(IOException e){conflicts.incrementAndGet();}return null;}));}
        gate.countDown();for(var future:futures)future.get(15,TimeUnit.SECONDS);pool.shutdown();
        ck(successes.get()==1&&conflicts.get()==1,"two actors same UUID exactly one commit");ck(open(file(z)).value().receipt==2,"receipt not double applied");
        System.out.println("PROFILE STORE: "+checks+" checks passed; synthetic bounded codec, durable interruption via real JVM halt.");
    }
}
