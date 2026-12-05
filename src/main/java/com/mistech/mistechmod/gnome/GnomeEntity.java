package com.mistech.mistechmod.gnome;

import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.tea.CupBlock;
import com.mistech.mistechmod.tea.CupBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Gnomo: um espírito travesso da natureza. Só quem está com Visão (chá de cogumelo/beladona, baseado de cannabis)
 * consegue vê-lo (client.GnomeRenderer); sem ninguém com Visão por perto ele se desfaz num brilho.
 * Nasce em grupinhos onde a Vibe é alta (GnomeSpawner). Travessuras:
 * - pega itens largados no chão e foge com eles (larga se apanhar);
 * - bebe o chá de xícaras deixadas no chão;
 * - rouba tragadas de quem fuma perto (SmokeItem).
 * Oferenda: tabaco seco ou charuto largado perto dele vira uma dica (GnomeHints).
 */
public class GnomeEntity extends PathfinderMob {
    /** Sem jogador com Visão por perto por este tempo, o gnomo some. */
    private static final int FADE_TICKS = 100;
    private int unseen;
    private int offeringCooldown;
    /** Música por perto (tambor, flauta): o gnomo vem até quem toca e dança. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DANCING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(GnomeEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final int DANCE_TICKS = 100, HEAR_RANGE = 12;
    private int danceTicks;
    /** Pote com tabaco que esta chamando este gnomo (GlassJarBlockEntity renova enquanto o cheiro dura). */
    private @Nullable BlockPos jar;
    private int lureTicks;
    private @Nullable BlockPos musician;

