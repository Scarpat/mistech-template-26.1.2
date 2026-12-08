package com.mistech.mistechmod.gnome;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.HerbSpiral;
import com.mistech.mistechmod.herb.HerbSpiralBlock;
import com.mistech.mistechmod.herb.HerbSpiralBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gnomo Jardineiro: sai do Gnomo Engarrafado usado no centro da Espiral de Ervas e mora nela. Sempre visível.
 * Anda até cada canteiro com erva madura, colhe (ela rebrota) e guarda no cesto das costas; com o cesto cheio, ou sem mais nada
 * para colher, leva tudo para um baú ou barril encostado na espiral (sem baú, deixa ao lado da pedra).
 * Shift + mão vazia: volta para o pote (Gnomo Engarrafado), devolvendo o cesto.
 */
public class GardenerGnomeEntity extends GnomeEntity {
    private static final int BASKET = 32, LEASH = 10, REACH = 4;
    private @Nullable BlockPos home;
    private final List<ItemStack> basket = new ArrayList<>();

    public GardenerGnomeEntity(EntityType<? extends GardenerGnomeEntity> type, Level level) {
        super(type, level);
    }

    /** Solta um jardineiro em cima do centro da espiral. */
    public static void release(ServerLevel level, BlockPos stone) {
        GardenerGnomeEntity g = Mistech.GARDENER_GNOME.get().spawn(level, HerbSpiral.cell(stone, 0).above(), EntitySpawnReason.TRIGGERED); // no canteiro mais baixo: o pilar do centro é alto
        if (g != null) {
            g.home = stone.immutable();
            g.setPersistenceRequired();
            g.poof(level);
            g.giggle();
            level.playSound(null, stone, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
    }

    /** Os jardineiros que moram nesta pedra. */
    public static List<GardenerGnomeEntity> of(ServerLevel level, BlockPos stone) {
        return level.getEntitiesOfClass(GardenerGnomeEntity.class, new AABB(stone).inflate(LEASH + 4), g -> stone.equals(g.home));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GardenGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean fades() {
        return false;
    }

    private int carried() {
        return basket.stream().mapToInt(ItemStack::getCount).sum();
    }

    private void stash(List<ItemStack> items) {
        for (ItemStack s : items) {
            for (ItemStack b : basket) {
                if (ItemStack.isSameItemSameComponents(b, s) && b.getCount() < b.getMaxStackSize()) {
                    int move = Math.min(s.getCount(), b.getMaxStackSize() - b.getCount());
                    b.grow(move);
                    s.shrink(move);
                }
            }
            if (!s.isEmpty()) {
                basket.add(s.copy());
            }
        }
    }

    /** Um baú ou barril encostado na espiral (o mais perto da pedra). */
    private @Nullable Container chest(ServerLevel level, BlockPos[] at) {
        if (home == null) {
            return null;
        }
        for (BlockPos p : BlockPos.withinManhattan(home, REACH, 2, REACH)) {
            if (level.getBlockEntity(p) instanceof Container c && (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.CHEST)
                    || level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BARREL))) {
                at[0] = p.immutable();
                return c;
            }
        }
        return null;
    }

    /** Esvazia o cesto: no baú, ou ao lado da pedra se não há baú (ou ele encheu). */
    private void unload(ServerLevel level, @Nullable Container chest, BlockPos at) {
        for (ItemStack s : basket) {
            ItemStack left = chest == null ? s : HopperBlockEntity.addItem(null, chest, s, (Direction) null);
            if (!left.isEmpty()) {
                net.minecraft.world.level.block.Block.popResource(level, home != null ? home.above() : blockPosition(), left);
            }
        }
        basket.clear();
        swing(InteractionHand.MAIN_HAND);
        level.playSound(null, at, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.NEUTRAL, 0.7F, 1.3F);
        giggle();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || home == null || tickCount % 40 != 0) {
            return;
        }
        if (!isSpiral(server, home)) { // a espiral foi desfeita: volta para o pote
            backToJar(server, null);
        } else if (distanceToSqr(Vec3.atCenterOf(home)) > LEASH * LEASH) {
            getNavigation().stop();
            snapTo(home.getX() + 1.5, home.getY() + 1, home.getZ() + 1.5, getYRot(), getXRot());
            poof(server);
        }
    }

