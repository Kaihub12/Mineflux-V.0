package br.com.mineflux.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import static br.com.mineflux.core.NexusCandidate.*;

/** A estação é sustentada pela mesma fenda: desenho arquitetônico, não o gerador da rocha exterior. */
final class NexusFoundations {
    private static final String GRAPHITE="polished_blackstone_bricks", DECK="polished_deepslate",
        STRUT="polished_basalt", CAP="deepslate_tiles", AMBER="ochre_froglight", ROCK="tuff_bricks";
    private static final int G=F-6;

    /** Todas as fachadas usam cunha, batente e viga compartilhados. */
    private record Front(Sink s,int x,int z,int dx,int dz){
        // U fica ao longo da fachada; D positivo entra sob o piso. Vãos do contrário abrem para a Fenda.
        void b(int u,int y,int d,String material){s.set(x+u*dz+d*dx,F+y,z-u*dx+d*dz,material);}
        void fill(int u,int v,int y,int h,int d,int e,String mat){
            for(int j=y;j<=h;j++)for(int i=u;i<=v;i++)for(int k=d;k<=e;k++)b(i,j,k,mat);
        }
        void steppedFoot(int center,int width,int depth){
            for(int h=depth;h<=-2;h++){
                int w=width+(h-depth)/6;
                int d=h> -7?-3:h>-14?-1:1;
                fill(center-w,center+w,h,h,d,4,Math.floorMod(h,7)==0?CAP:STRUT);
            }
        }
        void retaining(int u,int v,int deep) {
            for(int h=deep;h<=-1;h++){
                int d=h>=-4?-2:h>=-9?-1:0;
                fill(u,v,h,h,d,d+3,h>=-4?DECK:(h-deep)%6==0?ROCK:DARK);
            }
        }
        void arcade(int start,int bays,int pitch,int bottom,int ceiling) {
            for(int u=start;u<=start+bays*pitch;u++){
                int k=Math.floorMod(u-start,pitch);
                int r=Math.min(k,pitch-k);
                for(int h=bottom;h<=ceiling;h++){
                    // Largo para cais, estreito para vento de corte. O fundo dá profundidade ao vazio.
                    int opening=ceiling-3-Math.max(0,4-r)*(pitch<9?2:1);
                    String b=h>opening||r<=1? (h==ceiling||r==1?CAP:GRAPHITE):"air";
                    fill(u,u,h,h,-1,b.equals("air")?6:3,b);
                    if(b.equals("air"))b(u,h,7,GRAPHITE);
                }
                fill(u,u,bottom-2,bottom-1,-2,4,STRUT);
                if(k==1)fill(u,u,ceiling-1,ceiling,-2,-2,AMBER);
            }
        }
    }

    static void build(Sink s){
        plaza(s); foundry(s); dryDock(s); archives(s); grove(s); terminal(s);
        supports(s);
    }

    // Praça: duas quilhas escalonadas só abaixo do piso. Cortes deixam a Fenda, não uma segunda fachada, em foco.
    private static void plaza(Sink s){
        var south=new Front(s,-3,28,0,-1);
        south.retaining(-15,15,-13);
        south.arcade(-15,3,10,-12,-2);
        south.steppedFoot(-14,2,-23);south.steppedFoot(15,2,-26);
        var west=new Front(s,-25,-5,1,0);
        west.retaining(-22,13,-15);
        west.arcade(-19,4,7,-15,-3);
        west.steppedFoot(-16,2,-23);west.steppedFoot(9,3,-24);
        // Dois cortes sob vidro de piso mostram as galerias abaixo a partir da altura dos olhos.
        for(int side:new int[]{-1,1}){
            inspection(s,side*11,side*16,17,20);
            for(int x=12;x<=15;x+=3)s.set(side*x,F-5,18,AMBER);
        }
        for(int x=-19;x<=18;x++)for(int z=14;z<=25;z++){
            if(Math.hypot(x,z)>28 || NexusConnections.lane(x,z) || Math.abs(x)<=4
                || Math.abs(x)>=11&&Math.abs(x)<=16&&z>=17&&z<=20)continue;
            if(Math.abs(x)+2*(25-z)==16 || Math.abs(x)+2*(25-z)==24)
                s.set(x,F,z,Math.floorMod(x+z,7)==0?AMBER:DECK);
        }
    }

