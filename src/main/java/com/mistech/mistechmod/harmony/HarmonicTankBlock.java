package com.mistech.mistechmod.harmony;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Tanque Harmônico: a bateria de Vibe. Tanques encostados viram um tanque só: o modelo liga com os vizinhos
 * (moldura só nas bordas de fora) e a Vibe se espalha de baixo para cima entre eles (HarmonicTankBlockEntity).
 */
public class HarmonicTankBlock extends BaseEntityBlock implements VibeBlock {
    public static final MapCodec<HarmonicTankBlock> CODEC = simpleCodec(HarmonicTankBlock::new);
    public static final Map<Direction, BooleanProperty> LINKS = Map.of(Direction.NORTH, BlockStateProperties.NORTH,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.EAST, BlockStateProperties.EAST, Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN);
    public static final IntegerProperty STAGE = SingingCopperBlock.STAGE;
    public static final BooleanProperty WAXED = SingingCopperBlock.WAXED;
    /** Tem Vibe dentro: só então o tanque brilha. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public HarmonicTankBlock(Properties properties) {
        super(properties);
        BlockState s = stateDefinition.any().setValue(STAGE, 0).setValue(WAXED, false).setValue(LIT, false);
        for (BooleanProperty p : LINKS.values()) {
            s = s.setValue(p, false);
        }
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<HarmonicTankBlock> codec() {
        return CODEC;
    }

    // As ligações (LINKS) não vêm dos vizinhos direto: quem decide é a formação do tanque
    // (HarmonicTankBlockEntity.reform), que junta os blocos em caixas retangulares como o tanque do Create.

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        for (Direction d : Direction.values()) {
            BlockState n = level.getBlockState(pos.relative(d));
            if (n.is(this)) {
                level.scheduleTick(pos.relative(d), this, 1);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        HarmonicTankBlockEntity.reform(level, pos);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        // não é máquina: não tem nota nem dissonância; o cobre só oxida, encera e raspa (como o Cobre Cantante)
        if (stack.is(Items.HONEYCOMB) && !state.getValue(WAXED)) {
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(pos, state.setValue(WAXED, true));
                level.levelEvent(player, 3003, pos, 0);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(ItemTags.AXES) && (state.getValue(WAXED) || state.getValue(STAGE) > 0)) {
            if (!level.isClientSide()) {
                boolean wax = state.getValue(WAXED);
                level.setBlockAndUpdate(pos, wax ? state.setValue(WAXED, false) : state.setValue(STAGE, state.getValue(STAGE) - 1));
                level.playSound(null, pos, wax ? SoundEvents.AXE_WAX_OFF : SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.levelEvent(player, wax ? 3004 : 3005, pos, 0);
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            var group = level.getBlockEntity(pos) instanceof HarmonicTankBlockEntity t ? t.members() : java.util.List.<HarmonicTankBlockEntity>of();
            int total = 0;
            for (HarmonicTankBlockEntity be : group) {
                total += be.getVibe();
            }
            player.sendOverlayMessage(Component.translatable("mistech.harmonic_tank.status", total,
                    group.size() * HarmonicTankBlockEntity.CAPACITY, group.size()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(WAXED) && state.getValue(STAGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < 0.0569F) { // oxida como o cobre do vanilla
            level.setBlockAndUpdate(pos, state.setValue(STAGE, state.getValue(STAGE) + 1));
        }
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction dir) {
        return state.getValue(LINKS.get(dir)) || super.skipRendering(state, neighbor, dir);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HarmonicTankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, Mistech.HARMONIC_TANK_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, WAXED, LIT);
        LINKS.values().forEach(builder::add);
    }
}
