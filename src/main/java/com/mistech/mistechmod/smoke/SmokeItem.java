package com.mistech.mistechmod.smoke;

import java.util.List;
import java.util.function.Consumer;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.gnome.GnomeEntity;
import com.mistech.mistechmod.rune.RuneType;
import com.mistech.mistechmod.tea.TeaIngredients;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Baseado (papel de cânhamo) e Charuto (folha de tabaco): as ervas do recheio ficam em mistech:blend.
 * Apagado: botão direito com isqueiro (pederneira) ou carga de fogo na outra mão acende.
 * Aceso (mistech:puffs = tragadas que faltam): segurar o botão direito dá uma tragada — fumaça sai da boca e
 * as ervas fazem efeito (como no chá, a cada tragada). Cannabis no recheio abre um pouco a Visão.
 * Baseado rúnico (enrolado no Papel de Cânhamo Rúnico, mistech:rune): cada tragada também dá o efeito do elemento,
 * e a fumaça sai com a cor dele.
 */
public class SmokeItem extends Item {
    public static final int PUFFS = 4;
    private static final int PUFF_TICKS = 30;

    public SmokeItem(Properties properties) {
        super(properties);
    }

    public static boolean isLit(ItemStack stack) {
        return stack.getOrDefault(Mistech.PUFFS.get(), 0) > 0;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isLit(stack)) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack fire = player.getItemInHand(other);
        if (!fire.is(Items.FLINT_AND_STEEL) && !fire.is(Items.FIRE_CHARGE)) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.smoke.need_fire"));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            if (fire.is(Items.FLINT_AND_STEEL)) {
                fire.hurtAndBreak(1, player, other);
            } else {
                fire.consume(1, player);
            }
            ItemStack lit = stack.copyWithCount(1);
            lit.set(Mistech.PUFFS.get(), PUFFS);
            if (stack.getCount() == 1) {
                player.setItemInHand(hand, lit);
            } else {
                stack.shrink(1);
                if (!player.getInventory().add(lit)) {
                    player.drop(lit, false);
                }
            }
            level.playSound(null, player.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.8F, 1.3F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN; // leva à boca
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return isLit(stack) ? PUFF_TICKS : 0;
    }

    /** A brasa acende mais enquanto traga. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (level.isClientSide() && ticksRemaining % 4 == 0) {
            Vec3 tip = entity.getEyePosition().add(entity.getLookAngle().scale(0.5)).add(0, -0.15, 0);
            level.addParticle(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 0, 0.005, 0);
        }
    }

    /** Uma tragada: efeitos, fumaça soprada para frente, e uma tragada a menos. Na última, acaba. */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel server && entity instanceof Player player) {
            List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
            TeaIngredients.drink(player, herbs);
            if (herbs.contains(Mistech.HERBS.indexOf(Mistech.CANNABIS))) {
                MobEffectInstance cur = player.getEffect(Mistech.VISION);
                player.addEffect(new MobEffectInstance(Mistech.VISION, (cur == null ? 0 : cur.getDuration()) + 400, 0));
            }
            Vec3 mouth = player.getEyePosition().add(0, -0.1, 0);
            Vec3 look = player.getLookAngle();
            RuneType rune = RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), ""));
            if (rune != null) {
                var effect = switch (rune) {
                    case FIRE -> MobEffects.FIRE_RESISTANCE;
                    case WATER -> MobEffects.WATER_BREATHING;
                    case EARTH -> MobEffects.RESISTANCE;
                    case AIR -> MobEffects.SLOW_FALLING;
                    case LAVA -> MobEffects.STRENGTH;
                    case ICE -> MobEffects.SPEED;
                    case ENERGY -> MobEffects.HASTE;
                };
                MobEffectInstance cur = player.getEffect(effect);
                player.addEffect(new MobEffectInstance(effect, (cur == null ? 0 : cur.getDuration()) + 600, 0));
                if (rune == RuneType.AIR) {
                    player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 600, 0));
                }
                var puff = switch (rune) {
                    case FIRE -> ParticleTypes.FLAME;
                    case WATER -> ParticleTypes.FALLING_WATER;
                    case EARTH -> ParticleTypes.COMPOSTER;
                    case AIR -> ParticleTypes.CLOUD;
                    case LAVA -> ParticleTypes.LAVA;
                    case ICE -> ParticleTypes.SNOWFLAKE;
                    case ENERGY -> ParticleTypes.ELECTRIC_SPARK;
                };
                server.sendParticles(puff, mouth.x + look.x * 0.6, mouth.y + look.y * 0.6, mouth.z + look.z * 0.6, 8, 0.15, 0.1, 0.15, 0.01);
            }
            for (int i = 0; i < 10; i++) {
                double s = 0.05 + i * 0.012;
                server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mouth.x + look.x * 0.4, mouth.y + look.y * 0.4, mouth.z + look.z * 0.4,
                        0, look.x * s, look.y * s + 0.01, look.z * s, 1.0);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.15F, 1.8F);
            int left = stack.getOrDefault(Mistech.PUFFS.get(), 1) - 1;
            // um gnomo por perto pode roubar a próxima tragada (só quem está com Visão vê quem foi)
            List<GnomeEntity> gnomes = server.getEntitiesOfClass(GnomeEntity.class, player.getBoundingBox().inflate(5));
            if (left > 0 && !gnomes.isEmpty() && server.getRandom().nextFloat() < 0.35F) {
                GnomeEntity thief = gnomes.get(0);
                left--;
                thief.giggle();
                server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, thief.getX(), thief.getY() + 0.9, thief.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
                player.sendOverlayMessage(Component.translatable("mistech.gnome.stole_puff"));
            }
            if (left <= 0) {
                stack.consume(1, player);
            } else {
                stack.set(Mistech.PUFFS.get(), left);
            }
        }
        return stack;
    }

    /** Aceso: barrinha de "durabilidade" com as tragadas que faltam, cor de brasa. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isLit(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * stack.getOrDefault(Mistech.PUFFS.get(), 0) / PUFFS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFF8A2A;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(Mistech.RUNE.get()) || super.isFoil(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        RuneType rune = RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), ""));
        return rune == null ? super.getName(stack) : Component.translatable("item.mistech.joint.rune", Component.translatable(rune.key()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        RuneType rune = RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), ""));
        if (rune != null) {
            tooltip.accept(Component.translatable("item.mistech.joint.rune." + rune.getSerializedName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        List<Integer> herbs = stack.getOrDefault(Mistech.BLEND.get(), List.of());
        for (int i : herbs) {
            if (TeaIngredients.valid(i)) {
                String key = TeaIngredients.key(i);
                tooltip.accept(Component.literal("• ").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(key).withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable(key + ".tea").withStyle(ChatFormatting.DARK_AQUA)));
            }
        }
        int puffs = stack.getOrDefault(Mistech.PUFFS.get(), 0);
        tooltip.accept((puffs > 0 ? Component.translatable("item.mistech.smoke.lit", puffs) : Component.translatable("item.mistech.smoke.unlit"))
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
