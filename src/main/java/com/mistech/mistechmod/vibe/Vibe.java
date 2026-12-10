package com.mistech.mistechmod.vibe;

import com.mistech.mistechmod.herb.HerbCropBlock;
import com.mistech.mistechmod.herb.IncenseHolderBlock;
import com.mistech.mistechmod.herb.IncenseHolderBlockEntity;
import com.mistech.mistechmod.herb.WildHerbBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A Vibe do lugar (0 a 100), lida pelo Pêndulo. Nasce do mundo: bioma, hora, lua, clima e plantas por perto.
 * Nesta fase ela só existe no lugar; nada a guarda ainda.
 */
public final class Vibe {
    public static final int TIERS = 5;
    private static final int PLANT_RADIUS = 4;

    private Vibe() {}

    public static int at(Level level, BlockPos pos) {
        int vibe = 40 + biome(level.getBiome(pos)) + sky(level, pos) + plants(level, pos) + decor(level, pos)
                + (com.mistech.mistechmod.ritual.Wards.active(level, pos, com.mistech.mistechmod.ritual.Wards.Kind.CALM)
                        ? com.mistech.mistechmod.ritual.Wards.CALM_VIBE : 0) // Ritual da Calma
                - com.mistech.mistechmod.harmony.Tuning.vibePenalty(level, pos); // máquinas desafinadas por perto
        return Mth.clamp(vibe, 0, 100);
    }

    /** 0 = desafinado ... 4 = em harmonia. */
    public static int tier(int vibe) {
        return Math.min(TIERS - 1, vibe / 20);
    }

    static int biome(Holder<Biome> b) {
        if (b.is(Biomes.FLOWER_FOREST) || b.is(Biomes.MEADOW) || b.is(Biomes.CHERRY_GROVE)
                || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(Biomes.MUSHROOM_FIELDS)) return 20;
        if (b.is(Biomes.DEEP_DARK) || b.is(BiomeTags.IS_NETHER)) return -30;
        if (b.is(BiomeTags.IS_END)) return -20;
        if (b.is(Biomes.DESERT) || b.is(BiomeTags.IS_BADLANDS)) return -10;
        if (b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE)) return 10;
        if (b.is(BiomeTags.IS_TAIGA) || b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_OCEAN)) return 5;
        return 0;
    }

    /** Hora, lua e clima. Ângulo do sol: 0 = meio-dia, 90 = pôr do sol, 180 = meia-noite, 270 = nascer. */
    static int sky(Level level, BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        float sun = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, at);
        MoonPhase moon = level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, at);
        int score = 0;
        boolean twilight = (sun >= 60 && sun <= 120) || (sun >= 240 && sun <= 300);
        boolean night = sun > 120 && sun < 240;
        if (twilight) {
            score += 10;
        } else if (night) {
            score += moon == MoonPhase.FULL_MOON ? 15 : moon == MoonPhase.NEW_MOON ? -5 : 0;
        }
        if (level.isThundering()) {
            score -= 20;
        } else if (level.isRaining()) {
            score -= 10;
        }
        com.mistech.mistechmod.sky.SkyEvent event = com.mistech.mistechmod.sky.SkyEvents.current(level);
        if (event != com.mistech.mistechmod.sky.SkyEvent.AURORA || com.mistech.mistechmod.sky.SkyEvents.cold(level, pos)) {
            score += event.vibe; // Lua de Sangue pesa, Lua Azul e Aurora alegram
        }
        return score;
    }

    /** A até 8 blocos, cada tipo conta uma vez: incenso aceso +15, Pote de Vagalumes +8, Sinos de Vento +8, Apanhador de Sonhos +5. */
    static int decor(Level level, BlockPos pos) {
        int r = IncenseHolderBlockEntity.RADIUS;
        boolean incense = false, fireflies = false, chimes = false, dream = false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -3, -r), pos.offset(r, 3, r))) {
            BlockState s = level.getBlockState(p);
            Block b = s.getBlock();
            incense |= b instanceof IncenseHolderBlock && s.getValue(IncenseHolderBlock.LIT);
            fireflies |= b instanceof com.mistech.mistechmod.jar.FireflyJarBlock;
            chimes |= b instanceof WindChimesBlock;
            dream |= b instanceof DreamcatcherBlock;
        }
        return (incense ? 15 : 0) + (fireflies ? 8 : 0) + (chimes ? 8 : 0) + (dream ? 5 : 0);
    }

    /** Flores, mudas e plantações por perto: +2 cada, até +20. */
    static int plants(Level level, BlockPos pos) {
        int count = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-PLANT_RADIUS, -2, -PLANT_RADIUS), pos.offset(PLANT_RADIUS, 2, PLANT_RADIUS))) {
            BlockState s = level.getBlockState(p);
            Block b = s.getBlock();
            if (s.is(BlockTags.FLOWERS) || s.is(BlockTags.CROPS) || s.is(BlockTags.SAPLINGS)
                    || b instanceof HerbCropBlock || b instanceof WildHerbBlock) {
                if (++count >= 10) {
                    break;
                }
            }
        }
        return count * 2;
    }
}
