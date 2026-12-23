package br.com.mineflux.core;

/** Identifica uma descoberta secreta por aproximação deliberada, sem depender de passagens repetidas. */
public final class HiddenNexusDiscovery {
    private HiddenNexusDiscovery() {}

    public static int find(int x,int y,int z,boolean crouching,int[][] sites) {
        if(!crouching || sites==null) return -1;
        for(int i=0;i<sites.length;i++){
            int[] site=sites[i];
            if(site.length<3 || Math.abs((long)y-site[1])>1) continue;
            long dx=(long)x-site[0],dz=(long)z-site[2];
            // Rejeita diferenças grandes antes de elevar ao quadrado (inclusive fora do Nexus).
            if(Math.abs(dx)>1 || Math.abs(dz)>1) continue;
            if(dx*dx+dz*dz<=1) return i;
        }
        return -1;
    }
}
