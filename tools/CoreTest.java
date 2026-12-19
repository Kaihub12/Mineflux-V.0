import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.CollectionVisuals;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.ToolModule;
import br.com.mineflux.core.MiningPattern;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.NexusSnapshots;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.NexusMotion;
import br.com.mineflux.core.NexusRotors;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.MiningFrenzy;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.RiftPulse;
import java.io.PrintWriter;
import java.util.*;

/** Testes do núcleo puro. Uso: tools/test.sh [arquivo-de-dump] */
public class CoreTest {
    static final Map<String, String> W = new HashMap<>();
    static String key(int x, int y, int z) { return x + "," + y + "," + z; }
    static String at(int x, int y, int z) { return W.getOrDefault(key(x, y, z), "minecraft:air"); }
    static boolean air(int x, int y, int z) { return at(x, y, z).equals("minecraft:air"); }
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    static boolean standable(int x, int z) {
        int y = HubLayout.FLOOR + 1;
        return !air(x, y - 1, z) && air(x, y, z) && air(x, y + 1, z);
    }

    static void reactor() {
        int f = HubLayout.FLOOR;
        for (int h : new int[]{5, 6, 24, 25}) check(air(0, f+h, 0), "vão de suspensão "+h);
        check(at(0,f+4,0).equals("mineflux:flux_core_block"),"polo do núcleo");
        var frames=new HashSet<Integer>();
        for(int t=0;t<120;t++){
            int[] count={0}, hash={1}, visible={0}, pulses={0};
            float[] extents={Float.MAX_VALUE,-Float.MAX_VALUE};
            var spawn=HubLayout.SPAWN;
            double ex=spawn.x()+.5,ey=spawn.y()+1.62,ez=spawn.z()+.5;
            br.com.mineflux.core.LivingCore.draw(t,(x,y,z,c)->{
                check(Math.hypot(x-.5,z-.5)<5.6 && y>=f+7 && y<f+28,"malha fora da câmara");
                count[0]++;
                hash[0]=31*hash[0]+Float.hashCode(y);
                extents[0]=Math.min(extents[0],y);extents[1]=Math.max(extents[1],y);
                if ((c>>16&255)>190 && (c>>8&255)>140) pulses[0]++;
                boolean unobstructed=true;
                for(int step=1;step<=64;step++){
                    double u=step/64.;
                    if(!air((int)Math.floor(ex+(x-ex)*u),(int)Math.floor(ey+(y-ey)*u),(int)Math.floor(ez+(z-ez)*u))){
                        unobstructed=false;
                        break;
                    }
                }
                if(unobstructed) visible[0]++;
            });
            check(count[0]==728,"o pulso não deve adicionar vértices");
            check(extents[1]-extents[0]>=18.9,"fenda pequena demais para ler do spawn");
            check(pulses[0]>=20 && pulses[0]<=90,"o pulso deve destacar só a fissura");
            check(visible[0]*10>=count[0]*9,"alguma pinça oculta a fenda vista do spawn");
            frames.add(hash[0]);
        }
        check(frames.size()>100,"levitação congelada");
        riftPulse();
        check(at(-104,f+20,16).equals("minecraft:ochre_froglight"),"coletor da fundição");
        check(at(30,f+11,51).equals("minecraft:tinted_glass"),"lanternim da marquise da Doca");
        check(at(60,f+28,54).equals("minecraft:ochre_froglight")
                && at(37,f+12,49).equals("minecraft:raw_iron_block"),"farol e carga suspensa do guindaste da Doca");
        for(int z=35;z<=60;z++)
            check(standable(43,z),"pátio central do Mercado sem degrau "+z);
        check(java.util.stream.IntStream.rangeClosed(15,40).anyMatch(h -> !air(0,f+h,-108)),"crista atrás da ponte norte");
        for(int z=24;z<=37;z++)for(int x=-2;x<=2;x++)
            check(standable(x,z),"faixa central da nova chegada "+x+","+z);
        for(int x=-7;x<=7;x++)for(int z=24;z<=39;z++)for(int h=4;h<=14;h++)
            check(!at(x,f+h,z).contains("chain"),"tirante alto voltou à praça "+x+","+z);
        for(int side:new int[]{-4,4})for(int x:new int[]{39,45,51}){
            check(at(x,f+3,side).equals("minecraft:chain"),"tirante da enseada leste "+x+","+side);
            check(standable(x,0),"eixo do Terminal livre sob os tirantes "+x);
        }
        check(!air(-6, f+36, -3) && !air(7, f+34, 2), "duas cabeças em alturas distintas");
        check(at(-14, f+22, -3).equals("minecraft:ochre_froglight"), "junta da pinça oeste");
        check(at(14, f+19, 8).equals("minecraft:ochre_froglight"), "junta da pinça leste");
        for(int d:new int[]{-13,13}){
            check(air(0,f+26,d) && air(d,f+26,0),"não recriar o anel horizontal v30");
        }
        check(air(19,f+21,0)&&air(0,f+40,19),"arcos antigos ausentes");
        for (int z = 6; z <= 22; z++) for (int h = 7; h <= 23; h++)
            check(air(0, f+h, z), "vista do cristal obstruída a partir do spawn");
        check(NexusMotion.TRACKS.stream().noneMatch(t -> t.name().startsWith("reactor_")),
                "órbita na praça");
        check(NexusRotors.ALL.stream().noneMatch(r -> r.id().startsWith("reactor_")),
                "rotor na praça");

        int lights = 0;
        var luminous = Set.of("mineflux:flux_conduit", "mineflux:flux_arcane_lamp", "mineflux:flux_core_block",
                "minecraft:lantern", "minecraft:sea_lantern");
        for (int x = -21; x <= 21; x++) for (int z = -21; z <= 21; z++) {
            double radius = Math.hypot(x, z);
            if (radius > 21) continue;
            if (radius >= 14) check(standable(x, z), "circulação da praça");
            for (int y = f; y <= HubLayout.CEIL; y++) {
                if (luminous.contains(at(x, y, z))) lights++;
            }
        }
        check(lights < 160, "excesso de blocos luminosos no reator e piso");
    }

    static void riftPulse() {
        double far=RiftPulse.END_RADIUS*RiftPulse.END_RADIUS;
        var spawn=HubLayout.SPAWN;
        double radius=spawn.x()*spawn.x()+spawn.z()*spawn.z();
        double floor=spawn.y()-HubLayout.FLOOR;
        check(RiftPulse.influence(radius,floor,3,true)==1,"o ponto de chegada deve perceber o efeito");
        check(RiftPulse.influence(radius,floor,1,true)==.44,"perfil médio reduz o pulso");
        check(RiftPulse.influence(radius,floor,0,true)==0 && RiftPulse.influence(radius,floor,3,false)==0,
                "intensidade zero ou movimento desligado não produzem pulso");
        check(RiftPulse.influence(far,floor,3,true)==0 && RiftPulse.influence(radius,22,3,true)==0,
                "o pulso não vaza para longe nem para andares acima");
        for(double r=RiftPulse.FADE_RADIUS+1;r<=RiftPulse.END_RADIUS;r++)
            check(RiftPulse.influence(r*r,floor,3,true)<RiftPulse.influence((r-1)*(r-1),floor,3,true),
                    "atenuação contínua de alcance");

        check(RiftPulse.sample(35,.18)>RiftPulse.sample(35,.84)
                && RiftPulse.sample(58,.84)>RiftPulse.sample(58,.18),"crista deve subir pela fissura");
        for(int i=0;i<=10;i++){
            double h=i/10.;
            check(RiftPulse.sample(0,h)==0 && RiftPulse.sample(120,h)==0 && RiftPulse.sample(103,h)==0,
                    "repouso sem salto entre ciclos");
            for (int t=0;t<RiftPulse.PERIOD;t++){
                double a=RiftPulse.sample(t,h),b=RiftPulse.sample(t+1,h);
                check(a>=0 && a<=1 && Math.abs(b-a)<.20,"envoltória do pulso fora dos limites suaves");
            }
        }

        var arrival=new RiftPulse.Arrival();
        arrival.update(10,far,floor,3,true);
        check(arrival.phase(20,0)==0,"longe não arma a cena");
        arrival.update(100,radius,floor,3,true);
        check(arrival.phase(142,.25)==42.25 && arrival.phase(220,0)==0,"onda local cíclica após a chegada");
        double edge=RiftPulse.FADE_RADIUS+5;
        arrival.update(143,edge*edge,floor,3,true);
        check(arrival.phase(144,0)==44,"atravessar faixa suave não reinicia");
        arrival.update(150,far,floor,3,true);
        arrival.update(160,radius,floor,3,true);
        check(arrival.phase(165,0)==5,"pode repetir ao voltar");
        arrival.update(166,radius,floor,3,false);
        check(arrival.phase(167,0)==0,"desligar movimento limpa o pulso anterior");

        // A fase do pulso não modifica a malha estática nos modos sem efeitos.
        List<Integer> rest=new ArrayList<>(), disabled=new ArrayList<>(), active=new ArrayList<>();
        br.com.mineflux.core.LivingCore.draw(30,0,0,(x,y,z,c)->rest.add(Objects.hash(x,y,z,c)));
        br.com.mineflux.core.LivingCore.draw(30,45,0,(x,y,z,c)->disabled.add(Objects.hash(x,y,z,c)));
        br.com.mineflux.core.LivingCore.draw(30,45,1,(x,y,z,c)->active.add(Objects.hash(x,y,z,c)));
        check(rest.equals(disabled) && !rest.equals(active) && rest.size()==active.size(),
                "mudança de fase apenas com força positiva e sem ampliar custo de vértices");
    }

    static void training(){
        var cosmic=new br.com.mineflux.core.TrainingSession(Gear.INDUSTRIAL,1,List.of(FluxCard.TIME),42);
        check(cosmic.activate(ActivePowers.Slot.CARD,17)>0&&cosmic.blocked(),"sacrifício bloqueia treino");
        check(cosmic.mine(17)==0,"não coleta no sacrifício");
        for(int i=0;i<200;i++)cosmic.advance();
        check(!cosmic.blocked()&&cosmic.cosmicPhase()!=br.com.mineflux.core.CosmicSacrifice.Phase.READY,"fase cósmica avança");
        for(int i=0;i<600;i++)cosmic.advance();
        check(cosmic.cosmicPhase()==br.com.mineflux.core.CosmicSacrifice.Phase.SPENT,"fase cósmica encerra");
        for(int i=0;i<br.com.mineflux.core.TrainingSession.COUNT;i++)check(br.com.mineflux.core.TrainingArena.target(br.com.mineflux.core.TrainingArena.x(i),br.com.mineflux.core.TrainingArena.y(i),br.com.mineflux.core.TrainingArena.Z)==i,"alvo único");
        check(br.com.mineflux.core.TrainingArena.target(0,65,0)==-1,"fora da arena");
        check(br.com.mineflux.core.TutorialGuide.step(null,false,1,0)==br.com.mineflux.core.TutorialGuide.Step.COMPLETE,"aguarda sincronização");
        check(br.com.mineflux.core.TutorialGuide.step(MiningRound.EMPTY,true,1,0)==br.com.mineflux.core.TutorialGuide.Step.COMPLETE,"não manda voltar ao portal durante sincronização da mina");
        check(br.com.mineflux.core.TutorialGuide.step(MiningRound.EMPTY,false,1,0)==br.com.mineflux.core.TutorialGuide.Step.VISIT_PORTAL,"guia inicial");
        check(br.com.mineflux.core.TutorialGuide.step(MiningRound.EMPTY,false,3,0)==br.com.mineflux.core.TutorialGuide.Step.COMPLETE,"guia encerra");
        var a=new br.com.mineflux.core.TrainingSession(Gear.VOLCANIC,5,List.of(FluxCard.FRACTURE,FluxCard.DUPLICATION),42);
        var b=new br.com.mineflux.core.TrainingSession(Gear.VOLCANIC,5,List.of(FluxCard.FRACTURE,FluxCard.DUPLICATION),42);
        check(a.mine(-1)==0&&a.mine(35)==0,"alvo inválido");
        check(a.mine(17)>1&&b.mine(17)>1,"área de treino");
        check(a.drops().equals(b.drops())&&a.estimate()==b.estimate(),"treino reproduzível");
        check(a.mine(17)==0,"sem coleta duplicada");
        a.refill();check(a.activate(ActivePowers.Slot.TOOL,17)>0,"poder de ferramenta");
        check(a.activate(ActivePowers.Slot.TOOL,0)==0,"recarga respeitada");
        check(a.estimate()>0&&a.energy()<=100,"resultado virtual limitado");
        var fresh=new br.com.mineflux.core.TrainingSession(Gear.INDUSTRIAL,1,List.of(),42);
        check(fresh.mined()==0&&fresh.base()==0&&fresh.energy()==40&&fresh.drops().isEmpty(),"isolamento e reset");
        for(var gear:Gear.values())for(var c:FluxCard.values()){
            var trial=new br.com.mineflux.core.TrainingSession(gear,5,List.of(c),1);
            check(trial.mine(17)>0&&trial.estimate()>0,"catálogo treino");
        }
    }

