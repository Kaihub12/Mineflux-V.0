import br.com.mineflux.core.*;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.core.ProgressionCatalog.Effect;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/** Ensaio pareado sobre o núcleo Java; não executa o servidor nem mede jogabilidade. */
public final class BalanceMatrix {
    private static final long SEED = 0x4D494E45464C5558L;
    private static final int[] PACES = {30, 45, 60};
    private static final long ENTRY = 6_000, EXIT = 8_000, HUB = 24_000;
    private static final int SURFACE = 0, ALL = -1;
    private enum Plan { STANDARD, SAMPLE, VEIN, VEIN_IDEAL, XP_SHORT, XP_TARGETED, XP_WINDOW }
    private static final Plan[] IRON_PLANS = {Plan.STANDARD, Plan.SAMPLE, Plan.VEIN, Plan.VEIN_IDEAL};
    private static final Method XP_PER_HIT = optional("miningExperience",int.class,int.class,double.class);
    private static final Method XP_FRONT_LOADED = optional("miningExperience",int.class,int.class,int.class,double.class);
    private static final Method XP_TRANSITION = optional("magmaSettlementTransition",MiningRound.class,MiningRound.class);
    private static final Method XP_SETTLEMENT = optional("magmaSettlementExperience",MiningRound.class);
    private static final Method XP_SETTLEMENT_WITH_SOURCE = optional("magmaSettlementExperience",MiningRound.class,MiningRound.class);
    private static final long WINDOW_EXIT = 90_000;

    private static Method optional(String method,Class<?>... args) {
        try {
            return Balance.class.getMethod(method,args);
        } catch(NoSuchMethodException baseOnly) {
            return null;
        }
    }

    private static long eval(Method method,Object... args){
        try {
            return (long)method.invoke(null,args);
        } catch(ReflectiveOperationException e) {
            throw new IllegalStateException("Não foi possível usar o XP da revisão.",e);
        }
    }

    private static long miningXp(int units,int mine,int prior,double factor) {
        if (units<=0) return 0;
        if (XP_PER_HIT!=null) return eval(XP_PER_HIT,units,mine,factor);
        if (XP_FRONT_LOADED!=null) return eval(XP_FRONT_LOADED,units,mine,prior,factor);
        return Economy.payout(Economy.saturatedMultiply(units,Balance.xpPerUnit(mine)),factor);
    }

    private record Defaults(int seconds, int bagBase, int bagStep, long bagCost, double bagSale,
                            List<Double> mineMultipliers) {
        static Defaults from(Path path) throws IOException {
            String source = Files.readString(path);
            var scale = Pattern.compile(
                    "defineInRange\\(\"multiplier\",\\s*([0-9.]+)\\s*\\+\\s*mine\\.ordinal\\(\\)\\s*\\*\\s*([0-9.]+)\\s*,")
                    .matcher(source);
            List<Double> multipliers=new ArrayList<>();
            if (scale.find()){
                double base=Double.parseDouble(scale.group(1)), step=Double.parseDouble(scale.group(2));
                for (Mine mine:Mine.values()) multipliers.add(base+mine.ordinal()*step);
            } else if (source.contains("Economy.defaultMineMultiplier(mine)")){
                // A mesma ferramenta compila na base que ainda não possui este método.
                try {
                    var getter=Economy.class.getMethod("defaultMineMultiplier",Mine.class);
                    for (Mine mine:Mine.values()) multipliers.add(((Number)getter.invoke(null,mine)).doubleValue());
                } catch(ReflectiveOperationException e) {
                    throw new IllegalArgumentException("Compile com as mesmas classes da configuração.",e);
                }
            } else {
                throw new IllegalArgumentException("Configuração padrão de multiplicador não reconhecida: " + path);
            }
            return new Defaults((int) numeric(source,"roundSeconds"), (int) numeric(source,"baseCapacity"),
                    (int) numeric(source,"capacityPerUpgrade"), (long) numeric(source,"upgradeBaseCost"),
                    numeric(source,"equipmentBonusPerUpgrade"), List.copyOf(multipliers));
        }
        private static double numeric(String source,String key) {
            var literal = Pattern.compile("defineInRange\\(\"" + key + "\",\\s*([0-9.]+)[lLdDfF]?\\s*,")
                    .matcher(source);
            if (!literal.find()) throw new IllegalArgumentException("Padrão sem literal no perfil de teste: " + key);
            return Double.parseDouble(literal.group(1));
        }
    }

