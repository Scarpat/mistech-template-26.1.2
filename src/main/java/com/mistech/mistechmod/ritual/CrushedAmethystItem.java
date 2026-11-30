package com.mistech.mistechmod.ritual;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ametista Fragmentada (fragmento de ametista moído no pilão). Botão direito numa fogueira acesa: um estouro de
 * brilho e ela passa a queimar com fogo roxo (Fogueira Carregada), pronta para um ritual.
 */
public class CrushedAmethystItem extends Item {
    public CrushedAmethystItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.CAMPFIRE) || !state.getValue(CampfireBlock.LIT)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (server.getBlockEntity(pos) instanceof CampfireBlockEntity fire) {
                Containers.dropContents(server, pos, fire.getItems()); // a comida que estava assando não some
                fire.getItems().clear();
            }
            server.setBlock(pos, Mistech.CHARGED_CAMPFIRE.get().defaultBlockState()
                    .setValue(CampfireBlock.FACING, state.getValue(CampfireBlock.FACING))
                    .setValue(CampfireBlock.SIGNAL_FIRE, state.getValue(CampfireBlock.SIGNAL_FIRE))
                    .setValue(CampfireBlock.WATERLOGGED, state.getValue(CampfireBlock.WATERLOGGED))
                    .setValue(CampfireBlock.LIT, true), 3);
            double x = pos.getX() + 0.5, y = pos.getY() + 0.6, z = pos.getZ() + 0.5;
            server.sendParticles(ParticleTypes.WITCH, x, y, z, 30, 0.3, 0.4, 0.3, 0.2);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 60, 0.2, 0.6, 0.2, 0.15);
            server.sendParticles(ParticleTypes.END_ROD, x, y + 0.3, z, 12, 0.2, 0.3, 0.2, 0.05);
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 1.0F);
            server.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.SUCCESS;
    }
}
