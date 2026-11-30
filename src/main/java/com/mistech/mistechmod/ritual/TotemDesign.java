package com.mistech.mistechmod.ritual;

import net.minecraft.util.StringRepresentable;

/**
 * Os animais-espírito dos totens. Cada um é um desenho de sulcos na face da tora: traços (listas de pontos, em
 * pixels 0..15 da face, x para a direita e y para baixo). No minigame a faca passa por cada ponto em ordem;
 * pontos seguidos do mesmo traço ficam ligados por um sulco. A textura final do totem segue o mesmo desenho.
 */
public enum TotemDesign implements StringRepresentable {
    OWL("owl", new int[][][]{
            {{3, 6}, {5, 4}, {7, 6}, {5, 8}, {3, 6}},       // olho esquerdo
            {{8, 6}, {10, 4}, {12, 6}, {10, 8}, {8, 6}},    // olho direito
            {{6, 9}, {7, 12}, {9, 9}}}),                    // bico
    WOLF("wolf", new int[][][]{
            {{2, 6}, {4, 1}, {6, 5}},                       // orelha esquerda
            {{9, 5}, {11, 1}, {13, 6}},                     // orelha direita
            {{4, 7}, {6, 8}},                               // olhos
            {{9, 8}, {11, 7}},
            {{5, 10}, {7, 14}, {10, 10}}}),                 // focinho
    BEAR("bear", new int[][][]{
            {{2, 4}, {4, 1}, {6, 3}},                       // orelhas redondas
            {{9, 3}, {11, 1}, {13, 4}},
            {{5, 7}},                                       // olhos
            {{10, 7}},
            {{6, 10}, {9, 10}, {7, 12}, {6, 10}},           // nariz
            {{5, 13}, {10, 13}}}),                          // boca
    SERPENT("serpent", new int[][][]{
            {{8, 1}, {11, 3}, {8, 6}, {5, 9}, {8, 12}, {11, 14}}, // corpo em S
            {{6, 2}},                                       // olhos
            {{10, 1}}}),
    EAGLE("eagle", new int[][][]{
            {{6, 3}, {10, 5}, {8, 8}},                      // bico curvo
            {{5, 4}},                                       // olho
            {{1, 9}, {4, 11}, {7, 10}, {11, 11}, {14, 9}}}); // asas abertas

    private final String name;
    private final int[][][] strokes;
    private final int[][] points;
    private final boolean[] joined; // joined[i]: o ponto i liga com o anterior (mesmo traço)

    TotemDesign(String name, int[][][] strokes) {
        this.name = name;
        this.strokes = strokes;
        int n = 0;
        for (int[][] s : strokes) {
            n += s.length;
        }
        points = new int[n][];
        joined = new boolean[n];
        int i = 0;
        for (int[][] s : strokes) {
            for (int j = 0; j < s.length; j++, i++) {
                points[i] = s[j];
                joined[i] = j > 0;
            }
        }
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public int[][] points() {
        return points;
    }

    public boolean joinedToPrevious(int i) {
        return joined[i];
    }

    public int[][][] strokes() {
        return strokes;
    }

    public String key() {
        return "totem.mistech." + name;
    }

    public TotemDesign next(int step) {
        TotemDesign[] all = values();
        return all[Math.floorMod(ordinal() + step, all.length)];
    }
}
