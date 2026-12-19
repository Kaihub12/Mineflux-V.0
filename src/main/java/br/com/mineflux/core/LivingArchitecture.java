package br.com.mineflux.core;

/**
 * Edifícios do Nexus Vivo. Telhas, juntas, pendurais e vidros são blocos estáticos.
 * As alas se apoiam nas estruturas anteriores; nenhuma delas ocupa um serviço.
 * A passarela do santuário recebe uma arcada por baixo, sem outro piso atravessável.
 */
final class LivingArchitecture {
    private LivingArchitecture() {}

    private static final int F = HubLayout.FLOOR;
    private static final String WOOD="stripped_spruce_wood", DARK="dark_oak_planks",
        PALE="smooth_sandstone", CORNICE="cut_sandstone", GOLD="yellow_terracotta",
        ROOF="warped_planks",
        TILE="red_terracotta", LIGHT="ochre_froglight";

    static void build(HubLayout.Sink s) {
        archive(s);
        market(s);
        guild(s);
        passage(s);
        pilgrimage(s);
        pilgrimsShelter(s);
    }

    private static void p(HubLayout.Sink s,int x,int h,int z,String state) {
        s.set(x,F+h,z,state.startsWith("mineflux:")?state:"minecraft:"+state);
    }
    private static void band(HubLayout.Sink s,int x1,int h1,int z1,int x2,int h2,int z2,String b) {
        for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++)for(int h=h1;h<=h2;h++)p(s,x,h,z,b);
    }

    // Duas folhas de um livro abertas sobre as estantes. Uma ala é menor,
    // deixando entrar luz e preservando o eixo de entrada e o céu sobre os três oráculos.
    private static void archive(HubLayout.Sink s) {
        for(int side:new int[]{-1,1}) {
            int end=side<0?-35:-25;
            for(int x=-59;x<=end;x++)for(int u=6;u<=16;u++) {
                int z=8+side*u, h=11+(16-u)/2;
                boolean endRib=x==-59||x==end||x==-46;
                String mat=(endRib||u==6)?CORNICE:u==9||u==10?"magenta_stained_glass":
                    (x+57)%9==0?"purple_stained_glass":"purpur_pillar[axis=x]";
                p(s,x,h,z,mat);
                if(u!=6 && u%2==0) p(s,x,h+1,z,side<0
                    ?"purpur_stairs[facing=south]":"purpur_stairs[facing=north]");
                if(endRib && u!=6)p(s,x,h-1,z,DARK);
                if(u==16)p(s,x,h-1,z,"dark_oak_slab[type=top]");
            }
            // Cornija e mísulas sobre os pilares reais; a luz voltada para baixo revela as cartas.
            for(int x:new int[]{-57,-46,side<0?-38:-34}) {
                int z=8+side*15;
                band(s,x,9,z,x,11,z,WOOD);
                p(s,x,10,z-side,PALE);
                p(s,x,9,z-side,LIGHT);
            }
        }
    }

    // Mercado: seis tendas com lona bicolor e cumeeira na direção de cada balcão;
    // o galerim oeste mantém a carga visível e os três balcões leste não repetem o mesmo perfil.
    private static void market(HubLayout.Sink s) {
        String[][] cloth={{"orange_wool","yellow_wool"},{"green_wool","lime_wool"},{"red_wool","orange_wool"}};
        for(int side:new int[]{-1,1})for(int row=0;row<3;row++) {
            int wall=NexusPlan.MARKET_X+18*side, cz=NexusMarketDock.row(row);
            int low=side<0?12:8, reach=side<0?8:6;
            for(int t=0;t<=reach;t++)for(int d=-3;d<=3;d++) {
                int x=wall-side*t,z=cz+d;
                int y=low+1+Math.min(t,reach-t)/2+(d==0?1:0);
                boolean spar=d==-3||d==3;
                p(s,x,y,z,spar?WOOD:(d==0||d==2?cloth[row][1]:cloth[row][0]));
                if(t==reach && d%2==0)p(s,x,y-1,z,cloth[row][0]);
                if(t==0)p(s,x,y-1,z,DARK);
            }
            // Cantoneiras sobre a antiga marquise; nenhuma coluna nova no passeio dos clientes.
            for(int d:new int[]{-2,2}) {
                band(s,wall,7,cz+d,wall,low+1,cz+d,WOOD);
                for(int t=1;t<=3;t++)p(s,wall-side*t,low-2+t,cz+d,DARK);
            }
        }
        // Cabine do guincho transformada em lanterna facetada, sem esconder o farol superior.
        int cx=60,cz=54;
        for(int a=-3;a<=3;a++)for(int d=-3;d<=3;d++) {
            int r=Math.max(Math.abs(a),Math.abs(d));
            if(Math.abs(a)+Math.abs(d)>5)continue;
            if(r==3) p(s,cx+a,22,cz+d,CORNICE);
            if(r==2) p(s,cx+a,23,cz+d,(a==0||d==0)?LIGHT:"yellow_stained_glass");
            if(r>=2) p(s,cx+a,26-(r-2),cz+d,ROOF);
        }
        for(int a:new int[]{-2,2})for(int d:new int[]{-2,2})
            band(s,cx+a,22,cz+d,cx+a,25,cz+d,WOOD);
    }

    // O grande frontão da Casa das Forjas tem rosácea vazada em duas profundidades.
    // O telhado inclinado sob a ponte rolante mantém a abertura dos equipamentos.
    private static void guild(HubLayout.Sink s) {
        int x0=-72;
        for(int z=-15;z<=13;z++) {
            int a=Math.abs(z+1), top=32-a;
            for(int h=18;h<=top;h++) {
                int r=Math.abs(z+1)+Math.abs(h-24);
                if(r==4) p(s,x0+1,h,z,CORNICE);
                else if(r<4) p(s,x0,h,z,(z==-1||h==24)?GOLD:"orange_stained_glass");
                else p(s,x0,h,z,h==18||h==top||Math.abs(z+1)==9?WOOD:
                       h<22?TILE:"white_terracotta");
            }
            for(int x=x0-3;x<=x0+2;x++)
                p(s,x,top+1,z,a==0?CORNICE:z<-1?"brick_stairs[facing=south]":"brick_stairs[facing=north]");
            if(a<=10) p(s,x0+2,18,z,DARK);
            if(a<=5) p(s,x0+2,17,z,"dark_oak_slab[type=top]");
        }
        // Os pés dos contrafortes já estão no gerador do galpão; os capitéis
        // de pedra sustentam o frontão e o sombreiro lança sombra sobre a face.
        for(int z:new int[]{-15,13})for(int h=13;h<=18;h++) {
            band(s,x0,h,z,x0+1+(h>=17?1:0),h,z,(h==16?CORNICE:WOOD));
        }
    }

    // Cobertura do terminal: três antigos pórticos formam base real para uma
    // pequena cúpula escalonada com óculo. Não ultrapassa o saguão x61..67.
    private static void passage(HubLayout.Sink s) {
        int cx=64;
        for(int x=60;x<=68;x++)for(int z=-5;z<=5;z++) {
            int dx=Math.abs(x-cx),dz=Math.abs(z),r=Math.max(dx,dz);
            if(dx+dz>7||r==0)continue;
            int h=17-r;
            boolean frame=dx==0||dz==0||dx==dz;
            p(s,x,h,z,frame?CORNICE:r<=2?"cyan_stained_glass":ROOF);
            if(r>=4)p(s,x,h-1,z,DARK);
        }
        band(s,64,16,0,64,17,0,"light_blue_stained_glass");
        for(int x:new int[]{61,66})for(int z:new int[]{-4,4})
            band(s,x,11,z,x,13,z,PALE);
        // A meia-lua tem vazio no centro; a forma, não partículas, marca a entrada.
        for(int z=-3;z<=3;z++) {
            int top=17+(3-Math.abs(z));
            p(s,62,top,z,CORNICE);
            if(Math.abs(z)==3)band(s,62,15,z,62,17,z,CORNICE);
        }
    }

    // Abrigo votivo na orla de pedra ao norte do Santuário. Os contrafortes
    // sobem da guarda existente; o piso sob a aba fica aberto até o limite,
    // sem criar degraus de colisão nem concorrer com a árvore ou os altares.
    private static void pilgrimsShelter(HubLayout.Sink s) {
        int rear=-104;
        for(int x=47;x<=59;x++) {
            int local=x-47, bay=local%6, run=Math.min(bay,6-bay);
            int head=7+run;
            if(bay==0) {
                // O remate antigo da guarda também pode ser pisado. Os pilares
                // ficam UM bloco além dela e prendem-se à face abaixo do passeio.
                band(s,x,-3,rear-1,x,8,rear-1,PALE);
                p(s,x,-2,rear,CORNICE);
                p(s,x,5,rear-1,CORNICE);
                p(s,x,7,rear,WOOD);
                p(s,x,7,rear+1,WOOD);
                p(s,x,8,rear+2,WOOD);
                p(s,x,9,rear+3,WOOD);
                p(s,x,10,rear+4,WOOD);
            }
            if(run!=0) {
                p(s,x,head-1,rear,PALE);
                p(s,x,head,rear,CORNICE);
            }
            // Cobertura de duas espessuras: beiral lavrado + placas alaranjadas.
            for(int d=-1;d<=5;d++) {
                int h=12-(Math.max(0,d)/2);
                p(s,x,h,rear+d,(bay==0||d==-1)?CORNICE:
                    d==2?"honeycomb_block":"orange_terracotta");
                if(d==5) p(s,x,h-1,rear+d,"spruce_slab[type=top]");
            }
            if(bay==3) {
                p(s,x,8,rear+2,"chain");
                p(s,x,9,rear+2,"chain");
                p(s,x,10,rear+2,WOOD);
                p(s,x,7,rear+2,"lantern[hanging=true]");
            }
        }
    }

    // Galeria de raízes talhadas sob a travessia praça–Santuário. Cada pedra
    // fica diretamente ligada ao tabuleiro ou a outra pedra do arco.
    private static void pilgrimage(HubLayout.Sink s) {
        var seg=NexusConnections.SEGMENTS.stream()
            .filter(e->e.b().x()==EvolutionSanctuary.X && e.b().z()==EvolutionSanctuary.Z)
            .findFirst().orElseThrow();
        for(int t=31;t<=68;t++)for(int side:new int[]{-1,1}) {
            int x=(int)Math.round(seg.ux()*t-side*seg.uz()*4),
                z=(int)Math.round(seg.uz()*t+side*seg.ux()*4);
            int bay=Math.floorMod(t-31,12), fromPier=Math.min(bay,12-bay);
            int spring=-12+Math.min(8,2*fromPier);
            for(int h=spring;h<=-2;h++) {
                String mat=h==spring||h==-2?CORNICE:fromPier<=1?"mossy_stone_bricks":"tuff_bricks";
                p(s,x,h,z,mat);
                // Em diagonal, liga todas as faces; evita pedras que só se tocam por uma quina.
                int px=(int)Math.round(seg.ux()*(t-1)-side*seg.uz()*4);
                if(t>31 && px!=x)p(s,px,h,z,mat);
            }
            if(fromPier==0) p(s,x,-7,z,"verdant_froglight");
        }

        // Nas duas laterais da estrada leste, mastros nas extremidades e
        // cabos com flecha no meio. Mantém livres o tabuleiro e suas sinalizações.
        for(int side:new int[]{-1,1}) {
            int z=5*side;
            for(int x=36;x<=52;x++) {
                int t=x-36,h=6+(int)Math.round((t-8)*(t-8)/16.0);
                p(s,x,h,z,DARK);
                if(t>0){
                    int prior=6+(int)Math.round((t-9)*(t-9)/16.0);
                    for(int fill=Math.min(h,prior);fill<=Math.max(h,prior);fill++)p(s,x,fill,z,DARK);
                }
                if(t==0||t==16){
                    band(s,x,-3,z,x,h,z,WOOD);
                    p(s,x,-2,4*side,CORNICE);
                    p(s,x,h+1,z,"cut_sandstone_slab");
                }else if(t%4==0) {
                    for(int y=-2;y<h;y++)p(s,x,y,z,"chain");
                    p(s,x,-2,4*side,PALE);
                }
            }
        }
    }
}
