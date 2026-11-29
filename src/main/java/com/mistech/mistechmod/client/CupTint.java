package com.mistech.mistechmod.client;

import com.mistech.mistechmod.tea.CupBlock;
import com.mistech.mistechmod.tea.CupBlockEntity;
import com.mistech.mistechmod.tea.TeaIngredients;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Líquido da xícara colocada no chão: azul se é água, a cor das ervas se é chá. */
public class CupTint implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        return 0xFF3F76E4;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (state.getValue(CupBlock.CONTENT) == 2 && level.getBlockEntity(pos) instanceof CupBlockEntity cup && !cup.getBlend().isEmpty()) {
            return 0xFF000000 | TeaIngredients.average(cup.getBlend());
        }
        return color(state);
    }
}
