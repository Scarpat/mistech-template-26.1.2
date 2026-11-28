package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.vibe.Vibe;
import com.mojang.serialization.MapCodec;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;

/**
 * Propriedade de modelo "mistech:vibe": a Vibe de onde está quem segura o item, de 0 a 1.
 * Recalcula no máximo a cada meio segundo por lugar, porque conta plantas em volta.
 */
public class VibeProperty implements RangeSelectItemModelProperty {
    public static final MapCodec<VibeProperty> MAP_CODEC = MapCodec.unit(VibeProperty::new);

    private BlockPos lastPos = BlockPos.ZERO;
    private long lastTime = -1000;
    private float last = 0.5F;

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        if (level == null || owner == null) {
            return 0.5F; // sem lugar para sentir: neutro
        }
        BlockPos pos = BlockPos.containing(owner.position());
        long time = level.getGameTime();
        if (!pos.equals(lastPos) || time - lastTime >= 10) {
            last = Vibe.at(level, pos) / 100.0F;
            lastPos = pos;
            lastTime = time;
        }
        return last;
    }

    @Override
    public MapCodec<VibeProperty> type() {
        return MAP_CODEC;
    }
}
