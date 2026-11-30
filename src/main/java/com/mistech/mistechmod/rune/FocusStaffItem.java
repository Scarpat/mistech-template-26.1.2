package com.mistech.mistechmod.rune;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mistech.mistechmod.Mistech;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Cajado de Foco: as runas entram nele pelo ritual (RitualCircle: itens nos totens, cajado na Fogueira Carregada,
 * instrumentos) e ficam para sempre (mistech:staff_runes). Lançar gasta durabilidade, não a runa; sem carga não
 * lança, mas não quebra. Recarrega clicando com Cristal Sintonizado em cima dele no inventário.
 * Botão direito lança a runa escolhida (mistech:rune); Shift + botão direito troca. O cristal tem a cor dela.
 */
public class FocusStaffItem extends Item {
    public static final int RECHARGE = 32;

    public FocusStaffItem(Properties properties) {
        super(properties);
    }

    public static List<String> runes(ItemStack staff) {
        return staff.getOrDefault(Mistech.STAFF_RUNES.get(), List.of());
    }

    /** O ritual pôs uma runa no cajado (e ele volta cheio). */
    public static void bind(ItemStack staff, RuneType rune) {
        List<String> r = new ArrayList<>(runes(staff));
        if (!r.contains(rune.getSerializedName())) {
            r.add(rune.getSerializedName());
        }
        staff.set(Mistech.STAFF_RUNES.get(), List.copyOf(r));
        staff.set(Mistech.RUNE.get(), rune.getSerializedName());
        staff.setDamageValue(0);
    }

    private static RuneType selected(ItemStack staff) {
        RuneType r = RuneType.byName(staff.getOrDefault(Mistech.RUNE.get(), ""));
        List<String> all = runes(staff);
        if (r != null && all.contains(r.getSerializedName())) {
            return r;
        }
        return all.isEmpty() ? null : RuneType.byName(all.get(0));
    }

