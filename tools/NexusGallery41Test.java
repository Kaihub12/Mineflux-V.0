package br.com.mineflux.core;
import java.util.*;
/** Independent policy and final block tests; no graphical/client claims. */
public final class NexusGallery41Test {
    record Pos(int x,int y,int z){}
    static final String AIR="minecraft:air";
    static void require(boolean c,String msg){if(!c)throw new AssertionError(msg);}
    static String at(Map<Pos,String> m,int x,int y,int z){return m.getOrDefault(new Pos(x,y,z),AIR);}
    static Map<Pos,String> region(boolean newer){
        var m=new HashMap<Pos,String>();
        HubLayout.Sink sink=(x,y,z,b)->{if(x < -16 || x > 60 || z < -18 || z > 39 || y<55 || y>75)return;
            var p=new Pos(x,y,z);if(b.equals(AIR))m.remove(p);else m.put(p,b);};
        if(newer)NexusGallery41.build(sink);else HubLayout.build(sink);
        return m;
    }
    public static void main(String[] args){
        require(HubLayout.VERSION==NexusLayoutPolicy.COMPAT,"legacy geometry ABI");
        for(int v=29;v<=39;v++)require(NexusLayoutPolicy.target(v,false)==40,"legacy upgraded structurally");
        for(int v:new int[]{40,41})require(NexusLayoutPolicy.target(v,false)==v&&NexusLayoutPolicy.usable(v),"rebuild on reopen");
        require(NexusLayoutPolicy.target(0,true)==41,"fresh without gallery");
        for(int v:new int[]{0,-1,28,42,Integer.MAX_VALUE}){
            try{NexusLayoutPolicy.target(v,false);throw new AssertionError("unsupported layout "+v);}
            catch(IllegalArgumentException ok){}
        }
        for(int v=29;v<=41;v++){
            require(!NexusLayoutPolicy.persistedGenerationUsable(v,0) && !NexusLayoutPolicy.persistedGenerationUsable(v,-1)
                    && !NexusLayoutPolicy.persistedGenerationUsable(v,Integer.MAX_VALUE),"invalid saved generation");
            require(NexusLayoutPolicy.persistedGenerationUsable(v,1)&&NexusLayoutPolicy.persistedGenerationUsable(v,Integer.MAX_VALUE-2),"valid saved generation");
            require(NexusLayoutPolicy.persistedGenerationUsable(v,Integer.MAX_VALUE-1)==NexusLayoutPolicy.usable(v),"historical increment reaches sentinel");
        }
        require(!NexusLayoutPolicy.persistedGenerationUsable(0,1)&& !NexusLayoutPolicy.persistedGenerationUsable(42,1),"unknown layout");
        int[] differences=new int[2];
        NexusSnapshots.changes(40,HubLayout::build,(x,y,z,a,b)->differences[0]++);
        NexusSnapshots.changes(41,NexusGallery41::build,(x,y,z,a,b)->differences[1]++);
        require(differences[0]==0&&differences[1]==0,"public candidate golden does not match its generator");
        var old=region(false);var world=region(true);int add=0,edit=0,remove=0;
        for(var e:old.entrySet()){
            if(!world.containsKey(e.getKey())){remove++;var p=e.getKey();
                require((p.x()==29&&p.z()>=-9&&p.z()<=-7 || p.x()>=53&&p.x()<=55&&p.z()==-4)&&p.y()>=65&&p.y()<=66,"unplanned demolition");}
            else if(!e.getValue().equals(world.get(e.getKey())))edit++;
        }
        for(var p:world.keySet())if(!old.containsKey(p))add++;
        require(add==775&&edit==114&&remove==9,"v41 geometry changed: "+add+"/"+edit+"/"+remove);
        require(world.values().stream().noneMatch(s->s.contains("copper")),"Nexus palette");
        for(var s:NexusGallery41.labels()){
            require(at(world,s.x(),s.y(),s.z()).equals("minecraft:dark_oak_wall_sign[facing=south,waterlogged=false]"),"sign");
            require(!at(world,s.x(),s.y(),s.z()-1).equals(AIR),"unattached display");
            int readZ=s.z()+2;
            require(!at(world,s.x(),64,readZ).equals(AIR),"reader cannot stand on air");
            for(int y=65;y<=67;y++) require(at(world,s.x(),y,readZ).equals(AIR),"reader lacks headroom");
            require(at(world,s.x(),s.y(),s.z()+1).equals(AIR),"reader line of sight obstructed");
        }
        Set<Pos> path=new HashSet<>();
        for(int z=-8;z<=5;z++)for(int dx=-1;dx<=1;dx++)path.add(new Pos(26+Math.max(0,z)+dx,65,z));
        for(int x=26;x<=54;x++)for(int z=-9;z<=-7;z++)path.add(new Pos(x,65,z));
        for(int z=-8;z<=0;z++)for(int x=53;x<=55;x++)path.add(new Pos(x,65,z));
        for(var p:path){require(!at(world,p.x(),64,p.z()).equals(AIR),"hole");for(int y=65;y<=67;y++)require(at(world,p.x(),y,p.z()).equals(AIR),"blocked width"); }
        for(int x:new int[]{31,35,39,43,47,52})require(!at(old,x,62,-3).equals(AIR),"console missing original anchor");
        require(path.size()==148,"route sampling");
        System.out.printf("v41 virgin only: +%d / -%d / %d replacements; %d walkable cells, 8 labelled displays, support at 6 old beams. v29–39->40, v40/41 idempotent, unknown/ambiguous rejected.%n",add,remove,edit,path.size());
    }
}
