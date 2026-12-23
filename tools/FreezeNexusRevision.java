import br.com.mineflux.core.HubLayout;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;

/** Compile com os core/*.java do commit publicado, não com o mapa candidato.
 * Uso: java -cp CLASSES FreezeNexusRevision 34 src/main/resources/mineflux/maps/nexus-v34.b64
 * 0 = nunca gerado; 255 = ar explicitamente escrito pelo gerador publicado (apenas para saves anteriores).
 */
public final class FreezeNexusRevision {
    public static void main(String[] args)throws Exception{
        int version=Integer.parseInt(args[0]);
        if(HubLayout.VERSION!=version && version!=br.com.mineflux.core.NexusLayoutPolicy.GALLERY)throw new IllegalStateException("A versão do gerador não confere com a versão pedida.");
        int side=257,height=128;
        var palette=new ArrayList<String>();palette.add("minecraft:air");
        var ids=new HashMap<String,Integer>();ids.put("minecraft:air",255);
        byte[] cells=new byte[side*side*height];
        java.util.function.Consumer<HubLayout.Sink> generator=version==br.com.mineflux.core.NexusLayoutPolicy.GALLERY?
                br.com.mineflux.core.NexusGallery41::build:HubLayout::build;
        generator.accept((x,y,z,text)->{
            if(Math.abs(x)>128||Math.abs(z)>128||y<0||y>=height)throw new IllegalArgumentException("fora da máscara da versão");
            int id=ids.computeIfAbsent(text,s->{int n=palette.size();if(n>254)throw new IllegalStateException();palette.add(s);return n;});
            cells[(y*side+z+128)*side+x+128]=(byte)id;
        });
        var payload=new ByteArrayOutputStream();
        payload.write(("MINEFLUX-V"+version+"\n"+String.join("\n",palette)+"\n\n").getBytes(StandardCharsets.US_ASCII));
        payload.write(cells);
        var bytes=payload.toByteArray();var zip=new ByteArrayOutputStream();
        try(var stream=new GZIPOutputStream(zip){ { def.setLevel(9); } }){stream.write(bytes);}
        Files.writeString(Path.of(args[1]), Base64.getMimeEncoder(120,new byte[]{10}).encodeToString(zip.toByteArray())+"\n",StandardCharsets.US_ASCII);
        System.out.println(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
    }
}
