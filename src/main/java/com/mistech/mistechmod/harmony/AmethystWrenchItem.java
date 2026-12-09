package com.mistech.mistechmod.harmony;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Chave de Ametista (como no Pipez): clique num braço do cano alterna aquela entrada entre normal, só puxa e só põe.
 * Agachado, desconecta a entrada; agachado no miolo, na face de uma entrada desconectada, religa.
 */
public class AmethystWrenchItem extends Item {
    public AmethystWrenchItem(Properties properties) {
        super(properties);
    }

    /**
     * A entrada (braço) que o jogador clicou: se o clique caiu num braço, é a direção desse braço, seja qual for
     * a face do braço que levou o clique; se caiu no miolo, é a face clicada (serve para religar um lado desconectado).
     */
    static Direction entrance(UseOnContext ctx) {
        net.minecraft.world.phys.Vec3 v = ctx.getClickLocation().subtract(net.minecraft.world.phys.Vec3.atCenterOf(ctx.getClickedPos()));
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z);
        double max = Math.max(ax, Math.max(ay, az));
        if (max <= 3.6 / 16.0) { // miolo (vai até 3.5/16 do centro)
            return ctx.getClickedFace();
        }
        if (max == ax) {
            return v.x > 0 ? Direction.EAST : Direction.WEST;
        }
        if (max == ay) {
            return v.y > 0 ? Direction.UP : Direction.DOWN;
        }
        return v.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CopperPipeBlock pipe)) {
            return InteractionResult.PASS;
        }
        Player player = ctx.getPlayer();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof CopperPipeBlockEntity be)) {
            return InteractionResult.PASS;
        }
        Direction side = entrance(ctx);
        CopperPipeBlockEntity.Mode cur = be.mode(side);
        CopperPipeBlockEntity.Mode mode;
        if (player != null && player.isShiftKeyDown()) { // agachado: desconecta / religa
            mode = cur == CopperPipeBlockEntity.Mode.NONE ? CopperPipeBlockEntity.Mode.NORMAL : CopperPipeBlockEntity.Mode.NONE;
        } else if (cur == CopperPipeBlockEntity.Mode.NONE) {
            return InteractionResult.PASS; // entrada desconectada só volta agachado
        } else { // normal -> só puxa -> só põe -> normal
            mode = cur == CopperPipeBlockEntity.Mode.PUSH ? CopperPipeBlockEntity.Mode.NORMAL : cur.next();
        }
        be.setMode(side, mode);
        pipe.refresh(level, pos);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F + mode.ordinal() * 0.15F);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable(mode.key()));
        }
        return InteractionResult.SUCCESS;
    }
}
