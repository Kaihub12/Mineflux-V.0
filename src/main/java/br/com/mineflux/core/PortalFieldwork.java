package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.F;
import static br.com.mineflux.core.NexusCandidate.Sink;

/**
 * Cortes cenográficos do material que chega à Galeria. Lê-se a história pelas duas faces:
 * a primeira contém a origem; a segunda, o que a estação tentou fazer com ela.
 * Não são displays, contêineres, blocos mineráveis de rodada ou serviços.
 */
final class PortalFieldwork {
    // Sete colunas da circulação em direção à coluna estrutural. As quatro fileiras livres
    // sobre o piso não entram na máscara; a boca do portal continua com a extensão original.
    private static final int WIDTH=7, HEIGHT=7;

    private record Section(String[] palette, String[] source, String[] trace, String[] relief,
                           String trail, String sample) {
        // Cada letra é uma seção de um bloco de espessura, ' ' é espaço negativo, nunca ar escrito.
        Section(String a,String b,String c,String light,String[] source,String[] trace,String[] relief,
                String trail,String sample) {
            this(new String[]{a,b,c,light},source,trace,relief,trail,sample);
        }
        String material(char id) {
            return palette[switch(id){case 'A' -> 0; case 'B' -> 1; case 'C' -> 2; case '*' -> 3;
                default -> throw new IllegalArgumentException("Corte desconhecido: "+id); }];
        }
    }
    private static String[] rows(String... rows){return rows;}

    private static final Section IRON = new Section(
        "stripped_spruce_log","spruce_planks","raw_iron_block","ochre_froglight",
        // Escoras da lavra: túnel aberto embaixo e um único fio de minério no içamento.
        rows("   AAAA","   A  A","   AAAA","   A  A","   A  A","   A  A","      A"),
        rows("  AAAAA","   B  A","   B  A","   C  A","  CCC A","  BBB A","      A"),
        rows("       ","       ","       ","       ","    C  ","   BB  ","       "),
        "spruce_planks","tuff");
    private static final Section CRYSTAL = new Section(
        "smooth_basalt","calcite","amethyst_block","pearlescent_froglight",
        // Duas metades quebradas: casca escura, anel branco e cavidade de ametista.
        rows("     AA","   AABB","  ABCC "," ABC   "," AB**  ","  ABCCB","    AAB"),
        rows("    AAA","   AABB","  ABCCC","  ABC  ","   BC  ","   ABBB","     AA"),
        rows("       ","       ","    CC ","   C   ","   *   ","    CC ","       "),
        "calcite","purple_terracotta");
    private static final Section MAGMA = new Section(
        "basalt","red_nether_bricks","orange_stained_glass","shroomlight",
        // Calha de fundição colapsada: escória opaca nas bordas e um veio de luz atrás do vidro.
        rows("      B","  BBBBB"," AA*CCB"," AAA**C","   AAA*","     AA","      A"),
        rows("     BB","    B B","   BB B","   *CAB","  AC*AB"," ACAAAB"," AAAAAA"),
        rows("       ","       ","   CCC ","    CC ","     C ","       ","       "),
        "basalt","red_terracotta");
    private static final Section GLACIAL = new Section(
        "snow_block","packed_ice","blue_ice","sea_lantern",
        // As camadas rompem em alturas diferentes; as pontas não atingem quem caminha.
        rows(" AAAAAA","BBBBBBB"," CB CCC"," C  CC ","    C  ","    C  ","       "),
        rows("    AAA"," BBBBBB"," BB CBC","  B C C","  C   C","  C    ","  *    "),
        rows("       ","   BB  ","    BC ","     C ","       ","       ","       "),
        "white_terracotta","light_blue_terracotta");
    private static final Section RADIOACTIVE = new Section(
        "iron_block","yellow_terracotta","lime_stained_glass","verdant_froglight",
        // Câmara de contenção: do lado avariado, a amostra escapa por uma quebra na chapa.
        rows("   BABA","   A  A","   ACCA","   AC*A","   ACCA","   ABAB","      A"),
        rows("    ABA","    A A","   C  A","  C*C A","   C*C ","   ABAB","     AA"),
        rows("       ","       ","       ","   CC  ","    CC ","       ","       "),
        "yellow_terracotta","green_terracotta");
    private static final Section ABYSSAL = new Section(
        "deepslate_tiles","dark_prismarine","sculk","sea_lantern",
        // Corte de ruína inundada: degraus antigos partidos, colônias frias sob as lajes.
        rows("    AAA","   ABBB","  AB   "," AB    "," AB    ","  C  * ","  *    "),
        rows("      A","     AB","    ABB","   AB  ","   AB  ","   BCC ","     * "),
        rows("       ","       ","       ","   B   ","   C   ","   *   ","       "),
        "polished_basalt","cyan_terracotta");
    private static final Section COSMIC = new Section(
        "purpur_pillar","end_stone_bricks","magenta_stained_glass","pearlescent_froglight",
        // A órbita se parte em três fragmentos: o intervalo também faz parte da silhueta.
        rows("    BB ","   BB A","     AA","  *   A","       "," AC    "," BB    "),
        rows("    BBA","    CBA","       ","   *   ","       ","  C  BB"," AB   B"),
        rows("       ","       ","       ","   *   ","       ","  C    ","       "),
        "purpur_block","end_stone_bricks");
    private static final Section FLUX = new Section(
        "waxed_oxidized_cut_copper","waxed_cut_copper","cyan_stained_glass","sea_lantern",
        // Filamentos convergem em um nó branco; do outro lado a corrente se bifurca.
        rows("    BBA","   BB A","  BB  A","  *CCC*","  AA  A","   AA A","    AAA"),
        rows("      B","   AAAB","  AA  B","  *CCC*","  BB  B","   BBBB","      B"),
        rows("       ","       ","   C   ","   *CC ","   C   ","       ","       "),
        "cyan_terracotta","orange_terracotta");

    private static Section section(MineLayout.Mine mine) {
        return switch(mine){case IRON -> IRON; case CRYSTAL -> CRYSTAL; case MAGMA -> MAGMA;
            case GLACIAL -> GLACIAL; case RADIOACTIVE -> RADIOACTIVE; case ABYSSAL -> ABYSSAL;
            case COSMIC -> COSMIC; case FLUX -> FLUX;};
    }
    static void build(MineLayout.Mine mine,Sink sink) {
        var cut=section(mine);
        int x=MineLayout.portalCenter(mine)[0], plane=MineLayout.portalPlaneZ(mine), sign=Integer.signum(plane);
        for(int flank:new int[]{-1,1}){
            // Friso encaixado no chão; não troca a estampa, a faixa de orientação nem o gatilho.
            for(int col=0;col<WIDTH;col++)
                sink.set(x+5*flank,F,plane+sign*(col-7),(col==2||col==5)?cut.sample:cut.trail);
            face(sink,x,plane,sign,5*flank,cut,flank<0?cut.source:cut.trace);
            // As facetas projetam um bloco para a frente da lateral, nunca para dentro do display.
            face(sink,x,plane,sign,4*flank,cut,cut.relief);
        }
    }
    private static void face(Sink s,int x,int plane,int sign,int u,Section cut,String[] mask) {
        for(int r=0;r<HEIGHT;r++)for(int col=0;col<WIDTH;col++){
            char ch=mask[r].charAt(col);
            if(ch!=' ')s.set(x+u,F+11-r,plane+sign*(col-7),cut.material(ch));
        }
    }
    private PortalFieldwork(){}
}
