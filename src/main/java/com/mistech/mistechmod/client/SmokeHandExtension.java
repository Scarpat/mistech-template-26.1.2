package com.mistech.mistechmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Baseado e charuto na mão (1ª pessoa): parado, na posição normal (a inclinação e o tamanho vêm do modelo:
 * a ponta acesa sobe para longe da câmera). Tragando (segurar o botão direito): sobe até a boca, deita e aponta
 * para frente (ponta apagada na boca, acesa lá na frente), puxa balançando de leve e desce no fim da tragada.
 */
public final class SmokeHandExtension implements IClientItemExtensions {
    private static final float RAISE = 7F, LOWER = 6F;

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float k = 0F, pull = 0F;
        if (player.isUsingItem() && player.getUseItem() == stack) {
            float total = stack.getUseDuration(player);
            float elapsed = total - (player.getUseItemRemainingTicks() - partialTick + 1F);
            float left = total - elapsed;
            k = elapsed < RAISE ? elapsed / RAISE : left < LOWER ? Math.max(0F, left / LOWER) : 1F;
            k = k * k * (3F - 2F * k);
            pull = k * Mth.sin(elapsed * 0.6F) * 0.006F;
        }
        float x = Mth.lerp(k, side * 0.56F, side * -0.07F);
        float y = Mth.lerp(k, -0.52F + equipProcess * -0.6F, -0.41F) + pull;
        float z = Mth.lerp(k, -0.72F, -0.25F);
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(-50F * k)); // deita: de "subindo" para "reto para frente"
        return true;
    }
}
