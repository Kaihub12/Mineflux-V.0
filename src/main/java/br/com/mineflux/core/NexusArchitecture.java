package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Acabamentos dos distritos e das pontes. A praça e os pilares são gerados só por FluxReactor. */
public final class NexusArchitecture {
    static void build(Sink s){
        portals(s);market(s);sanctuary(s);garden(s);bridges(s);quarry(s);
    }
    private static void portals(Sink s){
        for(var mine:MineLayout.Mine.values()){
            int i=mine.ordinal(),x=MineLayout.portalCenter(mine)[0],z=MineLayout.portalPlaneZ(mine),side=i<4?-1:1;
            String trim=DimensionalGallery.TRIM[i],frame=DimensionalGallery.FRAME[i];
            // Uma galeria contínua de arcos. Cada mina mantém sua cor e o vão original.
            for(int a=-6;a<=6;a++){
                int top=22-Math.abs(a)/2;
                box(s,x+a,F+17,z+side,x+a,F+top,z+side*2,DARK);
                s.set(x+a,F+top,z,"raw_gold_block");
                if(Math.abs(a)==5)box(s,x+a,F+8,z+side,x+a,F+18,z+side,frame);
                for(int h=17;h<=21;h++){
                    int glyph=Math.abs(a)+Math.abs(h-19);
                    if(glyph<=2)s.set(x+a,F+h,z,glyph==2 ? trim : glyph==0 ? DimensionalGallery.LAMP[i] : "black_concrete");
                }
            }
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
        // Arcano do tempo em mosaico, acima da porta e das vitrines.
        for(int i=-8;i<=8;i++)for(int h=15;h<=36-Math.abs(i);h++){
            int dy=Math.abs(h-24);
            boolean frame=Math.abs(i)==8 || h==15 || h==36-Math.abs(i);
            boolean sand=dy<=7 && (Math.abs(i)==dy*2/3 || dy==7 && Math.abs(i)<=5);
            String tile=frame || sand ? "gold_block" : "purple_concrete";
            if(i==0 && dy<=1)tile="pearlescent_froglight";
            s.set(x+i,F+h,z+17,tile);
            s.set(x+i,F+h,z+16,DARK);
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
    // Pedreira cenográfica sob a ponte oficina–mercado. Não é uma área de extração.
    private static void quarry(Sink s){
        int cx=-54,cz=34;
        for(int i=-22;i<=22;i++)for(int j=-22;j<=22;j++){
            double radius=Math.hypot(i,j);
            if(radius>22)continue;
            int terrace=(int)(radius/4);
            int top=F-34+terrace*5;
            int base=F-42+(int)(radius*.64);
            for(int y=base;y<=top;y++){
                int vein=hash(i/2,y/2,j/2);
                String stone=vein<3 ? "deepslate_gold_ore" : vein<8 ? "deepslate_iron_ore" : "deepslate";
                s.set(cx+i,y,cz+j,y==top ? TILE : stone);
            }
            if(terrace>0 && radius-terrace*4<1.1)
                s.set(cx+i,top,cz+j,Math.abs(i)<=1 ? "ochre_froglight" : "yellow_terracotta");
        }
        // Pórtico de carga sobre a ponte, com os apoios fora do caminho.
        for(int z:new int[]{16,52}){
            box(s,cx-1,F-16,z-1,cx+1,F+14,z+1,DARK);
            for(int h=-12;h<=12;h+=6)box(s,cx-1,F+h,z-1,cx+1,F+h,z+1,"yellow_terracotta");
        }
        for(int z=13;z<=55;z++){
            for(int x:new int[]{cx-1,cx+1}){
                s.set(x,F+14,z,"yellow_terracotta");
                s.set(x,F+18,z,"yellow_terracotta");
                s.set(x,F+14+Math.abs(z%8-4),z,"yellow_terracotta");
            }
            s.set(cx,F+18,z,DARK);
        }
        box(s,cx-2,F+15,20,cx+2,F+17,24,"yellow_terracotta");
        box(s,cx-2,F+16,20,cx+2,F+16,24,"light_blue_stained_glass");
        box(s,cx,F+5,23,cx,F+14,23,"chain");
        box(s,cx-1,F+3,22,cx+1,F+4,24,"raw_iron_block");
    }
    private NexusArchitecture(){}
}
