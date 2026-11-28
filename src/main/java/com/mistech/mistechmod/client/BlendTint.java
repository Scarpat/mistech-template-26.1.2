package com.mistech.mistechmod.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Tinta "mistech:blend": cor de uma erva da mistura (index 0..2; se a mistura tem menos, repete a última)
 * ou a média de todas (index -1). Usada no pó e no incenso de mistura.
 */
public record BlendTint(int index) implements ItemTintSource {
    public static final MapCodec<BlendTint> MAP_CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(Codec.INT.optionalFieldOf("index", -1).forGetter(BlendTint::index)).apply(i, BlendTint::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        if (herbs.isEmpty()) {
            return 0xFFB0A080;
        }
        if (index >= 0) {
            return 0xFF000000 | color(herbs.get(Math.min(index, herbs.size() - 1)));
        }
        int r = 0, g = 0, b = 0;
        for (int h : herbs) {
            int c = color(h);
            r += (c >> 16) & 255;
            g += (c >> 8) & 255;
            b += c & 255;
        }
        int n = herbs.size();
        return 0xFF000000 | (r / n) << 16 | (g / n) << 8 | (b / n);
    }

    private static int color(int herb) {
        return herb >= 0 && herb < Mistech.HERBS.size() ? Mistech.HERBS.get(herb).color() : 0xB0A080;
    }

    @Override
    public MapCodec<BlendTint> type() {
        return MAP_CODEC;
    }
}
