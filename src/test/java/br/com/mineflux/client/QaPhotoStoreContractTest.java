package br.com.mineflux.client;

import br.com.mineflux.core.qa.QaViews;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

/** Pure JDK fixture only; no Minecraft rendering, networking or GPU simulated here.
 * Usage: run with a newly created TEMPORARY workdir as the only argument. */
public final class QaPhotoStoreContractTest {
    static int n=0;
    static void check(boolean value,String why){n++;if(!value)throw new AssertionError(why);}
    @FunctionalInterface interface Op {void run() throws IOException;}
    static void rejected(Op op,String why)throws Exception{
        try{op.run();}catch(IOException expected){n++;return;}
        throw new AssertionError(why);
    }
    static byte[] image() throws IOException{
        var img=new BufferedImage(3,2,BufferedImage.TYPE_INT_ARGB);
        img.setRGB(1,1,0xff640bdf);
        var out=new ByteArrayOutputStream(); if(!ImageIO.write(img,"PNG",out))throw new AssertionError();
        return out.toByteArray();
    }
    static boolean contains(String text,String id,String zone,String status){
        return text.contains("\"id\":\""+id+"\",\"zone\":\""+zone+"\",\"status\":\""+status+"\"");
    }
    public static void main(String[] args)throws Exception{
        Path game=Files.createTempDirectory(Path.of(args[0]),"isolated-game-");
        var png=image();
        String id="nexus_arrival", id2="nexus_tree", manual="mine_iron_deck";
        var a=QaPhotoStore.open(game);
        rejected(()->a.save("../bad",p->Files.write(p,png)),"traversal");
        rejected(()->a.save(manual,p->Files.write(p,png)),"manual row");
        rejected(()->a.save(id,p->{Files.write(p,png);throw new IOException("interrupted");}),"partial file published");
        rejected(()->a.save(id,p->Files.write(p,new byte[]{1,2,3})),"bad signature");
        rejected(()->a.save(id,p->Files.write(p,Arrays.copyOf(png,png.length-1))),"truncated PNG");
        byte[] badCRC=png.clone();badCRC[badCRC.length-1]^=1;rejected(()->a.save(id,p->Files.write(p,badCRC)),"corrupt PNG IEND CRC");
        check(!Files.exists(a.directory().resolve(id+".png")),"stale partial");
        Files.writeString(a.directory().resolve("private.txt"),"not for export");
        a.save(id,p->Files.write(p,png));rejected(()->a.save(id,p->Files.write(p,png)),"duplicate");
        Path zip=a.finish(Map.of(manual,"captured",id2,"captured","nexus_market","unsafe","extra","arbitrary"),"cancelled");
        check(zip.startsWith(game.toRealPath().resolve("screenshots/mineflux")),"not local");
        try(var z=new ZipFile(zip.toFile())){
            check(z.size()==2&&z.getEntry("private.txt")==null&&z.getEntry(id+".png")!=null,"archive enumerated directory");
            String m;
            try(var in=z.getInputStream(z.getEntry("manifest.json"))){m=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
            check(m.contains("\"termination\":\"cancelled\""),"cancel status");
            check(contains(m,id,"HUB","captured")&&contains(m,id2,"HUB","missing_image")&&contains(m,"nexus_market","HUB","unsafe"),"overstated capture");
            check(m.equals(Files.readString(a.directory().resolve("manifest.json"))),"disk/zip manifest mismatch");
            var all=QaViews.all();int prev=-1,manualCount=0,transport=0;
            for(var v:all){
                int idx=m.indexOf("\"id\":\""+v.id()+"\"");check(idx>prev,"catalog order/missing "+v.id());
                check(idx==m.lastIndexOf("\"id\":\""+v.id()+"\""),"duplicate row");prev=idx;
                if(v.manual()){manualCount++;check(contains(m,v.id(),v.zone().name(),"manual"),"spoofed manual");}
                else transport++;
            }
            check(manualCount==49&&transport==31&&all.size()==80,"catalog baseline changed");
            byte[] actual;
            try(var in=z.getInputStream(z.getEntry(id+".png"))){actual=in.readAllBytes();}
            check(Arrays.equals(png,actual)&&ImageIO.read(new ByteArrayInputStream(actual)).getRGB(1,1)==0xff640bdf,"PNG re-encoded/corrupt");
        }
        rejected(()->a.save(id2,p->Files.write(p,png)),"after close");rejected(()->a.finish(Map.of(),"again"),"closed twice");
        var b=QaPhotoStore.open(game);check(!b.directory().equals(a.directory()),"runs collide");
        b.save(id,p->Files.write(p,png));Path shot=b.directory().resolve(id+".png");
        byte[] modified=png.clone();modified[20]^=1;Files.write(shot,modified);
        rejected(()->b.finish(Map.of(),"completed"),"altered source accepted");
        check(!Files.exists(b.directory().resolve("MineFlux-prints.zip"))&&Files.exists(b.directory().resolve("manifest.json")),"bad partial archive");
        var c=QaPhotoStore.open(game);Files.writeString(c.directory().resolve("MineFlux-prints.zip"),"do not overwrite");
        rejected(()->c.finish(Map.of(),"cancelled"),"archive overwrite");check(Files.readString(c.directory().resolve("MineFlux-prints.zip")).equals("do not overwrite"),"original archive changed");
        for(var store:List.of(a,b,c))try(var list=Files.list(store.directory())){check(list.noneMatch(p->p.getFileName().toString().endsWith(".part")),"stale temporary files");}
        Path other=Files.createTempDirectory(Path.of(args[0]),"isolated-game-link-");
        try{Files.createSymbolicLink(other.resolve("screenshots"),game.resolve("screenshots"));
            rejected(()->QaPhotoStore.open(other),"screenshots symlink followed");
        }catch(UnsupportedOperationException|FileSystemException unavailable){System.out.println("Filesystem symlink fixture unavailable");}
        System.out.println("PASS QA photo store: "+n+" assertions, 80 rows / 31 fixed / 49 manual; isolated JDK filesystem only");
    }
}
