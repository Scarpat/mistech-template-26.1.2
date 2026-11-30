package com.mistech.mistechmod.rune;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Papel Rúnico (e Papel de Cânhamo Rúnico): uma runa escrita com Tinta Rúnica na Escrivaninha. A runa fica no
 * componente mistech:rune ("fire", "water"...). É a forma de usar as runas na Ressonância.
 * Na forma base (Papel Rúnico comum) cada uma tem um uso simples e some ao ser usada:
 * Fogo acende como isqueiro, Água põe uma fonte de água, Terra faz crescer as plantas em volta (3x3), Ar solta uma
 * bola de vento que empurra. O de Cânhamo é para fumar, não se gasta assim.
 */
public class RunePaperItem extends Item {
    public RunePaperItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(net.neoforged.neoforge.registries.DeferredItem<RunePaperItem> item, RuneType rune) {
        ItemStack s = new ItemStack(item.get());
        s.set(Mistech.RUNE.get(), rune.getSerializedName());
        return s;
    }

    private static RuneType runeOf(ItemStack stack) {
        return RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), ""));
    }

    private boolean isBase() {
        return this == Mistech.RUNE_PAPER.get();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        RuneType rune = runeOf(ctx.getItemInHand());
        if (!isBase() || rune == null) {
            return InteractionResult.PASS;
        }
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        InteractionResult r = switch (rune) {
            // ponytail: o isqueiro vanilla faz todo o trabalho (fogo, fogueira, vela, portal); papel não tem durabilidade
            case FIRE -> Items.FLINT_AND_STEEL.useOn(ctx);
            case WATER -> placeWater(level, ctx.getClickedPos(), ctx.getClickedFace(), player);
            case EARTH -> grow(level, ctx.getClickedPos());
            case AIR -> InteractionResult.PASS;
        };
        if (r.consumesAction() && !level.isClientSide() && player != null) {
            stack.consume(1, player);
        }
        return r;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isBase() && runeOf(stack) == RuneType.AIR) {
            return Items.WIND_CHARGE.use(level, player, hand); // bola de vento vanilla: empurra e já gasta o papel
        }
        return super.use(level, player, hand);
    }

    private static InteractionResult placeWater(Level level, BlockPos clicked, net.minecraft.core.Direction face, Player player) {
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(face);
        if (!level.getBlockState(pos).canBeReplaced()) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.WATER_EVAPORATES, pos)) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F);
            ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0);
        } else {
            level.destroyBlock(pos, true);
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), 11);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, 1F);
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult grow(Level level, BlockPos center) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean any = false;
        ItemStack meal = new ItemStack(Items.BONE_MEAL, 64); // growCrop gasta da pilha dele, não do papel
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            BlockPos at = p.immutable();
            for (int k = 0; k < 2 && BoneMealItem.growCrop(meal, level, at); k++) {
                any = true;
                level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, at, 15);
            }
        }
        return any ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    @Override
    public Component getName(ItemStack stack) {
        RuneType rune = RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), ""));
        return rune == null ? super.getName(stack)
                : Component.translatable(getDescriptionId() + ".named", Component.translatable(rune.key()));
    }
}