    /** No inventário: clicar com Cristal Sintonizado em cima do cajado recarrega (um cristal por clique). */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack staff, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.PRIMARY || !other.is(Mistech.TUNED_CRYSTAL)) {
            return false;
        }
        if (staff.getDamageValue() > 0) {
            staff.setDamageValue(Math.max(0, staff.getDamageValue() - RECHARGE));
            other.shrink(1);
            player.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.4F);
        }
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack staff = player.getItemInHand(hand);
        List<String> all = runes(staff);
        RuneType rune = selected(staff);
        if (rune == null) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.staff.empty"));
            }
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) { // próxima runa do cajado (na ordem Fogo, Água, Terra, Ar)
            RuneType[] types = RuneType.values(); // as fundidas também entram no cajado
            int k = rune.ordinal();
            do {
                k = (k + 1) % types.length;
            } while (!all.contains(types[k].getSerializedName()));
            staff.set(Mistech.RUNE.get(), types[k].getSerializedName());
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable(types[k].key()));
            }
            player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.5F);
            return InteractionResult.SUCCESS;
        }
        if (staff.getDamageValue() >= staff.getMaxDamage() - 1) { // sem carga: não lança, mas não quebra
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.staff.drained"));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            cast(server, player, rune);
            if (!player.getAbilities().instabuild) {
                staff.setDamageValue(staff.getDamageValue() + 1);
            }
            player.getCooldowns().addCooldown(staff, 12);
        }
        return InteractionResult.SUCCESS;
    }

    private static void cast(ServerLevel level, Player player, RuneType rune) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        switch (rune) {
            case FIRE -> { // bolinha de fogo, como a do blaze
                SmallFireball ball = new SmallFireball(level, player, look.scale(1.5));
                ball.setPos(eye.x + look.x, eye.y + look.y - 0.1, eye.z + look.z);
                level.addFreshEntity(ball);
                level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 1.2F);
            }
            case WATER -> { // apaga fogo e esfria lava em volta (fonte vira obsidiana, corrente vira pedregulho)
                BlockPos c = player.blockPosition();
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-4, -2, -4), c.offset(4, 3, 4))) {
                    BlockState s = level.getBlockState(p);
                    if (s.is(net.minecraft.tags.BlockTags.FIRE)) {
                        level.removeBlock(p, false);
                    } else if (s.is(Blocks.LAVA)) {
                        level.setBlockAndUpdate(p, s.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0);
                    }
                }
                player.clearFire();
                level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 1, player.getZ(), 80, 2.5, 0.8, 2.5, 0.3);
                level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1F, 1F);
            }
            case EARTH -> { // parede 3x3 de terra dois blocos à frente, de frente para quem lançou; some depois
                var face = player.getDirection();
                BlockPos base = player.blockPosition().relative(face, 2);
                var side = face.getClockWise();
                for (int w = -1; w <= 1; w++) {
                    for (int h = 0; h < 3; h++) {
                        BlockPos p = base.relative(side, w).above(h);
                        if (level.getBlockState(p).canBeReplaced()) {
                            level.setBlockAndUpdate(p, Mistech.EARTH_WALL.get().defaultBlockState());
                        }
                    }
                }
                level.playSound(null, base, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, 1F, 0.7F);
                level.sendParticles(ParticleTypes.COMPOSTER, base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5, 20, 1, 1, 1, 0);
            }
            case LAVA -> { // poça de magma onde se olha (3x3 no chão)
                BlockPos hit = looked(level, player, 24);
                if (hit != null) {
                    for (BlockPos p : BlockPos.betweenClosed(hit.offset(-1, 0, -1), hit.offset(1, 0, 1))) {
                        if (!level.getBlockState(p).isAir() && level.getBlockState(p).isSolidRender() && level.getBlockState(p.above()).canBeReplaced()) {
                            level.setBlockAndUpdate(p, Blocks.MAGMA_BLOCK.defaultBlockState());
                        }
                    }
                    level.sendParticles(ParticleTypes.LAVA, hit.getX() + 0.5, hit.getY() + 1, hit.getZ() + 0.5, 20, 1, 0.2, 1, 0);
                    level.playSound(null, hit, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.PLAYERS, 1F, 0.8F);
                }
            }
            case ICE -> { // congela a água em volta e deixa lentos os bichos perto
                RunePaperItem.freeze(level, player.blockPosition().below(), 5);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6), e -> e != player)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 120, 2));
                    e.setTicksFrozen(Math.max(e.getTicksFrozen(), 140));
                }
            }
            case ENERGY -> { // raio onde se olha
                BlockPos hit = looked(level, player, 32);
                if (hit != null) {
                    RunePaperItem.strike(level, hit.above());
                }
            }
            case AIR -> { // rajada em cone: empurra tudo à frente
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(7), e -> e != player)) {
                    Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye);
                    if (to.length() < 7 && to.normalize().dot(look) > 0.6) {
                        e.push(look.x * 2.2, 0.5, look.z * 2.2);
                        e.hurtMarked = true;
                    }
                }
                for (int i = 1; i < 7; i++) {
                    Vec3 p = eye.add(look.scale(i));
                    level.sendParticles(ParticleTypes.GUST, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1F, 1F);
            }
        }
    }

    private static BlockPos looked(ServerLevel level, Player player, double reach) {
        Vec3 eye = player.getEyePosition();
        var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(player.getLookAngle().scale(reach)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        List<String> all = runes(stack);
        RuneType sel = selected(stack);
        for (RuneType r : RuneType.values()) {
            if (all.contains(r.getSerializedName())) {
                tooltip.accept(Component.literal(r == sel ? "> " : "  ").append(Component.translatable(r.key()))
                        .withStyle(r == sel ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
            }
        }
        tooltip.accept(Component.translatable(all.isEmpty() ? "mistech.staff.hint_ritual" : "mistech.staff.hint_use")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
