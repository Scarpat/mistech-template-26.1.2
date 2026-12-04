package com.mistech.mistechmod.ritual;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flauta de graveto: segurar o botão direito leva a flauta à boca; com ela na boca, cada clique esquerdo
 * é uma nota (client.FluteClient -> FluteNetwork). A nota segue o olhar: para cima = mais aguda, para baixo = mais grave.
 */
public class FluteItem extends Item {
    public FluteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    /** Uma nota, conforme o olhar: 2 oitavas em semitons, como o bloco musical. */
    public static void play(ServerLevel level, LivingEntity player) {
        if (player instanceof Player p) {
            RitualCircle.instrument(level, player.blockPosition(), RitualCircle.Instrument.FLUTE, p);
            com.mistech.mistechmod.rune.ResonanceAltarBlock.hearFlute(level, player.blockPosition(), p);
            com.mistech.mistechmod.vibe.FairyRing.flute(level, p);
        }
        com.mistech.mistechmod.gnome.GnomeEntity.hearMusic(level, player.blockPosition());
        int note = Math.round((90F - player.getXRot()) / 180F * 24F);
        float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.RECORDS, 0.9F, pitch);
        Vec3 tip = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.15, 0);
        level.sendParticles(ParticleTypes.NOTE, tip.x, tip.y, tip.z, 0, note / 24.0, 0, 0, 1);
    }
}
