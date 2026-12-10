package com.mistech.mistechmod;

import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import com.mistech.mistechmod.herb.BlendItem;
import com.mistech.mistechmod.herb.DryingRackBlock;
import com.mistech.mistechmod.herb.DryingRackBlockEntity;
import com.mistech.mistechmod.herb.HerbCropBlock;
import com.mistech.mistechmod.herb.IncenseHolderBlock;
import com.mistech.mistechmod.herb.IncenseHolderBlockEntity;
import com.mistech.mistechmod.herb.MortarBlock;
import com.mistech.mistechmod.herb.MortarBlockEntity;
import com.mistech.mistechmod.herb.WildHerbBlock;
import com.mistech.mistechmod.gnome.GnomeEntity;
import com.mistech.mistechmod.ritual.CarvingBlock;
import com.mistech.mistechmod.ritual.CarvingBlockEntity;
import com.mistech.mistechmod.ritual.ChargedCampfireBlock;
import com.mistech.mistechmod.ritual.TotemBlock;
import com.mistech.mistechmod.ritual.TotemDesign;
import com.mistech.mistechmod.ritual.CrushedAmethystItem;
import com.mistech.mistechmod.ritual.FluteItem;
import com.mistech.mistechmod.ritual.KnifeItem;
import com.mistech.mistechmod.rune.RuneStoneBlock;
import com.mistech.mistechmod.rune.RuneStoneBlockEntity;
import com.mistech.mistechmod.smoke.RollingMatBlock;
import com.mistech.mistechmod.tuning.DrumBlock;
import com.mistech.mistechmod.tuning.DrumBlockEntity;
import com.mistech.mistechmod.smoke.RollingMatBlockEntity;
import com.mistech.mistechmod.smoke.SmokeItem;
import com.mistech.mistechmod.tea.CupBlock;
import com.mistech.mistechmod.tea.CupBlockEntity;
import com.mistech.mistechmod.tea.CupItem;
import com.mistech.mistechmod.tea.KettleBlock;
import com.mistech.mistechmod.tea.KettleBlockEntity;
import com.mistech.mistechmod.tea.TeaIngredients;
import com.mistech.mistechmod.tea.TeaItem;
import com.mistech.mistechmod.tea.VisionEffect;
import com.mistech.mistechmod.vibe.PendulumItem;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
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
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** As ervas de uma mistura: posições em HERBS, sem repetir, em ordem. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Integer>>> BLEND = COMPONENTS.registerComponentType("blend",
            b -> b.persistent(Codec.INT.listOf()).networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list())));

    /**
     * Uma erva da Sintonia: a planta silvestre achada no mundo (dá sementes), a plantação em terra arada
     * (8 estágios; maconha e tabaco crescem até quase 2 blocos), o "fruto" colhido dela, a versão seca e a moída.
     * Onde nasce: data/mistech/neoforge/biome_modifier/wild_<erva>.json. {@code color} é a cor do pó.
     */
    public record Herb(String name, int color, DeferredBlock<WildHerbBlock> wild, DeferredBlock<HerbCropBlock> crop,
                       DeferredItem<BlockItem> seeds, DeferredItem<Item> product, DeferredItem<Item> dried, DeferredItem<Item> ground) {}

    public static final Herb SAGE = herb("sage", "sage_leaf", 0xA9C995, MapColor.COLOR_LIGHT_GREEN, false);
    public static final Herb LAVENDER = herb("lavender", "lavender_flower", 0xAD7FE8, MapColor.COLOR_PURPLE, false);
    public static final Herb CHAMOMILE = herb("chamomile", "chamomile_flower", 0xF4DB62, MapColor.SNOW, false);
    public static final Herb ROSEMARY = herb("rosemary", "rosemary_sprig", 0x4FA86E, MapColor.COLOR_GREEN, false);
    public static final Herb CANNABIS = herb("cannabis", "cannabis_leaf", 0x93B84A, MapColor.PLANT, true);
    public static final Herb TOBACCO = herb("tobacco", "tobacco_leaf", 0xB06E30, MapColor.COLOR_PINK, true);
    public static final Herb BELLADONNA = herb("belladonna", "belladonna_berries", 0x5A3470, MapColor.COLOR_BLACK, false);
    public static final List<Herb> HERBS = List.of(SAGE, LAVENDER, CHAMOMILE, ROSEMARY, CANNABIS, TOBACCO, BELLADONNA);

    // ----- Varal de Secagem: erva fresca pendurada vira erva seca
    public static final DeferredBlock<DryingRackBlock> DRYING_RACK = BLOCKS.registerBlock("drying_rack", DryingRackBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> DRYING_RACK_ITEM = ITEMS.registerSimpleBlockItem(DRYING_RACK);
    public static final Supplier<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK_BE = BLOCK_ENTITIES.register("drying_rack",
            () -> new BlockEntityType<>(DryingRackBlockEntity::new, DRYING_RACK.get()));

    // ----- Pilão (com o socador junto): até 3 ervas secas viram erva moída (uma erva) ou Mistura de Ervas (várias)
    public static final DeferredBlock<MortarBlock> MORTAR = BLOCKS.registerBlock("mortar", MortarBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(1.5F).sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> MORTAR_ITEM = ITEMS.registerSimpleBlockItem(MORTAR);
    public static final Supplier<BlockEntityType<MortarBlockEntity>> MORTAR_BE = BLOCK_ENTITIES.register("mortar",
            () -> new BlockEntityType<>(MortarBlockEntity::new, MORTAR.get()));
    public static final DeferredItem<BlendItem> HERB_BLEND = ITEMS.registerItem("herb_blend", BlendItem::new);

    // ----- Incenso (erva moída ou mistura + graveto + favo de mel) e o Incensário onde queima
    /** Incenso: guarda as ervas no componente mistech:blend. Uma erva = incenso puro; varias = incenso de mistura. */
    public static final DeferredItem<BlendItem> INCENSE = ITEMS.registerItem("incense", BlendItem::new);
    public static final DeferredBlock<IncenseHolderBlock> INCENSE_HOLDER = BLOCKS.registerBlock("incense_holder", IncenseHolderBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOD).noOcclusion()
                    .lightLevel(s -> s.getValue(IncenseHolderBlock.LIT) ? 3 : 0));
    public static final DeferredItem<BlockItem> INCENSE_HOLDER_ITEM = ITEMS.registerSimpleBlockItem(INCENSE_HOLDER);
    public static final Supplier<BlockEntityType<IncenseHolderBlockEntity>> INCENSE_HOLDER_BE = BLOCK_ENTITIES.register("incense_holder",
            () -> new BlockEntityType<>(IncenseHolderBlockEntity::new, INCENSE_HOLDER.get()));

    // ----- Chá: Bule no fogo, mexido no modo "mãos à obra"; o chá guarda os ingredientes no componente mistech:blend
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    /** Visão: deixa ver os gnomos. Vem do chá de cogumelo (seguro) e do chá de beladona (com risco). */
    public static final DeferredHolder<MobEffect, MobEffect> VISION = MOB_EFFECTS.register("vision", VisionEffect::new);
    public static final DeferredBlock<KettleBlock> KETTLE = BLOCKS.registerBlock("kettle", KettleBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0F).sound(SoundType.DECORATED_POT).noOcclusion());
    public static final DeferredItem<BlockItem> KETTLE_ITEM = ITEMS.registerSimpleBlockItem(KETTLE);
    public static final Supplier<BlockEntityType<KettleBlockEntity>> KETTLE_BE = BLOCK_ENTITIES.register("kettle",
            () -> new BlockEntityType<>(KettleBlockEntity::new, KETTLE.get(), Mistech.CAULDRON.get()));
    public static final DeferredItem<TeaItem> TEA = ITEMS.registerItem("tea", TeaItem::new,
            p -> p.stacksTo(16).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK).usingConvertsTo(Items.GLASS_BOTTLE));
    /**
     * Xícara de barro: crua (barro + forno = xícara); pega água num lago e chá na panela, como a garrafa.
     * Shift + botão direito coloca no chão (bloco "cup", vazia, com água ou com chá).
     */
    public static final DeferredItem<Item> UNFIRED_CLAY_CUP = ITEMS.registerSimpleItem("unfired_clay_cup");
    public static final DeferredBlock<CupBlock> CUP = BLOCKS.registerBlock("cup", CupBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).instabreak().sound(SoundType.DECORATED_POT).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final Supplier<BlockEntityType<CupBlockEntity>> CUP_BE = BLOCK_ENTITIES.register("cup",
            () -> new BlockEntityType<>(CupBlockEntity::new, CUP.get()));
    public static final DeferredItem<CupItem> CLAY_CUP = ITEMS.registerItem("clay_cup", p -> new CupItem(CUP.get(), p, 0));
    public static final DeferredItem<CupItem> WATER_CUP = ITEMS.registerItem("water_cup", p -> new CupItem(CUP.get(), p, 1), p -> p.stacksTo(16));
    public static final DeferredItem<CupItem> TEA_CUP = ITEMS.registerItem("tea_cup", p -> new CupItem(CUP.get(), p, 2),
            p -> p.stacksTo(16).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK).usingConvertsTo(CLAY_CUP.get()));

    // ----- Fumo: Esteira de Bolar (modo "mãos à obra") faz Baseado (papel de cânhamo) e Charuto (folha de tabaco)
    /** Tragadas que faltam num baseado/charuto aceso (sem o componente = apagado). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PUFFS = COMPONENTS.registerComponentType("puffs",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredItem<Item> HEMP_PAPER = ITEMS.registerSimpleItem("hemp_paper");
    public static final DeferredBlock<RollingMatBlock> ROLLING_MAT = BLOCKS.registerBlock("rolling_mat", RollingMatBlock::new,
            p -> p.mapColor(MapColor.COLOR_YELLOW).strength(0.3F).sound(SoundType.BAMBOO).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> ROLLING_MAT_ITEM = ITEMS.registerSimpleBlockItem(ROLLING_MAT);
    public static final Supplier<BlockEntityType<RollingMatBlockEntity>> ROLLING_MAT_BE = BLOCK_ENTITIES.register("rolling_mat",
            () -> new BlockEntityType<>(RollingMatBlockEntity::new, ROLLING_MAT.get()));
    public static final DeferredItem<SmokeItem> JOINT = ITEMS.registerItem("joint", SmokeItem::new, p -> p.stacksTo(16));
    public static final DeferredItem<SmokeItem> CIGAR = ITEMS.registerItem("cigar", SmokeItem::new, p -> p.stacksTo(16));

    // ----- Gnomos: só aparecem para quem está com Visão (gnome.GnomeSpawner)
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<GnomeEntity>> GNOME = ENTITY_TYPES.registerEntityType("gnome",
            GnomeEntity::new, MobCategory.CREATURE, b -> b.sized(0.5F, 0.9F).eyeHeight(0.7F).clientTrackingRange(8));
    public static final DeferredItem<SpawnEggItem> GNOME_SPAWN_EGG = ITEMS.registerItem("gnome_spawn_egg", SpawnEggItem::new,
            p -> p.spawnEgg(GNOME.get()));
    /** Banda de Um Gnomo Só: gnomo familiar que toca os rituais no lugar do dono (gnome.BandGnomeEntity). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.mistech.mistechmod.gnome.BandGnomeEntity>> BAND_GNOME = ENTITY_TYPES.registerEntityType("band_gnome",
            com.mistech.mistechmod.gnome.BandGnomeEntity::new, MobCategory.MISC, b -> b.sized(0.5F, 0.9F).eyeHeight(0.7F).clientTrackingRange(8));
    public static final DeferredItem<com.mistech.mistechmod.gnome.BandGnomeEntity.BandItem> ONE_GNOME_BAND = ITEMS.registerItem("one_gnome_band",
            com.mistech.mistechmod.gnome.BandGnomeEntity.BandItem::new, p -> p.stacksTo(1));

    // ----- Ressonância, entrada: o Tambor (a Roda de Sintonia e o ritual vêm depois)
    public static final DeferredBlock<DrumBlock> DRUM = BLOCKS.registerBlock("drum", DrumBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> DRUM_ITEM = ITEMS.registerSimpleBlockItem(DRUM);
    public static final Supplier<BlockEntityType<DrumBlockEntity>> DRUM_BE = BLOCK_ENTITIES.register("drum",
            () -> new BlockEntityType<>(DrumBlockEntity::new, DRUM.get()));

    // ----- Rituais: faca, instrumentos, Ametista Fragmentada e Fogueira Carregada
    // ----- Roupas de gnomo: diminuem o jogador e dão Sorte (efeito em gnome/GnomeClothes; também nos slots do Curios)
    /** Sem asset de armadura: o modelo próprio é desenhado por client/GnomeClothesLayer. */
    private static DeferredItem<Item> gnomeClothes(String name, net.minecraft.world.entity.EquipmentSlot slot) {
        return ITEMS.registerSimpleItem(name, p -> p.stacksTo(1).component(DataComponents.EQUIPPABLE,
                net.minecraft.world.item.equipment.Equippable.builder(slot)
                        .setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER).build()));
    }
    public static final DeferredItem<Item> GNOME_HAT = gnomeClothes("gnome_hat", net.minecraft.world.entity.EquipmentSlot.HEAD);
    public static final DeferredItem<Item> GNOME_TUNIC = gnomeClothes("gnome_tunic", net.minecraft.world.entity.EquipmentSlot.CHEST);
    public static final DeferredItem<Item> GNOME_BOOTS = gnomeClothes("gnome_boots", net.minecraft.world.entity.EquipmentSlot.FEET);

    public static final DeferredItem<KnifeItem> KNIFE = ITEMS.registerItem("knife", KnifeItem::new, p -> p.durability(64));
    public static final DeferredItem<FluteItem> FLUTE = ITEMS.registerItem("flute", FluteItem::new, p -> p.stacksTo(1));
    // Instrumentos de mão: tocam como a flauta, cada um puxa um ritual (RitualCircle.decide)
    public static final DeferredItem<com.mistech.mistechmod.ritual.InstrumentItem> RAIN_STICK = ITEMS.registerItem("rain_stick",
            p -> new com.mistech.mistechmod.ritual.InstrumentItem(p, com.mistech.mistechmod.ritual.RitualCircle.Instrument.RAIN_STICK,
                    net.minecraft.world.item.ItemUseAnimation.BOW, net.minecraft.sounds.SoundEvents.BRUSH_GRAVEL, 0.6F, 1.2F), p -> p.stacksTo(1));
    public static final DeferredItem<com.mistech.mistechmod.ritual.InstrumentItem> RATTLE = ITEMS.registerItem("rattle",
            p -> new com.mistech.mistechmod.ritual.InstrumentItem(p, com.mistech.mistechmod.ritual.RitualCircle.Instrument.RATTLE,
                    net.minecraft.world.item.ItemUseAnimation.BRUSH, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 1.6F), p -> p.stacksTo(1));
    public static final DeferredItem<com.mistech.mistechmod.ritual.InstrumentItem> DIDGERIDOO = ITEMS.registerItem("didgeridoo",
            p -> new com.mistech.mistechmod.ritual.InstrumentItem(p, com.mistech.mistechmod.ritual.RitualCircle.Instrument.DIDGERIDOO,
                    net.minecraft.world.item.ItemUseAnimation.TOOT_HORN, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.5F, 1.0F), p -> p.stacksTo(1));
    public static final DeferredBlock<com.mistech.mistechmod.tuning.SingingBowlBlock> SINGING_BOWL = BLOCKS.registerBlock("singing_bowl",
            com.mistech.mistechmod.tuning.SingingBowlBlock::new, p -> p.mapColor(MapColor.GOLD).strength(1.0F).sound(SoundType.METAL).noOcclusion());
    public static final DeferredItem<BlockItem> SINGING_BOWL_ITEM = ITEMS.registerSimpleBlockItem(SINGING_BOWL);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.tuning.SingingBowlBlockEntity>> SINGING_BOWL_BE = BLOCK_ENTITIES.register("singing_bowl",
            () -> new BlockEntityType<>(com.mistech.mistechmod.tuning.SingingBowlBlockEntity::new, SINGING_BOWL.get()));
    public static final DeferredItem<CrushedAmethystItem> CRUSHED_AMETHYST = ITEMS.registerItem("crushed_amethyst", CrushedAmethystItem::new);
    public static final DeferredBlock<ChargedCampfireBlock> CHARGED_CAMPFIRE = BLOCKS.registerBlock("charged_campfire", ChargedCampfireBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()
                    .lightLevel(s -> s.getValue(net.minecraft.world.level.block.CampfireBlock.LIT) ? 15 : 0));

    /** Totens: a faca entalha uma tora descascada (CARVING_LOG, minigame) até virar um Totem de animal-espírito. */
    public static final DeferredBlock<CarvingBlock> CARVING_LOG = BLOCKS.registerBlock("carving_log", CarvingBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final Supplier<BlockEntityType<CarvingBlockEntity>> CARVING_BE = BLOCK_ENTITIES.register("carving_log",
            () -> new BlockEntityType<>(CarvingBlockEntity::new, CARVING_LOG.get()));
    public static final DeferredBlock<TotemBlock> TOTEM = BLOCKS.registerBlock("totem", TotemBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion()
                    .lightLevel(s -> s.getValue(TotemBlock.AWAKE) ? 6 : 0));
    /** Cristal Sintonizado: sai do Ritual da Sintonia (tambor + flauta na roda); a primeira peça que guarda Vibe. */
    public static final DeferredItem<Item> TUNED_CRYSTAL = ITEMS.registerSimpleItem("tuned_crystal",
            p -> p.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<BlockItem> TOTEM_ITEM = ITEMS.registerSimpleBlockItem(TOTEM);

    // ----- Runas: Pedras Rúnicas pelo mundo ensinam as runas (com Visão); o Pêndulo e os gnomos ajudam a achar
    public static final DeferredBlock<RuneStoneBlock> RUNE_STONE = BLOCKS.registerBlock("rune_stone", RuneStoneBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(2.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> RUNE_STONE_ITEM = ITEMS.registerSimpleBlockItem(RUNE_STONE);
    public static final Supplier<BlockEntityType<RuneStoneBlockEntity>> RUNE_STONE_BE = BLOCK_ENTITIES.register("rune_stone",
            () -> new BlockEntityType<>(RuneStoneBlockEntity::new, RUNE_STONE.get()));
    /** O santuário em ruínas com a Pedra Rúnica no centro (worldgen: configured_feature/rune_stone.json). */
    public static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, MODID);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, com.mistech.mistechmod.rune.RuneShrineFeature> RUNE_SHRINE =
            FEATURES.register("rune_shrine", com.mistech.mistechmod.rune.RuneShrineFeature::new);
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, MODID);
    public static final DeferredHolder<PoiType, PoiType> RUNE_STONE_POI = POI_TYPES.register("rune_stone",
            () -> new PoiType(java.util.Set.copyOf(RUNE_STONE.get().getStateDefinition().getPossibleStates()), 0, 1));
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    /** As runas que o jogador já aprendeu ("fire", "water"...). Fica com ele ao morrer. */
    /** Os livros-guia que o jogador já ganhou ("herbal", "runes"): cada um vem uma vez só. */
    public static final Supplier<AttachmentType<List<String>>> GUIDES_GIVEN = ATTACHMENT_TYPES.register("guides_given",
            () -> AttachmentType.<List<String>>builder(() -> List.of()).serialize(Codec.STRING.listOf().fieldOf("guides")).copyOnDeath().build());
    public static final Supplier<AttachmentType<List<String>>> KNOWN_RUNES = ATTACHMENT_TYPES.register("known_runes",
            () -> AttachmentType.<List<String>>builder(() -> List.of()).serialize(Codec.STRING.listOf().fieldOf("runes")).copyOnDeath()
                    .sync((holder, to) -> holder == to, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

    // ----- Escrita rúnica: Tinta Rúnica (panela: água + erva + Ametista Fragmentada), Pena e Escrivaninha -> Papel Rúnico
    /** A runa escrita num Papel Rúnico ("fire", "water", "earth", "air"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> RUNE = COMPONENTS.registerComponentType("rune",
            b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredItem<Item> QUILL = ITEMS.registerSimpleItem("quill", p -> p.stacksTo(1));
    public static final DeferredItem<Item> RUNE_INK = ITEMS.registerSimpleItem("rune_ink", p -> p.stacksTo(16));
    public static final DeferredItem<com.mistech.mistechmod.rune.RunePaperItem> RUNE_PAPER = ITEMS.registerItem("rune_paper",
            com.mistech.mistechmod.rune.RunePaperItem::new);
    public static final DeferredItem<com.mistech.mistechmod.rune.RunePaperItem> RUNE_HEMP_PAPER = ITEMS.registerItem("rune_hemp_paper",
            com.mistech.mistechmod.rune.RunePaperItem::new);
    // ----- Jarros: raio perto de um pote vazio vira Raio Engarrafado; tabaco seco no pote atrai um gnomo
    public static final DeferredBlock<com.mistech.mistechmod.jar.GlassJarBlock> GLASS_JAR = BLOCKS.registerBlock("glass_jar",
            com.mistech.mistechmod.jar.GlassJarBlock::new, p -> p.strength(0.3F).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredItem<BlockItem> GLASS_JAR_ITEM = ITEMS.registerSimpleBlockItem(GLASS_JAR);
    public static final DeferredBlock<com.mistech.mistechmod.jar.BottledLightningBlock> BOTTLED_LIGHTNING = BLOCKS.registerBlock("bottled_lightning",
            com.mistech.mistechmod.jar.BottledLightningBlock::new, p -> p.strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 14));
    public static final DeferredItem<BlockItem> BOTTLED_LIGHTNING_ITEM = ITEMS.registerSimpleBlockItem(BOTTLED_LIGHTNING);
    public static final DeferredBlock<com.mistech.mistechmod.jar.BottledGnomeBlock> BOTTLED_GNOME = BLOCKS.registerBlock("bottled_gnome",
            com.mistech.mistechmod.jar.BottledGnomeBlock::new, p -> p.strength(0.3F).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredItem<BlockItem> BOTTLED_GNOME_ITEM = ITEMS.registerSimpleBlockItem(BOTTLED_GNOME);

    // ----- Espiral de Ervas: Pedra-Mãe + 8 pedras em volta viram canteiros em escadinha; com Gnomo Engarrafado, o Gnomo Jardineiro colhe
    public static final DeferredBlock<com.mistech.mistechmod.herb.MotherStoneBlock> MOTHER_STONE = BLOCKS.registerBlock("mother_stone",
            com.mistech.mistechmod.herb.MotherStoneBlock::new, p -> p.mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE)
                    .noOcclusion().requiresCorrectToolForDrops().lightLevel(s -> s.getValue(com.mistech.mistechmod.herb.MotherStoneBlock.ACTIVE) ? 4 : 0));
    public static final DeferredItem<BlockItem> MOTHER_STONE_ITEM = ITEMS.registerSimpleBlockItem(MOTHER_STONE);
    /** A espiral montada (3x3, sem item): canteiros em escadinha em volta do pilar da Pedra-Mãe. */
    public static final DeferredBlock<com.mistech.mistechmod.herb.HerbSpiralBlock> HERB_SPIRAL = BLOCKS.registerBlock("herb_spiral",
            com.mistech.mistechmod.herb.HerbSpiralBlock::new, p -> p.mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion()
                    .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.herb.HerbSpiralBlock.PART) == com.mistech.mistechmod.herb.HerbSpiralBlock.CENTER ? 4 : 0));
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.herb.HerbSpiralBlockEntity>> HERB_SPIRAL_BE = BLOCK_ENTITIES.register("herb_spiral",
            () -> new BlockEntityType<>(com.mistech.mistechmod.herb.HerbSpiralBlockEntity::new, HERB_SPIRAL.get()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.mistech.mistechmod.gnome.GardenerGnomeEntity>> GARDENER_GNOME = ENTITY_TYPES.registerEntityType("gardener_gnome",
            com.mistech.mistechmod.gnome.GardenerGnomeEntity::new, MobCategory.MISC, b -> b.sized(0.5F, 0.9F).eyeHeight(0.7F).clientTrackingRange(8));
    /** Pote de Vagalumes: pote vazio perto de um Arbusto de Vagalumes, no escuro, se enche sozinho. Luz viva e +Vibe. */
    public static final DeferredBlock<com.mistech.mistechmod.jar.FireflyJarBlock> FIREFLY_JAR = BLOCKS.registerBlock("firefly_jar",
            com.mistech.mistechmod.jar.FireflyJarBlock::new, p -> p.strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 10));
    public static final DeferredItem<BlockItem> FIREFLY_JAR_ITEM = ITEMS.registerSimpleBlockItem(FIREFLY_JAR);
    // ----- Vibes da vida: Sinos de Vento (pendurados, tocam com vento/chuva) e Apanhador de Sonhos (parede; sonhos ao dormir)
    public static final DeferredBlock<com.mistech.mistechmod.vibe.WindChimesBlock> WIND_CHIMES = BLOCKS.registerBlock("wind_chimes",
            com.mistech.mistechmod.vibe.WindChimesBlock::new, p -> p.strength(0.5F).sound(SoundType.AMETHYST).noOcclusion().noCollision());
    public static final DeferredItem<BlockItem> WIND_CHIMES_ITEM = ITEMS.registerSimpleBlockItem(WIND_CHIMES);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.vibe.WindChimesBlockEntity>> WIND_CHIMES_BE = BLOCK_ENTITIES.register("wind_chimes",
            () -> new BlockEntityType<>(com.mistech.mistechmod.vibe.WindChimesBlockEntity::new, WIND_CHIMES.get()));
    public static final DeferredBlock<com.mistech.mistechmod.vibe.DreamcatcherBlock> DREAMCATCHER = BLOCKS.registerBlock("dreamcatcher",
            com.mistech.mistechmod.vibe.DreamcatcherBlock::new, p -> p.strength(0.3F).sound(SoundType.WOOL).noOcclusion().noCollision());
    public static final DeferredItem<BlockItem> DREAMCATCHER_ITEM = ITEMS.registerSimpleBlockItem(DREAMCATCHER);
    // ----- Harmonia: Cobre Cantante, canos de Vibe, Portal de Sinos (gerador), Lamparina-Terrário (bateria), Fornalha-Tronco
    public static final DeferredBlock<com.mistech.mistechmod.harmony.SingingCopperBlock> SINGING_COPPER = BLOCKS.registerBlock("singing_copper",
            com.mistech.mistechmod.harmony.SingingCopperBlock::new, p -> p.mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER).requiresCorrectToolForDrops().randomTicks()
                    .lightLevel(s -> 4)); // oxidado continua aceso, vermelho
    public static final DeferredItem<BlockItem> SINGING_COPPER_ITEM = ITEMS.registerSimpleBlockItem(SINGING_COPPER);
    public static final DeferredBlock<com.mistech.mistechmod.harmony.CopperPipeBlock> COPPER_PIPE = BLOCKS.registerBlock("copper_pipe",
            com.mistech.mistechmod.harmony.CopperPipeBlock::new, p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.5F, 6.0F)
                    .sound(SoundType.COPPER).noOcclusion());
    public static final DeferredItem<BlockItem> COPPER_PIPE_ITEM = ITEMS.registerSimpleBlockItem(COPPER_PIPE);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.CopperPipeBlockEntity>> COPPER_PIPE_BE = BLOCK_ENTITIES.register("copper_pipe",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.CopperPipeBlockEntity::new, COPPER_PIPE.get()));
    public static final DeferredItem<com.mistech.mistechmod.harmony.AmethystWrenchItem> AMETHYST_WRENCH = ITEMS.registerItem("amethyst_wrench",
            com.mistech.mistechmod.harmony.AmethystWrenchItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<com.mistech.mistechmod.harmony.TuningForkItem> TUNING_FORK = ITEMS.registerItem("tuning_fork",
            com.mistech.mistechmod.harmony.TuningForkItem::new, p -> p.stacksTo(1));
    public static final DeferredBlock<com.mistech.mistechmod.harmony.BellPortalBlock> BELL_PORTAL = BLOCKS.registerBlock("bell_portal",
            com.mistech.mistechmod.harmony.BellPortalBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> BELL_PORTAL_ITEM = ITEMS.registerSimpleBlockItem(BELL_PORTAL);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.BellPortalBlockEntity>> BELL_PORTAL_BE = BLOCK_ENTITIES.register("bell_portal",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.BellPortalBlockEntity::new, BELL_PORTAL.get()));
    public static final DeferredBlock<com.mistech.mistechmod.harmony.WaterWheelBlock> WATER_WHEEL = BLOCKS.registerBlock("water_wheel",
            com.mistech.mistechmod.harmony.WaterWheelBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> WATER_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(WATER_WHEEL);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.WaterWheelBlockEntity>> WATER_WHEEL_BE = BLOCK_ENTITIES.register("water_wheel",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.WaterWheelBlockEntity::new, WATER_WHEEL.get()));
    public static final DeferredBlock<com.mistech.mistechmod.harmony.WheelBearingBlock> WHEEL_BEARING = BLOCKS.registerBlock("wheel_bearing",
            com.mistech.mistechmod.harmony.WheelBearingBlock::new, p -> p.mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> WHEEL_BEARING_ITEM = ITEMS.registerSimpleBlockItem(WHEEL_BEARING);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TANK_VIBE = COMPONENTS.registerComponentType("tank_vibe",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredBlock<com.mistech.mistechmod.harmony.HarmonicTankBlock> HARMONIC_TANK = BLOCKS.registerBlock("harmonic_tank",
            com.mistech.mistechmod.harmony.HarmonicTankBlock::new, p -> p.mapColor(MapColor.COLOR_ORANGE).strength(2.0F, 6.0F).sound(SoundType.COPPER)
                    .noOcclusion().lightLevel(s -> s.getValue(com.mistech.mistechmod.harmony.HarmonicTankBlock.LIT) ? 6 : 0));
    public static final DeferredItem<com.mistech.mistechmod.harmony.HarmonicTankItem> HARMONIC_TANK_ITEM = ITEMS.registerItem("harmonic_tank",
            p -> new com.mistech.mistechmod.harmony.HarmonicTankItem(HARMONIC_TANK.get(), p.useBlockDescriptionPrefix()));
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.HarmonicTankBlockEntity>> HARMONIC_TANK_BE = BLOCK_ENTITIES.register("harmonic_tank",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.HarmonicTankBlockEntity::new, HARMONIC_TANK.get()));
    /** ponytail: a Lamparina-Terrário saiu do jogo; fica registrada só para mundos antigos, onde vira Tanque Harmônico. */
    public static final DeferredBlock<com.mistech.mistechmod.harmony.VibeLanternBlock> VIBE_LANTERN = BLOCKS.registerBlock("vibe_lantern",
            com.mistech.mistechmod.harmony.VibeLanternBlock::new, p -> p.strength(0.8F).sound(SoundType.GLASS).noOcclusion()
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.harmony.VibeLanternBlock.CHARGE) * 3));
    public static final DeferredItem<BlockItem> VIBE_LANTERN_ITEM = ITEMS.registerSimpleBlockItem(VIBE_LANTERN);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.VibeLanternBlockEntity>> VIBE_LANTERN_BE = BLOCK_ENTITIES.register("vibe_lantern",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.VibeLanternBlockEntity::new, VIBE_LANTERN.get()));
    public static final DeferredBlock<com.mistech.mistechmod.harmony.StumpFurnaceBlock> STUMP_FURNACE = BLOCKS.registerBlock("stump_furnace",
            com.mistech.mistechmod.harmony.StumpFurnaceBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.harmony.StumpFurnaceBlock.LIT) ? 13 : 0));
    public static final DeferredItem<BlockItem> STUMP_FURNACE_ITEM = ITEMS.registerSimpleBlockItem(STUMP_FURNACE);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.harmony.StumpFurnaceBlockEntity>> STUMP_FURNACE_BE = BLOCK_ENTITIES.register("stump_furnace",
            () -> new BlockEntityType<>(com.mistech.mistechmod.harmony.StumpFurnaceBlockEntity::new, STUMP_FURNACE.get()));
    public static final Supplier<net.minecraft.world.inventory.MenuType<com.mistech.mistechmod.harmony.StumpFurnaceMenu>> STUMP_FURNACE_MENU = MENUS.register("stump_furnace",
            () -> new net.minecraft.world.inventory.MenuType<>(com.mistech.mistechmod.harmony.StumpFurnaceMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    // ----- Céu: eventos da noite (sky.SkyEvents), meteoritos com Pó de Estrela e o Astrolábio que prevê
    public static final DeferredItem<Item> STAR_DUST = ITEMS.registerSimpleItem("star_dust");
    public static final DeferredBlock<net.minecraft.world.level.block.Block> METEORITE = BLOCKS.registerSimpleBlock("meteorite",
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(3.0F, 9.0F).sound(SoundType.ANCIENT_DEBRIS).requiresCorrectToolForDrops().lightLevel(s -> 6));
    public static final DeferredItem<BlockItem> METEORITE_ITEM = ITEMS.registerSimpleBlockItem(METEORITE);
    public static final DeferredBlock<com.mistech.mistechmod.sky.CrystalBallBlock> CRYSTAL_BALL = BLOCKS.registerBlock("crystal_ball",
            com.mistech.mistechmod.sky.CrystalBallBlock::new, p -> p.mapColor(MapColor.COLOR_PURPLE).strength(0.6F).sound(SoundType.AMETHYST)
                    .noOcclusion().lightLevel(s -> 7));
    public static final DeferredItem<BlockItem> CRYSTAL_BALL_ITEM = ITEMS.registerSimpleBlockItem(CRYSTAL_BALL);
    public static final DeferredItem<com.mistech.mistechmod.sky.AstrolabeItem> ASTROLABE = ITEMS.registerItem("astrolabe",
            com.mistech.mistechmod.sky.AstrolabeItem::new, p -> p.stacksTo(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.mistech.mistechmod.sky.MeteorEntity>> METEOR = ENTITY_TYPES.registerEntityType("meteor",
            com.mistech.mistechmod.sky.MeteorEntity::new, MobCategory.MISC, b -> b.sized(0.8F, 0.8F).clientTrackingRange(12).updateInterval(1).noLootTable());
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.jar.GlassJarBlockEntity>> GLASS_JAR_BE = BLOCK_ENTITIES.register("glass_jar",
            () -> new BlockEntityType<>(com.mistech.mistechmod.jar.GlassJarBlockEntity::new, GLASS_JAR.get()));

    // ----- Moenda do Gnomo (multibloco): bau, bancada, bau, moedor atras e o Gnomo Engarrafado
    public static final DeferredBlock<com.mistech.mistechmod.stall.GrinderBlock> GRINDER = BLOCKS.registerBlock("grinder",
            com.mistech.mistechmod.stall.GrinderBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(2.0F).sound(SoundType.STONE).noOcclusion());
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.stall.GrinderBlockEntity>> GRINDER_BE = BLOCK_ENTITIES.register("grinder",
            () -> new BlockEntityType<>(com.mistech.mistechmod.stall.GrinderBlockEntity::new, GRINDER.get()));
    public static final DeferredItem<BlockItem> GRINDER_ITEM = ITEMS.registerSimpleBlockItem(GRINDER);
    public static final DeferredBlock<com.mistech.mistechmod.stall.StallBlock> STALL = BLOCKS.registerBlock("gnome_stall",
            p -> new com.mistech.mistechmod.stall.StallBlock(com.mistech.mistechmod.stall.StallBlock.Kind.MILL, p), p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.stall.StallBlock.PART) == com.mistech.mistechmod.stall.StallBlock.CONTROLLER ? 12 : 0));
    /** Bar do Gnomo: igual a Moenda, com o Caldeirao Mistico no lugar do moedor. */
    public static final DeferredBlock<com.mistech.mistechmod.tea.CauldronBlock> CAULDRON = BLOCKS.registerBlock("mystic_cauldron",
            com.mistech.mistechmod.tea.CauldronBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 5));
    public static final DeferredItem<BlockItem> CAULDRON_ITEM = ITEMS.registerSimpleBlockItem(CAULDRON);
    public static final DeferredBlock<com.mistech.mistechmod.stall.StallBlock> BAR = BLOCKS.registerBlock("gnome_bar",
            p -> new com.mistech.mistechmod.stall.StallBlock(com.mistech.mistechmod.stall.StallBlock.Kind.BAR, p), p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.stall.StallBlock.PART) == com.mistech.mistechmod.stall.StallBlock.CONTROLLER ? 12 : 0));
    /** Tabacaria do Gnomo: com a Esteira de Bolar atras, ele enrola baseados e charutos. */
    public static final DeferredBlock<com.mistech.mistechmod.stall.StallBlock> ROLL_STALL = BLOCKS.registerBlock("gnome_tobacconist",
            p -> new com.mistech.mistechmod.stall.StallBlock(com.mistech.mistechmod.stall.StallBlock.Kind.ROLL, p), p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().noLootTable()
                    .lightLevel(s -> s.getValue(com.mistech.mistechmod.stall.StallBlock.PART) == com.mistech.mistechmod.stall.StallBlock.CONTROLLER ? 12 : 0));
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.stall.StallBlockEntity>> STALL_BE = BLOCK_ENTITIES.register("gnome_stall",
            () -> new BlockEntityType<>(com.mistech.mistechmod.stall.StallBlockEntity::new, STALL.get(), BAR.get(), ROLL_STALL.get()));

    // ----- Cajado de Foco: carrega Papeis Runicos e solta a runa mais forte; Terra levanta uma parede que some
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> STAFF_RUNES = COMPONENTS.registerComponentType("staff_runes",
            b -> b.persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())));
    public static final DeferredItem<com.mistech.mistechmod.guide.GuideBookItem> HERBAL_GUIDE = ITEMS.registerItem("herbal_guide",
            p -> new com.mistech.mistechmod.guide.GuideBookItem("herbal", 12, p), p -> p.stacksTo(1));
    public static final DeferredItem<com.mistech.mistechmod.guide.GuideBookItem> RUNE_GRIMOIRE = ITEMS.registerItem("rune_grimoire",
            p -> new com.mistech.mistechmod.guide.GuideBookItem("runes", 13, p), p -> p.stacksTo(1));
    public static final DeferredItem<com.mistech.mistechmod.rune.FocusStaffItem> FOCUS_STAFF = ITEMS.registerItem("focus_staff",
            com.mistech.mistechmod.rune.FocusStaffItem::new, p -> p.durability(128));
    public static final DeferredBlock<com.mistech.mistechmod.rune.ResonanceAltarBlock> RESONANCE_ALTAR = BLOCKS.registerBlock("resonance_altar",
            com.mistech.mistechmod.rune.ResonanceAltarBlock::new, p -> p.mapColor(MapColor.DEEPSLATE).strength(2.5F).sound(SoundType.POLISHED_DEEPSLATE).noOcclusion().lightLevel(s -> 5));
    public static final DeferredItem<BlockItem> RESONANCE_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(RESONANCE_ALTAR);
    public static final DeferredBlock<com.mistech.mistechmod.rune.EarthWallBlock> EARTH_WALL = BLOCKS.registerBlock("earth_wall",
            com.mistech.mistechmod.rune.EarthWallBlock::new, p -> p.mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.ROOTED_DIRT).noLootTable());
    public static final DeferredBlock<com.mistech.mistechmod.rune.RuneDeskBlock> RUNE_DESK = BLOCKS.registerBlock("rune_desk",
            com.mistech.mistechmod.rune.RuneDeskBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> RUNE_DESK_ITEM = ITEMS.registerSimpleBlockItem(RUNE_DESK);
    public static final Supplier<BlockEntityType<com.mistech.mistechmod.rune.RuneDeskBlockEntity>> RUNE_DESK_BE = BLOCK_ENTITIES.register("rune_desk",
            () -> new BlockEntityType<>(com.mistech.mistechmod.rune.RuneDeskBlockEntity::new, RUNE_DESK.get()));

    // ----- Pêndulo: sente a Vibe do lugar
    public static final DeferredItem<PendulumItem> PENDULUM = ITEMS.registerItem("pendulum", PendulumItem::new, p -> p.stacksTo(1));

    /** Posição em HERBS da erva seca na pilha, ou -1. */
    public static int herbIndexOfDried(ItemStack stack) {
        for (int i = 0; i < HERBS.size(); i++) {
            if (stack.is(HERBS.get(i).dried())) {
                return i;
            }
        }
        return -1;
    }

    /** As ervas de um incenso (simples ou de mistura), ou lista vazia se não é incenso. */
    public static List<Integer> incenseHerbs(ItemStack stack) {
        return stack.is(INCENSE) ? stack.getOrDefault(BLEND.get(), List.of()) : List.of();
    }

    /** A versão seca de uma erva fresca, ou null se o item não seca no varal. */
    public static @Nullable Item driedOf(ItemStack stack) {
        for (Herb h : HERBS) {
            if (stack.is(h.product())) {
                return h.dried().get();
            }
        }
        return null;
    }

    public static ItemStack withBlend(DeferredItem<? extends Item> item, List<Integer> herbs) {
        ItemStack s = new ItemStack(item.get());
        s.set(BLEND.get(), herbs);
        return s;
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("mistech", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mistech"))
            .icon(() -> LAVENDER.product().get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(PENDULUM);
                output.accept(DRYING_RACK_ITEM);
                output.accept(MORTAR_ITEM);
                output.accept(INCENSE_HOLDER_ITEM);
                output.accept(KETTLE_ITEM);
                output.accept(UNFIRED_CLAY_CUP);
                output.accept(CLAY_CUP);
                output.accept(WATER_CUP);
                output.accept(ROLLING_MAT_ITEM);
                output.accept(GNOME_SPAWN_EGG);
                output.accept(GNOME_HAT);
                output.accept(GNOME_TUNIC);
                output.accept(GNOME_BOOTS);
                output.accept(DRUM_ITEM);
                output.accept(KNIFE);
                output.accept(FLUTE);
                output.accept(RAIN_STICK);
                output.accept(RATTLE);
                output.accept(DIDGERIDOO);
                output.accept(SINGING_BOWL_ITEM);
                output.accept(ONE_GNOME_BAND);
                output.accept(CRUSHED_AMETHYST);
                output.accept(TUNED_CRYSTAL);
                output.accept(HERBAL_GUIDE);
                output.accept(RUNE_GRIMOIRE);
                output.accept(FOCUS_STAFF);
                output.accept(RESONANCE_ALTAR_ITEM);
                output.accept(GLASS_JAR_ITEM);
                output.accept(BOTTLED_LIGHTNING_ITEM);
                output.accept(BOTTLED_GNOME_ITEM);
                output.accept(MOTHER_STONE_ITEM);
                output.accept(FIREFLY_JAR_ITEM);
                output.accept(WIND_CHIMES_ITEM);
                output.accept(DREAMCATCHER_ITEM);
                output.accept(SINGING_COPPER_ITEM);
                output.accept(COPPER_PIPE_ITEM);
                output.accept(AMETHYST_WRENCH);
                output.accept(TUNING_FORK);
                output.accept(BELL_PORTAL_ITEM);
                output.accept(WATER_WHEEL_ITEM);
                output.accept(WHEEL_BEARING_ITEM);
                output.accept(HARMONIC_TANK_ITEM);
                output.accept(STUMP_FURNACE_ITEM);
                output.accept(ASTROLABE);
                output.accept(CRYSTAL_BALL_ITEM);
                output.accept(METEORITE_ITEM);
                output.accept(STAR_DUST);
                output.accept(GRINDER_ITEM);
                output.accept(CAULDRON_ITEM);
                output.accept(QUILL);
                output.accept(withBlend(RUNE_INK, List.of(1, TeaIngredients.AMETHYST)));
                output.accept(RUNE_DESK_ITEM);
                for (com.mistech.mistechmod.rune.RuneType r : com.mistech.mistechmod.rune.RuneType.values()) {
                    output.accept(com.mistech.mistechmod.rune.RunePaperItem.of(RUNE_PAPER, r));
                    output.accept(com.mistech.mistechmod.rune.RunePaperItem.of(RUNE_HEMP_PAPER, r));
                }
                for (com.mistech.mistechmod.rune.RuneType r : com.mistech.mistechmod.rune.RuneType.BASIC) {
                    ItemStack stone = new ItemStack(RUNE_STONE_ITEM.get());
                    stone.set(DataComponents.BLOCK_STATE, net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(RuneStoneBlock.RUNE, r));
                    output.accept(stone);
                }
                for (TotemDesign d : TotemDesign.values()) {
                    ItemStack totem = new ItemStack(TOTEM_ITEM.get());
                    totem.set(DataComponents.BLOCK_STATE, net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(TotemBlock.ANIMAL, d));
                    output.accept(totem);
                }
                output.accept(HEMP_PAPER);
                output.accept(withBlend(JOINT, List.of(4)));
                output.accept(withBlend(CIGAR, List.of(5)));
                for (int i = 0; i < HERBS.size(); i++) {
                    output.accept(withBlend(INCENSE, List.of(i)));
                }
                output.accept(withBlend(HERB_BLEND, List.of(0, 1, 3)));   // exemplo: sálvia, lavanda e alecrim
                output.accept(withBlend(INCENSE, List.of(0, 1, 3)));
                HERBS.forEach(h -> {
                    output.accept(h.wild());
                    output.accept(h.seeds());
                    output.accept(h.product());
                    output.accept(h.dried());
                    output.accept(h.ground());
                });
            })
            .build());

    public Mistech(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
        MOB_EFFECTS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        POI_TYPES.register(modEventBus);
        FEATURES.register(modEventBus);
        ATTACHMENT_TYPES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener((EntityAttributeCreationEvent e) -> e.put(GNOME.get(), GnomeEntity.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent e) -> e.put(BAND_GNOME.get(), GnomeEntity.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent e) -> e.put(GARDENER_GNOME.get(), GnomeEntity.createAttributes().build()));
        // a Fogueira Carregada usa a entidade de bloco da fogueira do vanilla (assar comida, sinal de fumaça)
        modEventBus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent e) ->
                e.modify(BlockEntityType.CAMPFIRE, CHARGED_CAMPFIRE.get()));
    }

    private static Herb herb(String name, String product, int color, MapColor mapColor, boolean tall) {
        DeferredBlock<WildHerbBlock> wild = BLOCKS.registerBlock("wild_" + name, WildHerbBlock::new,
                p -> p.mapColor(mapColor).noCollision().instabreak().sound(SoundType.GRASS)
                        .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
        ITEMS.registerSimpleBlockItem(wild);
        DeferredBlock<HerbCropBlock> crop = BLOCKS.registerBlock(name, tall ? HerbCropBlock.Tall::new : HerbCropBlock::new,
                p -> p.mapColor(mapColor).noCollision().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
        DeferredItem<BlockItem> seeds = ITEMS.registerItem(name + "_seeds", p -> new BlockItem(crop.get(), p.useItemDescriptionPrefix()));
        return new Herb(name, color, wild, crop, seeds, ITEMS.registerSimpleItem(product), ITEMS.registerSimpleItem("dried_" + product),
                ITEMS.registerSimpleItem("ground_" + name, p -> p.component(DataComponents.DYE, herbDye(name))));
    }

    /** Erva moída também é corante (tinge roupas de gnomo, lã, ovelhas...). */
    private static net.minecraft.world.item.DyeColor herbDye(String name) {
        return switch (name) {
            case "sage" -> net.minecraft.world.item.DyeColor.LIME;
            case "lavender" -> net.minecraft.world.item.DyeColor.PURPLE;
            case "chamomile" -> net.minecraft.world.item.DyeColor.YELLOW;
            case "rosemary" -> net.minecraft.world.item.DyeColor.LIGHT_BLUE;
            case "cannabis" -> net.minecraft.world.item.DyeColor.GREEN;
            case "tobacco" -> net.minecraft.world.item.DyeColor.BROWN;
            default -> net.minecraft.world.item.DyeColor.MAGENTA; // beladona
        };
    }
}
