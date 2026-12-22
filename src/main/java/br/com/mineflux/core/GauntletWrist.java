package br.com.mineflux.core;

/** Origem cosmética do traço, no lado da mão secundária do jogador observado. Não escolhe alvos. */
public final class GauntletWrist {
    /** Em yaw 0 o jogador olha para +Z: à sua esquerda está +X (yaw -90). */
    public static float offhandYaw(float actorYaw, boolean mainArmRight) {
        return actorYaw + (mainArmRight ? -90f : 90f);
    }
    private GauntletWrist() {}
}
