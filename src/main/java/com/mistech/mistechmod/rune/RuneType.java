package com.mistech.mistechmod.rune;

import org.jspecify.annotations.Nullable;

import net.minecraft.util.StringRepresentable;

/**
 * As runas elementais básicas, as que se aprendem nas Pedras Rúnicas. Gelo, Lava e Energia vêm depois.
 * strokes(): como a runa é escrita no papel (Escrivaninha Rúnica), ponto a ponto, no mesmo desenho do entalhe da pedra.
 */
public enum RuneType implements StringRepresentable {
    FIRE("fire", new int[][][]{
            {{8, 2}, {3, 12}, {12, 12}, {8, 2}},            // triângulo
            {{8, 6}, {8, 10}}}),                            // chama dentro
    WATER("water", new int[][][]{
            {{2, 4}, {6, 3}, {9, 5}, {13, 4}},              // três ondas
            {{2, 8}, {6, 7}, {9, 9}, {13, 8}},
            {{2, 12}, {6, 11}, {9, 13}, {13, 12}}}),
    EARTH("earth", new int[][][]{
            {{3, 3}, {12, 3}, {12, 12}, {3, 12}, {3, 3}},   // quadrado
            {{8, 1}, {8, 14}},                              // cruz
            {{1, 8}, {14, 8}}}),
    AIR("air", new int[][][]{
            {{3, 4}, {10, 4}, {12, 2}},                     // três correntes de vento
            {{2, 8}, {13, 8}},
            {{12, 12}, {5, 12}, {3, 14}}}),
    // fundidas no Altar de Ressonância (não se aprendem nas pedras)
    LAVA("lava", new int[][][]{{{8, 2}, {3, 12}, {12, 12}, {8, 2}}, {{2, 14}, {6, 13}, {9, 14}, {13, 13}}}),
    ICE("ice", new int[][][]{{{8, 1}, {8, 14}}, {{2, 4}, {13, 11}}, {{2, 11}, {13, 4}}}),
    ENERGY("energy", new int[][][]{{{10, 1}, {5, 8}, {10, 8}, {5, 14}}});

    /** As quatro que se aprendem nas Pedras Rúnicas e se escrevem na Escrivaninha. */
    public static final RuneType[] BASIC = {FIRE, WATER, EARTH, AIR};

    private final String name;
    private final StrokeSet strokes;

    RuneType(String name, int[][][] strokes) {
        this.name = name;
        this.strokes = new StrokeSet(strokes);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean basic() {
        return ordinal() < 4;
    }

    /** Altar de Ressonância: duas runas básicas que se fundem (em qualquer ordem), ou null. */
    public static @Nullable RuneType fuse(RuneType a, RuneType b) {
        java.util.Set<RuneType> s = java.util.EnumSet.of(a, b);
        if (s.equals(java.util.EnumSet.of(FIRE, EARTH))) {
            return LAVA;
        }
        if (s.equals(java.util.EnumSet.of(WATER, AIR))) {
            return ICE;
        }
        if (s.equals(java.util.EnumSet.of(FIRE, AIR))) {
            return ENERGY;
        }
        return null;
    }

    public String key() {
        return "rune.mistech." + name;
    }

    public StrokeSet strokes() {
        return strokes;
    }

    /** O que a runa pede para fechar depois de traçada na Escrivaninha (os elementos dela). */
    public net.minecraft.world.item.Item[] materials() {
        return switch (this) {
            case FIRE -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.COAL, net.minecraft.world.item.Items.GUNPOWDER};
            case WATER -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.KELP, net.minecraft.world.item.Items.CLAY_BALL};
            case EARTH -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.BONE_MEAL, net.minecraft.world.item.Items.WHEAT_SEEDS};
            case AIR -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.FEATHER, net.minecraft.world.item.Items.SUGAR};
            case LAVA -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.MAGMA_CREAM, net.minecraft.world.item.Items.BLAZE_POWDER};
            case ICE -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.PACKED_ICE, net.minecraft.world.item.Items.SNOWBALL};
            case ENERGY -> new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.REDSTONE, net.minecraft.world.item.Items.GLOWSTONE_DUST};
        };
    }

    public static @Nullable RuneType byName(String name) {
        for (RuneType r : values()) {
            if (r.name.equals(name)) {
                return r;
            }
        }
        return null;
    }
}
