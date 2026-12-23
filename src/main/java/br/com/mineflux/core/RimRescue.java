package br.com.mineflux.core;

import java.util.function.BiPredicate;

/** Volta ao patamar da própria rodada; não é um encerramento nem um pagamento. */
public final class RimRescue {
    public record Landing(int x, int z) {}
    private RimRescue() {}

    /** Coordenadas de bloco dos pés relativas à câmara atribuída. */
    public static boolean eligible(MiningRound r, String roundId, int secondsLeft, int dx, int y, int dz) {
        return r!=null && r.active() && r.id().equals(roundId) && secondsLeft>0 && r.capacity()>0 && r.used()>=r.capacity()
                && dx>=-MineLayout.PIT && dx<=MineLayout.PIT && dz>=-MineLayout.PIT && dz<=MineLayout.PIT
                && y>MineLayout.FLOOR-MineLayout.DEPTH && y<=MineLayout.FLOOR;
    }

    /** Recorte imutável da câmara atribuída e dos pés do jogador; poderes não participam do resgate. */
    public record Site(int mine, boolean containsPlayer, int dx, int y, int dz) {}

    /** Decisão autoritativa comum ao pedido e à dica. Colisão e teleporte continuam no servidor. */
    public static boolean canReturn(MiningRound r, String requestedRound, int secondsLeft, Site site) {
        return site != null && site.containsPlayer() && r != null && r.mine() == site.mine()
                && eligible(r, requestedRound, secondsLeft, site.dx(), site.y(), site.dz());
    }

    /** Até seis candidatos no piso estático além das escadas, nunca na faixa que encerra. */
    public static Landing landing(int fromZ, BiPredicate<Integer,Integer> clear) {
        int near=fromZ<0?-1:1;
        for(int side:new int[]{near,-near}) for(int x:new int[]{0,-1,1}) {
            int z=side*(MineLayout.PIT+1);
            if(clear.test(x,z))return new Landing(x,z);
        }
        return null;
    }
}
