package com.mistech.mistechmod.mixin;

import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.mistech.mistechmod.client.SkyClient;

import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.util.ARGB;

/** Lua de Sangue / Lua Azul: a lua sai pintada da cor do evento (SkyClient.moonTint). */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @ModifyArg(method = "renderMoon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DynamicUniforms;writeTransform(Lorg/joml/Matrix4fc;Lorg/joml/Vector4fc;Lorg/joml/Vector3fc;Lorg/joml/Matrix4fc;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"),
            index = 1)
    private Vector4fc mistech$tintMoon(Vector4fc color) {
        int tint = SkyClient.moonTint();
        return tint == 0 ? color : new Vector4f(ARGB.redFloat(tint), ARGB.greenFloat(tint), ARGB.blueFloat(tint), color.w());
    }
}
