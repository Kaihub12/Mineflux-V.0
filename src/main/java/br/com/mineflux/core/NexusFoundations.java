package br.com.mineflux.core;

import java.util.LinkedHashSet;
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
        int x=NexusPlan.MARKET_X,z=NexusPlan.MARKET_Z;
        // Escada das marés: três berços de carga escalonados sustentam o galpão ao sul.
        // Nenhuma coluna ou cobertura atravessa a chegada ao norte nem o trajeto com minério.
        var south=new Front(s,x,z+15,0,-1);
        south.retaining(-15,15,-17);south.arcade(-15,3,10,-13,-2);
        south.steppedFoot(-12,2,-23);south.steppedFoot(12,2,-23);
        var east=new Front(s,x+18,z+3,-1,0);
        east.retaining(-9,9,-12);east.arcade(-8,2,8,-10,-3);
        for(int i=-12;i<=12;i+=6){
            line(s,x+i,F-4,z+17,x+i,F-15,z+21,STRUT,0);
            s.set(x+i,F-8,z+16,AMBER);
        }
        // Duas escotilhas no pátio interior, com piso e borda (sem acesso ao vazio).
        inspection(s,x-10,x-8,z+5,z+9);inspection(s,x+8,x+10,z+5,z+9);
    }

    // Mesa das cartas: a fachada leste (visível da chegada) é toda abaixo do piso.
    // Do lado de cima não há contraforte, teto nem anteparo entre quem chega e o curador.
    private static void archives(Sink s){
        int x=NexusPlan.ARCHIVE_X,z=NexusPlan.ARCHIVE_Z;
        var east=new Front(s,x+19,z,-1,0);
        east.retaining(-13,13,-12);east.arcade(-12,3,8,-10,-2);
        east.steppedFoot(-11,2,-23);east.steppedFoot(11,2,-23);
        var west=new Front(s,x-19,z+1,1,0);
        west.retaining(-14,14,-19);west.arcade(-12,3,8,-15,-3);
        // Bandas na base repetem as arestas de uma carta; leitura pelo perfil, sem placa.
        for(int side:new int[]{-1,1})for(int u=-12;u<=12;u++){
            int h=3+Math.abs(u)/4;
            s.set(x+u,F-h,z+side*17,Math.abs(u)%6==0?"amethyst_block":"calcite");
            s.set(x+u,F-h-1,z+side*17,CAP);
        }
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

    // Cais de verdade: estacas apenas sob vãos expostos, nunca por contagem fixa
    // de pontes. Nodes de curva/chegada dentro dos pisos não ganham falsas cabeceiras.
    private record Pier(int x,int z){}
    private static Set<Pier> piers(){
        Set<Pier> result=new LinkedHashSet<>();
        for(var e:NexusConnections.SEGMENTS){
            int first=-1,last=-1;
            for(int a=(int)Math.ceil(e.start());a<=Math.floor(e.end());a++){
                int x=(int)Math.round(e.a().x()+e.ux()*a),z=(int)Math.round(e.a().z()+e.uz()*a);
                boolean free=!NexusConnections.onIsland(x,z,0);
                if(free){if(first<0)first=a;last=a;}
                if(first>=0&&(!free||a==(int)Math.floor(e.end()))){
                    if(last-first>=6){
                        int inset=Math.min(3,(last-first)/3);
                        for(int t:new int[]{first+inset,last-inset}){
                            var p=new Pier((int)Math.round(e.a().x()+e.ux()*t),(int)Math.round(e.a().z()+e.uz()*t));
                            if(result.stream().noneMatch(q->Math.abs(p.x-q.x)<3&&Math.abs(p.z-q.z)<3))result.add(p);
                        }
                    }
                    first=last=-1;
                }
            }
        }
        return result;
    }
    private static void supports(Sink s){
        for(var p:piers()){
            for(int h=-16;h<=-3;h++){
                int r=h>=-7?2:1;
                box(s,p.x-r,F+h,p.z-r,p.x+r,F+h,p.z+r,h==-7?CAP:STRUT);
            }
        }
    }
    static void validate(Map<P,String> w){
        var piers=piers();
        if(piers.isEmpty())throw new IllegalStateException("Nenhum vão livre com apoio no Nexus");
        for(var p:piers())if(!STRUT.equals(w.get(new P(p.x,F-14,p.z))))
            throw new IllegalStateException("Apoio faltando sob a travessia "+p);
        int mx=NexusPlan.MARKET_X,mz=NexusPlan.MARKET_Z;
        int ax=NexusPlan.ARCHIVE_X,az=NexusPlan.ARCHIVE_Z;
        for(int[] p:new int[][]{{-3,-2,29},{-91,-4,20},{mx,-2,mz+16},{ax+20,-2,az},{64,-3,-53},{88,-3,22}})
            if(!w.containsKey(new P(p[0],F+p[1],p[2])))throw new IllegalStateException("Coroamento faltando na fundação "+p[0]+","+p[2]);
        for(int[] p:new int[][]{{12,18},{-12,18},{mx-9,mz+7},{mx+9,mz+7}}){
            if(!"gray_stained_glass".equals(w.get(new P(p[0],F,p[1]))) ||
                !NexusConnections.stand(w,new P(p[0],F+1,p[1])) || w.containsKey(new P(p[0],F-2,p[1])))
                throw new IllegalStateException("Corte visível do tabuleiro inválido em "+p[0]+","+p[1]);
        }
        System.out.println("Fundações: seis frentes estruturais, quatro cortes vedados, "+piers.size()+" apoios em vãos livres.");
    }
    private NexusFoundations(){}
}
