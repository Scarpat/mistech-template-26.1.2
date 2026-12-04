package com.mistech.mistechmod.gnome;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * O que um gnomo conta em troca de tabaco: onde tem uma erva selvagem por perto (direção e distância)
 * ou um sussurro sobre o que vem pela frente (a parte mágica do mod).
 */
public final class GnomeHints {
    private static final int LORE = 6;
    private static final int RADIUS = 40;

    private GnomeHints() {}

    public static void tell(ServerLevel level, GnomeEntity gnome, Player player) {
        player.sendSystemMessage(Component.translatable("mistech.gnome.says").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(" ")).append(hint(level, gnome.blockPosition()).copy().withStyle(ChatFormatting.ITALIC)));
    }

    /** Uma dica a partir de {@code from}: erva selvagem, Pedra Rúnica ou um ditado de gnomo. Também usada nos sonhos. */
    public static Component hint(ServerLevel level, BlockPos from) {
        Component hint = null;
        int roll = level.getRandom().nextInt(3);
        if (roll == 0) {
            hint = herbHint(level, from);
        } else if (roll == 1) { // onde tem uma Pedra Rúnica
            hint = com.mistech.mistechmod.rune.RuneLocator.nearest(level, from)
                    .map(to -> (Component) Component.translatable("mistech.gnome.hint.stone",
                            com.mistech.mistechmod.rune.RuneLocator.direction(from, to), com.mistech.mistechmod.rune.RuneLocator.distance(from, to)))
                    .orElse(null);
        }
        if (hint == null) {
            hint = Component.translatable("mistech.gnome.lore." + level.getRandom().nextInt(LORE));
        }
        return hint;
    }

    /** A erva selvagem mais perto, olhando a superfície num raio de 40 blocos. */
    private static @Nullable Component herbHint(ServerLevel level, BlockPos from) {
        BlockPos best = null;
        int herb = -1;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int x = from.getX() + dx, z = from.getZ() + dz;
                if (!level.hasChunkAt(p.set(x, from.getY(), z))) {
                    continue;
                }
                p.setY(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
                for (int i = 0; i < Mistech.HERBS.size(); i++) {
                    double d = dx * dx + dz * dz;
                    if (d < bestDist && level.getBlockState(p).is(Mistech.HERBS.get(i).wild())) {
                        bestDist = d;
                        best = p.immutable();
                        herb = i;
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        int dx = best.getX() - from.getX(), dz = best.getZ() - from.getZ();
        String dir = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
        return Component.translatable("mistech.gnome.hint.herb",
                Component.translatable("herb.mistech." + Mistech.HERBS.get(herb).name()),
                Component.translatable("mistech.dir." + dir), (int) Math.sqrt(bestDist));
    }
}
