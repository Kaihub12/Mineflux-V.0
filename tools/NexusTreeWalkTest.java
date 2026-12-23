package br.com.mineflux.core;


/** Compara com a malha congelada, mas não usa as constantes de forma do candidato como oráculo. */
public final class NexusTreeWalkTest {
    private static void need(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static final int SIDE=65;
    private static String get(String[][][] grid,int x,int y,int z){
        String b=grid[y-63][z+11][x];return b==null?"minecraft:air":b;
    }
    private static int distanceToGate(int x,int z){return (x-32)*(x-32)+(z+16)*(z+16)+1;}
    public static void main(String[] args){
        String[][][] grid=new String[6][40][SIDE];
        HubLayout.build((x,y,z,b)->{if(x>=0&&x<SIDE&&y>=63&&y<=68&&z>=-11&&z<=28)grid[y-63][z+11][x]=b;});
        // 3 de largura com espaço para a cabeça e suporte real sob todo o percurso, inclusive a curva.
        for(int z=-8;z<=5;z++){
            int x=26+Math.max(0,z);
            for(int dx=-1;dx<=1;dx++){
                need(!get(grid,x+dx,63,z).equals("minecraft:air")&&!get(grid,x+dx,64,z).equals("minecraft:air"),"piso sem apoio");
                for(int y=65;y<=67;y++)need(get(grid,x+dx,y,z).equals("minecraft:air"),"alameda bloqueada");
            }
        }
        need(distanceToGate(31,5)>13*13 && distanceToGate(26,-8)<13*13,"aproximação não cruza o raio da árvore");
        TreeArrival pulse=new TreeArrival();pulse.update(200,distanceToGate(31,5));need(pulse.age(200)<0,"pulso antecipado");
        pulse.update(220,distanceToGate(26,-8));need(pulse.age(220)==0,"pulso perdido");
        need(get(grid,59,64,16).equals("minecraft:ochre_froglight"),"ponta da seta");
        for(int dx:new int[]{-2,-1,1,2}){
            need(get(grid,59+dx,64,16-Math.abs(dx)).equals("mineflux:flux_steel_block"),"braço ao norte da ponta");
            need(get(grid,59+dx,64,16+Math.abs(dx)).equals("mineflux:flux_steel_tiles"),"seta antiga persistiu");
        }
        need(NexusPlan.walkingLines().contains(NexusTreeWalk.AXIS),"minimapa sem alameda");
        int[] tally=new int[2];
        NexusSnapshots.changes(39,HubLayout::build,(x,y,z,oldState,newState)->{
            need(y==64 && !oldState.equals("minecraft:air") && !newState.equals("minecraft:air"),"delta fora do piso sólido");
            boolean garden=x>=24&&x<=31&&z>=-10&&z<=5, cargo=x>=55&&x<=62&&z>=14&&z<=25;
            need(garden||cargo,"fora dos dois polígonos");tally[garden?0:1]++;
        });
        need(tally[0]>=45 && tally[0]<=60 && tally[1]>=8 && tally[1]<=18,"delta imprevisto");
        System.out.printf("Nexus v39→v40: %d substituições no jardim + %d na doca; zero adições/remoções. Alameda: 3 livres, chegada cosmética confirmada no núcleo puro.%n",tally[0],tally[1]);
    }
    private NexusTreeWalkTest(){}
}
