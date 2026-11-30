package com.mistech.mistechmod.rune;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Pedra Rúnica ancestral: uma pedra velha com uma runa gasta em volta. Sóbrio, só se veem riscos; com Visão a runa
 * brilha (client.RuneStoneRenderer) e botão direito ensina essa runa ao jogador (Mistech.KNOWN_RUNES).
 * Aparece pelo mundo (worldgen); o Pêndulo e os gnomos ajudam a achar a mais próxima (RuneLocator).
 */
public class RuneStoneBlock extends BaseEntityBlock {
    public static final MapCodec<RuneStoneBlock> CODEC = simpleCodec(RuneStoneBlock::new);
    public static final EnumProperty<RuneType> RUNE = EnumProperty.create("rune", RuneType.class, RuneType::basic);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public RuneStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RUNE, RuneType.FIRE));
    }

    @Override
    protected MapCodec<RuneStoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        RuneType rune = state.getValue(RUNE);
        Component name = Component.translatable(rune.key());
        if (!player.hasEffect(Mistech.VISION)) {
            player.sendOverlayMessage(Component.translatable("mistech.rune.blind"));
            return InteractionResult.SUCCESS;
        }
        List<String> known = player.getData(Mistech.KNOWN_RUNES);
        if (known.contains(rune.getSerializedName())) {
            player.sendOverlayMessage(Component.translatable("mistech.rune.known", name));
            return InteractionResult.SUCCESS;
        }
        List<String> updated = new ArrayList<>(known);
        updated.add(rune.getSerializedName());
        player.setData(Mistech.KNOWN_RUNES, updated);
        player.sendOverlayMessage(Component.translatable("mistech.rune.learned", name));
        com.mistech.mistechmod.guide.GuideBookItem.giveOnce(player, Mistech.RUNE_GRIMOIRE.get(), "runes");
        server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 60, 0.4, 0.5, 0.4, 0.8);
        server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.03);
        server.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RuneStoneBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RUNE);
    }
}
