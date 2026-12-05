package com.mistech.mistechmod.vibe;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

/**
 * Apanhador de Sonhos: pendurado na parede. Quem dorme a noite inteira com um a até 6 blocos sonha:
 * uma dica (erva, Pedra Rúnica ou ditado de gnomo) e um presente curto ao acordar.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public class DreamcatcherBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<DreamcatcherBlock> CODEC = simpleCodec(DreamcatcherBlock::new);
    private static final int RANGE = 6;
    /** Presentes do sonho: efeito e duração em ticks. */
    private static final List<MobEffectInstance> GIFTS = List.of(
            new MobEffectInstance(MobEffects.LUCK, 6000), new MobEffectInstance(MobEffects.REGENERATION, 600),
            new MobEffectInstance(MobEffects.HASTE, 3600), new MobEffectInstance(MobEffects.SPEED, 3600));

    public DreamcatcherBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<DreamcatcherBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Vai na parede clicada; FACING = para onde a frente aponta (pra fora da parede). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) {
            face = context.getHorizontalDirection().getOpposite();
        }
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction back = state.getValue(FACING).getOpposite();
        return level.getBlockState(pos.relative(back)).isFaceSturdy(level, pos.relative(back), back.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(2, 1, 0, 14, 15, 2);
            case WEST -> Block.box(14, 1, 2, 16, 15, 14);
            case EAST -> Block.box(0, 1, 2, 2, 15, 14);
            default -> Block.box(2, 1, 14, 14, 15, 16);
        };
    }

    @SubscribeEvent
    static void onWake(PlayerWakeUpEvent event) {
        Player player = event.getEntity();
        if (event.wakeImmediately() || !(player.level() instanceof ServerLevel level)) {
            return; // levantou no meio da noite: não sonhou
        }
        BlockPos at = player.blockPosition();
        boolean near = BlockPos.betweenClosedStream(at.offset(-RANGE, -3, -RANGE), at.offset(RANGE, 3, RANGE))
                .anyMatch(p -> level.getBlockState(p).getBlock() instanceof DreamcatcherBlock);
        if (!near) {
            return;
        }
        player.sendSystemMessage(Component.translatable("mistech.dream.says").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(" "))
                .append(com.mistech.mistechmod.gnome.GnomeHints.hint(level, at).copy().withStyle(ChatFormatting.ITALIC)));
        // dormiu sob a Aurora (a noite que acabou de passar): sonha em dobro, dois presentes
        boolean aurora = com.mistech.mistechmod.sky.SkyEvents.forNight(level, com.mistech.mistechmod.sky.SkyEvents.day(level) - 1)
                == com.mistech.mistechmod.sky.SkyEvent.AURORA && com.mistech.mistechmod.sky.SkyEvents.cold(level, at);
        for (int i = 0; i < (aurora ? 2 : 1); i++) {
            player.addEffect(new MobEffectInstance(GIFTS.get(level.getRandom().nextInt(GIFTS.size()))));
        }
    }
}
