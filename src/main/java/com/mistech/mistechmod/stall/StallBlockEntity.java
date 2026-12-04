package com.mistech.mistechmod.stall;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.tea.TeaIngredients;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Moenda do Gnomo: bauzinho das ervas (in), bauzinho dos pos (out), carga de Cristal Sintonizado e os pedidos.
 * O gnomo faz viagens: anda ate as ervas, pega, anda ate o moedor, moi, anda ate o outro bau e guarda. Um pedido e uma
 * mascara de ervas (bits de Mistech.HERBS) e quantas porcoes; cada porcao gasta 1 de cada erva e 1 de carga por erva.
 */
public class StallBlockEntity extends BlockEntity {
    public static final int CHARGE_PER_CRYSTAL = 32, MAX_CHARGE = 256, MAX_ORDERS = 4, BATCH = 8;
    public static final int IDLE = 0, TO_IN = 1, PICK = 2, TO_GRIND = 3, GRIND = 4, TO_OUT = 5, DROP = 6, BACK = 7, BACK_IN = 8;
    /** Duracao de cada etapa, em ticks. */
    public static final int[] TICKS = {0, 22, 12, 32, 72, 46, 12, 40, 22};

    /** Na mascara do pedido do Bar, este bit quer dizer frasco (sem ele, xicara). */
    public static final int BOTTLE = 1 << 16;
    /** Pedido feito com uma Mistura de Ervas pronta do bau (os bits das ervas dizem qual mistura). Bar e Tabacaria. */
    public static final int BLEND = 1 << 17;
    private static final int HERBS = 0xFFFF;

    /** As ervas de uma pilha de Mistura de Ervas, como bits; 0 se nao for mistura. */
    public static int blendBits(ItemStack s) {
        if (!s.is(Mistech.HERB_BLEND)) {
            return 0;
        }
        int m = 0;
        for (int i : s.getOrDefault(Mistech.BLEND.get(), java.util.List.<Integer>of())) {
            m |= i >= 0 && i < 16 ? 1 << i : 0;
        }
        return m;
    }

    /** As misturas diferentes que estao no bau das ervas. */
    public List<Integer> blends() {
        List<Integer> out = new ArrayList<>();
        for (ItemStack s : in.getItems()) {
            int m = blendBits(s);
            if (wrapped() && m != 0 && m < 1 << kinds() && !out.contains(m)) {
                out.add(m);
            }
        }
        return out;
    }

    public int countBlend(int herbs) {
        int n = 0;
        for (ItemStack s : in.getItems()) {
            n += blendBits(s) == (herbs & HERBS) ? s.getCount() : 0;
        }
        return n;
    }

    /** Os bits 0..6 sao as ervas, 7 e o cogumelo (so no Bar); BOTTLE e o recipiente. */
    public record Order(int mask, int qty) {
        public boolean has(int i) {
            return (mask & 1 << i) != 0;
        }
    }

    private final SimpleContainer in = box(), out = box();
    private final List<Order> orders = new ArrayList<>();
    private int charge, phase;
    private long phaseStart;
    private ItemStack carry = ItemStack.EMPTY;

