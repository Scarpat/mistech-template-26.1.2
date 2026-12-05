package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.sky.SkyEvent;
import com.mistech.mistechmod.sky.SkyEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * O céu dos eventos (SkyEvents): puxa a cor do céu, da névoa e da lua para o tom do evento conforme a noite escurece,
 * desenha a Aurora (faixas de luz ondulando, só em bioma frio) e as estrelas cadentes da Chuva de Meteoros.
 * Tudo preso à câmera, como o céu de verdade.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class SkyClient {
    /** Quanto o evento pinta o céu agora (0 de dia ou com chuva, 1 no fundo da noite limpa). */
    private static float strength;
    private static final List<float[]> STREAKS = new ArrayList<>(); // x, y, z, dx, dy, dz, idade, vida
    private static final RandomSource RANDOM = RandomSource.create();

    private SkyClient() {}

    private static SkyEvent event() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return SkyEvent.NONE;
        }
        SkyEvent e = SkyEvents.current(mc.level);
        if (e == SkyEvent.AURORA && (mc.player == null || !SkyEvents.cold(mc.level, mc.player.blockPosition()))) {
            return SkyEvent.NONE;
        }
        return e;
    }

    /** Cor da lua para o mixin do SkyRenderer (0 = branca, como sempre). */
    public static int moonTint() {
        return event().moon;
    }

    @SubscribeEvent
    static void onExtract(ExtractLevelRenderStateEvent event) {
        SkyRenderState sky = event.getRenderState().skyRenderState;
        SkyEvent e = event();
        strength = e == SkyEvent.NONE ? 0 : Mth.clamp(sky.starBrightness * 2.0F, 0, 1) * sky.rainBrightness;
        if (strength > 0 && e.sky != 0) {
            sky.skyColor = ARGB.srgbLerp(strength * 0.85F, sky.skyColor, e.sky);
        }
    }

    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        SkyEvent e = event();
        if (strength <= 0 || e.sky == 0) {
            return;
        }
        float k = strength * 0.7F;
        event.setRed(Mth.lerp(k, event.getRed(), ARGB.redFloat(e.sky)));
        event.setGreen(Mth.lerp(k, event.getGreen(), ARGB.greenFloat(e.sky)));
        event.setBlue(Mth.lerp(k, event.getBlue(), ARGB.blueFloat(e.sky)));
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        STREAKS.removeIf(s -> ++s[6] > s[7]);
        if (mc.isPaused() || mc.level == null || event() != SkyEvent.METEOR_SHOWER || strength < 0.2F) {
            return;
        }
        if (RANDOM.nextFloat() < 0.12F) {
            float yaw = RANDOM.nextFloat() * Mth.TWO_PI, dir = yaw + Mth.HALF_PI + (RANDOM.nextFloat() - 0.5F);
            float speed = 5 + RANDOM.nextFloat() * 3;
            Vec3 d = new Vec3(Mth.cos(dir), -0.3 - RANDOM.nextFloat() * 0.3, Mth.sin(dir)).normalize().scale(speed);
            STREAKS.add(new float[] {Mth.cos(yaw) * 130, 70 + RANDOM.nextFloat() * 50, Mth.sin(yaw) * 130,
                    (float) d.x, (float) d.y, (float) d.z, 0, 10 + RANDOM.nextInt(10)});
        }
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft mc = Minecraft.getInstance();
        boolean aurora = event() == SkyEvent.AURORA && strength > 0.05F;
        if (!aurora && STREAKS.isEmpty() || mc.level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer buf = buffers.getBuffer(RenderTypes.lightning());
        if (aurora) {
            aurora(buf, pose, mc.level.getGameTime() + partial, strength);
        }
        for (float[] s : STREAKS) {
            streak(buf, pose, s, partial);
        }
        buffers.endBatch(RenderTypes.lightning());
    }

    /** Três cortinas de luz ao norte: verde, turquesa e violeta, ondulando devagar; a base brilha e o topo some. */
    private static void aurora(VertexConsumer buf, PoseStack.Pose pose, float t, float k) {
        float[][] colors = {{0.25F, 1.0F, 0.55F}, {0.2F, 0.85F, 0.9F}, {0.65F, 0.35F, 1.0F}};
        int n = 34;
        for (int r = 0; r < 3; r++) {
            float[] c = colors[r];
            for (int j = 0; j < n; j++) {
                float x0 = -170 + j * 10, x1 = x0 + 10;
                float a0 = 0.32F * k * Mth.sin(Mth.PI * j / n), a1 = 0.32F * k * Mth.sin(Mth.PI * (j + 1) / n);
                float[] p0 = curtain(r, j, t), p1 = curtain(r, j + 1, t);
                quad(buf, pose, x0, p0[1], p0[0], x1, p1[1], p1[0], p0[2], p1[2], c, a0, a1);
            }
        }
    }

    /** z, base e altura da cortina r no ponto j. */
    private static float[] curtain(int r, int j, float t) {
        float z = -95 - 22 * r + 14 * Mth.sin(j * 0.35F + t * 0.015F + r * 2);
        float base = 55 + 5 * Mth.sin(j * 0.5F + t * 0.02F + r);
        float height = 35 + 14 * Mth.sin(j * 0.21F + t * 0.012F + r * 1.3F);
        return new float[] {z, base, height};
    }

    private static void quad(VertexConsumer buf, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1,
                             float h0, float h1, float[] c, float a0, float a1) {
        float tr = c[0] * 0.6F, tg = c[1] * 0.5F;
        // as duas faces, para ver de qualquer lado
        buf.addVertex(pose, x0, y0, z0).setColor(c[0], c[1], c[2], a0);
        buf.addVertex(pose, x0, y0 + h0, z0).setColor(tr, tg, c[2], 0);
        buf.addVertex(pose, x1, y1 + h1, z1).setColor(tr, tg, c[2], 0);
        buf.addVertex(pose, x1, y1, z1).setColor(c[0], c[1], c[2], a1);
        buf.addVertex(pose, x1, y1, z1).setColor(c[0], c[1], c[2], a1);
        buf.addVertex(pose, x1, y1 + h1, z1).setColor(tr, tg, c[2], 0);
        buf.addVertex(pose, x0, y0 + h0, z0).setColor(tr, tg, c[2], 0);
        buf.addVertex(pose, x0, y0, z0).setColor(c[0], c[1], c[2], a0);
    }

    /** Uma estrela cadente: cabeça branca forte e um rastro que some, virada para a câmera. */
    private static void streak(VertexConsumer buf, PoseStack.Pose pose, float[] s, float partial) {
        float age = s[6] + partial, life = s[7];
        float a = 0.9F * Mth.sin(Mth.PI * Mth.clamp(age / life, 0, 1));
        Vec3 dir = new Vec3(s[3], s[4], s[5]);
        Vec3 head = new Vec3(s[0], s[1], s[2]).add(dir.scale(age));
        Vec3 tail = head.subtract(dir.normalize().scale(26));
        Vec3 side = head.cross(dir).normalize().scale(0.45);
        Vec3[] v = {head.add(side), tail.add(side.scale(0.2)), tail.subtract(side.scale(0.2)), head.subtract(side)};
        float[] alpha = {a, 0, 0, a};
        int[][] order = {{0, 1, 2, 3}, {3, 2, 1, 0}};
        for (int[] o : order) {
            for (int i : o) {
                buf.addVertex(pose, (float) v[i].x, (float) v[i].y, (float) v[i].z).setColor(0.85F, 0.92F, 1.0F, alpha[i]);
            }
        }
    }
}
