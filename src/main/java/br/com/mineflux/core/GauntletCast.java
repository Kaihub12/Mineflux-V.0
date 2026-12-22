package br.com.mineflux.core;

/** Resultado de apresentação de uma seleção já validada pelo servidor. A recarga continua baseada na seleção original. */
public record GauntletCast(int selection, int spent) {
    public int effects() { return selection & ~spent; }

    /** Somente as Joias aplicadas aparecem no gesto; o Estalo continua sendo um único gesto. */
    public int gesture() {
        int active=effects();
        return active==0 ? 0 : selection==Infinity.ALL ? Infinity.ALL : active;
    }

    /** Zero se a ação não tem onda; senão, o mesmo marcador do gesto confirmado enviado ao cliente. */
    public int impactTicks() {
        return (effects()&Infinity.POWER)==0 ? 0 : Infinity.travelTicks(gesture());
    }
}
