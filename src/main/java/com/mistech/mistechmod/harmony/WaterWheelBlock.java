package com.mistech.mistechmod.harmony;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Roda d'Água Cantante: gerador de 3x3 em pé, com o eixo deitado ao longo de AXIS. PART = coluna + 3 * linha
 * (de baixo para cima); o pedaço 4 é o centro, guarda tudo e desenha (client.WaterWheelRenderer). Dá para colocar
 * dentro d'água: os pedaços onde havia água ficam alagados e o rio continua passando. Rodas no mesmo eixo, com
 * Mancais de Cobre entre elas, giram juntas e soltam a Vibe pelos mancais das pontas (WaterWheelBlockEntity).
 */
public class WaterWheelBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final MapCodec<WaterWheelBlock> CODEC = simpleCodec(WaterWheelBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final int PARTS = 9, CENTER = 4;
    /** Fatia fina em pé: a roda tem 12 px de largura ao longo do eixo. */
    private static final VoxelShape SHAPE_Z = Block.box(0, 0, 3, 16, 16, 13), SHAPE_X = Block.box(3, 0, 0, 13, 16, 16);

    public WaterWheelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(PART, CENTER).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<WaterWheelBlock> codec() {
        return CODEC;
    }

    /** O lado, no plano da roda (perpendicular ao eixo). */
    static Direction side(Direction.Axis axis) {
        return axis == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
    }

    public static BlockPos cell(BlockPos center, Direction.Axis axis, int part) {
        return center.relative(side(axis), part % 3 - 1).above(part / 3 - 1);
    }

    public static BlockPos controller(BlockPos pos, BlockState state) {
        int p = state.getValue(PART);
        return pos.relative(side(state.getValue(AXIS)), 1 - p % 3).below(p / 3 - 1);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // o eixo aponta para quem coloca: a roda fica de frente para a pessoa
        Direction.Axis axis = ctx.getHorizontalDirection().getAxis();
        Level level = ctx.getLevel();
        BlockPos c = ctx.getClickedPos();
        for (int p = 0; p < PARTS; p++) {
            BlockPos at = cell(c, axis, p);
            if (p != CENTER && (!level.isInsideBuildHeight(at) || !level.getBlockState(at).canBeReplaced(ctx))) {
                return null;
            }
        }
        return defaultBlockState().setValue(AXIS, axis).setValue(PART, CENTER).setValue(WATERLOGGED, level.getFluidState(c).is(FluidTags.WATER));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide()) {
            for (int p = 0; p < PARTS; p++) {
                if (p != CENTER) {
                    // onde havia água (parada ou correndo) o pedaço fica alagado: o rio passa por dentro da roda
                    BlockPos at = cell(pos, state.getValue(AXIS), p);
                    level.setBlock(at, state.setValue(PART, p).setValue(WATERLOGGED, level.getFluidState(at).is(FluidTags.WATER)), 3);
                }
            }
        }
    }

    /** Quebrou um pedaço: o resto some junto (o item sai uma vez, do pedaço quebrado) e a água fica. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos c = controller(pos, state);
        Direction.Axis axis = state.getValue(AXIS);
        for (int p = 0; p < PARTS; p++) {
            BlockPos at = cell(c, axis, p);
            BlockState s = level.getBlockState(at);
            if (!at.equals(pos) && s.is(this) && s.getValue(PART) == p && s.getValue(AXIS) == axis) {
                level.removeBlock(at, false);
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        InteractionResult tuned = Tuning.useItem(stack, level, pos, Tuning.at(level, pos), player, hand);
        return tuned != null ? tuned : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(controller(pos, state)) instanceof WaterWheelBlockEntity be) {
            player.sendOverlayMessage(be.status((ServerLevel) level));
        }
        return InteractionResult.SUCCESS;
    }

    /** Girando, os sininhos tocam de vez em quando na nota da roda. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != CENTER || !(level.getBlockEntity(pos) instanceof WaterWheelBlockEntity be) || be.speed() <= 0) {
            return;
        }
        if (random.nextInt(be.dissonant() ? 12 : 30) == 0) {
            float pitch = be.note() >= 0 ? Tuning.pitch(be.note() + random.nextInt(3) * 2) : 0.7F + random.nextInt(7) * 0.12F;
            if (be.dissonant()) {
                pitch *= 0.94F + random.nextFloat() * 0.12F;
            }
            level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, pitch, false);
            level.playLocalSound(pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.25F, pitch, false);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CENTER ? new WaterWheelBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(PART) != CENTER) {
            return null;
        }
        if (level.isClientSide()) { // nota torta saindo de cima da roda
            return createTickerHelper(type, Mistech.WATER_WHEEL_BE.get(), (l, p, s, be) -> {
                if (be.dissonant()) {
                    Tuning.clientNote(l, p.getX() + 0.5, p.getY() + 2.2, p.getZ() + 0.5);
                }
            });
        }
        return createTickerHelper(type, Mistech.WATER_WHEEL_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, PART, WATERLOGGED);
    }
}
