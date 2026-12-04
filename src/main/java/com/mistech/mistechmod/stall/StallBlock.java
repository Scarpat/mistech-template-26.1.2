package com.mistech.mistechmod.stall;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Moenda do Gnomo pronta: 3 de largura, 2 de fundo, 2 de altura (12 pedacos deste bloco, PART = x + 3*fundo + 6*altura).
 * O pedaco CONTROLLER (meio da frente, embaixo) guarda tudo e desenha a estrutura (client.StallRenderer); os outros so
 * dao colisao e repassam os cliques. Quebrar um desmonta tudo (StallBlockEntity devolve as pecas).
 */
public class StallBlock extends BaseEntityBlock {
    /** MILL = Moenda (moedor atras, ervas viram po); BAR = Bar (caldeirao atras, ervas e xicaras viram cha);
     * ROLL = Tabacaria (esteira de bolar atras, papel ou folha de tabaco com erva moida viram baseado ou charuto). */
    public enum Kind { MILL, BAR, ROLL }

    private static final MapCodec<StallBlock> MILL_CODEC = simpleCodec(p -> new StallBlock(Kind.MILL, p)), BAR_CODEC = simpleCodec(p -> new StallBlock(Kind.BAR, p)),
            ROLL_CODEC = simpleCodec(p -> new StallBlock(Kind.ROLL, p));
    private final Kind kind;
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
    public static final int CONTROLLER = 1;
    private static final VoxelShape TABLE = Block.box(0, 0, 0, 16, 9.5, 16), CHEST = Block.box(0, 0, 0, 16, 16, 16),
            GRINDER = Block.box(0, 0, 0, 16, 14, 16), ROOF = Block.box(0, 10, 0, 16, 16, 16);

    public StallBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, CONTROLLER));
    }

    @Override
    protected MapCodec<StallBlock> codec() {
        return kind == Kind.MILL ? MILL_CODEC : kind == Kind.BAR ? BAR_CODEC : ROLL_CODEC;
    }

    public Kind kind() {
        return kind;
    }

    /** Onde fica o pedaco {@code part} de uma estrutura com o controlador em {@code c}, de frente para {@code f}. */
    public static BlockPos cell(BlockPos c, Direction f, int part) {
        int x = part % 3, z = part / 3 % 2, y = part / 6;
        return c.relative(f.getCounterClockWise(), x - 1).relative(f.getOpposite(), z).above(y);
    }

    public static BlockPos controller(BlockPos pos, BlockState state) {
        Direction f = state.getValue(FACING);
        int p = state.getValue(PART), x = p % 3, z = p / 3 % 2, y = p / 6;
        return pos.relative(f.getCounterClockWise(), 1 - x).relative(f, z).below(y);
    }

    private static @Nullable StallBlockEntity stall(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(controller(pos, state)) instanceof StallBlockEntity s ? s : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Mistech.TUNED_CRYSTAL)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        StallBlockEntity s = stall(level, pos, state);
        if (s != null && !level.isClientSide()) {
            if (s.addCrystal()) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 1.3F);
            }
            player.sendOverlayMessage(Component.translatable("mistech.stall.charge", s.getCharge()));
        }
        return InteractionResult.SUCCESS;
    }

    /** Lado esquerdo abre o bauzinho das ervas, o direito o dos pos, e o meio puxa o cardapio. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        StallBlockEntity s = stall(level, pos, state);
        if (s == null) {
            return InteractionResult.PASS;
        }
        int x = state.getValue(PART) % 3;
        if (x == 1) {
            if (level.isClientSide()) {
                com.mistech.mistechmod.client.StallClient.open(controller(pos, state));
            }
        } else if (!level.isClientSide()) {
            player.openMenu(s.chestMenu(x == 0));
            level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.4F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Quebrou um pedaco: some o resto. Quem devolve as coisas e o controlador, ao ser removido. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos c = controller(pos, state);
        if (state.getValue(PART) != CONTROLLER) {
            BlockState cs = level.getBlockState(c);
            if (cs.is(this) && cs.getValue(PART) == CONTROLLER) {
                level.destroyBlock(c, false);
            }
            return;
        }
        for (int p = 0; p < 12; p++) {
            BlockPos at = cell(c, state.getValue(FACING), p);
            BlockState s = level.getBlockState(at);
            if (p != CONTROLLER && s.is(this) && s.getValue(PART) == p && controller(at, s).equals(c)) {
                level.removeBlock(at, false);
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CONTROLLER ? new StallBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel && state.getValue(PART) == CONTROLLER
                ? createTickerHelper(type, Mistech.STALL_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l)) : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE; // quem desenha e o StallRenderer
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int p = state.getValue(PART);
        if (p >= 6) {
            return ROOF;
        }
        return p == 0 || p == 2 ? CHEST : p == 4 ? GRINDER : TABLE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
}
