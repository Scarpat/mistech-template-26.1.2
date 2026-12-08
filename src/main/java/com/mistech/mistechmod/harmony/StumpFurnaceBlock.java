package com.mistech.mistechmod.harmony;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RunePaperItem;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fornalha-Tronco: um toco oco sobre pedra musgosa. Gravada com a Runa do Fogo (papel rúnico de Fogo na mão),
 * cozinha com Vibe no lugar de carvão, duas vezes mais rápido que a fornalha. Mãos à obra: clica com o que quer
 * cozinhar para pôr na boca, com a mão vazia para pegar o que ficou pronto no degrau.
 */
public class StumpFurnaceBlock extends BaseEntityBlock implements VibeBlock {
    public static final MapCodec<StumpFurnaceBlock> CODEC = simpleCodec(StumpFurnaceBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty RUNE = BooleanProperty.create("rune");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);

    public StumpFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(RUNE, false));
    }

    @Override
    protected MapCodec<StumpFurnaceBlock> codec() {
        return CODEC;
    }

    static boolean isFireRune(ItemStack stack) {
        return stack.getItem() instanceof RunePaperItem && "fire".equals(stack.getOrDefault(Mistech.RUNE.get(), ""));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StumpFurnaceBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (isFireRune(stack)) {
            if (state.getValue(RUNE)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(RUNE, true), 3);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
                ((ServerLevel) level).sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 16, 0.3, 0.2, 0.3, 0.01);
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server && be.canSmelt(server, stack)) {
            if (!state.getValue(RUNE)) {
                player.sendOverlayMessage(Component.translatable("mistech.stump_furnace.no_rune"));
                return InteractionResult.SUCCESS;
            }
            be.insert(stack, player);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.1F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StumpFurnaceBlockEntity be) {
            if (!be.takeOut(player)) {
                player.sendOverlayMessage(state.getValue(RUNE)
                        ? Component.translatable("mistech.stump_furnace.status", be.getVibe(), be.getCapacity())
                        : Component.translatable("mistech.stump_furnace.no_rune"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction f = state.getValue(FACING);
        double x = pos.getX() + 0.5 + f.getStepX() * 0.45, z = pos.getZ() + 0.5 + f.getStepZ() * 0.45;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 0.3, z, 0, 0.01, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0, 0.04, 0);
        }
        if (random.nextInt(40) == 0) {
            level.playLocalSound(pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StumpFurnaceBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel ? createTickerHelper(type, Mistech.STUMP_FURNACE_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l)) : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, RUNE);
    }
}
