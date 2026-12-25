package br.com.mineflux.client;

/** Pixel coordinates in the current Minecraft GUI scale; tiny screens retain navigation and actions. */
record TestsLayout(int x,int y,int w,int h,boolean heading,boolean summary,boolean details,Rect category,Rect navigation,
                   Rect objectiveNav,int infoY,int objectiveY,int objectiveRows,int statusY,Rect actions,Rect footer){
    record Rect(int x,int y,int w,int h){int right(){return x+w;}int bottom(){return y+h;}}
    static TestsLayout fit(int width,int height){
        int w=Math.max(84,Math.min(450,width-8)),h=Math.max(106,Math.min(296,height-6));
        int x=(width-w)/2,y=(height-h)/2;
        int inner=x+7,available=w-14;boolean heading=h>=145,summary=h>=122,details=h>=206;
        int head=heading?21:3;
        Rect cat=new Rect(inner,y+head,available,18),nav=new Rect(inner,y+head+20,available,18);
        Rect actions=new Rect(inner,y+h-45,available,18),foot=new Rect(inner,y+h-24,available,18);
        int status=actions.y()-12,info=nav.bottom()+3,obj=info+47;
        int rows=Math.max(1,(status-19-obj)/10);
        Rect objNav=new Rect(inner,status-19,available,16);
        return new TestsLayout(x,y,w,h,heading,summary,details,cat,nav,objNav,info,obj,rows,status,actions,foot);
    }
    Rect edgeLeft(Rect r){int k=Math.min(28,r.w()/4);return new Rect(r.x(),r.y(),k,r.h());}
    Rect edgeRight(Rect r){int k=Math.min(28,r.w()/4);return new Rect(r.right()-k,r.y(),k,r.h());}
    Rect center(Rect r){int k=Math.min(28,r.w()/4);return new Rect(r.x()+k+2,r.y(),r.w()-2*k-4,r.h());}
    Rect narrow(Rect r){int k=Math.min(110,r.w()/2-2);return new Rect(r.right()-k,r.y(),k,r.h());}
    Rect wide(Rect r){return new Rect(r.x(),r.y(),r.w()-narrow(r).w()-4,r.h());}
}
