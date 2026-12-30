package com.mintmachine.magic.gates;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mintmachine.magic.MagicBalance;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The pack's ways into the Aether and the Undergarden (owner, 12-16): each mod's own way of lighting its portal is off,
 * and {@link AetherGate} and {@link UndergardenGate} light them instead when the pack's price is paid. Each portal has
 * an advancement a player needs to light it and to go through any portal into that dimension, someone else's included
 * (creative players are never stopped). Waystones are covered by Realms' destination locks.
 */
public final class PortalGates {
    private PortalGates() {}

    public static final ResourceKey<Level> AETHER = dimension("aether", "the_aether");
    public static final ResourceKey<Level> UNDERGARDEN = dimension("undergarden", "undergarden");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final GateRules.Limiter TOLD = new GateRules.Limiter(2_000);
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();

    private static ResourceKey<Level> dimension(String ns, String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    static boolean loaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    /** Called from the mod's constructor. */
    public static void register() {
        boolean aether = loaded("aether");
        boolean undergarden = loaded("undergarden");
        if (aether) {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, PlayerInteractEvent.RightClickBlock.class,
                    AetherGate::onRightClickBlock);
        }
        if (undergarden) {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, PlayerInteractEvent.RightClickBlock.class,
                    UndergardenGate::onRightClickBlock);
        }
        if (aether || undergarden) {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, EntityTravelToDimensionEvent.class,
                    PortalGates::onTravel);
        }
    }

    /** One line for the setup log. */
    public static String summary() {
        List<String> out = new ArrayList<>();
        if (loaded("aether")) {
            out.add("Aether (" + AetherGate.describe() + ")");
        }
        if (loaded("undergarden")) {
            out.add("Undergarden (" + UndergardenGate.describe() + ")");
        }
        return String.join("; ", out);
    }

    /** No player goes into the Aether or the Undergarden, by any portal, without that portal's advancement. */
    static void onTravel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        ResourceKey<Level> to = event.getDimension();
        String advancement;
        String closed;
        if (AETHER.equals(to) && loaded("aether")) {
            GateRules.AetherSettings s = AetherGate.settings();
            advancement = s.advancement();
            closed = GateRules.closed("The Aether", s.hint());
        } else if (UNDERGARDEN.equals(to) && loaded("undergarden")) {
            GateRules.UndergardenSettings s = UndergardenGate.settings();
            advancement = s.advancement();
            closed = GateRules.closed("The Undergarden", s.hint());
        } else {
            return;
        }
        if (!hasAdvancement(player, advancement)) {
            event.setCanceled(true);
            if (TOLD.allow(player.getUUID(), System.currentTimeMillis())) {
                tell(player, Component.literal(closed));
            }
        }
    }

    /** True if the player has the advancement; also true (with one warning) if no such advancement is loaded. */
    static boolean hasAdvancement(ServerPlayer player, String id) {
        if (id == null || id.isBlank()) {
            return true;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        AdvancementHolder holder = rl == null ? null : player.server.getAdvancements().get(rl);
        if (holder == null) {
            if (MISSING.add(id)) {
                MagicBalance.LOG.warn("[Magic Balance] Portal advancement {} isn't loaded; nobody is stopped by it",
                        id);
            }
            return true;
        }
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** In chat, where long lines wrap, rather than one line across the action bar. */
    static void tell(@Nullable Player player, Component text) {
        if (player != null) {
            player.displayClientMessage(text.copy().withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
    }

    static void sound(Level level, BlockPos pos, String ns, String path) {
        BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.fromNamespaceAndPath(ns, path))
                .ifPresent(s -> level.playSound(null, pos, s, SoundSource.BLOCKS, 1.0F, 1.0F));
    }

    /** config/mintmachine_magic/{name}: read it, or write {@code defaults} with {@code about} if it isn't there. */
    static JsonObject readSettings(String name, JsonObject defaults, String about) {
        Path path = FMLPaths.CONFIGDIR.get().resolve(MagicBalance.MOD_ID).resolve(name);
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    return JsonParser.parseReader(r).getAsJsonObject();
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("_about", about);
            defaults.entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(o, w);
            }
            return o;
        } catch (Exception e) {
            MagicBalance.LOG.error("[Magic Balance] {} can't be read ({}); using the pack's values", path,
                    e.toString());
            return new JsonObject();
        }
    }

    static void reportProblems(String name, List<String> problems) {
        if (!problems.isEmpty()) {
            MagicBalance.LOG.error(
                    "[Magic Balance] config/{}/{}: {}; those keep the pack's values",
                    MagicBalance.MOD_ID,
                    name,
                    String.join(", ", problems));
        }
    }
}
