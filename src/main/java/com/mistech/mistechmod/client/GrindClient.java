package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.MortarNetwork;
import com.mistech.mistechmod.herb.WorkStation;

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
 * Modo "mãos à obra" das WorkStations (Pilão, Bule), inspirado no Diegesis/Hands-On e feito do zero:
 * - a câmera vira para o pilão e dá zoom; a mão some e o socador aparece dentro da tigela;
 * - o mouse não gira mais a visão: ele move o socador dentro da tigela;
 * - cada 1/3 de volta em círculo é uma socada (o servidor confere em MortarNetwork);
 * - sai com Shift, com um novo clique direito, se afastando, largando o socador ou quando o pó fica pronto.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class GrindClient {
    private static final double STROKE_ANGLE = Math.PI * 2 / 3;
    private static final float CURSOR_SPEED = 0.025F;

    private static @Nullable BlockPos active;
    private static float anchorYaw, anchorPitch;
    private static float cursorX, cursorY;      // -1..1 na tela: x para a direita, y para baixo
    private static double lastAngle = Double.NaN, swirl;
    private static float zoom;                  // 0..1, transição da câmera
    private static boolean useReleased;
    private static int ticks;
    private static long lastSent;
    private static boolean attackHeld;
    private static int lastHitSide;
    private static long lastHitTime = -100;
    private static boolean holdAfterExit;      // saiu segurando o botão esquerdo: ignora até soltar
    private static boolean dragging;            // modo de arrastar (esteira): segurando a ponta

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
        dragging = false;
        ticks = 0;
    }

    public static void stop() {
        if (active != null && Minecraft.getInstance().options.keyAttack.isDown()) {
            holdAfterExit = true; // ainda segurando o esquerdo: não quebrar a esteira ao sair
        }
        active = null;
    }

    /** Partícula em cima da estação ativa (fumaça da fogueira, vapor): o ParticleEngineMixin descarta. */
    public static boolean blocksParticleAt(Vec3 p) {
        if (active == null) {
            return false;
        }
        double dx = p.x - (active.getX() + 0.5), dz = p.z - (active.getZ() + 0.5), dy = p.y - active.getY();
        return dx * dx + dz * dz < 1.6 && dy > -1.5 && dy < 3.5;
    }

    public static boolean isActiveAt(BlockPos pos) {
        return pos.equals(active);
    }

    /** Posição da ferramenta (socador, colher), em blocos, relativa ao centro: {x, z} no mundo. */
    public static float[] toolOffset(float reach) {
        if (active == null) {
            return new float[]{0, 0};
        }
        float yaw = anchorYaw * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // para frente (longe do jogador)
        float rx = -fz, rz = fx;                       // para a direita da tela
        float r = reach;
        return new float[]{(rx * cursorX - fx * cursorY) * r, (rz * cursorX - fz * cursorY) * r};
    }

    /** Modo de arrastar: segurando a ponta do papel agora. */
    public static boolean isDragging() {
        return active != null && dragging;
    }

    /** Seletor (modo de pontos): coluna à esquerda da área de trabalho, no cursor da tela (WorkStation.selectorX). */
    public static final float SELECTOR_X = -1.35F;

    public static float selectorY(int i, int n) {
        return n <= 1 ? 0F : -0.8F + i * 1.6F / (n - 1);
    }

    /** Modo de arrastar: cursor (a mão) sobre a esteira, -1..1; y = 1 perto do jogador, -1 longe. */
    public static float cursorX() {
        return cursorX;
    }

    public static float cursorY() {
        return cursorY;
    }

    /** A ponta da esquerda do papel, onde se pega para enrolar. */
    public static boolean onGrabSpot() {
        return cursorX < -0.5F && Math.abs(cursorY) < 0.45F;
    }

    /** Para onde o jogador olhava ao começar (graus), para virar a esteira de frente para ele. */
    public static float anchorYaw() {
        return anchorYaw;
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

    private static @Nullable WorkStation station() {
        Minecraft mc = Minecraft.getInstance();
        return active != null && mc.level != null && mc.level.getBlockEntity(active) instanceof WorkStation s ? s : null;
    }

    private static Vec3 bowlCenter() {
        WorkStation s = station();
        return new Vec3(active.getX() + 0.5, active.getY() + (s == null ? 0.15 : s.workSurfaceY()), active.getZ() + 0.5);
    }

    /** Entre o olho do jogador e o ponto de vista do pilão, conforme a transição. */
    private static Vec3 cameraPos(LocalPlayer p, float partialTick) {
        Vec3 eye = p.getEyePosition(partialTick);
        Vec3 bowl = bowlCenter();
        Vec3 toPlayer = new Vec3(eye.x - bowl.x, 0, eye.z - bowl.z);
        toPlayer = toPlayer.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : toPlayer.normalize();
        WorkStation st = station();
        if (st != null && st.viewSide() != null) {
            toPlayer = Vec3.atLowerCornerOf(st.viewSide().getUnitVec3i()); // de frente para a face
        }
        float back = st == null ? 0.45F : st.cameraBack(), up = st == null ? 0.85F : st.cameraHeight();
        Vec3 view = bowl.add(toPlayer.scale(back)).add(0, up, 0); // pilão: um pouco ao lado, bem acima (vê o fundo); tambor: mais de lado
        return eye.lerp(view, smoothZoom());
    }

    private static void moveCursor(float dx, float dy) {
        WorkStation st = station();
        if (st != null && st.clickMode()) {
            return; // tambor: o mouse não faz nada, só os cliques
        }
        if (st != null && st.pointMode()) {
            // a ferramenta anda livre pela face; com seletor, dá para ir até a coluna dele, à esquerda
            cursorX = Mth.clamp(cursorX + dx, st.selectorSize() > 0 ? st.selectorX() - 0.25F : -1F, 1F);
            cursorY = Mth.clamp(cursorY + dy, -1F, 1F);
            return;
        }
        if (st != null && st.dragMode()) {
            // a mão anda livre sobre a esteira; segurando a ponta, só da esquerda para a direita (o rolinho vai junto)
            cursorX = Mth.clamp(cursorX + dx, -1F, 1F);
            if (!dragging) {
                cursorY = Mth.clamp(cursorY + dy, -1F, 1F);
            }
            if (dragging && cursorX >= 0.9F) {
                dragging = false; // chegou na ponta da direita: solta; para a próxima, pegar de novo na da esquerda
                stroke();
            }
            return;
        }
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

    /** Uma batida no tambor (sem limite no cliente: o servidor confere o ritmo). */
    private static void hit(int side) {
        Minecraft mc = Minecraft.getInstance();
        if (active == null || mc.player == null) {
            return;
        }
        ClientPacketDistributor.sendToServer(new MortarNetwork.GrindPayload(active, side));
        lastHitSide = side;
        lastHitTime = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** Último lado batido no tambor e quando (para a baqueta descer na hora, sem esperar o servidor). */
    public static int lastHitSide() {
        return lastHitSide;
    }

    public static long lastHitTime() {
        return lastHitTime;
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
        ClientPacketDistributor.sendToServer(new MortarNetwork.GrindPayload(active, 0));
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    // ----- quando sair

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (holdAfterExit && !mc.options.keyAttack.isDown()) {
            holdAfterExit = false;
        }
        if (active == null) {
            return;
        }
        WorkStation st = station();
        if (st == null && ticks < 10 && p != null) {
            ticks++; // a tora acabou de virar entalhe no servidor: espera a entidade do bloco chegar
            return;
        }
        boolean holding = p != null && st != null && st.canHold(p.getMainHandItem()); // a mão segura a ferramenta da estação
        boolean ready = st != null && st.canWork();
        if (p == null || !holding || p.isShiftKeyDown() || p.distanceToSqr(active.getCenter()) > 25 || !ready || mc.screen != null) {
            if (p != null && st != null && !ready) {
                mc.gui.setOverlayMessage(st.doneMessage(), false);
            }
            stop();
            return;
        }
        zoom = Math.min(1F, zoom + 0.12F);
        if (!mc.options.keyUse.isDown()) {
            useReleased = true;
        }
        if (st.dragMode()) {
            boolean wasDragging = dragging;
            boolean down = mc.options.keyAttack.isDown();
            if (down && !attackHeld) {
                if (onGrabSpot()) {
                    dragging = true; // pegou na ponta da esquerda
                    cursorY = 0;
                } else {
                    mc.gui.setOverlayMessage(Component.translatable("mistech.roll.miss"), false);
                    ticks = 1; // a dica normal volta daqui a pouco
                }
            } else if (!down) {
                dragging = false;
            }
            attackHeld = down;
            if (wasDragging != dragging) {
                ticks = 0; // a dica muda na hora: "pegue a ponta" / "arraste para frente"
            }
            if (ticks++ % 30 == 0) {
                mc.gui.setOverlayMessage(Component.translatable(st.hintKey() + (dragging ? ".drag" : ".grab")), false);
            }
            return;
        }
        if (ticks++ % 40 == 0) {
            mc.gui.setOverlayMessage(st.hint(), false);
        }
    }

    /** No modo de moagem os cliques não quebram nem usam nada; um novo clique direito sai. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (active == null && holdAfterExit && event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (active == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        WorkStation st = station();
        if (st != null && st.pointMode() && event.isAttack()) {
            int n = st.selectorSize();
            for (int i = 0; i < n; i++) {
                if (Math.abs(cursorX - st.selectorX()) < 0.22F && Math.abs(cursorY - selectorY(i, n)) < 0.18F) {
                    hit(10 + i); // escolheu uma opção do seletor
                    ticks = 0;
                    return;
                }
            }
            float[] t = st.target();
            if (t != null && Math.abs(cursorX - t[0]) < 0.25F && Math.abs(cursorY - t[1]) < 0.25F) {
                hit(0); // a faca em cima do ponto marcado: entalha
            } else {
                Minecraft.getInstance().gui.setOverlayMessage(Component.translatable(st.missKey()), false);
                ticks = 1;
            }
            return;
        }
        if (st != null && st.clickMode()) {
            // tambor: esquerdo e direito são as duas batidas (sair só com Shift ou se afastando)
            if (event.isAttack() || (event.isUseItem() && useReleased)) { // o clique que abriu o modo não conta
                hit(event.isAttack() ? 0 : 1);
            }
            return;
        }
        if (event.isUseItem() && useReleased) {
            stop();
        }
    }

    /** Entalhe: a rodinha do mouse troca o animal (só antes do primeiro golpe), sem trocar o item da mão. */
    @SubscribeEvent
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        WorkStation st = station();
        if (active == null || st == null || !st.pointMode() || event.getScrollDeltaY() == 0) {
            return;
        }
        event.setCanceled(true);
        hit(event.getScrollDeltaY() > 0 ? 3 : 2);
        ticks = 0; // mostra o novo nome logo
    }

    /** A mão some: quem aparece é o socador dentro da tigela (MortarRenderer). */
    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        if (active != null) {
            event.setCanceled(true);
        }
    }
}
