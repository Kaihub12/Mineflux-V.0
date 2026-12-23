package br.com.mineflux.client;

/** Faixas de pixels lógicos utilizadas tanto para widgets como para as linhas de hardware. */
record PerformanceLayout(int top,int buttonX,int buttonWidth) {
    static final int BUTTON_HEIGHT=20;
    static PerformanceLayout fit(int width,int height){
        int w=Math.max(1,Math.min(180,(width-24)/2));
        return new PerformanceLayout(Math.max(0,height/2-86),width/2-w-3,w);
    }
    int textY(int row){return top+row*12;}
    int buttonY(int row){return top+72+(row==2?48:row*23);}
    int statusY(){return top+145;}
}