    private static boolean isSpiral(ServerLevel level, BlockPos home) {
        var s = level.getBlockState(home);
        return s.is(Mistech.HERB_SPIRAL) && s.getValue(HerbSpiralBlock.PART) == HerbSpiralBlock.CENTER;
    }

    private void backToJar(ServerLevel server, @Nullable Player player) {
        for (ItemStack s : basket) {
            spawnAtLocation(server, s);
        }
        basket.clear();
        ItemStack jar = new ItemStack(Mistech.BOTTLED_GNOME_ITEM.get());
        if (player == null || !player.getInventory().add(jar)) {
            spawnAtLocation(server, jar);
        }
        poof(server);
        discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level() instanceof ServerLevel server) {
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                backToJar(server, player);
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("mistech.gardener.basket", carried(), BASKET));
            giggle();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void dropCarried() {
        // o cesto não cai quando apanha; só quando morre ou volta para o pote
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack s : basket) {
            spawnAtLocation(level, s);
        }
        basket.clear();
        spawnAtLocation(level, new ItemStack(Mistech.BOTTLED_GNOME_ITEM.get()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (home != null) {
            output.store("Home", BlockPos.CODEC, home);
        }
        output.store("Basket", ItemStack.CODEC.listOf(), List.copyOf(basket));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        basket.clear();
        input.read("Basket", ItemStack.CODEC.listOf()).ifPresent(basket::addAll);
    }

    /** Colher o que está maduro; cesto cheio (ou nada mais para colher) = levar ao baú; senão, passear pela espiral. */
    static class GardenGoal extends Goal {
        private final GardenerGnomeEntity gnome;
        private @Nullable BlockPos target;
        private boolean unloading;
        private int stuck, rest;

        GardenGoal(GardenerGnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return gnome.home != null;
        }

        @Override
        public void tick() {
            if (!(gnome.level() instanceof ServerLevel level) || gnome.home == null) {
                return;
            }
            if (rest > 0) {
                rest--;
                return;
            }
            if (target == null) {
                pick(level);
                if (target == null) {
                    rest = 40;
                    if (gnome.getNavigation().isDone() && gnome.getRandom().nextInt(3) == 0) { // passeia pela espiral
                        BlockPos h = gnome.home;
                        gnome.getNavigation().moveTo(h.getX() + 0.5 + gnome.getRandom().nextInt(5) - 2, h.getY() + 1, h.getZ() + 0.5 + gnome.getRandom().nextInt(5) - 2, 0.7);
                    }
                    return;
                }
                stuck = 0;
            }
            Vec3 c = Vec3.atCenterOf(target);
            gnome.getLookControl().setLookAt(c.x, c.y, c.z);
            if (gnome.distanceToSqr(c) > 2.2 * 2.2 && ++stuck < 200) {
                if (gnome.tickCount % 10 == 0) {
                    gnome.getNavigation().moveTo(c.x, c.y, c.z, 0.9);
                }
                return;
            }
            gnome.getNavigation().stop();
            if (unloading) {
                BlockPos[] at = {target};
                gnome.unload(level, gnome.chest(level, at), target);
            } else {
                List<ItemStack> got = level.getBlockEntity(target) instanceof HerbSpiralBlockEntity bed ? bed.harvest(level) : List.of();
                if (!got.isEmpty()) {
                    gnome.swing(InteractionHand.MAIN_HAND);
                    gnome.stash(got);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, gnome.getX(), gnome.getY() + 0.8, gnome.getZ(), 3, 0.2, 0.2, 0.2, 0);
                }
            }
            target = null;
            rest = 15;
        }

        private void pick(ServerLevel level) {
            BlockPos home = gnome.home;
            if (!isSpiral(level, home)) {
                return; // espiral desfeita: espera
            }
            List<BlockPos> ripe = gnome.carried() >= BASKET ? List.of() : HerbSpiral.ripe(level, home, gnome.blockPosition());
            if (!ripe.isEmpty()) {
                target = ripe.get(0);
                unloading = false;
            } else if (gnome.carried() > 0) {
                BlockPos[] at = {home};
                gnome.chest(level, at);
                target = at[0];
                unloading = true;
            }
        }
    }
}
