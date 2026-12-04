package com.mistech.mistechmod.machine;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RuneType;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Máquina rúnica (RuneMachineBlockEntity faz o trabalho; client.RuneMachineRenderer mostra o que tem dentro e a carga).
 * O Moinho é um bloco duplo: base de pedra embaixo, torre com pás em cima (a parte de cima só repassa os cliques).
 * Botão direito com o Papel Rúnico do elemento: carrega. Com o que ela processa: põe dentro.
 * Mão vazia: pega o que saiu (Shift: devolve tudo) e diz a carga.
 */
public class RuneMachineBlock extends BaseEntityBlock {
    public enum Kind {
        MILL(RuneType.AIR, 40),
        KETTLE(RuneType.WATER, 60);

        public final RuneType rune;
        public final int ticks;

        Kind(RuneType rune, int ticks) {
            this.rune = rune;
            this.ticks = ticks;
        }
    }

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape MILL_BASE = Block.box(0, 0, 0, 16, 16, 16), MILL_TOWER = Block.box(2, 0, 2, 14, 16, 14),
            KETTLE_SHAPE = Block.box(2, 0, 2, 14, 13, 14);
    private static final MapCodec<RuneMachineBlock> MILL_CODEC = simpleCodec(p -> new RuneMachineBlock(Kind.MILL, p));
    private static final MapCodec<RuneMachineBlock> KETTLE_CODEC = simpleCodec(p -> new RuneMachineBlock(Kind.KETTLE, p));
    private final Kind kind;

    public RuneMachineBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    public Kind kind() {
        return kind;
    }

    private boolean tall() {
        return kind == Kind.MILL;
    }

    @Override
    protected MapCodec<RuneMachineBlock> codec() {
        return kind == Kind.MILL ? MILL_CODEC : KETTLE_CODEC;
    }

    // ----- bloco duplo (moinho)

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        if (tall() && (pos.getY() >= ctx.getLevel().getMaxY() || !ctx.getLevel().getBlockState(pos.above()).canBeReplaced(ctx))) {
            return null;
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (tall()) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (tall()) {
            DoubleBlockHalf half = state.getValue(HALF);
            if (dir == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN) && !(neighbor.is(this) && neighbor.getValue(HALF) != half)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    /** Quebrou a parte de cima: quebra a de baixo junto (é ela que dá o item e guarda o que tem dentro). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (tall() && state.getValue(HALF) == DoubleBlockHalf.UPPER && !level.isClientSide()) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).is(this)) {
                level.destroyBlock(below, !player.isCreative(), player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static BlockPos base(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    // ----- uso

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(base(state, pos)) instanceof RuneMachineBlockEntity be)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (be.addRune(stack, player)) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.3F);
            player.sendOverlayMessage(Component.translatable("mistech.machine.charge", be.getCharge()));
            return InteractionResult.SUCCESS;
        }
        if (be.insert(stack, player)) {
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 0.8F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(base(state, pos)) instanceof RuneMachineBlockEntity be) {
            be.takeOut(player, player.isShiftKeyDown());
            player.sendOverlayMessage(be.getCharge() > 0 ? Component.translatable("mistech.machine.charge", be.getCharge())
                    : Component.translatable("mistech.machine.no_charge." + kind.name().toLowerCase()));
        }
        return InteractionResult.SUCCESS;
    }

    /** Trabalhando: o moinho solta lufadas de vento; a chaleira, vapor e bolhas. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) {
            return;
        }
        if (kind == Kind.MILL) {
            if (state.getValue(HALF) == DoubleBlockHalf.UPPER && random.nextInt(3) == 0) {
                Direction f = state.getValue(FACING);
                level.addParticle(ParticleTypes.WHITE_ASH, pos.getX() + 0.5 + f.getStepX() * 0.7 + (random.nextDouble() - 0.5),
                        pos.getY() + 0.5 + random.nextDouble(), pos.getZ() + 0.5 + f.getStepZ() * 0.7 + (random.nextDouble() - 0.5), 0, 0, 0);
            }
        } else {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0, 0.02, 0);
            if (random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.4 + random.nextDouble() * 0.2, pos.getY() + 0.8,
                        pos.getZ() + 0.4 + random.nextDouble() * 0.2, 0, 0.02, 0);
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? null : new RuneMachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel
                ? createTickerHelper(type, Mistech.RUNE_MACHINE_BE.get(), (l, p, s, be) -> RuneMachineBlockEntity.serverTick((ServerLevel) l, p, s, be))
                : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (kind == Kind.KETTLE) {
            return KETTLE_SHAPE;
        }
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? MILL_TOWER : MILL_BASE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, FACING, HALF);
    }
}
