package br.com.mineflux.client.hologram;

import br.com.mineflux.core.GauntletProjectionSite;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/** Baked altar-local geometry, only from bounded packaged assets.
 * Coordinates in assets: Y up, -Z faces visitor. World transform is a proper Y rotation by pi.
 * No resource-pack override or untrusted server geometry. */
final class GauntletProjectionAssets {
    static final double STAGE_HEIGHT=.075;
    static final int MAX_BOXES=360, MAX_NORMAL_DASHES=340, MAX_MIN_DASHES=120;
    static final double MAX_FOREARM_SWING=22;
    record Point(double x,double y,double z) {
        Point plus(Point p){return new Point(x+p.x,y+p.y,z+p.z);}
        Point minus(Point p){return new Point(x-p.x,y-p.y,z-p.z);}
        Point times(double t){return new Point(x*t,y*t,z*t);}
        Point cross(Point p){return new Point(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x);}
        Point unit(){double length=Math.sqrt(x*x+y*y+z*z);if(length<.000001)throw bad("zero vector");return times(1/length);}
        Point lerp(Point p,double t){return plus(p.minus(this).times(t));}
        Point turnX(double cos,double sin){return new Point(x,y*cos-z*sin,y*sin+z*cos);}
        Point rotate(Point degrees){
            double xAngle=Math.toRadians(degrees.x),yAngle=Math.toRadians(degrees.y),zAngle=Math.toRadians(degrees.z);
            Point a=turnX(Math.cos(xAngle),Math.sin(xAngle));
            double cy=Math.cos(yAngle),sy=Math.sin(yAngle),cz=Math.cos(zAngle),sz=Math.sin(zAngle);
            Point b=new Point(a.x*cy+a.z*sy,a.y,-a.x*sy+a.z*cy);
            return new Point(b.x*cz-b.y*sz,b.x*sz+b.y*cz,b.z);
        }
    }
    record Quad(Point a,Point b,Point c,Point d,int rgb){}
    record Box(String name,List<Quad> mesh,boolean forearm,boolean emitter){}
    enum Group { CUFF,PALM,FINGERS }
    record Dash(List<Quad> mesh,Group group,float phase,int bit){}
    record Stone(List<Quad> mesh,int bit){}
    record Projection(List<Dash> dashes,List<Stone> stones,Point wristFace){}
    record Data(List<Box> stage,List<Box> character,Projection normal,Projection minimal,Point forearmPivot,Point reality){}
    private record Joint(Point pivot,String parent){}
    private static final Point HEIGHT=new Point(0,STAGE_HEIGHT,0);
    private static final int[][] FACE={{0,4,7,3},{1,2,6,5},{0,3,2,1},{4,5,6,7},{3,7,6,2},{0,1,5,4}};
    private static final float[] SHADE={.73f,.9f,.86f,.68f,1f,.52f};
    private static final String DIRECTORY="/assets/mineflux/hologram/";
    static Data load() throws IOException {
        JsonObject stage=read("stage.json"),titan=read("titan.json");
        Map<String,Joint> joints=new HashMap<>();
        for(JsonElement e:array(titan,"joints",1,32)){
            JsonObject obj=e.getAsJsonObject();
            String joint=name(obj,"name");
            JsonElement parent=obj.get("parent");
            if(parent==null)throw bad("missing parent");
            if(joints.put(joint,new Joint(point(obj.get("pivot")),parent.isJsonNull()?null:parent.getAsString()))!=null)
                throw bad("duplicate joint");
        }
        for(String j:joints.keySet())descends(j,joints,"");
        Joint forearm=joints.get("l_forearm");
        if(forearm==null||!descends("l_gauntlet",joints,"l_forearm"))throw bad("raised-arm contract");
        JsonObject anchors=titan.getAsJsonObject("anchors");
        if(!"l_gauntlet".equals(name(anchors,"emitterJoint")))throw bad("emitter joint");
        Point reality=point(anchors.get("reality")).plus(HEIGHT);
        if(!inside(reality)||!inside(tilt(reality,forearm.pivot.plus(HEIGHT),Math.cos(Math.toRadians(MAX_FOREARM_SWING)),-Math.sin(Math.toRadians(MAX_FOREARM_SWING)))))
            throw bad("emitter escaped exhibit");
        List<Box> character=boxes(titan,joints,true,forearm.pivot.plus(HEIGHT));
        List<Box> stageBoxes=boxes(stage,Map.of(),false,null);
        if(stageBoxes.size()+character.size()>MAX_BOXES)throw bad("combined box budget");
        if(character.stream().noneMatch(Box::emitter))throw bad("no visible emitter");
        var normal=projection(read("gauntlet.json"),MAX_NORMAL_DASHES,"normal");
        var minimal=projection(read("gauntlet_min.json"),MAX_MIN_DASHES,"minimum");
        if(!normal.wristFace.equals(minimal.wristFace))throw bad("inconsistent wrists");
        return new Data(stageBoxes,character,normal,minimal,forearm.pivot.plus(HEIGHT),reality);
    }
    private static JsonObject read(String file) throws IOException {
        try(var stream=GauntletProjectionAssets.class.getResourceAsStream(DIRECTORY+file)){
            if(stream==null)throw new IOException("missing "+file);
            byte[] bytes=stream.readNBytes(512*1024+1);
            if(bytes.length>512*1024)throw bad("oversized "+file);
            JsonObject doc=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            if(doc.get("format").getAsInt()!=1)throw bad("unsupported "+file);
            return doc;
        }
    }
    private static IllegalArgumentException bad(String what){return new IllegalArgumentException("MineFlux exhibit: "+what);}
    private static JsonArray array(JsonObject object,String field,int min,int max){
        JsonArray a=object.getAsJsonArray(field);
        if(a==null||a.size()<min||a.size()>max)throw bad("invalid array: "+field);
        return a;
    }
    private static String name(JsonObject o,String key){
        String n=o.get(key).getAsString();
        if(n.isEmpty()||n.length()>100)throw bad("bad name");
        return n;
    }
    private static Point point(JsonElement e){
        JsonArray a=e.getAsJsonArray();if(a.size()!=3)throw bad("point length");
        return new Point(number(a.get(0),-360,360),number(a.get(1),-360,360),number(a.get(2),-360,360));
    }
    private static double number(JsonElement e,double min,double max){
        double n=e.getAsDouble();
        if(!Double.isFinite(n)||n<min||n>max)throw bad("invalid number");
        return n;
    }
    private static int color(JsonObject o){
        String s=o.get("rgb").getAsString();
        if(!s.matches("#[a-fA-F0-9]{6}"))throw bad("RGB");
        return Integer.parseInt(s.substring(1),16);
    }
    private static boolean descends(String joint,Map<String,Joint> joints,String ancestor){
        boolean found=false;
        var visited=new HashSet<String>();
        while(joint!=null){
            if(!visited.add(joint)||!joints.containsKey(joint))throw bad("joint cycle or orphan: "+joint);
            if(joint.equals(ancestor))found=true;
            joint=joints.get(joint).parent;
        }
        return found;
    }
    private static List<Box> boxes(JsonObject doc,Map<String,Joint> joints,boolean character,Point pivot){
        List<Box> boxes=new ArrayList<>();
        Set<String> names=new HashSet<>();
        for(JsonElement e:array(doc,"cuboids",1,MAX_BOXES)){
            JsonObject o=e.getAsJsonObject();
            String name=name(o,"name");
            if(!names.add(name))throw bad("duplicate box "+name);
            Point center=point(o.get("center")),size=point(o.get("size"));
            Point rotation=o.has("rotation")?point(o.get("rotation")):new Point(0,0,0);
            if(size.x<=0||size.y<=0||size.z<=0||size.x>4||size.y>4||size.z>4)throw bad("size "+name);
            if(character)center=center.plus(HEIGHT);
            boolean moving=character&&descends(name(o,"joint"),joints,"l_forearm");
            Point[] corners=new Point[8];
            for(int i=0;i<8;i++){
                Point vertex=new Point((i==1||i==2||i==5||i==6?1:-1)*size.x*.5,
                        (i==2||i==3||i==6||i==7?1:-1)*size.y*.5,(i>=4?1:-1)*size.z*.5);
                vertex=vertex.rotate(rotation).plus(center);
                if(!inside(vertex))throw bad("box "+name+" outside envelope: "+vertex);
                if(moving){
                    // Bound the entire swung arc, not just its extrema.
                    for(double angle=0;angle<=MAX_FOREARM_SWING;angle+=.5){
                        double r=Math.toRadians(angle);
                        if(!inside(tilt(vertex,pivot,Math.cos(r),-Math.sin(r))))throw bad("moving box outside envelope: "+name);
                    }
                }
                corners[i]=vertex;
            }
            boolean emissive=o.has("emissive")&&o.get("emissive").getAsBoolean();
            boxes.add(new Box(name,cuboid(corners,color(o),emissive),moving,emissive&&name.equals("gauntlet_reality_stone")));
        }
        return List.copyOf(boxes);
    }
    private static Projection projection(JsonObject doc,int max,String lod){
        if(!lod.equals(name(doc,"lod")))throw bad("lod");
        Point wrist=point(doc.getAsJsonObject("anchors").get("wristFace"));
        List<Dash> dashes=new ArrayList<>();
        for(JsonElement e:array(doc,"segments",1,max)){
            JsonObject o=e.getAsJsonObject();
            Point a=point(o.get("a")),b=point(o.get("b"));
            double radius=number(o.get("radius"),.001,.05);
            String role=name(o,"role");
            // Geometry LOD also preserves legibility of major structural strokes at
            // 720p. Widths are bounded in world units; rod ends remain at authored
            // dash endpoints, so no stretching along the lines or screen-space glow.
            if(role.equals("shell")||role.equals("rim"))
                radius=Math.max(radius,lod.equals("minimum")?.029:.017);
            float phase=(float)number(o.get("phase"),0,1);
            int bit=o.get("bit").getAsInt();
            if(bit!=0&&!one(bit))throw bad("stone bit dash");
            Group group=Group.valueOf(name(o,"group").toUpperCase(java.util.Locale.ROOT));
            var mesh=rod(a,b,radius,color(o));
            verify(mesh);
            dashes.add(new Dash(mesh,group,phase,bit));
        }
        List<Stone> stones=new ArrayList<>();int mask=0;
        for(JsonElement e:array(doc,"stones",6,6)){
            JsonObject o=e.getAsJsonObject();
            int bit=o.get("bit").getAsInt();if(!one(bit)||(mask&bit)!=0)throw bad("duplicate stone");
            mask|=bit;
            Point p=point(o.get("center"));
            double r=number(o.get("radius"),.01,.25)*.85;
            // Octahedral core instead of a fake solid face on the projected shell.
            Point up=p.plus(new Point(0,r,0)),down=p.plus(new Point(0,-r,0));
            Point[] ring={p.plus(new Point(-r,0,0)),p.plus(new Point(0,0,-r)),p.plus(new Point(r,0,0)),p.plus(new Point(0,0,r))};
            ArrayList<Quad> faces=new ArrayList<>();
            int rgb=color(o);
            for(int i=0;i<4;i++){Point a=ring[i],b=ring[(i+1)%4];faces.add(new Quad(up,b,a,a,rgb));faces.add(new Quad(down,a,b,b,shade(rgb,.78)));}
            verify(faces);stones.add(new Stone(List.copyOf(faces),bit));
        }
        if(mask!=63||!inside(wrist))throw bad("projection anchors");
        return new Projection(List.copyOf(dashes),List.copyOf(stones),wrist);
    }
    private static boolean one(int bit){return bit>0&&bit<=32&&(bit&(bit-1))==0;}
    private static boolean inside(Point p){
        double x=GauntletProjectionSite.X-p.x,y=GauntletProjectionSite.Y+p.y,z=GauntletProjectionSite.Z-p.z;
        return x>=GauntletProjectionSite.MIN_X-1e-5&&x<=GauntletProjectionSite.MAX_X+1e-5&&
                y>=GauntletProjectionSite.MIN_Y-1e-5&&y<=GauntletProjectionSite.MAX_Y+1e-5&&
                z>=GauntletProjectionSite.MIN_Z-1e-5&&z<=GauntletProjectionSite.MAX_Z+1e-5;
    }
    private static void verify(List<Quad> mesh){
        for(Quad q:mesh)for(Point p:List.of(q.a,q.b,q.c,q.d))if(!inside(p))throw bad("beam outside envelope");
    }
    static Point tilt(Point p,Point pivot,double c,double s){return p.minus(pivot).turnX(c,s).plus(pivot);}
    static List<Quad> rod(Point a,Point b,double radius,int rgb){
        Point axis=b.minus(a).unit();
        Point guide=Math.abs(axis.y)>.95?new Point(1,0,0):new Point(0,1,0);
        Point u=axis.cross(guide).unit().times(radius),v=axis.cross(u).unit().times(radius);
        // u/v as cross-section axes; side order yields the same closed winding as a cube.
        Point[] p={a.minus(u).minus(v),a.plus(u).minus(v),a.plus(u).plus(v),a.minus(u).plus(v),
                b.minus(u).minus(v),b.plus(u).minus(v),b.plus(u).plus(v),b.minus(u).plus(v)};
        return cuboid(p,rgb,true);
    }
    private static List<Quad> cuboid(Point[] p,int rgb,boolean emissive){
        List<Quad> mesh=new ArrayList<>(6);
        for(int i=0;i<FACE.length;i++){
            int[] f=FACE[i];mesh.add(new Quad(p[f[0]],p[f[1]],p[f[2]],p[f[3]],
                    shade(rgb,emissive?.86+.14*SHADE[i]:SHADE[i])));
        }
        return List.copyOf(mesh);
    }
    static int shade(int rgb,double light){
        int red=Math.clamp((int)Math.round((rgb>>16&255)*light),0,255),green=Math.clamp((int)Math.round((rgb>>8&255)*light),0,255),
                blue=Math.clamp((int)Math.round((rgb&255)*light),0,255);
        return red<<16|green<<8|blue;
    }
    private GauntletProjectionAssets(){}
}