    /** Checa um jogador de dois blocos, sem saltar, voar nem pisar no minério regenerável. */
    static void groundRoute(MineLayout.Mine mine, Map<String,String> room) {
        record Cell(int x,int z) {}
        String air="minecraft:air";
        int ox=mine.originX(),f=MineLayout.FLOOR,pit=MineLayout.PIT,wall=MineLayout.ROOM;
        var spawn=mine.spawn();
        var open=new ArrayDeque<Cell>();
        var seen=new HashSet<Cell>();
        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
        open.add(new Cell(spawn.x(),spawn.z()));
        while(!open.isEmpty()) {
            var a=open.remove();
            int edge=Math.max(Math.abs(a.x()-ox),Math.abs(a.z()));
            if(edge<=pit || edge>=wall || seen.contains(a)) continue;
            if(air.equals(room.getOrDefault(key(a.x(),f,a.z()),air)) ||
                    !air.equals(room.get(key(a.x(),f+1,a.z()))) ||
                    !air.equals(room.get(key(a.x(),f+2,a.z())))) continue;
            seen.add(a);
            for(var d:dirs) open.add(new Cell(a.x()+d[0],a.z()+d[1]));
        }
        for(int dx=-1;dx<=1;dx++)
            check(seen.contains(new Cell(ox+dx,wall-2)) && MineLayout.onExit(mine,ox+dx,f+1,wall-2),
                    "não há rota plana até a saída "+dx+" em "+mine);
        for(int side:new int[]{-1,1}) {
            int z=side*pit, landing=z+side;
            check(seen.contains(new Cell(ox,landing)), "patamar da escada inacessível "+side+" em "+mine);
            check(air.equals(room.get(key(ox,f+1,z))) && air.equals(room.get(key(ox,f+2,z))),
                    "topo da escada obstruído "+side+" em "+mine);
            String expected="minecraft:ladder[facing="+(side<0?"south":"north")+"]";
            for(int y=f-MineLayout.DEPTH+1;y<=f;y++)
                check(expected.equals(room.get(key(ox,y,z))) && !air.equals(room.getOrDefault(key(ox,y,landing),air)),
                        "degrau ou encosto inválido, lado "+side+", Y="+y+" em "+mine);
        }
    }

