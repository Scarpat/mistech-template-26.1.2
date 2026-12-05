package com.mistech.mistechmod.sky;

import java.util.HashMap;
import java.util.Map;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.HerbCropBlock;
import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Os eventos do céu. Cada noite do Mundo Normal tem o seu, sorteado pela semente do mundo e pelo número da noite
 * (então dá pra prever: Astrolábio), a não ser que um ritual tenha convocado outro (Data.summoned).
 * Lua de Sangue e Lua Azul só caem em lua cheia. O evento vale enquanto estiver escuro lá fora.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public final class SkyEvents {
    /** O evento que o servidor mandou para este cliente (só vale no Mundo Normal). */
    public static volatile SkyEvent client = SkyEvent.NONE;
    private static SkyEvent lastSent = SkyEvent.NONE;
    private static final Identifier BLOOD = Identifier.fromNamespaceAndPath(Mistech.MODID, "blood_moon");

    private SkyEvents() {}

    /** O evento acontecendo agora neste mundo (NONE de dia e fora do Mundo Normal). */
    public static SkyEvent current(Level level) {
        if (level.dimension() != Level.OVERWORLD) {
            return SkyEvent.NONE;
        }
        if (level.isClientSide()) {
            return client;
        }
        return level.isDarkOutside() ? forNight((ServerLevel) level, day(level)) : SkyEvent.NONE;
    }

    /** Número do dia; a noite n vai do pôr do sol do dia n até o amanhecer seguinte. */
    public static long day(Level level) {
        return level.getOverworldClockTime() / 24000L;
    }

    public static MoonPhase moon(long night) {
        return MoonPhase.values()[(int) Math.floorMod(night, (long) MoonPhase.COUNT)];
    }

    public static SkyEvent forNight(ServerLevel level, long night) {
        SkyEvent summoned = data(level).summoned.get(night);
        if (summoned != null) {
            return summoned;
        }
        RandomSource r = RandomSource.create(level.getSeed() ^ (night * 0x9E3779B97F4A7C15L));
        r.nextFloat(); // o primeiro número de sementes vizinhas sai parecido
        float f = r.nextFloat();
        if (moon(night) == MoonPhase.FULL_MOON) {
            return f < 0.2F ? SkyEvent.BLOOD_MOON : f < 0.33F ? SkyEvent.BLUE_MOON : SkyEvent.NONE;
        }
        return f < 0.1F ? SkyEvent.METEOR_SHOWER : f < 0.25F ? SkyEvent.AURORA : SkyEvent.NONE;
    }

    /** Um ritual chama este evento para a noite dada (o Grande Círculo usa). */
    public static void summon(ServerLevel level, long night, SkyEvent event) {
        Data d = data(level);
        d.summoned.put(night, event);
        d.setDirty();
    }

    /** Frio o bastante para nevar: onde a Aurora aparece. */
    public static boolean cold(Level level, BlockPos pos) {
        return level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel());
    }

    // ----- dados: noites convocadas por ritual

    static final class Data extends SavedData {
        final Map<Long, SkyEvent> summoned = new HashMap<>();

        static final Codec<Data> CODEC = Codec.unboundedMap(Codec.STRING, SkyEvent.CODEC).xmap(m -> {
            Data d = new Data();
            m.forEach((k, v) -> d.summoned.put(Long.parseLong(k), v));
            return d;
        }, d -> {
            Map<String, SkyEvent> m = new HashMap<>();
            d.summoned.forEach((k, v) -> m.put(Long.toString(k), v));
            return m;
        });
        static final SavedDataType<Data> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(Mistech.MODID, "sky_events"), Data::new, CODEC);
    }

    private static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Data.TYPE);
    }

    // ----- sincronia com o cliente (cor do céu, aurora, estrelas cadentes, gnomos na Lua Azul)

    public record SkyPayload(SkyEvent event) implements CustomPacketPayload {
        public static final Type<SkyPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "sky_event"));
        public static final StreamCodec<ByteBuf, SkyPayload> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> new SkyPayload(SkyEvent.values()[i]), p -> p.event().ordinal());

        @Override
        public Type<SkyPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(SkyPayload.TYPE, SkyPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> client = payload.event()));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            PacketDistributor.sendToPlayer(p, new SkyPayload(current(p.level().getServer().overworld())));
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 0) {
            return;
        }
        SkyEvent now = current(level);
        if (now == lastSent) {
            return;
        }
        lastSent = now;
        PacketDistributor.sendToAllPlayers(new SkyPayload(now));
        if (now != SkyEvent.NONE) {
            for (ServerPlayer p : level.players()) {
                p.sendOverlayMessage(Component.translatable("mistech.sky." + now.getSerializedName() + ".begins"));
            }
        }
    }

    /** /mistech sky <evento>: força o evento desta noite (para testar; só operador). */
    @SubscribeEvent
    static void onCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        var root = net.minecraft.commands.Commands.literal("mistech")
                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS));
        var sky = net.minecraft.commands.Commands.literal("sky");
        for (SkyEvent e : SkyEvent.values()) {
            sky.then(net.minecraft.commands.Commands.literal(e.getSerializedName()).executes(ctx -> {
                ServerLevel overworld = ctx.getSource().getServer().overworld();
                summon(overworld, day(overworld), e);
                ctx.getSource().sendSuccess(() -> Component.translatable("mistech.sky." + e.getSerializedName()), true);
                return 1;
            }));
        }
        event.getDispatcher().register(root.then(sky));
    }

    // ----- efeitos

    /** Na Lua de Sangue, todo monstro que nasce vem mais forte, mais rápido e com mais vida. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof Monster mob) || !(event.getLevel() instanceof ServerLevel level)
                || current(level) != SkyEvent.BLOOD_MOON) {
            return;
        }
        buff(mob.getAttribute(Attributes.MAX_HEALTH), 0.5);
        buff(mob.getAttribute(Attributes.ATTACK_DAMAGE), 0.5);
        buff(mob.getAttribute(Attributes.MOVEMENT_SPEED), 0.15);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void buff(AttributeInstance attribute, double amount) {
        if (attribute != null) {
            attribute.addOrReplacePermanentModifier(new AttributeModifier(BLOOD, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    private static final EntityType<?>[] BLOOD_SPAWNS = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER};

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.isSpectator()) {
            return;
        }
        SkyEvent sky = current(level);
        if (sky == SkyEvent.NONE) {
            return;
        }
        RandomSource random = level.getRandom();
        if (player.tickCount % 20 == 0) {
            grow(level, player, sky, random);
        }
        if (sky == SkyEvent.BLOOD_MOON && player.tickCount % 200 == 0 && random.nextBoolean()) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            int dist = 16 + random.nextInt(17);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(
                    player.getX() + Mth.cos(angle) * dist, 0, player.getZ() + Mth.sin(angle) * dist));
            if (level.hasChunkAt(at) && level.getFluidState(at.below()).isEmpty()) {
                BLOOD_SPAWNS[random.nextInt(BLOOD_SPAWNS.length)].spawn(level, at, EntitySpawnReason.EVENT);
            }
        }
        if (sky == SkyEvent.METEOR_SHOWER && player.tickCount % 100 == 0 && !level.isRaining() && random.nextInt(10) == 0) {
            MeteorEntity.fall(level, player);
        }
    }

    /** Lua Azul: plantações e ervas em volta crescem bem mais rápido. Lua de Sangue: só a beladona. */
    private static void grow(ServerLevel level, Player player, SkyEvent sky, RandomSource random) {
        if (sky != SkyEvent.BLUE_MOON && sky != SkyEvent.BLOOD_MOON) {
            return;
        }
        for (int i = 0; i < 40; i++) {
            BlockPos p = player.blockPosition().offset(random.nextInt(21) - 10, random.nextInt(7) - 3, random.nextInt(21) - 10);
            BlockState s = level.getBlockState(p);
            boolean herb = s.getBlock() instanceof HerbCropBlock;
            boolean ok = sky == SkyEvent.BLUE_MOON ? herb || s.is(BlockTags.CROPS)
                    : herb && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().equals("belladonna");
            if (ok && s.isRandomlyTicking()) {
                s.randomTick(level, p, random);
            }
        }
    }
}
