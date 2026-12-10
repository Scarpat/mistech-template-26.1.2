package com.mistech.mistechmod.harmony;

import net.minecraft.core.BlockPos;

/**
 * Máquina da Harmonia que pode desafinar: o cobre dela oxida (STAGE 0..3, cera para) e ela canta uma nota
 * (0..6 = Dó..Si). Duas máquinas perto com notas vizinhas (segunda ou sétima) ficam em dissonância. Ver {@link Tuning}.
 */
public interface Tunable {
    BlockPos tunePos();

    int note();

    void setNote(int note);

    int stage();

    void setStage(int stage);

    boolean waxed();

    void setWaxed(boolean waxed);

    boolean dissonant();

    void setDissonant(boolean dissonant);

    /** Quanto está desafinada: estágio do cobre + 2 se em dissonância, até 4. */
    default int detune() {
        return Math.min(4, stage() + (dissonant() ? 2 : 0));
    }
}
