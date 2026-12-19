package br.com.mineflux.client;

import java.util.EnumSet;

/** Navegar pode repetir, mas fechar ou acionar um botão exige uma nova pressão. */
public final class MinePlannerInput {
    public enum Key { ESCAPE, ENTER, NUMPAD_ENTER, SPACE }
    private final EnumSet<Key> held = EnumSet.noneOf(Key.class);

    public boolean firstPress(Key key) { return held.add(key); }
    public void release(Key key) { held.remove(key); }
}
