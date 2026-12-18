package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static br.com.mineflux.core.NexusCandidate.*;

/** Extrator da Fenda. O portal entre as duas pinças fica aberto na direção do spawn. */
public final class FluxReactor {
    static final int PLAZA_RADIUS = 28;
    private static final String GRAPHITE = "gray_concrete", RECESS = "black_concrete";
    private static final String PLATE = "polished_blackstone", RIB = "polished_basalt";
    private static final String SHELL = "polished_blackstone_bricks", BRASS = "gilded_blackstone";
    private static final String AMBER = "ochre_froglight";
    private static final String HAZARD = "mineflux:flux_hazard_panel";
    private static final String DIELECTRIC = "purple_concrete";
    private static final String FRAME = "mineflux:flux_reinforced_frame";
    // Perfis (altura, distância lateral do eixo, profundidade, meias-larguras). Sem espelhar
    // a profundidade das pinças: frontalmente formam um vão; de lado vê-se a torção da máquina.
    private static final int[][] WEST = {{1,8,-4,3,3},{7,10,-6,3,3},{16,14,-7,3,3},
        {22,14,-6,3,3},{27,12,-5,3,3},{32,9,-4,3,2},{36,6,-3,2,2}};
    private static final int[][] EAST = {{1,8,4,3,3},{7,10,5,3,3},{14,13,5,3,3},
        {19,14,5,3,3},{24,13,4,3,3},{30,10,3,3,2},{34,7,2,2,2}};

    static void build(Sink s) {
        plaza(s);
        chamber(s);
        jaw(s,-1,WEST);
        jaw(s, 1,EAST);
    }

    /** Placas octogonais de fundação, bancadas baixas e soleiras das cinco pontes. */
    private static void plaza(Sink s) {
        for (int x=-PLAZA_RADIUS; x<=PLAZA_RADIUS; x++) for (int z=-PLAZA_RADIUS; z<=PLAZA_RADIUS; z++) {
            int r2=x*x+z*z;
            if (r2>PLAZA_RADIUS*PLAZA_RADIUS) continue;
            int ax=Math.abs(x), az=Math.abs(z);
            String floor=PLATE;
            if (r2>=14*14) {
                // Fora das pistas: placas de oficina com juntas, sem tapete emissivo.
                boolean seam=(ax==az || ax>=8 && (az==15 || az==22) || az>=8 && (ax==15 || ax==22));
                floor=seam ? SHELL : ((ax/7 + az/7) & 1)==0 ? STONE : GRAPHITE;
                for (var route:NexusConnections.SEGMENTS) {
                    if (!route.a().equals(NexusConnections.ISLANDS[0]) || route.t(x,z)<0) continue;
                    double w=Math.abs(route.w(x,z));
                    if (w>3.5) continue;
                    int station=(int)Math.round(route.t(x,z));
                    floor=w<1.5 ? TILE : STONE;
                    if (w>=2.45) floor=station==16 || station==27 ? AMBER : BRASS;
                    break;
                }
            }
            if (z>=17 && z<=22 && ax==z-17) floor=z==17 ? AMBER : BRASS;
            s.set(x,F,z,floor);
        }
        // Lajes em escada: a base e as cinco soleiras conservam exatamente o piso anterior.
        for (int x=-11;x<=11;x++) for (int z=-11;z<=11;z++) {
            int ax=Math.abs(x),az=Math.abs(z),span=Math.max(ax,az),diag=ax+az;
            if (span<=11 && diag<=16) s.set(x,F+1,z,span==11 || diag==16 ? STONE : GRAPHITE);
            if (span<=9 && diag<=14) s.set(x,F+2,z,span==9 || diag==14 ? SHELL : PLATE);
        }
    }

