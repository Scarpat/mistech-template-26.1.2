package com.mistech.mistechmod.harmony;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Mancal de Cobre: pilar de pedra musgosa com anel de cobre e o eixo passando. Fica entre Rodas d'Água no mesmo eixo
 * (elas giram juntas) e nas pontas do eixo, onde a Vibe das rodas sai para os canos.
 */
public class WheelBearingBlock extends Block implements VibeBlock {
    public static final MapCodec<WheelBearingBlock> CODEC = simpleCodec(WheelBearingBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final VoxelShape BASE = Shapes.or(Block.box(3, 0, 4, 13, 4, 12), Block.box(5, 4, 5, 11, 11, 11));
    private static final VoxelShape SHAPE_Z = Shapes.or(BASE, Block.box(6, 6, 0, 10, 10, 16)),
            SHAPE_X = Shapes.or(Block.box(4, 0, 3, 12, 4, 13), Block.box(5, 4, 5, 11, 11, 11), Block.box(0, 6, 6, 16, 10, 10));

    public WheelBearingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected MapCodec<WheelBearingBlock> codec() {
        return CODEC;
    }

    /** O eixo segue uma roda vizinha; sem roda, aponta para quem coloca (como a roda). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = ctx.getClickedPos().relative(d);
            if (WaterWheelBlockEntity.isWheel(ctx.getLevel(), n, d.getAxis()) || WaterWheelBlockEntity.isBearing(ctx.getLevel(), n, d.getAxis())) {
                return defaultBlockState().setValue(AXIS, d.getAxis());
            }
        }
        return defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }
}
