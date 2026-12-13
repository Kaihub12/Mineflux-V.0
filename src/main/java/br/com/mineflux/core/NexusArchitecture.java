package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Attached decorative architecture; no new services or floating islands. */
public final class NexusArchitecture {
    static void build(Sink s){
        reactor(s);portals(s);workshop(s);market(s);sanctuary(s);garden(s);bridges(s);
    }
    private static void reactor(Sink s){
        // Reinforced outer faces of four existing pylons; anchored to the original support.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=sx*11,z=sz*11;
            for(int h=5;h<=12;h++){
                s.set(x+sx*2,F+h,z,h%3==0?LIGHT:DARK);
                s.set(x,F+h,z+sz*2,h%3==0?LIGHT:GOLD);
            }
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
                if(Math.abs(dx)==2||Math.abs(dz)==2)s.set(x+dx,F+13,z+dz,(dx+dz)%2==0?GOLD:TILE);
            line(s,x,F+14,z,x-sx*2,F+18,z-sz*2,GOLD,0);
        }
    }
    private static void portals(Sink s){
        for(var mine:MineLayout.Mine.values()){
            int i=mine.ordinal(),x=MineLayout.portalCenter(mine)[0],z=MineLayout.portalPlaneZ(mine),side=i<4?-1:1;
            String trim=DimensionalGallery.TRIM[i],frame=DimensionalGallery.FRAME[i];
            for(int a:new int[]{-5,5}){
                // Base below the walking surface, attached to frame and ground.
                box(s,x+a-1,F-1,z,x+a+1,F-1,z+side*3,frame);
                for(int h=3;h<=9;h++)s.set(x+a,F+h,z+side*3,h%3==0?DimensionalGallery.LAMP[i]:frame);
                s.set(x+a,F+10,z+side*3,trim);
            }
            // Distinct band placement in each of the eight existing arches, safely above the opening.
            for(int a=-3;a<=3;a++)s.set(x+a,F+14,z+side,(Math.floorMod(a+i,3)==0)?DimensionalGallery.LAMP[i]:trim);
        }
    }
    private static void workshop(Sink s){
        int x=-88;
        // Raised ribs sit on the barrel roof. Industrial runs attach directly to the back wall.
        for(int z=-14;z<=7;z+=7)for(int a=-17;a<=17;a++){
            int y=F+14+(int)Math.round(7*Math.sqrt(Math.max(0,1-a*a/289.0)));
            s.set(x+a,y+1,z,Math.floorMod(a,5)==0?LIGHT:GOLD);
        }
        for(int a=-15;a<=15;a++)s.set(x+a,F+12,-17,a%6==0?LIGHT:GOLD);
        for(int a:new int[]{-15,-5,5,15})for(int h=8;h<=11;h++)s.set(x+a,F+h,-17,DARK);
    }
    private static void market(Sink s){
        for(int side:new int[]{-1,1})for(int row=0;row<3;row++){
            int x=side*13,z=81+row*12;
            // Three different roof silhouettes; each added beam rests on the existing canopy.
            if(row==0)for(int a=-4;a<=4;a++)s.set(x+a,F+8,z,GOLD);
            else if(row==1)for(int a=-3;a<=3;a++){
                s.set(x+a,F+8,z,TILE);if(Math.abs(a)<=1)s.set(x+a,F+9,z,LIGHT);
            }else for(int a:new int[]{-3,3}){
                s.set(x+a,F+8,z,GOLD);s.set(x+a,F+9,z,PURPLE);s.set(x+a,F+10,z,LIGHT);
            }
            // Eaves, warm luminous corners on the solid existing roof.
            for(int a:new int[]{-4,4})for(int b:new int[]{-4,4})s.set(x+a,F+7,z+b,"ochre_froglight");
        }
    }
    private static void sanctuary(Sink s){
        int x=ArcanaSanctuary.X,z=ArcanaSanctuary.Z;
        for(int k:new int[]{-12,0,12})for(int a=-18;a<=18;a++){
            int y=F+18+(18-Math.abs(a))*2/3;
            s.set(x+a,y+1,z+k,Math.floorMod(a,7)==0?LIGHT:"waxed_cut_copper");
        }
        // Illuminated architectural inlay in the existing facade.
        for(int side:new int[]{-1,1})for(int h=6;h<=13;h++)
            s.set(x+side*17,F+h,z+16,h%4==0?LIGHT:DARK);
    }
    private static void garden(Sink s){
        int x=EvolutionSanctuary.X,z=EvolutionSanctuary.Z;
        for(int dx=-20;dx<=20;dx++)for(int dz=-20;dz<=20;dz++){
            double r=Math.hypot(dx,dz);
            if(r<19.7||r>20.4||NexusConnections.lane(x+dx,z+dz))continue;
            if(!NexusConnections.onIsland(x+dx,z+dz,3))continue;
            int px=x+dx,pz=z+dz;
            if(EvolutionSanctuary.ALTARS.stream().anyMatch(a->Math.hypot(px-a.x(),pz-a.z())<5))continue;
            s.set(x+dx,F,z+dz,(dx+dz)%4==0?LIGHT:"waxed_cut_copper");
        }
    }
    private static void bridges(Sink s){
        for(var seg:NexusConnections.SEGMENTS){
            for(int t=(int)Math.ceil(seg.start()+6);t<seg.end()-6;t+=12){
                for(int side:new int[]{-1,1}){
                    int x=(int)Math.round(seg.a().x()+seg.ux()*t-side*seg.uz()*4);
                    int z=(int)Math.round(seg.a().z()+seg.uz()*t+side*seg.ux()*4);
                    if(!seg.deck(x,z)||NexusConnections.onIsland(x,z,0))continue;
                    box(s,x,F-5,z,x,F-3,z,DARK);s.set(x,F-4,z,LIGHT);
                }
            }
        }
    }
    private NexusArchitecture(){}
}