    private static void chamber(Sink s) {
        // Bigorna de extração. A fenda cruza o miolo da base sem abrir um buraco no piso.
        for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) {
            int ax=Math.abs(x),az=Math.abs(z), slit=2*x-z;
            if (ax+az<=9) s.set(x,F+3,z,Math.abs(slit)<=1 ? DIELECTRIC : ax+az>=8 ? RIB : RECESS);
            if (Math.max(ax,az)<=3 && ax+az<=4 && Math.abs(slit)>1)
                s.set(x,F+4,z,Math.abs(slit)==2 ? BRASS : FRAME);
        }
        s.set(0,F+4,0,PURPLE);
        // Terminais partidos; o centro, por onde se vê a pedra, continua livre.
        for(int d:new int[]{-1,1}){
            s.set(5*d,F+4,2*d,SHELL);
            s.set(5*d,F+5,2*d,AMBER);
            s.set(4*d,F+4,2*d,HAZARD);
        }
    }

    private static int interp(int h,int[] a,int[] b,int component) {
        double t=(double)(h-a[0])/(b[0]-a[0]);
        return (int)Math.round(a[component]+t*(b[component]-a[component]));
    }

    private static void jaw(Sink s,int sign,int[][] profile) {
        int tip=profile[profile.length-1][0];
        for(int section=1;section<profile.length;section++){
            int[] a=profile[section-1], b=profile[section];
            for(int h=a[0]+(section==1?0:1);h<=b[0];h++){
                int x=interp(h,a,b,1), z=interp(h,a,b,2);
                // Os três momentos da silhueta: pé, junta hidráulica, bico chanfrado.
                boolean joint=h==7 || h==profile[3][0] || h==tip-4;
                int w=interp(h,a,b,3)+(joint?1:0), depth=interp(h,a,b,4);
                for(int dx=-w;dx<=w;dx++)for(int dz=-depth;dz<=depth;dz++){
                    if(Math.abs(dx)==w && Math.abs(dz)==depth)continue;
                    int px=sign*(x+dx), pz=z+dz;
                    String part=joint ? SHELL : Math.abs(dx)==w || Math.abs(dz)==depth ? RIB : GRAPHITE;
                    if(dz==depth){
                        // Três longarinas grandes são mais legíveis que muitos adornos.
                        if(Math.abs(dx)==w-1)part=FRAME;
                        if(joint && Math.abs(dx)<w-1)part=dx==0 ? AMBER : HAZARD;
                        if(!joint && h>=9 && h<=tip-7 && dx==0)part=h%8==0 ? BRASS : PLATE;
                    }
                    if(dx==-w && h>=tip-5)part=Math.abs(dz)==1 ? AMBER : DIELECTRIC;
                    s.set(px,F+h,pz,part);
                }
                // Cabeça do eletroímã voltada para a fenda, não um aro ligando as peças.
                if(h>=tip-3 && h<tip){
                    int next=sign*(x-w-1);
                    for(int dz=-1;dz<=1;dz++)s.set(next,F+h,z+dz,h==tip-2 && dz==0 ? AMBER : SHELL);
                }
            }
        }
    }

    static void legacyCrystal(Sink s) {
        // Dezessete camadas facetadas com luz sob o vidro.
        int[] profile={0,1,1,2,3,3,4,5,5,5,4,3,3,2,1,1,0};
        for (int i=0;i<profile.length;i++) {
            int radius=profile[i];
            for (int x=-radius;x<=radius;x++) for (int z=-radius;z<=radius;z++) {
                int d=Math.abs(x)+Math.abs(z);
                if (d>radius+radius/2) continue;
                String facet;
                if (radius==0) facet=PURPLE;
                else if (radius==1 && d>0) facet="purple_stained_glass";
                else if (d>=radius) facet=x+z>radius-1?"light_blue_stained_glass":"cyan_stained_glass";
                else if (d==0 || i==8 && d<=2) facet=LIGHT;
                else if (i==8 || d==radius-1) facet="light_blue_stained_glass";
                else facet=i<6?"blue_stained_glass":x<0?"cyan_concrete":"light_blue_concrete";
                s.set(x,F+7+i,z,facet);
            }
        }
    }

    static void validate(Map<P, String> world) {
        for (int h : new int[]{5, 6, 24, 25})
            if (world.containsKey(new P(0, F + h, 0))) throw new IllegalStateException("Cristal sem suspensão");
        for (var p : world.keySet())
            if (p.y()>=F+6 && p.y()<=F+25 && Math.hypot(p.x(),p.z())<=5.6)
                throw new IllegalStateException("Câmara obstruída "+p);
        for (int i=0;i<2;i++) {
            int sign=i==0?-1:1;
            int[][] profile=i==0?WEST:EAST;
            int[] tip=profile[profile.length-1];
            if (!world.containsKey(new P(sign*tip[1],F+tip[0],tip[2])))
                throw new IllegalStateException("Pinça sem cabeça");
            if (!AMBER.equals(world.get(new P(sign*profile[3][1],F+profile[3][0],profile[3][2]+3))))
                throw new IllegalStateException("Junta hidráulica sem baliza âmbar");
        }
        // O vazio entre as peças deve existir também quando se olha de baixo, do spawn.
        for(int z=0;z<=22;z++)for(int h=7;h<=HubLayout.REACTOR_HEIGHT;h++){
            if(world.containsKey(new P(0,F+h,z)))
                throw new IllegalStateException("Vista frontal da fenda fechada em "+h+","+z);
        }
        int max = world.keySet().stream().filter(p -> Math.hypot(p.x(), p.z()) <= 23)
                .mapToInt(P::y).max().orElseThrow();
        if (max != F + HubLayout.REACTOR_HEIGHT) throw new IllegalStateException("Altura do reator: " + max);
        for (var route : NexusConnections.SEGMENTS) {
            if (!route.a().equals(NexusConnections.ISLANDS[0])) continue;
            for (int t = 14; t <= 29; t++) for (int w = -2; w <= 2; w++) {
                int x = (int)Math.round(route.ux() * t - route.uz() * w);
                int z = (int)Math.round(route.uz() * t + route.ux() * w);
                if (!NexusConnections.stand(world, new P(x, F + 1, z)))
                    throw new IllegalStateException("Acesso radial bloqueado em " + x + "," + z);
            }
        }
        // Apenas a máquina permanece no mundo. A gema é renderizada pelo cliente.
        Set<P> remaining = new HashSet<>();
        for (var p : world.keySet()) {
            if (p.y() > F && Math.hypot(p.x(), p.z()) <= 21) remaining.add(p);
        }
        removeComponent(remaining, new P(0, F + 1, 0));
        if (!remaining.isEmpty()) throw new IllegalStateException("Fragmentos desconectados");
        System.out.println("Reator validado: altura " + HubLayout.REACTOR_HEIGHT + ", pinças abertas, fenda suspensa e cinco acessos livres.");
    }

    private static void removeComponent(Set<P> blocks, P start) {
        if (!blocks.remove(start)) throw new IllegalStateException("Base ausente ou cristal ligado à estrutura");
        var queue = new ArrayDeque<P>();
        queue.add(start);
        int[][] directions = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while (!queue.isEmpty()) {
            var p = queue.remove();
            for (var d : directions) {
                var n = new P(p.x()+d[0], p.y()+d[1], p.z()+d[2]);
                if (blocks.remove(n)) queue.add(n);
            }
        }
    }

    private FluxReactor() {}
}
