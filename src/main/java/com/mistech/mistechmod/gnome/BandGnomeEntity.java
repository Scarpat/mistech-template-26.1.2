package com.mistech.mistechmod.gnome;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.ritual.RitualCircle;
import com.mistech.mistechmod.ritual.RitualCircle.Instrument;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Banda de Um Gnomo Só: um gnomo familiar, de quem o colocou no chão. Sempre visível (não precisa de Visão), segue o dono
 * e, se há uma roda de ritual pronta perto, fica ao lado da fogueira. Clique nele com a roda pronta: abre o menu
 * (client.BandScreen) para escolher quantas notas de cada instrumento; ele toca o ritual no lugar do dono.
 * Shift + mão vazia: volta a ser item.
 */
public class BandGnomeEntity extends GnomeEntity {
    private static final int GAP = 6, TELEPORT = 20;
    private @Nullable UUID owner;
    private final int[] queue = new int[Instrument.values().length];
    private int next, cooldown;
    private @Nullable BlockPos fire;

    public BandGnomeEntity(EntityType<? extends BandGnomeEntity> type, Level level) {
        super(type, level);
    }

    /** O item que cada instrumento mostra na mão do gnomo (e no menu). */
    public static ItemStack icon(Instrument kind) {
        return new ItemStack(switch (kind) {
            case DRUM -> Mistech.DRUM_ITEM.get();
            case FLUTE -> Mistech.FLUTE.get();
            case RAIN_STICK -> Mistech.RAIN_STICK.get();
            case BOWL -> Mistech.SINGING_BOWL_ITEM.get();
            case RATTLE -> Mistech.RATTLE.get();
            case DIDGERIDOO -> Mistech.DIDGERIDOO.get();
        });
    }

