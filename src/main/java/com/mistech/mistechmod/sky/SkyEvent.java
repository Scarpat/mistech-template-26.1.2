package com.mistech.mistechmod.sky;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * O que acontece no céu numa noite (SkyEvents decide qual). Cores: céu e lua puxados para o tom do evento (SkyClient).
 * vibe = quanto o evento soma à Vibe do lugar enquanto dura (Vibe.sky).
 */
public enum SkyEvent implements StringRepresentable {
    NONE(0, 0, 0),
    /** Lua cheia vermelha: monstros mais fortes e em maior número, gnomos se escondem, beladona dispara. */
    BLOOD_MOON(0xFF6A0E0E, 0xFFFF5A48, -25),
    /** Lua cheia azulada: gnomos aparecem sem Visão, plantações crescem rápido, Sintonia rende o dobro. */
    BLUE_MOON(0xFF1C3A80, 0xFF8CB4FF, 20),
    /** Estrelas cadentes; algumas caem de verdade (MeteorEntity) e deixam Meteorito com Pó de Estrela. */
    METEOR_SHOWER(0, 0, 10),
    /** Faixas de luz no céu, só em biomas frios; quem dorme sob ela sonha em dobro. */
    AURORA(0xFF0E3A30, 0, 15);

    public static final Codec<SkyEvent> CODEC = StringRepresentable.fromEnum(SkyEvent::values);

    public final int sky, moon, vibe;

    SkyEvent(int sky, int moon, int vibe) {
        this.sky = sky;
        this.moon = moon;
        this.vibe = vibe;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
