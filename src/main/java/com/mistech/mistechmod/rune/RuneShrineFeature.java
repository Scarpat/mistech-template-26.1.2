package com.mistech.mistechmod.rune;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Santuário em ruínas da Pedra Rúnica: piso 7x7 de tijolos de pedra gastos (alguns rachados ou musgosos), um pedestal
 * de pedra lavrada no centro com a Pedra Rúnica em cima, pilares quebrados nos cantos (alturas diferentes, alguns com
 * laje) e degraus no meio de cada lado. Só nasce em chão quase plano; a fundação desce até o terreno.
 */
public class RuneShrineFeature extends Feature<NoneFeatureConfiguration> {
    private static final int R = 3;

    public RuneShrineFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource rnd = ctx.random();
        BlockPos o = ctx.origin();
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX(), o.getZ());
        int min = y, max = y;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int h = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX() + dx, o.getZ() + dz);
                min = Math.min(min, h);
                max = Math.max(max, h);
                if (!level.getBlockState(new BlockPos(o.getX() + dx, h - 1, o.getZ() + dz)).getFluidState().isEmpty()) {
                    return false; // nada de santuário em cima da água
                }
            }
        }
        if (max - min > 2) {
            return false; // terreno acidentado demais
        }
        BlockPos c = new BlockPos(o.getX(), y, o.getZ());
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                for (int dy = -1; dy >= -4; dy--) { // fundação até o chão
                    BlockPos p = c.offset(dx, dy - 1, dz);
                    if (level.getBlockState(p).isSolid()) {
                        break;
                    }
                    level.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), 2);
                }
                level.setBlock(c.offset(dx, -1, dz), floor(rnd), 2);
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // pedestal e a pedra
        level.setBlock(c.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 2);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            level.setBlock(c.relative(d).below(), Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
        }
        RuneType rune = RuneType.values()[rnd.nextInt(RuneType.values().length)];
        level.setBlock(c, Mistech.RUNE_STONE.get().defaultBlockState().setValue(RuneStoneBlock.RUNE, rune), 2);
        // pilares quebrados nos cantos
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                BlockPos base = c.offset(sx * R, 0, sz * R);
                int height = 1 + rnd.nextInt(3);
                for (int h = 0; h < height; h++) {
                    level.setBlock(base.above(h), rnd.nextInt(4) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
                if (height >= 2 && rnd.nextBoolean()) {
                    level.setBlock(base.above(height), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 2);
                }
            }
        }
        // degraus no meio de cada lado, descendo para fora
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos step = c.relative(d, R + 1).below();
            if (!level.getBlockState(step.above()).isSolid()) {
                level.setBlock(step, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d.getOpposite()), 2);
            }
        }
        // pedaços caídos pelo piso
        for (int i = 0; i < 3; i++) {
            BlockPos p = c.offset(rnd.nextInt(2 * R + 1) - R, 0, rnd.nextInt(2 * R + 1) - R);
            boolean nearCenter = Math.abs(p.getX() - c.getX()) < 2 && Math.abs(p.getZ() - c.getZ()) < 2;
            if (!nearCenter && level.getBlockState(p).isAir()) {
                level.setBlock(p, Blocks.STONE_BRICK_SLAB.defaultBlockState(), 2);
            }
        }
        return true;
    }

    private static BlockState floor(RandomSource rnd) {
        int k = rnd.nextInt(10);
        return k < 2 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                : k < 4 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                : k < 5 ? Blocks.COBBLESTONE.defaultBlockState()
                : Blocks.STONE_BRICKS.defaultBlockState();
    }
}
