package br.com.mineflux.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Compara geometria efetiva (última escrita por célula), não caixas envolventes. */
public final class HubUpgrade30 {
    static final int HALF=128, SIDE=257, HEIGHT=128, LENGTH=SIDE*SIDE*HEIGHT;
    private static final String AIR="minecraft:air";
    public static final String BASE_SHA256="9e6adaf66580ac24588734c3ab0383916ce28337e63e243e2275a86788784807";
    private static final String RESOURCE="/mineflux/maps/nexus-v29.b64";
    @FunctionalInterface public interface Delta { void change(int x,int y,int z,String before,String after); }
    private record Grid(List<String> states,byte[] data) {}
    private static final class Snapshot { static final Grid V29=load(); }

    private static Grid load(){
        try(var resource=Objects.requireNonNull(HubUpgrade30.class.getResourceAsStream(RESOURCE),"Mapa v29 ausente");
            var zip=new GZIPInputStream(Base64.getMimeDecoder().wrap(resource))){
            var bytes=zip.readNBytes(LENGTH+65536);
            if(zip.read()!=-1 || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(BASE_SHA256))
                throw new IOException("Máscara de migração do Nexus v29 inválida.");
            int split=bytes.length-LENGTH;
            String header=new String(bytes,0,split,StandardCharsets.US_ASCII);
            if(!header.startsWith("MINEFLUX-V29\n"+AIR+"\n")||!header.endsWith("\n\n"))throw new IOException("Cabeçalho v29 inválido.");
            var states=List.of(header.substring("MINEFLUX-V29\n".length(),header.length()-2).split("\n"));
            return new Grid(states,Arrays.copyOfRange(bytes,split,bytes.length));
        }catch(IOException|NoSuchAlgorithmException e){throw new IllegalStateException("Não foi possível ler o mapa v29.",e);}
    }
    public static void baseline(HubLayout.Sink sink){
        var a=Snapshot.V29;
        for(int i=0;i<LENGTH;i++){
            int v=Byte.toUnsignedInt(a.data[i]);
            if(v!=0)sink.set(i%SIDE-HALF,i/(SIDE*SIDE),i/SIDE%SIDE-HALF,v==255?AIR:a.states.get(v));
        }
    }
    /** Não toca no mundo; a chamada deve autorizar a troca somente se o estado antigo ainda estiver presente. */
    public static void changes(java.util.function.Consumer<HubLayout.Sink> next,Delta delta){
        var a=Snapshot.V29;
        var names=new ArrayList<>(a.states);
        var ids=new HashMap<String,Integer>();
        for(int i=0;i<names.size();i++)ids.put(names.get(i),i);
        byte[] b=new byte[LENGTH];
        next.accept((x,y,z,state)->{
            if(x < -HALF||x>HALF||z < -HALF||z>HALF||y<0||y>=HEIGHT)throw new IllegalStateException("Posição fora da máscara do Nexus: "+x+","+y+","+z);
            int index=ids.computeIfAbsent(state,name->{int n=names.size();if(n>255)throw new IllegalStateException("Paleta de migração excedida.");names.add(name);return n;});
            b[(y*SIDE+z+HALF)*SIDE+x+HALF]=(byte)index;
        });
        for(int i=0;i<LENGTH;i++){
            int old=Byte.toUnsignedInt(a.data[i]);
            if(old==255)old=0; // o ar explícito da v29 não é dono de espaços vazios no save atual
            int target=Byte.toUnsignedInt(b[i]);
            if(old!=target)delta.change(i%SIDE-HALF,i/(SIDE*SIDE),i/SIDE%SIDE-HALF,names.get(old),names.get(target));
        }
    }
    private HubUpgrade30(){}
}
