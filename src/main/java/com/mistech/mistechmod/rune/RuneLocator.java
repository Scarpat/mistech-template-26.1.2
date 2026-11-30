package com.mistech.mistechmod.rune;

import java.util.Optional;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;

/**
 * Acha a Pedra Rúnica mais próxima pelo registro de pontos de interesse do jogo (só conhece o que já foi gerado e
 * carregado alguma vez). Usado pelo Pêndulo (com Visão) e pelas dicas dos gnomos.
 */
public final class RuneLocator {
    public static final int RADIUS = 160;

    private RuneLocator() {}

    public static Optional<BlockPos> nearest(ServerLevel level, BlockPos from) {
        return level.getPoiManager().findClosest(h -> h.is(Mistech.RUNE_STONE_POI.getKey()), from, RADIUS, PoiManager.Occupancy.ANY);
    }

    /** "norte", "sul", "leste" ou "oeste", já traduzido. */
    public static Component direction(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        String dir = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
        return Component.translatable("mistech.dir." + dir);
    }

    public static int distance(BlockPos from, BlockPos to) {
        return (int) Math.sqrt(from.distSqr(to));
    }
}
