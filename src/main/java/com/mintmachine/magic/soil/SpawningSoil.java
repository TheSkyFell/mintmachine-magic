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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Hexed and Charmed Soil (owner, 12-28: "our own versions of Dreadful and Delightful dirt", made by a Witchery
 * ritual; the rituals are the pack's data files). Renamed 12-29 so nobody takes them for Mob Grinding Utils' blocks.
 * Settings in config/mintmachine_magic/spawning_soil.json, read again each time a server starts.
 * <p>
 * Owner, 12-29: mobs standing on either soil can't teleport ("to block endermen from getting out"), and Blackout Glass
 * and Reinforced Blackout Glass let a farm be watched without letting light in.
 */
public final class SpawningSoil {
    private SpawningSoil() {}

    public static final String SETTINGS_FILE = "spawning_soil.json";

    /** Mobs the soils never spawn, even when a biome lists them (the pack's file adds {@code #c:bosses}). */
    public static final TagKey<EntityType<?>> NEVER = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "spawning_soil_never"));

    /** Mobs Hexed Soil never spawns though they pass for monsters: they don't attack unless provoked. */
    public static final TagKey<EntityType<?>> HEXED_NEVER = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "hexed_soil_never"));
    /** Mobs that hunt players but aren't marked as enemies by their mod. */
    public static final TagKey<EntityType<?>> HEXED_ALSO = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "hexed_soil_also"));

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MagicBalance.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MagicBalance.MOD_ID);

    public static final DeferredBlock<SpawningSoilBlock> HEXED_SOIL = BLOCKS.register("hexed_soil",
            () -> new SpawningSoilBlock(Kind.HEXED, soil(MapColor.TERRACOTTA_PURPLE)));
    public static final DeferredBlock<SpawningSoilBlock> CHARMED_SOIL = BLOCKS.register("charmed_soil",
            () -> new SpawningSoilBlock(Kind.CHARMED, soil(MapColor.DIRT)));
    public static final DeferredItem<BlockItem> HEXED_SOIL_ITEM = ITEMS.registerSimpleBlockItem(HEXED_SOIL);
    public static final DeferredItem<BlockItem> CHARMED_SOIL_ITEM = ITEMS.registerSimpleBlockItem(CHARMED_SOIL);

    public static final DeferredBlock<BlackoutGlassBlock> BLACKOUT_GLASS = BLOCKS.register("blackout_glass",
            () -> new BlackoutGlassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)));
    /** Obsidian's blast resistance; a pickaxe to mine it, harder than glass but far quicker than obsidian. */
    public static final DeferredBlock<ReinforcedBlackoutGlassBlock> REINFORCED_BLACKOUT_GLASS = BLOCKS.register(
            "reinforced_blackout_glass", () -> new ReinforcedBlackoutGlassBlock(BlockBehaviour.Properties
                    .ofFullCopy(Blocks.GLASS).strength(5.0F, 1200.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)));
    public static final DeferredItem<BlockItem> BLACKOUT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(BLACKOUT_GLASS);
    public static final DeferredItem<BlockItem> REINFORCED_BLACKOUT_GLASS_ITEM = ITEMS
            .registerSimpleBlockItem(REINFORCED_BLACKOUT_GLASS);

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
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.EnderEntity.class, SpawningSoil::onTeleport);
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.ChorusFruit.class, SpawningSoil::onTeleport);
    }

    /** Endermen and shulkers teleporting (and anything eating chorus fruit) stay put while a mob stands on a soil. */
    static void onTeleport(EntityTeleportEvent event) {
        if (pinned(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** True if this entity is a mob standing on Hexed or Charmed Soil (and the setting is on). */
    public static boolean pinned(Entity entity) {
        return entity != null && !entity.level().isClientSide() && SoilRules.pinned(settings(), entity instanceof Mob,
                entity.getBlockStateOn().getBlock() instanceof SpawningSoilBlock);
    }

    static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(HEXED_SOIL_ITEM);
            event.accept(CHARMED_SOIL_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.COLORED_BLOCKS) {
            event.accept(BLACKOUT_GLASS_ITEM);
            event.accept(REINFORCED_BLACKOUT_GLASS_ITEM);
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
                    + "animals, tries_per_random_tick times for each random tick of the block (about one a minute; "
                    + "spawn_chance of the tries go ahead), while a player is within player_range blocks "
                    + "(0: always) and fewer than hexed_cap / charmed_cap such mobs are within nearby_radius. "
                    + "Hexed Soil stops at hexed_stopped_by_light or brighter, and turns to dirt under the "
                    + "daytime sky if hexed_burns_in_daylight. Mobs standing on either soil can't teleport if "
                    + "mobs_on_soil_cant_teleport. Mobs in the entity tag "
                    + "mintmachine_magic:spawning_soil_never never spawn, nor does Hexed Soil spawn mobs that aren't "
                    + "hostile or are in hexed_soil_never. Read when a server starts.");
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
