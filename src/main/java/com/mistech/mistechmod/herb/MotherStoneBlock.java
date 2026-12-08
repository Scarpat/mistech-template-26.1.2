package com.mistech.mistechmod.herb;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Pedra-Mãe: o coração da Espiral de Ervas. Olha o anel a cada 2 segundos; com as 8 pedras em volta (HerbSpiral),
 * o entalhe acende em verde (ACTIVE). Botão direito com a mão vazia na pedra acesa monta a espiral 3x3
 * (HerbSpiral.form); apagada, diz quantas pedras faltam.
 */
public class MotherStoneBlock extends Block {
    public static final MapCodec<MotherStoneBlock> CODEC = simpleCodec(MotherStoneBlock::new);
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 4.0);
    private static final int CHECK = 40;

    public MotherStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends MotherStoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, CHECK);
        boolean ready = HerbSpiral.stones(level, pos) >= HerbSpiral.STONES;
        if (ready != state.getValue(ACTIVE)) {
            level.setBlock(pos, state.setValue(ACTIVE, ready), Block.UPDATE_ALL);
            if (ready) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 12, 1.0, 0.3, 1.0, 0);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.4F);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && !HerbSpiral.form(server, pos)) {
            int stones = HerbSpiral.stones(level, pos);
            player.sendOverlayMessage(stones < HerbSpiral.STONES ? Component.translatable("mistech.spiral.incomplete", stones, HerbSpiral.STONES)
                    : Component.translatable("mistech.spiral.blocked"));
        }
        return InteractionResult.SUCCESS;
    }
}