    public StallBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.STALL_BE.get(), pos, state);
    }

    private SimpleContainer box() {
        return new SimpleContainer(27) {
            @Override
            public void setChanged() {
                super.setChanged();
                markUpdated();
            }

            @Override
            public boolean stillValid(Player player) {
                return !isRemoved() && player.distanceToSqr(worldPosition.getCenter()) < 64;
            }
        };
    }

    public StallBlock.Kind kind() {
        return getBlockState().getBlock() instanceof StallBlock b ? b.kind() : StallBlock.Kind.MILL;
    }

    public boolean roll() {
        return kind() == StallBlock.Kind.ROLL;
    }

    /** Bar e Tabacaria fazem uma coisa por porcao, num recipiente (xicara/frasco, papel/folha de tabaco) que o BOTTLE escolhe. */
    public boolean wrapped() {
        return kind() != StallBlock.Kind.MILL;
    }

    /** O recipiente deste pedido: xicara ou frasco no Bar; papel de canhamo ou folha de tabaco seca na Tabacaria. */
    public net.minecraft.world.item.Item container(int mask) {
        if (roll()) {
            return (mask & BOTTLE) != 0 ? Mistech.TOBACCO.dried().get() : Mistech.HEMP_PAPER.get();
        }
        return vessel(mask);
    }

    public boolean bar() {
        return getBlockState().getBlock() instanceof StallBlock b && b.kind() == StallBlock.Kind.BAR;
    }

    /** Quantos ingredientes existem: a Moenda so mói ervas, o Bar tambem usa cogumelo. */
    public int kinds() {
        return Mistech.HERBS.size() + (bar() ? 1 : 0);
    }

    public ItemStack icon(int i) {
        return bar() ? TeaIngredients.icon(i) : new ItemStack((roll() ? Mistech.HERBS.get(i).ground() : Mistech.HERBS.get(i).dried()).get());
    }

    /** Este item serve como o ingrediente i? Moenda: erva seca. Bar: erva seca, moida ou cogumelo. */
    private boolean matches(ItemStack s, int i) {
        if (roll()) {
            return s.is(Mistech.HERBS.get(i).ground());
        }
        if (!bar()) {
            return Mistech.herbIndexOfDried(s) == i;
        }
        return !s.is(Mistech.TEA) && !s.is(Mistech.TEA_CUP) && !s.is(Mistech.RUNE_INK) && TeaIngredients.of(s).equals(List.of(i));
    }

    public int count(int i) {
        int n = 0;
        for (ItemStack s : in.getItems()) {
            n += matches(s, i) ? s.getCount() : 0;
        }
        return n;
    }

    public static net.minecraft.world.item.Item vessel(int mask) {
        return (mask & BOTTLE) != 0 ? Items.GLASS_BOTTLE : Mistech.CLAY_CUP.get();
    }

    private void take(int i, int n) {
        for (ItemStack s : in.getItems()) {
            if (n > 0 && matches(s, i)) {
                int k = Math.min(n, s.getCount());
                s.shrink(k);
                n -= k;
            }
        }
    }

    public SimpleContainer input() {
        return in;
    }

    public SimpleContainer output() {
        return out;
    }

    public int getCharge() {
        return charge;
    }

    public int getPhase() {
        return phase;
    }

    public long getPhaseStart() {
        return phaseStart;
    }

    public ItemStack getCarry() {
        return carry;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public MenuProvider chestMenu(boolean herbs) {
        return new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, herbs ? in : out),
                Component.translatable((herbs ? "mistech.stall.in" : "mistech.stall.out") + (bar() ? ".bar" : roll() ? ".roll" : "")));
    }

    public boolean addCrystal() {
        if (charge + CHARGE_PER_CRYSTAL > MAX_CHARGE) {
            return false;
        }
        charge += CHARGE_PER_CRYSTAL;
        markUpdated();
        return true;
    }

    /** Quantas porcoes desta mistura da para fazer com o que esta no bau. */
    public int available(int mask) {
        if ((mask & BLEND) != 0) {
            return wrapped() ? Math.min(countBlend(mask), in.countItem(container(mask))) : 0;
        }
        int n = Integer.MAX_VALUE;
        for (int i = 0; i < kinds(); i++) {
            if ((mask & 1 << i) != 0) {
                n = Math.min(n, count(i));
            }
        }
        n = n == Integer.MAX_VALUE ? 0 : n;
        return wrapped() ? Math.min(n, in.countItem(container(mask))) : n;
    }

    public boolean order(int mask, int qty) {
        int kinds = Integer.bitCount(mask & HERBS);
        if (orders.size() >= MAX_ORDERS || kinds < 1 || kinds > 3 || (mask & HERBS) >= 1 << kinds() || (mask & ~(wrapped() ? HERBS | BOTTLE | BLEND : HERBS)) != 0) {
            return false;
        }
        int n = Math.min(Math.min(qty, 64), available(mask));
        if (n <= 0) {
            return false;
        }
        orders.add(new Order(mask, n));
        markUpdated();
        return true;
    }

    /** Cancela o que ainda nao foi pego do bau (a viagem em andamento termina). A mascara confere se a fila nao andou. */
    public void cancel(int index, int mask) {
        if (index >= 0 && index < orders.size() && orders.get(index).mask() == mask) {
            orders.remove(index);
            markUpdated();
        }
    }

    /** Carga por porcao: a Moenda gasta 1 por erva, o Bar 1 por cha. */
    public int cost(int mask) {
        return wrapped() ? 1 : Integer.bitCount(mask & HERBS);
    }

    private void go(int next) {
        phase = next;
        phaseStart = level == null ? 0 : level.getGameTime();
        markUpdated();
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch);
        }
    }

    public void serverTick(ServerLevel level) {
        if (phase == IDLE) {
            if (!orders.isEmpty() && charge >= cost(orders.get(0).mask())) {
                go(TO_IN);
            }
            return;
        }
        long t = level.getGameTime() - phaseStart;
        if (phase == GRIND && t % 12 == 0) {
            sound(bar() ? SoundEvents.BREWING_STAND_BREW : roll() ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.GRINDSTONE_USE, 0.35F, 1.1F + level.getRandom().nextFloat() * 0.2F);
            BlockPos g = StallBlock.cell(worldPosition, getBlockState().getValue(StallBlock.FACING), 4);
            level.sendParticles(bar() ? ParticleTypes.WITCH : roll() ? ParticleTypes.SMOKE : ParticleTypes.CRIT, g.getX() + 0.5, g.getY() + 0.9, g.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.05);
        }
        if (t < TICKS[phase]) {
            return;
        }
        switch (phase) {
            case PICK -> {
                if (pick()) {
                    sound(SoundEvents.ITEM_PICKUP, 0.4F, 1.2F);
                    go(TO_GRIND);
                }
            }
            case DROP -> {
                ItemStack rest = out.addItem(carry);
                if (!rest.isEmpty()) {
                    carry = rest; // bau dos pos cheio: espera abrir espaco
                    return;
                }
                carry = ItemStack.EMPTY;
                sound(SoundEvents.CHEST_CLOSE, 0.4F, 1.5F);
                go(BACK); // volta andando para o balcao antes de comecar outro
            }
            case TO_IN -> {
                sound(SoundEvents.CHEST_OPEN, 0.4F, 1.5F);
                go(PICK);
            }
            case TO_GRIND -> go(GRIND);
            case GRIND -> go(TO_OUT);
            case BACK, BACK_IN -> go(IDLE);
            default -> go(DROP);
        }
    }

    /** Tira as ervas do bau para esta viagem. Se alguem levou as ervas, o pedido e cancelado. */
    private boolean pick() {
        Order o = orders.isEmpty() ? null : orders.get(0);
        int kinds = o == null ? 1 : Integer.bitCount(o.mask() & HERBS), cost = o == null ? 1 : cost(o.mask());
        List<Integer> herbs = new ArrayList<>();
        for (int i = 0; o != null && i < kinds(); i++) {
            if (o.has(i)) {
                herbs.add(i);
            }
        }
        ItemStack made = o == null ? ItemStack.EMPTY : roll() ? Mistech.withBlend((o.mask() & BOTTLE) != 0 ? Mistech.CIGAR : Mistech.JOINT, List.copyOf(herbs))
                : bar() ? Mistech.withBlend((o.mask() & BOTTLE) != 0 ? Mistech.TEA : Mistech.TEA_CUP, List.copyOf(herbs))
                : kinds == 1 ? new ItemStack(Mistech.HERBS.get(herbs.get(0)).ground().get()) : Mistech.withBlend(Mistech.HERB_BLEND, List.copyOf(herbs));
        int each = wrapped() ? 1 : kinds; // como no pilao: a Moenda da uma porcao de po por erva
        int n = o == null ? 0 : Math.min(Math.min(o.qty(), available(o.mask())), Math.min(Math.max(1, Math.min(BATCH, made.getMaxStackSize()) / each), charge / cost));
        if (n <= 0) {
            if (o != null && available(o.mask()) <= 0) {
                orders.remove(0);
            }
            go(BACK_IN);
            return false;
        }
        if ((o.mask() & BLEND) != 0) { // uma mistura pronta por porcao
            int left = n;
            for (ItemStack s : in.getItems()) {
                if (left > 0 && blendBits(s) == (o.mask() & HERBS)) {
                    int k = Math.min(left, s.getCount());
                    s.shrink(k);
                    left -= k;
                }
            }
        } else {
            for (int i : herbs) {
                take(i, n);
            }
        }
        if (wrapped()) {
            in.removeItemType(container(o.mask()), n);
        }
        in.setChanged();
        charge -= n * cost;
        carry = made.copyWithCount(n * each);
        if (o.qty() - n <= 0) {
            orders.remove(0);
        } else {
            orders.set(0, new Order(o.mask(), o.qty() - n));
        }
        return true;
    }

    /** Desmontou: devolve as pecas, o gnomo no pote e o que estava guardado. A carga que sobrou vira cristais inteiros. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level == null) {
            return;
        }
        Containers.dropContents(level, pos, in);
        Containers.dropContents(level, pos, out);
        for (ItemStack s : List.of(carry, new ItemStack(Items.CHEST, 2), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(bar() ? Mistech.CAULDRON_ITEM.get() : roll() ? Mistech.ROLLING_MAT_ITEM.get() : Mistech.GRINDER_ITEM.get()),
                new ItemStack(Mistech.BOTTLED_GNOME_ITEM.get()), new ItemStack(Mistech.TUNED_CRYSTAL.get(), charge / CHARGE_PER_CRYSTAL))) {
            if (!s.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
            }
        }
    }

    private void markUpdated() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        load(input.childOrEmpty("In"), in);
        load(input.childOrEmpty("Out"), out);
        charge = input.getIntOr("Charge", 0);
        phase = Math.max(0, Math.min(BACK_IN, input.getIntOr("Phase", 0)));
        phaseStart = input.getLongOr("PhaseStart", 0L);
        carry = input.read("Carry", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        orders.clear();
        for (int v : input.getIntArray("Orders").orElse(new int[0])) {
            orders.add(new Order(v >> 8, v & 255));
        }
    }

    private static void load(ValueInput from, SimpleContainer to) {
        NonNullList<ItemStack> list = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(from, list);
        for (int i = 0; i < 27; i++) {
            to.getItems().set(i, list.get(i)); // direto na lista: nao avisa mudanca enquanto carrega
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("In"), in.getItems());
        ContainerHelper.saveAllItems(output.child("Out"), out.getItems());
        output.putInt("Charge", charge);
        output.putInt("Phase", phase);
        output.putLong("PhaseStart", phaseStart);
        if (!carry.isEmpty()) {
            output.store("Carry", ItemStack.OPTIONAL_CODEC, carry);
        }
        output.putIntArray("Orders", orders.stream().mapToInt(o -> o.mask() << 8 | o.qty()).toArray());
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LogUtils.getLogger())) {
            TagValueOutput o = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(o);
            return o.buildResult();
        }
    }
}
