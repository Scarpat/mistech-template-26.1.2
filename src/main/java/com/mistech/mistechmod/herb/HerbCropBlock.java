package com.mistech.mistechmod.herb;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Plantação de erva: semente em terra arada, 8 estágios como o trigo, colheita no estágio 7.
 * A semente é o item "<id do bloco>_seeds".
 */
public class HerbCropBlock extends CropBlock {
    public static final MapCodec<HerbCropBlock> CODEC = simpleCodec(HerbCropBlock::new);
    private static final VoxelShape[] SHAPES = Block.boxes(7, age -> Block.column(12.0, 0.0, 2 + age * 2));

    public HerbCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends HerbCropBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        // ponytail: busca por nome em vez de guardar a semente no bloco, porque o codec só recebe Properties
        Identifier id = BuiltInRegistries.BLOCK.getKey(this);
        return BuiltInRegistries.ITEM.getValue(id.withSuffix("_seeds"));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[this.getAge(state)];
    }

    public net.minecraft.world.item.Item seedItem() {
        return getBaseSeedId().asItem();
    }

    /** Na Espiral de Ervas: botão direito na erva madura colhe e ela rebrota (HerbSpiral.harvest). */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!isMaxAge(state) || HerbSpiral.stoneNear(level, pos).isEmpty()) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            for (net.minecraft.world.item.ItemStack s : HerbSpiral.harvest(server, pos)) {
                Block.popResource(level, pos, s);
            }
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    /** Erva alta (maconha, tabaco): o modelo passa do bloco e chega perto de 2 blocos quando madura. */
    public static class Tall extends HerbCropBlock {
        public static final MapCodec<Tall> CODEC = simpleCodec(Tall::new);
        private static final int[] HEIGHTS = {3, 6, 9, 12, 16, 21, 26, 31};
        private static final VoxelShape[] SHAPES = Block.boxes(7, age -> Block.column(12.0, 0.0, HEIGHTS[age]));

        public Tall(Properties properties) {
            super(properties);
        }

        @Override
        public MapCodec<Tall> codec() {
            return CODEC;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES[this.getAge(state)];
        }
    }
}
