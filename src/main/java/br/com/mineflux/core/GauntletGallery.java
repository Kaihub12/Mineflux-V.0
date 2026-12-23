package br.com.mineflux.core;

/** Logical GUI pixels. Native 720p and the 320×180 minimum share a single, non-scrolling hit map. */
public record GauntletGallery(int x,int y,int w,int h,int fieldX,int fieldY,int fieldW,int fieldH,
                              int detailX,int detailW,int footerY,int nodeSize) {
    public static GauntletGallery at(int width,int height){
        int w=Math.max(1,Math.min(550,width-8)),h=Math.max(1,Math.min(320,height-8));
        int x=(width-w)/2,y=(height-h)/2,px=x+6,py=y+24;
        int d=Math.clamp(w*37/100,Math.min(104,w/2),194);
        int fw=Math.max(1,w-d-18),fy=y+h-39;
        return new GauntletGallery(x,y,w,h,px,py,fw,Math.max(1,fy-py-3),px+fw+5,d,fy,
                Math.clamp(Math.min(fw/8,(fy-py)/5),12,32));
    }
    // Indexed clockwise: I/II frame the crown; IV/V frame the cuff.
    public int nodeX(int i){
        int percent=switch(i){case 0,4->26; case 1,3->74; case 2->91;default->9;};
        int r=nodeSize/2+1;
        return fieldX+Math.clamp(fieldW*percent/100,r,Math.max(r,fieldW-r));
    }
    public int nodeY(int i){
        int percent=switch(i){case 0,1->15;case 3,4->85;default->50;};
        int r=nodeSize/2+1;
        return fieldY+Math.clamp(fieldH*percent/100,r,Math.max(r,fieldH-r));
    }
    public int footerSlots(boolean prestige){return prestige?4:3;}
    public int buttonW(boolean prestige){
        int slots=footerSlots(prestige);return (w-10-(slots-1)*4)/slots;
    }
    public int buttonX(int slot,boolean prestige){
        int slots=footerSlots(prestige),bw=buttonW(prestige);
        return slot==slots-1?x+w-5-bw:x+5+slot*(bw+4);
    }
    public int buttonY(){return y+h-22;}
    public int middleX(){return fieldX+fieldW/2;}
    public int middleY(){return fieldY+fieldH/2;}
}
