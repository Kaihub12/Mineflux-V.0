import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineWayfinding;
import br.com.mineflux.core.MineWayfinding.Direction;
import br.com.mineflux.core.MineWayfinding.Target;
import br.com.mineflux.core.StrataSample;
import java.util.HashSet;
import java.util.Set;

/** Valida a apresentação a partir da câmara atribuída, não de coordenadas canônicas da mina. */
public final class MineWayfindingTest {
    private static final int CHAMBER=1280,F=MineLayout.FLOOR;
    private static final double CX=CHAMBER+.5, CZ=.5;
    private static int checks;
    private record Cell(int x,int y,int z) {}

    private static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    private static MineWayfinding.Marker mark(boolean extract,int zone,int sample,double x,double y,double z,float yaw){
        return MineWayfinding.resolve(CHAMBER,extract,zone,sample,CX+x,y,CZ+z,yaw);
    }

    private static void objectives(){
        check(MineWayfinding.resolve(Integer.MIN_VALUE,true,-1,0,CX,F+1,CZ,0)==null,"sem origem oficial");
        check(MineWayfinding.resolve(CHAMBER,true,-1,0,CX+MineLayout.SPACING,F+1,CZ,0)==null,"câmara anterior");
        check(mark(false,-1,0,0,F+1,10,0)==null,"rodada normal sem objetivo não tem seta");
        check(mark(false,-1,15,0,F+1,10,0)==null,"amostra completa não insiste");
        var exit=mark(true,3,StrataSample.STARTED,0,F+1,10,180);
        check(exit.target()==Target.EXIT&&exit.next().x()==CX&&exit.next().z()==CZ+12
                &&exit.direction()==Direction.BACK&&exit.blocks()==2,"extração prioritária usa a saída real na câmara privada");
        Direction[] turns={Direction.FRONT,Direction.FRONT_LEFT,Direction.LEFT,Direction.BACK_LEFT,
                Direction.BACK,Direction.BACK_RIGHT,Direction.RIGHT,Direction.FRONT_RIGHT};
        for(int i=0;i<turns.length;i++)
            check(mark(true,-1,0,0,F+1,10,i*45).direction()==turns[i],"giro do jogador "+i);
        var ladder=mark(true,-1,0,2,55,-6,180);
        check(ladder.target()==Target.EXIT_LADDER&&ladder.next().z()==CZ-MineLayout.PIT
                &&ladder.next().x()==CX&&ladder.next().y()==55,"procura escada norte na profundidade atual");
        check(mark(true,-1,0,0,55,MineLayout.PIT,0).direction()==Direction.UP&&
                mark(true,-1,0,0,55,MineLayout.PIT,0).blocks()==10,"coluna sul manda subir a distância certa");
        check(mark(true,-1,0,0,F+1,-10,180).target()==Target.EXIT_RIM,"não aponta pelo meio do poço a partir do norte");
        for(int i=0;i<4;i++){
            var vein=mark(false,i,StrataSample.STARTED,0,63,10,180);
            int vx=(int)(vein.next().x()-CX),vz=(int)(vein.next().z()-CZ);
            check(vein.target()==Target.VEIN&&MineDynamics.zoneAt(vx,vz)==i,"Veia usa só a zona do contrato ativo");
            check(mark(false,i,0,vx,63,vz,180).direction()==Direction.NEAR,"reconhece a zona pelo terreno, não pelo centro exato");
        }
        var low=mark(false,-1,StrataSample.STARTED|0b011,0,60,1,180);
        check(low.target()==Target.SAMPLE&&low.minY()==53&&low.maxY()==56
                &&low.direction()==Direction.DOWN&&low.blocks()==4,"faixa baixa restante");
        var high=mark(false,-1,StrataSample.STARTED|0b110,0,59,1,180);
        check(high.minY()==61&&high.maxY()==64&&high.direction()==Direction.UP&&high.blocks()==2,"faixa alta restante");
        check(mark(false,-1,StrataSample.STARTED,0,60,1,0).direction()==Direction.NEAR,"reconhece a própria faixa de Y");
    }

    private static void rim(){
        for(var mine:MineLayout.Mine.values()){
            Set<Cell> solid=new HashSet<>();
            HubLayout.Sink load=(x,y,z,b)->{
                if(y<F||y>F+2)return;
                var cell=new Cell(x-mine.originX(),y,z);
                if(b.equals("minecraft:air"))solid.remove(cell);else solid.add(cell);
            };
            MineLayout.buildRoom(mine,load);
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
                if(Math.max(Math.abs(x),Math.abs(z))<=MineLayout.PIT)continue;
                double px=x,pz=z;
                boolean reached=false;
                for(int step=0;step<260;step++){
                    int bx=(int)Math.floor(px+.5),bz=(int)Math.floor(pz+.5);
                    check(solid.contains(new Cell(bx,F,bz))&&!solid.contains(new Cell(bx,F+1,bz))
                            &&!solid.contains(new Cell(bx,F+2,bz)),"indicado sobre bloco obstruído ou sem piso em "+mine);
                    if(MineLayout.onExit(mine,mine.originX()+bx,F+1,bz)){reached=true;break;}
                    var m=mark(true,-1,0,px,F+1,pz,180);
                    double dx=m.next().x()-CX-px, dz=m.next().z()-CZ-pz, d=Math.hypot(dx,dz);
                    if(d<1e-7)break;
                    double stride=Math.min(d,.25)/d;
                    px+=stride*dx;pz+=stride*dz;
                }
                check(reached,"orientação não chegou à saída: "+mine+" desde "+x+"/"+z);
            }
        }
    }

    public static void main(String[] args){
        objectives();rim();
        System.out.printf("Orientação: %d verificações, rotas da borda nas oito minas, escadas, Veia e alturas de Amostra.%n",checks);
    }
}
