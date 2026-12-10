package com.mistech.mistechmod.harmony;

/**
 * Tudo que guarda ou gasta Vibe na Harmonia. Vibe aqui é energia: nasce no lugar (vibe.Vibe), é captada
 * pelos geradores (Portal de Sinos), anda pelos Canos de Cobre Cantante e é guardada no Tanque Harmônico.
 */
public interface VibeHolder {
    int getVibe();

    int getCapacity();

    /** Recebe até {@code amount}; devolve quanto aceitou. */
    int receiveVibe(int amount, boolean simulate);

    /** Baterias só recebem o que sobra depois das máquinas, e não mandam Vibe para outras baterias. */
    default boolean isBattery() {
        return false;
    }
}