    // Corte da oficina: galeria de serviço baixa, fenda estrutural sob a entrada e dois níveis no poço dos fornos.
    private static void foundry(Sink s){
        var front=new Front(s,-63,-1,-1,0);
        front.retaining(-22,17,-22);
        front.arcade(-20,4,9,-17,-2);
        front.steppedFoot(-20,3,-29);front.steppedFoot(16,2,-25);
        var south=new Front(s,-91,19,0,-1);
        south.retaining(-22,18,-18);south.arcade(-20,3,12,-15,-4);
        // Vão superior atrás das bancadas, com contrafortes voltados para o corte, não para o eixo da oficina.
        for(int x:new int[]{-101,-93,-85,-77}){
            box(s,x-1,F+1,-22,x+1,F+9,-19,GRAPHITE);
            line(s,x,F+6,-18,x,F+12,-22,STRUT,1);
        }
        for(int z:new int[]{-22,-20}){
            box(s,-105,F+11,z,-74,F+12,z,STRUT);
            box(s,-105,F+16,z,-74,F+17,z,GRAPHITE);
        }
        for(int x=-104;x<=-74;x++){
            s.set(x,F+15,-21,x%5==0?AMBER:DECK);
            s.set(x,F+7,-20,x%4==0?ROCK:DARK);
        }
        // Uma última travessa sobre a boca chega no mesmo caminho da Oficina, sem substituir seu portal largo.
        for(int z:new int[]{-9,8}){
            box(s,-72,F+2,z,-70,F+10,z,GRAPHITE);
            line(s,-71,F+7,z,-71,F+11,z+(z<0?4:-4),STRUT,1);
            s.set(-70,F+4,z,AMBER);
        }
        box(s,-72,F+10,-9,-70,F+12,8,STRUT);
        box(s,-69,F+11,-6,-69,F+11,5,CAP);
        // O nível inferior fica iluminado de lado; é visível inclusive a partir dos ramais de carga.
        for(int x=-108;x<=-72;x++){
            s.set(x,G-1,17,CAP);s.set(x,G,19,STRUT);
            if(Math.floorMod(x+108,11)==0)s.set(x,G+1,19,AMBER);
        }
    }

    // Cais vazado: passeio existente permanece em cima, duas docas secas se leem embaixo do piso.
    private static void dryDock(Sink s){
        var south=new Front(s,4,111,0,-1);
        south.retaining(-21,20,-15);south.arcade(-20,4,10,-14,-2);
        south.steppedFoot(-19,2,-25);south.steppedFoot(17,3,-21);
        var east=new Front(s,22,95,-1,0);
        east.retaining(-14,16,-19);east.arcade(-14,3,10,-16,-3);
        east.steppedFoot(-14,2,-26);
        for(int x=-16;x<=16;x++){
            s.set(x,F-7,114,CAP);
            if(x%8==0)line(s,x,F-7,114,x,F-17,117,STRUT,1);
        }
        inspection(s,5,7,100,105);
        inspection(s,-7,-5,100,105);
        s.set(6,F-5,102,AMBER);s.set(-6,F-5,103,AMBER);
        // Vão de acesso permanece livre. Só o bordo das coberturas recebe o vão de descarga.
        for(int z=85;z<=103;z++){
            s.set(-20,F+6,z,CAP);
            if((z-85)%6==0){
                box(s,-22,F+3,z,-21,F+6,z,STRUT);
                s.set(-21,F+6,z-1,AMBER);
            }
        }
    }

    // A nave não flutua: atrás do vitral há ombreiras cortadas no maciço e capacidade de escorar o teto.
    private static void archives(Sink s){
        var front=new Front(s,-62,-53,0,-1);
        front.retaining(-23,17,-17);
        front.arcade(-22,4,9,-14,-3);
        front.steppedFoot(-18,3,-24);
        var wall=new Front(s,-85,-77,1,0);
        wall.retaining(-19,20,-22);
        wall.arcade(-16,3,11,-19,-4);
        for(int side:new int[]{-1,1}){
            int x=-61+20*side;
            for(int h=2;h<=23;h++){
                int dx=h/6;
                box(s,x-side*dx-1,F+h,-100+dx,x-side*dx+1,F+h,-96+dx,
                    h%5==0?ROCK:GRAPHITE);
            }
            line(s,x+2*side,F+2,-86,x+side,F+17,-96,STRUT,1);
            s.set(x,F+6,-88,AMBER);
        }
        for(int x=-77;x<=-45;x++)s.set(x,F+8,-100,x%5==0?ROCK:DARK);
    }

    // Terraços sobre o corte da Evolução. Degraus de contenção crescem para fora, não invadem o anel dos altares.
    private static void grove(Sink s){
        var front=new Front(s,64,-54,0,-1);
        front.retaining(-24,18,-15);front.arcade(-20,3,12,-14,-3);
        front.steppedFoot(16,3,-22);
        for(int level=0;level<4;level++){
            int z=-56+level*2,h=-2-level*3;
            for(int x=39+level;x<=78+2*level;x++){
                if(x<43&&level<2 || x>72&&level==0)continue;
                box(s,x,F+h-2,z-2,x,F+h,z,CAP);
                s.set(x,F+h,z-1,(x+level)%11==0?AMBER:ROCK);
                s.set(x,F+h,z-2,(x+2*level)%6==0?"rooted_dirt":DECK);
            }
        }
        var back=new Front(s,72,-101,-1,0);
        back.retaining(-8,10,-18);back.steppedFoot(7,2,-24);
    }

