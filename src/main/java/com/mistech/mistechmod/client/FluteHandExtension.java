package com.mistech.mistechmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Flauta 3D na mão (1ª pessoa). O modelo fica deitado ao longo do eixo Z, a boquilha virada para a câmera.
 * Parada: na mão, apontando para a frente. Segurando o botão direito: sobe para o meio da tela, com a boquilha
 * na boca e a ponta um pouco para baixo, como quem toca uma flauta doce.
 */
public final class FluteHandExtension implements IClientItemExtensions {
    private static final float RAISE = 6F;

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float k = 0F;
        if (player.isUsingItem() && player.getUseItem() == stack) {
            float elapsed = stack.getUseDuration(player) - (player.getUseItemRemainingTicks() - partialTick + 1F);
            k = Math.min(1F, elapsed / RAISE);
            k = k * k * (3F - 2F * k);
        }
        float x = Mth.lerp(k, side * 0.5F, 0F);
        float y = Mth.lerp(k, -0.5F + equipProcess * -0.6F, -0.2F);
        float z = Mth.lerp(k, -0.75F, -0.45F);
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(side * 12F * (1F - k)));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(k, 15F, -18F))); // tocando: a ponta desce um pouco
        return true;
    }
}
