import br.com.mineflux.core.*;
import java.util.HashSet;

/** Contrato da semente e dos pequenos acentos, inclusive todas as células tocadas na volta. */
public final class LivingNexusMotionTest {
    private static void check(boolean ok,String msg){if(!ok) throw new AssertionError(msg);}
    private record Cell(int x,int y,int z){}
    // Marcha de voxels. Trata até folhas, grades e vidro como opacos.
    private static boolean sight(HashSet<Cell> solid,double x,double y,double z,NexusMotion.Pose to){
        int ix=(int)Math.floor(x),iy=(int)Math.floor(y),iz=(int)Math.floor(z);
        int ex=(int)Math.floor(to.x()),ey=(int)Math.floor(to.y()),ez=(int)Math.floor(to.z());
        double dx=to.x()-x,dy=to.y()-y,dz=to.z()-z;
        int sx=(int)Math.signum(dx),sy=(int)Math.signum(dy),sz=(int)Math.signum(dz);
        double tx=sx==0?Double.POSITIVE_INFINITY:((sx>0?ix+1:ix)-x)/dx;
        double ty=sy==0?Double.POSITIVE_INFINITY:((sy>0?iy+1:iy)-y)/dy;
        double tz=sz==0?Double.POSITIVE_INFINITY:((sz>0?iz+1:iz)-z)/dz;
        while(!solid.contains(new Cell(ix,iy,iz))){
            if(ix==ex && iy==ey && iz==ez) return true;
            if(tx<=ty && tx<=tz) { ix+=sx; tx+=1/Math.abs(dx); }
            else if(ty<=tz) { iy+=sy; ty+=1/Math.abs(dy); }
            else { iz+=sz; tz+=1/Math.abs(dz); }
        }
        return false;
    }
    public static void main(String[] argv){
        var t=NexusMotion.AMBER_SEED;
        check(t.count()==1 && NexusMotion.TRACKS.stream().filter(q->q.name().equals(t.name())).count()==1,"Uma semente");
        check(t.material().equals("ochre_froglight"),"Semente âmbar");
        NexusMotion.validate();
        var spawn=HubLayout.SPAWN;
        double distance=Math.pow(t.x()-spawn.x(),2)+Math.pow(t.y()-spawn.y(),2)+Math.pow(t.z()-spawn.z(),2);
        check(NexusMotion.visible(t,distance,false,true),"Semente fora de alcance no spawn");
        check(!NexusMotion.visible(t,0,true,false),"Mínimo deve descartar a semente");
        check(NexusMotion.visible(t,68*68,true,true)&&!NexusMotion.visible(t,68*68,false,true),"Histerese");
        check(!NexusMotion.visible(t,72*72+1,true,true),"Display fora de alcance");
        var cells=new HashSet<Cell>();
        var orig=NexusMotion.pose(t,0,0);
        var end=NexusMotion.pose(t,0,360);
        check(Math.abs(orig.x()-end.x())+Math.abs(orig.y()-end.y())+Math.abs(orig.z()-end.z())<1.e-7,"Fechamento da volta");
        for(int step=0;step<360*4;step++){
            var p=NexusMotion.pose(t,0,step*.25);
            check(Math.abs(p.y()-t.y())<=.45 && Math.abs(Math.hypot(p.x()-t.x(),p.z()-t.z())-t.radius())<1.e-7,
                  "Fora da janela de ar");
            // Margem cobre o deslocamento máximo (<0.023 bloco) até a amostra seguinte.
            double half=t.size()/2+.024;
            for(int x=(int)Math.floor(p.x()-half);x<=(int)Math.floor(p.x()+half);x++)
                for(int y=(int)Math.floor(p.y()-half);y<=(int)Math.floor(p.y()+half);y++)
                    for(int z=(int)Math.floor(p.z()-half);z<=(int)Math.floor(p.z()+half);z++)cells.add(new Cell(x,y,z));
        }
        var hit=new HashSet<Cell>();
        var solid=new HashSet<Cell>();
        HubLayout.build((x,y,z,b)->{
            if(x>=-1 && x<=40 && z>=-24 && z<=36 && y>=64 && y<=79) {
                var c=new Cell(x,y,z);
                if(b.equals("minecraft:air")) solid.remove(c); else solid.add(c);
            }
            if(Math.abs(x+.5-t.x())>7 || Math.abs(z+.5-t.z())>7 || Math.abs(y+.5-t.y())>2) return;
            var c=new Cell(x,y,z);
            if(cells.contains(c)){if(b.equals("minecraft:air"))hit.remove(c);else hit.add(c);}
        });
        check(hit.isEmpty(),"A semente cruza o cenário: "+hit);
        int visible=0;
        for(int tick=0;tick<360;tick+=3) if(sight(solid,spawn.x()+.5,spawn.y()+1.62,spawn.z()+.5,NexusMotion.pose(t,0,tick))) visible++;
        check(visible>=30,"Órbita ocultada na chegada: "+visible+"/120 centros sem oclusão");
        for(int intensity=0;intensity<=3;intensity++){
            int count=0;
            for(int i=0;i<240;i++){
                check(NexusWorkbeat.glow(i,intensity,225)==null,"Vaga-lume distante");
                var glow=NexusWorkbeat.glow(i,intensity,25);
                if(glow!=null) { check(i<144 && glow.y()>65 && glow.y()<68,"Pausa/altura dos vaga-lumes"); count++; }
            }
            int[] expected={0,6,12,18};
            check(count==expected[intensity],"Orçamento de vaga-lumes");
        }
        var approach=new NexusWorkbeat.Approach();
        check(!approach.update(0,101)&& !approach.update(4,100)&&!approach.update(20,90),"Chegada prematura");
        check(approach.update(24,100)&&!approach.update(4000,100),"Repetição sem sair");
        check(!approach.update(4004,325)&&!approach.update(4008,50)&&approach.update(4028,50),"Segunda visita");
        approach.update(4032,325);approach.update(4036,50);check(!approach.update(4060,50),"Intervalo mínimo");
        var device=new NexusWorkbeat.DeviceEdges();
        check(device.update(0)==-1&&device.update(4)==2&&device.update(4)==-1,"Repetição na pose");
        check(device.update(7)==0&&device.update(7)==-1,"Dois equipamentos, um acento");
        check(device.update(0)==-1&&device.update(2)==1,"Rearmou a partir do repouso");
        for(var role:HubLayout.Role.values()){
            int still=0, work=0;
            for(int i=0;i<1200;i++){
                float v=NexusWorkbeat.gesture(i,role);
                check(Float.isFinite(v)&&v>=0 && v<=1,"Gesto inválido");
                if(v==0)still++; else work++;
            }
            check(still>900 && work>100,"Gesto sem repouso/trabalho para "+role);
        }
        System.out.println("Semente: 1440 poses, "+cells.size()+" células da órbita vazias; "+visible+"/120 raios desde o spawn; distância, mínimo, histerese, seis ofícios, aproximação e estações OK.");
    }
}