    static void blockIds(Collection<String> states,String region) {
        for(String state:new HashSet<>(states)){
            int properties=state.indexOf('[');
            String id=properties<0?state:state.substring(0,properties);
            check(id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"),"ID de bloco inválido em "+region+": "+state);
        }
    }

    static void mines() {
        double last = 0;
        for (var mine : MineLayout.Mine.values()) {
            Map<String, String> m = new HashMap<>();
            HubLayout.Sink sink = (x, y, z, b) -> m.put(key(x, y, z), b);
            MineLayout.buildRoom(mine, sink);
            Map<String, String> pit = new HashMap<>();
            MineLayout.fillPit(mine, 42, (x, y, z, b) -> {
                check(MineLayout.isMineable(mine, x, y, z), "minério fora do poço");
                pit.put(key(x, y, z), b);
            });
            check(pit.size() == 17 * 17 * 12 - 2 * 12, "poço incompleto: " + pit.size());
            m.putAll(pit);
            groundRoute(mine,m);
            if(mine==MineLayout.Mine.COSMIC)
                check(pit.containsValue("minecraft:nether_quartz_ore") && !pit.containsValue("minecraft:quartz_ore"),
                        "a Cósmica precisa gerar o minério de quartzo válido do Nether");
            int ox = mine.originX();
            var theme=br.com.mineflux.core.MineTheme.of(mine);
            check(m.get(key(ox+14,MineLayout.FLOOR+4,3)).equals(theme.light),"iluminação temática "+mine);
            check(m.get(key(ox+12,MineLayout.FLOOR,3)).equals(theme.light),"sinalização de piso "+mine);
            check(MineLayout.ROOM==14 && MineLayout.SCENIC_ROOM==20 &&
                    MineLayout.SCENIC_CEIL==MineLayout.FLOOR+37,"câmara ampliada sem mudar área de jogo");
            int openings=0, sculpture=0;
            for(int dx=-13;dx<=13;dx++)for(int dz=-13;dz<=13;dz++){
                if("minecraft:air".equals(m.get(key(ox+dx,MineLayout.CEIL,dz))))openings++;
            }
            for(int dx=-18;dx<=18;dx++)for(int dz=-18;dz<=18;dz++)for(int y=MineLayout.CEIL+1;y<MineLayout.SCENIC_CEIL;y++){
                if(!"minecraft:air".equals(m.get(key(ox+dx,y,dz))))sculpture++;
            }
            check(openings>170,"teto antigo não pode fechar a vista "+mine);
            check(sculpture>=30,"marco não sobe acima do teto antigo "+mine+": "+sculpture);
            for(int dx=-MineLayout.ROOM;dx<=MineLayout.ROOM;dx++)for(int dz=-MineLayout.ROOM;dz<=MineLayout.ROOM;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=MineLayout.ROOM)continue;
                check("mineflux:steel_casing".equals(m.get(key(ox+dx,MineLayout.FLOOR+1,dz))) &&
                        theme.glass.equals(m.get(key(ox+dx,MineLayout.FLOOR+2,dz))),"guarda-corpo descontínuo "+mine);
            }
            var sp = mine.spawn();
            check(MineLayout.mineAt(ox - 20) == mine && MineLayout.mineAt(ox + 20) == mine, "mineAt");
            check(!m.get(key(sp.x(), sp.y() - 1, sp.z())).equals("minecraft:air")
                    && m.get(key(sp.x(), sp.y(), sp.z())).equals("minecraft:air"), "spawn " + mine);
            check(!MineLayout.onExit(mine, sp.x(), sp.y(), sp.z()), "spawn na saída");
            check(m.get(key(ox, MineLayout.FLOOR + 1, MineLayout.ROOM - 2)).equals("minecraft:air"), "saída obstruída");
            // nada escapa da câmara: caminhar pelo ar a partir do spawn fica dentro dos limites
            Set<String> seen = new HashSet<>();
            Deque<int[]> q = new ArrayDeque<>();
            q.add(new int[] {sp.x(), sp.y(), sp.z()});
            while (!q.isEmpty()) {
                int[] p = q.poll();
                if (!m.getOrDefault(key(p[0], p[1], p[2]), "minecraft:air").equals("minecraft:air")) continue;
                if (!seen.add(key(p[0], p[1], p[2]))) continue;
                check(Math.abs(p[0] - ox) < MineLayout.SCENIC_ROOM && Math.abs(p[2]) < MineLayout.SCENIC_ROOM
                        && p[1] < MineLayout.SCENIC_CEIL && p[1] > 52, "vazamento " + mine);
                for (int[] d : new int[][] {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}})
                    q.add(new int[] {p[0] + d[0], p[1] + d[1], p[2] + d[2]});
            }
            double value = 0;
            for (String b : pit.values()) {
                if (b.equals("minecraft:ancient_debris")) {
                    value += Economy.PRICES.getOrDefault("minecraft:ancient_debris", 0L);
                    continue;
                }
                String ore = b.replace("deepslate_", "").replace("minecraft:", "");
                if (!ore.endsWith("_ore")) continue;
                String drop = switch (ore.replace("_ore", "")) {
                    case "iron" -> "raw_iron"; case "gold" -> "raw_gold"; case "copper" -> "raw_copper";
                    case "lapis" -> "lapis_lazuli"; case "nether_quartz" -> "quartz"; default -> ore.replace("_ore", "");
                };
                Long price = Economy.PRICES.get("minecraft:" + drop);
                check(price != null, "minério sem preço: " + b);
                value += price;
            }
            check(value > last, "mina mais cara deve render mais: " + mine);
            last = value;
            check(mine.unlockedBy(0) == (mine.unlockCost == 0), "bloqueio inicial");
            check(mine.unlockedBy(1 << mine.ordinal()), "desbloqueio");
            blockIds(m.values(),"mina "+mine);
            MINE_DUMP.add(m);
        }
    }

    static final List<Map<String, String>> MINE_DUMP = new ArrayList<>();

    static void dynamicMines() {
        var crystal = new MineDynamics(MineLayout.Mine.CRYSTAL, 100, 0);
        check(crystal.state(100).phase() == MineDynamics.Phase.WARNING
                && crystal.state(100).secondsRemaining() == 4, "aviso da ressonância");
        check(crystal.state(180).phase() == MineDynamics.Phase.ACTIVE
                && crystal.state(180).secondsRemaining() == 12, "janela da ressonância");
        check(crystal.state(420).phase() == MineDynamics.Phase.WAITING
                && crystal.state(420).secondsRemaining() == 44, "recarga da ressonância");
        check(crystal.state(1300).zone() == 1, "zona de cristal alterna por ciclo");

        var magma = new MineDynamics(MineLayout.Mine.MAGMA, 50, 0);
        check(magma.state(770).phase() == MineDynamics.Phase.WARNING
                && magma.state(770).secondsRemaining() == 4, "aviso térmico");
        check(magma.state(850).phase() == MineDynamics.Phase.ACTIVE
                && magma.state(850).secondsRemaining() == 12, "janela de calor");
        check(magma.state(1090).phase() == MineDynamics.Phase.WAITING
                && magma.state(1090).secondsRemaining() == 44, "intervalo após calor");
        check(magma.state(1250).zone() == 1, "zona de magma alterna por ciclo");

        check(MineDynamics.zoneAt(-5, -5) == 0
                && MineDynamics.zoneAt(5, -5) == 1
                && MineDynamics.zoneAt(-5, 5) == 2
                && MineDynamics.zoneAt(5, 5) == 3, "quadrantes da mina");
        check(MineDynamics.zoneAt(0, -5) == -1
                && MineDynamics.zoneAt(9, 5) == -1, "corredores neutros");
        check(crystal.breakSpeedMultiplier(-5, -5, 180) == 1.20
                && crystal.breakSpeedMultiplier(5, -5, 180) == 1.0, "bônus apenas no veio ativo");
        check(magma.breakSpeedMultiplier(-5, -5, 850) == 0.85
                && magma.breakSpeedMultiplier(5, -5, 850) == 1.0, "calor apenas na zona ativa");
        for(var mine:MineLayout.Mine.values()){
            var theme=br.com.mineflux.core.MineTheme.of(mine);
            var event=new MineDynamics(mine,100,0);
            long warning=100+theme.warningAt, active=warning+MineDynamics.WARNING_TICKS;
            check(event.state(warning).phase()==MineDynamics.Phase.WARNING,"aviso "+mine);
            check(event.state(active).phase()==MineDynamics.Phase.ACTIVE,"evento "+mine);
            check(event.breakSpeedMultiplier(-5,-5,active)==theme.multiplier,"multiplicador "+mine);
            check(event.breakSpeedMultiplier(5,5,active)==1.0,"fora da zona "+mine);
            check(event.state(active+MineDynamics.ACTIVE_TICKS).phase()==MineDynamics.Phase.WAITING,"fim evento "+mine);
        }
        var isolated = new MineDynamics(MineLayout.Mine.CRYSTAL, 100, 1);
        check(crystal.state(100).zone() != isolated.state(100).zone(), "fases isoladas por câmara");
    }

    static void rounds() {
        var open = new MiningRound("first", 1, 1000, 11000, 5, 1.25, 1.20,
                Map.of(), -1, 0, false, "", 0);
        check(open.active() && open.secondsLeft(1001) == 10 && open.secondsLeft(11000) == 0,
                "cronômetro arredonda para cima até o prazo");
        check(open.collect(Map.of("minecraft:diamond", 1), 11000) == open, "coleta no prazo expirado");
        check(open.collect(Map.of("minecraft:stone", 99), 1001) == open, "entulho na mochila");
        var first = open.collect(Map.of("minecraft:raw_iron", 3), 8000);
        var full = first.collect(Map.of("minecraft:diamond", 4), 10999);
        check(open.used() == 0 && first.used() == 3 && full.used() == 5, "capacidade e estado imutável");
        check(full.resources().get("minecraft:diamond") == 2, "quantidade recortada pela capacidade");
        check(full.collect(Map.of("minecraft:coal", 1), 10999) == full, "mochila cheia");
        var result = full.finish(60000, Map.of("minecraft:raw_iron", 6L, "minecraft:diamond", 60L));
        check(result.duration() == 10 && result.payout() == 207 && result.pending(), "término com cotação");
        check(result.finish(61000, Map.of()) == result, "recibo congelado");
        check(result.collect(Map.of("minecraft:coal", 1), 4000) == result, "coleta em rodada encerrada");
        check(result.sell("old") == result && open.sell("first") == open, "venda obsoleta ou antes do fim");
        var sold = result.sell("first");
        check(sold.sold() && !sold.pending() && sold.sell("first") == sold
                && sold.resources().equals(result.resources()), "venda única preserva recibo");
        var empty = open.finish(3000, Economy.PRICES);
        check(empty.duration() == 2 && !empty.pending(), "saída antecipada sem minério permite repetir");
        var disconnected = first.finish(8250, Economy.PRICES);
        check(disconnected.pending() && disconnected.duration() == 7 && disconnected.used() == 3,
                "saída antecipada preserva recursos");
    }

    static void ferroVein() {
        var prices = Economy.PRICES;
        var round = new MiningRound("ferro-veia", 0, 0, 30_000, 10, 2, 3,
                Map.of("minecraft:raw_iron", 2), -1, 0, false, "", 0);
        var warning = new MineDynamics.State(0, MineDynamics.Phase.WARNING, 4);
        var pulse = new MineDynamics.State(0, MineDynamics.Phase.ACTIVE, 12);
        var waiting = new MineDynamics.State(0, MineDynamics.Phase.WAITING, 20);
        var anotherZone = new MineDynamics.State(1, MineDynamics.Phase.ACTIVE, 12);
        var vein = new br.com.mineflux.core.FerroUnstableVein(round.id());
        var exit = br.com.mineflux.core.FerroUnstableVein.End.PHYSICAL_EXIT;
        var neutral = br.com.mineflux.core.FerroUnstableVein.End.OTHER;
        check(!vein.offered(round, 0, waiting) && !vein.offered(round, 18_001, warning)
                && !vein.offered(round, 0, new MineDynamics.State(0, MineDynamics.Phase.ACTIVE, 7)),
                "veia não surge fora da janela ou sem tempo");
        var full = round.collect(Map.of("minecraft:raw_iron", 100), 10);
        check(!vein.offered(full, 0, warning), "veia não é ofertada com mochila cheia");
        var crystal = new MiningRound("ferro-veia", 1, 0, 30_000, 10, 1, 1, Map.of(), -1, 0, false, "", 0);
        check(!vein.offered(crystal, 0, warning), "desafio exclusivo do Ferro");
        check(vein.accept(round, 1_000, 240, warning) && !vein.accept(round, 1_001, 241, warning),
                "opt-in aceito apenas uma vez");
        check(!vein.announcePulse(warning) && !vein.announcePulse(anotherZone)
                && vein.announcePulse(pulse) && !vein.announcePulse(pulse),
                "aceitar antes do pulso instrui uma vez, só quando abre na zona certa");
        var direct = new br.com.mineflux.core.FerroUnstableVein(round.id());
        check(direct.accept(round, 1_000, 320, pulse) && !direct.announcePulse(pulse),
                "aceitar no pulso já informa a ação inicial sem duplicar o aviso");
        var firstHit = new br.com.mineflux.core.FerroUnstableVein(round.id());
        check(firstHit.accept(round, 1_000, 240, warning)
                && firstHit.ore(round, round.id(), 4_000, 320, pulse, -5, -5, 41L, true, 1)
                && !firstHit.announcePulse(pulse), "aviso atrasado não substitui avanço de uma coleta");
        check(!vein.ore(round, round.id(), 3_000, 300, warning, -5, -5, 1L, true, 1)
                && !vein.ore(round, "obsoleto", 4_000, 320, pulse, -5, -5, 1L, true, 1)
                && !vein.ore(round, round.id(), 4_000, 320, anotherZone, -5, -5, 1L, true, 1)
                && !vein.ore(round, round.id(), 4_000, 320, pulse, 5, -5, 1L, true, 1)
                && !vein.ore(round, round.id(), 4_000, 320, pulse, -5, -5, 1L, false, 1)
                && !vein.ore(round, round.id(), 4_000, 320, pulse, -5, -5, 1L, true, 0),
                "veia recusa aviso, evento velho, outra zona, coleta derivada ou sem espaço");
        check(vein.ore(round, round.id(), 4_000, 320, pulse, -5, -5, 1L, true, 20)
                && vein.progress() == 1
                && !vein.ore(round, round.id(), 4_100, 322, pulse, -5, -5, 1L, true, 20),
                "cada bloco manual vale um e a mesma posição não repete");
        check(vein.ore(round, round.id(), 4_200, 324, pulse, -5, -6, 2L, true, 1), "dois blocos estabilizam");
        long reward = vein.finish(round, 29_999, exit);
        check(reward == 24 && vein.finish(round, 29_999, exit) == 0, "extra fixo pago uma vez pela saída");
        var ordinary = round.finish(29_999, prices);
        var paid = round.finish(29_999, prices, reward);
        check(paid.payout() == ordinary.payout() + 24 && paid.exitBonus() == 24
                && paid.resources().equals(round.resources()) && paid.finish(29_999, prices, reward) == paid,
                "extra não vira minério e não usa multiplicadores nem repete");
        check(round.finish(round.endsAt(), prices, reward).payout() == ordinary.payout(), "prazo protege também o recibo");
        var changed = Map.of("minecraft:raw_iron", 1L);
        check(ordinary.baseValue(changed) < ordinary.baseValue(prices) && ordinary.exitBonus() == 0
                && paid.exitBonus() == 24 && paid.sell(round.id()).exitBonus() == 24,
                "recibos legados ou vendidos não inferem adicional de uma cotação nova");
        var saturated = round.finish(29_999, Map.of("minecraft:raw_iron", Long.MAX_VALUE), 24);
        check(saturated.payout() == Long.MAX_VALUE && saturated.exitBonus() == 0,
                "só a parte efetivamente creditada aparece no recibo");
        check(round.finish(29_999, prices, 999).exitBonus() == 24
                && crystal.finish(29_999, prices, 24).exitBonus() == 0,
                "recibo protege o teto e a mina permitida mesmo sem o serviço");

        for(var kind:new br.com.mineflux.core.FerroUnstableVein.End[]{neutral, exit}) {
            var v=new br.com.mineflux.core.FerroUnstableVein(round.id());
            check(v.accept(round, 1_000, 320, pulse), "reinício isolado do caso");
            check(v.ore(round, round.id(), 2_000, 321, pulse, -4, -4, 3L, true, 1)
                    && v.ore(round, round.id(), 2_000, 322, pulse, -4, -5, 4L, true, 1), "trava preparada");
            long at = kind == exit ? round.endsAt() : round.endsAt()-1;
            check(v.finish(round, at, kind)==0 && v.finish(round, round.endsAt()-1, exit)==0,
                    "menu, morte, desconexão ou atraso não creditam, nem em segunda tentativa");
        }
        var expired = new br.com.mineflux.core.FerroUnstableVein(round.id());
        check(expired.accept(round, 1_000, 320, pulse) && expired.expire(560)
                && !expired.accept(round, 3_000, 600, pulse) && expired.finish(round, 5_000, exit)==0,
                "pulso expirado não rearma e não paga");
        System.out.println("Veia instável: opção, zona, prazo, saída e recibo idempotente validados.");
    }

    static void equipment() {
        Set<String> ids = new HashSet<>();
        for (Gear gear : Gear.values()) {
            check(ids.add(gear.id), "ID de equipamento duplicado");
            check(gear.stats(5).speed() > gear.stats(1).speed(), "velocidade evolutiva");
            check(gear.stats(5).payout() > gear.stats(1).payout(), "venda evolutiva");
        }
        check(ids.size() == 6, "catálogo incompleto");
        check(Gear.PLASMA.stats(5).speed() > Gear.INDUSTRIAL.stats(5).speed(), "perfis distintos");
        check(Gear.CRYSTAL.stats(5).fortune() == 3, "Fortuna evolutiva");
        check(Gear.CRYSTAL.bonusCount(4, 1, 0.24) == 5 && Gear.CRYSTAL.bonusCount(4, 1, 0.25) == 4,
                "limiar cristalino");
        check(Gear.QUANTUM.bonusCount(4, 5, 0.31) == 8 && Gear.QUANTUM.bonusCount(4, 5, 0.32) == 4,
                "limiar quântico");
        check(Gear.VOLCANIC.stats(3).radius() == 1 && Gear.VOLCANIC.stats(4).radius() == 2, "raio evolutivo");
        check(Gear.ABYSSAL.stats(1).chainLimit() == 4 && Gear.ABYSSAL.stats(5).chainLimit() == 12, "cadeia evolutiva");

        var empty = GearLoadout.EMPTY;
        check(empty.select(Gear.INDUSTRIAL) == empty, "equipamento sem compra");
        var purchased = empty.advance(Gear.INDUSTRIAL, 0);
        check(purchased.level(Gear.INDUSTRIAL) == 1 && purchased.advance(Gear.INDUSTRIAL, 0) == purchased,
                "compra idempotente");
        var equipped = purchased.select(Gear.INDUSTRIAL);
        check(equipped.active() == Gear.INDUSTRIAL && equipped.advance(Gear.INDUSTRIAL, 1).level(Gear.INDUSTRIAL) == 2,
                "seleção e evolução");
        check(GearMastery.eligible(100, 80, 1_000, 2), "primeira meta de maestria");
        check(!GearMastery.eligible(99, 80, 1_000, 2)
                && !GearMastery.eligible(100, 79, 1_000, 2)
                && !GearMastery.eligible(100, 80, 999, 2), "as três condições são obrigatórias");
        check(!GearMastery.eligible(10_000, 10_000, 1_000_000, 1), "nível inicial não evolui por maestria");
        check(equipped.withLevel(Gear.INDUSTRIAL, 2).level(Gear.INDUSTRIAL) == 2
                && equipped.withLevel(Gear.INDUSTRIAL, 3).level(Gear.INDUSTRIAL) == 1,
                "confirmação usa nível esperado e não permite salto");
        check(Economy.totalMultiplier(2, Economy.totalMultiplier(2, 1)) == 4
                && Economy.totalMultiplier(2, 2, 3) == 12, "composição multiplicativa");

        int chamber = 1024;
        Point origin = new Point(chamber + 1, MineLayout.FLOOR, MineLayout.PIT);
        var area = MiningPattern.area(origin, Axis.Y, 2, p -> MineLayout.isMineable(MineLayout.Mine.IRON,
                p.x() - chamber, p.y(), p.z()));
        check(area.size() == 13 && area.stream().noneMatch(p -> p.z() > MineLayout.PIT
                || (p.x() == chamber && p.z() == MineLayout.PIT)), "área respeita parede e escada");
        check(MiningPattern.area(origin, Axis.X, 1, p -> true).stream().allMatch(p -> p.x() == origin.x()),
                "plano de corte");
        check(!MineLayout.Mine.IRON.generates("mineflux:steel_floor")
                && !MineLayout.Mine.IRON.generates("minecraft:ladder")
                && MineLayout.Mine.IRON.generates("minecraft:iron_ore"), "paleta e decoração");
        Point center = new Point(chamber, 60, 0);
        var vein = Set.of(new Point(chamber + 1, 60, 0), new Point(chamber + 2, 60, 0),
                new Point(chamber + 3, 60, 0), new Point(chamber, 61, 1), new Point(chamber + 256, 60, 0));
        check(MiningPattern.chain(center, 2, vein::contains).equals(
                List.of(new Point(chamber + 1, 60, 0), new Point(chamber + 2, 60, 0))), "cadeia limitada");
        check(MiningPattern.chain(center, 12, vein::contains).size() == 3, "cadeia sem diagonais, saltos ou outra câmara");

        var active = new MiningRound("quantum", 2, 1000, 6000, 4, 2, 2, Map.of(), -1, 0, false,
                Gear.QUANTUM.id, 5);
        var result = active.collect(Map.of("minecraft:diamond", Gear.QUANTUM.bonusCount(3, 5, 0)), 1500)
                .finish(2000, Economy.PRICES).sell("quantum");
        check(result.used() == 4 && result.payout() == 960 && result.toolId().equals(Gear.QUANTUM.id)
                && result.toolLevel() == 5 && result.sold(), "efeito, limite e recibo conservam o equipamento");
    }

    static void arcana() {
        check(FluxCard.values().length==22,"22 Arcanos");
        check(Arrays.stream(FluxCard.values()).filter(c->ActivePower.fromCard(c)!=ActivePower.NONE).count()==11,"11 poderes para raridades superiores");
        check(Arrays.stream(FluxCard.values()).filter(c->c.rarity>=3).map(ActivePower::fromCard).distinct().count()==11,"poderes exclusivos");
        var boon=new br.com.mineflux.core.ArcanaBoon();
        check(boon.start(ActivePower.GREED_PACT,1000)&&boon.yield(1000)==2&&boon.yield(16000)==.75&&boon.yield(31000)==1,"pacto e consequência");
        check(!boon.start(ActivePower.ABUNDANCE,2000)&&boon.start(ActivePower.REBIRTH,31000),"não sobrepõe bênçãos");
        var ores=new HashMap<>(Map.of("minecraft:coal",15));
        boon.applyDrops(ores,32000,()->0);
        check(ores.equals(Map.of("minecraft:coal",3,"minecraft:raw_gold",12)),"transmutação limitada");
        var rng=new java.util.Random(2100);int shadows=0;
        for(int i=0;i<100000;i++)if(rng.nextDouble()<br.com.mineflux.core.ArcanaAspect.SHADOW_CHANCE)shadows++;
        check(shadows>2700&&shadows<3300,"simulação 100 mil aquisições");
        var multi=new CardAlbum(Map.of(),Map.of(),List.of("fracture","star"),3,0,0);
        var active=new ActivePowers(new MiningAttributes(null,0,ProgressionData.EMPTY,multi,null));
        check(active.spend(ActivePowers.Slot.CARD,0)&&active.cycleCard()&&active.card==ActivePower.GUIDING_STAR
                &&active.readyAt(ActivePowers.Slot.CARD)==0&&active.cycleCard()&&active.readyAt(ActivePowers.Slot.CARD)>0,"ciclo mantém recarga independente");
        for(var c:FluxCard.values()) {
            check(!br.com.mineflux.core.ArcanaAspect.description(c).isEmpty(),"Sombra definida: "+c);
            var light=CardAlbum.EMPTY.reveal(c,.03);
            check(light==CardAlbum.EMPTY,"limiar de Luz");
            var dark=light.reveal(c,.0299);
            check(dark.nextShadow()==c && dark.consumeShadow().nextShadow()==null,"Sombra de aquisição e consumo");
            check(dark.reveal(c,0)==dark,"não duplica Sombra pendente");
            var aspect=new br.com.mineflux.core.ArcanaAspect(c);
            aspect.begin(1000);
            check(aspect.active(30999)&&!aspect.active(31000),"prazo da Sombra");
        }
        var wheel=new CardAlbum(Map.of(),Map.of(),List.of("fortune"),3,0,0);
        check(br.com.mineflux.core.ArcanaAspect.wheelSpeed(wheel,0)==1.25
                && br.com.mineflux.core.ArcanaAspect.wheelYield(wheel,30000)==1.25,"ciclos da Roda");
        var evolvedWheel = new CardAlbum(Map.of(),Map.of("fortune",5),List.of("fortune"),3,0,0);
        var duplicateWheel = new CardAlbum(Map.of(),Map.of(),List.of("fortune","fortune"),3,0,0);
        check(br.com.mineflux.core.ArcanaAspect.wheelSpeed(evolvedWheel,0)==1.40
                && br.com.mineflux.core.ArcanaAspect.wheelYield(duplicateWheel,30_000)==1.45
                && br.com.mineflux.core.ArcanaAspect.wheelSpeed(duplicateWheel,30_000)==1
                && br.com.mineflux.core.ArcanaAspect.wheelYield(duplicateWheel,0)==1,
                "evolução/duplicatas da Roda contam sem misturar fases");
        var queue=CardAlbum.EMPTY.reveal(FluxCard.FOOL,0).reveal(FluxCard.TIME,0);
        check(queue.consumeShadow().nextShadow()==FluxCard.TIME,"fila preserva próximas sombras");
        check(FluxCard.TIME.rarity==6 && Arrays.stream(FluxCard.values()).filter(c->c.rarity==6).count()==1,"Enforcado é a única Cósmica");
        check(FluxCard.INFINITE.rarity==5 && FluxCard.OVERLOAD.rarity==2,"redistribuição preserva sete faixas");
        for (var c : FluxCard.values()) if (c.rarity<3) check(ActivePower.fromCard(c)==ActivePower.NONE,"raridade baixa é passiva");
        var cosmic = new br.com.mineflux.core.CosmicSacrifice();
        check(cosmic.start(1000,.03) && cosmic.blocked(10999) && !cosmic.start(1001,.5),"sacrifício único");
        check(cosmic.advance(11000)==30000 && cosmic.advance(11000)==0 && cosmic.freezeRemaining(11000)==30000,"luz estende uma vez");
        check(cosmic.yieldFactor(11000)==3 && cosmic.yieldFactor(41000)==1,"triplica só no período");
        var shadow = new br.com.mineflux.core.CosmicSacrifice();
        check(shadow.start(1000,.029) && shadow.advance(11000)==0 && shadow.yieldFactor(11000)==.5,"sombra sem extensão");
        check(br.com.mineflux.core.CosmicSacrifice.scale(3,.5,.4)==2 && br.com.mineflux.core.CosmicSacrifice.scale(3,.5,.6)==1,"arredondamento probabilístico");
        var timer = new MiningRound("cosmic",0,1000,60000,100,1,1,Map.of(),-1,0,false,"",0);
        check(timer.extend(30000).endsAt()==90000 && timer.extend(30000).id().equals(timer.id()),"extensão preserva identidade");
        var numbers=new HashSet<Integer>(); var ids=new HashSet<String>();
        for(var card:FluxCard.values()){
            check(numbers.add(card.arcanaNumber())&&card.arcanaNumber()>=0&&card.arcanaNumber()<=21,"numeração única");
            check(ids.add(card.id())&&FluxCard.byId(card.id())==card,"ID persistente");
            var bought=CardAlbum.EMPTY.change(CardAlbum.Action.BUY,card,100000,0,n->0).album();
            var equipped=bought.change(CardAlbum.Action.EQUIP,card,0,bought.revision(),n->0).album();
            check(equipped.owned(card)==1&&equipped.equipped(card)==1,"compra e deck: "+card);
            check(card.factor(5)>card.factor(1),"evolução: "+card);
        }
        for(int rarity=0;rarity<7;rarity++){
            double sum=0;for(var card:FluxCard.values())sum+=CardAlbum.EMPTY.firstOfferChance(card,rarity);
            check(Math.abs(sum-1)<1e-9,"probabilidades da primeira oferta");
            double inclusion=0;for(var card:FluxCard.values())inclusion+=CardAlbum.EMPTY.offerChance(card,rarity);
            check(Math.abs(inclusion-3)<1e-9,"três ofertas distintas: soma das inclusões");
            for(var card:FluxCard.values())check(CardAlbum.EMPTY.offerChance(card,rarity)>=CardAlbum.EMPTY.firstOfferChance(card,rarity)-1e-9,"inclusão inclui primeira oferta");
        }
        var legacy=new CardAlbum(Map.of("duplication",2,"triplication",1),Map.of(),List.of("duplication","duplication","triplication"),3,0,0);
        check(legacy.sale()==12&&legacy.owned(FluxCard.DUPLICATION)==2,"save legado e 12x");
        var maxSale=new CardAlbum(Map.of(),Map.of("infinite",5),Collections.nCopies(12,"infinite"),12,0,0);
        var oldCap = new CardAlbum(Map.of(),Map.of(),List.of("overload","triplication","duplication"),3,0,0);
        check(oldCap.sale()==21 && legacy.sale()<oldCap.sale() && oldCap.sale()<maxSale.sale()
                && maxSale.sale()<CardAlbum.SALE_CAP && maxSale.sale()>23.99,"ganhos decrescentes acima de 18×");
        var worseRaw = new CardAlbum(Map.of(),Map.of(),List.of("infinite","triplication"),3,0,0);
        check(worseRaw.sale()==18 && worseRaw.sale()<oldCap.sale(),"18× ainda é produto exato");
        var oldReceipt = new MiningRound("antes",0,0,20000,20,1,1,Map.of(),-1,0,false,"",0,24)
                .collect(Map.of("minecraft:raw_iron",10),1000).finish(2000,Economy.PRICES);
        check(oldReceipt.sell("antes").payout()==1440 && oldReceipt.cardMultiplier()==24,
                "curva nova não rebaixa rodada antiga congelada");
        var pendingShadow=new br.com.mineflux.core.ArcanaAspect(FluxCard.FOOL);
        pendingShadow.begin(1000);
        check(!pendingShadow.settle(2000)&&pendingShadow.settle(31000)&&!pendingShadow.settle(32000),"sombra não some com saída antecipada");
        var seven=new CardAlbum(Map.of(),Map.of(),List.of("fool","death","justice","hermit","judgement","star","hierophant"),7,0,0);
        var drops=new HashMap<>(Map.of("minecraft:coal",2));
        seven.applyDrops(drops,()->0);
        check(drops.values().stream().mapToInt(Integer::intValue).sum()==3 && drops.containsKey("minecraft:raw_gold"),"Louco e Morte, sem recursão");
        var attrs=new MiningAttributes(Gear.INDUSTRIAL,1,ProgressionData.EMPTY,seven,null);
        check(attrs.criticalChance()>.07&&attrs.comboWindow(100)==115,"Justiça e Estrela");
        check(Economy.payout(100,1+seven.boundedBonus(FluxCard.HIEROPHANT,.50))==110,"Hierofante");
        var powers=new ActivePowers(attrs);
        int initial=powers.energy();powers.recharge();
        check(powers.energy()==initial+6&&powers.cost(powers.tool)==powers.tool.energy-1,"Eremita e Julgamento");
        var extreme=new CardAlbum(Map.of(),Map.of("justice",5),Collections.nCopies(12,"justice"),12,0,0);
        check(extreme.boundedBonus(FluxCard.JUSTICE,.20)<=.20,"limite de crítico");
    }

    static void cards() {
        var a=CardAlbum.EMPTY;
        var pack=a.change(CardAlbum.Action.OPEN,FluxCard.TIME,0,0,n->0);
        check(new HashSet<>(pack.revealed()).size()==3 && pack.album().packs()==0
                && pack.album().copies().isEmpty(), "três opções distintas sem premiar antes da escolha");
        var base = new br.com.mineflux.core.MiningAttributes(null, 0, ProgressionData.EMPTY, CardAlbum.EMPTY, null);
        check(base.speed()==1 && base.area()==0 && base.chain()==0 && base.fortuneBonus()==0
                && base.power()==1 && base.criticalChance()==.05 && base.cooldownReduction()==0, "perfil legado neutro");
        for (Gear gear : Gear.values()) {
            var attrs = new br.com.mineflux.core.MiningAttributes(gear, 3, ProgressionData.EMPTY, CardAlbum.EMPTY, null);
            var round = attrs.start("core", 0, 1000, 20, 50, 2, 1.5);
            check(attrs.speed()==gear.stats(3).speed() && round.endsAt()==21000
                    && Math.abs(round.totalMultiplier()-3*gear.stats(3).payout())<1e-8, "composição sem reaplicar equipamento");
        }

        a = pack.album();
        check(a.change(CardAlbum.Action.CHOOSE, FluxCard.DUPLICATION, 0, CardAlbum.EMPTY.revision(), n->0).album()==a,
                "clique de uma revisão anterior não escolhe carta");
        var stands=br.com.mineflux.core.ArcanaPavilion.drawStands();
        for(int i=0;i<stands.size();i++){
            var stand=stands.get(i);
            check(HubLayout.cardStandSlot(stand.x(),stand.y(),stand.z())==i
                    && HubLayout.cardStandSlot(stand.x(),stand.y()+1,stand.z())==i,"pedestal físico");
        }
        check(HubLayout.cardStandSlot(-55,66,-79)==-1,"parede aposentada não sorteia cartas");

        check(a.change(CardAlbum.Action.OPEN,FluxCard.TIME,1000,a.revision(),n->0).album()==a,"sorteio pendente não rerrola");
        check(a.change(CardAlbum.Action.CHOOSE,FluxCard.INFINITE,0,a.revision(),n->0).album()==a,"rejeita carta fora do sorteio");
        a = a.change(CardAlbum.Action.CHOOSE,FluxCard.DUPLICATION,0,a.revision(),n->0).album();
        check(a.pending().isEmpty() && a.owned(FluxCard.DUPLICATION)==1 && a.equipped(FluxCard.DUPLICATION)==1,
                "escolha concede uma carta e equipa automaticamente");
        check(a.change(CardAlbum.Action.CHOOSE,FluxCard.DUPLICATION,0,a.revision(),n->0).album()==a,"repetição não concede cópia");
        check(a.change(CardAlbum.Action.OPEN,FluxCard.TIME,225,a.revision(),n->0).cost()==225,"cobra somente novo sorteio sem pacote");
        for (int i=0;i<3;i++) a=a.change(CardAlbum.Action.BUY,FluxCard.DUPLICATION,10000,a.revision(),n->0).album();
        check(a.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,0,a.revision(),n->0).album()==a,"saldo insuficiente");
        a=a.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,10000,a.revision(),n->0).album();
        for(var card:List.of(FluxCard.DUPLICATION,FluxCard.TRIPLICATION))
            a=a.change(CardAlbum.Action.EQUIP,card,0,a.revision(),n->0).album();
        var resistance = new br.com.mineflux.core.MineralResistance();
        check(br.com.mineflux.core.MineralResistance.integrity("minecraft:iron_ore")==0, "ferro comum vanilla");
        var tool = new br.com.mineflux.core.MiningAttributes(Gear.INDUSTRIAL, 1, ProgressionData.EMPTY, a, null);
        check(resistance.strike(8, 6, tool.power(), tool.criticalChance(), .99).remaining()==4, "golpe parcial");
        check(resistance.strike(9, 6, 1, 0, 0).remaining()==5, "posição independente sem crítico derivado");
        var finalHit = resistance.strike(8, 6, tool.power(), tool.criticalChance(), 0);
        check(finalHit.critical() && finalHit.remaining()==0, "crítico conclui integridade");
        check(resistance.strike(8, 6, 1, 0, 0).remaining()==5, "nova quebra parte da integridade cheia");
        var stacked = new br.com.mineflux.core.MiningAttributes(null, 0, ProgressionData.EMPTY, a, null);
        var frozen = stacked.start("deck", 0, 1000, 10, 20, 2, 1);
        check(frozen.cardMultiplier()==12 && frozen.totalMultiplier()==24, "fatores separados no recibo");
        check(a.sale()==12,"2 × 2 × 3");
        var inventory=new CardAlbum(Map.of("duplication",2,"fortune",1),Map.of(),List.of("duplication","duplication"),3,1,4,List.of("echo","fortune","alchemy"));
        var equipped=inventory.moveToDeck("fortune",0,6,4);
        check(equipped.deck().equals(List.of("fortune","duplication"))&&equipped.owned(FluxCard.DUPLICATION)==2
                &&equipped.pending().equals(inventory.pending()),"troca virtual preserva coleção e sorteio pendente");
        check(inventory.moveToDeck("duplication",0,6,4)==inventory,"não equipa cópia já usada sem excedente");
        check(inventory.moveToDeck("duplication",3,6,4)==inventory,"índice de deck inválido rejeitado");
        check(inventory.moveToDeck("fortune",1,6,3)==inventory,"revisão antiga rejeitada");
        var swapped=inventory.moveToDeck("fortune",0,6,4);
        check(swapped.moveDeck(0,1,5).deck().equals(List.of("duplication","fortune")),"troca direta entre espaços equipados");
        check(swapped.quickToggle("fortune",6,5).deck().equals(List.of("duplication")),"shift clique retira uma equipada");
        check(inventory.clearDeck(4).deck().isEmpty()&&inventory.clearDeck(3)==inventory,"desequipar tudo e validar revisão");
        check(a.change(CardAlbum.Action.EQUIP,FluxCard.DUPLICATION,0,a.revision(),n->0).album()==a,"slots cheios");
        var round=new MiningRound("snapshot",0,0,20000,3,1,1,Map.of(),-1,0,false,"",0,a.sale());
        a=a.change(CardAlbum.Action.EVOLVE,FluxCard.DUPLICATION,10000,a.revision(),n->0).album();
        check(a.owned(FluxCard.DUPLICATION)==3 && a.sale()>12,"evolução com cópia livre");
        var receipt=round.collect(Map.of("minecraft:diamond",4),10).finish(1000,Economy.PRICES);
        check(receipt.payout()==2160 && receipt.sell("snapshot").cardMultiplier()==12,"recibo mantém deck antigo");
        var effects=new CardAlbum(Map.of(),Map.of(),List.of("echo","fortune","alchemy"),3,0,0);
        var drops=new HashMap<>(Map.of("minecraft:coal",2));
        effects.applyDrops(drops,()->0.0);
        check(drops.equals(Map.of("minecraft:diamond",4)),"eco e alquimia uma vez; Fortuna usa ciclos fora da coleta base");
        check(FluxCard.byId("duplication") == FluxCard.DUPLICATION && FluxCard.byId("inexistente") == null, "FluxCard.byId");
        var triple = new MiningRound("triple", 0, 0, 20000, 10, 2.0, 2.0, Map.of(), -1, 0, false, "", 0, 3.0)
                .collect(Map.of("minecraft:diamond", 1), 100)
                .finish(1000, Economy.PRICES);
        check(triple.baseValue(Economy.PRICES) == 60 && triple.totalMultiplier() == 12.0 && triple.payout() == 720,
                "multiplicador 2x2x3=12 entre mina, equipamento e cartas");
        check(Economy.payout(Long.MAX_VALUE,Economy.totalMultiplier(1e100,1e100))==Long.MAX_VALUE,"saturação");
    }

    static void arsenal() {
        var legacy = new GearLoadout("", Map.of(Gear.INDUSTRIAL.id, 1));
        check(legacy.arsenal().equals(Arsenal.EMPTY), "save legado inicia sem módulos");

        var blueprints = Arsenal.EMPTY.unlock(ToolModule.FOCUSED_HEAD)
                .unlock(ToolModule.WIDE_HEAD)
                .unlock(ToolModule.OVERCLOCK_CORE)
                .unlock(ToolModule.VALUE_CORE)
                .unlock(ToolModule.PROSPECTOR_SOCKET)
                .unlock(ToolModule.CAPACITOR_SOCKET);
        check(Arsenal.EMPTY.install(Gear.INDUSTRIAL, ToolModule.WIDE_HEAD) == Arsenal.EMPTY,
                "não instala projeto não adquirido");
        var installed = blueprints.install(Gear.INDUSTRIAL, ToolModule.FOCUSED_HEAD)
                .install(Gear.INDUSTRIAL, ToolModule.OVERCLOCK_CORE)
                .install(Gear.INDUSTRIAL, ToolModule.VALUE_CORE)
                .install(Gear.INDUSTRIAL, ToolModule.CAPACITOR_SOCKET);
        check(installed.module(Gear.INDUSTRIAL, ToolModule.Slot.HEAD) == ToolModule.FOCUSED_HEAD
                && installed.module(Gear.INDUSTRIAL, ToolModule.Slot.CORE) == ToolModule.VALUE_CORE,
                "substitui somente módulo do mesmo encaixe");
        var loadout = new GearLoadout(Gear.INDUSTRIAL.id, Map.of(Gear.INDUSTRIAL.id, 1), installed);
        check(loadout.advance(Gear.INDUSTRIAL, 1).arsenal().equals(installed)
                && loadout.deselect().arsenal().equals(installed)
                && loadout.select(Gear.INDUSTRIAL).arsenal().equals(installed),
                "seleção, evolução e ferramenta de serviço preservam módulos");

        var attrs = new MiningAttributes(Gear.INDUSTRIAL, 1, ProgressionData.EMPTY, CardAlbum.EMPTY,
                null, installed);
        var receipt = attrs.start("module", 0, 1000, 60, 20, 1, 1);
        check(attrs.speed() == Gear.INDUSTRIAL.stats(1).speed() && Math.abs(attrs.criticalChance() - .17) < 1e-8
                && attrs.cooldownReduction() == .10 && receipt.equipmentMultiplier() == 1.08,
                "módulos afetam crítico, recarga e fator congelado de venda");
        check(installed.remove(Gear.INDUSTRIAL, ToolModule.Slot.CORE).saleFactor(Gear.INDUSTRIAL) == 1,
                "remover módulo de valor restaura venda-base");

        var overclock = blueprints.install(Gear.INDUSTRIAL, ToolModule.OVERCLOCK_CORE);
        check(Math.abs(new MiningAttributes(Gear.INDUSTRIAL, 1, ProgressionData.EMPTY, CardAlbum.EMPTY,
                null, overclock).speed() - Gear.INDUSTRIAL.stats(1).speed() * 1.1) < 1e-8,
                "núcleo overclock aumenta velocidade sem acumular com núcleo de valor");
        var prospector = blueprints.install(Gear.INDUSTRIAL, ToolModule.PROSPECTOR_SOCKET);
        check(new MiningAttributes(Gear.INDUSTRIAL, 1, ProgressionData.EMPTY, CardAlbum.EMPTY,
                null, prospector).luck() == .05, "soquete de prospecção aumenta chance rara");
        var wide = blueprints.install(Gear.INDUSTRIAL, ToolModule.WIDE_HEAD);
        check(new MiningAttributes(Gear.INDUSTRIAL, 1, ProgressionData.EMPTY, CardAlbum.EMPTY,
                null, wide).area() == 1, "cabeça ampla aumenta raio de área");
    }

    static void fluxBuilds() {
        var equippedModule=Arsenal.EMPTY.unlock(ToolModule.OVERCLOCK_CORE)
                .install(Gear.CRYSTAL,ToolModule.OVERCLOCK_CORE);
        var ownedGear=new GearLoadout("",Map.of(Gear.INDUSTRIAL.id,1,Gear.CRYSTAL.id,1),equippedModule);
        var current=new CardAlbum(Map.of("fortune",1,"duplication",2),Map.of(),
                List.of("fortune"),3,1,7);
        var builds=FluxBuilds.EMPTY.save(0,ownedGear.select(Gear.CRYSTAL),current,0);
        check(builds.at(0).saved()&&builds.at(0).gearId().equals(Gear.CRYSTAL.id)
                &&builds.at(0).deck().equals(List.of("fortune"))&&builds.revision()==1,
                "salva preset de ferramenta e deck");
        check(builds.save(1,ownedGear,current,0)==builds,"rejeita revisão obsoleta");
        check(builds.save(FluxBuilds.SLOT_COUNT,ownedGear,current,1)==builds,"rejeita slot inválido");

        var edited=current.clearDeck(current.revision()).withBuilds(builds);
        var applied=builds.apply(0,ownedGear,edited,3,builds.revision());
        check(applied!=null&&applied.gear().active()==Gear.CRYSTAL
                &&applied.album().deck().equals(List.of("fortune"))
                &&applied.album().revision()==edited.revision()+1,"aplica preset sem recriar cartas");
        check(applied.album().owned(FluxCard.FORTUNE)==1&&applied.album().builds().equals(builds),
                "aplicar preset preserva coleção e presets");
        check(applied.gear().arsenal().equals(equippedModule),"aplicar preset preserva módulos das ferramentas");

        var evolved=edited.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,10000,
                edited.revision(),n->0).album();
        check(evolved.builds().equals(builds),"mutação normal do álbum mantém presets");
        check(builds.apply(0,GearLoadout.EMPTY,edited,3,builds.revision())==null,
                "rejeita preset com ferramenta não possuída");
        check(builds.clear(0,builds.revision()).at(0).saved()==false
                &&builds.clear(0,builds.revision()).revision()==builds.revision()+1,
                "apaga preset e avança revisão");

        var duplicateSnapshot=new FluxBuilds(List.of(new FluxBuilds.FluxBuild(true,"",
                List.of("fortune","fortune")),FluxBuilds.EMPTY_BUILD,FluxBuilds.EMPTY_BUILD),3);
        check(duplicateSnapshot.apply(0,ownedGear,edited,3,3)==null,
                "rejeita preset cujo deck excede as cópias possuídas");
        var tooManySlots=builds.apply(0,ownedGear,edited,0,builds.revision());
        check(tooManySlots==null,"rejeita preset incompatível com o limite de espaços liberados");

        Gear same=Gear.CRYSTAL, other=Gear.INDUSTRIAL;
        var arsenal=equippedModule.unlock(ToolModule.VALUE_CORE).unlock(ToolModule.WIDE_HEAD)
                .unlock(ToolModule.CAPACITOR_SOCKET).install(other,ToolModule.VALUE_CORE)
                .install(same,ToolModule.WIDE_HEAD).install(same,ToolModule.CAPACITOR_SOCKET);
        var fast=ownedGear.withArsenal(arsenal).select(same);
        var valuable=fast.withArsenal(arsenal.install(same,ToolModule.VALUE_CORE));
        var empty=valuable.withArsenal(valuable.arsenal().remove(same,ToolModule.Slot.HEAD)
                .remove(same,ToolModule.Slot.CORE).remove(same,ToolModule.Slot.SOCKET));
        var presets=FluxBuilds.EMPTY.save(0,fast,current,0).save(1,valuable,edited,1).save(2,empty,current,2);
        check(presets.revision()==3&&presets.at(2).modules().isPresent()
                &&presets.at(2).modules().get().validated().empty(),"preset novo sem módulos é explícito");
        check(presets.save(0,fast,current,3)==presets,"salvar configuração idêntica não altera revisão");
        var updated = presets.save(0,valuable,current,3);
        check(updated.revision()==4&&updated.at(0).deck().equals(presets.at(0).deck()),
                "mudar só o núcleo salva e exige revisão nova");
        check(updated.apply(0,empty,edited,3,3)==null,"pedido anterior à troca de módulo do preset é obsoleto");

        var useFast=presets.apply(0,empty,edited.withBuilds(presets),3,3);
        check(useFast!=null&&useFast.gear().arsenal().equipped(same).equals(fast.arsenal().equipped(same))
                &&useFast.album().deck().equals(current.deck()),"restaura cabeça, núcleo, soquete e deck juntos");
        var useValue=presets.apply(1,useFast.gear(),useFast.album(),3,3);
        check(useValue!=null&&useValue.gear().active()==same
                &&useValue.gear().arsenal().module(same,ToolModule.Slot.CORE)==ToolModule.VALUE_CORE
                &&useValue.album().deck().isEmpty(),"troca núcleo da mesma ferramenta, sem somar núcleos");
        var useEmpty=presets.apply(2,useValue.gear(),useValue.album(),3,3);
        check(useEmpty!=null&&useEmpty.gear().arsenal().equipped(same).empty()
                &&useEmpty.gear().arsenal().equipped(other).equals(arsenal.equipped(other))
                &&useEmpty.gear().arsenal().blueprints().equals(arsenal.blueprints()),
                "preset sem módulos limpa apenas os encaixes da ferramenta salva");

        var oldPreset=new FluxBuilds(List.of(new FluxBuilds.FluxBuild(true,same.id,current.deck())),5);
        var legacyApplied=oldPreset.apply(0,valuable,edited,3,5);
        check(legacyApplied!=null&&legacyApplied.gear().arsenal()==valuable.arsenal()
                &&legacyApplied.album().deck().equals(current.deck()),"presets legados não alteram módulos");
        var fallback=FluxBuilds.EMPTY.save(0,valuable.deselect(),current,0).apply(0,valuable,edited,3,1);
        check(fallback!=null&&fallback.gear().active()==null&&fallback.gear().arsenal()==valuable.arsenal(),
                "ferramenta de serviço não apaga módulos de outras ferramentas");

        var withoutHead=valuable.withArsenal(new Arsenal(java.util.Set.of(ToolModule.VALUE_CORE.id,
                ToolModule.CAPACITOR_SOCKET.id),valuable.arsenal().installed()));
        check(presets.apply(0,withoutHead,edited,3,3)==null
                &&withoutHead.arsenal().module(same,ToolModule.Slot.CORE)==ToolModule.VALUE_CORE,
                "snapshot de módulo não possuído é negado por inteiro");
        for(var bad : List.of(new FluxBuilds.ModuleSnapshot(ToolModule.VALUE_CORE.id,"",""),
                new FluxBuilds.ModuleSnapshot("", "nao_existe",""),FluxBuilds.ModuleSnapshot.INVALID)){
            var editedPreset=new FluxBuilds(List.of(new FluxBuilds.FluxBuild(true,same.id,current.deck(),Optional.of(bad))),6);
            check(editedPreset.apply(0,valuable,edited,3,6)==null,
                    "ID inválido ou encaixe errado não é interpretado como remoção");
        }
        var serviceWithModule=new FluxBuilds(List.of(new FluxBuilds.FluxBuild(true,"",current.deck(),
                presets.at(0).modules())),6);
        check(serviceWithModule.apply(0,valuable,edited,3,6)==null,
                "preset sem ferramenta não instala módulos na ferramenta anterior");
    }

    static void progression() {
        check(ProgressionCatalog.nodes().size()==40,"cinco caminhos com oito nós");
        check(ProgressionCatalog.upgrade("mining_frenzy").maxLevel()==5,"melhoria de frenesi em cinco níveis");
        for(var path:ProgressionCatalog.Path.values()) check(ProgressionCatalog.nodes(path).size()==8,"árvore " + path);
        check(ProgressionCatalog.experienceForNextLevel(5)>ProgressionCatalog.experienceForNextLevel(4),"curva crescente");
        var gained=ProgressionData.EMPTY.gainExperience(ProgressionCatalog.experienceForNextLevel(1));
        check(gained.levels()==1 && gained.state().level()==2 && gained.state().skillPoints()==1,"subida e ponto de habilidade");
        var state=gained.state().buySkill("speed_1");
        check(state.skillRank("speed_1")==1 && state.skillPoints()==0,"compra de habilidade");
        check(state.buySkill("speed_2")==state,"pré-requisito e saldo de pontos validados");
        check(!ProgressionCatalog.canBuy(state,ProgressionCatalog.node("speed_3")),"não pula conexões da árvore");
        check(ProgressionCatalog.requiredLevelMine(2)==12 && ProgressionCatalog.requiredLevelGear("quantum_shredder")==30,
                "desbloqueios por nível");
        long first=ProgressionCatalog.upgrade("bag_capacity").costAt(0);
        long second=ProgressionCatalog.upgrade("bag_capacity").costAt(1);
        check(second>first && ProgressionCatalog.upgrade("bag_capacity").costAt(20)==Long.MAX_VALUE,"custos progressivos");
        check(Economy.abbreviated(1250, java.util.Locale.forLanguageTag("pt-BR")).equals("1,25K")
                && Economy.abbreviated(1250, java.util.Locale.US).equals("1.25K"),"separador de abreviação por idioma");
        check(Economy.abbreviated(1_000).equals("1.00K") && Economy.abbreviated(1_000_000).equals("1.00M"),"abreviação econômica");
        check(Economy.totalMultiplier(2,2,3)==12 && Economy.totalMultiplier(1e100,1e100)>1e12,"multiplicador sem teto artificial");
        check(Economy.exponentialCost(250,0)==250 && Economy.exponentialCost(250,1)==413
                && Economy.exponentialCost(250,2)==681,"curva exponencial preserva custo inicial e arredonda para cima");
        check(Economy.exponentialCost(0,60)==0,"custo base zero continua zero");
        check(Gear.INDUSTRIAL.upgradeCost(1)==120 && Gear.INDUSTRIAL.upgradeCost(2)==198
                && Gear.INDUSTRIAL.upgradeCost(3)==327
                && Gear.INDUSTRIAL.upgradeCost(5)==Long.MAX_VALUE,"evolução de ferramenta exponencial e nível inválido");
        check(Economy.exponentialCost(1_000_000,60)==Long.MAX_VALUE,"custo exponencial saturado");
        check(Economy.totalMultiplier(2,2,3,4,5)==240,"fatores novos continuam cumulativos");
        check(Economy.abbreviated(1_000_000_000_000L).equals("1.00T")
                && Economy.abbreviated(1_000_000_000_000_000_000L).equals("1.00Qi"),"abreviação acima de T");
        check(Economy.abbreviated(1e100).contains("e+100"),"abreviação também suporta valores maiores que sufixos conhecidos");
        check(cardUnlocks(),"bloqueios de cartas acompanham o nível e os espaços liberados");
        var simulation=ProgressionData.EMPTY;
        long simulatedCoins=0;
        for(int level=1;level<100;level++) {
            var step=simulation.gainExperience(ProgressionCatalog.experienceForNextLevel(level));
            simulation=step.state();
            simulatedCoins=Economy.saturatedAdd(simulatedCoins,step.rewardCoins());
            long roundReward=Economy.payout(128L*12L,Economy.totalMultiplier(1.5,2,3,1.5));
            simulatedCoins=Economy.saturatedAdd(simulatedCoins,roundReward);
        }
        check(simulation.level()==100 && simulation.skillPoints()>=99,"simulação econômica de 100 níveis");
        check(simulatedCoins>0&&Economy.saturatedAdd(simulatedCoins,Long.MAX_VALUE)==Long.MAX_VALUE,
                "simulação econômica mantém recompensas e saldo sem overflow");
        long upgradeWallet=simulatedCoins;int purchases=0;
        var bagUpgrade=ProgressionCatalog.upgrade("bag_capacity");
        for(int rank=0;rank<bagUpgrade.maxLevel();rank++) {
            long cost=bagUpgrade.costAt(rank);
            if(upgradeWallet<cost)break;
            upgradeWallet-=cost;purchases++;
        }
        check(purchases>=8&&purchases<bagUpgrade.maxLevel(),"simulação financia compras progressivas sem liberar tudo de uma vez");
        var reset=simulation.buySkill("speed_1").resetSkills();
        check(reset.skillRank("speed_1")==0 && reset.skillPoints()==simulation.skillPoints(),"redefinição devolve pontos");
    }

    static void frenzy(){
        var state=new MiningFrenzy("round",0,0,0);
        check(MiningFrenzy.gainForManualHit(0,0)==7&&MiningFrenzy.gainForManualHit(25,2)==13,"carga de golpes e combo limitada");
        for(int i=0;i<100;i++)state=state.charge(7);
        check(state.charge()==MiningFrenzy.MAX_CHARGE&&state.ready(0),"carga satura no limite");
        var active=state.activate(100,2);
        check(active.charge()==0&&active.active(100)&&active.activeUntil()==420,"ativação consome carga e dura com melhoria");
        check(!active.ready(100)&&active.charge(100).ready(active.readyAt()),"recarga termina após duração");
        var low=new MiningFrenzy("round",5,0,0);
        check(low.activate(0,0)==low,"sem frenesi cheio não ativa");
    }

    static boolean cardUnlocks() {
        if(ProgressionCatalog.requiredLevelCard(FluxCard.TIME)!=25 || ProgressionCatalog.requiredLevelCard(FluxCard.INFINITE)!=21
                ||ProgressionCatalog.maximumCardRarity(1)!=0||ProgressionCatalog.maximumCardRarity(25)!=6)return false;
        var album=CardAlbum.EMPTY;
        var blocked=album.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,10000,album.revision(),n->0,6,0);
        if(blocked.album()!=album)return false;
        var opened=album.change(CardAlbum.Action.OPEN,FluxCard.SPEED,0,album.revision(),n->0,6,0);
        if(opened.album()==album||opened.revealed().size()!=3)return false;
        for(String id:opened.revealed()) {
            FluxCard card=FluxCard.byId(id);
            if(card==null||card.rarity>1)return false;
        }
        var six=new CardAlbum(Map.of(),Map.of(),List.of(),6,0,0);
        var atLimit=six.change(CardAlbum.Action.SLOT,FluxCard.SPEED,10000,0,n->0,6,0);
        var unlocked=six.change(CardAlbum.Action.SLOT,FluxCard.SPEED,10000,0,n->0,7,0);
        return atLimit.album()==six&&unlocked.album().slots()==7;
    }

    static void testCombo() {
        var combo = new br.com.mineflux.core.MiningCombo(60);
        check(!combo.spend() && !combo.collect(0, true, 0), "mochila sem coleta");
        check(combo.collect(0, true, 20) && combo.countAt(0)==1, "uma quebra por coleta");
        check(!combo.collect(0, true, 1) && !combo.collect(55, false, 3), "reentrada e quebra derivada");
        check(combo.countAt(60)==1 && combo.countAt(61)==0, "expiração exata");
        for (int i=1;i<=20;i++) combo.collect(60+i, true, 1);
        check(combo.countAt(80)==20 && combo.charges()==3, "marcos e limite");
        check(combo.countAt(141)==0 && combo.charges()==3, "cargas duram a rodada");
        var otherRound = new br.com.mineflux.core.MiningCombo(60);
        for (int tick = 1; tick <= 5; tick++) otherRound.collect(tick, true, 1);
        long expires = combo.expires();
        check(combo.spend() && combo.charges()==2 && combo.countAt(80)==20 && combo.expires()==expires,
                "gastar carga durante o combo não avança nem renova a sequência");
        check(otherRound.charges()==1 && otherRound.countAt(80)==0, "outra rodada conserva sua carga");
        check(combo.spend() && combo.spend() && !combo.spend(), "consumo único por carga");
    }

    static void testActivePowers() {
        var deck = new CardAlbum(Map.of(), Map.of(),
                List.of(FluxCard.JUSTICE.id(), FluxCard.DOMINO.id(), FluxCard.FRACTURE.id()), 3, 0, 0);
        var progression = new ProgressionData(1, 0, 0, Map.of(), Map.of("ability_cooldown", 20));
        var attributes = new MiningAttributes(Gear.INDUSTRIAL, 1, progression, deck, null);
        var powers = new ActivePowers(attributes);
        var other = new ActivePowers(attributes);
        var tool = ActivePowers.Slot.TOOL;
        var card = ActivePowers.Slot.CARD;
        check(powers.tool == ActivePower.STRIKE && powers.card == ActivePower.FRACTURE,
                "poder da ferramenta e primeira carta compatível no deck");
        check(Arrays.stream(Gear.values()).map(ActivePower::fromTool).distinct().count() == Gear.values().length,
                "cada ferramenta evolutiva tem um poder");
        check(powers.energy() == 40 && powers.spend(tool, 20) && powers.energy() == 25,
                "energia compartilhada a partir do valor inicial");
        check(powers.readyAt(tool) == 60 && !powers.spend(tool, 59) && powers.energy() == 25,
                "melhoria reduz a recarga e tentativa antecipada não gasta energia");
        check(powers.spend(card, 59) && powers.energy() == 0 && powers.readyAt(card) == 139,
                "a carta tem recarga independente");
        check(powers.readiness(tool, 60) == ActivePowers.Readiness.ENERGY && !powers.spend(tool, 60),
                "recarga completa sem energia não aplica o poder");
        for (int i=0; i<20; i++) check(powers.recharge(), "recupera energia por quebra");
        check(powers.energy() == ActivePowers.MAX_ENERGY && !powers.recharge() && powers.spend(tool, 60),
                "limite de energia e ativação no tick exato");
        check(other.energy() == 40 && other.readyAt(tool) == 0, "energia e recarga isoladas entre câmaras");
        var noPowers = new ActivePowers(new MiningAttributes(null, 0, ProgressionData.EMPTY, CardAlbum.EMPTY, null));
        check(!noPowers.recharge() && !noPowers.spend(card, 1), "rodada sem poder disponível");
    }

    static void testNexusRouteInk() {
        var iron=NexusNavigation.Target.FIRST_MINE;
        var sell=NexusNavigation.Target.SELL;
        for(int size:new int[]{40,47,56}) {
            var plain=NexusNavigation.chart(size);
            check(plain.stream().noneMatch(mark->mark.argb()==iron.color()||mark.argb()==sell.color()),
                    "minimapa neutro sem destaque e sem legenda de rota");
            for(var target:NexusNavigation.Target.values()) {
                var drawing=NexusNavigation.chart(size,target);
                int other=target==iron?sell.color():iron.color();
                check(drawing.stream().noneMatch(mark->mark.argb()==other),"não mistura dois percursos");
                for(var mark:drawing)check(mark.x()>=-size/2&&mark.z()>=-size/2
                        &&mark.x()+mark.w()-1<=size/2&&mark.z()+mark.h()-1<=size/2,"tinta fora do mapa");
                var route=NexusNavigation.route(target);
                for(var node:route) {
                    int x=NexusNavigation.project(node.x(),size),z=NexusNavigation.project(node.z(),size);
                    check(drawing.stream().anyMatch(mark->mark.x()==x&&mark.z()==z&&mark.w()==1&&mark.h()==1
                            &&mark.argb()==target.color()),"mudança de direção apagada no mapa");
                }
                var goal=route.getLast();
                int x=NexusNavigation.project(goal.x(),size),z=NexusNavigation.project(goal.z(),size);
                for(int[] offset:new int[][]{{0,-3},{0,3},{-3,0},{3,0}}) {
                    var tip=drawing.stream().filter(mark->x+offset[0]>=mark.x()&&x+offset[0]<mark.x()+mark.w()
                            &&z+offset[1]>=mark.z()&&z+offset[1]<mark.z()+mark.h()).reduce((old,newest)->newest).orElseThrow();
                    check(tip.argb()==target.color(),"forma de chegada reconhecível por quatro dentes");
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        check(CollectionVisuals.rarity("minecraft:coal") == CollectionVisuals.Rarity.COMMON, "raridade comum");
        check(CollectionVisuals.rarity("minecraft:prismarine_crystals") == CollectionVisuals.Rarity.UNCOMMON, "raridade incomum");
        check(CollectionVisuals.rarity("minecraft:diamond") == CollectionVisuals.Rarity.RARE, "raridade rara");
        check(CollectionVisuals.rarity("minecraft:ancient_debris") == CollectionVisuals.Rarity.EPIC, "raridade épica");
        check(CollectionVisuals.fragments(0, 3) == 0 && CollectionVisuals.fragments(10, 0) == 0, "coleta sem fragmentos visuais");
        check(CollectionVisuals.fragments(1, 1) == 2 && CollectionVisuals.fragments(Integer.MAX_VALUE, 3) == 36,
                "fragmentação visual limitada e escalável");
        testCombo();
        testActivePowers();
        testNexusRouteInk();
        check(Economy.totalMultiplier(2, 2, 3) == 12.0, "2x2x3 != 12");
        check(Economy.totalMultiplier() == 1.0, "vazio != 1");
        check(Economy.payout(7, 1.5) == 10, "payout");
        check(Economy.saturatedAdd(Long.MAX_VALUE, 5) == Long.MAX_VALUE, "overflow");

        HubLayout.build((x, y, z, b) -> W.put(key(x, y, z), b));
        // Regressão real do servidor em 0.19: não prefixar minecraft: em ID já qualificado.
        for(String state:new HashSet<>(W.values())){
            String block=state.split("\\[",2)[0];
            check(block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"),"ID de bloco não qualificado ou duplicado: "+state);
        }

        blockIds(W.values(),"Nexus");
        check(W.containsValue("mineflux:flux_reinforced_frame") &&
                W.containsValue("mineflux:flux_hazard_panel"),"materiais próprios da Fenda");

        // Valida a nova geometria com deslocamento de um bloco de altura, sem simular colisões reais.
        int reachable=HubLayout.validate();
        check(W.values().stream().noneMatch(s->s.contains("copper")),"Nexus sem cobre");
        for(var site:br.com.mineflux.core.NexusLore.SITES){
            check(at(site.x(),site.y(),site.z()).equals("mineflux:flux_rune_tile"),"runa de lore "+site.id());
            check(br.com.mineflux.core.NexusLore.at(site.x(),site.y(),site.z())==site,"identidade da runa");
        }
        check(W.values().stream().anyMatch(s->s.equals("mineflux:flux_steel_tiles")),"piso próprio");
        check(W.values().stream().anyMatch(s->s.equals("mineflux:flux_core_block")),"núcleo próprio");
        check(W.values().stream().filter(s->s.startsWith("mineflux:flux_")).allMatch(br.com.mineflux.core.NexusMaterials.IDS::contains),"paleta registrada");
        var stations=br.com.mineflux.core.NexusStations.ALL;
        check(stations.size()==46,"46 estações");
        check(br.com.mineflux.core.NexusStations.signedStations().size()==8,"8 placas de serviço");
        check(br.com.mineflux.core.NexusStations.byIndex(-1)==null&&br.com.mineflux.core.NexusStations.byIndex(46)==null,"índice inválido rejeitado");
        for(int i=0;i<stations.size();i++)check(br.com.mineflux.core.NexusStations.byIndex(i)==stations.get(i),"foco estável");
        for(var station:stations){
            check(br.com.mineflux.core.NexusStations.at(station.x(),station.y(),station.z())==station,"estação única "+station);
            check(station.near(station.x()+.5,station.y()+.5,station.z()+.5),"alcance local");
            check(!station.near(station.x()+50,station.y(),station.z()),"alcance remoto negado");
        }
        check(!br.com.mineflux.core.NexusStations.nearWorkshop(0,65,23),"plaza não autoriza oficina");
        var exhibits=br.com.mineflux.core.ArcanaPavilion.EXHIBITS;
        check(exhibits.size()==22,"22 expositores");
        for(int i=0;i<22;i++)check(exhibits.get(i).card().arcanaNumber()==i,"ordem dos Arcanos");
        check(exhibits.get(12).card().rarity==6,"Enforcado Cósmico");
        var anchors=NexusMaintenance.ANCHORS;
        check(anchors.size()==50,"50 âncoras");
        check(anchors.stream().map(a->a.uuid(1)).distinct().count()==50,"UUIDs únicos");
        check(anchors.stream().noneMatch(a->a.uuid(1).equals(a.uuid(2))),"identidade muda por geração");
        check(anchors.stream().map(NexusMaintenance.Anchor::tag).distinct().count()==50,"tags únicas");
        check(NexusMaintenance.portalBudget(0)==0&&NexusMaintenance.portalBudget(3)==10,"orçamento portal");
        check(!NexusMaintenance.visibleTrack(60*60,false)&&NexusMaintenance.visibleTrack(60*60,true),"histerese visual");
        var migration=new HashMap<String,String>();
        for(int previous=0;previous<29;previous++){
            migration.clear();NexusMaintenance.legacyCleanup(previous,(x,y,z,state)->migration.put(key(x,y,z),state));
            if(previous>=11 && previous<=24) {
                int f=HubLayout.FLOOR;
                check("minecraft:air".equals(migration.get(key(19,f+21,0))),"limpa arco vertical "+previous);
                check("minecraft:air".equals(migration.get(key(0,f+41,0))),"limpa topo do arco "+previous);
                check("minecraft:air".equals(migration.get(key(0,f+42,0))),"topo do aro antigo "+previous);
                check("minecraft:air".equals(migration.get(key(11,f+17,3))),"fragmento antigo "+previous);
                check(!migration.containsKey(key(19,f+40,1)),"limpeza fora do reator "+previous);
                check(Objects.equals(migration.get(key(0,f+21,20)), previous<15 ? "minecraft:air" : null),
                        "aro adicional das versões 11 a 14");
            }
            if(previous==27 || previous==28){
                check("minecraft:air".equals(migration.get(key(0,HubLayout.FLOOR+15,0))),"limpeza do cristal");
                check(!migration.containsKey(key(5,HubLayout.FLOOR+7,0)),"limpeza fora da gema");
            }
            if(previous==26) {
                int f=HubLayout.FLOOR;
                check("minecraft:air".equals(migration.get(key(0,f+22,2))),"tampa da v26");
                check("minecraft:air".equals(migration.get(key(-88,f+1,22))),"acesso sul antigo");
                check(!migration.containsKey(key(-84,f+5,12)),"vão livre da entrada antiga");
            }
            if(previous==25) {
                int f=HubLayout.FLOOR;
                for(var p : List.of(key(13,f+42,13), key(16,f+2,8), key(7,f+30,0), key(17,f+34,0)))
                    check("minecraft:air".equals(migration.get(p)), "peça da v25 não removida em "+p);
                check(!migration.containsKey(key(19,f+40,1)), "limpeza fora da geometria v25");
            }
            HubLayout.build((x,y,z,state)->migration.put(key(x,y,z),state));
            for(var e:W.entrySet())check(e.getValue().equals(migration.get(e.getKey())),"migração final "+previous);
        }
        migration.clear();NexusMaintenance.migration(HubLayout.VERSION,(x,y,z,state)->migration.put(key(x,y,z),state));
        check(migration.isEmpty(),"não reconstruir versão atual");
        check(HubLayout.VERSION==35&&MineLayout.VERSION==9,"versões de layout 0.24");
        for(int version:new int[]{29,30,31,32,33,34}) {
            boolean requiresCompare=false;
            try{NexusMaintenance.migration(version,(x,y,z,b)->{throw new AssertionError("v"+version+" sem leitura do mundo");});}
            catch(IllegalArgumentException expected){requiresCompare=true;}
            check(requiresCompare,"v"+version+" exige migração conservadora");
            int[] unchanged={0};
            NexusSnapshots.changes(version,sink->NexusSnapshots.baseline(version,sink),(x,y,z,b,a)->unchanged[0]++);
            check(unchanged[0]==0,"mesmo layout sem escritas v"+version);
            var examples=new HashMap<String,String>();
            NexusSnapshots.changes(version,sink->{
                NexusSnapshots.baseline(version,sink);sink.set(124,120,124,"minecraft:diamond_block");
            },(x,y,z,b,a)->examples.put(key(x,y,z),b+"|"+a));
            check(examples.size()==1&&"minecraft:air|minecraft:diamond_block".equals(examples.get(key(124,120,124))),
                    "novo bloco sem expandir migração v"+version);
        }
        check(HubLayout.HALF==128 && HubLayout.REACTOR_HEIGHT==36 && HubLayout.CEIL==HubLayout.FLOOR+42,"dimensões Nexus Reborn");
        for(int invalid:new int[]{-1,HubLayout.VERSION+1}){
            boolean rejected=false;
            try{NexusMaintenance.migration(invalid,(x,y,z,state)->{throw new AssertionError("migração incompatível escreveu blocos");});}
            catch(IllegalArgumentException expected){rejected=true;}
            check(rejected,"versão de migração incompatível "+invalid);
        }
        check(HubLayout.gearDisplays().size()==Gear.values().length,"seis ferramentas preservadas");
        for(var role:HubLayout.Role.values())
            check(MineLayout.hubPortal(role.pos.x(),role.pos.y(),role.pos.z())==null,"NPC sobre portal");
        for(var sec:HubLayout.Sector.values()){
            check(HubLayout.Sector.at(sec.pos.x(),sec.pos.z())==sec,"detecção de setor "+sec);
            check(MineLayout.hubPortal(sec.pos.x(),sec.pos.y(),sec.pos.z())==null,"setor sobre portal");
        }
        Set<List<Integer>> silhuetas=new HashSet<>();
        for(var mine:MineLayout.Mine.values()){
            int[] c=MineLayout.portalCenter(mine);
            int plano=MineLayout.portalPlaneZ(mine), lado=Integer.signum(plano), f=HubLayout.FLOOR;
            for(int dx=-2;dx<=2;dx++){
                check(MineLayout.hubPortal(c[0]+dx,f+1,c[1])==mine,"gatilho portal "+mine);
                check(!air(c[0]+dx,f,c[1]) && air(c[0]+dx,f+1,c[1]) && air(c[0]+dx,f+2,c[1]),"soleira transitável "+mine);
            }
            for(int dx=-3;dx<=3;dx++)for(int h=1;h<=10;h++)
                check(air(c[0]+dx,f+h,plano),"projeção obstruída "+mine);
            check(at(c[0]-5,f+4,plano).equals(br.com.mineflux.core.NexusMaterials.at(c[0]-5,f+4,plano,br.com.mineflux.core.MineTheme.of(mine).trim)),"placa da mina encoberta "+mine);
            List<Integer> contorno=new ArrayList<>();
            for(int dx=-5;dx<=5;dx++){
                int topo=0;
                for(int h=13;h<=60;h++)for(int d=0;d<=9;d++)if(!air(c[0]+dx,f+h,plano+lado*d))topo=h;
                contorno.add(topo);
            }
            check(silhuetas.add(contorno),"contorno de portal repetido: "+mine+" "+contorno);
        }
        reactor();
        var workshop=HubLayout.Sector.WORKSHOP.pos;
        check(workshop.z()==0 && workshop.yaw()==90f, "chegada voltada para a fundição");
        for(int x=-104;x<=-64;x++)for(int z=-1;z<=1;z++){
            check(!air(x,HubLayout.FLOOR+1,z),"piso da oficina");
            for(int h=2;h<=5;h++)check(air(x,HubLayout.FLOOR+h,z),"corredor da oficina");
        }
        var engineer=HubLayout.Role.ENGINEER.pos;
        check(br.com.mineflux.core.NexusStations.nearWorkshop(engineer.x(),engineer.y(),engineer.z()),"engenheiro perto das bancadas");
        check(air(72,HubLayout.FLOOR+5,0),"muralha antiga removida");
        Map<String,String> rebuilt=new HashMap<>();
        HubLayout.build((x,y,z,b)->rebuilt.put(key(x,y,z),b));
        check(rebuilt.equals(W),"reconstrução do layout não é determinística");
        mines();
        dynamicMines();
        rounds();
        ferroVein();
        equipment();
        arsenal();
        cards();
        arcana();
        fluxBuilds();
        progression();
        frenzy();
        training();
        tutorialPrompt();

        if (args.length > 0) {
            try (var out = new PrintWriter(args[0])) {
                W.forEach((k, v) -> { if (!v.equals("minecraft:air")) out.println(k + "," + v); });
            }
        }
        if (args.length > 1) {
            try (var out = new PrintWriter(args[1])) {
                for (var m : MINE_DUMP)
                    m.forEach((k, v) -> { if (!v.equals("minecraft:air")) out.println(k + "," + v); });
            }
        }
        System.out.println("OK: " + W.size() + " posições, " + reachable + " caminháveis");
    }
    static void tutorialPrompt(){
        var p=new br.com.mineflux.core.TutorialPrompt();
        var visit=br.com.mineflux.core.TutorialGuide.Step.VISIT_PORTAL;
        var mine=br.com.mineflux.core.TutorialGuide.Step.MINE;
        var done=br.com.mineflux.core.TutorialGuide.Step.COMPLETE;
        for(int i=0;i<3;i++){p.tick(visit,true);p.tick(done,true);}
        check(p.visible()==done,"transição instável");
        for(int i=0;i<10;i++)p.tick(visit,false);
        check(p.visible()==done,"menu não consome tutorial");
        p.tick(visit,true);check(p.visible()==visit,"tutorial estável");
        for(int i=0;i<160;i++)p.tick(visit,true);
        check(p.visible()==done,"expiração");
        for(int i=0;i<10;i++)p.tick(mine,true);
        check(p.visible()==mine,"nova etapa");
        for(int i=0;i<10;i++)p.tick(visit,true);
        check(p.visible()==done,"não repetir");
        p.reset();
        for(int i=0;i<10;i++)p.tick(visit,true);
        check(p.visible()==visit,"reset");
    }

}
