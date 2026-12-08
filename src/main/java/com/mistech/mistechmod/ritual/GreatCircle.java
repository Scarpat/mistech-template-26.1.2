package com.mistech.mistechmod.ritual;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.google.common.base.Suppliers;
import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.IncenseHolderBlock;
import com.mistech.mistechmod.sky.SkyEvent;
import com.mistech.mistechmod.sky.SkyEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * O Grande Círculo: a roda do ritual, só que com 8 totens e 4 incensos acesos, e em cima de cada totem uma oferenda.
 * As 8 oferendas certas + 32 notas (pelo menos 8 de tambor e 8 de flauta) convocam um evento do céu para esta noite.
 * Toda convocação pede Pó de Estrela e Ametista Fragmentada.
 */
public final class GreatCircle {
    public static final int TOTEMS = 8, INCENSES = 4, NOTES = 32, BOTH = 8;

    private GreatCircle() {}

    /** As oferendas de cada evento (uma por totem). */
    public static final Supplier<Map<SkyEvent, List<Item>>> OFFERINGS = Suppliers.memoize(() -> {
        Item dust = Mistech.STAR_DUST.get(), amethyst = Mistech.CRUSHED_AMETHYST.get();
        Map<SkyEvent, List<Item>> m = new LinkedHashMap<>();
        m.put(SkyEvent.BLOOD_MOON, List.of(dust, amethyst, Mistech.BELLADONNA.product().get(), Mistech.BELLADONNA.product().get(),
                Items.ROTTEN_FLESH, Items.BONE, Items.SPIDER_EYE, Items.REDSTONE));
        m.put(SkyEvent.BLUE_MOON, List.of(dust, amethyst, Items.LAPIS_LAZULI, Items.LAPIS_LAZULI, Mistech.LAVENDER.product().get(),
                Mistech.TUNED_CRYSTAL.get(), Items.PRISMARINE_SHARD, Items.GLOW_BERRIES));
        m.put(SkyEvent.METEOR_SHOWER, List.of(dust, amethyst, dust, dust, Items.GLOWSTONE_DUST, Items.FIRE_CHARGE, Items.FEATHER,
                Items.GOLD_INGOT));
        m.put(SkyEvent.AURORA, List.of(dust, amethyst, Items.SNOWBALL, Items.PACKED_ICE, Items.PRISMARINE_CRYSTALS, Items.GLOW_INK_SAC,
                Mistech.ROSEMARY.product().get(), Mistech.SAGE.product().get()));
        return m;
    });

    /** Notas que o Grande Círculo pede: 32, cada Coruja tira 2 (mínimo 16). */
    static int notes(int owls) {
        return Math.max(16, NOTES - 2 * owls);
    }

    /**
     * O evento que os altares em volta oferecem, se a roda é grande (8 totens, 4 incensos acesos)
     * e as 8 oferendas batem exatamente com uma das listas. used recebe as oferendas.
     */
    static SkyEvent offered(ServerLevel level, BlockPos fire, List<ItemEntity> used) {
        int r = RitualCircle.RADIUS, totems = 0, incense = 0;
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-r, -2, -r), fire.offset(r, 3, r))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM)) {
                totems++;
            } else if (b.is(Mistech.INCENSE_HOLDER) && b.getValue(IncenseHolderBlock.LIT)) {
                incense++;
            }
        }
        if (totems < TOTEMS || incense < INCENSES) {
            return null;
        }
        List<ItemEntity> altars = RitualCircle.altarItems(level, new AABB(fire).inflate(r, 3, r)).stream()
                .filter(e -> !e.getItem().is(Mistech.FOCUS_STAFF)).toList();
        Map<Item, Integer> have = new HashMap<>();
        altars.forEach(e -> have.merge(e.getItem().getItem(), 1, Integer::sum));
        for (Map.Entry<SkyEvent, List<Item>> e : OFFERINGS.get().entrySet()) {
            Map<Item, Integer> want = new HashMap<>();
            e.getValue().forEach(i -> want.merge(i, 1, Integer::sum));
            if (want.equals(have)) {
                used.addAll(altars);
                return e.getKey();
            }
        }
        return null;
    }

    /**
     * Por que o Grande Círculo não fecha, quando há oferendas nos totens (null se não há nenhuma):
     * totens ou incensos de menos, ou o que falta e o que sobra em relação à lista mais parecida.
     */
    static net.minecraft.network.chat.Component problem(ServerLevel level, BlockPos fire) {
        int r = RitualCircle.RADIUS, totems = 0, incense = 0;
        List<ItemEntity> altars = RitualCircle.altarItems(level, new AABB(fire).inflate(r, 3, r)).stream()
                .filter(e -> !e.getItem().is(Mistech.FOCUS_STAFF)).toList();
        if (altars.isEmpty() || altars.stream().allMatch(e -> e.getItem().is(net.minecraft.world.item.Items.AMETHYST_BLOCK))) {
            return null; // só Blocos de Ametista nos totens: é o Despertar da Geoda, não o Grande Círculo
        }
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-r, -2, -r), fire.offset(r, 3, r))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM)) {
                totems++;
            } else if (b.is(Mistech.INCENSE_HOLDER) && b.getValue(IncenseHolderBlock.LIT)) {
                incense++;
            }
        }
        if (totems < TOTEMS || incense < INCENSES) {
            return net.minecraft.network.chat.Component.translatable("mistech.ritual.great.circle", totems, TOTEMS, incense, INCENSES);
        }
        List<Item> have = new ArrayList<>(altars.stream().map(e -> e.getItem().getItem()).toList());
        List<Item> bestMissing = null, bestExtra = null;
        for (List<Item> want : OFFERINGS.get().values()) {
            List<Item> missing = new ArrayList<>(want), extra = new ArrayList<>();
            for (Item i : have) {
                if (!missing.remove(i)) {
                    extra.add(i);
                }
            }
            if (bestMissing == null || missing.size() + extra.size() < bestMissing.size() + bestExtra.size()) {
                bestMissing = missing;
                bestExtra = extra;
            }
        }
        return net.minecraft.network.chat.Component.translatable("mistech.ritual.great.offer", names(bestMissing), names(bestExtra));
    }

    private static net.minecraft.network.chat.Component names(List<Item> items) {
        net.minecraft.network.chat.MutableComponent c = net.minecraft.network.chat.Component.empty();
        if (items.isEmpty()) {
            return c.append("-");
        }
        for (int i = 0; i < items.size(); i++) {
            c.append(i == 0 ? net.minecraft.network.chat.Component.empty() : net.minecraft.network.chat.Component.literal(", "))
                    .append(items.get(i).getDefaultInstance().getHoverName());
        }
        return c;
    }

    /** As oferendas sobem em rastros de luz para a fogueira, cai um raio e o céu desta noite muda. */
    static void perform(ServerLevel level, BlockPos fire, SkyEvent event, List<ItemEntity> used) {
        Vec3 center = Vec3.atCenterOf(fire).add(0, 0.6, 0);
        for (ItemEntity e : new ArrayList<>(used)) {
            Vec3 from = e.position();
            for (int i = 0; i <= 12; i++) {
                Vec3 p = from.lerp(center, i / 12.0).add(0, Math.sin(Math.PI * i / 12.0) * 1.5, 0);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            e.discard();
        }
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(center.x, fire.getY(), center.z);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y + 2, center.z, 200, 1.5, 4, 1.5, 0.2);
        SkyEvents.summon(level, SkyEvents.day(level), event);
    }
}
