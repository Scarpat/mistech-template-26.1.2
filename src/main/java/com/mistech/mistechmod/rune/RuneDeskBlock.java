package com.mistech.mistechmod.rune;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Escrivaninha Rúnica (FACING = virada para quem coloca). Botão direito com papel ou Papel de Cânhamo: estende o papel.
 * Com Tinta Rúnica: enche o tinteiro (o frasco volta). Com a Pena: escreve (modo de pontos). Shift + mão vazia:
 * pega o papel de volta.
 */
public class RuneDeskBlock extends BaseEntityBlock {
    public static final MapCodec<RuneDeskBlock> CODEC = simpleCodec(RuneDeskBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);
    /** Quanto de tinta tem no tinteiro 3D (0 = vazio, 4 = cheio). */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty INK =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("ink", 0, 4);

    public RuneDeskBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH).setValue(INK, 0));
    }

    @Override
    protected MapCodec<RuneDeskBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof RuneDeskBlockEntity desk)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!desk.getResult().isEmpty()) {
            collect(desk, level, pos, player);
            return InteractionResult.SUCCESS;
        }
        if (desk.isInfusing()) {
            return InteractionResult.SUCCESS; // os itens estão entrando no papel
        }
        if (RuneDeskBlockEntity.isPaper(stack)) {
            if (!level.isClientSide() && desk.putPaper(stack, player)) {
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Mistech.RUNE_INK)) {
            if (!level.isClientSide()) {
                if (desk.addInk()) {
                    stack.consume(1, player);
                    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (!player.getInventory().add(bottle)) {
                        player.drop(bottle, false);
                    }
                    level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
                } else {
                    player.sendOverlayMessage(Component.translatable("mistech.desk.ink_full"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (desk.isTraced()) { // runa traçada: botão direito com os materiais dela
            if (!level.isClientSide() && !desk.giveMaterial(stack, player)) {
                player.sendOverlayMessage(desk.doneMessage());
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Mistech.QUILL)) {
            if (!level.isClientSide()) {
                desk.matchKnown(player);
            } else {
                if (desk.getPaper().isEmpty()) {
                    player.sendOverlayMessage(Component.translatable("mistech.desk.no_paper"));
                } else if (desk.getInk() <= 0) {
                    player.sendOverlayMessage(Component.translatable("mistech.desk.no_ink"));
                } else {
                    com.mistech.mistechmod.client.GrindClient.start(pos);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof RuneDeskBlockEntity d && !d.getResult().isEmpty()) {
            collect(d, level, pos, player);
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof RuneDeskBlockEntity d && d.isInfusing()) {
            return InteractionResult.SUCCESS;
        }
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof RuneDeskBlockEntity desk) || desk.getPaper().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack paper = desk.takePaper();
            if (!player.getInventory().add(paper)) {
                player.drop(paper, false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void collect(RuneDeskBlockEntity desk, Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) {
            return;
        }
        ItemStack out = desk.takeResult();
        if (!player.getInventory().add(out)) {
            player.drop(out, false);
        }
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (level.getBlockEntity(pos) instanceof RuneDeskBlockEntity desk) {
            desk.finishInfusion(level);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RuneDeskBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING, INK);
    }
}