    private record Fixture(String label, Mine mine, int tier, MiningAttributes attr) {}

    private static CardAlbum deck(FluxCard... cards) {
        var ids = Arrays.stream(cards).map(FluxCard::id).toList();
        var copies = new HashMap<String,Integer>();
        for (String id : ids) copies.merge(id, 1, Integer::sum);
        return new CardAlbum(copies, Map.of(), ids, 3, 0, 0);
    }

    private static List<Fixture> fixtures() {
        return List.of(
                new Fixture("Iniciante", Mine.IRON, 0,
                        new MiningAttributes(null,0,ProgressionData.EMPTY,CardAlbum.EMPTY,null)),
                new Fixture("Intermediário", Mine.GLACIAL, 3, new MiningAttributes(Gear.PLASMA,3,
                        new ProgressionData(20,0,0,Map.of("speed_1",1,"speed_2",1),
                                Map.of("mining_speed",2,"bag_capacity",2)),
                        deck(FluxCard.SPEED,FluxCard.DUPLICATION,FluxCard.FORTUNE),null)),
                new Fixture("Veterano", Mine.FLUX, 7, new MiningAttributes(Gear.QUANTUM,Math.min(5,Gear.MAX_LEVEL),
                        new ProgressionData(60,0,0,Map.of("speed_1",1,"speed_2",1,"economy_1",1),
                                Map.of("mining_speed",7,"fortune",6,"bag_capacity",5,
                                        "sale_multiplier",4,"round_duration",2)),
                        deck(FluxCard.SPEED,FluxCard.DUPLICATION,FluxCard.TRIPLICATION),null)));
    }

    private record Tile(int id, int x, int y, int z, String block) {
        int band() { return (MineLayout.FLOOR-y) * 3 / MineLayout.DEPTH; }
        Point point() { return new Point(x,y,z); }
        Random random(long seed) { return new Random(seed^(0x9E3779B97F4A7C15L*(id+1L))); }
    }
    private static final class Pit {
        final List<Tile> tiles = new ArrayList<>();
        final BitSet taken = new BitSet();
        Pit(Mine mine,long seed) {
            MineLayout.fillPit(mine,seed,(x,y,z,b)->tiles.add(new Tile(tiles.size(),x-mine.originX(),y,z,b)));
            Collections.shuffle(tiles, new Random(seed ^ 0x414952L));
        }
        Tile take(int band, int zone, boolean oreOnly) {
            for (Tile t:tiles) {
                if ((!oreOnly||t.block.endsWith("_ore")) && !taken.get(t.id) && (band == ALL || t.band() == band) &&
                        (zone == ALL || MineDynamics.zoneAt(t.x,t.z)==zone)) {
                    taken.set(t.id);
                    return t;
                }
            }
            return null;
        }
    }
    record Result(long millis,int breaks,int units,long payout,long xp,long bonus,long levelCoins,
                  boolean full,boolean acceptedVein,boolean seal,int manual) {}

    private static int capacity(Defaults defaults, Fixture f) {
        var p=f.attr.progression();
        double base=defaults.bagBase + defaults.bagStep * f.tier
                + Math.max(0,Math.ceil(p.skillBonus(Effect.CAPACITY)+p.upgradeBonus(Effect.CAPACITY)));
        var deck=f.attr.deck();
        double factor=Math.min(CardAlbum.CAPACITY_CAP,deck.factor(FluxCard.EXPANSION)
                *(1+deck.boundedBonus(FluxCard.OVERLOAD,.15)));
        return Math.max(1,(int)Math.ceil(base*factor));
    }

