package com.mistech.mistechmod.client;

import java.util.Arrays;

import com.mistech.mistechmod.gnome.BandGnomeEntity;
import com.mistech.mistechmod.gnome.BandNetwork;
import com.mistech.mistechmod.ritual.GreatCircle;
import com.mistech.mistechmod.ritual.RitualCircle;
import com.mistech.mistechmod.ritual.RitualCircle.Instrument;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Menu da Banda de Um Gnomo Só: quantas notas de cada instrumento ele toca, e qual ritual isso vira. */
public class BandScreen extends Screen {
    private static final int W = 176, H = 222, ROW = 20, TOP = 70, INK = 0xFF4A3524, SOFT = 0xFF8A7050,
            GREEN = 0xFF3F7A35, LINE = 0xFFC9B486;
    private final BandNetwork.OpenPayload plan;
    private final int[] n = new int[Instrument.values().length];

    public static void open(BandNetwork.OpenPayload plan) {
        Minecraft.getInstance().setScreen(new BandScreen(plan));
    }

    private BandScreen(BandNetwork.OpenPayload plan) {
        super(Component.translatable("item.mistech.one_gnome_band"));
        this.plan = plan;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getEntity(plan.entity()) instanceof BandGnomeEntity g)
                || g.distanceToSqr(mc.player) > 10 * 10) {
            onClose();
        }
    }

    private int total() {
        return Arrays.stream(n).sum();
    }

    private boolean ready() {
        if (plan.mode() == 1) {
            return total() >= plan.need() && n[Instrument.DRUM.ordinal()] >= GreatCircle.BOTH && n[Instrument.FLUTE.ordinal()] >= GreatCircle.BOTH;
        }
        return total() >= plan.need();
    }

    private Component ritual() {
        if (plan.mode() == 1) {
            return Component.translatable("mistech.band.r.great", GreatCircle.BOTH);
        } else if (plan.mode() == 2) {
            return Component.translatable("mistech.band.r.staff");
        }
        return Component.translatable(total() == 0 ? "mistech.band.r.none" : "mistech.band.r." + RitualCircle.ritualFor(n, plan.both()));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        // sem fundo escuro: dá para ver a roda e o gnomo
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        int x = left(), y = top();
        g.fill(x + 3, y + 3, x + W + 3, y + H + 3, 0x50000000);
        g.fill(x, y, x + W, y + H, 0xFFE0D2A8);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xFFF3E9CB);
        g.outline(x + 5, y + 5, W - 10, H - 10, LINE);
        g.text(font, title, x + W / 2 - font.width(title) / 2, y + 12, INK, false);
        Component notes = Component.translatable("mistech.band.notes", total(), plan.need());
        g.text(font, notes, x + W / 2 - font.width(notes) / 2, y + 26, total() >= plan.need() ? GREEN : SOFT, false);
        g.textWithWordWrap(font, ritual(), x + 14, y + 37, W - 28, ready() ? GREEN : SOFT, false);
        g.fill(x + 24, y + TOP - 3, x + W - 24, y + TOP - 2, LINE);
        Instrument[] all = Instrument.values();
        for (int i = 0; i < all.length; i++) {
            int ry = y + TOP + i * ROW;
            ItemStack icon = BandGnomeEntity.icon(all[i]);
            g.item(icon, x + 12, ry);
            g.text(font, font.plainSubstrByWidth(icon.getHoverName().getString(), W - 110), x + 31, ry + 4, n[i] > 0 ? INK : SOFT, false);
            button(g, mouseX, mouseY, x + W - 70, ry, 16, "-", n[i] > 0);
            String c = String.valueOf(n[i]);
            g.text(font, c, x + W - 42 - font.width(c) / 2, ry + 4, INK, false);
            button(g, mouseX, mouseY, x + W - 30, ry, 16, "+", n[i] < 64);
        }
        button(g, mouseX, mouseY, x + W / 2 - 40, y + H - 26, 80, Component.translatable("mistech.band.play").getString(), ready());
    }

    private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean on) {
        g.fill(x, y, x + w, y + 16, !on ? 0xFFDDD0A8 : inside(mx, my, x, y, w) ? 0xFFB8935A : 0xFFCBAA70);
        g.outline(x, y, w, 16, on ? 0xFF7A5A34 : 0xFFBBAA80);
        g.text(font, label, x + w / 2 - font.width(label) / 2, y + 4, on ? INK : SOFT, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w) {
        return mx >= x && mx < x + w && my >= y && my < y + 16;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int x = left(), y = top(), step = event.hasShiftDown() ? 5 : 1;
        for (int i = 0; i < n.length; i++) {
            int ry = y + TOP + i * ROW;
            if (inside(mx, my, x + W - 70, ry, 16) || inside(mx, my, x + W - 30, ry, 16)) {
                n[i] = Mth.clamp(n[i] + (mx < x + W - 40 ? -step : step), 0, 64);
                play();
                return true;
            }
        }
        if (ready() && inside(mx, my, x + W / 2 - 40, y + H - 26, 80)) {
            ClientPacketDistributor.sendToServer(new BandNetwork.PlayPayload(plan.entity(), Arrays.stream(n).boxed().toList()));
            play();
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void play() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
    }
}
