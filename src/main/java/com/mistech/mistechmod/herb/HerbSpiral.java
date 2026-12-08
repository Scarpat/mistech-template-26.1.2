package com.mistech.mistechmod.herb;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Espiral de Ervas: a Pedra-Mãe com as 8 casas em volta dela (mesma altura) ocupadas por pedras da espiral (pedregulho,
 * tijolos de pedra, com ou sem musgo, inteiros, escadas, lajes ou muros). Botão direito na pedra acesa monta o
 * multibloco 3x3 (HerbSpiralBlock): 8 canteiros que sobem em escadinha em volta do centro.
 */
public final class HerbSpiral {
    public static final int STONES = 8;
    /** As casas do anel, na ordem em que a espiral sobe: deslocamento (x, z) a partir do centro. */
    public static final int[][] RING = {{1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {1, 0}};

    private HerbSpiral() {}

    /** A pedra de que o canteiro é feito; dá a textura do muro (tools/herb_spiral_models.py). */
    public enum Stone implements StringRepresentable {
        COBBLESTONE, MOSSY_COBBLESTONE, STONE_BRICKS, MOSSY_STONE_BRICKS, CRACKED_STONE_BRICKS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final Map<Block, Stone> SPIRAL = new HashMap<>();

    static {
        put(Stone.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_WALL);
        put(Stone.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_WALL);
        put(Stone.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL);
        put(Stone.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_WALL);
        put(Stone.CRACKED_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
    }

    private static void put(Stone stone, Block... blocks) {
        for (Block b : blocks) {
            SPIRAL.put(b, stone);
        }
    }

    public static boolean isSpiralStone(BlockState s) {
        return SPIRAL.containsKey(s.getBlock());
    }

    public static Stone stoneOf(BlockState s) {
        return SPIRAL.getOrDefault(s.getBlock(), Stone.COBBLESTONE);
    }

    public static BlockPos cell(BlockPos center, int part) {
        return part == HerbSpiralBlock.CENTER ? center : center.offset(RING[part][0], 0, RING[part][1]);
    }

    /** Quantas casas do anel em volta da Pedra-Mãe têm pedra da espiral. */
    public static int stones(Level level, BlockPos center) {
        int n = 0;
        for (int i = 0; i < RING.length; i++) {
            if (isSpiralStone(level.getBlockState(cell(center, i)))) {
                n++;
            }
        }
        return n;
    }

    /** Monta a espiral se o anel estiver completo e houver espaço em cima; senão false. */
    public static boolean form(ServerLevel level, BlockPos center) {
        if (stones(level, center) < STONES) {
            return false;
        }
        for (int p = 0; p <= HerbSpiralBlock.CENTER; p++) {
            BlockState above = level.getBlockState(cell(center, p).above());
            if (!above.canBeReplaced() || !above.getFluidState().isEmpty()) {
                return false;
            }
        }
        BlockState[] old = new BlockState[RING.length];
        Map<Stone, Integer> count = new HashMap<>();
        for (int i = 0; i < RING.length; i++) {
            old[i] = level.getBlockState(cell(center, i));
            count.merge(stoneOf(old[i]), 1, Integer::sum);
        }
        Stone common = count.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Stone.COBBLESTONE);
        BlockState base = Mistech.HERB_SPIRAL.get().defaultBlockState();
        for (int p = 0; p <= HerbSpiralBlock.CENTER; p++) {
            BlockPos at = cell(center, p);
            Stone stone = p == HerbSpiralBlock.CENTER ? common : stoneOf(old[p]);
            level.setBlock(at, base.setValue(HerbSpiralBlock.PART, p).setValue(HerbSpiralBlock.STONE, stone), Block.UPDATE_ALL);
            if (p < RING.length && level.getBlockEntity(at) instanceof HerbSpiralBlockEntity bed) {
                bed.setOriginal(old[p]);
            }
            double y = at.getY() + 0.6;
            level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, y, at.getZ() + 0.5, 5, 0.35, 0.3, 0.35, 0.02);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, y, at.getZ() + 0.5, 3, 0.35, 0.3, 0.35, 0);
            level.sendParticles(ParticleTypes.COMPOSTER, at.getX() + 0.5, y + 0.3, at.getZ() + 0.5, 4, 0.35, 0.2, 0.35, 0);
        }
        level.playSound(null, center, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
        level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.6F);
        return true;
    }

    /** Os canteiros com alguma erva madura, do mais perto para o mais longe de {@code from}. */
    public static List<BlockPos> ripe(Level level, BlockPos center, BlockPos from) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 0; i < RING.length; i++) {
            BlockPos p = cell(center, i);
            if (level.getBlockEntity(p) instanceof HerbSpiralBlockEntity bed && bed.hasRipe()) {
                out.add(p);
            }
        }
        out.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(from)));
        return out;
    }
}
