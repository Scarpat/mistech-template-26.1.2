package com.mistech.mistechmod.tea;

import java.util.List;
import java.util.function.Consumer;

import com.mistech.mistechmod.Mistech;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Chá numa garrafa: os ingredientes ficam no componente mistech:blend; beber aplica TeaIngredients.drink. */
public class TeaItem extends Item {
    public TeaItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof Player player) {
            TeaIngredients.drink(player, stack.getOrDefault(Mistech.BLEND.get(), List.of()));
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public Component getName(ItemStack stack) {
        return teaName(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        teaTooltip(stack, tooltip);
    }

    /** "Chá de <ingrediente>" / "Chá de Mistura" (também usado pela Xícara de Chá). */
    public static Component teaName(ItemStack stack, Component fallback) {
        List<Integer> in = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        if (in.size() == 1 && TeaIngredients.valid(in.get(0))) {
            return Component.translatable("item.mistech.tea.pure", Component.translatable(TeaIngredients.key(in.get(0))));
        }
        return in.size() > 1 ? Component.translatable("item.mistech.tea.blend") : fallback;
    }

    /** Cada ingrediente com o que faz no chá. */
    public static void teaTooltip(ItemStack stack, Consumer<Component> tooltip) {
        List<Integer> in = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        for (int i : in) {
            if (TeaIngredients.valid(i)) {
                String key = TeaIngredients.key(i);
                tooltip.accept(Component.literal("• ").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(key).withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable(key + ".tea").withStyle(ChatFormatting.DARK_AQUA)));
            }
        }
        if (in.size() == 1) {
            tooltip.accept(Component.translatable("item.mistech.tea.pure_hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        } else if (in.size() > 1) {
            tooltip.accept(Component.translatable("item.mistech.tea.blend_hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }
}
