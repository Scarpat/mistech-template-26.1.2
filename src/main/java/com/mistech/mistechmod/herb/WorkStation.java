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

    /** Onde a câmera fica: quanto acima da superfície de trabalho e quanto para o lado de quem trabalha, em blocos. */
    default float cameraHeight() {
        return 0.85F;
    }

    default float cameraBack() {
        return 0.45F;
    }

    /** O que a mão principal precisa segurar para trabalhar aqui (pilão, bule, tambor: mão vazia; entalhe: a faca). */
    default boolean canHold(net.minecraft.world.item.ItemStack mainHand) {
        return mainHand.isEmpty();
    }

    /** A câmera olha de frente para este lado do bloco (entalhe); null = do lado de quem trabalha. */
    default net.minecraft.core.@org.jspecify.annotations.Nullable Direction viewSide() {
        return null;
    }

    /** Modo de pontos (entalhe): a mão anda livre pela face; clicar com a faca em cima do ponto marcado é um golpe. */
    default boolean pointMode() {
        return false;
    }

    /** No modo de pontos: o ponto da vez, no cursor da tela (-1..1, x para a direita, y para baixo), ou null. */
    default float @org.jspecify.annotations.Nullable [] target() {
        return null;
    }

    /** Modo de pontos: quantas opções tem o seletor à esquerda (runas, animais); 0 = sem seletor. Clicar numa = lado 10+i. */
    default float selectorX() {
        return -1.35F;
    }

    default int selectorSize() {
        return 0;
    }

    /** Modo de pontos: o aviso quando o clique erra o alvo. */
    default String missKey() {
        return "mistech.carve.miss";
    }

    /** O aviso quando o trabalho termina (padrão: a tradução de doneKey()). */
    default net.minecraft.network.chat.Component doneMessage() {
        return net.minecraft.network.chat.Component.translatable(doneKey());
    }

    /** A dica na tela (padrão: a tradução de hintKey()). */
    default net.minecraft.network.chat.Component hint() {
        return net.minecraft.network.chat.Component.translatable(hintKey());
    }

    /** Em vez do mouse: cada clique (esquerdo = lado 0, direito = lado 1) é um golpe. Tambor. */
    default boolean clickMode() {
        return false;
    }

    /** Um golpe de um lado (modo de clique); as outras estações ignoram o lado. */
    default void work(ServerLevel level, Player player, int side) {
        work(level, player);
    }
}
