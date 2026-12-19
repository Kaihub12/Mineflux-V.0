package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Galeria viva do Arquivo: balcão aberto e expositores autônomos em duas alas. */
public final class ArcanaPavilion {
    private static final int X=-42,Z=8,F=HubLayout.FLOOR;
    private static final String FRAME="polished_deepslate", SLAB="deepslate_tiles", STONE="polished_andesite";
    private static final String BONE="calcite", METAL="waxed_cut_copper", INDIGO="purple_terracotta";
    private static final String AMETHYST="amethyst_block", LENS="purple_stained_glass", LIGHT="pearlescent_froglight";
    public static final HubLayout.Point ENTRY=new HubLayout.Point(-22,F+2,8,90f);
    public static final HubLayout.Point CURATOR=new HubLayout.Point(-24,F+2,5,-90f);
    public record DrawStand(int x,int y,int z) {
        public int approachX(){return x+2;}
        public double projectionX(){return x+1.07;}
        public double projectionZ(){return z+.5;}
    }
    private static final List<DrawStand> STANDS=List.of(
            new DrawStand(-31,F+2,12),new DrawStand(-31,F+2,8),new DrawStand(-31,F+2,4));
    public record Exhibit(FluxCard card,int x,int y,int z,int side) {
        public int approachZ(){return z+side*2;}
    }
    public static final List<Exhibit> EXHIBITS=java.util.Arrays.stream(FluxCard.values())
            .sorted(Comparator.comparingInt(FluxCard::arcanaNumber))
            .map(card->{
                int i=card.arcanaNumber(),row=i%11,side=i<11?-1:1;
                // Dois espaços livres entre as bases; um degrau alternado destaca a silhueta de cada uma.
                return new Exhibit(card,X-17+3*row,F+3,Z-side*((side<0?13:11)+(row&1)),side);
            }).toList();

    private ArcanaPavilion(){}

    public static List<DrawStand> drawStands(){return STANDS;}
    public static int drawSlot(int x,int y,int z) {
        for(int i=0;i<STANDS.size();i++){
            var stand=STANDS.get(i);
            if(x==stand.x()&&z==stand.z()&&y>=stand.y()&&y<=stand.y()+1)return i;
        }
        return -1;
    }

    /** (u,v) local: v positivo aponta para a rota leste; u positivo para o norte. */
    private static void set(NexusCandidate.Sink sink,int u,int h,int v,String block){
        int x=X+v,z=Z-u;
        // A soleira termina no plano F da praça sem criar uma ilha dentro do raio do reator.
        if(h==1 && x*x+z*z<=21*21)return;
        sink.set(x,F+h,z,block);
    }
    private static void column(NexusCandidate.Sink sink,int u,int v,int low,int high,String block){
        for(int h=low;h<=high;h++)set(sink,u,h,v,block);
    }

