package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Quatro construções operacionais do Nexus. Os corredores, estações e âncoras são os mesmos do save. */
final class NexusDistricts {
    private static final String FRAME="polished_blackstone_bricks", RIB="polished_basalt",
        IRON="smooth_basalt", WOOD="dark_oak_planks", AMBER="ochre_froglight", PALE="calcite";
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
        for(int h=2;h<=22;h++){
            int r=h<7?3:h<16?2:1;
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(dx*dx+dz*dz<=r*r+1)
                s.set(x+dx,F+h,z+dz,"stripped_dark_oak_wood");
        }
        int idx=0;
        for(var a:EvolutionSanctuary.ALTARS){
            double norm=Math.hypot(a.x()-x,a.z()-z);
            int dx=(int)Math.round(11*(a.x()-x)/norm),dz=(int)Math.round(11*(a.z()-z)/norm);
            int h=18+2*(idx++%3);
            line(s,x,F+8+idx,z,x+dx/2,F+h-5,z+dz/2,"stripped_dark_oak_wood",1);
            line(s,x+dx/2,F+h-5,z+dz/2,x+dx,F+h,z+dz,"dark_oak_wood",1);
            // Cada enxerto recebe dois ombros de folhas e um fruto mineral, não um globo de vidro.
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++)for(int k=-1;k<=2;k++){
                if(i*i+j*j+4*k*k>19)continue;
                s.set(x+dx+i,F+h+k,z+dz+j,hash(i+x+dx,k,j+z+dz)<22?
                    "flowering_azalea_leaves[persistent=true]":"azalea_leaves[persistent=true]");
            }
            s.set(x+dx,F+h-2,z+dz,"amethyst_block");s.set(x+dx,F+h-3,z+dz,a.color());
        }
        // Piso da roda botânica: cinco pontos de leitura e vista aberta para os altares.
        for(int i=-18;i<=18;i++)for(int j=-18;j<=18;j++){
            double radius=Math.hypot(i,j);
            if(radius<17.8||radius>18.8||NexusConnections.lane(x+i,z+j))continue;
            if(Math.abs(i)<=2||Math.abs(j)<=2)continue;
            s.set(x+i,F,z+j,Math.floorMod(i+j,7)==0?AMBER:"moss_block");
        }
    }
}