    private static Map<String,Integer> drops(Tile tile,Random random) {
        var result=new LinkedHashMap<String,Integer>();
        String b=tile.block.substring("minecraft:".length()).replaceFirst("^deepslate_","");
        switch (b) {
            case "coal_ore" -> result.put("minecraft:coal",1);
            case "copper_ore" -> result.put("minecraft:raw_copper",2+random.nextInt(4));
            case "iron_ore" -> result.put("minecraft:raw_iron",1);
            case "gold_ore" -> result.put("minecraft:raw_gold",1);
            case "lapis_ore" -> result.put("minecraft:lapis_lazuli",4+random.nextInt(6));
            case "redstone_ore" -> result.put("minecraft:redstone",4+random.nextInt(2));
            case "diamond_ore" -> result.put("minecraft:diamond",1);
            case "emerald_ore" -> result.put("minecraft:emerald",1);
            case "nether_quartz_ore" -> result.put("minecraft:quartz",1);
            case "glowstone" -> result.put("minecraft:glowstone_dust",2+random.nextInt(3));
            case "ancient_debris" -> result.put("minecraft:ancient_debris",1);
            default -> { }
        }
        return result;
    }

    private static void modifyDrops(Map<String,Integer> drops,MiningAttributes a,Random random) {
        if (a.gear()==Gear.CRYSTAL || a.gear()==Gear.QUANTUM)
            drops.replaceAll((key,count)->a.gear().bonusCount(count,a.gearLevel(),random.nextDouble()));
        double fortune=a.fortuneBonus();
        if (fortune>0) drops.replaceAll((key,count)-> {
            double expected=count*fortune;
            return count+(int)Math.floor(expected)+(random.nextDouble()<expected-Math.floor(expected)?1:0);
        });
        a.deck().applyDrops(drops,random::nextDouble);
    }

    /** Ensaio isolado na Ferro. A matriz histórica continua usando um único alvo. */
    // Mesmo poço e mesma sequência para controles com e sem equipamento.
    static Result[] route(Path config,Mine mine,int tier,MiningAttributes attributes,int pace,int trials,int targets) throws IOException {
        var d=Defaults.from(config);
        var f=new Fixture("Percurso",mine,tier,attributes);
        var seeds=new Random(SEED+31L);
        var samples=new Result[trials];
        for(int i=0;i<trials;i++) samples[i]=simulate(f,mine,d,pace,seeds.nextLong(),Plan.STANDARD,HUB,targets);
        return samples;
    }

    static Result[] serviceCuts(Path config, MiningAttributes service, int pace, int trials, int targets) throws IOException {
        if(targets!=1&&targets!=3&&targets!=9&&targets!=25)throw new IllegalArgumentException("Formato desconhecido");
        var defaults=Defaults.from(config);
        var profile=new Fixture("Serviço",Mine.IRON,0,service);
        var seeds=new Random(SEED+31L); // mesma sequência do perfil iniciante, mesmo ao modelar o nível 2
        var samples=new Result[trials];
        for(int i=0;i<trials;i++)
            samples[i]=simulate(profile,Mine.IRON,defaults,pace,seeds.nextLong(),Plan.STANDARD,HUB,targets);
        return samples;
    }

