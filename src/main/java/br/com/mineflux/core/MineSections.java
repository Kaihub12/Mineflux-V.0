package br.com.mineflux.core;

/** Oito cortes diferentes dentro da mesma caixa protegida. Não é parte do volume minerável. */
final class MineSections {
    private static final int EDGE=MineLayout.SCENIC_ROOM-1;
    private static final int TOP=MineLayout.SCENIC_CEIL-MineLayout.FLOOR-1;
    private static final String STONE="deepslate", STEEL="polished_deepslate", LIGHT="sea_lantern";
    private static final String HOT="shroomlight", QUARTZ="smooth_quartz", CALCITE="calcite";
    private static final String ICE="packed_ice", VIOLET="amethyst_block", LENS="purple_stained_glass";

    private MineSections(){}

    static void build(MineLayout.Mine mine,HubLayout.Sink sink){
        var r=new Room(mine.originX(),sink);
        switch(mine){
            case IRON -> benches(r);
            case CRYSTAL -> geode(r);
            case MAGMA -> throat(r);
            case GLACIAL -> glacier(r);
            case RADIOACTIVE -> casemate(r);
            case ABYSSAL -> ruin(r);
            case COSMIC -> observatory(r);
            case FLUX -> fault(r);
        }
        r.arrival(MineTheme.of(mine));
    }

