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

/**
 * Mistura de Ervas e Incenso: as ervas ficam no componente mistech:blend.
 * O incenso de uma erva só se chama "Incenso de <erva>"; com várias, "Incenso de Mistura".
 * A dica lista cada erva com a propriedade que ela dá ao incenso.
 */
public class BlendItem extends Item {
    public BlendItem(Properties properties) {
        super(properties);
    }

    private boolean isIncense() {
        return this == Mistech.INCENSE.get();
    }

    @Override
    public Component getName(ItemStack stack) {
        List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        if (isIncense() && herbs.size() == 1 && valid(herbs.get(0))) {
            return Component.translatable("item.mistech.incense.pure",
                    Component.translatable("herb.mistech." + Mistech.HERBS.get(herbs.get(0)).name()));
        }
        return isIncense() && herbs.size() > 1 ? Component.translatable("item.mistech.incense.blend") : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        for (int i : herbs) {
            if (valid(i)) {
                String name = Mistech.HERBS.get(i).name();
                tooltip.accept(Component.literal("• ").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable("herb.mistech." + name).withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable("herb.mistech." + name + ".effect").withStyle(ChatFormatting.DARK_AQUA)));
            }
        }
        if (isIncense() && !herbs.isEmpty()) {
            String hint = herbs.size() == 1 ? "item.mistech.incense.pure_hint" : "item.mistech.incense.blend_hint";
            tooltip.accept(Component.translatable(hint).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    private static boolean valid(int herb) {
        return herb >= 0 && herb < Mistech.HERBS.size();
    }
}
