package com.mistech.mistechmod.rune;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Parede de terra que a Runa de Terra (Cajado de Foco) levanta: some sozinha depois de LIFE ticks. */
public class EarthWallBlock extends Block {
    public static final int LIFE = 200;

    public EarthWallBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, LIFE + level.getRandom().nextInt(20));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.is(Mistech.EARTH_WALL.get())) {
            level.destroyBlock(pos, false);
        }
    }
}
