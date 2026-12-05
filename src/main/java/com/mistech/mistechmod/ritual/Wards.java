package com.mistech.mistechmod.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * O que um ritual deixa no lugar por um tempo, em volta da fogueira:
 * Calma (Tigela Tibetana): +20 de Vibe a até 16 blocos por um dia.
 * Proteção (Chocalho): até o amanhecer, nenhum monstro nasce a até 24 blocos e os que entram são empurrados pra fora.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public final class Wards {
    public static final int CALM_RADIUS = 16, CALM_VIBE = 20, WARD_RADIUS = 24;

    private Wards() {}

    public enum Kind implements StringRepresentable {
        CALM, WARD;

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    record Zone(Kind kind, BlockPos pos, long until) {
        static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
                Kind.CODEC.fieldOf("kind").forGetter(Zone::kind),
                BlockPos.CODEC.fieldOf("pos").forGetter(Zone::pos),
                Codec.LONG.fieldOf("until").forGetter(Zone::until)).apply(i, Zone::new));
    }

    static final class Data extends SavedData {
        final List<Zone> zones = new ArrayList<>();

        static final Codec<Data> CODEC = Zone.CODEC.listOf().fieldOf("zones").codec().xmap(l -> {
            Data d = new Data();
            d.zones.addAll(l);
            return d;
        }, d -> d.zones);
        static final SavedDataType<Data> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "wards"), Data::new, CODEC);
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data.TYPE);
    }

    public static void add(ServerLevel level, BlockPos pos, Kind kind, long ticks) {
        Data d = data(level);
        d.zones.add(new Zone(kind, pos.immutable(), level.getGameTime() + ticks));
        d.setDirty();
    }

    /** Há uma zona deste tipo ativa cobrindo a posição. */
    public static boolean active(Level level, BlockPos pos, Kind kind) {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        int r = kind == Kind.CALM ? CALM_RADIUS : WARD_RADIUS;
        long now = level.getGameTime();
        for (Zone z : data(server).zones) {
            if (z.kind() == kind && z.until() > now && z.pos().closerThan(pos, r)) {
                return true;
            }
        }
        return false;
    }

    /** Proteção: monstros não nascem dentro. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof Monster && event.getLevel() instanceof ServerLevel level
                && active(level, event.getEntity().blockPosition(), Kind.WARD)) {
            event.setCanceled(true);
        }
    }

    /** A cada segundo: zonas vencidas somem; os monstros dentro da Proteção são empurrados pra fora. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) {
            return;
        }
        Data d = data(level);
        if (d.zones.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (d.zones.removeIf(z -> z.until() <= now)) {
            d.setDirty();
        }
        for (Zone z : d.zones) {
            if (z.kind() != Kind.WARD || !level.hasChunkAt(z.pos())) {
                continue;
            }
            Vec3 c = Vec3.atCenterOf(z.pos());
            for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(z.pos()).inflate(WARD_RADIUS))) {
                Vec3 away = m.position().subtract(c).multiply(1, 0, 1);
                if (away.lengthSqr() < WARD_RADIUS * WARD_RADIUS) {
                    away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
                    m.push(away.x * 0.8, 0.25, away.z * 0.8);
                    m.hurtMarked = true;
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, m.getX(), m.getY() + 1, m.getZ(), 4, 0.3, 0.4, 0.3, 0.05);
                }
            }
        }
    }
}
