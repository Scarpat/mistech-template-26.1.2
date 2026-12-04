package com.mistech.mistechmod.tea;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Conteúdo do Bule: água (0 a 3 xícaras), até 3 ingredientes, quanto já foi mexido e se o chá está pronto.
 * Mexer é o modo "mãos à obra" (WorkStation): 10 voltas com o bule no fogo e o chá fica pronto.
 * Cada garrafa de vidro tira uma xícara de chá.
 */
public class KettleBlockEntity extends BlockEntity implements WorkStation {
    public static final int MAX_WATER = 3;
    public static final int MAX_INGREDIENTS = 3;
    public static final int STROKES = 10;
    private static final int WATER_COLOR = 0x3F76E4;

    private int water;
    private final List<Integer> ingredients = new ArrayList<>();
    private int progress;
    private boolean brewed;
    private long lastStroke;

    public KettleBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.KETTLE_BE.get(), pos, state);
    }

    public int getWater() {
        return water;
    }

    public List<Integer> getIngredients() {
        return ingredients;
    }

    public int getProgress() {
        return progress;
    }

    public boolean isBrewed() {
        return brewed;
    }

    public boolean fillWater() {
        if (water > 0) {
            return false;
        }
        water = MAX_WATER;
        markUpdated();
        return true;
    }

    /** Põe ingredientes (sem repetir), se ainda não começou a mexer. */
    public boolean add(List<Integer> add) {
        if (water == 0 || brewed || progress > 0) {
            return false;
        }
        List<Integer> fresh = add.stream().filter(i -> TeaIngredients.valid(i) && !ingredients.contains(i)).toList();
        if (fresh.isEmpty() || ingredients.size() + fresh.size() > MAX_INGREDIENTS) {
            return false;
        }
        ingredients.addAll(fresh);
        ingredients.sort(Integer::compareTo);
        markUpdated();
        return true;
    }

    /** Uma xícara com água: +1 de água, se ainda não começou o chá. */
    public boolean addWaterCup() {
        if (water >= MAX_WATER || brewed || progress > 0) {
            return false;
        }
        water++;
        markUpdated();
        return true;
    }

    /** Ametista + erva na panela: o que sai é Tinta Rúnica. */
    public boolean isInk() {
        return TeaIngredients.isInk(ingredients);
    }

    /** Um chá pronto, na xícara de barro ou na garrafa (ou vazio se não tem). Tinta Rúnica só sai no frasco. */
    public ItemStack pour(boolean cup) {
        if (!brewed || water == 0 || (cup && isInk())) {
            return ItemStack.EMPTY;
        }
        ItemStack tea = isInk() ? Mistech.withBlend(Mistech.RUNE_INK, List.copyOf(ingredients))
                : Mistech.withBlend(cup ? Mistech.TEA_CUP : Mistech.TEA, List.copyOf(ingredients));
        if (--water == 0) {
            clear();
        }
        markUpdated();
        return tea;
    }

    public void clear() {
        water = 0;
        ingredients.clear();
        progress = 0;
        brewed = false;
        markUpdated();
    }

    /** Cor da água: azul, puxando para a cor das ervas conforme o chá é mexido. */
    public int waterColor() {
        if (ingredients.isEmpty()) {
            return WATER_COLOR;
        }
        float t = brewed ? 1F : 0.25F + 0.6F * progress / STROKES;
        int c = TeaIngredients.average(ingredients);
        int r = (int) (((WATER_COLOR >> 16) & 255) * (1 - t) + ((c >> 16) & 255) * t);
        int g = (int) (((WATER_COLOR >> 8) & 255) * (1 - t) + ((c >> 8) & 255) * t);
        int b = (int) ((WATER_COLOR & 255) * (1 - t) + (c & 255) * t);
        return r << 16 | g << 8 | b;
    }

    // ----- WorkStation (mexer)

    @Override
    public boolean canWork() {
        return water > 0 && !ingredients.isEmpty() && !brewed && level != null && KettleBlock.isHeated(level, worldPosition);
    }

    @Override
    public void work(ServerLevel level, Player player) {
        progress++;
        lastStroke = level.getGameTime();
        double y = worldPosition.getY() + workSurfaceY();
        level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.15F, 1.6F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.BUBBLE_POP, worldPosition.getX() + 0.5, y, worldPosition.getZ() + 0.5, 4, 0.12, 0.01, 0.12, 0.0);
        if (progress >= STROKES) {
            brewed = true;
            level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7F, 1.2F);
            level.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, y + 0.2, worldPosition.getZ() + 0.5, 6, 0.1, 0.05, 0.1, 0.01);
        }
        markUpdated();
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return KettleBlock.baseY(getBlockState()) + (1F + Math.max(1, water) * 1.7F) / 16F;
    }

    @Override
    public float toolReach() {
        return (getBlockState().getBlock() instanceof CauldronBlock ? 3.8F : 2.4F) / 16F; // parede interna 4 px menos meia concha da colher (1 px) e folga
    }

    @Override
    public String hintKey() {
        return "mistech.stir.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.stir.done";
    }

    // ----- salvar e sincronizar

    private void markUpdated() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            BlockState wanted = state.setValue(KettleBlock.LEVEL, water);
            if (wanted != state) {
                level.setBlock(worldPosition, wanted, 3);
            }
            level.sendBlockUpdated(worldPosition, wanted, wanted, 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        water = input.getIntOr("Water", 0);
        ingredients.clear();
        input.getIntArray("Ingredients").ifPresent(a -> Arrays.stream(a).forEach(ingredients::add));
        progress = input.getIntOr("Progress", 0);
        brewed = input.getBooleanOr("Brewed", false);
        lastStroke = input.getLongOr("LastStroke", 0L);
        if (level != null && level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); // redesenha a água com a cor nova
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Water", water);
        output.putIntArray("Ingredients", ingredients.stream().mapToInt(Integer::intValue).toArray());
        output.putInt("Progress", progress);
        output.putBoolean("Brewed", brewed);
        output.putLong("LastStroke", lastStroke);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LogUtils.getLogger())) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(output);
            return output.buildResult();
        }
    }
}
