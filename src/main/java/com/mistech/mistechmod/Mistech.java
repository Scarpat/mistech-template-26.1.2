package com.mistech.mistechmod;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Mistech.MODID)
public class Mistech {
    public static final String MODID = "mistech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Mistech(IEventBus modEventBus) {
        LOGGER.info("Mistech V2 loading");
    }
}
