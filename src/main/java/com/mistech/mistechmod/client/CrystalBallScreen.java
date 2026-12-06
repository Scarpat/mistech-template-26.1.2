package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.sky.CrystalBallBlock;
import com.mistech.mistechmod.sky.SkyEvent;
import com.mistech.mistechmod.sky.SkyEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Visões da Bola de Cristal. A câmera se aproxima da bola até ela encher a tela; dentro dela a névoa gira, abre e mostra
 * cada visão: o céu desta noite e das duas seguintes (lua na fase certa, Lua de Sangue, Lua Azul, estrelas cadentes,
 * aurora) e, por fim, o círculo de fadas mais perto com um brilho na borda apontando para onde ele fica.
 * Tudo é pintado ponto a ponto num quadro de N x N pixels (pixel art que se mexe), sem textura.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public class CrystalBallScreen extends Screen {
    private static final int N = 64;
    private static final float INTRO = 1.4F, SCENE = 6.5F, FADE = 1.3F;
    private static @Nullable Vec3 ball, dir;
    private static float zoom, lastZoom;

    private final CrystalBallBlock.VisionPayload vision;
    private int age, lastScene = -1;

    public static void open(CrystalBallBlock.VisionPayload vision) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        ball = Vec3.atBottomCenterOf(vision.pos()).add(0, 7.5 / 16.0, 0);
        Vec3 d = mc.player.getEyePosition().subtract(ball).multiply(1, 0, 1);
        dir = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
        zoom = lastZoom = 0;
        mc.setScreen(new CrystalBallScreen(vision));
    }

    private CrystalBallScreen(CrystalBallBlock.VisionPayload vision) {
        super(Component.translatable("block.mistech.crystal_ball"));
        this.vision = vision;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        age++;
        var p = Minecraft.getInstance().player;
        if (p == null || p.distanceToSqr(Vec3.atCenterOf(vision.pos())) > 8 * 8) {
            onClose();
            return;
        }
        float t = age / 20F;
        int scene = t < INTRO ? -1 : (int) ((t - INTRO) / SCENE);
        if (scene != lastScene && scene >= 0) {
            lastScene = scene;
            chime(0.7F + (scene % scenes()) * 0.15F);
        }
    }

    private int scenes() {
        return vision.events().size() + 1; // as noites e o círculo de fadas
    }

    // ----- câmera: chega perto da bola, olhando para ela, com o campo de visão fechando (zoom)

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (ball == null) {
            return;
        }
        lastZoom = zoom;
        boolean open = Minecraft.getInstance().screen instanceof CrystalBallScreen;
        zoom = Mth.clamp(zoom + (open ? 0.05F : -0.1F), 0, 1);
        if (!open && zoom <= 0) {
            ball = null;
        }
    }

    private static float smooth(float partial) {
        float z = Mth.lerp(partial, lastZoom, zoom);
        return z * z * (3 - 2 * z);
    }

    private static Vec3 eye() {
        return ball.add(dir.scale(0.62)).add(0, 0.1, 0);
    }

    @SubscribeEvent
    static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        if (ball == null) {
            return;
        }
        Vec3 d = ball.subtract(eye());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float t = smooth((float) event.getPartialTick());
        event.setYaw(Mth.rotLerp(t, event.getYaw(), yaw));
        event.setPitch(Mth.lerp(t, event.getPitch(), pitch));
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        var p = Minecraft.getInstance().player;
        if (ball == null || p == null) {
            return;
        }
        float partial = (float) event.getPartialTick(), t = smooth(partial);
        event.getCamera().setPosition(p.getEyePosition(partial).lerp(eye(), t));
        event.setFOV(Mth.lerp(t, event.getFOV(), 50));
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        if (ball != null) {
            event.setCanceled(true);
        }
    }

    // ----- desenho

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        float z = smooth(partial);
        g.fill(0, 0, width, height, ((int) (z * 0x78)) << 24); // o mundo em volta escurece
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        float z = smooth(partial);
        if (z < 0.5F) {
            return;
        }
        float open = (z - 0.5F) * 2; // a visão acende quando a bola já encheu a tela
        float t = (age + partial) / 20F;
        int px = Math.max(2, Mth.ceil(height / (float) N)), nx = Mth.ceil(width / (float) px);
        int x0 = (width - nx * px) / 2, y0 = (height - N * px) / 2;
        float aspect = nx / (float) N;

        int scene = -1;
        float mist = 1;
        if (t >= INTRO) {
            float s = (t - INTRO) % SCENE;
            scene = (int) ((t - INTRO) / SCENE) % scenes();
            mist = s < FADE ? 1 - s / FADE : s > SCENE - FADE ? (s - (SCENE - FADE)) / FADE : 0;
            mist = mist * mist * (3 - 2 * mist);
        }
        for (int j = 0; j < N; j++) {
            int runStart = -1, runColor = 0;
            for (int i = 0; i <= nx; i++) {
                int c = i == nx ? 0 : pixel(i, j, nx, aspect, t, scene, mist, open);
                if (c != runColor || i == nx) {
                    if (runStart >= 0 && (runColor >>> 24) != 0) {
                        g.fill(x0 + runStart * px, y0 + j * px, x0 + i * px, y0 + (j + 1) * px, runColor);
                    }
                    runStart = i;
                    runColor = c;
                }
            }
        }
        if (scene >= 0) {
            int a = (int) ((1 - mist) * open * 255);
            if (a > 8) {
                Component top = Component.translatable(scene < vision.events().size() ? "mistech.ball.night." + scene : "mistech.ball.ring");
                Component bottom = label(scene);
                int ty = height - 44;
                g.text(font, top, width / 2 - font.width(top) / 2, ty, (a << 24) | 0xC8B8F0, true);
                g.text(font, bottom, width / 2 - font.width(bottom) / 2, ty + 12, (a << 24) | 0xFFFFFF, true);
            }
        }
    }

    private Component label(int scene) {
        if (scene < vision.events().size()) {
            SkyEvent e = SkyEvent.values()[vision.events().get(scene)];
            return Component.translatable("mistech.ball.event." + (e == SkyEvent.NONE ? "none" : e.getSerializedName()));
        }
        if (!vision.ring()) {
            return Component.translatable("mistech.ball.ring.none");
        }
        return Component.translatable("mistech.ball.ring.far", Math.round(Mth.sqrt(vision.dx() * vision.dx() + vision.dz() * vision.dz())));
    }

    /**
     * Cor (ARGB) do pixel (i, j) da visão, que toma a tela toda: no meio nítida, indo para as bordas se desfaz
     * em névoa e some (o mundo aparece por trás), como um sonho. A imagem ondula de leve.
     */
    private int pixel(int i, int j, int nx, float aspect, float t, int scene, float mist, float open) {
        float u = (i + 0.5F) / nx * 2 * aspect - aspect, v = (j + 0.5F) / N * 2 - 1;
        float e = Mth.sqrt(u * u / (aspect * aspect) + v * v); // 0 no centro, 1 nas bordas (elipse da tela)
        u += Mth.sin(v * 5 + t * 1.3F) * 0.012F;
        v += Mth.sin(u * 4 + t * 1.1F) * 0.01F;
        float r = Mth.clamp(e, 0, 1);
        float[] c;
        if (scene < 0) {
            c = new float[] {0.05F, 0.03F, 0.1F};
        } else if (scene < vision.events().size()) {
            c = sky(u, v, t, SkyEvent.values()[vision.events().get(scene)], SkyEvents.moon(vision.night() + scene).ordinal());
        } else {
            c = ring(u, v, t);
        }
        // névoa girando: mais forte na borda e nas trocas de visão
        float sw = t * 0.35F + r * 2.6F, cu = Mth.cos(sw) * u - Mth.sin(sw) * v, cv = Mth.sin(sw) * u + Mth.cos(sw) * v;
        float n = fbm(cu * 2.2F + t * 0.12F, cv * 2.2F - t * 0.09F);
        float m = Mth.clamp(mist * 1.25F - n * 0.35F + r * r * r * 0.55F - 0.1F, 0, 1);
        float[] fog = {0.62F + n * 0.25F, 0.52F + n * 0.2F, 0.86F + n * 0.12F};
        for (int k = 0; k < 3; k++) {
            c[k] = Mth.lerp(m, c[k], fog[k]);
        }
        // bordas do sonho: a névoa engole e o quadro some
        float edge = Mth.clamp((e - 0.55F) / 0.5F, 0, 1);
        edge = edge * edge * (3 - 2 * edge);
        float a = open * (1 - edge * (0.75F + n * 0.25F));
        return (Mth.clamp((int) (a * 15), 0, 15) * 17) << 24 | rgb(c);
    }

    /** O céu de uma noite: gradiente, estrelas piscando, a lua na fase da noite, colinas; e o que o evento traz. */
    private static float[] sky(float u, float v, float t, SkyEvent e, int phase) {
        float h = (v + 1) / 2; // 0 no alto, 1 embaixo
        float[] top, bottom;
        switch (e) {
            case BLOOD_MOON -> { top = new float[] {0.16F, 0.01F, 0.02F}; bottom = new float[] {0.45F, 0.08F, 0.06F}; }
            case BLUE_MOON -> { top = new float[] {0.03F, 0.08F, 0.25F}; bottom = new float[] {0.16F, 0.32F, 0.6F}; }
            case AURORA -> { top = new float[] {0.01F, 0.05F, 0.09F}; bottom = new float[] {0.05F, 0.15F, 0.2F}; }
            default -> { top = new float[] {0.03F, 0.04F, 0.14F}; bottom = new float[] {0.11F, 0.15F, 0.34F}; }
        }
        float[] c = {Mth.lerp(h, top[0], bottom[0]), Mth.lerp(h, top[1], bottom[1]), Mth.lerp(h, top[2], bottom[2])};
        // estrelas
        int sx = (int) ((u + 1) * 32), sy = (int) ((v + 1) * 32);
        float hs = hash(sx, sy);
        if (hs > 0.955F) {
            float tw = 0.55F + 0.45F * Mth.sin(t * 3 + hs * 40);
            for (int k = 0; k < 3; k++) {
                c[k] += tw * 0.75F;
            }
        }
        if (e == SkyEvent.AURORA) { // cortinas de luz ondulando
            for (int b = 0; b < 3; b++) {
                float y = -0.35F + b * 0.12F + 0.12F * Mth.sin(u * 3.2F + t * 0.9F + b * 1.7F);
                float k = (float) Math.exp(-Math.pow((v - y) / 0.09F, 2)) * (0.6F + 0.4F * Mth.sin(u * 9 + t * 2 + b));
                float[] col = b == 0 ? new float[] {0.2F, 1F, 0.5F} : b == 1 ? new float[] {0.1F, 0.85F, 0.8F} : new float[] {0.6F, 0.35F, 1F};
                for (int q = 0; q < 3; q++) {
                    c[q] += col[q] * k * 0.8F;
                }
            }
        }
        // lua (com a sombra da fase)
        float mu = 0.34F, mv = -0.38F, mr = 0.2F;
        float dm = Mth.sqrt((u - mu) * (u - mu) + (v - mv) * (v - mv));
        float[] moon = e == SkyEvent.BLOOD_MOON ? new float[] {1F, 0.28F, 0.2F} : e == SkyEvent.BLUE_MOON ? new float[] {0.62F, 0.8F, 1F} : new float[] {0.95F, 0.95F, 0.85F};
        if (dm < mr * 1.9F && e != SkyEvent.AURORA) { // halo
            float glow = (1 - dm / (mr * 1.9F)) * 0.35F;
            for (int k = 0; k < 3; k++) {
                c[k] += moon[k] * glow;
            }
        }
        if (dm < mr) {
            float f = phase / 8F, off = 2 * mr * Math.abs(1 - 2 * f), sign = f < 0.5F ? 1 : -1;
            boolean dark = Mth.sqrt((u - mu - sign * off) * (u - mu - sign * off) + (v - mv) * (v - mv)) < mr && phase != 0;
            float crater = hash((int) (u * 40), (int) (v * 40)) > 0.8F ? 0.85F : 1;
            for (int k = 0; k < 3; k++) {
                c[k] = dark ? c[k] * 0.5F + 0.02F : moon[k] * crater;
            }
        }
        if (e == SkyEvent.METEOR_SHOWER) { // estrelas cadentes riscando
            for (int s = 0; s < 4; s++) {
                float p = (t * 0.55F + s * 0.37F) % 1.6F;
                float hx = -0.9F + p * 1.6F + s * 0.3F - 0.4F, hy = -0.8F + p * 0.9F + s * 0.08F;
                float tx = hx - 0.45F, ty = hy - 0.25F; // cauda
                float d = seg(u, v, tx, ty, hx, hy);
                float along = Mth.clamp(((u - tx) * (hx - tx) + (v - ty) * (hy - ty)) / ((hx - tx) * (hx - tx) + (hy - ty) * (hy - ty)), 0, 1);
                float k = Mth.clamp(1 - d / 0.035F, 0, 1) * along;
                c[0] += k;
                c[1] += k * 0.9F;
                c[2] += k * 0.6F;
            }
        }
        // colinas
        float hill = 0.55F + 0.07F * Mth.sin(u * 4.1F + 1) + 0.04F * Mth.sin(u * 9.3F);
        if (v > hill) {
            float g = e == SkyEvent.BLOOD_MOON ? 0.05F : 0.02F;
            c = new float[] {g + 0.02F, 0.03F, 0.04F};
        }
        return c;
    }

    /** O círculo de fadas visto de cima: grama, oito cogumelos, pó de fada girando; um brilho na borda aponta para ele. */
    private float[] ring(float u, float v, float t) {
        if (!vision.ring()) {
            return new float[] {0.12F, 0.1F, 0.2F}; // só névoa
        }
        float g = fbm(u * 5, v * 5);
        float[] c = {0.2F + g * 0.12F, 0.42F + g * 0.2F, 0.14F + g * 0.08F};
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8 + 0.2F;
            float mx = Mth.cos(a) * 0.42F, my = Mth.sin(a) * 0.42F;
            float d = Mth.sqrt((u - mx) * (u - mx) + (v - my) * (v - my));
            if (d < 0.085F) {
                boolean spot = d < 0.03F && i % 2 == 0 || hash((int) (u * 60), (int) (v * 60)) > 0.8F && i % 2 == 0;
                c = spot ? new float[] {0.95F, 0.92F, 0.85F} : i % 2 == 0 ? new float[] {0.8F, 0.14F, 0.12F} : new float[] {0.6F, 0.42F, 0.3F};
            } else if (d < 0.11F) {
                c[0] *= 0.6F;
                c[1] *= 0.6F;
                c[2] *= 0.6F;
            }
        }
        for (int s = 0; s < 10; s++) { // pó de fada girando dentro do anel
            float a = t * (0.6F + s * 0.05F) + s * 0.63F, rr = 0.12F + 0.22F * hash(s, 7);
            float sx = Mth.cos(a) * rr, sy = Mth.sin(a) * rr + 0.04F * Mth.sin(t * 2 + s);
            float d = Mth.sqrt((u - sx) * (u - sx) + (v - sy) * (v - sy));
            float k = Mth.clamp(1 - d / 0.04F, 0, 1);
            c[0] += k * 0.9F;
            c[1] += k * 0.8F;
            c[2] += k;
        }
        // para onde fica: em cima da bola é para onde se está olhando
        Vec3 f = dir == null ? new Vec3(0, 0, -1) : dir.scale(-1);
        double rx = -f.z, rz = f.x; // a direita de quem olha
        double sx = vision.dx() * rx + vision.dz() * rz, sy = -(vision.dx() * f.x + vision.dz() * f.z);
        double len = Math.sqrt(sx * sx + sy * sy);
        if (len > 1) {
            float ax = (float) (sx / len) * 0.7F, ay = (float) (sy / len) * 0.7F;
            float d = Mth.sqrt((u - ax) * (u - ax) + (v - ay) * (v - ay));
            float pulse = 0.75F + 0.25F * Mth.sin(t * 5);
            float k = Mth.clamp(1 - d / (0.1F * pulse), 0, 1);
            c[0] += k;
            c[1] += k * 0.95F;
            c[2] += k * 0.55F;
        }
        return c;
    }

    // ----- ruído

    private static float seg(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        float h = Mth.clamp(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy), 0, 1);
        float ex = px - ax - dx * h, ey = py - ay - dy * h;
        return Mth.sqrt(ex * ex + ey * ey);
    }

    private static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }

    private static float noise(float x, float y) {
        int ix = Mth.floor(x), iy = Mth.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        return Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy), hash(ix + 1, iy)), Mth.lerp(fx, hash(ix, iy + 1), hash(ix + 1, iy + 1)));
    }

    private static float fbm(float x, float y) {
        return noise(x, y) * 0.65F + noise(x * 2.1F + 5.3F, y * 2.1F - 1.7F) * 0.35F;
    }

    /** Cor final, em degraus de 8 (pixel art, e vizinhos iguais viram um retângulo só). */
    private static int rgb(float[] c) {
        int r = Mth.clamp((int) (c[0] * 255), 0, 255) & 0xF8, g = Mth.clamp((int) (c[1] * 255), 0, 255) & 0xF8,
                b = Mth.clamp((int) (c[2] * 255), 0, 255) & 0xF8;
        return r << 16 | g << 8 | b;
    }

    private static void chime(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, pitch));
    }
}
