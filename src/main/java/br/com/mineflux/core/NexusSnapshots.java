package br.com.mineflux.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Compara geometria efetiva (última escrita por célula), não caixas envolventes. */
public final class NexusSnapshots {
    static final int HALF=128, SIDE=257, HEIGHT=128, LENGTH=SIDE*SIDE*HEIGHT;
    private static final String AIR="minecraft:air";
    private static final String SHA37="60d2fa6fb0b70981d5fc78da328e40bd17a43e6a59fee93365796c5abfca7b45";
    private static final String SHA38="7aa2fb9fb96539ad39d4c369dc6fe39ffab7e643a55e76352b21bc0cfa8b9753";
    private static final String SHA29="9e6adaf66580ac24588734c3ab0383916ce28337e63e243e2275a86788784807";
    private static final String SHA30="9eed5dd475a3af1a38a43efbeb5539f4a1beca7a7a64f18ecfbf603bf00dfb25";
    private static final String SHA31="b1eb5849683cebdacf3dcf1301dfa620d84a28559832947def989da5000fc999";
    private static final String SHA32="d8b3ff4ae0f1693812cb165e606e3c433f7829a6f073588e2c269e8222a294e8";
    private static final String SHA33="b8ccfb153bab8548bba7bb7512246d380bb0c443cf274a392e141fe49eba6bea";
    private static final String SHA36="2730fbe6d720cc01d44f3ed8f1a19b90db81df0e14f0209c7b85c68121581453";
    private static final String SHA35="28229b2d63883e59d6fe68b5e9c6e0a7933e2bc211b3ca8140f377860b94b41a";
    private static final String SHA34="7934c3d4f3e3726ba3b4670c6129752c1e4147e38c29f8c0f8ba52843f7bf2d6";
    @FunctionalInterface public interface Delta { void change(int x,int y,int z,String before,String after); }
    private record Grid(List<String> states,byte[] data) {}
    private static final class V37 { static final Grid GRID=load(37,SHA37); }
    private static final class V38 { static final Grid GRID=load(38,SHA38); }
    private static final class V29 { static final Grid GRID=load(29,SHA29); }
    private static final class V30 { static final Grid GRID=load(30,SHA30); }
    private static final class V31 { static final Grid GRID=load(31,SHA31); }
    private static final class V32 { static final Grid GRID=load(32,SHA32); }
    private static final class V33 { static final Grid GRID=load(33,SHA33); }
    private static final class V36 { static final Grid GRID=load(36,SHA36); }
    private static final class V35 { static final Grid GRID=load(35,SHA35); }
    private static final class V34 { static final Grid GRID=load(34,SHA34); }
    private static Grid snapshot(int version){
        return switch(version){
            case 29 -> V29.GRID;
            case 30 -> V30.GRID;
            case 31 -> V31.GRID;
            case 32 -> V32.GRID;
            case 33 -> V33.GRID;
            case 34 -> V34.GRID;
            case 35 -> V35.GRID;
            case 36 -> V36.GRID;
            case 37 -> V37.GRID;
            case 38 -> V38.GRID;
            default -> throw new IllegalArgumentException("Versão sem retrato do Nexus: "+version);
        };
    }

    private static Grid load(int version,String digest){
        String headerPrefix="MINEFLUX-V"+version+"\n";
        try(var resource=Objects.requireNonNull(NexusSnapshots.class.getResourceAsStream("/mineflux/maps/nexus-v"+version+".b64"),"Mapa v"+version+" ausente");
            var zip=new GZIPInputStream(Base64.getMimeDecoder().wrap(resource))){
            var bytes=zip.readNBytes(LENGTH+65536);
            if(zip.read()!=-1 || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(digest))
                throw new IOException("Máscara de migração do Nexus v"+version+" inválida.");
            int split=bytes.length-LENGTH;
            String header=new String(bytes,0,split,StandardCharsets.US_ASCII);
            if(!header.startsWith(headerPrefix+AIR+"\n")||!header.endsWith("\n\n"))throw new IOException("Cabeçalho v"+version+" inválido.");
            var states=List.of(header.substring(headerPrefix.length(),header.length()-2).split("\n"));
            return new Grid(states,Arrays.copyOfRange(bytes,split,bytes.length));
        }catch(IOException|NoSuchAlgorithmException e){throw new IllegalStateException("Não foi possível ler o mapa v"+version+".",e);}
    }
    public static void baseline(int version,HubLayout.Sink sink){
        var a=snapshot(version);
        for(int i=0;i<LENGTH;i++){
            int v=Byte.toUnsignedInt(a.data[i]);
            if(v!=0)sink.set(i%SIDE-HALF,i/(SIDE*SIDE),i/SIDE%SIDE-HALF,v==255?AIR:a.states.get(v));
        }
    }
    /** Não toca no mundo; a chamada deve autorizar a troca somente se o estado antigo ainda estiver presente. */
    public static void changes(int version,java.util.function.Consumer<HubLayout.Sink> next,Delta delta){
        var a=snapshot(version);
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
            if(old==255)old=0; // o ar explícito do mapa publicado não é dono de espaços vazios no save atual
            int target=Byte.toUnsignedInt(b[i]);
            if(old!=target)delta.change(i%SIDE-HALF,i/(SIDE*SIDE),i/SIDE%SIDE-HALF,names.get(old),names.get(target));
        }
    }
    private NexusSnapshots(){}
}
