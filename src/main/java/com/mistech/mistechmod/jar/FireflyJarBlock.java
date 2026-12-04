package com.mistech.mistechmod.jar;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pote de Vagalumes: brilha e, de noite, solta vagalumes em volta. */
public class FireflyJarBlock extends Block {
    public static final MapCodec<FireflyJarBlock> CODEC = simpleCodec(FireflyJarBlock::new);

    public FireflyJarBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<FireflyJarBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.FIREFLY,
                    pos.getX() + -0.5 + random.nextDouble() * 2.0, pos.getY() + 0.2 + random.nextDouble() * 1.2,
                    pos.getZ() + -0.5 + random.nextDouble() * 2.0, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GlassJarBlock.SHAPE;
    }
}