    static void build(NexusCandidate.Sink s){
        // Estrado chanfrado, aberto nos quatro lados; nenhum pedestal vira parede divisória.
        for(int v=-20;v<=21;v++)for(int u=-18;u<=18;u++){
            if(Math.abs(u)>15&&(v<-17||v>17))continue;
            boolean seam=Math.abs(u)==5||Math.abs(u)==16||v==-18;
            String floor=seam?METAL:Math.abs(u)<=4?STONE:(u+v)%7==0?INDIGO:SLAB;
            set(s,u,1,v,floor);
        }
        for(int v=17;v<=22;v++)for(int u=-4;u<=4;u++)
            set(s,u,1,v,Math.abs(u)==4?METAL:STONE);
        for(int v=4;v<=21;v++)for(int u:new int[]{-4,4})if(v%4==1)set(s,u,1,v,LIGHT);
        // Sinaliza a baia do Curador sem cercar o personagem nem criá-lo no gerador.
        for(int u=2;u<=4;u++)for(int v=17;v<=19;v++)set(s,u,1,v,u==3&&v==18?LIGHT:METAL);

        // Pares de nervuras escalonadas, abertas abaixo de y+11. Uma claraboia
        // interrompe o teto: desde o acesso o pavilhão lê como cobertura, não como fachada fechada.
        for(int v:new int[]{-15,-4,8,18}){
            for(int side:new int[]{-1,1}) {
                int u=side*15;
                column(s,u,v,2,10,FRAME);
                set(s,u,7,v,METAL);set(s,u-side,9,v,LIGHT);
                for(int a=5;a<=15;a++){
                    int h=11+(15-a)/2;
                    set(s,side*a,h,v,FRAME);
                    set(s,side*a,h+1,v,BONE);
                    if(a%3==0)set(s,side*a,h,v+1,METAL);
                }
            }
        }
        for(int v=-16;v<=18;v++)for(int u:new int[]{-13,-10,10,13}){
            int h=12+(13-Math.abs(u))/2;
            set(s,u,h,v,u%2==0?LENS:FRAME);
            if(v%6==0)set(s,u,h-1,v,LIGHT);
        }
        // Três losangos, a leitura dos pedestais no horizonte da chegada.
        // Vão completamente passável no chão; os sinais nunca são alvos de sorteio.
        for(int u0:new int[]{-5,0,5})for(int dy=-3;dy<=3;dy++)for(int du=-2;du<=2;du++){
            int q=Math.abs(du)*3+Math.abs(dy)*2;
            if(q>6)continue;
            set(s,u0+du,13+dy,21,q>=5?METAL:q==0?LIGHT:LENS);
        }
        // A lente central sobressai um bloco: a moldura não a esconde na vista oblíqua do spawn.
        set(s,0,13,22,LIGHT);
        for(int a=-7;a<=7;a++)set(s,a,17,21,Math.abs(a)==7?LIGHT:FRAME);

        // Três pedestais de revelação, com lacunas largas, vistas no sentido +X.
        for(int i=0;i<STANDS.size();i++){
            var stand=STANDS.get(i);
            s.set(stand.x()-1,F+2,stand.z(),SLAB);
            s.set(stand.x(),F+2,stand.z(),FRAME);
            s.set(stand.x(),F+3,stand.z(),i==1?AMETHYST:BONE);
            s.set(stand.x(),F+1,stand.z(),METAL);
            s.set(stand.x()+1,F+1,stand.z(),LIGHT);
        }
        // 22 expositores individuais. O bloco de apoio não faz parte de parede
        // nem divide passagens; a arte é a âncora de ItemDisplay do mesmo Arcano.
        for(var e:EXHIBITS) {
            s.set(e.x(),F+1,e.z(),METAL);
            s.set(e.x(),F+2,e.z(),FRAME);
            s.set(e.x(),F+3,e.z(),ArcanaSanctuary.rarityGlass(e.card()));
            s.set(e.x(),F+4,e.z(),e.card().arcanaNumber()==12?AMETHYST:BONE);
            s.set(e.x(),F+1,e.z()+e.side(),LIGHT);
        }
        // Enforcado em escultura separada no fundo, não atrás do Curador.
        for(int u:new int[]{-3,3})column(s,u,-15,2,12,FRAME);
        for(int u=-3;u<=3;u++)set(s,u,12,-15,METAL);
        column(s,0,-14,9,11,METAL);
        column(s,1,-14,8,9,BONE);
        column(s,0,-14,5,8,AMETHYST);
        set(s,0,4,-14,LIGHT);
    }

    static List<NexusCandidate.P> goals(){
        var out=new ArrayList<NexusCandidate.P>();
        out.add(new NexusCandidate.P(ENTRY.x(),ENTRY.y(),ENTRY.z()));
        out.add(new NexusCandidate.P(CURATOR.x(),CURATOR.y(),CURATOR.z()));
        for(var stand:STANDS)out.add(new NexusCandidate.P(stand.approachX(),F+2,stand.z()));
        for(var e:EXHIBITS)out.add(new NexusCandidate.P(e.x(),F+2,e.approachZ()));
        return List.copyOf(out);
    }

    static void validate(Map<NexusCandidate.P,String> world) {
        for(var stand:STANDS) {
            var b=new NexusCandidate.P(stand.x(),stand.y(),stand.z());
            if(!FRAME.equals(world.get(b)))throw new IllegalStateException("Pedestal do sorteio ausente: "+b);
        }
        for(var e:EXHIBITS) {
            var b=new NexusCandidate.P(e.x(),e.y(),e.z());
            if(!ArcanaSanctuary.rarityGlass(e.card()).equals(world.get(b)))
                throw new IllegalStateException("Expositor independente ausente: "+e.card());
        }
        for(var p:goals())
            if(!NexusConnections.stand(world,p))throw new IllegalStateException("Aproximação do pavilhão obstruída: "+p);
    }
}
