package com.mistech.mistechmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mistech.mistechmod.client.GrindClient;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;

/**
 * No modo "mãos à obra" (pilão, bule), partículas bem em cima da estação (fumaça da fogueira, vapor) somem,
 * para dar para ver o que está dentro. O resto do mundo continua normal.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void mistech$hideNearStation(Particle particle, CallbackInfo ci) {
        if (GrindClient.blocksParticleAt(particle.getBoundingBox().getCenter())) {
            ci.cancel();
        }
    }
}