    private static Result simulate(Fixture f, Mine mine, Defaults defaults, int pace, long seed, Plan plan, long hubMillis,
                                   int targets) {
        var a=f.attr;
        var pit=new Pit(mine,seed);
        Map<Point,Tile> positions=targets>1?new HashMap<>():Map.of();
        if(targets>1)for(Tile t:pit.tiles)positions.put(t.point(),t);
        var dynamic=new MineDynamics(mine,0,(int)(seed>>>32));
        var round=a.start("matrix",mine.ordinal(),0,defaults.seconds,capacity(defaults,f),
                defaults.mineMultipliers.get(mine.ordinal()),1+f.tier*defaults.bagSale);
        var vein=new FerroUnstableVein(round.id());
        int sample=plan==Plan.SAMPLE?StrataSample.STARTED:StrataSample.NONE;
        boolean acceptedVein=false;
        long now=ENTRY, xp=0;
        int blocks=0,manual=0;
        long end=round.endsAt();
        double baseSpeed=Balance.BREAK_SPEED_SCALE*a.speed();
        double xpFactor=1+a.deck().boundedBonus(FluxCard.HIEROPHANT,.50);
        int previousBand=SURFACE;
        int target=plan==Plan.XP_SHORT||plan==Plan.XP_TARGETED?24:round.capacity();
        long exitDeadline=plan==Plan.XP_WINDOW?Math.min(end,WINDOW_EXIT):end;
        while (now+EXIT<exitDeadline && round.used()<target && round.used()<round.capacity()) {
            long tick=now/50;
            var state=dynamic.state(tick);
            if (plan==Plan.VEIN||plan==Plan.VEIN_IDEAL) {
                if (!acceptedVein && vein.accept(round,now,tick,state)) {
                    acceptedVein=true;
                    // Aviso, travessia e interação: parâmetro de cenário, não telemetria.
                    if (plan==Plan.VEIN) now+=8_000;
                    tick=now/50;
                }
                vein.expire(tick);
            }
            int band=SURFACE;
            if (plan==Plan.SAMPLE && !StrataSample.complete(sample)) {
                band=Integer.numberOfTrailingZeros((~sample)&0b111);
            }
            if (band!=previousBand && plan==Plan.SAMPLE) {
                now+=5_000L*Math.abs(band-previousBand);
                previousBand=band;
            }
            int zone=vein.phase()==FerroUnstableVein.Phase.STABILIZING?vein.zone():ALL;
            Tile tile=pit.take(band,zone,plan==Plan.XP_TARGETED);
            if (tile==null) tile=pit.take(ALL,ALL,false);
            if (tile==null) break;
            var random=tile.random(seed);
            int hits=Math.max(1,(int)Math.ceil((double)MineralResistance.integrity(tile.block)/Math.max(1,a.power())));
            double speed=baseSpeed*dynamic.breakSpeedMultiplier(tile.x,tile.z,now/50);
            long spend=Math.max(1,Math.round(60_000.0/pace*resolutionCost(hits,random)/speed));
            if (now+spend+EXIT>=exitDeadline) break;
            now+=spend;
            Map<String,Integer> drops=drops(tile,random);
            modifyDrops(drops,a,random);
            int used=round.used();
            round=round.collect(drops,now);
            int accepted=round.used()-used;
            blocks++; if(accepted>0)manual++;
            xp=Economy.saturatedAdd(xp,miningXp(accepted,mine.ordinal(),used,xpFactor));
            boolean ore=StrataSample.isNativeOre(tile.block);
            sample=StrataSample.collect(sample,tile.y,true,accepted,ore);
            tick=now/50;
            vein.ore(round,round.id(),now,tick,dynamic.state(tick),tile.x,tile.z,tile.id,ore,accepted);
            if(targets>1){
                // Plano horizontal. Vizinhos não custam outro golpe nem expandem de novo.
                var center=tile.point();
                var extras=MiningPattern.area(center,Axis.Y,targets==25?2:1,
                        p->(targets!=3||p.z()==center.z())&&positions.containsKey(p)&&!pit.taken.get(positions.get(p).id));
                for(Point point:extras){
                    if(round.used()>=round.capacity())break;
                    var extra=positions.get(point);
                    pit.taken.set(extra.id);
                    var rng=extra.random(seed);
                    resolutionCost(1,rng); // mesmo sorteio que precede os drops manuais nessa posição
                    var resources=drops(extra,rng);
                    modifyDrops(resources,a,rng);
                    int prior=round.used();
                    round=round.collect(resources,now);
                    xp=Economy.saturatedAdd(xp,miningXp(round.used()-prior,mine.ordinal(),prior,xpFactor));
                }
            }
        }
        now=Math.min(end,now+EXIT);
        if(plan==Plan.XP_WINDOW)now=exitDeadline;
        if(mine==Mine.MAGMA&&plan==Plan.STANDARD&&round.used()<round.capacity())now=end;
        boolean finishPhysically=now<end;
        boolean seal=StrataSample.complete(sample);
        long bonus=vein.finish(round,now,finishPhysically?FerroUnstableVein.End.PHYSICAL_EXIT:FerroUnstableVein.End.OTHER);
        var finish=round.finish(now,Economy.PRICES,bonus);
        if (mine==Mine.MAGMA) {
            long settled=XP_TRANSITION!=null?eval(XP_TRANSITION,round,finish)
                    :XP_SETTLEMENT!=null?eval(XP_SETTLEMENT,finish)
                    :XP_SETTLEMENT_WITH_SOURCE!=null?eval(XP_SETTLEMENT_WITH_SOURCE,round,finish):0;
            if (settled>0&&XP_TRANSITION!=null&&eval(XP_TRANSITION,finish,finish)!=0)
                throw new AssertionError("Reforço de Magma duplicou numa rodada já encerrada");
            if (defaults.seconds>=90&&finish.duration()<90&&settled>0)
                throw new AssertionError("Extra de Magma em saída antes de 90 s");
            xp=Economy.saturatedAdd(xp,settled);
        }
        if (finish.exitBonus()!=bonus || bonus<0 || bonus>FerroUnstableVein.BONUS
                || ((plan==Plan.STANDARD || plan==Plan.SAMPLE) && bonus!=0))
            throw new AssertionError("incentivo fora do valor original do recibo");
        if (bonus==0 && finish.payout()!=round.finish(now,Economy.PRICES).payout())
            throw new AssertionError("arrecadação padrão alterada por um contrato sem prêmio");
        return new Result(now+hubMillis, blocks,finish.used(),finish.payout(),xp,bonus,
                a.progression().gainExperience(xp).rewardCoins(),
                finish.used()==finish.capacity(),acceptedVein,seal,manual);
    }

