package br.com.mineflux.core;
import static br.com.mineflux.core.NexusCandidate.*;
/** Volumes antigos da oficina para migração até a v26. */
final class LegacyWorkshop {
    static void build(Sink s){
        int x=-88,z=0;
        box(s,x-17,F+1,-16,x+17,F+1,12,TILE);
        for(int a:new int[]{-17,17})for(int k=-16;k<=12;k++)box(s,x+a,F+2,k,x+a,F+10,k,DARK);
        box(s,x-17,F+2,-16,x+17,F+13,-16,DARK);
        // Open frontage, structural piers and ribbed barrel roof.
        for(int a:new int[]{-16,-8,8,16}){box(s,x+a-1,F+2,-15,x+a+1,F+13,-14,DARK);box(s,x+a,F+3,-13,x+a,F+12,-13,GOLD);}
        for(int k=-16;k<=10;k++)for(int a=-17;a<=17;a++){
            int y=F+14+(int)Math.round(7*Math.sqrt(Math.max(0,1-a*a/289.0)));
            s.set(x+a,y,k,k%7==0?GOLD:TILE);
            if(k%7==0)s.set(x+a,y-1,k,DARK);
        }
        // Connect the side walls to the barrel roof; retain open front and aisle.
        for(int k=-16;k<=10;k++)for(int a:new int[]{-17,17})
            box(s,x+a,F+11,k,x+a,F+14,k,DARK);
        for(int a:new int[]{-16,16})for(int y=F+11;y<=F+16;y++)s.set(x+a,y,10,DARK);
        // Layered side facades: masonry panels, illuminated windows and structural pilasters.
        for(int side:new int[]{-1,1})for(int k=-12;k<=8;k+=5){
            int px=x+side*17;
            for(int y=F+4;y<=F+9;y++)for(int dz=-1;dz<=1;dz++)
                s.set(px,y,k+dz,y==F+4||y==F+9?"polished_blackstone_bricks":dz==0?"cyan_stained_glass":"deepslate_tiles");
            for(int y=F+2;y<=F+13;y++)s.set(px+side,y,k-2,y%4==0?LIGHT:"polished_deepslate");
        }
        // Three furnace recesses, glow behind a glass safety screen.
        for(int a:new int[]{-9,0,9}){
            for(int dx=-3;dx<=3;dx++)for(int dy=2;dy<=10;dy++){
                double r=Math.hypot(dx/3.5,(dy-5)/5.5);
                s.set(x+a+dx,F+dy,-14,r>.8?GOLD:"magma_block");
                if(r<=.8)s.set(x+a+dx,F+dy,-13,"orange_stained_glass");
            }
            box(s,x+a-3,F+2,-12,x+a+3,F+2,-11,DARK);
        }
        for(int a:new int[]{-12,12}){
            for(int y=F+13;y<=F+28;y++){
                for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)if(dx*dx+dz*dz<=6&&dx*dx+dz*dz>=2)s.set(x+a+dx,y,-10+dz,y%5==0?GOLD:DARK);
            }
            box(s,x+a-2,F+28,-12,x+a+2,F+28,-8,GOLD);
            // Pipes and flux reservoirs at the back, away from the service aisle.
            box(s,x+a-1,F+3,-7,x+a+1,F+9,-5,"cyan_stained_glass");
            box(s,x+a-2,F+2,-8,x+a+2,F+2,-4,GOLD);
            box(s,x+a-2,F+10,-8,x+a+2,F+10,-4,GOLD);
            line(s,x+a,F+11,-6,x+a,F+16,-6,GOLD,0);
            line(s,x+a,F+16,-6,x+a,F+16,-10,GOLD,0);
        }
        box(s,x-1,F+16,-17,x+1,F+18,-16,DARK);box(s,x+9,F+14,-17,x+11,F+16,-16,DARK);
        // Open crane with suspended load outside the aisle.
        box(s,x+13,F+2,5,x+14,F+16,6,DARK);
        line(s,x+13,F+16,5,x+5,F+16,5,GOLD,0);
        line(s,x+13,F+12,5,x+5,F+16,5,GOLD,0);
        box(s,x+5,F+11,5,x+5,F+15,5,"chain");
        box(s,x+4,F+9,4,x+6,F+10,6,"stripped_spruce_log");
        // The live item frames use the same six anchors defined in HubLayout.
        for(var d:HubLayout.gearDisplays()){
            box(s,d.x()-1,F+2,d.z()-1,d.x()-1,F+5,d.z()+1,DARK);
            s.set(d.x()-1,F+3,d.z(),GOLD);s.set(d.x(),F+1,d.z(),LIGHT);
            s.set(d.x(),F+2,d.z(),"air");s.set(d.x(),F+3,d.z(),"air");
        }
        for(int a:new int[]{-8,8}){box(s,x+a-1,F+2,1,x+a+1,F+2,3,GOLD);s.set(x+a,F+3,2,"smithing_table");}
        for(int k=-10;k<=11;k++){s.set(x,F+1,k,k%4==0?LIGHT:GOLD);}
        // Free access to engineer, workshop shortcut and discovery.
        for(int a=-3;a<=3;a++)for(int k=8;k<=12;k++)box(s,x+a,F+2,k,x+a,F+4,k,"air");
        box(s,-102,F+2,11,-100,F+3,11,"air");

