package com.mintmachine.magic.soil;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mintmachine.magic.MagicBalance;
import com.mintmachine.magic.soil.SoilRules.Kind;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Hexed and Charmed Soil (owner, 12-28: "our own versions of Dreadful and Delightful dirt", made by a Witchery
 * ritual; the rituals are the pack's data files). Renamed 12-29 so nobody takes them for Mob Grinding Utils' blocks.
 * Settings in config/mintmachine_magic/spawning_soil.json, read again each time a server starts.
 */
public final class SpawningSoil {
    private SpawningSoil() {}

    public static final String SETTINGS_FILE = "spawning_soil.json";

    /** Mobs the soils never spawn, even when a biome lists them (the pack's file adds {@code #c:bosses}). */
    public static final TagKey<EntityType<?>> NEVER = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "spawning_soil_never"));

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MagicBalance.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MagicBalance.MOD_ID);

    public static final DeferredBlock<SpawningSoilBlock> HEXED_SOIL = BLOCKS.register("hexed_soil",
            () -> new SpawningSoilBlock(Kind.HEXED, soil(MapColor.TERRACOTTA_PURPLE)));
    public static final DeferredBlock<SpawningSoilBlock> CHARMED_SOIL = BLOCKS.register("charmed_soil",
            () -> new SpawningSoilBlock(Kind.CHARMED, soil(MapColor.DIRT)));
    public static final DeferredItem<BlockItem> HEXED_SOIL_ITEM = ITEMS.registerSimpleBlockItem(HEXED_SOIL);
    public static final DeferredItem<BlockItem> CHARMED_SOIL_ITEM = ITEMS.registerSimpleBlockItem(CHARMED_SOIL);

    private static volatile SoilRules.Settings settings;

    private static BlockBehaviour.Properties soil(MapColor color) {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT).mapColor(color).randomTicks();
    }

    /** Called from the mod's constructor. */
    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, SpawningSoil::onCreativeTab);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> settings = null);
    }

    static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(HEXED_SOIL_ITEM);
            event.accept(CHARMED_SOIL_ITEM);
        }
    }

    /** The settings, read (or written with the pack's values) the first time they're needed after a server starts. */
    public static SoilRules.Settings settings() {
        SoilRules.Settings s = settings;
        if (s == null) {
            List<String> problems = new ArrayList<>();
            s = SoilRules.read(readFile(), problems);
            if (!problems.isEmpty()) {
                MagicBalance.LOG.error("[Magic Balance] config/{}/{}: {}; those keep the pack's values",
                        MagicBalance.MOD_ID, SETTINGS_FILE, String.join(", ", problems));
            }
            settings = s;
        }
        return s;
    }

    private static JsonObject readFile() {
        Path path = FMLPaths.CONFIGDIR.get().resolve(MagicBalance.MOD_ID).resolve(SETTINGS_FILE);
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    return JsonParser.parseReader(r).getAsJsonObject();
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("_about", "Hexed Soil spawns this biome's monsters on top and Charmed Soil its "
                    + "animals, on random ticks (spawn_chance of them), while a player is within player_range blocks "
                    + "(0: always) and fewer than hexed_cap / charmed_cap such mobs are within nearby_radius. "
                    + "Hexed Soil stops at hexed_stopped_by_light or brighter, and turns to dirt under the "
                    + "daytime sky if hexed_burns_in_daylight. Mobs in the entity tag "
                    + "mintmachine_magic:spawning_soil_never never spawn. Read when a server starts.");
            SoilRules.toJson(SoilRules.DEFAULTS).entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
            Files.createDirectories(path.getParent());
            Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                gson.toJson(o, w);
            }
            return o;
        } catch (Exception e) {
            MagicBalance.LOG.error("[Magic Balance] {} can't be read ({}); using the pack's values", path,
                    e.toString());
            return new JsonObject();
        }
    }
}
