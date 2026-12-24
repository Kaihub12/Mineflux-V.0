import br.com.mineflux.core.*;
class Extract {
 public static void main(String[] args) {
  NexusDevices.build((x,y,z,b)->System.out.println("device "+x+" "+y+" "+z+" "+b));
  for(var s:NexusLore.SITES){System.out.println("lore "+s.x()+" "+s.y()+" "+s.z()+" mineflux:"+s.block());if(s.hasApron())System.out.println("lore "+s.apronX()+" "+s.y()+" "+s.apronZ()+" mineflux:"+s.block());}
  for(var a:EvolutionSanctuary.ALTARS){System.out.println("altar "+a.x()+" 65 "+a.z()+" "+a.material()+" "+a.color());}
  for(var a:NexusMaintenance.ANCHORS)System.out.println("managed "+a.x()+" "+a.y()+" "+a.z()+" "+a.kind()+" "+a.index());
  for(var p:TreeArrival.ROOT_PATH)System.out.println("root "+p[0]+" 64 "+p[1]);
  for(var r:HubLayout.Sector.values()) System.out.println("sector "+r.pos.x()+" "+r.pos.y()+" "+r.pos.z()+" "+r.name());
 }
}
