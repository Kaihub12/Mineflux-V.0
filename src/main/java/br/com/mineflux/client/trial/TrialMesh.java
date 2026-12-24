package br.com.mineflux.client.trial;

import java.util.ArrayList;
import java.util.List;

/** Small, deterministic world-space meshes for the observer's own exercise.
 * No state changes, randomized particles, texture dependencies or simulation.
 */
final class TrialMesh {
    static final double Y=65.045;
    static final int FRAME=0x182830, SIDE=0x32464a, COPPER=0xb38d5d, BONE=0xffe3ae;
    static final int AZURE=0x82d8e2, AMBER=0xffc36c, MINT=0x8ee2b3, ASH=0x878a89;
    static final int DANGER=0xe98764;
    static final int MAX_QUADS=768;
    record Point(double x,double y,double z){}
    record Quad(Point a,Point b,Point c,Point d,int rgb){
        double x(){return (a.x+b.x+c.x+d.x)*.25;}
        double y(){return (a.y+b.y+c.y+d.y)*.25;}
        double z(){return (a.z+b.z+c.z+d.z)*.25;}
    }
    private final ArrayList<Quad> quads=new ArrayList<>();
    List<Quad> mesh(){return List.copyOf(quads);}
    void quad(Point a,Point b,Point c,Point d,int rgb){
        if(quads.size()>=MAX_QUADS)throw new IllegalStateException("Trial cue geometry exceeded its budget");
        quads.add(new Quad(a,b,c,d,rgb));
    }
    void plane(double x0,double z0,double x1,double z1,double y,int color){
        if(x1<=x0||z1<=z0)return;
        quad(new Point(x0,y,z0),new Point(x0,y,z1),new Point(x1,y,z1),new Point(x1,y,z0),color);
    }
    /** A shallow bevel with real depth. Uses two facing materials so it reads as inlaid metal. */
    void line(double ax,double az,double bx,double bz,double y,double width,int color,boolean raised){
        double dx=bx-ax,dz=bz-az,l=Math.hypot(dx,dz); if(l<=1e-6)return;
        double px=-dz/l,pz=dx/l,w=width*.5;
        Point a=new Point(ax+px*w,y,az+pz*w),b=new Point(bx+px*w,y,bz+pz*w),
                c=new Point(bx-px*w,y,bz-pz*w),d=new Point(ax-px*w,y,az-pz*w);
        // dark contrasting bed extends slightly beyond the bright inlay.
        double k=w+.025;double floor=y-.006;
        quad(new Point(ax+px*k,floor,az+pz*k),new Point(bx+px*k,floor,bz+pz*k),
                new Point(bx-px*k,floor,bz-pz*k),new Point(ax-px*k,floor,az-pz*k),FRAME);
        quad(a,b,c,d,color);
        if(raised){
            double h=.04;
            quad(a,new Point(a.x,y-h,a.z),new Point(b.x,y-h,b.z),b,SIDE);
            quad(d,c,new Point(c.x,y-h,c.z),new Point(d.x,y-h,d.z),COPPER);
        }
    }
    /** Beam in a vertical plane, open slab foil; endpoints are the actual displayed geometry. */
    void beam(Point a,Point b,double w,int color){
        double dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z;
        double len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<.00001)return;
        double ux,uy,uz;
        if(Math.abs(dy/len)>.98){ux=1;uy=0;uz=0;}else{
            double h=Math.hypot(dx,dz);ux=-dz/h;uy=0;uz=dx/h;
        }
        double vx=(dy*uz-dz*uy)/len,vy=(dz*ux-dx*uz)/len,vz=(dx*uy-dy*ux)/len;
        var aa=offset(a,ux,uy,uz,vx,vy,vz,-w,-w);var ab=offset(a,ux,uy,uz,vx,vy,vz,w,-w);
        var ac=offset(a,ux,uy,uz,vx,vy,vz,w,w);var ad=offset(a,ux,uy,uz,vx,vy,vz,-w,w);
        var ba=offset(b,ux,uy,uz,vx,vy,vz,-w,-w);var bb=offset(b,ux,uy,uz,vx,vy,vz,w,-w);
        var bc=offset(b,ux,uy,uz,vx,vy,vz,w,w);var bd=offset(b,ux,uy,uz,vx,vy,vz,-w,w);
        quad(aa,ba,bb,ab,SIDE);quad(ab,bb,bc,ac,color);quad(ac,bc,bd,ad,color);quad(ad,bd,ba,aa,COPPER);
        quad(aa,ab,ac,ad,FRAME);quad(ba,bd,bc,bb,color);
    }
    private static Point offset(Point p,double ux,double uy,double uz,double vx,double vy,double vz,double u,double v){
        return new Point(p.x+ux*u+vx*v,p.y+uy*u+vy*v,p.z+uz*u+vz*v);
    }
    void ring(double x,double z,double radius,int sides,double y,int color,double thickness){
        for(int i=0;i<sides;i++){
            double a=Math.PI*2*i/sides,b=Math.PI*2*(i+1)/sides;
            line(x+radius*Math.cos(a),z+radius*Math.sin(a),x+radius*Math.cos(b),z+radius*Math.sin(b),y,thickness,color,false);
        }
    }
    /** Broken corners remain unmistakable in desaturated footage. */
    void corners(double x,double z,double r,double length,double y,int color){
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            double bx=x+sx*r,bz=z+sz*r;
            line(bx,bz,bx-sx*length,bz,y,.085,color,false);
            line(bx,bz,bx,bz-sz*length,y,.085,color,false);
        }
    }
    /** Low open diamond above the floor, not a fake solid obstacle. */
    void flatDiamond(double x,double z,double y,double r,int color){
        line(x-r,z,x,z+r,y,.065,color,false);line(x,z+r,x+r,z,y,.065,color,false);
        line(x+r,z,x,z-r,y,.065,color,false);line(x,z-r,x-r,z,y,.065,color,false);
    }
    void diamond(double x,double z,double y,double r,int color){
        Point p=new Point(x-r,y,z),q=new Point(x,y,z+r),t=new Point(x+r,y,z),b=new Point(x,y,z-r);
        beam(p,q,.025,color);beam(q,t,.025,color);beam(t,b,.025,color);beam(b,p,.025,color);
    }
}
