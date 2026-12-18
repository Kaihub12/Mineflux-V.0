import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineTheme;
import br.com.mineflux.core.MiningRound;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Relógio real e capacidade de reagir no contorno do poço, sem simular física do cliente. */
public final class MineDynamicsTimingTest {
    private static void check(boolean ok,String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void schedules() {
        int period=MineDynamics.CYCLE_TICKS;
        for(var mine:MineLayout.Mine.values()) {
            var theme=MineTheme.of(mine);
            for(int seed=-4;seed<4;seed++) {
                var event=new MineDynamics(mine,1000,seed);
                int seenActive=0,seenWarning=0;
                int activeAt=theme.warningAt+MineDynamics.WARNING_TICKS;
                int notice=(mine==MineLayout.Mine.IRON?160:80);
                for(long t=0;t<period*3L;t++) {
                    var state=event.state(t+1000);
                    int p=(int)(t%period);
                    boolean active=p>=activeAt&&p<activeAt+MineDynamics.ACTIVE_TICKS;
                    boolean warning=p>=activeAt-notice&&p<activeAt;
                    check((state.phase()==MineDynamics.Phase.WARNING)==warning,"aviso "+mine+" "+t);
                    check((state.phase()==MineDynamics.Phase.ACTIVE)==active,"pulso "+mine+" "+t);
                    if(active)seenActive++;
                    if(warning)seenWarning++;
                    long n=t/period+(p>=activeAt+MineDynamics.ACTIVE_TICKS?1:0);
                    check(state.zone()==Math.floorMod(seed+n,4),"alternância da zona");
                    check(state.ticksRemaining()>0 && state.secondsRemaining()==(state.ticksRemaining()+19)/20,
                            "segundos exibidos arredondados sem contaminar o relógio");
                    double effect=event.breakSpeedMultiplier(MineDynamics.zoneCenterX(state.zone()),
                            MineDynamics.zoneCenterZ(state.zone()),t+1000);
                    check(effect==(active?theme.multiplier:1),"multiplicador ou duração mudou");
                    check(event.breakSpeedMultiplier(0,0,t+1000)==1,"corredor neutro");
                }
                check(seenActive==3*MineDynamics.ACTIVE_TICKS && seenWarning==3*notice,"orçamento de janela");
            }
        }
        check(MineDynamics.State.NONE.ticksRemaining()==0,"sem relógio fora da rodada");
    }

    private record XZ(int x,int z) {}
    private record Pos(int x,int y,int z) {}
    private static Map<XZ,Integer> distances(Map<Pos,String> world,XZ start) {
        var d=new HashMap<XZ,Integer>();
        var q=new ArrayDeque<XZ>();
        d.put(start,0);q.add(start);
        int y=MineLayout.FLOOR+1;
        while(!q.isEmpty()) {
            XZ p=q.removeFirst();
            for(int[] n:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}){
                var v=new XZ(p.x+n[0],p.z+n[1]);
                int r=Math.max(Math.abs(v.x),Math.abs(v.z));
                if(r<=MineLayout.PIT || r>=MineLayout.ROOM)continue;
                if(!world.containsKey(new Pos(v.x,y-1,v.z)) || world.containsKey(new Pos(v.x,y,v.z))
                        || world.containsKey(new Pos(v.x,y+1,v.z)))continue;
                if(d.putIfAbsent(v,d.get(p)+1)==null)q.add(v);
            }
        }
        return d;
    }

