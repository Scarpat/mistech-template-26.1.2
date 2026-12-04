package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.stall.StallBlockEntity;
import com.mistech.mistechmod.stall.StallEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** O cardapio da Moenda: uma folha de papel que sobe do balcao. Clique nas ervas (ate 3 fazem mistura), escolha quanto e confirme. */
public class StallMenuScreen extends Screen {
    private static final int W = 176, H = 196, INK = 0xFF4A3524, SOFT = 0xFF8A7050, RED = 0xFF9A3A2A, GREEN = 0xFF3F7A35, LINE = 0xFFC9B486;
    private static final String[] STEPS = {"-10", "-1", "+1", "+10", "max"};
    private static final int[] STEP_X = {12, 38, 84, 104, 132}, STEP_W = {24, 18, 18, 26, 30};
    private static final int ORDER_Y = 80;
    private final BlockPos pos;
    private int mask, qty = 1, age;
    private boolean ordersTab, bottle;
    /** Primeira linha visivel da lista (a rodinha do mouse rola quando passa de ROWS). */
    private int scroll;
    private static final int ROWS = 7; // a oitava linha fica para as setinhas de rolar
    private static final int ROW = 14;

    /** O pedido como o servidor entende: os ingredientes e, no Bar, o recipiente. */
    private int key() {
        return mask | (bottle ? StallBlockEntity.BOTTLE : 0);
    }

    public StallMenuScreen(BlockPos pos) {
        super(Component.translatable("mistech.stall.menu"));
        this.pos = pos;
    }

