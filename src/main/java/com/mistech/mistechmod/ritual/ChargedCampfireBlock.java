package com.mistech.mistechmod.ritual;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fogueira carregada: uma fogueira comum que recebeu Ametista Fragmentada. Queima com fogo roxo e solta faíscas
 * de ametista; é o coração dos rituais (pronta para um ritual). Funciona como fogueira normal (cozinha, sinaliza).
 */
public class ChargedCampfireBlock extends CampfireBlock {
    public static final MapCodec<CampfireBlock> CODEC = simpleCodec(ChargedCampfireBlock::new);

    public ChargedCampfireBlock(Properties properties) {
        super(true, 1, properties);
    }

    @Override
    public MapCodec<CampfireBlock> codec() {
        return CODEC;
    }

    /** A cada segundo confere a roda em volta; pronta, acorda os totens (olhos roxos). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (RitualCircle.isReady(level, pos)) {
            RitualCircle.awaken(level, pos);
        }
        RitualCircle.tickInfusion(level, pos);
        if (!level.getBlockState(pos).is(this)) {
            return; // o ritual terminou e a fogueira voltou a ser comum
        }
        level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        RitualCircle.release(level, new net.minecraft.world.phys.AABB(pos).inflate(0.3, 1.2, 0.3)); // inclusive no fim do ritual
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    /** O Cajado de Foco vai em cima da fogueira, flutuando no fogo; mão vazia pega de volta. */
    @Override
    protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                             net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
                                                             net.minecraft.world.phys.BlockHitResult hit) {
        if (stack.isEmpty()) { // mão vazia pega o cajado de volta
            if (level instanceof ServerLevel server) {
                RitualCircle.takeFrom(server, new net.minecraft.world.phys.AABB(pos).inflate(0.3, 1.2, 0.3), player);
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (!stack.is(com.mistech.mistechmod.Mistech.FOCUS_STAFF)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server && RitualCircle.altarItems(server, new net.minecraft.world.phys.AABB(pos).inflate(0.3, 1.2, 0.3)).isEmpty()) {
            RitualCircle.floatItem(server, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, stack.copyWithCount(1));
            stack.consume(1, player);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                  net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level instanceof ServerLevel server && RitualCircle.takeFrom(server, new net.minecraft.world.phys.AABB(pos).inflate(0.3, 1.2, 0.3), player)) {
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(LIT)) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.4 + random.nextDouble() * 0.4,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0, 0.05, 0);
        }
    }
}
