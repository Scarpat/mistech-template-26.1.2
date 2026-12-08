package com.mistech.mistechmod.gnome;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.HerbSpiral;
import com.mistech.mistechmod.herb.HerbSpiralBlock;
import com.mistech.mistechmod.herb.HerbSpiralBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gnomo Jardineiro: sai do Gnomo Engarrafado usado no centro da Espiral de Ervas e mora nela. Sempre visível.
 * Passeia devagar de canteiro em canteiro mexendo na terra (TENDING: agacha e cava com a pazinha); onde há erva madura,
 * colhe (ela rebrota) e guarda no cesto. Cesto cheio: leva tudo para um baú (simples ou duplo) ou barril encostado no
 * jardim, abrindo e fechando a tampa. Sem baú encostado, segura o cesto cheio e para de colher.
 * Shift + mão vazia: volta para o pote (Gnomo Engarrafado), devolvendo o cesto.
 */
public class GardenerGnomeEntity extends GnomeEntity {
    private static final int BASKET = 32, LEASH = 5;
    private static final EntityDataAccessor<Boolean> TENDING = SynchedEntityData.defineId(GardenerGnomeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HARVEST = SynchedEntityData.defineId(GardenerGnomeEntity.class, EntityDataSerializers.BOOLEAN);
    private @Nullable BlockPos home;
    private final List<ItemStack> basket = new ArrayList<>();
    /** A próxima colheita não coube no cesto: conta como cheio até esvaziar no baú. */
    private boolean packed;

    public GardenerGnomeEntity(EntityType<? extends GardenerGnomeEntity> type, Level level) {
        super(type, level);
    }

    /** Solta um jardineiro na espiral com o centro em {@code stone}. */
    public static void release(ServerLevel level, BlockPos stone) {
        GardenerGnomeEntity g = Mistech.GARDENER_GNOME.get().spawn(level, HerbSpiral.cell(stone, 0).above(), EntitySpawnReason.TRIGGERED); // no canteiro mais baixo: o pilar do centro é alto
        if (g != null) {
            g.home = stone.immutable();
            g.setPersistenceRequired();
            g.poof(level);
            g.giggle();
            level.playSound(null, stone, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
    }

    /** Os jardineiros que moram nesta espiral. */
    public static List<GardenerGnomeEntity> of(ServerLevel level, BlockPos stone) {
        return level.getEntitiesOfClass(GardenerGnomeEntity.class, new AABB(stone).inflate(LEASH + 4), g -> stone.equals(g.home));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TENDING, false);
        builder.define(HARVEST, false);
    }

    /** Tem colheita no cesto (o modelo mostra os raminhos saindo dele). */
    public boolean hasHarvest() {
        return entityData.get(HARVEST);
    }

    /** Mexendo na terra de um canteiro (o GnomeModel agacha e cava). */
    public boolean isTending() {
        return entityData.get(TENDING);
    }

    void setTending(boolean tending) {
        entityData.set(TENDING, tending);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GardenGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean fades() {
        return false;
    }

    private int carried() {
        return basket.stream().mapToInt(ItemStack::getCount).sum();
    }

    private boolean full() {
        return packed || carried() >= BASKET;
    }

    private void stash(List<ItemStack> items) {
        for (ItemStack s : items) {
            for (ItemStack b : basket) {
                if (ItemStack.isSameItemSameComponents(b, s) && b.getCount() < b.getMaxStackSize()) {
                    int move = Math.min(s.getCount(), b.getMaxStackSize() - b.getCount());
                    b.grow(move);
                    s.shrink(move);
                }
            }
            if (!s.isEmpty()) {
                basket.add(s.copy());
            }
        }
    }

    /** Um baú (simples ou duplo) ou barril encostado no jardim 3x3, o mais perto do centro; null se não há. */
    private @Nullable BlockPos chest(ServerLevel level) {
        if (home == null) {
            return null;
        }
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-2, -1, -2), home.offset(2, 1, 2))) {
            boolean garden = Math.abs(p.getX() - home.getX()) <= 1 && Math.abs(p.getZ() - home.getZ()) <= 1 && p.getY() == home.getY();
            if (!garden && container(level, p) != null && (best == null || p.distSqr(home) < best.distSqr(home))) {
                best = p.immutable();
            }
        }
        return best;
    }

