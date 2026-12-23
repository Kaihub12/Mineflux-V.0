import br.com.mineflux.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Oracle independente da 0.48.1. Testa voxels, não colisão ou FPS no cliente. */
public final class JointMineGeometryQA {
  record Pos(int x,int y,int z) implements Comparable<Pos> {
    public int compareTo(Pos p){int n=Integer.compare(x,p.x);if(n==0)n=Integer.compare(y,p.y);return n==0?Integer.compare(z,p.z):n;}
  }
  // Máscaras de revisão limitadas às oito galerias e seus caminhos. Nunca aceitar o corpo do poço.
  static boolean editable(String m,Pos p){
    int x=p.x,y=p.y-64,z=p.z;
    // Friso norte (mudança anteriormente aprovada na 0.36). No baseline atual também
    // é validado na assinatura integral; NUNCA excluir deste comparativo contra 0.48.1.
    if(Math.abs(x)<=8&&Math.abs(z)<=8)return false;
    if(m.equals("IRON"))return (y==0&&((x>=-11&&x<=-2&&z==10)||(x==-11&&z>=8&&z<=9)))
      ||(y>=-6&&y<=0&&x>=-11&&x<=-9&&z>=-6&&z<=7);
    if(m.equals("CRYSTAL"))return (y==0&&((x>=2&&x<=11&&z==10)||(x==11&&z>=6&&z<=9)))
      ||(y>=-8&&y<=0&&x>=3&&x<=11&&z>=-11&&z<=5&&(x>=9||z<=-9));
    // Oráculo independente. Definição manual das duas bocas, da superfície e dos
    // polígonos das seis salas; nunca importar o planejador que estamos validando.
    int ax,az,bx,bz,floor; boolean footprint;
    switch(m){
      case "MAGMA" -> { ax=-13;az=7;bx=-13;bz=-7;floor=-6;
        footprint=between(x,-13,-9)&&Math.abs(z)<=7&&!(x==-11&&Math.abs(z)<=4);}
      case "GLACIAL" -> { ax=-6;az=-12;bx=6;bz=-12;floor=-5;
        footprint=Math.abs(x)<=8&&((x!=0&&z==-9)||z==-10||(Math.abs(x)>=3&&(z==-11||z==-12))||(Math.abs(x)<=1&&z==-11));}
      case "RADIOACTIVE" -> { ax=13;az=6;bx=13;bz=-6;floor=-7;
        footprint=Math.abs(z)<=7&&(between(x,11,13)||(between(x,9,10)&&(Math.abs(z)<=1||Math.abs(z)>=5)));}
      case "ABYSSAL" -> {ax=-4;az=11;bx=-12;bz=-3;floor=-10;
        footprint=between(x,-12,-3)&&between(z,-3,11)&&(x<=-9||z>=9);}
      case "COSMIC" -> {ax=10;az=-3;bx=-10;bz=-3;floor=-9;
        footprint=Math.abs(x)<=10&&between(z,-11,-3)&&(z<=-9||Math.abs(x)>=9)&&!(x==0&&z==-9);}
      case "FLUX" -> {ax=11;az=7;bx=-11;bz=-7;floor=-8;
        int r=Math.max(Math.abs(x),Math.abs(z));footprint=between(r,9,11)&&!(x==0&&Math.abs(z)==9);}
      default -> {return false;}
    }
    // Sinais da v0.48.1 e apoios estruturais das escadas do poço são sempre protegidos.
    if((x==0&&Math.abs(z)==9)||(x==12&&z==3&&y==0))return false;
    if(footprint&&between(y,floor,floor+4))return true;
    if(((x==ax&&z==az)||(x==bx&&z==bz))&&between(y,floor+1,0))return true;
    if(y!=0)return false;
    int side=Integer.signum(ax),turn=az>=9?ax:side*12;
    return (z==10&&between(side*x,2,side*turn)) ||
            (x==turn&&between(z,Math.min(az,10),Math.max(az,10))) ||
            (z==az&&between(x,Math.min(turn,ax),Math.max(turn,ax)));
  }
  static boolean between(int v,int a,int b){return v>=a&&v<=b;}
  static String hash(Map<Pos,String> voxels) throws Exception {
    var md=MessageDigest.getInstance("SHA-256");
    for(var e:voxels.entrySet()){var p=e.getKey();md.update((p.x+"/"+p.y+"/"+p.z+"="+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));}
    return HexFormat.of().formatHex(md.digest());
  }
  public static void main(String[] args)throws Exception{
    if(args.length!=1)throw new IllegalArgumentException("snapshot.txt");
    var lines=new ArrayList<String>();
    final long[] seeds={0,1,13,42,12345,-7,Long.MAX_VALUE,Long.MIN_VALUE};
    for(var m:MineLayout.Mine.values()){
      int ox=m.originX();var protectedRoom=new TreeMap<Pos,String>();
      MineLayout.buildRoom(m,(xx,y,z,s)->{var p=new Pos(xx-ox,y,z);if(!editable(m.name(),p))protectedRoom.put(p,s);});
      lines.add(m.name()+" roomProtected "+protectedRoom.size()+" "+hash(protectedRoom));
      for(long seed:seeds){
        var ore=new TreeMap<Pos,String>();
        MineLayout.fillPit(m,seed,(xx,y,z,s)->{var p=new Pos(xx-ox,y,z);
          if(!MineLayout.isMineable(m,xx,y,z)||ore.put(p,s)!=null)throw new AssertionError("Minerável ilegal ou repetido "+m+" "+p);
        });
        if(ore.size()!=3444)throw new AssertionError("Contagem "+m);
        lines.add(m.name()+" ore "+seed+" "+ore.size()+" "+hash(ore));
      }
    }
    Files.write(Path.of(args[0]),lines,StandardCharsets.UTF_8);
  }
}
