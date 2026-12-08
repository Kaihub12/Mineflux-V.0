import br.com.mineflux.core.Economy;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.MiningPattern;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.minef…2667 tokens truncated…TIME,0,0,n->0);
        check(pack.revealed().size()==3 && pack.album().packs()==0 && pack.album().owned(FluxCard.DUPLICATION)==3,"pacote atômico");
        check(pack.album().change(CardAlbum.Action.OPEN,FluxCard.TIME,0,0,n->0).album()==pack.album(),"replay de pacote");
        a=pack.album();
        check(a.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,0,a.revision(),n->0).album()==a,"saldo insuficiente");
        a=a.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,10000,a.revision(),n->0).album();
        for(var card:List.of(FluxCard.DUPLICATION,FluxCard.DUPLICATION,FluxCard.TRIPLICATION))
            a=a.change(CardAlbum.Action.EQUIP,card,0,a.revision(),n->0).album();
        check(a.sale()==12,"2 × 2 × 3");
        check(a.change(CardAlbum.Action.EQUIP,FluxCard.DUPLICATION,0,a.revision(),n->0).album()==a,"slots cheios");
        var round=new MiningRound("snapshot",0,0,20000,3,1,1,Map.of(),-1,0,false,"",0,a.sale());
        a=a.change(CardAlbum.Action.EVOLVE,FluxCard.DUPLICATION,10000,a.revision(),n->0).album();
        check(a.owned(FluxCard.DUPLICATION)==2 && a.sale()>12,"evolução com cópia livre");
        var receipt=round.collect(Map.of("minecraft:diamond",4),10).finish(1000,Economy.PRICES);
        check(receipt.payout()==2160 && receipt.sell("snapshot").cardMultiplier()==12,"recibo mantém deck antigo");
        var effects=new CardAlbum(Map.of(),Map.of(),List.of("echo","fortune","alchemy"),3,0,0);
        var drops=new HashMap<>(Map.of("minecraft:coal",2));
        effects.applyDrops(drops,()->0.0);
        check(drops.equals(Map.of("minecraft:diamond",6)),"eco, fortuna e alquimia uma vez");
        check(FluxCard.byId("duplication") == FluxCard.DUPLICATION && FluxCard.byId("inexistente") == null, "FluxCard.byId");
        var triple = new MiningRound("triple", 0, 0, 20000, 10, 2.0, 2.0, Map.of(), -1, 0, false, "", 0, 3.0)
                .collect(Map.of("minecraft:diamond", 1), 100)
                .finish(1000, Economy.PRICES);
        check(triple.baseValue(Economy.PRICES) == 60 && triple.totalMultiplier() == 12.0 && triple.payout() == 720,
                "multiplicador 2x2x3=12 entre mina, equipamento e cartas");
        check(Economy.payout(Long.MAX_VALUE,Economy.totalMultiplier(1e100,1e100))==Long.MAX_VALUE,"saturação");
    }

    static void progression() {
        check(ProgressionCatalog.nodes().size()==40,"cinco caminhos com oito nós");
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
        check(Economy.abbreviated(1_000).equals("1.00K") && Economy.abbreviated(1_000_000).equals("1.00M"),"abreviação econômica");
        check(Economy.totalMultiplier(2,2,3)==12 && Economy.totalMultiplier(1e100,1e100)>1e12,"multiplicador sem teto artificial");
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

    static boolean cardUnlocks() {
        if(ProgressionCatalog.requiredLevelCard(FluxCard.INFINITE)!=25
                ||ProgressionCatalog.maximumCardRarity(1)!=0||ProgressionCatalog.maximumCardRarity(25)!=6)return false;
        var album=CardAlbum.EMPTY;
        var blocked=album.change(CardAlbum.Action.BUY,FluxCard.TRIPLICATION,10000,album.revision(),n->0,6,0);
        if(blocked.album()!=album)return false;
        var opened=album.change(CardAlbum.Action.OPEN,FluxCard.SPEED,0,album.revision(),n->0,6,0);
        if(opened.album()==album||opened.revealed().size()!=3)return false;
        for(String id:opened.revealed()) {
            FluxCard card=FluxCard.byId(id);
            if(card==null||card.rarity>0)return false;
        }
        var six=new CardAlbum(Map.of(),Map.of(),List.of(),6,0,0);
        var atLimit=six.change(CardAlbum.Action.SLOT,FluxCard.SPEED,10000,0,n->0,6,0);
        var unlocked=six.change(CardAlbum.Action.SLOT,FluxCard.SPEED,10000,0,n->0,7,0);
        return atLimit.album()==six&&unlocked.album().slots()==7;
    }

    public static void main(String[] args) throws Exception {
        check(Economy.totalMultiplier(2, 2, 3) == 12.0, "2x2x3 != 12");
        check(Economy.totalMultiplier() == 1.0, "vazio != 1");
        check(Economy.payout(7, 1.5) == 10, "payout");
        check(Economy.saturatedAdd(Long.MAX_VALUE, 5) == Long.MAX_VALUE, "overflow");

        HubLayout.build((x, y, z, b) -> W.put(key(x, y, z), b));

        // área alcançável a pé, no nível do piso, a partir do spawn
        Set<String> seen = new HashSet<>();
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[] {HubLayout.SPAWN.x(), HubLayout.SPAWN.z()});
        while (!q.isEmpty()) {
            int[] p = q.poll();
            if (Math.abs(p[0]) > HubLayout.HALF || Math.abs(p[1]) > HubLayout.HALF) continue;
            if (!standable(p[0], p[1]) || !seen.add(p[0] + "," + p[1])) continue;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) q.add(new int[] {p[0] + d[0], p[1] + d[1]});
        }
        for (var r : HubLayout.Role.values())
            check(seen.contains(r.pos.x() + "," + r.pos.z()), "NPC inacessível: " + r);
        for (var sec : HubLayout.Sector.values()) {
            check(seen.contains(sec.pos.x() + "," + sec.pos.z()), "setor inacessível: " + sec);
            check(HubLayout.Sector.at(sec.pos.x(), sec.pos.z()) == sec, "detecção de setor: " + sec);
        }
        for (var r : HubLayout.Role.values())
            check(HubLayout.Sector.at(r.pos.x(), r.pos.z()) != null, "setor nulo");
        int w = HubLayout.HALF + 1;
        for (int t = -w; t <= w; t++)
            for (int y = HubLayout.FLOOR; y <= HubLayout.CEIL; y++)
                check(!air(t, y, w) && !air(t, y, -w) && !air(w, y, t) && !air(-w, y, t), "parede aberta");

        for (var mine : MineLayout.Mine.values()) {
            check(MineLayout.hubPortal((mine.ordinal() - 1) * 12, HubLayout.FLOOR + 1, -24) == mine, "portal " + mine);
            for (int dx = -2; dx <= 2; dx++) {
                int x = (mine.ordinal() - 1) * 12 + dx;
                check(seen.contains(x + ",-24"), "portal inacessível " + mine);
            }
        }
        for (var role : HubLayout.Role.values())
            check(MineLayout.hubPortal(role.pos.x(), role.pos.y(), role.pos.z()) == null, "NPC sobre portal");
        for (var sec : HubLayout.Sector.values())
            check(MineLayout.hubPortal(sec.pos.x(), sec.pos.y(), sec.pos.z()) == null, "setor sobre portal");
        mines();
        rounds();
        equipment();
        cards();
        progression();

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
        System.out.println("OK: " + W.size() + " posições, " + seen.size() + " caminháveis");
    }
}
