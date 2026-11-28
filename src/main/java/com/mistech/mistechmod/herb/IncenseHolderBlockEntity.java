package com.mistech.mistechmod.herb;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Incenso aceso: queima por 2 minutos e, a cada 2 segundos, age em volta (8 blocos) conforme as ervas dele.
 * Um incenso de mistura soma os efeitos de todas as suas ervas. A Vibe da área sobe (ver Vibe).
 * <ul>
 *   <li>Sálvia: limpa efeitos ruins dos jogadores.</li>
 *   <li>Lavanda: Regeneração.</li>
 *   <li>Camomila: acalma monstros (Lentidão).</li>
 *   <li>Alecrim: Pressa.</li>
 *   <li>Maconha: Visão Noturna.</li>
 *   <li>Tabaco: Sorte (oferenda).</li>
 *   <li>Beladona: visões; monstros por perto brilham através das paredes.</li>
 * </ul>
 */
public class IncenseHolderBlockEntity extends BlockEntity {
    public static final int BURN_TICKS = 2400;
    public static final int RADIUS = 8;
    private int burn;
    private ItemStack incense = ItemStack.EMPTY;

    public IncenseHolderBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.INCENSE_HOLDER_BE.get(), pos, state);
    }

    public ItemStack getIncense() {
        return incense;
    }

    public void setIncense(ItemStack stack) {
        incense = stack;
        markUpdated();
    }

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // o cliente precisa do incenso para pintar a vareta de mistura com as cores das ervas
    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        try (net.minecraft.util.ProblemReporter.ScopedCollector reporter =
                     new net.minecraft.util.ProblemReporter.ScopedCollector(problemPath(), com.mojang.logging.LogUtils.getLogger())) {
            net.minecraft.world.level.storage.TagValueOutput output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(output);
            return output.buildResult();
        }
    }

    public ItemStack takeIncense() {
        ItemStack out = incense;
        incense = ItemStack.EMPTY;
        markUpdated();
        return out;
    }

    public void light() {
        burn = BURN_TICKS;
        setChanged();
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, IncenseHolderBlockEntity holder) {
        if (!state.getValue(IncenseHolderBlock.LIT)) {
            return;
        }
        if (--holder.burn <= 0) {
            holder.incense = ItemStack.EMPTY;
            level.setBlock(pos, state.setValue(IncenseHolderBlock.LIT, false).setValue(IncenseHolderBlock.INCENSE, false), 3);
            return;
        }
        holder.setChanged();
        if (holder.burn % 40 == 0) {
            applyHerbs(level, new AABB(pos).inflate(RADIUS), Mistech.incenseHerbs(holder.incense));
        }
    }

    /** Incenso puro (uma erva) age mais forte; a mistura soma os efeitos de todas as ervas, cada um mais fraco. */
    static void applyHerbs(ServerLevel level, AABB area, List<Integer> herbs) {
        int amp = herbs.size() == 1 ? 1 : 0;
        for (int herb : herbs) {
            switch (herb) {
                case 0 -> { // sálvia: limpeza
                    for (Player p : level.getEntitiesOfClass(Player.class, area)) {
                        for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) {
                            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                                p.removeEffect(e.getEffect());
                            }
                        }
                    }
                }
                case 1 -> players(level, area, new MobEffectInstance(MobEffects.REGENERATION, 100, amp, true, true));
                case 2 -> monsters(level, area, new MobEffectInstance(MobEffects.SLOWNESS, 60, 1 + amp, true, true));
                case 3 -> players(level, area, new MobEffectInstance(MobEffects.HASTE, 200, amp, true, true));
                case 4 -> players(level, area, new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, true));
                case 5 -> players(level, area, new MobEffectInstance(MobEffects.LUCK, 200, amp, true, true));
                case 6 -> monsters(level, area.inflate(8 + amp * 8), new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
                default -> { }
            }
        }
    }

    private static void players(ServerLevel level, AABB area, MobEffectInstance effect) {
        for (Player p : level.getEntitiesOfClass(Player.class, area)) {
            p.addEffect(new MobEffectInstance(effect));
        }
    }

    private static void monsters(ServerLevel level, AABB area, MobEffectInstance effect) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e instanceof Enemy)) {
            e.addEffect(new MobEffectInstance(effect));
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !incense.isEmpty() && !state.getValue(IncenseHolderBlock.LIT)) {
            net.minecraft.world.level.block.Block.popResource(level, pos, incense);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        burn = input.getIntOr("Burn", 0);
        incense = input.read("Incense", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        if (level != null && level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); // redesenha com as cores novas
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Burn", burn);
        if (!incense.isEmpty()) {
            output.store("Incense", ItemStack.OPTIONAL_CODEC, incense);
        }
    }
}
