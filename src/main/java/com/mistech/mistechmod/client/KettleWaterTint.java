package com.mistech.mistechmod.client;

import com.mistech.mistechmod.tea.KettleBlockEntity;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Água do Bule: azul, puxando para a cor das ervas conforme o chá é mexido. */
public class KettleWaterTint implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        return 0xFF3F76E4;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof KettleBlockEntity kettle ? 0xFF000000 | kettle.waterColor() : color(state);
    }
}
