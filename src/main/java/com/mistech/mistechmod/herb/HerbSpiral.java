package com.mistech.mistechmod.herb;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Espiral de Ervas: a Pedra-Mãe no centro e pelo menos {@link #STONES} pedras da espiral (pedregulho, tijolos de pedra,
 * com ou sem musgo, inteiros, escadas, lajes ou muros) a até {@link #RADIUS} blocos dela. Pronta, as ervas da espiral
 * crescem 3x mais rápido e rebrotam ao colher (botão direito na erva madura: dá a colheita e ela volta ao começo).
 */
public final class HerbSpiral {
    public static final int RADIUS = 3, STONES = 8, DOWN = 1, UP = 3;

    private HerbSpiral() {}

    private static final List<Block> SPIRAL = List.of(
            Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_WALL,
            Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_WALL,
            Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
            Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_WALL,
            Blocks.CRACKED_STONE_BRICKS);

    public static boolean isSpiralStone(BlockState s) {
        for (Block b : SPIRAL) {
            if (s.is(b)) {
                return true;
            }
        }
        return false;
    }

    public static Iterable<BlockPos> area(BlockPos stone) {
        return BlockPos.betweenClosed(stone.offset(-RADIUS, -DOWN, -RADIUS), stone.offset(RADIUS, UP, RADIUS));
    }

    /** Quantas pedras da espiral há em volta da Pedra-Mãe. */
    public static int stones(Level level, BlockPos stone) {
        int n = 0;
        for (BlockPos p : area(stone)) {
            if (isSpiralStone(level.getBlockState(p))) {
                n++;
            }
        }
        return n;
    }

    /** A Pedra-Mãe acordada que cuida desta erva, se houver. */
    public static Optional<BlockPos> stoneNear(Level level, BlockPos crop) {
        for (BlockPos p : BlockPos.betweenClosed(crop.offset(-RADIUS, -UP, -RADIUS), crop.offset(RADIUS, DOWN, RADIUS))) {
            BlockState s = level.getBlockState(p);
            if (s.is(Mistech.MOTHER_STONE) && s.getValue(MotherStoneBlock.ACTIVE)) {
                return Optional.of(p.immutable());
            }
        }
        return Optional.empty();
    }

    /** As ervas maduras da espiral, da mais perto para a mais longe da pedra. */
    public static List<BlockPos> ripe(Level level, BlockPos stone) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : area(stone)) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof HerbCropBlock crop && crop.isMaxAge(s)) {
                out.add(p.immutable());
            }
        }
        out.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(stone)));
        return out;
    }

    /** Colhe a erva madura sem arrancar: a planta volta ao começo e não gasta semente. */
    public static List<ItemStack> harvest(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof HerbCropBlock crop) || !crop.isMaxAge(s)) {
            return List.of();
        }
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(s, level, pos, null));
        for (ItemStack d : drops) { // rebrota da raiz: a semente que iria para o chão fica nela
            if (d.is(crop.seedItem())) {
                d.shrink(1);
                break;
            }
        }
        drops.removeIf(ItemStack::isEmpty);
        level.setBlock(pos, crop.getStateForAge(0), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        level.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0);
        level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
        level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 0.6F, 1.2F);
        return drops;
    }
}
