package br.com.mineflux.update;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.Comparator;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicLong;

public class UpdateDownloadChainTest {
    static void need(boolean condition,String label){if(!condition)throw new AssertionError(label);}
    static void state(UpdateInstallerTest.Fixture f) throws IOException {
        f.unchanged();
        need(Files.notExists(f.staged()),"staging must be absent");
        need(Files.notExists(f.staged().resolveSibling("previous.jar")),"backup not created on refused download");
        try(var files=Files.list(f.current().getParent())){need(files.count()==1,"only installed JAR present");}
    }
    public static void main(String[] args) throws Exception {
        Path home=Files.createTempDirectory("mineflux-download-chain-").toRealPath();
        try {
            var f=UpdateInstallerTest.Fixture.make(home);
            byte[] bytes=Files.readAllBytes(f.staged()); Files.delete(f.staged());
            String version=UpdateInstallerTest.V;
            var candidate=new ReleaseFeed.Candidate(version,URI.create("https://github.com/Kaihub12/Mineflux-V.0/releases/download/v"+version+"/mineflux-"+version+".jar"),bytes.length,f.hash());
            var wrongHash=new ReleaseFeed.Candidate(version,candidate.download(),bytes.length,"0".repeat(64));
            UpdateInstallerTest.reject(()->ReleaseFeed.writeVerified(new ByteArrayInputStream(bytes),wrongHash,f.staged(),n->{}));
            state(f);
            UpdateInstallerTest.reject(()->ReleaseFeed.writeVerified(new ByteArrayInputStream(bytes,0,bytes.length/2),candidate,f.staged(),n->{}));
            state(f);
            InputStream interrupted=new InputStream(){
                int first=0;
                @Override public int read() throws IOException {
                    if(first==0){first++;return 65;}
                    throw new IOException("fixture: transfer interrupted");
                }
                @Override public int read(byte[] b,int off,int len) throws IOException {
                    if(first==0){b[off]=(byte)read();return 1;}
                    throw new IOException("fixture: transfer interrupted");
                }
            };
            UpdateInstallerTest.reject(()->ReleaseFeed.writeVerified(interrupted,candidate,f.staged(),n->{}));
            state(f);
            try{
                ReleaseFeed.writeVerified(new ByteArrayInputStream(bytes),candidate,f.staged(),n->{throw new CancellationException("fixture");});
                throw new AssertionError("expected cancellation");
            }catch(CancellationException cancelled){state(f);}
            var progress=new AtomicLong();
            ReleaseFeed.writeVerified(new ByteArrayInputStream(bytes),candidate,f.staged(),progress::set);
            need(progress.get()==bytes.length,"all bytes");
            UpdateArtifact.validate(f.staged(),version,bytes.length,f.hash());
            f.unchanged();
            f.go(f.old(),f.hash()); f.applied();
            UpdateArtifact.validate(f.current(),version,bytes.length,f.hash());
            Path backup=f.staged().resolveSibling("previous.jar");
            UpdateArtifact.validate(backup,UpdateInstallerTest.OLD,Files.size(backup),f.old());
            // Manual restoration exercise: reproduce the installer's atomic file strategy on actual
            // validated fixture bytes. This does NOT trigger the installer's catch branch.
            Path undo=Files.createTempFile(f.current().getParent(),"fixture-undo-",".tmp");
            Files.copy(backup,undo,StandardCopyOption.REPLACE_EXISTING);
            need(UpdateArtifact.sha256(undo).equals(f.old()),"candidate rollback bytes");
            Files.move(undo,f.current(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            f.unchanged();
            UpdateArtifact.validate(f.current(),UpdateInstallerTest.OLD,Files.size(f.current()),f.old());
            need(Files.exists(backup),"rollback preserves backup");
            try(var files=Files.list(f.current().getParent())){need(files.count()==1,"one installed JAR after restoration");}
            System.out.println("UpdateDownloadChainTest OK: bad SHA, truncated body, stream failure, cancellation, staged real JAR, atomic install and manual atomic restore; one installed JAR; original SHA preserved.");
        }finally{try(var files=Files.walk(home)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
