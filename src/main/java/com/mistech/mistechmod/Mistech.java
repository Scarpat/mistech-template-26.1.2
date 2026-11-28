package com.mistech.mistechmod;

import java.util.List;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.herb.DryingRackBlock;
import com.mistech.mistechmod.herb.DryingRackBlockEntity;
import com.mistech.mistechmod.herb.HerbCropBlock;
import com.mistech.mistechmod.herb.WildHerbBlock;
import com.mistech.mistechmod.vibe.PendulumItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Mistech.MODID)
public class Mistech {
    public static final String MODID = "mistech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /**
     * Uma erva da Sintonia: a planta silvestre achada no mundo (dá sementes), a plantação em terra arada
     * (8 estágios; maconha e tabaco crescem até quase 2 blocos) e o "fruto" colhido dela. Onde nasce: data/mistech/neoforge/biome_modifier/wild_<erva>.json
     */
    public record Herb(DeferredBlock<WildHerbBlock> wild, DeferredBlock<HerbCropBlock> crop,
                       DeferredItem<BlockItem> seeds, DeferredItem<Item> product, DeferredItem<Item> dried) {}

    public static final Herb SAGE = herb("sage", "sage_leaf", MapColor.COLOR_LIGHT_GREEN, false);
    public static final Herb LAVENDER = herb("lavender", "lavender_flower", MapColor.COLOR_PURPLE, false);
    public static final Herb CHAMOMILE = herb("chamomile", "chamomile_flower", MapColor.SNOW, false);
    public static final Herb ROSEMARY = herb("rosemary", "rosemary_sprig", MapColor.COLOR_GREEN, false);
    public static final Herb CANNABIS = herb("cannabis", "cannabis_leaf", MapColor.PLANT, true);
    public static final Herb TOBACCO = herb("tobacco", "tobacco_leaf", MapColor.COLOR_PINK, true);
    public static final Herb BELLADONNA = herb("belladonna", "belladonna_berries", MapColor.COLOR_BLACK, false);
    public static final List<Herb> HERBS = List.of(SAGE, LAVENDER, CHAMOMILE, ROSEMARY, CANNABIS, TOBACCO, BELLADONNA);

    // ----- Varal de Secagem: erva fresca pendurada vira erva seca
    public static final DeferredBlock<DryingRackBlock> DRYING_RACK = BLOCKS.registerBlock("drying_rack", DryingRackBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> DRYING_RACK_ITEM = ITEMS.registerSimpleBlockItem(DRYING_RACK);
    public static final Supplier<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK_BE = BLOCK_ENTITIES.register("drying_rack",
            () -> new BlockEntityType<>(DryingRackBlockEntity::new, DRYING_RACK.get()));

    // ----- Pêndulo: sente a Vibe do lugar
    public static final DeferredItem<PendulumItem> PENDULUM = ITEMS.registerItem("pendulum", PendulumItem::new, p -> p.stacksTo(1));

    /** A versão seca de uma erva fresca, ou null se o item não seca no varal. */
    public static @Nullable Item driedOf(ItemStack stack) {
        for (Herb h : HERBS) {
            if (stack.is(h.product())) {
                return h.dried().get();
            }
        }
        return null;
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("mistech", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mistech"))
            .icon(() -> LAVENDER.product().get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(PENDULUM);
                output.accept(DRYING_RACK_ITEM);
                HERBS.forEach(h -> {
                output.accept(h.wild());
                output.accept(h.seeds());
                output.accept(h.product());
                output.accept(h.dried());
                });
            })
            .build());

    public Mistech(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }

    private static Herb herb(String name, String product, MapColor color, boolean tall) {
        DeferredBlock<WildHerbBlock> wild = BLOCKS.registerBlock("wild_" + name, WildHerbBlock::new,
                p -> p.mapColor(color).noCollision().instabreak().sound(SoundType.GRASS)
                        .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
        ITEMS.registerSimpleBlockItem(wild);
        DeferredBlock<HerbCropBlock> crop = BLOCKS.registerBlock(name, tall ? HerbCropBlock.Tall::new : HerbCropBlock::new,
                p -> p.mapColor(color).noCollision().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
        DeferredItem<BlockItem> seeds = ITEMS.registerItem(name + "_seeds", p -> new BlockItem(crop.get(), p.useItemDescriptionPrefix()));
        return new Herb(wild, crop, seeds, ITEMS.registerSimpleItem(product), ITEMS.registerSimpleItem("dried_" + product));
    }
}