    // Do lado de dentro, as oito leituras da 0.20 continuam. As máquinas agora assentam numa plataforma comum.
    private static void terminal(Sink s){
        for(int side:new int[]{-1,1}){
            var bulk=new Front(s,88,21*side,0,-side);
            bulk.retaining(-24,22,-17);
            bulk.arcade(-23,5,9,-16,-3);
            bulk.steppedFoot(-19,2,-25);bulk.steppedFoot(18,3,-27);
            for(int x=67;x<=109;x++){
                s.set(x,F-5,23*side,STRUT);
                s.set(x,F-9,23*side,CAP);
                if((x-67)%12==0)box(s,x,F-12,22*side,x,F-4,22*side,ROCK);
            }
        }
    }

    private static void inspection(Sink s,int x1,int x2,int z1,int z2){
        int a=Math.min(x1,x2),b=Math.max(x1,x2);
        for(int x=a;x<=b;x++)for(int z=z1;z<=z2;z++){
            boolean edge=x==a||x==b||z==z1||z==z2;
            s.set(x,F,z,edge?STRUT:"gray_stained_glass");
            s.set(x,F-5,z,edge?GRAPHITE:CAP);
            if(!edge)box(s,x,F-4,z,x,F-1,z,"air");
        }
    }

    // Cada vão recebe cabeceiras que abraçam o tabuleiro e dois apoios ancorados nas extremidades.
    // Sem pilares soltos no meio do vazio ou novo bloco na altura de caminhada.
    private static void supports(Sink s){
        int index=0;
        for(var e:NexusConnections.SEGMENTS){
            int start=(int)Math.ceil(e.start())+5,end=(int)Math.floor(e.end())-5;
            int span=end-start;
            for(int sign:new int[]{1,-1}){
                int head=sign==1? start :end;
                for(int side:new int[]{-1,1}){
                    for(int i=0;i<=Math.min(12,span/3);i++){
                        int h= -Math.max(2,15-i);
                        int a=head+sign*i;
                        int x=(int)Math.round(e.a().x()+e.ux()*a- e.uz()*side*3.5);
                        int z=(int)Math.round(e.a().z()+e.uz()*a+ e.ux()*side*3.5);
                        box(s,x-1,F+h-1,z-1,x+1,F+h+1,z+1,(i+index)%7==0?ROCK:STRUT);
                        if(i<=2)box(s,x,F+h,z,x,F-2,z,GRAPHITE);
                    }
                }
                int x=(int)Math.round(e.a().x()+e.ux()*head);
                int z=(int)Math.round(e.a().z()+e.uz()*head);
                box(s,x-1,F-15,z-1,x+1,F-12,z+1,STRUT);
            }
            index++;
        }
    }

    static void validate(Map<P,String> w){
        int count=0;
        Set<Long> centers=new HashSet<>();
        for(var e:NexusConnections.SEGMENTS){
            for(int a:new int[]{(int)Math.ceil(e.start())+5,(int)Math.floor(e.end())-5}){
                int x=(int)Math.round(e.a().x()+e.ux()*a),z=(int)Math.round(e.a().z()+e.uz()*a);
                if(!STRUT.equals(w.get(new P(x,F-14,z))))throw new IllegalStateException("Cabeceira sem apoio "+x+","+z);
                centers.add(((long)x<<32)|(z&0xffffffffL));
                count++;
            }
        }
        if(count!=20||centers.size()!=20)throw new IllegalStateException("Apoios compartilhados de forma inválida");
        for(int[] p:new int[][]{{-3,-2,29},{-91,-4,20},{4,-2,112},{-62,-3,-52},{64,-3,-53},{88,-3,22}}){
            if(!w.containsKey(new P(p[0],F+p[1],p[2])))throw new IllegalStateException("Coroamento faltando na fundação "+p[0]+","+p[2]);
        }
        for(int[] p:new int[][]{{12,18},{-12,18},{6,102},{-6,102}}) {
            if(!"gray_stained_glass".equals(w.get(new P(p[0],F,p[1]))) ||
                !NexusConnections.stand(w,new P(p[0],F+1,p[1])) ||
                w.containsKey(new P(p[0],F-2,p[1])))
                throw new IllegalStateException("Corte visível do tabuleiro inválido em "+p[0]+","+p[1]);
        }
        System.out.println("Fundações: seis frentes, quatro cortes de piso vedados e as vinte cabeceiras das dez pontes.");
    }

    private NexusFoundations(){}
}
