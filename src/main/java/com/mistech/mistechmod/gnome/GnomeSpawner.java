package com.mistech.mistechmod.gnome;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.vibe.Vibe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Quem está com Visão começa a ver gnomos: a cada 5s, se a Vibe ali está boa (55+) e há menos de 4 gnomos
 * por perto, um grupinho (1 a 3) aparece num brilho a 8-16 blocos, em chão firme. Quanto melhor a Vibe, mais fácil.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public final class GnomeSpawner {
    private static final int MIN_VIBE = 55;
    private static final int MAX_NEARBY = 4;

    private GnomeSpawner() {}

    /** Quem vê gnomos: quem está com Visão, ou todo mundo na Lua Azul. Na Lua de Sangue eles se escondem. */
    public static boolean sees(Player player) {
        var sky = com.mistech.mistechmod.sky.SkyEvents.current(player.level());
        return sky != com.mistech.mistechmod.sky.SkyEvent.BLOOD_MOON
                && (player.hasEffect(Mistech.VISION) || sky == com.mistech.mistechmod.sky.SkyEvent.BLUE_MOON);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % 100 != 0 || !GnomeSpawner.sees(player)) {
            return;
        }
        int vibe = Vibe.at(level, player.blockPosition());
        RandomSource random = level.getRandom();
        if (vibe < MIN_VIBE || random.nextInt(100) > vibe - 20) {
            return;
        }
        if (level.getEntitiesOfClass(GnomeEntity.class, player.getBoundingBox().inflate(24)).size() >= MAX_NEARBY) {
            return;
        }
        float angle = random.nextFloat() * Mth.TWO_PI;
        int dist = 8 + random.nextInt(9);
        int x = player.getBlockX() + Mth.floor(Mth.cos(angle) * dist), z = player.getBlockZ() + Mth.floor(Mth.sin(angle) * dist);
        int group = 1 + random.nextInt(3);
        for (int i = 0; i < group; i++) {
            int gx = x + random.nextInt(3) - 1, gz = z + random.nextInt(3) - 1;
            BlockPos pos = new BlockPos(gx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz), gz);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.getFluidState(pos).isEmpty()) {
                continue;
            }
            GnomeEntity gnome = Mistech.GNOME.get().create(level, EntitySpawnReason.NATURAL);
            if (gnome == null) {
                continue;
            }
            gnome.snapTo(gx + 0.5, pos.getY(), gz + 0.5, random.nextFloat() * 360F, 0F);
            level.addFreshEntity(gnome);
            gnome.poof(level);
        }
    }
}