    private static SoundEvent sound(Instrument kind) {
        return switch (kind) {
            case DRUM -> SoundEvents.NOTE_BLOCK_BASEDRUM.value();
            case FLUTE -> SoundEvents.NOTE_BLOCK_FLUTE.value();
            case RAIN_STICK -> SoundEvents.BRUSH_GRAVEL;
            case BOWL -> SoundEvents.NOTE_BLOCK_BELL.value();
            case RATTLE -> SoundEvents.NOTE_BLOCK_HAT.value();
            case DIDGERIDOO -> SoundEvents.NOTE_BLOCK_DIDGERIDOO.value();
        };
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FamiliarGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean fades() {
        return false;
    }

    @Override
    public void dropCarried() {
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // o instrumento na mão é só de enfeite
    }

    public @Nullable Player owner() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    public boolean playing() {
        for (int n : queue) {
            if (n > 0) {
                return true;
            }
        }
        return false;
    }

    /** O dono escolheu no menu: quantas notas de cada (Instrument.ordinal). */
    public void start(List<Integer> counts) {
        for (int i = 0; i < queue.length && i < counts.size(); i++) {
            queue[i] = Math.clamp(counts.get(i), 0, 64);
        }
        cooldown = 10;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        Player p = owner();
        if (tickCount % 20 == 0) {
            fire = RitualCircle.readyNear(server, p != null && p.distanceToSqr(this) < 16 * 16 ? p.blockPosition() : blockPosition())
                    .map(BlockPos::immutable).orElse(null);
        }
        if (!playing()) {
            return;
        }
        if (p == null || fire == null || RitualCircle.readyNear(server, blockPosition()).isEmpty()) {
            java.util.Arrays.fill(queue, 0); // a roda desfez (ou o ritual acabou): para de tocar
            dropCarried();
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        Instrument[] all = Instrument.values();
        for (int k = 0; k < all.length; k++) { // um de cada vez, revezando os instrumentos
            int i = (next + k) % all.length;
            if (queue[i] > 0) {
                queue[i]--;
                next = i + 1;
                play(server, all[i], p);
                break;
            }
        }
        cooldown = GAP;
        if (!playing()) {
            cooldown = 0;
            dropCarried();
        }
    }

    private void play(ServerLevel server, Instrument kind, Player p) {
        setItemSlot(EquipmentSlot.MAINHAND, icon(kind));
        swing(InteractionHand.MAIN_HAND);
        server.playSound(null, getX(), getY(), getZ(), sound(kind), SoundSource.RECORDS, 0.9F, 0.8F + random.nextFloat() * 0.6F);
        hearMusic(server, blockPosition()); // ele mesmo dança
        RitualCircle.instrument(server, blockPosition(), kind, p);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || owner != null && !owner.equals(player.getUUID())) {
            return InteractionResult.PASS;
        }
        if (!(level() instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) { // de volta para o pote
            player.getInventory().add(new ItemStack(Mistech.ONE_GNOME_BAND.get()));
            poof(server);
            discard();
            return InteractionResult.SUCCESS;
        }
        Optional<BlockPos> f = RitualCircle.readyNear(server, blockPosition());
        if (f.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("mistech.band.no_ritual"));
        } else if (player instanceof ServerPlayer sp) {
            int[] plan = RitualCircle.plan(server, f.get());
            PacketDistributor.sendToPlayer(sp, new BandNetwork.OpenPayload(getId(), plan[0], plan[1], plan[2]));
        }
        giggle();
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        spawnAtLocation(level, new ItemStack(Mistech.ONE_GNOME_BAND.get()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (owner != null) {
            output.putString("Owner", owner.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        owner = input.getString("Owner").map(UUID::fromString).orElse(null);
    }

    /** Com a roda pronta: fica ao lado da fogueira (parado enquanto toca). Sem ela: segue o dono, e se ficar longe aparece do lado. */
    static class FamiliarGoal extends Goal {
        private final BandGnomeEntity gnome;

        FamiliarGoal(BandGnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public void tick() {
            BlockPos f = gnome.fire;
            if (f != null) {
                Vec3 c = Vec3.atBottomCenterOf(f);
                if (gnome.playing()) {
                    gnome.getNavigation().stop();
                    gnome.getLookControl().setLookAt(c.x, c.y + 0.5, c.z);
                    return;
                }
                Vec3 away = gnome.position().subtract(c).multiply(1, 0, 1);
                Vec3 spot = c.add(away.lengthSqr() < 0.01 ? new Vec3(2.5, 0, 0) : away.normalize().scale(2.5));
                if (gnome.distanceToSqr(spot) > 1.5 && gnome.tickCount % 10 == 0) {
                    gnome.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.1);
                }
                return;
            }
            Player p = gnome.owner();
            if (p == null || p.level() != gnome.level()) {
                return;
            }
            double d = gnome.distanceToSqr(p);
            if (d > TELEPORT * TELEPORT && p.onGround()) {
                gnome.getNavigation().stop();
                gnome.snapTo(p.getX(), p.getY(), p.getZ(), gnome.getYRot(), gnome.getXRot());
                if (gnome.level() instanceof ServerLevel s) {
                    gnome.poof(s);
                }
            } else if (d > 3.5 * 3.5) {
                if (gnome.tickCount % 10 == 0) {
                    gnome.getNavigation().moveTo(p, 1.25);
                }
            } else {
                gnome.getNavigation().stop();
            }
        }
    }

    /** O item: o Gnomo Engarrafado com os instrumentos em volta. Usar num bloco solta o gnomo, que passa a ser seu. */
    public static class BandItem extends Item {
        public BandItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (ctx.getLevel() instanceof ServerLevel server) {
                BandGnomeEntity g = Mistech.BAND_GNOME.get().spawn(server, ctx.getClickedPos().relative(ctx.getClickedFace()), EntitySpawnReason.SPAWN_ITEM_USE);
                if (g != null) {
                    if (ctx.getPlayer() != null) {
                        g.owner = ctx.getPlayer().getUUID();
                    }
                    g.setPersistenceRequired();
                    g.poof(server);
                    g.giggle();
                    ctx.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}
