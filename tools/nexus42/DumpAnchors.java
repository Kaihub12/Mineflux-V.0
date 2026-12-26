import br.com.mineflux.core.*;
class DumpAnchors {
 public static void main(String[] s) {
 for(var r:HubLayout.Role.values())System.out.println("npc"+r.name()+" "+r.pos.x()+" "+r.pos.y()+" "+r.pos.z());
 for(var a:NexusStations.ALL){System.out.println("station_"+a.id()+" "+a.x()+" "+a.y()+" "+a.z());System.out.println("approach_"+a.id()+" "+a.approachX()+" "+a.approachY()+" "+a.approachZ());}
 for(var d:ArcanaPavilion.drawStands()){System.out.println("drawstand "+d.x()+" "+d.y()+" "+d.z());System.out.println("draw_approach "+d.approachX()+" "+d.y()+" "+d.z());}
 for(var d:HubLayout.gearDisplays())System.out.println("geardisplay "+d.x()+" "+d.y()+" "+d.z());
 for(var d:EvolutionSanctuary.ALTARS){System.out.println("altar_"+d.path()+" "+d.x()+" 65 "+d.z());System.out.println("altar_approach "+d.approachX()+" 65 "+d.approachZ());}
 for(var p:HubLayout.secretSites())System.out.println("secret "+p[0]+" "+p[1]+" "+p[2]);
 }
}
