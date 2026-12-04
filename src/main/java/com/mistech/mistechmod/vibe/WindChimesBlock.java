package com.mistech.mistechmod.vibe;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sinos de Vento: pendurados embaixo de um bloco. Tocam sozinhos ao ar livre, bem mais com chuva e trovoada,
 * e sobem a Vibe em volta (ver Vibe.decor).
 */
public class WindChimesBlock extends net.minecraft.world.level.block.BaseEntityBlock {
    public static final MapCodec<WindChimesBlock> CODEC = simpleCodec(WindChimesBlock::new);
    private static final VoxelShape SHAPE = Block.box(4.0, 4.0, 4.0, 12.0, 16.0, 12.0);

    public WindChimesBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<WindChimesBlock> codec() {
        return CODEC;
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WindChimesBlockEntity(pos, state);
    }

    /** Quanto os tubos balançam agora (graus): trovoada 22, chuva 12, tempo bom 4; num canto fechado, um quarto disso. */
    public static float swing(Level level, BlockPos pos) {
        float amp = level.isThundering() ? 22F : level.isRaining() ? 12F : 4F;
        return open(level, pos) ? amp : amp / 4F;
    }

    /** Pega vento: pelo menos 2 dos 4 lados livres. */
    static boolean open(Level level, BlockPos pos) {
        int free = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            free += level.getBlockState(pos.relative(d)).isAir() ? 1 : 0;
        }
        return free >= 2;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int odds = !open(level, pos) ? 200 : level.isThundering() ? 3 : level.isRaining() ? 8 : 40;
        if (random.nextInt(odds) == 0) {
            float pitch = 0.8F + random.nextInt(5) * 0.15F; // 5 tubos, 5 notas
            level.playLocalSound(pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.5F, pitch, false);
            level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4F, pitch, false);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