    private static double resolutionCost(int hits,Random random) { return hits*(.90+.20*random.nextDouble()); }

    private static final class Summary {
        long ms, breaks, units, payout, xp, bonus, levelCoins;
        int full, successes, optIns, seals, beats;
        void add(Result r,Result normal) {
            ms+=r.millis; breaks+=r.breaks; units+=r.units;payout+=r.payout;xp+=r.xp;
            bonus+=r.bonus;levelCoins+=r.levelCoins;
            if(r.full) full++;
            if(r.bonus>0)successes++;
            if(r.acceptedVein)optIns++;
            if(r.seal)seals++;
            if(normal!=null&&(double)r.payout/r.millis>(double)normal.payout/normal.millis)beats++;
        }
        double minutes(){return ms/60_000.0;}
        double rate(){return payout/minutes();}
    }

    private static Summary run(Fixture f,Mine mine,Defaults d,int pace,int trials,Plan plan,Result[] paired) {
        return run(f,mine,d,pace,trials,plan,paired,HUB);
    }
    private static Summary run(Fixture f,Mine mine,Defaults d,int pace,int trials,Plan plan,Result[] paired,long hubMillis) {
        var summary=new Summary();
        var seedSource=new Random(SEED+31L*f.attr.progression().level()+mine.ordinal());
        for(int i=0;i<trials;i++) {
            var result=simulate(f,mine,d,pace,seedSource.nextLong(),plan,hubMillis,1);
            if(paired!=null && plan==Plan.STANDARD)paired[i]=result;
            summary.add(result,plan==Plan.STANDARD||paired==null?null:paired[i]);
        }
        return summary;
    }

