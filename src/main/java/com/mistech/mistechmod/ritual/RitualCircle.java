package com.mistech.mistechmod.ritual;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.ArrayList;

import com.mistech.mistechmod.rune.FocusStaffItem;
import com.mistech.mistechmod.rune.RuneType;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.IncenseHolderBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A roda do ritual: Fogueira Carregada acesa, pelo menos 4 totens e 2 incensos acesos a até 6 blocos dela.
 * Pronta, os olhos dos totens brilham em roxo (TotemBlock.AWAKE). Tocar instrumentos perto conduz o ritual:
 * 16 notas no total; só tambor = Chuva, só flauta = Crescimento, os dois (4+ de cada) = Sintonia.
 * No fim a fogueira gasta a carga e volta a ser comum.
 * Com o Cajado de Foco em cima da fogueira, o ritual é outro: os totens são altares (itens flutuando em cima deles,
 * ALTAR_TAG); se oferecem Papel Rúnico + os materiais da runa + Ametista Fragmentada, no fim das notas os itens voam
 * para o cajado e a runa entra nele (INFUSE_TICKS depois, no tick da fogueira).
 */
public final class RitualCircle {
    public static final int RADIUS = 6;
    public static final int TOTEMS = 4, INCENSES = 2;
    private static final int NOTES = 16, BOTH = 4, TIMEOUT = 200;

    /** Tambor e flauta; Pau de Chuva, Tigela Tibetana, Chocalho e Didgeridoo (InstrumentItem / SingingBowlBlock). */
    public enum Instrument { DRUM, FLUTE, RAIN_STICK, BOWL, RATTLE, DIDGERIDOO }

    /** Quanto já foi tocado em cada roda (só na memória: se o servidor reinicia, o ritual recomeça). */
    private record Key(ServerLevel level, BlockPos pos) {}

    private static final class Progress {
        final int[] n = new int[Instrument.values().length];

        int get(Instrument i) {
            return n[i.ordinal()];
        }
        long last;
    }

    private static final Map<Key, Progress> PROGRESS = new HashMap<>();

    /**
     * O que os totens da roda fazem, conforme o animal (cada totem conta):
     * Coruja: 2 notas a menos (minimo 6). Aguia: os itens do altar voam mais rapido para o cajado.
     * Lobo: a Sintonia pede 1 nota a menos de cada instrumento. Urso: 25% de a fogueira continuar carregada.
     * Serpente: o Crescimento alcanca 2 blocos a mais.
     */
    private record Spirits(int owl, int eagle, int wolf, int bear, int serpent) {
        int notes() {
            return Math.max(6, NOTES - 2 * owl);
        }

        int infuse() {
            return Math.max(16, INFUSE_TICKS - 8 * eagle);
        }

        int both() {
            return Math.max(1, BOTH - wolf);
        }
    }

