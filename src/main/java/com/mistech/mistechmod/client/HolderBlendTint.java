package com.mistech.mistechmod.client;

import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.IncenseHolderBlockEntity;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Vareta de mistura no Incensário: cada terço da vareta com a cor de uma erva do incenso (index 0..2). */
public record HolderBlendTint(int index) implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        return 0xFFC8B898;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof IncenseHolderBlockEntity holder) {
            List<Integer> herbs = holder.getIncense().getOrDefault(Mistech.BLEND.get(), List.of());
            if (!herbs.isEmpty()) {
                int h = herbs.get(Math.min(index, herbs.size() - 1));
                if (h >= 0 && h < Mistech.HERBS.size()) {
                    return 0xFF000000 | Mistech.HERBS.get(h).color();
                }
            }
        }
        return color(state);
    }
}
