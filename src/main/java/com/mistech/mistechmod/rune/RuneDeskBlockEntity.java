package com.mistech.mistechmod.rune;

import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Escrivaninha Rúnica: papel (ou Papel de Cânhamo) e Tinta Rúnica em cima. Com a Pena na mão entra no modo de pontos
 * (client.GrindClient): a câmera olha o papel de cima, a rodinha escolhe entre as runas que o jogador já aprendeu
 * (antes do primeiro traço) e clicar com a ponta da pena em cada ponto marcado escreve a runa. Pronta, sai um
 * Papel Rúnico (cada runa gasta 1 de tinta; um frasco dá 4).
 */
public class RuneDeskBlockEntity extends BlockEntity implements WorkStation {
    public static final int INK_PER_BOTTLE = 4, MAX_INK = 16;
    private ItemStack paper = ItemStack.EMPTY;
    private int ink;
    private RuneType rune = RuneType.FIRE;
    private int progress;
    private long lastStroke;
    /** Traçada a runa, os materiais dela que já foram entregues (bit i = materials()[i]). */
    private int given;
    /** Entregue o último material: quando os itens começaram a entrar no papel (0 = não está fundindo). */
    private long infuseStart;
    /** O Papel Rúnico pronto, flutuando sobre a mesa até alguém pegar (botão direito). */
    private ItemStack result = ItemStack.EMPTY;
    public static final int INFUSE_TICKS = 40;

