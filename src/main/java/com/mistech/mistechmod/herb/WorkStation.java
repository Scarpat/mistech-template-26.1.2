package com.mistech.mistechmod.herb;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Bloco com modo "mãos à obra" (client.GrindClient): a câmera vai até ele, a ferramenta segue o mouse
 * e girar o mouse em círculos trabalha. Pilão (moer) e Bule (mexer o chá).
 */
public interface WorkStation {
    /** Ainda tem trabalho a fazer (senão o modo fecha). */
    boolean canWork();

    /** Uma volta de trabalho, já validada no servidor. Toca som e partículas. */
    void work(ServerLevel level, Player player);

    /** Tick da última volta, para limitar a velocidade e animar. */
    long getLastStroke();

    /** Altura da superfície de trabalho acima do bloco, em blocos (fundo da tigela, nível da água). */
    float workSurfaceY();

    /** Quanto a ferramenta anda a partir do centro, em blocos. */
    float toolReach();

    /** Chave de tradução da dica na tela e da mensagem de pronto. */
    String hintKey();

    String doneKey();

    /** Em vez de girar em círculos: segurar o botão esquerdo numa ponta e arrastar até a outra. */
    default boolean dragMode() {
        return false;
    }
}