        // Clearly marked south entrance: a 7-block-wide, 8-block-high open portal.
        // Keep the center lane free so the engineer and all existing stations remain reachable.
        for(int side:new int[]{-1,1}){
            int px=x+side*5;
            box(s,px-1,F+2,11,px+1,F+9,13,DARK);
            box(s,px,F+3,11,px,F+8,13,GOLD);
            box(s,px-1,F+2,13,px+1,F+3,14,"sea_lantern");
            box(s,px-2,F+10,11,px+2,F+10,13,TILE);
            box(s,px-1,F+11,11,px+1,F+11,13,GOLD);
        }
        box(s,x-5,F+10,11,x+5,F+10,13,DARK);
        box(s,x-4,F+11,11,x+4,F+11,13,GOLD);
        box(s,x-3,F+12,11,x+3,F+12,13,TILE);
        box(s,x-2,F+12,12,x+2,F+12,12,"sea_lantern");
        // Entrance threshold and approach strip connect the bridge-side promenade to the NPC.
        for(int k=12;k<=24;k++)for(int a=-4;a<=4;a++){
            s.set(x+a,F+1,k,Math.abs(a)==4?GOLD:Math.abs(a)==3?TILE:(k%4==0?LIGHT:DARK));
            for(int y=F+2;y<=F+9;y++)s.set(x+a,y,k,"air");
        }
        // Industrial guide lights flank the approach without narrowing the walking lane.
        for(int k:new int[]{16,22}){
            box(s,x-6,F+2,k,x-6,F+4,k,DARK);s.set(x-6,F+5,k,LIGHT);
            box(s,x+6,F+2,k,x+6,F+4,k,DARK);s.set(x+6,F+5,k,LIGHT);
        }
    }
    static void trim(Sink s){
        int x=-88;
        // Raised ribs sit on the barrel roof. Industrial runs attach directly to the back wall.
        for(int z=-14;z<=7;z+=7)for(int a=-17;a<=17;a++){
            int y=F+14+(int)Math.round(7*Math.sqrt(Math.max(0,1-a*a/289.0)));
            s.set(x+a,y+1,z,Math.floorMod(a,5)==0?LIGHT:GOLD);
        }
        for(int a=-15;a<=15;a++)s.set(x+a,F+12,-17,a%6==0?LIGHT:GOLD);
        for(int a:new int[]{-15,-5,5,15})for(int h=8;h<=11;h++)s.set(x+a,F+h,-17,DARK);
    }
}
