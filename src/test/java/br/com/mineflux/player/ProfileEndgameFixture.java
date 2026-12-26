package br.com.mineflux.player;
import java.util.*;
import br.com.mineflux.core.*;

/** Equal, non-default logical values under the published historical and candidate codecs. */
public final class ProfileEndgameFixture {
    public static Profile sample(){
        var cnt=new TreeMap<String,Integer>();var lv=new TreeMap<String,Integer>();var ids=new ArrayList<String>();
        for(var card:FluxCard.values()){ids.add(card.id());cnt.put(card.id(),10+card.ordinal());lv.put(card.id(),1+card.ordinal()%5);}
        var g=new TreeMap<String,Integer>();var mastery=new TreeMap<String,Long>();var ores=new TreeMap<String,Long>();var flux=new TreeMap<String,Long>();
        for(var gear:Gear.values()){g.put(gear.id,5);long i=gear.ordinal()+1;mastery.put(gear.id,40001L*i);ores.put(gear.id,20003L*i);flux.put(gear.id,75007L*i);}
        var ars=Arsenal.EMPTY;for(var module:ToolModule.values()){ars=ars.unlock(module);for(var gear:Gear.values())ars=ars.install(gear,module);}
        var gear=new GearLoadout(Gear.QUANTUM.id,g,ars);
        var album=new CardAlbum(cnt,lv,ids.subList(0,12),12,13,345,ids.subList(13,16),FluxBuilds.EMPTY,ids);
        var presets=FluxBuilds.EMPTY;for(int i=0;i<3;i++)presets=presets.save(i,gear,album,presets.revision());
        album=album.withBuilds(presets);
        var sk=new TreeMap<String,Integer>();for(var node:ProgressionCatalog.nodes())sk.put(node.id(),1);
        var upgrades=new TreeMap<String,Integer>();for(var up:ProgressionCatalog.upgrades())upgrades.put(up.id(),up.maxLevel());
        var progression=new ProgressionData(120,92347,31,sk,upgrades);
        var round=new MiningRound("qa-guard-sale-7159",0,1700,2400,785,1.42,1.89,Map.of("minecraft:coal",17,"minecraft:iron_ore",11),
            300,7159,false,Gear.QUANTUM.id,5,1.1,1.18,1.44,"qa-synergy",1);
        return new Profile(17003101L,true,1,"minecraft:overworld",-13.25,94.5,75.125,255,10,
            round,gear,album,progression,mastery,ores,flux);
    }
    private ProfileEndgameFixture(){}
}