    /** O inventário do baú/barril em {@code p}; o baú duplo vem inteiro. */
    private static @Nullable Container container(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof ChestBlock chest) {
            return ChestBlock.getContainer(chest, s, level, p, true);
        }
        return s.is(Blocks.BARREL) && level.getBlockEntity(p) instanceof Container c ? c : null;
    }

    /** Abre ou fecha a tampa do baú (o duplo anima as duas metades) ou a boca do barril. */
    private static void lid(ServerLevel level, BlockPos p, boolean open) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof ChestBlock) {
            level.blockEvent(p, s.getBlock(), 1, open ? 1 : 0);
            level.playSound(null, p, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.4F, 1.3F);
        } else if (s.is(Blocks.BARREL)) {
            level.setBlock(p, s.setValue(BarrelBlock.OPEN, open), Block.UPDATE_ALL);
            level.playSound(null, p, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4F, 1.3F);
        }
    }

    /** Põe o que cabe do cesto no baú; o que não couber continua no cesto. */
    private void deposit(ServerLevel level, BlockPos at) {
        Container c = container(level, at);
        if (c == null) {
            return;
        }
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack s : basket) {
            ItemStack rest = HopperBlockEntity.addItem(null, c, s, (Direction) null);
            if (!rest.isEmpty()) {
                left.add(rest);
            }
        }
        basket.clear();
        basket.addAll(left);
        packed = false;
        swing(InteractionHand.MAIN_HAND);
        level.playSound(null, at, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.NEUTRAL, 0.7F, 1.3F);
        giggle();
    }

    private static boolean isSpiral(ServerLevel level, BlockPos home) {
        BlockState s = level.getBlockState(home);
        return s.is(Mistech.HERB_SPIRAL) && s.getValue(HerbSpiralBlock.PART) == HerbSpiralBlock.CENTER;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && hasHarvest() == basket.isEmpty()) {
            entityData.set(HARVEST, !basket.isEmpty());
        }
        if (!(level() instanceof ServerLevel server) || home == null || tickCount % 40 != 0) {
            return;
        }
        if (!isSpiral(server, home)) { // a espiral foi desfeita: volta para o pote
            backToJar(server, null);
        } else if (distanceToSqr(Vec3.atCenterOf(home)) > LEASH * LEASH) { // fugiu do jardim: volta num puf
            getNavigation().stop();
            snapTo(home.getX() + 1.5, home.getY() + 1, home.getZ() + 1.5, getYRot(), getXRot());
            poof(server);
        }
    }

    private void backToJar(ServerLevel server, @Nullable Player player) {
        for (ItemStack s : basket) {
            spawnAtLocation(server, s);
        }
        basket.clear();
        ItemStack jar = new ItemStack(Mistech.BOTTLED_GNOME_ITEM.get());
        if (player == null || !player.getInventory().add(jar)) {
            spawnAtLocation(server, jar);
        }
        poof(server);
        discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level() instanceof ServerLevel server) {
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                backToJar(server, player);
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(full() && chest(server) == null ? Component.translatable("mistech.gardener.no_chest", carried(), BASKET)
                    : Component.translatable("mistech.gardener.basket", carried(), BASKET));
            giggle();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void dropCarried() {
        // o cesto não cai quando apanha; só quando morre ou volta para o pote
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack s : basket) {
            spawnAtLocation(level, s);
        }
        basket.clear();
        spawnAtLocation(level, new ItemStack(Mistech.BOTTLED_GNOME_ITEM.get()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (home != null) {
            output.store("Home", BlockPos.CODEC, home);
        }
        output.store("Basket", ItemStack.CODEC.listOf(), List.copyOf(basket));
        output.putBoolean("Packed", packed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        basket.clear();
        input.read("Basket", ItemStack.CODEC.listOf()).ifPresent(basket::addAll);
        packed = input.getBooleanOr("Packed", false);
    }

    /**
     * O dia do jardineiro: colher canteiro maduro; cesto cheio = levar ao baú encostado; no resto do tempo, andar
     * devagar até um canteiro qualquer e mexer na terra um pouco.
     */
    static class GardenGoal extends Goal {
        private enum Job { HARVEST, DEPOSIT, TEND }

        private final GardenerGnomeEntity gnome;
        private @Nullable BlockPos target;
        private Job job = Job.TEND;
        private boolean working;
        private int work, stuck, rest, fails;
        private double best = Double.MAX_VALUE;
        private @Nullable Vec3 look;

        GardenGoal(GardenerGnomeEntity gnome) {
            this.gnome = gnome;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return gnome.home != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true; // senão o goal só roda em ticks pares ou ímpares (conforme o id) e contas com tickCount % 10 nunca batem
        }

        @Override
        public void stop() {
            gnome.setTending(false);
        }

        @Override
        public void tick() {
            if (!(gnome.level() instanceof ServerLevel level) || gnome.home == null) {
                return;
            }
            if (rest > 0) {
                rest--;
                return;
            }
            if (target == null) {
                pick(level);
                if (target == null) {
                    rest = 40;
                    return;
                }
                stuck = 0;
                fails = 0;
                best = Double.MAX_VALUE;
                working = false;
                look = null;
            }
            Vec3 c = Vec3.atCenterOf(target);
            if (!working) {
                // em cima do canteiro: a altura da terra dele; baú/barril: chega do lado
                BlockState bs = level.getBlockState(target);
                double y = bs.is(Mistech.HERB_SPIRAL) && bs.getValue(HerbSpiralBlock.PART) < HerbSpiralBlock.CENTER
                        ? target.getY() + HerbSpiralBlock.HEIGHTS[bs.getValue(HerbSpiralBlock.PART)] / 16.0 : target.getY();
                double dx = gnome.getX() - c.x, dz = gnome.getZ() - c.z;
                double reach = job == Job.DEPOSIT ? 1.6 : 0.6;
                if (dx * dx + dz * dz > reach * reach || (job != Job.DEPOSIT && Math.abs(gnome.getY() - y) > 0.3)) {
                    walk(level, c.x, y, c.z, job == Job.TEND ? 0.6 : 0.85);
                    return;
                }
                gnome.getNavigation().stop();
                working = true;
                if (job == Job.DEPOSIT) {
                    lid(level, target, true);
                    work = 20;
                } else {
                    // olha para a terra de uma das ervas do canteiro, nunca para o muro
                    BlockState here = level.getBlockState(target);
                    if (here.is(Mistech.HERB_SPIRAL) && here.getValue(HerbSpiralBlock.PART) < HerbSpiralBlock.CENTER) {
                        float[] p = HerbSpiralBlock.slotPos(here.getValue(HerbSpiralBlock.PART), gnome.getRandom().nextInt(HerbSpiralBlockEntity.SLOTS));
                        look = new Vec3(target.getX() + p[0], target.getY() + p[1], target.getZ() + p[2]);
                    }
                    gnome.setTending(true);
                    work = job == Job.HARVEST ? 25 : 40 + gnome.getRandom().nextInt(41); // mexe na terra por 2 a 4 s
                }
            }
            if (job == Job.DEPOSIT || look == null) {
                gnome.getLookControl().setLookAt(c.x, target.getY() + 0.8, c.z);
            } else {
                gnome.getLookControl().setLookAt(look.x, look.y, look.z);
                double lx = look.x - gnome.getX(), lz = look.z - gnome.getZ();
                if (lx * lx + lz * lz > 0.01) { // o corpo vira junto, para cavar de frente para a erva
                    float yaw = (float) (net.minecraft.util.Mth.atan2(lz, lx) * net.minecraft.util.Mth.RAD_TO_DEG) - 90F;
                    gnome.setYRot(yaw);
                    gnome.yBodyRot = yaw;
                }
            }
            if (job != Job.DEPOSIT && work % 12 == 0) { // mesmo ritmo da pazinha no GnomeModel
                dig(level);
            }
            if (--work > 0) {
                return;
            }
            if (job == Job.DEPOSIT) {
                gnome.deposit(level, target);
                lid(level, target, false);
            } else if (job == Job.HARVEST && level.getBlockEntity(target) instanceof HerbSpiralBlockEntity bed) {
                for (int s = 0; s < HerbSpiralBlockEntity.SLOTS; s++) { // uma erva por vez, só o que cabe no cesto
                    List<ItemStack> got = bed.harvestSlot(level, s, BASKET - gnome.carried());
                    if (got != null) {
                        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, got.get(0).getItem()), c.x, gnome.getY() + 0.3, c.z, 8, 0.2, 0.15, 0.2, 0.05);
                        gnome.stash(got);
                    }
                }
                if (bed.hasRipe()) { // sobrou erva madura que não coube: hora de ir ao baú
                    gnome.packed = true;
                }
            }
            gnome.setTending(false);
            target = null;
            rest = job == Job.TEND ? 20 + gnome.getRandom().nextInt(40) : 10;
        }

        /**
         * Anda pelo jardim de canteiro em canteiro, seguindo o anel (assim nunca atravessa o pilar do centro), com o
         * MoveControl direto: a navegação do vanilla não acha caminho em cima dos canteiros baixos e fica marcando
         * passo no lugar (era o gnomo girando no próprio eixo). Degrau alto, ele pula sozinho (MoveControl).
         * Sem chegar mais perto em 40 ticks, dá um pulinho até o próximo ponto; na 3ª vez, desiste do alvo.
         */
        private void walk(ServerLevel level, double x, double y, double z, double speed) {
            BlockPos home = gnome.home;
            int at = ringIndex(gnome.getX(), gnome.getZ()), to = ringIndex(x, z);
            double wx = x, wy = y, wz = z;
            if (to < 0) { // baú: vai primeiro até o canteiro mais perto dele
                to = nearestRing(x, z);
            }
            if (at == -2) { // fora do jardim: entra pelo canteiro mais perto
                at = nearestRing(gnome.getX(), gnome.getZ());
                int[] p = HerbSpiralBlock.place(at, 8, 8);
                BlockPos cell = HerbSpiral.cell(home, at);
                if (ringIndex(x, z) != -1 || at != to) {
                    wx = cell.getX() + p[0] / 16.0;
                    wz = cell.getZ() + p[1] / 16.0;
                    wy = cell.getY() + HerbSpiralBlock.HEIGHTS[at] / 16.0;
                }
            } else if (at >= 0 && at != to) { // um canteiro por vez, pelo caminho mais curto do anel
                int n = HerbSpiral.RING.length, step = Math.floorMod(to - at, n) <= n / 2 ? 1 : -1;
                int next = Math.floorMod(at + step, n);
                BlockPos cell = HerbSpiral.cell(home, next);
                wx = cell.getX() + 0.5;
                wz = cell.getZ() + 0.5;
                wy = cell.getY() + HerbSpiralBlock.HEIGHTS[next] / 16.0;
            } // em cima do centro (at == -1): vai reto e desce do pilar
            gnome.getNavigation().stop();
            gnome.getMoveControl().setWantedPosition(wx, wy, wz, speed);
            double hx = wx - gnome.getX(), hz = wz - gnome.getZ();
            if (wy - gnome.getY() > 0.5 && hx * hx + hz * hz < 1.2 && gnome.onGround()) { // degrau alto (do 1º ao último canteiro): pulinho
                hop(level, wx, wy, wz);
            }
            double d = gnome.distanceToSqr(wx, wy, wz);
            if (d < best - 0.09) {
                best = d;
                stuck = 0;
            } else if (++stuck > 40) {
                stuck = 0;
                best = Double.MAX_VALUE;
                if (++fails >= 3) { // não tem jeito: troca de alvo
                    target = null;
                    rest = 20;
                    return;
                }
                hop(level, wx, wy, wz);
            }
        }

        /** Pulinho de gnomo em arco até o ponto. */
        private void hop(ServerLevel level, double x, double y, double z) {
            Vec3 d = new Vec3(x - gnome.getX(), 0, z - gnome.getZ());
            double len = Math.max(0.1, d.length());
            double up = 0.42 + Math.max(0, y - gnome.getY()) * 0.15;
            gnome.setDeltaMovement(d.x / len * Math.min(0.35, len * 0.3), up, d.z / len * Math.min(0.35, len * 0.3));
            gnome.needsSync = true;
            level.sendParticles(ParticleTypes.POOF, gnome.getX(), gnome.getY() + 0.1, gnome.getZ(), 3, 0.15, 0.05, 0.15, 0.01);
            gnome.giggle();
        }

        /** Em que canteiro do anel está o ponto (0..7); -1 = centro; -2 = fora do jardim. */
        private int ringIndex(double x, double z) {
            int dx = (int) Math.floor(x) - gnome.home.getX(), dz = (int) Math.floor(z) - gnome.home.getZ();
            if (Math.abs(dx) > 1 || Math.abs(dz) > 1) {
                return -2;
            }
            for (int i = 0; i < HerbSpiral.RING.length; i++) {
                if (HerbSpiral.RING[i][0] == dx && HerbSpiral.RING[i][1] == dz) {
                    return i;
                }
            }
            return -1;
        }

        private int nearestRing(double x, double z) {
            int best = 0;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < HerbSpiral.RING.length; i++) {
                BlockPos c = HerbSpiral.cell(gnome.home, i);
                double d = Math.pow(c.getX() + 0.5 - x, 2) + Math.pow(c.getZ() + 0.5 - z, 2);
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            return best;
        }

        /** Uma pazada: terra voando do canteiro, braço descendo e, às vezes, o barulhinho. */
        private void dig(ServerLevel level) {
            gnome.swing(InteractionHand.MAIN_HAND);
            Vec3 look = gnome.getLookAngle();
            double x = gnome.getX() + look.x * 0.35, z = gnome.getZ() + look.z * 0.35;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.FARMLAND.defaultBlockState()), x, gnome.getY() + 0.1, z, 4, 0.1, 0.05, 0.1, 0.05);
            if (gnome.getRandom().nextInt(3) == 0) {
                level.playSound(null, gnome.blockPosition(), gnome.getRandom().nextBoolean() ? SoundEvents.HOE_TILL : SoundEvents.GRASS_HIT,
                        SoundSource.NEUTRAL, 0.25F, 1.4F);
            }
        }

        private void pick(ServerLevel level) {
            BlockPos home = gnome.home;
            if (!isSpiral(level, home)) {
                return; // espiral desfeita: espera
            }
            if (gnome.full()) {
                BlockPos chest = gnome.chest(level);
                if (chest != null) {
                    target = chest;
                    job = Job.DEPOSIT;
                    return;
                } // sem baú encostado: segura o cesto cheio e só cuida da terra
            } else {
                List<BlockPos> ripe = HerbSpiral.ripe(level, home, gnome.blockPosition());
                if (!ripe.isEmpty()) {
                    target = ripe.get(0);
                    job = Job.HARVEST;
                    return;
                }
            }
            if (gnome.getRandom().nextInt(3) == 0) { // passeia até um canteiro qualquer
                target = HerbSpiral.cell(home, gnome.getRandom().nextInt(HerbSpiral.RING.length));
                job = Job.TEND;
            }
        }
    }
}
