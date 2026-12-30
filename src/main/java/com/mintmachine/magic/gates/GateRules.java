package com.mintmachine.magic.gates;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** The plain-Java parts of the Aether and Undergarden portal rules (tested without the game). */
public final class GateRules {
    private GateRules() {}

    /**
     * The Aether portal: lit with an item from {@code mintmachine_magic:aether_portal_lighters} (the Archmage Spell
     * Book) by a player who has {@code advancement}; takes {@code sourceCost} Source from Source Jars within
     * {@code jarRadius} blocks.
     */
    public record AetherSettings(int sourceCost, int jarRadius, String advancement, String hint) {}

    /**
     * The Undergarden portal: lit with an item from {@code mintmachine_magic:undergarden_portal_lighters} (the pack's
     * Verdant Catalyst, used up only if {@code useUpLighter}) by a player who has {@code advancement}; takes {@code
     * manaCost} mana from Mana Pools within {@code poolRadius} blocks.
     */
    public record UndergardenSettings(long manaCost, int poolRadius, boolean useUpLighter, String advancement,
            String hint) {}

    public static final AetherSettings AETHER_DEFAULTS = new AetherSettings(40_000, 8,
            "astralsorcery:attune_player", "attune to a constellation at the Attunement Altar");
    public static final UndergardenSettings UNDERGARDEN_DEFAULTS = new UndergardenSettings(1_000_000, 8, false,
            "undergarden:undergarden/catalyst", "get a Verdant Catalyst from its rite");

    /**
     * Reads the Aether settings; a missing or wrongly typed value keeps its default and is named in {@code problems}.
     */
    public static AetherSettings aether(JsonObject o, List<String> problems) {
        AetherSettings d = AETHER_DEFAULTS;
        return new AetherSettings(
                (int) Math.min(Integer.MAX_VALUE, Math.max(0, number(o, "source_cost", d.sourceCost(), problems))),
                (int) Math.max(0, number(o, "jar_radius", d.jarRadius(), problems)),
                string(o, "advancement", d.advancement(), problems),
                string(o, "advancement_hint", d.hint(), problems));
    }

    /** Reads the Undergarden settings, as {@link #aether}. */
    public static UndergardenSettings undergarden(JsonObject o, List<String> problems) {
        UndergardenSettings d = UNDERGARDEN_DEFAULTS;
        return new UndergardenSettings(
                Math.max(0, number(o, "mana_cost", d.manaCost(), problems)),
                (int) Math.max(0, number(o, "pool_radius", d.poolRadius(), problems)),
                bool(o, "use_up_lighter", d.useUpLighter(), problems),
                string(o, "advancement", d.advancement(), problems),
                string(o, "advancement_hint", d.hint(), problems));
    }

    public static JsonObject toJson(AetherSettings s) {
        JsonObject o = new JsonObject();
        o.addProperty("source_cost", s.sourceCost());
        o.addProperty("jar_radius", s.jarRadius());
        o.addProperty("advancement", s.advancement());
        o.addProperty("advancement_hint", s.hint());
        return o;
    }

    public static JsonObject toJson(UndergardenSettings s) {
        JsonObject o = new JsonObject();
        o.addProperty("mana_cost", s.manaCost());
        o.addProperty("pool_radius", s.poolRadius());
        o.addProperty("use_up_lighter", s.useUpLighter());
        o.addProperty("advancement", s.advancement());
        o.addProperty("advancement_hint", s.hint());
        return o;
    }

    private static long number(JsonObject o, String key, long fallback, List<String> problems) {
        JsonElement e = value(o, key);
        if (e == null) {
            return fallback;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            return e.getAsLong();
        }
        problems.add(key + " should be a number");
        return fallback;
    }

    private static boolean bool(JsonObject o, String key, boolean fallback, List<String> problems) {
        JsonElement e = value(o, key);
        if (e == null) {
            return fallback;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) {
            return e.getAsBoolean();
        }
        problems.add(key + " should be true or false");
        return fallback;
    }

    private static String string(JsonObject o, String key, String fallback, List<String> problems) {
        JsonElement e = value(o, key);
        if (e == null) {
            return fallback;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            return e.getAsString();
        }
        problems.add(key + " should be text");
        return fallback;
    }

    /** The value at {@code key}; a missing key or JSON null gives null (the default). */
    private static JsonElement value(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e;
    }

    /** "The portal needs 40,000 Source in Source Jars within 8 blocks (12,000 there)." */
    public static String shortOf(long cost, String what, String where, int radius, long have) {
        return String.format("The portal needs %,d %s in %s within %d blocks (%,d there).", cost, what, where, radius,
                have);
    }

    /** "The Aether is closed to you until you attune to a constellation at the Attunement Altar." */
    public static String closed(String dimensionName, String hint) {
        return dimensionName + " is closed to you until you " + hint + ".";
    }

    /** At most one message per player per {@code gapMillis}, so standing in a portal doesn't flood the screen. */
    public static final class Limiter {
        private final long gapMillis;
        private final Map<UUID, Long> last = new HashMap<>();

        public Limiter(long gapMillis) {
            this.gapMillis = gapMillis;
        }

        public synchronized boolean allow(UUID player, long nowMillis) {
            Long before = last.get(player);
            if (before != null && nowMillis - before < gapMillis) {
                return false;
            }
            last.put(player, nowMillis);
            return true;
        }
    }
}
