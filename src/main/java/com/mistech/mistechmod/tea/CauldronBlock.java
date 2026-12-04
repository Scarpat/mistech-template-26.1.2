package com.mistech.mistechmod.tea;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Caldeirao Mistico: uma Panela de Cha que nao precisa de fogo e se enche de agua sozinha quando recebe a primeira erva. */
public class CauldronBlock extends KettleBlock {
    private static final MapCodec<KettleBlock> CAULDRON_CODEC = simpleCodec(CauldronBlock::new);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 11.5, 15);

    public CauldronBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<KettleBlock> codec() {
        return CAULDRON_CODEC;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        List<Integer> add = TeaIngredients.of(stack);
        if (!add.isEmpty() && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof KettleBlockEntity kettle && kettle.fillWater()) {
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 20, 0.2, 0.05, 0.2, 0.1);
            server.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.02);
            server.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.8F, 1.1F);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
