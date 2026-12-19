package br.com.mineflux.client;

import br.com.mineflux.core.InterfaceLanguage;

/** Números da interface do MineFlux seguem a preferência do mod, não a do jogo. */
final class HudNumber {
    static String shortValue(double value) {
        return InterfaceLanguage.shortValue(value, MineFluxLocale.locale());
    }

    static String format(String pattern, Object... values) {
        return String.format(MineFluxLocale.locale(), pattern, values);
    }

    private HudNumber(){}
}
