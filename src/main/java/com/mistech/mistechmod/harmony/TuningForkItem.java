package com.mistech.mistechmod.harmony;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Diapasão de Cobre: clique numa máquina da Harmonia para ouvir a nota dela e ver se o cobre e a nota estão
 * afinados; agachado, passa a máquina para a próxima nota (Dó, Ré, Mi... Si). Ver {@link Tuning}.
 */
public class TuningForkItem extends Item {
    public TuningForkItem(Properties properties) {
        super(properties);
    }

    /** Agachado o jogo pula o clique do bloco e chega aqui: muda a nota. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Tunable t = Tuning.at(ctx.getLevel(), ctx.getClickedPos());
        if (t == null || ctx.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        if (ctx.getLevel() instanceof ServerLevel level) {
            Tuning.fork(level, t, ctx.getPlayer(), ctx.getPlayer().isSecondaryUseActive());
        }
        return InteractionResult.SUCCESS;
    }
}