    private static Spirits spirits(ServerLevel level, BlockPos fire) {
        int[] n = new int[TotemDesign.values().length];
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM)) {
                n[b.getValue(TotemBlock.ANIMAL).ordinal()]++;
            }
        }
        return new Spirits(n[TotemDesign.OWL.ordinal()], n[TotemDesign.EAGLE.ordinal()], n[TotemDesign.WOLF.ordinal()],
                n[TotemDesign.BEAR.ordinal()], n[TotemDesign.SERPENT.ordinal()]);
    }

    public static final String ALTAR_TAG = "mistech_altar";
    private static final int INFUSE_TICKS = 40;

    private record Infusion(List<UUID> items, UUID staff, RuneType rune, long end, int bears) {}

    private static final Map<Key, Infusion> INFUSING = new HashMap<>();

    /** Um item parado no ar, sem gravidade, que ninguém pega andando por cima: o que está num altar. */
    public static ItemEntity floatItem(ServerLevel level, double x, double y, double z, ItemStack stack) {
        ItemEntity e = new ItemEntity(level, x, y, z, stack, 0, 0, 0);
        e.setNoGravity(true);
        e.setNeverPickUp();
        e.setUnlimitedLifetime();
        e.addTag(ALTAR_TAG);
        level.addFreshEntity(e);
        return e;
    }

    public static List<ItemEntity> altarItems(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(ItemEntity.class, box, e -> e.entityTags().contains(ALTAR_TAG));
    }

    /** O altar sumiu (totem quebrado, fogueira apagada ou trocada): o que estava em cima cai como item comum. */
    public static void release(ServerLevel level, AABB box) {
        for (ItemEntity e : altarItems(level, box)) {
            e.removeTag(ALTAR_TAG);
            e.setNoGravity(false);
            e.setDefaultPickUpDelay();
        }
    }

    /** Botão direito num altar (totem ou fogueira) sem nada na mão: devolve o que está em cima. */
    public static boolean takeFrom(ServerLevel level, AABB box, Player player) {
        List<ItemEntity> on = altarItems(level, box);
        if (on.isEmpty()) {
            return false;
        }
        for (Infusion inf : INFUSING.values()) {
            if (inf.items().contains(on.get(0).getUUID()) || inf.staff().equals(on.get(0).getUUID())) {
                return true; // já está indo para o cajado
            }
        }
        ItemStack s = on.get(0).getItem().copy();
        on.get(0).discard();
        if (!player.getInventory().add(s)) {
            player.drop(s, false);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
        return true;
    }

    private static AABB onFire(BlockPos fire) {
        return new AABB(fire).inflate(0.3, 1.2, 0.3);
    }

    /** A runa que os altares em volta oferecem (Papel Rúnico dela + os materiais dela + Ametista Fragmentada). */
    private static RuneType offered(List<ItemEntity> altars, List<ItemEntity> used) {
        for (RuneType r : RuneType.values()) {
            List<ItemEntity> pick = new ArrayList<>();
            ItemEntity paper = altars.stream().filter(e -> e.getItem().is(Mistech.RUNE_PAPER)
                    && r.getSerializedName().equals(e.getItem().get(Mistech.RUNE.get()))).findFirst().orElse(null);
            if (paper == null) {
                continue;
            }
            pick.add(paper);
            List<net.minecraft.world.item.Item> want = new ArrayList<>(List.of(r.materials()));
            want.add(Mistech.CRUSHED_AMETHYST.get());
            boolean ok = true;
            for (net.minecraft.world.item.Item w : want) {
                ItemEntity m = altars.stream().filter(e -> e.getItem().is(w) && !pick.contains(e)).findFirst().orElse(null);
                if (m == null) {
                    ok = false;
                    break;
                }
                pick.add(m);
            }
            if (ok) {
                used.addAll(pick);
                return r;
            }
        }
        return null;
    }

    /** Tick da Fogueira Carregada: termina a infusão quando os itens chegam ao cajado. */
    public static void tickInfusion(ServerLevel level, BlockPos fire) {
        Key key = new Key(level, fire);
        Infusion inf = INFUSING.get(key);
        if (inf == null) {
            return;
        }
        level.sendParticles(ParticleTypes.ENCHANT, fire.getX() + 0.5, fire.getY() + 1.2, fire.getZ() + 0.5, 30, 0.8, 0.6, 0.8, 0.6);
        if (level.getGameTime() < inf.end()) {
            return;
        }
        INFUSING.remove(key);
        for (UUID id : inf.items()) {
            if (level.getEntity(id) instanceof ItemEntity e) {
                e.discard();
            }
        }
        if (level.getEntity(inf.staff()) instanceof ItemEntity staff) {
            ItemStack s = staff.getItem().copy();
            FocusStaffItem.bind(s, inf.rune());
            staff.setItem(s);
        }
        finish(level, fire, "staff", inf.bears());
    }

    private RitualCircle() {}

    public static boolean isReady(ServerLevel level, BlockPos fire) {
        BlockState s = level.getBlockState(fire);
        if (!s.is(Mistech.CHARGED_CAMPFIRE) || !s.getValue(CampfireBlock.LIT)) {
            return false;
        }
        int totems = 0, incense = 0;
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM)) {
                totems++;
            } else if (b.is(Mistech.INCENSE_HOLDER) && b.getValue(IncenseHolderBlock.LIT)) {
                incense++;
            }
        }
        return totems >= TOTEMS && incense >= INCENSES;
    }

    /** Acende os olhos dos totens em volta (eles se apagam sozinhos quando a roda desfaz: TotemBlock.tick). */
    public static void awaken(ServerLevel level, BlockPos fire) {
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM) && !b.getValue(TotemBlock.AWAKE)) {
                BlockPos at = p.immutable();
                level.setBlock(at, b.setValue(TotemBlock.AWAKE, true), 3);
                level.scheduleTick(at, b.getBlock(), TotemBlock.CHECK_TICKS);
                level.sendParticles(ParticleTypes.WITCH, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
                level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
        }
    }

    /** Uma roda pronta perto desta posição. */
    public static Optional<BlockPos> readyNear(ServerLevel level, BlockPos pos) {
        return BlockPos.findClosestMatch(pos, RADIUS + 2, 3, p -> level.getBlockState(p).is(Mistech.CHARGED_CAMPFIRE) && isReady(level, p));
    }

    /** Uma nota (flauta) ou batida (tambor) perto de uma roda pronta. */
    public static void instrument(ServerLevel level, BlockPos at, Instrument kind, Player player) {
        Optional<BlockPos> found = readyNear(level, at);
        if (found.isEmpty()) {
            return;
        }
        BlockPos fire = found.get().immutable();
        Key key = new Key(level, fire);
        if (INFUSING.containsKey(key)) {
            return;
        }
        Progress pr = PROGRESS.computeIfAbsent(key, k -> new Progress());
        long now = level.getGameTime();
        if (now - pr.last > TIMEOUT) {
            java.util.Arrays.fill(pr.n, 0);
        }
        pr.last = now;
        pr.n[kind.ordinal()]++;
        int total = java.util.Arrays.stream(pr.n).sum();
        Spirits sp = spirits(level, fire);
        List<ItemEntity> staff = altarItems(level, onFire(fire)).stream().filter(e -> e.getItem().is(Mistech.FOCUS_STAFF)).toList();
        List<ItemEntity> offering = new ArrayList<>();
        com.mistech.mistechmod.sky.SkyEvent summon = staff.isEmpty() ? GreatCircle.offered(level, fire, offering) : null;
        int need = summon != null ? GreatCircle.notes(sp.owl()) : sp.notes();
        // tem oferenda nos totens mas o Grande Círculo não fecha: diz o que falta e não deixa virar um ritual comum
        Component problem = summon == null && staff.isEmpty() ? GreatCircle.problem(level, fire) : null;
        if (problem != null) {
            player.sendOverlayMessage(problem);
            if (total >= need) {
                PROGRESS.remove(key);
            }
            return;
        }
        if (total == 1) { // primeira nota: diz quantas a roda pede, com a ajuda dos totens
            player.sendOverlayMessage(Component.translatable(summon != null ? "mistech.ritual.great.notes" : "mistech.ritual.notes", need));
        }
        level.sendParticles(ParticleTypes.NOTE, fire.getX() + 0.5, fire.getY() + 1.2 + total * 0.05, fire.getZ() + 0.5,
                0, total / 24.0, 0, 0, 1);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, fire.getX() + 0.5, fire.getY() + 0.6, fire.getZ() + 0.5, 4 + total, 0.3, 0.4, 0.3, 0.05);
        if (total < need) {
            return;
        }
        if (summon != null) { // Grande Círculo: convoca o evento do céu
            if (pr.get(Instrument.DRUM) < GreatCircle.BOTH || pr.get(Instrument.FLUTE) < GreatCircle.BOTH) {
                player.sendOverlayMessage(Component.translatable("mistech.ritual.great.both", GreatCircle.BOTH, GreatCircle.BOTH));
                return; // continua tocando até os dois instrumentos chegarem lá
            }
            PROGRESS.remove(key);
            GreatCircle.perform(level, fire, summon, offering);
            finish(level, fire, "great." + summon.getSerializedName(), sp.bear());
            return;
        }
        if (!staff.isEmpty()) { // ritual do cajado: os itens dos altares voam para ele
            PROGRESS.remove(key);
            List<ItemEntity> used = new ArrayList<>();
            RuneType rune = offered(altarItems(level, new AABB(fire).inflate(RADIUS, 3, RADIUS)).stream()
                    .filter(e -> !e.getItem().is(Mistech.FOCUS_STAFF)).toList(), used);
            if (rune == null) {
                player.sendOverlayMessage(Component.translatable("mistech.ritual.staff.no_offer"));
                return;
            }
            ItemEntity target = staff.get(0);
            for (ItemEntity e : used) {
                // atrito do ar 0.98 por tick: (1 - 0.98^40) / 0.02 = 27.7, chega perto do cajado em uns 40 ticks
                e.setDeltaMovement(target.position().subtract(e.position()).scale(0.02 / (1 - Math.pow(0.98, sp.infuse()))));
                level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 0.2, e.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            }
            INFUSING.put(key, new Infusion(used.stream().map(ItemEntity::getUUID).toList(), target.getUUID(), rune, now + sp.infuse(), sp.bear()));
            level.playSound(null, fire, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1F, 1.4F);
            return;
        }
        String ritual = ritualFor(pr.n, sp.both());
        String sky = skyRitual(level, fire, player);
        if (sky != null) {
            finish(level, fire, sky, sp.bear());
            PROGRESS.remove(key);
            return;
        }
        if (ritual.equals("attune") && !attune(level, fire)) {
            player.sendOverlayMessage(Component.translatable("mistech.ritual.attune.no_crystal"));
            return; // a roda continua tocando; jogue a ametista e toque de novo
        }
        if (ritual.equals("geode") && !geode(level, fire)) {
            player.sendOverlayMessage(Component.translatable("mistech.ritual.geode.missing"));
            return; // a roda continua tocando; ponha os blocos e o cristal e toque de novo
        }
        if (ritual.equals("rain")) {
            boolean raining = level.isRaining();
            level.getServer().setWeatherParameters(raining ? 12000 : 0, raining ? 0 : 6000, !raining, false);
            level.playSound(null, fire, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.6F, 1.2F);
        } else if (ritual.equals("growth")) {
            grow(level, fire, RADIUS + 2 * sp.serpent());
        } else if (ritual.equals("thunder")) {
            level.getServer().setWeatherParameters(0, 6000, true, true);
            level.playSound(null, fire, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 1.2F, 0.8F);
            // um raio de verdade cai no Pote de Vidro mais perto, se houver: vira Raio Engarrafado
            BlockPos.findClosestMatch(fire, RADIUS + 2, 3, p -> level.getBlockState(p).is(Mistech.GLASS_JAR)).ifPresent(jar -> {
                net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level,
                        net.minecraft.world.entity.EntitySpawnReason.EVENT);
                if (bolt != null) {
                    bolt.snapTo(jar.getX() + 0.5, jar.getY() + 1, jar.getZ() + 0.5);
                    level.addFreshEntity(bolt);
                }
            });
        } else if (ritual.equals("calm")) {
            level.getServer().setWeatherParameters(24000, 0, false, false);
            Wards.add(level, fire, Wards.Kind.CALM, 24000);
        } else if (ritual.equals("ward")) {
            long t = level.getOverworldClockTime() % 24000L;
            Wards.add(level, fire, Wards.Kind.WARD, 24000 - t); // até o próximo amanhecer
        } else if (ritual.equals("earth")) {
            float a = level.getRandom().nextFloat() * net.minecraft.util.Mth.TWO_PI;
            com.mistech.mistechmod.vibe.FairyRing.ring(level, fire.getX() + Math.round(net.minecraft.util.Mth.cos(a) * 5),
                    fire.getZ() + Math.round(net.minecraft.util.Mth.sin(a) * 5));
        }
        finish(level, fire, ritual, sp.bear());
        PROGRESS.remove(key);
    }

    /** Qual ritual comum estas notas fazem (n por Instrument.ordinal; both = quanto a Sintonia pede de cada). */
    public static String ritualFor(int[] n, int both) {
        int total = java.util.Arrays.stream(n).sum();
        int drum = n[Instrument.DRUM.ordinal()], flute = n[Instrument.FLUTE.ordinal()];
        if (n[Instrument.RAIN_STICK.ordinal()] >= 4 && drum >= 4) {
            return "thunder"; // pau de chuva + tambor
        } else if (n[Instrument.BOWL.ordinal()] >= 4 && n[Instrument.DIDGERIDOO.ordinal()] >= 4) {
            return "geode"; // tigela + didgeridoo: Despertar da Geoda
        } else if (n[Instrument.BOWL.ordinal()] * 2 >= total) {
            return "calm";
        } else if (n[Instrument.RATTLE.ordinal()] * 2 >= total) {
            return "ward";
        } else if (n[Instrument.DIDGERIDOO.ordinal()] * 2 >= total) {
            return "earth";
        }
        return drum >= both && flute >= both ? "attune" : drum >= flute ? "rain" : "growth";
    }

    /** O que a roda pede agora, para o menu da Banda de Um Gnomo Só: {notas, modo (0 comum, 1 Grande Círculo, 2 cajado), Sintonia}. */
    public static int[] plan(ServerLevel level, BlockPos fire) {
        Spirits sp = spirits(level, fire);
        if (!altarItems(level, onFire(fire)).stream().filter(e -> e.getItem().is(Mistech.FOCUS_STAFF)).toList().isEmpty()) {
            return new int[] {sp.notes(), 2, sp.both()};
        }
        boolean great = GreatCircle.offered(level, fire, new ArrayList<>()) != null;
        return new int[] {great ? GreatCircle.notes(sp.owl()) : sp.notes(), great ? 1 : 0, sp.both()};
    }

    /** Desejos da Lua Azul: o que é jogado na fogueira escolhe o efeito, por 3 dias, para quem está na roda. */
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> wish(ItemStack s) {
        if (s.is(Items.GLOW_BERRIES)) return net.minecraft.world.effect.MobEffects.NIGHT_VISION;
        if (s.is(Items.FEATHER)) return net.minecraft.world.effect.MobEffects.SLOW_FALLING;
        if (s.is(Items.SUGAR)) return net.minecraft.world.effect.MobEffects.SPEED;
        if (s.is(Items.RABBIT_FOOT)) return net.minecraft.world.effect.MobEffects.JUMP_BOOST;
        if (s.is(Items.GOLD_INGOT)) return net.minecraft.world.effect.MobEffects.LUCK;
        if (s.is(Items.PRISMARINE_CRYSTALS)) return net.minecraft.world.effect.MobEffects.WATER_BREATHING;
        if (s.is(Items.GOLDEN_APPLE)) return net.minecraft.world.effect.MobEffects.HEALTH_BOOST;
        if (s.is(Items.EMERALD)) return net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE;
        return null;
    }

    /**
     * Rituais do céu: só na noite do evento, com a oferenda jogada na fogueira (como a ametista da Sintonia).
     * Chuva de Meteoros + Pó de Estrela: Chamar a Estrela, um meteorito cai dentro da roda sem quebrar nada.
     * Lua de Sangue + Bagas de Beladona: Pacto, quem toca perde metade da vida e ganha Força II, Resistência,
     * Velocidade e Pressa por um dia. Lua Azul + um desejo (wish): o efeito por 3 dias para todos na roda.
     */
    private static String skyRitual(ServerLevel level, BlockPos fire, Player player) {
        com.mistech.mistechmod.sky.SkyEvent ev = com.mistech.mistechmod.sky.SkyEvents.current(level);
        if (ev == com.mistech.mistechmod.sky.SkyEvent.NONE || ev == com.mistech.mistechmod.sky.SkyEvent.AURORA) {
            return null;
        }
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(fire).inflate(0.6, 1, 0.6), e -> !e.entityTags().contains(ALTAR_TAG))) {
            ItemStack s = e.getItem();
            var wish = wish(s);
            String r = ev == com.mistech.mistechmod.sky.SkyEvent.METEOR_SHOWER && s.is(Mistech.STAR_DUST) ? "star"
                    : ev == com.mistech.mistechmod.sky.SkyEvent.BLOOD_MOON && s.is(Mistech.BELLADONNA.product()) ? "pact"
                    : ev == com.mistech.mistechmod.sky.SkyEvent.BLUE_MOON && wish != null ? "wish" : null;
            if (r == null) {
                continue;
            }
            s.shrink(1);
            if (s.isEmpty()) {
                e.discard();
            }
            int day = 24000;
            if (r.equals("star")) {
                float a = level.getRandom().nextFloat() * net.minecraft.util.Mth.TWO_PI;
                BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        fire.offset(Math.round(net.minecraft.util.Mth.cos(a) * 3), 0, Math.round(net.minecraft.util.Mth.sin(a) * 3)));
                com.mistech.mistechmod.sky.MeteorEntity.aim(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(ground), true);
            } else if (r.equals("pact")) {
                player.hurtServer(level, level.damageSources().magic(), player.getHealth() / 2);
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, day, 1));
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, day, 0));
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, day, 0));
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HASTE, day, 0));
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY() + 1, player.getZ(), 12, 0.4, 0.5, 0.4, 0.1);
            } else {
                for (Player p : level.getEntitiesOfClass(Player.class, new AABB(fire).inflate(RADIUS + 2))) {
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(wish, 3 * day, wish == net.minecraft.world.effect.MobEffects.HEALTH_BOOST ? 1 : 0));
                }
            }
            return r;
        }
        return null;
    }

    /** Sintonia: fragmentos de ametista jogados na fogueira viram Cristal Sintonizado. */
    private static boolean attune(ServerLevel level, BlockPos fire) {
        List<ItemEntity> shards = level.getEntitiesOfClass(ItemEntity.class, new AABB(fire).inflate(0.6, 1, 0.6),
                e -> e.getItem().is(Items.AMETHYST_SHARD));
        for (ItemEntity e : shards) {
            int twice = com.mistech.mistechmod.sky.SkyEvents.current(level) == com.mistech.mistechmod.sky.SkyEvent.BLUE_MOON ? 2 : 1;
            e.setItem(new ItemStack(Mistech.TUNED_CRYSTAL.get(), e.getItem().getCount() * twice)); // Lua Azul: o dobro
        }
        return !shards.isEmpty();
    }

    /**
     * Despertar da Geoda: cada Cristal Sintonizado jogado na fogueira desperta um Bloco de Ametista da roda,
     * do mais perto para o mais longe, que vira Ametista Brotante. Só gasta o cristal que usou.
     */
    private static boolean geode(ServerLevel level, BlockPos fire) {
        List<ItemEntity> crystals = level.getEntitiesOfClass(ItemEntity.class, new AABB(fire).inflate(0.6, 1, 0.6),
                e -> e.getItem().is(Mistech.TUNED_CRYSTAL) && !e.entityTags().contains(ALTAR_TAG));
        int have = crystals.stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (have == 0) {
            return false;
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            if (level.getBlockState(p).is(Blocks.AMETHYST_BLOCK)) {
                blocks.add(p.immutable());
            }
        }
        if (blocks.isEmpty()) {
            return false;
        }
        blocks.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(fire)));
        int n = Math.min(have, blocks.size());
        for (int i = 0; i < n; i++) {
            BlockPos p = blocks.get(i);
            level.setBlock(p, Blocks.BUDDING_AMETHYST.defaultBlockState(), 3);
            level.sendParticles(ParticleTypes.WITCH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 25, 0.45, 0.45, 0.45, 0.05);
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 8, 0.2, 0.3, 0.2, 0.03);
            level.playSound(null, p, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
            level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.2F);
        }
        int left = n;
        for (ItemEntity e : crystals) {
            int take = Math.min(left, e.getItem().getCount());
            e.getItem().shrink(take);
            if (e.getItem().isEmpty()) {
                e.discard();
            }
            left -= take;
            if (left == 0) {
                break;
            }
        }
        return true;
    }

    /** Crescimento: tudo que aceita farinha de osso em volta cresce de uma vez (duas aplicações; grama não). */
    private static void grow(ServerLevel level, BlockPos fire, int r) {
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-r, -2, -r), fire.offset(r, 3, r))) {
            for (int i = 0; i < 2; i++) {
                BlockState b = level.getBlockState(p);
                if (b.getBlock() instanceof BonemealableBlock bm && !b.is(Blocks.GRASS_BLOCK) && bm.isValidBonemealTarget(level, p, b)) {
                    bm.performBonemeal(level, level.getRandom(), p.immutable(), b);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0);
                }
            }
        }
    }

    /** A fogueira gasta a carga e volta a ser comum; brilho, som e o nome do ritual na tela. */
    private static void finish(ServerLevel level, BlockPos fire, String ritual, int bears) {
        BlockState s = level.getBlockState(fire);
        boolean kept = level.getRandom().nextFloat() < 0.25F * bears; // o urso segura o fogo roxo
        if (kept) {
            for (Player p : level.getEntitiesOfClass(Player.class, new AABB(fire).inflate(16))) {
                p.sendOverlayMessage(Component.translatable("mistech.ritual.bear"));
            }
        }
        if (!kept) level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState()
                .setValue(CampfireBlock.FACING, s.getValue(CampfireBlock.FACING))
                .setValue(CampfireBlock.LIT, true), 3);
        level.sendParticles(ParticleTypes.END_ROD, fire.getX() + 0.5, fire.getY() + 1, fire.getZ() + 0.5, 50, 0.6, 1.2, 0.6, 0.1);
        level.sendParticles(ParticleTypes.WITCH, fire.getX() + 0.5, fire.getY() + 1, fire.getZ() + 0.5, 40, 2.5, 0.8, 2.5, 0.1);
        level.playSound(null, fire, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.3F);
        level.playSound(null, fire, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.9F);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(fire).inflate(16))) {
            p.sendOverlayMessage(Component.translatable("mistech.ritual." + ritual + ".done"));
        }
    }
}
