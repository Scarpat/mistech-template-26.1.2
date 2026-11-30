package com.mistech.mistechmod.rune;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Só existe para o client.RuneStoneRenderer desenhar a runa brilhando para quem está com Visão. */
public class RuneStoneBlockEntity extends BlockEntity {
    public RuneStoneBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.RUNE_STONE_BE.get(), pos, state);
    }
}
