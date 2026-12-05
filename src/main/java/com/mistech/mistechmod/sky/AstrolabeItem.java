package com.mistech.mistechmod.sky;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Astrolábio: botão direito lê o céu: a lua desta noite, o que vai acontecer nela e na noite seguinte. */
public class AstrolabeItem extends Item {
    public AstrolabeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            if (level.dimension() != Level.OVERWORLD) {
                player.sendOverlayMessage(Component.translatable("mistech.astrolabe.lost"));
            } else {
                ServerLevel overworld = server.getServer().overworld();
                long night = SkyEvents.day(overworld);
                player.sendSystemMessage(Component.translatable("mistech.astrolabe.reading",
                        Component.translatable("mistech.moon." + SkyEvents.moon(night).getSerializedName()),
                        event(SkyEvents.forNight(overworld, night)),
                        event(SkyEvents.forNight(overworld, night + 1))));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 20);
        }
        return InteractionResult.SUCCESS;
    }

    private static Component event(SkyEvent e) {
        return Component.translatable("mistech.sky." + e.getSerializedName());
    }
}
