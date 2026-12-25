package br.com.mineflux.client.hologram;

/** Small floating samples for a deliberate stone demonstration; never a world effect or ability.
 * XYZ are in a unit-radius, palm-local box. Multiply by e.g. 0.42 blocks and attach to a
 * FRONT-facing sample space past the projected palm, not on top of the six sockets.
 * Every stroke can use the same line buffer as the exhibit and the selected stone's color.
 * Coordinates remain finite; at most 12 strokes per frame. */
public final class GauntletDemoStencil {
    private GauntletDemoStencil() {}
    @FunctionalInterface public interface Lines { void draw(float x, float y, float z, float x2, float y2, float z2, float light); }
    public static void emit(GauntletHologramMotion.Frame f, Lines lines) {
        if (lines == null || f == null || f.reduced() || f.demoMix() <= 0 || f.gesture() == GauntletHologramMotion.Gesture.NONE) return;
        float p=f.demoTravel(), a=.8f*f.demoMix();
        switch(f.gesture()) {
            case COMPRESS -> { // Two interlocked ore shoulders press in; their zigzag fracture is pulled apart.
                float closing=peak(p), split=.22f*Math.max(0,2*p-1); float left=-.64f+.23f*closing, right=-left;
                for(int s=-1;s<=1;s+=2) {float end=s==-1?left:right, edge=s*split;
                    lines.draw(end,-.36f,0,end,.36f,0,a); lines.draw(end,.36f,0,edge,.36f,.12f,a);
                    lines.draw(edge,.36f,.12f,.14f+edge,0,0,a); lines.draw(.14f+edge,0,0,edge,-.36f,-.12f,a);
                    lines.draw(edge,-.36f,-.12f,end,-.36f,0,a);
                }
            }
            case CROSS -> { // One moving sample vanishes into the left aperture, reappears at right, never crosses the gap.
                portal(lines,-.34f,a); portal(lines,.34f,a);
                float x=p<.5f?-.89f+1.1f*p:.34f+1.1f*(p-.5f);
                float m=(float)Math.min(1,Math.abs(p-.5f)*16); if(m>0){diamond(lines,x,0,.12f,.10f*m,a);}
            }
            case REWRITE -> { // An authored slab unfolds into a two-tier crystal profile; no transformed world block.
                float w=.48f-.12f*p, y=.18f+.31f*p;
                for(int s=-1;s<=1;s+=2) {float side=s*w, cap=s*.48f*(1-p);
                    lines.draw(cap,y,p*.16f,side,.12f,0,a); lines.draw(side,.12f,0,s*.88f*w,-.12f,-.08f,a);
                    lines.draw(s*.88f*w,-.12f,-.08f,cap,-y,p*.16f,a);
                }
                lines.draw(-.48f*(1-p),y,p*.16f,.48f*(1-p),y,p*.16f,a);
                lines.draw(-.48f*(1-p),-y,p*.16f,.48f*(1-p),-y,p*.16f,a);
                lines.draw(-w,.12f,0,0,.04f,+.22f,a); lines.draw(0,.04f,+.22f,w,.12f,0,a);
            }
            case TETHER -> { // Separated echo remains tethered to its own origin, then reunites.
                float away=.65f*peak(p); diamond(lines,-.28f,.0f,0,.20f,a); if(away>.001f){
                    diamond(lines,-.28f+away,.22f*peak(p),-.18f*peak(p),.19f,a*.75f);
                    lines.draw(-.28f,0,0,-.28f+away*.5f,-.16f*peak(p),-.12f*peak(p),a*.6f);
                    lines.draw(-.28f+away*.5f,-.16f*peak(p),-.12f*peak(p),-.28f+away,.22f*peak(p),-.18f*peak(p),a*.6f);
                }
            }
            case REWIND -> { // Clock ticks stay put while a chip follows the SAME trajectory forward then back.
                for(int i=0;i<5;i++) {float u=i*.25f;lines.draw(-.65f+1.3f*u,arc(u)-.10f,0,-.65f+1.3f*u,arc(u),0,a*.47f);}
                float u=peak(p); diamond(lines,-.65f+1.3f*u,arc(u)+.15f,.12f*u,.12f,a);
            }
            case FOCUS -> { // Distractors lose emphasis; a reticle converges on ONE of three samples without firing.
                for(int i=0;i<3;i++){float x=(i-1)*.50f, y=i==1?.18f:-.14f;
                    diamond(lines,x,y,0,i==1?.13f+.09f*p:.10f,i==1?a:a*(1f-.76f*p));}
            }
            case NONE -> { }
        }
    }
    private static float peak(float t){float n=1-Math.abs(2*t-1);return n*n*(3-2*n);}
    private static float arc(float u){return -.28f+.62f*4*u*(1-u);}
    private static void diamond(Lines l,float x,float y,float z,float r,float a){l.draw(x-r,y,z,x,y+r,z-r*.35f,a);l.draw(x,y+r,z-r*.35f,x+r,y,z,a);l.draw(x+r,y,z,x,y-r,z+r*.35f,a);l.draw(x,y-r,z+r*.35f,x-r,y,z,a);}
    private static void portal(Lines l,float x,float a){l.draw(x,0,-.30f,x,.38f,0,a);l.draw(x,.38f,0,x,0,.30f,a);l.draw(x,0,.30f,x,-.38f,0,a);l.draw(x,-.38f,0,x,0,-.30f,a);}
}
