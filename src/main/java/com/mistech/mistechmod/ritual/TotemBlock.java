package com.mistech.mistechmod.ritual;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Totem entalhado: um animal-espírito (ANIMAL) na face virada para FACING. Conta para os rituais em volta da fogueira. */
public class TotemBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TotemBlock> CODEC = simpleCodec(TotemBlock::new);
    public static final EnumProperty<TotemDesign> ANIMAL = EnumProperty.create("animal", TotemDesign.class);

    public TotemBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ANIMAL, TotemDesign.OWL));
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ANIMAL);
    }
}
