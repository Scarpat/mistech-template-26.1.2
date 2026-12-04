package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.stall.StallBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** A camera vai ate o balcao da Moenda quando o cardapio abre, e volta quando fecha. */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class StallClient {
    private static @Nullable BlockPos at;
    private static float zoom, lastZoom;

    private StallClient() {}

    public static void open(BlockPos pos) {
        at = pos;
        zoom = lastZoom = 0;
        Minecraft.getInstance().setScreen(new StallMenuScreen(pos));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (at == null) {
            return;
        }
        lastZoom = zoom;
        boolean open = Minecraft.getInstance().screen instanceof StallMenuScreen;
        zoom = Mth.clamp(zoom + (open ? 0.07F : -0.12F), 0, 1);
        if (!open && zoom <= 0) {
            at = null;
        }
    }

    private static float smooth(float partial) {
        float z = Mth.lerp(partial, lastZoom, zoom);
        return z * z * (3 - 2 * z);
    }

    private static @Nullable Direction front() {
        var level = Minecraft.getInstance().level;
        var s = level == null || at == null ? null : level.getBlockState(at);
        return s != null && s.getBlock() instanceof StallBlock ? s.getValue(StallBlock.FACING) : null;
    }

    private static Vec3 view(Direction f) {
        return Vec3.atBottomCenterOf(at).add(f.getStepX() * 1.7, 1.35, f.getStepZ() * 1.7);
    }

    @SubscribeEvent
    static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Direction f = front();
        if (f == null) {
            return;
        }
        Vec3 d = Vec3.atBottomCenterOf(at).add(-f.getStepX() * 0.3, 0.95, -f.getStepZ() * 0.3).subtract(view(f));
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float t = smooth((float) event.getPartialTick());
        event.setYaw(Mth.rotLerp(t, event.getYaw(), yaw));
        event.setPitch(Mth.lerp(t, event.getPitch(), pitch));
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        var p = Minecraft.getInstance().player;
        Direction f = p == null ? null : front();
        if (f != null) {
            float partial = (float) event.getPartialTick();
            event.getCamera().setPosition(p.getEyePosition(partial).lerp(view(f), smooth(partial)));
        }
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        if (at != null) {
            event.setCanceled(true);
        }
    }
}