    private StallBlockEntity stall() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof StallBlockEntity s ? s : null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        age++;
        StallBlockEntity s = stall();
        var player = Minecraft.getInstance().player;
        if (s == null || player == null || player.distanceToSqr(pos.getCenter()) > 64) {
            onClose();
            return;
        }
        if ((mask & StallBlockEntity.BLEND) != 0 ? s.countBlend(mask) == 0 : false) {
            mask = 0;
        }
        for (int i = 0; i < s.kinds() && (mask & StallBlockEntity.BLEND) == 0; i++) {
            if (s.count(i) == 0) {
                mask &= ~(1 << i);
            }
        }
        qty = Mth.clamp(qty, 1, max(s));
        if (age == 8) {
            play(SoundEvents.BOOK_PAGE_TURN);
        }
    }

    private int max(StallBlockEntity s) {
        return Math.max(1, Math.min(64, s.available(key())));
    }

    /** As opcoes do cardapio: cada erva (o bit dela) e cada Mistura pronta do bau (BLEND + as ervas dela). Cabem 8 linhas. */
    private static List<Integer> listed(StallBlockEntity s) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < s.kinds(); i++) {
            if (s.count(i) > 0) {
                out.add(1 << i);
            }
        }
        for (int m : s.blends()) {
            out.add(StallBlockEntity.BLEND | m);
        }
        return out;
    }

    private boolean on(int opt) {
        return (opt & StallBlockEntity.BLEND) != 0 ? mask == opt : (mask & StallBlockEntity.BLEND) == 0 && (mask & opt) != 0;
    }

    private static ItemStack optIcon(StallBlockEntity s, int opt) {
        if ((opt & StallBlockEntity.BLEND) == 0) {
            return s.icon(Integer.numberOfTrailingZeros(opt));
        }
        List<Integer> herbs = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            if ((opt & 1 << i) != 0) {
                herbs.add(i);
            }
        }
        return com.mistech.mistechmod.Mistech.withBlend(com.mistech.mistechmod.Mistech.HERB_BLEND, herbs);
    }

    private static int optCount(StallBlockEntity s, int opt) {
        return (opt & StallBlockEntity.BLEND) != 0 ? s.countBlend(opt) : s.count(Integer.numberOfTrailingZeros(opt));
    }

    private int left() {
        return (width - W) / 2;
    }

    /** O papel so sobe depois que a camera chegou perto. */
    private int top(float partial) {
        float t = Mth.clamp((age + partial - 8) / 10F, 0, 1);
        t = 1 - (1 - t) * (1 - t);
        return Math.round(Mth.lerp(t, height + 4, (height - H) / 2F));
    }

    private boolean ready(StallBlockEntity s) {
        return mask != 0 && s.available(key()) > 0 && s.getOrders().size() < StallBlockEntity.MAX_ORDERS;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        // sem fundo escuro: da para ver o gnomo em volta do papel
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        StallBlockEntity s = stall();
        if (s == null) {
            return;
        }
        int x = left(), y = top(partial);
        g.fill(x + 3, y + 3, x + W + 3, y + H + 3, 0x50000000);
        g.fill(x, y, x + W, y + H, 0xFFE0D2A8);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xFFF3E9CB);
        g.outline(x + 5, y + 5, W - 10, H - 10, LINE);
        tab(g, mouseX, mouseY, x + 10, y, Component.translatable("mistech.stall.tab_menu"), !ordersTab);
        tab(g, mouseX, mouseY, x + W / 2, y, Component.translatable("mistech.stall.tab_orders", s.getOrders().size()), ordersTab);
        if (ordersTab) {
            orders(g, s, mouseX, mouseY, x, y);
        } else {
            menu(g, s, mouseX, mouseY, x, y);
        }
    }

    private void tab(GuiGraphicsExtractor g, int mx, int my, int x, int y, Component label, boolean on) {
        int w = W / 2 - 10;
        if (on || inside(mx, my, x, y + 7, w)) {
            g.fill(x + 2, y + 21, x + w - 2, y + 23, on ? 0xFF7A5A34 : LINE);
        }
        g.text(font, label, x + w / 2 - font.width(label) / 2, y + 11, on ? INK : SOFT, false);
    }

    private void menu(GuiGraphicsExtractor g, StallBlockEntity s, int mouseX, int mouseY, int x, int y) {
        List<Integer> herbs = listed(s);
        if (herbs.isEmpty()) {
            g.textWithWordWrap(font, Component.translatable(s.bar() ? "mistech.stall.no_herbs.bar" : s.roll() ? "mistech.stall.no_herbs.roll" : "mistech.stall.no_herbs"), x + 16, y + 40, W - 32, SOFT, false);
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, herbs.size() - ROWS));
        if (scroll > 0) {
            g.text(font, "^", x + W / 2 - 2, y + 128, scroll > 0 ? SOFT : 0x00000000, false);
        }
        if (scroll + ROWS < herbs.size()) {
            g.text(font, "v", x + W / 2 + 6, y + 128, SOFT, false);
        }
        for (int r = 0; r < Math.min(ROWS, herbs.size() - scroll); r++) {
            int opt = herbs.get(r + scroll), ry = y + 26 + r * ROW;
            boolean on = on(opt);
            if (on || inside(mouseX, mouseY, x + 10, ry, W - 20) && mouseY < ry + ROW) {
                g.fill(x + 10, ry, x + W - 10, ry + ROW, on ? 0x50649A4A : 0x28806A40);
            }
            row(g, optIcon(s, opt), x, ry - 1, on ? GREEN : INK);
            String n = "x" + optCount(s, opt);
            g.text(font, n, x + W - 14 - font.width(n), ry + 4, SOFT, false);
        }
        g.fill(x + 24, y + 141, x + W - 24, y + 142, LINE);
        for (int b = 0; b < STEPS.length; b++) {
            button(g, mouseX, mouseY, x + STEP_X[b], y + 145, STEP_W[b], STEPS[b], mask != 0);
        }
        String q = String.valueOf(qty);
        g.text(font, q, x + 71 - font.width(q) / 2, y + 149, INK, false);
        button(g, mouseX, mouseY, x + W - 78, y + 164, 64,
                Component.translatable(s.bar() ? "mistech.stall.serve" : s.roll() ? "mistech.stall.roll" : Integer.bitCount(mask) > 1 ? "mistech.stall.blend" : "mistech.stall.grind").getString(), ready(s));
        if (s.wrapped()) { // xicara ou frasco (Bar), papel ou folha de tabaco (Tabacaria): clique troca; o numero e quantos tem no bau
            ItemStack v = new ItemStack(s.container(key()));
            int n = s.input().countItem(v.getItem());
            button(g, mouseX, mouseY, x + W - 100, y + 164, 18, "", true);
            g.item(v, x + W - 99, y + 164);
            g.itemDecorations(font, v, x + W - 99, y + 164, String.valueOf(n));
        }
        g.text(font, Component.translatable("mistech.stall.charge", s.getCharge()), x + 14, y + 168,
                s.getCharge() < s.cost(mask) * qty ? RED : SOFT, false);
        boolean idle = s.getPhase() == StallBlockEntity.IDLE;
        Component st = !idle ? Component.translatable("mistech.stall.working", s.getOrders().size())
                : Component.translatable(s.getOrders().isEmpty() ? "mistech.stall.free" : "mistech.stall.need_crystal");
        g.text(font, st, x + 14, y + 181, SOFT, false);
    }

    private void row(GuiGraphicsExtractor g, ItemStack icon, int x, int y, int color) {
        g.item(icon, x + 12, y);
        g.text(font, font.plainSubstrByWidth(icon.getHoverName().getString(), W - 66), x + 31, y + 4, color, false);
    }

    /** Aba dos pedidos: o que ele esta levando agora e a fila, cada um com o botao de cancelar. */
    private void orders(GuiGraphicsExtractor g, StallBlockEntity s, int mouseX, int mouseY, int x, int y) {
        int oy = y + 28;
        if (!s.getCarry().isEmpty()) {
            g.text(font, Component.translatable("mistech.stall.now"), x + 14, oy, SOFT, false);
            g.item(s.getCarry(), x + 14, oy + 11);
            String n = "x" + s.getCarry().getCount() + " " + s.getCarry().getHoverName().getString();
            g.text(font, font.plainSubstrByWidth(n, W - 50), x + 34, oy + 15, GREEN, false);
        }
        g.fill(x + 24, y + 60, x + W - 24, y + 61, LINE);
        var list = s.getOrders();
        g.text(font, Component.translatable(list.isEmpty() ? "mistech.stall.no_orders" : "mistech.stall.queue"), x + 14, y + 66, SOFT, false);
        for (int k = 0; k < list.size(); k++) {
            int ry = y + ORDER_Y + k * 24, ix = x + 12;
            for (int i = 0; i < s.kinds(); i++) {
                if (list.get(k).has(i)) {
                    g.item(s.icon(i), ix, ry);
                    ix += 17;
                }
            }
            g.text(font, "x" + list.get(k).qty(), ix + 3, ry + 4, INK, false);
            button(g, mouseX, mouseY, x + W - 68, ry, 54, Component.translatable("mistech.stall.cancel").getString(), true);
        }
    }

    private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean on) {
        g.fill(x, y, x + w, y + 16, !on ? 0xFFDDD0A8 : inside(mx, my, x, y, w) ? 0xFFB8935A : 0xFFCBAA70);
        g.outline(x, y, w, 16, on ? 0xFF7A5A34 : 0xFFBBAA80);
        String l = font.plainSubstrByWidth(label, w - 2);
        g.text(font, l, x + w / 2 - font.width(l) / 2, y + 4, on ? INK : SOFT, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w) {
        return mx >= x && mx < x + w && my >= y && my < y + 16;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        StallBlockEntity s = stall();
        if (s == null || age < 18) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = event.x(), my = event.y();
        int x = left(), y = top(0);
        for (int k = 0; k < 2; k++) {
            if (inside(mx, my, k == 0 ? x + 10 : x + W / 2, y + 7, W / 2 - 10)) {
                ordersTab = k == 1;
                play(SoundEvents.BOOK_PAGE_TURN);
                return true;
            }
        }
        if (ordersTab) {
            for (int k = 0; k < s.getOrders().size(); k++) {
                if (inside(mx, my, x + W - 68, y + ORDER_Y + k * 24, 54)) {
                    ClientPacketDistributor.sendToServer(new StallEvents.OrderPayload(pos, s.getOrders().get(k).mask(), -k - 1));
                    play(SoundEvents.UI_BUTTON_CLICK.value());
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }
        List<Integer> herbs = listed(s);
        for (int r = 0; r < Math.min(ROWS, herbs.size() - scroll); r++) {
            int bit = herbs.get(r + scroll);
            if (inside(mx, my, x + 10, y + 26 + r * ROW, W - 20) && my < y + 26 + r * ROW + ROW) {
                if ((bit & StallBlockEntity.BLEND) != 0 || (mask & StallBlockEntity.BLEND) != 0) {
                    mask = mask == bit || (bit & StallBlockEntity.BLEND) == 0 ? ((bit & StallBlockEntity.BLEND) == 0 ? bit : 0) : bit; // mistura pronta: escolhe so ela
                    qty = Mth.clamp(qty, 1, max(s));
                    play(SoundEvents.UI_BUTTON_CLICK.value());
                } else if ((mask & bit) != 0 || Integer.bitCount(mask) < 3) {
                    mask ^= bit;
                    qty = Mth.clamp(qty, 1, max(s));
                    play(SoundEvents.UI_BUTTON_CLICK.value());
                }
                return true;
            }
        }
        if (s.wrapped() && inside(mx, my, x + W - 100, y + 164, 18)) {
            bottle = !bottle;
            qty = Mth.clamp(qty, 1, max(s));
            play(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
        if (mask != 0) {
            int[] next = {qty - 10, qty - 1, qty + 1, qty == 1 ? 10 : qty + 10, 64}; // do 1, +10 vai para 10: fica de 10 em 10 redondo
            for (int b = 0; b < STEPS.length; b++) {
                if (inside(mx, my, x + STEP_X[b], y + 145, STEP_W[b])) {
                    qty = Mth.clamp(next[b], 1, max(s));
                    play(SoundEvents.UI_BUTTON_CLICK.value());
                    return true;
                }
            }
            if (ready(s) && inside(mx, my, x + W - 78, y + 164, 64)) {
                ClientPacketDistributor.sendToServer(new StallEvents.OrderPayload(pos, key(), qty));
                play(SoundEvents.UI_BUTTON_CLICK.value());
                onClose(); // a camera volta e da para ver o gnomo trabalhando
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        StallBlockEntity s = stall();
        if (s != null && !ordersTab && scrollY != 0) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, listed(s).size() - ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static void play(net.minecraft.sounds.SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }
}
