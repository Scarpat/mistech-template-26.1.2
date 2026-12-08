package com.mistech.mistechmod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class GnomeRenderState extends LivingEntityRenderState {
    /** 0..1 durante o golpe com o cajado. */
    public float attackAnim;
    /** Dançando ao som de tambor ou flauta. */
    public boolean dancing;
    /** Trabalhando na Moenda: o cajado fica encostado no balcao. */
    public boolean worker;
    /** Girando a manivela: o angulo dela, em radianos (NaN = nao esta girando). */
    public float crank = Float.NaN;
    /** Jardineiro mexendo na terra: agachado, cavando com a pazinha. */
    public boolean tending;
    /** Jardineiro com colheita no cesto: os raminhos aparecem saindo dele. */
    public boolean basketHerbs;
}
