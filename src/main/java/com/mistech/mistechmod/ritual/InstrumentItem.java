package com.mistech.mistechmod.ritual;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
 * Instrumento de mão, como a flauta: segurar o botão direito para tocar, cada clique esquerdo é uma nota
 * (client.FluteClient -> FluteNetwork). Pau de Chuva (virado devagar), Chocalho (sacudido) e Didgeridoo (soprado).
 * A nota segue o olhar, e cada um conta para o seu ritual na roda (RitualCircle.Instrument).
 */
public class InstrumentItem extends Item {
    private final RitualCircle.Instrument kind;
    private final ItemUseAnimation animation;
    private final SoundEvent sound;
    private final float low, high;

    public InstrumentItem(Properties properties, RitualCircle.Instrument kind, ItemUseAnimation animation, SoundEvent sound, float low, float high) {
        super(properties);
        this.kind = kind;
        this.animation = animation;
        this.sound = sound;
        this.low = low;
        this.high = high;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return animation;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    public void play(ServerLevel level, Player player) {
        RitualCircle.instrument(level, player.blockPosition(), kind, player);
        com.mistech.mistechmod.gnome.GnomeEntity.hearMusic(level, player.blockPosition());
        float look = (90F - player.getXRot()) / 180F; // 0 = olhando pra baixo, 1 = pra cima
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.RECORDS, 0.9F, low + (high - low) * look);
        Vec3 tip = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        level.sendParticles(ParticleTypes.NOTE, tip.x, tip.y, tip.z, 0, look, 0, 0, 1);
    }
}
