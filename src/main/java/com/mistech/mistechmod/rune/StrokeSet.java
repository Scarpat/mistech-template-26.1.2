package com.mistech.mistechmod.rune;

/**
 * Um desenho feito de traços (listas de pontos em pixels 0..15, x para a direita, y para baixo), percorrido ponto a
 * ponto nos minigames de escrita: pontos seguidos do mesmo traço ficam ligados.
 */
public final class StrokeSet {
    private final int[][] points;
    private final boolean[] joined;

    public StrokeSet(int[][][] strokes) {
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

    public int[][] points() {
        return points;
    }

    public int size() {
        return points.length;
    }

    public boolean joinedToPrevious(int i) {
        return joined[i];
    }
}
