package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.MortarBlockEntity;
import com.mistech.mistechmod.herb.MortarNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Modo de moagem do Pilão, no estilo "mãos à obra" (inspirado no Diegesis/Hands-On, feito do zero):
 * - a câmera vira para o pilão e dá zoom; a mão some e o socador aparece dentro da tigela;
 * - o mouse não gira mais a visão: ele move o socador dentro da tigela;
 * - cada 1/3 de volta em círculo é uma socada (o servidor confere em MortarNetwork);
 * - sai com Shift, com um novo clique direito, se afastando, largando o socador ou quando o pó fica pronto.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class GrindClient {
    private static final double STROKE_ANGLE = Math.PI * 2 / 3;
    private static final float CURSOR_SPEED = 0.025F;
    /** Quanto a cabeça do socador anda a partir do centro, em blocos: parede interna 3,5 px menos meia cabeça (1,5 px). */
    public static final float MAX_OFFSET = 1.8F / 16F;

    private static @Nullable BlockPos active;
    private static float anchorYaw, anchorPitch;
    private static float cursorX, cursorY;      // -1..1 na tela: x para a direita, y para baixo
    private static double lastAngle = Double.NaN, swirl;
    private static float zoom;                  // 0..1, transição da câmera
    private static boolean useReleased;
    private static int ticks;
    private static long lastSent;

    private GrindClient() {}

    public static void start(BlockPos pos) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || active != null) {
            return;
        }
        active = pos.immutable();
        anchorYaw = p.getYRot();
        anchorPitch = p.getXRot();
        cursorX = cursorY = 0;
        lastAngle = Double.NaN;
        swirl = 0;
        zoom = 0;
        useReleased = false;
        ticks = 0;
    }

    public static void stop() {
        active = null;
    }

    public static boolean isActiveAt(BlockPos pos) {
        return pos.equals(active);
    }

    /** Posição do socador na tigela, em blocos, relativa ao centro: {x, z} no mundo. */
    public static float[] pestleOffset() {
        if (active == null) {
            return new float[]{0, 0};
        }
        float yaw = anchorYaw * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // para frente (longe do jogador)
        float rx = -fz, rz = fx;                       // para a direita da tela
        float r = MAX_OFFSET;
        return new float[]{(rx * cursorX - fx * cursorY) * r, (rz * cursorX - fz * cursorY) * r};
    }

    // ----- mouse vira cursor; câmera olha para o pilão

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (active == null || p == null) {
            return;
        }
        float dYaw = p.getYRot() - anchorYaw, dPitch = p.getXRot() - anchorPitch;
        if (dYaw != 0 || dPitch != 0) {
            moveCursor(dYaw * CURSOR_SPEED, dPitch * CURSOR_SPEED);
            p.setYRot(anchorYaw);
            p.setXRot(anchorPitch);
            p.yRotO = anchorYaw;
            p.xRotO = anchorPitch;
        }
        Vec3 d = bowlCenter().subtract(cameraPos(p, (float) event.getPartialTick()));
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float t = smoothZoom();
        event.setYaw(Mth.rotLerp(t, event.getYaw(), yaw));
        event.setPitch(Mth.lerp(t, event.getPitch(), pitch));
    }

    /**
     * A câmera voa até um ponto acima do pilão, do lado de quem está moendo, e olha para dentro da tigela
     * (funciona com o pilão em qualquer altura). O evento de FOV roda logo depois de o jogo posicionar a câmera,
     * então é aqui que a posição é trocada (Camera.setPosition fica público pelo accesstransformer.cfg).
     */
    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (active == null || p == null) {
            return;
        }
        event.getCamera().setPosition(cameraPos(p, (float) event.getPartialTick()));
        event.setFOV(Mth.lerp(smoothZoom(), event.getFOV(), event.getFOV() * 0.85F));
    }

    private static float smoothZoom() {
        return zoom * zoom * (3 - 2 * zoom);
    }

    private static Vec3 bowlCenter() {
        return new Vec3(active.getX() + 0.5, active.getY() + 0.15, active.getZ() + 0.5);
    }

    /** Entre o olho do jogador e o ponto de vista do pilão, conforme a transição. */
    private static Vec3 cameraPos(LocalPlayer p, float partialTick) {
        Vec3 eye = p.getEyePosition(partialTick);
        Vec3 bowl = bowlCenter();
        Vec3 toPlayer = new Vec3(eye.x - bowl.x, 0, eye.z - bowl.z);
        toPlayer = toPlayer.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : toPlayer.normalize();
        Vec3 view = bowl.add(toPlayer.scale(0.45)).add(0, 0.85, 0); // um pouco ao lado, bem acima: vê o fundo
        return eye.lerp(view, smoothZoom());
    }

    private static void moveCursor(float dx, float dy) {
        cursorX += dx;
        cursorY += dy;
        float r = Mth.sqrt(cursorX * cursorX + cursorY * cursorY);
        if (r > 1) {
            cursorX /= r;
            cursorY /= r;
            r = 1;
        }
        if (r < 0.35F) {
            lastAngle = Double.NaN; // perto do centro não conta volta
            return;
        }
        double a = Math.atan2(cursorY, cursorX);
        if (!Double.isNaN(lastAngle)) {
            swirl += Math.abs(Mth.wrapDegrees((a - lastAngle) * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD;
        }
        lastAngle = a;
        while (swirl >= STROKE_ANGLE) {
            swirl -= STROKE_ANGLE;
            stroke();
        }
    }

    private static void stroke() {
        Minecraft mc = Minecraft.getInstance();
        if (active == null || mc.level == null || mc.player == null) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now - lastSent < 3) {
            return;
        }
        lastSent = now;
        ClientPacketDistributor.sendToServer(new MortarNetwork.GrindPayload(active));
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    // ----- quando sair

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (active == null) {
            return;
        }
        boolean holding = p != null && p.getMainHandItem().isEmpty(); // a mão segura o socador do próprio pilão
        boolean mortarReady = mc.level != null && mc.level.getBlockEntity(active) instanceof MortarBlockEntity m && m.hasHerbs();
        if (p == null || !holding || p.isShiftKeyDown() || p.distanceToSqr(active.getCenter()) > 25 || !mortarReady || mc.screen != null) {
            if (p != null && !mortarReady) {
                mc.gui.setOverlayMessage(Component.translatable("mistech.grind.done"), false);
            }
            stop();
            return;
        }
        zoom = Math.min(1F, zoom + 0.12F);
        if (!mc.options.keyUse.isDown()) {
            useReleased = true;
        }
        if (ticks++ % 40 == 0) {
            mc.gui.setOverlayMessage(Component.translatable("mistech.grind.hint"), false);
        }
    }

    /** No modo de moagem os cliques não quebram nem usam nada; um novo clique direito sai. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (active == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isUseItem() && useReleased) {
            stop();
        }
    }

    /** A mão some: quem aparece é o socador dentro da tigela (MortarRenderer). */
    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        if (active != null) {
            event.setCanceled(true);
        }
    }
}
