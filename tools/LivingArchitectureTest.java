package br.com.mineflux.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** Pontos da geometria final e do espaço negativo, já com os remapeamentos e a flora. */
public final class LivingArchitectureTest {
    private record P(int x,int h,int z) {}
    public static void main(String[] args) {
        var sample = new HashMap<P,String>();
        var clear = new HashSet<P>();
        sample.put(new P(-49,14,-2), "minecraft:magenta_stained_glass");
        sample.put(new P(-49,14,18), "minecraft:magenta_stained_glass");
        sample.put(new P(32,14,43), "minecraft:yellow_wool");
        sample.put(new P(56,10,51), "minecraft:lime_wool");
        sample.put(new P(56,10,59), "minecraft:orange_wool");
        sample.put(new P(-72,24,0), "minecraft:yellow_terracotta");
        sample.put(new P(-71,24,3), "minecraft:cut_sandstone");
        sample.put(new P(64,17,0), "minecraft:light_blue_stained_glass");
        sample.put(new P(62,20,0), "minecraft:cut_sandstone");
        sample.put(new P(50,7,-102), "minecraft:lantern[hanging=true]");
        sample.put(new P(52,10,5), "minecraft:stripped_spruce_wood");
        for(int x=37;x<=51;x++)for(int z=-2;z<=2;z++)for(int h=1;h<=3;h++)clear.add(new P(x,h,z));
        for(int x=48;x<=58;x++)for(int z=-103;z<=-99;z++)for(int h=1;h<=4;h++)clear.add(new P(x,h,z));
        for(int x=61;x<=66;x++)for(int z=-1;z<=1;z++)for(int h=1;h<=3;h++)clear.add(new P(x,h,z));
        for(int x=-27;x<=-24;x++)for(int h=2;h<=4;h++)clear.add(new P(x,h,5));
        var actual = new HashMap<P,String>();
        HubLayout.build((x,y,z,state)->{
            var p=new P(x,y-HubLayout.FLOOR,z);
            if(sample.containsKey(p)||clear.contains(p))actual.put(p,state);
        });
        for(Map.Entry<P,String> e:sample.entrySet())
            if(!e.getValue().equals(actual.get(e.getKey())))
                throw new AssertionError(e.getKey()+" deveria ser "+e.getValue()+", encontrado "+actual.get(e.getKey()));
        for(P p:clear)
            if(!actual.getOrDefault(p,"minecraft:air").equals("minecraft:air"))
                throw new AssertionError("Espaço livre ocupado em "+p+": "+actual.get(p));
        System.out.println("Arquitetura viva: "+sample.size()+" marcos materiais e "+clear.size()+" células livres.");
    }
    private LivingArchitectureTest(){}
}
