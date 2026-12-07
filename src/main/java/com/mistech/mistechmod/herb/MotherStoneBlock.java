package com.mistech.mistechmod.herb;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.gnome.GardenerGnomeEntity;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Pedra-Mãe: o coração da Espiral de Ervas (HerbSpiral). Olha a espiral a cada 2 segundos; pronta, a espiral entalhada
 * acende em verde (ACTIVE) e as ervas em volta ganham dois "tiques" extras de crescimento. Botão direito com a mão vazia
 * diz quantas pedras faltam. Gnomo Engarrafado nela: solta um Gnomo Jardineiro, que colhe sozinho.
 */
public class MotherStoneBlock extends Block {
    public static final MapCodec<MotherStoneBlock> CODEC = simpleCodec(MotherStoneBlock::new);
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 4.0);
    private static final int CHECK = 40;
    /** Chance por checagem de uma erva receber um tique extra: 2 tiques aleatórios a mais, em média, que os 3/4096 por tique do vanilla. */
    private static final float BOOST = 2 * CHECK * 3 / 4096F;

    public MotherStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends MotherStoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, CHECK);
        boolean ready = HerbSpiral.stones(level, pos) >= HerbSpiral.STONES;
        if (ready != state.getValue(ACTIVE)) {
            level.setBlock(pos, state.setValue(ACTIVE, ready), Block.UPDATE_ALL);
            if (ready) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 20, 1.5, 0.3, 1.5, 0);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.6F);
                level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
        }
        if (!ready) {
            return;
        }
        for (BlockPos p : HerbSpiral.area(pos)) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof HerbCropBlock crop && !crop.isMaxAge(s) && random.nextFloat() < BOOST) {
                int age = crop.getAge(s);
                s.randomTick(level, p, random);
                BlockState now = level.getBlockState(p);
                if (now.getBlock() == crop && crop.getAge(now) > age) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0);
                }
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Mistech.BOTTLED_GNOME_ITEM.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!state.getValue(ACTIVE)) {
            player.sendOverlayMessage(Component.translatable("mistech.spiral.incomplete", HerbSpiral.stones(level, pos), HerbSpiral.STONES));
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server) {
            if (!GardenerGnomeEntity.of(server, pos).isEmpty()) {
                player.sendOverlayMessage(Component.translatable("mistech.gardener.already"));
                return InteractionResult.SUCCESS;
            }
            GardenerGnomeEntity.release(server, pos);
            stack.consume(1, player);
            if (!player.getAbilities().instabuild) {
                ItemStack jar = new ItemStack(Mistech.GLASS_JAR_ITEM.get());
                if (!player.getInventory().add(jar)) {
                    player.drop(jar, false);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(state.getValue(ACTIVE) ? Component.translatable("mistech.spiral.ready")
                    : Component.translatable("mistech.spiral.incomplete", HerbSpiral.stones(level, pos), HerbSpiral.STONES));
        }
        return InteractionResult.SUCCESS;
    }

    /** Pronta: esporos verdes sobem girando em espiral do centro da pedra. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) {
            return;
        }
        float t = (level.getGameTime() % 80) / 80F * Mth.TWO_PI;
        for (int i = 0; i < 2; i++) {
            float a = t + i * Mth.PI;
            float r = 0.15F + random.nextFloat() * 0.3F;
            level.addParticle(ParticleTypes.COMPOSTER, pos.getX() + 0.5 + Mth.cos(a) * r, pos.getY() + 0.35, pos.getZ() + 0.5 + Mth.sin(a) * r,
                    0, 0.02, 0);
        }
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, pos.getX() + 0.5 + (random.nextFloat() - 0.5) * 6, pos.getY() + 0.5 + random.nextFloat(),
                    pos.getZ() + 0.5 + (random.nextFloat() - 0.5) * 6, 0, 0, 0);
        }
    }
}
