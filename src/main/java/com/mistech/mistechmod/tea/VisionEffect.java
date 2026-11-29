package com.mistech.mistechmod.tea;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Visão: a percepção aberta por chá de cogumelo, chá de beladona e baseados. Quem está com ela vê os gnomos. */
public class VisionEffect extends MobEffect {
    public VisionEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xB48CFF);
    }
}
