package com.mistech.mistechmod.harmony;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cano de Cobre Cantante: liga geradores, máquinas e baterias. Reto quando só tem as duas pontas opostas
 * (mostra a cápsula de vidro com o fio roxo), senão é um nó com braços. Acende enquanto passa Vibe.
 */
public class CopperPipeBlock extends Block implements VibeBlock, EntityBlock {
    public static final MapCodec<CopperPipeBlock> CODEC = simpleCodec(CopperPipeBlock::new);
    public static final Map<Direction, BooleanProperty> PROPS = PipeBlock.PROPERTY_BY_DIRECTION;
    public static final EnumProperty<Straight> STRAIGHT = EnumProperty.create("straight", Straight.class);
    public static final BooleanProperty FLOWING = BooleanProperty.create("flowing");
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    public enum Straight implements StringRepresentable {
        NONE("none"), X("x"), Y("y"), Z("z");

        private final String name;

        Straight(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static {
        VoxelShape core = Block.box(4.5, 4.5, 4.5, 11.5, 11.5, 11.5);
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape s = core;
            for (Direction d : Direction.values()) {
                if ((mask & (1 << d.ordinal())) != 0) {
                    s = Shapes.or(s, arm(d));
                }
            }
            SHAPES[mask] = s;
        }
    }

    private static VoxelShape arm(Direction d) {
        return switch (d) {
            case DOWN -> Block.box(5, 0, 5, 11, 5, 11);
            case UP -> Block.box(5, 11, 5, 11, 16, 11);
            case NORTH -> Block.box(5, 5, 0, 11, 11, 5);
            case SOUTH -> Block.box(5, 5, 11, 11, 11, 16);
            case WEST -> Block.box(0, 5, 5, 5, 11, 11);
            case EAST -> Block.box(11, 5, 5, 16, 11, 11);
        };
    }

    public CopperPipeBlock(Properties properties) {
        super(properties);
        BlockState s = stateDefinition.any().setValue(STRAIGHT, Straight.NONE).setValue(FLOWING, false);
        for (BooleanProperty p : PROPS.values()) {
            s = s.setValue(p, false);
        }
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<CopperPipeBlock> codec() {
        return CODEC;
    }

    /** Encaixa em outro cano ou em qualquer bloco de Vibe, a não ser que a Chave tenha desconectado esse lado (aqui ou no cano vizinho). */
    static boolean connects(BlockGetter level, BlockPos pos, Direction d) {
        BlockPos n = pos.relative(d);
        BlockState ns = level.getBlockState(n);
        if (!(ns.getBlock() instanceof VibeBlock) || CopperPipeBlockEntity.modeAt(level, pos, d) == CopperPipeBlockEntity.Mode.NONE) {
            return false;
        }
        return !(ns.getBlock() instanceof CopperPipeBlock) || CopperPipeBlockEntity.modeAt(level, n, d.getOpposite()) != CopperPipeBlockEntity.Mode.NONE;
    }

    private static boolean cut(BlockGetter level, BlockPos pos, Direction d) {
        return CopperPipeBlockEntity.modeAt(level, pos, d) == CopperPipeBlockEntity.Mode.NONE;
    }

    /** Recalcula o formato depois que a Chave mexeu num lado (os vizinhos se atualizam sozinhos se mudar). */
    void refresh(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockState n = shape(s, level, pos, axisOf(s));
        if (n != s) {
            level.setBlock(pos, n, 3);
        }
        for (Direction d : Direction.values()) { // cano vizinho precisa olhar o nosso modo de novo
            BlockPos np = pos.relative(d);
            BlockState ns = level.getBlockState(np);
            if (ns.getBlock() instanceof CopperPipeBlock other) {
                BlockState nn = other.shape(ns, level, np, axisOf(ns));
                if (nn != ns) {
                    level.setBlock(np, nn, 3);
                }
            }
        }
    }

    /**
     * Liga nos vizinhos de verdade. Com 0 ou 1 ligação o cano fica reto (no eixo da ligação, ou no que já tinha),
     * para não sobrar um toco apontando para o nada.
     */
    private BlockState shape(BlockState s, BlockGetter level, BlockPos pos, Direction.Axis fallback) {
        int count = 0;
        Direction only = null;
        for (Direction d : Direction.values()) {
            boolean c = connects(level, pos, d);
            s = s.setValue(PROPS.get(d), c);
            if (c) {
                count++;
                only = d;
            }
        }
        if (count <= 1) {
            Direction.Axis axis = only != null ? only.getAxis() : fallback;
            Direction a = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
            s = s.setValue(PROPS.get(a), !cut(level, pos, a)).setValue(PROPS.get(a.getOpposite()), !cut(level, pos, a.getOpposite()));
        }
        Straight st = Straight.NONE;
        if (count <= 2) {
            if (s.getValue(PROPS.get(Direction.EAST)) && s.getValue(PROPS.get(Direction.WEST))) {
                st = Straight.X;
            } else if (s.getValue(PROPS.get(Direction.UP)) && s.getValue(PROPS.get(Direction.DOWN))) {
                st = Straight.Y;
            } else if (s.getValue(PROPS.get(Direction.NORTH)) && s.getValue(PROPS.get(Direction.SOUTH))) {
                st = Straight.Z;
            }
        }
        return s.setValue(STRAIGHT, st);
    }

    private static Direction.Axis axisOf(BlockState s) {
        return switch (s.getValue(STRAIGHT)) {
            case X -> Direction.Axis.X;
            case Y -> Direction.Axis.Y;
            default -> Direction.Axis.Z;
        };
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return shape(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos(), ctx.getClickedFace().getAxis());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return shape(state, level, pos, axisOf(state));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(FLOWING)) {
            return;
        }
        if (VibeNetwork.stillFlowing(level, pos)) {
            level.scheduleTick(pos, this, VibeNetwork.GLOW_TICKS);
        } else {
            level.setBlock(pos, state.setValue(FLOWING, false), 2);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CopperPipeBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            if (state.getValue(PROPS.get(d))) {
                mask |= 1 << d.ordinal();
            }
        }
        return SHAPES[mask];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STRAIGHT, FLOWING);
        PROPS.values().forEach(builder::add);
    }
}
