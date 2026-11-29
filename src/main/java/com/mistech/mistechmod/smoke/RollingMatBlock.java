package com.mistech.mistechmod.smoke;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Esteira de Bolar (bambu). Botão direito com Papel de Cânhamo ou Folha de Tabaco seca: estende o invólucro.
 * Com erva moída ou Mistura de Ervas: põe o recheio (até 3 ervas). Mão vazia: bola no modo "mãos à obra"
 * (client.GrindClient: segurar o botão esquerdo e arrastar de uma ponta à outra enrola). Shift + mão vazia: tira o invólucro.
 */
public class RollingMatBlock extends BaseEntityBlock {
    public static final MapCodec<RollingMatBlock> CODEC = simpleCodec(RollingMatBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 1, 15);

    public RollingMatBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH));
    }

    /** As tiras de bambu ficam atravessadas na frente de quem coloca: enrola-se para longe dele. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING);
    }

    @Override
    protected MapCodec<RollingMatBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof RollingMatBlockEntity mat)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        boolean wrapper = RollingMatBlockEntity.isWrapper(stack);
        if (!wrapper && RollingMatBlockEntity.fillingOf(stack).isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            if (wrapper ? mat.putWrapper(stack, player) : mat.putFilling(stack, player)) {
                level.playSound(null, pos, wrapper ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.8F, 1.2F);
            } else if (!wrapper && mat.getWrapper().isEmpty()) {
                player.sendOverlayMessage(Component.translatable("mistech.roll.no_wrapper"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof RollingMatBlockEntity mat) || mat.getWrapper().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel server) {
                mat.dropContents(server);
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            if (mat.canWork()) {
                com.mistech.mistechmod.client.GrindClient.start(pos);
            } else {
                player.sendOverlayMessage(Component.translatable("mistech.roll.no_filling"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RollingMatBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