    public GnomeEntity(EntityType<? extends GnomeEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DANCING, false);
    }

    public boolean isDancing() {
        return entityData.get(DANCING);
    }

    /** Alguém tocou tambor ou flauta aqui: os gnomos em volta vêm dançar (renova a cada nota). */
    public static void hearMusic(ServerLevel level, BlockPos at) {
        for (GnomeEntity g : level.getEntitiesOfClass(GnomeEntity.class, new net.minecraft.world.phys.AABB(at).inflate(HEAR_RANGE))) {
            g.danceTicks = DANCE_TICKS;
            g.musician = at.immutable();
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.6));
        goalSelector.addGoal(2, new JarGoal(this));
        goalSelector.addGoal(2, new DanceGoal(this));
        goalSelector.addGoal(2, new TakeItemGoal(this, true));   // oferenda de tabaco
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 7F, 1.1, 1.5) {
            @Override
            public boolean canUse() {
                return isCarrying() && super.canUse(); // com coisa roubada, foge de quem chega perto
            }
        });
        goalSelector.addGoal(4, new DrinkTeaGoal(this));
        goalSelector.addGoal(5, new TakeItemGoal(this, false));  // pegar qualquer coisa largada
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    public boolean isCarrying() {
        return !getMainHandItem().isEmpty();
    }

    public static boolean isOffering(ItemStack stack) {
        return stack.is(Mistech.TOBACCO.dried()) || stack.is(Mistech.CIGAR);
    }

    // ----- aparecer e sumir

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (offeringCooldown > 0) {
            offeringCooldown--;
        }
        if (danceTicks > 0) {
            danceTicks--;
        }
        if (lureTicks > 0) {
            lureTicks--;
        }
        boolean dancing = danceTicks > 0 && musician != null && distanceToSqr(Vec3.atCenterOf(musician)) < 4.5 * 4.5;
        if (dancing != isDancing()) {
            entityData.set(DANCING, dancing);
        }
        if (tickCount % 20 == 0) {
            if (isCarrying() && server.getNearestPlayer(this, 3) instanceof Player kin && GnomeClothes.fullSet(kin)) {
                dropCarried(); // reconhece um dos seus: devolve o que roubou
                giggle();
            }
            boolean seen = server.players().stream()
                    .anyMatch(p -> GnomeSpawner.sees(p) && p.distanceToSqr(this) < 48 * 48);
            unseen = seen ? 0 : unseen + 20;
            if (fades() && unseen >= FADE_TICKS) {
                poof(server);
                dropCarried();
                discard();
            }
        }
    }

    /** Some sem ninguém com Visão por perto (a Banda de Um Gnomo Só não). */
    protected boolean fades() {
        return true;
    }

    public void lure(BlockPos pos) {
        jar = pos.immutable();
        lureTicks = 30;
    }

    public void poof(ServerLevel server) {
        server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.4, getZ(), 12, 0.25, 0.3, 0.25, 0.02);
        server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.4, getZ(), 6, 0.3, 0.3, 0.3, 0);
    }

    public void giggle() {
        playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 0.6F, 1.6F + random.nextFloat() * 0.3F);
    }

    public void dropCarried() {
        if (isCarrying()) {
            spawnAtLocation((ServerLevel) level(), getMainHandItem());
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        dropCarried(); // apanhou: larga o que roubou
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        dropCarried();
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false; // quem decide é a Visão (tick)
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; // risadinhas: dá para ouvir mesmo sem ver
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ALLAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ALLAY_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.5F + random.nextFloat() * 0.3F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("OfferingCooldown", offeringCooldown);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        offeringCooldown = input.getIntOr("OfferingCooldown", 0);
    }

    // ----- travessuras

    /** Vai até um item largado no chão e pega. Oferenda (tabaco): agradece com uma dica. Outro item: foge com ele. */
    static class TakeItemGoal extends Goal {
        private final GnomeEntity gnome;
        private final boolean offering;
        private @Nullable ItemEntity target;

        TakeItemGoal(GnomeEntity gnome, boolean offering) {
            this.gnome = gnome;
            this.offering = offering;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (offering ? gnome.offeringCooldown > 0 : gnome.isCarrying() || gnome.random.nextInt(20) != 0) {
                return false;
            }
            List<ItemEntity> items = gnome.level().getEntitiesOfClass(ItemEntity.class, gnome.getBoundingBox().inflate(10, 3, 10),
                    e -> !e.hasPickUpDelay() && isOffering(e.getItem()) == offering);
            target = items.isEmpty() ? null : items.get(0);
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return target != null && target.isAlive() && !gnome.getNavigation().isDone();
        }

        @Override
        public void start() {
            if (target != null) {
                gnome.getNavigation().moveTo(target, offering ? 1.2 : 1.1);
            }
        }

        @Override
        public void tick() {
            if (target == null || !target.isAlive() || gnome.distanceToSqr(target) > 1.7) {
                return;
            }
            ServerLevel level = (ServerLevel) gnome.level();
            ItemStack stack = target.getItem();
            if (offering) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    target.discard();
                }
                gnome.offeringCooldown = 1200;
                level.sendParticles(ParticleTypes.HEART, gnome.getX(), gnome.getY() + 0.9, gnome.getZ(), 3, 0.2, 0.1, 0.2, 0);
                gnome.giggle();
                Player p = level.getNearestPlayer(gnome, 16);
                if (p != null) {
                    GnomeHints.tell(level, gnome, p);
                }
            } else {
                gnome.setItemSlot(EquipmentSlot.MAINHAND, stack.copy());
                gnome.setDropChance(EquipmentSlot.MAINHAND, 0F); // o drop é nosso (dropCarried)
                target.discard();
                gnome.giggle();
            }
            target = null;
            gnome.getNavigation().stop();
        }
    }

    /** Acha uma xícara de chá deixada no chão e bebe (a xícara fica vazia). */
    static class DrinkTeaGoal extends Goal {
        private final GnomeEntity gnome;
        private @Nullable BlockPos cup;

        DrinkTeaGoal(GnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (gnome.isCarrying() || gnome.random.nextInt(40) != 0) {
                return false;
            }
            cup = BlockPos.findClosestMatch(gnome.blockPosition(), 8, 3, p -> isTea(gnome.level().getBlockState(p))).orElse(null);
            return cup != null;
        }

        private static boolean isTea(BlockState s) {
            return s.is(Mistech.CUP) && s.getValue(CupBlock.CONTENT) == 2;
        }

        @Override
        public boolean canContinueToUse() {
            return cup != null && isTea(gnome.level().getBlockState(cup)) && !gnome.getNavigation().isDone();
        }

        @Override
        public void start() {
            if (cup != null) {
                gnome.getNavigation().moveTo(cup.getX() + 0.5, cup.getY(), cup.getZ() + 0.5, 1.0);
            }
        }

        @Override
        public void tick() {
            if (cup == null) {
                return;
            }
            gnome.getLookControl().setLookAt(Vec3.atCenterOf(cup));
            if (gnome.distanceToSqr(Vec3.atBottomCenterOf(cup)) > 2.2 || !isTea(gnome.level().getBlockState(cup))) {
                return;
            }
            ServerLevel level = (ServerLevel) gnome.level();
            level.setBlock(cup, level.getBlockState(cup).setValue(CupBlock.CONTENT, 0), 3);
            if (level.getBlockEntity(cup) instanceof CupBlockEntity be) {
                be.clearBlend();
            }
            level.playSound(null, cup, SoundEvents.GENERIC_DRINK.value(), SoundSource.NEUTRAL, 0.6F, 1.6F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, gnome.getX(), gnome.getY() + 0.8, gnome.getZ(), 5, 0.2, 0.2, 0.2, 0);
            gnome.giggle();
            cup = null;
            gnome.getNavigation().stop();
        }
    }

    /** Vai até quem está tocando; perto, para, olha para a música e dança: pulinhos e notinhas no ar. */
    /** Cheiro de tabaco no pote: vai ate ele, mesmo com gente por perto. */
    static class JarGoal extends Goal {
        private final GnomeEntity gnome;

        JarGoal(GnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return gnome.lureTicks > 0 && gnome.jar != null;
        }

        @Override
        public void tick() {
            Vec3 t = Vec3.atBottomCenterOf(gnome.jar);
            gnome.getLookControl().setLookAt(t.x, t.y + 0.4, t.z);
            gnome.getNavigation().moveTo(t.x, t.y, t.z, 1.0);
        }

        @Override
        public void stop() {
            gnome.getNavigation().stop();
        }
    }

    static class DanceGoal extends Goal {
        private final GnomeEntity gnome;

        DanceGoal(GnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return gnome.danceTicks > 0 && gnome.musician != null && !gnome.isCarrying();
        }

        @Override
        public void tick() {
            BlockPos m = gnome.musician;
            if (m == null) {
                return;
            }
            Vec3 target = Vec3.atCenterOf(m);
            gnome.getLookControl().setLookAt(target.x, target.y + 0.5, target.z);
            if (gnome.distanceToSqr(target) > 3.5 * 3.5) {
                gnome.getNavigation().moveTo(target.x, target.y, target.z, 1.2);
                return;
            }
            gnome.getNavigation().stop();
            if (gnome.onGround() && gnome.random.nextInt(8) == 0) {
                gnome.getJumpControl().jump();
            }
            if (gnome.tickCount % 12 == 0 && gnome.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.NOTE, gnome.getX(), gnome.getY() + 1.1, gnome.getZ(), 0, gnome.random.nextDouble(), 0, 0, 1);
            }
        }

        @Override
        public void stop() {
            gnome.getNavigation().stop();
        }
    }
}
