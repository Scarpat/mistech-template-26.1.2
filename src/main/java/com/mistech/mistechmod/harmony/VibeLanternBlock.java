package com.mistech.mistechmod.harmony;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lamparina-Terrário: a primeira bateria. Uma redoma com musgo e um cristal flutuando; quanto mais Vibe guardada,
 * mais o cristal brilha (CHARGE 0..4 também dá a luz do bloco). Recebe o que sobra dos geradores e alimenta as máquinas.
 */
public class VibeLanternBlock extends BaseEntityBlock implements VibeBlock {
    public static final MapCodec<VibeLanternBlock> CODEC = simpleCodec(VibeLanternBlock::new);
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public VibeLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    @Override
    protected MapCodec<VibeLanternBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VibeLanternBlockEntity be) {
            player.sendOverlayMessage(Component.translatable("mistech.vibe_lantern.charge", be.getVibe(), be.getCapacity()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VibeLanternBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel ? createTickerHelper(type, Mistech.VIBE_LANTERN_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l)) : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }
}