    private static void profileLine(Defaults d,Fixture f,int trials) {
        var a=f.attr;
        if (a.progression().level()<ProgressionCatalog.requiredLevelMine(f.mine.ordinal())
                || a.gear()!=null&&(f.tier<a.gear().requiredBagTier
                || a.progression().level()<ProgressionCatalog.requiredLevelGear(a.gear().id)))
            throw new IllegalStateException("Perfil sem requisitos: " + f.label);
        var s=run(f,f.mine,d,45,trials,Plan.STANDARD,null);
        int target=Math.min(f.mine.ordinal()+1,Mine.values().length-1);
        long unlock=f.mine.ordinal()<target?Mine.byId(target).unlockCost:0;
        long bag=Economy.exponentialCost(d.bagCost,f.tier);
        long gear=a.gear()==null?Gear.INDUSTRIAL.price:a.gear().upgradeCost(a.gearLevel());
        System.out.printf("%-14s %-9s %3d %4d %6.1f %7.2f %6.1f %9.1f %8.1f %8.1f %8.1f %7.1f %8s %8s %5d%n",
                f.label,f.mine,a.progression().level(),capacity(d,f),s.ms/(trials*1000.0),
                s.breaks/(double)trials,s.units/(double)trials,s.payout/(double)trials,s.rate(),
                s.xp/s.minutes(),s.levelCoins/(double)trials,100.0*s.full/trials,
                minutesTo(bag,s.rate()),minutesTo(gear,s.rate()),unlock==0?0:ProgressionCatalog.requiredLevelMine(target));
        if (unlock!=0) System.out.printf("  - Próxima mina: %s, %,d FC, %s min só pelo saldo (exige Nv %d).%n",
                Mine.byId(target),unlock,minutesTo(unlock,s.rate()),ProgressionCatalog.requiredLevelMine(target));
    }

