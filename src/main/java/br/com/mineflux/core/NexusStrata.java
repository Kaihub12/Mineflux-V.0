package br.com.mineflux.core;

/** Referência geológica estática do Nexus e dos cortes das minas. */
final class NexusStrata {
    private NexusStrata(){}
    // Uma cicatriz contínua, torcida conforme se aproxima das bordas leste e oeste.
    static double fault(int x,int z){
        return z+87-.0048*x*x-.25*x-9*Math.sin(.028*x);
    }
    static double layer(int x,int h,int z){
        return h+3.4*Math.sin(.14*x+.09*z)+1.45*Math.sin(.32*z-.18*x)+.055*x;
    }
    static int speckle(int x,int h,int z){
        return Math.floorMod(x*73428767^h*425623^z*912931,100);
    }
}
