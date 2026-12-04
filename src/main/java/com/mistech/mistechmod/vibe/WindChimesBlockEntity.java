package com.mistech.mistechmod.vibe;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sinos de Vento: só existe pra o cliente desenhar os tubos balançando (client/WindChimesRenderer). */
public class WindChimesBlockEntity extends BlockEntity {
    public WindChimesBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.WIND_CHIMES_BE.get(), pos, state);
    }
}