    private static void routes() {
        var mine=MineLayout.Mine.IRON;
        Map<Pos,String> map=new HashMap<>();
        MineLayout.buildRoom(mine,(x,y,z,id)->{
            var p=new Pos(x,y,z);
            if(id.equals("minecraft:air"))map.remove(p);else map.put(p,id);
        });
        HubLayout.Point spawn=mine.spawn();
        var fromSpawn=distances(map,new XZ(spawn.x(),spawn.z()));
        var fromExit=new HashMap<XZ,Integer>();
        for(int x=-1;x<=1;x++){
            var exit=new XZ(x,MineLayout.ROOM-2);
            check(MineLayout.onExit(mine,exit.x,MineLayout.FLOOR+1,exit.z),"gatilho da saída física");
            distances(map,exit).forEach((p,d)->fromExit.merge(p,d,Math::min));
        }
        check(fromSpawn.size()==435,"contorno já transitável");
        int worstApproach=0,worstReturn=0;
        for(int zone=0;zone<4;zone++){
            int approach=Integer.MAX_VALUE,back=Integer.MAX_VALUE;
            for(var e:fromSpawn.entrySet()){
                var p=e.getKey();
                for(int[] n:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}){
                    if(MineDynamics.zoneAt(p.x+n[0],p.z+n[1])!=zone)continue;
                    approach=Math.min(approach,e.getValue());
                    back=Math.min(back,fromExit.get(p));
                }
            }
            check(approach<Integer.MAX_VALUE && back<Integer.MAX_VALUE,"quadrante sem acesso no contorno "+zone);
            worstApproach=Math.max(worstApproach,approach);
            worstReturn=Math.max(worstReturn,back);
            System.out.printf("Ferro zona %d: %d passos até a borda, %d da borda até a saída%n",zone,approach,back);
        }
        check(worstApproach==21 && worstReturn==22,"referência do contorno");
        // Modelo conservador de comparação: 3,5 blocos/s, +1s para perceber/agir,
        // +0,95s para o pior atraso do aviso na sondagem a cada 20 ticks.
        double reaction=worstApproach/3.5+1+.95;
        check(reaction>4 && reaction<8,"ampliação precisa cobrir o contorno no modelo adotado");
    }

    private static MiningRound round(long end) {
        return new MiningRound("janela",0,0,end,128,1,1,Map.of(),-1,0,false,"",0);
    }

    private static void offers() {
        var event=new MineDynamics(MineLayout.Mine.IRON,0,0);
        int firstWarning=160,firstActive=320,pulseEnd=560;
        for(int delay=0;delay<20;delay++){
            var seen=event.state(firstWarning+delay);
            long now=(firstWarning+delay)*50L;
            check(seen.phase()==MineDynamics.Phase.WARNING && seen.secondsRemaining()==8,
                    "aviso alcançado em qualquer alinhamento da sondagem");
            long minimumEnd=firstActive*50L+12_000;
            check(new FerroUnstableVein("janela").offered(round(minimumEnd),now,seen),"limite exato durante aviso");
            check(!new FerroUnstableVein("janela").offered(round(minimumEnd-1),now,seen),
                    "override curto não promete estabilização sem reservar volta");
            check(new FerroUnstableVein("janela").accept(round(180_000),now,firstWarning+delay,seen),
                    "o convite visível no aviso é aceito");
        }
        int lastOffer=pulseEnd-160;
        var vein=new FerroUnstableVein("janela");
        var at=event.state(lastOffer);
        check(at.secondsRemaining()==8 && event.state(lastOffer+1).secondsRemaining()==8,
                "apresentação ainda arredonda na borda");
        check(vein.offered(round(180_000),lastOffer*50L,at)
                && !vein.offered(round(180_000),(lastOffer+1)*50L,event.state(lastOffer+1)),
                "não promete oito segundos de pulso se restarem só 159 ticks");
        var lateNotice=event.state(firstWarning+19);
        check(vein.accept(round(180_000),8950,firstWarning+19,lateNotice)
                && !vein.expire(pulseEnd-1) && vein.expire(pulseEnd),
                "pulso encerra no tick certo, não 19 ticks depois por arredondamento");
    }

    public static void main(String[] args) {
        schedules();
        routes();
        offers();
        System.out.println("Dinâmica: oito ciclos comparados, opt-in e expiração do Ferro no tick real.");
    }
}
