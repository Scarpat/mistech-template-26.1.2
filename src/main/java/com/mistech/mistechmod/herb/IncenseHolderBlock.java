package com.mistech.mistechmod.herb;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Incensário: tábua com um suporte inclinado.
 * Botão direito com incenso: encaixa. Com isqueiro ou carga de fogo: acende. Mão vazia (apagado): tira o incenso.
 */
public class IncenseHolderBlock extends BaseEntityBlock {
    public static final MapCodec<IncenseHolderBlock> CODEC = simpleCodec(IncenseHolderBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 0 = vazio; 1..3 = incenso simples (posição em Mistech.INCENSES mais 1); 4 = incenso de mistura. */
    public static final IntegerProperty INCENSE = IntegerProperty.create("incense", 0, 4);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 3, 15);

    public IncenseHolderBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(INCENSE, 0).setValue(LIT, false));
    }

    @Override
    protected MapCodec<IncenseHolderBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (!Mistech.incenseHerbs(stack).isEmpty() && state.getValue(INCENSE) == 0) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IncenseHolderBlockEntity holder) {
                int model = stack.is(Mistech.BLEND_INCENSE) ? 4 : Mistech.INCENSES.indexOf(Mistech.INCENSES.stream()
                        .filter(stack::is).findFirst().orElseThrow()) + 1;
                holder.setIncense(stack.copyWithCount(1));
                level.setBlock(pos, state.setValue(INCENSE, model), 3);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.5F);
            }
            return InteractionResult.SUCCESS;
        }
        boolean lighter = stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE);
        if (lighter && state.getValue(INCENSE) > 0 && !state.getValue(LIT)) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IncenseHolderBlockEntity holder) {
                level.setBlock(pos, state.setValue(LIT, true), 3);
                holder.light();
                if (stack.is(Items.FLINT_AND_STEEL)) {
                    stack.hurtAndBreak(1, player, hand);
                    level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
                } else {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        int incense = state.getValue(INCENSE);
        if (incense == 0 || state.getValue(LIT)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IncenseHolderBlockEntity holder) {
            level.setBlock(pos, state.setValue(INCENSE, 0), 3);
            ItemStack back = holder.takeIncense();
            if (!back.isEmpty() && !player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Fumaça subindo da ponta acesa (a ponta fica para o lado do FACING). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction f = state.getValue(FACING);
        double x = pos.getX() + 0.5 + f.getStepX() * 0.34, y = pos.getY() + 0.52, z = pos.getZ() + 0.5 + f.getStepZ() * 0.34;
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.02, 0.0);
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, y + 0.1, z, 0.0, 0.03, 0.0);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IncenseHolderBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel
                ? createTickerHelper(type, Mistech.INCENSE_HOLDER_BE.get(), (l, p, s, be) -> IncenseHolderBlockEntity.serverTick((ServerLevel) l, p, s, be))
                : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, INCENSE, LIT);
    }
}