    public RuneDeskBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.RUNE_DESK_BE.get(), pos, state);
    }

    public ItemStack getPaper() {
        return paper;
    }

    public int getInk() {
        return ink;
    }

    public RuneType getRune() {
        return rune;
    }

    public int getProgress() {
        return progress;
    }

    public static boolean isPaper(ItemStack s) {
        return s.is(Items.PAPER) || s.is(Mistech.HEMP_PAPER);
    }

    public boolean isTraced() {
        return !paper.isEmpty() && progress >= rune.strokes().size();
    }

    public boolean isInfusing() {
        return infuseStart > 0;
    }

    public long getInfuseStart() {
        return infuseStart;
    }

    public ItemStack getResult() {
        return result;
    }

    /** Pega o papel pronto que flutua sobre a mesa. */
    public ItemStack takeResult() {
        ItemStack out = result;
        result = ItemStack.EMPTY;
        markUpdated();
        return out;
    }

    public boolean isGiven(int i) {
        return (given & (1 << i)) != 0;
    }

    /** Runa traçada: entrega um material que ela ainda pede. Com todos, sai o Papel Rúnico. */
    public boolean giveMaterial(ItemStack stack, Player player) {
        if (!isTraced() || isInfusing() || !(level instanceof ServerLevel server)) {
            return false;
        }
        net.minecraft.world.item.Item[] need = rune.materials();
        for (int i = 0; i < need.length; i++) {
            if (!isGiven(i) && stack.is(need[i])) {
                given |= 1 << i;
                stack.consume(1, player);
                server.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.0F + i * 0.3F);
                if (given == (1 << need.length) - 1) {
                    // todos na mesa: sobem, giram e entram no papel (RuneDeskRenderer); o bloco termina em INFUSE_TICKS
                    infuseStart = server.getGameTime();
                    server.scheduleTick(worldPosition, getBlockState().getBlock(), INFUSE_TICKS);
                    server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5F, 1.8F);
                }
                markUpdated();
                return true;
            }
        }
        return false;
    }

    /** Fim da fusão (tick agendado): o papel vira Papel Rúnico e fica flutuando sobre a mesa. */
    public void finishInfusion(ServerLevel level) {
        if (!isInfusing() || paper.isEmpty()) {
            infuseStart = 0;
            return;
        }
        if (!result.isEmpty()) { // ninguém pegou o anterior: cai no chão para não sumir
            Block.popResource(level, worldPosition.above(), result);
        }
        result = RunePaperItem.of(paper.is(Mistech.HEMP_PAPER) ? Mistech.RUNE_HEMP_PAPER : Mistech.RUNE_PAPER, rune);
        paper = ItemStack.EMPTY;
        progress = 0;
        given = 0;
        infuseStart = 0;
        ink--;
        updateInkLevel();
        markUpdated();
        level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
                30, 0.3, 0.2, 0.3, 0.5);
        level.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    /** O tinteiro 3D (estado do bloco INK 0..4) acompanha quanto de tinta tem. */
    private void updateInkLevel() {
        if (level != null) {
            int lv = ink <= 0 ? 0 : Math.min(4, (ink + 3) / 4);
            BlockState s = getBlockState();
            if (s.getValue(RuneDeskBlock.INK) != lv) {
                level.setBlock(worldPosition, s.setValue(RuneDeskBlock.INK, lv), 3);
            }
        }
    }

    public boolean putPaper(ItemStack stack, Player player) {
        if (!paper.isEmpty() || !isPaper(stack)) {
            return false;
        }
        paper = stack.copyWithCount(1);
        stack.consume(1, player);
        progress = 0;
        markUpdated();
        return true;
    }

    public boolean addInk() {
        if (ink + INK_PER_BOTTLE > MAX_INK) {
            return false;
        }
        ink += INK_PER_BOTTLE;
        updateInkLevel();
        markUpdated();
        return true;
    }

    /** Devolve o papel (um rascunho pela metade não vale nada: volta o papel em branco). */
    public ItemStack takePaper() {
        ItemStack out = paper;
        paper = ItemStack.EMPTY;
        progress = 0;
        given = 0;
        markUpdated();
        return out;
    }

    // ----- WorkStation (escrita)

    @Override
    public boolean canWork() {
        return !paper.isEmpty() && ink > 0 && progress < rune.strokes().size();
    }

    @Override
    public boolean canHold(ItemStack mainHand) {
        return mainHand.is(Mistech.QUILL);
    }

    @Override
    public boolean pointMode() {
        return true;
    }

    @Override
    public float[] target() {
        if (!canWork()) {
            return null;
        }
        int[] p = rune.strokes().points()[progress];
        return new float[]{(p[0] + 0.5F) / 8F - 1F, (p[1] + 0.5F) / 8F - 1F};
    }

    @Override
    public void work(ServerLevel level, Player player) {
        work(level, player, 0);
    }

    @Override
    public void work(ServerLevel level, Player player, int side) {
        List<String> known = player.getData(Mistech.KNOWN_RUNES);
        if (known.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("mistech.desk.no_runes"));
            return;
        }
        if (side >= 10) { // seletor: escolhe a runa (só as aprendidas, só antes do primeiro traço)
            RuneType pick = RuneType.values()[Math.min(side - 10, RuneType.values().length - 1)];
            if (progress > 0) {
                return;
            }
            if (!known.contains(pick.getSerializedName())) {
                player.sendOverlayMessage(Component.translatable("mistech.desk.unknown", Component.translatable(pick.key())));
                return;
            }
            rune = pick;
            level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.3F);
            markUpdated();
            return;
        }
        if (!known.contains(rune.getSerializedName())) {
            rune = RuneType.byName(known.get(0)); // só escreve o que aprendeu
            progress = 0;
        }
        if (side >= 2) { // rodinha: próxima runa conhecida, só antes do primeiro traço
            if (progress == 0) {
                // na ordem dos espaços do seletor (Fogo, Água, Terra, Ar), pulando as que não aprendeu
                RuneType[] all = RuneType.values();
                int k = rune.ordinal();
                do {
                    k = Math.floorMod(k + (side == 2 ? 1 : -1), all.length);
                } while (!known.contains(all[k].getSerializedName()));
                rune = all[k];
                level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.3F);
            }
            markUpdated();
            return;
        }
        progress++;
        lastStroke = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.4F, 1.7F + level.getRandom().nextFloat() * 0.2F);
        if (progress >= rune.strokes().size()) {
            given = 0;
            level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
                    15, 0.3, 0.2, 0.3, 0.5);
        }
        markUpdated();
    }

    /** Traçada: diz o que falta entregar. */
    @Override
    public Component doneMessage() {
        if (!isTraced()) {
            return Component.translatable("mistech.desk.finished");
        }
        net.minecraft.world.item.Item[] need = rune.materials();
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        boolean first = true;
        for (int k = 0; k < need.length; k++) {
            if (!isGiven(k)) {
                if (!first) {
                    list.append(Component.literal(" + "));
                }
                list.append(new ItemStack(need[k]).getHoverName());
                first = false;
            }
        }
        return Component.translatable("mistech.desk.needs", list);
    }

    /** Pegou a pena: se a runa marcada não é uma que o jogador sabe, começa pela primeira que ele aprendeu. */
    public void matchKnown(Player player) {
        List<String> known = player.getData(Mistech.KNOWN_RUNES);
        if (progress == 0 && !known.isEmpty() && !known.contains(rune.getSerializedName())) {
            rune = RuneType.byName(known.get(0));
            markUpdated();
        }
    }

    @Override
    public float selectorX() {
        return -2.9F; // fora da mesa, flutuando à esquerda
    }

    @Override
    public int selectorSize() {
        return RuneType.values().length;
    }

    @Override
    public String missKey() {
        return "mistech.desk.miss";
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 15F / 16F;
    }

    @Override
    public float toolReach() {
        return 0.4F;
    }

    @Override
    public float cameraHeight() {
        return 0.95F;
    }

    @Override
    public float cameraBack() {
        return 0.3F;
    }

    @Override
    public String hintKey() {
        return "mistech.desk.hint";
    }

    @Override
    public Component hint() {
        if (progress == 0) {
            return Component.translatable("mistech.desk.hint.choose", Component.translatable(rune.key()));
        }
        return Component.translatable("mistech.desk.hint", progress, rune.strokes().size());
    }

    @Override
    public String doneKey() {
        return "mistech.desk.finished";
    }

    // ----- salvar e sincronizar

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !paper.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, paper);
        }
        if (level != null && !result.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, result);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        paper = input.read("Paper", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        ink = input.getIntOr("Ink", 0);
        RuneType r = RuneType.byName(input.getStringOr("Rune", "fire"));
        rune = r == null ? RuneType.FIRE : r;
        progress = input.getIntOr("Progress", 0);
        given = input.getIntOr("Given", 0);
        lastStroke = input.getLongOr("LastStroke", 0L);
        infuseStart = input.getLongOr("InfuseStart", 0L);
        result = input.read("Result", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!paper.isEmpty()) {
            output.store("Paper", ItemStack.OPTIONAL_CODEC, paper);
        }
        output.putInt("Ink", ink);
        output.putString("Rune", rune.getSerializedName());
        output.putInt("Progress", progress);
        output.putInt("Given", given);
        output.putLong("LastStroke", lastStroke);
        output.putLong("InfuseStart", infuseStart);
        if (!result.isEmpty()) {
            output.store("Result", ItemStack.OPTIONAL_CODEC, result);
        }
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
