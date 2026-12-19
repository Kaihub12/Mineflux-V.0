package br.com.mineflux.core;

/** Abertura de tela em espera: coleta nova na mesma fase não invalida o pedido. */
public record RoundViewRequest(String id, boolean active, boolean pending, boolean sold) {
    public static RoundViewRequest from(MiningRound round) {
        return new RoundViewRequest(round.id(), round.active(), round.pending(), round.sold());
    }

    public boolean matches(MiningRound current) {
        return current != null && id.equals(current.id()) && active == current.active()
                && pending == current.pending() && sold == current.sold();
    }
}
