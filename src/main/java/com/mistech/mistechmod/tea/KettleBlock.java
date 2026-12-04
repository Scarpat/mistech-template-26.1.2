package com.mistech.mistechmod.tea;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Panela de barro para chá. Fica em cima de uma fogueira (ou chão firme) e precisa de fogo embaixo
 * (fogueira acesa, fogo, magma ou lava). Sem apoio embaixo ela quebra e cai como item.
 * - Balde de água: enche (3 xícaras).
 * - Erva seca, erva moída, Mistura de Ervas ou cogumelo: põe no bule (até 3 ingredientes).
 * - Mão vazia: pega a colher e entra no modo de mexer (client.GrindClient). Shift + mão vazia: esvazia.
 * - Garrafa de vidro ou Xícara de Barro com o chá pronto: tira um chá. Xícara com água: põe 1 de água.
 */
public class KettleBlock extends BaseEntityBlock {
    public static final MapCodec<KettleBlock> CODEC = simpleCodec(KettleBlock::new);
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, KettleBlockEntity.MAX_WATER);
    /** Em cima de uma fogueira a panela ganha pés de ferro que descem até as toras. */
    public static final BooleanProperty LEGS = BooleanProperty.create("legs");
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 9, 13);

    public KettleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(LEGS, false));
    }

    @Override
    protected MapCodec<KettleBlock> codec() {
        return CODEC;
    }

    /** Fundo interno da panela acima do bloco, em blocos. */
    public static float baseY(BlockState state) {
        return (state.getBlock() instanceof CauldronBlock ? 4F : 1F) / 16F;
    }

    public static boolean isHeated(BlockGetter level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof CauldronBlock) {
            return true; // esquenta sozinho
        }
        BlockState below = level.getBlockState(pos.below());
        return (below.getBlock() instanceof CampfireBlock && below.getValue(CampfireBlock.LIT))
                || below.is(BlockTags.FIRE) || below.is(Blocks.MAGMA_BLOCK) || below.getFluidState().is(FluidTags.LAVA);
    }

    /** Apoio: chão firme, fogueira, fogo ou lava embaixo. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.isFaceSturdy(level, pos.below(), Direction.UP) || below.getBlock() instanceof CampfireBlock
                || below.is(BlockTags.FIRE) || below.getFluidState().is(FluidTags.LAVA);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(LEGS, onCampfire(context.getLevel(), context.getClickedPos()));
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    /** Tirou a fogueira (ou o chão) de baixo: a panela quebra e cai como item. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction != Direction.DOWN) {
            return state;
        }
        return state.canSurvive(level, pos) ? state.setValue(LEGS, onCampfire(level, pos)) : Blocks.AIR.defaultBlockState();
    }

    private static boolean onCampfire(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof CampfireBlock;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof KettleBlockEntity kettle)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.is(Items.WATER_BUCKET)) {
            if (kettle.getWater() > 0) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!level.isClientSide()) {
                kettle.fillWater();
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Mistech.WATER_CUP)) {
            if (!kettle.addWaterCup()) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!level.isClientSide()) {
                stack.consume(1, player);
                ItemStack cup = new ItemStack(Mistech.CLAY_CUP.get());
                if (!player.getInventory().add(cup)) {
                    player.drop(cup, false);
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        boolean cup = stack.is(Mistech.CLAY_CUP);
        if (stack.is(Items.GLASS_BOTTLE) || cup) {
            if (!kettle.isBrewed()) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (cup && kettle.isInk()) {
                if (level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("mistech.kettle.ink_bottle"));
                }
                return InteractionResult.SUCCESS;
            }
            if (!level.isClientSide()) {
                ItemStack tea = kettle.pour(cup);
                stack.consume(1, player);
                if (!player.getInventory().add(tea)) {
                    player.drop(tea, false);
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        List<Integer> add = TeaIngredients.of(stack);
        if (add.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            if (kettle.getWater() == 0) {
                player.sendOverlayMessage(Component.translatable("mistech.kettle.no_water"));
                return InteractionResult.SUCCESS;
            }
            if (!kettle.add(add)) {
                player.sendOverlayMessage(Component.translatable("mistech.kettle.full"));
                return InteractionResult.SUCCESS;
            }
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.3F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof KettleBlockEntity kettle) || kettle.getWater() == 0) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                kettle.clear();
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
        if (kettle.isBrewed()) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.kettle.ready"));
            }
            return InteractionResult.SUCCESS;
        }
        if (kettle.getIngredients().isEmpty()) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.kettle.empty"));
            }
            return InteractionResult.SUCCESS;
        }
        if (!isHeated(level, pos)) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.kettle.cold"));
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            com.mistech.mistechmod.client.GrindClient.start(pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Vapor saindo do bule quente. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LEVEL) == 0 || !isHeated(level, pos) || random.nextInt(3) != 0) {
            return;
        }
        if (com.mistech.mistechmod.client.GrindClient.isActiveAt(pos)) {
            return; // mexendo: sem vapor na frente da câmera
        }
        double y = pos.getY() + 0.6;
        level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.4 + random.nextDouble() * 0.2, y, pos.getZ() + 0.4 + random.nextDouble() * 0.2,
                0.0, 0.03, 0.0);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KettleBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, LEGS);
    }
}
