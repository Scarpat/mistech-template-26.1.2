package com.mistech.mistechmod.ritual;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/** Totem entalhado: um animal-espírito (ANIMAL) na face virada para FACING. Conta para os rituais em volta da fogueira. */
public class TotemBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TotemBlock> CODEC = simpleCodec(TotemBlock::new);
    public static final EnumProperty<TotemDesign> ANIMAL = EnumProperty.create("animal", TotemDesign.class);
    /** Numa roda de ritual pronta (RitualCircle): os olhos brilham em roxo. */
    public static final BooleanProperty AWAKE = BooleanProperty.create("awake");
    /** Acordado, confere a cada 2 s se a roda continua pronta; se não, os olhos apagam. */
    public static final int CHECK_TICKS = 40;

    public TotemBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ANIMAL, TotemDesign.OWL).setValue(AWAKE, false));
    }

    @Override
    protected MapCodec<TotemBlock> codec() {
        return CODEC;
    }

    /** O rosto fica virado para quem coloca. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(AWAKE)) {
            return;
        }
        if (RitualCircle.readyNear(level, pos).isPresent()) {
            level.scheduleTick(pos, this, CHECK_TICKS);
        } else {
            level.setBlock(pos, state.setValue(AWAKE, false), 3);
        }
    }

    /** Acordado: faíscas roxas saindo dos olhos. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(AWAKE) && random.nextInt(3) == 0) {
            Direction f = state.getValue(FACING);
            level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5 + f.getStepX() * 0.55, pos.getY() + 0.75,
                    pos.getZ() + 0.5 + f.getStepZ() * 0.55, f.getStepX() * 0.02, 0.01, f.getStepZ() * 0.02);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ANIMAL, AWAKE);
    }
}
