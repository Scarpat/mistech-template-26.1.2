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
        if (level instanceof net.minecraft.server.level.ServerLevel server && player.hasEffect(com.mistech.mistechmod.Mistech.VISION)) {
            // com Visão o pêndulo sente as pedras antigas: puxa para a Pedra Rúnica mais próxima
            java.util.Optional<net.minecraft.core.BlockPos> stone = com.mistech.mistechmod.rune.RuneLocator.nearest(server, player.blockPosition());
            if (stone.isPresent()) {
                net.minecraft.core.BlockPos to = stone.get();
                player.sendOverlayMessage(Component.translatable("mistech.pendulum.pull",
                        com.mistech.mistechmod.rune.RuneLocator.direction(player.blockPosition(), to),
                        com.mistech.mistechmod.rune.RuneLocator.distance(player.blockPosition(), to)));
                net.minecraft.world.phys.Vec3 dir = net.minecraft.world.phys.Vec3.atCenterOf(to).subtract(player.getEyePosition()).normalize();
                for (int i = 1; i <= 8; i++) {
                    net.minecraft.world.phys.Vec3 p = player.getEyePosition().add(dir.scale(i * 0.6)).add(0, -0.3, 0);
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            } else {
                player.sendOverlayMessage(Component.translatable("mistech.pendulum.nothing"));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6F, 1.4F);
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            int tier = Vibe.tier(Vibe.at(level, player.blockPosition()));
            player.sendOverlayMessage(Component.translatable("vibe.mistech.feel." + tier));
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.7F + tier * 0.15F);
        }
        return InteractionResult.SUCCESS;
    }
}
