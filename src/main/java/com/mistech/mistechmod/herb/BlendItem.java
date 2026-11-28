package com.mistech.mistechmod.herb;

import java.util.List;
import java.util.function.Consumer;

import com.mistech.mistechmod.Mistech;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Mistura de Ervas e Incenso de Mistura: as ervas ficam no componente mistech:blend e aparecem na dica. */
public class BlendItem extends Item {
    public BlendItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        for (int i : herbs) {
            if (i >= 0 && i < Mistech.HERBS.size()) {
                tooltip.accept(Component.literal("• ").append(Component.translatable("herb.mistech." + Mistech.HERBS.get(i).name()))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
