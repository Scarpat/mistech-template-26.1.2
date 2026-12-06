package com.mistech.mistechmod.sky;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Uma estrela cadente que cai de verdade: risca o céu em diagonal, abre uma cratera pequena e deixa um Meteorito
 * (que dá Pó de Estrela). Desenhada como o bloco de Meteorito, grande e brilhando (MistechClient).
 */
public class MeteorEntity extends ThrowableItemProjectile {
    private static final double SPEED = 2.2;
    private static final String GENTLE = "mistech_gentle";

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Mistech.METEORITE_ITEM.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** Lança um meteoro que cai a 20-44 blocos do jogador, vindo de longe e do alto. */
    public static void fall(ServerLevel level, Player player) {
        var random = level.getRandom();
        float a = random.nextFloat() * Mth.TWO_PI, from = random.nextFloat() * Mth.TWO_PI;
        int dist = 20 + random.nextInt(25);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                BlockPos.containing(player.getX() + Mth.cos(a) * dist, 0, player.getZ() + Mth.sin(a) * dist));
        if (!level.hasChunkAt(ground)) {
            return;
        }
        aim(level, Vec3.atBottomCenterOf(ground), false);
    }

    /** Um meteorito caindo neste ponto. gentle: o estrondo não quebra blocos (Chamar a Estrela, dentro da roda). */
    public static void aim(ServerLevel level, Vec3 target, boolean gentle) {
        var random = level.getRandom();
        float from = random.nextFloat() * Mth.TWO_PI;
        Vec3 start = target.add(Mth.cos(from) * 50, 110, Mth.sin(from) * 50);
        MeteorEntity m = new MeteorEntity(Mistech.METEOR.get(), level);
        m.setPos(start);
        m.setDeltaMovement(target.subtract(start).normalize().scale(SPEED));
        if (gentle) {
            m.addTag(GENTLE);
        }
        level.addFreshEntity(m);
    }

    @Override
    public void tick() {
        super.tick();
        Level level = level();
        if (level.isClientSide()) {
            Vec3 v = getDeltaMovement();
            for (int i = 0; i < 4; i++) {
                double f = i / 4.0;
                level.addAlwaysVisibleParticle(ParticleTypes.FLAME, true, getX() - v.x * f, getY() - v.y * f, getZ() - v.z * f, 0, 0, 0);
                level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, getX() - v.x * f, getY() - v.y * f, getZ() - v.z * f, 0, 0, 0);
            }
            level.addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true, getX(), getY(), getZ(), 0, 0.02, 0);
        } else if (tickCount > 300) {
            discard();
        } else if (tickCount == 1) {
            level.playSound(null, getX(), getY() - 60, getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.AMBIENT, 6.0F, 0.5F);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = hit.getLocation();
        level.explode(this, at.x, at.y, at.z, 2.0F, entityTags().contains(GENTLE) ? Level.ExplosionInteraction.NONE : Level.ExplosionInteraction.MOB);
        BlockPos p = BlockPos.containing(at);
        for (int i = 0; i < 6 && level.getBlockState(p.below()).canBeReplaced(); i++) {
            p = p.below(); // desce até o fundo da cratera
        }
        if (level.getBlockState(p).canBeReplaced()) {
            level.setBlockAndUpdate(p, Mistech.METEORITE.get().defaultBlockState());
        }
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, 40, 0.6, 0.6, 0.6, 0.15);
        discard();
    }
}
