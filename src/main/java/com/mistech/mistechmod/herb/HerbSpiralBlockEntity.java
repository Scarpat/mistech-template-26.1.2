package com.mistech.mistechmod.herb;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import com.google.gson.JsonElement;
import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Um canteiro da Espiral de Ervas: até 3 plantas quaisquer (vanilla, do mod ou de outros mods), cada uma com o estado
 * do bloco dela, o item com que foi plantada e um relógio próprio; mais a pedra que estava ali antes de a espiral ser
 * montada (devolvida ao quebrar). A cada segundo, cada planta tem 25% de avançar um estágio (umas 3x o vanilla).
 * <ul>
 * <li>Com idade ("age": trigo, ervas, cenoura, baga, verruga...): sobe até o máximo; colher = os drops dela madura,
 * menos 1 do item plantado, e volta à idade 0.</li>
 * <li>Caule (abóbora, melancia e os de outros mods): cresce até o máximo e aí o relógio enche; colher = 1 fruto e só o
 * relógio recomeça.</li>
 * <li>Sem idade (cogumelo, flor, muda, cana, cacto): o relógio enche em 7 estágios; colher = 1 cópia, a planta fica.</li>
 * </ul>
 */
public class HerbSpiralBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int SLOTS = 3, RIPE = 7;
    private static final Map<Block, Item> FRUITS = new ConcurrentHashMap<>();
    private final @Nullable BlockState[] plant = new BlockState[SLOTS];
    private final Item[] seed = {Items.AIR, Items.AIR, Items.AIR};
    private final int[] timer = new int[SLOTS];
    private BlockState original = Blocks.COBBLESTONE.defaultBlockState();

    public HerbSpiralBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.HERB_SPIRAL_BE.get(), pos, state);
    }

    /** A planta que este item planta no canteiro, ou null. */
    public static @Nullable BlockState plantOf(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem bi)) {
            return null;
        }
        Block b = bi.getBlock();
        if (b instanceof net.minecraft.world.level.block.BambooStalkBlock) { // o item do bambu põe o caule; no chão ele nasce como broto
            return Blocks.BAMBOO_SAPLING.defaultBlockState();
        }
        boolean plant = b instanceof VegetationBlock || b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof BambooSaplingBlock;
        return plant ? b.defaultBlockState() : null;
    }

    private static @Nullable IntegerProperty ageOf(BlockState s) {
        for (Property<?> p : s.getProperties()) {
            if (p instanceof IntegerProperty ip && p.getName().equals("age")) {
                return ip;
            }
        }
        return null;
    }

    private static int max(IntegerProperty age) {
        return age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /** O fruto do caule (abóbora, melancia...), lido do codec do StemBlock, que guarda o id do bloco do fruto. */
    private static Item fruitOf(StemBlock stem) {
        return FRUITS.computeIfAbsent(stem, b -> {
            JsonElement json = StemBlock.CODEC.codec().encodeStart(JsonOps.INSTANCE, stem).result().orElse(null);
            if (json == null || !json.isJsonObject() || !json.getAsJsonObject().has("fruit")) {
                return Items.AIR;
            }
            Identifier id = Identifier.tryParse(json.getAsJsonObject().get("fruit").getAsString());
            return id == null ? Items.AIR : BuiltInRegistries.BLOCK.getValue(id).asItem();
        });
    }

    public @Nullable BlockState plant(int slot) {
        return plant[slot];
    }

    /** O que desenhar: a planta, mas o broto de bambu maduro vira um talinho de bambu. */
    public @Nullable BlockState shown(int slot) {
        return plant[slot] != null && plant[slot].is(Blocks.BAMBOO_SAPLING) && ripe(slot) ? Blocks.BAMBOO.defaultBlockState() : plant[slot];
    }

    void setOriginal(BlockState state) {
        original = state;
        setChanged();
    }

    /** Caule maduro com o relógio cheio: o renderer mostra o fruto ao lado. */
    public @Nullable Item fruitShown(int slot) {
        BlockState s = plant[slot];
        return s != null && s.getBlock() instanceof StemBlock stem && ripe(slot) ? fruitOf(stem) : null;
    }

    private boolean grown(int slot) {
        IntegerProperty age = ageOf(plant[slot]);
        return age == null || plant[slot].getValue(age) >= max(age);
    }

    private boolean usesTimer(int slot) {
        BlockState s = plant[slot];
        return ageOf(s) == null || s.getBlock() instanceof StemBlock;
    }

    public boolean ripe(int slot) {
        return plant[slot] != null && grown(slot) && (!usesTimer(slot) || timer[slot] >= RIPE);
    }

    public boolean hasRipe() {
        for (int s = 0; s < SLOTS; s++) {
            if (ripe(s)) {
                return true;
            }
        }
        return false;
    }

    /** Um estágio a mais: a idade, se ainda não chegou no máximo; senão o relógio (caule e planta sem idade). */
    private boolean advance(int slot) {
        if (plant[slot] == null || ripe(slot)) {
            return false;
        }
        IntegerProperty age = ageOf(plant[slot]);
        if (age != null && !grown(slot)) {
            plant[slot] = plant[slot].setValue(age, plant[slot].getValue(age) + 1);
        } else {
            timer[slot]++;
        }
        return true;
    }

    void serverTick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        boolean grew = false;
        for (int s = 0; s < SLOTS; s++) {
            if (level.getRandom().nextFloat() < 0.25F && advance(s)) {
                grew = true;
                sparkle(level, s, 2);
            }
        }
        if (grew) {
            markUpdated();
        }
    }

    private void sparkle(ServerLevel level, int slot, int count) {
        float[] p = HerbSpiralBlock.slotPos(getBlockState().getValue(HerbSpiralBlock.PART), slot);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPosition.getX() + p[0], worldPosition.getY() + p[1] + 0.25, worldPosition.getZ() + p[2],
                count, 0.1, 0.1, 0.1, 0);
    }

    /** Planta no primeiro lugar vazio; false se o canteiro está cheio ou o item não é planta. */
    boolean plant(ItemStack stack) {
        BlockState state = plantOf(stack);
        if (state == null) {
            return false;
        }
        for (int s = 0; s < SLOTS; s++) {
            if (plant[s] == null) {
                plant[s] = state;
                seed[s] = stack.getItem();
                timer[s] = 0;
                level.playSound(null, worldPosition, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                markUpdated();
                return true;
            }
        }
        return false;
    }

    /** Farinha de osso: uma planta ainda verde, ao acaso, avança 2 a 5 estágios. */
    boolean boneMeal(ServerLevel level) {
        int[] green = java.util.stream.IntStream.range(0, SLOTS).filter(s -> plant[s] != null && !ripe(s)).toArray();
        if (green.length == 0) {
            return false;
        }
        int s = green[level.getRandom().nextInt(green.length)];
        for (int i = 2 + level.getRandom().nextInt(4); i > 0; i--) {
            advance(s);
        }
        sparkle(level, s, 8);
        level.playSound(null, worldPosition, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        markUpdated();
        return true;
    }

    /** O que a planta madura dá numa colheita (sem mudar nada). */
    private List<ItemStack> crop(ServerLevel level, int slot) {
        BlockState s = plant[slot];
        if (s.getBlock() instanceof StemBlock stem) {
            Item fruit = fruitOf(stem);
            return fruit == Items.AIR ? new ArrayList<>() : new ArrayList<>(List.of(new ItemStack(fruit)));
        }
        if (ageOf(s) == null) {
            return new ArrayList<>(List.of(new ItemStack(seed[slot])));
        }
        List<ItemStack> got = new ArrayList<>(Block.getDrops(s, level, worldPosition, null));
        for (ItemStack d : got) { // rebrota da raiz: o que foi plantado fica nela
            if (d.is(seed[slot])) {
                d.shrink(1);
                break;
            }
        }
        got.removeIf(ItemStack::isEmpty);
        if (got.isEmpty()) { // planta cujo drop vem de outro jeito (baga): ao menos 1 do item
            got.add(new ItemStack(seed[slot]));
        }
        return got;
    }

    /** Colhe todas as maduras sem arrancar (cada uma rebrota). */
    public List<ItemStack> harvest(ServerLevel level) {
        List<ItemStack> out = new ArrayList<>();
        for (int s = 0; s < SLOTS; s++) {
            List<ItemStack> got = harvestSlot(level, s, Integer.MAX_VALUE);
            if (got != null) {
                out.addAll(got);
            }
        }
        return out;
    }

    /**
     * Colhe a planta do lugar {@code slot} se estiver madura e a colheita couber em {@code space} itens; senão null e
     * nada muda (o cesto do jardineiro nunca passa do limite).
     */
    public @Nullable List<ItemStack> harvestSlot(ServerLevel level, int slot, int space) {
        if (!ripe(slot)) {
            return null;
        }
        List<ItemStack> got = crop(level, slot);
        if (got.stream().mapToInt(ItemStack::getCount).sum() > space) {
            return null;
        }
        IntegerProperty age = ageOf(plant[slot]);
        if (age != null && !(plant[slot].getBlock() instanceof StemBlock)) {
            plant[slot] = plant[slot].setValue(age, age.getPossibleValues().stream().mapToInt(Integer::intValue).min().orElse(0));
        }
        timer[slot] = 0;
        sparkle(level, slot, 4);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1, z = worldPosition.getZ() + 0.5;
        level.sendParticles(ParticleTypes.COMPOSTER, x, y, z, 4, 0.3, 0.1, 0.3, 0);
        level.playSound(null, worldPosition, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
        level.playSound(null, worldPosition, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 0.6F, 1.2F);
        markUpdated();
        return got;
    }

    /** Shift + mão vazia: arranca tudo do canteiro (1 item de cada planta + a colheita das maduras), vazio de novo. */
    public List<ItemStack> uproot(ServerLevel level) {
        List<ItemStack> out = new ArrayList<>();
        for (int s = 0; s < SLOTS; s++) {
            if (plant[s] == null) {
                continue;
            }
            out.add(new ItemStack(seed[s]));
            if (ripe(s)) {
                out.addAll(crop(level, s));
            }
            float[] p = HerbSpiralBlock.slotPos(getBlockState().getValue(HerbSpiralBlock.PART), s);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, plant[s]),
                    worldPosition.getX() + p[0], worldPosition.getY() + p[1] + 0.2, worldPosition.getZ() + p[2], 8, 0.1, 0.1, 0.1, 0.05);
            plant[s] = null;
            seed[s] = Items.AIR;
            timer[s] = 0;
        }
        if (!out.isEmpty()) {
            level.playSound(null, worldPosition, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
            level.playSound(null, worldPosition, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            markUpdated();
        }
        return out;
    }

    /** A espiral desmontou: devolve a pedra, 1 item de cada planta e a colheita das maduras. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(original.getBlock().asItem()));
        for (int s = 0; s < SLOTS; s++) {
            if (plant[s] != null) {
                out.add(new ItemStack(seed[s]));
                if (ripe(s)) {
                    out.addAll(crop(server, s));
                }
            }
        }
        for (ItemStack s : out) {
            Block.popResource(server, pos, s);
        }
    }

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    private void saveSlots(ValueOutput output) {
        for (int s = 0; s < SLOTS; s++) {
            if (plant[s] != null) {
                ValueOutput o = output.child("Slot" + s);
                o.store("Plant", BlockState.CODEC, plant[s]);
                o.store("Seed", BuiltInRegistries.ITEM.byNameCodec(), seed[s]);
                o.putInt("Timer", timer[s]);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        for (int s = 0; s < SLOTS; s++) {
            final int slot = s;
            plant[s] = null;
            seed[s] = Items.AIR;
            timer[s] = 0;
            input.child("Slot" + s).ifPresent(o -> {
                plant[slot] = o.read("Plant", BlockState.CODEC).orElse(null);
                seed[slot] = o.read("Seed", BuiltInRegistries.ITEM.byNameCodec()).orElse(Items.AIR);
                timer[slot] = o.getIntOr("Timer", 0);
            });
            if (plant[s] != null && (plant[s].isAir() || seed[s] == Items.AIR)) { // planta de um mod que saiu: lugar vazio
                plant[s] = null;
            }
        }
        // canteiros da versão anterior: só ervas do mod (índice em HERBS + idade)
        input.getIntArray("Herbs").ifPresent(herbs -> input.getIntArray("Ages").ifPresent(ages -> {
            for (int s = 0; s < Math.min(SLOTS, herbs.length); s++) {
                if (herbs[s] >= 0 && herbs[s] < Mistech.HERBS.size()) {
                    Mistech.Herb h = Mistech.HERBS.get(herbs[s]);
                    plant[s] = h.crop().get().getStateForAge(s < ages.length ? ages[s] : 0);
                    seed[s] = h.seeds().get();
                }
            }
        }));
        input.read("Original", BlockState.CODEC).ifPresent(s -> original = s);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveSlots(output);
        output.store("Original", BlockState.CODEC, original);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            saveSlots(output);
            return output.buildResult();
        }
    }
}
