package com.mistech.mistechmod.harmony;

import java.util.Map;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.vibe.Vibe;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Cobre Cantante: cobre cortado que ouviu a Tigela Tibetana num lugar de Vibe alta. A luz roxa corre pelas frestas.
 * Oxida como o cobre do vanilla (STAGE 0..3): a luz vai do roxo ao vermelho, e oxidado pisca irregular; favo de mel encera, machado raspa.
 */
public class SingingCopperBlock extends Block {
    public static final MapCodec<SingingCopperBlock> CODEC = simpleCodec(SingingCopperBlock::new);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final BooleanProperty WAXED = BooleanProperty.create("waxed");
    /** Vibe mínima do lugar para o cobre começar a cantar. */
    public static final int MIN_VIBE = 60;
    private static final Map<Block, Integer> VANILLA = Map.ofEntries(
            Map.entry(Blocks.COPPER_BLOCK, 0), Map.entry(Blocks.CUT_COPPER, 0),
            Map.entry(Blocks.EXPOSED_COPPER, 1), Map.entry(Blocks.EXPOSED_CUT_COPPER, 1),
            Map.entry(Blocks.WEATHERED_COPPER, 2), Map.entry(Blocks.WEATHERED_CUT_COPPER, 2),
            Map.entry(Blocks.OXIDIZED_COPPER, 3), Map.entry(Blocks.OXIDIZED_CUT_COPPER, 3),
            Map.entry(Blocks.WAXED_COPPER_BLOCK, 4), Map.entry(Blocks.WAXED_CUT_COPPER, 4),
            Map.entry(Blocks.WAXED_EXPOSED_COPPER, 5), Map.entry(Blocks.WAXED_EXPOSED_CUT_COPPER, 5),
            Map.entry(Blocks.WAXED_WEATHERED_COPPER, 6), Map.entry(Blocks.WAXED_WEATHERED_CUT_COPPER, 6),
            Map.entry(Blocks.WAXED_OXIDIZED_COPPER, 7), Map.entry(Blocks.WAXED_OXIDIZED_CUT_COPPER, 7));

    public SingingCopperBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(WAXED, false));
    }

    @Override
    protected MapCodec<SingingCopperBlock> codec() {
        return CODEC;
    }

    /**
     * Chamado a cada nota da Tigela Tibetana: o cobre encostado nela (até 1 bloco, diagonais também) desperta,
     * um bloco por nota, se a Vibe do lugar estiver alta.
     */
    public static void hearBowl(ServerLevel level, BlockPos bowl, Player player) {
        for (BlockPos p : BlockPos.betweenClosed(bowl.offset(-1, -1, -1), bowl.offset(1, 1, 1))) {
            Integer v = VANILLA.get(level.getBlockState(p).getBlock());
            if (v == null) {
                continue;
            }
            int vibe = Vibe.at(level, bowl);
            if (vibe < MIN_VIBE) {
                player.sendOverlayMessage(Component.translatable("mistech.singing_copper.low_vibe", vibe, MIN_VIBE));
                return;
            }
            BlockPos at = p.immutable();
            level.setBlock(at, Mistech.SINGING_COPPER.get().defaultBlockState().setValue(STAGE, v % 4).setValue(WAXED, v >= 4), 3);
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 0.6F);
            level.playSound(null, at, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.8F, 0.8F);
            level.sendParticles(ParticleTypes.WITCH, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.02);
            return;
        }
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(WAXED) && state.getValue(STAGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < 0.0569F) { // mesma chance do cobre do vanilla
            level.setBlockAndUpdate(pos, state.setValue(STAGE, state.getValue(STAGE) + 1));
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.HONEYCOMB) && !state.getValue(WAXED)) {
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(pos, state.setValue(WAXED, true));
                level.levelEvent(player, 3003, pos, 0);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(net.minecraft.tags.ItemTags.AXES) && (state.getValue(WAXED) || state.getValue(STAGE) > 0)) {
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, WAXED);
    }
}
