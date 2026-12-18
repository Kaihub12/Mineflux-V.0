package br.com.mineflux.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static br.com.mineflux.core.NexusCandidate.*;

/** Câmara estática do Nexus. Alturas relativas ao piso, com o núcleo entre os dois polos. */
public final class FluxReactor {
    static final int PLAZA_RADIUS = 28;
    private static final String GRAPHITE = "gray_concrete", RECESS = "black_concrete";
    private static final String PLATE = "polished_blackstone", RIB = "polished_basalt";
    private static final String SHELL = "polished_blackstone_bricks", BRASS = "gilded_blackstone";
    // Convenção do gerador: NexusMaterials converte este marcador em flux_conduit no mundo.
    private static final String CONDUIT = "waxed_oxidized_cut_copper";
    private static final String AMBER = "ochre_froglight";
    private static final String GLASS = "light_gray_stained_glass";

    static void build(Sink s) {
        plaza(s);
        chamber(s);
        containmentRing(s);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) pylon(s, sx, sz);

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
        // Lajes em escada, abas chanfradas e quatro costelas transmitem a carga aos pilares.
        for (int x=-11;x<=11;x++) for (int z=-11;z<=11;z++) {
            int ax=Math.abs(x),az=Math.abs(z),span=Math.max(ax,az),diag=ax+az;
            if (span<=11 && diag<=16) s.set(x,F+1,z,span==11 || diag==16 ? STONE : GRAPHITE);
            if (span<=9 && diag<=14) s.set(x,F+2,z,span==9 || diag==14 ? SHELL : PLATE);
        }
    }

    private static void chamber(Sink s) {
        for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) {
            int ax=Math.abs(x),az=Math.abs(z);
            if (ax+az<=9) s.set(x,F+3,z,ax==az ? RIB : RECESS);
            if (Math.max(ax,az)<=3 && ax+az<=4) s.set(x,F+4,z,ax+az==4 ? BRASS : PLATE);
        }
        s.set(0,F+4,0,PURPLE);
    }

    private static void pylon(Sink s,int sx,int sz) {
        // Quatro torres de compressão, pés largos, seção ranhurada, cabeça em balanço.
        for (int h=1;h<=36;h++) {
            int d=h<=7 ? 8 : h<=21 ? 9 : h<=29 ? 8 : 8-(h-29)/3;
            int w=h<=5 ? 3 : h<=29 ? 2 : 1;
            boolean flange=h==5 || h==21 || h==25 || h==29 || h==33;
            for(int i=-w;i<=w;i++) for(int j=-w;j<=w;j++) {
                if (Math.abs(i)==w && Math.abs(j)==w || (d+i)*(d+i)+(d+j)*(d+j)>13*13) continue;
                String m=flange ? SHELL : i==0 || j==0 ? RIB : GRAPHITE;
                if (flange && (i==-w && j==0 || j==-w && i==0)) m=BRASS;
                s.set(sx*(d+i),F+h,sz*(d+j),m);
            }
        }
        // O tirante diagonal liga os capitéis à carcaça. A luz fica nas juntas.
        for (int d=7;d<=10;d++) s.set(sx*d,F+25,sz*d,SHELL);
        s.set(sx*6,F+36,sz*6,AMBER);
        // Visores rebaixados no canto interno; o visitante enxerga o cristal de frente.
        for(int h=5;h<=17;h++) {
            boolean trim=h==5 || h==17;
            for(int d=6;d<=8;d++){
                String m=trim ? SHELL : d==8 ? RIB : GLASS;
                s.set(sx*5,F+h,sz*d,m);
                s.set(sx*d,F+h,sz*5,m);
            }
            // A longarina mantém a janela soldada ao pé da torre.
            s.set(sx*6,F+h,sz*8,RIB);
            s.set(sx*8,F+h,sz*6,RIB);
        }
    }

    private static void containmentRing(Sink s) {
        // Um aro horizontal octogonal, chanfrado. As quatro tomadas são as únicas descargas.
        for (int x=-14;x<=14;x++) for (int z=-14;z<=14;z++) {
            int ax=Math.abs(x),az=Math.abs(z),flat=Math.max(ax,az),diag=ax+az;
            boolean outside=flat>14 || diag>20, opening=flat<12 && diag<17;
            if(outside || opening)continue;
            boolean lip=flat==14 || diag==20, inner=flat==11 || diag==16;
            s.set(x,F+26,z,ax+az==13 && (ax==0 || az==0) ? CONDUIT : lip ? RIB : SHELL);
            if (!lip && !inner) {
                s.set(x,F+25,z,PLATE);
                s.set(x,F+27,z,ax==az ? BRASS : STONE);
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
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            for (int h = 1; h <= 27; h++)
                if (!world.containsKey(new P(sx * 8, F + h, sz * 8))) throw new IllegalStateException("Pilar interrompido");
            if (!GLASS.equals(world.get(new P(sx * 5, F + 10, sz * 6))))
                throw new IllegalStateException("Vidro da câmara ausente");
        }
        for (int d : new int[]{-13, 13}) {
            if (!CONDUIT.equals(world.get(new P(d, F + 26, 0))) || !CONDUIT.equals(world.get(new P(0, F + 26, d))))
                throw new IllegalStateException("Anel sem contato de energia");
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
        System.out.println("Reator validado: altura " + HubLayout.REACTOR_HEIGHT + ", núcleo suspenso e cinco acessos livres.");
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
