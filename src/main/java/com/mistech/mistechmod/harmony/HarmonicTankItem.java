package com.mistech.mistechmod.harmony;

import java.util.function.Consumer;

import com.mistech.mistechmod.Mistech;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** Tanque no inventário: mostra a Vibe que ele leva. */
public class HarmonicTankItem extends BlockItem {
    public HarmonicTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("mistech.harmonic_tank.item", stack.getOrDefault(Mistech.TANK_VIBE.get(), 0),
                HarmonicTankBlockEntity.CAPACITY).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
