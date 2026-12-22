import br.com.mineflux.core.*;
import static java.lang.Math.*;
import java.util.*;

final class FoundryTest {
    private static void check(boolean valid,String msg){
        if(!valid)throw new AssertionError(msg);
    }
    // Geometria do renderer em blocos locais: origens em (.5, FLOOR, .5).
    private static final double EPS = 1e-6;
    private record Cell(int x,int y,int z){}
    private record Box(double x,double y,double z,double w,double h,double d,double a,int color){
        double rx(){return (abs(cos(a))*w+abs(sin(a))*h)/2;}
        double ry(){return (abs(sin(a))*w+abs(cos(a))*h)/2;}
        double r(double ax,double ay){
            return (abs(ax*cos(a)+ay*sin(a))*w+abs(ay*cos(a)-ax*sin(a))*h)/2;
        }
        // Eixos separadores de dois prismas que podem girar no plano XY.
        boolean touches(Box b,double margin){
            if(abs(z-b.z)>(d+b.d)/2+margin || abs(x-b.x)>rx()+b.rx()+margin ||
                    abs(y-b.y)>ry()+b.ry()+margin)return false;
            for(double angle:new double[]{a,b.a}){
                double c=cos(angle),s=sin(angle), dx=b.x-x,dy=b.y-y;
                if(abs(dx*c+dy*s)>r(c,s)+b.r(c,s)+margin ||
                        abs(-dx*s+dy*c)>r(-s,c)+b.r(-s,c)+margin)return false;
            }
            return true;
        }
    }
    private static List<Box> scene(boolean hub,double tick,double fill){
        var result=new ArrayList<Box>();
        Foundry.Boxes out=(x,y,z,w,h,d,a,c)->result.add(new Box(x,y,z,w,h,d,a,c));
        if(hub)Foundry.hub(out,tick);else Foundry.iron(out,tick,fill);
        return result;
    }
    private static Set<Cell> geometry(boolean hub){
        var solids=new HashSet<Cell>();
        HubLayout.Sink capture=(x,y,z,id)->{
            // Capture apenas o que fica perto das duas estruturas; bloco sobrescrito vale por último.
            if(y<64 || y>77 || (hub ? x<30||x>56||z<30||z>40 : abs(x)>8||z< -21||z> -13))return;
            var cell=new Cell(x,y-64,z);
            if("minecraft:air".equals(id))solids.remove(cell);else solids.add(cell);
        };
        if(hub)HubLayout.build(capture);else MineLayout.buildRoom(MineLayout.Mine.IRON,capture);
        return solids;
    }
    private static boolean attached(Box b,Set<Cell> solids){
        boolean supported=false;
        for(int x=(int)ceil(b.x-b.rx()-.5-EPS);x<=floor(b.x+b.rx()+.5+EPS);x++)
            for(int y=(int)ceil(b.y-b.ry()-1-EPS);y<=floor(b.y+b.ry()+EPS);y++)
                for(int z=(int)ceil(b.z-b.d/2-.5-EPS);z<=floor(b.z+b.d/2+.5+EPS);z++){
                    if(!solids.contains(new Cell(x,y,z)))continue;
                    Box block=new Box(x,y+.5,z,1,1,1,0,0);
                    if(b.touches(block,-EPS))throw new AssertionError("geometria embutida em bloco: "+b+" @ "+x+"/"+y+"/"+z);
                    supported|=b.touches(block,EPS);
                }
        return supported;
    }
    private static void assertConnected(List<Box> mesh,Set<Cell> solids,boolean hub){
        int anchors=0;var visited=new boolean[mesh.size()];var queue=new ArrayDeque<Integer>();
        for(int i=0;i<mesh.size();i++)if(attached(mesh.get(i),solids)){visited[i]=true;queue.add(i);anchors++;}
        check(anchors>=(hub?3:2),"apoios não tocam o mapa gerado");
        while(!queue.isEmpty()){
            var from=mesh.get(queue.removeFirst());
            for(int i=0;i<mesh.size();i++)if(!visited[i]&&from.touches(mesh.get(i),EPS)){
                visited[i]=true;queue.addLast(i);
            }
        }
        for(int i=0;i<mesh.size();i++)if(!visited[i])throw new AssertionError("peça sem ligação à estrutura gerada: "+mesh.get(i));
    }
    private static void bounds(List<Box> mesh,boolean hub){
        check(!mesh.isEmpty() && mesh.size()<160,"cena ausente ou orçamento de desenho excedido");
        double totalArea=0,brightArea=0;
        for(Box b:mesh){
            check(Double.isFinite(b.x+b.y+b.z+b.w+b.h+b.d+b.a)&&b.w>0&&b.h>0&&b.d>0,"volume inválido");
            double x0=hub?NexusTransport.MIN_X:IronFoundry.MIN_X,x1=hub?NexusTransport.MAX_X:IronFoundry.MAX_X;
            double y0=hub?NexusTransport.MIN_Y:IronFoundry.MIN_Y,y1=hub?NexusTransport.MAX_Y:IronFoundry.MAX_Y;
            double z0=hub?NexusTransport.MIN_Z:IronFoundry.MIN_Z,z1=hub?NexusTransport.MAX_Z:IronFoundry.MAX_Z;
            check(b.x-b.rx()>=x0-EPS&&b.x+b.rx()<=x1+EPS&&b.y-b.ry()>=y0-EPS&&b.y+b.ry()<=y1+EPS&&
                    b.z-b.d/2>=z0-EPS&&b.z+b.d/2<=z1+EPS,"caixa de visibilidade corta a máquina");
            if(hub){
                // Guindaste no pórtico do Mercado, jamais atravessando a Praça ou a faixa de pedestres.
                if(!(b.x-b.rx()>=35 && b.x+b.rx()<=51 && b.y-b.ry()>=5.5 && b.y+b.ry()<=9+EPS &&
                        b.z-b.d/2>=33 && b.z+b.d/2<=37))throw new AssertionError("fora do vão da doca: "+b);
            }else{
                // A maquinaria pertence ao nicho da parede norte, além da grade e fora do poço/circulação.
                if(!(abs(b.x)+b.rx()<6 && b.y-b.ry()>2.8 && b.y+b.ry()<=7 &&
                        b.z-b.d/2>=-19.5-EPS && b.z+b.d/2<-17))throw new AssertionError("fora da parede cênica: "+b);
            }
            int r=(b.color>>16)&255,g=(b.color>>8)&255,blue=b.color&255;
            check(!(g>145 && blue>145 && r<g*.65),"ciano emissivo fora da paleta");
            double area=2*(b.w*b.h+b.w*b.d+b.h*b.d); totalArea+=area;
            if(max(r,max(g,blue))>200)brightArea+=area;
        }
        check(brightArea<.08*totalArea,"brilho domina a máquina em vez de indicar a carga");
    }
    private static void machinery(){
        var dock=geometry(true);var cave=geometry(false);
        for(int half=0;half<=960;half++){
            double tick=half/2.;var h=scene(true,tick,0);var i=scene(false,tick,tick/480.);
            bounds(h,true);bounds(i,false);
            assertConnected(h,dock,true); assertConnected(i,cave,false);
        }
        var start=scene(true,0,0);var middle=scene(true,240,0);
        double travel=0;
        check(start.size()==middle.size(),"a talha deve permanecer inteira");
        for(int i=0;i<start.size();i++)travel=max(travel,abs(start.get(i).x-middle.get(i).x));
        check(travel>5&&travel<=12,"carga não percorre a viga de recebimento");
        var a=scene(false,0,0);var next=scene(false,30,0);
        check(a.size()==next.size(),"máquina deve girar sem piscar");
        boolean rises=false,falls=false,turns=false;
        for(int i=0;i<a.size();i++){
            Box from=a.get(i),to=next.get(i);
            if(abs(from.a)+abs(to.a)<EPS && abs(from.y-to.y)>.2){
                rises|=from.y<to.y; falls|=from.y>to.y;
            }
            turns|=abs(from.a-to.a)>.5;
        }
        check(rises&&falls&&turns,"duas prensas opostas e volante precisam se mover");
        int previous=-1;
        for(int step=0;step<=12;step++){
            var meter=scene(false,0,step/12.);
            check(a.size()==meter.size(),"régua muda topologia");
            int lit=0;
            for(int i=0;i<a.size();i++)if(meter.get(i).h>a.get(i).h+EPS&&meter.get(i).color!=a.get(i).color)lit++;
            check(lit==step&&lit>previous,"régua tem que crescer em cor E altura: "+step+" => "+lit);
            previous=lit;
        }
        check(scene(false,0,-1).equals(a) && scene(false,0,2).equals(scene(false,0,1)),"régua fora dos limites");
    }
    public static void main(String[] args){
        if(args.length>0){
            for(int t=0;t<480;t+=4){
                System.out.println("t "+t);
                Foundry.Boxes out=(x,y,z,w,h,d,a,c)->System.out.println(x+" "+y+" "+z+" "+w+" "+h+" "+d+" "+a+" "+c);
                Foundry.hub(out,t);
                Foundry.iron(out,t,t/480.);
            }
            return;
        }
        for(var m:MineLayout.Mine.values()){
            var contact=new MineAdmission.PortalContact();
            check(!contact.duo(m,false),"solo");
            check(contact.duo(m,true)&&contact.duo(m,false),"não entra sozinho ao soltar a tecla");
            check(contact.remind(0)&&!contact.remind(5)&&contact.remind(50),"intervalo da dica");
            check(!contact.duo(null,false)&&!contact.duo(m,false),"cancelamento");
            var center=MineLayout.portalCenter(m);
            for(int dx:new int[]{-1,1})
                check(MineLayout.hubPortal(center[0]+dx,65,center[1])==m,"largura do portal");
            var spawn=m.spawn();
            String[][] blocks=new String[2][3];
            MineLayout.buildRoom(m,(x,y,z,id)->{
                for(int i=0;i<2;i++)if(x==spawn.x()+i*2&&z==spawn.z()&&y>=64&&y<=66)blocks[i][y-64]=id;
            });
            for(var b:blocks)check(b[0]!=null&&!b[0].endsWith(":air")
                    && "minecraft:air".equals(b[1])&&"minecraft:air".equals(b[2]),"entrada "+m);
        }
        machinery();
        System.out.println("Fundição: 480 ticks; encaixe na geometria gerada, circulação, suportes, movimento e níveis da mochila.");
    }
}
