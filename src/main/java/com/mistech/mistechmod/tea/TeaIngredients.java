package com.mistech.mistechmod.tea;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ingredientes de chá: as 7 ervas (0..6, mesma ordem de Mistech.HERBS) e o cogumelo (7).
 * Erva seca, erva moída e Mistura de Ervas entram no bule; cogumelo marrom ou vermelho também.
 */
public final class TeaIngredients {
    public static final int MUSHROOM = 7;
    /** Ametista Fragmentada: com uma erva na panela, em vez de chá sai Tinta Rúnica (só no frasco de vidro). */
    public static final int AMETHYST = 8;
    private static final int AMETHYST_COLOR = 0x9A5FE0;
    private static final int MUSHROOM_COLOR = 0xA0785A;

    private TeaIngredients() {}

    /** Quais ingredientes esta pilha põe no bule (vazio se não serve). */
    public static List<Integer> of(ItemStack stack) {
        if (stack.is(Items.BROWN_MUSHROOM) || stack.is(Items.RED_MUSHROOM)) {
            return List.of(MUSHROOM);
        }
        if (stack.is(Mistech.CRUSHED_AMETHYST)) {
            return List.of(AMETHYST);
        }
        if (stack.is(Mistech.HERB_BLEND)) {
            return stack.getOrDefault(Mistech.BLEND.get(), List.of());
        }
        for (int i = 0; i < Mistech.HERBS.size(); i++) {
            Mistech.Herb h = Mistech.HERBS.get(i);
            if (stack.is(h.dried()) || stack.is(h.ground())) {
                return List.of(i);
            }
        }
        return List.of();
    }

    public static boolean valid(int i) {
        return i >= 0 && i <= AMETHYST;
    }

    public static int color(int i) {
        return i == AMETHYST ? AMETHYST_COLOR : i == MUSHROOM ? MUSHROOM_COLOR : i >= 0 && i < Mistech.HERBS.size() ? Mistech.HERBS.get(i).color() : 0xB0A080;
    }

    public static String key(int i) {
        return i == AMETHYST ? "item.mistech.crushed_amethyst" : i == MUSHROOM ? "herb.mistech.mushroom" : "herb.mistech." + Mistech.HERBS.get(i).name();
    }

    public static ItemStack icon(int i) {
        return i == AMETHYST ? new ItemStack(Mistech.CRUSHED_AMETHYST.get()) : i == MUSHROOM ? new ItemStack(Items.BROWN_MUSHROOM) : new ItemStack(Mistech.HERBS.get(i).dried().get());
    }

    /** Ametista + pelo menos uma erva = Tinta Rúnica em vez de chá. */
    public static boolean isInk(List<Integer> ingredients) {
        return ingredients.contains(AMETHYST) && ingredients.stream().anyMatch(i -> i >= 0 && i < Mistech.HERBS.size());
    }

    /** Média das cores dos ingredientes (RGB). */
    public static int average(List<Integer> ingredients) {
        if (ingredients.isEmpty()) {
            return 0xB0A080;
        }
        int r = 0, g = 0, b = 0;
        for (int i : ingredients) {
            int c = color(i);
            r += (c >> 16) & 255;
            g += (c >> 8) & 255;
            b += c & 255;
        }
        int n = ingredients.size();
        return (r / n) << 16 | (g / n) << 8 | (b / n);
    }

    /**
     * Efeitos de beber o chá. Chá de um ingrediente só é mais forte; mistura junta tudo, cada efeito mais fraco.
     * Beladona abre a Visão, mas tem risco de enjoo e veneno; o cogumelo é o caminho seguro.
     */
    public static void drink(Player player, List<Integer> ingredients) {
        int amp = ingredients.size() == 1 ? 1 : 0;
        for (int i : ingredients) {
            switch (i) {
                case 0 -> { // sálvia: limpeza
                    for (MobEffectInstance e : new ArrayList<>(player.getActiveEffects())) {
                        if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                            player.removeEffect(e.getEffect());
                        }
                    }
                }
                case 1 -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amp));
                case 2 -> { // camomila: sono — descansa como se tivesse dormido (sem fantasmas)
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, amp));
                    if (player instanceof ServerPlayer sp) {
                        sp.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                    }
                }
                case 3 -> player.addEffect(new MobEffectInstance(MobEffects.HASTE, 1200, amp));
                case 4 -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0));
                case 5 -> player.addEffect(new MobEffectInstance(MobEffects.LUCK, 2400, amp));
                case 6 -> { // beladona: visões, com risco
                    player.addEffect(new MobEffectInstance(Mistech.VISION, 2400 + amp * 1200, 0));
                    if (player.getRandom().nextFloat() < 0.4F) {
                        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
                    }
                    if (player.getRandom().nextFloat() < 0.2F) {
                        player.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                    }
                }
                case MUSHROOM -> player.addEffect(new MobEffectInstance(Mistech.VISION, 3600, 0));
                default -> { }
            }
        }
    }
}
