package com.mistech.mistechmod.tuning;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tigela Tibetana. Botão direito com a mão vazia: pega o bastão e entra no modo de tocar (client.GrindClient):
 * girar o mouse em volta da borda faz a tigela cantar; cada volta é uma nota. Shift ou se afastar sai.
 */
public class SingingBowlBlock extends BaseEntityBlock {
    public static final MapCodec<SingingBowlBlock> CODEC = simpleCodec(SingingBowlBlock::new);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 6, 14);

    public SingingBowlBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SingingBowlBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            com.mistech.mistechmod.client.GrindClient.start(pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SingingBowlBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
