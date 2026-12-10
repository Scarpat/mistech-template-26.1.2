package com.mistech.mistechmod.harmony;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Portal de Sinos: gerador de Vibe, 2 de largura por 3 de altura. Dois troncos com fio de cobre em espiral,
 * uma viga com visor roxo e cristais pendurados que balançam com o vento. Capta a Vibe do lugar; vento, chuva e
 * trovoada fazem render mais. PART = x + 2*y (x anda para FACING.getClockWise()); o pedaço 0 guarda tudo e desenha
 * (client.BellPortalRenderer). Os canos encaixam nos conectores de cobre das laterais.
 */
public class BellPortalBlock extends BaseEntityBlock implements VibeBlock {
    public static final MapCodec<BellPortalBlock> CODEC = simpleCodec(BellPortalBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    public static final int PARTS = 6;
    /** Formas de cada pedaço olhando para o norte (x = 0..15 no pedaço da esquerda, 16..31 no da direita). */
    private static final Map<Direction, VoxelShape>[] SHAPES = shapes();

    @SuppressWarnings("unchecked")
    private static Map<Direction, VoxelShape>[] shapes() {
        Map<Direction, VoxelShape>[] out = new Map[PARTS];
        for (int p = 0; p < PARTS; p++) {
            int x = p % 2, y = p / 2;
            VoxelShape s = x == 0 ? Block.box(1, 0, 5, 8, 16, 11) : Block.box(8, 0, 5, 15, 16, 11); // tronco
            if (y == 0) {
                s = Shapes.or(s, Block.box(0, 0, 3, 16, 2, 13)); // base de pedra musgosa
                s = Shapes.or(s, x == 0 ? Block.box(0, 2, 4, 2, 9, 12) : Block.box(14, 2, 4, 16, 9, 12)); // conector
            }
            if (y == 2) {
                s = Shapes.or(s, Block.box(0, 11, 4, 16, 16, 12)); // viga e telhado
            }
            out[p] = Shapes.rotateHorizontal(s);
        }
        return out;
    }

    public BellPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected MapCodec<BellPortalBlock> codec() {
        return CODEC;
    }

    public static BlockPos cell(BlockPos c, Direction f, int part) {
        return c.relative(f.getClockWise(), part % 2).above(part / 2);
    }

    public static BlockPos controller(BlockPos pos, BlockState state) {
        int p = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getCounterClockWise(), p % 2).below(p / 2);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = ctx.getHorizontalDirection().getOpposite();
        Level level = ctx.getLevel();
        // o bloco clicado é um pé; a outra coluna vai para a esquerda de quem coloca
        for (int p = 1; p < PARTS; p++) {
            BlockPos at = cell(ctx.getClickedPos(), f, p);
            if (!level.isInsideBuildHeight(at) || !level.getBlockState(at).canBeReplaced(ctx)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, f).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide()) {
            for (int p = 1; p < PARTS; p++) {
                level.setBlock(cell(pos, state.getValue(FACING), p), state.setValue(PART, p), 3);
            }
        }
    }

    /** Quebrou um pedaço: o resto some junto (quem quebrou leva o item do pedaço que quebrou). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos c = controller(pos, state);
        Direction f = state.getValue(FACING);
        for (int p = 0; p < PARTS; p++) {
            BlockPos at = cell(c, f, p);
            BlockState s = level.getBlockState(at);
            if (!at.equals(pos) && s.is(this) && s.getValue(PART) == p && s.getValue(FACING) == f) {
                level.removeBlock(at, false);
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        InteractionResult tuned = Tuning.useItem(stack, level, pos, Tuning.at(level, pos), player, hand);
        return tuned != null ? tuned : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(controller(pos, state)) instanceof BellPortalBlockEntity be) {
            player.sendOverlayMessage(Component.translatable("mistech.bell_portal.status", be.lastRate(), be.getVibe(), be.getCapacity()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != 4) {
            return; // toca a partir da viga
        }
        int odds = level.isThundering() ? 4 : level.isRaining() ? 10 : 50;
        if (random.nextInt(odds) == 0) {
            float pitch = 0.7F + random.nextInt(7) * 0.12F; // 7 cristais, 7 notas
            level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, pitch, false);
            level.playLocalSound(pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.3F, pitch, false);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new BellPortalBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(PART) != 0) {
            return null;
        }
        if (level.isClientSide()) { // nota torta saindo de cima da viga, entre as duas colunas
            return createTickerHelper(type, Mistech.BELL_PORTAL_BE.get(), (l, p, s, be) -> {
                if (be.dissonant()) {
                    BlockPos top = cell(p, s.getValue(FACING), 4), other = cell(p, s.getValue(FACING), 5);
                    Tuning.clientNote(l, (top.getX() + other.getX()) / 2.0 + 0.5, top.getY() + 1.1, (top.getZ() + other.getZ()) / 2.0 + 0.5);
                }
            });
        }
        return createTickerHelper(type, Mistech.BELL_PORTAL_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)].get(state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }
}
