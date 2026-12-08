package com.mistech.mistechmod.herb;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.gnome.GardenerGnomeEntity;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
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
 * Espiral de Ervas montada: 3x3 blocos deste bloco. PART 0..7 = canteiros do anel (HerbSpiral.RING), subindo em
 * escadinha (HEIGHTS), cada um com até 3 ervas (HerbSpiralBlockEntity); PART 8 = o centro, pilar com a Pedra-Mãe acesa.
 * STONE = a pedra que o jogador pôs naquela casa (textura do muro). Quebrar qualquer pedaço desfaz tudo:
 * cada canteiro devolve a sua pedra, sementes e colheita madura; o centro devolve a Pedra-Mãe.
 * Modelos: tools/herb_spiral_models.py (mesma geometria daqui).
 */
public class HerbSpiralBlock extends BaseEntityBlock {
    public static final MapCodec<HerbSpiralBlock> CODEC = simpleCodec(HerbSpiralBlock::new);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    public static final EnumProperty<HerbSpiral.Stone> STONE = EnumProperty.create("stone", HerbSpiral.Stone.class);
    public static final int CENTER = 8, PILLAR = 18;
    /** Altura da terra de cada canteiro, em px. */
    public static final int[] HEIGHTS = {2, 4, 6, 8, 10, 12, 14, 16};
    /** Onde ficam as 3 ervas no canteiro "canônico" (lado de fora em +x/+z), em px; place() leva para cada canteiro. */
    private static final int[][] SLOTS = {{4, 4}, {7, 10}, {11, 5}};
    private static final VoxelShape[] SHAPES = new VoxelShape[9];

    static {
        for (int i = 0; i < 8; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, HEIGHTS[i], 16);
        }
        SHAPES[CENTER] = Shapes.or(Block.box(0, 0, 0, 16, PILLAR, 16), Block.box(2, PILLAR, 2, 14, PILLAR + 4, 14));
    }

    public HerbSpiralBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, CENTER).setValue(STONE, HerbSpiral.Stone.COBBLESTONE));
    }

    @Override
    protected MapCodec<HerbSpiralBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, STONE);
    }

    /** Ponto (x, z) em px do canteiro canônico levado para o canteiro {@code part} (igual ao place() do script). */
    public static int[] place(int part, int x, int z) {
        int dx = HerbSpiral.RING[part][0], dz = HerbSpiral.RING[part][1];
        if (dx != 0 && dz != 0) {
            return new int[]{dx > 0 ? x : 16 - x, dz > 0 ? z : 16 - z};
        }
        if (dz != 0) {
            return new int[]{x, dz > 0 ? z : 16 - z};
        }
        return new int[]{dx > 0 ? z : 16 - z, x};
    }

    /** Posição da erva {@code slot} no canteiro {@code part}: x, y (em cima da terra), z, em blocos. */
    public static float[] slotPos(int part, int slot) {
        int[] p = place(part, SLOTS[slot][0], SLOTS[slot][1]);
        return new float[]{p[0] / 16F, HEIGHTS[part] / 16F, p[1] / 16F};
    }

    public static BlockPos center(BlockPos pos, BlockState state) {
        int p = state.getValue(PART);
        return p == CENTER ? pos : pos.offset(-HerbSpiral.RING[p][0], 0, -HerbSpiral.RING[p][1]);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int part = state.getValue(PART);
        if (part == CENTER) {
            if (!stack.is(Mistech.BOTTLED_GNOME_ITEM.get())) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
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
        if (!(level.getBlockEntity(pos) instanceof HerbSpiralBlockEntity bed)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (HerbSpiralBlockEntity.plantOf(stack) != null) {
            if (!level.isClientSide() && bed.plant(stack)) {
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(net.minecraft.world.item.Items.BONE_MEAL)) {
            if (!level.isClientSide() && bed.boneMeal((ServerLevel) level)) {
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Canteiro: colhe tudo o que estiver maduro (e rebrota); com shift, arranca tudo. Centro: diz que a espiral está viva. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) == CENTER) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.spiral.ready"));
            }
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof HerbSpiralBlockEntity bed)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) { // arranca tudo para plantar outra coisa
            if (level instanceof ServerLevel server) {
                for (ItemStack s : bed.uproot(server)) {
                    Block.popResource(level, pos.above(), s);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!bed.hasRipe()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            for (ItemStack s : bed.harvest(server)) {
                Block.popResource(level, pos.above(), s);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Quebrou um pedaço: some o resto. Os canteiros devolvem as coisas no preRemoveSideEffects; o centro, a Pedra-Mãe. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos c = center(pos, state);
        if (state.getValue(PART) == CENTER) {
            Block.popResource(level, pos, new ItemStack(Mistech.MOTHER_STONE_ITEM.get()));
        }
        for (int p = 0; p <= CENTER; p++) {
            BlockPos at = HerbSpiral.cell(c, p);
            BlockState s = level.getBlockState(at);
            if (s.is(this) && s.getValue(PART) == p) { // o removeBlock chama este método de novo, mas só acha o que falta
                level.removeBlock(at, false);
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CENTER ? null : new HerbSpiralBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel && state.getValue(PART) != CENTER
                ? createTickerHelper(type, Mistech.HERB_SPIRAL_BE.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l)) : null;
    }

    /** Centro: esporos verdes sobem girando em espiral em volta da Pedra-Mãe. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != CENTER) {
            return;
        }
        double top = pos.getY() + (PILLAR + 5) / 16.0;
        float t = (level.getGameTime() % 80) / 80F * Mth.TWO_PI;
        for (int i = 0; i < 2; i++) {
            float a = t + i * Mth.PI;
            float r = 0.15F + random.nextFloat() * 0.3F;
            level.addParticle(ParticleTypes.COMPOSTER, pos.getX() + 0.5 + Mth.cos(a) * r, top, pos.getZ() + 0.5 + Mth.sin(a) * r, 0, 0.02, 0);
        }
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, pos.getX() + 0.5 + (random.nextFloat() - 0.5) * 3, top + random.nextFloat(),
                    pos.getZ() + 0.5 + (random.nextFloat() - 0.5) * 3, 0, 0, 0);
        }
    }
}
