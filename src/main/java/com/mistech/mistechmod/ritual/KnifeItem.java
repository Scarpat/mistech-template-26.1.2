package com.mistech.mistechmod.ritual;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Faca de sílex: entalha (flauta na bancada, totens na madeira descascada). Na bancada ela volta para o
 * inventário um pouco mais gasta, em vez de ser consumida.
 */
public class KnifeItem extends Item {
    public KnifeItem(Properties properties) {
        super(properties);
    }

    /** Botão direito numa tora descascada em pé: ela vira tora em entalhe, com a face virada para quem entalha. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Tags.Blocks.STRIPPED_LOGS) || (state.hasProperty(RotatedPillarBlock.AXIS) && state.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, Mistech.CARVING_LOG.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite()), 3);
            level.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.8F, 1.3F);
        } else {
            com.mistech.mistechmod.client.GrindClient.start(pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        int damage = instance.getOrDefault(DataComponents.DAMAGE, 0) + 1;
        if (damage >= instance.getOrDefault(DataComponents.MAX_DAMAGE, 0)) {
            return null; // quebrou entalhando
        }
        return new ItemStackTemplate(this, DataComponentPatch.builder().set(DataComponents.DAMAGE, damage).build());
    }
}
