package com.mistech.mistechmod.tea;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Xícara de Barro (vazia, com água ou com chá). Shift + botão direito num bloco: coloca no chão.
 * Vazia: pega água de um lago, como a garrafa. Com chá: bebe (e volta a xícara vazia).
 */
public class CupItem extends BlockItem {
    private final int content;

    public CupItem(Block block, Properties properties, int content) {
        super(block, properties);
        this.content = content;
    }

    /** Só coloca no chão agachado; sem shift a xícara faz o uso normal (pegar água, beber). */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && player.isSecondaryUseActive() ? super.useOn(context) : InteractionResult.PASS;
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        return state == null ? null : state.setValue(CupBlock.CONTENT, content);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (content != 0) {
            return super.use(level, player, hand); // chá: bebe (componente consumível); água: nada
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos) || !level.getFluidState(pos).is(FluidTags.WATER)) {
            return InteractionResult.PASS;
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        ItemStack stack = player.getItemInHand(hand);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Mistech.WATER_CUP.get())));
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (content == 2 && !level.isClientSide() && entity instanceof Player player) {
            TeaIngredients.drink(player, stack.getOrDefault(Mistech.BLEND.get(), List.of()));
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public Component getName(ItemStack stack) {
        return content == 2 ? TeaItem.teaName(stack, super.getName(stack)) : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        if (content == 2) {
            TeaItem.teaTooltip(stack, tooltip);
        }
    }
}