    private static final class Room {
        private final int ox;
        private final HubLayout.Sink sink;
        Room(int ox,HubLayout.Sink sink){this.ox=ox;this.sink=sink;}
        void set(int x,int h,int z,String material){
            if(Math.max(Math.abs(x),Math.abs(z))>EDGE||h<3||h>TOP)
                throw new IllegalArgumentException("cenografia de mina fora do slot protegido");
            sink.set(ox+x,MineLayout.FLOOR+h,z,"minecraft:"+material);
        }
        void box(int x0,int h0,int z0,int x1,int h1,int z1,String b){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int h=h0;h<=h1;h++)set(x,h,z,b);
        }
        void arrival(MineTheme t) {
            // As faixas dobram para os corredores; nunca apontam diretamente para o poço.
            for(int side:new int[]{-1,1})for(int a=1;a<=13;a++){
                int z=a<5?10:9;
                sink.set(ox+side*a,MineLayout.FLOOR,z,a==6||a==11?t.light:t.trim);
            }
            for(int side:new int[]{-1,1})for(int z:new int[]{-10,-5,0,5})
                sink.set(ox+side*12,MineLayout.FLOOR,z,t.light);
            sink.set(ox+12,MineLayout.FLOOR,3,t.light);
            sink.set(ox+14,MineLayout.FLOOR+4,3,t.light);
        }
    }

    private static void benches(Room r){
        // Corte de pedreira aberto para cima: os bancos recuam em cinco degraus,
        // da rocha visível junto à guarda ao coroamento. Leste e oeste não são espelhos.
        for(int side:new int[]{-1,1})for(int z=-19;z<=15;z++)for(int h=4;h<=34;h++){
            int level=(h-4)/6;
            int edge=13+level+(side>0?1:0)+(Math.floorMod(z+7,14)>10?1:0);
            if(edge>19)continue;
            r.set(side*edge,h,z,(h-3)%6==0?"iron_block":level%2==0?"tuff":STONE);
            if(z%7==0&&h%6==1&&edge<19) r.set(side*(edge+1),h,z,"raw_iron_block");
        }
        // Um pórtico de içamento atravessa os bancos: o guincho âmbar é o ponto focal.
        for(int x:new int[]{-13,13}){
            r.box(x-1,4,-10,x+1,20,-8,STEEL);
            for(int h:new int[]{6,11,16}) r.set(x,h,-7,HOT);
            r.box(x-2,18,-10,x+2,20,-7,"iron_block");
        }
        for(int x=-14;x<=14;x++){
            r.set(x,19,-8,"yellow_terracotta");
            r.set(x,22,-9,STEEL);
            r.set(x,20+Math.floorMod(x,4)/2,-8,"iron_block");
        }
        r.box(-3,17,-10,3,21,-7,STEEL);
        r.box(-2,17,-7,2,17,-7,"yellow_concrete");
        r.box(0,11,-8,0,16,-8,"chain");
        r.box(-2,9,-9,2,10,-7,"iron_block");
        r.set(0,9,-6,HOT);
    }

    private static void geode(Room r){
        // A sala está dentro da geoda; o perfil é cupular, não há tampo horizontal
        // no antigo teto. As costelas de calcita acompanham a própria curvatura.
        for(int x=-19;x<=19;x++)for(int z=-17;z<=17;z++){
            double d=x*x/380.0+(z+2)*(z+2)/430.0;
            if(d>1.0)continue;
            int h=10+(int)Math.round(25*Math.sqrt(1-d));
            String stone=(x+z)%7==0?CALCITE:d>.72?VIOLET:"smooth_basalt";
            r.set(x,h,z,stone);
            r.set(x,h+1,z,CALCITE);
            if(z%9==0&&x%5==0)r.set(x,h-1,z,LIGHT);
        }
        for(int x=-19;x<=19;x++)for(int h=4;h<=31;h++){
            int facet=Math.abs(x)*2+Math.abs(17-h)*3;
            int z=-19+Math.min(4,Math.max(0,(facet-21)/10));
            if(Math.abs(x)<=5&&h<=24)continue;
            r.set(x,h,z,facet%9<2?CALCITE:facet<49?VIOLET:"smooth_basalt");
        }
        // Só um prisma protagonista, facetado em torno de uma face iluminada.
        for(int h=8;h<=33;h++){
            int w=Math.min(6,Math.min(1+(h-8)/2,1+(33-h)/4)), x0=(h-12)/8;
            for(int x=-w;x<=w;x++)for(int z=-w;z<=w;z++){
                if(Math.abs(x)+Math.abs(z)>w+Math.max(0,w-2))continue;
                r.set(x+x0,h,z-10,z==w?(x==0&&h%4==0?LIGHT:LENS):VIOLET);
            }
        }
    }

    private static void throat(Room r){
        // Garganta vertical: duas paredes oblíquas, degraus profundos e a mesma
        // largura na zona jogável. A fenda afunila no alto, não no patamar.
        for(int z=-18;z<=12;z++)for(int h=4;h<=36;h++){
            int w=17-Math.max(0,h-12)/4-Math.max(0,-z-4)/8;
            int drift=(h-13)/9+Math.max(0,-z-7)/5;
            for(int side:new int[]{-1,1}){
                int x=side*w+drift;
                String b=h%9==0?"polished_blackstone":h%9==1?"red_nether_bricks":"basalt";
                r.set(x,h,z,b);
                if(Math.abs(x+side)<=19 && (z+2*h)%6==0)r.set(x+side,h,z,"gilded_blackstone");
            }
        }
        // Fenda recuada em sólidos e vidro. Não há lava, fogo ou bloco danoso.
        for(int h=5;h<=34;h++){
            int mid=(h-17)/4, w=h<13?5:h<25?3:2;
            for(int x=mid-w-2;x<=mid+w+2;x++){
                int d=Math.abs(x-mid);
                if(d<=w){
                    r.set(x,h,-19,d<=1||h<11?HOT:"red_nether_bricks");
                    r.set(x,h,-18,d<=1?"orange_stained_glass":"red_stained_glass");
                }else{
                    r.box(x,h,-18,x,h,-15,"polished_blackstone_bricks");
                    if(h%8==1)r.set(x,h,-14,"gilded_blackstone");
                }
            }
        }
    }

    private static void glacier(Room r){
        // Massas de gelo em planos oblíquos diferentes, com uma quebra comum.
        // O fundo da cicatriz é rocha escura, não uma terceira parede de gelo plana.
        for(int x=-19;x<=19;x++)for(int h=4;h<=35;h++){
            int seam=8-h/2+Math.floorMod(h,8)/2;
            int w=2+h/11;
            int d=Math.abs(x-seam);
            if(d<=w)continue;
            int z=-16+Math.min(x<seam?5:3,(d-w)/4)-Math.floorMod(x+h/4,3);
            for(int k=-19;k<=z;k++)
                r.set(x,h,k,k<z||Math.floorMod(h+x/2,7)<4?ICE:h>29?"snow_block":"blue_ice");
            if(d==w+1&&h%10==6)r.set(x,h,z+1,LIGHT);
        }
        for(int z=-11;z<=15;z++)for(int h=9;h<=34;h++){
            int x=19-Math.floorMod(z+h/5,6);
            r.set(x,h,z,h%7<2?"blue_ice":ICE);
        }
        // O abrigo no rasgo serve de escala humana. Vidraça inteira abaixo do teto.
        r.box(-13,8,-14,0,9,-10,STEEL);
        r.box(-12,10,-14,-1,15,-11,QUARTZ);
        r.box(-14,15,-14,1,16,-10,STEEL);
        for(int x=-12;x<=-1;x++){
            r.set(x,10,-10,"orange_terracotta");
            for(int h=11;h<=14;h++)r.set(x,h,-10,x%4==0?STEEL:"yellow_stained_glass");
            if(x%4!=0)r.box(x,12,-11,x,13,-11,HOT);
        }
        for(int x:new int[]{-12,-6,0})r.box(x,4,-13,x,7,-12,STEEL);
    }

    private static void casemate(Room r){
        // Seção de bunker baixa e pentagonal. Três lajes espessas deixam ler paredes
        // projetadas em vez dos quatro lados da caixa exterior.
        for(int x=-18;x<=18;x++)for(int z=-18;z<=12;z++){
            int h=27-Math.max(0,Math.abs(x)-9)*2+((z+18)/7)%2;
            if(h<8)continue;
            String skin=z%8==0?STEEL:"gray_concrete";
            r.box(x,h,z,x,h+1,z,skin);
            if(z%8==0&&x%6==0)r.set(x,h-1,z,"ochre_froglight");
        }
        for(int side:new int[]{-1,1})for(int z=-18;z<=12;z++){
            int x=side*(16+(z+18)/12);
            for(int h=4;h<=15;h++)
                r.set(x,h,z,h%5==4?"polished_andesite":"gray_concrete");
        }
        // Única janela da contenção gasta: aço escuro com o interior esverdeado.
        for(int h=4;h<=25;h++)for(int x=-8;x<=8;x++){
            int w=h<9||h>20?6:8;
            if(Math.abs(x)>w)continue;
            boolean frame=Math.abs(x)>=w-1||h<8||h>20;
            r.set(x,h,-15,frame?STEEL:(x%5==0?"iron_block":"lime_stained_glass"));
            if(!frame)r.set(x,h,-16,(h+x)%5==0?"ochre_froglight":"lime_terracotta");
        }
    }

    private static void ruin(Room r){
        // Duas faces absorveram partes da obra antiga. O volume central acima de
        // 14 permanece negativo, sem ponte ou laje atravessando por inteiro.
        for(int z=-18;z<=16;z++)for(int h=5;h<=36;h++){
            int x=-17+Math.floorMod(z+2*h/3,7);
            r.set(x,h,z,h%10==2?"cobbled_deepslate":STONE);
            if(z<0){
                int e=14+Math.floorMod(z*h,5);
                r.set(e,h,z,h%11==6?"crying_obsidian":STONE);
            }
        }
        for(int side:new int[]{-1,1}) {
            int h0=side<0?9:6;
            for(int h=h0;h<=26;h++){
                int x=side*(13-Math.max(0,h-15)/2);
                r.box(x-2,h,-13,x+2,h,-10,h%6==0?STEEL:"deepslate_bricks");
                if(h%7==3)r.set(x,h,-9,LIGHT);
            }
        }
        // O arco quebrado para na metade: a lacuna é o marco, realçada por dois lintéis.
        r.box(-12,24,-12,-5,26,-10,"deepslate_bricks");
        r.box(-6,23,-12,-4,24,-11,"cracked_deepslate_bricks");
        r.box(6,22,-12,11,25,-10,STEEL);
        r.set(-5,23,-10,LIGHT);
        r.set(6,22,-10,LIGHT);
    }

    private static void observatory(Room r){
        // Abóbada vazada e falso céu dentro da casca selada. As ombreiras são nervuras,
        // não oito paredes; a abertura da cúpula termina na lente vista do spawn.
        for(int x=-19;x<=19;x++)for(int z=-18;z<=18;z++){
            double d=x*x/390.0+(z+1)*(z+1)/420.0;
            if(d>1)continue;
            int h=20+(int)Math.round(15*Math.sqrt(1-d));
            if(Math.abs(x)<8&&z<-2) continue; // Interrupção estrutural, não sai da casca.
            boolean rib=(x==0||x%7==0)&&z%3!=0||z%9==0;
            boolean star=NexusStrata.speckle(x,h,z)<4;
            r.set(x,h,z,rib?"purpur_pillar":star?"pearlescent_froglight":"black_concrete");
        }
        for(int h=8;h<=26;h++)for(int x=-9;x<=9;x++){
            int d=x*x+(h-17)*(h-17);
            if(d>86)continue;
            int z=-13+Math.floorDiv(h-17,5);
            if(d>=50){
                r.box(x,h,z-2,x,h,z,"purpur_block");
                if(d>=73&&NexusStrata.speckle(x,h,z)<22)r.set(x,h,z+1,"pearlescent_froglight");
            }else{
                r.set(x,h,z-2,d<4?"pearlescent_froglight":VIOLET);
                r.set(x,h,z,LENS);
            }
        }
        for(int side:new int[]{-1,1})r.box(side*12-1,4,-16,side*12+1,22,-13,"purpur_pillar");
    }

    private static void fault(Room r){
        // As linhas da mesma geologia do Nexus continuam pelos cortes da mina.
        // O nível das camadas muda entre as duas metades, denunciando a falha.
        for(int x=-19;x<=19;x++)for(int h=4;h<=36;h++){
            int seam=(h-16)/2+(int)Math.round(Math.sin(h*.34)*2);
            int w=2+(h/9);
            int d=Math.abs(x-seam);
            if(d<=w)continue;
            int z=-18+(d-w)/5;
            double strata=NexusStrata.layer(x,h+(x<seam?-4:3),z);
            int band=Math.floorMod((int)Math.floor(strata),10);
            r.set(x,h,z,d==w+1?"obsidian":band<=2?"tuff":band<=4?"cobbled_deepslate":STONE);
            if(d<=w+2)r.set(x,h,z+1,band<=2?"crying_obsidian":STONE);
        }
        // Miolo visível, recuado atrás da linha irregular. O violeta é a ligação
        // com a fissura do Nexus; só alguns pontos são luz ativa.
        for(int h=5;h<=34;h++){
            int seam=(h-16)/2+(int)Math.round(Math.sin(h*.34)*2);
            int w=2+h/9;
            for(int x=seam-w;x<=seam+w;x++){
                int d=Math.abs(x-seam);
                r.set(x,h,-19,d<=1&&h%5<2?LIGHT:d<=1?VIOLET:"crying_obsidian");
                if(d<w)r.set(x,h,-18,d<=1?LENS:"magenta_stained_glass");
            }
        }
        // Estalos de rocha nos flancos, não um segundo reator ou outro pórtico.
        for(int side:new int[]{-1,1})for(int z=-14;z<=13;z++)for(int h=7;h<=32;h++){
            int x=side*(18-Math.floorMod((z+h/3)*side,6));
            if(h<18&&Math.floorMod(z*h,7)<2)continue;
            double layer=NexusStrata.layer(x,h,z);
            r.set(x,h,z,Math.floorMod((int)Math.floor(layer),13)<2?"crying_obsidian":STONE);
        }
    }
}
