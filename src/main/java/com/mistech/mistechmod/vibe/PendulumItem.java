package com.mistech.mistechmod.vibe;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Pêndulo: o cristal muda de cor conforme a Vibe do lugar (modelo em items/pendulum.json, propriedade mistech:vibe).
 * Botão direito: uma frase sobre a Vibe aparece acima da barra de itens. Sem números, só a sensação.
 */
public class PendulumItem extends Item {
    public PendulumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            int tier = Vibe.tier(Vibe.at(level, player.blockPosition()));
            player.sendOverlayMessage(Component.translatable("vibe.mistech.feel." + tier));
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.7F + tier * 0.15F);
        }
        return InteractionResult.SUCCESS;
    }
}
