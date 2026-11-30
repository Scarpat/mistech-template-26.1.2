package com.mistech.mistechmod.rune;

import net.minecraft.util.StringRepresentable;

/** As runas elementais básicas, as que se aprendem nas Pedras Rúnicas. Gelo, Lava e Energia vêm depois. */
public enum RuneType implements StringRepresentable {
    FIRE("fire"), WATER("water"), EARTH("earth"), AIR("air");

    private final String name;

    RuneType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public String key() {
        return "rune.mistech." + name;
    }
}
