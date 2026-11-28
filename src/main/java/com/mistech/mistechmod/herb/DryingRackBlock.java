package com.mistech.mistechmod.herb;

import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Varal de Secagem: dois postes com uma corda.
 * - Lado a lado no mesmo sentido, os varais se juntam como cerca: a corda continua e os postes do meio somem.
 * - Um em cima do outro, os postes se emendam (o de cima perde o pé onde há poste embaixo) e ficam duas fileiras de corda.
 * - Colocado na lateral de um bloco sólido, vira varal de parede: sem pernas, preso por suportes.
 * Botão direito com erva fresca: pendura (até 4). Mão vazia: tira uma, primeiro as já secas.
 *
 * Desenho de referência (virado para norte): corda no eixo X; LEFT = oeste, RIGHT = leste;
 * no varal de parede a parede fica ao sul (z = 16), atrás do varal.
 */
public class DryingRackBlock extends BaseEntityBlock {
    public static final MapCodec<DryingRackBlock> CODEC = simpleCodec(DryingRackBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    /** Há um varal embaixo: o poste deste lado se apoia nele (sem pé). */
    public static final BooleanProperty POST_BELOW_LEFT = BooleanProperty.create("post_below_left");
    public static final BooleanProperty POST_BELOW_RIGHT = BooleanProperty.create("post_below_right");
    /** O varal de cima tem poste deste lado: este ganha poste ali também, mesmo no meio da corda, para não deixar o de cima voando. */
    public static final BooleanProperty POST_ABOVE_LEFT = BooleanProperty.create("post_above_left");
    public static final BooleanProperty POST_ABOVE_RIGHT = BooleanProperty.create("post_above_right");

    public static boolean hasPost(BlockState s, boolean leftSide) {
        return !s.getValue(WALL) && (leftSide ? !s.getValue(LEFT) || s.getValue(POST_ABOVE_LEFT) : !s.getValue(RIGHT) || s.getValue(POST_ABOVE_RIGHT));
    }

    private final Function<BlockState, VoxelShape> shapes;

    public DryingRackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WALL, false)
                .setValue(LEFT, false).setValue(RIGHT, false).setValue(POST_BELOW_LEFT, false).setValue(POST_BELOW_RIGHT, false)
                .setValue(POST_ABOVE_LEFT, false).setValue(POST_ABOVE_RIGHT, false));
        this.shapes = getShapeForEachState(DryingRackBlock::makeShape);
    }

    private static VoxelShape makeShape(BlockState s) {
        boolean wall = s.getValue(WALL), left = s.getValue(LEFT), right = s.getValue(RIGHT);
        VoxelShape north;
        if (wall) {
            north = Block.box(left ? 0 : 1, 12, 11, right ? 16 : 15, 14, 13); // corda + suportes
            if (!left) north = Shapes.or(north, Block.box(1, 11, 11, 3, 15, 16));
            if (!right) north = Shapes.or(north, Block.box(13, 11, 11, 15, 15, 16));
        } else {
            north = Block.box(left ? 0 : 3, 12.5, 7.5, right ? 16 : 13, 14, 8.5); // corda
            if (hasPost(s, true)) north = Shapes.or(north, Block.box(1, 0, 7, 3, 16, 9));
            if (hasPost(s, false)) north = Shapes.or(north, Block.box(13, 0, 7, 15, 16, 9));
        }
        Map<Direction, VoxelShape> rotated = Shapes.rotateHorizontal(north);
        return rotated.get(s.getValue(FACING));
    }

    @Override
    protected MapCodec<DryingRackBlock> codec() {
        return CODEC;
    }

    // ----- colocação e conexões

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState state;
        if (face.getAxis().isHorizontal() && level.getBlockState(pos.relative(face.getOpposite())).isFaceSturdy(level, pos.relative(face.getOpposite()), face)) {
            state = defaultBlockState().setValue(WALL, true).setValue(FACING, face);
        } else {
            state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        return connect(state, level, pos);
    }

    private BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        boolean wall = state.getValue(WALL);
        BlockState below = level.getBlockState(pos.below());
        BlockState above = level.getBlockState(pos.above());
        Direction leftDir = facing.getCounterClockWise(), rightDir = facing.getClockWise();
        return state
                .setValue(LEFT, joins(state, level.getBlockState(pos.relative(leftDir))))
                .setValue(RIGHT, joins(state, level.getBlockState(pos.relative(rightDir))))
                .setValue(POST_BELOW_LEFT, !wall && stacks(state, below))
                .setValue(POST_BELOW_RIGHT, !wall && stacks(state, below))
                .setValue(POST_ABOVE_LEFT, !wall && stacks(state, above) && hasPost(above, isLeftOf(above, leftDir)))
                .setValue(POST_ABOVE_RIGHT, !wall && stacks(state, above) && hasPost(above, isLeftOf(above, rightDir)));
    }

    /** Vizinho do lado faz parte da mesma corda? */
    private boolean joins(BlockState self, BlockState other) {
        if (!other.is(this) || other.getValue(WALL) != self.getValue(WALL)) {
            return false;
        }
        return self.getValue(WALL)
                ? other.getValue(FACING) == self.getValue(FACING)
                : other.getValue(FACING).getAxis() == self.getValue(FACING).getAxis();
    }

    /** Outro varal de chão empilhado (acima ou abaixo) no mesmo eixo? */
    private boolean stacks(BlockState self, BlockState other) {
        return other.is(this) && !other.getValue(WALL) && other.getValue(FACING).getAxis() == self.getValue(FACING).getAxis();
    }

    /** A direção {@code worldSide} é o lado esquerdo do varal {@code other}? */
    private static boolean isLeftOf(BlockState other, Direction worldSide) {
        return other.getValue(FACING).getCounterClockWise() == worldSide;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return connect(state, level, pos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!state.getValue(WALL)) {
            return true;
        }
        Direction facing = state.getValue(FACING);
        BlockPos support = pos.relative(facing.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, facing);
    }

    // ----- pendurar e tirar ervas

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (Mistech.driedOf(stack) == null || !(level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel) {
            ItemStack source = player.getAbilities().instabuild ? stack.copy() : stack;
            if (!rack.hang(source)) {
                return InteractionResult.CONSUME; // varal cheio
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel) {
            ItemStack taken = rack.takeOne();
            if (taken.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!player.getInventory().add(taken)) {
                player.drop(taken, false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DryingRackBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel
                ? createTickerHelper(type, Mistech.DRYING_RACK_BE.get(), (l, p, s, be) -> DryingRackBlockEntity.serverTick((ServerLevel) l, p, s, be))
                : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.apply(state);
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
        builder.add(FACING, WALL, LEFT, RIGHT, POST_BELOW_LEFT, POST_BELOW_RIGHT, POST_ABOVE_LEFT, POST_ABOVE_RIGHT);
    }
}
