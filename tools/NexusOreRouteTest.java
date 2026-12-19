package br.com.mineflux.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static br.com.mineflux.core.NexusCandidate.P;

/** Contrato de faixa, contraste e leitura próxima no gerador real. Não usa o cliente gráfico. */
public final class NexusOreRouteTest {
    private static final int F = HubLayout.FLOOR;

    private static void require(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        Map<P,String> world = new HashMap<>();
        HubLayout.build((x,y,z,b)->{
            var p=new P(x,y,z);
            if (b.equals("minecraft:air")) world.remove(p);
            else world.put(p,b);
        });
        var writes = new HashMap<P,String>();
        NexusOreRoute.build((x,y,z,b)->require(writes.put(new P(x,y,z),b)==null,"marca duplicada"));
        require(writes.size()==40,"orçamento fora dos 40 blocos de apoio e acabamento");

        Set<NexusOreRoute.Profile> profiles = new HashSet<>();
        Set<P> feet = new HashSet<>();
        for (var head : NexusOreRoute.HEADS) {
            profiles.add(head.profile());
            var first=head.rail().getFirst();
            var last=head.rail().getLast();
            double dx=last.x()-first.x(), dz=last.z()-first.z();
            var nodes=NexusPlan.CORRIDORS.get(head.route());
            var route=NexusConnections.SEGMENTS.stream().filter(e->
                    head.rail().stream().allMatch(p->e.deck(p.x(),p.z())) &&
                    java.util.stream.IntStream.range(1,nodes.size()).anyMatch(i->
                            nodes.get(i-1).x()==e.a().x() && nodes.get(i-1).z()==e.a().z() &&
                            nodes.get(i).x()==e.b().x() && nodes.get(i).z()==e.b().z())).findFirst().orElseThrow();
            require(dx*route.ux()+dz*route.uz()>0,"perfil aponta de costas para o ramal: "+head);
            double tAhead=route.t(first.x(),first.z())-5;
            double eyeX=route.a().x()+route.ux()*tAhead+.5;
            double eyeZ=route.a().z()+route.uz()*tAhead+.5;
            int bright=0, visible=0;
            for (var f : head.rail()) {
                require(route.deck(f.x(),f.z()) && !NexusConnections.lane(f.x(),f.z()),"marca no meio da pista");
                require(feet.add(new P(f.x(),F,f.z())),"marcas sobrepostas");
                require(world.containsKey(new P(f.x(),F,f.z())) && world.containsKey(new P(f.x(),F+1,f.z())),
                        "sem apoio no tabuleiro e corrimão: "+f);
                for (int h=2;h<=4;h++) {
                    var p=new P(f.x(),F+h,f.z());
                    String target=writes.get(p);
                    if (target==null) continue;
                    require(target.equals(world.get(p)),"marca não chegou ao mapa final: "+p);
                    require(NexusLore.at(p.x(),p.y(),p.z())==null,"marca cobre lore");
                    if (!target.equals("minecraft:calcite") && !target.equals("minecraft:ochre_froglight"))continue;
                    bright++;
                    // Mira no bordo do sólido, não exige que o próprio bloco seja transparente.
                    if (Math.hypot(p.x()+.5-eyeX,p.z()+.5-eyeZ)<=12
                            && ray(world,eyeX,F+2.62,eyeZ,p)) visible++;
                }
            }
            require(bright>=2 && visible>=1,"falta contraste legível à frente: "+head);
            for (int s=0;s<=10;s++) {
                int x=(int)Math.round(route.a().x()+route.ux()*(tAhead+s));
                int z=(int)Math.round(route.a().z()+route.uz()*(tAhead+s));
                require(NexusConnections.stand(world,new P(x,F+1,z)),"eixo interrompido");
            }
            var goal=nodes.getLast();
            System.out.printf("%s → %d/%d: %d faces contrastantes em até 12 blocos%n", head.profile(),goal.x(),goal.z(),visible);
        }
        require(profiles.size()==3 && feet.size()==14,"quatro marcas, três identidades, 14 apoios");
        System.out.println("Caminho do Minério: rota preservada nas quatro aproximações.");
    }

    private static boolean ray(Map<P,String> world,double x,double y,double z,P target) {
        double dx=target.x()+.5-x,dy=target.y()+.5-y,dz=target.z()+.5-z;
        for (int k=1;k<=128;k++) {
            double t=k/128.;
            var p=new P((int)Math.floor(x+dx*t),(int)Math.floor(y+dy*t),(int)Math.floor(z+dz*t));
            if (p.equals(target))return true;
            if (world.containsKey(p))return false;
        }
        return false;
    }

    private NexusOreRouteTest() {}
}
