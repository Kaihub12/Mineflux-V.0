#!/usr/bin/env python3
"""Diagnostic algebra probe of the actual Java GloveEnergy vertex-emission methods.
Uses minimal matrix/vertex stubs; does NOT exercise the Minecraft renderer or measure FPS.
Run from the repository root with Java 21 javac/java on PATH."
"""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
source=Path('src/main/java/br/com/mineflux/client/GloveEnergy.java').read_text()
def snippet(fn):
    start=source.index(fn); body=source.index('{',start); depth=1
    for k in range(body+1,len(source)):
        depth+=(source[k]=='{')-(source[k]=='}')
        if not depth: return source[start:k+1]
    raise RuntimeError(fn)
pieces=[snippet(x) for x in ['private static void glint','private static int tint','private record Ribbon']]
qa=r"""
import java.util.*;
class SurfaceProbe {
 static final int[] STONE={0xA554FF,0x258AFC,0xF3395E,0xFF8419,0x17C586,0xFFD523};
 record Vec3(double x,double y,double z){}
 record Matrix4f(boolean mirror){}
 static class GemSignature {interface Stroke {void line(double x,double y,double z,double X,double Y,double Z,double width,int color);}}
 record V(double x,double y,double z){}
 static class VertexConsumer {
   List<V> vs=new ArrayList<>(); List<Integer> cs=new ArrayList<>();
   VertexConsumer addVertex(float x,float y,float z){vs.add(new V(x,y,z));return this;}
   VertexConsumer addVertex(Matrix4f m,float x,float y,float z){return addVertex(m.mirror?-x:x,y,z);}
   VertexConsumer setColor(int rgb){cs.add(rgb);return this;}
 }
 static void req(boolean b){if(!b)throw new AssertionError();}
 static double face(V a,V b,V c){return (b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x);}
"""
qa+='\n'.join(pieces)
qa+=r"""
 public static void main(String[] args){
  int facets=0,strokes=0;
  for(int i=0;i<6;i++)for(int q=0;q<128;q++)for(boolean mirror:new boolean[]{false,true})for(boolean seat:new boolean[]{false,true}){
    var b=new VertexConsumer();
    glint(new Matrix4f(mirror),b,i,mirror,q/4.,seat?18:12,seat);
    req(b.vs.size()==0||b.vs.size()==8);
    if(b.vs.isEmpty())continue;
    for(int t:new int[]{0,4})req(face(b.vs.get(t),b.vs.get(t+1),b.vs.get(t+2))>0);
    for(V v:b.vs)req(Math.abs(v.x)<=.1&&Math.abs(v.y)<=.1&&v.z>0&&v.z<.003);
    req(b.cs.size()==b.vs.size()&&b.cs.stream().allMatch(c->(c>>>24)==255));
    facets++;
  }
  for(boolean mirror:new boolean[]{false,true})for(boolean high:new boolean[]{false,true})for(int i=0;i<6;i++)
  for(double theta=0;theta<2*Math.PI;theta+=.12){
   var b=new VertexConsumer();
   Ribbon ribbon=new Ribbon(new Vec3(.3,-.2,-1),new Vec3(mirror?-1:1,0,0),
     new Vec3(0,1,0),new Vec3(0,0,1),b,high,.21);
   ribbon.line(-.2*Math.cos(theta),-.2*Math.sin(theta),0,.2*Math.cos(theta),.2*Math.sin(theta),0,.01,STONE[i]);
   req(b.vs.size()==(high?8:4)); req(new HashSet<>(b.cs).size()==2);
   for(int t=0;t<b.vs.size();t+=4)req(face(b.vs.get(t),b.vs.get(t+1),b.vs.get(t+2))>0);
   for(V v:b.vs)req(v.z<-.98&&v.z>-1.02);strokes++;
  }
  System.out.println("Socket surface: "+facets+" visible sweep samples, winding valid on both hands; "+strokes+" ribbon samples with 4/8 vertices and 2 distinct lit tones.");
 }
}
"""
with TemporaryDirectory() as t:
    p=Path(t,'SurfaceProbe.java');p.write_text(qa)
    subprocess.run(['javac',p],check=True)
    subprocess.run(['java','-cp',t,'SurfaceProbe'],check=True)