    private static String minutesTo(long cost,double rate) {
        return cost==Long.MAX_VALUE || rate==0?"—":String.format("%.1f",cost/rate);
    }

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ROOT);
        var defaults=Defaults.from(Path.of(args.length==0?
                "src/main/java/br/com/mineflux/mine/MiningConfig.java":args[0]));
        int trials=args.length<2?256:Integer.parseInt(args[1]);
        if (trials<1||trials>4096) throw new IllegalArgumentException("Use 1–4096 amostras.");
        System.out.printf("Matriz de equilíbrio | seed 0x%X | %d por cenário | %s%n",SEED,trials,defaults);
        System.out.println("Tempo inclui aproximação 6s, saída 8s e ida/venda no HUB 24s (hipóteses); ritmos 30/45/60 quebras/min antes de atributos.");
        System.out.println("Amostra: +5s por faixa; Veia: +8s no aceite; Veia ideal: sem custo de aceitar/travessar. Não é telemetria.");
        System.out.println("Perfil          Mina      Nv Bolsa   Seg   Quebras  Itens     FC     FC/min   XP/min  FC nível  Cheia%  minMoch  minFerr NvMina");
        var profiles=fixtures();
        for (Fixture f:profiles) profileLine(defaults,f,trials);
        System.out.println("\nFerro, mesma seed na linha padrão e em cada alternativa (há troca de rota após adesão):");
        System.out.println("Perfil         Ritmo Plano       FC/min  Δ%      Itens    Adesão% Sucesso% Vence%    Bônus/rod");
        for (Fixture f:profiles) for(int pace:PACES) {
            Result[] paired=new Result[trials];
            var ordinary=run(f,Mine.IRON,defaults,pace,trials,Plan.STANDARD,paired);
            if (ordinary.payout<=0) throw new AssertionError("Sem receita normal para comparar: "+f.label);
            // Limite do bônus sozinho, sem assumir que o jogador sempre sai ou sempre o obtém.
            System.out.printf("  %s %d/min: bônus fixo integral equivale a %.2f%% do recibo padrão médio.%n",
                    f.label,pace,100.0*FerroUnstableVein.BONUS/(ordinary.payout/(double)trials));
            for (Plan plan:IRON_PLANS) {
                var s=plan==Plan.STANDARD?ordinary:run(f,Mine.IRON,defaults,pace,trials,plan,paired);
                System.out.printf("%-14s %5d %-10s %7.2f %7.2f %8.2f %8.1f %8.1f %7.1f %11.2f%n",
                        f.label,pace,plan,s.rate(),100*(s.rate()/ordinary.rate()-1),s.units/(double)trials,
                        100.0*(plan==Plan.SAMPLE?trials:s.optIns)/trials,
                        100.0*(plan==Plan.SAMPLE?s.seals:s.successes)/trials,100.0*s.beats/trials,s.bonus/(double)trials);
            }
        }
        System.out.println("\nMagma: teste de incentivo a sair cedo, mesmos equipamentos por perfil, ritmo 45/min.");
        System.out.println("Seleção dirigida enxerga todo minério antes de cavar sem custo extra (estresse otimista; não é rota real).");
        System.out.println("Perfil         HUB(s) Magma cheia XP/min Magma 24 cego XP/min Magma 24 selecionado XP/min Magma 90s XP/min Glacial cheia XP/min Fluxo cheio XP/min");
        for(Fixture f:profiles.subList(1,profiles.size())) for(long overhead:new long[]{15_000,30_000}) {
            var full=run(f,Mine.MAGMA,defaults,45,trials,Plan.STANDARD,null,overhead);
            var quick=run(f,Mine.MAGMA,defaults,45,trials,Plan.XP_SHORT,null,overhead);
            var targeted=run(f,Mine.MAGMA,defaults,45,trials,Plan.XP_TARGETED,null,overhead);
            var window=run(f,Mine.MAGMA,defaults,45,trials,Plan.XP_WINDOW,null,overhead);
            var glacial=run(f,Mine.GLACIAL,defaults,45,trials,Plan.STANDARD,null,overhead);
            var late=f.mine==Mine.FLUX?run(f,Mine.FLUX,defaults,45,trials,Plan.STANDARD,null,overhead):null;
            System.out.printf("%-14s %6.0f %18.1f %20.1f %28.1f %18.1f %20.1f %18s%n", f.label,
                    overhead/1000.0,full.xp/full.minutes(),quick.xp/quick.minutes(),targeted.xp/targeted.minutes(),
                    window.xp/window.minutes(),glacial.xp/glacial.minutes(),late==null?"—":String.format("%.1f",late.xp/late.minutes()));
            if (XP_TRANSITION!=null && defaults.seconds==180 && trials>=64) {
                double fullRate=full.xp/full.minutes();
                double shortRate=Math.max(quick.xp/quick.minutes(),
                        Math.max(targeted.xp/targeted.minutes(),window.xp/window.minutes()));
                if (shortRate>fullRate) throw new AssertionError("Saída precoce domina Magma: "+f.label+" / "+overhead+"ms");
            }
        }
        System.out.println("FC/min = recibos / tempo simulado total. FC nível separado. Tempos de compra desde zero, só receita normal, sem outras compras ou bloqueios de nível.");
        System.out.println("Exclui poderes, área/cadeia, módulos, sinergias, sombras, eventos, raros especiais, latência e trajetos físicos. Minérios reagem ao ritmo e regras do núcleo; drops vanilla aproximados.");
        System.out.println("Veia ideal é uma hipótese de rota sem pedágio, não um teto ou medição. A mesma zona pode aumentar a velocidade mesmo sem o desafio.");
        System.out.println("Amostra/Veia são alternativas sequenciais, não representam as duas ativas ao mesmo tempo; Amostra nunca paga FluxCoins.");
    }

    private BalanceMatrix() {}
}
