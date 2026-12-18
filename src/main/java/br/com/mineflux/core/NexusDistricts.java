package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Quatro construções operacionais do Nexus. Os corredores, estações e âncoras são os mesmos do save. */
final class NexusDistricts {
    private static final String FRAME="polished_blackstone_bricks", RIB="polished_basalt",
        IRON="smooth_basalt", WOOD="dark_oak_planks", AMBER="ochre_froglight", PALE="calcite",
        BRASS="yellow_terracotta", AXLE="chain", AMETHYST="amethyst_block",
        BARK="dark_oak_wood", HEARTWOOD="stripped_dark_oak_wood";
    private NexusDistricts(){}

    /** Oficina em três tempos: entrada de minérios, prensa, parede de peças acabadas. */
    static void workshop(Sink s){
        box(s,-105,F+1,-16,-71,F+1,13,TILE);
        for(int x=-104;x<=-64;x++)for(int z=-4;z<=4;z++)
            s.set(x,F+1,z,Math.abs(z)==4?RIB:Math.abs(z)==3?FRAME:STONE);
        // Vitrine de saída a oeste; seis ferramentas continuam acessíveis por esta parede.
        box(s,-105,F+2,-15,-105,F+11,13,FRAME);
        for(var gear:HubLayout.gearDisplays()){
            box(s,gear.x()-1,F+2,gear.z(),gear.x()-1,F+7,gear.z(),STONE);
            s.set(gear.x()-1,F+3,gear.z(),IRON); s.set(gear.x(),F+1,gear.z(),LIGHT);
        }
        // Cobertura de galpão escalonada: luz norte alta, três pórticos que realmente a sustentam.
        for(int x=-105;x<=-72;x++){
            for(int z=-16;z<=13;z++){
                // Abre a cobertura sobre o fosso da ponte rolante, sem retirar a proteção dos fornos.
                if(x>=-99&&x<=-76&&z>=0&&z<=10)continue;
                int h=14+(z+16)/6+(z>=-4&&z<=2?3:0);
                s.set(x,F+h,z,z>=-4&&z<=2?"light_gray_stained_glass":TILE);
                if(z==-4||z==3)box(s,x,F+h-2,z,x,F+h,z,RIB);
            }
            s.set(x,F+12,-16,FRAME);s.set(x,F+12,13,FRAME);
        }
        for(int x:new int[]{-104,-88,-72}){
            for(int z:new int[]{-16,13})box(s,x,F+2,z,x+1,F+14,z,FRAME);
            for(int z=-15;z<=12;z++){
                int h=14+(z+16)/6;
                s.set(x,F+h-1,z,RIB);
                if(Math.floorMod(z+15,6)==0)s.set(x,F+h-2,z,AMBER);
            }
        }
        // Dois fornos ligados a uma caixa de transmissão: torres com tiragem e brasa recuada.
        for(int x:new int[]{-98,-78}){
            box(s,x-3,F+2,-15,x+3,F+10,-10,FRAME);
            box(s,x-2,F+4,-10,x+2,F+7,-10,"magma_block");
            box(s,x-2,F+4,-9,x+2,F+7,-9,"orange_stained_glass");
            for(int y=11;y<=27+(x==-98?3:0);y++)for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)
                if(Math.max(Math.abs(i),Math.abs(j))==2) s.set(x+i,F+y,-13+j,y%7==0?IRON:DARK);
        }
        box(s,-90,F+2,-16,-86,F+20,-15,FRAME);
        box(s,-79,F+2,-16,-77,F+17,-15,FRAME);
        // Linha de peças sobre roletes ao sul, sem bloquear o corredor de acesso às vitrines.
        for(int x=-99;x<=-79;x++){
            s.set(x,F+3,7,RIB);s.set(x,F+3,9,RIB);
            s.set(x,F+3,8,x%2==0?"polished_andesite":"gray_concrete");
            if(Math.floorMod(x+99,5)==0)box(s,x,F+2,7,x,F+2,9,FRAME);
        }
        box(s,-98,F+4,8,-96,F+4,8,"raw_iron_block");
        for(int x:new int[]{-86,-81})box(s,x,F+2,5,x,F+15,6,FRAME);
        box(s,-86,F+15,4,-81,F+16,7,RIB);box(s,-84,F+13,5,-83,F+14,6,IRON);
        box(s,-84,F+2,4,-83,F+5,6,IRON); // Trilha do pistão existente continua entre base e cabeçote.
        for(int x:new int[]{-96,-80}){
            box(s,x-1,F+2,2,x+1,F+2,3,FRAME);s.set(x,F+3,2,"smithing_table");
        }
        workshopGantry(s);
    }

    /** Pórtico de montagem elevado, com caminho de carga entre as duas chaminés. */
    private static void workshopGantry(Sink s){
        // Quatro pés fora dos corredores, com contrafortes que encontram os trilhos acima do telhado.
        for(int x:new int[]{-105,-72})for(int z:new int[]{-16,13}){
            box(s,x-1,F+2,z-1,x+1,F+5,z+1,FRAME);
            int inward=z<0?1:-1;
            line(s,x,F+5,z,x,F+37,z+4*inward,FRAME,1);
            line(s,x+(x<-90?8:-8),F+16,z+inward,x,F+31,z+4*inward,IRON,1);
            box(s,x-2,F+35,z+4*inward-2,x+2,F+38,z+4*inward+2,RIB);
        }
        for(int z:new int[]{-12,9}){
            box(s,-107,F+35,z-1,-70,F+37,z+1,DARK);
            for(int x=-105;x<=-72;x+=5){
                boolean rise=Math.floorMod(x+105,10)==0;
                line(s,x,F+(rise?37:40),z,Math.min(-71,x+5),F+(rise?40:37),z,BRASS,0);
            }
            box(s,-106,F+40,z,-71,F+41,z,FRAME);
            for(int x:new int[]{-105,-88,-72})s.set(x,F+41,z+1,AMBER);
        }
        for(int x:new int[]{-104,-88,-73}){
            box(s,x-1,F+38,-12,x+1,F+40,9,FRAME);
            line(s,x,F+35,-10,x,F+39,-4,IRON,0);
            line(s,x,F+39,1,x,F+35,8,IRON,0);
        }
        // Berço cenográfico unido à ponte e suspenso sobre a linha de montagem; não é uma estação.
        box(s,-92,F+36,3,-84,F+38,7,IRON);
        for(int x:new int[]{-92,-84})for(int z:new int[]{3,7}){
            box(s,x,F+19,z,x,F+35,z,AXLE);
            box(s,x,F+19,z,x,F+23,z,FRAME);
            s.set(x,F+20,z,BRASS);
        }
        box(s,-92,F+19,3,-84,F+19,7,FRAME);
        box(s,-90,F+20,4,-86,F+22,6,"raw_iron_block");
        box(s,-90,F+22,7,-86,F+22,7,BRASS);
    }

    /** Cais com plataformas de expedição, balança aérea e duas linhas embutidas no piso. */
    static void market(Sink s){
        for(int x=-17;x<=17;x++)for(int z=78;z<=107;z++){
            if(Math.hypot(x,z-93)>24)continue;
            int a=Math.abs(x);String mat=a==4||a==7?"polished_andesite":
                a==5||a==6?(z%3==0?"stripped_dark_oak_wood":TILE):a>=10?WOOD:STONE;
            s.set(x,F,z,mat);
        }
        for(int side:new int[]{-1,1}){
            for(int row=0;row<3;row++){
                int x=side*15,z=81+row*12;
                box(s,x-1,F+1,z-2,x+1,F+1,z+2,FRAME);
                for(int dz=-2;dz<=2;dz++)
                    s.set(x,F+2,z+dz,dz==0?new String[]{"raw_iron_block","amethyst_block","raw_gold_block"}[row]:WOOD);
                box(s,side*18,F+1,z-2,side*18,F+5,z+2,"stripped_spruce_wood");
                for(int sign:new int[]{-1,1}){
                    int k=z+sign*3;
                    box(s,side*18,F+1,k,side*18,F+10,k,FRAME);
                    line(s,side*18,F+8,k,side*15,F+10,k,IRON,0);
                }
                box(s,side*17,F+6,z-2,side*17,F+6,z+2,RIB);
                s.set(side*17,F+5,z,AMBER);
                // Pacotes cenográficos compactos, sem inventários ou entidades de bloco.
                for(int dx=0;dx<2;dx++)for(int h=1;h<=row+1;h++)
                    s.set(side*(16+dx),F+h,z+4,h==2?"black_terracotta":"stripped_spruce_wood");
            }
        }
        // Ponte-balança identificável da entrada: contrapesos e prato suspenso sobre o piso livre.
        for(int x:new int[]{-8,8}){
            box(s,x,F+1,95,x,F+13,96,FRAME);box(s,x-1,F+1,94,x+1,F+2,97,IRON);
            line(s,x,F+9,95,x/2,F+13,95,RIB,0);
        }
        box(s,-8,F+13,95,8,F+14,96,RIB);
        for(int x:new int[]{-4,4}){
            box(s,x,F+8,95,x,F+12,95,"chain");
            box(s,x-1,F+7,94,x+1,F+7,96,"polished_andesite");
        }
        s.set(0,F+14,95,AMBER);
        box(s,16,F+1,107,18,F+2,107,"air");
        marketTerminal(s);
    }

    /** Torre de expedição e lança em diagonal; rompe a simetria só acima dos balcões. */
    private static void marketTerminal(Sink s){
        final int x=20,z=101;
        // Duas pernas ancoradas na borda para liberar o corredor ao sul e o apoio de todos os balcões.
        for(int dz:new int[]{-2,2}){
            box(s,x-1,F+1,z+dz-1,x+1,F+7,z+dz+1,FRAME);
            box(s,x-1,F+8,z+dz,x+1,F+35,z+dz,RIB);
            for(int h=9;h<=30;h+=7)line(s,x,F+h,z+dz,x,F+h+5,z-dz,BRASS,0);
        }
        box(s,x-3,F+33,z-4,x+3,F+36,z+4,DARK);
        box(s,x-2,F+37,z-3,x+2,F+41,z+3,"tinted_glass");
        box(s,x-3,F+42,z-4,x+3,F+43,z+4,FRAME);
        s.set(x,F+44,z,AMBER);
        // Lança de treliça visível de frente e de lado. Os braços terminam sobre a cobertura e não no piso.
        for(int n=0;n<=42;n++){
            int dx=x+5-n,dz=z+2-n/3,h=F+34+Math.min(n,22)/8;
            for(int d:new int[]{0,2}){
                s.set(dx,h,dz+d,FRAME);s.set(dx,h+4,dz+d,RIB);
                s.set(dx,h+1+Math.floorMod(n,7)*3/7,dz+d,BRASS);
                if(n%7==0)box(s,dx,h+1,dz,dx,h+3,dz+2,IRON);
            }
            s.set(dx,h+4,dz+1,FRAME);
        }
        box(s,22,F+31,103,25,F+36,107,IRON); // Contrapeso da lança.
        // Guincho descarrega uma única cápsula mineral. Todo o conjunto é estático e sem entidades.
        int lx=-9,lz=92;
        box(s,lx-1,F+35,lz-1,lx+1,F+38,lz+1,IRON);
        for(int dx:new int[]{-1,1})box(s,lx+dx,F+19,lz,lx+dx,F+35,lz,AXLE);
        for(int h=14;h<=20;h++)for(int a=-3;a<=3;a++)for(int b=-2;b<=2;b++){
            if(Math.abs(a)+Math.abs(b)>4)continue;
            boolean cap=h==14||h==20,corner=Math.abs(a)+Math.abs(b)==4;
            String mat=cap||corner?FRAME:h==17&&a==0&&b==0?AMETHYST:"light_gray_stained_glass";
            s.set(lx+a,F+h,lz+b,mat);
        }
        s.set(lx,F+19,lz-2,AMBER);
        // O outro lado fica baixo: antigo armazém de coberturas em dente, com pescoço de carga traseiro.
        box(s,-20,F+6,104,-19,F+16,108,FRAME);
        box(s,-20,F+16,103,-13,F+18,108,RIB);
        box(s,-20,F+19,104,-15,F+19,108,BRASS);
    }

    /** Arquivo de duas alas. Vitrines no nível do olhar; estantes, travessas e frestas altas não cobrem a coleção. */
    static void archive(Sink s){
        int x=ArcanaSanctuary.X,z=ArcanaSanctuary.Z;
        ArcanaSanctuary.floor(s);
        for(int side:new int[]{-1,1}){
            int wall=x+side*17;
            box(s,wall,F+2,z-16,wall,F+13,z+16,FRAME);
            for(int k=-14;k<=14;k++){
                int col=Math.floorMod(k+14,6);
                for(int h=8;h<=13;h++)s.set(wall,F+h,z+k,col==0||h==10?RIB:h>11?"tinted_glass":"bookshelf");
            }
        }
        box(s,x-17,F+2,z-16,x+17,F+16,z-16,DARK);
        // Faixa do calendário no fundo: cinco lâminas de pedra clara, uma para cada caminho.
        for(int dx=-8;dx<=8;dx+=4)box(s,x+dx,F+12,z-15,x+dx,F+16-Math.abs(dx)/4,z-15,PALE);
        // Fachada aberta em três corpos: encadernação central e recortes que deixam ver a nave.
        for(int side:new int[]{-1,1})for(int dx=5;dx<=17;dx++){
            int h=13+(17-dx)/3;
            box(s,x+side*dx,F+2,z+16,x+side*dx,F+h,z+16,dx%5==0?FRAME:DARK);
            if(dx>=8&&dx<=12){
                for(int y=7;y<=11-Math.abs(dx-10);y++)s.set(x+side*dx,F+y,z+16,"light_gray_stained_glass");
            }
            s.set(x+side*dx,F+h+1,z+16,RIB);
        }
        for(int dx=-17;dx<=17;dx++){
            int y=16+(17-Math.abs(dx))/2;
            for(int dz=-17;dz<=17;dz++){
                String roof=Math.abs(dx)<=1?"tinted_glass":TILE;
                s.set(x+dx,F+y,z+dz,roof);
                if(Math.floorMod(dz+16,8)==0){
                    s.set(x+dx,F+y-1,z+dz,RIB);
                    if(Math.abs(dx)==10)s.set(x+dx,F+y-2,z+dz,AMBER);
                }
            }
            if(Math.abs(dx)<=5){
                box(s,x+dx,F+16,z+16,x+dx,F+y-1,z+16,FRAME);
                int line=18+(5-Math.abs(dx))/2;
                s.set(x+dx,F+line,z+16,dx==0?"amethyst_block":PALE);
            }
        }
        ArcanaSanctuary.cards(s);
        ArcanaSanctuary.altar(s);
        archiveGate(s,x,z);
    }

    /** Fachada vazada, em dois anéis de pedra e uma ampulheta de vitral acima do acesso. */
    private static void archiveGate(Sink s,int x,int z){
        int front=z+19;
        for(int side:new int[]{-1,1}) {
            int butt=x+side*16;
            box(s,butt-1,F+2,front-2,butt+1,F+11,front+1,FRAME);
            line(s,butt,F+7,front-1,x+side*12,F+36,front-1,DARK,1);
            line(s,butt,F+14,z-9,x+side*12,F+36,front-2,FRAME,1);
            box(s,x+side*12-1,F+33,front-3,x+side*12+1,F+43,front,FRAME);
            s.set(x+side*12,F+44,front-2,AMBER);
            // A escora de cada torre recua três tramos sobre a nave: a fachada tem profundidade.
            line(s,x+side*12,F+40,front-3,x+side*7,F+30,z+5,FRAME,1);
            line(s,x+side*12,F+35,front-3,x+side*11,F+24,z+5,RIB,0);
            for(int dz=front-10;dz<=front-3;dz++)
                s.set(x+side*12,F+39,dz,PALE);
            for(int h=13;h<=33;h+=5){
                int beam=16-(h-7)*4/29;
                s.set(x+side*beam,F+h,front,PALE);
            }
        }
        for(int h=10;h<=48;h++){
            int a=h<=25?13-(h-10)/4:h<=34?10-Math.abs(h-25)/3:7-(h-34)/3;
            for(int side:new int[]{-1,1}){
                int xx=x+side*a;
                box(s,xx-1,F+h,front-1,xx+1,F+h,front,FRAME);
                s.set(x+side*(a-1),F+h,front+1,h%5==0?AMBER:PALE);
            }
        }
        box(s,x-2,F+47,front-1,x+2,F+49,front,FRAME);
        s.set(x,F+50,front,AMBER);
        // Aberturas triangulares em encontros opostos; o contorno muda de lado na cintura.
        for(int h=24;h<=41;h++){
            int width=Math.abs(h-32)*7/9+1;
            for(int dx=-width;dx<=width;dx++){
                boolean outer=Math.abs(dx)==width||h==24||h==41;
                boolean sand=h==32&&dx==0||h<30&&Math.abs(dx)<Math.max(1,(29-h)/2);
                s.set(x+dx,F+h,front-2,outer?PALE:sand?AMBER:"purple_stained_glass");
            }
        }
        // Substitui o arremate por um lanternim longitudinal capaz de sustentar a nova fachada.
        for(int dz=-15;dz<=16;dz++){
            int h=27+(dz+15)/5;
            for(int dx:new int[]{-3,3}){
                box(s,x+dx,F+23,z+dz,x+dx,F+h,z+dz,DARK);
                s.set(x+dx,F+h+1,z+dz,dx==-3?PALE:RIB);
            }
            for(int dx=-2;dx<=2;dx++)s.set(x+dx,F+h+1,z+dz,"tinted_glass");
            if(dz%6==0)box(s,x-2,F+h,z+dz,x+2,F+h,z+dz,FRAME);
        }
    }

    /** Arboreto das cinco afinidades: cobre o altar histórico com uma copa de cinco ramos enxertados. */
    static void garden(Sink s){
        int x=EvolutionSanctuary.X,z=EvolutionSanctuary.Z;
        disc(s,x,F,z,21,TILE);
        ring(s,x,F,z,19,"moss_block");
        for(var a:EvolutionSanctuary.ALTARS){
            line(s,x,F,z,a.x(),F,a.z(),RIB,0);
            disc(s,a.x(),F,a.z(),2,"polished_deepslate");
            s.set(a.x(),F+1,a.z(),FRAME);s.set(a.x(),F+2,a.z(),a.material());s.set(a.x(),F+3,a.z(),a.color());
            s.set(a.approachX(),F,a.approachZ(),AMBER);
        }
        disc(s,x,F+1,z,5,"rooted_dirt");ring(s,x,F+1,z,5,FRAME);
        // Tronco contínuo, enviesado na altura da copa. As cinco raízes terminam antes das aproximações.
        for(int h=2;h<=57;h++){
            int cx=x+(h>20?(h-20)/9:0),cz=z-(h>28?(h-28)/11:0);
            double r=h<=7?5-h*.24:Math.max(1,4-(h-7)*.057);
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
                double d=Math.hypot(dx,dz);
                if(d>r+.35*hash(dx,h/4,dz)/100)continue;
                s.set(cx+dx,F+h,cz+dz,d>=r-.8?BARK:HEARTWOOD);
            }
        }
        int idx=0;
        for(var a:EvolutionSanctuary.ALTARS){
            double norm=Math.hypot(a.x()-x,a.z()-z);
            int dx=(int)Math.round(16*(a.x()-x)/norm),dz=(int)Math.round(16*(a.z()-z)/norm);
            int rdx=(int)Math.round(7.5*(a.x()-x)/norm),rdz=(int)Math.round(7.5*(a.z()-z)/norm);
            int h=37+4*(idx++%3);
            line(s,x,F+3,z,x+rdx,F,z+rdz,BARK,0);
            line(s,x+1,F+26,z,x+dx/2,F+h-7,z+dz/2,BARK,2);
            line(s,x+dx/2,F+h-7,z+dz/2,x+dx,F+h,z+dz,BARK,1);
            // Copa larga em camadas; a luz aparece só nos cinco frutos, sob a linha da folhagem.
            canopy(s,x+dx,F+h,z+dz,9,4,idx);
            canopy(s,x+dx/2+1,F+h+5,z+dz/2,8,3,idx+8);
            box(s,x+dx,F+h-5,z+dz,x+dx,F+h-3,z+dz,BARK);
            s.set(x+dx,F+h-6,z+dz,AMETHYST);
            s.set(x+dx,F+h-7,z+dz,a.color());
        }
        canopy(s,x+3,F+55,z-2,11,5,37);
        canopy(s,x-4,F+49,z+4,8,4,31);
        // Piso da roda botânica: cinco pontos de leitura e vista aberta para os altares.
        for(int i=-18;i<=18;i++)for(int j=-18;j<=18;j++){
            double radius=Math.hypot(i,j);
            if(radius<17.8||radius>18.8||NexusConnections.lane(x+i,z+j))continue;
            if(Math.abs(i)<=2||Math.abs(j)<=2)continue;
            s.set(x+i,F,z+j,Math.floorMod(i+j,7)==0?AMBER:"moss_block");
        }
    }

    private static void canopy(Sink s,int x,int y,int z,int radius,int height,int seed){
        for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++)for(int c=-height;c<=height;c++){
            double shape=(a*a+b*b)/(double)(radius*radius)+c*c/(double)(height*height);
            int grain=hash(x+a,y+c,seed+z+b);
            if(shape>.91+.19*grain/100||shape>.78&&grain<9)continue;
            s.set(x+a,y+c,z+b,grain>=90?"flowering_azalea_leaves[persistent=true]":"azalea_leaves[persistent=true]");
        }
    }
}
